package com.scalar.db.storage.jdbc.query;

import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class SelectWithTop extends SimpleSelectQuery { // SQL Server专用的SELECT查询类，支持TOP子句限制返回行数，继承自SimpleSelectQuery，线程安全

  private final int limit; // TOP子句的limit值，表示最多返回的行数，final保证不可变

  public SelectWithTop(Builder builder, int limit) { // 构造函数，接收Builder对象和limit值，初始化SQL Server TOP查询
    super(builder); // 调用父类SimpleSelectQuery的构造函数，初始化基础查询构建器
    assert limit > 0; // 断言limit必须大于0，确保参数合法性
    this.limit = limit; // 将limit值赋给成员变量，保存限制行数
  }

  @Override
  public String sql() { // 重写sql方法，生成包含TOP子句的SQL语句
    // This inserts "TOP ${limit}" clause, specific to SqlServer, right after the "SELECT" clause of
    // the query returned by super.sql()
    return new StringBuilder(super.sql()).insert(7, "TOP " + limit + " ").toString(); // 获取父类生成的SQL语句，在"SELECT"后（位置7）插入"TOP ${limit}"子句，生成SQL Server兼容的分页SQL
  }
}
