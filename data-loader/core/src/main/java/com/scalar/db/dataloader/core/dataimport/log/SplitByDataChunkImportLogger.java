package com.scalar.db.dataloader.core.dataimport.log;

import com.fasterxml.jackson.databind.JsonNode;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunkStatus;
import com.scalar.db.dataloader.core.dataimport.log.writer.LogFileType;
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriter;
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriterFactory;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResult;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResultStatus;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult;
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchResult;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An implementation of {@link AbstractImportLogger} that creates separate log files for each data
 * chunk. This logger maintains separate log writers for success, failure, and summary logs for each
 * data chunk, allowing for better organization and easier tracking of import operations by data
 * chunk.
 *
 * <p>The log files are named using the following formats:
 *
 * <ul>
 *   <li>Success logs: data_chunk_[id]_success.json
 *   <li>Failure logs: data_chunk_[id]_failure.json
 *   <li>Summary logs: data_chunk_[id]_summary.json
 * </ul>
 *
 * <p>Log writers are created on demand and closed when their corresponding data chunk is completed.
 */
@ThreadSafe // 标记此类为线程安全的，允许多线程并发调用其方法而无需外部同步
public class SplitByDataChunkImportLogger extends AbstractImportLogger { // 按数据分块拆分的导入日志记录器类，为每个数据块创建独立的日志文件（成功日志、失败日志和摘要日志），实现AbstractImportLogger抽象类

  /**
   * Name format for the file where the summary of the import process will be logged. This file
   * typically includes overall statistics and a high-level status of the import.
   */
  protected static final String SUMMARY_LOG_FILE_NAME_FORMAT = "data_chunk_%s_summary.json"; // 摘要日志文件的命名格式，使用数据块ID作为占位符，记录数据块导入的整体统计信息和状态
  /**
   * Name format for the file where failed import records will be logged in JSON format, typically
   * along with error details or reasons for failure.
   */
  protected static final String FAILURE_LOG_FILE_NAME_FORMAT = "data_chunk_%s_failure.json"; // 失败日志文件的命名格式，使用数据块ID作为占位符，记录导入失败的记录及其错误详情
  /** Name format for the file where successfully imported records will be logged in JSON format. */
  protected static final String SUCCESS_LOG_FILE_NAME_FORMAT = "data_chunk_%s_success.json"; // 成功日志文件的命名格式，使用数据块ID作为占位符，记录成功导入的记录

  private static final Logger logger = LoggerFactory.getLogger(SplitByDataChunkImportLogger.class); // SLF4J日志记录器实例，用于记录运行时错误和异常信息
  private final Map<Integer, LogWriter> summaryLogWriters = new ConcurrentHashMap<>(); // 摘要日志写入器映射表，键为数据块ID，值为对应的LogWriter实例，使用ConcurrentHashMap保证线程安全
  private final Map<Integer, LogWriter> successLogWriters = new ConcurrentHashMap<>(); // 成功日志写入器映射表，键为数据块ID，值为对应的LogWriter实例，使用ConcurrentHashMap保证线程安全
  private final Map<Integer, LogWriter> failureLogWriters = new ConcurrentHashMap<>(); // 失败日志写入器映射表，键为数据块ID，值为对应的LogWriter实例，使用ConcurrentHashMap保证线程安全

  /**
   * Creates a new instance of SplitByDataChunkImportLogger.
   *
   * @param config the configuration for the logger
   * @param logWriterFactory the factory to create log writers
   */
  public SplitByDataChunkImportLogger( // 构造函数，创建按数据块拆分的导入日志记录器实例，接收日志配置和日志写入器工厂作为参数
      ImportLoggerConfig config, LogWriterFactory logWriterFactory) { // 日志配置对象，包含日志目录路径等配置信息；日志写入器工厂，用于创建不同类型的LogWriter实例
    super(config, logWriterFactory); // 调用父类AbstractImportLogger的构造函数，初始化配置和工厂
  }

  /**
   * Called when an import task is completed. Writes the task result details to the appropriate log
   * files based on the configuration.
   *
   * @param taskResult the result of the completed import task
   */
  @Override // 重写父类方法，当导入任务完成时被调用
  public void onTaskComplete(ImportTaskResult taskResult) { // 将导入任务结果详情写入对应的日志文件，成功记录写入成功日志，失败记录写入失败日志
    try { // 尝试执行日志写入操作
      writeImportTaskResultDetailToLogs(taskResult); // 调用私有方法将导入任务结果详情写入日志文件
    } catch (IOException e) { // 捕获IO异常
      logError("Failed to write success/failure logs", e); // 记录错误日志并抛出运行时异常
    }
  }

