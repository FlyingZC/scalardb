package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class FloatColumnTest { // FloatColumn类的单元测试类，用于测试ScalarDB框架中浮点数类型列的各种操作，包括创建、获取值、类型转换、比较等核心功能

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试FloatColumn.of()工厂方法，验证传入合法浮点数值时，能够正确创建FloatColumn对象并返回设置的值
    // Arrange // 准备阶段，用于初始化测试数据和对象，此处为空，直接在Act阶段创建

    // Act // 执行阶段，调用被测试的方法FloatColumn.of()创建一个名为"col"、值为1.23F的FloatColumn对象
    FloatColumn column = FloatColumn.of("col", 1.23F); // 创建FloatColumn对象，列名为"col"，浮点数值为1.23F

    // Assert // 断言阶段，验证执行结果是否符合预期，检查列名、值、数据类型、空值标志以及各种类型转换方法的行为
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional值是否存在，非空值应返回true
    assertThat(column.getValue().get()).isEqualTo(1.23F); // 验证Optional中的值是否为1.23F
    assertThat(column.getFloatValue()).isEqualTo(1.23F); // 验证getFloatValue()方法返回的浮点值是否为1.23F
    assertThat(column.getDataType()).isEqualTo(DataType.FLOAT); // 验证数据类型是否为FLOAT
    assertThat(column.hasNullValue()).isFalse(); // 验证hasNullValue()方法是否返回false，表示不是空值
    assertThat(column.getValueAsObject()).isEqualTo(1.23F); // 验证getValueAsObject()方法返回的Object类型值是否为1.23F
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为整数值
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为长整型值
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()应抛出UnsupportedOperationException异常，虽然可以转换，但ScalarDB设计上FloatColumn不允许直接获取double值
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为文本值
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为Blob值
    assertThatThrownBy(column::getBlobValueAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为ByteBuffer类型
    assertThatThrownBy(column::getBlobValueAsBytes).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为字节数组
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为日期值
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为时间值
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为时间戳值
    assertThatThrownBy(column::getTimestampTZValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为带时区的时间戳值
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试FloatColumn.ofNull()工厂方法，验证创建空值FloatColumn对象时的行为
    // Arrange // 准备阶段，用于初始化测试数据和对象，此处为空，直接在Act阶段创建

    // Act // 执行阶段，调用被测试的方法FloatColumn.ofNull()创建一个名为"col"的空值FloatColumn对象
    FloatColumn column = FloatColumn.ofNull("col"); // 创建空值的FloatColumn对象，列名为"col"

    // Assert // 断言阶段，验证执行结果是否符合预期，检查空值状态、默认值以及各种类型转换方法的异常行为
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证Optional值是否不存在，空值应返回false
    assertThat(column.getFloatValue()).isEqualTo(0.0F); // 验证getFloatValue()方法返回的默认浮点值是否为0.0F，空值时返回默认值
    assertThat(column.getDataType()).isEqualTo(DataType.FLOAT); // 验证数据类型是否为FLOAT，即使是空值类型也不变
    assertThat(column.hasNullValue()).isTrue(); // 验证hasNullValue()方法是否返回true，表示是空值
    assertThat(column.getValueAsObject()).isNull(); // 验证getValueAsObject()方法返回的Object类型值是否为null
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为整数值
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为长整型值
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()应抛出UnsupportedOperationException异常，虽然可以转换，但ScalarDB设计上FloatColumn不允许直接获取double值
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为文本值
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为Blob值
    assertThatThrownBy(column::getBlobValueAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为ByteBuffer类型
    assertThatThrownBy(column::getBlobValueAsBytes).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为字节数组
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为日期值
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为时间值
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为时间戳值
    assertThatThrownBy(column::getTimestampTZValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为带时区的时间戳值
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试copyWith()方法，验证复制FloatColumn对象时能够保留原值但更改列名
    // Arrange // 准备阶段，用于初始化测试数据和对象，此处为空，直接在Act阶段创建

    // Act // 执行阶段，先创建FloatColumn对象，然后调用copyWith()方法复制并更改列名为"col2"
    FloatColumn column = FloatColumn.of("col", 1.23F).copyWith("col2"); // 创建FloatColumn对象并复制，新列名为"col2"，值保持不变仍为1.23F

    // Assert // 断言阶段，验证复制后的对象列名已更改，但值、数据类型、空值标志等属性保持不变
    assertThat(column.getName()).isEqualTo("col2"); // 验证列名是否已更改为"col2"
    assertThat(column.getValue()).isPresent(); // 验证Optional值是否存在，复制后仍为非空值
    assertThat(column.getValue().get()).isEqualTo(1.23F); // 验证Optional中的值是否仍为1.23F，复制后值不变
    assertThat(column.getFloatValue()).isEqualTo(1.23F); // 验证getFloatValue()方法返回的浮点值是否仍为1.23F
    assertThat(column.getDataType()).isEqualTo(DataType.FLOAT); // 验证数据类型是否仍为FLOAT，复制后类型不变
    assertThat(column.hasNullValue()).isFalse(); // 验证hasNullValue()方法是否返回false，复制后空值状态不变
    assertThat(column.getValueAsObject()).isEqualTo(1.23F); // 验证getValueAsObject()方法返回的Object类型值是否仍为1.23F
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为布尔值
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为整数值
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为长整型值
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()应抛出UnsupportedOperationException异常，虽然可以转换，但ScalarDB设计上FloatColumn不允许直接获取double值
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为文本值
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为Blob值
    assertThatThrownBy(column::getBlobValueAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为ByteBuffer类型
    assertThatThrownBy(column::getBlobValueAsBytes).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为字节数组
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为日期值
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为时间值
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为时间戳值
    assertThatThrownBy(column::getTimestampTZValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()应抛出UnsupportedOperationException异常，因为FloatColumn不支持转换为带时区的时间戳值
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo()方法，验证FloatColumn对象之间的比较逻辑，包括相等、大于、小于以及与空值的比较
    // Arrange // 准备阶段，创建一个基准FloatColumn对象，值为1.0F，用于后续比较操作
    FloatColumn column = FloatColumn.of("col", 1.0F); // 创建基准FloatColumn对象，列名为"col"，值为1.0F

    // Act Assert // 执行和断言阶段，验证compareTo()方法在不同比较场景下的返回值是否符合预期
    assertThat(column.compareTo(FloatColumn.of("col", 1.0F))).isEqualTo(0); // 验证与相同值的FloatColumn比较应返回0，表示相等
    assertThat(column.compareTo(FloatColumn.of("col", 2.0F))).isLessThan(0); // 验证与更大值的FloatColumn比较应返回负数，表示当前值小于比较对象
    assertThat(column.compareTo(FloatColumn.of("col", 0.0F))).isGreaterThan(0); // 验证与更小值的FloatColumn比较应返回正数，表示当前值大于比较对象
    assertThat(column.compareTo(FloatColumn.ofNull("col"))).isGreaterThan(0); // 验证与空值FloatColumn比较应返回正数，表示非空值大于空值，这是ScalarDB的比较规则
  }
}
