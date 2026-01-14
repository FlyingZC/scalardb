package com.scalar.db.dataloader.cli.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.scalar.db.dataloader.core.DataLoaderError;
import java.util.Map;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CommandLineInputUtilsTest { // 测试类：验证CommandLineInputUtils工具类的命令行输入解析和验证功能

  @Test
  public void parseKeyValue_validKeyValue_ShouldReturnEntry() { // 测试方法：验证解析有效的键值对字符串能正确返回Map.Entry对象
    Map.Entry<String, String> result = CommandLineInputUtils.parseKeyValue("foo=bar"); // 调用工具类方法解析键值对字符串"foo=bar"

    assertEquals("foo", result.getKey()); // 断言键为"foo"
    assertEquals("bar", result.getValue()); // 断言值为"bar"
  }

  @Test
  public void parseKeyValue_whitespaceTrimmed_ShouldReturnTrimmedEntry() { // 测试方法：验证解析带空格的键值对字符串能正确去除前后空格
    Map.Entry<String, String> result = CommandLineInputUtils.parseKeyValue("  key  =  value  "); // 调用工具类方法解析带前后空格的键值对字符串

    assertEquals("key", result.getKey()); // 断言键去除空格后为"key"
    assertEquals("value", result.getValue()); // 断言值去除空格后为"value"
  }

  @Test
  public void parseKeyValue_nullInput_ShouldThrowException() { // 测试方法：验证输入为null时应抛出IllegalArgumentException异常
    assertThrows(IllegalArgumentException.class, () -> CommandLineInputUtils.parseKeyValue(null)); // 断言调用方法时传入null会抛出IllegalArgumentException
  }

  @Test
  public void parseKeyValue_emptyInput_ShouldThrowException() { // 测试方法：验证输入为空字符串时应抛出IllegalArgumentException异常
    assertThrows(IllegalArgumentException.class, () -> CommandLineInputUtils.parseKeyValue(" ")); // 断言调用方法时传入空格字符串会抛出IllegalArgumentException
  }

  @Test
  public void parseKeyValue_missingEquals_ShouldThrowException() { // 测试方法：验证缺少等号时应抛出IllegalArgumentException异常
    assertThrows(
        IllegalArgumentException.class, () -> CommandLineInputUtils.parseKeyValue("keyvalue")); // 断言调用方法时传入不包含等号的字符串会抛出IllegalArgumentException
  }

  @Test
  public void parseKeyValue_emptyKey_ShouldThrowException() { // 测试方法：验证键为空时应抛出IllegalArgumentException异常
    assertThrows(
        IllegalArgumentException.class, () -> CommandLineInputUtils.parseKeyValue(" =value")); // 断言调用方法时传入键为空的字符串会抛出IllegalArgumentException
  }

  @Test
  public void parseKeyValue_emptyValue_ShouldThrowException() { // 测试方法：验证值为空时应抛出IllegalArgumentException异常
    assertThrows(
        IllegalArgumentException.class, () -> CommandLineInputUtils.parseKeyValue("key= ")); // 断言调用方法时传入值为空的字符串会抛出IllegalArgumentException
  }

  @Test
  public void parseKeyValue_multipleEquals_ShouldParseFirstOnly() { // 测试方法：验证包含多个等号时只使用第一个等号作为分隔符
    Map.Entry<String, String> result = CommandLineInputUtils.parseKeyValue("key=val=ue"); // 调用工具类方法解析包含多个等号的键值对字符串

    assertEquals("key", result.getKey()); // 断言键为"key"
    assertEquals("val=ue", result.getValue()); // 断言值为"val=ue"（第一个等号后的所有内容）
  }

  @Test
  void splitByDelimiter_validSplit_shouldReturnArray() { // 测试方法：验证使用分隔符分割字符串能正确返回数组
    String[] result = CommandLineInputUtils.splitByDelimiter("a=b", "=", 2); // 调用工具类方法使用等号分割字符串，限制分割次数为2
    assertArrayEquals(new String[] {"a", "b"}, result); // 断言返回的数组为["a", "b"]
  }

  @Test
  void splitByDelimiter_multipleDelimiters_shouldSplitAll() { // 测试方法：验证包含多个分隔符时能全部分割
    String[] result = CommandLineInputUtils.splitByDelimiter("a=b=c", "=", 0); // 调用工具类方法使用等号分割字符串，限制分割次数为0表示无限制
    assertArrayEquals(new String[] {"a", "b", "c"}, result); // 断言返回的数组为["a", "b", "c"]
  }

  @Test
  void splitByDelimiter_nullValue_shouldThrowException() { // 测试方法：验证输入值为null时应抛出NullPointerException异常
    NullPointerException exception =
        assertThrows(
            NullPointerException.class, () -> CommandLineInputUtils.splitByDelimiter(null, "=", 2)); // 断言调用方法时传入null值会抛出NullPointerException
    assertTrue(
        exception.getMessage().contains(DataLoaderError.SPLIT_INPUT_VALUE_NULL.buildMessage())); // 断言异常消息包含输入值为null的错误信息
  }

  @Test
  void splitByDelimiter_nullDelimiter_shouldThrowException() { // 测试方法：验证分隔符为null时应抛出NullPointerException异常
    NullPointerException exception =
        assertThrows(
            NullPointerException.class,
            () -> CommandLineInputUtils.splitByDelimiter("a=b", null, 2)); // 断言调用方法时传入null分隔符会抛出NullPointerException
    assertTrue(
        exception.getMessage().contains(DataLoaderError.SPLIT_INPUT_DELIMITER_NULL.buildMessage())); // 断言异常消息包含分隔符为null的错误信息
  }

  @Test
  public void validatePositiveValue_positiveValue_shouldNotThrowException() { // 测试方法：验证正数值不应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    int positiveValue = 5; // 设置正数值为5

    // Act & Assert - No exception should be thrown
    assertDoesNotThrow(
        () ->
            CommandLineInputUtils.validatePositiveValue(
                commandLine, positiveValue, DataLoaderError.INVALID_DATA_CHUNK_SIZE)); // 断言验证正数值5不会抛出异常
  }

  @Test
  public void validatePositiveValue_one_shouldNotThrowException() { // 测试方法：验证最小正数值1不应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    int minimumPositiveValue = 1; // 设置最小正数值为1

    // Act & Assert - No exception should be thrown
    assertDoesNotThrow(
        () ->
            CommandLineInputUtils.validatePositiveValue(
                commandLine, minimumPositiveValue, DataLoaderError.INVALID_DATA_CHUNK_SIZE)); // 断言验证正数值1不会抛出异常
  }

  @Test
  public void validatePositiveValue_zero_shouldThrowException() { // 测试方法：验证零值应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    int zeroValue = 0; // 设置零值为0
    DataLoaderError error = DataLoaderError.INVALID_DATA_CHUNK_SIZE; // 设置错误类型为无效数据块大小

    // Act & Assert
    CommandLine.ParameterException exception =
        assertThrows(
            CommandLine.ParameterException.class,
            () -> CommandLineInputUtils.validatePositiveValue(commandLine, zeroValue, error)); // 断言验证零值会抛出ParameterException

    // Verify the exception message contains the error message
    assertTrue(exception.getMessage().contains(error.buildMessage())); // 断言异常消息包含无效数据块大小的错误信息
  }

  @Test
  public void validatePositiveValue_negativeValue_shouldThrowException() { // 测试方法：验证负数值应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    int negativeValue = -5; // 设置负数值为-5
    DataLoaderError error = DataLoaderError.INVALID_TRANSACTION_SIZE; // 设置错误类型为无效事务大小

    // Act & Assert
    CommandLine.ParameterException exception =
        assertThrows(
            CommandLine.ParameterException.class,
            () -> CommandLineInputUtils.validatePositiveValue(commandLine, negativeValue, error)); // 断言验证负数值会抛出ParameterException

    // Verify the exception message contains the error message
    assertTrue(exception.getMessage().contains(error.buildMessage())); // 断言异常消息包含无效事务大小的错误信息
  }

  @Test
  public void validatePositiveValue_differentErrorTypes_shouldUseCorrectErrorMessage() { // 测试方法：验证不同错误类型应使用正确的错误消息
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    int negativeValue = -1; // 设置负数值为-1

    // Act & Assert for DATA_LOADER_INVALID_MAX_THREADS
    CommandLine.ParameterException exception1 =
        assertThrows(
            CommandLine.ParameterException.class,
            () ->
                CommandLineInputUtils.validatePositiveValue(
                    commandLine, negativeValue, DataLoaderError.INVALID_MAX_THREADS)); // 断言验证负数值会抛出ParameterException，使用无效最大线程数错误类型
    assertTrue(
        exception1.getMessage().contains(DataLoaderError.INVALID_MAX_THREADS.buildMessage())); // 断言异常消息包含无效最大线程数的错误信息

    // Act & Assert for DATA_LOADER_INVALID_DATA_CHUNK_QUEUE_SIZE
    CommandLine.ParameterException exception2 =
        assertThrows(
            CommandLine.ParameterException.class,
            () ->
                CommandLineInputUtils.validatePositiveValue(
                    commandLine, negativeValue, DataLoaderError.INVALID_DATA_CHUNK_QUEUE_SIZE)); // 断言验证负数值会抛出ParameterException，使用无效数据块队列大小错误类型
    assertTrue(
        exception2
            .getMessage()
            .contains(DataLoaderError.INVALID_DATA_CHUNK_QUEUE_SIZE.buildMessage())); // 断言异常消息包含无效数据块队列大小的错误信息
  }

  @Test
  public void validateDeprecatedOptionPair_onlyDeprecatedSpecified_shouldNotThrowException() { // 测试方法：验证仅指定已弃用选项时不应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    CommandLine.ParseResult parseResult = mock(CommandLine.ParseResult.class); // 模拟解析结果对象
    when(commandLine.getParseResult()).thenReturn(parseResult); // 设置CommandLine返回模拟的解析结果
    when(parseResult.hasMatchedOption("--old-option")).thenReturn(true); // 设置解析结果包含已弃用选项
    when(parseResult.hasMatchedOption("--new-option")).thenReturn(false); // 设置解析结果不包含新选项
    when(parseResult.hasMatchedOption("-n")).thenReturn(false); // 设置解析结果不包含新选项的短形式

    // Act & Assert - No exception should be thrown
    assertDoesNotThrow(
        () ->
            CommandLineInputUtils.validateDeprecatedOptionPair(
                commandLine, "--old-option", "--new-option", "-n")); // 断言仅指定已弃用选项不会抛出异常
  }

  @Test
  public void validateDeprecatedOptionPair_onlyNewOptionSpecified_shouldNotThrowException() { // 测试方法：验证仅指定新选项时不应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    CommandLine.ParseResult parseResult = mock(CommandLine.ParseResult.class); // 模拟解析结果对象
    when(commandLine.getParseResult()).thenReturn(parseResult); // 设置CommandLine返回模拟的解析结果
    when(parseResult.hasMatchedOption("--old-option")).thenReturn(false); // 设置解析结果不包含已弃用选项
    when(parseResult.hasMatchedOption("--new-option")).thenReturn(true); // 设置解析结果包含新选项
    when(parseResult.hasMatchedOption("-n")).thenReturn(false); // 设置解析结果不包含新选项的短形式

    // Act & Assert - No exception should be thrown
    assertDoesNotThrow(
        () ->
            CommandLineInputUtils.validateDeprecatedOptionPair(
                commandLine, "--old-option", "--new-option", "-n")); // 断言仅指定新选项不会抛出异常
  }

  @Test
  public void
      validateDeprecatedOptionPair_onlyNewOptionShortFormSpecified_shouldNotThrowException() { // 测试方法：验证仅指定新选项的短形式时不应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    CommandLine.ParseResult parseResult = mock(CommandLine.ParseResult.class); // 模拟解析结果对象
    when(commandLine.getParseResult()).thenReturn(parseResult); // 设置CommandLine返回模拟的解析结果
    when(parseResult.hasMatchedOption("--old-option")).thenReturn(false); // 设置解析结果不包含已弃用选项
    when(parseResult.hasMatchedOption("--new-option")).thenReturn(false); // 设置解析结果不包含新选项
    when(parseResult.hasMatchedOption("-n")).thenReturn(true); // 设置解析结果包含新选项的短形式

    // Act & Assert - No exception should be thrown
    assertDoesNotThrow(
        () ->
            CommandLineInputUtils.validateDeprecatedOptionPair(
                commandLine, "--old-option", "--new-option", "-n")); // 断言仅指定新选项的短形式不会抛出异常
  }

  @Test
  public void validateDeprecatedOptionPair_neitherSpecified_shouldNotThrowException() { // 测试方法：验证两个选项都未指定时不应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    CommandLine.ParseResult parseResult = mock(CommandLine.ParseResult.class); // 模拟解析结果对象
    when(commandLine.getParseResult()).thenReturn(parseResult); // 设置CommandLine返回模拟的解析结果
    when(parseResult.hasMatchedOption("--old-option")).thenReturn(false); // 设置解析结果不包含已弃用选项
    when(parseResult.hasMatchedOption("--new-option")).thenReturn(false); // 设置解析结果不包含新选项
    when(parseResult.hasMatchedOption("-n")).thenReturn(false); // 设置解析结果不包含新选项的短形式

    // Act & Assert - No exception should be thrown
    assertDoesNotThrow(
        () ->
            CommandLineInputUtils.validateDeprecatedOptionPair(
                commandLine, "--old-option", "--new-option", "-n")); // 断言两个选项都未指定不会抛出异常
  }

  @Test
  public void validateDeprecatedOptionPair_bothSpecified_shouldThrowException() { // 测试方法：验证同时指定已弃用选项和新选项时应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    CommandLine.ParseResult parseResult = mock(CommandLine.ParseResult.class); // 模拟解析结果对象
    when(commandLine.getParseResult()).thenReturn(parseResult); // 设置CommandLine返回模拟的解析结果
    when(parseResult.hasMatchedOption("--old-option")).thenReturn(true); // 设置解析结果包含已弃用选项
    when(parseResult.hasMatchedOption("--new-option")).thenReturn(true); // 设置解析结果包含新选项
    when(parseResult.hasMatchedOption("-n")).thenReturn(false); // 设置解析结果不包含新选项的短形式

    // Act & Assert
    CommandLine.ParameterException exception =
        assertThrows(
            CommandLine.ParameterException.class,
            () ->
                CommandLineInputUtils.validateDeprecatedOptionPair(
                    commandLine, "--old-option", "--new-option", "-n")); // 断言同时指定已弃用选项和新选项会抛出ParameterException

    // Verify the exception message contains the error message
    assertTrue(
        exception
            .getMessage()
            .contains(
                DataLoaderError.DEPRECATED_AND_NEW_OPTION_BOTH_SPECIFIED.buildMessage(
                    "--old-option", "--new-option", "--new-option"))); // 断言异常消息包含同时指定已弃用选项和新选项的错误信息
  }

  @Test
  public void
      validateDeprecatedOptionPair_deprecatedAndNewShortFormSpecified_shouldThrowException() { // 测试方法：验证同时指定已弃用选项和新选项的短形式时应抛出异常
    // Arrange
    CommandLine commandLine = mock(CommandLine.class); // 模拟CommandLine对象
    CommandLine.ParseResult parseResult = mock(CommandLine.ParseResult.class); // 模拟解析结果对象
    when(commandLine.getParseResult()).thenReturn(parseResult); // 设置CommandLine返回模拟的解析结果
    when(parseResult.hasMatchedOption("--old-option")).thenReturn(true); // 设置解析结果包含已弃用选项
    when(parseResult.hasMatchedOption("--new-option")).thenReturn(false); // 设置解析结果不包含新选项
    when(parseResult.hasMatchedOption("-n")).thenReturn(true); // 设置解析结果包含新选项的短形式

    // Act & Assert
    CommandLine.ParameterException exception =
        assertThrows(
            CommandLine.ParameterException.class,
            () ->
                CommandLineInputUtils.validateDeprecatedOptionPair(
                    commandLine, "--old-option", "--new-option", "-n")); // 断言同时指定已弃用选项和新选项的短形式会抛出ParameterException

    // Verify the exception message contains the error message
    assertTrue(
        exception
            .getMessage()
            .contains(
                DataLoaderError.DEPRECATED_AND_NEW_OPTION_BOTH_SPECIFIED.buildMessage(
                    "--old-option", "--new-option", "--new-option"))); // 断言异常消息包含同时指定已弃用选项和新选项的错误信息
  }
}