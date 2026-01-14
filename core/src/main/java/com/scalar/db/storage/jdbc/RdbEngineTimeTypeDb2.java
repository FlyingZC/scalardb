package com.scalar.db.storage.jdbc;

import static java.time.temporal.ChronoField.DAY_OF_MONTH;
import static java.time.temporal.ChronoField.HOUR_OF_DAY;
import static java.time.temporal.ChronoField.MINUTE_OF_HOUR;
import static java.time.temporal.ChronoField.MONTH_OF_YEAR;
import static java.time.temporal.ChronoField.NANO_OF_SECOND;
import static java.time.temporal.ChronoField.SECOND_OF_MINUTE;
import static java.time.temporal.ChronoField.YEAR;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.format.SignStyle;

class RdbEngineTimeTypeDb2 // 实现Db2数据库的时间类型转换策略类，负责将Java时间类型转换为Db2兼容的时间字符串格式
    implements RdbEngineTimeTypeStrategy<String, LocalDateTime, String, String> {
  /** A formatter for a Db2 DATE literal. The format is "YYYY-MM-DD". For example, "2020-03-04". */ // Db2日期字面量的格式化器，格式为"YYYY-MM-DD"，例如"2020-03-04"
  public static final DateTimeFormatter DATE_FORMATTER = // 定义Db2日期格式化器，用于将LocalDate转换为"YYYY-MM-DD"格式的字符串
      new DateTimeFormatterBuilder() // 创建日期时间格式化构建器，用于构建自定义的日期格式
          .appendValue(YEAR, 4, 4, SignStyle.NEVER) // 添加年份字段，固定4位数字，不显示符号
          .appendLiteral('-') // 添加字面量分隔符"-"
          .appendValue(MONTH_OF_YEAR, 2) // 添加月份字段，固定2位数字
          .appendLiteral('-') // 添加字面量分隔符"-"
          .appendValue(DAY_OF_MONTH, 2) // 添加日期字段，固定2位数字
          .toFormatter() // 构建并返回格式化器对象
          .withResolverStyle(ResolverStyle.STRICT) // 设置解析风格为严格模式，确保日期值的有效性
          .withChronology(IsoChronology.INSTANCE); // 设置使用ISO日历系统
  /**
   * A formatter for a Db2 TIMESTAMP type literal. The format is "YYYY-MM-DD HH:MM:SS[.FFFFFF]". For
   * example, "2020-03-04 12:34:56.123". The fractional second is optional.
   */ // Db2时间戳字面量的格式化器，格式为"YYYY-MM-DD HH:MM:SS[.FFFFFF]"，例如"2020-03-04 12:34:56.123"，小数秒部分是可选的
  public static final DateTimeFormatter TIMESTAMP_FORMATTER = // 定义Db2时间戳格式化器，用于将LocalDateTime或OffsetDateTime转换为"YYYY-MM-DD HH:MM:SS[.FFF]"格式的字符串
      new DateTimeFormatterBuilder() // 创建日期时间格式化构建器，用于构建自定义的时间戳格式
          .append(DATE_FORMATTER) // 复用已有的日期格式化器，添加日期部分
          .appendLiteral(' ') // 添加字面量分隔符空格
          .appendValue(HOUR_OF_DAY, 2) // 添加小时字段（24小时制），固定2位数字
          .appendLiteral(':') // 添加字面量分隔符":"
          .appendValue(MINUTE_OF_HOUR, 2) // 添加分钟字段，固定2位数字
          .appendLiteral(':') // 添加字面量分隔符":"
          .appendValue(SECOND_OF_MINUTE, 2) // 添加秒字段，固定2位数字
          .optionalStart() // 开始可选部分，用于处理可选的小数秒
          .appendFraction(NANO_OF_SECOND, 0, 3, true) // 添加纳秒字段，0到3位数字，表示毫秒
          .toFormatter() // 构建并返回格式化器对象
          .withZone(ZoneOffset.UTC); // 设置时区为UTC，确保时间戳的一致性

  private final JdbcConfig config; // JDBC配置对象，用于获取Db2特定的配置参数，如时间列的默认日期组件

  public RdbEngineTimeTypeDb2(JdbcConfig config) { // 构造函数，接收JdbcConfig对象以初始化Db2时间类型转换器
    this.config = config; // 保存传入的配置对象供后续方法使用
  }

  @Override
  public String convert(LocalDate date) { // 将Java的LocalDate对象转换为Db2兼容的日期字符串格式
    return DATE_FORMATTER.format(date); // 使用日期格式化器将LocalDate格式化为"YYYY-MM-DD"字符串
  }

  @Override
  public LocalDateTime convert(LocalTime time) { // 将Java的LocalTime对象转换为Db2兼容的LocalDateTime对象，因为Db2的TIME类型需要包含日期组件
    return LocalDateTime.of(config.getDb2TimeColumnDefaultDateComponent(), time); // 使用配置中指定的默认日期组件（通常是1970-01-01）与时间组合成LocalDateTime
  }

  @Override
  public String convert(LocalDateTime timestamp) { // 将Java的LocalDateTime对象转换为Db2兼容的时间戳字符串格式
    return TIMESTAMP_FORMATTER.format(timestamp); // 使用时间戳格式化器将LocalDateTime格式化为"YYYY-MM-DD HH:MM:SS[.FFF]"字符串
  }

  @Override
  public String convert(OffsetDateTime timestamp) { // 将Java的OffsetDateTime对象转换为Db2兼容的时间戳字符串格式
    return TIMESTAMP_FORMATTER.format(timestamp); // 使用时间戳格式化器将OffsetDateTime格式化为"YYYY-MM-DD HH:MM:SS[.FFF]"字符串，自动转换为UTC时区
  }
}
