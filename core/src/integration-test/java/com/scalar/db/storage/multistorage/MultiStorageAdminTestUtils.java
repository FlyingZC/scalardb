package com.scalar.db.storage.multistorage; // 多存储管理测试工具类的包声明，用于管理Cassandra和JDBC两种存储的测试环境

import static com.datastax.driver.core.Metadata.quoteIfNecessary; // 导入Cassandra元数据工具方法，用于必要时给标识符添加引号
import static com.scalar.db.util.ScalarDbUtils.getFullTableName; // 导入ScalarDB工具方法，用于获取完整的表名（namespace.table格式）

import com.datastax.driver.core.querybuilder.QueryBuilder; // 导入Cassandra查询构建器，用于构建CQL查询语句
import com.datastax.driver.core.schemabuilder.SchemaBuilder; // 导入Cassandra模式构建器，用于构建DDL语句（如DROP TABLE、DROP KEYSPACE）
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于封装数据库连接配置信息
import com.scalar.db.storage.cassandra.CassandraAdmin; // 导入Cassandra管理类，提供Cassandra特定的管理功能
import com.scalar.db.storage.cassandra.CassandraConfig; // 导入Cassandra配置类，用于封装Cassandra特定的配置信息
import com.scalar.db.storage.cassandra.ClusterManager; // 导入Cassandra集群管理器，用于管理Cassandra集群连接
import com.scalar.db.storage.jdbc.JdbcConfig; // 导入JDBC配置类，用于封装JDBC特定的配置信息
import com.scalar.db.storage.jdbc.JdbcTestUtils; // 导入JDBC测试工具类，提供JDBC相关的测试辅助方法
import com.scalar.db.storage.jdbc.JdbcUtils; // 导入JDBC工具类，提供JDBC连接池初始化等通用方法
import com.scalar.db.storage.jdbc.NamespaceMetadataService; // 导入命名空间元数据服务类，用于管理JDBC存储中的命名空间元数据表
import com.scalar.db.storage.jdbc.RdbEngineFactory; // 导入关系型数据库引擎工厂，用于创建特定数据库引擎的策略对象
import com.scalar.db.storage.jdbc.RdbEngineStrategy; // 导入关系型数据库引擎策略接口，定义不同数据库的SQL方言和特性
import com.scalar.db.storage.jdbc.TableMetadataService; // 导入表元数据服务类，用于管理JDBC存储中的表元数据表
import com.scalar.db.util.AdminTestUtils; // 导入管理测试工具基类，提供通用的管理测试功能
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制特定的静态分析警告
import java.sql.Connection; // 导入JDBC连接接口，用于建立与数据库的连接
import java.sql.PreparedStatement; // 导入预编译语句接口，用于执行带参数的SQL语句
import java.sql.ResultSet; // 导入结果集接口，用于表示SQL查询的结果
import java.sql.SQLException; // 导入SQL异常类，用于处理数据库操作中的错误
import java.sql.Statement; // 导入语句接口，用于执行静态SQL语句
import java.util.Properties; // 导入Properties类，用于存储键值对形式的配置信息
import org.apache.commons.dbcp2.BasicDataSource; // 导入Apache Commons DBCP2数据源实现，提供数据库连接池功能

public class MultiStorageAdminTestUtils extends AdminTestUtils { // 多存储管理测试工具类，继承自AdminTestUtils，用于在集成测试中同时管理Cassandra和JDBC两种存储的元数据操作
  // for Cassandra // Cassandra存储相关的成员变量
  private final ClusterManager clusterManager; // Cassandra集群管理器，用于管理Cassandra集群的连接和会话
  private final String cassandraMetadataNamespace; // Cassandra元数据所在的命名空间（keyspace），用于存储协调器表等元数据
  // for JDBC // JDBC存储相关的成员变量
  private final String jdbcMetadataSchema; // JDBC元数据所在的模式（schema），用于存储命名空间和表的元数据
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于适配不同数据库（MySQL、PostgreSQL、Oracle等）的SQL方言
  private final BasicDataSource dataSource; // Apache Commons DBCP2数据源，提供数据库连接池功能

