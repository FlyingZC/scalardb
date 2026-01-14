package com.scalar.db.storage.jdbc;

import static com.scalar.db.storage.jdbc.JdbcAdmin.execute;

import com.google.common.annotations.VisibleForTesting;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

@SuppressFBWarnings("OBL_UNSATISFIED_OBLIGATION")
public class NamespaceMetadataService { // 负责管理JDBC存储中命名空间元数据的Service类，提供命名空间表的创建、查询、插入、删除等操作，用于在数据库中维护命名空间信息
  @VisibleForTesting public static final String TABLE_NAME = "namespaces"; // 命名空间表的表名常量，存储所有命名空间名称的表
  @VisibleForTesting static final String COL_NAMESPACE_NAME = "namespace_name"; // 命名空间表中存储命名空间名称的列名常量

  private final String metadataSchema; // 元数据所在的schema名称，用于标识命名空间表所在的数据库schema
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略接口，用于处理不同数据库方言的差异（如MySQL、PostgreSQL等的SQL语法差异）

  NamespaceMetadataService(String metadataSchema, RdbEngineStrategy rdbEngine) { // 构造函数，初始化命名空间元数据服务，接收元数据schema名称和数据库引擎策略
    this.metadataSchema = metadataSchema; // 将传入的元数据schema名称赋值给成员变量
    this.rdbEngine = rdbEngine; // 将传入的数据库引擎策略赋值给成员变量
  }

  void createNamespacesTableIfNotExists(Connection connection) throws SQLException { // 如果命名空间表不存在则创建该表，用于初始化元数据表结构
    if (internalTableExists(connection, metadataSchema, TABLE_NAME)) { // 检查在指定schema中命名空间表是否已存在
      return; // 如果表已存在则直接返回，无需创建
    }

    String createTableStatement = // 构建创建命名空间表的SQL语句，包含表名、列名和主键约束
        "CREATE TABLE " // SQL创建表语句的起始关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 拼接完整的表名（包含schema），使用数据库特定的引号包裹以处理关键字冲突
            + "(" // 开始定义表结构
            + enclose(COL_NAMESPACE_NAME) // 命名空间名称列，使用引号包裹
            + " " // 列名与类型之间的分隔符
            + getTextType(128, true) // 获取适合作为主键的文本类型（长度128），根据不同数据库引擎返回相应的数据类型
            + ", " // 列定义之间的分隔符
            + "PRIMARY KEY (" // 定义主键约束的起始
            + enclose(COL_NAMESPACE_NAME) // 指定命名空间名称列为主键
            + "))"; // 主键定义结束和表定义结束
    createTable(connection, createTableStatement, true); // 执行创建表操作，如果表已存在则忽略错误

    // Insert the system namespace to the namespaces table // 将系统命名空间插入到命名空间表中
    insertIntoNamespacesTable(connection, metadataSchema); // 调用方法将元数据schema名称作为系统命名空间插入表中
  }

  void deleteNamespacesTableIfEmpty(Connection connection) throws SQLException { // 如果命名空间表为空则删除该表，用于清理无用的元数据表
    if (isNamespacesTableEmpty(connection)) { // 检查命名空间表是否为空（只包含系统命名空间）
      deleteTable(connection, encloseFullTableName(metadataSchema, TABLE_NAME)); // 删除命名空间表
    }
  }

