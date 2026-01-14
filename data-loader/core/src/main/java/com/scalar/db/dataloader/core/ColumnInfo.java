package com.scalar.db.dataloader.core;

import lombok.Builder;
import lombok.Value;

/**
 * Represents a column in a database table. // 表示数据库表中的一个列
 *
 * <p>This class holds the metadata for a column, including the namespace (schema), table name, and // 该类保存列的元数据，包括命名空间（模式）、表名和
 * the column name within the table. // 表中的列名
 */
@SuppressWarnings("SameNameButDifferent")
@Value
@Builder
public class ColumnInfo { // 列信息类，用于保存数据库列的元数据，包括命名空间、表名和列名，使用Lombok的@Value和@Builder注解简化代码

  /** The namespace (schema) where the table is located. */ // 表所在的命名空间（模式）
  String namespace; // 命名字符串，表示数据库的命名空间或schema名称

  /** The name of the table where the column resides. */ // 列所在的表名
  String tableName; // 表名字符串，表示列所属的数据库表名称

  /** The name of the column in the table. */ // 表中的列名
  String columnName; // 列名字符串，表示具体的数据库列名称
}