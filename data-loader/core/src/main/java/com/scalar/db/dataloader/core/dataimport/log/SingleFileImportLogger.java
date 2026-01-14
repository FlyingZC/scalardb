package com.scalar.db.dataloader.core.dataimport.log;

import com.fasterxml.jackson.databind.JsonNode;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunkStatus;
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriter;
import com.scalar.db.dataloader.core.dataimport.log.writer.LogWriterFactory;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResult;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResultStatus;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult;
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchResult;
import java.io.IOException;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An implementation of {@link AbstractImportLogger} that uses a single file for each log type. // AbstractImportLogger的单文件实现，为每种日志类型使用单一文件进行记录
 * Unlike {@link SplitByDataChunkImportLogger}, this logger creates only three log files: one for // 与SplitByDataChunkImportLogger不同，此日志记录器仅创建三个日志文件：一个用于
 * successful operations, one for failed operations, and one for summary information, regardless of // 成功操作，一个用于失败操作，一个用于摘要信息，无论处理的数据块数量多少
 * the number of data chunks processed.
 *
 * <p>The log files are named as follows: // 日志文件命名规则如下：
 *
 * <ul>
 *   <li>success.json - Records of successful import operations // success.json - 成功导入操作的记录
 *   <li>failure.json - Records of failed import operations // failure.json - 失败导入操作的记录
 *   <li>summary.log - Summary information for all data chunks // summary.log - 所有数据块的摘要信息
 * </ul>
 */
@ThreadSafe // 标记此类为线程安全的，允许多个线程并发访问
public class SingleFileImportLogger extends AbstractImportLogger { // 单文件导入日志记录器，继承自AbstractImportLogger基类

  /**
   * Name format for the file where the summary of the import process will be logged. This file // 导入过程摘要日志文件的名称格式，该文件通常包含整体统计信息和导入的高级状态
   * typically includes overall statistics and a high-level status of the import.
   */
  protected static final String SUMMARY_LOG_FILE_NAME = "summary.log"; // 摘要日志文件名常量，用于记录导入过程的总体摘要信息

  /** Name format for the file where successfully imported records will be logged in JSON format. */ // 成功导入记录的JSON格式日志文件名常量
  protected static final String SUCCESS_LOG_FILE_NAME = "success.json"; // 成功日志文件名常量，用于记录成功导入的数据记录

  /**
   * Name format for the file where failed import records will be logged in JSON format, typically // 失败导入记录的JSON格式日志文件名常量，通常包含错误详情或失败原因
   * along with error details or reasons for failure.
   */
  protected static final String FAILURE_LOG_FILE_NAME = "failure.json"; // 失败日志文件名常量，用于记录导入失败的数据记录及错误信息

  private static final Logger logger = LoggerFactory.getLogger(SingleFileImportLogger.class); // SLF4J日志记录器，用于记录日志记录器自身的运行时信息和错误
  private volatile LogWriter summaryLogWriter; // 摘要日志写入器，使用volatile确保多线程可见性，延迟初始化
  private final LogWriter successLogWriter; // 成功日志写入器，在构造函数中初始化，用于记录成功的导入操作
  private final LogWriter failureLogWriter; // 失败日志写入器，在构造函数中初始化，用于记录失败的导入操作

  /**
   * Creates a new instance of SingleFileImportLogger. Initializes the success and failure log // 创建SingleFileImportLogger的新实例，初始化成功和失败日志写入器
   * writers immediately. The summary log writer is created on demand when the first data chunk is // 立即初始化成功和失败日志写入器，摘要日志写入器在第一个数据块完成时按需创建
   * completed.
   *
   * @param config the configuration for the logger // 日志记录器的配置对象，包含日志目录路径等配置信息
   * @param logWriterFactory the factory to create log writers // 日志写入器工厂，用于创建具体的日志写入器实例
   * @throws IOException if an I/O error occurs while creating the log writers // 如果创建日志写入器时发生I/O错误则抛出异常
   */
  public SingleFileImportLogger(ImportLoggerConfig config, LogWriterFactory logWriterFactory) // 构造函数，接收配置和工厂对象，初始化日志写入器
      throws IOException {
    super(config, logWriterFactory); // 调用父类AbstractImportLogger的构造函数，传递配置和工厂对象
    successLogWriter = createLogWriter(config.getLogDirectoryPath() + SUCCESS_LOG_FILE_NAME); // 创建并初始化成功日志写入器，日志文件位于配置的日志目录下
    failureLogWriter = createLogWriter(config.getLogDirectoryPath() + FAILURE_LOG_FILE_NAME); // 创建并初始化失败日志写入器，日志文件位于配置的日志目录下
  }

