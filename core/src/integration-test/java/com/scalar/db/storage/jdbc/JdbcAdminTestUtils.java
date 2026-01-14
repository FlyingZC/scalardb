package com.scalar.db.storage.jdbc;

import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.AdminTestUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import org.apache.commons.dbcp2.BasicDataSource;

public class JdbcAdminTestUtils extends AdminTestUtils { // JDBC管理测试工具类，继承自AdminTestUtils，提供JDBC数据库管理操作的测试工具方法，用于集成测试中管理元数据表、命名空间等

  private final String metadataSchema; // 元数据存储的schema名称，用于存储ScalarDB的表元数据和命名空间信息
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，封装了不同数据库（MySQL、PostgreSQL、Oracle等）的特定SQL语法和行为差异
  private final BasicDataSource dataSource; // Apache Commons DBCP2数据源，用于获取数据库连接池中的连接对象，支持高效的连接复用和管理

  public JdbcAdminTestUtils(Properties properties) { // 构造函数，初始化JDBC管理测试工具，接收配置属性对象
    super(properties); // 调用父类AdminTestUtils的构造函数，传递配置属性
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 根据配置属性创建JdbcConfig对象，解析JDBC相关配置
    metadataSchema = config.getMetadataSchema(); // 从配置中获取元数据schema名称
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建对应数据库引擎的策略对象，用于处理不同数据库的SQL语法差异
    dataSource = JdbcUtils.initDataSourceForAdmin(config, rdbEngine); // 初始化管理操作专用的数据源，配置连接池参数
  }

  @Override
  public void dropNamespacesTable() throws Exception { // 删除命名空间元数据表，用于测试清理操作
    execute( // 执行SQL语句
        "DROP TABLE " // 删除表的SQL语句前缀
            + rdbEngine.encloseFullTableName(metadataSchema, NamespaceMetadataService.TABLE_NAME)); // 使用数据库引擎策略构建完整的表名，处理不同数据库的标识符引用规则
  }

  @Override
  public void dropMetadataTable() throws Exception { // 删除表元数据表，用于测试清理操作
    dropTable(metadataSchema, TableMetadataService.TABLE_NAME); // 调用dropTable方法删除指定schema下的表元数据表
  }

  @Override
  public void truncateNamespacesTable() throws Exception { // 清空命名空间元数据表中的所有数据，保留表结构
    String truncateTableStatement = // 声明清空表的SQL语句变量
        rdbEngine.truncateTableSql(metadataSchema, NamespaceMetadataService.TABLE_NAME); // 使用数据库引擎策略生成清空表的SQL语句，处理不同数据库的TRUNCATE语法差异
    execute(truncateTableStatement); // 执行清空表操作
  }

  @Override
  public void truncateMetadataTable() throws Exception { // 清空表元数据表中的所有数据，保留表结构
    String truncateTableStatement = // 声明清空表的SQL语句变量
        rdbEngine.truncateTableSql(metadataSchema, TableMetadataService.TABLE_NAME); // 使用数据库引擎策略生成清空表的SQL语句
    execute(truncateTableStatement); // 执行清空表操作
  }

  @Override
  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE") // 抑制FindBugs警告，允许执行非静态SQL字符串，用于测试场景
  public void corruptMetadata(String namespace, String table) throws Exception { // 故意损坏指定表的元数据，用于测试元数据损坏场景下的恢复机制
    String insertCorruptedMetadataStatement = // 声明插入损坏元数据的SQL语句变量
        "INSERT INTO " // 插入数据的SQL语句前缀
            + rdbEngine.encloseFullTableName(metadataSchema, TableMetadataService.TABLE_NAME) // 构建完整的表元数据表名
            + " VALUES ('" // 插入值的开始部分
            + getFullTableName(namespace, table) // 获取完整的表名（namespace.table格式）
            + "','corrupted','corrupted','corrupted','corrupted','0','0')"; // 插入损坏的元数据值，所有字段都设置为'corrupted'或'0'
    execute(insertCorruptedMetadataStatement); // 执行插入损坏元数据的操作
  }

  @Override
  public void deleteMetadata(String namespace, String table) throws Exception { // 删除指定表的元数据记录，用于测试元数据删除操作
    String deleteMetadataStatement = // 声明删除元数据的SQL语句变量
        "DELETE FROM " // 删除数据的SQL语句前缀
            + rdbEngine.encloseFullTableName(metadataSchema, TableMetadataService.TABLE_NAME) // 构建完整的表元数据表名
            + " WHERE " // WHERE子句开始
            + rdbEngine.enclose(TableMetadataService.COL_FULL_TABLE_NAME) // 使用数据库引擎策略处理列名引用
            + " = ?"; // 使用参数化查询，防止SQL注入
    try (Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接，使用try-with-resources自动关闭连接
        PreparedStatement preparedStatement = // 创建预处理语句对象
            connection.prepareStatement(deleteMetadataStatement)) { // 准备删除元数据的SQL语句
      preparedStatement.setString(1, getFullTableName(namespace, table)); // 设置第一个参数的值为完整表名
      preparedStatement.executeUpdate(); // 执行更新操作，删除匹配的元数据记录
    }
  }

