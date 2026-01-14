package com.scalar.db.dataloader.core.dataimport.log.writer;

/**
 * Represents the different types of log files used in the data import process. Each type serves a // 表示数据导入过程中使用的不同日志文件类型，每种类型在跟踪导入操作结果方面都有特定用途
 * specific purpose in tracking the import operation's results.
 */
public enum LogFileType { // 枚举类，定义数据导入日志文件的类型，用于区分成功、失败和汇总三种日志
  /**
   * Represents a log file that records successful import operations. These logs contain records // 表示记录成功导入操作的日志文件，包含成功处理和导入的记录
   * that were successfully processed and imported.
   */
  SUCCESS, // 成功日志类型，用于记录所有成功导入的数据记录

  /**
   * Represents a log file that records failed import operations. These logs contain records that // 表示记录失败导入操作的日志文件，包含处理失败或导入失败的记录，以及失败相关信息
   * failed to be processed or imported, along with information about the failure.
   */
  FAILURE, // 失败日志类型，用于记录所有导入失败的数据记录及失败原因

  /**
   * Represents a log file that provides a summary of the import operation. These logs contain // 表示提供导入操作汇总的日志文件，包含导入过程的聚合统计信息和整体结果
   * aggregated statistics and overall results of the import process.
   */
  SUMMARY // 汇总日志类型，用于记录导入操作的统计信息和整体执行结果
}