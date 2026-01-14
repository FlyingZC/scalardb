package com.scalar.db.dataloader.core.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class DecimalUtilTest { // DecimalUtil工具类的单元测试类，用于测试将浮点数转换为非科学计数法字符串的功能
  @Test
  void convertToNonScientific_withValidDoubleValue_shouldReturnProperStringValue() { // 测试方法：验证当传入有效的Double类型值时，convertToNonScientific方法能正确返回非科学计数法格式的字符串
    String expectedValue = "340.55"; // 定义期望的字符串结果值，用于后续断言比较
    Double value = 340.55; // 定义待测试的Double类型输入值
    Assertions.assertEquals(expectedValue, DecimalUtil.convertToNonScientific(value)); // 断言验证：调用DecimalUtil.convertToNonScientific方法转换value，结果应等于expectedValue
  }

  @Test
  void convertToNonScientific_withValidFloatValue_shouldReturnProperStringValue() { // 测试方法：验证当传入有效的Float类型值时，convertToNonScientific方法能正确返回非科学计数法格式的字符串
    String expectedValue = "356"; // 定义期望的字符串结果值，用于后续断言比较
    Float value = 356F; // 定义待测试的Float类型输入值，使用F后缀表示float类型
    Assertions.assertEquals(expectedValue, DecimalUtil.convertToNonScientific(value)); // 断言验证：调用DecimalUtil.convertToNonScientific方法转换value，结果应等于expectedValue
  }
}
