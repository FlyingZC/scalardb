package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.time.Instant;
import java.time.temporal.ChronoField;
import org.junit.jupiter.api.Test;

class TimestampTZColumnTest { // 测试类：用于测试 TimestampTZColumn（带时区的时间戳列）的所有功能，包括构造函数、工厂方法、比较操作、边界值验证和精度验证
  private static final Instant ANY_TIMESTAMPTZ = Instant.ofEpochSecond(12354); // 静态常量：用于测试的任意时间戳值，表示从1970-01-01T00:00:00Z开始的12354秒

  @Test
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证 TimestampTZColumn.of() 工厂方法能否正确创建包含指定值的列对象
    // Arrange

    // Act
    TimestampTZColumn column = TimestampTZColumn.of("col", ANY_TIMESTAMPTZ); // 创建一个名为"col"的 TimestampTZColumn 对象，值为 ANY_TIMESTAMPTZ

    // Assert
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证 Optional 值是否存在（非空）
    assertThat(column.getValue().get()).isEqualTo(ANY_TIMESTAMPTZ); // 验证 Optional 中的值是否为 ANY_TIMESTAMPTZ
    assertThat(column.getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证 getTimestampTZValue() 方法返回的值是否为 ANY_TIMESTAMPTZ
    assertThat(column.getDataType()).isEqualTo(DataType.TIMESTAMPTZ); // 验证数据类型是否为 TIMESTAMPTZ（带时区时间戳类型）
    assertThat(column.hasNullValue()).isFalse(); // 验证是否不是 null 值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_TIMESTAMPTZ); // 验证作为对象返回的值是否为 ANY_TIMESTAMPTZ
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getIntValue() 应抛出 UnsupportedOperationException，因为时间戳不能转换为整数
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getBigIntValue() 应抛出 UnsupportedOperationException，因为时间戳不能转换为长整数
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getFloatValue() 应抛出 UnsupportedOperationException，因为时间戳不能转换为浮点数
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getDoubleValue() 应抛出 UnsupportedOperationException，因为时间戳不能转换为双精度浮点数
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTextValue() 应抛出 UnsupportedOperationException，因为时间戳不能直接转换为文本
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getBlobValue() 应抛出 UnsupportedOperationException，因为时间戳不能转换为二进制大对象
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用 getBlobValueAsByteBuffer() 应抛出 UnsupportedOperationException，因为时间戳不能转换为 ByteBuffer
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用 getBlobValueAsBytes() 应抛出 UnsupportedOperationException，因为时间戳不能转换为字节数组
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getDateValue() 应抛出 UnsupportedOperationException，因为时间戳不能转换为日期
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTimeValue() 应抛出 UnsupportedOperationException，因为时间戳不能转换为时间
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTimestampValue() 应抛出 UnsupportedOperationException，因为带时区时间戳不能转换为不带时区的时间戳
  }

  @Test
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证 TimestampTZColumn.ofNull() 工厂方法能否正确创建 null 值的列对象
    // Arrange

    // Act
    TimestampTZColumn column = TimestampTZColumn.ofNull("col"); // 创建一个名为"col"的 null 值 TimestampTZColumn 对象

