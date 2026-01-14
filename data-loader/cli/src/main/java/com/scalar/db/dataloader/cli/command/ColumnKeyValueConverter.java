package com.scalar.db.dataloader.cli.command;

import com.scalar.db.dataloader.core.ColumnKeyValue;
import picocli.CommandLine;

/**
 * Converts a string representation of a key-value pair into a {@link ColumnKeyValue} object. The // 将键值对的字符串表示形式转换为ColumnKeyValue对象，字符串格式应为"key=value"
 * string format should be "key=value".
 */
public class ColumnKeyValueConverter implements CommandLine.ITypeConverter<ColumnKeyValue> { // 实现Picocli的ITypeConverter接口，用于将命令行参数字符串转换为ColumnKeyValue对象，这是ScalarDB数据加载器CLI中的类型转换器

  /**
   * Converts a string representation of a key-value pair into a {@link ColumnKeyValue} object. // 将键值对的字符串表示形式转换为ColumnKeyValue对象
   *
   * @param keyValue the string representation of the key-value pair in the format "key=value" // 键值对的字符串表示，格式为"key=value"
   * @return a {@link ColumnKeyValue} object representing the key-value pair // 表示该键值对的ColumnKeyValue对象
   * @throws IllegalArgumentException if the input string is not in the expected format // 如果输入字符串不符合预期格式则抛出异常
   */
  @Override
  public ColumnKeyValue convert(String keyValue) { // 覆盖ITypeConverter接口的convert方法，将字符串解析为ColumnKeyValue对象
    if (keyValue == null) { // 检查输入字符串是否为null
      throw new IllegalArgumentException("Key-value cannot be null"); // 如果为null则抛出非法参数异常，提示键值不能为空
    }
    String[] parts = keyValue.split("=", 2); // 使用等号分割字符串，limit参数为2表示最多分割成两部分，确保value中可以包含等号
    if (parts.length != 2 || parts[0].trim().isEmpty() || parts[1].trim().isEmpty()) { // 验证分割结果：必须有两部分，且键和值去除空格后都不能为空
      throw new IllegalArgumentException("Invalid key-value format: " + keyValue); // 如果格式不符合要求则抛出异常，提示格式无效并显示原始输入
    }
    String columnName = parts[0].trim(); // 提取键部分并去除首尾空格，得到列名
    String value = parts[1].trim(); // 提取值部分并去除首尾空格，得到列值
    return new ColumnKeyValue(columnName, value); // 使用解析出的列名和列值创建并返回ColumnKeyValue对象
  }
}
