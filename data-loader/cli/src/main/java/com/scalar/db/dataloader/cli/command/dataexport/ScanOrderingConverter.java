package com.scalar.db.dataloader.cli.command.dataexport;

import com.scalar.db.api.Scan;
import com.scalar.db.dataloader.cli.util.CommandLineInputUtils;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import picocli.CommandLine;

/**
 * A {@link picocli.CommandLine.ITypeConverter} implementation that converts a comma-separated
 * string of column-order pairs into a list of {@link com.scalar.db.api.Scan.Ordering} objects.
 *
 * <p>This converter is used to parse CLI arguments for scan ordering in ScalarDB-based
 * applications. The input string must contain one or more key-value pairs in the format {@code
 * column=order}, separated by commas. The {@code order} must be a valid {@link
 * com.scalar.db.api.Scan.Ordering.Order} enum value, such as {@code ASC} or {@code DESC}
 * (case-insensitive).
 *
 * <p>Example input: {@code "name=asc,age=desc"} results in a list containing {@code
 * Scan.Ordering.asc("name")} and {@code Scan.Ordering.desc("age")}.
 *
 * <p>Invalid formats or unrecognized order values will result in an {@link
 * IllegalArgumentException}.
 */
public class ScanOrderingConverter implements CommandLine.ITypeConverter<List<Scan.Ordering>> { // 实现picocli的ITypeConverter接口，用于将命令行参数字符串转换为Scan.Ordering对象列表，支持解析逗号分隔的列名-排序方向键值对
  /**
   * Converts a comma-separated string of key-value pairs into a list of {@link
   * com.scalar.db.api.Scan.Ordering} objects. Each pair must be in the format "column=order", where
   * "order" is a valid enum value of {@link com.scalar.db.api.Scan.Ordering} (e.g., ASC or DESC,
   * case-insensitive).
   *
   * @param value the comma-separated key-value string to convert
   * @return a list of {@link com.scalar.db.api.Scan.Ordering} objects constructed from the input
   * @throws IllegalArgumentException if parsing fails due to invalid format or enum value
   */
  @Override // 重写ITypeConverter接口的convert方法，将命令行参数字符串转换为Scan.Ordering对象列表
  public List<Scan.Ordering> convert(String value) { // 转换方法入口，接收命令行参数字符串，返回Scan.Ordering对象列表
    return Arrays.stream(CommandLineInputUtils.splitByDelimiter(value, ",", 0)) // 使用工具类按逗号分割字符串，转换为流处理，支持处理多个键值对
        .map(CommandLineInputUtils::parseKeyValue) // 将每个键值对字符串解析为Map.Entry对象，提取列名和排序方向
        .map( // 对每个键值对进行转换，创建对应的Scan.Ordering对象
            entry -> { // lambda表达式开始，处理单个键值对
              String columnName = entry.getKey(); // 从Map.Entry中提取列名，用于指定排序的字段
              Scan.Ordering.Order sortOrder = // 声明排序方向变量，用于存储解析后的排序枚举值
                  Scan.Ordering.Order.valueOf(entry.getValue().trim().toUpperCase()); // 将排序方向字符串转为大写并去除空格，然后转换为Order枚举值（ASC或DESC）
              return sortOrder == Scan.Ordering.Order.ASC // 判断排序方向是否为升序
                  ? Scan.Ordering.asc(columnName) // 如果是升序，创建升序的Scan.Ordering对象
                  : Scan.Ordering.desc(columnName); // 如果是降序，创建降序的Scan.Ordering对象
            }) // lambda表达式结束
        .collect(Collectors.toList()); // 将流中的所有Scan.Ordering对象收集到List中返回
  } // convert方法结束
}
