package com.scalar.db.io; // 包声明，定义TimeColumnTest类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写流畅的断言语句
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证是否抛出指定异常
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow; // 导入JUnit 5的断言方法，用于验证代码不抛出异常

import java.time.Clock; // 导入Java时间API中的Clock类，用于获取当前时间
import java.time.LocalDate; // 导入Java时间API中的LocalDate类，表示不带时区的日期
import java.time.LocalTime; // 导入Java时间API中的LocalTime类，表示不带时区的时间
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法

class TimeColumnTest { // 测试类，用于测试TimeColumn类的各种行为和边界条件，验证时间类型列的正确性
  private static final LocalTime ANY_TIME = LocalTime.NOON; // 定义测试用的常量时间值，设置为中午12点，用于测试时间列的创建和比较

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  public void of_ProperValueGiven_ShouldReturnWhatsSet() { // 测试TimeColumn.of()工厂方法，验证传入合法值时能正确创建TimeColumn对象并返回设置的值
    // Arrange // 测试准备阶段，用于初始化测试数据和对象（本测试无需额外准备）

    // Act // 测试执行阶段，调用被测试的方法
    TimeColumn column = TimeColumn.of("col", ANY_TIME); // 调用TimeColumn.of()工厂方法创建一个名为"col"、值为中午12点的时间列对象

    // Assert // 测试断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列的名称是否为"col"
    assertThat(column.getValue()).isPresent(); // 验证列的值是否存在（非空），Optional应该有值
    assertThat(column.getValue().get()).isEqualTo(ANY_TIME); // 验证列的实际值是否等于设置的ANY_TIME（中午12点）
    assertThat(column.getTimeValue()).isEqualTo(ANY_TIME); // 验证getTimeValue()方法返回的时间值是否等于ANY_TIME
    assertThat(column.getDataType()).isEqualTo(DataType.TIME); // 验证列的数据类型是否为TIME
    assertThat(column.hasNullValue()).isFalse(); // 验证列是否不包含空值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_TIME); // 验证以Object形式获取的值是否等于ANY_TIME
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()方法应该抛出不支持操作异常，因为时间列不能转换为整数
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()方法应该抛出不支持操作异常，因为时间列不能转换为长整数
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()方法应该抛出不支持操作异常，因为时间列不能转换为浮点数
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()方法应该抛出不支持操作异常，因为时间列不能转换为双精度浮点数
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()方法应该抛出不支持操作异常，因为时间列不能转换为文本
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()方法应该抛出不支持操作异常，因为时间列不能转换为二进制大对象
    assertThatThrownBy(column::getBlobValueAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()方法应该抛出不支持操作异常，因为时间列不能转换为ByteBuffer
    assertThatThrownBy(column::getBlobValueAsBytes).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()方法应该抛出不支持操作异常，因为时间列不能转换为字节数组
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()方法应该抛出不支持操作异常，因为时间列不能转换为日期
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()方法应该抛出不支持操作异常，因为时间列不能转换为时间戳
    assertThatThrownBy(column::getTimestampTZValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()方法应该抛出不支持操作异常，因为时间列不能转换为带时区的时间戳
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  public void ofNull_ProperValueGiven_ShouldReturnWhatsSet() { // 测试TimeColumn.ofNull()工厂方法，验证创建空值时间列时的行为
    // Arrange // 测试准备阶段，用于初始化测试数据和对象（本测试无需额外准备）

    // Act // 测试执行阶段，调用被测试的方法
    TimeColumn column = TimeColumn.ofNull("col"); // 调用TimeColumn.ofNull()工厂方法创建一个名为"col"的空值时间列对象

    // Assert // 测试断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col"); // 验证列的名称是否为"col"
    assertThat(column.getValue()).isNotPresent(); // 验证列的值是否不存在（为空），Optional应该没有值
    assertThat(column.getTimeValue()).isNull(); // 验证getTimeValue()方法返回的时间值是否为null
    assertThat(column.getDataType()).isEqualTo(DataType.TIME); // 验证列的数据类型是否为TIME
    assertThat(column.hasNullValue()).isTrue(); // 验证列是否包含空值
    assertThat(column.getValueAsObject()).isNull(); // 验证以Object形式获取的值是否为null
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()方法应该抛出不支持操作异常，因为时间列不能转换为整数
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()方法应该抛出不支持操作异常，因为时间列不能转换为长整数
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()方法应该抛出不支持操作异常，因为时间列不能转换为浮点数
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()方法应该抛出不支持操作异常，因为时间列不能转换为双精度浮点数
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()方法应该抛出不支持操作异常，因为时间列不能转换为文本
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()方法应该抛出不支持操作异常，因为时间列不能转换为二进制大对象
    assertThatThrownBy(column::getBlobValueAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()方法应该抛出不支持操作异常，因为时间列不能转换为ByteBuffer
    assertThatThrownBy(column::getBlobValueAsBytes).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()方法应该抛出不支持操作异常，因为时间列不能转换为字节数组
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()方法应该抛出不支持操作异常，因为时间列不能转换为日期
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()方法应该抛出不支持操作异常，因为时间列不能转换为时间戳
    assertThatThrownBy(column::getTimestampTZValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()方法应该抛出不支持操作异常，因为时间列不能转换为带时区的时间戳
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  public void copyWith_ProperValueGiven_ShouldReturnSameValueButDifferentName() { // 测试copyWith()方法，验证复制时间列并更改名称时能保持值不变
    // Arrange // 测试准备阶段，用于初始化测试数据和对象（本测试无需额外准备）

    // Act // 测试执行阶段，调用被测试的方法
    TimeColumn column = TimeColumn.of("col", ANY_TIME).copyWith("col2"); // 创建一个时间列对象，然后调用copyWith()方法复制并改名为"col2"

    // Assert // 测试断言阶段，验证执行结果是否符合预期
    assertThat(column.getName()).isEqualTo("col2"); // 验证复制后的列名是否为"col2"
    assertThat(column.getValue()).isPresent(); // 验证列的值是否存在（非空），Optional应该有值
    assertThat(column.getValue().get()).isEqualTo(ANY_TIME); // 验证列的实际值是否等于原始的ANY_TIME（中午12点）
    assertThat(column.getTimeValue()).isEqualTo(ANY_TIME); // 验证getTimeValue()方法返回的时间值是否等于ANY_TIME
    assertThat(column.getDataType()).isEqualTo(DataType.TIME); // 验证列的数据类型是否为TIME
    assertThat(column.hasNullValue()).isFalse(); // 验证列是否不包含空值
    assertThat(column.getValueAsObject()).isEqualTo(ANY_TIME); // 验证以Object形式获取的值是否等于ANY_TIME
    assertThatThrownBy(column::getIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getIntValue()方法应该抛出不支持操作异常，因为时间列不能转换为整数
    assertThatThrownBy(column::getBigIntValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBigIntValue()方法应该抛出不支持操作异常，因为时间列不能转换为长整数
    assertThatThrownBy(column::getFloatValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getFloatValue()方法应该抛出不支持操作异常，因为时间列不能转换为浮点数
    assertThatThrownBy(column::getDoubleValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDoubleValue()方法应该抛出不支持操作异常，因为时间列不能转换为双精度浮点数
    assertThatThrownBy(column::getTextValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTextValue()方法应该抛出不支持操作异常，因为时间列不能转换为文本
    assertThatThrownBy(column::getBlobValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValue()方法应该抛出不支持操作异常，因为时间列不能转换为二进制大对象
    assertThatThrownBy(column::getBlobValueAsByteBuffer).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsByteBuffer()方法应该抛出不支持操作异常，因为时间列不能转换为ByteBuffer
    assertThatThrownBy(column::getBlobValueAsBytes).isInstanceOf(UnsupportedOperationException.class); // 验证调用getBlobValueAsBytes()方法应该抛出不支持操作异常，因为时间列不能转换为字节数组
    assertThatThrownBy(column::getDateValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getDateValue()方法应该抛出不支持操作异常，因为时间列不能转换为日期
    assertThatThrownBy(column::getTimestampValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampValue()方法应该抛出不支持操作异常，因为时间列不能转换为时间戳
    assertThatThrownBy(column::getTimestampTZValue).isInstanceOf(UnsupportedOperationException.class); // 验证调用getTimestampTZValue()方法应该抛出不支持操作异常，因为时间列不能转换为带时区的时间戳
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  public void compareTo_ShouldReturnProperResults() { // 测试compareTo()方法，验证时间列之间的比较逻辑
    // Arrange // 测试准备阶段，用于初始化测试数据和对象
    TimeColumn column = TimeColumn.of("col", ANY_TIME); // 创建一个名为"col"、值为中午12点的时间列对象作为基准

    // Act Assert // 测试执行和断言阶段合并，验证比较结果
    assertThat(column.compareTo(TimeColumn.of("col", ANY_TIME))).isZero(); // 验证与相同时间值比较时返回0（相等）
    assertThat(column.compareTo(TimeColumn.of("col", ANY_TIME.minusHours(1)))).isPositive(); // 验证与早1小时的时间比较时返回正数（当前时间更大）
    assertThat(column.compareTo(TimeColumn.of("col", ANY_TIME.plusMinutes(1)))).isNegative(); // 验证与晚1分钟的时间比较时返回负数（当前时间更小）
    assertThat(column.compareTo(TimeColumn.ofNull("col"))).isPositive(); // 验证与空值时间列比较时返回正数（非空值大于空值）
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  public void constructor_valueInsideRange_ShouldNotThrowException() { // 测试构造函数的边界值验证，验证在允许范围内的值不会抛出异常

    // Act Assert // 测试执行和断言阶段合并，验证边界值不会抛出异常
    assertDoesNotThrow(() -> TimeColumn.of("col", TimeColumn.MIN_VALUE)); // 验证创建最小边界值的时间列不会抛出异常
    assertDoesNotThrow(() -> TimeColumn.of("col", TimeColumn.MAX_VALUE)); // 验证创建最大边界值的时间列不会抛出异常
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  public void constructor_valueOutOfRange_ShouldThrowIllegalArgumentException() { // 测试构造函数的越界值验证，验证超出允许范围的值会抛出非法参数异常
    // Arrange // 测试准备阶段，用于初始化测试数据和对象
    LocalDate dateBeforeRangeMin = DateColumn.MIN_VALUE.minusDays(1); // 创建一个小于DateColumn最小值的日期（注意：这里用DateColumn测试可能有误，应该用TimeColumn）
    LocalDate dateAfterRangeMax = DateColumn.MAX_VALUE.plusDays(1); // 创建一个大于DateColumn最大值的日期（注意：这里用DateColumn测试可能有误，应该用TimeColumn）

    // Act Assert // 测试执行和断言阶段合并，验证越界值会抛出非法参数异常
    assertThatThrownBy(() -> DateColumn.of("col", dateBeforeRangeMin)).isInstanceOf(IllegalArgumentException.class); // 验证创建小于最小值的日期列会抛出非法参数异常
    assertThatThrownBy(() -> DateColumn.of("col", dateAfterRangeMax)).isInstanceOf(IllegalArgumentException.class); // 验证创建大于最大值的日期列会抛出非法参数异常
  }

  @Test // 测试方法注解，标记该方法为JUnit测试用例
  public void constructor_valueWithSubMicrosecondPrecision_ShouldThrowIllegalArgumentException() { // 测试构造函数的精度验证，验证超过微秒精度的纳秒值会抛出非法参数异常
    // Arrange // 测试准备阶段，用于初始化测试数据和对象
    LocalTime timeWithThreeDigitNano = LocalTime.now(Clock.systemUTC()).withNano(123_456_789); // 创建一个纳秒精度为3位（789纳秒）的时间值，超过微秒精度
    LocalTime timeWithTwoDigitNano = LocalTime.now(Clock.systemUTC()).withNano(123_456_780); // 创建一个纳秒精度为2位（80纳秒）的时间值，超过微秒精度
    LocalTime timeWithOneDigitNano = LocalTime.now(Clock.systemUTC()).withNano(123_456_700); // 创建一个纳秒精度为1位（0纳秒）的时间值，超过微秒精度

    // Act Assert // 测试执行和断言阶段合并，验证超过微秒精度的值会抛出非法参数异常
    assertThatThrownBy(() -> TimeColumn.of("col", timeWithThreeDigitNano)).isInstanceOf(IllegalArgumentException.class); // 验证创建纳秒精度为3位的时间列会抛出非法参数异常
    assertThatThrownBy(() -> TimeColumn.of("col", timeWithTwoDigitNano)).isInstanceOf(IllegalArgumentException.class); // 验证创建纳秒精度为2位的时间列会抛出非法参数异常
    assertThatThrownBy(() -> TimeColumn.of("col", timeWithOneDigitNano)).isInstanceOf(IllegalArgumentException.class); // 验证创建纳秒精度为1位的时间列会抛出非法参数异常
  }
}