  /**
   * Writes the details of an import task result to the appropriate log files. Successful targets
   * are written to success logs and failed targets to failure logs.
   *
   * @param importTaskResult the result of the import task to log
   * @throws IOException if an I/O error occurs while writing to the logs
   */
  private void writeImportTaskResultDetailToLogs(ImportTaskResult importTaskResult) // 将导入任务结果详情写入日志文件的私有方法，遍历所有导入目标并根据状态写入对应的日志文件
      throws IOException { // 声明可能抛出IO异常
    for (ImportTargetResult target : importTaskResult.getTargets()) { // 遍历导入任务结果中的所有导入目标
      ImportTargetResultStatus status = target.getStatus(); // 获取当前导入目标的状态
      if (status.equals(ImportTargetResultStatus.SAVED) && config.isLogSuccessRecordsEnabled()) { // 如果目标状态为已保存且配置启用了成功记录日志
        writeLog(target, LogFileType.SUCCESS, importTaskResult.getDataChunkId()); // 将目标记录写入成功日志文件
      } else if (!status.equals(ImportTargetResultStatus.SAVED)) { // 如果目标状态不是已保存（即失败或其他状态）
        writeLog(target, LogFileType.FAILURE, importTaskResult.getDataChunkId()); // 将目标记录写入失败日志文件
      }
    }
  }

  /**
   * Serializes the given {@link ImportTargetResult} to JSON and writes it to a log file
   * corresponding to the provided {@link LogFileType} and data chunk ID.
   *
   * <p>This method ensures thread-safe access to the underlying {@link LogWriter} by synchronizing
   * on the writer instance. It is safe to call concurrently from multiple threads handling the same
   * or different data chunks.
   *
   * @param target the result of processing a single import target to be logged
   * @param logFileType the type of log file to write to (e.g., SUCCESS or FAILURE)
   * @param dataChunkId the ID of the data chunk associated with the log entry
   * @throws IOException if writing or flushing the log fails
   */
  private void writeLog(ImportTargetResult target, LogFileType logFileType, int dataChunkId) // 将单个导入目标结果序列化为JSON并写入指定类型和数据块的日志文件，通过同步LogWriter实例确保线程安全
      throws IOException { // 声明可能抛出IO异常
    JsonNode jsonNode = OBJECT_MAPPER.valueToTree(target); // 使用Jackson的ObjectMapper将ImportTargetResult对象转换为JSON树节点
    LogWriter writer = initializeLogWriterIfNeeded(logFileType, dataChunkId); // 获取或创建指定类型和数据块的日志写入器，如果不存在则创建
    writer.write(jsonNode); // 将JSON节点写入日志文件
  }

  /**
   * Called when a data chunk is completed. Logs the summary of the data chunk and closes the log
   * writers for that data chunk.
   *
   * @param dataChunkStatus the status of the completed data chunk
   */
  @Override // 重写父类方法，当数据块完成时被调用
  public void onDataChunkCompleted(ImportDataChunkStatus dataChunkStatus) { // 记录数据块摘要并关闭该数据块的所有日志写入器
    try { // 尝试执行日志记录和关闭操作
      logDataChunkSummary(dataChunkStatus); // 调用私有方法将数据块摘要写入摘要日志文件
      // Close the split log writers per data chunk if they exist for this data chunk id
      closeLogWritersForDataChunk(dataChunkStatus.getDataChunkId()); // 关闭并移除该数据块的所有日志写入器（成功、失败、摘要）
    } catch (IOException e) { // 捕获IO异常
      logError("Failed to log the data chunk summary", e); // 记录错误日志并抛出运行时异常
    }
  }

  /** Called when all data chunks are completed. Closes all remaining log writers. */
  @Override // 重写父类方法，当所有数据块都完成时被调用
  public void onAllDataChunksCompleted() { // 关闭所有数据块的日志写入器并清空映射表
    closeAllDataChunkLogWriters(); // 调用私有方法关闭所有数据块的日志写入器
  }