  public MultiStorageAdminTestUtils(Properties cassandraProperties, Properties jdbcProperties) { // 构造函数，接收Cassandra和JDBC的配置属性，初始化两种存储的管理工具
    // Cassandra has the coordinator tables // Cassandra存储包含协调器表，因此使用Cassandra配置初始化父类
    super(cassandraProperties); // 调用父类构造函数，使用Cassandra配置初始化基础测试工具
    CassandraConfig cassandraConfig = new CassandraConfig(new DatabaseConfig(cassandraProperties)); // 创建Cassandra配置对象，封装Cassandra特定的配置信息
    clusterManager = new ClusterManager(new DatabaseConfig(cassandraProperties)); // 创建Cassandra集群管理器，用于管理Cassandra连接
    cassandraMetadataNamespace = cassandraConfig.getMetadataKeyspace(); // 获取Cassandra元数据所在的命名空间名称

    // for JDBC // 初始化JDBC存储相关的配置和工具
    JdbcConfig jdbcConfig = new JdbcConfig(new DatabaseConfig(jdbcProperties)); // 创建JDBC配置对象，封装JDBC特定的配置信息
    jdbcMetadataSchema = jdbcConfig.getMetadataSchema(); // 获取JDBC元数据所在的模式名称
    rdbEngine = RdbEngineFactory.create(jdbcConfig); // 根据JDBC配置创建对应数据库引擎的策略对象
    dataSource = JdbcUtils.initDataSourceForAdmin(jdbcConfig, rdbEngine); // 初始化JDBC数据源，用于管理数据库连接池
  }

