package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的工具类和配置

import com.google.common.annotations.VisibleForTesting; // 导入Google的VisibleForTesting注解，用于标记测试可见的方法
import java.sql.Connection; // 导入JDBC连接类，用于数据库连接管理
import java.sql.JDBCType; // 导入JDBC类型枚举，用于SQL类型映射
import java.util.Map.Entry; // 导入Map.Entry接口，用于遍历键值对
import org.apache.commons.dbcp2.BasicDataSource; // 导入Apache Commons DBCP2的基本数据源类，用于数据库连接池管理

public final class JdbcUtils { // JDBC工具类，提供数据源初始化和类型转换等静态工具方法，属于JDBC存储模块的基础设施层
  private JdbcUtils() {} // 私有构造函数，防止实例化，确保该类仅作为静态工具类使用

  public static BasicDataSource initDataSource(JdbcConfig config, RdbEngineStrategy rdbEngine) { // 初始化常规数据源，使用默认的事务配置，根据JDBC配置和数据库引擎策略创建连接池
    return initDataSource(config, rdbEngine, false); // 调用重载方法，传入false表示非事务性数据源
  }

  @VisibleForTesting // 标记为测试可见，允许单元测试调用此方法
  static BasicDataSource createDataSource() { // 创建BasicDataSource实例的工厂方法，用于测试时可以mock数据源创建过程
    return new BasicDataSource(); // 返回一个新的BasicDataSource实例
  }

  public static BasicDataSource initDataSource( // 初始化数据源的核心方法，支持事务性配置，根据JDBC配置、数据库引擎策略和事务标志创建连接池
      JdbcConfig config, RdbEngineStrategy rdbEngine, boolean transactional) { // 参数：JDBC配置对象、数据库引擎策略、是否启用事务
    BasicDataSource dataSource = createDataSource(); // 创建BasicDataSource实例

    /*
     * We need to set the driver class of an underlying database to the dataSource in order
     * to avoid the "No suitable driver" error in case when ServiceLoader in java.sql.DriverManager
     * doesn't work (e.g., when we dynamically load a driver class from a fatJar).
     */
    dataSource.setDriver(rdbEngine.getDriver()); // 设置数据库驱动类名，避免ServiceLoader机制失效时出现"No suitable driver"错误（如fatJar场景）

    dataSource.setUrl(config.getJdbcUrl()); // 设置JDBC连接URL，指定数据库连接地址
    config.getUsername().ifPresent(dataSource::setUsername); // 如果配置中存在用户名，则设置数据源的用户名
    config.getPassword().ifPresent(dataSource::setPassword); // 如果配置中存在密码，则设置数据源的密码

    if (transactional) { // 如果启用事务模式
      dataSource.setDefaultAutoCommit(false); // 禁用默认自动提交，确保事务由应用代码显式控制
      dataSource.setAutoCommitOnReturn(false); // 禁用连接归还时的自动提交，防止事务状态被意外重置
    }

    config
        .getIsolation() // 获取配置的事务隔离级别
        .ifPresent( // 如果配置了隔离级别
            isolation -> // 使用lambda表达式处理隔离级别
                dataSource.setDefaultTransactionIsolation(toJdbcTransactionIsolation(isolation))); // 将自定义隔离级别转换为JDBC标准隔离级别并设置到数据源

    dataSource.setDefaultReadOnly(false); // 设置默认只读模式为false，允许读写操作

    dataSource.setMinIdle(config.getConnectionPoolMinIdle()); // 设置连接池最小空闲连接数，保证最小连接池规模
    dataSource.setMaxIdle(config.getConnectionPoolMaxIdle()); // 设置连接池最大空闲连接数，控制空闲连接的上限
    dataSource.setMaxTotal(config.getConnectionPoolMaxTotal()); // 设置连接池最大总连接数，限制并发连接数量
    dataSource.setPoolPreparedStatements(config.isPreparedStatementsPoolEnabled()); // 启用或禁用预编译语句池，提高SQL执行性能
    dataSource.setMaxOpenPreparedStatements(config.getPreparedStatementsPoolMaxOpen()); // 设置预编译语句池的最大打开数量，防止内存溢出
    for (Entry<String, String> entry : rdbEngine.getConnectionProperties(config).entrySet()) { // 遍历数据库引擎特定的连接属性配置
      dataSource.addConnectionProperty(entry.getKey(), entry.getValue()); // 将每个连接属性添加到数据源，用于数据库特定的配置调优
    }

    return dataSource; // 返回配置完成的数据源对象
  }

