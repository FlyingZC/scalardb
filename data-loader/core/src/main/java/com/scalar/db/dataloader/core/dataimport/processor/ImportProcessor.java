package com.scalar.db.dataloader.core.dataimport.processor;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.TransactionMode;
import com.scalar.db.dataloader.core.dataimport.ImportEventListener;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunk;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunkStatus;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunkStatusState;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportRow;
import com.scalar.db.dataloader.core.dataimport.task.ImportStorageTask;
import com.scalar.db.dataloader.core.dataimport.task.ImportTaskParams;
import com.scalar.db.dataloader.core.dataimport.task.ImportTransactionalTask;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResultStatus;
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult;
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatch;
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchResult;
import com.scalar.db.dataloader.core.dataimport.transactionbatch.ImportTransactionBatchStatus;
import com.scalar.db.exception.transaction.TransactionException;
import java.io.BufferedReader;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Phaser;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An abstract class that handles the processing of data imports into ScalarDB. This processor
 * supports both transactional and non-transactional (storage) modes and provides event notification
 * capabilities for monitoring the import process.
 */
@SuppressWarnings({"SameNameButDifferent", "FutureReturnValueIgnored"})
@RequiredArgsConstructor
public abstract class ImportProcessor { // 抽象导入处理器基类，负责将数据批量导入到ScalarDB，支持事务和非事务两种模式，提供事件监听机制以监控导入过程

  final ImportProcessorParams params; // 导入处理器参数对象，包含导入配置、事务管理器、DAO等核心组件
  private static final Logger logger = LoggerFactory.getLogger(ImportProcessor.class); // 日志记录器，用于记录处理器运行过程中的关键信息和错误
  private final List<ImportEventListener> listeners = new ArrayList<>(); // 导入事件监听器列表，用于在导入过程的关键节点通知外部监听器

