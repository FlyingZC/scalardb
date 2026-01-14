package com.scalar.db.storage.jdbc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * An interface to convert time related types columns backing Java 8 time type to a corresponding
 * type that can be used in prepared statement by the JDBC driver
 *
 * @param <T_DATE> the converted type for LocalDate
 * @param <T_TIME> the converted type for LocalTime
 * @param <T_TIMESTAMP> the converted type for LocalDateTime
 * @param <T_TIMESTAMPTZ> the converted type for OffsetDateTime
 */
public interface RdbEngineTimeTypeStrategy<T_DATE, T_TIME, T_TIMESTAMP, T_TIMESTAMPTZ> { // JDBC时间类型转换策略接口,用于将Java 8时间类型转换为JDBC驱动支持的类型,解决不同RDBMS对时间类型支持的差异问题
  T_DATE convert(LocalDate date); // 将Java 8的LocalDate转换为特定数据库支持的日期类型,用于PreparedStatement参数绑定

  T_TIME convert(LocalTime time); // 将Java 8的LocalTime转换为特定数据库支持的时间类型,用于PreparedStatement参数绑定

  T_TIMESTAMP convert(LocalDateTime timestamp); // 将Java 8的LocalDateTime转换为特定数据库支持的时间戳类型,用于PreparedStatement参数绑定

  T_TIMESTAMPTZ convert(OffsetDateTime timestampTZ); // 将Java 8的OffsetDateTime转换为特定数据库支持的带时区时间戳类型,用于PreparedStatement参数绑定
}