  public static BasicDataSource initDataSourceForTableMetadata( // 初始化用于表元数据访问的数据源，使用独立的连接池配置，避免元数据查询影响主业务连接池
      JdbcConfig config, RdbEngineStrategy rdbEngine) { // 参数：JDBC配置对象、数据库引擎策略
    BasicDataSource dataSource = createDataSource(); // 创建BasicDataSource实例

    /*
     * We need to set the driver class of an underlying database to the dataSource in order
     * to avoid the "No suitable driver" error when ServiceLoader in java.sql.DriverManager doesn't
     * work (e.g., when we dynamically load a driver class from a fatJar).
     */
    dataSource.setDriver(rdbEngine.getDriver()); // 设置数据库驱动类名，避免ServiceLoader机制失效时出现"No suitable driver"错误（如fatJar场景）

    dataSource.setUrl(config.getJdbcUrl()); // 设置JDBC连接URL，指定数据库连接地址
    config.getUsername().ifPresent(dataSource::setUsername); // 如果配置中存在用户名，则设置数据源的用户名
    config.getPassword().ifPresent(dataSource::setPassword); // 如果配置中存在密码，则设置数据源的密码

    config
        .getIsolation() // 获取配置的事务隔离级别
        .ifPresent( // 如果配置了隔离级别
            isolation -> // 使用lambda表达式处理隔离级别
                dataSource.setDefaultTransactionIsolation(toJdbcTransactionIsolation(isolation))); // 将自定义隔离级别转换为JDBC标准隔离级别并设置到数据源

    dataSource.setDefaultReadOnly(false); // 设置默认只读模式为false，允许读写操作

    dataSource.setMinIdle(config.getTableMetadataConnectionPoolMinIdle()); // 设置表元数据连接池的最小空闲连接数，使用独立的配置
    dataSource.setMaxIdle(config.getTableMetadataConnectionPoolMaxIdle()); // 设置表元数据连接池的最大空闲连接数，使用独立的配置
    dataSource.setMaxTotal(config.getTableMetadataConnectionPoolMaxTotal()); // 设置表元数据连接池的最大总连接数，使用独立的配置
    for (Entry<String, String> entry : rdbEngine.getConnectionProperties(config).entrySet()) { // 遍历数据库引擎特定的连接属性配置
      dataSource.addConnectionProperty(entry.getKey(), entry.getValue()); // 将每个连接属性添加到数据源，用于数据库特定的配置调优
    }

    return dataSource; // 返回配置完成的表元数据数据源对象
  }