  /**
   * Processes the source data from the given import file.
   *
   * <p>This method reads data from the provided {@link BufferedReader}, processes it in chunks, and
   * batches transactions according to the specified sizes. The processing can be done in either
   * single CRUD or consensus commit mode, depending on the configured {@link TransactionMode}.
   *
   * @param dataChunkSize the number of records to include in each data chunk for parallel
   *     processing
   * @param transactionBatchSize the number of records to group together in a single transaction
   *     (only used in consensus commit mode)
   * @param reader the {@link BufferedReader} used to read the source file
   */
  public void process(int dataChunkSize, int transactionBatchSize, BufferedReader reader) { // 主处理方法，从源文件读取数据并按数据块和事务批次进行并行处理，支持单CRUD和共识提交两种事务模式
    ExecutorService dataChunkReaderExecutor = Executors.newSingleThreadExecutor(); // 数据块读取线程池，使用单线程执行器负责从文件读取数据块
    ExecutorService dataChunkProcessorExecutor =
        Executors.newFixedThreadPool(params.getImportOptions().getMaxThreads()); // 数据块处理线程池，使用固定大小线程池并行处理数据块，线程数由配置的最大线程数决定
    BlockingQueue<ImportDataChunk> dataChunkQueue =
        new LinkedBlockingQueue<>(params.getImportOptions().getDataChunkQueueSize()); // 数据块阻塞队列，用于在读取线程和处理线程之间传递数据块，容量由配置的数据块队列大小决定

    // Semaphore controls concurrent task submissions, small buffer to be two times of threads
    Semaphore taskSemaphore = new Semaphore(params.getImportOptions().getMaxThreads() * 2); // 信号量控制并发任务提交数量，缓冲区大小设置为线程数的两倍以避免任务积压
    // Phaser tracks task completion (start with 1 for the main thread)
    Phaser phaser = new Phaser(1); // 阶段同步器，用于跟踪所有任务的完成状态，初始注册数为1代表主线程

    try {
      CompletableFuture<Void> readerFuture =
          CompletableFuture.runAsync(
              () -> readDataChunks(reader, dataChunkSize, dataChunkQueue), dataChunkReaderExecutor); // 异步读取数据块任务，在读取线程池中执行，将读取的数据块放入队列

      while (!(dataChunkQueue.isEmpty() && readerFuture.isDone())) { // 循环处理直到队列为空且读取任务完成
        ImportDataChunk dataChunk = dataChunkQueue.poll(100, TimeUnit.MILLISECONDS); // 从队列中轮询获取数据块，超时时间为100毫秒
        if (dataChunk != null) { // 如果成功获取到数据块
          // Acquire semaphore permit (blocks if no permits available)
          taskSemaphore.acquire(); // 获取信号量许可，如果许可不足则阻塞，控制并发任务数量
          // Register with phaser before submitting
          phaser.register(); // 在提交任务前向阶段同步器注册，增加需要等待的任务数

          dataChunkProcessorExecutor.submit(
              () -> { // 提交数据处理任务到处理线程池
                try {
                  processDataChunk(dataChunk, transactionBatchSize); // 处理数据块，根据事务模式执行不同的处理逻辑
                } finally { // 无论成功或失败都执行清理操作
                  // Always release semaphore and arrive at phaser
                  taskSemaphore.release(); // 释放信号量许可，允许其他任务提交
                  phaser.arriveAndDeregister(); // 通知阶段同步器任务完成并注销注册
                }
              });
        }
      }

      readerFuture.join(); // 等待读取任务完成
      // Wait for all tasks to complete
      phaser.arriveAndAwaitAdvance(); // 等待所有注册的任务完成，确保所有数据处理任务都执行完毕
    } catch (InterruptedException e) { // 捕获线程中断异常
      Thread.currentThread().interrupt(); // 恢复线程中断状态
      throw new RuntimeException(
          DataLoaderError.DATA_CHUNK_PROCESS_FAILED.buildMessage(e.getMessage()), e); // 抛出运行时异常，包装数据块处理失败的错误信息
    } finally { // 无论成功或失败都执行清理操作
      shutdownExecutorGracefully(dataChunkReaderExecutor); // 优雅关闭读取线程池
      shutdownExecutorGracefully(dataChunkProcessorExecutor); // 优雅关闭处理线程池
      notifyAllDataChunksCompleted(); // 通知所有监听器所有数据块处理已完成
    }
  }

  /**
   * Shuts down the given `ExecutorService` gracefully. This method attempts to cleanly shut down
   * the executor by first invoking `shutdown` and waiting for termination for up to 60 seconds. If
   * the executor does not terminate within this time, it forces a shutdown using `shutdownNow`. If
   * interrupted, it forces a shutdown and interrupts the current thread.
   *
   * @param es the `ExecutorService` to be shut down gracefully
   */
  private void shutdownExecutorGracefully(ExecutorService es) { // 优雅关闭线程池的方法，先尝试正常关闭，超时后强制关闭
    es.shutdown(); // 启动线程池的有序关闭，不再接受新任务
    try {
      if (!es.awaitTermination(60, TimeUnit.SECONDS)) { // 等待60秒让已提交的任务完成
        es.shutdownNow(); // 如果超时仍未终止，强制关闭线程池，中断正在执行的任务
      }
    } catch (InterruptedException e) { // 捕获等待过程中的中断异常
      es.shutdownNow(); // 强制关闭线程池
      Thread.currentThread().interrupt(); // 恢复线程中断状态
    }
  }

  /**
   * Reads and processes data in chunks from the provided reader.
   *
   * <p>This method should be implemented by each processor to handle the specific format of the
   * input data. It reads data from the reader, converts it to the appropriate format, and enqueues
   * it for processing.
   *
   * @param reader the BufferedReader containing the data
   * @param dataChunkSize the number of rows to include in each chunk
   * @param dataChunkQueue the queue where data chunks are placed for processing
   * @throws RuntimeException if there are errors reading the file or if interrupted
   */
  protected abstract void readDataChunks(
      BufferedReader reader, int dataChunkSize, BlockingQueue<ImportDataChunk> dataChunkQueue); // 抽象方法，由子类实现，负责从BufferedReader读取数据并按指定大小分割成数据块放入队列

