package com.scalar.db.dataloader.core.util;

/** Utils for csv data manipulation */
public class CsvUtil { // CSV数据操作工具类，提供CSV数据处理相关的静态工具方法，用于data-loader模块中CSV数据的解析和处理

  /**
   * Remove the last character in the string builder if it's a delimiter
   *
   * @param stringBuilder String builder instance
   * @param delimiter Delimiter character used in the CSV content
   */
  public static void removeTrailingDelimiter(StringBuilder stringBuilder, String delimiter) { // 静态工具方法，用于移除StringBuilder末尾的CSV分隔符，避免CSV行尾出现多余的分隔符
    if (stringBuilder.substring(stringBuilder.length() - 1).equals(delimiter)) { // 检查StringBuilder的最后一个字符是否为指定的分隔符
      stringBuilder.setLength(stringBuilder.length() - 1); // 如果是分隔符，则通过设置长度来移除最后一个字符，实现去除末尾分隔符
    }
  }
}
