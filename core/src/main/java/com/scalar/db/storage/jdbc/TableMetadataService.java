package com.scalar.db.storage.jdbc;

import static com.scalar.db.storage.jdbc.JdbcAdmin.execute;
import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.annotation.Nullable;

@SuppressFBWarnings({"OBL_UNSATISFIED_OBLIGATION", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"})
public class TableMetadataService { // 表元数据服务类，负责在JDBC存储中管理ScalarDB表的元数据信息，包括创建、查询、更新和删除表元数据
  @VisibleForTesting public static final String TABLE_NAME = "metadata"; // 元数据表的表名常量，用于存储所有表的元数据信息
  @VisibleForTesting public static final String COL_FULL_TABLE_NAME = "full_table_name"; // 元数据表中存储完整表名的列名常量，格式为namespace.table
  @VisibleForTesting static final String COL_COLUMN_NAME = "column_name"; // 元数据表中存储列名的列名常量
  @VisibleForTesting static final String COL_DATA_TYPE = "data_type"; // 元数据表中存储数据类型的列名常量
  @VisibleForTesting static final String COL_KEY_TYPE = "key_type"; // 元数据表中存储键类型的列名常量，区分分区键和聚簇键
  @VisibleForTesting static final String COL_CLUSTERING_ORDER = "clustering_order"; // 元数据表中存储聚簇键排序方向的列名常量
  @VisibleForTesting static final String COL_INDEXED = "indexed"; // 元数据表中存储是否为二级索引的列名常量
  @VisibleForTesting static final String COL_ORDINAL_POSITION = "ordinal_position"; // 元数据表中存储列序号的列名常量，用于保持列的顺序

  private final String metadataSchema; // 存储元数据表的schema名称，用于隔离不同环境的元数据
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略接口，用于适配不同数据库的SQL语法差异

  TableMetadataService(String metadataSchema, RdbEngineStrategy rdbEngine) { // 构造函数，初始化表元数据服务
    this.metadataSchema = metadataSchema; // 设置元数据schema名称
    this.rdbEngine = rdbEngine; // 设置数据库引擎策略
  }

  void addTableMetadata( // 添加表元数据到元数据表中，支持创建元数据表和覆盖已有元数据
      Connection connection, // 数据库连接对象
      String namespace, // 表所在的命名空间
      String table, // 表名
      TableMetadata metadata, // 表元数据对象，包含列定义、键定义等信息
      boolean createMetadataTable, // 是否在添加前创建元数据表
      boolean overwriteMetadata) // 是否覆盖已存在的元数据
      throws SQLException { // 抛出SQL异常
    if (createMetadataTable) { // 如果需要创建元数据表
      createTableMetadataTableIfNotExists(connection); // 创建元数据表（如果不存在）
    }
    if (overwriteMetadata) { // 如果需要覆盖已有元数据
      // Delete the metadata for the table before we add them // 在添加新元数据前删除该表的旧元数据
      execute(connection, getDeleteTableMetadataStatement(namespace, table)); // 执行删除语句
    }
    LinkedHashSet<String> orderedColumns = new LinkedHashSet<>(metadata.getPartitionKeyNames()); // 创建有序列集合，首先添加分区键（保持顺序）
    orderedColumns.addAll(metadata.getClusteringKeyNames()); // 添加聚簇键到有序集合
    orderedColumns.addAll(metadata.getColumnNames()); // 添加所有列名到有序集合
    int ordinalPosition = 1; // 初始化列序号为1
    for (String column : orderedColumns) { // 遍历所有有序列
      insertMetadataColumn(namespace, table, metadata, connection, ordinalPosition++, column); // 插入每一列的元数据，序号递增
    }
  }

  @VisibleForTesting
  void createTableMetadataTableIfNotExists(Connection connection) throws SQLException { // 创建元数据表（如果不存在），用于存储表的元数据信息
    String createTableStatement = // 构建创建表的SQL语句
        "CREATE TABLE " // CREATE TABLE关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 完整的元数据表名，包含schema和表名
            + "(" // 开始定义列
            + enclose(COL_FULL_TABLE_NAME) // 完整表名列名
            + " " // 空格分隔
            + getTextType(128, true) // 文本类型，长度128，作为主键
            + "," // 列分隔符
            + enclose(COL_COLUMN_NAME) // 列名列名
            + " " // 空格分隔
            + getTextType(128, true) // 文本类型，长度128，作为主键
            + "," // 列分隔符
            + enclose(COL_DATA_TYPE) // 数据类型列名
            + " " // 空格分隔
            + getTextType(20, false) // 文本类型，长度20
            + " NOT NULL," // 非空约束
            + enclose(COL_KEY_TYPE) // 键类型列名
            + " " // 空格分隔
            + getTextType(20, false) // 文本类型，长度20
            + "," // 列分隔符
            + enclose(COL_CLUSTERING_ORDER) // 聚簇顺序列名
            + " " // 空格分隔
            + getTextType(10, false) // 文本类型，长度10
            + "," // 列分隔符
            + enclose(COL_INDEXED) // 索引标志列名
            + " " // 空格分隔
            + getBooleanType() // 布尔类型
            + " NOT NULL," // 非空约束
            + enclose(COL_ORDINAL_POSITION) // 序号列名
            + " INTEGER NOT NULL," // 整数类型，非空，用于保持列顺序
            + "PRIMARY KEY (" // 定义主键
            + enclose(COL_FULL_TABLE_NAME) // 主键第一列：完整表名
            + ", " // 主键列分隔
            + enclose(COL_COLUMN_NAME) // 主键第二列：列名
            + "))"; // 结束主键定义和表定义

    createTable(connection, createTableStatement, true); // 执行创建表语句，使用IF NOT EXISTS选项
  }

  private void insertMetadataColumn( // 向元数据表插入单列的元数据信息
      String schema, // 表所在的schema/namespace
      String table, // 表名
      TableMetadata metadata, // 表元数据对象
      Connection connection, // 数据库连接对象
      int ordinalPosition, // 列的序号位置
      String column) // 列名
      throws SQLException { // 抛出SQL异常
    KeyType keyType = null; // 初始化键类型为null
    if (metadata.getPartitionKeyNames().contains(column)) { // 如果当前列是分区键
      keyType = KeyType.PARTITION; // 设置键类型为PARTITION
    }
    if (metadata.getClusteringKeyNames().contains(column)) { // 如果当前列是聚簇键
      keyType = KeyType.CLUSTERING; // 设置键类型为CLUSTERING
    }

    String insertStatement = // 构建插入语句
        getInsertStatement( // 调用方法生成插入SQL
            schema, // schema参数
            table, // 表名参数
            column, // 列名参数
            metadata.getColumnDataType(column), // 获取列的数据类型
            keyType, // 键类型（可能为null）
            metadata.getClusteringOrder(column), // 获取聚簇顺序（可能为null）
            metadata.getSecondaryIndexNames().contains(column), // 检查是否为二级索引
            ordinalPosition); // 列序号
    execute(connection, insertStatement); // 执行插入语句
  }

  private String getInsertStatement( // 生成插入元数据的SQL语句
      String schema, // 表所在的schema/namespace
      String table, // 表名
      String columnName, // 列名
      DataType dataType, // 数据类型
      @Nullable KeyType keyType, // 键类型（可为null）
      @Nullable Scan.Ordering.Order ckOrder, // 聚簇顺序（可为null）
      boolean indexed, // 是否为二级索引
      int ordinalPosition) { // 列序号

    return String.format( // 格式化SQL字符串
        "INSERT INTO %s VALUES ('%s','%s','%s',%s,%s,%s,%d)", // INSERT语句模板，插入7个值
        encloseFullTableName(metadataSchema, TABLE_NAME), // 元数据表名
        getFullTableName(schema, table), // 完整表名（namespace.table格式）
        columnName, // 列名
        dataType.toString(), // 数据类型字符串
        keyType != null ? "'" + keyType + "'" : "NULL", // 键类型，非null则加引号，否则为NULL
        ckOrder != null ? "'" + ckOrder + "'" : "NULL", // 聚簇顺序，非null则加引号，否则为NULL
        computeBooleanValue(indexed), // 布尔值转换为数据库特定格式
        ordinalPosition); // 列序号
  }

  void deleteTableMetadata( // 删除指定表的元数据
      Connection connection, // 数据库连接对象
      String namespace, // 表所在的命名空间
      String table, // 表名
      boolean deleteMetadataTableIfEmpty) // 如果元数据表为空是否删除元数据表本身
      throws SQLException { // 抛出SQL异常
    try { // 尝试执行删除操作
      execute(connection, getDeleteTableMetadataStatement(namespace, table)); // 执行删除语句
      if (deleteMetadataTableIfEmpty) { // 如果需要检查并删除空元数据表
        deleteMetadataTableIfEmpty(connection); // 检查并删除空元数据表
      }
    } catch (SQLException e) { // 捕获SQL异常
      if (e.getMessage().contains("Unknown table") || e.getMessage().contains("does not exist")) { // 如果错误信息表明表不存在
        return; // 直接返回，忽略该异常
      }
      throw e; // 重新抛出其他类型的异常
    }
  }

  private String getDeleteTableMetadataStatement(String schema, String table) { // 生成删除表元数据的SQL语句
    return "DELETE FROM " // DELETE FROM关键字
        + encloseFullTableName(metadataSchema, TABLE_NAME) // 元数据表名
        + " WHERE " // WHERE条件
        + enclose(COL_FULL_TABLE_NAME) // 完整表名列
        + " = '" // 等号和单引号开始
        + getFullTableName(schema, table) // 完整表名值
        + "'"; // 单引号结束
  }

  private void deleteMetadataTableIfEmpty(Connection connection) throws SQLException { // 如果元数据表为空则删除它
    if (isMetadataTableEmpty(connection)) { // 检查元数据表是否为空
      deleteTable(connection, encloseFullTableName(metadataSchema, TABLE_NAME)); // 删除元数据表
    }
  }

  private boolean isMetadataTableEmpty(Connection connection) throws SQLException { // 检查元数据表是否为空
    String selectAllTables = // 构建查询所有不同表名的SQL
        "SELECT DISTINCT " // SELECT DISTINCT关键字
            + enclose(COL_FULL_TABLE_NAME) // 完整表名列
            + " FROM " // FROM关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME); // 元数据表名
    try (Statement statement = connection.createStatement(); // 创建Statement对象
        ResultSet results = statement.executeQuery(selectAllTables)) { // 执行查询
      return !results.next(); // 如果没有结果则返回true（表为空）
    }
  }

  TableMetadata getTableMetadata(Connection connection, String namespace, String table) // 获取指定表的元数据
      throws SQLException { // 抛出SQL异常
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建TableMetadata构建器
    boolean tableExists = false; // 初始化表存在标志为false

    try (PreparedStatement preparedStatement = // 创建预编译语句
        connection.prepareStatement(getSelectColumnsStatement())) { // 获取查询列的SQL语句
      preparedStatement.setString(1, getFullTableName(namespace, table)); // 设置参数为完整表名

      try (ResultSet resultSet = preparedStatement.executeQuery()) { // 执行查询
        while (resultSet.next()) { // 遍历结果集
          tableExists = true; // 设置表存在标志为true

          String columnName = resultSet.getString(COL_COLUMN_NAME); // 获取列名
          DataType dataType = DataType.valueOf(resultSet.getString(COL_DATA_TYPE)); // 获取数据类型并转换为枚举
          builder.addColumn(columnName, dataType); // 向构建器添加列定义

          boolean indexed = resultSet.getBoolean(COL_INDEXED); // 获取是否为索引标志
          if (indexed) { // 如果是索引列
            builder.addSecondaryIndex(columnName); // 向构建器添加二级索引
          }

          String keyType = resultSet.getString(COL_KEY_TYPE); // 获取键类型
          if (keyType == null) { // 如果键类型为null（普通列）
            continue; // 跳过后续处理，继续下一列
          }

          switch (KeyType.valueOf(keyType)) { // 根据键类型进行分支处理
            case PARTITION: // 如果是分区键
              builder.addPartitionKey(columnName); // 向构建器添加分区键
              break; // 跳出switch
            case CLUSTERING: // 如果是聚簇键
              Scan.Ordering.Order clusteringOrder = // 获取聚簇顺序
                  Scan.Ordering.Order.valueOf(resultSet.getString(COL_CLUSTERING_ORDER)); // 转换为枚举类型
              builder.addClusteringKey(columnName, clusteringOrder); // 向构建器添加聚簇键及顺序
              break; // 跳出switch
            default: // 如果是未知的键类型
              throw new AssertionError("Invalid key type: " + keyType); // 抛出断言错误
          }
        }
      }
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the namespace table does not exist when executing the select
      // query // 如果元数据表不存在，执行查询时会抛出异常
      if (rdbEngine.isUndefinedTableError(e)) { // 检查是否为表不存在的错误
        return null; // 返回null表示表不存在
      }
      throw e; // 重新抛出其他类型的异常
    }

    if (!tableExists) { // 如果表不存在
      return null; // 返回null
    }

    return builder.build(); // 构建并返回TableMetadata对象
  }

  private String getSelectColumnsStatement() { // 生成查询表元数据的SQL语句
    return "SELECT " // SELECT关键字
        + enclose(COL_COLUMN_NAME) // 列名列
        + "," // 列分隔符
        + enclose(COL_DATA_TYPE) // 数据类型列
        + "," // 列分隔符
        + enclose(COL_KEY_TYPE) // 键类型列
        + "," // 列分隔符
        + enclose(COL_CLUSTERING_ORDER) // 聚簇顺序列
        + "," // 列分隔符
        + enclose(COL_INDEXED) // 索引标志列
        + " FROM " // FROM关键字
        + encloseFullTableName(metadataSchema, TABLE_NAME) // 元数据表名
        + " WHERE " // WHERE条件
        + enclose(COL_FULL_TABLE_NAME) // 完整表名列
        + "=? ORDER BY " // 参数占位符，按序号排序
        + enclose(COL_ORDINAL_POSITION) // 序号列
        + " ASC"; // 升序排序
  }

  void updateTableMetadata( // 更新表元数据中某列的索引状态
      Connection connection, // 数据库连接对象
      String schema, // 表所在的schema/namespace
      String table, // 表名
      String columnName, // 列名
      boolean indexed) // 是否为索引
      throws SQLException { // 抛出SQL异常
    String updateStatement = // 构建更新语句
        "UPDATE " // UPDATE关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 元数据表名
            + " SET " // SET关键字
            + enclose(COL_INDEXED) // 索引标志列
            + "=" // 等号
            + computeBooleanValue(indexed) // 布尔值转换为数据库格式
            + " WHERE " // WHERE条件
            + enclose(COL_FULL_TABLE_NAME) // 完整表名列
            + "='" // 等号和单引号开始
            + getFullTableName(schema, table) // 完整表名值
            + "' AND " // AND条件
            + enclose(COL_COLUMN_NAME) // 列名列
            + "='" // 等号和单引号开始
            + columnName // 列名值
            + "'"; // 单引号结束
    execute(connection, updateStatement); // 执行更新语句
  }

  Set<String> getNamespaceTableNames(Connection connection, String namespace) throws SQLException { // 获取指定命名空间下的所有表名
    String selectTablesOfNamespaceStatement = // 构建查询语句
        "SELECT DISTINCT " // SELECT DISTINCT关键字
            + enclose(COL_FULL_TABLE_NAME) // 完整表名列
            + " FROM " // FROM关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME) // 元数据表名
            + " WHERE " // WHERE条件
            + enclose(COL_FULL_TABLE_NAME) // 完整表名列
            + " LIKE ?"; // LIKE模式匹配
    try (PreparedStatement preparedStatement = // 创建预编译语句
        connection.prepareStatement(selectTablesOfNamespaceStatement)) { // 使用查询语句
      String prefix = namespace + "."; // 构建命名空间前缀（格式：namespace.）
      preparedStatement.setString(1, prefix + "%"); // 设置参数为前缀加通配符
      try (ResultSet results = preparedStatement.executeQuery()) { // 执行查询
        Set<String> tableNames = new HashSet<>(); // 创建表名集合
        while (results.next()) { // 遍历结果集
          String tableName = results.getString(COL_FULL_TABLE_NAME).substring(prefix.length()); // 提取表名（去掉前缀）
          tableNames.add(tableName); // 添加到集合
        }
        return tableNames; // 返回表名集合
      }
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the metadata table does not exist when executing the select
      // query // 如果元数据表不存在，执行查询时会抛出异常
      if (rdbEngine.isUndefinedTableError(e)) { // 检查是否为表不存在的错误
        return Collections.emptySet(); // 返回空集合
      }
      throw e; // 重新抛出其他类型的异常
    }
  }

  Set<String> getNamespaceNamesOfExistingTables(Connection connection) throws SQLException { // 获取所有存在表的命名空间名称
    if (!internalTableExists(connection, metadataSchema, TABLE_NAME)) { // 检查元数据表是否存在
      return Collections.emptySet(); // 如果不存在则返回空集合
    }

    String selectAllTableNames = // 构建查询所有表名的SQL
        "SELECT DISTINCT " // SELECT DISTINCT关键字
            + enclose(COL_FULL_TABLE_NAME) // 完整表名列
            + " FROM " // FROM关键字
            + encloseFullTableName(metadataSchema, TABLE_NAME); // 元数据表名
    try (Statement stmt = connection.createStatement(); // 创建Statement对象
        ResultSet rs = stmt.executeQuery(selectAllTableNames)) { // 执行查询
      Set<String> namespaceOfExistingTables = new HashSet<>(); // 创建命名空间集合
      while (rs.next()) { // 遍历结果集
        String fullTableName = rs.getString(COL_FULL_TABLE_NAME); // 获取完整表名
        String namespaceName = fullTableName.substring(0, fullTableName.indexOf('.')); // 提取命名空间名称（点号之前）
        namespaceOfExistingTables.add(namespaceName); // 添加到集合
      }
      return namespaceOfExistingTables; // 返回命名空间集合
    }
  }

  private String computeBooleanValue(boolean value) { // 将布尔值转换为数据库特定的布尔值表示
    return rdbEngine.computeBooleanValue(value); // 委托给数据库引擎策略处理
  }

  private String getBooleanType() { // 获取数据库特定的布尔类型
    return rdbEngine.getDataTypeForEngine(DataType.BOOLEAN); // 委托给数据库引擎策略处理
  }

  private String getTextType(int charLength, boolean isKey) { // 获取数据库特定的文本类型
    return rdbEngine.getTextType(charLength, isKey); // 委托给数据库引擎策略处理，根据长度和是否为键返回合适的类型
  }

  private void createTable(Connection connection, String createTableStatement, boolean ifNotExists) // 创建表
      throws SQLException { // 抛出SQL异常
    String stmt = createTableStatement; // 保存原始SQL语句
    if (ifNotExists) { // 如果需要IF NOT EXISTS选项
      stmt = rdbEngine.tryAddIfNotExistsToCreateTableSql(createTableStatement); // 尝试添加IF NOT EXISTS子句
    }
    try { // 尝试执行创建表语句
      execute(connection, stmt); // 执行SQL
    } catch (SQLException e) { // 捕获SQL异常
      // Suppress the exception thrown when the table already exists // 抑制表已存在时抛出的异常
      if (!(ifNotExists && rdbEngine.isDuplicateTableError(e))) { // 如果不是IF NOT EXISTS且表已存在的错误
        throw e; // 重新抛出异常
      }
    }
  }

  private boolean internalTableExists(Connection connection, String namespace, String table) // 检查内部表是否存在
      throws SQLException { // 抛出SQL异常
    String fullTableName = encloseFullTableName(namespace, table); // 获取完整的表名
    String sql = rdbEngine.internalTableExistsCheckSql(fullTableName); // 生成检查表存在的SQL
    try { // 尝试执行检查
      execute(connection, sql); // 执行SQL（如果表不存在会抛出异常）
      return true; // 如果没有异常则表存在
    } catch (SQLException e) { // 捕获SQL异常
      // An exception will be thrown if the table does not exist when executing the select
      // query // 如果表不存在，执行查询时会抛出异常
      if (rdbEngine.isUndefinedTableError(e)) { // 检查是否为表不存在的错误
        return false; // 返回false表示表不存在
      }
      throw e; // 重新抛出其他类型的异常
    }
  }

  private void deleteTable(Connection connection, String fullTableName) throws SQLException { // 删除表
    String dropTableStatement = "DROP TABLE " + fullTableName; // 构建DROP TABLE语句

    execute(connection, dropTableStatement); // 执行删除表语句
  }

  private String enclose(String name) { // 对标识符进行加引号处理，防止关键字冲突
    return rdbEngine.enclose(name); // 委托给数据库引擎策略处理
  }

  private String encloseFullTableName(String schema, String table) { // 对完整表名进行加引号处理
    return rdbEngine.encloseFullTableName(schema, table); // 委托给数据库引擎策略处理
  }
}
