package com.scalar.db.dataloader.core.dataexport;

import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.TransactionManagerCrudOperable;
import com.scalar.db.dataloader.core.FileFormat;
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTask;
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTaskFactory;
import com.scalar.db.dataloader.core.dataexport.validation.ExportOptionsValidationException;
import com.scalar.db.dataloader.core.dataexport.validation.ExportOptionsValidator;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.io.DataType;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Export manager class which manages the export task */ // 导出管理器类，负责管理数据导出任务的核心协调逻辑，是data-loader模块中数据导出流程的抽象基类，采用模板方法模式定义导出流程框架，子类实现特定格式的头部和尾部处理
@SuppressWarnings({"SameNameButDifferent", "FutureReturnValueIgnored"}) // 抑制编译器警告：允许不同包中有同名类，忽略Future返回值检查
@RequiredArgsConstructor // Lombok注解，自动生成包含所有final字段的构造函数
public abstract class ExportManager { // 抽象导出管理器基类，定义了数据导出的核心流程骨架，包括选项验证、数据扫描、分块处理、并发写入等关键步骤
  private static final Logger logger = LoggerFactory.getLogger(ExportManager.class); // 日志记录器，用于记录导出过程中的关键信息和错误

  private final DistributedTransactionManager manager; // ScalarDB分布式事务管理器，用于创建和管理事务相关的扫描操作，支持跨存储的事务一致性
  private final ScalarDbDao dao; // ScalarDB数据访问对象，封装了与ScalarDB数据库交互的具体操作，提供扫描、查询等数据访问能力
  private final ProducerTaskFactory producerTaskFactory; // 生产者任务工厂，负责根据不同的输出格式（JSON/CSV）创建对应的数据处理任务，采用工厂模式实现格式扩展
  private final Object lock = new Object(); // 同步锁对象，用于控制对BufferedWriter的并发写入访问，确保多线程环境下写入操作的线程安全

  /**
   * Create and add header part for the export file
   *
   * @param exportOptions Export options for the data export
   * @param tableMetadata Metadata of the table to export
   * @param writer File writer object
   * @throws IOException If any IO exception occurs
   */
  abstract void processHeader( // 抽象方法，由子类实现，用于在导出文件开头写入特定格式的头部信息（如CSV的列名行、JSON的数组开始标记）
      ExportOptions exportOptions, TableMetadata tableMetadata, Writer writer) throws IOException;