  /**
   * Called when an import task is completed. Writes the task result details to the appropriate log // 当导入任务完成时调用，根据配置将任务结果详情写入相应的日志文件
   * files based on the configuration.
   *
   * @param taskResult the result of the completed import task // 已完成的导入任务的结果对象，包含所有导入目标的执行状态
   */
  @Override // 重写父类AbstractImportLogger的方法
  public void onTaskComplete(ImportTaskResult taskResult) { // 导入任务完成回调方法，处理任务完成后的日志记录
    try { // 尝试执行日志写入操作
      writeImportTaskResultDetailToLogs(taskResult); // 将导入任务的详细结果写入到相应的日志文件中
    } catch (Exception e) { // 捕获所有异常，防止日志写入失败影响主流程
      logError("Failed to write success/failure logs", e); // 记录错误日志并抛出运行时异常
    }
  }

  /**
   * Called when a data chunk is completed. Logs the summary of the data chunk to the summary log // 当数据块完成时调用，将数据块的摘要记录到摘要日志文件中
   * file.
   *
   * @param dataChunkStatus the status of the completed data chunk // 已完成数据块的状态对象，包含数据块的处理统计信息
   */
  @Override // 重写父类AbstractImportLogger的方法
  public void onDataChunkCompleted(ImportDataChunkStatus dataChunkStatus) { // 数据块完成回调方法，处理单个数据块完成后的摘要日志记录
    try { // 尝试执行摘要日志写入操作
      logDataChunkSummary(dataChunkStatus); // 将数据块的摘要信息写入到摘要日志文件中
    } catch (IOException e) { // 捕获IO异常，防止日志写入失败影响主流程
      logError("Failed to log the data chunk summary", e); // 记录错误日志并抛出运行时异常
    }
  }

  /** Called when all data chunks are completed. Closes all log writers. */ // 当所有数据块完成时调用，关闭所有日志写入器
  @Override // 重写父类AbstractImportLogger的方法
  public void onAllDataChunksCompleted() { // 所有数据块完成回调方法，执行清理操作
    closeAllLogWriters(); // 关闭所有日志写入器，释放文件资源
  }

  /**
   * Logs a transaction batch result to the appropriate log file based on its success status. // 根据事务批次的成功状态，将其记录到相应的日志文件中
   *
   * @param batchResult the transaction batch result to log // 需要记录的事务批次结果对象，包含批次执行的状态和结果
   */
  @Override // 重写父类AbstractImportLogger的受保护方法
  protected void logTransactionBatch(ImportTransactionBatchResult batchResult) { // 记录事务批次结果的方法，根据成功或失败选择日志文件
    try { // 尝试执行日志写入操作
      LogWriter logWriter = getLogWriterForTransactionBatch(batchResult); // 根据批次结果获取相应的日志写入器（成功或失败）
      JsonNode jsonNode = createFilteredTransactionBatchLogJsonNode(batchResult); // 创建过滤后的事务批次日志JSON节点，只包含必要信息
      writeToLogWriter(logWriter, jsonNode); // 将JSON节点写入到指定的日志写入器中
    } catch (IOException e) { // 捕获IO异常，防止日志写入失败影响主流程
      logError("Failed to write a transaction batch record to the log file", e); // 记录错误日志并抛出运行时异常
    }
  }

  /**
   * Logs an error message with an exception to the logger. // 记录错误消息和异常到日志记录器中
   *
   * @param errorMessage the error message to log // 需要记录的错误消息字符串
   * @param exception the exception associated with the error // 与错误关联的异常对象
   */
  @Override // 重写父类AbstractImportLogger的受保护方法
  protected void logError(String errorMessage, Exception exception) { // 记录错误的方法，将错误消息和异常信息输出到日志
    logger.error(errorMessage, exception); // 使用SLF4J记录器输出ERROR级别的日志消息和异常堆栈
    throw new RuntimeException(errorMessage, exception); // 抛出运行时异常，将错误传播给调用方
  }

  /**
   * Logs the summary of a data chunk to the summary log file. Creates the summary log writer if it // 将数据块的摘要记录到摘要日志文件中，如果摘要日志写入器不存在则创建它
   * doesn't exist yet.
   *
   * @param dataChunkStatus the status of the data chunk to log // 需要记录摘要的数据块状态对象
   * @throws IOException if an I/O error occurs while writing to the log // 如果写入日志时发生I/O错误则抛出异常
   */
  private void logDataChunkSummary(ImportDataChunkStatus dataChunkStatus) throws IOException { // 记录数据块摘要的私有方法
    ensureSummaryLogWriterInitialized(); // 确保摘要日志写入器已经初始化（延迟初始化）
    writeImportDataChunkSummary(dataChunkStatus, summaryLogWriter); // 将数据块摘要写入到摘要日志写入器中
  }

  /**
   * Ensures that the summary log writer is initialized in a thread-safe manner. // 以线程安全的方式确保摘要日志写入器已初始化
   *
   * @throws IOException if an error occurs while creating the log writer // 如果创建日志写入器时发生错误则抛出异常
   */
  private void ensureSummaryLogWriterInitialized() throws IOException { // 确保摘要日志写入器初始化的私有方法，使用双重检查锁定
    if (summaryLogWriter == null) { // 第一次检查，如果摘要日志写入器为空则进入同步块
      synchronized (this) { // 使用当前对象作为锁，保证线程安全
        if (summaryLogWriter == null) { // 第二次检查，防止多个线程同时通过第一次检查后重复创建
          summaryLogWriter = createLogWriter(config.getLogDirectoryPath() + SUMMARY_LOG_FILE_NAME); // 创建摘要日志写入器，文件路径由配置和文件名组成
        }
      }
    }
  }

