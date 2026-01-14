package com.scalar.db.dataloader.core.dataimport.log; // 定义包路径，该类位于数据导入日志模块中

import com.fasterxml.jackson.databind.JsonNode; // 导入Jackson库的JsonNode类，用于处理JSON数据结构
import com.scalar.db.dataloader.core.Constants; // 导入常量类，包含系统中使用的常量定义
import com.scalar.db.dataloader.core.DataLoaderObjectMapper; // 导入数据加载器的对象映射器，用于JSON序列化和反序列化
import com.scalar.db.dataloader.core.dataimport.ImportEventListener; // 导入导入事件监听器接口，该类将实现此接口以监听导入事件
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunkStatus; // 导入数据块状态类，表示数据块导入的状态信息
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriter; // 导入日志写入器接口，用于将日志写入不同存储介质
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriterFactory; // 导入日志写入器工厂类，用于创建日志写入器实例
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResult; // 导入导入目标结果类，表示单个导入目标的执行结果
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResultStatus; // 导入导入目标结果状态枚举，定义目标结果的各种状态
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult; // 导入导入任务结果类，表示单个导入任务的执行结果
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchResult; // 导入导入事务批次结果类，表示事务批次的执行结果
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchStatus; // 导入导入事务批次状态类，表示事务批次的状态信息
import java.io.IOException; // 导入Java IO异常类，处理输入输出操作中的异常
import java.util.ArrayList; // 导入ArrayList集合类，用于动态数组操作
import java.util.Collections; // 导入Collections工具类，提供集合操作的静态方法
import java.util.List; // 导入List接口，定义列表集合的通用操作
import lombok.RequiredArgsConstructor; // 导入Lombok注解，自动生成包含所有final字段的构造函数

/**
 * An abstract base class for logging import events during data loading operations. This class
 * implements the {@link ImportEventListener} interface and provides common functionality for
 * logging transaction batch results and managing event listeners. Concrete implementations should
 * define how to log transaction batches and handle errors. // 抽象基类，用于在数据加载操作期间记录导入事件，实现ImportEventListener接口并提供记录事务批次结果和管理事件监听器的通用功能
 */
@SuppressWarnings("SameNameButDifferent") // 抑制编译器警告，允许存在同名但不同类型的元素
@RequiredArgsConstructor // Lombok注解，自动生成包含所有final字段的构造函数
public abstract class AbstractImportLogger implements ImportEventListener { // 抽象导入日志记录器类，实现ImportEventListener接口，负责监听和记录数据导入过程中的各种事件

  /** Object mapper used for JSON serialization/deserialization. */ // 静态常量，用于JSON序列化和反序列化的对象映射器实例
  protected static final DataLoaderObjectMapper OBJECT_MAPPER = new DataLoaderObjectMapper(); // 创建DataLoaderObjectMapper实例，用于在日志记录时将Java对象转换为JSON格式

  /** Configuration for the import logger. */ // 导入日志记录器的配置对象，包含日志记录的各种配置参数
  protected final ImportLoggerConfig config; // final成员变量，存储导入日志记录器的配置信息，如是否记录成功记录、是否记录原始数据等

  /** Factory for creating log writers. */ // 日志写入器工厂，用于创建不同类型的日志写入器实例
  protected final LogWriterFactory logWriterFactory; // final成员变量，日志写入器工厂实例，负责根据配置创建合适的日志写入器

  /** List of event listeners to be notified of import events. */ // 事件监听器列表，用于在导入事件发生时通知所有注册的监听器
  protected final List<ImportEventListener> listeners = new ArrayList<>(); // 动态数组，存储所有需要被通知的导入事件监听器，实现观察者模式

  /**
   * Called when a data chunk import is started. Currently, this implementation does not log the
   * start of a data chunk. // 当数据块导入开始时调用，当前实现不记录数据块的开始状态
   *
   * @param importDataChunkStatus the status of the data chunk being imported // 参数：正在导入的数据块的状态对象
   */
  @Override // 重写接口方法注解
  public void onDataChunkStarted(ImportDataChunkStatus importDataChunkStatus) { // 数据块开始导入时的回调方法，当前实现为空，不执行任何日志记录操作
    // Currently we are not logging the start of a data chunk // 当前不记录数据块的开始事件，因为日志记录主要集中在事务批次级别
  } // 方法结束

