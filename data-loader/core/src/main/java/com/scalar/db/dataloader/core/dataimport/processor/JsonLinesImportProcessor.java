package com.scalar.db.dataloader.core.dataimport.processor;

import com.fasterxml.jackson.databind.JsonNode;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.DataLoaderObjectMapper;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunk;
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportRow;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A processor for importing data from JSON Lines (JSONL) formatted files.
 *
 * <p>This processor reads data from files where each line is a valid JSON object. It processes the
 * input file in chunks, allowing for parallel processing and batched transactions for efficient
 * data loading.
 *
 * <p>The processor uses a multi-threaded approach with:
 *
 * <ul>
 *   <li>A dedicated thread for reading data chunks from the input file
 *   <li>Multiple threads for processing data chunks in parallel
 *   <li>A queue-based system to manage data chunks between reader and processor threads
 * </ul>
 */
public class JsonLinesImportProcessor extends ImportProcessor { // JSONL导入处理器类，继承自导入处理器基类，负责处理JSON Lines格式文件的导入逻辑，采用多线程分块处理方式提高数据加载效率

  private static final DataLoaderObjectMapper OBJECT_MAPPER = new DataLoaderObjectMapper(); // 静态对象映射器实例，用于JSON数据的序列化和反序列化操作，线程安全
  private final AtomicInteger dataChunkIdCounter = new AtomicInteger(0); // 数据块ID计数器，使用原子整数确保多线程环境下生成唯一ID的线程安全性

  /**
   * Creates a new JsonLinesImportProcessor with the specified parameters.
   *
   * @param params configuration parameters for the import processor
   */
  public JsonLinesImportProcessor(ImportProcessorParams params) { // 构造函数，初始化JSONL导入处理器，接收配置参数
    super(params); // 调用父类ImportProcessor的构造函数，传递配置参数进行初始化
  }

  /**
   * Reads data from the input file and creates data chunks for processing.
   *
   * <p>This method reads the input file line by line, parsing each line as a JSON object. It
   * accumulates rows until reaching the specified chunk size, then enqueues the chunk for
   * processing. Empty lines or invalid JSON objects are skipped.
   *
   * @param reader the BufferedReader for reading the input file
   * @param dataChunkSize the maximum number of rows to include in each data chunk
   * @param dataChunkQueue the queue where data chunks are placed for processing
   * @throws RuntimeException if there is an error reading the file or if the thread is interrupted
   */
  @Override
  protected void readDataChunks(
      BufferedReader reader, int dataChunkSize, BlockingQueue<ImportDataChunk> dataChunkQueue) { // 从输入文件读取数据并创建用于处理的数据块，逐行解析JSON对象，按指定大小分块处理
    try { // 开始try块，捕获IO异常和中断异常
      List<ImportRow> currentDataChunk = new ArrayList<>(); // 当前数据块列表，暂存从文件读取的ImportRow对象，达到大小限制后会被清空
      int rowNumber = 1; // 行号计数器，记录当前处理的是第几行，用于错误定位和调试
      String line; // 字符串变量，存储从文件中读取的每一行数据
      while ((line = reader.readLine()) != null) { // 逐行读取，直到文件结束，读取的行不为null时继续循环
        JsonNode jsonNode = OBJECT_MAPPER.readTree(line); // 将行字符串解析为JsonNode对象，使用OBJECT_MAPPER进行JSON解析
        if (jsonNode == null || jsonNode.isEmpty()) continue; // 如果解析结果为空或空对象，跳过该行

        currentDataChunk.add(new ImportRow(rowNumber++, jsonNode)); // 创建新的ImportRow对象，包含行号和JSON节点，并添加到当前数据块，行号自增
        if (currentDataChunk.size() == dataChunkSize) { // 如果当前数据块大小达到指定的数据块大小，需要将当前数据块放入队列并清空
          enqueueDataChunk(currentDataChunk, dataChunkQueue); // 将当前数据块放入处理队列
          currentDataChunk = new ArrayList<>(); // 清空当前数据块，开始收集下一个数据块
        }
      }
      if (!currentDataChunk.isEmpty()) enqueueDataChunk(currentDataChunk, dataChunkQueue); // 循环结束后，可能还有未满的数据块，也需要放入队列
    } catch (IOException | InterruptedException e) { // 捕获IO异常或中断异常
      Thread.currentThread().interrupt(); // 设置当前线程的中断状态，支持线程中断机制
      throw new RuntimeException( // 抛出运行时异常，包装原始异常信息
          DataLoaderError.JSONLINES_FILE_READ_FAILED.buildMessage(e.getMessage()), e); // 构建错误消息，包含原始异常信息并抛出
    }
  }

  /**
   * Enqueues a data chunk for processing.
   *
   * <p>Creates a new ImportDataChunk with a unique ID and adds it to the processing queue.
   *
   * @param dataChunk the list of ImportRows to be processed
   * @param queue the queue where the data chunk should be placed
   * @throws InterruptedException if the thread is interrupted while waiting to add to the queue
   */
  private void enqueueDataChunk(List<ImportRow> dataChunk, BlockingQueue<ImportDataChunk> queue)
      throws InterruptedException { // 将数据块放入队列，供处理线程处理，使用唯一ID创建新的ImportDataChunk并将其放入处理队列
    int dataChunkId = dataChunkIdCounter.getAndIncrement(); // 生成数据块ID，原子操作确保ID的唯一性和线程安全性
    queue.put(ImportDataChunk.builder().dataChunkId(dataChunkId).sourceData(dataChunk).build()); // 将构建的ImportDataChunk放入阻塞队列，如果队列满时会阻塞直到有空间
  }
}