  /**
   * Add import event listener to listener list
   *
   * @param listener import event listener
   */
  public void addListener(ImportEventListener listener) { // 添加导入事件监听器到监听器列表
    listeners.add(listener); // 将监听器添加到列表中，以便在导入过程的关键事件发生时通知
  }

  /**
   * Remove import event listener from listener list
   *
   * @param listener import event listener
   */
  public void removeListener(ImportEventListener listener) { // 从监听器列表中移除导入事件监听器
    listeners.remove(listener); // 从列表中移除指定的监听器
  }

  /**
   * Notify once a single CRUD task is completed
   *
   * @param result task result object
   */
  protected void notifySingleCrudRecordCompleted(ImportTaskResult result) { // 通知所有监听器单条CRUD记录处理完成
    // Add data to summary, success logs with/without raw data
    for (ImportEventListener listener : listeners) { // 遍历所有注册的监听器
      listener.onTaskComplete(result); // 调用每个监听器的任务完成回调方法，传递任务结果
    }
  }

  /**
   * Notify once the data chunk process is started
   *
   * @param status data chunk status object
   */
  protected void notifyDataChunkStarted(ImportDataChunkStatus status) { // 通知所有监听器数据块处理开始
    for (ImportEventListener listener : listeners) { // 遍历所有注册的监听器
      listener.onDataChunkStarted(status); // 调用每个监听器的数据块开始回调方法，传递数据块状态
    }
  }

  /**
   * Notify once the data chunk process is completed
   *
   * @param status data chunk status object
   */
  protected void notifyDataChunkCompleted(ImportDataChunkStatus status) { // 通知所有监听器数据块处理完成
    for (ImportEventListener listener : listeners) { // 遍历所有注册的监听器
      listener.onDataChunkCompleted(status); // 调用每个监听器的数据块完成回调方法，传递数据块状态
    }
  }

  /**
   * Notify once the import transaction batch is started
   *
   * @param batchStatus import transaction batch status object
   */
  protected void notifyTransactionBatchStarted(ImportTransactionBatchStatus batchStatus) { // 通知所有监听器事务批次处理开始
    for (ImportEventListener listener : listeners) { // 遍历所有注册的监听器
      listener.onTransactionBatchStarted(batchStatus); // 调用每个监听器的事务批次开始回调方法，传递事务批次状态
    }
  }

  /**
   * Notify once the import transaction batch is completed
   *
   * @param batchResult import transaction batch result object
   */
  protected void notifyTransactionBatchCompleted(ImportTransactionBatchResult batchResult) { // 通知所有监听器事务批次处理完成
    for (ImportEventListener listener : listeners) { // 遍历所有注册的监听器
      listener.onTransactionBatchCompleted(batchResult); // 调用每个监听器的事务批次完成回调方法，传递事务批次结果
    }
  }

  /** Notify when all data chunks processes are completed */
  protected void notifyAllDataChunksCompleted() { // 通知所有监听器所有数据块处理已完成
    for (ImportEventListener listener : listeners) { // 遍历所有注册的监听器
      listener.onAllDataChunksCompleted(); // 调用每个监听器的全部完成回调方法
    }
  }

