package com.scalar.db.storage.jdbc; // JDBC存储测试工具类所在的包路径

import com.scalar.db.io.Column; // 导入ScalarDB的列接口
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举
import com.scalar.db.io.DoubleColumn; // 导入双精度浮点数列实现
import com.scalar.db.io.FloatColumn; // 导入单精度浮点数列实现
import com.scalar.db.io.TextColumn; // 导入文本列实现
import com.scalar.db.util.TestUtils; // 导入测试工具类
import java.sql.Connection; // 导入JDBC连接接口
import java.util.List; // 导入列表接口
import java.util.Map; // 导入映射接口
import java.util.Map.Entry; // 导入映射条目接口
import java.util.Random; // 导入随机数生成器
import java.util.stream.Collectors; // 导入流收集器工具
import java.util.stream.IntStream; // 导入整数流工具

public final class JdbcTestUtils { // JDBC存储测试工具类，提供各种数据库特定的测试辅助方法和数据类型过滤功能

  public static final double MAX_ORACLE_DOUBLE_VALUE = 9.99999999999999E125D; // Oracle数据库支持的最大双精度浮点数值常量
  public static final double MIN_ORACLE_DOUBLE_VALUE = -9.99999999999999E125D; // Oracle数据库支持的最小双精度浮点数值常量

  private JdbcTestUtils() {} // 私有构造函数，防止实例化该工具类

  public static Column<?> getRandomOracleDoubleValue(Random random, String columnName) { // 获取Oracle数据库范围内的随机双精度浮点数列值
    return DoubleColumn.of(columnName, nextOracleDouble(random)); // 使用随机数生成器创建Oracle范围内的双精度列
  }

  public static Column<?> getRandomOracleDoubleColumn(Random random, String columnName) { // 获取Oracle数据库范围内的随机双精度浮点数列（与上一个方法功能相同）
    return DoubleColumn.of(columnName, nextOracleDouble(random)); // 使用随机数生成器创建Oracle范围内的双精度列
  }

  public static double nextOracleDouble(Random random) { // 生成Oracle数据库范围内的随机双精度浮点数
    return random // 使用随机数生成器
        .doubles(1, MIN_ORACLE_DOUBLE_VALUE, MAX_ORACLE_DOUBLE_VALUE) // 生成1个在Oracle最小值和最大值之间的随机双精度数
        .findFirst() // 获取第一个值
        .orElse(0.0d); // 如果没有值则返回0.0
  }

  public static DoubleColumn getMinOracleDoubleValue(String columnName) { // 获取Oracle数据库支持的最小双精度浮点数列
    return DoubleColumn.of(columnName, MIN_ORACLE_DOUBLE_VALUE); // 创建包含Oracle最小双精度值的列
  }

  public static DoubleColumn getMaxOracleDoubleValue(String columnName) { // 获取Oracle数据库支持的最大双精度浮点数列
    return DoubleColumn.of(columnName, MAX_ORACLE_DOUBLE_VALUE); // 创建包含Oracle最大双精度值的列
  }

  public static FloatColumn getMinDb2FloatValue(String columnName) { // 获取DB2数据库支持的最小单精度浮点数列
    return FloatColumn.of(columnName, Float.MIN_NORMAL); // 创建包含DB2最小单精度值的列，使用Float.MIN_NORMAL确保规范化浮点数
  }

  public static DoubleColumn getMinDb2DoubleValue(String columnName) { // 获取DB2数据库支持的最小双精度浮点数列
    return DoubleColumn.of(columnName, Double.MIN_NORMAL); // 创建包含DB2最小双精度值的列，使用Double.MIN_NORMAL确保规范化浮点数
  }

  public static TextColumn getMaxSqlServerTextValue(String columnName) { // 获取SQL Server数据库支持的最大文本列值
    // Since SQL Server can't handle 0xFF character correctly, we use "ZZZ..." as the max value // 由于SQL Server无法正确处理0xFF字符，因此使用"ZZZ..."作为最大值
    StringBuilder builder = new StringBuilder(); // 创建字符串构建器用于构建最大文本值
    IntStream.range(0, TestUtils.MAX_TEXT_COUNT).forEach(i -> builder.append('Z')); // 循环添加MAX_TEXT_COUNT个'Z'字符到构建器中
    return TextColumn.of(columnName, builder.toString()); // 创建包含最大文本值的列
  }

  public static boolean isPostgresql(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为PostgreSQL
    return rdbEngine instanceof RdbEnginePostgresql; // 使用instanceof检查是否为PostgreSQL引擎实例
  }

