package com.scalar.db.storage.jdbc;

import com.scalar.db.api.LikeExpression;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.storage.jdbc.query.InsertOnConflictDoUpdateQuery;
import com.scalar.db.storage.jdbc.query.SelectQuery;
import com.scalar.db.storage.jdbc.query.SelectWithLimitQuery;
import com.scalar.db.storage.jdbc.query.UpsertQuery;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import javax.annotation.Nullable;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.JDBCType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A RdnEngineStrategy implementation for SQLite.
 *
 * <p>Namespace: Added to table prefix like `${namespace}${NAMESPACE_SEPARATOR}${tableName}`.
 *
 * <p>Error handling: SQLite has limited variety of error codes compared to other JDBC databases. We
 * need to heavily rely on error messages, which may be changed in SQLite implementation in the
 * future. Since <a
 * href="https://github.com/xerial/sqlite-jdbc#sqlite-jdbc-driver">xerial/sqlite-jdbc contains a
 * native SQLite library in JAR</a>, we should assure the real error messages in
 * RdbEngineStrategyTest.
 */
class RdbEngineSqlite extends AbstractRdbEngine { // SQLite数据库引擎实现类，继承自抽象关系数据库引擎基类，负责处理SQLite特定的SQL语法、错误码映射和数据类型转换
  private static final String NAMESPACE_SEPARATOR = "$"; // 命名空间分隔符，用于将命名空间名称作为表名前缀的一部分，格式为${namespace}${NAMESPACE_SEPARATOR}${tableName}
  private final RdbEngineTimeTypeSqlite timeTypeEngine; // SQLite特定的时间类型处理引擎，负责处理日期、时间、时间戳等时间相关类型的编码和解码

  public RdbEngineSqlite() { // 构造函数，初始化SQLite数据库引擎实例
    timeTypeEngine = new RdbEngineTimeTypeSqlite(); // 创建SQLite时间类型处理引擎实例，用于后续的时间类型转换操作
  }

  @Override
  public boolean isDuplicateTableError(SQLException e) { // 判断给定的SQL异常是否表示表已存在的错误
    // Error code: SQLITE_ERROR (1)
    // Message: SQL error or missing database (table XXX already exists)

    return e.getErrorCode() == 1 // 检查错误码是否为SQLITE_ERROR(1)
        && e.getMessage().contains("(table") // 检查错误消息中是否包含"(table"字符串
        && e.getMessage().endsWith("already exists)"); // 检查错误消息是否以"already exists)"结尾，综合判断是否为表已存在错误
  }

  @SuppressFBWarnings("BC_UNCONFIRMED_CAST")
  @Override
  public boolean isDuplicateKeyError(SQLException e) { // 判断给定的SQL异常是否表示主键或唯一键冲突的错误
    // Error code: SQLITE_CONSTRAINT_PRIMARYKEY (1555)

    // Error code: SQLITE_CONSTRAINT_UNIQUE (2067)

    return ((SQLiteException) e).getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_PRIMARYKEY // 检查是否为主键约束冲突错误
        || ((SQLiteException) e).getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE; // 或检查是否为唯一键约束冲突错误
  }

  @Override
  public boolean isUndefinedTableError(SQLException e) { // 判断给定的SQL异常是否表示表不存在的错误
    // Error code: SQLITE_ERROR (1)
    // Message: SQL error or missing database (no such table: XXX)

    // Error code: SQLITE_SCHEMA (17)
    // Message: The database schema changed (no such table: XXX)

    return (e.getErrorCode() == 1 || e.getErrorCode() == 17) // 检查错误码是否为SQLITE_ERROR(1)或SQLITE_SCHEMA(17)
        && e.getMessage().contains("no such table:"); // 检查错误消息中是否包含"no such table:"字符串
  }

  @Override
  public boolean isConflict(SQLException e) { // 判断给定的SQL异常是否表示数据库冲突或锁定错误
    // Error code: SQLITE_BUSY (5)
    // Message: The database file is locked (database is locked)

    // Error code: SQLITE_BUSY (6)
    // Message: A table in the database is locked (database table is locked)

    return e.getErrorCode() == 5 || e.getErrorCode() == 6; // 检查错误码是否为SQLITE_BUSY(5)或(6)，表示数据库或表被锁定
  }