  private void execute(String sql) throws SQLException { // 执行SQL语句的私有方法，用于执行DDL或DML操作
    try (Connection connection = dataSource.getConnection()) { // 从数据源获取数据库连接，使用try-with-resources自动关闭连接
      JdbcAdmin.execute(connection, sql); // 调用JdbcAdmin工具类的静态方法执行SQL语句
    }
  }

  @Override
  public boolean tableExists(String namespace, String table) throws Exception { // 检查指定表是否存在，返回布尔值表示表是否存在
    String fullTableName = rdbEngine.encloseFullTableName(namespace, table); // 使用数据库引擎策略构建完整的表名，处理标识符引用
    String sql = rdbEngine.internalTableExistsCheckSql(fullTableName); // 使用数据库引擎策略生成检查表是否存在的SQL语句
    try (Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接
        Statement statement = connection.createStatement()) { // 创建语句对象
      statement.execute(sql); // 执行检查表存在的SQL语句
      return true; // 执行成功则表存在，返回true
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the table does not exist when executing the select
      // query // 如果表不存在，执行查询时会抛出异常
      if (rdbEngine.isUndefinedTableError(e)) { // 检查异常是否为表不存在的错误
        return false; // 是表不存在的错误，返回false
      }
      throw new Exception( // 抛出异常，检查表操作失败
          String.format( // 格式化错误消息
              "Checking if the %s table exists failed", getFullTableName(namespace, table)), // 错误消息包含表名
          e); // 包含原始异常
    }
  }

  @Override
  public void dropTable(String namespace, String table) throws Exception { // 删除指定表，用于测试清理操作
    String dropTableStatement = "DROP TABLE " + rdbEngine.encloseFullTableName(namespace, table); // 构建删除表的SQL语句
    execute(dropTableStatement); // 执行删除表操作
  }

  @Override
  public void dropNamespace(String namespace) throws SQLException { // 删除命名空间，用于测试清理操作
    execute(rdbEngine.dropNamespaceSql(namespace)); // 使用数据库引擎策略生成删除命名空间的SQL语句并执行
  }

  @Override
  public boolean namespaceExists(String namespace) throws SQLException { // 检查命名空间是否存在，返回布尔值
    String sql; // 声明SQL语句变量
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 检查是否为MySQL数据库
      sql = "SELECT 1 FROM information_schema.schemata WHERE schema_name = ?"; // MySQL查询schema是否存在的SQL语句
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 检查是否为Oracle数据库
      sql = "SELECT 1 FROM all_users WHERE username = ?"; // Oracle查询用户是否存在的SQL语句
    } else if (JdbcTestUtils.isPostgresql(rdbEngine)) { // 检查是否为PostgreSQL数据库
      sql = "SELECT 1 FROM pg_namespace WHERE nspname = ?"; // PostgreSQL查询命名空间是否存在的SQL语句
    } else if (JdbcTestUtils.isSqlite(rdbEngine)) { // 检查是否为SQLite数据库
      // SQLite has no concept of namespace // SQLite没有命名空间的概念
      return true; // SQLite总是返回true，因为不需要命名空间
    } else if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 检查是否为SQL Server数据库
      sql = "SELECT 1 FROM sys.schemas WHERE name = ?"; // SQL Server查询schema是否存在的SQL语句
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 检查是否为DB2数据库
      sql = "SELECT 1 FROM syscat.schemata WHERE schemaname = ?"; // DB2查询schema是否存在的SQL语句
    } else { // 不支持的数据库类型
      throw new AssertionError("Unsupported engine : " + rdbEngine.getClass().getSimpleName()); // 抛出断言错误，提示不支持的数据库引擎
    }

    try (Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接
        PreparedStatement preparedStatement = connection.prepareStatement(sql)) { // 创建预处理语句对象
      preparedStatement.setString(1, namespace); // 设置第一个参数的值为命名空间名称
      ResultSet resultSet = preparedStatement.executeQuery(); // 执行查询，获取结果集

      return resultSet.next(); // 返回结果集中是否有下一行，即命名空间是否存在
    }
  }

  @Override
  public void close() throws SQLException { // 关闭数据源，释放数据库连接池资源
    dataSource.close(); // 调用数据源的close方法，关闭所有连接并释放资源
  }
}
