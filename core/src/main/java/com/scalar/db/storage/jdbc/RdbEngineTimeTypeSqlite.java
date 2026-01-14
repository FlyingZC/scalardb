package com.scalar.db.storage.jdbc; // JDBC存储引擎相关的包，包含各种关系型数据库的适配实现

import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 时间相关列编码工具类，用于将Java时间类型转换为数据库可存储的数值类型
import java.time.LocalDate; // Java 8日期类，表示不带时区的日期（年-月-日）
import java.time.LocalDateTime; // Java 8日期时间类，表示不带时区的日期和时间
import java.time.LocalTime; // Java 8时间类，表示不带时区的时间（时-分-秒-纳秒）
import java.time.OffsetDateTime; // Java 8带偏移量的日期时间类，表示带时区偏移的日期时间

public class RdbEngineTimeTypeSqlite // SQLite数据库的时间类型转换策略实现类，负责将Java时间类型转换为SQLite可存储的数值类型
    implements RdbEngineTimeTypeStrategy<Integer, Long, Long, Long> { // 实现RdbEngineTimeTypeStrategy接口，泛型参数分别表示：LocalDate转换为Integer，LocalTime转换为Long，LocalDateTime转换为Long，OffsetDateTime转换为Long

  @Override // 重写接口方法，将LocalDate日期类型转换为Integer类型，SQLite使用整数存储日期
  public Integer convert(LocalDate date) { // 将Java LocalDate对象编码为整数，以便在SQLite中存储
    return TimeRelatedColumnEncodingUtils.encode(date); // 调用编码工具类将日期转换为整数表示
  }

  @Override // 重写接口方法，将LocalTime时间类型转换为Long类型，SQLite使用长整型存储时间
  public Long convert(LocalTime time) { // 将Java LocalTime对象编码为长整型，以便在SQLite中存储
    return TimeRelatedColumnEncodingUtils.encode(time); // 调用编码工具类将时间转换为长整型表示
  }

  @Override // 重写接口方法，将LocalDateTime日期时间类型转换为Long类型，SQLite使用长整型存储时间戳
  public Long convert(LocalDateTime timestamp) { // 将Java LocalDateTime对象编码为长整型，以便在SQLite中存储
    return TimeRelatedColumnEncodingUtils.encode(timestamp); // 调用编码工具类将日期时间转换为长整型表示
  }

  @Override // 重写接口方法，将OffsetDateTime带时区偏移的日期时间类型转换为Long类型
  public Long convert(OffsetDateTime timestampTZ) { // 将Java OffsetDateTime对象编码为长整型，转换为Instant后存储
    return TimeRelatedColumnEncodingUtils.encode(timestampTZ.toInstant()); // 先将OffsetDateTime转换为Instant（UTC时间线上的瞬时点），再编码为长整型
  }
}
