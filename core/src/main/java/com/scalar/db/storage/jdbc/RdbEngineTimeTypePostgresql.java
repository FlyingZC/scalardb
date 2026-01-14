package com.scalar.db.storage.jdbc; // 定义包名，该类属于JDBC存储引擎的数据库时间类型处理模块

import java.time.LocalDate; // 导入LocalDate类，用于处理PostgreSQL的日期类型
import java.time.LocalDateTime; // 导入LocalDateTime类，用于处理PostgreSQL的日期时间类型
import java.time.LocalTime; // 导入LocalTime类，用于处理PostgreSQL的时间类型
import java.time.OffsetDateTime; // 导入OffsetDateTime类，用于处理PostgreSQL的带时区偏移的日期时间类型

public class RdbEngineTimeTypePostgresql // PostgreSQL数据库的时间类型转换策略实现类，实现了RdbEngineTimeTypeStrategy接口，用于处理PostgreSQL特有的时间类型转换逻辑
    implements RdbEngineTimeTypeStrategy<LocalDate, LocalTime, LocalDateTime, OffsetDateTime> { // 实现RdbEngineTimeTypeStrategy接口，泛型参数指定了PostgreSQL支持的时间类型：LocalDate（日期）、LocalTime（时间）、LocalDateTime（日期时间）、OffsetDateTime（带时区偏移的日期时间）
  @Override // 重写接口方法，将LocalDate类型的日期值转换为PostgreSQL兼容的日期格式
  public LocalDate convert(LocalDate date) { // 转换LocalDate类型的方法，由于PostgreSQL原生支持LocalDate，直接返回原值即可
    return date; // 直接返回传入的LocalDate对象，无需任何转换，因为PostgreSQL的DATE类型与Java的LocalDate完全兼容
  } // 方法结束

  @Override // 重写接口方法，将LocalTime类型的时间值转换为PostgreSQL兼容的时间格式
  public LocalTime convert(LocalTime time) { // 转换LocalTime类型的方法，由于PostgreSQL原生支持LocalTime，直接返回原值即可
    return time; // 直接返回传入的LocalTime对象，无需任何转换，因为PostgreSQL的TIME类型与Java的LocalTime完全兼容
  } // 方法结束

  @Override // 重写接口方法，将LocalDateTime类型的日期时间值转换为PostgreSQL兼容的日期时间格式
  public LocalDateTime convert(LocalDateTime timestamp) { // 转换LocalDateTime类型的方法，由于PostgreSQL原生支持LocalDateTime，直接返回原值即可
    return timestamp; // 直接返回传入的LocalDateTime对象，无需任何转换，因为PostgreSQL的TIMESTAMP类型与Java的LocalDateTime完全兼容
  } // 方法结束

  @Override // 重写接口方法，将OffsetDateTime类型的带时区偏移的日期时间值转换为PostgreSQL兼容的带时区偏移的日期时间格式
  public OffsetDateTime convert(OffsetDateTime timestampTZ) { // 转换OffsetDateTime类型的方法，由于PostgreSQL原生支持OffsetDateTime，直接返回原值即可
    return timestampTZ; // 直接返回传入的OffsetDateTime对象，无需任何转换，因为PostgreSQL的TIMESTAMPTZ类型与Java的OffsetDateTime完全兼容
  } // 方法结束
} // 类定义结束