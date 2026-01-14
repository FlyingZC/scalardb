package com.scalar.db.storage.jdbc; // 包声明，定义该接口所在的包路径

import com.scalar.db.api.LikeExpression; // 导入LikeExpression类，用于处理LIKE条件表达式
import com.scalar.db.api.ScanAll; // 导入ScanAll类，用于表示全表扫描操作
import com.scalar.db.api.Selection.Conjunction; // 导入Conjunction类，用于表示选择条件的逻辑组合
import com.scalar.db.api.TableMetadata; // 导入TableMetadata类，用于表示表的元数据信息
import com.scalar.db.exception.storage.ExecutionException; // 导入ExecutionException类，用于表示存储执行异常
import com.scalar.db.io.DataType; // 导入DataType枚举，定义ScalarDB支持的数据类型
import com.scalar.db.io.DateColumn; // 导入DateColumn类，用于表示日期列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类，用于表示时间列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类，用于表示时间戳列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类，用于表示带时区的时间戳列
import com.scalar.db.storage.jdbc.query.SelectQuery; // 导入SelectQuery类，用于表示SELECT查询
import com.scalar.db.storage.jdbc.query.UpsertQuery; // 导入UpsertQuery类，用于表示UPSERT操作
import java.sql.Connection; // 导入Connection接口，用于表示数据库连接
import java.sql.Driver; // 导入Driver接口，用于表示JDBC驱动
import java.sql.JDBCType; // 导入JDBCType枚举，定义JDBC支持的数据类型
import java.sql.PreparedStatement; // 导入PreparedStatement接口，用于表示预编译语句
import java.sql.ResultSet; // 导入ResultSet接口，用于表示查询结果集
import java.sql.SQLException; // 导入SQLException类，用于表示SQL异常
import java.sql.SQLWarning; // 导入SQLWarning类，用于表示SQL警告
import java.time.LocalDate; // 导入LocalDate类，用于表示本地日期
import java.time.LocalDateTime; // 导入LocalDateTime类，用于表示本地日期时间
import java.time.LocalTime; // 导入LocalTime类，用于表示本地时间
import java.time.OffsetDateTime; // 导入OffsetDateTime类，用于表示带偏移量的日期时间
import java.time.ZoneOffset; // 导入ZoneOffset类，用于表示时区偏移
import java.util.Collections; // 导入Collections类，提供集合操作工具方法
import java.util.List; // 导入List接口，表示有序列表
import java.util.Map; // 导入Map接口，表示键值对映射
import java.util.Set; // 导入Set接口，表示无序集合
import java.util.stream.Collectors; // 导入Collectors类，提供流收集器
import javax.annotation.Nullable; // 导入Nullable注解，用于标记可空参数或返回值

/**
 * An interface to hide the difference between underlying JDBC SQL engines in SQL dialects, error
 * codes, and so on. It's NOT responsible for actually connecting to underlying engines. // 一个接口，用于隐藏底层JDBC SQL引擎在SQL方言、错误代码等方面的差异，不负责实际连接到底层引擎
 */
public interface RdbEngineStrategy { // RdbEngineStrategy接口，定义了不同关系型数据库引擎的策略接口，用于屏蔽不同数据库的SQL方言和实现差异

  boolean isDuplicateTableError(SQLException e); // 判断给定的SQL异常是否表示表已存在的错误

  boolean isDuplicateKeyError(SQLException e); // 判断给定的SQL异常是否表示主键或唯一键冲突的错误

  boolean isUndefinedTableError(SQLException e); // 判断给定的SQL异常是否表示表不存在的错误

  boolean isConflict(SQLException e); // 判断给定的SQL异常是否表示事务冲突错误

  String getDataTypeForEngine(DataType dataType); // 将ScalarDB的数据类型转换为特定数据库引擎的数据类型字符串

  @Nullable // 标注返回值可能为null
  String getDataTypeForKey(DataType dataType); // 将ScalarDB的数据类型转换为特定数据库引擎的键数据类型字符串，可能返回null表示不适用

  @Nullable // 标注返回值可能为null
  default String getDataTypeForSecondaryIndex(DataType dataType) { // 默认方法，将ScalarDB的数据类型转换为特定数据库引擎的二级索引数据类型字符串
    return getDataTypeForKey(dataType); // 默认使用键数据类型作为二级索引数据类型
  } // 方法结束

