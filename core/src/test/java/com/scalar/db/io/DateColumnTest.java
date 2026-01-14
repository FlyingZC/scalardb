package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DateColumnTest { // DateColumn类的单元测试类，用于测试日期类型列的各种功能，包括创建、复制、比较和边界值验证
  private static final LocalDate ANY_DATE = LocalDate.now(Clock.systemUTC()); // 使用UTC时钟获取当前日期作为测试用的任意日期值

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试DateColumn.of()方法：给定有效的日期值，应该返回正确设置的列对象
    // Arrange // 准备阶段：此处无额外准备

    // Act // 执行阶段：创建一个名为"col"的DateColumn对象，值为ANY_DATE
    DateColumn column = DateColumn.of("col", ANY_DATE);

    // Assert // 断言阶段：验证列对象的各个属性和方法返回值是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证值是否存在（非null）
    assertThat(column.getValue().get()).isEqualTo(ANY_DATE); // 验证获取的值是否等于设置的ANY_DATE
    assertThat(column.getDateValue()).isEqualTo(ANY_DATE); // 验证日期值是否等于ANY_DATE
    assertThat(column.getDataType()).isEqualTo(DataType.DATE); // 验证数据类型是否为DATE
    assertThat(column.hasNullValue()).isFalse(); // 验证是否非null值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_DATE); // 验证作为对象获取的值是否等于ANY_DATE
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试DateColumn.ofNull()方法：给定列名，应该返回一个null值的DateColumn对象
    // Arrange // 准备阶段：此处无额外准备

    // Act // 执行阶段：创建一个名为"col"的null值DateColumn对象
    DateColumn column = DateColumn.ofNull("col");

    // Assert // 断言阶段：验证列对象的各个属性和方法返回值是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证值是否不存在（为null）
    assertThat(column.getDateValue()).isNull(); // 验证日期值是否为null
    assertThat(column.getDataType()).isEqualTo(DataType.DATE); // 验证数据类型是否为DATE
    assertThat(column.hasNullValue()).isTrue(); // 验证是否为null值
    assertThat(column.getValueAsObject()).isNull(); // 验证作为对象获取的值是否为null
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试copyWith()方法：复制列对象并更改名称，应该返回相同值但不同名称的新列对象
    // Arrange // 准备阶段：此处无额外准备

    // Act // 执行阶段：创建一个DateColumn对象，然后复制并将其名称改为"col2"
    DateColumn column = DateColumn.of("col", ANY_DATE).copyWith("col2");

    // Assert // 断言阶段：验证新列对象的各个属性和方法返回值是否符合预期
    assertThat(column.getName()).isEqualTo("col2"); // 验证列名是否为"col2"
    assertThat(column.getValue()).isPresent(); // 验证值是否存在（非null）
    assertThat(column.getValue().get()).isEqualTo(ANY_DATE); // 验证获取的值是否等于原始的ANY_DATE
    assertThat(column.getDateValue()).isEqualTo(ANY_DATE); // 验证日期值是否等于原始的ANY_DATE
    assertThat(column.getDataType()).isEqualTo(DataType.DATE); // 验证数据类型是否为DATE
    assertThat(column.hasNullValue()).isFalse(); // 验证是否非null值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_DATE); // 验证作为对象获取的值是否等于原始的ANY_DATE
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用getBlobValueAsByteBuffer()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用getBlobValueAsBytes()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()应该抛出不支持操作异常
    assertThatThrownBy(column::getTimestampTZValue) // 验证调用getTimestampTZValue()应该抛出不支持操作异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo()方法：比较两个DateColumn对象，应该返回正确的比较结果
    // Arrange // 准备阶段：创建一个基准DateColumn对象
    DateColumn column = DateColumn.of("col", ANY_DATE);

    // Act Assert // 执行并断言阶段：验证compareTo()方法在不同情况下的返回值
    assertThat(column.compareTo(DateColumn.of("col", ANY_DATE))).isZero(); // 验证与相同日期比较应该返回0（相等）
    assertThat(column.compareTo(DateColumn.of("col", ANY_DATE.minusDays(1)))).isPositive(); // 验证与更早日期比较应该返回正数（当前日期更大）
    assertThat(column.compareTo(DateColumn.of("col", ANY_DATE.plusDays(1)))).isNegative(); // 验证与更晚日期比较应该返回负数（当前日期更小）
    assertThat(column.compareTo(DateColumn.ofNull("col"))).isPositive(); // 验证与null值比较应该返回正数（非null值更大）
  }

  @Test
  public void constructor_valueInsideRange_ShouldNotThrowException() { // 测试构造函数：当日期值在允许范围内时，不应该抛出异常
    // Act Assert // 执行并断言阶段：验证边界值不会抛出异常
    assertDoesNotThrow(() -> DateColumn.of("col", DateColumn.MIN_VALUE)); // 验证使用最小值创建DateColumn不会抛出异常
    assertDoesNotThrow(() -> DateColumn.of("col", DateColumn.MAX_VALUE)); // 验证使用最大值创建DateColumn不会抛出异常
  }

  @Test
  public void constructor_valueOutOfRange_ShouldThrowIllegalArgumentException() { // 测试构造函数：当日期值超出允许范围时，应该抛出IllegalArgumentException
    // Arrange // 准备阶段：创建超出范围的日期值
    LocalDate dateBeforeRangeMin = DateColumn.MIN_VALUE.minusDays(1); // 创建比最小值还早1天的日期
    LocalDate dateAfterRangeMax = DateColumn.MAX_VALUE.plusDays(1); // 创建比最大值还晚1天的日期

    // Act Assert // 执行并断言阶段：验证超出范围的值会抛出IllegalArgumentException
    assertThatThrownBy(() -> DateColumn.of("col", dateBeforeRangeMin)) // 验证使用小于最小值的日期创建DateColumn应该抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> DateColumn.of("col", dateAfterRangeMax)) // 验证使用大于最大值的日期创建DateColumn应该抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }
}
