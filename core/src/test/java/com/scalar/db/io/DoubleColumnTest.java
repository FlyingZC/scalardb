package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class DoubleColumnTest { // DoubleColumn类的单元测试类，用于测试DoubleColumn列类型的各种功能，包括创建、获取值、类型转换、比较操作等

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试DoubleColumn.of()工厂方法，验证当传入合法的列名和double值时，是否正确返回设置的值
    // Arrange // 准备测试数据，此处为空，因为测试数据在Act阶段创建

    // Act // 执行被测试的操作，创建一个名为"col"且值为1.23的DoubleColumn实例
    DoubleColumn column = DoubleColumn.of("col", 1.23);

    // Assert // 验证操作结果，检查DoubleColumn实例的所有属性和行为是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional包装的值是否存在
    assertThat(column.getValue().get()).isEqualTo(1.23); // 验证Optional中的实际值是否为1.23
    assertThat(column.getDoubleValue()).isEqualTo(1.23); // 验证getDoubleValue()方法返回的double值是否为1.23
    assertThat(column.getDataType()).isEqualTo(DataType.DOUBLE); // 验证数据类型是否为DataType.DOUBLE
    assertThat(column.hasNullValue()).isFalse(); // 验证hasNullValue()返回false，表示该列不持有null值
    assertThat(column.getValueAsObject()).isEqualTo(1.23); // 验证以Object形式获取的值是否为1.23
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为boolean类型
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为int类型
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为bigint类型
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为float类型
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为text类型
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为blob类型
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为date类型
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为time类型
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出UnsupportedOperationException异常，因为DoubleColumn不支持转换为timestamp类型
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试DoubleColumn.ofNull()工厂方法，验证当传入合法的列名时，是否正确返回一个持有null值的DoubleColumn实例
    // Arrange // 准备测试数据，此处为空，因为测试数据在Act阶段创建

    // Act // 执行被测试的操作，创建一个名为"col"且值为null的DoubleColumn实例
    DoubleColumn column = DoubleColumn.ofNull("col");

    // Assert // 验证操作结果，检查null值DoubleColumn实例的所有属性和行为是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证Optional包装的值不存在（即值为null）
    assertThat(column.getDoubleValue()).isEqualTo(0.0); // 验证当值为null时，getDoubleValue()返回默认值0.0
    assertThat(column.getDataType()).isEqualTo(DataType.DOUBLE); // 验证数据类型是否为DataType.DOUBLE
    assertThat(column.hasNullValue()).isTrue(); // 验证hasNullValue()返回true，表示该列持有null值
    assertThat(column.getValueAsObject()).isNull(); // 验证以Object形式获取的值为null
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试copyWith()方法，验证是否能够复制DoubleColumn实例并更改列名，同时保持值不变
    // Arrange // 准备测试数据，此处为空，因为测试数据在Act阶段创建

    // Act // 执行被测试的操作，创建一个DoubleColumn实例并复制它，将列名改为"col2"
    DoubleColumn column = DoubleColumn.of("col", 1.23).copyWith("col2");

    // Assert // 验证操作结果，检查复制后的DoubleColumn实例属性是否符合预期
    assertThat(column.getName()).isEqualTo("col2"); // 验证新列名是否为"col2"
    assertThat(column.getValue()).isPresent(); // 验证Optional包装的值是否存在
    assertThat(column.getValue().get()).isEqualTo(1.23); // 验证Optional中的实际值是否为1.23（与原值相同）
    assertThat(column.getDoubleValue()).isEqualTo(1.23); // 验证getDoubleValue()方法返回的double值是否为1.23
    assertThat(column.getDataType()).isEqualTo(DataType.DOUBLE); // 验证数据类型是否为DataType.DOUBLE
    assertThat(column.hasNullValue()).isFalse(); // 验证hasNullValue()返回false，表示该列不持有null值
    assertThat(column.getValueAsObject()).isEqualTo(1.23); // 验证以Object形式获取的值是否为1.23
    assertThatThrownBy(column::getBooleanValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBooleanValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo()方法，验证DoubleColumn实例之间的比较操作是否正确
    // Arrange // 准备测试数据，创建一个值为1.0的DoubleColumn实例作为比较基准
    DoubleColumn column = DoubleColumn.of("col", 1.0D);

    // Act Assert // 执行比较操作并验证结果
    assertThat(column.compareTo(DoubleColumn.of("col", 1.0D))).isEqualTo(0); // 验证与相同值的DoubleColumn比较返回0，表示相等
    assertThat(column.compareTo(DoubleColumn.of("col", 2.0D))).isLessThan(0); // 验证与更大值的DoubleColumn比较返回负数，表示当前值小于目标值
    assertThat(column.compareTo(DoubleColumn.of("col", 0.0D))).isGreaterThan(0); // 验证与更小值的DoubleColumn比较返回正数，表示当前值大于目标值
    assertThat(column.compareTo(DoubleColumn.ofNull("col"))).isGreaterThan(0); // 验证与null值的DoubleColumn比较返回正数，表示非null值大于null值
  }
}