  DataType getDataTypeForScalarDb( // 将JDBC数据类型转换为ScalarDB的数据类型
      JDBCType type, // JDBC类型枚举值
      String typeName, // 数据库特定的类型名称
      int columnSize, // 列的大小（如字符长度或数值精度）
      int digits, // 小数位数
      String columnDescription, // 列的描述信息
      @Nullable DataType overrideDataType); // 可选的覆盖数据类型，用于强制指定转换结果

  int getSqlTypes(DataType dataType); // 将ScalarDB的数据类型转换为JDBC的Types常量值

  String getTextType(int charLength, boolean isKey); // 获取文本类型的数据类型定义，根据字符长度和是否为键返回相应的类型字符串

  String computeBooleanValue(boolean value); // 将布尔值转换为特定数据库引擎的布尔值表示字符串

  String[] createSchemaSqls(String fullSchema); // 生成创建命名空间的SQL语句数组，fullSchema为完整的命名空间名称

  String[] createSchemaIfNotExistsSqls(String fullSchema); // 生成创建命名空间（如果不存在）的SQL语句数组

  default void throwIfInvalidNamespaceName(String namespaceName) {} // 默认方法，如果命名空间名称无效则抛出异常，默认实现为空

  default void throwIfInvalidTableName(String tableName) {} // 默认方法，如果表名称无效则抛出异常，默认实现为空

  String createTableInternalPrimaryKeyClause( // 生成创建表内部主键子句的SQL字符串
      boolean hasDescClusteringOrder, // 是否有降序聚簇顺序
      TableMetadata metadata); // 表的元数据信息

  String[] createTableInternalSqlsAfterCreateTable( // 生成创建表之后需要执行的内部SQL语句数组
      boolean hasDifferentClusteringOrders, // 是否有不同的聚簇顺序
      String schema, // 命名空间名称
      String table, // 表名称
      TableMetadata metadata, // 表的元数据信息
      boolean ifNotExists); // 是否使用IF NOT EXISTS语法

  String tryAddIfNotExistsToCreateTableSql(String createTableSql); // 尝试在创建表SQL中添加IF NOT EXISTS子句，返回修改后的SQL

  boolean isCreateMetadataSchemaDuplicateSchemaError(SQLException e); // 判断给定的SQL异常是否表示创建元数据命名空间时的重复命名空间错误

  String deleteMetadataSchemaSql(String metadataSchema); // 生成删除元数据命名空间的SQL语句

  String dropNamespaceSql(String namespace); // 生成删除命名空间的SQL语句

  default String truncateTableSql(String namespace, String table) { // 默认方法，生成清空表的SQL语句
    return "TRUNCATE TABLE " + encloseFullTableName(namespace, table); // 返回TRUNCATE TABLE语句，使用封装后的完整表名
  } // 方法结束

  void dropNamespaceTranslateSQLException(SQLException e, String namespace) // 删除命名空间时将SQL异常转换为ExecutionException
      throws ExecutionException; // 声明可能抛出ExecutionException异常

  default String[] dropColumnSql(String namespace, String table, String columnName) { // 默认方法，生成删除列的SQL语句数组
    return new String[] { // 返回包含ALTER TABLE语句的数组
      "ALTER TABLE " // ALTER TABLE关键字
          + encloseFullTableName(namespace, table) // 封装后的完整表名
          + " DROP COLUMN " // DROP COLUMN关键字
          + enclose(columnName) // 封装后的列名
    }; // 数组结束
  } // 方法结束

  default String renameColumnSql( // 默认方法，生成重命名列的SQL语句
      String namespace, // 命名空间名称
      String table, // 表名称
      String oldColumnName, // 旧的列名
      String newColumnName, // 新的列名
      String columnType) { // 列的数据类型
    return "ALTER TABLE " // ALTER TABLE关键字
        + encloseFullTableName(namespace, table) // 封装后的完整表名
        + " RENAME COLUMN " // RENAME COLUMN关键字
        + enclose(oldColumnName) // 封装后的旧列名
        + " TO " // TO关键字
        + enclose(newColumnName); // 封装后的新列名
  } // 方法结束

  String renameTableSql(String namespace, String oldTableName, String newTableName); // 生成重命名表的SQL语句

