package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class IntColumnTest { // IntColumn类的单元测试类，用于测试整数类型列的各种操作，包括创建、获取值、类型转换、比较等核心功能

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试IntColumn.of()工厂方法，验证传入正确的列名和整数值时，能够正确创建IntColumn对象并返回设置的值
    // Arrange // 准备阶段，本测试无需特别准备测试数据

    // Act // 执行阶段，使用静态工厂方法of创建名为"col"、值为10的IntColumn列对象
    IntColumn column = IntColumn.of("col", 10);

    // Assert // 断言阶段，验证创建的IntColumn对象的各项属性和方法行为是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional包装的值是否存在
    assertThat(column.getValue().get()).isEqualTo(10); // 验证Optional中的实际值是否为10
    assertThat(column.getIntValue()).isEqualTo(10); // 验证getIntValue()方法返回的整数值是否为10
    assertThat(column.getDataType()).isEqualTo(DataType.INT); // 验证数据类型是否为INT
    assertThat(column.hasNullValue()).isFalse(); // 验证是否为空值，应为false
    assertThat(column.getValueAsObject()).isEqualTo(10); // 验证作为对象获取的值是否为10
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为布尔值
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为长整型
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为浮点型
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为双精度型
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为文本类型
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为二进制大对象类型
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为ByteBuffer类型的二进制数据
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为字节数组类型的二进制数据
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为日期类型
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为时间类型
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为时间戳类型
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为带时区的时间戳类型
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试IntColumn.ofNull()工厂方法，验证创建空值的IntColumn对象时，能够正确处理NULL值并返回预期的默认行为
    // Arrange // 准备阶段，本测试无需特别准备测试数据

    // Act // 执行阶段，使用静态工厂方法ofNull创建名为"col"的空值IntColumn列对象
    IntColumn column = IntColumn.ofNull("col");

    // Assert // 断言阶段，验证创建的空值IntColumn对象的各项属性和方法行为是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证Optional包装的值是否不存在（即为空）
    assertThat(column.getIntValue()).isEqualTo(0); // 验证getIntValue()方法返回的默认整数值是否为0
    assertThat(column.getDataType()).isEqualTo(DataType.INT); // 验证数据类型是否为INT
    assertThat(column.hasNullValue()).isTrue(); // 验证是否为空值，应为true
    assertThat(column.getValueAsObject()).isNull(); // 验证作为对象获取的值是否为null
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为布尔值
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为长整型
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为浮点型
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为双精度型
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为文本类型
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为二进制大对象类型
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为ByteBuffer类型的二进制数据
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为字节数组类型的二进制数据
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为日期类型
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为时间类型
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为时间戳类型
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为带时区的时间戳类型
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试IntColumn.copyWith()方法，验证复制列对象并更改列名时，能够保留原始值但使用新的列名
    // Arrange // 准备阶段，本测试无需特别准备测试数据

    // Act // 执行阶段，创建IntColumn对象后调用copyWith方法将其列名从"col"复制并更改为"col2"
    IntColumn column = IntColumn.of("col", 10).copyWith("col2");

    // Assert // 断言阶段，验证复制后的IntColumn对象列名已更改，但值和其他属性保持不变
    assertThat(column.getName()).isEqualTo("col2"); // 验证列名是否已更改为"col2"
    assertThat(column.getValue()).isPresent(); // 验证Optional包装的值是否存在
    assertThat(column.getValue().get()).isEqualTo(10); // 验证Optional中的实际值是否仍为10（保持不变）
    assertThat(column.getIntValue()).isEqualTo(10); // 验证getIntValue()方法返回的整数值是否仍为10
    assertThat(column.getDataType()).isEqualTo(DataType.INT); // 验证数据类型是否为INT
    assertThat(column.hasNullValue()).isFalse(); // 验证是否为空值，应为false
    assertThat(column.getValueAsObject()).isEqualTo(10); // 验证作为对象获取的值是否仍为10
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为布尔值
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为长整型
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为浮点型
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为双精度型
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为文本类型
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为二进制大对象类型
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为ByteBuffer类型的二进制数据
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为字节数组类型的二进制数据
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为日期类型
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为时间类型
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为时间戳类型
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常，因为IntColumn不支持转换为带时区的时间戳类型
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试IntColumn.compareTo()方法，验证IntColumn对象之间的比较逻辑是否正确，包括相等、大于、小于以及与NULL值的比较
    // Arrange // 准备阶段，创建一个值为100的IntColumn对象作为比较基准
    IntColumn column = IntColumn.of("col", 100);

    // Act Assert // 执行并断言阶段，验证compareTo方法在不同情况下的返回值是否符合预期
    assertThat(column.compareTo(IntColumn.of("col", 100))).isEqualTo(0); // 验证与相同值(100)的列比较，返回0表示相等
    assertThat(column.compareTo(IntColumn.of("col", 200))).isLessThan(0); // 验证与更大值(200)的列比较，返回负数表示当前值小于目标值
    assertThat(column.compareTo(IntColumn.of("col", 0))).isGreaterThan(0); // 验证与更小值(0)的列比较，返回正数表示当前值大于目标值
    assertThat(column.compareTo(IntColumn.ofNull("col"))).isGreaterThan(0); // 验证与空值列比较，返回正数表示非NULL值大于NULL值
  }
}