  @Override
  public void dropNamespacesTable() throws SQLException { // 删除命名空间元数据表，同时删除Cassandra和JDBC两种存储中的命名空间表
    // for Cassandra // 删除Cassandra中的命名空间表
    String dropTableQuery =
        SchemaBuilder.dropTable( // 使用SchemaBuilder构建DROP TABLE语句
                quoteIfNecessary(cassandraMetadataNamespace), // 对元数据命名空间添加引号（如果需要）
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 对命名空间表名添加引号（如果需要）
            .getQueryString(); // 获取构建好的CQL语句字符串
    clusterManager.getSession().execute(dropTableQuery); // 执行DROP TABLE语句删除Cassandra中的命名空间表

    // for JDBC // 删除JDBC中的命名空间表
    execute( // 调用execute方法执行SQL语句
        "DROP TABLE " // 构建DROP TABLE语句
            + rdbEngine.encloseFullTableName( // 使用数据库引擎策略封装完整的表名，处理不同数据库的引号规则
                jdbcMetadataSchema, NamespaceMetadataService.TABLE_NAME)); // 指定元数据模式和命名空间表名
  }

  @Override
  public void dropMetadataTable() throws SQLException { // 删除表元数据表，仅删除JDBC存储中的元数据表（Cassandra不使用此表）
    // Do nothing for Cassandra // Cassandra不使用独立的表元数据表，因此不执行任何操作

    // for JDBC // 删除JDBC中的表元数据表
    execute( // 调用execute方法执行SQL语句
        "DROP TABLE " // 构建DROP TABLE语句
            + rdbEngine.encloseFullTableName(jdbcMetadataSchema, TableMetadataService.TABLE_NAME)); // 使用数据库引擎策略封装完整的表名
  }

  @Override
  public void truncateNamespacesTable() throws SQLException { // 清空命名空间元数据表，同时清空Cassandra和JDBC两种存储中的命名空间表数据
    // for Cassandra // 清空Cassandra中的命名空间表
    String truncateTableQuery =
        QueryBuilder.truncate( // 使用QueryBuilder构建TRUNCATE语句
                quoteIfNecessary(cassandraMetadataNamespace), // 对元数据命名空间添加引号（如果需要）
                quoteIfNecessary(CassandraAdmin.NAMESPACES_TABLE)) // 对命名空间表名添加引号（如果需要）
            .getQueryString(); // 获取构建好的CQL语句字符串
    clusterManager.getSession().execute(truncateTableQuery); // 执行TRUNCATE语句清空Cassandra中的命名空间表

    // for JDBC // 清空JDBC中的命名空间表
    String truncateTableStatement =
        rdbEngine.truncateTableSql(jdbcMetadataSchema, NamespaceMetadataService.TABLE_NAME); // 使用数据库引擎策略构建TRUNCATE TABLE语句
    execute(truncateTableStatement); // 执行TRUNCATE语句清空JDBC中的命名空间表
  }

  @Override
  public void truncateMetadataTable() throws Exception { // 清空表元数据表，仅清空JDBC存储中的元数据表数据（Cassandra不使用此表）
    // Do nothing for Cassandra // Cassandra不使用独立的表元数据表，因此不执行任何操作

    // for JDBC // 清空JDBC中的表元数据表
    String truncateTableStatement =
        "TRUNCATE TABLE " // 构建TRUNCATE TABLE语句
            + rdbEngine.encloseFullTableName(jdbcMetadataSchema, TableMetadataService.TABLE_NAME); // 使用数据库引擎策略封装完整的表名
    execute(truncateTableStatement); // 执行TRUNCATE语句清空JDBC中的表元数据表
  }

  @Override
  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE") // 抑制FindBugs警告，允许使用非静态SQL字符串
  public void corruptMetadata(String namespace, String table) throws Exception { // 破坏指定表的元数据，用于测试元数据损坏场景，仅对JDBC存储生效
    // Do nothing for Cassandra // Cassandra不使用独立的表元数据表，因此不执行任何操作

    // for JDBC // 在JDBC中插入损坏的元数据
    String insertCorruptedMetadataStatement =
        "INSERT INTO " // 构建INSERT语句
            + rdbEngine.encloseFullTableName(jdbcMetadataSchema, TableMetadataService.TABLE_NAME) // 指定表元数据表
            + " VALUES ('" // 开始插入值
            + getFullTableName(namespace, table) // 插入完整的表名
            + "','corrupted','corrupted','corrupted','corrupted','0','0')"; // 插入损坏的元数据值，所有字段都设置为'corrupted'
    execute(insertCorruptedMetadataStatement); // 执行INSERT语句插入损坏的元数据
  }

  @Override
  public void deleteMetadata(String namespace, String table) throws Exception { // 删除指定表的元数据，用于测试元数据删除场景，仅对JDBC存储生效
    // Do nothing for Cassandra // Cassandra不使用独立的表元数据表，因此不执行任何操作

    // for JDBC // 在JDBC中删除表的元数据
    String deleteMetadataStatement =
        "DELETE FROM " // 构建DELETE语句
            + rdbEngine.encloseFullTableName(jdbcMetadataSchema, TableMetadataService.TABLE_NAME) // 指定表元数据表
            + " WHERE " // 添加WHERE条件
            + rdbEngine.enclose(TableMetadataService.COL_FULL_TABLE_NAME) // 封装完整表名列名
            + " = ?"; // 使用参数占位符
    try (Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接
        PreparedStatement preparedStatement =
            connection.prepareStatement(deleteMetadataStatement)) { // 创建预编译语句对象
      preparedStatement.setString(1, getFullTableName(namespace, table)); // 设置第一个参数为完整的表名
      preparedStatement.executeUpdate(); // 执行DELETE语句删除元数据
    }
  }

  @Override
  public void dropNamespace(String namespace) throws SQLException { // 删除指定的命名空间，根据命名空间实际存在的存储类型执行相应的删除操作
    boolean existsOnCassandra = namespaceExistsOnCassandra(namespace); // 检查命名空间是否存在于Cassandra
    boolean existsOnJdbc = namespaceExistsOnJdbc(namespace); // 检查命名空间是否存在于JDBC

    if (existsOnCassandra && existsOnJdbc) { // 如果命名空间同时存在于两种存储
      throw new IllegalStateException( // 抛出非法状态异常
          "The " + namespace + " namespace should not exist on both storages"); // 命名空间不应同时存在于两种存储
    } else if (!(existsOnCassandra || existsOnJdbc)) { // 如果命名空间在两种存储中都不存在
      throw new IllegalStateException( // 抛出非法状态异常
          "The " + namespace + " namespace does not exist on both storages"); // 命名空间在两种存储中都不存在
    }
    if (existsOnCassandra) { // 如果命名空间存在于Cassandra
      String dropKeyspaceQuery =
          SchemaBuilder.dropKeyspace(quoteIfNecessary(namespace)).getQueryString(); // 构建DROP KEYSPACE语句
      clusterManager.getSession().execute(dropKeyspaceQuery); // 执行DROP KEYSPACE语句删除Cassandra命名空间
    } else { // 如果命名空间存在于JDBC
      execute(rdbEngine.dropNamespaceSql(namespace)); // 执行数据库引擎策略生成的DROP SCHEMA/namespace语句
    }
  }

  @Override
  public boolean namespaceExists(String namespace) throws SQLException { // 检查指定的命名空间是否存在，返回true如果命名空间存在于Cassandra或JDBC中的任意一种存储
    boolean existsOnCassandra = namespaceExistsOnCassandra(namespace); // 检查命名空间是否存在于Cassandra
    boolean existsOnJdbc = namespaceExistsOnJdbc(namespace); // 检查命名空间是否存在于JDBC

    if (existsOnCassandra && existsOnJdbc) { // 如果命名空间同时存在于两种存储
      throw new IllegalStateException( // 抛出非法状态异常
          "The " + namespace + " namespace should not exist on both storages"); // 命名空间不应同时存在于两种存储
    }
    return existsOnCassandra || existsOnJdbc; // 返回命名空间是否存在于任意一种存储
  }

  private boolean namespaceExistsOnCassandra(String namespace) { // 检查命名空间是否存在于Cassandra
    return clusterManager.getSession().getCluster().getMetadata().getKeyspace(namespace) != null; // 通过Cassandra集群元数据获取keyspace，返回true如果存在
  }

  private boolean namespaceExistsOnJdbc(String namespace) throws SQLException { // 检查命名空间是否存在于JDBC
    String sql; // 用于存储查询SQL语句的变量
    // RdbEngine classes are not publicly exposed, so we test the type using hard coded class name // RdbEngine类不是公开的，因此使用硬编码的类名来测试类型
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 如果是MySQL数据库
      sql = "SELECT 1 FROM information_schema.schemata WHERE schema_name = ?"; // 使用MySQL系统表查询schema是否存在
    } else if (JdbcTestUtils.isPostgresql(rdbEngine)) { // 如果是PostgreSQL数据库
      sql = "SELECT 1 FROM pg_namespace WHERE nspname = ?"; // 使用PostgreSQL系统表查询namespace是否存在
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果是Oracle数据库
      sql = "SELECT 1 FROM all_users WHERE username = ?"; // 使用Oracle系统表查询用户是否存在
    } else if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 如果是SQL Server数据库
      sql = "SELECT 1 FROM sys.schemas WHERE name = ?"; // 使用SQL Server系统表查询schema是否存在
    } else if (JdbcTestUtils.isSqlite(rdbEngine)) { // 如果是SQLite数据库
      // SQLite has no concept of namespace // SQLite没有命名空间的概念
      return true; // 直接返回true，因为SQLite总是可以访问
    } else { // 其他不支持的数据库
      throw new AssertionError("Unsupported engine : " + rdbEngine.getClass().getSimpleName()); // 抛出断言错误
    }