  /**
   * Called when a transaction batch is started. Currently, this implementation does not log the
   * start of a transaction batch, but it notifies all registered listeners. // 当事务批次开始时调用，当前实现不记录事务批次的开始状态，但会通知所有注册的监听器
   *
   * @param batchStatus the status of the transaction batch being started // 参数：正在开始的事务批次的状态对象
   */
  @Override // 重写接口方法注解
  public void onTransactionBatchStarted(ImportTransactionBatchStatus batchStatus) { // 事务批次开始导入时的回调方法，负责通知所有监听器事务批次已开始
    // Currently we are not logging the start of a transaction batch // 当前不记录事务批次的开始事件，因为日志记录主要关注完成后的结果
    notifyTransactionBatchStarted(batchStatus); // 调用私有方法通知所有注册的事件监听器，告知事务批次已开始
  } // 方法结束

  /**
   * Called when a transaction batch is completed. This method logs the transaction batch result if
   * it should be logged based on the configuration, and notifies all registered listeners. // 当事务批次完成时调用，根据配置决定是否记录事务批次结果，并通知所有注册的监听器
   *
   * @param batchResult the result of the completed transaction batch // 参数：已完成的事务批次的结果对象
   */
  @Override // 重写接口方法注解
  public void onTransactionBatchCompleted(ImportTransactionBatchResult batchResult) { // 事务批次完成导入时的回调方法，核心日志记录逻辑
    // skip logging success records if the configuration is set to skip // 如果配置设置为跳过成功记录，则不进行日志记录
    if (shouldSkipLoggingSuccess(batchResult)) { // 判断是否应该跳过成功记录的日志记录（基于配置和批次结果状态）
      return; // 如果应该跳过，则直接返回，不执行后续的日志记录和通知操作
    } // 条件判断结束

    logTransactionBatch(batchResult); // 调用抽象方法记录事务批次结果，由子类实现具体的日志记录逻辑
    notifyTransactionBatchCompleted(batchResult); // 调用私有方法通知所有注册的事件监听器，告知事务批次已完成
  } // 方法结束

  /**
   * Logs a transaction batch result. This method should be implemented by concrete subclasses to
   * define how to log transaction batch results. // 记录事务批次结果，该方法应由具体的子类实现，定义如何记录事务批次结果
   *
   * @param batchResult the transaction batch result to log // 参数：需要记录的事务批次结果对象
   */
  protected abstract void logTransactionBatch(ImportTransactionBatchResult batchResult); // 抽象方法，由子类实现具体的事务批次日志记录逻辑，如写入文件、数据库等

  /**
   * Determines whether logging of a successful transaction batch should be skipped. Logging is
   * skipped if the batch was successful and the configuration specifies not to log success records. // 判断是否应该跳过成功事务批次的日志记录，当批次成功且配置不记录成功记录时跳过
   *
   * @param batchResult the transaction batch result to check // 参数：需要检查的事务批次结果对象
   * @return true if logging should be skipped, false otherwise // 返回值：true表示应该跳过日志记录，false表示需要记录
   */
  protected boolean shouldSkipLoggingSuccess(ImportTransactionBatchResult batchResult) { // 判断方法，根据配置和批次结果决定是否跳过成功记录的日志
    return batchResult.isSuccess() && !config.isLogSuccessRecordsEnabled(); // 返回逻辑：批次成功 并且 配置不启用成功记录日志时返回true
  } // 方法结束