  /**
   * Splits a data chunk into smaller transaction batches for processing. This method is used in
   * transaction mode to group records together for atomic processing.
   *
   * @param dataChunk the data chunk to split into batches
   * @param batchSize the maximum number of records per transaction batch
   * @return a list of {@link ImportTransactionBatch} objects representing the split batches
   */
  private List<ImportTransactionBatch> splitIntoTransactionBatches(
      ImportDataChunk dataChunk, int batchSize) { // 将数据块分割成多个事务批次，每个批次包含指定数量的记录，用于事务模式下的原子性处理
    List<ImportTransactionBatch> transactionBatches = new ArrayList<>(); // 创建事务批次列表，用于存储分割后的事务批次
    AtomicInteger transactionBatchIdCounter = new AtomicInteger(0); // 原子整数计数器，用于生成唯一的事务批次ID

    List<ImportRow> importRows = dataChunk.getSourceData(); // 获取数据块中的所有导入行数据
    for (int i = 0; i < importRows.size(); i += batchSize) { // 按批次大小遍历导入行列表
      int endIndex = Math.min(i + batchSize, importRows.size()); // 计算当前批次的结束索引，确保不超出列表范围
      List<ImportRow> transactionBatchData = importRows.subList(i, endIndex); // 获取当前批次的数据子列表
      int transactionBatchId = transactionBatchIdCounter.getAndIncrement(); // 获取并递增事务批次ID
      ImportTransactionBatch transactionBatch =
          ImportTransactionBatch.builder() // 构建事务批次对象
              .transactionBatchId(transactionBatchId) // 设置事务批次ID
              .sourceData(transactionBatchData) // 设置批次源数据
              .build(); // 完成构建
      transactionBatches.add(transactionBatch); // 将构建的事务批次添加到列表中
    }
    return transactionBatches; // 返回分割后的所有事务批次列表
  }

