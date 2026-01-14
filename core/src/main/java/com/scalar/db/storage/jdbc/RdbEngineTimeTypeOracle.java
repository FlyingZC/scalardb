package com.scalar.db.storage.jdbc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;

public class RdbEngineTimeTypeOracle // Oracle数据库时间类型转换策略实现类，负责将各种时间类型转换为Oracle兼容的表示形式
    implements RdbEngineTimeTypeStrategy<LocalDate, LocalDateTime, LocalDateTime, OffsetDateTime> { // 实现时间类型转换策略接口，泛型参数分别表示：日期类型、时间类型、时间戳类型、带时区的时间戳类型
  private final JdbcConfig config; // JDBC配置对象，包含Oracle数据库的连接配置和时间类型相关参数，用于获取时间列的默认日期组件

  public RdbEngineTimeTypeOracle(JdbcConfig config) { // 构造函数，初始化Oracle时间类型转换策略，接收JDBC配置对象作为参数
    this.config = config; // 将传入的配置对象保存到成员变量中，供后续转换方法使用
  }

  @Override
  public LocalDate convert(LocalDate date) { // 转换日期类型，接收LocalDate对象作为输入参数
    return date; // 直接返回原始日期对象，因为Oracle的DATE类型与Java的LocalDate可以直接映射，无需转换
  }

  @Override
  public LocalDateTime convert(LocalTime time) { // 转换时间类型，接收LocalTime对象作为输入参数
    return LocalDateTime.of(config.getOracleTimeColumnDefaultDateComponent(), time); // 将LocalTime与配置中的默认日期组件组合成LocalDateTime，因为Oracle的TIME列实际存储为TIMESTAMP类型，需要补全日期部分
  }

  @Override
  public LocalDateTime convert(LocalDateTime timestamp) { // 转换时间戳类型，接收LocalDateTime对象作为输入参数
    return timestamp; // 直接返回原始时间戳对象，Oracle的TIMESTAMP类型与Java的LocalDateTime可以直接映射
  }

  @Override
  public OffsetDateTime convert(OffsetDateTime timestampTZ) { // 转换带时区的时间戳类型，接收OffsetDateTime对象作为输入参数
    return timestampTZ; // 直接返回原始带时区时间戳对象，Oracle的TIMESTAMP WITH TIME ZONE类型与Java的OffsetDateTime可以直接映射
  }
}
