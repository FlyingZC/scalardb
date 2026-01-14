package com.scalar.db.dataloader.core.dataimport.processor; // CSV导入处理器所在的数据导入处理器包

import com.fasterxml.jackson.databind.JsonNode; // Jackson库的JsonNode接口，用于表示JSON节点
import com.fasterxml.jackson.databind.node.ObjectNode; // Jackson库的ObjectNode类，用于表示JSON对象节点
import com.scalar.db.dataloader.core.DataLoaderError; // 数据加载器错误枚举，定义各种错误类型和消息模板
import com.scalar.db.dataloader.core.DataLoaderObjectMapper; // 数据加载器专用的Jackson ObjectMapper，用于JSON序列化和反序列化
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportDataChunk; // 导入数据块类，表示一批待导入的行数据
import com.scalar.db.dataloader.core.dataimport.datachunk.ImportRow; // 导入行类，表示单行导入数据及其行号
import java.io.BufferedReader; // Java IO的BufferedReader类，用于高效读取文本文件
import java.io.IOException; // Java IO的IOException类，表示输入输出异常
import java.io.UncheckedIOException; // Java IO的UncheckedIOException类，用于包装IOException为非受检异常
import java.util.ArrayList; // Java集合框架的ArrayList类，动态数组实现
import java.util.List; // Java集合框架的List接口，表示有序集合
import java.util.Optional; // Java 8的Optional类，用于可能为null的值的容器
import java.util.concurrent.BlockingQueue; // Java并发包的BlockingQueue接口，线程安全的阻塞队列
import java.util.concurrent.atomic.AtomicInteger; // Java并发包的AtomicInteger类，原子整数，用于线程安全的计数

/**
 * A processor for importing CSV data into the database. // 用于将CSV数据导入数据库的处理器
 *
 * <p>This class handles the processing of CSV files by: // 该类通过以下方式处理CSV文件：
 *
 * <ul>
 *   <li>Reading and parsing CSV data with configurable delimiters // 使用可配置的分隔符读取和解析CSV数据
 *   <li>Processing data in configurable chunk sizes for efficient batch processing // 使用可配置的块大小处理数据以实现高效的批处理
 *   <li>Supporting parallel processing using multiple threads // 支持使用多线程进行并行处理
 *   <li>Converting CSV rows into JSON format for database import // 将CSV行转换为JSON格式以便数据库导入
 * </ul>
 *
 * <p>The processor supports custom headers and validates that each data row matches the header // 处理器支持自定义标题头，并验证每个数据行是否与标题头匹配
 * structure before processing. // 在处理之前验证结构
 */
public class CsvImportProcessor extends ImportProcessor { // CSV导入处理器类，继承自抽象导入处理器基类，负责CSV格式数据的解析和导入
  private static final DataLoaderObjectMapper OBJECT_MAPPER = new DataLoaderObjectMapper(); // 静态常量，Jackson对象映射器实例，用于将CSV数据转换为JSON格式，线程安全
  private final AtomicInteger dataChunkIdCounter = new AtomicInteger(0); // 原子计数器，用于为每个数据块生成唯一ID，确保多线程环境下的线程安全

  /**
   * Creates a new CsvImportProcessor with the specified parameters. // 使用指定参数创建新的CsvImportProcessor实例
   *
   * @param params Configuration parameters for the import processor // 导入处理器的配置参数，包含导入选项、队列等配置信息
   */
  public CsvImportProcessor(ImportProcessorParams params) { // 构造函数，初始化CSV导入处理器
    super(params); // 调用父类ImportProcessor的构造函数，传入配置参数
  }