  /**
   * Processes a single transaction batch within a data chunk. Creates a new transaction, processes
   * all records in the batch, and commits or aborts the transaction based on the success of all
   * operations.
   *
   * @param dataChunkId the parent data chunk id of the chunk containing this batch
   * @param transactionBatch the batch of records to process in a single transaction
   * @return an {@link ImportTransactionBatchResult} containing the processing results and any
   *     errors
   */
  private ImportTransactionBatchResult processTransactionBatch(
      int dataChunkId, ImportTransactionBatch transactionBatch) { // 处理单个事务批次，创建事务、处理批次中的所有记录，根据处理结果决定提交或回滚事务
    ImportTransactionBatchStatus status =
        ImportTransactionBatchStatus.builder() // 构建事务批次状态对象
            .dataChunkId(dataChunkId) // 设置所属数据块ID
            .transactionBatchId(transactionBatch.getTransactionBatchId()) // 设置事务批次ID
            .build(); // 完成构建
    notifyTransactionBatchStarted(status); // 通知监听器事务批次处理开始
    List<ImportTaskResult> importRecordResult = new ArrayList<>(); // 创建任务结果列表，用于存储批次中每条记录的处理结果
    boolean isSuccess; // 标记事务批次是否成功
    String error = ""; // 错误信息字符串
    DistributedTransaction transaction = null; // 分布式事务对象，初始化为null
    try {
      // Create the ScalarDB transaction
      transaction = params.getDistributedTransactionManager().start(); // 启动一个新的ScalarDB分布式事务

      // Loop over the transaction batch and process each record
      for (ImportRow importRow : transactionBatch.getSourceData()) { // 遍历事务批次中的每条导入行
        ImportTaskParams taskParams =
            ImportTaskParams.builder() // 构建任务参数对象
                .sourceRecord(importRow.getSourceData()) // 设置源记录数据
                .dataChunkId(dataChunkId) // 设置数据块ID
                .rowNumber(importRow.getRowNumber()) // 设置行号
                .importOptions(params.getImportOptions()) // 设置导入选项
                .tableColumnDataTypes(params.getTableColumnDataTypes()) // 设置表列数据类型
                .tableMetadataByTableName(params.getTableMetadataByTableName()) // 设置表元数据映射
                .dao(params.getDao()) // 设置数据访问对象
                .build(); // 完成构建
        importRecordResult.add(new ImportTransactionalTask(taskParams, transaction).execute()); // 创建事务任务并执行，将结果添加到结果列表
      }
      isSuccess =
          importRecordResult.stream() // 检查所有任务结果是否都成功
              .allMatch(
                  importTaskResult ->
                      importTaskResult.getTargets().stream() // 检查每个任务的所有目标结果
                          .allMatch(
                              targetResult ->
                                  targetResult.getStatus().equals(ImportTargetResultStatus.SAVED))); // 确认所有目标结果状态都是已保存

      // Check and  Commit the transaction
      if (isSuccess) { // 如果所有记录都处理成功
        transaction.commit(); // 提交事务
      } else { // 如果有记录处理失败
        transaction.abort(); // 回滚事务
        error = "All transactions are aborted"; // 设置错误信息
      }

    } catch (TransactionException e) { // 捕获事务异常
      isSuccess = false; // 标记为失败
      logger.error(
          "Transaction failed for batch {} in data chunk {}: {}", // 记录事务失败错误日志
          transactionBatch.getTransactionBatchId(),
          dataChunkId,
          e.getMessage(),
          e);
      abortTransactionSafely(transaction); // 安全地中止事务
      error = e.getMessage(); // 设置错误信息为异常消息
    } catch (Exception e) { // 捕获其他未检查异常
      // Catch unchecked exceptions
      isSuccess = false; // 标记为失败
      logger.error(
          "Unexpected exception occurred while processing transaction batch {} in data chunk {}.", // 记录意外异常错误日志
          transactionBatch.getTransactionBatchId(),
          dataChunkId,
          e);
      abortTransactionSafely(transaction); // 安全地中止事务
      error = "Unexpected error: " + e.getClass().getSimpleName() + " - " + e.getMessage(); // 设置错误信息包含异常类型和消息
    }
    ImportTransactionBatchResult importTransactionBatchResult =
        ImportTransactionBatchResult.builder() // 构建事务批次结果对象
            .transactionBatchId(transactionBatch.getTransactionBatchId()) // 设置事务批次ID
            .success(isSuccess) // 设置成功标志
            .dataChunkId(dataChunkId) // 设置数据块ID
            .records(importRecordResult) // 设置记录结果列表
            .errors(Collections.singletonList(error)) // 设置错误信息列表
            .build(); // 完成构建
    notifyTransactionBatchCompleted(importTransactionBatchResult); // 通知监听器事务批次处理完成
    return importTransactionBatchResult; // 返回事务批次处理结果
  }

  /**
   * Safely aborts the provided distributed transaction. If the transaction is null, this method
   * takes no action. If an exception occurs during the abort operation, it is logged as an error.
   *
   * @param transaction the {@link DistributedTransaction} to be aborted, may be null
   */
  private void abortTransactionSafely(@Nullable DistributedTransaction transaction) { // 安全地中止分布式事务，处理null情况和异常情况
    try {
      if (transaction != null) { // 如果事务对象不为null
        transaction.abort(); // 执行事务中止操作
      }
    } catch (Exception e) { // 捕获中止过程中的异常
      logger.error("Failed to abort transaction: {}", e.getMessage(), e); // 记录中止失败的错误日志
    }
  }

