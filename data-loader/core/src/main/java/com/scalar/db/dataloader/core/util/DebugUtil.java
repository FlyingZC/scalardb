package com.scalar.db.dataloader.core.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A utility class for debugging purposes, providing methods to log runtime memory usage.
 *
 * <p>This class is typically used to log memory usage at various stages of an application's
 * execution to help diagnose memory-related issues or understand memory consumption patterns.
 */
public class DebugUtil { // 调试工具类，用于记录运行时内存使用情况，帮助诊断内存相关问题或理解内存消耗模式

  private static final Logger logger = LoggerFactory.getLogger(DebugUtil.class); // 静态日志记录器，用于输出内存使用信息到日志系统

  /**
   * log memory usage
   *
   * @param stage stage of process
   */
  public static void logMemoryUsage(String stage) { // 静态方法，用于记录指定阶段的内存使用情况，包括已用内存和最大内存
    Runtime runtime = Runtime.getRuntime(); // 获取Java运行时实例，用于查询内存相关信息
    long usedMemory = runtime.totalMemory() - runtime.freeMemory(); // 计算已用内存大小，等于总内存减去空闲内存
    long maxMemory = runtime.maxMemory(); // 获取JVM可用的最大内存大小

    logger.info( // 使用INFO级别日志记录内存使用情况
        "Memory usage at {}: Used Memory = {} MB, Max Memory = {} MB", // 日志消息模板，包含阶段名称、已用内存和最大内存
        stage, // 当前处理阶段的标识符，用于区分不同时间点的内存状态
        formatMemorySize(usedMemory), // 将已用内存字节数格式化为MB单位的字符串
        formatMemorySize(maxMemory)); // 将最大内存字节数格式化为MB单位的字符串
  }

  /**
   * Converts the given memory size in bytes to a human-readable string in megabytes.
   *
   * @param size the memory size in bytes
   * @return the formatted memory size in megabytes, rounded to two decimal places
   */
  private static String formatMemorySize(long size) { // 私有静态方法，将内存字节数转换为易读的MB单位字符串，保留两位小数
    return String.format("%.2f", size / (1024.0 * 1024.0)); // 使用格式化字符串将字节数除以1024*1024转换为MB，并保留两位小数
  }
}
