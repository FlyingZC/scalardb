package com.scalar.db.dataloader.core.dataimport.log.writer;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;

/**
 * An interface for writing log entries to a destination. This interface extends {@link
 * AutoCloseable} to ensure proper resource cleanup. Implementations of this interface handle the
 * details of writing log entries to various destinations such as files, databases, or other storage
 * systems. // 日志写入器接口，用于将日志条目写入目标存储，继承自AutoCloseable以确保资源正确释放，实现类负责处理将日志写入文件、数据库或其他存储系统的具体细节
 */
public interface LogWriter extends AutoCloseable { // 日志写入器接口定义，继承AutoCloseable以支持自动资源管理

  /**
   * Writes a JSON record to the log.
   *
   * @param sourceRecord the JSON record to write
   * @throws IOException if an I/O error occurs while writing the record
   */
  void write(JsonNode sourceRecord) throws IOException; // 将JSON记录写入日志，参数sourceRecord为要写入的JSON记录，可能抛出IOException表示写入过程中发生I/O错误

  /**
   * Flushes any buffered data to the underlying storage.
   *
   * @throws IOException if an I/O error occurs while flushing
   */
  void flush() throws IOException; // 将缓冲的数据刷新到底层存储，确保所有数据都被持久化，可能抛出IOException表示刷新过程中发生I/O错误

  /**
   * Closes this log writer and releases any system resources associated with it. This method should
   * be called when the log writer is no longer needed to ensure proper cleanup of resources.
   *
   * @throws IOException if an I/O error occurs while closing the log writer
   */
  @Override
  void close() throws IOException; // 关闭日志写入器并释放所有关联的系统资源，应该在不再需要日志写入器时调用以确保资源正确清理，可能抛出IOException表示关闭过程中发生I/O错误
}