    // Assert
    assertThat(column.getName()).isEqualTo("col"); // 验证列名是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证 Optional 值不存在（为空）
    assertThat(column.getTimestampTZValue()).isNull(); // 验证 getTimestampTZValue() 方法返回 null
    assertThat(column.getDataType()).isEqualTo(DataType.TIMESTAMPTZ); // 验证数据类型仍为 TIMESTAMPTZ
    assertThat(column.hasNullValue()).isTrue(); // 验证是否为 null 值
    assertThat(column.getValueAsObject()).isNull(); // 验证作为对象返回的值为 null
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getIntValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getBigIntValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getFloatValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getDoubleValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTextValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getBlobValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用 getBlobValueAsByteBuffer() 应抛出 UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用 getBlobValueAsBytes() 应抛出 UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getDateValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTimeValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTimestampValue() 应抛出 UnsupportedOperationException
  }

  @Test
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试方法：验证 copyWith() 方法能否正确创建具有相同值但不同列名的新列对象
    // Arrange

    // Act
    TimestampTZColumn column = TimestampTZColumn.of("col", ANY_TIMESTAMPTZ).copyWith("col2"); // 创建一个名为"col"的列，然后使用 copyWith() 方法创建一个名为"col2"的新列

    // Assert
    assertThat(column.getName()).isEqualTo("col2"); // 验证新列名是否为"col2"
    assertThat(column.getValue()).isPresent(); // 验证 Optional 值是否存在
    assertThat(column.getValue().get()).isEqualTo(ANY_TIMESTAMPTZ); // 验证 Optional 中的值是否为 ANY_TIMESTAMPTZ
    assertThat(column.getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证 getTimestampTZValue() 返回的值是否为 ANY_TIMESTAMPTZ
    assertThat(column.getDataType()).isEqualTo(DataType.TIMESTAMPTZ); // 验证数据类型是否为 TIMESTAMPTZ
    assertThat(column.hasNullValue()).isFalse(); // 验证是否不是 null 值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_TIMESTAMPTZ); // 验证作为对象返回的值是否为 ANY_TIMESTAMPTZ
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getIntValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getBigIntValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getFloatValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getDoubleValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTextValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getBlobValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getBlobValueAsByteBuffer) // 验证调用 getBlobValueAsByteBuffer() 应抛出 UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getBlobValueAsBytes) // 验证调用 getBlobValueAsBytes() 应抛出 UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getDateValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getTimeValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTimeValue() 应抛出 UnsupportedOperationException
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用 getTimestampValue() 应抛出 UnsupportedOperationException
  }

  @Test
  public void compareTo_ShouldReturnProperResults() { // 测试方法：验证 compareTo() 方法能否正确比较两个 TimestampTZColumn 对象
    // Arrange
    TimestampTZColumn column = TimestampTZColumn.of("col", ANY_TIMESTAMPTZ); // 创建一个名为"col"的列，值为 ANY_TIMESTAMPTZ

    // Act Assert
    assertThat(column.compareTo(TimestampTZColumn.of("col", ANY_TIMESTAMPTZ))).isZero(); // 验证与相同值的列比较应返回 0（相等）
    assertThat(column.compareTo(TimestampTZColumn.of("col", ANY_TIMESTAMPTZ.minusSeconds(1)))) // 验证与较小值的列比较应返回正数（当前值较大）
        .isPositive();
    assertThat(column.compareTo(TimestampTZColumn.of("col", ANY_TIMESTAMPTZ.plusSeconds(1)))) // 验证与较大值的列比较应返回负数（当前值较小）
        .isNegative();
    assertThat(column.compareTo(TimestampTZColumn.ofNull("col"))).isPositive(); // 验证与 null 值的列比较应返回正数（非 null 值大于 null）
  }

  @Test
  public void constructor_valueInsideRange_ShouldNotThrowException() { // 测试方法：验证构造函数在值处于有效范围内时不应抛出异常
    // Act Assert
    assertDoesNotThrow(() -> TimestampTZColumn.of("col", TimestampTZColumn.MIN_VALUE)); // 验证使用最小值创建列不应抛出异常
    assertDoesNotThrow(() -> TimestampTZColumn.of("col", TimestampTZColumn.MAX_VALUE)); // 验证使用最大值创建列不应抛出异常
  }

  @Test
  public void constructor_valueOutOfRange_ShouldThrowIllegalArgumentException() { // 测试方法：验证构造函数在值超出有效范围时应抛出 IllegalArgumentException
    // Arrange
    Instant dateBeforeRangeMin = TimestampTZColumn.MIN_VALUE.minusMillis(1); // 创建一个比最小值小1毫秒的 Instant 对象
    Instant dateAfterRangeMax = TimestampTZColumn.MAX_VALUE.plusMillis(1); // 创建一个比最大值大1毫秒的 Instant 对象

    // Act Assert
    assertThatThrownBy(() -> TimestampTZColumn.of("col", dateBeforeRangeMin)) // 验证使用小于最小值的列创建应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TimestampTZColumn.of("col", dateAfterRangeMax)) // 验证使用大于最大值的列创建应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void constructor_valueWithSubMillisecondPrecision_ShouldThrowIllegalArgumentException() { // 测试方法：验证构造函数在值具有亚毫秒精度（微秒或纳秒）时应抛出 IllegalArgumentException，因为 TimestampTZColumn 只支持毫秒精度
    // Arrange
    Instant timestampWithThreeDigitNano = // 创建一个具有3位纳秒精度（纳秒位非零）的 Instant 对象
        Instant.now().with(ChronoField.NANO_OF_SECOND, 123_456_789);
    Instant timestampWithTwoDigitNano = Instant.now().with(ChronoField.NANO_OF_SECOND, 123_456_780); // 创建一个具有2位纳秒精度（纳秒位为0，微秒位非零）的 Instant 对象
    Instant timestampWithOneDigitNano = Instant.now().with(ChronoField.NANO_OF_SECOND, 123_456_700); // 创建一个具有1位纳秒精度（纳秒和微秒位为0，百纳秒位非零）的 Instant 对象
    Instant timestampWithThreeDigitMicro = // 创建一个具有3位微秒精度（纳秒位为0，微秒位非零）的 Instant 对象
        Instant.now().with(ChronoField.NANO_OF_SECOND, 123_456_000);
    Instant timestampWithTwoDigitMicro = // 创建一个具有2位微秒精度（纳秒位为0，微秒位非零）的 Instant 对象
        Instant.now().with(ChronoField.NANO_OF_SECOND, 123_450_000);
    Instant timestampWithOneDigitMicro = // 创建一个具有1位微秒精度（纳秒位为0，微秒位非零）的 Instant 对象
        Instant.now().with(ChronoField.NANO_OF_SECOND, 123_400_700);

    // Act Assert
    assertThatThrownBy(() -> TimestampTZColumn.of("col", timestampWithThreeDigitNano)) // 验证使用3位纳秒精度的值创建列应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TimestampTZColumn.of("col", timestampWithTwoDigitNano)) // 验证使用2位纳秒精度的值创建列应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TimestampTZColumn.of("col", timestampWithOneDigitNano)) // 验证使用1位纳秒精度的值创建列应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TimestampTZColumn.of("col", timestampWithThreeDigitMicro)) // 验证使用3位微秒精度的值创建列应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TimestampTZColumn.of("col", timestampWithTwoDigitMicro)) // 验证使用2位微秒精度的值创建列应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TimestampTZColumn.of("col", timestampWithOneDigitMicro)) // 验证使用1位微秒精度的值创建列应抛出 IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }
}
