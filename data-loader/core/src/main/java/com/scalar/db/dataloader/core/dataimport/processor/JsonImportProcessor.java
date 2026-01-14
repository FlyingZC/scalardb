package com.scalar.db.dataloader.core.dataimport.processor;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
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
 * A processor for importing JSON data into the database. // 用于将JSON数据导入数据库的处理器，负责解析JSON文件并将其分块处理
 *
 * <p>This processor handles JSON files that contain an array of JSON objects. Each object in the
 * array represents a row to be imported into the database. The processor reads the JSON file,
 * splits it into chunks of configurable size, and processes these chunks in parallel using multiple
 * threads. // 该处理器处理包含JSON对象数组的JSON文件，数组中的每个对象代表要导入数据库的一行数据。处理器读取JSON文件，将其分割为可配置大小的数据块，并使用多线程并行处理这些数据块
 *
 * <p>The processing is done in two main phases: // 处理过程分为两个主要阶段：
 *
 * <ul>
 *   <li>Reading phase: The JSON file is read and split into chunks // 读取阶段：读取JSON文件并将其分割为数据块
 *   <li>Processing phase: Each chunk is processed independently and imported into the database // 处理阶段：每个数据块被独立处理并导入数据库
 * </ul>
 *
 * <p>The processor uses a producer-consumer pattern where one thread reads the JSON file and
 * produces data chunks, while a pool of worker threads consumes and processes these chunks. // 处理器使用生产者-消费者模式，一个线程读取JSON文件并生产数据块，而工作线程池消费并处理这些数据块
 */
public class JsonImportProcessor extends ImportProcessor { // JSON导入处理器，继承自ImportProcessor，专门处理JSON格式的数据导入

  private static final DataLoaderObjectMapper OBJECT_MAPPER = new DataLoaderObjectMapper(); // 静态对象映射器，用于将JSON数据解析为JsonNode对象，线程安全且全局共享
  private final AtomicInteger dataChunkIdCounter = new AtomicInteger(0); // 数据块ID计数器，使用原子整数确保多线程环境下生成唯一的数据块ID

  /**
   * Creates a new JsonImportProcessor with the specified parameters. // 使用指定参数创建新的JsonImportProcessor实例
   *
   * @param params Configuration parameters for the import processor // 导入处理器的配置参数，包含数据源、目标表等信息
   */
  public JsonImportProcessor(ImportProcessorParams params) { // 构造函数，初始化JSON导入处理器
    super(params); // 调用父类ImportProcessor的构造函数，传递配置参数
  }

  /**
   * Reads data chunks from the JSON file and adds them to the processing queue. // 从JSON文件读取数据块并将其添加到处理队列中
   *
   * <p>This method reads the JSON file as an array of objects, creating data chunks of the
   * specified size. Each chunk is then added to the queue for processing. The method expects the
   * JSON file to start with an array token '[' and end with ']'. // 该方法将JSON文件作为对象数组读取，创建指定大小的数据块。每个数据块随后被添加到队列中进行处理。该方法期望JSON文件以数组标记'['开始并以']'结束
   *
   * <p>Empty or null JSON nodes are skipped during processing. // 在处理过程中跳过空或null的JSON节点
   *
   * @param reader the BufferedReader containing the JSON data // 包含JSON数据的BufferedReader，用于读取文件内容
   * @param dataChunkSize the maximum number of records to include in each chunk // 每个数据块中包含的最大记录数，用于控制内存使用和并行度
   * @param dataChunkQueue the queue where data chunks are placed for processing // 数据块被放置的队列，用于后续的并行处理
   * @throws RuntimeException if there is an error reading the JSON file or if the thread is
   *     interrupted // 如果读取JSON文件时出错或线程被中断则抛出运行时异常
   */
  @Override
  protected void readDataChunks( // 重写父类方法，从JSON文件读取数据块并加入处理队列
      BufferedReader reader, int dataChunkSize, BlockingQueue<ImportDataChunk> dataChunkQueue) { // 方法参数：读取器、数据块大小、数据块队列
    try (JsonParser jsonParser = new JsonFactory().createParser(reader)) { // 使用try-with-resources创建JSON解析器，自动管理资源
      if (jsonParser.nextToken() != JsonToken.START_ARRAY) { // 检查JSON文件的第一个token是否为数组开始标记'['
        throw new IOException(DataLoaderError.JSON_CONTENT_START_ERROR.buildMessage()); // 如果不是数组开始标记，抛出IO异常表示JSON格式错误
      }

      List<ImportRow> currentDataChunk = new ArrayList<>(); // 创建当前数据块列表，用于临时存储读取的数据行
      int rowNumber = 1; // 初始化行号计数器，从1开始，用于记录每行数据的位置信息
      while (jsonParser.nextToken() != JsonToken.END_ARRAY) { // 循环读取JSON数组中的每个对象，直到遇到数组结束标记']'
        JsonNode jsonNode = OBJECT_MAPPER.readTree(jsonParser); // 使用对象映射器读取当前JSON节点，解析为JsonNode对象
        if (jsonNode == null || jsonNode.isEmpty()) continue; // 如果JSON节点为null或为空，跳过该节点继续处理下一个

        currentDataChunk.add(new ImportRow(rowNumber++, jsonNode)); // 将当前行号和JSON节点封装为ImportRow对象，添加到当前数据块中，并递增行号
        if (currentDataChunk.size() == dataChunkSize) { // 检查当前数据块是否已达到指定大小
          enqueueDataChunk(currentDataChunk, dataChunkQueue); // 如果达到指定大小，将当前数据块加入处理队列
          currentDataChunk = new ArrayList<>(); // 重置当前数据块列表，准备收集下一批数据
        }
      }
      if (!currentDataChunk.isEmpty()) enqueueDataChunk(currentDataChunk, dataChunkQueue); // 处理完所有数据后，如果当前数据块不为空，将其加入队列
    } catch (IOException | InterruptedException e) { // 捕获IO异常或中断异常
      throw new RuntimeException( // 抛出运行时异常，包装原始异常信息
          DataLoaderError.JSON_FILE_READ_FAILED.buildMessage(e.getMessage()), e); // 构建错误消息，包含原始异常信息
    }
  }

  /**
   * Adds a data chunk to the processing queue. // 将数据块添加到处理队列中
   *
   * <p>This method creates a new ImportDataChunk with a unique ID and the provided data, then adds
   * it to the processing queue. The ID is generated using an atomic counter to ensure thread
   * safety. // 该方法使用唯一ID和提供的数据创建新的ImportDataChunk，然后将其添加到处理队列。ID使用原子计数器生成以确保线程安全
   *
   * @param dataChunk the list of ImportRow objects to be processed // 要处理的ImportRow对象列表，包含实际的数据行
   * @param queue the queue where the data chunk will be added // 数据块将要添加到的队列，用于后续处理
   * @throws InterruptedException if the thread is interrupted while waiting to add to the queue // 如果线程在等待添加到队列时被中断则抛出中断异常
   */
  private void enqueueDataChunk(List<ImportRow> dataChunk, BlockingQueue<ImportDataChunk> queue) // 私有方法，将数据块加入队列
      throws InterruptedException { // 声明可能抛出中断异常
    int dataChunkId = dataChunkIdCounter.getAndIncrement(); // 原子性地获取并递增数据块ID计数器，生成唯一的数据块标识符
    queue.put(ImportDataChunk.builder().dataChunkId(dataChunkId).sourceData(dataChunk).build()); // 使用构建器模式创建ImportDataChunk对象，设置数据块ID和源数据，然后将其放入队列
  }
}
