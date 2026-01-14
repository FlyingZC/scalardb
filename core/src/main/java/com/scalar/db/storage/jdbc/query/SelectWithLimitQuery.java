package com.scalar.db.storage.jdbc.query;

import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class SelectWithLimitQuery extends SimpleSelectQuery { // 继承自SimpleSelectQuery的SELECT查询类，用于构建带有LIMIT子句的SQL查询语句，在JDBC存储层中实现结果集分页功能，通过限制返回行数来优化查询性能

  private final int limit; // 限制返回结果集的最大行数，用于实现分页查询或控制数据返回量，该值在构造时确定且不可变

  public SelectWithLimitQuery(Builder builder, int limit) { // 构造函数，初始化带LIMIT子句的SELECT查询对象，接收Builder对象和limit参数
    super(builder); // 调用父类SimpleSelectQuery的构造函数，完成基础查询配置的初始化
    assert limit > 0; // 断言limit值必须大于0，确保LIMIT子句的合法性
    this.limit = limit; // 将传入的limit值赋给成员变量，用于后续SQL语句构建
  }

  @Override
  public String sql() { // 重写父类方法，生成带有LIMIT子句的完整SQL查询语句
    return super.sql() + " LIMIT " + limit; // 调用父类的sql()方法获取基础SELECT语句，并在末尾追加LIMIT子句，限制返回结果集的行数
  }
}