  /**
   * Processes a single record in single CRUD mode (non-transactional). Each record is processed
   * independently without transaction guarantees.
   *
   * @param dataChunkId the parent data chunk id of the chunk containing this record
   * @param importRow the record to process
   * @return an {@link ImportTaskResult} containing the processing result for the record
   */
  private ImportTaskResult processSingleCrudRecord(int dataChunkId, ImportRow importRow) { // 在单CRUD模式下处理单条记录，每条记录独立处理，不提供事务保证
    ImportTaskParams taskParams =
        ImportTaskParams.builder() // 构建任务参数对象
            .sourceRecord(importRow.getSourceData()) // 设置源记录数据
            .dataChunkId(dataChunkId) // 设置数据块ID
            .rowNumber(importRow.getRowNumber()) // 设置行号
            .importOptions(params.getImportOptions()) // 设置导入选项
            .tableColumnDataTypes(params.getTableColumnDataTypes()) // 设置表列数据类型
            .tableMetadataByTableName(params.getTableMetadataByTableName()) // 设置表元数据映射
            .dao(params.getDao()) // 设置数据访问对象
            .build(); // 完成构建
    ImportTaskResult importRecordResult =
        new ImportStorageTask(taskParams, params.getDistributedTransactionManager()).execute(); // 创建存储任务并执行，获取处理结果

    ImportTaskResult modifiedTaskResult =
        ImportTaskResult.builder() // 构建修改后的任务结果对象
            .rowNumber(importRecordResult.getRowNumber()) // 设置行号
            .rawRecord(importRecordResult.getRawRecord()) // 设置原始记录
            .targets(importRecordResult.getTargets()) // 设置目标结果列表
            .dataChunkId(dataChunkId) // 设置数据块ID
            .build(); // 完成构建
    notifySingleCrudRecordCompleted(modifiedTaskResult); // 通知监听器单条CRUD记录处理完成
    return modifiedTaskResult; // 返回修改后的任务结果
  }

  /**
   * Processes a complete data chunk using parallel execution. The processing mode (consensus commit
   * or single CRUD) is determined by the configured {@link TransactionMode}.
   *
   * @param dataChunk the data chunk to process
   * @param transactionBatchSize the size of transaction batches (used only in consensus commit
   *     mode)
   */
  private void processDataChunk(ImportDataChunk dataChunk, int transactionBatchSize) { // 处理完整的数据块，根据配置的事务模式选择共识提交或单CRUD模式进行处理
    ImportDataChunkStatus status =
        ImportDataChunkStatus.builder() // 构建数据块状态对象
            .dataChunkId(dataChunk.getDataChunkId()) // 设置数据块ID
            .startTime(Instant.now()) // 设置开始时间为当前时刻
            .status(ImportDataChunkStatusState.IN_PROGRESS) // 设置状态为进行中
            .build(); // 完成构建
    notifyDataChunkStarted(status); // 通知监听器数据块处理开始
    ImportDataChunkStatus importDataChunkStatus; // 声明数据块状态变量
    if (params.getTransactionMode() == TransactionMode.CONSENSUS_COMMIT) { // 如果事务模式为共识提交
      importDataChunkStatus =
          processDataChunkInConsensusCommitMode(dataChunk, transactionBatchSize); // 使用共识提交模式处理数据块
    } else { // 否则使用单CRUD模式
      importDataChunkStatus = processDataChunkInSingleCrudMode(dataChunk); // 使用单CRUD模式处理数据块
    }
    notifyDataChunkCompleted(importDataChunkStatus); // 通知监听器数据块处理完成
  }

