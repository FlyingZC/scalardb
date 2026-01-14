package com.scalar.db.storage.jdbc;

import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.LikeExpression;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanAll;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.storage.jdbc.query.MergeQuery;
import com.scalar.db.storage.jdbc.query.SelectQuery;
import com.scalar.db.storage.jdbc.query.SelectWithFetchFirstNRowsOnly;
import com.scalar.db.storage.jdbc.query.UpsertQuery;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.JDBCType;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class RdbEngineOracle extends AbstractRdbEngine { // Oracle数据库引擎实现类，负责处理Oracle特有的SQL语法、数据类型映射、错误处理等操作
  private static final Logger logger = LoggerFactory.getLogger(RdbEngineOracle.class); // 日志记录器，用于记录运行时信息和警告
  private final String keyColumnSize; // 键列的大小配置，用于TEXT类型键列的VARCHAR2长度限制
  private final RdbEngineTimeTypeOracle timeTypeEngine; // Oracle时间类型策略引擎，处理日期时间类型的特殊逻辑

  RdbEngineOracle(JdbcConfig config) { // 构造函数，使用配置对象初始化Oracle引擎
    keyColumnSize = String.valueOf(config.getOracleVariableKeyColumnSize()); // 从配置中获取Oracle变量键列的大小配置
    this.timeTypeEngine = new RdbEngineTimeTypeOracle(config); // 使用配置创建时间类型策略引擎实例
  }

  @VisibleForTesting
  RdbEngineOracle() { // 测试用的构造函数，使用默认值初始化
    keyColumnSize = String.valueOf(JdbcConfig.DEFAULT_VARIABLE_KEY_COLUMN_SIZE); // 使用默认的键列大小配置
    timeTypeEngine = null; // 测试场景下时间类型引擎设置为null
  }

  @Override
  public String[] createSchemaSqls(String fullSchema) { // 创建Oracle用户（schema）的SQL语句数组
    return new String[] {
      "CREATE USER " + enclose(fullSchema) + " IDENTIFIED BY \"Oracle1234!@#$\"", // 创建用户并设置密码
      "ALTER USER " + enclose(fullSchema) + " quota unlimited on USERS", // 为用户分配USERS表空间的无限配额
    };
  }

  @Override
  public String[] createSchemaIfNotExistsSqls(String schema) { // 创建schema（如果不存在）的SQL语句，Oracle不支持IF NOT EXISTS语法，直接调用创建方法
    return createSchemaSqls(schema); // 返回创建schema的SQL语句
  }

  @Override
  public String createTableInternalPrimaryKeyClause(
      boolean hasDescClusteringOrder, TableMetadata metadata) { // 创建表时生成主键约束子句，包含ROWDEPENDENCIES优化
    return "PRIMARY KEY ("
        + Stream.concat(
                metadata.getPartitionKeyNames().stream(), metadata.getClusteringKeyNames().stream()) // 合并分区键和聚簇键
            .map(this::enclose) // 对每个键名进行引号包裹
            .collect(Collectors.joining(",")) // 用逗号连接所有键名
        + ")) ROWDEPENDENCIES"; // 添加ROWDEPENDENCIES以提高并发性能
  }

  @Override
  public String[] createTableInternalSqlsAfterCreateTable(
      boolean hasDifferentClusteringOrders,
      String schema,
      String table,
      TableMetadata metadata,
      boolean ifNotExists) { // 创建表后执行的额外SQL语句数组
    ArrayList<String> sqls = new ArrayList<>(); // 创建SQL语句列表

    // Set INITRANS to 3 and MAXTRANS to 255 for the table to improve the
    // performance
    sqls.add("ALTER TABLE " + encloseFullTableName(schema, table) + " INITRANS 3 MAXTRANS 255"); // 设置事务参数以提高并发性能

    if (hasDifferentClusteringOrders) { // 如果聚簇键有不同的排序方向
      // Create a unique index for the clustering orders only when both ASC and DESC are contained
      // in the clustering keys. If all the clustering key orders are DESC, the PRIMARY KEY index
      // can be used.
      sqls.add(
          "CREATE UNIQUE INDEX " // 创建唯一索引以支持混合排序方向
              + enclose(getFullTableName(schema, table) + "_clustering_order_idx") // 索引名称
              + " ON "
              + encloseFullTableName(schema, table) // 表名
              + " ("
              + Stream.concat(
                      metadata.getPartitionKeyNames().stream().map(c -> enclose(c) + " ASC"), // 分区键升序
                      metadata.getClusteringKeyNames().stream() // 聚簇键按元数据定义的排序
                          .map(c -> enclose(c) + " " + metadata.getClusteringOrder(c)))
                  .collect(Collectors.joining(",")) // 连接所有列定义
              + ")");
    }

    return sqls.toArray(new String[0]); // 返回SQL语句数组
  }

  @Override
  public String tryAddIfNotExistsToCreateTableSql(String createTableSql) { // 尝试在CREATE TABLE语句中添加IF NOT EXISTS子句，Oracle不支持，原样返回
    return createTableSql; // Oracle不支持IF NOT EXISTS语法，直接返回原SQL
  }

  @Override
  public boolean isCreateMetadataSchemaDuplicateSchemaError(SQLException e) { // 判断是否为创建schema时的重复错误
    // ORA-01920: user name 'string' conflicts with another user or role name
    return e.getErrorCode() == 1920; // Oracle错误码1920表示用户名冲突
  }

  @Override
  public String deleteMetadataSchemaSql(String metadataSchema) { // 生成删除元数据schema（用户）的SQL语句
    return "DROP USER " + enclose(metadataSchema); // 删除用户语句
  }

  @Override
  public String dropNamespaceSql(String namespace) { // 生成删除namespace（用户）的SQL语句
    return "DROP USER " + enclose(namespace); // 删除用户语句
  }

  @Override
  public void dropNamespaceTranslateSQLException(SQLException e, String namespace) // 将删除namespace时的SQL异常转换为ExecutionException
      throws ExecutionException {
    throw new ExecutionException("Dropping the user failed: " + namespace, e); // 抛出执行异常，包含namespace信息
  }

  @Override
  public String renameTableSql(String namespace, String oldTableName, String newTableName) { // 生成重命名表的SQL语句
    return "ALTER TABLE "
        + encloseFullTableName(namespace, oldTableName) // 原表名
        + " RENAME TO "
        + enclose(newTableName); // 新表名
  }

  @Override
  public String[] alterColumnTypeSql(
      String namespace, String table, String columnName, String columnType) { // 生成修改列类型的SQL语句数组
    return new String[] {
      "ALTER TABLE "
          + encloseFullTableName(namespace, table) // 表名
          + " MODIFY ( "
          + enclose(columnName) // 列名
          + " "
          + columnType // 新类型
          + " )"
    };
  }

  @Override
  public String internalTableExistsCheckSql(String fullTableName) { // 生成内部检查表是否存在的SQL语句
    return "SELECT 1 FROM " + fullTableName + " FETCH FIRST 1 ROWS ONLY"; // 使用FETCH FIRST语法限制返回行数
  }

  @Override
  public String createIndexSql(
      String schema, String table, String indexName, String indexedColumn) { // 生成创建索引的SQL语句
    return "CREATE INDEX "
        + enclose(schema) // schema名
        + "."
        + enclose(indexName) // 索引名
        + " ON "
        + encloseFullTableName(schema, table) // 表名
        + " ("
        + enclose(indexedColumn) // 索引列
        + ")";
  }

  @Override
  public String dropIndexSql(String schema, String table, String indexName) { // 生成删除索引的SQL语句
    return "DROP INDEX " + enclose(schema) + "." + enclose(indexName); // 删除索引语句
  }

  @Override
  public String[] renameIndexSqls(
      String schema, String table, String column, String oldIndexName, String newIndexName) { // 生成重命名索引的SQL语句数组
    return new String[] {
      "ALTER INDEX "
          + enclose(schema) // schema名
          + "."
          + enclose(oldIndexName) // 旧索引名
          + " RENAME TO "
          + enclose(newIndexName) // 新索引名
    };
  }

  @Override
  public String enclose(String name) { // 对标识符进行引号包裹，Oracle使用双引号
    return "\"" + name + "\""; // 返回双引号包裹的名称
  }

  @Override
  public SelectQuery buildSelectWithLimitQuery(SelectQuery.Builder builder, int limit) { // 构建带限制的SELECT查询，Oracle使用FETCH FIRST语法
    return new SelectWithFetchFirstNRowsOnly(builder, limit); // 返回使用FETCH FIRST语法的查询对象
  }

  @Override
  public UpsertQuery buildUpsertQuery(UpsertQuery.Builder builder) { // 构建Upsert查询，Oracle使用MERGE INTO语法
    return new MergeQuery(builder, "DUAL"); // 使用DUAL表作为源表构建MERGE查询
  }

  @Override
  public boolean isDuplicateTableError(SQLException e) { // 判断是否为表已存在的错误
    // ORA-00955: name is already used by an existing object
    return e.getErrorCode() == 955; // Oracle错误码955表示名称已被使用
  }

  @Override
  public boolean isDuplicateKeyError(SQLException e) { // 判断是否为重复键错误
    if (e.getSQLState() == null) { // 如果SQL状态为空
      return false; // 返回false
    }
    // Integrity constraint violation
    return e.getSQLState().equals("23000"); // SQL状态23000表示完整性约束违反
  }

  @Override
  public boolean isUndefinedTableError(SQLException e) { // 判断是否为表不存在的错误
    // ORA-00942: Table or view does not exist
    return e.getErrorCode() == 942; // Oracle错误码942表示表或视图不存在
  }

  @Override
  public boolean isConflict(SQLException e) { // 判断是否为事务冲突错误
    // ORA-08177: can't serialize access for this transaction
    // ORA-00060: deadlock detected while waiting for resource
    return e.getErrorCode() == 8177 || e.getErrorCode() == 60; // 检查序列化访问冲突或死锁错误码
  }

  @Override
  public boolean isDuplicateIndexError(SQLException e) { // 判断是否为重复索引错误
    // https://docs.oracle.com/en/error-help/db/ora-00955/
    // code : 955
    // message : name is already used by an existing object
    return e.getErrorCode() == 955; // Oracle错误码955也表示索引名称已被使用
  }

  @Override
  public String getDataTypeForEngine(DataType scalarDbDataType) { // 将ScalarDB数据类型映射为Oracle数据类型
    switch (scalarDbDataType) {
      case BIGINT:
        return "NUMBER(16)"; // 大整数映射为NUMBER(16)
      case BLOB:
        return "BLOB"; // 二进制大对象映射为BLOB
      case BOOLEAN:
        return "NUMBER(1)"; // 布尔值映射为NUMBER(1)
      case DOUBLE:
        return "BINARY_DOUBLE"; // 双精度浮点数映射为BINARY_DOUBLE
      case FLOAT:
        return "BINARY_FLOAT"; // 单精度浮点数映射为BINARY_FLOAT
      case INT:
        return "NUMBER(10)"; // 整数映射为NUMBER(10)
      case TEXT:
        return "VARCHAR2(4000)"; // 文本映射为VARCHAR2(4000)
      case DATE:
        return "DATE"; // 日期映射为DATE
      case TIME:
        return "TIMESTAMP(6)"; // 时间映射为TIMESTAMP(6)
      case TIMESTAMP:
        return "TIMESTAMP(3)"; // 时间戳映射为TIMESTAMP(3)
      case TIMESTAMPTZ:
        return "TIMESTAMP(3) WITH TIME ZONE"; // 带时区的时间戳映射为TIMESTAMP(3) WITH TIME ZONE
      default:
        throw new AssertionError(); // 不应该到达这里
    }
  }

  @Override
  @Nullable
  public String getDataTypeForKey(DataType dataType) { // 获取键列的数据类型，Oracle对TEXT和BLOB有特殊处理
    switch (dataType) {
      case TEXT:
        return "VARCHAR2(" + keyColumnSize + ")"; // TEXT类型键列使用可配置大小的VARCHAR2
      case BLOB:
        throw new UnsupportedOperationException( // BLOB类型不能作为键列
            CoreError.JDBC_ORACLE_INDEX_OR_KEY_ON_BLOB_COLUMN_NOT_SUPPORTED.buildMessage());
      default:
        return null; // 其他类型返回null，使用默认映射
    }
  }

  @Override
  DataType getDataTypeForScalarDbInternal(
      JDBCType type,
      String typeName,
      int columnSize,
      int digits,
      String columnDescription,
      @Nullable DataType overrideDataType) { // 将Oracle数据类型映射为ScalarDB内部数据类型，用于数据导入
    String numericTypeDescription = String.format("%s(%d, %d)", typeName, columnSize, digits); // 格式化数值类型描述
    switch (type) {
      case NUMERIC:
        if (columnSize > 15) { // 如果数值精度超过15
          throw new IllegalArgumentException( // 抛出不支持的异常
              CoreError.JDBC_IMPORT_DATA_TYPE_NOT_SUPPORTED.buildMessage(
                  numericTypeDescription, columnDescription));
        }
        if (digits == 0) { // 如果小数位数为0，表示整数
          logger.info(
              "Data type larger than that of underlying database is assigned: {} to BIGINT",
              numericTypeDescription); // 记录日志，映射为BIGINT
          return DataType.BIGINT;
        } else { // 如果有小数位数
          logger.info(
              "Fixed-point data type is casted, be aware round-up or round-off can be happen in underlying database: {} ({} to DOUBLE)",
              columnDescription,
              numericTypeDescription); // 记录警告，映射为DOUBLE
          return DataType.DOUBLE;
        }
      case REAL:
        return DataType.FLOAT; // REAL类型映射为FLOAT
      case FLOAT:
        if (columnSize > 53) { // 如果浮点精度超过53
          throw new IllegalArgumentException( // 抛出不支持的异常
              CoreError.JDBC_IMPORT_DATA_TYPE_NOT_SUPPORTED.buildMessage(
                  numericTypeDescription, columnDescription));
        }
        if (columnSize < 53) { // 如果精度小于53
          logger.info(
              "Data type larger than that of underlying database is assigned: {} to DOUBLE",
              numericTypeDescription); // 记录日志
        }
        return DataType.DOUBLE; // FLOAT类型映射为DOUBLE
      case DOUBLE:
        return DataType.DOUBLE; // DOUBLE类型映射为DOUBLE
      case CHAR:
      case NCHAR:
      case VARCHAR:
      case NVARCHAR:
      case CLOB:
      case NCLOB:
        logger.info(
            "Data type larger than that of underlying database is assigned: {} ({} to TEXT)",
            columnDescription,
            typeName); // 记录日志，字符类型映射为TEXT
        return DataType.TEXT;
      case LONGVARCHAR:
        return DataType.TEXT; // 长文本映射为TEXT
      case VARBINARY:
        logger.info(
            "Data type larger than that of underlying database is assigned: {} ({} to BLOB)",
            columnDescription,
            typeName); // 记录日志，变长二进制映射为BLOB
        return DataType.BLOB;
      case LONGVARBINARY:
        return DataType.BLOB; // 长二进制映射为BLOB
      case BLOB:
        logger.warn(
            "Data type that may be smaller than that of underlying database is assigned: {} (Oracle {} to ScalarDB BLOB)",
            columnDescription,
            typeName); // 记录警告
        return DataType.BLOB; // BLOB类型映射为BLOB
      case TIMESTAMP:
        // handles "date" type
        if (typeName.equalsIgnoreCase("date")) { // 如果是DATE类型
          if (overrideDataType == DataType.TIME) { // 如果覆盖类型是TIME
            return DataType.TIME;
          }
          if (overrideDataType == DataType.TIMESTAMP) { // 如果覆盖类型是TIMESTAMP
            return DataType.TIMESTAMP;
          }
          return DataType.DATE; // 默认映射为DATE
        }
        // handles "timestamp" type
        if (overrideDataType == DataType.TIME) { // 如果覆盖类型是TIME
          return DataType.TIME;
        }
        return DataType.TIMESTAMP; // TIMESTAMP类型映射为TIMESTAMP
      case OTHER:
        if (typeName.toLowerCase().endsWith("time zone")) { // 如果类型名以"time zone"结尾
          return DataType.TIMESTAMPTZ; // 映射为带时区的时间戳
        }
        throw new IllegalArgumentException( // 抛出不支持的异常
            CoreError.JDBC_IMPORT_DATA_TYPE_NOT_SUPPORTED.buildMessage(
                typeName, columnDescription));
      default:
        throw new IllegalArgumentException( // 抛出不支持的异常
            CoreError.JDBC_IMPORT_DATA_TYPE_NOT_SUPPORTED.buildMessage(
                typeName, columnDescription));
    }
  }

  @Override
  public int getSqlTypes(DataType dataType) { // 获取ScalarDB数据类型对应的JDBC Types常量
    switch (dataType) {
      case BOOLEAN:
        return Types.BIT; // 布尔值映射为BIT
      case INT:
        return Types.INTEGER; // 整数映射为INTEGER
      case BIGINT:
        return Types.BIGINT; // 大整数映射为BIGINT
      case FLOAT:
        return Types.FLOAT; // 浮点数映射为FLOAT
      case DOUBLE:
        return Types.DOUBLE; // 双精度浮点数映射为DOUBLE
      case TEXT:
        return Types.VARCHAR; // 文本映射为VARCHAR
      case BLOB:
        return Types.BLOB; // 二进制大对象映射为BLOB
      case DATE:
        return Types.DATE; // 日期映射为DATE
      case TIME:
        return Types.TIME; // 时间映射为TIME
      case TIMESTAMP:
        return Types.TIMESTAMP; // 时间戳映射为TIMESTAMP
      case TIMESTAMPTZ:
        return Types.TIMESTAMP_WITH_TIMEZONE; // 带时区的时间戳映射为TIMESTAMP_WITH_TIMEZONE
      default:
        throw new AssertionError(); // 不应该到达这里
    }
  }

  @Override
  public String getTextType(int charLength, boolean isKey) { // 获取文本类型的Oracle数据类型定义
    return String.format("VARCHAR2(%s)", charLength); // 返回指定长度的VARCHAR2类型
  }

  @Override
  public String computeBooleanValue(boolean value) { // 计算布尔值的SQL表示
    return value ? "1" : "0"; // 布尔值转换为1或0的字符串
  }

  @Override
  public Driver getDriver() { // 获取Oracle JDBC驱动实例
    return new oracle.jdbc.driver.OracleDriver(); // 返回Oracle驱动实例
  }

  @Override
  public String getEscape(LikeExpression likeExpression) { // 获取LIKE表达式的转义字符
    String escape = likeExpression.getEscape(); // 获取转义字符
    return escape.isEmpty() ? null : escape; // 如果为空返回null，否则返回转义字符
  }

  @Override
  public String tryAddIfNotExistsToCreateIndexSql(String createIndexSql) { // 尝试在CREATE INDEX语句中添加IF NOT EXISTS子句，Oracle不支持，原样返回
    return createIndexSql; // Oracle不支持IF NOT EXISTS语法，直接返回原SQL
  }

  @Override
  @Nullable
  public String getDataTypeForSecondaryIndex(DataType dataType) { // 获取二级索引列的数据类型，Oracle不支持BLOB列建索引
    if (dataType == DataType.BLOB) { // 如果是BLOB类型
      throw new UnsupportedOperationException( // 抛出不支持的异常
          CoreError.JDBC_ORACLE_INDEX_OR_KEY_ON_BLOB_COLUMN_NOT_SUPPORTED.buildMessage());
    } else {
      return super.getDataTypeForSecondaryIndex(dataType); // 其他类型调用父类方法
    }
  }

  @Override
  public void throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported(
      ScanAll scanAll, TableMetadata metadata) { // 检查跨分区扫描是否在BLOB列上排序，Oracle不支持
    Optional<Scan.Ordering> orderingOnBlobColumn =
        scanAll.getOrderings().stream() // 获取所有排序条件
            .filter(
                ordering -> metadata.getColumnDataType(ordering.getColumnName()) == DataType.BLOB) // 过滤出BLOB列的排序
            .findFirst(); // 查找第一个匹配项
    if (orderingOnBlobColumn.isPresent()) { // 如果存在BLOB列的排序
      throw new UnsupportedOperationException( // 抛出不支持的异常
          CoreError.JDBC_ORACLE_CROSS_PARTITION_SCAN_ORDERING_ON_BLOB_COLUMN_NOT_SUPPORTED
              .buildMessage(orderingOnBlobColumn.get()));
    }
  }

  @Override
  public void throwIfConjunctionsColumnNotSupported(
      Set<Conjunction> conjunctions, TableMetadata metadata) { // 检查条件表达式是否在BLOB列上，Oracle不支持
    Optional<ConditionalExpression> conditionalExpression =
        conjunctions.stream() // 遍历所有条件组合
            .flatMap(conjunction -> conjunction.getConditions().stream()) // 展开所有条件
            .filter(
                condition ->
                    metadata.getColumnDataType(condition.getColumn().getName()) == DataType.BLOB) // 过滤出BLOB列的条件
            .findFirst(); // 查找第一个匹配项
    if (conditionalExpression.isPresent()) { // 如果存在BLOB列的条件
      throw new UnsupportedOperationException( // 抛出不支持的异常
          CoreError.JDBC_ORACLE_SELECTION_CONDITION_ON_BLOB_COLUMN_NOT_SUPPORTED.buildMessage(
              conditionalExpression.get()));
    }
  }

  @Override
  public RdbEngineTimeTypeStrategy<LocalDate, LocalDateTime, LocalDateTime, OffsetDateTime>
      getTimeTypeStrategy() { // 获取时间类型策略
    return timeTypeEngine; // 返回Oracle时间类型策略引擎
  }

  @Override
  public void throwIfAlterColumnTypeNotSupported(DataType from, DataType to) { // 检查列类型转换是否支持，Oracle只支持INT到BIGINT的转换
    if (!(from == DataType.INT && to == DataType.BIGINT)) { // 如果不是INT到BIGINT的转换
      throw new UnsupportedOperationException( // 抛出不支持的异常
          CoreError.JDBC_ORACLE_UNSUPPORTED_COLUMN_TYPE_CONVERSION.buildMessage(
              from.toString(), to.toString()));
    }
  }

  @Override
  public void bindBlobColumnToPreparedStatement(
      PreparedStatement preparedStatement, int index, byte[] bytes) throws SQLException { // 将BLOB数据绑定到PreparedStatement，Oracle有特殊的大小限制处理
    // When writing to the BLOB data type with a BLOB size greater than 32766 using a MERGE INTO
    // statement, an internal error ORA-03137 on the server side occurs so we needed to use a
    // workaround. This has been confirmed to be a limitation by AWS support.
    // Below is a detailed explanation of the workaround.
    //
    // Depending on the byte array size, the JDBC driver automatically chooses one the following
    // mode to transfer the BLOB data to the server:
    // - DIRECT: the most efficient mode. It's used when the byte array length is less than 32767.
    // - STREAM: this mode is less efficient. It's used when the byte array length is greater than
    // 32766.
    // - LOB BINDING: this mode is the least efficient. It's used when an input stream without
    // specifying the length is specified.
    //
    // When the driver selects the STREAM mode, the error
    // ORA-03137 occurs. So, we work around the issue by making sure to use the driver in a way so
    // that it should never select the STREAM mode.
    // For more details about the modes, see the following documentation:
    // https://docs.oracle.com/en/database/oracle/oracle-database/23/jjdbc/LOBs-and-BFiles.html#GUID-8FD40D53-8D64-4187-9F6F-FF78242188AD
    if (bytes.length <= 32766) { // 如果字节数组长度小于等于32766
      // the DIRECT mode is used to send BLOB data of small size
      preparedStatement.setBytes(index, bytes); // 使用DIRECT模式直接设置字节数组
    } else { // 如果字节数组长度大于32766
      // the LOB BINDING mode is used to send BLOB data of large size
      InputStream inputStream = new ByteArrayInputStream(bytes); // 创建输入流
      preparedStatement.setBinaryStream(index, inputStream); // 使用LOB BINDING模式设置二进制流
    }
  }

  @Override
  public String getTableNamesInNamespaceSql() { // 获取指定namespace中所有表名的SQL语句
    return "SELECT TABLE_NAME FROM ALL_TABLES WHERE OWNER = ?"; // 查询ALL_TABLES视图获取表名
  }

  @Override
  public int getMinimumIsolationLevelForConsistentVirtualTableRead() { // 获取虚拟表一致性读取所需的最小隔离级别
    // In Oracle, only the SERIALIZABLE isolation level guarantees consistent reads
    return Connection.TRANSACTION_SERIALIZABLE; // Oracle只有SERIALIZABLE隔离级别保证一致性读取
  }
}