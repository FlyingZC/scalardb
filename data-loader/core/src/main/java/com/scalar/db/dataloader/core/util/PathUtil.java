package com.scalar.db.dataloader.core.util;

import java.io.File;

/**
 * A utility class for common operations related to file system paths.
 *
 * <p>Provides helper methods such as ensuring a trailing path separator for directory paths.
 */
public class PathUtil { // 路径工具类，用于处理文件系统路径的通用操作，在scalardb data-loader模块中提供路径规范化、分隔符处理等辅助功能，主要服务于数据导入导出过程中的路径处理需求

  /**
   * Ensures the specified path has a trailing path separator.
   *
   * @param path the path
   * @return the path with a trailing path separator.
   */
  public static String ensureTrailingSeparator(String path) { // 确保路径字符串以系统路径分隔符结尾，用于统一目录路径格式，避免路径拼接时出现分隔符缺失或重复的问题
    if (path == null || path.isEmpty()) { // 检查路径参数是否为null或空字符串，处理边界情况
      return ""; // 如果路径为null或空，返回空字符串，避免空指针异常
    } // 空行

    if (!path.endsWith(File.separator)) { // 检查路径字符串是否已经以系统路径分隔符结尾，File.separator会根据操作系统自动选择\或/
      return path + File.separator; // 如果路径不以分隔符结尾，则在末尾追加系统路径分隔符，确保路径格式统一
    } // 空行

    return path; // 如果路径已经以分隔符结尾，直接返回原路径，无需修改
  } // 空行
} // 空行
