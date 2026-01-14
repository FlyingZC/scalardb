package com.scalar.db.storage.jdbc;

public enum KeyType { // 定义键类型枚举，用于标识JDBC存储中的分区键和聚类键类型
  PARTITION, // 表示分区键类型，用于标识表的主分区键，决定数据在数据库中的物理分布位置
  CLUSTERING // 表示聚类键类型，用于标识同一分区内的排序键，控制数据在分区内的存储顺序和查询效率
}
