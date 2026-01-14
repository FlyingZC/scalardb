package com.scalar.db.storage; // 包声明，定义该测试类所属的包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言方法，用于测试验证

import com.scalar.db.io.DateColumn; // 导入DateColumn类，用于表示日期类型的列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类，用于表示时间类型的列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类，用于表示时间戳类型的列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类，用于表示带时区的时间戳类型的列
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入被测试的工具类，用于时间相关列的编码和解码
import java.time.Instant; // 导入Instant类，用于表示时间轴上的瞬时点
import java.time.LocalDate; // 导入LocalDate类，用于表示本地日期
import java.time.LocalDateTime; // 导入LocalDateTime类，用于表示本地日期时间
import java.time.LocalTime; // 导入LocalTime类，用于表示本地时间
import java.time.ZoneOffset; // 导入ZoneOffset类，用于表示时区偏移量
import java.util.ArrayList; // 导入ArrayList类，用于动态数组
import java.util.Collections; // 导入Collections类，用于集合操作
import java.util.Comparator; // 导入Comparator接口，用于对象比较
import java.util.List; // 导入List接口，用于列表集合
import java.util.Random; // 导入Random类，用于生成随机数
import org.junit.jupiter.api.Test; // 导入Test注解，用于标识测试方法

class TimeRelatedColumnEncodingUtilsTest { // 测试类：用于测试TimeRelatedColumnEncodingUtils工具类的编码和解码功能
  @Test // 测试注解，标识该方法为测试方法
  public void encodeDate_ShouldWorkProperly() { // 测试方法：验证日期编码功能是否正常工作
    // Arrange // 准备阶段：设置测试数据
    DateColumn column = DateColumn.of("date", LocalDate.of(2023, 10, 1)); // 创建一个日期列，值为2023年10月1日

    // Act // 执行阶段：调用被测试的方法
    int encoded = TimeRelatedColumnEncodingUtils.encode(column); // 对日期列进行编码，返回编码后的整数值

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(encoded).isEqualTo(LocalDate.of(2023, 10, 1).toEpochDay()); // 验证编码后的值等于该日期的纪元天数
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeThenDecodeDate_ShouldPreserveDataIntegrity() { // 测试方法：验证日期编码后再解码是否能保持数据完整性
    // Arrange // 准备阶段：创建最小值和最大值的日期列
    DateColumn min = DateColumn.of("date", DateColumn.MIN_VALUE); // 创建日期列，值为DateColumn的最小值
    DateColumn max = DateColumn.of("date", DateColumn.MAX_VALUE); // 创建日期列，值为DateColumn的最大值

    // Act Assert // 执行和断言阶段：验证编码后解码的值与原始值相等
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeDate(TimeRelatedColumnEncodingUtils.encode(min))) // 对最小值日期进行编码后解码
        .isEqualTo(min.getDateValue()); // 验证解码后的值等于原始日期值
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeDate(TimeRelatedColumnEncodingUtils.encode(max))) // 对最大值日期进行编码后解码
        .isEqualTo(max.getDateValue()); // 验证解码后的值等于原始日期值
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeTime_ShouldWorkProperly() { // 测试方法：验证时间编码功能是否正常工作
    // Arrange // 准备阶段：设置测试数据
    TimeColumn column = TimeColumn.of("time", LocalTime.of(12, 34, 56, 123_456_000)); // 创建一个时间列，值为12点34分56秒123456000纳秒

    // Act // 执行阶段：调用被测试的方法
    long encoded = TimeRelatedColumnEncodingUtils.encode(column); // 对时间列进行编码，返回编码后的长整型值

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(encoded).isEqualTo(LocalTime.of(12, 34, 56, 123_456_000).toNanoOfDay()); // 验证编码后的值等于该时间的当天纳秒数
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeThenDecodeTime_ShouldPreserveDataIntegrity() { // 测试方法：验证时间编码后再解码是否能保持数据完整性
    // Arrange // 准备阶段：创建最小值和最大值的时间列
    TimeColumn min = TimeColumn.of("time", TimeColumn.MIN_VALUE); // 创建时间列，值为TimeColumn的最小值
    TimeColumn max = TimeColumn.of("time", TimeColumn.MAX_VALUE); // 创建时间列，值为TimeColumn的最大值

    // Act Assert // 执行和断言阶段：验证编码后解码的值与原始值相等
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeTime(TimeRelatedColumnEncodingUtils.encode(min))) // 对最小值时间进行编码后解码
        .isEqualTo(min.getTimeValue()); // 验证解码后的值等于原始时间值
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeTime(TimeRelatedColumnEncodingUtils.encode(max))) // 对最大值时间进行编码后解码
        .isEqualTo(max.getTimeValue()); // 验证解码后的值等于原始时间值
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeTimestamp_ShouldWorkProperly() { // 测试方法：验证时间戳编码功能是否正常工作
    // Arrange // 准备阶段：创建不同场景的时间戳列用于测试
    TimestampColumn positiveEpochSecondWithNano = // 创建时间戳列：正纪元秒数且带纳秒
        TimestampColumn.of("timestamp", LocalDateTime.of(2023, 10, 1, 12, 34, 56, 789_000_000)); // 2023年10月1日12点34分56秒789000000纳秒
    TimestampColumn positiveEpochSecondWithZeroNano = // 创建时间戳列：正纪元秒数且纳秒为零
        TimestampColumn.of("timestamp", LocalDateTime.of(2023, 10, 1, 12, 34, 56, 0)); // 2023年10月1日12点34分56秒
    TimestampColumn negativeEpochSecondWithNano = // 创建时间戳列：负纪元秒数且带纳秒
        TimestampColumn.of("timestamp", LocalDateTime.of(1234, 10, 1, 12, 34, 56, 456_000_000)); // 1234年10月1日12点34分56秒456000000纳秒
    TimestampColumn negativeEpochSecondWithZeroNano = // 创建时间戳列：负纪元秒数且纳秒为零
        TimestampColumn.of("timestamp", LocalDateTime.of(1234, 10, 1, 12, 34, 56, 0)); // 1234年10月1日12点34分56秒
    TimestampColumn epoch = // 创建时间戳列：纪元时间点
        TimestampColumn.of( // 创建时间戳列
            "timestamp", LocalDateTime.of(LocalDate.ofEpochDay(0), LocalTime.of(0, 0))); // 纪元时间：1970年1月1日0点0分

    // Act // 执行阶段：对每个时间戳列进行编码
    long actualPositiveEpochSecondWithNano = // 编码正纪元秒数且带纳秒的时间戳
        TimeRelatedColumnEncodingUtils.encode(positiveEpochSecondWithNano); // 调用编码方法
    long actualPositiveEpochSecondWithZeroNano = // 编码正纪元秒数且纳秒为零的时间戳
        TimeRelatedColumnEncodingUtils.encode(positiveEpochSecondWithZeroNano); // 调用编码方法
    long actualNegativeEpochSecondWithNano = // 编码负纪元秒数且带纳秒的时间戳
        TimeRelatedColumnEncodingUtils.encode(negativeEpochSecondWithNano); // 调用编码方法
    long actualNegativeEpochSecondWithZeroNano = // 编码负纪元秒数且纳秒为零的时间戳
        TimeRelatedColumnEncodingUtils.encode(negativeEpochSecondWithZeroNano); // 调用编码方法
    long actualEpoch = TimeRelatedColumnEncodingUtils.encode(epoch); // 编码纪元时间戳

    // Assert // 断言阶段：验证编码后的值是否符合预期
    assertThat(actualPositiveEpochSecondWithNano).isEqualTo(1696163696789L); // 验证正纪元秒数且带纳秒的编码值
    assertThat(actualPositiveEpochSecondWithZeroNano).isEqualTo(1696163696000L); // 验证正纪元秒数且纳秒为零的编码值
    assertThat(actualNegativeEpochSecondWithNano).isEqualTo(-23202242704543L); // 验证负纪元秒数且带纳秒的编码值
    assertThat(actualNegativeEpochSecondWithZeroNano).isEqualTo(-23202242704999L); // 验证负纪元秒数且纳秒为零的编码值
    assertThat(actualEpoch).isEqualTo(0L); // 验证纪元时间的编码值为0
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeTimestampTZ_ShouldWorkProperly() { // 测试方法：验证带时区时间戳编码功能是否正常工作
    // Arrange // 准备阶段：创建不同场景的带时区时间戳列用于测试
    TimestampTZColumn positiveEpochSecondWithNano = // 创建带时区时间戳列：正纪元秒数且带纳秒
        TimestampTZColumn.of( // 创建带时区时间戳列
            "timestamptz", // 列名
            LocalDateTime.of(2023, 10, 1, 12, 34, 56, 789_000_000).toInstant(ZoneOffset.UTC)); // 转换为UTC时区的Instant
    TimestampTZColumn positiveEpochSecondWithZeroNano = // 创建带时区时间戳列：正纪元秒数且纳秒为零
        TimestampTZColumn.of( // 创建带时区时间戳列
            "timestamptz", LocalDateTime.of(2023, 10, 1, 12, 34, 56, 0).toInstant(ZoneOffset.UTC)); // 转换为UTC时区的Instant
    TimestampTZColumn negativeEpochSecondWithNano = // 创建带时区时间戳列：负纪元秒数且带纳秒
        TimestampTZColumn.of( // 创建带时区时间戳列
            "timestamptz", // 列名
            LocalDateTime.of(1234, 10, 1, 12, 34, 56, 456_000_000).toInstant(ZoneOffset.UTC)); // 转换为UTC时区的Instant
    TimestampTZColumn negativeEpochSecondWithZeroNano = // 创建带时区时间戳列：负纪元秒数且纳秒为零
        TimestampTZColumn.of( // 创建带时区时间戳列
            "timestamptz", LocalDateTime.of(1234, 10, 1, 12, 34, 56, 0).toInstant(ZoneOffset.UTC)); // 转换为UTC时区的Instant
    TimestampTZColumn epoch = // 创建带时区时间戳列：纪元时间点
        TimestampTZColumn.of( // 创建带时区时间戳列
            "timestamptz", // 列名
            LocalDateTime.of(LocalDate.ofEpochDay(0), LocalTime.of(0, 0)) // 纪元时间
                .toInstant(ZoneOffset.UTC)); // 转换为UTC时区的Instant

    // Act // 执行阶段：对每个带时区时间戳列进行编码
    long actualPositiveEpochSecondWithNano = // 编码正纪元秒数且带纳秒的带时区时间戳
        TimeRelatedColumnEncodingUtils.encode(positiveEpochSecondWithNano); // 调用编码方法
    long actualPositiveEpochSecondWithZeroNano = // 编码正纪元秒数且纳秒为零的带时区时间戳
        TimeRelatedColumnEncodingUtils.encode(positiveEpochSecondWithZeroNano); // 调用编码方法
    long actualNegativeEpochSecondWithNano = // 编码负纪元秒数且带纳秒的带时区时间戳
        TimeRelatedColumnEncodingUtils.encode(negativeEpochSecondWithNano); // 调用编码方法
    long actualNegativeEpochSecondWithZeroNano = // 编码负纪元秒数且纳秒为零的带时区时间戳
        TimeRelatedColumnEncodingUtils.encode(negativeEpochSecondWithZeroNano); // 调用编码方法
    long actualEpoch = TimeRelatedColumnEncodingUtils.encode(epoch); // 编码纪元带时区时间戳

    // Assert // 断言阶段：验证编码后的值是否符合预期
    assertThat(actualPositiveEpochSecondWithNano).isEqualTo(1696163696789L); // 验证正纪元秒数且带纳秒的编码值
    assertThat(actualPositiveEpochSecondWithZeroNano).isEqualTo(1696163696000L); // 验证正纪元秒数且纳秒为零的编码值
    assertThat(actualNegativeEpochSecondWithNano).isEqualTo(-23202242704543L); // 验证负纪元秒数且带纳秒的编码值
    assertThat(actualNegativeEpochSecondWithZeroNano).isEqualTo(-23202242704999L); // 验证负纪元秒数且纳秒为零的编码值
    assertThat(actualEpoch).isEqualTo(0L); // 验证纪元时间的编码值为0
  }

  @Test // 测试注解，标识该方法为测试方法
  public void decodeDate_ShouldWorkProperly() { // 测试方法：验证日期解码功能是否正常工作
    // Arrange Act // 准备和执行阶段：对纪元天数进行解码
    LocalDate date = // 解码日期
        TimeRelatedColumnEncodingUtils.decodeDate((int) LocalDate.of(2023, 10, 1).toEpochDay()); // 将2023年10月1日转换为纪元天数后解码

    // Assert // 断言阶段：验证解码后的日期是否正确
    assertThat(date).isEqualTo(LocalDate.of(2023, 10, 1)); // 验证解码后的日期等于2023年10月1日
  }

  @Test // 测试注解，标识该方法为测试方法
  public void decodeTime_ShouldWorkProperly() { // 测试方法：验证时间解码功能是否正常工作
    // Arrange Act // 准备和执行阶段：对当天纳秒数进行解码
    LocalTime time = // 解码时间
        TimeRelatedColumnEncodingUtils.decodeTime( // 调用解码方法
            LocalTime.of(12, 34, 56, 123_456_000).toNanoOfDay()); // 将12点34分56秒123456000纳秒转换为当天纳秒数后解码

    // Assert // 断言阶段：验证解码后的时间是否正确
    assertThat(time).isEqualTo(LocalTime.of(12, 34, 56, 123_456_000)); // 验证解码后的时间等于12点34分56秒123456000纳秒
  }

  @Test // 测试注解，标识该方法为测试方法
  public void decodeTimestamp_ShouldWorkProperly() { // 测试方法：验证时间戳解码功能是否正常工作
    // Act // 执行阶段：对不同编码值进行解码
    LocalDateTime positiveEpochSecondWithNano = // 解码正纪元秒数且带纳秒的时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestamp(1696163696789L); // 调用解码方法
    LocalDateTime positiveEpochSecondWithZeroNano = // 解码正纪元秒数且纳秒为零的时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestamp(1696163696000L); // 调用解码方法
    LocalDateTime negativeEpochSecondWithNano = // 解码负纪元秒数且带纳秒的时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestamp(-23202242704543L); // 调用解码方法
    LocalDateTime negativeEpochSecondWithZeroNano = // 解码负纪元秒数且纳秒为零的时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestamp(-23202242704999L); // 调用解码方法
    LocalDateTime epoch = TimeRelatedColumnEncodingUtils.decodeTimestamp(0L); // 解码纪元时间戳

    // Act assert // 执行和断言阶段：验证解码后的时间戳是否正确
    assertThat(positiveEpochSecondWithNano) // 验证正纪元秒数且带纳秒的时间戳
        .isEqualTo(LocalDateTime.of(2023, 10, 1, 12, 34, 56, 789_000_000)); // 应等于2023年10月1日12点34分56秒789000000纳秒
    assertThat(positiveEpochSecondWithZeroNano) // 验证正纪元秒数且纳秒为零的时间戳
        .isEqualTo(LocalDateTime.of(2023, 10, 1, 12, 34, 56, 0)); // 应等于2023年10月1日12点34分56秒
    assertThat(negativeEpochSecondWithNano) // 验证负纪元秒数且带纳秒的时间戳
        .isEqualTo(LocalDateTime.of(1234, 10, 1, 12, 34, 56, 456_000_000)); // 应等于1234年10月1日12点34分56秒456000000纳秒
    assertThat(negativeEpochSecondWithZeroNano) // 验证负纪元秒数且纳秒为零的时间戳
        .isEqualTo(LocalDateTime.of(1234, 10, 1, 12, 34, 56, 0)); // 应等于1234年10月1日12点34分56秒
    assertThat(epoch).isEqualTo(LocalDateTime.of(LocalDate.ofEpochDay(0), LocalTime.of(0, 0))); // 应等于纪元时间
  }

  @Test // 测试注解，标识该方法为测试方法
  public void decodeTimestampTZ_ShouldWorkProperly() { // 测试方法：验证带时区时间戳解码功能是否正常工作
    // Arrange // 准备阶段：对不同编码值进行解码
    Instant positiveEpochSecondWithNano = // 解码正纪元秒数且带纳秒的带时区时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestampTZ(1696163696789L); // 调用解码方法
    Instant positiveEpochSecondWithZeroNano = // 解码正纪元秒数且纳秒为零的带时区时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestampTZ(1696163696000L); // 调用解码方法
    Instant negativeEpochSecondWithNano = // 解码负纪元秒数且带纳秒的带时区时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestampTZ(-23202242704543L); // 调用解码方法
    Instant negativeEpochSecondWithZeroNano = // 解码负纪元秒数且纳秒为零的带时区时间戳
        TimeRelatedColumnEncodingUtils.decodeTimestampTZ(-23202242704999L); // 调用解码方法
    Instant epoch = TimeRelatedColumnEncodingUtils.decodeTimestampTZ(0); // 解码纪元带时区时间戳

    // Act assert // 执行和断言阶段：验证解码后的带时区时间戳是否正确
    assertThat(positiveEpochSecondWithNano) // 验证正纪元秒数且带纳秒的带时区时间戳
        .isEqualTo( // 应等于
            LocalDateTime.of(2023, 10, 1, 12, 34, 56, 789_000_000).toInstant(ZoneOffset.UTC)); // 2023年10月1日12点34分56秒789000000纳秒的UTC Instant
    assertThat(positiveEpochSecondWithZeroNano) // 验证正纪元秒数且纳秒为零的带时区时间戳
        .isEqualTo(LocalDateTime.of(2023, 10, 1, 12, 34, 56, 0).toInstant(ZoneOffset.UTC)); // 应等于2023年10月1日12点34分56秒的UTC Instant
    assertThat(negativeEpochSecondWithNano) // 验证负纪元秒数且带纳秒的带时区时间戳
        .isEqualTo( // 应等于
            LocalDateTime.of(1234, 10, 1, 12, 34, 56, 456_000_000).toInstant(ZoneOffset.UTC)); // 1234年10月1日12点34分56秒456000000纳秒的UTC Instant
    assertThat(negativeEpochSecondWithZeroNano) // 验证负纪元秒数且纳秒为零的带时区时间戳
        .isEqualTo(LocalDateTime.of(1234, 10, 1, 12, 34, 56, 0).toInstant(ZoneOffset.UTC)); // 应等于1234年10月1日12点34分56秒的UTC Instant
    assertThat(epoch).isEqualTo(Instant.EPOCH); // 应等于纪元Instant
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeThenDecodeTimestamp_ShouldPreserveDataIntegrity() { // 测试方法：验证时间戳编码后再解码是否能保持数据完整性
    // Arrange // 准备阶段：创建最小值和最大值的时间戳列
    TimestampColumn min = TimestampColumn.of("timestamp", TimestampColumn.MIN_VALUE); // 创建时间戳列，值为TimestampColumn的最小值
    TimestampColumn max = TimestampColumn.of("timestamp", TimestampColumn.MAX_VALUE); // 创建时间戳列，值为TimestampColumn的最大值

    // Act Assert // 执行和断言阶段：验证编码后解码的值与原始值相等
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeTimestamp( // 对最小值时间戳进行编码后解码
                TimeRelatedColumnEncodingUtils.encode(min))) // 先编码
        .isEqualTo(TimestampColumn.MIN_VALUE); // 验证解码后的值等于原始最小值
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeTimestamp( // 对最大值时间戳进行编码后解码
                TimeRelatedColumnEncodingUtils.encode(max))) // 先编码
        .isEqualTo(TimestampColumn.MAX_VALUE); // 验证解码后的值等于原始最大值
    LocalDateTime start = LocalDateTime.ofEpochSecond(-2, 0, ZoneOffset.UTC); // 创建起始时间：纪元前2秒
    LocalDateTime end = LocalDateTime.ofEpochSecond(3, 0, ZoneOffset.UTC); // 创建结束时间：纪元后3秒
    for (LocalDateTime dt = start; dt.isBefore(end); dt = dt.plusNanos(1_000_000)) { // 循环遍历从起始时间到结束时间的每个微秒
      assertThat( // 验证每个时间戳的编码解码
              TimeRelatedColumnEncodingUtils.decodeTimestamp( // 解码
                  TimeRelatedColumnEncodingUtils.encode(TimestampColumn.of("ts", dt)))) // 先编码
          .isEqualTo(dt); // 验证解码后的值等于原始时间
    }
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeThenDecodeTimestampTZ_ShouldPreserverDataIntegrity() { // 测试方法：验证带时区时间戳编码后再解码是否能保持数据完整性
    // Arrange // 准备阶段：创建最小值和最大值的带时区时间戳列
    TimestampTZColumn min = TimestampTZColumn.of("timestampTZ", TimestampTZColumn.MIN_VALUE); // 创建带时区时间戳列，值为TimestampTZColumn的最小值
    TimestampTZColumn max = TimestampTZColumn.of("timestampTZ", TimestampTZColumn.MAX_VALUE); // 创建带时区时间戳列，值为TimestampTZColumn的最大值

    // Act Assert // 执行和断言阶段：验证编码后解码的值与原始值相等
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeTimestampTZ( // 对最小值带时区时间戳进行编码后解码
                TimeRelatedColumnEncodingUtils.encode(min))) // 先编码
        .isEqualTo(TimestampTZColumn.MIN_VALUE); // 验证解码后的值等于原始最小值
    assertThat(
            TimeRelatedColumnEncodingUtils.decodeTimestampTZ( // 对最大值带时区时间戳进行编码后解码
                TimeRelatedColumnEncodingUtils.encode(max))) // 先编码
        .isEqualTo(TimestampTZColumn.MAX_VALUE); // 验证解码后的值等于原始最大值
    Instant start = Instant.ofEpochSecond(-2, 0); // 创建起始Instant：纪元前2秒
    Instant end = Instant.ofEpochSecond(3, 0); // 创建结束Instant：纪元后3秒
    for (Instant instant = start; instant.isBefore(end); instant = instant.plusNanos(1_000_000)) { // 循环遍历从起始时间到结束时间的每个微秒
      assertThat( // 验证每个带时区时间戳的编码解码
              TimeRelatedColumnEncodingUtils.decodeTimestampTZ( // 解码
                  TimeRelatedColumnEncodingUtils.encode(TimestampTZColumn.of("ts", instant)))) // 先编码
          .isEqualTo(instant); // 验证解码后的值等于原始Instant
    }
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeTimestamp_ShouldPreserveOrder() { // 测试方法：验证时间戳编码后是否能保持顺序
    // Arrange // 准备阶段：创建一系列时间戳并编码
    List<Long> expectedTimestamps = new ArrayList<>(); // 创建列表用于存储预期的时间戳编码值
    LocalDateTime start = LocalDateTime.ofEpochSecond(-2, 0, ZoneOffset.UTC); // 创建起始时间：纪元前2秒
    LocalDateTime end = LocalDateTime.ofEpochSecond(3, 0, ZoneOffset.UTC); // 创建结束时间：纪元后3秒
    for (LocalDateTime dt = start; dt.isBefore(end); dt = dt.plusNanos(1_000_000)) { // 循环遍历从起始时间到结束时间的每个微秒
      expectedTimestamps.add(TimeRelatedColumnEncodingUtils.encode(TimestampColumn.of("ts", dt))); // 对每个时间戳进行编码并添加到列表
    }
    long seed = System.currentTimeMillis(); // 生成随机种子，使用当前时间戳
    System.out.printf( // 打印随机种子信息
        "The seed used in the %s.%s unit test is %s%n", // 格式化输出
        this.getClass().getSimpleName(), "encodeTimestamp_ShouldPreserveOrder", seed); // 输出类名、方法名和种子值
    ThreadLocal<Random> random = ThreadLocal.withInitial(Random::new); // 创建线程局部Random对象
    random.get().setSeed(seed); // 设置随机种子

    // Act // 执行阶段：打乱列表顺序后重新排序
    List<Long> shuffledThenSorted = new ArrayList<>(expectedTimestamps); // 创建预期列表的副本
    Collections.shuffle(shuffledThenSorted, random.get()); // 使用Random对象打乱列表顺序
    shuffledThenSorted.sort(Comparator.naturalOrder()); // 对打乱后的列表进行自然排序

    // Assert // 断言阶段：验证排序后的列表与预期列表完全一致
    assertThat(shuffledThenSorted).containsExactlyElementsOf(expectedTimestamps); // 验证排序后的列表包含预期列表的所有元素且顺序一致
  }

  @Test // 测试注解，标识该方法为测试方法
  public void encodeTimestampTZ_ShouldPreserveOrder() { // 测试方法：验证带时区时间戳编码后是否能保持顺序
    // Arrange // 准备阶段：创建一系列带时区时间戳并编码
    List<Long> expectedTimestamps = new ArrayList<>(); // 创建列表用于存储预期的带时区时间戳编码值
    Instant start = Instant.ofEpochSecond(-2, 0); // 创建起始Instant：纪元前2秒
    Instant end = Instant.ofEpochSecond(3, 0); // 创建结束Instant：纪元后3秒
    for (Instant instant = start; instant.isBefore(end); instant = instant.plusNanos(1_000_000)) { // 循环遍历从起始时间到结束时间的每个微秒
      expectedTimestamps.add( // 添加编码值到列表
          TimeRelatedColumnEncodingUtils.encode(TimestampTZColumn.of("ts", instant))); // 对每个带时区时间戳进行编码
    }
    long seed = System.currentTimeMillis(); // 生成随机种子，使用当前时间戳
    System.out.printf( // 打印随机种子信息
        "The seed used in the %s.%s unit test is %s%n", // 格式化输出
        this.getClass().getSimpleName(), "encodeTimestampTZ_ShouldPreserveOrder", seed); // 输出类名、方法名和种子值
    ThreadLocal<Random> random = ThreadLocal.withInitial(Random::new); // 创建线程局部Random对象
    random.get().setSeed(seed); // 设置随机种子

    // Act // 执行阶段：打乱列表顺序后重新排序
    List<Long> shuffledThenSorted = new ArrayList<>(expectedTimestamps); // 创建预期列表的副本
    Collections.shuffle(shuffledThenSorted, random.get()); // 使用Random对象打乱列表顺序
    shuffledThenSorted.sort(Comparator.naturalOrder()); // 对打乱后的列表进行自然排序

    // Assert // 断言阶段：验证排序后的列表与预期列表完全一致
    assertThat(shuffledThenSorted).containsExactlyElementsOf(expectedTimestamps); // 验证排序后的列表包含预期列表的所有元素且顺序一致
  }
}