  @Override
  public boolean isDuplicateIndexError(SQLException e) { // 判断给定的SQL异常是否表示索引已存在的错误
    // Since the "IF NOT EXISTS" syntax is used to create an index, we always return false
    return false; // 由于创建索引时使用了"IF NOT EXISTS"语法，不会抛出索引已存在错误，因此始终返回false
  }

  @Override
  public String getDataTypeForEngine(DataType scalarDbDataType) { // 将ScalarDB的数据类型转换为SQLite对应的SQL数据类型
    switch (scalarDbDataType) { // 根据ScalarDB数据类型进行匹配
      case BOOLEAN: // 布尔类型
        return "BOOLEAN"; // 返回SQLite的BOOLEAN类型
      case INT: // 整数类型
      case DATE: // 日期类型
        return "INT"; // 返回SQLite的INT类型
      case BIGINT: // 长整型
      case TIME: // 时间类型
      case TIMESTAMP: // 时间戳类型
      case TIMESTAMPTZ: // 带时区的时间戳类型
        return "BIGINT"; // 返回SQLite的BIGINT类型
      case FLOAT: // 浮点类型
        return "FLOAT"; // 返回SQLite的FLOAT类型
      case DOUBLE: // 双精度浮点类型
        return "DOUBLE"; // 返回SQLite的DOUBLE类型
      case TEXT: // 文本类型
        return "TEXT"; // 返回SQLite的TEXT类型
      case BLOB: // 二进制大对象类型
        return "BLOB"; // 返回SQLite的BLOB类型
      default: // 未知类型
        throw new AssertionError(); // 抛出断言错误，表示遇到了不支持的数据类型
    }
  }

  @Override
  @Nullable
  public String getDataTypeForKey(DataType dataType) { // 获取用于键列的数据类型，SQLite不需要特殊处理
    return null; // 返回null，表示SQLite不需要为键列使用特殊的数据类型
  }

  @Override
  public int getSqlTypes(DataType dataType) { // 将ScalarDB的数据类型转换为JDBC的Types常量
    switch (dataType) { // 根据ScalarDB数据类型进行匹配
      case BOOLEAN: // 布尔类型
        return Types.BOOLEAN; // 返回JDBC的BOOLEAN类型常量
      case INT: // 整数类型
      case DATE: // 日期类型
        return Types.INTEGER; // 返回JDBC的INTEGER类型常量
      case TIME: // 时间类型
      case TIMESTAMP: // 时间戳类型
      case TIMESTAMPTZ: // 带时区的时间戳类型
      case BIGINT: // 长整型
        return Types.BIGINT; // 返回JDBC的BIGINT类型常量
      case FLOAT: // 浮点类型
        return Types.FLOAT; // 返回JDBC的FLOAT类型常量
      case DOUBLE: // 双精度浮点类型
        return Types.DOUBLE; // 返回JDBC的DOUBLE类型常量
      case TEXT: // 文本类型
        return Types.VARCHAR; // 返回JDBC的VARCHAR类型常量
      case BLOB: // 二进制大对象类型
        return Types.BLOB; // 返回JDBC的BLOB类型常量
      default: // 未知类型
        throw new AssertionError(); // 抛出断言错误，表示遇到了不支持的数据类型
    }
  }

  @Override
  public String getTextType(int charLength, boolean isKey) { // 获取文本类型的SQL定义，SQLite不区分键和非键的文本类型
    return "TEXT"; // 返回SQLite的TEXT类型，忽略字符长度和是否为键的参数
  }

  @Override
  public DataType getDataTypeForScalarDbInternal( // 从JDBC元数据推断ScalarDB内部使用的数据类型
      JDBCType type, // JDBC类型
      String typeName, // 类型名称
      int columnSize, // 列大小
      int digits, // 小数位数
      String columnDescription, // 列描述
      DataType overrideDataType) { // 覆盖的数据类型
    throw new AssertionError("SQLite is not supported"); // 抛出断言错误，表示SQLite不支持此操作
  }

