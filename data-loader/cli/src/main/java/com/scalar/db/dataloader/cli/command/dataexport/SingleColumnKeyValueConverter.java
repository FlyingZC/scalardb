package com.scalar.db.dataloader.cli.command.dataexport;

import static com.scalar.db.dataloader.cli.util.CommandLineInputUtils.parseKeyValue;

import com.scalar.db.dataloader.core.ColumnKeyValue;
import java.util.Map;
import picocli.CommandLine;

/**
 * Converts a string representation of a key-value pair into a {@link ColumnKeyValue} object. The
 * string format should be "key=value". // 将键值对的字符串表示形式转换为ColumnKeyValue对象，字符串格式应为"key=value"
 */
public class SingleColumnKeyValueConverter implements CommandLine.ITypeConverter<ColumnKeyValue> { // 实现CommandLine的ITypeConverter接口，用于将命令行输入的字符串转换为ColumnKeyValue对象，这是ScalarDB数据导出CLI工具中的转换器类，负责解析单个列的键值对输入

  /**
   * Converts a string representation of a key-value pair into a {@link ColumnKeyValue} object. // 将键值对的字符串表示形式转换为ColumnKeyValue对象，这是核心转换方法
   *
   * @param keyValue the string representation of the key-value pair in the format "key=value" // 键值对的字符串表示，格式为"key=value"
   * @return a {@link ColumnKeyValue} object representing the key-value pair // 表示该键值对的ColumnKeyValue对象，包含列名和值
   * @throws IllegalArgumentException if the input string is not in the expected format // 如果输入字符串不符合预期格式则抛出异常
   */
  @Override // 重写接口方法，实现自定义的类型转换逻辑
  public ColumnKeyValue convert(String keyValue) { // 接收命令行传入的键值对字符串，进行解析和转换
    Map.Entry<String, String> data = parseKeyValue(keyValue); // 使用工具类解析键值对字符串，分离出键和值，返回Map.Entry对象
    return new ColumnKeyValue(data.getKey(), data.getValue()); // 根据解析出的键和值创建并返回ColumnKeyValue对象，用于后续的数据导出操作
  }
}
