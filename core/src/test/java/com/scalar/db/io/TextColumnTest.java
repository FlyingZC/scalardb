package com.scalar.db.io; // 定义包名，该类位于ScalarDB框架的io子包中，负责处理数据列的输入输出操作

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写流畅的断言语句
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证是否抛出特定异常

import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法

public class TextColumnTest { // 测试类，专门用于验证TextColumn类的功能正确性，覆盖了创建、空值处理、复制和比较等核心场景

  @Test // 标记该方法为JUnit测试用例
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试TextColumn.of()工厂方法，验证传入正常值时是否能正确创建并返回设置的值
    // Arrange // 准备阶段，用于初始化测试数据和对象，本测试无需额外准备

    // Act // 执行阶段，调用被测试的方法
    TextColumn column = TextColumn.of("col", "text"); // 使用工厂方法创建一个名为"col"、值为"text"的TextColumn实例

    // Assert // 断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional值是否存在（非空）
    assertThat(column.getValue().get()).isEqualTo("text"); // 验证Optional中的值是否为"text"
    assertThat(column.getTextValue()).isEqualTo("text"); // 验证直接获取的文本值是否为"text"
    assertThat(column.getDataType()).isEqualTo(DataType.TEXT); // 验证数据类型是否为TEXT类型
    assertThat(column.hasNullValue()).isFalse(); // 验证是否不包含空值
    assertThat(column.getValueAsObject()).isEqualTo("text"); // 验证以Object形式获取的值是否为"text"
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为整数
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为长整数
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为浮点数
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为双精度浮点数
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为Blob值
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为ByteBuffer
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为字节数组
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为日期
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为时间
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为时间戳
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为带时区的时间戳
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
  } // 测试方法结束

  @Test // 标记该方法为JUnit测试用例
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试TextColumn.ofNull()工厂方法，验证创建空值列时是否能正确处理
    // Arrange // 准备阶段，用于初始化测试数据和对象，本测试无需额外准备

    // Act // 执行阶段，调用被测试的方法
    TextColumn column = TextColumn.ofNull("col"); // 使用工厂方法创建一个名为"col"的空值TextColumn实例

    // Assert // 断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证Optional值是否不存在（为空）
    assertThat(column.getTextValue()).isNull(); // 验证直接获取的文本值是否为null
    assertThat(column.getDataType()).isEqualTo(DataType.TEXT); // 验证数据类型是否为TEXT类型
    assertThat(column.hasNullValue()).isTrue(); // 验证是否包含空值
    assertThat(column.getValueAsObject()).isNull(); // 验证以Object形式获取的值是否为null
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为整数
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为长整数
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为浮点数
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为双精度浮点数
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为Blob值
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为ByteBuffer
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为字节数组
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为日期
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为时间
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为时间戳
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()方法时抛出UnsupportedOperationException异常，因为空值TEXT类型不支持转换为带时区的时间戳
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
  } // 测试方法结束

  @Test // 标记该方法为JUnit测试用例
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试TextColumn.copyWith()方法，验证复制列时是否保留原值但使用新名称
    // Arrange // 准备阶段，用于初始化测试数据和对象，本测试无需额外准备

    // Act // 执行阶段，调用被测试的方法
    TextColumn column = TextColumn.of("col", "text").copyWith("col2"); // 创建一个TextColumn实例，然后使用copyWith()方法复制并修改名称为"col2"

    // Assert // 断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col2"); // 验证列名是否已更改为"col2"
    assertThat(column.getValue()).isPresent(); // 验证Optional值是否存在（非空）
    assertThat(column.getValue().get()).isEqualTo("text"); // 验证Optional中的值是否仍为"text"
    assertThat(column.getTextValue()).isEqualTo("text"); // 验证直接获取的文本值是否仍为"text"
    assertThat(column.getDataType()).isEqualTo(DataType.TEXT); // 验证数据类型是否仍为TEXT类型
    assertThat(column.hasNullValue()).isFalse(); // 验证是否不包含空值
    assertThat(column.getValueAsObject()).isEqualTo("text"); // 验证以Object形式获取的值是否仍为"text"
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为整数
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为长整数
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为浮点数
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为双精度浮点数
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为Blob值
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为ByteBuffer
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为字节数组
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为日期
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为时间
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为时间戳
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()方法时抛出UnsupportedOperationException异常，因为TEXT类型不支持转换为带时区的时间戳
        .isInstanceOf(UnsupportedOperationException.class); // 继续上行的异常类型断言
  } // 测试方法结束

  @Test // 标记该方法为JUnit测试用例
  public void compareTo_ShouldReturnProperResults() { // 测试TextColumn的compareTo()方法，验证文本列的比较功能是否符合预期
    // Arrange // 准备阶段，用于初始化测试数据和对象
    TextColumn column = TextColumn.of("col", "aaa"); // 创建一个名为"col"、值为"aaa"的TextColumn实例作为基准

    // Act Assert // 执行和断言阶段，直接验证比较结果
    assertThat(column.compareTo(TextColumn.of("col", "aaa"))).isEqualTo(0); // 验证与相同值的列比较返回0（相等）
    assertThat(column.compareTo(TextColumn.of("col", "aaaa"))).isLessThan(0); // 验证与更长字符串的列比较返回负数（小于）
    assertThat(column.compareTo(TextColumn.of("col", "aa"))).isGreaterThan(0); // 验证与更短字符串的列比较返回正数（大于）
    assertThat(column.compareTo(TextColumn.ofNull("col"))).isGreaterThan(0); // 验证与空值列比较返回正数（非空值大于空值）
  } // 测试方法结束
} // 测试类结束