  @Override
  public void throwIfInvalidNamespaceName(String namespaceName) { // 验证命名空间名称是否有效，如果无效则抛出异常
    if (namespaceName.contains(NAMESPACE_SEPARATOR)) { // 检查命名空间名称是否包含命名空间分隔符
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.JDBC_SQLITE_NAMESPACE_NAME_NOT_ACCEPTABLE.buildMessage(namespaceName)); // 使用核心错误构建器构建错误消息
    }
  }

  @Override
  public void throwIfInvalidTableName(String tableName) { // 验证表名是否有效，如果无效则抛出异常
    if (tableName.contains(NAMESPACE_SEPARATOR)) { // 检查表名是否包含命名空间分隔符
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.JDBC_SQLITE_TABLE_NAME_NOT_ACCEPTABLE.buildMessage(tableName)); // 使用核心错误构建器构建错误消息
    }
  }

  @Override
  public String computeBooleanValue(boolean value) { // 将布尔值转换为SQLite的布尔字面量
    return value ? "TRUE" : "FALSE"; // 如果值为true返回"TRUE"，否则返回"FALSE"
  }

  @Override
  public String[] createSchemaSqls(String fullSchema) { // 创建命名空间的SQL语句数组
    // Do nothing, In SQLite storage, namespace will be added to table names as prefix along with
    // underscore
    // separator.
    return new String[0]; // 返回空数组，因为SQLite中命名空间只是表名的前缀，不需要创建实际的schema
  }

  @Override
  public String[] createSchemaIfNotExistsSqls(String fullSchema) { // 创建命名空间（如果不存在）的SQL语句数组
    return createSchemaSqls(fullSchema); // 调用createSchemaSqls方法，返回空数组，因为SQLite不需要创建schema
  }

  /**
   * @param hasDescClusteringOrder Ignored. SQLite cannot handle key order.
   * @see <a href="https://www.sqlite.org/syntax/table-constraint.html">table-constraint</a>
   */
  @Override
  public String createTableInternalPrimaryKeyClause( // 创建表内部主键约束子句
      boolean hasDescClusteringOrder, // 是否有降序聚集键，SQLite不支持此参数
      TableMetadata metadata) { // 表元数据，包含分区键和聚集键信息
    return "PRIMARY KEY (" // 返回主键约束的开始部分
        + Stream.concat( // 连接分区键和聚集键的名称流
                metadata.getPartitionKeyNames().stream(), metadata.getClusteringKeyNames().stream()) // 获取分区键和聚集键名称流
            .map(this::enclose) // 对每个键名进行引号包裹
            .collect(Collectors.joining(",")) // 用逗号连接所有键名
        + "))"; // 返回主键约束的结束部分
  }

  @Override
  public String[] createTableInternalSqlsAfterCreateTable( // 创建表之后需要执行的额外SQL语句数组
      boolean hasDifferentClusteringOrders, // 是否有不同的聚集键顺序
      String schema, // 命名空间
      String table, // 表名
      TableMetadata metadata, // 表元数据
      boolean ifNotExists) { // 是否使用IF NOT EXISTS语法
    // do nothing
    return new String[] {}; // 返回空数组，因为SQLite不需要额外的创建后SQL语句
  }

  @Override
  public String tryAddIfNotExistsToCreateTableSql(String createTableSql) { // 尝试在CREATE TABLE语句中添加IF NOT EXISTS子句
    return createTableSql.replace("CREATE TABLE", "CREATE TABLE IF NOT EXISTS"); // 将"CREATE TABLE"替换为"CREATE TABLE IF NOT EXISTS"
  }

  @Override
  public boolean isCreateMetadataSchemaDuplicateSchemaError(SQLException e) { // 判断创建元数据schema时是否遇到重复schema错误
    // Namespace is never created
    return false; // 返回false，因为SQLite中命名空间永远不会被创建，不会出现重复schema错误
  }

  @Override
  public String deleteMetadataSchemaSql(String metadataSchema) { // 删除命名空间的SQL语句
    // Do nothing. Metadata schema is just a prefix to the metadata table in the SQLite
    // implementation.
    return null; // 返回null，因为SQLite中命名空间只是表名前缀，不需要删除操作
  }

  @Override
  public String dropNamespaceSql(String namespace) { // 删除命名空间的SQL语句
    // Do nothing. Namespace is just a table prefix in the SQLite implementation.
    return null; // 返回null，因为SQLite中命名空间只是表名前缀，不需要删除操作
  }

  @Override
  public String truncateTableSql(String namespace, String table) { // 截断表的SQL语句
    // SQLite does not support TRUNCATE TABLE statement.
    return "DELETE FROM " + encloseFullTableName(namespace, table); // 返回DELETE FROM语句，因为SQLite不支持TRUNCATE TABLE
  }

  @Override
  public void dropNamespaceTranslateSQLException(SQLException e, String namespace) { // 转换删除命名空间时的SQL异常
    throw new AssertionError("DropNamespace never happen in SQLite implementation"); // 抛出断言错误，因为SQLite实现中永远不会执行删除命名空间操作
  }

  @Override
  public String renameTableSql(String namespace, String oldTableName, String newTableName) { // 重命名表的SQL语句
    return "ALTER TABLE " // 返回ALTER TABLE语句的开始部分
        + encloseFullTableName(namespace, oldTableName) // 添加旧表名（包含命名空间前缀）
        + " RENAME TO " // 添加RENAME TO子句
        + encloseFullTableName(namespace, newTableName); // 添加新表名（包含命名空间前缀）
  }

  @Override
  public String[] alterColumnTypeSql( // 修改列类型的SQL语句数组
      String namespace, // 命名空间
      String table, // 表名
      String columnName, // 列名
      String columnType) { // 新的列类型
    throw new AssertionError( // 抛出断言错误
        "SQLite does not require changes in column data types when making indices"); // 表示SQLite在创建索引时不需要修改列数据类型
  }

  @Override
  public String internalTableExistsCheckSql(String fullTableName) { // 内部表存在性检查的SQL语句
    return "SELECT 1 FROM " + fullTableName + " LIMIT 1"; // 返回SELECT语句，尝试从表中获取一行数据来检查表是否存在
  }

  @Override
  public String dropIndexSql(String schema, String table, String indexName) { // 删除索引的SQL语句
    return "DROP INDEX " + enclose(indexName); // 返回DROP INDEX语句，包裹索引名
  }

  @Override
  public String[] renameIndexSqls( // 重命名索引的SQL语句数组
      String schema, // 命名空间
      String table, // 表名
      String column, // 列名
      String oldIndexName, // 旧索引名
      String newIndexName) { // 新索引名
    // SQLite does not support renaming an index
    return new String[] { // 返回包含两个SQL语句的数组
      dropIndexSql(schema, table, oldIndexName), createIndexSql(schema, table, newIndexName, column) // 先删除旧索引，再创建新索引
    };
  }

  @Override
  public String enclose(String name) { // 用引号包裹标识符名称
    return "\"" + name + "\""; // 返回用双引号包裹的名称
  }

  @Override
  public String encloseFullTableName(String schema, String table) { // 用引号包裹完整的表名（包含命名空间前缀）
    return enclose(schema + NAMESPACE_SEPARATOR + table); // 将命名空间、分隔符和表名连接后用引号包裹
  }

  @Override
  public SelectQuery buildSelectWithLimitQuery(SelectQuery.Builder builder, int limit) { // 构建带LIMIT的SELECT查询
    return new SelectWithLimitQuery(builder, limit); // 返回SelectWithLimitQuery实例，封装了LIMIT子句
  }

  @Override
  public UpsertQuery buildUpsertQuery(UpsertQuery.Builder builder) { // 构建Upsert查询（插入或更新）
    return new InsertOnConflictDoUpdateQuery(builder); // 返回InsertOnConflictDoUpdateQuery实例，使用INSERT ON CONFLICT DO UPDATE语法
  }

  @Override
  public Driver getDriver() { // 获取SQLite的JDBC驱动
    return new org.sqlite.JDBC(); // 返回SQLite JDBC驱动实例
  }

  @Override
  public void throwIfImportNotSupported() { // 如果导入功能不支持则抛出异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.JDBC_SQLITE_IMPORT_NOT_SUPPORTED.buildMessage()); // 使用核心错误构建器构建错误消息
  }

  @Override
  public String getEscape(LikeExpression likeExpression) { // 获取LIKE表达式中的转义字符
    String escape = likeExpression.getEscape(); // 从LIKE表达式中获取转义字符
    return escape.isEmpty() ? null : escape; // 如果转义字符为空则返回null，否则返回转义字符
  }

  @Override
  public String tryAddIfNotExistsToCreateIndexSql(String createIndexSql) { // 尝试在CREATE INDEX语句中添加IF NOT EXISTS子句
    return createIndexSql.replace("CREATE INDEX", "CREATE INDEX IF NOT EXISTS"); // 将"CREATE INDEX"替换为"CREATE INDEX IF NOT EXISTS"
  }

  @Override
  public DateColumn parseDateColumn(ResultSet resultSet, String columnName) throws SQLException { // 从结果集中解析日期列
    return DateColumn.of( // 创建DateColumn实例
        columnName, TimeRelatedColumnEncodingUtils.decodeDate(resultSet.getInt(columnName))); // 使用时间相关列编码工具解码整数值为日期
  }

  @Override
  public TimeColumn parseTimeColumn(ResultSet resultSet, String columnName) throws SQLException { // 从结果集中解析时间列
    return TimeColumn.of( // 创建TimeColumn实例
        columnName, TimeRelatedColumnEncodingUtils.decodeTime(resultSet.getLong(columnName))); // 使用时间相关列编码工具解码长整型值为时间
  }

  @Override
  public TimestampColumn parseTimestampColumn(ResultSet resultSet, String columnName) // 从结果集中解析时间戳列
      throws SQLException {
    return TimestampColumn.of( // 创建TimestampColumn实例
        columnName, TimeRelatedColumnEncodingUtils.decodeTimestamp(resultSet.getLong(columnName))); // 使用时间相关列编码工具解码长整型值为时间戳
  }

  @Override
  public TimestampTZColumn parseTimestampTZColumn(ResultSet resultSet, String columnName) // 从结果集中解析带时区的时间戳列
      throws SQLException {
    return TimestampTZColumn.of( // 创建TimestampTZColumn实例
        columnName, // 列名
        TimeRelatedColumnEncodingUtils.decodeTimestampTZ(resultSet.getLong(columnName))); // 使用时间相关列编码工具解码长整型值为带时区的时间戳
  }

  @Override
  public RdbEngineTimeTypeStrategy<Integer, Long, Long, Long> getTimeTypeStrategy() { // 获取时间类型处理策略
    return timeTypeEngine; // 返回SQLite时间类型处理引擎实例
  }

  @Override
  public void throwIfAlterColumnTypeNotSupported(DataType from, DataType to) { // 如果修改列类型不支持则抛出异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.JDBC_SQLITE_ALTER_COLUMN_TYPE_NOT_SUPPORTED.buildMessage()); // 使用核心错误构建器构建错误消息
  }

  @Override
  public void setConnectionToReadOnly(Connection connection, boolean readOnly) { // 设置连接为只读模式
    // Do nothing. SQLite does not support read-only mode.
    // 不执行任何操作，因为SQLite不支持只读模式
  }

  @Override
  public String getTableNamesInNamespaceSql() { // 获取命名空间中所有表名的SQL语句
    // Do nothing. Namespace is just a table prefix in the SQLite implementation.
    return null; // 返回null，因为SQLite中命名空间只是表名前缀，不需要查询表名
  }

  @Override
  public int getMinimumIsolationLevelForConsistentVirtualTableRead() { // 获取一致虚拟表读取所需的最小隔离级别
    // In SQLite, READ COMMITTED and higher isolation levels guarantee consistent reads
    return Connection.TRANSACTION_READ_COMMITTED; // 返回READ COMMITTED隔离级别，因为SQLite在此级别及以上保证一致性读取
  }
}