  /**
   * Logs a transaction batch result to the appropriate log file based on its success status. The
   * log file is determined by the data chunk ID and whether the batch was successful.
   *
   * @param batchResult the transaction batch result to log
   */
  @Override // 重写父类方法，记录事务批处理结果
  protected void logTransactionBatch(ImportTransactionBatchResult batchResult) { // 根据事务批处理结果的成功状态，将其写入对应数据块的成功或失败日志文件
    LogFileType logFileType = batchResult.isSuccess() ? LogFileType.SUCCESS : LogFileType.FAILURE; // 根据批处理结果是否成功确定日志文件类型
    try { // 尝试执行日志写入操作
      LogWriter logWriter = initializeLogWriterIfNeeded(logFileType, batchResult.getDataChunkId()); // 获取或创建指定类型和数据块的日志写入器
      JsonNode jsonNode = createFilteredTransactionBatchLogJsonNode(batchResult); // 创建过滤后的事务批处理日志JSON节点（继承自父类的方法）
      logWriter.write(jsonNode); // 将JSON节点写入日志文件
    } catch (IOException e) { // 捕获IO异常
      logError("Failed to write a transaction batch record to a split mode log file", e); // 记录错误日志并抛出运行时异常
    }
  }

  /**
   * Logs an error message with an exception to the logger.
   *
   * @param errorMessage the error message to log
   * @param exception the exception associated with the error
   */
  @Override // 重写父类方法，记录错误信息
  protected void logError(String errorMessage, Exception exception) { // 使用SLF4J记录器记录错误消息和异常，并抛出运行时异常
    logger.error(errorMessage, exception); // 使用SLF4J记录器输出错误级别日志
    throw new RuntimeException(errorMessage, exception); // 抛出运行时异常，包含错误消息和原始异常
  }

  /**
   * Logs the summary of a data chunk to a summary log file.
   *
   * @param dataChunkStatus the status of the data chunk to log
   * @throws IOException if an I/O error occurs while writing to the log
   */
  private void logDataChunkSummary(ImportDataChunkStatus dataChunkStatus) throws IOException { // 将数据块状态摘要写入摘要日志文件，使用try-with-resources确保日志写入器正确关闭
    try (LogWriter logWriter = // 使用try-with-resources语法自动管理LogWriter资源
        initializeLogWriterIfNeeded(LogFileType.SUMMARY, dataChunkStatus.getDataChunkId())) { // 获取或创建摘要类型的日志写入器
      logWriter.write(OBJECT_MAPPER.valueToTree(dataChunkStatus)); // 将数据块状态对象转换为JSON树节点并写入日志文件
      logWriter.flush(); // 刷新日志写入器，确保数据写入磁盘
    }
  }

  /**
   * Closes and removes the log writers for a specific data chunk.
   *
   * @param dataChunkId the ID of the data chunk whose log writers should be closed
   */
  private void closeLogWritersForDataChunk(int dataChunkId) { // 关闭并移除指定数据块的所有日志写入器（成功、失败、摘要）
    closeLogWriter(successLogWriters.remove(dataChunkId)); // 从成功日志写入器映射中移除并关闭该数据块的日志写入器
    closeLogWriter(failureLogWriters.remove(dataChunkId)); // 从失败日志写入器映射中移除并关闭该数据块的日志写入器
    closeLogWriter(summaryLogWriters.remove(dataChunkId)); // 从摘要日志写入器映射中移除并关闭该数据块的日志写入器
  }

  /**
   * Closes all log writers for all data chunks and clears the writer maps. This method is called
   * when all data chunks have been completed.
   */
  private void closeAllDataChunkLogWriters() { // 关闭所有数据块的日志写入器并清空映射表
    summaryLogWriters.values().forEach(this::closeLogWriter); // 遍历并关闭所有摘要日志写入器
    successLogWriters.values().forEach(this::closeLogWriter); // 遍历并关闭所有成功日志写入器
    failureLogWriters.values().forEach(this::closeLogWriter); // 遍历并关闭所有失败日志写入器
    summaryLogWriters.clear(); // 清空摘要日志写入器映射表
    successLogWriters.clear(); // 清空成功日志写入器映射表
    failureLogWriters.clear(); // 清空失败日志写入器映射表
  }

