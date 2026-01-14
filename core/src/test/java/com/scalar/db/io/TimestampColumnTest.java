package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.time.Clock;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class TimestampColumnTest { // 测试类，用于验证TimestampColumn类的各种行为，包括构造函数、值获取、比较、范围检查和精度验证
  private static final LocalDateTime ANY_TIMESTAMP =
      LocalDateTime.now(Clock.systemUTC()).withNano(123_000_000); // 定义一个固定的测试时间戳，使用UTC时区并将纳秒部分设置为123毫秒

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试TimestampColumn.of()方法，验证传入正常值时是否能正确设置并返回
    // Arrange // 准备阶段，无需额外设置

    // Act // 执行阶段，创建一个名为"col"的TimestampColumn对象，值为ANY_TIMESTAMP
    TimestampColumn column = TimestampColumn.of("col", ANY_TIMESTAMP);

    // Assert // 断言阶段，验证返回对象的各项属性和方法
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证Optional值是否存在
    assertThat(column.getValue().get()).isEqualTo(ANY_TIMESTAMP); // 验证Optional值是否等于设置的ANY_TIMESTAMP
    assertThat(column.getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证getTimestampValue()方法返回的值是否正确
    assertThat(column.getDataType()).isEqualTo(DataType.TIMESTAMP); // 验证数据类型是否为TIMESTAMP
    assertThat(column.hasNullValue()).isFalse(); // 验证是否不是null值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_TIMESTAMP); // 验证作为对象返回的值是否正确
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsBytes)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimestampTZValue)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试TimestampColumn.ofNull()方法，验证创建null值列时的行为
    // Arrange // 准备阶段，无需额外设置

    // Act // 执行阶段，创建一个名为"col"的null值TimestampColumn对象
    TimestampColumn column = TimestampColumn.ofNull("col");

    // Assert // 断言阶段，验证返回对象的各项属性和方法
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证Optional值是否不存在
    assertThat(column.getTimestampValue()).isNull(); // 验证getTimestampValue()方法返回的值是否为null
    assertThat(column.getDataType()).isEqualTo(DataType.TIMESTAMP); // 验证数据类型是否为TIMESTAMP
    assertThat(column.hasNullValue()).isTrue(); // 验证是否是null值
    assertThat(column.getValueAsObject()).isNull(); // 验证作为对象返回的值是否为null
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsBytes)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimestampTZValue)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试copyWith()方法，验证复制列并更改名称后的行为
    // Arrange // 准备阶段，无需额外设置

    // Act // 执行阶段，创建一个TimestampColumn对象，然后使用copyWith()方法复制并重命名为"col2"
    TimestampColumn column = TimestampColumn.of("col", ANY_TIMESTAMP).copyWith("col2");

    // Assert // 断言阶段，验证返回对象的各项属性和方法
    assertThat(column.getName()).isEqualTo("col2"); // 验证列名是否为"col2"
    assertThat(column.getValue()).isPresent(); // 验证Optional值是否存在
    assertThat(column.getValue().get()).isEqualTo(ANY_TIMESTAMP); // 验证Optional值是否等于原始的ANY_TIMESTAMP
    assertThat(column.getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证getTimestampValue()方法返回的值是否正确
    assertThat(column.getDataType()).isEqualTo(DataType.TIMESTAMP); // 验证数据类型是否为TIMESTAMP
    assertThat(column.hasNullValue()).isFalse(); // 验证是否不是null值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_TIMESTAMP); // 验证作为对象返回的值是否正确
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsByteBuffer)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getBlobValueAsBytes)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimeValue()会抛出UnsupportedOperationException异常
    assertThatThrownBy(column::getTimestampTZValue)
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()会抛出UnsupportedOperationException异常
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo()方法，验证时间戳列的比较逻辑
    // Arrange // 准备阶段，创建一个TimestampColumn对象用于比较
    TimestampColumn column = TimestampColumn.of("col", ANY_TIMESTAMP);

    // Act Assert // 执行并断言阶段，验证不同比较场景的结果
    assertThat(column.compareTo(TimestampColumn.of("col", ANY_TIMESTAMP))).isZero(); // 验证与相同时间戳比较返回0
    assertThat(column.compareTo(TimestampColumn.of("col", ANY_TIMESTAMP.minusHours(1))))
        .isPositive(); // 验证比早1小时的时间戳比较返回正数
    assertThat(column.compareTo(TimestampColumn.of("col", ANY_TIMESTAMP.plusDays(1)))).isNegative(); // 验证比晚1天的时间戳比较返回负数
    assertThat(column.compareTo(TimestampColumn.ofNull("col"))).isPositive(); // 验证与null值比较返回正数
  }

  @Test
  public void constructor_valueInsideRange_ShouldNotThrowException() { // 测试构造函数的范围检查，验证在允许范围内的值不会抛出异常
    // Act Assert // 执行并断言阶段，验证最小值和最大值边界情况
    assertDoesNotThrow(() -> TimestampColumn.of("col", TimestampColumn.MIN_VALUE)); // 验证最小值不会抛出异常
    assertDoesNotThrow(() -> TimestampColumn.of("col", TimestampColumn.MAX_VALUE)); // 验证最大值不会抛出异常
  }

  @Test
  public void constructor_valueOutOfRange_ShouldThrowIllegalArgumentException() { // 测试构造函数的范围检查，验证超出范围的值会抛出IllegalArgumentException
    // Arrange // 准备阶段，创建超出范围的时间戳值
    LocalDateTime dateBeforeRangeMin = TimestampColumn.MIN_VALUE.minusSeconds(1); // 创建比最小值早1秒的时间戳
    LocalDateTime dateAfterRangeMax = TimestampColumn.MAX_VALUE.plusSeconds(1); // 创建比最大值晚1秒的时间戳

    // Act Assert // 执行并断言阶段，验证超出范围的值会抛出异常
    assertThatThrownBy(() -> TimestampColumn.of("col", dateBeforeRangeMin))
        .isInstanceOf(IllegalArgumentException.class); // 验证早于最小值的值会抛出IllegalArgumentException
    assertThatThrownBy(() -> TimestampColumn.of("col", dateAfterRangeMax))
        .isInstanceOf(IllegalArgumentException.class); // 验证晚于最大值的值会抛出IllegalArgumentException
  }

  @Test
  public void constructor_valueWithSubMillisecondPrecision_ShouldThrowIllegalArgumentException() { // 测试构造函数的精度检查，验证亚毫秒精度会抛出IllegalArgumentException
    // Arrange // 准备阶段，创建不同精度的亚毫秒时间戳值
    LocalDateTime timestampWithThreeDigitNano =
        LocalDateTime.now(Clock.systemUTC()).withNano(123_456_789); // 创建纳秒精度为789的时间戳（亚毫秒）
    LocalDateTime timestampWithTwoDigitNano =
        LocalDateTime.now(Clock.systemUTC()).withNano(123_456_780); // 创建纳秒精度为780的时间戳（亚毫秒）
    LocalDateTime timestampWithOneDigitNano =
        LocalDateTime.now(Clock.systemUTC()).withNano(123_456_700); // 创建纳秒精度为700的时间戳（亚毫秒）
    LocalDateTime timestampWithThreeDigitMicro =
        LocalDateTime.now(Clock.systemUTC()).withNano(123_456_000); // 创建纳秒精度为000的时间戳（毫秒边界）
    LocalDateTime timestampWithTwoDigitMicro =
        LocalDateTime.now(Clock.systemUTC()).withNano(123_450_000); // 创建纳秒精度为000的时间戳（毫秒边界）
    LocalDateTime timestampWithOneDigitMicro =
        LocalDateTime.now(Clock.systemUTC()).withNano(123_400_700); // 创建纳秒精度为700的时间戳（亚毫秒）

    // Act Assert // 执行并断言阶段，验证亚毫秒精度的值会抛出异常
    assertThatThrownBy(() -> TimestampColumn.of("col", timestampWithThreeDigitNano))
        .isInstanceOf(IllegalArgumentException.class); // 验证纳秒精度为789会抛出IllegalArgumentException
    assertThatThrownBy(() -> TimestampColumn.of("col", timestampWithTwoDigitNano))
        .isInstanceOf(IllegalArgumentException.class); // 验证纳秒精度为780会抛出IllegalArgumentException
    assertThatThrownBy(() -> TimestampColumn.of("col", timestampWithOneDigitNano))
        .isInstanceOf(IllegalArgumentException.class); // 验证纳秒精度为700会抛出IllegalArgumentException
    assertThatThrownBy(() -> TimestampColumn.of("col", timestampWithThreeDigitMicro))
        .isInstanceOf(IllegalArgumentException.class); // 验证纳秒精度为000会抛出IllegalArgumentException（这里可能是测试用例设计问题）
    assertThatThrownBy(() -> TimestampColumn.of("col", timestampWithTwoDigitMicro))
        .isInstanceOf(IllegalArgumentException.class); // 验证纳秒精度为000会抛出IllegalArgumentException（这里可能是测试用例设计问题）
    assertThatThrownBy(() -> TimestampColumn.of("col", timestampWithOneDigitMicro))
        .isInstanceOf(IllegalArgumentException.class); // 验证纳秒精度为700会抛出IllegalArgumentException
  }
}