  /**
   * Creates a filtered JSON representation of a transaction batch result. This method filters out
   * raw record data if the configuration specifies not to log raw source records. // 创建事务批次结果的过滤JSON表示，如果配置不记录原始源记录，则过滤掉原始记录数据
   *
   * @param batchResult the transaction batch result to convert to JSON // 参数：需要转换为JSON的事务批次结果对象
   * @return a JsonNode representing the filtered transaction batch result // 返回值：表示过滤后的事务批次结果的JsonNode对象
   */
  protected JsonNode createFilteredTransactionBatchLogJsonNode( // 创建过滤后的事务批次日志JSON节点的方法，用于根据配置敏感地处理日志内容
      ImportTransactionBatchResult batchResult) { // 参数：事务批次结果对象

    // If the batch result does not contain any records, return the batch result as is // 如果批次结果不包含任何记录，直接返回批次结果的JSON表示
    if (batchResult.getRecords() == null) { // 检查批次结果中的记录列表是否为null
      return OBJECT_MAPPER.valueToTree(batchResult); // 直接将批次结果转换为JSON节点返回，无需过滤
    } // 条件判断结束

    // Create a new list to store the modified import task results // 创建新的列表来存储修改后的导入任务结果
    List<ImportTaskResult> modifiedRecords = new ArrayList<>(); // 初始化ArrayList，用于存放经过过滤处理的导入任务结果

    // Loop over the records in the batchResult // 遍历批次结果中的所有记录
    for (ImportTaskResult taskResult : batchResult.getRecords()) { // 使用增强for循环遍历批次结果中的每个导入任务结果
      // Create a new ImportTaskResult and not add the raw record yet // 创建新的导入任务结果，暂不添加原始记录（根据配置决定是否添加）
      List<ImportTargetResult> targetResults = // 初始化目标结果列表，根据批次是否成功决定是否更新目标状态
          batchResult.isSuccess() // 判断批次是否成功
              ? taskResult.getTargets() // 如果成功，直接使用原始目标结果列表
              : updateTargetStatusForAbortedTransactionBatch(taskResult.getTargets()); // 如果失败，更新目标状态为中止状态
      ImportTaskResult.ImportTaskResultBuilder builder = // 创建导入任务结果的构建器，使用Builder模式构建对象
          ImportTaskResult.builder() // 获取构建器实例
              .rowNumber(taskResult.getRowNumber()) // 设置行号
              .targets(targetResults) // 设置目标结果列表
              .dataChunkId(taskResult.getDataChunkId()); // 设置数据块ID

      // Adds the raw record if the configuration is set to log raw source data // 如果配置设置为记录原始源数据，则添加原始记录
      if (config.isLogRawSourceRecordsEnabled()) { // 检查配置是否启用原始源数据记录
        builder.rawRecord(taskResult.getRawRecord()); // 如果启用，将原始记录添加到构建器中
      } // 条件判断结束
      ImportTaskResult modifiedTaskResult = builder.build(); // 使用构建器构建修改后的导入任务结果对象

      // Add the modified task result to the list // 将修改后的任务结果添加到列表中
      modifiedRecords.add(modifiedTaskResult); // 将处理后的导入任务结果添加到修改记录列表中
    } // 循环结束

    // Create a new transaction batch result with the modified import task results // 使用修改后的导入任务结果创建新的事务批次结果
    ImportTransactionBatchResult modifiedBatchResult = // 创建修改后的事务批次结果对象
        ImportTransactionBatchResult.builder() // 获取构建器实例
            .dataChunkId(batchResult.getDataChunkId()) // 设置数据块ID
            .transactionBatchId(batchResult.getTransactionBatchId()) // 设置事务批次ID
            .transactionId(batchResult.getTransactionId()) // 设置事务ID
            .records(modifiedRecords) // 设置修改后的记录列表
            .errors(batchResult.getErrors()) // 设置错误信息
            .success(batchResult.isSuccess()) // 设置成功状态
            .build(); // 构建对象

    // Convert the modified batch result to a JsonNode // 将修改后的批次结果转换为JsonNode
    return OBJECT_MAPPER.valueToTree(modifiedBatchResult); // 使用对象映射器将修改后的事务批次结果转换为JSON节点并返回
  } // 方法结束

  /**
   * Safely closes a log writer. If an IOException occurs during closing, it logs the error using
   * the {@link #logError} method. // 安全地关闭日志写入器，如果关闭过程中发生IOException，则使用logError方法记录错误
   *
   * @param logWriter the log writer to close, may be null // 参数：需要关闭的日志写入器，可能为null
   */
  protected void closeLogWriter(LogWriter logWriter) { // 安全关闭日志写入器的方法，处理关闭过程中的异常
    if (logWriter != null) { // 检查日志写入器是否不为null
      try { // 尝试执行关闭操作
        logWriter.close(); // 调用日志写入器的close方法关闭资源
      } catch (IOException e) { // 捕获IO异常
        logError("Failed to close a log writer", e); // 调用抽象方法记录关闭失败错误信息
      } // 异常捕获结束
    } // 条件判断结束
  } // 方法结束

