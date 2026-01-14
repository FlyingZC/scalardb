package com.scalar.db.storage.jdbc.query;

import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class SelectWithFetchFirstNRowsOnly extends SimpleSelectQuery { // 用于构建带有FETCH FIRST N ROWS ONLY子句的SQL查询语句，限制返回结果的最大行数，线程安全类

  private final int limit; // 限制返回结果的最大行数，该值必须大于0

  public SelectWithFetchFirstNRowsOnly(Builder builder, int limit) { // 构造函数，接收查询构建器和限制行数参数，初始化带有行数限制的查询对象
    super(builder); // 调用父类SimpleSelectQuery的构造函数，初始化基础查询构建器
    assert limit > 0; // 断言限制行数必须大于0，确保参数有效性
    this.limit = limit; // 将传入的限制行数赋值给成员变量
  }

  @Override
  public String sql() { // 生成带有FETCH FIRST N ROWS ONLY子句的完整SQL查询语句
    return super.sql() + " FETCH FIRST " + limit + " ROWS ONLY"; // 调用父类的sql()方法获取基础查询语句，并在末尾追加FETCH FIRST子句来限制返回行数
  }
}
