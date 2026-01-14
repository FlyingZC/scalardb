package com.scalar.db.dataloader.core.dataimport.log.writer;

import com.scalar.db.dataloader.core.dataimport.log.ImportLoggerConfig;
import java.io.IOException;
import lombok.AllArgsConstructor;

/**
 * The default implementation of {@link LogWriterFactory} that creates {@link LocalFileLogWriter}
 * instances. This factory uses the provided {@link ImportLoggerConfig} to configure the log writers
 * it creates. It's annotated with Lombok's {@code @AllArgsConstructor} to automatically generate a
 * constructor that initializes the configuration field. // 这是LogWriterFactory接口的默认实现类，负责创建LocalFileLogWriter实例，使用ImportLoggerConfig配置日志写入器，通过Lombok的@AllArgsConstructor注解自动生成构造函数来初始化配置字段
 */
@SuppressWarnings("SameNameButDifferent")
@AllArgsConstructor
public class DefaultLogWriterFactory implements LogWriterFactory { // 日志写入器工厂的默认实现类，实现了LogWriterFactory接口，用于创建本地文件日志写入器

  private final ImportLoggerConfig importLoggerConfig; // 导入日志配置对象，用于配置创建的日志写入器，final字段表示初始化后不可修改

  /**
   * Creates a {@link LocalFileLogWriter} for the specified log file path. The created log writer
   * will be configured using the {@link ImportLoggerConfig} that was provided to this factory
   * during construction. // 为指定的日志文件路径创建LocalFileLogWriter实例，使用工厂构造时提供的ImportLoggerConfig来配置日志写入器
   *
   * @param logFilePath the path where the log file will be created or appended to // 日志文件路径，指定日志文件创建或追加的位置
   * @return a new {@link LogWriter} instance that writes to the specified file // 返回一个新的LogWriter实例，用于写入指定文件
   * @throws IOException if an I/O error occurs while creating the log writer // 如果创建日志写入器时发生I/O错误则抛出IOException
   */
  @Override
  public LogWriter createLogWriter(String logFilePath) throws IOException { // 创建日志写入器的方法，接收日志文件路径参数，返回配置好的LogWriter实例
    return new LocalFileLogWriter(logFilePath, importLoggerConfig); // 创建并返回LocalFileLogWriter实例，传入日志文件路径和导入日志配置对象
  }
}