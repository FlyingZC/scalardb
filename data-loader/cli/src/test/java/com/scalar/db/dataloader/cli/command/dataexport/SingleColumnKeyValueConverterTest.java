package com.scalar.db.dataloader.cli.command.dataexport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.scalar.db.dataloader.core.ColumnKeyValue;
import org.junit.jupiter.api.Test;

class SingleColumnKeyValueConverterTest { // 单列键值转换器的单元测试类，用于验证将字符串格式（如"name=value"）转换为ColumnKeyValue对象的正确性

  private final SingleColumnKeyValueConverter converter = new SingleColumnKeyValueConverter(); // 被测试的转换器实例，用于执行字符串到ColumnKeyValue对象的转换操作

  @Test
  void convert_ValidInput_ReturnsColumnKeyValue() { // 测试用例：验证标准格式的输入字符串能正确转换为ColumnKeyValue对象
    String input = "name=John Doe"; // 准备标准格式的测试输入，包含列名和值，用等号分隔
    ColumnKeyValue expected = new ColumnKeyValue("name", "John Doe"); // 创建预期的ColumnKeyValue对象作为测试基准
    ColumnKeyValue result = converter.convert(input); // 调用转换器将输入字符串转换为ColumnKeyValue对象
    assertEquals(expected.getColumnName(), result.getColumnName()); // 验证转换结果的列名是否与预期一致
    assertEquals(expected.getColumnValue(), result.getColumnValue()); // 验证转换结果的列值是否与预期一致
  }

  @Test
  void convert_ValidInputWithExtraSpaces_ReturnsColumnKeyValue() { // 测试用例：验证包含多余空格的输入字符串能正确处理并转换为ColumnKeyValue对象
    String input = "  age  =  25  "; // 准备包含前后及中间多余空格的测试输入
    ColumnKeyValue expected = new ColumnKeyValue("age", "25"); // 创建预期的ColumnKeyValue对象，列名和值应去除空格
    ColumnKeyValue result = converter.convert(input); // 调用转换器处理包含空格的输入字符串
    assertEquals(expected.getColumnName(), result.getColumnName()); // 验证转换结果的列名已正确去除空格
    assertEquals(expected.getColumnValue(), result.getColumnValue()); // 验证转换结果的列值已正确去除空格
  }

  @Test
  void convert_InvalidInputMissingValue_ThrowsIllegalArgumentException() { // 测试用例：验证缺少值的输入字符串应抛出IllegalArgumentException异常
    String input = "name="; // 准备缺少值部分的无效输入
    assertThrows(IllegalArgumentException.class, () -> converter.convert(input)); // 验证转换器对无效输入抛出IllegalArgumentException异常
  }

  @Test
  void convert_InvalidInputMissingKey_ThrowsIllegalArgumentException() { // 测试用例：验证缺少键名的输入字符串应抛出IllegalArgumentException异常
    String input = "=John Doe"; // 准备缺少键名的无效输入
    assertThrows(IllegalArgumentException.class, () -> converter.convert(input)); // 验证转换器对无效输入抛出IllegalArgumentException异常
  }

  @Test
  void convert_InvalidInputMissingEquals_ThrowsIllegalArgumentException() { // 测试用例：验证缺少等号分隔符的输入字符串应抛出IllegalArgumentException异常
    String input = "nameJohn Doe"; // 准备缺少等号分隔符的无效输入
    assertThrows(IllegalArgumentException.class, () -> converter.convert(input)); // 验证转换器对无效输入抛出IllegalArgumentException异常
  }

  @Test
  void convert_ValidInputMultipleEquals_Returns() { // 测试用例：验证包含多个等号的输入字符串能正确处理（值部分允许包含等号）
    String input = "name=John=Doe"; // 准备包含多个等号的测试输入，第一个等号为分隔符，后续等号作为值的一部分
    ColumnKeyValue expected = new ColumnKeyValue("name", "John=Doe"); // 创建预期的ColumnKeyValue对象，值部分包含等号
    ColumnKeyValue result = converter.convert(input); // 调用转换器处理包含多个等号的输入字符串
    assertEquals(expected.getColumnName(), result.getColumnName()); // 验证转换结果的列名正确
    assertEquals(expected.getColumnValue(), result.getColumnValue()); // 验证转换结果的列值正确保留了等号
  }

  @Test
  void convert_NullValue_ThrowsIllegalArgumentException() { // 测试用例：验证null输入应抛出IllegalArgumentException异常
    assertThrows(IllegalArgumentException.class, () -> converter.convert(null)); // 验证转换器对null输入抛出IllegalArgumentException异常
  }
}