  /**
   * Processes a data chunk using consensus commit mode with parallel batch processing. Multiple
   * transaction batches are processed concurrently using a thread pool.
   *
   * @param dataChunk the data chunk to process
   * @param transactionBatchSize the number of records per transaction batch
   * @return an {@link ImportDataChunkStatus} containing processing results and metrics
   */
  private ImportDataChunkStatus processDataChunkInConsensusCommitMode(
      ImportDataChunk dataChunk, int transactionBatchSize) { // 使用共识提交模式处理数据块，支持并行批处理，多个事务批次可并发执行
    Instant startTime = Instant.now(); // 记录开始时间
    List<ImportTransactionBatch> transactionBatches =
        splitIntoTransactionBatches(dataChunk, transactionBatchSize); // 将数据块分割成多个事务批次
    AtomicInteger successCount = new AtomicInteger(0); // 原子整数计数器，记录成功处理的记录数
    AtomicInteger failureCount = new AtomicInteger(0); // 原子整数计数器，记录失败的记录数

    for (ImportTransactionBatch transactionBatch : transactionBatches) { // 遍历所有事务批次
      ImportTransactionBatchResult importTransactionBatchResult =
          processTransactionBatch(dataChunk.getDataChunkId(), transactionBatch); // 处理每个事务批次

      if (importTransactionBatchResult.isSuccess()) { // 如果批次处理成功
        successCount.addAndGet(importTransactionBatchResult.getRecords().size()); // 增加成功计数，增加值为批次中的记录数
      } else { // 如果批次处理失败
        failureCount.addAndGet(importTransactionBatchResult.getRecords().size()); // 增加失败计数，增加值为批次中的记录数
      }
    }
    Instant endTime = Instant.now(); // 记录结束时间
    int totalDuration = (int) Duration.between(startTime, endTime).toMillis(); // 计算总处理时长（毫秒）
    return ImportDataChunkStatus.builder() // 构建数据块状态对象
        .dataChunkId(dataChunk.getDataChunkId()) // 设置数据块ID
        .failureCount(failureCount.get()) // 设置失败记录数
        .successCount(successCount.get()) // 设置成功记录数
        .totalRecords(dataChunk.getSourceData().size()) // 设置总记录数
        .batchCount(transactionBatches.size()) // 设置批次数量
        .status(ImportDataChunkStatusState.COMPLETE) // 设置状态为完成
        .startTime(startTime) // 设置开始时间
        .endTime(endTime) // 设置结束时间
        .totalDurationInMilliSeconds(totalDuration) // 设置总时长（毫秒）
        .build(); // 完成构建
  }

  /**
   * Processes a data chunk using single CRUD mode with parallel record processing. Individual
   * records are processed concurrently without transaction guarantees.
   *
   * @param dataChunk the data chunk to process
   * @return an {@link ImportDataChunkStatus} containing processing results and metrics
   */
  private ImportDataChunkStatus processDataChunkInSingleCrudMode(ImportDataChunk dataChunk) { // 使用单CRUD模式处理数据块，支持并行记录处理，每条记录独立处理不提供事务保证
    Instant startTime = Instant.now(); // 记录开始时间
    AtomicInteger successCount = new AtomicInteger(0); // 原子整数计数器，记录成功处理的记录数
    AtomicInteger failureCount = new AtomicInteger(0); // 原子整数计数器，记录失败的记录数

    for (ImportRow importRow : dataChunk.getSourceData()) { // 遍历数据块中的所有导入行
      ImportTaskResult result = processSingleCrudRecord(dataChunk.getDataChunkId(), importRow); // 处理每条记录
      boolean allSaved =
          result.getTargets().stream() // 检查记录的所有目标结果
              .allMatch(t -> t.getStatus().equals(ImportTargetResultStatus.SAVED)); // 确认所有目标结果状态都是已保存
      if (allSaved) { // 如果所有目标都保存成功
        successCount.incrementAndGet(); // 增加成功计数
      } else { // 如果有目标保存失败
        failureCount.incrementAndGet(); // 增加失败计数
      }
    }
    Instant endTime = Instant.now(); // 记录结束时间
    int totalDuration = (int) Duration.between(startTime, endTime).toMillis(); // 计算总处理时长（毫秒）
    return ImportDataChunkStatus.builder() // 构建数据块状态对象
        .dataChunkId(dataChunk.getDataChunkId()) // 设置数据块ID
        .totalRecords(dataChunk.getSourceData().size()) // 设置总记录数
        .successCount(successCount.get()) // 设置成功记录数
        .failureCount(failureCount.get()) // 设置失败记录数
        .startTime(startTime) // 设置开始时间
        .endTime(endTime) // 设置结束时间
        .totalDurationInMilliSeconds(totalDuration) // 设置总时长（毫秒）
        .status(ImportDataChunkStatusState.COMPLETE) // 设置状态为完成
        .build(); // 完成构建
  }
}