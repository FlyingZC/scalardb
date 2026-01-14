package com.scalar.db.dataloader.core.dataimport.log.writer;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.scalar.db.dataloader.core.DataLoaderObjectMapper;
import com.scalar.db.dataloader.core.dataimport.log.ImportLoggerConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import javax.annotation.Nullable;

/**
 * An implementation of {@link LogWriter} that writes log entries to a local file. This class writes
 * JSON records to a file as a JSON array, with each record being an element in the array. It
 * handles file creation, appending, and proper JSON formatting.
 */
public class LocalFileLogWriter implements LogWriter { // 实现LogWriter接口，负责将日志记录写入本地文件，使用JSON数组格式存储多条记录，支持文件创建、追加和正确的JSON格式化
  private final JsonGenerator logWriter; // Jackson的JSON生成器，用于向文件写入JSON内容，负责底层的JSON格式化输出
  private final DataLoaderObjectMapper objectMapper; // ScalarDB自定义的ObjectMapper实例，用于配置和创建JSON生成器，确保与项目其他部分的JSON处理保持一致
  private boolean isEndArrayWritten = false; // 标记JSON数组的结束标签是否已写入，用于防止重复写入结束标签，确保JSON格式正确

  /**
   * Creates an instance of LocalFileLogWriter with the specified file path and configuration.
   *
   * @param filePath the path where the log file will be created or appended to
   * @param importLoggerConfig the configuration for the logger, including formatting options
   * @throws IOException if an I/O error occurs while creating or opening the file
   */
  public LocalFileLogWriter(String filePath, ImportLoggerConfig importLoggerConfig) // 构造函数，初始化本地文件日志写入器，接收文件路径和日志配置参数，可能抛出IO异常
      throws IOException {
    Path path = Paths.get(filePath); // 将文件路径字符串转换为Path对象，用于后续的文件操作
    this.objectMapper = new DataLoaderObjectMapper(); // 创建DataLoaderObjectMapper实例，用于配置JSON序列化和反序列化
    this.logWriter = // 初始化JSON生成器，通过ObjectMapper的工厂创建，并绑定到文件的缓冲写入器上
        objectMapper
            .getFactory()
            .createGenerator(
                Files.newBufferedWriter(
                    path, StandardOpenOption.CREATE, StandardOpenOption.APPEND)); // 创建缓冲写入器，支持CREATE（文件不存在时创建）和APPEND（追加模式）选项
    // Start the JSON array
    if (importLoggerConfig.isPrettyPrint()) this.logWriter.useDefaultPrettyPrinter(); // 如果配置启用了美化打印，则设置JSON生成器使用默认的美化打印器，使输出的JSON格式化易读
    this.logWriter.writeStartArray(); // 写入JSON数组的开始标记，为后续的记录写入做准备
    this.logWriter.flush(); // 立即将缓冲区的内容刷新到文件，确保JSON数组开始标记被写入磁盘
  }

  /**
   * Writes a JSON record to the log file. If the source record is null, this method does nothing.
   * The method is synchronized to ensure thread safety when writing to the file.
   *
   * @param sourceRecord the JSON record to write
   * @throws IOException if an I/O error occurs while writing the record
   */
  @Override
  public synchronized void write(@Nullable JsonNode sourceRecord) throws IOException { // 重写write方法，使用synchronized保证线程安全，将JSON记录写入日志文件，可能抛出IO异常
    if (sourceRecord == null) { // 检查传入的JSON记录是否为null
      return; // 如果为null则直接返回，不执行任何写入操作
    }
    objectMapper.writeValue(logWriter, sourceRecord); // 使用ObjectMapper将JsonNode对象写入到JSON生成器中，生成对应的JSON文本
  }

  /**
   * Flushes any buffered data to the log file.
   *
   * @throws IOException if an I/O error occurs while flushing
   */
  @Override
  public synchronized void flush() throws IOException { // 重写flush方法，使用synchronized保证线程安全，将缓冲区中的数据刷新到文件，可能抛出IO异常
    logWriter.flush(); // 调用JSON生成器的flush方法，将缓冲区中的所有数据立即写入文件
  }

  /**
   * Closes the log writer, properly ending the JSON array and releasing resources. If the writer is
   * already closed, this method does nothing.
   *
   * @throws IOException if an I/O error occurs while closing the writer
   */
  @Override
  public synchronized void close() throws IOException { // 重写close方法，使用synchronized保证线程安全，关闭日志写入器并释放资源，可能抛出IO异常
    if (logWriter.isClosed()) { // 检查JSON生成器是否已经关闭
      return; // 如果已关闭则直接返回，避免重复关闭操作
    }
    if (!isEndArrayWritten) { // 检查JSON数组的结束标签是否已写入
      logWriter.writeEndArray(); // 如果未写入，则写入JSON数组的结束标签，确保生成的JSON文件格式正确
      isEndArrayWritten = true; // 标记结束标签已写入，防止重复写入
    }
    logWriter.flush(); // 关闭前最后刷新一次缓冲区，确保所有数据都被写入文件
    logWriter.close(); // 关闭JSON生成器并释放相关资源
  }
}
