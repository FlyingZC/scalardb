package com.scalar.db.util;

import com.scalar.db.io.DateColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;

/**
 * This class provides utility methods for encoding and decoding time related column value for
 * DynamoDB, CosmosDB and SQLite
 */
public final class TimeRelatedColumnEncodingUtils { // 提供时间相关列值的编码和解码工具类，用于DynamoDB、CosmosDB和SQLite等存储后端，将Java时间类型转换为适合存储的数值格式
  private TimeRelatedColumnEncodingUtils() {} // 私有构造函数，防止实例化，这是一个纯工具类

  public static int encode(DateColumn column) { // 将DateColumn对象编码为整数
    assert column.getDateValue() != null; // 断言日期值不为空，确保数据有效性
    return encode(column.getDateValue()); // 调用重载方法，将LocalDate值编码为整数
  }

  public static int encode(LocalDate date) { // 将LocalDate对象编码为整数（从1970-01-01开始的天数）
    return Math.toIntExact(date.toEpochDay()); // 将日期转换为从纪元开始的天数，并精确转换为int类型
  }

  public static LocalDate decodeDate(int epochDay) { // 将整数解码为LocalDate对象
    return LocalDate.ofEpochDay(epochDay); // 根据从纪元开始的天数创建LocalDate对象
  }

  public static long encode(TimeColumn column) { // 将TimeColumn对象编码为长整数
    assert column.getTimeValue() != null; // 断言时间值不为空，确保数据有效性
    return encode(column.getTimeValue()); // 调用重载方法，将LocalTime值编码为长整数
  }

  public static long encode(LocalTime time) { // 将LocalTime对象编码为长整数（一天中的纳秒数）
    return time.toNanoOfDay(); // 将时间转换为一天中的纳秒数
  }

  public static LocalTime decodeTime(long nanoOfDay) { // 将长整数解码为LocalTime对象
    return LocalTime.ofNanoOfDay(nanoOfDay); // 根据一天中的纳秒数创建LocalTime对象
  }

  public static long encode(TimestampColumn column) { // 将TimestampColumn对象编码为长整数
    assert column.getTimestampValue() != null; // 断言时间戳值不为空，确保数据有效性
    return encode(column.getTimestampValue()); // 调用重载方法，将LocalDateTime值编码为长整数
  }

  public static long encode(LocalDateTime timestamp) { // 将LocalDateTime对象编码为长整数
    return encode(timestamp.toInstant(ZoneOffset.UTC)); // 将本地日期时间转换为UTC时区的Instant，然后编码
  }

  public static LocalDateTime decodeTimestamp(long longTimestamp) { // 将长整数解码为LocalDateTime对象
    long milliOfSecond = longTimestamp % 1000; // 提取毫秒部分（最后3位）
    if (longTimestamp < 0) { // 如果时间戳为负数（1970年之前）
      // Convert the complement of the millisecondOfSecond to the actual millisecondOfSecond
      milliOfSecond += 1000 - 1; // 将补码转换为实际的毫秒值
    }
    return LocalDateTime.ofEpochSecond( // 根据纪元秒和纳秒创建LocalDateTime对象
        longTimestamp / 1000, Math.toIntExact(milliOfSecond * 1_000_000), ZoneOffset.UTC); // 除以1000得到秒数，毫秒转换为纳秒，使用UTC时区
  }

  public static long encode(TimestampTZColumn column) { // 将TimestampTZColumn对象编码为长整数
    assert column.getTimestampTZValue() != null; // 断言带时区的时间戳值不为空，确保数据有效性
    return encode(column.getTimestampTZValue()); // 调用重载方法，将Instant值编码为长整数
  }

  public static Instant decodeTimestampTZ(long longTimestampTZ) { // 将长整数解码为Instant对象
    long milliOfSecond = longTimestampTZ % 1000; // 提取毫秒部分（最后3位）

    if (longTimestampTZ < 0) { // 如果时间戳为负数（1970年之前）
      // Convert the complement of the millisecondOfSecond to the actual millisecondOfSecond
      milliOfSecond += 1000 - 1; // 将补码转换为实际的毫秒值
    }
    return Instant.ofEpochSecond(longTimestampTZ / 1000, milliOfSecond * 1_000_000); // 根据纪元秒和纳秒创建Instant对象
  }

  @SuppressWarnings("JavaInstantGetSecondsGetNano")
  public static long encode(Instant instant) { // 将Instant对象编码为长整数，格式为"<epochSecond><millisecondOfSecond>"
    // A Java Instant object is internally represented with two components:
    // - the epoch second: the number of seconds since the epoch date 1970-01-01
    // - the nano of second: the number of nanoseconds since the start of the second.
    //
    // The range and precision of a ScalarDB TIMESTAMP and TIMESTAMPTZ is from January 1st of 1000
    // to December 31st of 9999, and its precision is up to 1 millisecond. Since the range is
    // smaller and precision less precise, both components can be encoded into a single long value.
    // The long value format is "<epochSecond><millisecondOfSecond>", where the rightmost 3 digits
    // are the millisecondOfSecond with a value from 000 to 999, the other digits on the left are
    // the epochSecond.
    // To preserve the timestamp ordering if the epochSecond is negative (in case an instant is
    // before 1970), the millisecondOfSecond is converted to its complement with the
    // formula "complementOfN = 1000 - 1 - N", where N is the millisecondOfSecond.
    //
    // For example:
    // - if epochSecond=12345 and millisecondOfSecond=789, then the encoded value will be 12345789
    // - if epochSecond=-12345 and millisecondOfSecond=789, then
    //   millisecondOfSecondComplement = 1000 - 1 - 789 = 210. So the encoded value will be
    //   -12345210.

    long encoded = instant.getEpochSecond() * 1000; // 将纪元秒乘以1000，为毫秒部分预留3位空间
    if (encoded < 0) { // 如果纪元秒为负数（1970年之前）
      // Convert the nanosecondOfSecond to millisecondOfSecond, compute its complement and subtract
      // it
      encoded -= 1000 - 1 - instant.getNano() / 1_000_000; // 将纳秒转换为毫秒，计算补码并减去，保持时间戳的正确排序
    } else { // 如果纪元秒为正数（1970年及之后）
      encoded += instant.getNano() / 1_000_000; // 将纳秒转换为毫秒并直接相加
    }
    return encoded; // 返回编码后的长整数值
  }
}
