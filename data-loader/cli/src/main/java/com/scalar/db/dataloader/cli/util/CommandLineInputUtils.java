package com.scalar.db.dataloader.cli.util;

import com.scalar.db.dataloader.core.DataLoaderError;
import org.apache.commons.lang3.StringUtils;
import picocli.CommandLine;

import java.util.AbstractMap;
import java.util.Map;
import java.util.Objects;

public class CommandLineInputUtils { // 命令行输入工具类，用于解析和验证命令行参数，提供键值对解析、字符串分割、正数验证和废弃选项互斥验证等功能

  /**
   * Parses a single key-value pair from a string in the format "key=value".
   *
   * @param keyValue the key-value string to parse
   * @return a {@link java.util.Map.Entry} representing the parsed key-value pair
   * @throws IllegalArgumentException if the input is null, empty, or not in the expected format
   */
  public static Map.Entry<String, String> parseKeyValue(String keyValue) { // 解析键值对字符串，将 "key=value" 格式的字符串转换为 Map.Entry 对象，用于处理命令行参数中的配置项
    if (StringUtils.isBlank(keyValue)) { // 检查输入字符串是否为空或空白，防止无效输入
      throw new IllegalArgumentException(
              DataLoaderError.NULL_OR_EMPTY_KEY_VALUE_INPUT.buildMessage()); // 抛出异常提示键值对输入为空
    }

    String[] parts = splitByDelimiter(keyValue, "=", 2); // 使用等号作为分隔符分割字符串，限制分割次数为2，确保只分割第一个等号

    if (parts.length != 2 || parts[0].trim().isEmpty() || parts[1].trim().isEmpty()) { // 验证分割结果是否有效，必须包含键和值两部分，且都不能为空
      throw new IllegalArgumentException(
              DataLoaderError.INVALID_KEY_VALUE_INPUT.buildMessage(keyValue)); // 抛出异常提示键值对格式无效
    }
    return new AbstractMap.SimpleEntry<>(parts[0].trim(), parts[1].trim()); // 返回去除首尾空格后的键值对 Map.Entry 对象
  }

  /**
   * Splits a string based on the provided delimiter.
   *
   * @param value     the string to split
   * @param delimiter the delimiter to use
   * @param limit     the maximum number of elements in the result (same behavior as String.split() with
   *                  limit)
   * @return an array of split values
   * @throws NullPointerException if value or delimiter is null
   */
  public static String[] splitByDelimiter(String value, String delimiter, int limit) { // 根据指定的分隔符分割字符串，提供参数校验和错误处理，用于解析命令行参数中的复杂值
    Objects.requireNonNull(value, DataLoaderError.SPLIT_INPUT_VALUE_NULL.buildMessage()); // 校验输入字符串不为空，否则抛出异常
    Objects.requireNonNull(delimiter, DataLoaderError.SPLIT_INPUT_DELIMITER_NULL.buildMessage()); // 校验分隔符不为空，否则抛出异常
    return value.split(delimiter, limit); // 使用 Java String 的 split 方法分割字符串，limit 参数控制分割次数
  }

  /**
   * Validates that a given integer value is positive. If the value is less than 1, it throws a
   * {@link picocli.CommandLine.ParameterException} with the specified error message.
   *
   * @param commandLine the {@link CommandLine} instance used to provide context for the exception
   * @param value       the integer value to validate
   * @param error       the error that is thrown when the value is invalid
   */
  public static void validatePositiveValue(
          CommandLine commandLine, int value, DataLoaderError error) { // 验证整数值是否为正数，用于确保命令行参数中的数值选项（如线程数、批量大小等）符合业务要求
    if (value < 1) { // 检查值是否小于1，即非正数
      throw new CommandLine.ParameterException(commandLine, error.buildMessage()); // 抛出 picocli 参数异常，提供友好的错误信息
    }
  }

  /**
   * Validates that a deprecated option and its replacement are not both specified. If both options
   * are detected, it throws a {@link picocli.CommandLine.ParameterException} with an appropriate
   * error message.
   *
   * @param commandLine      the {@link CommandLine} instance used to provide context for the exception
   * @param deprecatedOption the deprecated option name
   * @param newOption        the new option name
   * @param newOptionShort   the short form of the new option name
   * @throws CommandLine.ParameterException if both deprecated and new options are specified
   */
  public static void validateDeprecatedOptionPair(
          CommandLine commandLine, String deprecatedOption, String newOption, String newOptionShort) { // 验证废弃选项和新选项不能同时指定，用于命令行参数迁移时的兼容性检查，防止用户混淆使用新旧选项
    boolean hasDeprecated = commandLine.getParseResult().hasMatchedOption(deprecatedOption); // 检查是否使用了废弃的选项
    boolean hasNew =
            commandLine.getParseResult().hasMatchedOption(newOption)
                    || commandLine.getParseResult().hasMatchedOption(newOptionShort); // 检查是否使用了新选项的长格式或短格式

    if (hasDeprecated && hasNew) { // 如果同时使用了废弃选项和新选项
      throw new CommandLine.ParameterException(
              commandLine,
              DataLoaderError.DEPRECATED_AND_NEW_OPTION_BOTH_SPECIFIED.buildMessage(
                      deprecatedOption, newOption, newOption)); // 抛出异常提示不能同时使用废弃选项和新选项，引导用户使用新选项
    }
  }
}