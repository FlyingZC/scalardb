package com.scalar.db.dataloader.core.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Unit tests for CsvUtils */
class CsvUtilTest { // CsvUtil工具类的单元测试类，用于测试CSV处理工具方法的功能正确性

  @Test
  void removeTrailingDelimiter_HasTrailingDelimiter_ShouldRemoveDelimiter() { // 测试方法：验证当字符串末尾存在指定分隔符时，removeTrailingDelimiter方法能够正确移除该分隔符
    StringBuilder stringBuilder = new StringBuilder(); // 创建StringBuilder对象用于构建可变字符串
    stringBuilder.append("testing;"); // 向StringBuilder中追加带有末尾分号的测试字符串
    CsvUtil.removeTrailingDelimiter(stringBuilder, ";"); // 调用CsvUtil工具类的removeTrailingDelimiter方法，移除末尾的分号分隔符
    assertThat(stringBuilder.toString()).isEqualTo("testing"); // 使用断言验证移除分隔符后的字符串是否等于预期的"testing"
  }

  @Test
  void removeTrailingDelimiter_DoesNotHaveTrailingDelimiter_ShouldNotRemoveAnything() { // 测试方法：验证当字符串末尾不存在指定分隔符时，removeTrailingDelimiter方法不会对字符串进行任何修改
    StringBuilder stringBuilder = new StringBuilder(); // 创建StringBuilder对象用于构建可变字符串
    stringBuilder.append("testing"); // 向StringBuilder中追加不带末尾分号的测试字符串
    CsvUtil.removeTrailingDelimiter(stringBuilder, ";"); // 调用CsvUtil工具类的removeTrailingDelimiter方法，尝试移除末尾的分号分隔符
    assertThat(stringBuilder.toString()).isEqualTo("testing"); // 使用断言验证字符串保持原样，未被修改，仍等于"testing"
  }
}