    try (Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接
        PreparedStatement preparedStatement = connection.prepareStatement(sql)) { // 创建预编译语句对象
      preparedStatement.setString(1, namespace); // 设置第一个参数为命名空间名称
      ResultSet resultSet = preparedStatement.executeQuery(); // 执行查询获取结果集

      return resultSet.next(); // 返回true如果结果集有至少一行，表示命名空间存在
    }
  }

  private void execute(String sql) throws SQLException { // 执行SQL语句的私有辅助方法，用于执行不需要返回结果的SQL语句
    try (Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接
        Statement stmt = connection.createStatement()) { // 创建语句对象
      stmt.execute(sql); // 执行SQL语句
    }
  }

  @Override
  public boolean tableExists(String namespace, String table) throws Exception { // 检查指定的表是否存在，返回true如果表存在于Cassandra或JDBC中的任意一种存储
    boolean existsOnCassandra = tableExistsOnCassandra(namespace, table); // 检查表是否存在于Cassandra
    boolean existsOnJdbc = tableExistsOnJdbc(namespace, table); // 检查表是否存在于JDBC
    if (existsOnCassandra && existsOnJdbc) { // 如果表同时存在于两种存储
      throw new IllegalStateException( // 抛出非法状态异常
          String.format( // 格式化错误消息
              "The %s table should not exist on both storages", // 表不应同时存在于两种存储
              getFullTableName(namespace, table))); // 使用完整表名
    }
    return existsOnCassandra || existsOnJdbc; // 返回表是否存在于任意一种存储
  }

  private boolean tableExistsOnCassandra(String namespace, String table) { // 检查表是否存在于Cassandra
    return clusterManager.getMetadata(namespace, table) != null; // 通过集群管理器获取表元数据，返回true如果存在
  }

  private boolean tableExistsOnJdbc(String namespace, String table) throws Exception { // 检查表是否存在于JDBC
    String fullTableName = rdbEngine.encloseFullTableName(namespace, table); // 使用数据库引擎策略封装完整的表名
    String sql = rdbEngine.internalTableExistsCheckSql(fullTableName); // 使用数据库引擎策略生成检查表存在的SQL语句
    try (Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接
        Statement statement = connection.createStatement()) { // 创建语句对象
      statement.execute(sql); // 执行SQL语句
      return true; // 如果没有抛出异常，表示表存在
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the table does not exist when executing the select // query // 如果表不存在，执行select查询时会抛出异常
      if (rdbEngine.isUndefinedTableError(e)) { // 检查异常是否表示表不存在的错误
        return false; // 返回false表示表不存在
      }
      throw new Exception( // 抛出异常
          String.format( // 格式化错误消息
              "Checking if the %s table exists failed", getFullTableName(namespace, table)), // 检查表是否存在失败
          e); // 包含原始异常
    }
  }

  @Override
  public void dropTable(String namespace, String table) throws Exception { // 删除指定的表，根据表实际存在的存储类型执行相应的删除操作
    boolean existsOnCassandra = tableExistsOnCassandra(namespace, table); // 检查表是否存在于Cassandra
    boolean existsOnJdbc = tableExistsOnJdbc(namespace, table); // 检查表是否存在于JDBC

    if (existsOnCassandra && existsOnJdbc) { // 如果表同时存在于两种存储
      throw new IllegalStateException( // 抛出非法状态异常
          String.format( // 格式化错误消息
              "The %s table should not exist on both storages", // 表不应同时存在于两种存储
              getFullTableName(namespace, table))); // 使用完整表名
    } else if (!(existsOnCassandra || existsOnJdbc)) { // 如果表在两种存储中都不存在
      throw new IllegalStateException( // 抛出非法状态异常
          String.format( // 格式化错误消息
              "The %s table does not exist on both storages", getFullTableName(namespace, table))); // 表在两种存储中都不存在
    }

    if (existsOnCassandra) { // 如果表存在于Cassandra
      String dropTableQuery =
          SchemaBuilder.dropTable(quoteIfNecessary(namespace), quoteIfNecessary(table)) // 构建DROP TABLE语句
              .getQueryString(); // 获取构建好的CQL语句字符串
      clusterManager.getSession().execute(dropTableQuery); // 执行DROP TABLE语句删除Cassandra表
    } else { // 如果表存在于JDBC
      String dropTableStatement = "DROP TABLE " + rdbEngine.encloseFullTableName(namespace, table); // 构建DROP TABLE语句
      execute(dropTableStatement); // 执行DROP TABLE语句删除JDBC表
    }
  }

  @Override
  public void close() throws SQLException { // 关闭资源，释放Cassandra集群管理器和JDBC数据源
    clusterManager.close(); // 关闭Cassandra集群管理器，释放集群连接
    dataSource.close(); // 关闭JDBC数据源，释放连接池
  }
}