  private boolean isNamespacesTableEmpty(Connection connection) throws SQLException { // 判断命名空间表是否为空，即只包含系统命名空间这一个记录
    String selectAllTables = "SELECT * FROM " + encloseFullTableName(metadataSchema, TABLE_NAME); // 构建查询命名空间表中所有记录的SQL语句

    Set<String> namespaces = new HashSet<>(); // 创建集合用于存储查询到的命名空间名称
    try (Statement statement = connection.createStatement(); // 创建Statement对象用于执行SQL查询
        ResultSet results = statement.executeQuery(selectAllTables)) { // 执行查询并获取结果集
      int count = 0; // 计数器，用于限制查询的行数，避免查询大量数据
      while (results.next()) { // 遍历结果集中的每一行记录
        namespaces.add(results.getString(COL_NAMESPACE_NAME)); // 从结果集中获取命名空间名称并添加到集合中
        // Only need to fetch the first two rows // 只需要获取前两行记录即可判断表是否为空
        if (count++ == 2) { // 如果已经获取了两行记录
          break; // 跳出循环，无需继续查询
        }
      }
    }

    return namespaces.size() == 1 && namespaces.contains(metadataSchema); // 返回是否只有一个命名空间且该命名空间就是系统命名空间
  }

  void insertIntoNamespacesTable(Connection connection, String namespaceName) throws SQLException { // 向命名空间表中插入一个命名空间名称
    String insertStatement = // 构建插入语句，使用参数化查询防止SQL注入
        "INSERT INTO " + encloseFullTableName(metadataSchema, TABLE_NAME) + " VALUES (?)"; // 插入到命名空间表，使用占位符
    try (PreparedStatement preparedStatement = connection.prepareStatement(insertStatement)) { // 创建PreparedStatement对象
      preparedStatement.setString(1, namespaceName); // 设置第一个参数为命名空间名称
      preparedStatement.execute(); // 执行插入操作
    }
  }

  void upsertIntoNamespacesTable(Connection connection, String namespace) throws SQLException { // 插入或更新命名空间（如果已存在则忽略），用于幂等操作
    try {
      insertIntoNamespacesTable(connection, namespace); // 尝试插入命名空间
    } catch (SQLException e) { // 捕获SQL异常
      // ignore if the schema already exists // 如果schema已经存在则忽略该异常
      if (!rdbEngine.isDuplicateKeyError(e)) { // 检查异常是否为重复键错误
        throw e; // 如果不是重复键错误则重新抛出异常
      }
    }
  }

  void deleteFromNamespacesTable(Connection connection, String namespaceName) throws SQLException { // 从命名空间表中删除指定的命名空间
    String deleteStatement = // 构建删除语句，使用参数化查询
        "DELETE FROM " // 删除语句的起始关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 指定要删除的表名
            + " WHERE " // WHERE子句的开始
            + enclose(COL_NAMESPACE_NAME) // 指定条件列
            + " = ?"; // 使用占位符
    try (PreparedStatement preparedStatement = connection.prepareStatement(deleteStatement)) { // 创建PreparedStatement对象
      preparedStatement.setString(1, namespaceName); // 设置第一个参数为要删除的命名空间名称
      preparedStatement.execute(); // 执行删除操作
    }
  }

  boolean namespaceExists(Connection connection, String namespace) throws SQLException { // 检查指定的命名空间是否存在于命名空间表中
    String selectQuery = // 构建查询语句，检查命名空间是否存在
        "SELECT 1 FROM " // 查询常量1表示只关心是否存在
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 指定查询的表名
            + " WHERE " // WHERE子句的开始
            + enclose(COL_NAMESPACE_NAME) // 指定条件列
            + " = ?"; // 使用占位符
    try {
      try (PreparedStatement statement = connection.prepareStatement(selectQuery)) { // 创建PreparedStatement对象
        statement.setString(1, namespace); // 设置第一个参数为要查询的命名空间名称
        try (ResultSet resultSet = statement.executeQuery()) { // 执行查询并获取结果集
          return resultSet.next(); // 返回是否有结果（即命名空间是否存在）
        }
      }
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the namespaces table does not exist when executing the // 如果命名空间表不存在，执行查询时会抛出异常
      // select query
      if (rdbEngine.isUndefinedTableError(e)) { // 检查异常是否为表不存在错误
        return false; // 表不存在则返回false
      }
      throw e; // 如果不是表不存在错误则重新抛出异常
    }
  }