  /**
   * Logs an error message and exception. This method should be implemented by concrete subclasses
   * to define how to log errors. // 记录错误消息和异常，该方法应由具体的子类实现，定义如何记录错误
   *
   * @param errorMessage the error message to log // 参数：需要记录的错误消息
   * @param e the exception that caused the error // 参数：导致错误的异常对象
   */
  protected abstract void logError(String errorMessage, Exception e); // 抽象方法，由子类实现具体的错误日志记录逻辑

  /**
   * Creates a log writer for the specified log file path. // 为指定的日志文件路径创建日志写入器
   *
   * @param logFilePath the path to the log file // 参数：日志文件的路径
   * @return a new log writer // 返回值：新的日志写入器实例
   * @throws IOException if an I/O error occurs while creating the log writer // 异常：创建日志写入器时发生IO错误
   */
  protected LogWriter createLogWriter(String logFilePath) throws IOException { // 创建日志写入器的方法，使用工厂模式创建实例
    return logWriterFactory.createLogWriter(logFilePath); // 调用日志写入器工厂的createLogWriter方法创建并返回日志写入器实例
  } // 方法结束

  /**
   * Notifies all registered listeners that a transaction batch has started. // 通知所有注册的监听器事务批次已开始
   *
   * @param status the status of the transaction batch that has started // 参数：已开始的事务批次的状态对象
   */
  private void notifyTransactionBatchStarted(ImportTransactionBatchStatus status) { // 私有方法，通知所有监听器事务批次开始事件
    for (ImportEventListener listener : listeners) { // 遍历所有注册的事件监听器
      listener.onTransactionBatchStarted(status); // 调用每个监听器的onTransactionBatchStarted方法，传递批次状态
    } // 循环结束
  } // 方法结束

  /**
   * Notifies all registered listeners that a transaction batch has completed. // 通知所有注册的监听器事务批次已完成
   *
   * @param batchResult the result of the completed transaction batch // 参数：已完成的事务批次的结果对象
   */
  private void notifyTransactionBatchCompleted(ImportTransactionBatchResult batchResult) { // 私有方法，通知所有监听器事务批次完成事件
    for (ImportEventListener listener : listeners) { // 遍历所有注册的事件监听器
      listener.onTransactionBatchCompleted(batchResult); // 调用每个监听器的onTransactionBatchCompleted方法，传递批次结果
    } // 循环结束
  } // 方法结束

  /**
   * Updates the status of target results for an aborted transaction batch. For each target with a
   * status of SAVED, changes the status to ABORTED and adds an error message. // 更新中止事务批次的目标结果状态，对于状态为SAVED的每个目标，将状态更改为ABORTED并添加错误消息
   *
   * @param targetResults the list of target results to update // 参数：需要更新的目标结果列表
   * @return the updated list of target results // 返回值：更新后的目标结果列表
   */
  private List<ImportTargetResult> updateTargetStatusForAbortedTransactionBatch( // 私有方法，更新中止事务批次的目标结果状态
      List<ImportTargetResult> targetResults) { // 参数：目标结果列表
    for (int i = 0; i < targetResults.size(); i++) { // 使用索引遍历目标结果列表，以便修改列表元素
      ImportTargetResult target = targetResults.get(i); // 获取当前索引位置的目标结果对象
      if (target.getStatus().equals(ImportTargetResultStatus.SAVED)) { // 检查目标状态是否为SAVED（已保存）
        ImportTargetResult newTarget = // 创建新的目标结果对象，将状态更新为ABORTED（已中止）
            ImportTargetResult.builder() // 获取构建器实例
                .importAction(target.getImportAction()) // 设置导入操作类型
                .status(ImportTargetResultStatus.ABORTED) // 将状态设置为ABORTED
                .importedRecord(target.getImportedRecord()) // 设置导入的记录
                .namespace(target.getNamespace()) // 设置命名空间
                .tableName(target.getTableName()) // 设置表名
                .dataMapped(target.isDataMapped()) // 设置数据映射状态
                .errors(Collections.singletonList(Constants.ABORT_TRANSACTION_STATUS)) // 设置错误列表，包含事务中止状态常量
                .build(); // 构建新的目标结果对象
        targetResults.set(i, newTarget); // 用新的目标结果对象替换列表中的旧对象
      } // 条件判断结束
    } // 循环结束
    return targetResults; // 返回更新后的目标结果列表
  } // 方法结束
} // 类结束