  /**
   * Constructs the log file path based on the batch ID and log file type.
   *
   * @param batchId the ID of the batch (data chunk)
   * @param logFileType the type of log file (SUCCESS, FAILURE, or SUMMARY)
   * @return the full path to the log file
   */
  private String getLogFilePath(long batchId, LogFileType logFileType) { // 根据批处理ID（数据块ID）和日志文件类型构建完整的日志文件路径
    String logfilePath; // 声明日志文件路径变量
    switch (logFileType) { // 根据日志文件类型进行分支处理
      case SUCCESS: // 成功日志类型
        logfilePath = // 构建成功日志文件路径
            config.getLogDirectoryPath() + String.format(SUCCESS_LOG_FILE_NAME_FORMAT, batchId); // 拼接日志目录路径和格式化的文件名
        break; // 跳出switch语句
      case FAILURE: // 失败日志类型
        logfilePath = // 构建失败日志文件路径
            config.getLogDirectoryPath() + String.format(FAILURE_LOG_FILE_NAME_FORMAT, batchId); // 拼接日志目录路径和格式化的文件名
        break; // 跳出switch语句
      case SUMMARY: // 摘要日志类型
        logfilePath = // 构建摘要日志文件路径
            config.getLogDirectoryPath() + String.format(SUMMARY_LOG_FILE_NAME_FORMAT, batchId); // 拼接日志目录路径和格式化的文件名
        break; // 跳出switch语句
      default: // 默认情况（理论上不应该执行）
        logfilePath = ""; // 设置空字符串
    }
    return logfilePath; // 返回构建的日志文件路径
  }

  /**
   * Gets or creates a log writer for the specified log file type and data chunk ID. If a log writer
   * for the specified type and data chunk doesn't exist, it will be created.
   *
   * @param logFileType the type of log file
   * @param dataChunkId the ID of the data chunk
   * @return the log writer for the specified type and data chunk
   * @throws IOException if an I/O error occurs while creating a new log writer
   */
  private LogWriter initializeLogWriterIfNeeded(LogFileType logFileType, int dataChunkId) // 获取或创建指定类型和数据块的日志写入器，使用computeIfAbsent实现懒加载，确保线程安全
      throws IOException { // 声明可能抛出IO异常
    Map<Integer, LogWriter> logWriters = getLogWriters(logFileType); // 获取指定类型的日志写入器映射表
    try { // 尝试执行获取或创建操作
      return logWriters.computeIfAbsent( // 使用ConcurrentHashMap的computeIfAbsent方法，如果key不存在则创建新值
          dataChunkId, // 数据块ID作为映射表的键
          id -> { // Lambda表达式，用于创建新的日志写入器
            try { // 尝试创建日志写入器
              return createLogWriter(logFileType, id); // 调用私有方法创建日志写入器
            } catch (IOException e) { // 捕获IO异常
              throw new UncheckedIOException(e); // 将检查型异常包装为非检查型异常
            }
          });
    } catch (UncheckedIOException e) { // 捕获非检查型IO异常
      throw e.getCause(); // 重新抛出原始的IO异常
    }
  }

  /**
   * Creates a new log writer for the specified log file type and data chunk ID.
   *
   * @param logFileType the type of log file
   * @param dataChunkId the ID of the data chunk
   * @return a new log writer
   * @throws IOException if an I/O error occurs while creating the log writer
   */
  private LogWriter createLogWriter(LogFileType logFileType, int dataChunkId) throws IOException { // 创建新的日志写入器实例，根据日志文件类型和数据块ID构建文件路径
    String logFilePath = getLogFilePath(dataChunkId, logFileType); // 获取日志文件的完整路径
    return createLogWriter(logFilePath); // 调用父类方法创建日志写入器
  }

  /**
   * Gets the appropriate map of log writers for the specified log file type.
   *
   * @param logFileType the type of log file
   * @return the map of log writers for the specified type
   */
  private Map<Integer, LogWriter> getLogWriters(LogFileType logFileType) { // 根据日志文件类型获取对应的日志写入器映射表
    Map<Integer, LogWriter> logWriterMap; // 声明日志写入器映射表变量
    switch (logFileType) { // 根据日志文件类型进行分支处理
      case SUCCESS: // 成功日志类型
        logWriterMap = successLogWriters; // 返回成功日志写入器映射表
        break; // 跳出switch语句
      case FAILURE: // 失败日志类型
        logWriterMap = failureLogWriters; // 返回失败日志写入器映射表
        break; // 跳出switch语句
      case SUMMARY: // 摘要日志类型
        logWriterMap = summaryLogWriters; // 返回摘要日志写入器映射表
        break; // 跳出switch语句
      default: // 默认情况（理论上不应该执行）
        throw new AssertionError(); // 抛出断言错误，表示代码逻辑错误
    }
    return logWriterMap; // 返回对应的日志写入器映射表
  }
}