  String[] alterColumnTypeSql(String namespace, String table, String columnName, String columnType); // 生成修改列类型的SQL语句数组

  String internalTableExistsCheckSql(String fullTableName); // 生成检查内部表是否存在的SQL语句

  default String createIndexSql( // 默认方法，生成创建索引的SQL语句
      String schema, // 命名空间名称
      String table, // 表名称
      String indexName, // 索引名称
      String indexedColumn) { // 被索引的列名
    return "CREATE INDEX " // CREATE INDEX关键字
        + enclose(indexName) // 封装后的索引名
        + " ON " // ON关键字
        + encloseFullTableName(schema, table) // 封装后的完整表名
        + " (" // 左括号
        + enclose(indexedColumn) // 封装后的列名
        + ")"; // 右括号
  } // 方法结束

  String dropIndexSql(String schema, String table, String indexName); // 生成删除索引的SQL语句

  String[] renameIndexSqls( // 生成重命名索引的SQL语句数组
      String schema, // 命名空间名称
      String table, // 表名称
      String column, // 列名
      String oldIndexName, // 旧的索引名
      String newIndexName); // 新的索引名

  /**
   * Enclose the target (schema, table or column) to use reserved words and special characters. // 封装目标（命名空间、表或列）以使用保留字和特殊字符
   *
   * @param name The target name to enclose // 要封装的目标名称
   * @return An enclosed string of the target name // 封装后的目标名称字符串
   */
  String enclose(String name); // 封装名称以支持保留字和特殊字符，返回封装后的字符串

  default String encloseFullTableName(String schema, String table) { // 默认方法，封装完整的表名（包含命名空间）
    return enclose(schema) + "." + enclose(table); // 返回封装后的命名空间和表名，用点号连接
  } // 方法结束

  SelectQuery buildSelectWithLimitQuery(SelectQuery.Builder builder, int limit); // 构建带LIMIT子句的SELECT查询

  UpsertQuery buildUpsertQuery(UpsertQuery.Builder builder); // 构建UPSERT查询

  Driver getDriver(); // 获取JDBC驱动实例

  default void throwIfImportNotSupported() {} // 默认方法，如果不支持导入操作则抛出异常，默认实现为空

  /**
   * Return properly-preprocessed like pattern for each underlying database. // 返回为每个底层数据库正确预处理后的LIKE模式
   *
   * @param likeExpression A like conditional expression // LIKE条件表达式
   * @return The properly-preprocessed like pattern // 正确预处理后的LIKE模式
   */
  default String getPattern(LikeExpression likeExpression) { // 默认方法，获取LIKE模式字符串
    return likeExpression.getTextValue(); // 返回LIKE表达式中的文本值
  } // 方法结束

  /**
   * Return properly-preprocessed escape character for each underlying database. Return null if the // 返回为每个底层数据库正确预处理后的转义字符，如果必须排除ESCAPE子句则返回null
   * escape clause must be excluded.
   *
   * @param likeExpression A like conditional expression // LIKE条件表达式
   * @return The properly-preprocessed escape character // 正确预处理后的转义字符
   */
  default @Nullable String getEscape(LikeExpression likeExpression) { // 默认方法，获取ESCAPE字符
    return likeExpression.getEscape(); // 返回LIKE表达式中的转义字符
  } // 方法结束

  boolean isDuplicateIndexError(SQLException e); // 判断给定的SQL异常是否表示索引已存在的错误

  String tryAddIfNotExistsToCreateIndexSql(String createIndexSql); // 尝试在创建索引SQL中添加IF NOT EXISTS子句

  default @Nullable String getCatalogName(String namespace) { // 默认方法，获取命名空间对应的catalog名称
    return null; // 默认返回null，表示不使用catalog
  } // 方法结束

  default @Nullable String getSchemaName(String namespace) { // 默认方法，获取命名空间对应的schema名称
    return namespace; // 默认返回命名空间本身作为schema名称
  } // 方法结束

  default LocalDate encode(DateColumn column) { // 默认方法，将DateColumn编码为LocalDate
    assert column.getDateValue() != null; // 断言日期值不为null
    return column.getDateValue(); // 返回日期值
  } // 方法结束