  /**
   * Writes the summary of a data chunk to the specified log writer. // 将数据块的摘要写入到指定的日志写入器中
   *
   * @param dataChunkStatus the status of the data chunk to log // 需要记录的数据块状态对象
   * @param logWriter the log writer to write to // 目标日志写入器对象
   * @throws IOException if an I/O error occurs while writing to the log // 如果写入日志时发生I/O错误则抛出异常
   */
  private void writeImportDataChunkSummary( // 写入导入数据块摘要的私有方法
      ImportDataChunkStatus dataChunkStatus, LogWriter logWriter) throws IOException { // 接收数据块状态和日志写入器作为参数
    JsonNode jsonNode = OBJECT_MAPPER.valueToTree(dataChunkStatus); // 使用Jackson ObjectMapper将数据块状态对象转换为JSON节点
    writeToLogWriter(logWriter, jsonNode); // 将JSON节点写入到指定的日志写入器中
  }

  /**
   * Gets the appropriate log writer for a transaction batch based on its success status. If the log // 根据事务批次的成功状态获取相应的日志写入器，如果日志写入器不存在则创建
   * writer doesn't exist yet, it will be created.
   *
   * @param batchResult the transaction batch result // 事务批次结果对象，用于判断成功或失败
   * @return the log writer for the batch // 返回适合该批次的日志写入器（成功或失败日志写入器）
   * @throws IOException if an I/O error occurs while creating a new log writer // 如果创建新的日志写入器时发生I/O错误则抛出异常
   */
  private LogWriter getLogWriterForTransactionBatch(ImportTransactionBatchResult batchResult) // 获取事务批次对应日志写入器的私有方法
      throws IOException {
    return batchResult.isSuccess() ? successLogWriter : failureLogWriter; // 根据批次成功状态返回成功日志写入器或失败日志写入器
  }

  /**
   * Writes the details of an import task result to the appropriate log files. Successful targets // 将导入任务结果的详情写入到相应的日志文件中，成功的导入目标写入成功日志，失败的写入失败日志
   * are written to success logs and failed targets to failure logs. The method is synchronized on // 方法在各自的日志写入器上同步以确保线程安全
   * the respective log writers to ensure thread safety.
   *
   * @param importTaskResult the result of the import task to log // 需要记录的导入任务结果对象
   * @throws IOException if an I/O error occurs while writing to the logs // 如果写入日志时发生I/O错误则抛出异常
   */
  private void writeImportTaskResultDetailToLogs(ImportTaskResult importTaskResult) // 将导入任务结果详情写入日志的私有方法
      throws IOException {
    for (ImportTargetResult target : importTaskResult.getTargets()) { // 遍历导入任务结果中的所有导入目标
      if (config.isLogSuccessRecordsEnabled() // 检查是否启用了成功记录日志配置
          && target.getStatus().equals(ImportTargetResultStatus.SAVED)) { // 并且当前导入目标状态为已保存（成功）

        writeToLogWriter(successLogWriter, OBJECT_MAPPER.valueToTree(target)); // 将成功的导入目标转换为JSON并写入成功日志写入器
      } else if (!target.getStatus().equals(ImportTargetResultStatus.SAVED)) { // 如果导入目标状态不是已保存（即失败或未处理）
        writeToLogWriter(failureLogWriter, OBJECT_MAPPER.valueToTree(target)); // 将失败的导入目标转换为JSON并写入失败日志写入器
      }
    }
  }

  /**
   * Writes a JSON node to a log writer and flushes the writer. // 将JSON节点写入到日志写入器并刷新写入器
   *
   * @param logWriter the log writer to write to // 目标日志写入器对象
   * @param jsonNode the JSON node to write // 需要写入的JSON节点对象
   * @throws IOException if an I/O error occurs while writing // 如果写入时发生I/O错误则抛出异常
   */
  private void writeToLogWriter(LogWriter logWriter, JsonNode jsonNode) throws IOException { // 向日志写入器写入JSON节点的私有方法
    logWriter.write(jsonNode); // 调用日志写入器的write方法，将JSON节点写入到日志文件中
  }

  /**
   * Closes all log writers and sets them to null. This method is called when all data chunks have // 关闭所有日志写入器并将它们设置为null，当所有数据块完成时调用此方法
   * been completed.
   */
  private void closeAllLogWriters() { // 关闭所有日志写入器的私有方法
    synchronized (this) { // 使用当前对象作为锁，确保线程安全
      closeLogWriter(summaryLogWriter); // 关闭摘要日志写入器
      closeLogWriter(successLogWriter); // 关闭成功日志写入器
      closeLogWriter(failureLogWriter); // 关闭失败日志写入器
    }
  }
}