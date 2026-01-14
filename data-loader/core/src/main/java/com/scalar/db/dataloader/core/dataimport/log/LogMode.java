package com.scalar.db.dataloader.core.dataimport.log;

/**
 * Log modes available for import logging. Determines how logs are organized and written during the
 * import process.
 */
public enum LogMode { // 日志模式枚举类，定义了数据导入过程中日志的组织和写入方式，用于控制日志文件的创建策略
  /**
   * Logs all import-related messages into a single log file. Useful for centralized and sequential
   * log analysis.
   */
  SINGLE_FILE, // 单文件日志模式，将所有导入相关的日志消息写入同一个日志文件，适用于集中式和顺序的日志分析场景

  /**
   * Splits logs into separate files for each data chunk being imported. Useful for parallel
   * processing and debugging individual chunks independently.
   */
  SPLIT_BY_DATA_CHUNK // 按数据块分割日志模式，为每个正在导入的数据块创建独立的日志文件，适用于并行处理和独立调试各个数据块的场景
}
