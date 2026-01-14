package com.scalar.db.dataloader.core.dataimport.log;

import lombok.Builder;
import lombok.Value;

/**
 * Configuration class for import loggers. This class uses Lombok's {@code @Value} annotation to
 * create an immutable class and {@code @Builder} annotation to provide a builder pattern for
 * creating instances.
 */
@Value
@Builder
@SuppressWarnings("SameNameButDifferent")
public class ImportLoggerConfig { // 导入日志配置类，使用Lombok的@Value注解创建不可变类，@Builder提供构建器模式，用于配置导入日志记录器的行为
  /**
   * The directory path where log files will be stored. This path should end with a directory
   * separator (e.g., "/").
   */
  String logDirectoryPath; // 日志文件存储的目录路径，该路径应以目录分隔符（如"/"）结尾

  /**
   * Whether to log records that were successfully imported. If true, successful import operations
   * will be logged to success log files.
   */
  boolean isLogSuccessRecordsEnabled; // 是否记录成功导入的记录，如果为true，成功的导入操作将被记录到成功日志文件中

  /**
   * Whether to log raw source records that failed to be imported. If true, failed import operations
   * will be logged to failure log files.
   */
  boolean isLogRawSourceRecordsEnabled; // 是否记录导入失败的原始源记录，如果为true，失败的导入操作将被记录到失败日志文件中

  /**
   * Whether to format the logs with pretty printing. If true, the JSON logs will be formatted with
   * indentation for better readability.
   */
  boolean prettyPrint; // 是否使用美化打印格式化日志，如果为true，JSON日志将使用缩进格式化以提高可读性
}
