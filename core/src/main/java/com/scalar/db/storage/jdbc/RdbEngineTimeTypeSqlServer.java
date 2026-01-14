package com.scalar.db.storage.jdbc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import microsoft.sql.DateTimeOffset;

public class RdbEngineTimeTypeSqlServer // SQL Server数据库时间类型转换策略类，负责将Java时间类型转换为SQL Server兼容的格式，实现RdbEngineTimeTypeStrategy接口，定义了四种时间类型的泛型参数：日期类型转换为String、时间类型保持LocalTime、时间戳类型转换为String、带时区的时间戳类型转换为DateTimeOffset
    implements RdbEngineTimeTypeStrategy<String, LocalTime, String, DateTimeOffset> {

  @Override // 重写接口方法，将LocalDate日期对象转换为SQL Server兼容的字符串格式
  public String convert(LocalDate date) { // 转换LocalDate日期为String格式，使用BASIC_ISO_DATE格式器（yyyyMMdd）以避免儒略历到公历转换（1582年10月15日）时的10天偏移问题
    // Pass the date value as text otherwise the dates before the Julian to Gregorian Calendar
    // transition (October 15, 1582) will be offset by 10 days. // 将日期值作为文本传递，否则儒略历到公历转换（1582年10月15日）之前的日期会偏移10天
    return date.format(DateTimeFormatter.BASIC_ISO_DATE); // 使用BASIC_ISO_DATE格式器将日期格式化为yyyyMMdd字符串，避免SQL Server在处理早期日期时出现偏移
  }

  @Override // 重写接口方法，将LocalTime时间对象进行转换
  public LocalTime convert(LocalTime time) { // 转换LocalTime时间，SQL Server可以直接使用Java的LocalTime类型，无需特殊转换
    return time; // 直接返回原始的LocalTime对象，因为SQL Server JDBC驱动原生支持LocalTime类型
  }

  @Override // 重写接口方法，将LocalDateTime时间戳对象转换为SQL Server兼容的字符串格式
  public String convert(LocalDateTime timestamp) { // 转换LocalDateTime时间戳为String格式，使用ISO_DATE_TIME格式器以避免儒略历到公历转换时的10天偏移问题
    // Pass the timestamp value as text otherwise the dates before the Julian to Gregorian Calendar
    // transition (October 15, 1582) will be offset by 10 days. // 将时间戳值作为文本传递，否则儒略历到公历转换（1582年10月15日）之前的日期会偏移10天
    return timestamp.format(DateTimeFormatter.ISO_DATE_TIME); // 使用ISO_DATE_TIME格式器将时间戳格式化为ISO 8601标准字符串（如2023-01-01T12:00:00），确保日期精度正确
  }

  @Override // 重写接口方法，将OffsetDateTime带时区的时间戳对象转换为SQL Server的DateTimeOffset类型
  public DateTimeOffset convert(OffsetDateTime timestampTZ) { // 转换OffsetDateTime带时区时间戳为SQL Server的DateTimeOffset类型，使用SQL Server JDBC驱动提供的专用类进行编码
    // When using SQLServer DATETIMEOFFSET data type, we should use the SQLServer JDBC driver's
    // microsoft.sql.DateTimeOffset class for encoding the value. // 当使用SQL Server的DATETIMEOFFSET数据类型时，应该使用SQL Server JDBC驱动的microsoft.sql.DateTimeOffset类来编码值
    return DateTimeOffset.valueOf(timestampTZ); // 使用SQL Server JDBC驱动提供的DateTimeOffset.valueOf方法将Java的OffsetDateTime转换为SQL Server的DateTimeOffset类型，保留时区信息
  }
}
