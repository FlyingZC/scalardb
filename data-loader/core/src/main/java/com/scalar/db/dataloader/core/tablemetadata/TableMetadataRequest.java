package com.scalar.db.dataloader.core.tablemetadata;

import lombok.Getter;

/** Represents the request for metadata for a single ScalarDB table */ // 表示获取单个ScalarDB表的元数据请求，用于在数据加载过程中指定目标表
@SuppressWarnings("SameNameButDifferent") // 抑制同名但不同类的警告，允许在不同上下文中使用相同名称
@Getter // Lombok注解，自动生成所有字段的getter方法，简化代码
public class TableMetadataRequest { // 表元数据请求类，作为数据加载器中获取表元数据的请求对象，封装了namespace和table两个核心标识信息

  private final String namespace; // ScalarDB命名空间，用于逻辑隔离不同的数据集合，对应数据库中的schema或namespace概念
  private final String table; // ScalarDB表名，标识具体的表，与namespace共同唯一确定一个表

  /**
   * Class constructor
   *
   * @param namespace ScalarDB namespace
   * @param table ScalarDB table name
   */ // 类构造函数，用于创建表元数据请求对象，接收命名空间和表名两个参数
  public TableMetadataRequest(String namespace, String table) { // 构造函数，初始化表元数据请求对象，设置目标表的命名空间和表名
    this.namespace = namespace; // 将传入的namespace参数赋值给成员变量，用于后续标识目标表所在的命名空间
    this.table = table; // 将传入的table参数赋值给成员变量，用于后续标识目标表的名称
  } // 构造函数结束，完成对象的初始化
} // 类定义结束，TableMetadataRequest类封装了获取表元数据所需的全部信息