  public static BasicDataSource initDataSourceForAdmin( // 初始化用于管理操作的数据源，使用独立的连接池配置，避免管理操作影响主业务连接池
      JdbcConfig config, RdbEngineStrategy rdbEngine) { // 参数：JDBC配置对象、数据库引擎策略
    BasicDataSource dataSource = createDataSource(); // 创建BasicDataSource实例

    /*
     * We need to set the driver class of an underlying database to the dataSource in order
     * to avoid the "No suitable driver" error when ServiceLoader in java.sql.DriverManager doesn't
     * work (e.g., when we dynamically load a driver class from a fatJar).
     */
    dataSource.setDriver(rdbEngine.getDriver()); // 设置数据库驱动类名，避免ServiceLoader机制失效时出现"No suitable driver"错误（如fatJar场景）

    dataSource.setUrl(config.getJdbcUrl()); // 设置JDBC连接URL，指定数据库连接地址
    config.getUsername().ifPresent(dataSource::setUsername); // 如果配置中存在用户名，则设置数据源的用户名
    config.getPassword().ifPresent(dataSource::setPassword); // 如果配置中存在密码，则设置数据源的密码

    config
        .getIsolation() // 获取配置的事务隔离级别
        .ifPresent( // 如果配置了隔离级别
            isolation -> // 使用lambda表达式处理隔离级别
                dataSource.setDefaultTransactionIsolation(toJdbcTransactionIsolation(isolation))); // 将自定义隔离级别转换为JDBC标准隔离级别并设置到数据源

    dataSource.setDefaultReadOnly(false); // 设置默认只读模式为false，允许读写操作

    dataSource.setMinIdle(config.getAdminConnectionPoolMinIdle()); // 设置管理操作连接池的最小空闲连接数，使用独立的配置
    dataSource.setMaxIdle(config.getAdminConnectionPoolMaxIdle()); // 设置管理操作连接池的最大空闲连接数，使用独立的配置
    dataSource.setMaxTotal(config.getAdminConnectionPoolMaxTotal()); // 设置管理操作连接池的最大总连接数，使用独立的配置
    for (Entry<String, String> entry : rdbEngine.getConnectionProperties(config).entrySet()) { // 遍历数据库引擎特定的连接属性配置
      dataSource.addConnectionProperty(entry.getKey(), entry.getValue()); // 将每个连接属性添加到数据源，用于数据库特定的配置调优
    }
    return dataSource; // 返回配置完成的管理操作数据源对象
  }

  private static int toJdbcTransactionIsolation(Isolation isolation) { // 将自定义隔离级别枚举转换为JDBC标准事务隔离级别常量
    switch (isolation) { // 根据隔离级别枚举值进行匹配
      case READ_UNCOMMITTED: // 如果是读未提交隔离级别
        return Connection.TRANSACTION_READ_UNCOMMITTED; // 返回JDBC的读未提交常量
      case READ_COMMITTED: // 如果是读已提交隔离级别
        return Connection.TRANSACTION_READ_COMMITTED; // 返回JDBC的读已提交常量
      case REPEATABLE_READ: // 如果是可重复读隔离级别
        return Connection.TRANSACTION_REPEATABLE_READ; // 返回JDBC的可重复读常量
      case SERIALIZABLE: // 如果是串行化隔离级别
        return Connection.TRANSACTION_SERIALIZABLE; // 返回JDBC的串行化常量
      default: // 如果遇到未知的隔离级别
        throw new AssertionError(); // 抛出断言错误，表示不应该到达此分支
    }
  }

  /**
   * Get {@code JDBCType} of the specified {@code sqlType}.
   *
   * @param sqlType a type defined in {@code java.sql.Types}
   * @return a JDBCType
   */
  public static JDBCType getJdbcType(int sqlType) { // 根据SQL类型常量获取对应的JDBCType枚举，处理数据库特定的类型映射
    JDBCType type; // 声明JDBCType变量用于存储转换结果
    switch (sqlType) { // 根据SQL类型常量进行匹配
      case 100: // Oracle数据库的BINARY_FLOAT类型常量
        type = JDBCType.REAL; // 映射为JDBC的REAL类型
        break; // 跳出switch语句
      case 101: // Oracle数据库的BINARY_DOUBLE类型常量
        type = JDBCType.DOUBLE; // 映射为JDBC的DOUBLE类型
        break; // 跳出switch语句
      default: // 默认情况处理标准JDBC类型
        try { // 尝试直接转换
          type = JDBCType.valueOf(sqlType); // 使用valueOf方法将SQL类型常量转换为JDBCType枚举
        } catch (IllegalArgumentException e) { // 捕获类型转换异常
          type = JDBCType.OTHER; // 如果转换失败，使用OTHER类型作为兜底
        }
    }
    return type; // 返回转换后的JDBCType枚举
  }
}