  Set<String> getNamespaceNames(Connection connection) throws SQLException { // 获取命名空间表中所有命名空间的名称集合
    try {
      String selectQuery = "SELECT * FROM " + encloseFullTableName(metadataSchema, TABLE_NAME); // 构建查询所有命名空间的SQL语句
      Set<String> namespaces = new HashSet<>(); // 创建集合用于存储命名空间名称
      try (PreparedStatement preparedStatement = connection.prepareStatement(selectQuery); // 创建PreparedStatement对象
          ResultSet resultSet = preparedStatement.executeQuery()) { // 执行查询并获取结果集
        while (resultSet.next()) { // 遍历结果集中的每一行记录
          namespaces.add(resultSet.getString(COL_NAMESPACE_NAME)); // 获取命名空间名称并添加到集合中
        }
        return namespaces; // 返回包含所有命名空间名称的集合
      }
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the namespace table does not exist when executing the select // 如果命名空间表不存在，执行查询时会抛出异常
      // query
      if (rdbEngine.isUndefinedTableError(e)) { // 检查异常是否为表不存在错误
        return Collections.emptySet(); // 表不存在则返回空集合
      }
      throw e; // 如果不是表不存在错误则重新抛出异常
    }
  }

  private String getTextType(int charLength, boolean isKey) { // 根据字符长度和是否为主键获取适合的文本数据类型
    return rdbEngine.getTextType(charLength, isKey); // 委托给数据库引擎策略获取特定数据库的文本类型（如VARCHAR、TEXT等）
  }

  private void createTable(Connection connection, String createTableStatement, boolean ifNotExists) // 执行创建表操作，可选择是否使用IF NOT EXISTS语法
      throws SQLException {
    String stmt = createTableStatement; // 保存原始的创建表语句
    if (ifNotExists) { // 如果需要使用IF NOT EXISTS语法
      stmt = rdbEngine.tryAddIfNotExistsToCreateTableSql(createTableStatement); // 尝试为SQL语句添加IF NOT EXISTS子句（处理不同数据库方言）
    }
    try {
      execute(connection, stmt); // 执行创建表的SQL语句
    } catch (SQLException e) { // 捕获SQL异常
      // Suppress the exception thrown when the table already exists // 抑制表已存在时抛出的异常
      if (!(ifNotExists && rdbEngine.isDuplicateTableError(e))) { // 如果使用了IF NOT EXISTS且异常是表已存在错误
        throw e; // 则忽略异常，否则重新抛出
      }
    }
  }

  private boolean internalTableExists(Connection connection, String namespace, String table) // 检查指定schema中的表是否存在
      throws SQLException {
    String fullTableName = encloseFullTableName(namespace, table); // 构建完整的表名（包含schema）
    String sql = rdbEngine.internalTableExistsCheckSql(fullTableName); // 根据数据库引擎策略生成检查表是否存在的SQL语句
    try {
      execute(connection, sql); // 执行检查SQL
      return true; // 执行成功则表存在
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the table does not exist when executing the select // 如果表不存在，执行查询时会抛出异常
      // query
      if (rdbEngine.isUndefinedTableError(e)) { // 检查异常是否为表不存在错误
        return false; // 表不存在则返回false
      }
      throw e; // 如果不是表不存在错误则重新抛出异常
    }
  }

  private void deleteTable(Connection connection, String fullTableName) throws SQLException { // 删除指定的表
    String dropTableStatement = "DROP TABLE " + fullTableName; // 构建删除表的SQL语句

    execute(connection, dropTableStatement); // 执行删除表操作
  }

  private String enclose(String name) { // 使用数据库特定的引号包裹标识符名称，处理关键字冲突
    return rdbEngine.enclose(name); // 委托给数据库引擎策略处理（如MySQL使用反引号，PostgreSQL使用双引号）
  }

  private String encloseFullTableName(String schema, String table) { // 构建完整的表名（包含schema）并使用引号包裹
    return rdbEngine.encloseFullTableName(schema, table); // 委托给数据库引擎策略处理，确保schema和表名都被正确包裹
  }
}
