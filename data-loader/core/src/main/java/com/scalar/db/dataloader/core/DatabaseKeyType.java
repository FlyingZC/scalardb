package com.scalar.db.dataloader.core;

/** Type of key in database */ // 数据库键类型枚举，用于区分分区键和聚类键，在data-loader模块中用于处理数据导入时的键类型识别和映射逻辑
public enum DatabaseKeyType { // 定义数据库键类型的枚举类，支持两种键类型：分区键和聚类键，这是data-loader处理数据导入时的核心类型系统
  /** Represents a partition key, which determines the partition where the data is stored. */ // 分区键枚举常量，用于标识数据库表中的分区键，决定数据在数据库中的物理存储位置，是数据分片和路由的基础
  PARTITION, // 分区键类型，在data-loader中用于识别和处理数据导入时的分区键字段，确保数据正确路由到对应的分区

  /** Represents a clustering key, which determines the order of data within a partition. */ // 聚类键枚举常量，用于标识数据库表中的聚类键，决定同一分区内数据的排序顺序，支持范围查询和有序扫描
  CLUSTERING // 聚类键类型，在data-loader中用于识别和处理数据导入时的聚类键字段，确保数据按照指定的顺序存储在同一分区内
}
