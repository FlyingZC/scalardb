package com.scalar.db.dataloader.core;

/** Represents a key-value pair for a column and its corresponding value. */ // 表示列名及其对应值的键值对，用于scalardb数据加载器中标识和存储列数据
public class ColumnKeyValue { // 列键值对类，用于在数据导入导出过程中封装列名和列值
  private final String columnName; // 列名字段，存储数据库表中的列名，用于标识数据所属的列，final修饰保证不可变性
  private final String columnValue; // 列值字段，存储该列对应的值，以字符串形式表示，final修饰保证不可变性

  /**
   * Class constructor
   *
   * @param columnName the column name
   * @param columnValue the column value
   */ // 类构造函数，用于创建列键值对实例
  public ColumnKeyValue(String columnName, String columnValue) { // 构造函数，接收列名和列值作为参数，初始化字段
    this.columnName = columnName; // 将传入的列名参数赋值给实例变量columnName，建立对象与列名的关联
    this.columnValue = columnValue; // 将传入的列值参数赋值给实例变量columnValue，建立对象与列值的关联
  }

  /**
   * Gets the column name
   *
   * @return the column name
   */ // 获取列名的访问方法，用于外部获取该对象所代表的列名
  public String getColumnName() { // 公共getter方法，返回存储的列名字符串
    return columnName; // 返回实例变量columnName，提供对列名的只读访问
  }

  /**
   * Gets the column value
   *
   * @return the column value
   */ // 获取列值的访问方法，用于外部获取该对象所代表的列值
  public String getColumnValue() { // 公共getter方法，返回存储的列值字符串
    return columnValue; // 返回实例变量columnValue，提供对列值的只读访问
  }
}