  /**
   * Create and add footer part for the export file
   *
   * @param exportOptions Export options for the data export
   * @param tableMetadata Metadata of the table to export
   * @param writer File writer object
   * @throws IOException If any IO exception occurs
   */
  abstract void processFooter( // 抽象方法，由子类实现，用于在导出文件末尾写入特定格式的尾部信息（如JSON的数组结束标记）
      ExportOptions exportOptions, TableMetadata tableMetadata, Writer writer) throws IOException;
  /**
   * Starts the export process
   *
   * @param exportOptions Export options
   * @param tableMetadata Metadata for a single ScalarDB table
   * @param writer Writer to write the exported data
   * @return export report object containing data such as total exported row count
   */
  public ExportReport startExport( // 启动数据导出流程的核心入口方法，协调整个导出生命周期，包括验证、扫描、并发处理、写入和报告生成
      ExportOptions exportOptions, TableMetadata tableMetadata, Writer writer) {
    ExportReport exportReport = new ExportReport(); // 创建导出报告对象，用于记录导出过程中的统计信息（如导出行数、错误信息等）
    try {
      validateExportOptions(exportOptions, tableMetadata); // 验证导出选项的有效性，包括命名空间、表名、列名、扫描范围等参数的合法性检查
      Map<String, DataType> dataTypeByColumnName = tableMetadata.getColumnDataTypes(); // 获取表中所有列的数据类型映射，用于后续数据格式化和类型转换
      processHeader(exportOptions, tableMetadata, writer); // 调用子类实现的头部处理方法，写入导出文件的头部信息

      ExecutorService executorService = // 创建固定大小的线程池，用于并发处理数据块，提高导出性能
          Executors.newFixedThreadPool(exportOptions.getMaxThreadCount());

      boolean isJson = exportOptions.getOutputFileFormat() == FileFormat.JSON; // 判断输出格式是否为JSON，用于控制JSON数组元素间的逗号分隔逻辑

      try (TransactionManagerCrudOperable.Scanner scanner = // 使用try-with-resources创建扫描器，自动管理资源生命周期，扫描器负责从ScalarDB读取数据
              createScanner(exportOptions, dao, manager); // 根据导出选项创建相应的扫描器（全表扫描或分区键扫描）
          BufferedWriter bufferedWriter = new BufferedWriter(writer)) { // 创建缓冲写入器，提高文件写入性能

        Iterator<Result> iterator = scanner.iterator(); // 获取结果迭代器，用于逐条遍历查询结果，支持懒加载和流式处理
        AtomicBoolean isFirstBatch = new AtomicBoolean(true); // 原子布尔值，标记是否为第一批数据，用于JSON格式中控制第一个元素前不添加逗号

        while (iterator.hasNext()) { // 循环遍历所有查询结果，直到迭代器耗尽
          List<Result> dataChunk = fetchDataChunk(iterator, exportOptions.getDataChunkSize()); // 从迭代器中获取指定大小的数据块，实现批量处理以提高效率
          executorService.submit( // 将数据处理任务提交到线程池异步执行，利用多核CPU并行处理数据转换和格式化
              () ->
                  processDataChunk( // 处理数据块的核心逻辑，包括数据格式化、类型转换和写入操作
                      exportOptions,
                      tableMetadata,
                      dataTypeByColumnName,
                      dataChunk,
                      bufferedWriter,
                      isJson,
                      isFirstBatch,
                      exportReport));
        }
        executorService.shutdown(); // 关闭线程池，不再接受新任务，等待已提交任务完成
        if (executorService.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS)) { // 等待所有任务完成，使用最大超时时间确保任务执行完毕
          logger.info("All tasks completed"); // 记录所有任务完成的信息日志
          processFooter(exportOptions, tableMetadata, bufferedWriter); // 调用子类实现的尾部处理方法，写入导出文件的尾部信息
        } else {
          logger.error("Timeout occurred while waiting for tasks to complete"); // 记录任务等待超时的错误日志
          // TODO: handle this // TODO标记，需要添加超时后的错误处理逻辑（如强制终止、回滚等）
        }
      } catch (InterruptedException // 捕获线程中断异常，通常发生在任务被外部取消时
          | IOException // 捕获IO异常，发生在文件读写过程中
          | UnknownTransactionStatusException // 捕获事务状态未知异常，发生在分布式事务状态无法确定时
          | CrudException e) { // 捕获CRUD操作异常，发生在数据库操作失败时
        logger.error("Error during export: ", e); // 记录导出过程中的错误日志，包含异常堆栈信息
      } finally {
        if (!executorService.isShutdown()) { // 检查线程池是否已关闭，防止重复关闭
          executorService.shutdownNow(); // 强制关闭线程池，尝试中断正在执行的任务，确保资源释放
        }
      }
    } catch (ExportOptionsValidationException // 捕获导出选项验证异常，发生在参数验证失败时
        | IOException // 捕获IO异常，发生在文件操作失败时
        | ScalarDbDaoException e) { // 捕获ScalarDB DAO异常，发生在数据库访问失败时
      logger.error("Error during export: {}", e.getMessage()); // 记录导出错误日志，包含错误消息
    }
    return exportReport; // 返回导出报告对象，包含导出统计信息，供调用方查看导出结果
  }

  /**
   * To process result data chunk
   *
   * @param exportOptions export options
   * @param tableMetadata metadata of the table
   * @param dataTypeByColumnName map of columns and their data types
   * @param dataChunk a list with result data
   * @param bufferedWriter writer object
   * @param isJson if data format is json or not
   * @param isFirstBatch is the data going to be process is the first batch or not
   * @param exportReport export report which will be updated once the data chunk is processed
   */
  private void processDataChunk( // 处理单个数据块的私有方法，将查询结果转换为指定格式并写入文件，这是并发执行的核心逻辑单元
      ExportOptions exportOptions,
      TableMetadata tableMetadata,
      Map<String, DataType> dataTypeByColumnName,
      List<Result> dataChunk,
      BufferedWriter bufferedWriter,
      boolean isJson,
      AtomicBoolean isFirstBatch,
      ExportReport exportReport) {
    ProducerTask producerTask = // 使用工厂创建生产者任务，根据输出格式（JSON/CSV）选择相应的数据处理器
        producerTaskFactory.createProducerTask(
            exportOptions.getOutputFileFormat(),
            exportOptions.getProjectionColumns(),
            tableMetadata,
            dataTypeByColumnName);
    String dataChunkContent = producerTask.process(dataChunk); // 调用生产者任务处理数据块，将Result对象列表转换为格式化的字符串（如JSON数组元素或CSV行）

    try {
      synchronized (lock) { // 使用同步锁确保写入操作的原子性，防止多线程并发写入导致数据错乱
        if (isJson && !isFirstBatch.getAndSet(false)) { // 如果是JSON格式且不是第一批数据，则在数据块前添加逗号分隔符
          bufferedWriter.write(","); // 写入JSON数组元素间的逗号分隔符
        }
        bufferedWriter.write(dataChunkContent); // 将格式化后的数据块内容写入缓冲写入器
        exportReport.updateExportedRowCount(dataChunk.size()); // 更新导出报告中的导出行数统计，累加当前数据块的大小
      }
    } catch (IOException e) { // 捕获IO异常，发生在写入文件失败时
      logger.error("Error while writing data chunk: {}", e.getMessage()); // 记录数据块写入错误的日志，包含错误消息
    }
  }

  /**
   * To split result into batches
   *
   * @param iterator iterator which parse results
   * @param batchSize size of batch
   * @return a list of results split to batches
   */
  private List<Result> fetchDataChunk(Iterator<Result> iterator, int batchSize) { // 从迭代器中提取指定大小的数据块，实现批量处理以减少IO操作次数
    List<Result> batch = new ArrayList<>(); // 创建结果列表，用于存储当前批次的数据
    int count = 0; // 初始化计数器，用于跟踪当前批次已收集的数据数量
    while (iterator.hasNext() && count < batchSize) { // 循环从迭代器中获取数据，直到达到批次大小或迭代器耗尽
      batch.add(iterator.next()); // 将下一个结果对象添加到批次列表中
      count++; // 递增计数器
    }
    return batch; // 返回包含批次数据的列表
  }

  /**
   * * To validate export options
   *
   * @param exportOptions export options
   * @param tableMetadata metadata of the table
   * @throws ExportOptionsValidationException thrown if any of the export option validation fails
   */
  private void validateExportOptions(ExportOptions exportOptions, TableMetadata tableMetadata) // 验证导出选项的合法性，确保所有参数符合ScalarDB和导出格式的要求
      throws ExportOptionsValidationException {
    ExportOptionsValidator.validate(exportOptions, tableMetadata); // 调用验证器执行具体的验证逻辑，检查命名空间、表名、列名、扫描范围等参数
  }

  /**
   * To create a scanner object
   *
   * @param exportOptions export options
   * @param dao ScalarDB dao object
   * @param manager DistributedTransactionManager object
   * @return created scanner
   * @throws ScalarDbDaoException throws if any issue occurs in creating scanner object
   */
  private TransactionManagerCrudOperable.Scanner createScanner( // 根据导出选项创建相应的扫描器，支持全表扫描和基于分区键的范围扫描两种模式
      ExportOptions exportOptions, ScalarDbDao dao, DistributedTransactionManager manager)
      throws ScalarDbDaoException {
    boolean isScanAll = exportOptions.getScanPartitionKey() == null; // 判断是否为全表扫描模式（未指定分区键）
    if (isScanAll) { // 全表扫描模式：扫描整个表的所有数据
      return dao.createScanner( // 创建全表扫描器，扫描指定命名空间和表的所有数据
          exportOptions.getNamespace(), // 命名空间，用于逻辑隔离不同业务的数据
          exportOptions.getTableName(), // 表名，指定要导出的数据表
          exportOptions.getProjectionColumns(), // 投影列列表，指定需要导出的列，减少数据传输量
          exportOptions.getLimit(), // 限制导出的最大行数，用于控制导出数据量
          manager); // 分布式事务管理器，支持事务一致性扫描
    } else { // 分区键扫描模式：基于分区键和扫描范围进行精确扫描
      return dao.createScanner( // 创建分区键扫描器，扫描指定分区键范围内的数据
          exportOptions.getNamespace(), // 命名空间
          exportOptions.getTableName(), // 表名
          exportOptions.getScanPartitionKey(), // 扫描的分区键，用于定位特定的数据分区
          exportOptions.getScanRange(), // 扫描范围，定义分区键的起始和结束值
          exportOptions.getSortOrders(), // 排序规则，指定结果集的排序方式
          exportOptions.getProjectionColumns(), // 投影列列表
          exportOptions.getLimit(), // 限制导出的最大行数
          manager); // 分布式事务管理器
    }
  }
}