  default LocalTime encode(TimeColumn column) { // 默认方法，将TimeColumn编码为LocalTime
    assert column.getTimeValue() != null; // 断言时间值不为null
    return column.getTimeValue(); // 返回时间值
  } // 方法结束

  default LocalDateTime encode(TimestampColumn column) { // 默认方法，将TimestampColumn编码为LocalDateTime
    assert column.getTimestampValue() != null; // 断言时间戳值不为null
    return column.getTimestampValue(); // 返回时间戳值
  } // 方法结束

  default OffsetDateTime encode(TimestampTZColumn column) { // 默认方法，将TimestampTZColumn编码为OffsetDateTime
    assert column.getTimestampTZValue() != null; // 断言带时区的时间戳值不为null
    return column.getTimestampTZValue().atOffset(ZoneOffset.UTC); // 将时间戳转换为UTC偏移量的日期时间
  } // 方法结束

  default void bindBlobColumnToPreparedStatement( // 默认方法，将BLOB列绑定到PreparedStatement
      PreparedStatement preparedStatement, int index, byte[] bytes) throws SQLException { // 预编译语句、参数索引、字节数组，可能抛出SQLException
    preparedStatement.setBytes(index, bytes); // 设置指定索引位置的参数为字节数组
  } // 方法结束

  default DateColumn parseDateColumn(ResultSet resultSet, String columnName) throws SQLException { // 默认方法，从ResultSet解析DateColumn
    return DateColumn.of(columnName, resultSet.getObject(columnName, LocalDate.class)); // 从结果集中获取LocalDate并创建DateColumn
  } // 方法结束

  default TimeColumn parseTimeColumn(ResultSet resultSet, String columnName) throws SQLException { // 默认方法，从ResultSet解析TimeColumn
    return TimeColumn.of(columnName, resultSet.getObject(columnName, LocalTime.class)); // 从结果集中获取LocalTime并创建TimeColumn
  } // 方法结束

  default TimestampColumn parseTimestampColumn(ResultSet resultSet, String columnName) // 默认方法，从ResultSet解析TimestampColumn
      throws SQLException { // 可能抛出SQLException
    return TimestampColumn.of(columnName, resultSet.getObject(columnName, LocalDateTime.class)); // 从结果集中获取LocalDateTime并创建TimestampColumn
  } // 方法结束

  default TimestampTZColumn parseTimestampTZColumn(ResultSet resultSet, String columnName) // 默认方法，从ResultSet解析TimestampTZColumn
      throws SQLException { // 可能抛出SQLException
    OffsetDateTime offsetDateTime = resultSet.getObject(columnName, OffsetDateTime.class); // 从结果集中获取OffsetDateTime
    if (offsetDateTime == null) { // 如果offsetDateTime为null
      return TimestampTZColumn.ofNull(columnName); // 返回null值的TimestampTZColumn
    } else { // 如果offsetDateTime不为null
      return TimestampTZColumn.of(columnName, offsetDateTime.toInstant()); // 将OffsetDateTime转换为Instant并创建TimestampTZColumn
    } // if-else结束
  } // 方法结束

  /**
   * Return the connection properties for the underlying database. // 返回底层数据库的连接属性
   *
   * @param config the JDBC configuration // JDBC配置对象
   * @return a map where key=property_name and value=property_value // 返回键为属性名、值为属性值的映射
   */
  default Map<String, String> getConnectionProperties(JdbcConfig config) { // 默认方法，获取连接属性
    return Collections.emptyMap(); // 返回空的不可变映射
  } // 方法结束

  RdbEngineTimeTypeStrategy<?, ?, ?, ?> getTimeTypeStrategy(); // 获取时间类型策略对象

  default String getProjectionsSqlForSelectQuery(TableMetadata metadata, List<String> projections) { // 默认方法，生成SELECT查询的投影SQL子句
    if (projections.isEmpty()) { // 如果投影列表为空
      return "*"; // 返回通配符表示选择所有列
    } // if结束
    return projections.stream().map(this::enclose).collect(Collectors.joining(",")); // 将投影列表映射为封装后的列名并用逗号连接
  } // 方法结束

  /**
   * Throws an exception if the given SQLWarning is a duplicate index warning. // 如果给定的SQLWarning是重复索引警告则抛出异常
   *
   * @param warning the SQLWarning to check // 要检查的SQLWarning
   * @throws SQLException if the warning is a duplicate index warning // 如果警告是重复索引警告则抛出SQLException
   */
  default void throwIfDuplicatedIndexWarning(SQLWarning warning) throws SQLException { // 默认方法，检查重复索引警告
    // Do nothing // 默认不执行任何操作
  } // 方法结束

