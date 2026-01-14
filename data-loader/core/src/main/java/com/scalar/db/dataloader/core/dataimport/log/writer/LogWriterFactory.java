package com.scalar.db.dataloader.core.dataimport.log.writer;

import java.io.IOException;

/**
 * A factory interface for creating {@link LogWriter} instances. This interface abstracts the
 * creation of log writers, allowing different implementations to create different types of log
 * writers based on the application's needs.
 */
public interface LogWriterFactory { // 日志写入器工厂接口，用于创建LogWriter实例，抽象了日志写入器的创建过程，允许不同实现根据应用需求创建不同类型的日志写入器

  /**
   * Creates a new log writer for the specified log file path.
   *
   * @param logFilePath the path where the log file will be created or appended to
   * @return a new {@link LogWriter} instance
   * @throws IOException if an I/O error occurs while creating the log writer
   */
  LogWriter createLogWriter(String logFilePath) throws IOException; // 为指定的日志文件路径创建新的日志写入器，参数logFilePath表示日志文件将被创建或追加的路径，返回一个新的LogWriter实例，如果创建日志写入器时发生I/O错误则抛出IOException异常
}