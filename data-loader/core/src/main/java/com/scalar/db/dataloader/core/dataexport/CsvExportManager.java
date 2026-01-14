package com.scalar.db.dataloader.core.dataexport;

import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.dataexport.producer.ProducerTaskFactory;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
import com.scalar.db.dataloader.core.util.CsvUtil;
import java.io.IOException;
import java.io.Writer;
import java.util.Iterator;
import java.util.List;

/** Export manager implementation which manages the export task that exports data in CSV format */
public class CsvExportManager extends ExportManager { // CSV导出管理器，继承自ExportManager，负责将ScalarDB数据以CSV格式导出，管理整个导出任务的生命周期和执行流程

  /**
   * Constructs a {@code CsvExportManager} for exporting data using a {@link
   * DistributedTransactionManager}.
   *
   * <p>This constructor is used when exporting data in transactional mode, allowing data to be read
   * from ScalarDB within a distributed transaction context.
   *
   * @param manager the {@link DistributedTransactionManager} used to read data in transactional
   *     mode
   * @param dao the {@link ScalarDbDao} used to interact with ScalarDB for export operations
   * @param producerTaskFactory the {@link ProducerTaskFactory} used to create producer tasks for
   *     exporting data
   */
  public CsvExportManager( // 构造函数，用于在事务模式下创建CsvExportManager实例，通过DistributedTransactionManager读取数据
      DistributedTransactionManager manager, // 分布式事务管理器，用于在事务模式下读取ScalarDB数据
      ScalarDbDao dao, // ScalarDB数据访问对象，封装了与ScalarDB交互的操作
      ProducerTaskFactory producerTaskFactory) { // 生产者任务工厂，用于创建数据导出的生产者任务
    super(manager, dao, producerTaskFactory); // 调用父类ExportManager的构造函数，初始化管理器、DAO和任务工厂
  }

  /**
   * Create and add header part for the export file
   *
   * @param exportOptions Export options for the data export
   * @param tableMetadata Metadata of the table to export
   * @param writer File writer object
   * @throws IOException If any IO exception occurs
   */
  @Override
  void processHeader(ExportOptions exportOptions, TableMetadata tableMetadata, Writer writer) // 重写父类方法，处理CSV导出文件的头部信息，将列名写入文件
      throws IOException { // 声明可能抛出IO异常
    if (!exportOptions.isExcludeHeaderRow()) { // 检查导出选项是否排除了头部行，如果没有排除则需要写入头部
      String header = createCsvHeaderRow(exportOptions, tableMetadata); // 调用私有方法创建CSV头部行，包含所有列名
      writer.append(header); // 将头部行写入文件
      writer.flush(); // 刷新写入缓冲区，确保数据立即写入文件
    }
  }

  /**
   * Create and add footer part for the export file
   *
   * @param exportOptions Export options for the data export
   * @param tableMetadata Metadata of the table to export
   * @param writer File writer object
   * @throws IOException If any IO exception occurs
   */
  @Override
  void processFooter(ExportOptions exportOptions, TableMetadata tableMetadata, Writer writer) // 重写父类方法，处理CSV导出文件的尾部信息，CSV格式通常不需要尾部信息
      throws IOException {} // 空实现，CSV格式不需要尾部信息

  /**
   * To generate the header row of CSV export file
   *
   * @param exportOptions export options
   * @param tableMetadata metadata of the table
   * @return generated CSV header row
   */
  private String createCsvHeaderRow(ExportOptions exportOptions, TableMetadata tableMetadata) { // 私有方法，生成CSV导出文件的头部行，包含所有需要导出的列名
    StringBuilder headerRow = new StringBuilder(); // 创建字符串构建器，用于构建头部行
    List<String> projections = exportOptions.getProjectionColumns(); // 获取导出选项中指定的投影列列表，即需要导出的列
    Iterator<String> iterator = tableMetadata.getColumnNames().iterator(); // 获取表元数据中所有列名的迭代器
    while (iterator.hasNext()) { // 遍历表中的所有列名
      String columnName = iterator.next(); // 获取当前列名
      if (!projections.isEmpty() && !projections.contains(columnName)) { // 如果指定了投影列且当前列不在投影列列表中
        continue; // 跳过该列，不添加到头部行
      }
      headerRow.append(columnName); // 将列名添加到头部行
      if (iterator.hasNext()) { // 如果还有后续列
        headerRow.append(exportOptions.getDelimiter()); // 在列名后添加分隔符
      }
    }
    CsvUtil.removeTrailingDelimiter(headerRow, exportOptions.getDelimiter()); // 移除头部行末尾多余的分隔符
    headerRow.append("\n"); // 在头部行末尾添加换行符
    return headerRow.toString(); // 返回构建完成的头部行字符串
  }
}