  /**
   * Reads and processes CSV data in chunks from the provided reader. // 从提供的BufferedReader中读取并按块处理CSV数据
   *
   * <p>This method: // 该方法执行以下操作：
   *
   * <ul>
   *   <li>Reads the CSV header (custom or from file) // 读取CSV标题头（自定义或从文件读取）
   *   <li>Validates each data row against the header // 根据标题头验证每个数据行
   *   <li>Converts rows to JSON format // 将行转换为JSON格式
   *   <li>Batches rows into data chunks // 将行批量组合成数据块
   *   <li>Enqueues chunks for processing // 将数据块加入队列等待处理
   * </ul>
   *
   * @param reader the BufferedReader containing CSV data // 包含CSV数据的BufferedReader读取器
   * @param dataChunkSize the number of rows to include in each chunk // 每个数据块包含的行数，用于控制批处理大小
   * @param dataChunkQueue the queue where data chunks are placed for processing // 数据块队列，用于存放待处理的数据块，支持多线程消费者
   * @throws RuntimeException if there are errors reading the file or if interrupted // 如果读取文件出错或线程被中断，则抛出运行时异常
   */
  @Override
  protected void readDataChunks( // 重写父类方法，读取数据块的核心逻辑
      BufferedReader reader, int dataChunkSize, BlockingQueue<ImportDataChunk> dataChunkQueue) { // 方法参数：CSV读取器、数据块大小、数据块队列
    try { // 开始try块，捕获IO和中断异常
      String delimiter = // 定义分隔符变量，用于解析CSV字段
          Optional.of(params.getImportOptions().getDelimiter()) // 获取配置的分隔符字符，包装为Optional
              .map(c -> Character.toString(c).trim()) // 将字符转换为字符串并去除首尾空格
              .filter(s -> !s.isEmpty()) // 过滤掉空字符串
              .orElse(","); // 如果没有配置分隔符，默认使用逗号

      String header = // 定义标题头变量，存储CSV的列名
          Optional.ofNullable(params.getImportOptions().getCustomHeaderRow()) // 尝试获取自定义标题头
              .orElseGet(() -> safeReadLine(reader)); // 如果没有自定义标题头，则从文件第一行读取

      String[] headerArray = header.split(delimiter); // 将标题头字符串按分隔符拆分为字符串数组，存储列名
      List<ImportRow> currentDataChunk = new ArrayList<>(); // 创建当前数据块列表，用于累积待导入的行
      String line; // 定义行变量，用于存储每次读取的CSV行
      int rowNumber = 1; // 初始化行号计数器，从1开始，用于追踪当前处理的行号
      while ((line = reader.readLine()) != null) { // 循环读取CSV文件的每一行，直到文件结束
        String[] dataArray = line.split(delimiter); // 将当前行按分隔符拆分为字符串数组，存储字段值
        if (headerArray.length != dataArray.length) { // 检查数据列数是否与标题头列数一致
          throw new IllegalArgumentException( // 如果不一致，抛出非法参数异常
              DataLoaderError.CSV_DATA_MISMATCH.buildMessage(line, header)); // 构建错误消息，包含当前行和标题头信息
        }
        JsonNode jsonNode = combineHeaderAndData(headerArray, dataArray); // 将标题头数组和数据数组合并为JSON对象节点
        if (jsonNode.isEmpty()) continue; // 如果JSON节点为空，跳过当前行，继续处理下一行

        currentDataChunk.add(new ImportRow(rowNumber++, jsonNode)); // 将当前行号和JSON数据封装为ImportRow对象，添加到当前数据块
        if (currentDataChunk.size() == dataChunkSize) { // 检查当前数据块是否已达到指定大小
          enqueueDataChunk(currentDataChunk, dataChunkQueue); // 如果达到大小，将当前数据块加入处理队列
          currentDataChunk = new ArrayList<>(); // 重置当前数据块为新的空列表，准备收集下一批数据
        }
      }
      if (!currentDataChunk.isEmpty()) enqueueDataChunk(currentDataChunk, dataChunkQueue); // 处理完所有行后，将剩余未满的数据块也加入队列
    } catch (IOException | InterruptedException e) { // 捕获IO异常或中断异常
      throw new RuntimeException( // 抛出运行时异常包装原始异常
          DataLoaderError.CSV_FILE_READ_FAILED.buildMessage(e.getMessage()), e); // 构建错误消息，包含原始异常信息
    }
  }

  /**
   * Adds a completed data chunk to the processing queue. // 将已完成的数据块添加到处理队列
   *
   * @param dataChunk the list of ImportRows to be processed // 待处理的ImportRow列表，包含一批导入行数据
   * @param queue the queue where the chunk should be placed // 数据块应该放置的队列，线程安全的阻塞队列
   * @throws InterruptedException if the thread is interrupted while waiting to add to the queue // 如果线程在等待加入队列时被中断，则抛出中断异常
   */
  private void enqueueDataChunk(List<ImportRow> dataChunk, BlockingQueue<ImportDataChunk> queue) // 将数据块加入队列的私有方法
      throws InterruptedException { // 声明可能抛出中断异常
    int dataChunkId = dataChunkIdCounter.getAndIncrement(); // 原子操作获取并递增数据块ID，确保ID的唯一性和线程安全
    queue.put(ImportDataChunk.builder().dataChunkId(dataChunkId).sourceData(dataChunk).build()); // 构建ImportDataChunk对象并放入队列，如果队列满则阻塞等待
  }

  /**
   * Safely reads a line from the BufferedReader, handling IOExceptions. // 安全地从BufferedReader读取一行，处理IOException异常
   *
   * @param reader the BufferedReader to read from // 要读取的BufferedReader对象
   * @return the line read from the reader // 从读取器读取的行字符串，如果到达流末尾则返回null
   * @throws UncheckedIOException if an IOException occurs while reading // 如果读取过程中发生IOException，则抛出未检查的IO异常
   */
  private String safeReadLine(BufferedReader reader) { // 安全读取一行的私有方法
    try { // 开始try块，捕获IO异常
      return reader.readLine(); // 调用BufferedReader的readLine方法读取一行文本
    } catch (IOException e) { // 捕获IO异常
      throw new UncheckedIOException( // 抛出未检查的IO异常包装原始异常
          DataLoaderError.CSV_FILE_HEADER_READ_FAILED.buildMessage(e.getMessage()), e); // 构建错误消息，包含原始异常信息
    }
  }

  /**
   * Combines header fields with data values to create a JSON object. // 将标题头字段与数据值组合创建JSON对象
   *
   * @param header array of header field names // 标题头字段名数组，包含CSV的列名
   * @param data array of data values corresponding to the header fields // 与标题头字段对应的数据值数组，包含CSV的字段值
   * @return a JsonNode containing the combined header-value pairs // 包含组合后的标题头-值对的JsonNode对象
   */
  private JsonNode combineHeaderAndData(String[] header, String[] data) { // 组合标题头和数据的私有方法
    ObjectNode objectNode = OBJECT_MAPPER.createObjectNode(); // 使用ObjectMapper创建新的JSON对象节点
    for (int i = 0; i < header.length; i++) { // 遍历标题头数组的每个元素
      objectNode.put(header[i], data[i]); // 将标题头作为键，数据作为值，添加到JSON对象中
    }
    return objectNode; // 返回构建完成的JSON对象节点
  }
} // 类结束大括号