  /**
   * Throws an exception if renaming the column is not supported in the underlying database. // 如果底层数据库不支持重命名列则抛出异常
   *
   * @param columnName the current name of the column to rename // 要重命名的列的当前名称
   * @param tableMetadata the current table metadata // 当前的表元数据
   * @throws UnsupportedOperationException if renaming the column is not supported // 如果不支持重命名列则抛出UnsupportedOperationException
   */
  default void throwIfRenameColumnNotSupported(String columnName, TableMetadata tableMetadata) {} // 默认方法，检查重命名列是否支持，默认实现为空

  /**
   * Throws an exception if altering the column type is not supported in the underlying database. // 如果底层数据库不支持修改列类型则抛出异常
   *
   * @param from the source data type // 源数据类型
   * @param to the target data type // 目标数据类型
   * @throws UnsupportedOperationException if altering the column type is not supported // 如果不支持修改列类型则抛出UnsupportedOperationException
   */
  default void throwIfAlterColumnTypeNotSupported(DataType from, DataType to) {} // 默认方法，检查修改列类型是否支持，默认实现为空

  default void setConnectionToReadOnly(Connection connection, boolean readOnly) // 默认方法，设置连接的只读模式
      throws SQLException { // 可能抛出SQLException
    connection.setReadOnly(readOnly); // 调用Connection的setReadOnly方法设置只读模式
  } // 方法结束

  /**
   * Throws an exception if a cross-partition scan operation with ordering on a blob column is // 如果跨分区扫描操作包含对BLOB列的排序且底层存储不支持则抛出异常
   * specified and is not supported in the underlying storage.
   *
   * @param scanAll the ScanAll operation // ScanAll操作对象
   * @param metadata the table metadata // 表的元数据
   * @throws UnsupportedOperationException if the ScanAll operation contains an ordering on a blob // 如果ScanAll操作包含对BLOB列的排序且底层存储不支持则抛出UnsupportedOperationException
   *     column, and it is not supported in the underlying storage
   */
  default void throwIfCrossPartitionScanOrderingOnBlobColumnNotSupported( // 默认方法，检查跨分区扫描对BLOB列排序是否支持
      ScanAll scanAll, TableMetadata metadata) {} // 默认实现为空

  /**
   * Throws an exception if one of the conjunctions column is not supported in the underlying // 如果连接条件中的列在底层存储中不支持则抛出异常
   * storage.
   *
   * @param conjunctions a set of conjunction // 连接条件集合
   * @param metadata the table metadata // 表的元数据
   * @throws UnsupportedOperationException if one of the conjunctions column is not supported in the // 如果连接条件中的列在底层存储中不支持则抛出UnsupportedOperationException
   *     underlying storage
   */
  default void throwIfConjunctionsColumnNotSupported( // 默认方法，检查连接条件列是否支持
      Set<Conjunction> conjunctions, TableMetadata metadata) {} // 默认实现为空

  String getTableNamesInNamespaceSql(); // 获取查询命名空间中所有表名的SQL语句

  /**
   * Returns the minimum isolation level required to ensure consistent reads across virtual tables. // 返回确保跨虚拟表一致性读取所需的最小隔离级别
   *
   * <p>A virtual table read involves querying multiple underlying source tables. When using a lower // 虚拟表读取涉及查询多个底层源表。当使用较低的隔离级别时，存在观察到不一致快照的风险，即来自不同源表的数据反映不同的时间点
   * isolation level, there is a risk of observing an inconsistent snapshot where data from
   * different source tables reflects different points in time. This method returns the minimum // 该方法返回保证虚拟表读取中所有源表一致快照所需的最小隔离级别
   * isolation level that guarantees a consistent snapshot across all source tables involved in a
   * virtual table read.
   *
   * @return the minimum isolation level required for consistent virtual table reads // 返回一致性虚拟表读取所需的最小隔离级别
   */
  int getMinimumIsolationLevelForConsistentVirtualTableRead(); // 返回一致性虚拟表读取所需的最小隔离级别
} // 接口结束