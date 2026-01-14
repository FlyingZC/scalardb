package com.scalar.db.storage.jdbc;

import com.scalar.db.common.CoreError;
import java.sql.Connection;
import java.sql.SQLException;
import org.apache.commons.dbcp2.BasicDataSource;

/** Factory class of subclasses of {@link RdbEngineStrategy} */ // 工厂类，用于创建 RdbEngineStrategy 的子类实例，根据 JDBC URL 自动识别不同的关系型数据库引擎
public final class RdbEngineFactory { // 工厂类，负责根据配置创建对应的数据库引擎策略实例，是 JDBC 存储模块的核心组件
  private RdbEngineFactory() { // 私有构造函数，防止实例化，确保该类只能作为工具类使用
    throw new AssertionError(); // 抛出断言错误，防止通过反射等方式实例化该工具类
  }

  public static RdbEngineStrategy create(JdbcConfig config) { // 根据配置创建对应的数据库引擎策略实例，这是工厂的核心方法
    String jdbcUrl = config.getJdbcUrl(); // 从配置中获取 JDBC 连接 URL，用于识别数据库类型

    if (jdbcUrl.startsWith("jdbc:mysql:")) { // 判断是否为 MySQL 数据库连接
      return createMysqlOrTidbEngine(config); // 调用专门处理 MySQL 或 TiDB 的方法，因为两者使用相同的连接字符串
    } else if (jdbcUrl.startsWith("jdbc:postgresql:")) { // 判断是否为 PostgreSQL 数据库连接
      return new RdbEnginePostgresql(); // 创建 PostgreSQL 引擎实例
    } else if (jdbcUrl.startsWith("jdbc:oracle:")) { // 判断是否为 Oracle 数据库连接
      return new RdbEngineOracle(config); // 创建 Oracle 引擎实例，需要传入配置
    } else if (jdbcUrl.startsWith("jdbc:sqlserver:")) { // 判断是否为 SQL Server 数据库连接
      return new RdbEngineSqlServer(); // 创建 SQL Server 引擎实例
    } else if (jdbcUrl.startsWith("jdbc:sqlite:")) { // 判断是否为 SQLite 数据库连接
      return new RdbEngineSqlite(); // 创建 SQLite 引擎实例
    } else if (jdbcUrl.startsWith("jdbc:yugabytedb:")) { // 判断是否为 YugabyteDB 数据库连接
      return new RdbEngineYugabyte(); // 创建 YugabyteDB 引擎实例
    } else if (jdbcUrl.startsWith("jdbc:mariadb:")) { // 判断是否为 MariaDB 数据库连接
      return new RdbEngineMariaDB(); // 创建 MariaDB 引擎实例
    } else if (jdbcUrl.startsWith("jdbc:db2:")) { // 判断是否为 DB2 数据库连接
      return new RdbEngineDb2(config); // 创建 DB2 引擎实例，需要传入配置
    } else { // 如果都不匹配，说明是不支持的数据库类型
      throw new IllegalArgumentException( // 抛出非法参数异常，提示不支持的数据库类型
          CoreError.JDBC_RDB_ENGINE_NOT_SUPPORTED.buildMessage(jdbcUrl)); // 使用核心错误构建器生成错误消息
    }
  }

  /**
   * This creates a RdbEngine for MySQL or TiDB. Since TiDB uses the same connection string as
   * MySQL, we can't determine if the storage is TiDB or MySQL by parsing the connection string, so
   * we need to establish a connection and check the metadata to tell them apart.
   *
   * @param config the config
   * @return a {@link RdbEngineMysql} or {@link RdbEngineTidb}.
   */
  private static RdbEngineStrategy createMysqlOrTidbEngine(JdbcConfig config) { // 创建 MySQL 或 TiDB 引擎，需要通过连接元数据来区分两者
    RdbEngineMysql mysqlEngine = new RdbEngineMysql(config); // 先创建一个 MySQL 引擎实例
    try (BasicDataSource dataSource = JdbcUtils.initDataSourceForAdmin(config, mysqlEngine); // 使用 JdbcUtils 初始化数据源，用于管理数据库连接
        Connection connection = dataSource.getConnection()) { // 从数据源获取数据库连接
      String version = connection.getMetaData().getDatabaseProductVersion(); // 获取数据库产品版本信息
      if (version.contains("TiDB")) { // 检查版本字符串中是否包含 "TiDB" 标识
        return new RdbEngineTidb(config); // 如果是 TiDB，创建 TiDB 引擎实例
      } else { // 如果不是 TiDB
        return mysqlEngine; // 返回之前创建的 MySQL 引擎实例
      }
    } catch (SQLException e) { // 捕获 SQL 异常
      // We can't throw a checked exception here because it would break backward compatibility since
      // the calling method is executed in constructor of JdbcAdmin or JdbcService
      throw new RuntimeException( // 抛出运行时异常，避免破坏向后兼容性，因为调用方在构造函数中执行
          CoreError.JDBC_MYSQL_GETTING_CONNECTION_METADATA_FAILED.buildMessage(e.getMessage()), e); // 使用核心错误构建器生成错误消息，包含原始异常信息
    }
  }
}
