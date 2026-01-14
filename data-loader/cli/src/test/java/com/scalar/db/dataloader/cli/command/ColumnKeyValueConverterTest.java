package com.scalar.db.dataloader.cli.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.scalar.db.dataloader.core.ColumnKeyValue;
import org.junit.jupiter.api.Test;

class ColumnKeyValueConverterTest { // ColumnKeyValueConverter的单元测试类，用于验证键值对字符串转换器的各种输入场景和异常处理逻辑

  private final ColumnKeyValueConverter converter = new ColumnKeyValueConverter(); // 创建ColumnKeyValueConverter测试实例，用于调用被测试的convert方法

  @Test
  void convert_ValidInput_ReturnsColumnKeyValue() { // 测试用例：验证标准格式的键值对输入能够正确转换为ColumnKeyValue对象
    String input = "name=John Doe"; // 准备测试输入字符串，格式为"列名=列值"，包含空格的值
    ColumnKeyValue expected = new ColumnKeyValue("name", "John Doe"); // 创建期望的ColumnKeyValue对象，列名为"name"，列值为"John Doe"
    ColumnKeyValue result = converter.convert(input); // 调用转换器的convert方法，将输入字符串转换为ColumnKeyValue对象
    assertEquals(expected.getColumnName(), result.getColumnName()); // 断言转换结果的列名与期望值相等
    assertEquals(expected.getColumnValue(), result.getColumnValue()); // 断言转换结果的列值与期望值相等
  }

  @Test
  void convert_ValidInputWithExtraSpaces_ReturnsColumnKeyValue() { // 测试用例：验证包含多余空格的键值对输入能够正确去除空格并转换
    String input = "  age  =  25  "; // 准备测试输入字符串，键和值前后都有多余空格
    ColumnKeyValue expected = new ColumnKeyValue("age", "25"); // 创建期望的ColumnKeyValue对象，列名和列值都不包含空格
    ColumnKeyValue result = converter.convert(input); // 调用转换器的convert方法，验证能够正确处理并去除多余空格
    assertEquals(expected.getColumnName(), result.getColumnName()); // 断言转换结果去除空格后的列名与期望值相等
    assertEquals(expected.getColumnValue(), result.getColumnValue()); // 断言转换结果去除空格后的列值与期望值相等
  }

  @Test
  void convert_InvalidInputMissingValue_ThrowsIllegalArgumentException() { // 测试用例：验证缺少值的情况能够抛出IllegalArgumentException异常
    String input = "name="; // 准备无效输入字符串，只有列名和等号，缺少列值
    assertThrows(IllegalArgumentException.class, () -> converter.convert(input)); // 断言调用convert方法时会抛出IllegalArgumentException异常
  }

  @Test
  void convert_InvalidInputMissingKey_ThrowsIllegalArgumentException() { // 测试用例：验证缺少键的情况能够抛出IllegalArgumentException异常
    String input = "=John Doe"; // 准备无效输入字符串，只有等号和列值，缺少列名
    assertThrows(IllegalArgumentException.class, () -> converter.convert(input)); // 断言调用convert方法时会抛出IllegalArgumentException异常
  }

  @Test
  void convert_InvalidInputMissingEquals_ThrowsIllegalArgumentException() { // 测试用例：验证缺少等号分隔符的情况能够抛出IllegalArgumentException异常
    String input = "nameJohn Doe"; // 准备无效输入字符串，列名和列值之间没有等号分隔符
    assertThrows(IllegalArgumentException.class, () -> converter.convert(input)); // 断言调用convert方法时会抛出IllegalArgumentException异常
  }

  @Test
  void convert_ValidInputMultipleEquals_Returns() { // 测试用例：验证值中包含等号的情况能够正确处理，因为split使用limit=2参数
    String input = "name=John=Doe"; // 准备测试输入字符串，列值中包含等号字符
    ColumnKeyValue expected = new ColumnKeyValue("name", "John=Doe"); // 创建期望的ColumnKeyValue对象，列值保留包含的等号
    ColumnKeyValue result = converter.convert(input); // 调用转换器的convert方法，验证只按第一个等号分割
    assertEquals(expected.getColumnName(), result.getColumnName()); // 断言转换结果的列名与期望值相等
    assertEquals(expected.getColumnValue(), result.getColumnValue()); // 断言转换结果的列值（包含等号）与期望值相等
  }

  @Test
  void convert_NullValue_ThrowsIllegalArgumentException() { // 测试用例：验证null输入能够抛出IllegalArgumentException异常
    assertThrows(IllegalArgumentException.class, () -> converter.convert(null)); // 断言传入null参数时convert方法会抛出IllegalArgumentException异常
  }
}