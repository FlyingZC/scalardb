package com.scalar.db.dataloader.cli.command.dataexport;

import com.scalar.db.dataloader.cli.util.CommandLineInputUtils;
import com.scalar.db.dataloader.core.ColumnKeyValue;
import com.scalar.db.dataloader.core.DataLoaderError;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import picocli.CommandLine;

/**
 * Converts a string representation of multiple key-value pairs into a list of {@link
 * ColumnKeyValue} objects. // 该类负责将字符串表示的多个键值对转换为ColumnKeyValue对象列表，是scalardb数据加载器命令行工具中的类型转换器
 *
 * <p>The expected format for the input string is: {@code key1=value1,key2=value2,...}. Each // 输入字符串的预期格式为key1=value1,key2=value2,...，每个键值对用逗号分隔，且必须遵循key=value格式
 * key-value pair should be separated by a comma, and each pair must follow the "key=value" format. // 每个键值对之间用逗号分隔，每个键值对必须遵循key=value的格式规范
 *
 * <p>Example usage: // 使用示例
 *
 * <pre>
 *   MultiColumnKeyValueConverter converter = new MultiColumnKeyValueConverter(); // 创建转换器实例
 *   List&lt;ColumnKeyValue&gt; result = converter.convert("name=John,age=30,city=New York"); // 调用convert方法解析键值对字符串
 * </pre>
 */
public class MultiColumnKeyValueConverter // 多列键值转换器类，实现picocli的ITypeConverter接口，用于命令行参数类型转换
    implements CommandLine.ITypeConverter<List<ColumnKeyValue>> { // 实现CommandLine的类型转换器接口，将字符串转换为ColumnKeyValue列表

  /**
   * Converts a comma-separated string of key-value pairs into a list of {@link ColumnKeyValue} // 将逗号分隔的键值对字符串转换为ColumnKeyValue对象列表，是核心转换方法
   * objects.
   *
   * @param keyValue the input string in the format {@code key1=value1,key2=value2,...} // 输入参数keyValue为键值对字符串，格式为key1=value1,key2=value2,...
   * @return a list of {@link ColumnKeyValue} objects representing the parsed key-value pairs // 返回解析后的ColumnKeyValue对象列表，每个对象包含键和值
   * @throws IllegalArgumentException if the input is null, empty, or contains invalid formatting // 当输入为null、空字符串或格式无效时抛出IllegalArgumentException异常
   */
  @Override // 覆盖接口方法，实现类型转换逻辑
  public List<ColumnKeyValue> convert(String keyValue) { // 转换方法，接收键值对字符串参数，返回ColumnKeyValue列表
    if (keyValue == null || keyValue.trim().isEmpty()) { // 检查输入是否为null或空字符串，进行输入验证
      throw new IllegalArgumentException( // 抛出非法参数异常，表示输入无效
          DataLoaderError.NULL_OR_EMPTY_KEY_VALUE_INPUT.buildMessage()); // 构建并返回具体的错误消息，提示用户输入为空或null
    }
    return Arrays.stream(CommandLineInputUtils.splitByDelimiter(keyValue, ",", 0)) // 将字符串按逗号分隔成字符串数组，创建流进行处理，splitByDelimiter处理分隔逻辑
        .map(CommandLineInputUtils::parseKeyValue) // 将每个字符串解析为键值对entry对象，parseKeyValue处理key=value格式解析
        .map(entry -> new ColumnKeyValue(entry.getKey(), entry.getValue())) // 将entry对象转换为ColumnKeyValue对象，提取键和值进行构造
        .collect(Collectors.toList()); // 将流中的所有ColumnKeyValue对象收集到List中返回，完成转换
  }
}
