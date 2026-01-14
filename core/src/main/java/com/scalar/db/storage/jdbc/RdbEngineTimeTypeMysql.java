package com.scalar.db.storage.jdbc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;

public class RdbEngineTimeTypeMysql // 这是一个针对 MySQL 数据库的时间类型转换策略实现类，负责将 Java 的时间类型转换为 MySQL 兼容的时间类型，实现了 RdbEngineTimeTypeStrategy 接口，定义了日期、时间、时间戳和带时区时间戳的转换规则
    implements RdbEngineTimeTypeStrategy<LocalDate, LocalTime, LocalDateTime, LocalDateTime> { // 泛型参数分别表示：LocalDate（日期类型）、LocalTime（时间类型）、LocalDateTime（时间戳类型）、LocalDateTime（带时区时间戳转换后的类型，MySQL 不支持带时区的时间戳，所以转换为 LocalDateTime）
  @Override // 实现接口方法，将 Java 的 LocalDate 类型转换为 MySQL 兼容的日期类型
  public LocalDate convert(LocalDate date) { // 转换方法，输入参数为 Java 的 LocalDate 对象，表示日期值
    return date; // MySQL 直接支持 LocalDate 类型，无需转换，直接返回原值
  }

  @Override // 实现接口方法，将 Java 的 LocalTime 类型转换为 MySQL 兼容的时间类型
  public LocalTime convert(LocalTime time) { // 转换方法，输入参数为 Java 的 LocalTime 对象，表示时间值
    return time; // MySQL 直接支持 LocalTime 类型，无需转换，直接返回原值
  }

  @Override // 实现接口方法，将 Java 的 LocalDateTime 类型转换为 MySQL 兼容的时间戳类型
  public LocalDateTime convert(LocalDateTime timestamp) { // 转换方法，输入参数为 Java 的 LocalDateTime 对象，表示不带时区的时间戳值
    return timestamp; // MySQL 直接支持 LocalDateTime 类型，无需转换，直接返回原值
  }

  @Override // 实现接口方法，将 Java 的 OffsetDateTime 类型（带时区的时间戳）转换为 MySQL 兼容的时间戳类型
  public LocalDateTime convert(OffsetDateTime timestampTZ) { // 转换方法，输入参数为 Java 的 OffsetDateTime 对象，表示带时区的时间戳值
    // Encoding as an OffsetDateTime result in the time being offset arbitrarily depending on the // 原有英文注释说明：如果编码为 OffsetDateTime，会导致时间根据客户端、会话或服务器时区任意偏移，因此我们将其编码为 LocalDateTime 代替
    // client, session or server time zone. So we encode it as a LocalDateTime instead. // 原有英文注释说明：为了避免时区偏移问题，将带时区的时间戳转换为不带时区的 LocalDateTime
    return timestampTZ.toLocalDateTime(); // 调用 toLocalDateTime() 方法将 OffsetDateTime 转换为 LocalDateTime，丢弃时区信息，只保留本地日期时间，避免时区偏移问题
  }
}
