package com.scalar.db.storage.jdbc.query; // JDBC查询工具类的包声明，该包包含与SQL查询构建相关的工具类

import com.scalar.db.api.ConditionalExpression; // 导入条件表达式接口，用于定义条件操作符
import com.scalar.db.storage.jdbc.RdbEngineStrategy; // 导入关系型数据库引擎策略接口，用于处理不同数据库的SQL语法差异

public final class QueryUtils { // JDBC查询工具类，提供静态方法用于生成SQL条件语句字符串，final表示不可被继承

  private QueryUtils() {} // 私有构造函数，防止实例化，确保该类只能通过静态方法调用

  public static String getConditionString( // 静态方法：根据列名、条件操作符和数据库引擎策略生成SQL条件字符串
      String columnName, ConditionalExpression.Operator operator, RdbEngineStrategy rdbEngine) { // 参数：列名、条件操作符类型、数据库引擎策略对象
    switch (operator) { // 根据条件操作符类型进行分支处理
      case EQ: // 等于操作符
        return rdbEngine.enclose(columnName) + "=?"; // 返回"列名=?"的SQL条件，enclose方法用于处理列名的数据库特定语法（如MySQL的反引号、PostgreSQL的双引号）
      case NE: // 不等于操作符
        return rdbEngine.enclose(columnName) + "<>?"; // 返回"列名<>?"的SQL条件
      case GT: // 大于操作符
        return rdbEngine.enclose(columnName) + ">?"; // 返回"列名>?"的SQL条件
      case GTE: // 大于等于操作符
        return rdbEngine.enclose(columnName) + ">=?"; // 返回"列名>=?"的SQL条件
      case LT: // 小于操作符
        return rdbEngine.enclose(columnName) + "<?"; // 返回"列名<?"的SQL条件
      case LTE: // 小于等于操作符
        return rdbEngine.enclose(columnName) + "<=?"; // 返回"列名<=?"的SQL条件
      case IS_NULL: // IS NULL操作符
        return rdbEngine.enclose(columnName) + " IS NULL"; // 返回"列名 IS NULL"的SQL条件
      case IS_NOT_NULL: // IS NOT NULL操作符
        return rdbEngine.enclose(columnName) + " IS NOT NULL"; // 返回"列名 IS NOT NULL"的SQL条件
      default: // 默认分支，处理未知的操作符类型
        throw new AssertionError(); // 抛出断言错误，表示不应该执行到这里，通常意味着有未处理的操作符类型
    } // switch语句结束
  } // 方法结束
} // 类结束