  public static boolean isMysql(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为MySQL
    return rdbEngine instanceof RdbEngineMysql; // 使用instanceof检查是否为MySQL引擎实例
  }

  public static boolean isOracle(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为Oracle
    return rdbEngine instanceof RdbEngineOracle; // 使用instanceof检查是否为Oracle引擎实例
  }

  public static boolean isSqlServer(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为SQL Server
    return rdbEngine instanceof RdbEngineSqlServer; // 使用instanceof检查是否为SQL Server引擎实例
  }

  public static boolean isSqlite(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为SQLite
    return rdbEngine instanceof RdbEngineSqlite; // 使用instanceof检查是否为SQLite引擎实例
  }

  public static boolean isYugabyte(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为YugabyteDB
    return rdbEngine instanceof RdbEngineYugabyte; // 使用instanceof检查是否为YugabyteDB引擎实例
  }

  public static boolean isDb2(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为DB2
    return rdbEngine instanceof RdbEngineDb2; // 使用instanceof检查是否为DB2引擎实例
  }

  public static boolean isMariaDB(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为MariaDB
    return rdbEngine instanceof RdbEngineMariaDB; // 使用instanceof检查是否为MariaDB引擎实例
  }

  public static boolean isTidb(RdbEngineStrategy rdbEngine) { // 判断给定的数据库引擎策略是否为TiDB
    return rdbEngine instanceof RdbEngineTidb; // 使用instanceof检查是否为TiDB引擎实例
  }

  /**
   * Filters the data types based on the RDB engine and the excluded data types.
   *
   * @param typesToBeFiltered the data types to be filtered
   * @param currentRdbEngine the current {@code RdbEngine} used in the test
   * @param excludedDataTypesByRdbEngine a list of data types to be excluded by {@code RdbEngine}
   * @return the data types that are not excluded
   */
  public static List<DataType> filterDataTypes( // 根据RDB引擎和排除的数据类型过滤数据类型列表
      List<DataType> typesToBeFiltered, // 待过滤的数据类型列表
      RdbEngineStrategy currentRdbEngine, // 当前测试中使用的RDB引擎策略
      Map<Class<? extends RdbEngineStrategy>, List<DataType>> excludedDataTypesByRdbEngine) { // 按RDB引擎分类的排除数据类型映射
    return typesToBeFiltered.stream() // 将待过滤的数据类型列表转换为流
        .filter( // 应用过滤条件
            type -> { // 对每个数据类型进行过滤判断
              for (Entry<Class<? extends RdbEngineStrategy>, List<DataType>> excludedTypesByEngine : // 遍历每个引擎的排除数据类型条目
                  excludedDataTypesByRdbEngine.entrySet()) { // 获取排除数据类型映射的所有条目
                if (excludedTypesByEngine.getKey().equals(currentRdbEngine.getClass()) // 如果当前引擎类与排除条目的引擎类匹配
                    && excludedTypesByEngine.getValue().contains(type)) { // 并且该引擎的排除列表包含当前数据类型
                  return false; // 返回false表示该数据类型应该被排除
                }
              }
              return true; // 如果没有匹配的排除条件，返回true表示保留该数据类型
            })
        .collect(Collectors.toList()); // 将过滤后的流收集为列表
  }

  public static Isolation getIsolationLevel(int isolationLevel) { // 将JDBC的事务隔离级别转换为ScalarDB的Isolation枚举
    switch (isolationLevel) { // 根据输入的隔离级别整数值进行分支判断
      case Connection.TRANSACTION_READ_UNCOMMITTED: // 如果是读未提交隔离级别
        return Isolation.READ_UNCOMMITTED; // 返回ScalarDB的读未提交隔离级别
      case Connection.TRANSACTION_READ_COMMITTED: // 如果是读已提交隔离级别
        return Isolation.READ_COMMITTED; // 返回ScalarDB的读已提交隔离级别
      case Connection.TRANSACTION_REPEATABLE_READ: // 如果是可重复读隔离级别
        return Isolation.REPEATABLE_READ; // 返回ScalarDB的可重复读隔离级别
      case Connection.TRANSACTION_SERIALIZABLE: // 如果是串行化隔离级别
        return Isolation.SERIALIZABLE; // 返回ScalarDB的串行化隔离级别
      default: // 如果是未知的隔离级别
        throw new IllegalArgumentException("Invalid isolation level: " + isolationLevel); // 抛出非法参数异常
    }
  }
}
