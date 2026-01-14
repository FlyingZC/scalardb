package com.scalar.db.storage.jdbc;

import static com.scalar.db.storage.jdbc.JdbcAdmin.JDBC_COL_COLUMN_NAME;
import static com.scalar.db.storage.jdbc.JdbcAdmin.JDBC_COL_COLUMN_SIZE;
import static com.scalar.db.storage.jdbc.JdbcAdmin.JDBC_COL_DATA_TYPE;
import static com.scalar.db.storage.jdbc.JdbcAdmin.JDBC_COL_DECIMAL_DIGITS;
import static com.scalar.db.storage.jdbc.JdbcAdmin.JDBC_COL_TYPE_NAME;
import static com.scalar.db.storage.jdbc.JdbcAdmin.hasDifferentClusteringOrders;
import static com.scalar.db.util.ScalarDbUtils.getFullTableName;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.description;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.mysql.cj.jdbc.exceptions.CommunicationsException;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.JDBCType;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

public class JdbcAdminTest { // JdbcAdmin类的单元测试类，用于测试JDBC存储的管理员操作功能

  private static final String METADATA_SCHEMA = "scalardb"; // 元数据schema名称常量，用于存储ScalarDB的元数据表
  private static final String NAMESPACE = "namespace"; // 测试用的namespace名称常量
  private static final String TABLE = "table"; // 测试用的table名称常量
  private static final ImmutableMap<RdbEngine, RdbEngineStrategy> RDB_ENGINES = // 关系型数据库引擎映射表，支持MySQL、Oracle、PostgreSQL等8种数据库
      ImmutableMap.of(
          RdbEngine.MYSQL,
          new RdbEngineMysql(),
          RdbEngine.ORACLE,
          new RdbEngineOracle(),
          RdbEngine.POSTGRESQL,
          new RdbEnginePostgresql(),
          RdbEngine.SQL_SERVER,
          new RdbEngineSqlServer(),
          RdbEngine.SQLITE,
          new RdbEngineSqlite(),
          RdbEngine.YUGABYTE,
          new RdbEngineYugabyte(),
          RdbEngine.MARIADB,
          new RdbEngineMariaDB(),
          RdbEngine.DB2,
          new RdbEngineDb2());

  @Mock private BasicDataSource dataSource; // Mockito注解，用于创建mock对象
  @Mock private Connection connection; // Mockito注解，用于创建mock对象
  @Mock private JdbcConfig config; // Mockito注解，用于创建mock对象
  @Mock private TableMetadataService tableMetadataService; // Mockito注解，用于创建mock对象
  @Mock private NamespaceMetadataService namespaceMetadataService; // Mockito注解，用于创建mock对象
  @Mock private VirtualTableMetadataService virtualTableMetadataService; // Mockito注解，用于创建mock对象

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行
  public void setUp() throws Exception { // 测试初始化方法，初始化Mockito注解
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段

    // Arrange
    when(config.getMetadataSchema()).thenReturn(METADATA_SCHEMA); // 设置mock配置返回元数据schema名称
  }

  private JdbcAdmin createJdbcAdminFor(RdbEngine rdbEngine) { // 为指定的关系型数据库引擎创建JdbcAdmin实例
    // Arrange
    RdbEngineStrategy st = RdbEngine.createRdbEngineStrategy(rdbEngine); // 根据数据库引擎类型创建对应的策略对象
    try (MockedStatic<RdbEngineFactory> mocked = mockStatic(RdbEngineFactory.class)) { // 模拟RdbEngineFactory类的静态方法
      mocked.when(() -> RdbEngineFactory.create(any(JdbcConfig.class))).thenReturn(st);
      return new JdbcAdmin(dataSource, config, virtualTableMetadataService); // 创建JdbcAdmin实例并返回
    }
  }

  private JdbcAdmin createJdbcAdminFor(RdbEngineStrategy rdbEngineStrategy) { // 使用指定的关系型数据库策略创建JdbcAdmin实例
    // Arrange
    try (MockedStatic<RdbEngineFactory> mocked = mockStatic(RdbEngineFactory.class)) { // 模拟RdbEngineFactory类的静态方法
      mocked
          .when(() -> RdbEngineFactory.create(any(JdbcConfig.class)))
          .thenReturn(rdbEngineStrategy);
      return new JdbcAdmin(dataSource, config, virtualTableMetadataService); // 创建JdbcAdmin实例并返回
    }
  }

  private JdbcAdmin createJdbcAdmin() { // 创建默认的JdbcAdmin实例（使用MySQL引擎）
    // Arrange
    RdbEngineStrategy st = RdbEngine.createRdbEngineStrategy(RdbEngine.MYSQL); // 创建MySQL引擎策略
    try (MockedStatic<RdbEngineFactory> mocked = mockStatic(RdbEngineFactory.class)) { // 模拟RdbEngineFactory类的静态方法
      mocked.when(() -> RdbEngineFactory.create(any(JdbcConfig.class))).thenReturn(st);
      return new JdbcAdmin(
          dataSource,
          config,
          tableMetadataService,
          namespaceMetadataService,
          virtualTableMetadataService);
    }
  }

  private void mockUndefinedTableError(RdbEngine rdbEngine, SQLException sqlException) { // 模拟表不存在的SQLException错误
    switch (rdbEngine) { // 根据不同的数据库引擎类型设置不同的错误码
      case MYSQL:
      case MARIADB:
        when(sqlException.getErrorCode()).thenReturn(1049);
        break;
      case POSTGRESQL:
      case YUGABYTE:
        when(sqlException.getSQLState()).thenReturn("42P01");
        break;
      case ORACLE:
        when(sqlException.getErrorCode()).thenReturn(942);
        break;
      case SQL_SERVER:
        when(sqlException.getErrorCode()).thenReturn(208);
        break;
      case SQLITE:
        when(sqlException.getErrorCode()).thenReturn(1);
        when(sqlException.getMessage()).thenReturn("no such table: ");
        break;
      case DB2:
        when(sqlException.getErrorCode()).thenReturn(-204);
        break;
      default:
        throw new AssertionError("Unsupported rdbEngine " + rdbEngine); // 抛出断言错误表示不支持的数据库引擎
    }
  }

  private ResultSet mockResultSet(SelectAllFromMetadataTableResultSetMocker.Row... rows) // 创建模拟的ResultSet对象，用于从元数据表查询所有列
      throws SQLException {
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet的mock对象
    // Everytime the ResultSet.next() method will be called, the ResultSet.getXXX methods call be
    // mocked to return the current row data
    doAnswer(new SelectAllFromMetadataTableResultSetMocker(Arrays.asList(rows))) // 设置ResultSet.next()方法的行为，返回模拟的行数据
        .when(resultSet)
        .next();
    return resultSet; // 返回配置好的mock ResultSet
  }

  private ResultSet mockResultSet(SelectFullTableNameFromMetadataTableResultSetMocker.Row... rows) // 创建模拟的ResultSet对象，用于查询完整的表名
      throws SQLException {
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet的mock对象
    // Everytime the ResultSet.next() method will be called, the ResultSet.getXXX methods call be
    // mocked to return the current row data
    doAnswer(new SelectFullTableNameFromMetadataTableResultSetMocker(Arrays.asList(rows)))
        .when(resultSet)
        .next();
    return resultSet; // 返回配置好的mock ResultSet
  }

  private ResultSet mockResultSet(SelectNamespaceNameFromNamespaceTableResultSetMocker.Row... rows) // 创建模拟的ResultSet对象，用于查询命名空间名称
      throws SQLException {
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet的mock对象
    // Everytime the ResultSet.next() method will be called, the ResultSet.getXXX methods call be
    // mocked to return the current row data
    doAnswer(new SelectNamespaceNameFromNamespaceTableResultSetMocker(Arrays.asList(rows)))
        .when(resultSet)
        .next();
    return resultSet; // 返回配置好的mock ResultSet
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_forMysql_ShouldReturnTableMetadata() // 测试MySQL数据库获取表元数据的功能
      throws SQLException, ExecutionException {
    getTableMetadata_forX_ShouldReturnTableMetadata(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC");
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_forPostgresql_ShouldReturnTableMetadata() // 测试PostgreSQL数据库获取表元数据的功能
      throws SQLException, ExecutionException {
    getTableMetadata_forX_ShouldReturnTableMetadata(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC");
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_forSqlServer_ShouldReturnTableMetadata() // 测试SQL Server数据库获取表元数据的功能
      throws SQLException, ExecutionException {
    getTableMetadata_forX_ShouldReturnTableMetadata(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC");
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_forOracle_ShouldReturnTableMetadata() // 测试Oracle数据库获取表元数据的功能
      throws SQLException, ExecutionException {
    getTableMetadata_forX_ShouldReturnTableMetadata(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC");
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_forSqlite_ShouldReturnTableMetadata() // 测试SQLite数据库获取表元数据的功能
      throws SQLException, ExecutionException {
    getTableMetadata_forX_ShouldReturnTableMetadata(
        RdbEngine.SQLITE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC");
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_forDb2_ShouldReturnTableMetadata() // 测试DB2数据库获取表元数据的功能
      throws SQLException, ExecutionException {
    getTableMetadata_forX_ShouldReturnTableMetadata(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC");
  }

  private void getTableMetadata_forX_ShouldReturnTableMetadata( // 通用测试方法：测试获取表元数据功能
      RdbEngine rdbEngine, String expectedSelectStatements) // 参数：数据库引擎类型和期望的SQL查询语句
      throws ExecutionException, SQLException {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "table"; // 测试用的表名称

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c3", DataType.BOOLEAN.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c1", DataType.TEXT.toString(), "CLUSTERING", Order.DESC.toString(), false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c4", DataType.BLOB.toString(), "CLUSTERING", Order.ASC.toString(), true),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c2", DataType.BIGINT.toString(), null, null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c5", DataType.INT.toString(), null, null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c6", DataType.DOUBLE.toString(), null, null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c7", DataType.FLOAT.toString(), null, null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c8", DataType.DATE.toString(), null, null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c9", DataType.TIME.toString(), null, null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c10", DataType.TIMESTAMP.toString(), null, null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c11", DataType.TIMESTAMPTZ.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    TableMetadata actualMetadata = admin.getTableMetadata(namespace, table); // 调用待测试的方法获取表元数据

    // Assert
    TableMetadata expectedMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c3")
            .addClusteringKey("c1", Order.DESC)
            .addClusteringKey("c4", Order.ASC)
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .addColumn("c3", DataType.BOOLEAN)
            .addColumn("c4", DataType.BLOB)
            .addColumn("c5", DataType.INT)
            .addColumn("c6", DataType.DOUBLE)
            .addColumn("c7", DataType.FLOAT)
            .addColumn("c8", DataType.DATE)
            .addColumn("c9", DataType.TIME)
            .addColumn("c10", DataType.TIMESTAMP)
            .addColumn("c11", DataType.TIMESTAMPTZ)
            .addSecondaryIndex("c4")
            .build(); // 构建对象
    assertThat(actualMetadata).isEqualTo(expectedMetadata); // 验证实际返回的元数据与期望值一致
    if (rdbEngine == RdbEngine.MYSQL || rdbEngine == RdbEngine.SQLITE) { // MySQL和SQLite不需要设置只读模式
      verify(connection, never()).setReadOnly(anyBoolean()); // 验证从未调用setReadOnly方法
    } else {
      verify(connection).setReadOnly(true); // 验证调用了setReadOnly(true)方法
    }
    verify(connection).prepareStatement(expectedSelectStatements); // 验证执行了期望的SQL语句
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_MetadataSchemaNotExistsForX_ShouldReturnNull() // 测试当元数据schema不存在时返回null
      throws SQLException, ExecutionException {
    for (RdbEngine rdbEngine : RDB_ENGINES.keySet()) { // 遍历所有支持的数据库引擎
      getTableMetadata_MetadataTableNotExistsForX_ShouldReturnNull(rdbEngine); // 对每个数据库引擎执行测试
    }
  }

  private void getTableMetadata_MetadataTableNotExistsForX_ShouldReturnNull(RdbEngine rdbEngine) // 测试元数据表不存在时返回null
      throws SQLException, ExecutionException {
    // Arrange
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    Connection connection = mock(Connection.class); // 创建Connection的mock对象
    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    SQLException sqlException = mock(SQLException.class); // 创建SQLException的mock对象
    mockUndefinedTableError(rdbEngine, sqlException); // 设置模拟的表不存在错误
    when(selectStatement.executeQuery()).thenThrow(sqlException); // 抛出表不存在异常

    // Act
    TableMetadata actual = admin.getTableMetadata("my_ns", "my_tbl"); // 调用待测试的方法

    // Assert
    assertThat(actual).isNull(); // 验证返回值为null
  }

  @Test // JUnit5测试方法注解
  public void getTableMetadata_VirtualTableExists_ShouldReturnMergedTableMetadata() // 测试当虚拟表存在时返回合并后的表元数据
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称

    when(dataSource.getConnection()).thenReturn(connection);

    // Mock tableMetadataService to return null (not a regular table)
    when(tableMetadataService.getTableMetadata(any(Connection.class), eq(namespace), eq(table))) // 设置tableMetadataService返回null（表示不是普通表）
        .thenReturn(null);

    // Mock virtualTableMetadataService to return virtual table info
    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getNamespaceName()).thenReturn(namespace);
    when(virtualTableInfo.getTableName()).thenReturn(table);
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);
    when(virtualTableInfo.getJoinType()).thenReturn(VirtualTableJoinType.INNER);

    when(virtualTableMetadataService.getVirtualTableInfo(
            any(Connection.class), eq(namespace), eq(table)))
        .thenReturn(virtualTableInfo);

    // Mock source table metadata
    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addPartitionKey("pk2")
            .addClusteringKey("ck1", Order.ASC)
            .addClusteringKey("ck2", Order.DESC)
            .addColumn("pk1", DataType.INT)
            .addColumn("pk2", DataType.TEXT)
            .addColumn("ck1", DataType.BIGINT)
            .addColumn("ck2", DataType.TEXT)
            .addColumn("col1", DataType.BOOLEAN)
            .addColumn("col2", DataType.DOUBLE)
            .addColumn("col3", DataType.BLOB)
            .addSecondaryIndex("ck1")
            .addSecondaryIndex("col1")
            .addSecondaryIndex("col2")
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addPartitionKey("pk2")
            .addClusteringKey("ck1", Order.ASC)
            .addClusteringKey("ck2", Order.DESC)
            .addColumn("pk1", DataType.INT)
            .addColumn("pk2", DataType.TEXT)
            .addColumn("ck1", DataType.BIGINT)
            .addColumn("ck2", DataType.TEXT)
            .addColumn("col4", DataType.FLOAT)
            .addColumn("col5", DataType.DATE)
            .addColumn("col6", DataType.TIMESTAMP)
            .addSecondaryIndex("ck2")
            .addSecondaryIndex("col4")
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(leftSourceNamespace), eq(leftSourceTable)))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(rightSourceNamespace), eq(rightSourceTable)))
        .thenReturn(rightSourceTableMetadata);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    TableMetadata result = admin.getTableMetadata(namespace, table); // 调用待测试的方法获取合并后的元数据

    // Assert
    assertThat(result).isNotNull(); // 验证结果不为null
    assertThat(result.getPartitionKeyNames()).containsExactly("pk1", "pk2"); // 验证分区键名称
    assertThat(result.getClusteringKeyNames()).containsExactly("ck1", "ck2"); // 验证聚类键名称
    assertThat(result.getClusteringOrder("ck1")).isEqualTo(Order.ASC); // 验证ck1的排序顺序
    assertThat(result.getClusteringOrder("ck2")).isEqualTo(Order.DESC); // 验证ck2的排序顺序
    assertThat(result.getColumnNames())
        .containsExactlyInAnyOrder(
            "pk1", "pk2", "ck1", "ck2", "col1", "col2", "col3", "col4", "col5", "col6");
    assertThat(result.getColumnDataType("pk1")).isEqualTo(DataType.INT); // 验证pk1列的数据类型
    assertThat(result.getColumnDataType("pk2")).isEqualTo(DataType.TEXT); // 验证pk2列的数据类型
    assertThat(result.getColumnDataType("ck1")).isEqualTo(DataType.BIGINT); // 验证ck1列的数据类型
    assertThat(result.getColumnDataType("ck2")).isEqualTo(DataType.TEXT); // 验证ck2列的数据类型
    assertThat(result.getColumnDataType("col1")).isEqualTo(DataType.BOOLEAN); // 验证col1列的数据类型
    assertThat(result.getColumnDataType("col2")).isEqualTo(DataType.DOUBLE); // 验证col2列的数据类型
    assertThat(result.getColumnDataType("col3")).isEqualTo(DataType.BLOB); // 验证col3列的数据类型
    assertThat(result.getColumnDataType("col4")).isEqualTo(DataType.FLOAT); // 验证col4列的数据类型
    assertThat(result.getColumnDataType("col5")).isEqualTo(DataType.DATE); // 验证col5列的数据类型
    assertThat(result.getColumnDataType("col6")).isEqualTo(DataType.TIMESTAMP); // 验证col6列的数据类型
    assertThat(result.getSecondaryIndexNames())
        .containsExactlyInAnyOrder("ck1", "ck2", "col1", "col2", "col4");
  }

  @Test // JUnit5测试方法注解
  public void createNamespace_forMysql_shouldExecuteCreateNamespaceStatement() // 测试MySQL数据库创建命名空间的功能
      throws ExecutionException, SQLException {
    createNamespace_forX_shouldExecuteCreateNamespaceStatement(
        RdbEngine.MYSQL,
        Collections.singletonList("CREATE SCHEMA `my_ns`"),
        Collections.singletonList("CREATE SCHEMA IF NOT EXISTS `" + METADATA_SCHEMA + "`"),
        "SELECT 1 FROM `" + METADATA_SCHEMA + "`.`namespaces` LIMIT 1",
        "CREATE TABLE IF NOT EXISTS `"
            + METADATA_SCHEMA
            + "`.`namespaces`(`namespace_name` VARCHAR(128), PRIMARY KEY (`namespace_name`))",
        "INSERT INTO `" + METADATA_SCHEMA + "`.`namespaces` VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void createNamespace_forPostgresql_shouldExecuteCreateNamespaceStatement() // 测试PostgreSQL数据库创建命名空间的功能
      throws ExecutionException, SQLException {
    createNamespace_forX_shouldExecuteCreateNamespaceStatement(
        RdbEngine.POSTGRESQL,
        Collections.singletonList("CREATE SCHEMA \"my_ns\""),
        Collections.singletonList("CREATE SCHEMA IF NOT EXISTS \"" + METADATA_SCHEMA + "\""),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void createNamespace_forSqlServer_shouldExecuteCreateNamespaceStatement() // 测试SQL Server数据库创建命名空间的功能
      throws ExecutionException, SQLException {
    createNamespace_forX_shouldExecuteCreateNamespaceStatement(
        RdbEngine.SQL_SERVER,
        Collections.singletonList("CREATE SCHEMA [my_ns]"),
        Collections.singletonList("CREATE SCHEMA [" + METADATA_SCHEMA + "]"),
        "SELECT TOP 1 1 FROM [" + METADATA_SCHEMA + "].[namespaces]",
        "CREATE TABLE ["
            + METADATA_SCHEMA
            + "].[namespaces]([namespace_name] VARCHAR(128), PRIMARY KEY ([namespace_name]))",
        "INSERT INTO [" + METADATA_SCHEMA + "].[namespaces] VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void createNamespace_forOracle_shouldExecuteCreateNamespaceStatement() // 测试Oracle数据库创建命名空间的功能
      throws ExecutionException, SQLException {
    createNamespace_forX_shouldExecuteCreateNamespaceStatement(
        RdbEngine.ORACLE,
        Arrays.asList(
            "CREATE USER \"my_ns\" IDENTIFIED BY \"Oracle1234!@#$\"",
            "ALTER USER \"my_ns\" quota unlimited on USERS"),
        Arrays.asList(
            "CREATE USER \"" + METADATA_SCHEMA + "\" IDENTIFIED BY \"Oracle1234!@#$\"",
            "ALTER USER \"" + METADATA_SCHEMA + "\" quota unlimited on USERS"),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" FETCH FIRST 1 ROWS ONLY",
        "CREATE TABLE \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR2(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void createNamespace_forSqlite_shouldExecuteCreateNamespaceStatement() // 测试SQLite数据库创建命名空间的功能
      throws SQLException, ExecutionException {
    createNamespace_forX_shouldExecuteCreateNamespaceStatement(
        RdbEngine.SQLITE,
        Collections.emptyList(),
        Collections.emptyList(),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "$namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "$namespaces\"(\"namespace_name\" TEXT, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "$namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void createNamespace_forDb2_shouldExecuteCreateNamespaceStatement() // 测试DB2数据库创建命名空间的功能
      throws ExecutionException, SQLException {
    createNamespace_forX_shouldExecuteCreateNamespaceStatement(
        RdbEngine.DB2,
        Collections.singletonList("CREATE SCHEMA \"my_ns\""),
        Collections.singletonList("CREATE SCHEMA \"" + METADATA_SCHEMA + "\""),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128) NOT NULL, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  private void createNamespace_forX_shouldExecuteCreateNamespaceStatement( // 通用测试方法：测试创建命名空间功能
      RdbEngine rdbEngine,
      List<String> createSchemaSqls,
      List<String> createMetadataSchemaSqls,
      String namespacesTableExistsSql,
      String createNamespacesTableSql,
      String insertNamespaceSql)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    List<Statement> mockedCreateSchemaStatements = new ArrayList<>(); // 创建模拟的Statement列表用于创建schema
    for (int i = 0; i < createSchemaSqls.size(); i++) { // 遍历创建schema的SQL语句
      mockedCreateSchemaStatements.add(mock(Statement.class)); // 为每个SQL语句创建mock的Statement
    }

    Statement mockedNamespacesTableExistsStatement = mock(Statement.class); // 创建mock的Statement用于检查命名空间表是否存在
    SQLException sqlException = mock(SQLException.class); // 创建SQLException的mock对象
    mockUndefinedTableError(rdbEngine, sqlException); // 设置模拟的表不存在错误
    when(mockedNamespacesTableExistsStatement.execute(namespacesTableExistsSql)) // 设置execute方法抛出SQLException
        .thenThrow(sqlException); // 抛出表不存在异常

    List<Statement> mockedCreateMetadataSchemaStatements = new ArrayList<>(); // 创建模拟的Statement列表用于创建元数据schema
    for (int i = 0; i < createMetadataSchemaSqls.size(); i++) {
      mockedCreateMetadataSchemaStatements.add(mock(Statement.class));
    }

    Statement mockedCreateNamespacesTableStatement = mock(Statement.class); // 创建mock的Statement用于创建命名空间表

    List<Statement> statementsMock =
        ImmutableList.<Statement>builder()
            .addAll(mockedCreateSchemaStatements) // 添加创建schema的Statement
            .addAll(mockedCreateMetadataSchemaStatements) // 添加创建元数据schema的Statement
            .add(mockedNamespacesTableExistsStatement) // 添加检查命名空间表存在的Statement
            .add(mockedCreateNamespacesTableStatement) // 添加创建命名空间表的Statement
            .build(); // 构建对象
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            statementsMock.get(0),
            statementsMock.subList(1, statementsMock.size()).toArray(new Statement[0]));

    PreparedStatement mockedInsertNamespaceStatement1 = mock(PreparedStatement.class); // 创建mock的PreparedStatement用于插入元数据schema
    PreparedStatement mockedInsertNamespaceStatement2 = mock(PreparedStatement.class); // 创建mock的PreparedStatement用于插入命名空间
    when(connection.prepareStatement(insertNamespaceSql)) // 设置prepareStatement返回模拟的PreparedStatement
        .thenReturn(mockedInsertNamespaceStatement1, mockedInsertNamespaceStatement2); // 依次返回两个PreparedStatement

    when(dataSource.getConnection()).thenReturn(connection);

    // Act
    admin.createNamespace(namespace); // 调用待测试的方法创建命名空间

    // Assert
    for (int i = 0; i < createSchemaSqls.size(); i++) { // 遍历创建schema的SQL语句
      verify(mockedCreateSchemaStatements.get(i)).execute(createSchemaSqls.get(i)); // 验证执行了对应的SQL语句
    }
    for (int i = 0; i < createMetadataSchemaSqls.size(); i++) {
      verify(mockedCreateMetadataSchemaStatements.get(i)).execute(createMetadataSchemaSqls.get(i)); // 验证执行了对应的SQL语句
    }
    verify(mockedNamespacesTableExistsStatement).execute(namespacesTableExistsSql); // 验证执行了检查命名空间表存在的SQL
    verify(mockedCreateNamespacesTableStatement).execute(createNamespacesTableSql); // 验证执行了创建命名空间表的SQL
    verify(mockedInsertNamespaceStatement1).setString(1, METADATA_SCHEMA); // 验证设置了元数据schema名称
    verify(mockedInsertNamespaceStatement2).setString(1, namespace); // 验证设置了命名空间名称
    verify(mockedInsertNamespaceStatement1).execute(); // 验证执行了插入元数据schema的SQL
    verify(mockedInsertNamespaceStatement2).execute(); // 验证执行了插入命名空间的SQL
  }

  @Test // JUnit5测试方法注解
  public void createNamespace_ForSqlite_withInvalidNamespaceName_ShouldThrowExecutionException() { // 测试SQLite数据库使用无效命名空间名称时抛出异常
    // Arrange
    String namespace = "my$ns"; // contains namespace separator

    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.SQLITE);

    // Act
    // Assert
    assertThatThrownBy(() -> admin.createNamespace(namespace)) // 调用待测试的方法创建命名空间
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_ForSqlite_withInvalidTableName_ShouldThrowExecutionException() { // 测试SQLite数据库使用无效表名时抛出异常
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo$table"; // contains namespace separator
    TableMetadata metadata =
        TableMetadata.newBuilder().addPartitionKey("c1").addColumn("c1", DataType.TEXT).build(); // 构建对象

    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.SQLITE);

    // Act
    // Assert
    assertThatThrownBy(
            () ->
                admin.createTableInternal(
                    mock(Connection.class), namespace, table, metadata, false))
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_ForMysql_ShouldCreateTableAndIndexes() throws SQLException {
    createTableInternal_ForX_CreateTableAndIndexes(
        RdbEngine.MYSQL,
        "CREATE TABLE `my_ns`.`foo_table`(`c3` BOOLEAN,`c1` VARCHAR(128),`c5` INT,`c2` BIGINT,`c4` LONGBLOB,`c6` DOUBLE,`c7` REAL,`c8` DATE,`c9` TIME(6),`c10` DATETIME(3),`c11` DATETIME(3), PRIMARY KEY (`c3` ASC,`c1` DESC,`c5` ASC))",
        "CREATE INDEX `index_my_ns_foo_table_c5` ON `my_ns`.`foo_table` (`c5`)",
        "CREATE INDEX `index_my_ns_foo_table_c1` ON `my_ns`.`foo_table` (`c1`)");
  }

  @Test // JUnit5测试方法注解
  public void
      createTableInternal_ForMysqlWithModifiedKeyColumnSize_ShouldCreateTableAndIndexesWithModifiedKeyColumnSize()
          throws SQLException {
    when(config.getMysqlVariableKeyColumnSize()).thenReturn(64);
    createTableInternal_ForX_CreateTableAndIndexes(
        new RdbEngineMysql(config),
        "CREATE TABLE `my_ns`.`foo_table`(`c3` BOOLEAN,`c1` VARCHAR(64),`c5` INT,`c2` BIGINT,`c4` LONGBLOB,`c6` DOUBLE,`c7` REAL,`c8` DATE,`c9` TIME(6),`c10` DATETIME(3),`c11` DATETIME(3), PRIMARY KEY (`c3` ASC,`c1` DESC,`c5` ASC))",
        "CREATE INDEX `index_my_ns_foo_table_c5` ON `my_ns`.`foo_table` (`c5`)",
        "CREATE INDEX `index_my_ns_foo_table_c1` ON `my_ns`.`foo_table` (`c1`)");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_ForPostgresql_ShouldCreateTableAndIndexes() throws SQLException {
    createTableInternal_ForX_CreateTableAndIndexes(
        RdbEngine.POSTGRESQL,
        "CREATE TABLE \"my_ns\".\"foo_table\"(\"c3\" BOOLEAN,\"c1\" VARCHAR(10485760),\"c5\" INT,\"c2\" BIGINT,\"c4\" BYTEA,\"c6\" DOUBLE PRECISION,\"c7\" REAL,\"c8\" DATE,\"c9\" TIME,\"c10\" TIMESTAMP,\"c11\" TIMESTAMP WITH TIME ZONE, PRIMARY KEY (\"c3\",\"c1\",\"c5\"))",
        "CREATE UNIQUE INDEX \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX \"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX \"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_ForSqlServer_ShouldCreateTableAndIndexes() throws SQLException {
    createTableInternal_ForX_CreateTableAndIndexes(
        RdbEngine.SQL_SERVER,
        "CREATE TABLE [my_ns].[foo_table]([c3] BIT,[c1] VARCHAR(8000),[c5] INT,[c2] BIGINT,[c4] VARBINARY(8000),[c6] FLOAT,[c7] FLOAT(24),[c8] DATE,[c9] TIME(6),[c10] DATETIME2(3),[c11] DATETIMEOFFSET(3), PRIMARY KEY ([c3] ASC,[c1] DESC,[c5] ASC))",
        "CREATE INDEX [index_my_ns_foo_table_c5] ON [my_ns].[foo_table] ([c5])",
        "CREATE INDEX [index_my_ns_foo_table_c1] ON [my_ns].[foo_table] ([c1])");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_ForOracle_ShouldCreateTableAndIndexes() throws SQLException {
    createTableInternal_ForX_CreateTableAndIndexes(
        RdbEngine.ORACLE,
        "CREATE TABLE \"my_ns\".\"foo_table\"(\"c3\" NUMBER(1),\"c1\" VARCHAR2(128),\"c5\" NUMBER(10),\"c2\" NUMBER(16),\"c4\" BLOB,\"c6\" BINARY_DOUBLE,\"c7\" BINARY_FLOAT,\"c8\" DATE,\"c9\" TIMESTAMP(6),\"c10\" TIMESTAMP(3),\"c11\" TIMESTAMP(3) WITH TIME ZONE, PRIMARY KEY (\"c3\",\"c1\",\"c5\")) ROWDEPENDENCIES",
        "ALTER TABLE \"my_ns\".\"foo_table\" INITRANS 3 MAXTRANS 255",
        "CREATE UNIQUE INDEX \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void
      createTableInternal_ForOracleWithModifiedKeyColumnSize_ShouldCreateTableAndIndexesWithModifiedKeyColumnSize()
          throws SQLException {
    when(config.getOracleVariableKeyColumnSize()).thenReturn(64);
    createTableInternal_ForX_CreateTableAndIndexes(
        new RdbEngineOracle(config),
        "CREATE TABLE \"my_ns\".\"foo_table\"(\"c3\" NUMBER(1),\"c1\" VARCHAR2(64),\"c5\" NUMBER(10),\"c2\" NUMBER(16),\"c4\" BLOB,\"c6\" BINARY_DOUBLE,\"c7\" BINARY_FLOAT,\"c8\" DATE,\"c9\" TIMESTAMP(6),\"c10\" TIMESTAMP(3),\"c11\" TIMESTAMP(3) WITH TIME ZONE, PRIMARY KEY (\"c3\",\"c1\",\"c5\")) ROWDEPENDENCIES",
        "ALTER TABLE \"my_ns\".\"foo_table\" INITRANS 3 MAXTRANS 255",
        "CREATE UNIQUE INDEX \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_ForSqlite_ShouldCreateTableAndIndexes() throws SQLException {
    createTableInternal_ForX_CreateTableAndIndexes(
        RdbEngine.SQLITE,
        "CREATE TABLE \"my_ns$foo_table\"(\"c3\" BOOLEAN,\"c1\" TEXT,\"c5\" INT,\"c2\" BIGINT,\"c4\" BLOB,\"c6\" DOUBLE,\"c7\" FLOAT,\"c8\" INT,\"c9\" BIGINT,\"c10\" BIGINT,\"c11\" BIGINT, PRIMARY KEY (\"c3\",\"c1\",\"c5\"))",
        "CREATE INDEX \"index_my_ns_foo_table_c5\" ON \"my_ns$foo_table\" (\"c5\")",
        "CREATE INDEX \"index_my_ns_foo_table_c1\" ON \"my_ns$foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_ForDb2_ShouldCreateTableAndIndexes() throws SQLException {
    when(config.getDb2VariableKeyColumnSize()).thenReturn(64);
    createTableInternal_ForX_CreateTableAndIndexes(
        new RdbEngineDb2(config),
        "CREATE TABLE \"my_ns\".\"foo_table\"(\"c3\" BOOLEAN NOT NULL,\"c1\" VARCHAR(64) NOT NULL,\"c5\" INT NOT NULL,\"c2\" BIGINT,\"c4\" BLOB(2G),\"c6\" DOUBLE,\"c7\" REAL,\"c8\" DATE,\"c9\" TIMESTAMP(6),\"c10\" TIMESTAMP(3),\"c11\" TIMESTAMP(3), PRIMARY KEY (\"c3\",\"c1\",\"c5\"))",
        "CREATE UNIQUE INDEX \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void
      createTableInternal_ForDb2WithModifiedKeyColumnSize_ShouldCreateTableAndIndexesWithModifiedKeyColumnSize()
          throws SQLException {
    createTableInternal_ForX_CreateTableAndIndexes(
        RdbEngine.DB2,
        "CREATE TABLE \"my_ns\".\"foo_table\"(\"c3\" BOOLEAN NOT NULL,\"c1\" VARCHAR(128) NOT NULL,\"c5\" INT NOT NULL,\"c2\" BIGINT,\"c4\" BLOB(2G),\"c6\" DOUBLE,\"c7\" REAL,\"c8\" DATE,\"c9\" TIMESTAMP(6),\"c10\" TIMESTAMP(3),\"c11\" TIMESTAMP(3), PRIMARY KEY (\"c3\",\"c1\",\"c5\"))",
        "CREATE UNIQUE INDEX \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  private void createTableInternal_ForX_CreateTableAndIndexes(
      RdbEngine rdbEngine, String... expectedSqlStatements) throws SQLException {
    RdbEngineStrategy rdbEngineStrategy = RdbEngine.createRdbEngineStrategy(rdbEngine); // 根据数据库引擎类型创建对应的策略对象
    createTableInternal_ForX_CreateTableAndIndexes(rdbEngineStrategy, expectedSqlStatements);
  }

  private void createTableInternal_ForX_CreateTableAndIndexes(
      RdbEngineStrategy rdbEngineStrategy, String... expectedSqlStatements) throws SQLException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c3")
            .addClusteringKey("c1", Order.DESC)
            .addClusteringKey("c5", Order.ASC)
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .addColumn("c3", DataType.BOOLEAN)
            .addColumn("c4", DataType.BLOB)
            .addColumn("c5", DataType.INT)
            .addColumn("c6", DataType.DOUBLE)
            .addColumn("c7", DataType.FLOAT)
            .addColumn("c8", DataType.DATE)
            .addColumn("c9", DataType.TIME)
            .addColumn("c10", DataType.TIMESTAMP)
            .addColumn("c11", DataType.TIMESTAMPTZ)
            .addSecondaryIndex("c1")
            .addSecondaryIndex("c5")
            .build(); // 构建对象

    List<Statement> mockedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      mockedStatements.add(mock(Statement.class));
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            mockedStatements.get(0),
            mockedStatements.subList(1, mockedStatements.size()).toArray(new Statement[0]));
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngineStrategy);

    // Act
    admin.createTableInternal(connection, namespace, table, metadata, false);

    // Assert
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(mockedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_IfNotExistsForMysql_ShouldCreateTableAndIndexesIfNotExists()
      throws SQLException {
    createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
        RdbEngine.MYSQL,
        "CREATE TABLE IF NOT EXISTS `my_ns`.`foo_table`(`c3` BOOLEAN,`c1` VARCHAR(128),`c5` INT,`c2` BIGINT,`c4` LONGBLOB,`c6` DOUBLE,`c7` REAL,`c8` DATE,`c9` TIME(6),`c10` DATETIME(3),`c11` DATETIME(3), PRIMARY KEY (`c3` ASC,`c1` DESC,`c5` ASC))",
        "CREATE INDEX `index_my_ns_foo_table_c5` ON `my_ns`.`foo_table` (`c5`)",
        "CREATE INDEX `index_my_ns_foo_table_c1` ON `my_ns`.`foo_table` (`c1`)");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_IfNotExistsForPostgresql_ShouldCreateTableAndIndexesIfNotExists()
      throws SQLException {
    createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
        RdbEngine.POSTGRESQL,
        "CREATE TABLE IF NOT EXISTS \"my_ns\".\"foo_table\"(\"c3\" BOOLEAN,\"c1\" VARCHAR(10485760),\"c5\" INT,\"c2\" BIGINT,\"c4\" BYTEA,\"c6\" DOUBLE PRECISION,\"c7\" REAL,\"c8\" DATE,\"c9\" TIME,\"c10\" TIMESTAMP,\"c11\" TIMESTAMP WITH TIME ZONE, PRIMARY KEY (\"c3\",\"c1\",\"c5\"))",
        "CREATE UNIQUE INDEX IF NOT EXISTS \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX IF NOT EXISTS \"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX IF NOT EXISTS \"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_IfNotExistsForSqlServer_ShouldCreateTableAndIndexesIfNotExists()
      throws SQLException {
    createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
        RdbEngine.SQL_SERVER,
        "CREATE TABLE [my_ns].[foo_table]([c3] BIT,[c1] VARCHAR(8000),[c5] INT,[c2] BIGINT,[c4] VARBINARY(8000),[c6] FLOAT,[c7] FLOAT(24),[c8] DATE,[c9] TIME(6),[c10] DATETIME2(3),[c11] DATETIMEOFFSET(3), PRIMARY KEY ([c3] ASC,[c1] DESC,[c5] ASC))",
        "CREATE INDEX [index_my_ns_foo_table_c5] ON [my_ns].[foo_table] ([c5])",
        "CREATE INDEX [index_my_ns_foo_table_c1] ON [my_ns].[foo_table] ([c1])");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_IfNotExistsForOracle_ShouldCreateTableAndIndexesIfNotExists()
      throws SQLException {
    createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
        RdbEngine.ORACLE,
        "CREATE TABLE \"my_ns\".\"foo_table\"(\"c3\" NUMBER(1),\"c1\" VARCHAR2(128),\"c5\" NUMBER(10),\"c2\" NUMBER(16),\"c4\" BLOB,\"c6\" BINARY_DOUBLE,\"c7\" BINARY_FLOAT,\"c8\" DATE,\"c9\" TIMESTAMP(6),\"c10\" TIMESTAMP(3),\"c11\" TIMESTAMP(3) WITH TIME ZONE, PRIMARY KEY (\"c3\",\"c1\",\"c5\")) ROWDEPENDENCIES",
        "ALTER TABLE \"my_ns\".\"foo_table\" INITRANS 3 MAXTRANS 255",
        "CREATE UNIQUE INDEX \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_IfNotExistsForSqlite_ShouldCreateTableAndIndexesIfNotExists()
      throws SQLException {
    createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
        RdbEngine.SQLITE,
        "CREATE TABLE IF NOT EXISTS \"my_ns$foo_table\"(\"c3\" BOOLEAN,\"c1\" TEXT,\"c5\" INT,\"c2\" BIGINT,\"c4\" BLOB,\"c6\" DOUBLE,\"c7\" FLOAT,\"c8\" INT,\"c9\" BIGINT,\"c10\" BIGINT,\"c11\" BIGINT, PRIMARY KEY (\"c3\",\"c1\",\"c5\"))",
        "CREATE INDEX IF NOT EXISTS \"index_my_ns_foo_table_c5\" ON \"my_ns$foo_table\" (\"c5\")",
        "CREATE INDEX IF NOT EXISTS \"index_my_ns_foo_table_c1\" ON \"my_ns$foo_table\" (\"c1\")");
  }

  @Test // JUnit5测试方法注解
  public void createTableInternal_IfNotExistsForDb2_ShouldCreateTableAndIndexesIfNotExists()
      throws SQLException {
    createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
        RdbEngine.DB2,
        "CREATE TABLE IF NOT EXISTS \"my_ns\".\"foo_table\"(\"c3\" BOOLEAN NOT NULL,\"c1\" VARCHAR(128) NOT NULL,\"c5\" INT NOT NULL,\"c2\" BIGINT,\"c4\" BLOB(2G),\"c6\" DOUBLE,\"c7\" REAL,\"c8\" DATE,\"c9\" TIMESTAMP(6),\"c10\" TIMESTAMP(3),\"c11\" TIMESTAMP(3), PRIMARY KEY (\"c3\",\"c1\",\"c5\"))",
        "CREATE UNIQUE INDEX \"my_ns.foo_table_clustering_order_idx\" ON \"my_ns\".\"foo_table\" (\"c3\" ASC,\"c1\" DESC,\"c5\" ASC)",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c5\" ON \"my_ns\".\"foo_table\" (\"c5\")",
        "CREATE INDEX \"my_ns\".\"index_my_ns_foo_table_c1\" ON \"my_ns\".\"foo_table\" (\"c1\")");
  }

  private void createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
      RdbEngine rdbEngine, String... expectedSqlStatements) throws SQLException {
    RdbEngineStrategy strategy = RdbEngine.createRdbEngineStrategy(rdbEngine); // 根据数据库引擎类型创建对应的策略对象
    createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
        strategy, expectedSqlStatements);
  }

  private void createTableInternal_IfNotExistsForX_createTableAndIndexesIfNotExists(
      RdbEngineStrategy rdbEngineStrategy, String... expectedSqlStatements) throws SQLException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c3")
            .addClusteringKey("c1", Order.DESC)
            .addClusteringKey("c5", Order.ASC)
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .addColumn("c3", DataType.BOOLEAN)
            .addColumn("c4", DataType.BLOB)
            .addColumn("c5", DataType.INT)
            .addColumn("c6", DataType.DOUBLE)
            .addColumn("c7", DataType.FLOAT)
            .addColumn("c8", DataType.DATE)
            .addColumn("c9", DataType.TIME)
            .addColumn("c10", DataType.TIMESTAMP)
            .addColumn("c11", DataType.TIMESTAMPTZ)
            .addSecondaryIndex("c1")
            .addSecondaryIndex("c5")
            .build(); // 构建对象

    List<Statement> mockedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      mockedStatements.add(mock(Statement.class));
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            mockedStatements.get(0),
            mockedStatements.subList(1, mockedStatements.size()).toArray(new Statement[0]));
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngineStrategy);

    // Act
    admin.createTableInternal(connection, namespace, table, metadata, true);

    // Assert
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(mockedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_OverwriteMetadataForMysql_ShouldWorkProperly() throws Exception {
    addTableMetadata_overwriteMetadataForX_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "DELETE FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name` = 'my_ns.foo_table'",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_OverwriteMetadataForPostgresql_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_overwriteMetadataForX_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_OverwriteMetadataForSqlServer_ShouldWorkProperly() throws Exception {
    addTableMetadata_overwriteMetadataForX_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "DELETE FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name] = 'my_ns.foo_table'",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_OverwriteMetadataForOracle_ShouldWorkProperly() throws Exception {
    addTableMetadata_overwriteMetadataForX_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_OverwriteMetadataForSqlite_ShouldWorkProperly() throws Exception {
    addTableMetadata_overwriteMetadataForX_ShouldWorkProperly(
        RdbEngine.SQLITE,
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,FALSE,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,FALSE,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_OverwriteMetadataForDb2_ShouldWorkProperly() throws Exception {
    addTableMetadata_overwriteMetadataForX_ShouldWorkProperly(
        RdbEngine.DB2,
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,2)");
  }

  private void addTableMetadata_overwriteMetadataForX_ShouldWorkProperly(
      RdbEngine rdbEngine, String... expectedSqlStatements) throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c1")
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .build(); // 构建对象

    List<Statement> mockedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      mockedStatements.add(mock(Statement.class));
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            mockedStatements.get(0),
            mockedStatements.subList(1, mockedStatements.size()).toArray(new Statement[0]));
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.addTableMetadata(connection, namespace, table, metadata, false, true);

    // Assert
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(mockedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndOverwriteMetadataForMysql_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForXAndOverwriteMetadata_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "CREATE TABLE IF NOT EXISTS `"
            + METADATA_SCHEMA
            + "`.`metadata`("
            + "`full_table_name` VARCHAR(128),"
            + "`column_name` VARCHAR(128),"
            + "`data_type` VARCHAR(20) NOT NULL,"
            + "`key_type` VARCHAR(20),"
            + "`clustering_order` VARCHAR(10),"
            + "`indexed` BOOLEAN NOT NULL,"
            + "`ordinal_position` INTEGER NOT NULL,"
            + "PRIMARY KEY (`full_table_name`, `column_name`))",
        "DELETE FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name` = 'my_ns.foo_table'",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndOverwriteMetadataForPostgresql_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForXAndOverwriteMetadata_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"metadata\"("
            + "\"full_table_name\" VARCHAR(128),"
            + "\"column_name\" VARCHAR(128),"
            + "\"data_type\" VARCHAR(20) NOT NULL,"
            + "\"key_type\" VARCHAR(20),"
            + "\"clustering_order\" VARCHAR(10),"
            + "\"indexed\" BOOLEAN NOT NULL,"
            + "\"ordinal_position\" INTEGER NOT NULL,"
            + "PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndOverwriteMetadataForSqlServer_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForXAndOverwriteMetadata_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "CREATE TABLE ["
            + METADATA_SCHEMA
            + "].[metadata]("
            + "[full_table_name] VARCHAR(128),"
            + "[column_name] VARCHAR(128),"
            + "[data_type] VARCHAR(20) NOT NULL,"
            + "[key_type] VARCHAR(20),"
            + "[clustering_order] VARCHAR(10),"
            + "[indexed] BIT NOT NULL,"
            + "[ordinal_position] INTEGER NOT NULL,"
            + "PRIMARY KEY ([full_table_name], [column_name]))",
        "DELETE FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name] = 'my_ns.foo_table'",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndOverwriteMetadataForOracle_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForXAndOverwriteMetadata_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "CREATE TABLE \""
            + METADATA_SCHEMA
            + "\".\"metadata\"(\"full_table_name\" VARCHAR2(128),\"column_name\" VARCHAR2(128),\"data_type\" VARCHAR2(20) NOT NULL,\"key_type\" VARCHAR2(20),\"clustering_order\" VARCHAR2(10),\"indexed\" NUMBER(1) NOT NULL,\"ordinal_position\" INTEGER NOT NULL,PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndOverwriteMetadataForSqlite_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForXAndOverwriteMetadata_ShouldWorkProperly(
        RdbEngine.SQLITE,
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "$metadata\"("
            + "\"full_table_name\" TEXT,"
            + "\"column_name\" TEXT,"
            + "\"data_type\" TEXT NOT NULL,"
            + "\"key_type\" TEXT,"
            + "\"clustering_order\" TEXT,"
            + "\"indexed\" BOOLEAN NOT NULL,"
            + "\"ordinal_position\" INTEGER NOT NULL,"
            + "PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,FALSE,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,FALSE,2)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndOverwriteMetadataForDb2_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForXAndOverwriteMetadata_ShouldWorkProperly(
        RdbEngine.DB2,
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"metadata\"("
            + "\"full_table_name\" VARCHAR(128) NOT NULL,"
            + "\"column_name\" VARCHAR(128) NOT NULL,"
            + "\"data_type\" VARCHAR(20) NOT NULL,"
            + "\"key_type\" VARCHAR(20),"
            + "\"clustering_order\" VARCHAR(10),"
            + "\"indexed\" BOOLEAN NOT NULL,"
            + "\"ordinal_position\" INTEGER NOT NULL,"
            + "PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,2)");
  }

  private void
      addTableMetadata_createMetadataTableIfNotExistsForXAndOverwriteMetadata_ShouldWorkProperly(
          RdbEngine rdbEngine, String... expectedSqlStatements) throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c1")
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .build(); // 构建对象

    List<Statement> mockedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      mockedStatements.add(mock(Statement.class));
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            mockedStatements.get(0),
            mockedStatements.subList(1, mockedStatements.size()).toArray(new Statement[0]));
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.addTableMetadata(connection, namespace, table, metadata, true, true);

    // Assert
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(mockedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndDoNotOverwriteMetadataForMysql_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForX_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "CREATE TABLE IF NOT EXISTS `"
            + METADATA_SCHEMA
            + "`.`metadata`("
            + "`full_table_name` VARCHAR(128),"
            + "`column_name` VARCHAR(128),"
            + "`data_type` VARCHAR(20) NOT NULL,"
            + "`key_type` VARCHAR(20),"
            + "`clustering_order` VARCHAR(10),"
            + "`indexed` BOOLEAN NOT NULL,"
            + "`ordinal_position` INTEGER NOT NULL,"
            + "PRIMARY KEY (`full_table_name`, `column_name`))",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c3','BOOLEAN','PARTITION',NULL,false,1)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c1','TEXT','CLUSTERING','DESC',true,2)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c4','BLOB','CLUSTERING','ASC',true,3)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,4)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c5','INT',NULL,NULL,false,5)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c6','DOUBLE',NULL,NULL,false,6)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('my_ns.foo_table','c7','FLOAT',NULL,NULL,false,7)",
        "INSERT INTO `scalardb`.`metadata` VALUES ('my_ns.foo_table','c8','DATE',NULL,NULL,false,8)",
        "INSERT INTO `scalardb`.`metadata` VALUES ('my_ns.foo_table','c9','TIME',NULL,NULL,false,9)",
        "INSERT INTO `scalardb`.`metadata` VALUES ('my_ns.foo_table','c10','TIMESTAMP',NULL,NULL,false,10)",
        "INSERT INTO `scalardb`.`metadata` VALUES ('my_ns.foo_table','c11','TIMESTAMPTZ',NULL,NULL,false,11)");
  }

  @Test // JUnit5测试方法注解
  public void
      addTableMetadata_ifNotExistsAndDoNotOverwriteMetadataForPostgresql_ShouldWorkProperly()
          throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForX_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"metadata\"("
            + "\"full_table_name\" VARCHAR(128),"
            + "\"column_name\" VARCHAR(128),"
            + "\"data_type\" VARCHAR(20) NOT NULL,"
            + "\"key_type\" VARCHAR(20),"
            + "\"clustering_order\" VARCHAR(10),"
            + "\"indexed\" BOOLEAN NOT NULL,"
            + "\"ordinal_position\" INTEGER NOT NULL,"
            + "PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c3','BOOLEAN','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','CLUSTERING','DESC',true,2)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c4','BLOB','CLUSTERING','ASC',true,3)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,4)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c5','INT',NULL,NULL,false,5)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c6','DOUBLE',NULL,NULL,false,6)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c7','FLOAT',NULL,NULL,false,7)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c8','DATE',NULL,NULL,false,8)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c9','TIME',NULL,NULL,false,9)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c10','TIMESTAMP',NULL,NULL,false,10)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c11','TIMESTAMPTZ',NULL,NULL,false,11)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndDoNotOverwriteMetadataForSqlServer_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForX_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "CREATE TABLE ["
            + METADATA_SCHEMA
            + "].[metadata]("
            + "[full_table_name] VARCHAR(128),"
            + "[column_name] VARCHAR(128),"
            + "[data_type] VARCHAR(20) NOT NULL,"
            + "[key_type] VARCHAR(20),"
            + "[clustering_order] VARCHAR(10),"
            + "[indexed] BIT NOT NULL,"
            + "[ordinal_position] INTEGER NOT NULL,"
            + "PRIMARY KEY ([full_table_name], [column_name]))",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c3','BOOLEAN','PARTITION',NULL,0,1)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c1','TEXT','CLUSTERING','DESC',1,2)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c4','BLOB','CLUSTERING','ASC',1,3)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,0,4)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c5','INT',NULL,NULL,0,5)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c6','DOUBLE',NULL,NULL,0,6)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('my_ns.foo_table','c7','FLOAT',NULL,NULL,0,7)",
        "INSERT INTO [scalardb].[metadata] VALUES ('my_ns.foo_table','c8','DATE',NULL,NULL,0,8)",
        "INSERT INTO [scalardb].[metadata] VALUES ('my_ns.foo_table','c9','TIME',NULL,NULL,0,9)",
        "INSERT INTO [scalardb].[metadata] VALUES ('my_ns.foo_table','c10','TIMESTAMP',NULL,NULL,0,10)",
        "INSERT INTO [scalardb].[metadata] VALUES ('my_ns.foo_table','c11','TIMESTAMPTZ',NULL,NULL,0,11)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndDoNotOverwriteMetadataForOracle_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForX_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "CREATE TABLE \""
            + METADATA_SCHEMA
            + "\".\"metadata\"(\"full_table_name\" VARCHAR2(128),\"column_name\" VARCHAR2(128),\"data_type\" VARCHAR2(20) NOT NULL,\"key_type\" VARCHAR2(20),\"clustering_order\" VARCHAR2(10),\"indexed\" NUMBER(1) NOT NULL,\"ordinal_position\" INTEGER NOT NULL,PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c3','BOOLEAN','PARTITION',NULL,0,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','CLUSTERING','DESC',1,2)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c4','BLOB','CLUSTERING','ASC',1,3)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,0,4)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c5','INT',NULL,NULL,0,5)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c6','DOUBLE',NULL,NULL,0,6)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c7','FLOAT',NULL,NULL,0,7)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c8','DATE',NULL,NULL,0,8)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c9','TIME',NULL,NULL,0,9)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c10','TIMESTAMP',NULL,NULL,0,10)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c11','TIMESTAMPTZ',NULL,NULL,0,11)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndDoNotOverwriteMetadataForSqlite_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForX_ShouldWorkProperly(
        RdbEngine.SQLITE,
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "$metadata\"("
            + "\"full_table_name\" TEXT,"
            + "\"column_name\" TEXT,"
            + "\"data_type\" TEXT NOT NULL,"
            + "\"key_type\" TEXT,"
            + "\"clustering_order\" TEXT,"
            + "\"indexed\" BOOLEAN NOT NULL,"
            + "\"ordinal_position\" INTEGER NOT NULL,"
            + "PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c3','BOOLEAN','PARTITION',NULL,FALSE,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c1','TEXT','CLUSTERING','DESC',TRUE,2)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c4','BLOB','CLUSTERING','ASC',TRUE,3)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,FALSE,4)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c5','INT',NULL,NULL,FALSE,5)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c6','DOUBLE',NULL,NULL,FALSE,6)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('my_ns.foo_table','c7','FLOAT',NULL,NULL,FALSE,7)",
        "INSERT INTO \"scalardb$metadata\" VALUES ('my_ns.foo_table','c8','DATE',NULL,NULL,FALSE,8)",
        "INSERT INTO \"scalardb$metadata\" VALUES ('my_ns.foo_table','c9','TIME',NULL,NULL,FALSE,9)",
        "INSERT INTO \"scalardb$metadata\" VALUES ('my_ns.foo_table','c10','TIMESTAMP',NULL,NULL,FALSE,10)",
        "INSERT INTO \"scalardb$metadata\" VALUES ('my_ns.foo_table','c11','TIMESTAMPTZ',NULL,NULL,FALSE,11)");
  }

  @Test // JUnit5测试方法注解
  public void addTableMetadata_ifNotExistsAndDoNotOverwriteMetadataForDb2_ShouldWorkProperly()
      throws Exception {
    addTableMetadata_createMetadataTableIfNotExistsForX_ShouldWorkProperly(
        RdbEngine.DB2,
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"metadata\"("
            + "\"full_table_name\" VARCHAR(128) NOT NULL,"
            + "\"column_name\" VARCHAR(128) NOT NULL,"
            + "\"data_type\" VARCHAR(20) NOT NULL,"
            + "\"key_type\" VARCHAR(20),"
            + "\"clustering_order\" VARCHAR(10),"
            + "\"indexed\" BOOLEAN NOT NULL,"
            + "\"ordinal_position\" INTEGER NOT NULL,"
            + "PRIMARY KEY (\"full_table_name\", \"column_name\"))",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c3','BOOLEAN','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c1','TEXT','CLUSTERING','DESC',true,2)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c4','BLOB','CLUSTERING','ASC',true,3)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c2','BIGINT',NULL,NULL,false,4)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c5','INT',NULL,NULL,false,5)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c6','DOUBLE',NULL,NULL,false,6)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('my_ns.foo_table','c7','FLOAT',NULL,NULL,false,7)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c8','DATE',NULL,NULL,false,8)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c9','TIME',NULL,NULL,false,9)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c10','TIMESTAMP',NULL,NULL,false,10)",
        "INSERT INTO \"scalardb\".\"metadata\" VALUES ('my_ns.foo_table','c11','TIMESTAMPTZ',NULL,NULL,false,11)");
  }

  private void addTableMetadata_createMetadataTableIfNotExistsForX_ShouldWorkProperly(
      RdbEngine rdbEngine, String... expectedSqlStatements) throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c3")
            .addClusteringKey("c1", Order.DESC)
            .addClusteringKey("c4", Order.ASC)
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .addColumn("c3", DataType.BOOLEAN)
            .addColumn("c4", DataType.BLOB)
            .addColumn("c5", DataType.INT)
            .addColumn("c6", DataType.DOUBLE)
            .addColumn("c7", DataType.FLOAT)
            .addColumn("c8", DataType.DATE)
            .addColumn("c9", DataType.TIME)
            .addColumn("c10", DataType.TIMESTAMP)
            .addColumn("c11", DataType.TIMESTAMPTZ)
            .addSecondaryIndex("c1")
            .addSecondaryIndex("c4")
            .build(); // 构建对象

    List<Statement> mockedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      mockedStatements.add(mock(Statement.class));
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            mockedStatements.get(0),
            mockedStatements.subList(1, mockedStatements.size()).toArray(new Statement[0]));
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.addTableMetadata(connection, namespace, table, metadata, true, false);

    // Assert
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(mockedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(RdbEngine.class)
  public void createTable_ShouldCallCreateTableAndAddTableMetadataCorrectly(RdbEngine rdbEngine)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c3")
            .addClusteringKey("c1", Order.DESC)
            .addClusteringKey("c5", Order.ASC)
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .addColumn("c3", DataType.BOOLEAN)
            .addColumn("c4", DataType.BLOB)
            .addColumn("c5", DataType.INT)
            .addColumn("c6", DataType.DOUBLE)
            .addColumn("c7", DataType.FLOAT)
            .addColumn("c8", DataType.DATE)
            .addColumn("c9", DataType.TIME)
            .addColumn("c10", DataType.TIMESTAMP)
            .addColumn("c11", DataType.TIMESTAMPTZ)
            .addSecondaryIndex("c1")
            .addSecondaryIndex("c5")
            .build(); // 构建对象
    when(connection.createStatement()).thenReturn(mock(Statement.class)); // 设置createStatement返回模拟的Statement
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin adminSpy = spy(createJdbcAdminFor(rdbEngine));

    // Act
    adminSpy.createTable(namespace, table, metadata, Collections.emptyMap());

    // Assert
    verify(adminSpy).createTableInternal(connection, namespace, table, metadata, false);
    verify(adminSpy).addTableMetadata(connection, namespace, table, metadata, true, false);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(RdbEngine.class)
  public void repairTable_ShouldCallCreateTableAndAddTableMetadataCorrectly(RdbEngine rdbEngine)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c3")
            .addClusteringKey("c1", Order.DESC)
            .addClusteringKey("c5", Order.ASC)
            .addColumn("c1", DataType.TEXT)
            .addColumn("c2", DataType.BIGINT)
            .addColumn("c3", DataType.BOOLEAN)
            .addColumn("c4", DataType.BLOB)
            .addColumn("c5", DataType.INT)
            .addColumn("c6", DataType.DOUBLE)
            .addColumn("c7", DataType.FLOAT)
            .addColumn("c8", DataType.DATE)
            .addColumn("c9", DataType.TIME)
            .addColumn("c10", DataType.TIMESTAMP)
            .addColumn("c11", DataType.TIMESTAMPTZ)
            .addSecondaryIndex("c1")
            .addSecondaryIndex("c5")
            .build(); // 构建对象
    when(connection.createStatement()).thenReturn(mock(Statement.class)); // 设置createStatement返回模拟的Statement
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin adminSpy = spy(createJdbcAdminFor(rdbEngine));

    // Act
    adminSpy.repairTable(namespace, table, metadata, Collections.emptyMap());

    // Assert
    verify(adminSpy).createTableInternal(connection, namespace, table, metadata, true);
    verify(adminSpy).addTableMetadata(connection, namespace, table, metadata, true, true);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(RdbEngine.class)
  public void repairTable_WhenTableAlreadyExistsWithoutIndex_ShouldCreateIndex(RdbEngine rdbEngine)
      throws ExecutionException, SQLException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("c1")
            .addClusteringKey("c2")
            .addColumn("c1", DataType.INT)
            .addColumn("c2", DataType.TEXT)
            .addColumn("c3", DataType.BOOLEAN)
            .addColumn("c4", DataType.DATE)
            .addSecondaryIndex("c3")
            .addSecondaryIndex("c4")
            .build(); // 构建对象
    when(connection.createStatement()).thenReturn(mock(Statement.class)); // 设置createStatement返回模拟的Statement
    when(dataSource.getConnection()).thenReturn(connection);
    JdbcAdmin adminSpy = spy(createJdbcAdminFor(rdbEngine));

    // Act
    adminSpy.repairTable(namespace, table, metadata, Collections.emptyMap());

    // Assert
    verify(adminSpy).createIndex(connection, namespace, table, "c3", true);
    verify(adminSpy).createIndex(connection, namespace, table, "c4", true);
  }

  @Test // JUnit5测试方法注解
  public void
      createMetadataTableIfNotExists_WithInternalDbError_forMysql_shouldThrowInternalDbError()
          throws SQLException {
    createTableMetadataTableIfNotExists_WithInternalDbError_forX_shouldThrowInternalDbError(
        RdbEngine.MYSQL, new CommunicationsException("", null));
  }

  @Test // JUnit5测试方法注解
  public void
      createMetadataTableIfNotExists_WithInternalDbError_forPostgresql_shouldThrowInternalDbError()
          throws SQLException {
    createTableMetadataTableIfNotExists_WithInternalDbError_forX_shouldThrowInternalDbError(
        RdbEngine.POSTGRESQL, new PSQLException("", PSQLState.CONNECTION_FAILURE));
  }

  @Test // JUnit5测试方法注解
  public void
      createMetadataTableIfNotExists_WithInternalDbError_forSqlite_shouldThrowInternalDbError()
          throws SQLException {
    createTableMetadataTableIfNotExists_WithInternalDbError_forX_shouldThrowInternalDbError(
        RdbEngine.SQLITE, new SQLiteException("", SQLiteErrorCode.SQLITE_IOERR));
  }

  private void
      createTableMetadataTableIfNotExists_WithInternalDbError_forX_shouldThrowInternalDbError(
          RdbEngine rdbEngine, SQLException internalDbError) throws SQLException {
    // Arrange
    when(connection.createStatement()).thenThrow(internalDbError); // 设置createStatement返回模拟的Statement
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    // Assert
    assertThatThrownBy(() -> admin.createTableMetadataTableIfNotExists(connection))
        .isInstanceOf(internalDbError.getClass());
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_forMysql_shouldExecuteTruncateTableStatement()
      throws SQLException, ExecutionException {
    truncateTable_forX_shouldExecuteTruncateTableStatement(
        RdbEngine.MYSQL, "TRUNCATE TABLE `my_ns`.`foo_table`");
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_forPostgresql_shouldExecuteTruncateTableStatement()
      throws SQLException, ExecutionException {
    truncateTable_forX_shouldExecuteTruncateTableStatement(
        RdbEngine.POSTGRESQL, "TRUNCATE TABLE \"my_ns\".\"foo_table\"");
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_forSqlServer_shouldExecuteTruncateTableStatement()
      throws SQLException, ExecutionException {
    truncateTable_forX_shouldExecuteTruncateTableStatement(
        RdbEngine.SQL_SERVER, "TRUNCATE TABLE [my_ns].[foo_table]");
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_forOracle_shouldExecuteTruncateTableStatement()
      throws SQLException, ExecutionException {
    truncateTable_forX_shouldExecuteTruncateTableStatement(
        RdbEngine.ORACLE, "TRUNCATE TABLE \"my_ns\".\"foo_table\"");
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_forSqlite_shouldExecuteTruncateTableStatement()
      throws SQLException, ExecutionException {
    truncateTable_forX_shouldExecuteTruncateTableStatement(
        RdbEngine.SQLITE, "DELETE FROM \"my_ns$foo_table\"");
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_forDb2_shouldExecuteTruncateTableStatement()
      throws SQLException, ExecutionException {
    truncateTable_forX_shouldExecuteTruncateTableStatement(
        RdbEngine.DB2, "TRUNCATE TABLE \"my_ns\".\"foo_table\" IMMEDIATE");
  }

  private void truncateTable_forX_shouldExecuteTruncateTableStatement(
      RdbEngine rdbEngine, String expectedTruncateTableStatement)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    Statement truncateTableStatement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(truncateTableStatement); // 设置createStatement返回模拟的Statement
    when(dataSource.getConnection()).thenReturn(connection);

    // Act
    admin.truncateTable(namespace, table);

    // Assert
    verify(truncateTableStatement).execute(expectedTruncateTableStatement);
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_VirtualTableExists_ShouldTruncateSourceTables() throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.truncateTable(namespace, table);

    // Assert
    verify(statement, times(2)).execute(sqlCaptor.capture());
    List<String> executedSqls = sqlCaptor.getAllValues();
    assertThat(executedSqls).hasSize(2);
    assertThat(executedSqls.get(0)).isEqualTo("TRUNCATE TABLE `ns`.`left_table`");
    assertThat(executedSqls.get(1)).isEqualTo("TRUNCATE TABLE `ns`.`right_table`");
  }

  @Test // JUnit5测试方法注解
  public void truncateTable_SQLExceptionThrown_ShouldThrowExecutionException() throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    SQLException sqlException = new SQLException("SQL error occurred");
    when(statement.execute(anyString())).thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(() -> admin.truncateTable(namespace, table))
        .isInstanceOf(ExecutionException.class)
        .hasCause(sqlException);
  }

  @Test // JUnit5测试方法注解
  public void dropTable_forMysqlWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata()
      throws Exception {
    dropTable_forXWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata(
        RdbEngine.MYSQL,
        "DROP TABLE `my_ns`.`foo_table`",
        "DELETE FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name` = 'my_ns.foo_table'",
        "SELECT DISTINCT `full_table_name` FROM `" + METADATA_SCHEMA + "`.`metadata`",
        "DROP TABLE `" + METADATA_SCHEMA + "`.`metadata`");
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forPostgresqlWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata()
          throws Exception {
    dropTable_forXWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata(
        RdbEngine.POSTGRESQL,
        "DROP TABLE \"my_ns\".\"foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"",
        "DROP TABLE \"" + METADATA_SCHEMA + "\".\"metadata\"");
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forSqlServerWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata()
          throws Exception {
    dropTable_forXWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata(
        RdbEngine.SQL_SERVER,
        "DROP TABLE [my_ns].[foo_table]",
        "DELETE FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name] = 'my_ns.foo_table'",
        "SELECT DISTINCT [full_table_name] FROM [" + METADATA_SCHEMA + "].[metadata]",
        "DROP TABLE [" + METADATA_SCHEMA + "].[metadata]");
  }

  @Test // JUnit5测试方法注解
  public void dropTable_forOracleWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata()
      throws Exception {
    dropTable_forXWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata(
        RdbEngine.ORACLE,
        "DROP TABLE \"my_ns\".\"foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"",
        "DROP TABLE \"" + METADATA_SCHEMA + "\".\"metadata\"");
  }

  @Test // JUnit5测试方法注解
  public void dropTable_forSqliteWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata()
      throws Exception {
    dropTable_forXWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata(
        RdbEngine.SQLITE,
        "DROP TABLE \"my_ns$foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "$metadata\"",
        "DROP TABLE \"" + METADATA_SCHEMA + "$metadata\"");
  }

  @Test // JUnit5测试方法注解
  public void dropTable_forDb2WithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata()
      throws Exception {
    dropTable_forXWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata(
        RdbEngine.DB2,
        "DROP TABLE \"my_ns\".\"foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"",
        "DROP TABLE \"" + METADATA_SCHEMA + "\".\"metadata\"");
  }

  private void dropTable_forXWithNoMoreMetadataAfterDeletion_shouldDropTableAndDeleteMetadata(
      RdbEngine rdbEngine, String... expectedSqlStatements) throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";

    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet的mock对象
    when(resultSet.next()).thenReturn(false);

    List<Statement> mockedStatements = new ArrayList<>();
    for (String expectedSqlStatement : expectedSqlStatements) {
      Statement mock = mock(Statement.class);
      mockedStatements.add(mock);
      if (expectedSqlStatement.startsWith("SELECT ")) {
        when(mock.executeQuery(any())).thenReturn(resultSet);
      }
    }

    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            mockedStatements.get(0),
            mockedStatements.subList(1, mockedStatements.size()).toArray(new Statement[0]));
    when(dataSource.getConnection()).thenReturn(connection);

    ResultSet resultSetForSelectAllNamespacesTable =
        mockResultSet(
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(METADATA_SCHEMA),
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(namespace));
    when(mockedStatements.get(mockedStatements.size() - 1).executeQuery(anyString()))
        .thenReturn(resultSetForSelectAllNamespacesTable);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.dropTable(namespace, table);

    // Assert
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      if (expectedSqlStatements[i].startsWith("SELECT ")) {
        verify(mockedStatements.get(i)).executeQuery(expectedSqlStatements[i]);
      } else {
        verify(mockedStatements.get(i)).execute(expectedSqlStatements[i]);
      }
    }
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forMysqlWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable()
          throws Exception {
    dropTable_forXWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable(
        RdbEngine.MYSQL,
        "DROP TABLE `my_ns`.`foo_table`",
        "DELETE FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name` = 'my_ns.foo_table'",
        "SELECT DISTINCT `full_table_name` FROM `" + METADATA_SCHEMA + "`.`metadata`");
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forPostgresqlWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable()
          throws Exception {
    dropTable_forXWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable(
        RdbEngine.POSTGRESQL,
        "DROP TABLE \"my_ns\".\"foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"");
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forSqlServerWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable()
          throws Exception {
    dropTable_forXWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable(
        RdbEngine.SQL_SERVER,
        "DROP TABLE [my_ns].[foo_table]",
        "DELETE FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name] = 'my_ns.foo_table'",
        "SELECT DISTINCT [full_table_name] FROM [" + METADATA_SCHEMA + "].[metadata]");
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forOracleWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable()
          throws Exception {
    dropTable_forXWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable(
        RdbEngine.ORACLE,
        "DROP TABLE \"my_ns\".\"foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"");
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forSqliteWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable()
          throws Exception {
    dropTable_forXWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable(
        RdbEngine.SQLITE,
        "DROP TABLE \"my_ns$foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "$metadata\"");
  }

  @Test // JUnit5测试方法注解
  public void
      dropTable_forDb2WithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable()
          throws Exception {
    dropTable_forXWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable(
        RdbEngine.DB2,
        "DROP TABLE \"my_ns\".\"foo_table\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'my_ns.foo_table'",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"");
  }

  private void
      dropTable_forXWithOtherMetadataAfterDeletion_ShouldDropTableAndDeleteMetadataButNotMetadataTable(
          RdbEngine rdbEngine, String... expectedSqlStatements) throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "foo_table";

    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet的mock对象
    when(resultSet.next()).thenReturn(true);

    List<Statement> mockedStatements = new ArrayList<>();
    for (String expectedSqlStatement : expectedSqlStatements) {
      Statement mock = mock(Statement.class);
      mockedStatements.add(mock);
      if (expectedSqlStatement.startsWith("SELECT ")) {
        when(mock.executeQuery(any())).thenReturn(resultSet);
      }
    }

    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            mockedStatements.get(0),
            mockedStatements.subList(1, mockedStatements.size()).toArray(new Statement[0]));
    when(dataSource.getConnection()).thenReturn(connection);

    ResultSet resultSetForSelectAllNamespacesTable =
        mockResultSet(
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(METADATA_SCHEMA),
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(namespace));
    when(mockedStatements.get(mockedStatements.size() - 1).executeQuery(anyString()))
        .thenReturn(resultSetForSelectAllNamespacesTable);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.dropTable(namespace, table);

    // Assert
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      if (expectedSqlStatements[i].startsWith("SELECT ")) {
        verify(mockedStatements.get(i)).executeQuery(expectedSqlStatements[i]);
      } else {
        verify(mockedStatements.get(i)).execute(expectedSqlStatements[i]);
      }
    }
  }

  @Test // JUnit5测试方法注解
  public void dropTable_VirtualTableExists_ShouldDropViewAndDeleteMetadata() throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    doNothing()
        .when(virtualTableMetadataService)
        .deleteFromVirtualTablesTable(any(Connection.class), eq(namespace), eq(table));
    doNothing()
        .when(virtualTableMetadataService)
        .deleteVirtualTablesTableIfEmpty(any(Connection.class));

    ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.dropTable(namespace, table);

    // Assert
    verify(statement).execute(sqlCaptor.capture());
    String executedSql = sqlCaptor.getValue();
    assertThat(executedSql).isEqualTo("DROP VIEW `ns`.`vtable`");
    verify(virtualTableMetadataService)
        .deleteFromVirtualTablesTable(eq(connection), eq(namespace), eq(table));
    verify(virtualTableMetadataService).deleteVirtualTablesTableIfEmpty(eq(connection));
  }

  @Test // JUnit5测试方法注解
  public void dropTable_SourceTableUsedByVirtualTable_ShouldThrowIllegalArgumentException()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "source_table";

    when(dataSource.getConnection()).thenReturn(connection);

    // Not a virtual table itself
    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(null);

    // But used as a source table
    VirtualTableInfo virtualTableInfo1 = mock(VirtualTableInfo.class);
    when(virtualTableInfo1.getNamespaceName()).thenReturn("ns");
    when(virtualTableInfo1.getTableName()).thenReturn("vtable1");

    VirtualTableInfo virtualTableInfo2 = mock(VirtualTableInfo.class);
    when(virtualTableInfo2.getNamespaceName()).thenReturn("ns");
    when(virtualTableInfo2.getTableName()).thenReturn("vtable2");

    List<VirtualTableInfo> virtualTableInfos = Arrays.asList(virtualTableInfo1, virtualTableInfo2);

    when(virtualTableMetadataService.getVirtualTableInfosBySourceTable(
            connection, namespace, table))
        .thenReturn(virtualTableInfos);

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(() -> admin.dropTable(namespace, table))
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型
        .hasMessageContaining("ns.source_table")
        .hasMessageContaining("ns.vtable1")
        .hasMessageContaining("ns.vtable2");
  }

  @Test // JUnit5测试方法注解
  public void dropTable_SQLExceptionThrown_ShouldThrowExecutionException() throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    SQLException sqlException = new SQLException("SQL error occurred");
    when(statement.execute(anyString())).thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(() -> admin.dropTable(namespace, table))
        .isInstanceOf(ExecutionException.class)
        .hasCause(sqlException);
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOnlyNamespaceSchemaLeftForMysql_shouldDropSchemaAndNamespacesTable()
      throws Exception {
    dropNamespace_WithOnlyNamespaceSchemaLeftForX_shouldDropSchemaAndNamespacesTable(
        RdbEngine.MYSQL,
        "DROP SCHEMA `my_ns`",
        "DELETE FROM `" + METADATA_SCHEMA + "`.`namespaces` WHERE `namespace_name` = ?",
        "SELECT * FROM `" + METADATA_SCHEMA + "`.`namespaces`",
        "DROP TABLE `" + METADATA_SCHEMA + "`.`namespaces`",
        "DROP SCHEMA `" + METADATA_SCHEMA + "`");
  }

  @Test // JUnit5测试方法注解
  public void
      dropNamespace_WithOnlyNamespaceSchemaLeftForPostgresql_shouldDropSchemaAndNamespacesTable()
          throws Exception {
    dropNamespace_WithOnlyNamespaceSchemaLeftForX_shouldDropSchemaAndNamespacesTable(
        RdbEngine.POSTGRESQL,
        "DROP SCHEMA \"my_ns\"",
        "DELETE FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?",
        "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"",
        "DROP TABLE \"" + METADATA_SCHEMA + "\".\"namespaces\"",
        "DROP SCHEMA \"" + METADATA_SCHEMA + "\"");
  }

  @Test // JUnit5测试方法注解
  public void
      dropNamespace_WithOnlyNamespaceSchemaLeftForSqlServer_shouldDropSchemaAndNamespacesTable()
          throws Exception {
    dropNamespace_WithOnlyNamespaceSchemaLeftForX_shouldDropSchemaAndNamespacesTable(
        RdbEngine.SQL_SERVER,
        "DROP SCHEMA [my_ns]",
        "DELETE FROM [" + METADATA_SCHEMA + "].[namespaces] WHERE [namespace_name] = ?",
        "SELECT * FROM [" + METADATA_SCHEMA + "].[namespaces]",
        "DROP TABLE [" + METADATA_SCHEMA + "].[namespaces]",
        "DROP SCHEMA [" + METADATA_SCHEMA + "]");
  }

  @Test // JUnit5测试方法注解
  public void
      dropNamespace_WithOnlyNamespaceSchemaLeftForOracle_shouldDropSchemaAndNamespacesTable()
          throws Exception {
    dropNamespace_WithOnlyNamespaceSchemaLeftForX_shouldDropSchemaAndNamespacesTable(
        RdbEngine.ORACLE,
        "DROP USER \"my_ns\"",
        "DELETE FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?",
        "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"",
        "DROP TABLE \"" + METADATA_SCHEMA + "\".\"namespaces\"",
        "DROP USER \"" + METADATA_SCHEMA + "\"");
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOnlyNamespaceSchemaLeftForDb2_shouldDropSchemaAndNamespacesTable()
      throws Exception {
    dropNamespace_WithOnlyNamespaceSchemaLeftForX_shouldDropSchemaAndNamespacesTable(
        RdbEngine.DB2,
        "DROP SCHEMA \"my_ns\" RESTRICT",
        "DELETE FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?",
        "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"",
        "DROP TABLE \"" + METADATA_SCHEMA + "\".\"namespaces\"",
        "DROP SCHEMA \"" + METADATA_SCHEMA + "\" RESTRICT");
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_forSqlite_shouldDropNamespace() throws Exception {
    // Arrange
    String deleteFromNamespaceTableQuery =
        "DELETE FROM \"" + METADATA_SCHEMA + "$namespaces\" WHERE \"namespace_name\" = ?";
    String selectAllFromNamespaceTableQuery =
        "SELECT * FROM \"" + METADATA_SCHEMA + "$namespaces\"";
    String dropNamespaceTableQuery = "DROP TABLE \"" + METADATA_SCHEMA + "$namespaces\"";

    String namespace = "my_ns"; // 测试用的命名空间名称
    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.SQLITE);

    Connection connection = mock(Connection.class); // 创建Connection的mock对象
    PreparedStatement deleteFromNamespaceTablePrepStmt = mock(PreparedStatement.class);
    Statement selectAllFromNamespaceTablePrepStmt = mock(Statement.class);
    Statement dropNamespaceTableStmt = mock(Statement.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(selectAllFromNamespaceTablePrepStmt, dropNamespaceTableStmt);
    when(connection.prepareStatement(anyString())).thenReturn(deleteFromNamespaceTablePrepStmt);
    when(dataSource.getConnection()).thenReturn(connection);
    // Only the metadata schema is left
    ResultSet resultSet1 =
        mockResultSet(
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(METADATA_SCHEMA));
    when(selectAllFromNamespaceTablePrepStmt.executeQuery(anyString())).thenReturn(resultSet1);

    // Act
    admin.dropNamespace(namespace);

    // Assert
    verify(deleteFromNamespaceTablePrepStmt).setString(1, namespace);
    verify(connection).prepareStatement(deleteFromNamespaceTableQuery);
    verify(selectAllFromNamespaceTablePrepStmt).executeQuery(selectAllFromNamespaceTableQuery);
    verify(dropNamespaceTableStmt).execute(dropNamespaceTableQuery);
  }

  private void dropNamespace_WithOnlyNamespaceSchemaLeftForX_shouldDropSchemaAndNamespacesTable(
      RdbEngine rdbEngine,
      String dropNamespaceQuery,
      String deleteFromNamespaceTableQuery,
      String selectAllFromNamespaceTableQuery,
      String dropNamespaceTableQuery,
      String dropMetadataSchemaQuery)
      throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    Connection connection = mock(Connection.class); // 创建Connection的mock对象
    Statement dropNamespaceStmt = mock(Statement.class);
    PreparedStatement isNamespaceEmptyStatementMock = mock(PreparedStatement.class);
    PreparedStatement deleteFromNamespaceTablePrepStmt = mock(PreparedStatement.class);
    PreparedStatement getInternalTableNamesStatementMock = mock(PreparedStatement.class);
    Statement selectAllFromNamespaceTablePrepStmt = mock(Statement.class);
    Statement dropNamespaceTableStmt = mock(Statement.class);
    Statement dropMetadataSchemaStmt = mock(Statement.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            dropNamespaceStmt,
            selectAllFromNamespaceTablePrepStmt,
            dropNamespaceTableStmt,
            dropMetadataSchemaStmt);
    // Mock for isNamespaceEmpty() check - returns empty ResultSet (namespace is empty)
    ResultSet emptyResultSet = mock(ResultSet.class);
    when(emptyResultSet.next()).thenReturn(false);
    when(isNamespaceEmptyStatementMock.executeQuery()).thenReturn(emptyResultSet);
    // Mock for getInternalTableNames() check - returns empty ResultSet (no tables in metadata
    // schema)
    ResultSet emptyInternalTablesResultSet = mock(ResultSet.class);
    when(emptyInternalTablesResultSet.next()).thenReturn(false);
    when(getInternalTableNamesStatementMock.executeQuery())
        .thenReturn(emptyInternalTablesResultSet);
    when(connection.prepareStatement(anyString()))
        .thenReturn(
            isNamespaceEmptyStatementMock,
            deleteFromNamespaceTablePrepStmt,
            getInternalTableNamesStatementMock);
    when(dataSource.getConnection()).thenReturn(connection);
    // Only the metadata schema is left
    ResultSet resultSet =
        mockResultSet(
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(METADATA_SCHEMA));
    when(selectAllFromNamespaceTablePrepStmt.executeQuery(anyString())).thenReturn(resultSet);

    // Act
    admin.dropNamespace(namespace);

    // Assert
    verify(dropNamespaceStmt).execute(dropNamespaceQuery);
    verify(deleteFromNamespaceTablePrepStmt).setString(1, namespace);
    verify(connection).prepareStatement(deleteFromNamespaceTableQuery);
    verify(deleteFromNamespaceTablePrepStmt).execute();
    verify(selectAllFromNamespaceTablePrepStmt).executeQuery(selectAllFromNamespaceTableQuery);
    verify(dropNamespaceTableStmt).execute(dropNamespaceTableQuery);
    verify(dropMetadataSchemaStmt).execute(dropMetadataSchemaQuery);
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOtherNamespaceLeftForMysql_shouldOnlyDropNamespace()
      throws Exception {
    dropNamespace_WithOtherNamespaceLeftForX_shouldOnlyDropNamespace(
        RdbEngine.MYSQL,
        "DROP SCHEMA `my_ns`",
        "DELETE FROM `" + METADATA_SCHEMA + "`.`namespaces` WHERE `namespace_name` = ?",
        "SELECT * FROM `" + METADATA_SCHEMA + "`.`namespaces`");
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOtherNamespaceLeftForPostgresql_shouldOnlyDropNamespace()
      throws Exception {
    dropNamespace_WithOtherNamespaceLeftForX_shouldOnlyDropNamespace(
        RdbEngine.POSTGRESQL,
        "DROP SCHEMA \"my_ns\"",
        "DELETE FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?",
        "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"");
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOtherNamespaceLeftForSqlServer_shouldOnlyDropNamespace()
      throws Exception {
    dropNamespace_WithOtherNamespaceLeftForX_shouldOnlyDropNamespace(
        RdbEngine.SQL_SERVER,
        "DROP SCHEMA [my_ns]",
        "DELETE FROM [" + METADATA_SCHEMA + "].[namespaces] WHERE [namespace_name] = ?",
        "SELECT * FROM [" + METADATA_SCHEMA + "].[namespaces]");
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOtherNamespaceLeftForOracle_shouldOnlyDropNamespace()
      throws Exception {
    dropNamespace_WithOtherNamespaceLeftForX_shouldOnlyDropNamespace(
        RdbEngine.ORACLE,
        "DROP USER \"my_ns\"",
        "DELETE FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?",
        "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"");
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOtherNamespaceLeftForSqlLite_shouldOnlyDropNamespace()
      throws Exception {
    dropNamespace_WithOtherNamespaceLeftForX_shouldOnlyDropNamespace(
        RdbEngine.SQLITE,
        "unused",
        "DELETE FROM \"" + METADATA_SCHEMA + "$namespaces\" WHERE \"namespace_name\" = ?",
        "SELECT * FROM \"" + METADATA_SCHEMA + "$namespaces\"");
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithOtherNamespaceLeftForDb2_shouldOnlyDropNamespace()
      throws Exception {
    dropNamespace_WithOtherNamespaceLeftForX_shouldOnlyDropNamespace(
        RdbEngine.DB2,
        "DROP SCHEMA \"my_ns\" RESTRICT",
        "DELETE FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?",
        "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"");
  }

  private void dropNamespace_WithOtherNamespaceLeftForX_shouldOnlyDropNamespace(
      RdbEngine rdbEngine,
      String dropNamespaceStatement,
      String deleteFromNamespaceTable,
      String selectNamespaceStatement)
      throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    Connection connection = mock(Connection.class); // 创建Connection的mock对象
    Statement dropNamespaceStatementMock = mock(Statement.class);
    PreparedStatement deleteFromNamespaceTableMock = mock(PreparedStatement.class);
    Statement selectNamespaceStatementMock = mock(Statement.class);
    if (rdbEngine != RdbEngine.SQLITE) {
      PreparedStatement getTableNamesPrepStmt = mock(PreparedStatement.class);
      PreparedStatement getInternalTableNamesStatementMock = mock(PreparedStatement.class);
      when(connection.createStatement()) // 设置createStatement返回模拟的Statement
          .thenReturn(dropNamespaceStatementMock, selectNamespaceStatementMock);
      ResultSet emptyResultSet = mock(ResultSet.class);
      when(emptyResultSet.next()).thenReturn(false);
      when(getTableNamesPrepStmt.executeQuery()).thenReturn(emptyResultSet);
      // Mock for getInternalTableNames() check - returns non-empty ResultSet (namespaces table
      // exists)
      ResultSet nonEmptyInternalTablesResultSet = mock(ResultSet.class);
      when(nonEmptyInternalTablesResultSet.next()).thenReturn(true, false);
      when(nonEmptyInternalTablesResultSet.getString(1)).thenReturn("namespaces");
      when(getInternalTableNamesStatementMock.executeQuery())
          .thenReturn(nonEmptyInternalTablesResultSet);
      when(connection.prepareStatement(anyString()))
          .thenReturn(
              getTableNamesPrepStmt,
              deleteFromNamespaceTableMock,
              getInternalTableNamesStatementMock);
    } else {
      when(connection.createStatement()).thenReturn(selectNamespaceStatementMock); // 设置createStatement返回模拟的Statement
      when(connection.prepareStatement(anyString())).thenReturn(deleteFromNamespaceTableMock);
    }
    when(dataSource.getConnection()).thenReturn(connection);
    // Namespaces table contains other namespaces
    ResultSet resultSet =
        mockResultSet(
            new SelectFullTableNameFromMetadataTableResultSetMocker.Row(namespace + ".tbl1"));
    when(selectNamespaceStatementMock.executeQuery(anyString())).thenReturn(resultSet);

    // Act
    admin.dropNamespace(namespace);

    // Assert
    if (rdbEngine != RdbEngine.SQLITE) {
      verify(dropNamespaceStatementMock).execute(dropNamespaceStatement);
    }
    verify(connection).prepareStatement(deleteFromNamespaceTable);
    verify(deleteFromNamespaceTableMock).setString(1, namespace);
    verify(deleteFromNamespaceTableMock).execute();
    verify(selectNamespaceStatementMock).executeQuery(selectNamespaceStatement);
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithNonScalarDBTableLeftForMysql_ShouldThrowIllegalArgumentException()
      throws Exception {
    dropNamespace_WithNonScalarDBTableLeftForX_ShouldThrowIllegalArgumentException(RdbEngine.MYSQL);
  }

  @Test // JUnit5测试方法注解
  public void
      dropNamespace_WithNonScalarDBTableLeftForPostgresql_ShouldThrowIllegalArgumentException()
          throws Exception {
    dropNamespace_WithNonScalarDBTableLeftForX_ShouldThrowIllegalArgumentException(
        RdbEngine.POSTGRESQL);
  }

  @Test // JUnit5测试方法注解
  public void
      dropNamespace_WithNonScalarDBTableLeftForSqlServer_ShouldThrowIllegalArgumentException()
          throws Exception {
    dropNamespace_WithNonScalarDBTableLeftForX_ShouldThrowIllegalArgumentException(
        RdbEngine.SQL_SERVER);
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithNonScalarDBTableLeftForOracle_ShouldThrowIllegalArgumentException()
      throws Exception {
    dropNamespace_WithNonScalarDBTableLeftForX_ShouldThrowIllegalArgumentException(
        RdbEngine.ORACLE);
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithNonScalarDBTableLeftForSqlite_ShouldThrowIllegalArgumentException()
      throws Exception {
    // Do nothing. SQLite does not have a concept of namespaces.
  }

  @Test // JUnit5测试方法注解
  public void dropNamespace_WithNonScalarDBTableLeftForDb2_ShouldThrowIllegalArgumentException()
      throws Exception {
    dropNamespace_WithNonScalarDBTableLeftForX_ShouldThrowIllegalArgumentException(RdbEngine.DB2);
  }

  private void dropNamespace_WithNonScalarDBTableLeftForX_ShouldThrowIllegalArgumentException(
      RdbEngine rdbEngine) throws Exception {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    Connection connection = mock(Connection.class); // 创建Connection的mock对象
    Statement dropNamespaceStatementMock = mock(Statement.class);
    PreparedStatement deleteFromNamespaceTableMock = mock(PreparedStatement.class);
    Statement selectNamespaceStatementMock = mock(Statement.class);
    PreparedStatement getTableNamesPrepStmt = mock(PreparedStatement.class);
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(dropNamespaceStatementMock, selectNamespaceStatementMock);
    ResultSet emptyResultSet = mock(ResultSet.class);
    when(emptyResultSet.next()).thenReturn(true).thenReturn(false);
    when(getTableNamesPrepStmt.executeQuery()).thenReturn(emptyResultSet);
    when(connection.prepareStatement(anyString()))
        .thenReturn(getTableNamesPrepStmt, deleteFromNamespaceTableMock);
    when(dataSource.getConnection()).thenReturn(connection);
    // Namespaces table does not contain other namespaces
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet的mock对象
    when(resultSet.next()).thenReturn(false);
    when(selectNamespaceStatementMock.executeQuery(anyString())).thenReturn(resultSet);

    // Act Assert
    assertThatCode(() -> admin.dropNamespace(namespace))
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_forMysql_ShouldReturnTableNames() throws Exception {
    getNamespaceTableNames_forX_ShouldReturnTableNames(
        RdbEngine.MYSQL,
        "SELECT DISTINCT `full_table_name` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name` LIKE ?");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_forPostgresql_ShouldReturnTableNames() throws Exception {
    getNamespaceTableNames_forX_ShouldReturnTableNames(
        RdbEngine.POSTGRESQL,
        "SELECT DISTINCT \"full_table_name\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" LIKE ?");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_forSqlServer_ShouldReturnTableNames() throws Exception {
    getNamespaceTableNames_forX_ShouldReturnTableNames(
        RdbEngine.SQL_SERVER,
        "SELECT DISTINCT [full_table_name] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name] LIKE ?");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_forOracle_ShouldReturnTableNames() throws Exception {
    getNamespaceTableNames_forX_ShouldReturnTableNames(
        RdbEngine.ORACLE,
        "SELECT DISTINCT \"full_table_name\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" LIKE ?");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_forSqlite_ShouldReturnTableNames() throws Exception {
    getNamespaceTableNames_forX_ShouldReturnTableNames(
        RdbEngine.SQLITE,
        "SELECT DISTINCT \"full_table_name\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\" LIKE ?");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_forDb2_ShouldReturnTableNames() throws Exception {
    getNamespaceTableNames_forX_ShouldReturnTableNames(
        RdbEngine.DB2,
        "SELECT DISTINCT \"full_table_name\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" LIKE ?");
  }

  private void getNamespaceTableNames_forX_ShouldReturnTableNames(
      RdbEngine rdbEngine, String expectedSelectStatement) throws Exception {
    // Arrange
    String namespace = "ns1";
    String table1 = "t1";
    String table2 = "t2";
    ResultSet resultSet = mock(ResultSet.class); // 创建ResultSet的mock对象

    // Everytime the ResultSet.next() method will be called, the ResultSet.getXXX methods call be
    // mocked to return the current row data
    doAnswer(
            new SelectFullTableNameFromMetadataTableResultSetMocker(
                Arrays.asList(
                    new SelectFullTableNameFromMetadataTableResultSetMocker.Row(namespace + ".t1"),
                    new SelectFullTableNameFromMetadataTableResultSetMocker.Row(
                        namespace + ".t2"))))
        .when(resultSet)
        .next();
    PreparedStatement preparedStatement = mock(PreparedStatement.class);
    when(preparedStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(preparedStatement);
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    Set<String> actualTableNames = admin.getNamespaceTableNames(namespace);

    // Assert
    if (rdbEngine == RdbEngine.MYSQL || rdbEngine == RdbEngine.SQLITE) { // MySQL和SQLite不需要设置只读模式
      verify(connection, never()).setReadOnly(anyBoolean()); // 验证从未调用setReadOnly方法
    } else {
      verify(connection).setReadOnly(true); // 验证调用了setReadOnly(true)方法
    }
    verify(connection).prepareStatement(expectedSelectStatement);
    assertThat(actualTableNames).containsExactly(table1, table2);
    verify(preparedStatement).setString(1, namespace + ".%");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_RegularAndVirtualTablesExist_ShouldReturnBoth()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称

    when(dataSource.getConnection()).thenReturn(connection);

    Set<String> regularTables = new HashSet<>(Arrays.asList("table1", "table2"));
    Set<String> virtualTables = new HashSet<>(Arrays.asList("vtable1", "vtable2"));

    when(tableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(regularTables);
    when(virtualTableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(virtualTables);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    Set<String> result = admin.getNamespaceTableNames(namespace);

    // Assert
    assertThat(result).containsExactlyInAnyOrder("table1", "table2", "vtable1", "vtable2");
    verify(tableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
    verify(virtualTableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_OnlyRegularTablesExist_ShouldReturnRegularTablesOnly()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称

    when(dataSource.getConnection()).thenReturn(connection);

    Set<String> regularTables = new HashSet<>(Arrays.asList("table1", "table2"));
    Set<String> virtualTables = Collections.emptySet();

    when(tableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(regularTables);
    when(virtualTableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(virtualTables);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    Set<String> result = admin.getNamespaceTableNames(namespace);

    // Assert
    assertThat(result).containsExactlyInAnyOrder("table1", "table2");
    verify(tableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
    verify(virtualTableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_OnlyVirtualTablesExist_ShouldReturnVirtualTablesOnly()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称

    when(dataSource.getConnection()).thenReturn(connection);

    Set<String> regularTables = Collections.emptySet();
    Set<String> virtualTables = new HashSet<>(Arrays.asList("vtable1", "vtable2"));

    when(tableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(regularTables);
    when(virtualTableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(virtualTables);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    Set<String> result = admin.getNamespaceTableNames(namespace);

    // Assert
    assertThat(result).containsExactlyInAnyOrder("vtable1", "vtable2");
    verify(tableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
    verify(virtualTableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_NoTablesExist_ShouldReturnEmptySet() throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称

    when(dataSource.getConnection()).thenReturn(connection);

    Set<String> regularTables = Collections.emptySet();
    Set<String> virtualTables = Collections.emptySet();

    when(tableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(regularTables);
    when(virtualTableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenReturn(virtualTables);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    Set<String> result = admin.getNamespaceTableNames(namespace);

    // Assert
    assertThat(result).isEmpty();
    verify(tableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
    verify(virtualTableMetadataService).getNamespaceTableNames(eq(connection), eq(namespace));
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceTableNames_SQLExceptionThrown_ShouldThrowExecutionException()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称

    when(dataSource.getConnection()).thenReturn(connection);

    SQLException sqlException = new SQLException("SQL error occurred");

    when(tableMetadataService.getNamespaceTableNames(connection, namespace))
        .thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(() -> admin.getNamespaceTableNames(namespace))
        .isInstanceOf(ExecutionException.class)
        .hasCause(sqlException);
  }

  @Test // JUnit5测试方法注解
  public void namespaceExists_forMysqlWithExistingNamespace_shouldReturnTrue() throws Exception {
    namespaceExists_forXWithExistingNamespace_ShouldReturnTrue(
        RdbEngine.MYSQL,
        "SELECT 1 FROM `" + METADATA_SCHEMA + "`.`namespaces` WHERE `namespace_name` = ?");
  }

  @Test // JUnit5测试方法注解
  public void namespaceExists_forPostgresqlWithExistingNamespace_shouldReturnTrue()
      throws Exception {
    namespaceExists_forXWithExistingNamespace_ShouldReturnTrue(
        RdbEngine.POSTGRESQL,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?");
  }

  @Test // JUnit5测试方法注解
  public void namespaceExists_forSqlServerWithExistingNamespace_shouldReturnTrue()
      throws Exception {
    namespaceExists_forXWithExistingNamespace_ShouldReturnTrue(
        RdbEngine.SQL_SERVER,
        "SELECT 1 FROM [" + METADATA_SCHEMA + "].[namespaces] WHERE [namespace_name] = ?");
  }

  @Test // JUnit5测试方法注解
  public void namespaceExists_forOracleWithExistingNamespace_shouldReturnTrue() throws Exception {
    namespaceExists_forXWithExistingNamespace_ShouldReturnTrue(
        RdbEngine.ORACLE,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?");
  }

  @Test // JUnit5测试方法注解
  public void namespaceExists_forSqliteWithExistingNamespace_shouldReturnTrue() throws Exception {
    namespaceExists_forXWithExistingNamespace_ShouldReturnTrue(
        RdbEngine.SQLITE,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "$namespaces\" WHERE \"namespace_name\" = ?");
  }

  @Test // JUnit5测试方法注解
  public void namespaceExists_forDb2WithExistingNamespace_shouldReturnTrue() throws Exception {
    namespaceExists_forXWithExistingNamespace_ShouldReturnTrue(
        RdbEngine.DB2,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" WHERE \"namespace_name\" = ?");
  }

  private void namespaceExists_forXWithExistingNamespace_ShouldReturnTrue(
      RdbEngine rdbEngine, String expectedSelectStatement) throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    Connection connection = mock(Connection.class); // 创建Connection的mock对象
    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet results = mock(ResultSet.class);

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    when(results.next()).thenReturn(true);
    when(selectStatement.executeQuery()).thenReturn(results);

    // Act
    // Assert
    assertThat(admin.namespaceExists(namespace)).isTrue();

    if (rdbEngine == RdbEngine.MYSQL || rdbEngine == RdbEngine.SQLITE) { // MySQL和SQLite不需要设置只读模式
      verify(connection, never()).setReadOnly(anyBoolean()); // 验证从未调用setReadOnly方法
    } else {
      verify(connection).setReadOnly(true); // 验证调用了setReadOnly(true)方法
    }
    verify(selectStatement).executeQuery();
    verify(connection).prepareStatement(expectedSelectStatement);
    verify(selectStatement).setString(1, namespace);
  }

  @Test // JUnit5测试方法注解
  public void createIndex_ForColumnTypeWithoutRequiredAlterationForMysql_ShouldCreateIndexProperly()
      throws Exception {
    createIndex_ForColumnTypeWithoutRequiredAlterationForX_ShouldCreateIndexProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "CREATE INDEX `index_my_ns_my_tbl_my_column` ON `my_ns`.`my_tbl` (`my_column`)",
        "UPDATE `"
            + METADATA_SCHEMA
            + "`.`metadata` SET `indexed`=true WHERE `full_table_name`='my_ns.my_tbl' AND `column_name`='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_ForColumnTypeWithoutRequiredAlterationForPostgresql_ShouldCreateIndexProperly()
          throws Exception {
    createIndex_ForColumnTypeWithoutRequiredAlterationForX_ShouldCreateIndexProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "CREATE INDEX \"index_my_ns_my_tbl_my_column\" ON \"my_ns\".\"my_tbl\" (\"my_column\")",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=true WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_ForColumnTypeWithoutRequiredAlterationForSqlServer_ShouldCreateIndexProperly()
          throws Exception {
    createIndex_ForColumnTypeWithoutRequiredAlterationForX_ShouldCreateIndexProperly(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC",
        "CREATE INDEX [index_my_ns_my_tbl_my_column] ON [my_ns].[my_tbl] ([my_column])",
        "UPDATE ["
            + METADATA_SCHEMA
            + "].[metadata] SET [indexed]=1 WHERE [full_table_name]='my_ns.my_tbl' AND [column_name]='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_ForColumnTypeWithoutRequiredAlterationForOracle_ShouldCreateIndexProperly()
          throws Exception {
    createIndex_ForColumnTypeWithoutRequiredAlterationForX_ShouldCreateIndexProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "CREATE INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\" ON \"my_ns\".\"my_tbl\" (\"my_column\")",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=1 WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_ForColumnTypeWithoutRequiredAlterationForSqlite_ShouldCreateIndexProperly()
          throws Exception {
    createIndex_ForColumnTypeWithoutRequiredAlterationForX_ShouldCreateIndexProperly(
        RdbEngine.SQLITE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "CREATE INDEX \"index_my_ns_my_tbl_my_column\" ON \"my_ns$my_tbl\" (\"my_column\")",
        "UPDATE \""
            + METADATA_SCHEMA
            + "$metadata\" SET \"indexed\"=TRUE WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void createIndex_ForColumnTypeWithoutRequiredAlterationForDb2_ShouldCreateIndexProperly()
      throws Exception {
    createIndex_ForColumnTypeWithoutRequiredAlterationForX_ShouldCreateIndexProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "CREATE INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\" ON \"my_ns\".\"my_tbl\" (\"my_column\")",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=true WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  private void createIndex_ForColumnTypeWithoutRequiredAlterationForX_ShouldCreateIndexProperly(
      RdbEngine rdbEngine,
      String expectedGetTableMetadataStatement,
      String expectedCreateIndexStatement,
      String expectedUpdateTableMetadataStatement)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "my_tbl";
    String indexColumn = "my_column";
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c1", DataType.BOOLEAN.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                indexColumn, DataType.BOOLEAN.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    Statement statement = mock(Statement.class);

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    // Act
    admin.createIndex(namespace, table, indexColumn, Collections.emptyMap());

    // Assert
    verify(connection).prepareStatement(expectedGetTableMetadataStatement);
    verify(selectStatement).setString(1, getFullTableName(namespace, table));

    verify(connection, times(2)).createStatement();
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement, times(2)).execute(captor.capture());
    assertThat(captor.getAllValues().get(0)).isEqualTo(expectedCreateIndexStatement);
    assertThat(captor.getAllValues().get(1)).isEqualTo(expectedUpdateTableMetadataStatement);
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_forColumnTypeWithRequiredAlterationForMysql_ShouldAlterColumnAndCreateIndexProperly()
          throws Exception {
    createIndex_forColumnTypeWithRequiredAlterationForX_ShouldAlterColumnAndCreateIndexProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        new String[] {"ALTER TABLE `my_ns`.`my_tbl` MODIFY `my_column` VARCHAR(128)"},
        "CREATE INDEX `index_my_ns_my_tbl_my_column` ON `my_ns`.`my_tbl` (`my_column`)",
        "UPDATE `"
            + METADATA_SCHEMA
            + "`.`metadata` SET `indexed`=true WHERE `full_table_name`='my_ns.my_tbl' AND `column_name`='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_forColumnTypeWithRequiredAlterationForPostgresql_ShouldAlterColumnAndCreateIndexProperly()
          throws Exception {
    createIndex_forColumnTypeWithRequiredAlterationForX_ShouldAlterColumnAndCreateIndexProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        new String[] {
          "ALTER TABLE \"my_ns\".\"my_tbl\" ALTER COLUMN \"my_column\" TYPE VARCHAR(10485760)"
        },
        "CREATE INDEX \"index_my_ns_my_tbl_my_column\" ON \"my_ns\".\"my_tbl\" (\"my_column\")",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=true WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_forColumnTypeWithRequiredAlterationForOracle_ShouldAlterColumnAndCreateIndexProperly()
          throws Exception {
    createIndex_forColumnTypeWithRequiredAlterationForX_ShouldAlterColumnAndCreateIndexProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        new String[] {"ALTER TABLE \"my_ns\".\"my_tbl\" MODIFY ( \"my_column\" VARCHAR2(128) )"},
        "CREATE INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\" ON \"my_ns\".\"my_tbl\" (\"my_column\")",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=1 WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_forColumnTypeWithRequiredAlterationForSqlite_ShouldAlterColumnAndCreateIndexProperly() {
    // SQLite does not require column type change on CREATE INDEX.
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_forColumnTypeWithRequiredAlterationForDb2_ShouldAlterColumnAndCreateIndexProperly()
          throws Exception {
    createIndex_forColumnTypeWithRequiredAlterationForX_ShouldAlterColumnAndCreateIndexProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        new String[] {
          "ALTER TABLE \"my_ns\".\"my_tbl\" ALTER COLUMN \"my_column\" SET DATA TYPE VARCHAR(128)",
          "CALL SYSPROC.ADMIN_CMD('REORG TABLE \"my_ns\".\"my_tbl\"')"
        },
        "CREATE INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\" ON \"my_ns\".\"my_tbl\" (\"my_column\")",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=true WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  private void
      createIndex_forColumnTypeWithRequiredAlterationForX_ShouldAlterColumnAndCreateIndexProperly(
          RdbEngine rdbEngine,
          String expectedGetTableMetadataStatement,
          String[] expectedAlterColumnTypeStatements,
          String expectedCreateIndexStatement,
          String expectedUpdateTableMetadataStatement)
          throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "my_tbl";
    String indexColumn = "my_column";
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c1", DataType.BOOLEAN.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                indexColumn, DataType.TEXT.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);

    Statement statement = mock(Statement.class);

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    // Act
    admin.createIndex(namespace, table, indexColumn, Collections.emptyMap());

    // Assert
    verify(connection).prepareStatement(expectedGetTableMetadataStatement);
    verify(selectStatement).setString(1, getFullTableName(namespace, table));

    verify(connection, times(2 + expectedAlterColumnTypeStatements.length)).createStatement();
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement, times(2 + expectedAlterColumnTypeStatements.length))
        .execute(captor.capture());
    for (int i = 0; i < expectedAlterColumnTypeStatements.length; i++) {
      assertThat(captor.getAllValues().get(i)).isEqualTo(expectedAlterColumnTypeStatements[i]);
    }
    assertThat(captor.getAllValues().get(expectedAlterColumnTypeStatements.length))
        .isEqualTo(expectedCreateIndexStatement);
    assertThat(captor.getAllValues().get(expectedAlterColumnTypeStatements.length + 1))
        .isEqualTo(expectedUpdateTableMetadataStatement);
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_VirtualTableWithColumnInLeftSourceTable_ShouldCreateIndexOnLeftSourceTable()
          throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    String columnName = "col1";

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col2", DataType.INT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(connection, leftSourceNamespace, leftSourceTable))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(connection, rightSourceNamespace, rightSourceTable))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.createIndex(namespace, table, columnName, Collections.emptyMap());

    // Assert
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(leftSourceNamespace), eq(leftSourceTable));

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement).execute(captor.capture());
    assertThat(captor.getValue())
        .isEqualTo("CREATE INDEX `index_ns_left_table_col1` ON `ns`.`left_table` (`col1`)");
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection), eq(leftSourceNamespace), eq(leftSourceTable), eq(columnName), eq(true));
  }

  @Test // JUnit5测试方法注解
  public void
      createIndex_VirtualTableWithColumnInRightSourceTable_ShouldCreateIndexOnRightSourceTable()
          throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    String columnName = "col2";

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col2", DataType.INT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(connection, leftSourceNamespace, leftSourceTable))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(connection, rightSourceNamespace, rightSourceTable))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.createIndex(namespace, table, columnName, Collections.emptyMap());

    // Assert
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(leftSourceNamespace), eq(leftSourceTable));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(rightSourceNamespace), eq(rightSourceTable));

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement).execute(captor.capture());
    assertThat(captor.getValue())
        .isEqualTo("CREATE INDEX `index_ns_right_table_col2` ON `ns`.`right_table` (`col2`)");
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection),
            eq(rightSourceNamespace),
            eq(rightSourceTable),
            eq(columnName),
            eq(true));
  }

  @Test // JUnit5测试方法注解
  public void createIndex_VirtualTableWithPrimaryKeyColumn_ShouldCreateIndexOnBothSourceTables()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    String columnName = "pk1";

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.INT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.INT)
            .addColumn("col2", DataType.INT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(connection, leftSourceNamespace, leftSourceTable))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(connection, rightSourceNamespace, rightSourceTable))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.createIndex(namespace, table, columnName, Collections.emptyMap());

    // Assert
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(leftSourceNamespace), eq(leftSourceTable));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(rightSourceNamespace), eq(rightSourceTable));

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement, times(2)).execute(captor.capture());
    assertThat(captor.getAllValues())
        .containsExactly(
            "CREATE INDEX `index_ns_left_table_pk1` ON `ns`.`left_table` (`pk1`)",
            "CREATE INDEX `index_ns_right_table_pk1` ON `ns`.`right_table` (`pk1`)");
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection), eq(leftSourceNamespace), eq(leftSourceTable), eq(columnName), eq(true));
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection),
            eq(rightSourceNamespace),
            eq(rightSourceTable),
            eq(columnName),
            eq(true));
  }

  @Test // JUnit5测试方法注解
  public void createIndex_SQLExceptionThrown_ShouldThrowExecutionException() throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String columnName = "col1";

    when(dataSource.getConnection()).thenReturn(connection);

    SQLException sqlException = new SQLException("SQL error occurred");
    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(
            () -> admin.createIndex(namespace, table, columnName, Collections.emptyMap()))
        .isInstanceOf(ExecutionException.class)
        .hasMessageContaining("Creating the secondary index")
        .hasMessageContaining(columnName)
        .hasMessageContaining(getFullTableName(namespace, table))
        .hasCause(sqlException);
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithoutRequiredAlterationForMysql_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithoutRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "DROP INDEX `index_my_ns_my_tbl_my_column` ON `my_ns`.`my_tbl`",
        "UPDATE `"
            + METADATA_SCHEMA
            + "`.`metadata` SET `indexed`=false WHERE `full_table_name`='my_ns.my_tbl' AND `column_name`='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void
      dropIndex_forColumnTypeWithoutRequiredAlterationForPostgresql_ShouldDropIndexProperly()
          throws Exception {
    dropIndex_forColumnTypeWithoutRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "DROP INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\"",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=false WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithoutRequiredAlterationForServer_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithoutRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC",
        "DROP INDEX [index_my_ns_my_tbl_my_column] ON [my_ns].[my_tbl]",
        "UPDATE ["
            + METADATA_SCHEMA
            + "].[metadata] SET [indexed]=0 WHERE [full_table_name]='my_ns.my_tbl' AND [column_name]='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithoutRequiredAlterationForOracle_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithoutRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "DROP INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\"",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=0 WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithoutRequiredAlterationForSqlite_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithoutRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.SQLITE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "DROP INDEX \"index_my_ns_my_tbl_my_column\"",
        "UPDATE \""
            + METADATA_SCHEMA
            + "$metadata\" SET \"indexed\"=FALSE WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithoutRequiredAlterationForDb2_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithoutRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "DROP INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\"",
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=false WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  private void dropIndex_forColumnTypeWithoutRequiredAlterationForX_ShouldDropIndexProperly(
      RdbEngine rdbEngine,
      String expectedGetTableMetadataStatement,
      String expectedDropIndexStatement,
      String expectedUpdateTableMetadataStatement)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "my_tbl";
    String indexColumn = "my_column";
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c1", DataType.BOOLEAN.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                indexColumn, DataType.BOOLEAN.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);

    Statement statement = mock(Statement.class);

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    // Act
    admin.dropIndex(namespace, table, indexColumn);

    // Assert
    verify(connection).prepareStatement(expectedGetTableMetadataStatement);
    verify(selectStatement).setString(1, getFullTableName(namespace, table));

    verify(connection, times(2)).createStatement();
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement, times(2)).execute(captor.capture());
    assertThat(captor.getAllValues().get(0)).isEqualTo(expectedDropIndexStatement);
    assertThat(captor.getAllValues().get(1)).isEqualTo(expectedUpdateTableMetadataStatement);
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithRequiredAlterationForMysql_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "DROP INDEX `index_my_ns_my_tbl_my_column` ON `my_ns`.`my_tbl`",
        new String[] {"ALTER TABLE `my_ns`.`my_tbl` MODIFY `my_column` LONGTEXT"},
        "UPDATE `"
            + METADATA_SCHEMA
            + "`.`metadata` SET `indexed`=false WHERE `full_table_name`='my_ns.my_tbl' AND `column_name`='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithRequiredAlterationForPostgresql_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "DROP INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\"",
        new String[] {"ALTER TABLE \"my_ns\".\"my_tbl\" ALTER COLUMN \"my_column\" TYPE TEXT"},
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=false WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithRequiredAlterationForOracle_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "DROP INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\"",
        new String[] {"ALTER TABLE \"my_ns\".\"my_tbl\" MODIFY ( \"my_column\" VARCHAR2(4000) )"},
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=0 WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithRequiredAlterationForSqlite_ShouldDropIndexProperly() {
    // SQLite does not require column type change on CREATE INDEX.
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_forColumnTypeWithRequiredAlterationForDb2_ShouldDropIndexProperly()
      throws Exception {
    dropIndex_forColumnTypeWithRequiredAlterationForX_ShouldDropIndexProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "DROP INDEX \"my_ns\".\"index_my_ns_my_tbl_my_column\"",
        new String[] {
          "ALTER TABLE \"my_ns\".\"my_tbl\" ALTER COLUMN \"my_column\" SET DATA TYPE VARCHAR(32672)",
          "CALL SYSPROC.ADMIN_CMD('REORG TABLE \"my_ns\".\"my_tbl\"')"
        },
        "UPDATE \""
            + METADATA_SCHEMA
            + "\".\"metadata\" SET \"indexed\"=false WHERE \"full_table_name\"='my_ns.my_tbl' AND \"column_name\"='my_column'");
  }

  private void dropIndex_forColumnTypeWithRequiredAlterationForX_ShouldDropIndexProperly(
      RdbEngine rdbEngine,
      String expectedGetTableMetadataStatement,
      String expectedDropIndexStatement,
      String[] expectedAlterColumnStatements,
      String expectedUpdateTableMetadataStatement)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "my_tbl";
    String indexColumn = "my_column";
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "c1", DataType.BOOLEAN.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                indexColumn, DataType.TEXT.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);

    Statement statement = mock(Statement.class);

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    // Act
    admin.dropIndex(namespace, table, indexColumn);

    // Assert
    verify(connection).prepareStatement(expectedGetTableMetadataStatement);
    verify(selectStatement).setString(1, getFullTableName(namespace, table));

    verify(connection, times(2 + expectedAlterColumnStatements.length)).createStatement();
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement, times(2 + expectedAlterColumnStatements.length)).execute(captor.capture());
    assertThat(captor.getAllValues().get(0)).isEqualTo(expectedDropIndexStatement);
    for (int i = 0; i < expectedAlterColumnStatements.length; i++) {
      assertThat(captor.getAllValues().get(i + 1)).isEqualTo(expectedAlterColumnStatements[i]);
    }
    assertThat(captor.getAllValues().get(expectedAlterColumnStatements.length + 1))
        .isEqualTo(expectedUpdateTableMetadataStatement);
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_VirtualTableWithColumnInLeftSourceTable_ShouldDropIndexOnLeftSourceTable()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    String columnName = "col1";

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col2", DataType.INT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(connection, leftSourceNamespace, leftSourceTable))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(connection, rightSourceNamespace, rightSourceTable))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.dropIndex(namespace, table, columnName);

    // Assert
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(leftSourceNamespace), eq(leftSourceTable));

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement).execute(captor.capture());
    assertThat(captor.getValue())
        .isEqualTo("DROP INDEX `index_ns_left_table_col1` ON `ns`.`left_table`");
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection),
            eq(leftSourceNamespace),
            eq(leftSourceTable),
            eq(columnName),
            eq(false));
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_VirtualTableWithColumnInRightSourceTable_ShouldDropIndexOnRightSourceTable()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    String columnName = "col2";

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("col2", DataType.INT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(connection, leftSourceNamespace, leftSourceTable))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(connection, rightSourceNamespace, rightSourceTable))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.dropIndex(namespace, table, columnName);

    // Assert
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(leftSourceNamespace), eq(leftSourceTable));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(rightSourceNamespace), eq(rightSourceTable));

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement).execute(captor.capture());
    assertThat(captor.getValue())
        .isEqualTo("DROP INDEX `index_ns_right_table_col2` ON `ns`.`right_table`");
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection),
            eq(rightSourceNamespace),
            eq(rightSourceTable),
            eq(columnName),
            eq(false));
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_VirtualTableWithPrimaryKeyColumn_ShouldDropIndexOnBothSourceTables()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    String columnName = "pk1";

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建VirtualTableInfo的mock对象
    when(virtualTableInfo.getLeftSourceNamespaceName()).thenReturn(leftSourceNamespace);
    when(virtualTableInfo.getLeftSourceTableName()).thenReturn(leftSourceTable);
    when(virtualTableInfo.getRightSourceNamespaceName()).thenReturn(rightSourceNamespace);
    when(virtualTableInfo.getRightSourceTableName()).thenReturn(rightSourceTable);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(virtualTableInfo);

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.INT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addColumn("pk1", DataType.INT)
            .addColumn("col2", DataType.INT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(connection, leftSourceNamespace, leftSourceTable))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(connection, rightSourceNamespace, rightSourceTable))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    admin.dropIndex(namespace, table, columnName);

    // Assert
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(leftSourceNamespace), eq(leftSourceTable));
    verify(tableMetadataService)
        .getTableMetadata(eq(connection), eq(rightSourceNamespace), eq(rightSourceTable));

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(statement, times(2)).execute(captor.capture());
    assertThat(captor.getAllValues())
        .containsExactly(
            "DROP INDEX `index_ns_left_table_pk1` ON `ns`.`left_table`",
            "DROP INDEX `index_ns_right_table_pk1` ON `ns`.`right_table`");
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection),
            eq(leftSourceNamespace),
            eq(leftSourceTable),
            eq(columnName),
            eq(false));
    verify(tableMetadataService)
        .updateTableMetadata(
            eq(connection),
            eq(rightSourceNamespace),
            eq(rightSourceTable),
            eq(columnName),
            eq(false));
  }

  @Test // JUnit5测试方法注解
  public void dropIndex_VirtualTableWithSQLException_ShouldThrowExecutionException()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String columnName = "col1";

    when(dataSource.getConnection()).thenReturn(connection);

    SQLException sqlException = new SQLException("SQL error occurred");
    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(() -> admin.dropIndex(namespace, table, columnName))
        .isInstanceOf(ExecutionException.class)
        .hasMessageContaining("Dropping the secondary index")
        .hasMessageContaining(columnName)
        .hasMessageContaining(getFullTableName(namespace, table))
        .hasCause(sqlException);
  }

  @Test // JUnit5测试方法注解
  public void addNewColumnToTable_ForMysql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    addNewColumnToTable_ForX_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "ALTER TABLE `ns`.`table` ADD `c2` INT",
        "DELETE FROM `" + METADATA_SCHEMA + "`.`metadata` WHERE `full_table_name` = 'ns.table'",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table','c2','INT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void addNewColumnToTable_ForOracle_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    addNewColumnToTable_ForX_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" ADD \"c2\" NUMBER(10)",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c2','INT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void addNewColumnToTable_ForPostgresql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    addNewColumnToTable_ForX_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" ADD \"c2\" INT",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c2','INT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void addNewColumnToTable_ForSqlServer_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    addNewColumnToTable_ForX_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC",
        "ALTER TABLE [ns].[table] ADD [c2] INT",
        "DELETE FROM [" + METADATA_SCHEMA + "].[metadata] WHERE [full_table_name] = 'ns.table'",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table','c2','INT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void addNewColumnToTable_ForSqlite_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    addNewColumnToTable_ForX_ShouldWorkProperly(
        RdbEngine.SQLITE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns$table\" ADD \"c2\" INT",
        "DELETE FROM \"" + METADATA_SCHEMA + "$metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,FALSE,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('ns.table','c2','INT',NULL,NULL,FALSE,2)");
  }

  @Test // JUnit5测试方法注解
  public void addNewColumnToTable_ForDb2_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    addNewColumnToTable_ForX_ShouldWorkProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" ADD \"c2\" INT",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c2','INT',NULL,NULL,false,2)");
  }

  private void addNewColumnToTable_ForX_ShouldWorkProperly(
      RdbEngine rdbEngine, String expectedGetMetadataStatement, String... expectedSqlStatements)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "table"; // 测试用的表名称
    String currentColumn = "c1";
    String newColumn = "c2";

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                currentColumn, DataType.TEXT.toString(), "PARTITION", null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);

    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    List<Statement> expectedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      Statement expectedStatement = mock(Statement.class);
      expectedStatements.add(expectedStatement);
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            expectedStatements.get(0),
            expectedStatements.subList(1, expectedStatements.size()).toArray(new Statement[0]));

    when(dataSource.getConnection()).thenReturn(connection);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.addNewColumnToTable(namespace, table, newColumn, DataType.INT);

    // Assert
    verify(selectStatement).setString(1, getFullTableName(namespace, table));
    verify(connection).prepareStatement(expectedGetMetadataStatement);
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(expectedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void dropColumnFromTable_ForMysql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    dropColumnFromTable_ForX_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "ALTER TABLE `ns`.`table` DROP COLUMN `c2`",
        "DELETE FROM `" + METADATA_SCHEMA + "`.`metadata` WHERE `full_table_name` = 'ns.table'",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)");
  }

  @Test // JUnit5测试方法注解
  public void dropColumnFromTable_ForOracle_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    dropColumnFromTable_ForX_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" DROP COLUMN \"c2\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)");
  }

  @Test // JUnit5测试方法注解
  public void dropColumnFromTable_ForPostgresql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    dropColumnFromTable_ForX_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" DROP COLUMN \"c2\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)");
  }

  @Test // JUnit5测试方法注解
  public void dropColumnFromTable_ForSqlServer_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    dropColumnFromTable_ForX_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC",
        "ALTER TABLE [ns].[table] DROP COLUMN [c2]",
        "DELETE FROM [" + METADATA_SCHEMA + "].[metadata] WHERE [full_table_name] = 'ns.table'",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)");
  }

  @Test // JUnit5测试方法注解
  public void dropColumnFromTable_ForSqlite_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    dropColumnFromTable_ForX_ShouldWorkProperly(
        RdbEngine.SQLITE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns$table\" DROP COLUMN \"c2\"",
        "DELETE FROM \"" + METADATA_SCHEMA + "$metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,FALSE,1)");
  }

  @Test // JUnit5测试方法注解
  public void dropColumnFromTable_ForDb2_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    dropColumnFromTable_ForX_ShouldWorkProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" DROP COLUMN \"c2\"",
        "CALL SYSPROC.ADMIN_CMD('REORG TABLE \"ns\".\"table\"')",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)");
  }

  private void dropColumnFromTable_ForX_ShouldWorkProperly(
      RdbEngine rdbEngine, String expectedGetMetadataStatement, String... expectedSqlStatements)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "table"; // 测试用的表名称
    String column1 = "c1";
    String column2 = "c2";

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                column1, DataType.TEXT.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                column2, DataType.INT.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);

    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    List<Statement> expectedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      Statement expectedStatement = mock(Statement.class);
      expectedStatements.add(expectedStatement);
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            expectedStatements.get(0),
            expectedStatements.subList(1, expectedStatements.size()).toArray(new Statement[0]));

    when(dataSource.getConnection()).thenReturn(connection);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.dropColumnFromTable(namespace, table, column2);

    // Assert
    verify(selectStatement).setString(1, getFullTableName(namespace, table));
    verify(connection).prepareStatement(expectedGetMetadataStatement);
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(expectedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void renameColumn_ForMysql_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameColumn_ForX_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "ALTER TABLE `ns`.`table` CHANGE COLUMN `c2` `c3` INT",
        "DELETE FROM `" + METADATA_SCHEMA + "`.`metadata` WHERE `full_table_name` = 'ns.table'",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table','c3','INT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameColumn_ForOracle_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameColumn_ForX_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" RENAME COLUMN \"c2\" TO \"c3\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c3','INT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameColumn_ForPostgresql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    renameColumn_ForX_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" RENAME COLUMN \"c2\" TO \"c3\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c3','INT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameColumn_ForSqlServer_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    renameColumn_ForX_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC",
        "EXEC sp_rename '[ns].[table].[c2]', 'c3', 'COLUMN'",
        "DELETE FROM [" + METADATA_SCHEMA + "].[metadata] WHERE [full_table_name] = 'ns.table'",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table','c3','INT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameColumn_ForSqlite_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameColumn_ForX_ShouldWorkProperly(
        RdbEngine.SQLITE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns$table\" RENAME COLUMN \"c2\" TO \"c3\"",
        "DELETE FROM \"" + METADATA_SCHEMA + "$metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,FALSE,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('ns.table','c3','INT',NULL,NULL,FALSE,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameColumn_ForDb2_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameColumn_ForX_ShouldWorkProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" RENAME COLUMN \"c2\" TO \"c3\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c3','INT',NULL,NULL,false,2)");
  }

  private void renameColumn_ForX_ShouldWorkProperly(
      RdbEngine rdbEngine, String expectedGetMetadataStatement, String... expectedSqlStatements)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "table"; // 测试用的表名称
    String columnName1 = "c1";
    String columnName2 = "c2";
    String columnName3 = "c3";

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName1, DataType.TEXT.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName2, DataType.INT.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);

    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    List<Statement> expectedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      Statement expectedStatement = mock(Statement.class);
      expectedStatements.add(expectedStatement);
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            expectedStatements.get(0),
            expectedStatements.subList(1, expectedStatements.size()).toArray(new Statement[0]));

    when(dataSource.getConnection()).thenReturn(connection);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.renameColumn(namespace, table, columnName2, columnName3);

    // Assert
    verify(selectStatement).setString(1, getFullTableName(namespace, table));
    verify(connection).prepareStatement(expectedGetMetadataStatement);
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(expectedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void alterColumnType_ForMysql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    alterColumnType_ForX_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "ALTER TABLE `ns`.`table` MODIFY `c2` BIGINT",
        "DELETE FROM `" + METADATA_SCHEMA + "`.`metadata` WHERE `full_table_name` = 'ns.table'",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table','c2','BIGINT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void alterColumnType_ForOracle_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    alterColumnType_ForX_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" MODIFY ( \"c2\" NUMBER(16) )",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c2','BIGINT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void alterColumnType_ForPostgresql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    alterColumnType_ForX_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" ALTER COLUMN \"c2\" TYPE BIGINT",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c2','BIGINT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void alterColumnType_ForSqlServer_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    alterColumnType_ForX_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC",
        "ALTER TABLE [ns].[table] ALTER COLUMN [c2] BIGINT",
        "DELETE FROM [" + METADATA_SCHEMA + "].[metadata] WHERE [full_table_name] = 'ns.table'",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table','c2','BIGINT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void alterColumnType_ForSqlite_ShouldThrowUnsupportedOperationException()
      throws SQLException {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "table"; // 测试用的表名称
    String columnName1 = "c1";
    String columnName2 = "c2";

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName1, DataType.TEXT.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName2, DataType.INT.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    when(dataSource.getConnection()).thenReturn(connection);
    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.SQLITE);

    // Act Assert
    assertThatThrownBy(() -> admin.alterColumnType(namespace, table, columnName1, DataType.BIGINT))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessage(CoreError.JDBC_SQLITE_ALTER_COLUMN_TYPE_NOT_SUPPORTED.buildMessage());
  }

  @Test // JUnit5测试方法注解
  public void alterColumnType_ForDb2_ShouldWorkProperly() throws SQLException, ExecutionException {
    alterColumnType_ForX_ShouldWorkProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" ALTER COLUMN \"c2\" SET DATA TYPE BIGINT",
        "CALL SYSPROC.ADMIN_CMD('REORG TABLE \"ns\".\"table\"')",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table','c2','BIGINT',NULL,NULL,false,2)");
  }

  private void alterColumnType_ForX_ShouldWorkProperly(
      RdbEngine rdbEngine, String expectedGetMetadataStatement, String... expectedSqlStatements)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "table"; // 测试用的表名称
    String columnName1 = "c1";
    String columnName2 = "c2";

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName1, DataType.TEXT.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName2, DataType.INT.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);

    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    List<Statement> expectedStatements = new ArrayList<>();
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      Statement expectedStatement = mock(Statement.class);
      expectedStatements.add(expectedStatement);
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            expectedStatements.get(0),
            expectedStatements.subList(1, expectedStatements.size()).toArray(new Statement[0]));

    when(dataSource.getConnection()).thenReturn(connection);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.alterColumnType(namespace, table, columnName2, DataType.BIGINT);

    // Assert
    verify(selectStatement).setString(1, getFullTableName(namespace, table));
    verify(connection).prepareStatement(expectedGetMetadataStatement);
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      verify(expectedStatements.get(i)).execute(expectedSqlStatements[i]);
    }
  }

  @Test // JUnit5测试方法注解
  public void renameTable_ForMysql_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameTable_ForX_ShouldWorkProperly(
        RdbEngine.MYSQL,
        "SELECT `column_name`,`data_type`,`key_type`,`clustering_order`,`indexed` FROM `"
            + METADATA_SCHEMA
            + "`.`metadata` WHERE `full_table_name`=? ORDER BY `ordinal_position` ASC",
        "ALTER TABLE `ns`.`table` RENAME TO `ns`.`table_new`",
        "DELETE FROM `" + METADATA_SCHEMA + "`.`metadata` WHERE `full_table_name` = 'ns.table'",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table_new','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO `"
            + METADATA_SCHEMA
            + "`.`metadata` VALUES ('ns.table_new','c2','INT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameTable_ForOracle_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameTable_ForX_ShouldWorkProperly(
        RdbEngine.ORACLE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" RENAME TO \"table_new\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table_new','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table_new','c2','INT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameTable_ForPostgresql_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    renameTable_ForX_ShouldWorkProperly(
        RdbEngine.POSTGRESQL,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns\".\"table\" RENAME TO \"table_new\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table_new','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table_new','c2','INT',NULL,NULL,false,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameTable_ForSqlServer_ShouldWorkProperly()
      throws SQLException, ExecutionException {
    renameTable_ForX_ShouldWorkProperly(
        RdbEngine.SQL_SERVER,
        "SELECT [column_name],[data_type],[key_type],[clustering_order],[indexed] FROM ["
            + METADATA_SCHEMA
            + "].[metadata] WHERE [full_table_name]=? ORDER BY [ordinal_position] ASC",
        "EXEC sp_rename '[ns].[table]', 'table_new'",
        "DELETE FROM [" + METADATA_SCHEMA + "].[metadata] WHERE [full_table_name] = 'ns.table'",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table_new','c1','TEXT','PARTITION',NULL,0,1)",
        "INSERT INTO ["
            + METADATA_SCHEMA
            + "].[metadata] VALUES ('ns.table_new','c2','INT',NULL,NULL,0,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameTable_ForSqlite_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameTable_ForX_ShouldWorkProperly(
        RdbEngine.SQLITE,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "$metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "ALTER TABLE \"ns$table\" RENAME TO \"ns$table_new\"",
        "DELETE FROM \"" + METADATA_SCHEMA + "$metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('ns.table_new','c1','TEXT','PARTITION',NULL,FALSE,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "$metadata\" VALUES ('ns.table_new','c2','INT',NULL,NULL,FALSE,2)");
  }

  @Test // JUnit5测试方法注解
  public void renameTable_ForDb2_ShouldWorkProperly() throws SQLException, ExecutionException {
    renameTable_ForX_ShouldWorkProperly(
        RdbEngine.DB2,
        "SELECT \"column_name\",\"data_type\",\"key_type\",\"clustering_order\",\"indexed\" FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\"=? ORDER BY \"ordinal_position\" ASC",
        "RENAME \"ns\".\"table\" TO \"table_new\"",
        "DELETE FROM \""
            + METADATA_SCHEMA
            + "\".\"metadata\" WHERE \"full_table_name\" = 'ns.table'",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table_new','c1','TEXT','PARTITION',NULL,false,1)",
        "INSERT INTO \""
            + METADATA_SCHEMA
            + "\".\"metadata\" VALUES ('ns.table_new','c2','INT',NULL,NULL,false,2)");
  }

  private void renameTable_ForX_ShouldWorkProperly(
      RdbEngine rdbEngine, String expectedGetMetadataStatement, String... expectedSqlStatements)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "table"; // 测试用的表名称
    String columnName1 = "c1";
    String columnName2 = "c2";

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet1 =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName1, DataType.TEXT.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                columnName2, DataType.INT.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet1);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    List<Statement> expectedStatements = new ArrayList<>();
    for (String expectedSqlStatement : expectedSqlStatements) {
      Statement mock = mock(Statement.class);
      expectedStatements.add(mock);
      if (expectedSqlStatement.startsWith("SELECT DISTINCT ")) {
        ResultSet resultSet2 = mock(ResultSet.class);
        when(resultSet2.next()).thenReturn(true);
        when(mock.executeQuery(any())).thenReturn(resultSet2);
      }
    }
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            expectedStatements.get(0),
            expectedStatements.subList(1, expectedStatements.size()).toArray(new Statement[0]));

    when(dataSource.getConnection()).thenReturn(connection);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.renameTable(namespace, table, "table_new");

    // Assert
    verify(selectStatement).setString(1, getFullTableName(namespace, table));
    verify(connection).prepareStatement(expectedGetMetadataStatement);
    for (int i = 0; i < expectedSqlStatements.length; i++) {
      if (expectedSqlStatements[i].startsWith("SELECT DISTINCT ")) {
        verify(expectedStatements.get(i)).executeQuery(expectedSqlStatements[i]);
      } else {
        verify(expectedStatements.get(i)).execute(expectedSqlStatements[i]);
      }
    }
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceNames_forMysql_ShouldReturnNamespaceNames() throws Exception {
    getNamespaceNames_forX_ShouldReturnNamespaceNames(
        RdbEngine.MYSQL, "SELECT * FROM `" + METADATA_SCHEMA + "`.`namespaces`");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceNames_forPostgresql_ShouldReturnNamespaceNames() throws Exception {
    getNamespaceNames_forX_ShouldReturnNamespaceNames(
        RdbEngine.POSTGRESQL, "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceNames_forSqlServer_ShouldReturnNamespaceNames() throws Exception {
    getNamespaceNames_forX_ShouldReturnNamespaceNames(
        RdbEngine.SQL_SERVER, "SELECT * FROM [" + METADATA_SCHEMA + "].[namespaces]");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceNames_forOracle_ShouldReturnNamespaceNames() throws Exception {
    getNamespaceNames_forX_ShouldReturnNamespaceNames(
        RdbEngine.ORACLE, "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceNames_forSqlLite_ShouldReturnNamespaceNames() throws Exception {
    getNamespaceNames_forX_ShouldReturnNamespaceNames(
        RdbEngine.SQLITE, "SELECT * FROM \"" + METADATA_SCHEMA + "$" + "namespaces\"");
  }

  @Test // JUnit5测试方法注解
  public void getNamespaceNames_forDb2_ShouldReturnNamespaceNames() throws Exception {
    getNamespaceNames_forX_ShouldReturnNamespaceNames(
        RdbEngine.DB2, "SELECT * FROM \"" + METADATA_SCHEMA + "\".\"namespaces\"");
  }

  private void getNamespaceNames_forX_ShouldReturnNamespaceNames(
      RdbEngine rdbEngine, String expectedSelectStatement) throws Exception {
    // Arrange
    String namespace1 = "ns1";
    String namespace2 = "ns2";
    ResultSet resultSet =
        mockResultSet(
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(namespace1),
            new SelectNamespaceNameFromNamespaceTableResultSetMocker.Row(namespace2));
    PreparedStatement mockPreparedStatement = mock(PreparedStatement.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.prepareStatement(anyString())).thenReturn(mockPreparedStatement);
    when(mockPreparedStatement.executeQuery()).thenReturn(resultSet);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    Set<String> actualNamespaceNames = admin.getNamespaceNames();

    // Assert
    if (rdbEngine == RdbEngine.MYSQL || rdbEngine == RdbEngine.SQLITE) { // MySQL和SQLite不需要设置只读模式
      verify(connection, never()).setReadOnly(anyBoolean()); // 验证从未调用setReadOnly方法
    } else {
      verify(connection).setReadOnly(true); // 验证调用了setReadOnly(true)方法
    }
    verify(connection).prepareStatement(expectedSelectStatement);
    verify(mockPreparedStatement).executeQuery();
    assertThat(actualNamespaceNames).containsOnly(namespace1, namespace2);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(
      value = RdbEngine.class,
      mode = Mode.EXCLUDE,
      names = {
        "SQLITE",
      })
  public void getImportTableMetadata_ForXBesidesSqlite_ShouldWorkProperly(RdbEngine rdbEngine)
      throws SQLException, ExecutionException {
    String expectedCheckTableExistStatement = prepareSqlForTableCheck(rdbEngine, NAMESPACE, TABLE);

    // Arrange
    Statement checkTableExistStatement = mock(Statement.class);
    DatabaseMetaData metadata = mock(DatabaseMetaData.class);
    ResultSet primaryKeyResults = mock(ResultSet.class);
    ResultSet columnResults = mock(ResultSet.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(checkTableExistStatement); // 设置createStatement返回模拟的Statement
    when(connection.getMetaData()).thenReturn(metadata);
    when(primaryKeyResults.next()).thenReturn(true).thenReturn(true).thenReturn(false);
    when(primaryKeyResults.getString(JDBC_COL_COLUMN_NAME)).thenReturn("pk1").thenReturn("pk2");
    when(columnResults.next())
        .thenAnswer(
            new Answer<Boolean>() {
              private int i = 0;

              @Override
              public Boolean answer(InvocationOnMock invocation) {
                // two primary key columns + one regular column
                return i++ < 3;
              }
            });
    when(columnResults.getString(JDBC_COL_COLUMN_NAME))
        .thenReturn("pk1")
        .thenReturn("pk2")
        .thenReturn("col");
    when(columnResults.getInt(JDBC_COL_DATA_TYPE))
        .thenReturn(Types.VARCHAR)
        .thenReturn(Types.VARCHAR)
        .thenReturn(Types.REAL);
    when(columnResults.getString(JDBC_COL_TYPE_NAME))
        .thenReturn("VARCHAR")
        .thenReturn("VARCHAR")
        .thenReturn("");
    when(columnResults.getInt(JDBC_COL_COLUMN_SIZE)).thenReturn(0).thenReturn(0).thenReturn(0);
    when(columnResults.getInt(JDBC_COL_DECIMAL_DIGITS)).thenReturn(0).thenReturn(0).thenReturn(0);
    RdbEngineStrategy rdbEngineStrategy = spy(getRdbEngineStrategy(rdbEngine));
    if (rdbEngineStrategy instanceof RdbEngineMysql) {
      when(metadata.getPrimaryKeys(NAMESPACE, NAMESPACE, TABLE)).thenReturn(primaryKeyResults);
      when(metadata.getColumns(NAMESPACE, NAMESPACE, TABLE, "%")).thenReturn(columnResults);
    } else {
      when(metadata.getPrimaryKeys(null, NAMESPACE, TABLE)).thenReturn(primaryKeyResults);
      when(metadata.getColumns(null, NAMESPACE, TABLE, "%")).thenReturn(columnResults);
    }

    Map<String, DataType> expectedColumns = new LinkedHashMap<>();
    expectedColumns.put("pk1", DataType.TEXT);
    expectedColumns.put("pk2", DataType.TEXT);
    expectedColumns.put("col", DataType.FLOAT);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngineStrategy);
    String description = "database engine specific test failed: " + rdbEngine;
    Map<String, DataType> overrideColumnsType = ImmutableMap.of("col", DataType.FLOAT);

    // Act
    TableMetadata actual = admin.getImportTableMetadata(NAMESPACE, TABLE, overrideColumnsType);

    // Assert
    verify(checkTableExistStatement, description(description))
        .execute(expectedCheckTableExistStatement);
    assertThat(actual.getPartitionKeyNames()).hasSameElementsAs(ImmutableSet.of("pk1", "pk2"));
    assertThat(actual.getColumnDataTypes()).containsExactlyEntriesOf(expectedColumns);
    if (rdbEngine == RdbEngine.MYSQL) {
      verify(connection, never()).setReadOnly(anyBoolean()); // 验证从未调用setReadOnly方法
    } else {
      verify(connection).setReadOnly(true); // 验证调用了setReadOnly(true)方法
    }
    verify(rdbEngineStrategy)
        .getDataTypeForScalarDb(
            any(JDBCType.class),
            anyString(),
            anyInt(),
            anyInt(),
            eq(getFullTableName(NAMESPACE, TABLE) + " pk1"),
            eq(null));
    verify(rdbEngineStrategy)
        .getDataTypeForScalarDb(
            any(JDBCType.class),
            anyString(),
            anyInt(),
            anyInt(),
            eq(getFullTableName(NAMESPACE, TABLE) + " pk2"),
            eq(null));
    verify(rdbEngineStrategy)
        .getDataTypeForScalarDb(
            any(JDBCType.class),
            anyString(),
            anyInt(),
            anyInt(),
            eq(getFullTableName(NAMESPACE, TABLE) + " col"),
            eq(DataType.FLOAT));
  }

  @Test // JUnit5测试方法注解
  public void getImportTableMetadata_PrimaryKeyNotExistsForX_ShouldThrowExecutionException()
      throws SQLException {
    for (RdbEngine rdbEngine : RDB_ENGINES.keySet()) { // 遍历所有支持的数据库引擎
      if (!rdbEngine.equals(RdbEngine.SQLITE)) {
        getImportTableMetadata_PrimaryKeyNotExistsForX_ShouldThrowIllegalStateException(
            rdbEngine, prepareSqlForTableCheck(rdbEngine, NAMESPACE, TABLE));
      }
    }
  }

  @Test // JUnit5测试方法注解
  public void getImportTableMetadata_WithNonExistingTableForX_ShouldThrowIllegalArgumentException()
      throws SQLException {
    for (RdbEngine rdbEngine : RDB_ENGINES.keySet()) { // 遍历所有支持的数据库引擎
      if (!rdbEngine.equals(RdbEngine.SQLITE)) {
        getImportTableMetadata_WithNonExistingTableForX_ShouldThrowIllegalArgumentException(
            rdbEngine, prepareSqlForTableCheck(rdbEngine, NAMESPACE, TABLE));
      }
    }
  }

  private void getImportTableMetadata_WithNonExistingTableForX_ShouldThrowIllegalArgumentException(
      RdbEngine rdbEngine, String expectedCheckTableExistStatement) throws SQLException {
    // Arrange
    Statement checkTableExistStatement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(checkTableExistStatement); // 设置createStatement返回模拟的Statement
    when(dataSource.getConnection()).thenReturn(connection);

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    SQLException sqlException = mock(SQLException.class); // 创建SQLException的mock对象
    mockUndefinedTableError(rdbEngine, sqlException); // 设置模拟的表不存在错误
    when(checkTableExistStatement.execute(any())).thenThrow(sqlException); // 抛出表不存在异常

    // Act Assert
    assertThatThrownBy(() -> admin.getImportTableMetadata(NAMESPACE, TABLE, Collections.emptyMap()))
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
    verify(
            checkTableExistStatement,
            description("database engine specific test failed: " + rdbEngine))
        .execute(expectedCheckTableExistStatement);
  }

  private void getImportTableMetadata_PrimaryKeyNotExistsForX_ShouldThrowIllegalStateException(
      RdbEngine rdbEngine, String expectedCheckTableExistStatement) throws SQLException {
    // Arrange
    Statement checkTableExistStatement = mock(Statement.class);
    DatabaseMetaData metadata = mock(DatabaseMetaData.class);
    ResultSet primaryKeyResults = mock(ResultSet.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(checkTableExistStatement); // 设置createStatement返回模拟的Statement
    when(connection.getMetaData()).thenReturn(metadata);
    when(primaryKeyResults.next()).thenReturn(false);
    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(rdbEngine);
    if (rdbEngineStrategy instanceof RdbEngineMysql) {
      when(metadata.getPrimaryKeys(NAMESPACE, NAMESPACE, TABLE)).thenReturn(primaryKeyResults);
    } else {
      when(metadata.getPrimaryKeys(null, NAMESPACE, TABLE)).thenReturn(primaryKeyResults);
    }

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    String description = "database engine specific test failed: " + rdbEngine;

    // Act
    Throwable thrown =
        catchThrowable(
            () -> admin.getImportTableMetadata(NAMESPACE, TABLE, Collections.emptyMap()));

    // Assert
    verify(checkTableExistStatement, description(description))
        .execute(expectedCheckTableExistStatement);
    assertThat(thrown).as(description).isInstanceOf(IllegalStateException.class);
  }

  @Test // JUnit5测试方法注解
  public void getImportTableMetadata_UnsupportedDataTypeGivenForX_ShouldThrowExecutionException()
      throws SQLException {
    for (RdbEngine rdbEngine : RDB_ENGINES.keySet()) { // 遍历所有支持的数据库引擎
      if (!rdbEngine.equals(RdbEngine.SQLITE)) {
        getImportTableMetadata_UnsupportedDataTypeGivenForX_ShouldThrowExecutionException(
            rdbEngine, prepareSqlForTableCheck(rdbEngine, NAMESPACE, TABLE));
      }
    }
  }

  private void getImportTableMetadata_UnsupportedDataTypeGivenForX_ShouldThrowExecutionException(
      RdbEngine rdbEngine, String expectedCheckTableExistStatement) throws SQLException {
    // Arrange
    Statement checkTableExistStatement = mock(Statement.class);
    DatabaseMetaData metadata = mock(DatabaseMetaData.class);
    ResultSet primaryKeyResults = mock(ResultSet.class);
    ResultSet columnResults = mock(ResultSet.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(checkTableExistStatement); // 设置createStatement返回模拟的Statement
    when(connection.getMetaData()).thenReturn(metadata);
    when(primaryKeyResults.next()).thenReturn(true).thenReturn(false);
    when(primaryKeyResults.getString(JDBC_COL_COLUMN_NAME)).thenReturn("pk1");
    when(columnResults.next()).thenReturn(true).thenReturn(false);
    when(columnResults.getString(JDBC_COL_COLUMN_NAME)).thenReturn("pk1");
    when(columnResults.getInt(JDBC_COL_DATA_TYPE)).thenReturn(Types.OTHER);
    when(columnResults.getString(JDBC_COL_TYPE_NAME)).thenReturn("any_unsupported_type");
    when(columnResults.getInt(JDBC_COL_COLUMN_SIZE)).thenReturn(0);
    when(columnResults.getInt(JDBC_COL_DECIMAL_DIGITS)).thenReturn(0);

    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(rdbEngine);
    if (rdbEngineStrategy instanceof RdbEngineMysql) {
      when(metadata.getPrimaryKeys(NAMESPACE, NAMESPACE, TABLE)).thenReturn(primaryKeyResults);
      when(metadata.getColumns(NAMESPACE, NAMESPACE, TABLE, "%")).thenReturn(columnResults);
    } else {
      when(metadata.getPrimaryKeys(null, NAMESPACE, TABLE)).thenReturn(primaryKeyResults);
      when(metadata.getColumns(null, NAMESPACE, TABLE, "%")).thenReturn(columnResults);
    }

    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    String description = "database engine specific test failed: " + rdbEngine;

    // Act
    Throwable thrown =
        catchThrowable(
            () -> admin.getImportTableMetadata(NAMESPACE, TABLE, Collections.emptyMap()));

    // Assert
    verify(checkTableExistStatement, description(description))
        .execute(expectedCheckTableExistStatement);
    assertThat(thrown).as(description).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(
      value = RdbEngine.class,
      mode = Mode.EXCLUDE,
      names = {
        "SQLITE",
      })
  public void importTable_ForXBesidesSqlite_ShouldWorkProperly(RdbEngine rdbEngine)
      throws SQLException, ExecutionException {
    // Arrange
    JdbcAdmin adminSpy = spy(createJdbcAdminFor(rdbEngine));

    when(dataSource.getConnection()).thenReturn(connection);
    Statement mockStatement = mock(Statement.class);
    when(connection.createStatement()).thenReturn(mockStatement); // 设置createStatement返回模拟的Statement
    TableMetadata importedTableMetadata = mock(TableMetadata.class);
    doReturn(importedTableMetadata)
        .when(adminSpy)
        .getImportTableMetadata(anyString(), anyString(), anyMap());
    doNothing().when(adminSpy).createNamespacesTableIfNotExists(connection);
    doNothing().when(adminSpy).upsertIntoNamespacesTable(any(), anyString());
    doNothing()
        .when(adminSpy)
        .addTableMetadata(any(), anyString(), anyString(), any(), anyBoolean(), anyBoolean());

    // Act
    adminSpy.importTable(NAMESPACE, TABLE, Collections.emptyMap(), Collections.emptyMap());

    // Assert
    verify(adminSpy).getImportTableMetadata(NAMESPACE, TABLE, Collections.emptyMap());
    verify(adminSpy).createNamespacesTableIfNotExists(connection);
    verify(adminSpy).upsertIntoNamespacesTable(connection, NAMESPACE);
    verify(adminSpy)
        .addTableMetadata(connection, NAMESPACE, TABLE, importedTableMetadata, true, false);
  }

  @Test // JUnit5测试方法注解
  public void importTable_ForSQLite_ShouldThrowUnsupportedOperationException() {
    // Arrange
    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.SQLITE);

    // Act
    Throwable thrown =
        catchThrowable(() -> admin.importTable(NAMESPACE, TABLE, Collections.emptyMap()));

    // Assert
    assertThat(thrown).isInstanceOf(UnsupportedOperationException.class);
  }

  private String prepareSqlForTableCheck(RdbEngine rdbEngine, String namespace, String table) {
    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(rdbEngine);
    StringBuilder sql =
        new StringBuilder("SELECT ")
            .append(rdbEngine.equals(RdbEngine.SQL_SERVER) ? "TOP 1 1" : "1")
            .append(" FROM ")
            .append(rdbEngineStrategy.encloseFullTableName(namespace, table));

    switch (rdbEngine) { // 根据不同的数据库引擎类型设置不同的错误码
      case ORACLE:
        sql.append(" FETCH FIRST 1 ROWS ONLY");
        break;
      case SQL_SERVER:
        break;
      default:
        sql.append(" LIMIT 1");
    }

    return sql.toString();
  }

  private RdbEngineStrategy getRdbEngineStrategy(RdbEngine rdbEngine) {
    RdbEngineStrategy engine = RDB_ENGINES.get(rdbEngine);
    if (engine == null) {
      throw new AssertionError("RdbEngineStrategy not found for " + rdbEngine);
    }
    return engine;
  }

  @Test // JUnit5测试方法注解
  public void repairNamespace_forMysql_shouldCreateNamespaceIfNotExistsAndUpsertMetadata()
      throws ExecutionException, SQLException {
    repairNamespace_forX_shouldWorkProperly(
        RdbEngine.MYSQL,
        Collections.singletonList("CREATE SCHEMA IF NOT EXISTS `my_ns`"),
        Collections.singletonList("CREATE SCHEMA IF NOT EXISTS `" + METADATA_SCHEMA + "`"),
        "SELECT 1 FROM `scalardb`.`namespaces` LIMIT 1",
        "CREATE TABLE IF NOT EXISTS `"
            + METADATA_SCHEMA
            + "`.`namespaces`(`namespace_name` VARCHAR(128), PRIMARY KEY (`namespace_name`))",
        "INSERT INTO `" + METADATA_SCHEMA + "`.`namespaces` VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void repairNamespace_forPostgresql_shouldCreateNamespaceIfNotExistsAndUpsertMetadata()
      throws ExecutionException, SQLException {
    repairNamespace_forX_shouldWorkProperly(
        RdbEngine.POSTGRESQL,
        Collections.singletonList("CREATE SCHEMA IF NOT EXISTS \"my_ns\""),
        Collections.singletonList("CREATE SCHEMA IF NOT EXISTS \"" + METADATA_SCHEMA + "\""),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void repairNamespace_forSqlServer_shouldCreateNamespaceIfNotExistsAndUpsertMetadata()
      throws ExecutionException, SQLException {
    repairNamespace_forX_shouldWorkProperly(
        RdbEngine.SQL_SERVER,
        Collections.singletonList("CREATE SCHEMA [my_ns]"),
        Collections.singletonList("CREATE SCHEMA [" + METADATA_SCHEMA + "]"),
        "SELECT TOP 1 1 FROM [" + METADATA_SCHEMA + "].[namespaces]",
        "CREATE TABLE ["
            + METADATA_SCHEMA
            + "].[namespaces]([namespace_name] VARCHAR(128), PRIMARY KEY ([namespace_name]))",
        "INSERT INTO [" + METADATA_SCHEMA + "].[namespaces] VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void repairNamespace_forOracle_shouldCreateNamespaceIfNotExistsAndUpsertMetadata()
      throws ExecutionException, SQLException {
    repairNamespace_forX_shouldWorkProperly(
        RdbEngine.ORACLE,
        Arrays.asList(
            "CREATE USER \"my_ns\" IDENTIFIED BY \"Oracle1234!@#$\"",
            "ALTER USER \"my_ns\" quota unlimited on USERS"),
        Arrays.asList(
            "CREATE USER \"" + METADATA_SCHEMA + "\" IDENTIFIED BY \"Oracle1234!@#$\"",
            "ALTER USER \"" + METADATA_SCHEMA + "\" quota unlimited on USERS"),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" FETCH FIRST 1 ROWS ONLY",
        "CREATE TABLE \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR2(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void repairNamespace_forDb2_shouldCreateNamespaceIfNotExistsAndUpsertMetadata()
      throws ExecutionException, SQLException {
    repairNamespace_forX_shouldWorkProperly(
        RdbEngine.DB2,
        Collections.singletonList("CREATE SCHEMA \"my_ns\""),
        Collections.singletonList("CREATE SCHEMA \"" + METADATA_SCHEMA + "\""),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128) NOT NULL, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void repairNamespace_forSqlite_shouldUpsertNamespaceMetadata()
      throws SQLException, ExecutionException {
    repairNamespace_forX_shouldWorkProperly(
        RdbEngine.SQLITE,
        Collections.emptyList(),
        Collections.emptyList(),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "$namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "$namespaces\"(\"namespace_name\" TEXT, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "$namespaces\" VALUES (?)");
  }

  private void repairNamespace_forX_shouldWorkProperly(
      RdbEngine rdbEngine,
      List<String> createSchemaIfNotExistsSqls,
      List<String> createMetadataSchemaSqls,
      String namespacesTableExistsSql,
      String createNamespacesTableSql,
      String insertNamespaceSql)
      throws SQLException, ExecutionException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    List<Statement> mockedCreateSchemaIfNotExistsStatements = new ArrayList<>();
    for (int i = 0; i < createSchemaIfNotExistsSqls.size(); i++) {
      mockedCreateSchemaIfNotExistsStatements.add(mock(Statement.class));
    }

    Statement mockedNamespacesTableExistsStatement = mock(Statement.class); // 创建mock的Statement用于检查命名空间表是否存在
    SQLException sqlException = mock(SQLException.class); // 创建SQLException的mock对象
    mockUndefinedTableError(rdbEngine, sqlException); // 设置模拟的表不存在错误
    when(mockedNamespacesTableExistsStatement.execute(namespacesTableExistsSql)) // 设置execute方法抛出SQLException
        .thenThrow(sqlException); // 抛出表不存在异常

    List<Statement> mockedCreateMetadataSchemaStatements = new ArrayList<>(); // 创建模拟的Statement列表用于创建元数据schema
    for (int i = 0; i < createMetadataSchemaSqls.size(); i++) {
      mockedCreateMetadataSchemaStatements.add(mock(Statement.class));
    }

    Statement mockedCreateNamespacesTableStatement = mock(Statement.class); // 创建mock的Statement用于创建命名空间表

    List<Statement> statementsMock =
        ImmutableList.<Statement>builder()
            .addAll(mockedCreateSchemaIfNotExistsStatements)
            .addAll(mockedCreateMetadataSchemaStatements) // 添加创建元数据schema的Statement
            .add(mockedNamespacesTableExistsStatement) // 添加检查命名空间表存在的Statement
            .add(mockedCreateNamespacesTableStatement) // 添加创建命名空间表的Statement
            .build(); // 构建对象

    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            statementsMock.get(0),
            statementsMock.subList(1, statementsMock.size()).toArray(new Statement[0]));

    PreparedStatement mockedInsertNamespaceStatement1 = mock(PreparedStatement.class); // 创建mock的PreparedStatement用于插入元数据schema
    PreparedStatement mockedInsertNamespaceStatement2 = mock(PreparedStatement.class); // 创建mock的PreparedStatement用于插入命名空间
    when(connection.prepareStatement(insertNamespaceSql)) // 设置prepareStatement返回模拟的PreparedStatement
        .thenReturn(mockedInsertNamespaceStatement1, mockedInsertNamespaceStatement2); // 依次返回两个PreparedStatement
    when(dataSource.getConnection()).thenReturn(connection);

    // Act
    admin.repairNamespace(namespace, Collections.emptyMap());

    // Assert
    for (int i = 0; i < createSchemaIfNotExistsSqls.size(); i++) {
      verify(mockedCreateSchemaIfNotExistsStatements.get(i))
          .execute(createSchemaIfNotExistsSqls.get(i));
    }
    for (int i = 0; i < createMetadataSchemaSqls.size(); i++) {
      verify(mockedCreateMetadataSchemaStatements.get(i)).execute(createMetadataSchemaSqls.get(i)); // 验证执行了对应的SQL语句
    }
    verify(mockedNamespacesTableExistsStatement).execute(namespacesTableExistsSql); // 验证执行了检查命名空间表存在的SQL
    verify(mockedCreateNamespacesTableStatement).execute(createNamespacesTableSql); // 验证执行了创建命名空间表的SQL
    verify(mockedInsertNamespaceStatement1).setString(1, METADATA_SCHEMA); // 验证设置了元数据schema名称
    verify(mockedInsertNamespaceStatement2).setString(1, namespace); // 验证设置了命名空间名称
    verify(mockedInsertNamespaceStatement1).execute(); // 验证执行了插入元数据schema的SQL
    verify(mockedInsertNamespaceStatement2).execute(); // 验证执行了插入命名空间的SQL
  }

  @Test // JUnit5测试方法注解
  public void repairNamespace_ForSqlite_withInvalidNamespaceName_ShouldThrowExecutionException() {
    // Arrange
    String namespace = "my$ns"; // contains namespace separator

    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.SQLITE);

    // Act
    // Assert
    assertThatThrownBy(() -> admin.repairNamespace(namespace, Collections.emptyMap()))
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // JUnit5测试方法注解
  public void upgrade_ForMysql_ShouldInsertAllNamespacesFromMetadataTable()
      throws SQLException, ExecutionException {
    upgrade_ForX_ShouldInsertAllNamespacesFromMetadataTable(
        RdbEngine.MYSQL,
        "SELECT 1 FROM `" + METADATA_SCHEMA + "`.`metadata` LIMIT 1",
        "SELECT DISTINCT `full_table_name` FROM `" + METADATA_SCHEMA + "`.`metadata`",
        ImmutableList.of("CREATE SCHEMA IF NOT EXISTS `" + METADATA_SCHEMA + "`"),
        "SELECT 1 FROM `" + METADATA_SCHEMA + "`.`namespaces` LIMIT 1",
        "CREATE TABLE IF NOT EXISTS `"
            + METADATA_SCHEMA
            + "`.`namespaces`(`namespace_name` VARCHAR(128), PRIMARY KEY (`namespace_name`))",
        "INSERT INTO `" + METADATA_SCHEMA + "`.`namespaces` VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void upgrade_ForPosgresql_ShouldInsertAllNamespacesFromMetadataTable()
      throws SQLException, ExecutionException {
    upgrade_ForX_ShouldInsertAllNamespacesFromMetadataTable(
        RdbEngine.POSTGRESQL,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"metadata\" LIMIT 1",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"",
        ImmutableList.of("CREATE SCHEMA IF NOT EXISTS \"" + METADATA_SCHEMA + "\""),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void upgrade_ForOracle_ShouldInsertAllNamespacesFromMetadataTable()
      throws SQLException, ExecutionException {
    upgrade_ForX_ShouldInsertAllNamespacesFromMetadataTable(
        RdbEngine.ORACLE,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"metadata\" FETCH FIRST 1 ROWS ONLY",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"",
        ImmutableList.of(
            "CREATE USER \"" + METADATA_SCHEMA + "\" IDENTIFIED BY \"Oracle1234!@#$\"",
            "ALTER USER \"" + METADATA_SCHEMA + "\" quota unlimited on USERS"),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" FETCH FIRST 1 ROWS ONLY",
        "CREATE TABLE \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR2(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void upgrade_ForSqlServer_ShouldInsertAllNamespacesFromMetadataTable()
      throws SQLException, ExecutionException {
    upgrade_ForX_ShouldInsertAllNamespacesFromMetadataTable(
        RdbEngine.SQL_SERVER,
        "SELECT TOP 1 1 FROM [" + METADATA_SCHEMA + "].[metadata]",
        "SELECT DISTINCT [full_table_name] FROM [" + METADATA_SCHEMA + "].[metadata]",
        ImmutableList.of("CREATE SCHEMA [" + METADATA_SCHEMA + "]"),
        "SELECT TOP 1 1 FROM [" + METADATA_SCHEMA + "].[namespaces]",
        "CREATE TABLE ["
            + METADATA_SCHEMA
            + "].[namespaces]([namespace_name] VARCHAR(128), PRIMARY KEY ([namespace_name]))",
        "INSERT INTO [" + METADATA_SCHEMA + "].[namespaces] VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void upgrade_ForSqlite_ShouldInsertAllNamespacesFromMetadataTable()
      throws SQLException, ExecutionException {
    upgrade_ForX_ShouldInsertAllNamespacesFromMetadataTable(
        RdbEngine.SQLITE,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "$metadata\" LIMIT 1",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "$metadata\"",
        Collections.emptyList(),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "$namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "$namespaces\"(\"namespace_name\" TEXT, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "$namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void upgrade_ForDb2_ShouldInsertAllNamespacesFromMetadataTable()
      throws SQLException, ExecutionException {
    upgrade_ForX_ShouldInsertAllNamespacesFromMetadataTable(
        RdbEngine.DB2,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"metadata\" LIMIT 1",
        "SELECT DISTINCT \"full_table_name\" FROM \"" + METADATA_SCHEMA + "\".\"metadata\"",
        ImmutableList.of("CREATE SCHEMA \"" + METADATA_SCHEMA + "\""),
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128) NOT NULL, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  private void upgrade_ForX_ShouldInsertAllNamespacesFromMetadataTable(
      RdbEngine rdbEngine,
      String tableMetadataExistStatement,
      String getTableMetadataNamespacesStatement,
      List<String> createMetadataNamespaceStatements,
      String namespacesTableExistsStatement,
      String createNamespaceTableStatement,
      String insertNamespaceStatement)
      throws SQLException, ExecutionException {
    // Arrange
    // Instantiate mocks
    Statement tableMetadataExistsStatementMock = mock(Statement.class);
    Statement getTableMetadataNamespacesStatementMock = mock(Statement.class);
    Statement namespacesTableExistsStatementMock = mock(Statement.class);
    List<Statement> createMetadataNamespaceStatementsMock =
        prepareMockStatements(createMetadataNamespaceStatements.size());
    Statement createNamespaceTableStatementMock = mock(Statement.class);
    PreparedStatement insertNamespacePrepStmt1 = mock(PreparedStatement.class);
    PreparedStatement insertNamespacePrepStmt2 = mock(PreparedStatement.class);
    PreparedStatement insertNamespacePrepStmt3 = mock(PreparedStatement.class);

    when(connection.prepareStatement(anyString()))
        .thenReturn(insertNamespacePrepStmt1, insertNamespacePrepStmt2, insertNamespacePrepStmt3);
    List<Statement> statementsMock =
        ImmutableList.<Statement>builder()
            .add(tableMetadataExistsStatementMock)
            .add(getTableMetadataNamespacesStatementMock)
            .addAll(createMetadataNamespaceStatementsMock)
            .add(namespacesTableExistsStatementMock)
            .add(createNamespaceTableStatementMock)
            .build(); // 构建对象

    // Prepare calls
    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(
            statementsMock.get(0),
            statementsMock.subList(1, statementsMock.size()).toArray(new Statement[0]));
    Connection connection2 = mock(Connection.class);
    when(dataSource.getConnection()).thenReturn(connection, connection2);

    SQLException sqlException = mock(SQLException.class); // 创建SQLException的mock对象
    mockUndefinedTableError(rdbEngine, sqlException); // 设置模拟的表不存在错误
    when(namespacesTableExistsStatementMock.execute(anyString())).thenThrow(sqlException); // 抛出表不存在异常

    ResultSet resultSet1 =
        mockResultSet(
            new SelectFullTableNameFromMetadataTableResultSetMocker.Row("ns1.tbl1"),
            new SelectFullTableNameFromMetadataTableResultSetMocker.Row("ns1.tbl2"),
            new SelectFullTableNameFromMetadataTableResultSetMocker.Row("ns2.tbl3"));
    when(getTableMetadataNamespacesStatementMock.executeQuery(anyString())).thenReturn(resultSet1);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.upgrade(Collections.emptyMap());

    // Assert
    verify(tableMetadataExistsStatementMock).execute(tableMetadataExistStatement);
    verify(getTableMetadataNamespacesStatementMock)
        .executeQuery(getTableMetadataNamespacesStatement);
    for (int i = 0; i < createMetadataNamespaceStatementsMock.size(); i++) {
      verify(createMetadataNamespaceStatementsMock.get(i))
          .execute(createMetadataNamespaceStatements.get(i));
    }
    verify(namespacesTableExistsStatementMock).execute(namespacesTableExistsStatement);
    verify(createNamespaceTableStatementMock).execute(createNamespaceTableStatement);
    verify(connection, times(3)).prepareStatement(insertNamespaceStatement);
    verify(insertNamespacePrepStmt1).setString(1, METADATA_SCHEMA);
    verify(insertNamespacePrepStmt2).setString(1, "ns2");
    verify(insertNamespacePrepStmt3).setString(1, "ns1");
    verify(insertNamespacePrepStmt1).execute();
    verify(insertNamespacePrepStmt2).execute();
    verify(insertNamespacePrepStmt3).execute();
  }

  private List<Statement> prepareMockStatements(int count) {
    List<Statement> statements = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      Statement statement = mock(Statement.class);
      statements.add(statement);
    }
    return statements;
  }

  @Test // JUnit5测试方法注解
  public void upgrade_WithRegularAndVirtualTables_ShouldInsertAllNamespaces() throws Exception {
    // Arrange
    when(dataSource.getConnection()).thenReturn(connection);

    Set<String> regularTableNamespaces = new HashSet<>(Arrays.asList("ns1", "ns2"));
    Set<String> virtualTableNamespaces = new HashSet<>(Arrays.asList("ns2", "ns3"));

    when(tableMetadataService.getNamespaceNamesOfExistingTables(connection))
        .thenReturn(regularTableNamespaces);
    when(virtualTableMetadataService.getNamespaceNamesOfExistingTables(connection))
        .thenReturn(virtualTableNamespaces);

    JdbcAdmin admin = createJdbcAdmin();
    JdbcAdmin spyAdmin = spy(admin);
    doNothing().when(spyAdmin).createMetadataSchemaIfNotExists(any(Connection.class));

    // Act
    spyAdmin.upgrade(Collections.emptyMap());

    // Assert
    verify(tableMetadataService).getNamespaceNamesOfExistingTables(eq(connection));
    verify(virtualTableMetadataService).getNamespaceNamesOfExistingTables(eq(connection));
    verify(spyAdmin).createMetadataSchemaIfNotExists(eq(connection));
    verify(namespaceMetadataService).createNamespacesTableIfNotExists(eq(connection));

    // Verify that upsertIntoNamespacesTable was called for all unique namespaces (ns1, ns2, ns3)
    verify(namespaceMetadataService).upsertIntoNamespacesTable(eq(connection), eq("ns1"));
    verify(namespaceMetadataService).upsertIntoNamespacesTable(eq(connection), eq("ns2"));
    verify(namespaceMetadataService).upsertIntoNamespacesTable(eq(connection), eq("ns3"));
    verify(namespaceMetadataService, times(3))
        .upsertIntoNamespacesTable(eq(connection), anyString());
  }

  @Test // JUnit5测试方法注解
  public void upgrade_WithOnlyVirtualTables_ShouldInsertVirtualTableNamespaces() throws Exception {
    // Arrange
    when(dataSource.getConnection()).thenReturn(connection);

    Set<String> regularTableNamespaces = Collections.emptySet();
    Set<String> virtualTableNamespaces = new HashSet<>(Arrays.asList("ns1", "ns2"));

    when(tableMetadataService.getNamespaceNamesOfExistingTables(connection))
        .thenReturn(regularTableNamespaces);
    when(virtualTableMetadataService.getNamespaceNamesOfExistingTables(connection))
        .thenReturn(virtualTableNamespaces);

    JdbcAdmin admin = createJdbcAdmin();
    JdbcAdmin spyAdmin = spy(admin);
    doNothing().when(spyAdmin).createMetadataSchemaIfNotExists(any(Connection.class));

    // Act
    spyAdmin.upgrade(Collections.emptyMap());

    // Assert
    verify(tableMetadataService).getNamespaceNamesOfExistingTables(eq(connection));
    verify(virtualTableMetadataService).getNamespaceNamesOfExistingTables(eq(connection));
    verify(spyAdmin).createMetadataSchemaIfNotExists(eq(connection));
    verify(namespaceMetadataService).createNamespacesTableIfNotExists(eq(connection));

    // Verify that upsertIntoNamespacesTable was called for all namespaces (ns1, ns2)
    verify(namespaceMetadataService).upsertIntoNamespacesTable(eq(connection), eq("ns1"));
    verify(namespaceMetadataService).upsertIntoNamespacesTable(eq(connection), eq("ns2"));
    verify(namespaceMetadataService, times(2))
        .upsertIntoNamespacesTable(eq(connection), anyString());
  }

  @Test // JUnit5测试方法注解
  public void upgrade_WithNoTables_ShouldNotInsertAnyNamespaces() throws Exception {
    // Arrange
    when(dataSource.getConnection()).thenReturn(connection);

    Set<String> regularTableNamespaces = Collections.emptySet();
    Set<String> virtualTableNamespaces = Collections.emptySet();

    when(tableMetadataService.getNamespaceNamesOfExistingTables(connection))
        .thenReturn(regularTableNamespaces);
    when(virtualTableMetadataService.getNamespaceNamesOfExistingTables(connection))
        .thenReturn(virtualTableNamespaces);

    JdbcAdmin admin = createJdbcAdmin();
    JdbcAdmin spyAdmin = spy(admin);

    // Act
    spyAdmin.upgrade(Collections.emptyMap());

    // Assert
    verify(tableMetadataService).getNamespaceNamesOfExistingTables(eq(connection));
    verify(virtualTableMetadataService).getNamespaceNamesOfExistingTables(eq(connection));
    verify(spyAdmin, never()).createMetadataSchemaIfNotExists(any(Connection.class));
    verify(namespaceMetadataService, never())
        .createNamespacesTableIfNotExists(any(Connection.class));
    verify(namespaceMetadataService, never())
        .upsertIntoNamespacesTable(any(Connection.class), anyString());
  }

  @Test // JUnit5测试方法注解
  public void upgrade_SQLExceptionThrown_ShouldThrowExecutionException() throws Exception {
    // Arrange
    when(dataSource.getConnection()).thenReturn(connection);

    SQLException sqlException = new SQLException("Table metadata error");
    when(tableMetadataService.getNamespaceNamesOfExistingTables(connection))
        .thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(() -> admin.upgrade(Collections.emptyMap()))
        .isInstanceOf(ExecutionException.class)
        .hasMessage("Upgrading the ScalarDB environment failed")
        .hasCause(sqlException);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(value = RdbEngine.class)
  public void upsertIntoNamespacesTable_ForNonExistingNamespace_ShouldInsertNamespacesMetadata(
      RdbEngine rdbEngine) throws SQLException {
    // Arrange
    PreparedStatement insertStatement = mock(PreparedStatement.class);
    when(connection.prepareStatement(anyString())).thenReturn(insertStatement);
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.upsertIntoNamespacesTable(connection, NAMESPACE);

    // Assert
    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(rdbEngine);
    verify(connection)
        .prepareStatement(
            "INSERT INTO "
                + rdbEngineStrategy.encloseFullTableName(
                    METADATA_SCHEMA, NamespaceMetadataService.TABLE_NAME)
                + " VALUES (?)");
    verify(insertStatement).setString(1, NAMESPACE);
    verify(insertStatement).execute();
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(value = RdbEngine.class)
  public void upsertIntoNamespacesTable_ForExistingNamespace_ShouldNotThrowException(
      RdbEngine rdbEngine) throws SQLException {
    // Arrange
    PreparedStatement insertStatement = mock(PreparedStatement.class);
    when(connection.prepareStatement(anyString())).thenReturn(insertStatement);
    doThrow(prepareDuplicatedKeyException(rdbEngine)).when(insertStatement).execute();
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    admin.upsertIntoNamespacesTable(connection, NAMESPACE);

    // Assert
    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(rdbEngine);
    verify(connection)
        .prepareStatement(
            "INSERT INTO "
                + rdbEngineStrategy.encloseFullTableName(
                    METADATA_SCHEMA, NamespaceMetadataService.TABLE_NAME)
                + " VALUES (?)");
    verify(insertStatement).setString(1, NAMESPACE);
    verify(insertStatement).execute();
  }

  @Test // JUnit5测试方法注解
  public void
      createNamespaceTableIfNotExists_forMysql_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists()
          throws ExecutionException, SQLException {
    createNamespaceTableIfNotExists_forX_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists(
        RdbEngine.MYSQL,
        "SELECT 1 FROM `" + METADATA_SCHEMA + "`.`namespaces` LIMIT 1",
        "CREATE TABLE IF NOT EXISTS `"
            + METADATA_SCHEMA
            + "`.`namespaces`(`namespace_name` VARCHAR(128), PRIMARY KEY (`namespace_name`))",
        "INSERT INTO `" + METADATA_SCHEMA + "`.`namespaces` VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void
      createNamespaceTableIfNotExists_forPosgresql_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists()
          throws ExecutionException, SQLException {
    createNamespaceTableIfNotExists_forX_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists(
        RdbEngine.POSTGRESQL,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void
      createNamespaceTableIfNotExists_forSqlServer_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists()
          throws ExecutionException, SQLException {
    createNamespaceTableIfNotExists_forX_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists(
        RdbEngine.SQL_SERVER,
        "SELECT TOP 1 1 FROM [" + METADATA_SCHEMA + "].[namespaces]",
        "CREATE TABLE ["
            + METADATA_SCHEMA
            + "].[namespaces]([namespace_name] VARCHAR(128), PRIMARY KEY ([namespace_name]))",
        "INSERT INTO [" + METADATA_SCHEMA + "].[namespaces] VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void
      createNamespaceTableIfNotExists_forOracle_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists()
          throws ExecutionException, SQLException {
    createNamespaceTableIfNotExists_forX_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists(
        RdbEngine.ORACLE,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" FETCH FIRST 1 ROWS ONLY",
        "CREATE TABLE \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR2(128), PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void
      createNamespaceTableIfNotExists_forSqlite_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists()
          throws ExecutionException, SQLException {
    createNamespaceTableIfNotExists_forX_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists(
        RdbEngine.SQLITE,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "$namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "$namespaces\"(\"namespace_name\" TEXT, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "$namespaces\" VALUES (?)");
  }

  @Test // JUnit5测试方法注解
  public void
      createNamespaceTableIfNotExists_forDb2_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists()
          throws ExecutionException, SQLException {
    createNamespaceTableIfNotExists_forX_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists(
        RdbEngine.DB2,
        "SELECT 1 FROM \"" + METADATA_SCHEMA + "\".\"namespaces\" LIMIT 1",
        "CREATE TABLE IF NOT EXISTS \""
            + METADATA_SCHEMA
            + "\".\"namespaces\"(\"namespace_name\" VARCHAR(128) NOT NULL, PRIMARY KEY (\"namespace_name\"))",
        "INSERT INTO \"" + METADATA_SCHEMA + "\".\"namespaces\" VALUES (?)");
  }

  public void
      createNamespaceTableIfNotExists_forX_shouldCreateMetadataSchemaAndNamespacesTableIfNotExists(
          RdbEngine rdbEngine,
          String namespacesTableExistsSql,
          String createNamespacesTableSql,
          String insertNamespaceSql)
          throws SQLException, ExecutionException {
    // Arrange
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    Statement mockedNamespacesTableExistsStatement = mock(Statement.class); // 创建mock的Statement用于检查命名空间表是否存在
    SQLException sqlException = mock(SQLException.class); // 创建SQLException的mock对象
    mockUndefinedTableError(rdbEngine, sqlException); // 设置模拟的表不存在错误
    when(mockedNamespacesTableExistsStatement.execute(namespacesTableExistsSql)) // 设置execute方法抛出SQLException
        .thenThrow(sqlException); // 抛出表不存在异常

    Statement mockedCreateNamespacesTableStatement = mock(Statement.class); // 创建mock的Statement用于创建命名空间表

    when(connection.createStatement()) // 设置createStatement返回模拟的Statement
        .thenReturn(mockedNamespacesTableExistsStatement, mockedCreateNamespacesTableStatement);

    PreparedStatement mockedInsertNamespaceStatement = mock(PreparedStatement.class);
    when(connection.prepareStatement(insertNamespaceSql)) // 设置prepareStatement返回模拟的PreparedStatement
        .thenReturn(mockedInsertNamespaceStatement);

    // Act
    admin.createNamespacesTableIfNotExists(connection);

    // Assert
    verify(mockedNamespacesTableExistsStatement).execute(namespacesTableExistsSql); // 验证执行了检查命名空间表存在的SQL
    verify(mockedCreateNamespacesTableStatement).execute(createNamespacesTableSql); // 验证执行了创建命名空间表的SQL
    verify(mockedInsertNamespaceStatement).setString(1, METADATA_SCHEMA);
    verify(mockedInsertNamespaceStatement).execute();
  }

  private SQLException prepareDuplicatedKeyException(RdbEngine rdbEngine) {
    SQLException duplicateKeyException;
    switch (rdbEngine) { // 根据不同的数据库引擎类型设置不同的错误码
      case SQL_SERVER:
      case MYSQL:
      case ORACLE:
      case MARIADB:
        duplicateKeyException = mock(SQLException.class);
        when(duplicateKeyException.getSQLState()).thenReturn("23000");
        break;
      case POSTGRESQL:
      case YUGABYTE:
        duplicateKeyException = mock(SQLException.class);
        when(duplicateKeyException.getSQLState()).thenReturn("23505");
        break;
      case SQLITE:
        SQLiteException sqLiteException = mock(SQLiteException.class);
        when(sqLiteException.getResultCode())
            .thenReturn(SQLiteErrorCode.SQLITE_CONSTRAINT_PRIMARYKEY);
        duplicateKeyException = sqLiteException;
        break;
      case DB2:
        duplicateKeyException = mock(SQLException.class);
        when(duplicateKeyException.getErrorCode()).thenReturn(-803);
        break;
      default:
        throw new AssertionError("Unsupported rdbEngine " + rdbEngine); // 抛出断言错误表示不支持的数据库引擎
    }
    return duplicateKeyException;
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(value = RdbEngine.class)
  public void upsertIntoNamespacesTable_ForNonDuplicatedKeyException_ShouldThrowSqlException(
      RdbEngine rdbEngine) throws SQLException {
    // Arrange
    PreparedStatement insertStatement = mock(PreparedStatement.class);
    when(connection.prepareStatement(anyString())).thenReturn(insertStatement);
    SQLException anySqlException;
    if (rdbEngine == RdbEngine.SQLITE) {
      SQLiteException sqLiteException = mock(SQLiteException.class);
      when(sqLiteException.getResultCode()).thenReturn(SQLiteErrorCode.SQLITE_IOERR);
      anySqlException = sqLiteException;
    } else {
      anySqlException = mock(SQLException.class);
      when(anySqlException.getSQLState()).thenReturn("foo");
    }
    doThrow(anySqlException).when(insertStatement).execute();
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例

    // Act
    assertThatThrownBy(() -> admin.upsertIntoNamespacesTable(connection, NAMESPACE))
        .isEqualTo(anySqlException);

    // Assert
    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(rdbEngine);
    verify(connection)
        .prepareStatement(
            "INSERT INTO "
                + rdbEngineStrategy.encloseFullTableName(
                    METADATA_SCHEMA, NamespaceMetadataService.TABLE_NAME)
                + " VALUES (?)");
    verify(insertStatement).setString(1, NAMESPACE);
    verify(insertStatement).execute();
  }

  @Test // JUnit5测试方法注解
  void hasDifferentClusteringOrders_GivenOnlyAscOrders_ShouldReturnFalse() {
    // Arrange
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addClusteringKey("ck1", Order.ASC)
            .addClusteringKey("ck2", Order.ASC)
            .addColumn("pk", DataType.INT)
            .addColumn("ck1", DataType.INT)
            .addColumn("ck2", DataType.INT)
            .addColumn("value", DataType.TEXT)
            .build(); // 构建对象

    // Act
    // Assert
    assertThat(hasDifferentClusteringOrders(metadata)).isFalse();
  }

  @Test // JUnit5测试方法注解
  void hasDifferentClusteringOrders_GivenOnlyDescOrders_ShouldReturnFalse() {
    // Arrange
    TableMetadata metadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addClusteringKey("ck1", Order.DESC)
            .addClusteringKey("ck2", Order.DESC)
            .addColumn("pk", DataType.INT)
            .addColumn("ck1", DataType.INT)
            .addColumn("ck2", DataType.INT)
            .addColumn("value", DataType.TEXT)
            .build(); // 构建对象

    // Act
    // Assert
    assertThat(hasDifferentClusteringOrders(metadata)).isFalse();
  }

  @Test // JUnit5测试方法注解
  void hasDifferentClusteringOrders_GivenBothAscAndDescOrders_ShouldReturnTrue() {
    // Arrange
    TableMetadata metadata1 =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addClusteringKey("ck1", Order.ASC)
            .addClusteringKey("ck2", Order.DESC)
            .addColumn("pk", DataType.INT)
            .addColumn("ck1", DataType.INT)
            .addColumn("ck2", DataType.INT)
            .addColumn("value", DataType.TEXT)
            .build(); // 构建对象
    TableMetadata metadata2 =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addClusteringKey("ck1", Order.DESC)
            .addClusteringKey("ck2", Order.ASC)
            .addColumn("pk", DataType.INT)
            .addColumn("ck1", DataType.INT)
            .addColumn("ck2", DataType.INT)
            .addColumn("value", DataType.TEXT)
            .build(); // 构建对象

    // Act
    // Assert
    assertThat(hasDifferentClusteringOrders(metadata1)).isTrue();
    assertThat(hasDifferentClusteringOrders(metadata2)).isTrue();
  }

  @Test // JUnit5测试方法注解
  void
      createTableInternal_Db2_WithBlobColumnAsKeyOrIndex_ShouldThrowUnsupportedOperationException() {
    // Arrange
    TableMetadata metadata1 =
        TableMetadata.newBuilder().addPartitionKey("pk").addColumn("pk", DataType.BLOB).build(); // 构建对象
    TableMetadata metadata2 =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addClusteringKey("ck")
            .addColumn("pk", DataType.INT)
            .addColumn("ck", DataType.BLOB)
            .build(); // 构建对象
    TableMetadata metadata3 =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addColumn("pk", DataType.INT)
            .addColumn("col", DataType.BLOB)
            .addSecondaryIndex("col")
            .build(); // 构建对象
    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.DB2);

    // Act Assert
    assertThatThrownBy(() -> admin.createTableInternal(connection, "ns", "tbl", metadata1, false))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "key");
    assertThatThrownBy(() -> admin.createTableInternal(connection, "ns", "tbl", metadata2, false))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "key");
    assertThatThrownBy(() -> admin.createTableInternal(connection, "ns", "tbl", metadata3, false))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "index");
  }

  @Test // JUnit5测试方法注解
  void createIndex_Db2_WithBlobColumnAsKeyOrIndex_ShouldThrowUnsupportedOperationException()
      throws SQLException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "my_tbl";
    String indexColumn = "index_col";
    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.DB2);

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "pk", DataType.BOOLEAN.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                indexColumn, DataType.BLOB.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    Statement statement = mock(Statement.class);

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    // Act Assert
    assertThatThrownBy(
            () -> admin.createIndex(namespace, table, indexColumn, Collections.emptyMap()))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "index");
  }

  @Test // JUnit5测试方法注解
  void
      createTableInternal_Oracle_WithBlobColumnAsKeyOrIndex_ShouldThrowUnsupportedOperationException() {
    // Arrange
    TableMetadata metadata1 =
        TableMetadata.newBuilder().addPartitionKey("pk").addColumn("pk", DataType.BLOB).build(); // 构建对象
    TableMetadata metadata2 =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addClusteringKey("ck")
            .addColumn("pk", DataType.INT)
            .addColumn("ck", DataType.BLOB)
            .build(); // 构建对象
    TableMetadata metadata3 =
        TableMetadata.newBuilder()
            .addPartitionKey("pk")
            .addColumn("pk", DataType.INT)
            .addColumn("col", DataType.BLOB)
            .addSecondaryIndex("col")
            .build(); // 构建对象
    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.ORACLE);

    // Act Assert
    assertThatThrownBy(() -> admin.createTableInternal(connection, "ns", "tbl", metadata1, false))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "key");
    assertThatThrownBy(() -> admin.createTableInternal(connection, "ns", "tbl", metadata2, false))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "key");
    assertThatThrownBy(() -> admin.createTableInternal(connection, "ns", "tbl", metadata3, false))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "index");
  }

  @Test // JUnit5测试方法注解
  void createIndex_Oracle_WithBlobColumnAsKeyOrIndex_ShouldThrowUnsupportedOperationException()
      throws SQLException {
    // Arrange
    String namespace = "my_ns"; // 测试用的命名空间名称
    String table = "my_tbl";
    String indexColumn = "index_col";
    JdbcAdmin admin = createJdbcAdminFor(RdbEngine.ORACLE);

    PreparedStatement selectStatement = mock(PreparedStatement.class); // 创建PreparedStatement的mock对象
    ResultSet resultSet =
        mockResultSet(
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                "pk", DataType.BOOLEAN.toString(), "PARTITION", null, false),
            new SelectAllFromMetadataTableResultSetMocker.Row( // 设置ResultSet.next()方法的行为，返回模拟的行数据
                indexColumn, DataType.BLOB.toString(), null, null, false));
    when(selectStatement.executeQuery()).thenReturn(resultSet);
    when(connection.prepareStatement(any())).thenReturn(selectStatement);
    Statement statement = mock(Statement.class);

    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    // Act Assert
    assertThatThrownBy(
            () -> admin.createIndex(namespace, table, indexColumn, Collections.emptyMap()))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContainingAll("BLOB", "index");
  }

  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE")
  @Test // JUnit5测试方法注解
  public void createVirtualTable_WithInnerJoin_ShouldCreateViewWithInnerJoin() throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER;

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addClusteringKey("ck1", Order.ASC)
            .addColumn("pk1", DataType.INT)
            .addColumn("ck1", DataType.TEXT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addClusteringKey("ck1", Order.ASC)
            .addColumn("pk1", DataType.INT)
            .addColumn("ck1", DataType.TEXT)
            .addColumn("col2", DataType.TEXT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(leftSourceNamespace), eq(leftSourceTable)))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(rightSourceNamespace), eq(rightSourceTable)))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement
    doNothing()
        .when(virtualTableMetadataService)
        .createVirtualTablesTableIfNotExists(any(Connection.class));
    doNothing()
        .when(virtualTableMetadataService)
        .insertIntoVirtualTablesTable(
            any(Connection.class),
            anyString(),
            anyString(),
            anyString(),
            anyString(),
            anyString(),
            anyString(),
            any(VirtualTableJoinType.class),
            anyString());

    ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);

    // Build expected SQL (MySQL)
    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(RdbEngine.MYSQL);
    String expectedSql =
        "CREATE VIEW "
            + rdbEngineStrategy.encloseFullTableName(namespace, table)
            + " AS SELECT t1."
            + rdbEngineStrategy.enclose("pk1")
            + " AS "
            + rdbEngineStrategy.enclose("pk1")
            + ", t1."
            + rdbEngineStrategy.enclose("ck1")
            + " AS "
            + rdbEngineStrategy.enclose("ck1")
            + ", t1."
            + rdbEngineStrategy.enclose("col1")
            + " AS "
            + rdbEngineStrategy.enclose("col1")
            + ", t2."
            + rdbEngineStrategy.enclose("col2")
            + " AS "
            + rdbEngineStrategy.enclose("col2")
            + " FROM "
            + rdbEngineStrategy.encloseFullTableName(leftSourceNamespace, leftSourceTable)
            + " t1 INNER JOIN "
            + rdbEngineStrategy.encloseFullTableName(rightSourceNamespace, rightSourceTable)
            + " t2 ON t1."
            + rdbEngineStrategy.enclose("pk1")
            + " = t2."
            + rdbEngineStrategy.enclose("pk1")
            + " AND t1."
            + rdbEngineStrategy.enclose("ck1")
            + " = t2."
            + rdbEngineStrategy.enclose("ck1");

    JdbcAdmin admin = createJdbcAdmin();
    JdbcAdmin spyAdmin = spy(admin);
    doNothing().when(spyAdmin).createMetadataSchemaIfNotExists(any(Connection.class));

    // Act
    spyAdmin.createVirtualTable(
        namespace,
        table,
        leftSourceNamespace,
        leftSourceTable,
        rightSourceNamespace,
        rightSourceTable,
        joinType,
        Collections.emptyMap());

    // Assert
    verify(statement).execute(sqlCaptor.capture());
    String executedSql = sqlCaptor.getValue();
    assertThat(executedSql).isEqualTo(expectedSql);
    verify(spyAdmin).createMetadataSchemaIfNotExists(eq(connection));
    verify(virtualTableMetadataService).createVirtualTablesTableIfNotExists(eq(connection));
    verify(virtualTableMetadataService)
        .insertIntoVirtualTablesTable(
            any(Connection.class),
            eq(namespace),
            eq(table),
            eq(leftSourceNamespace),
            eq(leftSourceTable),
            eq(rightSourceNamespace),
            eq(rightSourceTable),
            eq(joinType),
            eq(""));
  }

  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE")
  @Test // JUnit5测试方法注解
  public void createVirtualTable_WithLeftOuterJoin_ShouldCreateViewWithLeftOuterJoin()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    VirtualTableJoinType joinType = VirtualTableJoinType.LEFT_OUTER;

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addClusteringKey("ck1", Order.ASC)
            .addColumn("pk1", DataType.INT)
            .addColumn("ck1", DataType.TEXT)
            .addColumn("col1", DataType.INT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addClusteringKey("ck1", Order.ASC)
            .addColumn("pk1", DataType.INT)
            .addColumn("ck1", DataType.TEXT)
            .addColumn("col2", DataType.TEXT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(leftSourceNamespace), eq(leftSourceTable)))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(rightSourceNamespace), eq(rightSourceTable)))
        .thenReturn(rightSourceTableMetadata);

    Statement statement = mock(Statement.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement
    doNothing()
        .when(virtualTableMetadataService)
        .createVirtualTablesTableIfNotExists(any(Connection.class));
    doNothing()
        .when(virtualTableMetadataService)
        .insertIntoVirtualTablesTable(
            any(Connection.class),
            anyString(),
            anyString(),
            anyString(),
            anyString(),
            anyString(),
            anyString(),
            any(VirtualTableJoinType.class),
            anyString());

    ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);

    // Build expected SQL (MySQL)
    RdbEngineStrategy rdbEngineStrategy = getRdbEngineStrategy(RdbEngine.MYSQL);
    String expectedSql =
        "CREATE VIEW "
            + rdbEngineStrategy.encloseFullTableName(namespace, table)
            + " AS SELECT t1."
            + rdbEngineStrategy.enclose("pk1")
            + " AS "
            + rdbEngineStrategy.enclose("pk1")
            + ", t1."
            + rdbEngineStrategy.enclose("ck1")
            + " AS "
            + rdbEngineStrategy.enclose("ck1")
            + ", t1."
            + rdbEngineStrategy.enclose("col1")
            + " AS "
            + rdbEngineStrategy.enclose("col1")
            + ", t2."
            + rdbEngineStrategy.enclose("col2")
            + " AS "
            + rdbEngineStrategy.enclose("col2")
            + " FROM "
            + rdbEngineStrategy.encloseFullTableName(leftSourceNamespace, leftSourceTable)
            + " t1 LEFT OUTER JOIN "
            + rdbEngineStrategy.encloseFullTableName(rightSourceNamespace, rightSourceTable)
            + " t2 ON t1."
            + rdbEngineStrategy.enclose("pk1")
            + " = t2."
            + rdbEngineStrategy.enclose("pk1")
            + " AND t1."
            + rdbEngineStrategy.enclose("ck1")
            + " = t2."
            + rdbEngineStrategy.enclose("ck1");

    JdbcAdmin admin = createJdbcAdmin();
    JdbcAdmin spyAdmin = spy(admin);
    doNothing().when(spyAdmin).createMetadataSchemaIfNotExists(any(Connection.class));

    // Act
    spyAdmin.createVirtualTable(
        namespace,
        table,
        leftSourceNamespace,
        leftSourceTable,
        rightSourceNamespace,
        rightSourceTable,
        joinType,
        Collections.emptyMap());

    // Assert
    verify(statement).execute(sqlCaptor.capture());
    String executedSql = sqlCaptor.getValue();
    assertThat(executedSql).isEqualTo(expectedSql);
    verify(spyAdmin).createMetadataSchemaIfNotExists(eq(connection));
    verify(virtualTableMetadataService).createVirtualTablesTableIfNotExists(eq(connection));
    verify(virtualTableMetadataService)
        .insertIntoVirtualTablesTable(
            eq(connection),
            eq(namespace),
            eq(table),
            eq(leftSourceNamespace),
            eq(leftSourceTable),
            eq(rightSourceNamespace),
            eq(rightSourceTable),
            eq(joinType),
            eq(""));
  }

  @Test // JUnit5测试方法注解
  public void createVirtualTable_SQLExceptionThrown_ShouldThrowExecutionException()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 左源表的命名空间
    String leftSourceTable = "left_table"; // 左源表的名称
    String rightSourceNamespace = "ns"; // 右源表的命名空间
    String rightSourceTable = "right_table"; // 右源表的名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER;

    Statement statement = mock(Statement.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement); // 设置createStatement返回模拟的Statement

    TableMetadata leftSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addClusteringKey("ck1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("ck1", DataType.TEXT)
            .addColumn("col1", DataType.TEXT)
            .build(); // 构建对象

    TableMetadata rightSourceTableMetadata =
        TableMetadata.newBuilder()
            .addPartitionKey("pk1")
            .addClusteringKey("ck1")
            .addColumn("pk1", DataType.TEXT)
            .addColumn("ck1", DataType.TEXT)
            .addColumn("col2", DataType.TEXT)
            .build(); // 构建对象

    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(leftSourceNamespace), eq(leftSourceTable)))
        .thenReturn(leftSourceTableMetadata);
    when(tableMetadataService.getTableMetadata(
            any(Connection.class), eq(rightSourceNamespace), eq(rightSourceTable)))
        .thenReturn(rightSourceTableMetadata);

    SQLException sqlException = new SQLException("SQL error occurred");
    when(statement.execute(anyString())).thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(
            () ->
                admin.createVirtualTable(
                    namespace,
                    table,
                    leftSourceNamespace,
                    leftSourceTable,
                    rightSourceNamespace,
                    rightSourceTable,
                    joinType,
                    Collections.emptyMap()))
        .isInstanceOf(ExecutionException.class)
        .hasCause(sqlException);
  }

  @Test // JUnit5测试方法注解
  public void getVirtualTableInfo_VirtualTableExists_ShouldReturnVirtualTableInfo()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称

    when(dataSource.getConnection()).thenReturn(connection);

    VirtualTableInfo expectedVirtualTableInfo = mock(VirtualTableInfo.class);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(expectedVirtualTableInfo);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    Optional<VirtualTableInfo> result = admin.getVirtualTableInfo(namespace, table);

    // Assert
    assertThat(result).isPresent();
    assertThat(result.get()).isEqualTo(expectedVirtualTableInfo);
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
  }

  @Test // JUnit5测试方法注解
  public void getVirtualTableInfo_VirtualTableDoesNotExist_ShouldReturnEmptyOptional()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称

    when(dataSource.getConnection()).thenReturn(connection);

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenReturn(null);

    JdbcAdmin admin = createJdbcAdmin();

    // Act
    Optional<VirtualTableInfo> result = admin.getVirtualTableInfo(namespace, table);

    // Assert
    assertThat(result).isEmpty();
    verify(virtualTableMetadataService)
        .getVirtualTableInfo(eq(connection), eq(namespace), eq(table));
  }

  @Test // JUnit5测试方法注解
  public void getVirtualTableInfo_SQLExceptionThrown_ShouldThrowExecutionException()
      throws Exception {
    // Arrange
    String namespace = "ns"; // 测试用的命名空间名称
    String table = "vtable"; // 测试用的虚拟表名称

    when(dataSource.getConnection()).thenReturn(connection);

    SQLException sqlException = new SQLException("SQL error occurred");

    when(virtualTableMetadataService.getVirtualTableInfo(connection, namespace, table))
        .thenThrow(sqlException); // 抛出表不存在异常

    JdbcAdmin admin = createJdbcAdmin();

    // Act Assert
    assertThatThrownBy(() -> admin.getVirtualTableInfo(namespace, table))
        .isInstanceOf(ExecutionException.class)
        .hasCause(sqlException);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(RdbEngine.class)
  void getStorageInfo_WithRepeatableReadIsolationLevel_ShouldReturnCorrectInfo(RdbEngine rdbEngine)
      throws Exception {
    // Arrange
    int isolationLevel = Connection.TRANSACTION_REPEATABLE_READ;
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.getTransactionIsolation()).thenReturn(isolationLevel);

    // Act
    StorageInfo storageInfo = admin.getStorageInfo("namespace");

    // Assert
    assertThat(storageInfo.getStorageName()).isEqualTo("jdbc");
    assertThat(storageInfo.getMutationAtomicityUnit())
        .isEqualTo(StorageInfo.MutationAtomicityUnit.STORAGE);
    assertThat(storageInfo.getMaxAtomicMutationsCount()).isEqualTo(Integer.MAX_VALUE);

    // Check consistent virtual table read guarantee based on RDB engine
    RdbEngineStrategy strategy = getRdbEngineStrategy(rdbEngine);
    boolean expectedConsistentVirtualTableReadGuaranteed =
        isolationLevel >= strategy.getMinimumIsolationLevelForConsistentVirtualTableRead();
    assertThat(storageInfo.isConsistentVirtualTableReadGuaranteed())
        .isEqualTo(expectedConsistentVirtualTableReadGuaranteed);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(RdbEngine.class)
  void getStorageInfo_WithReadCommittedIsolationLevel_ShouldReturnCorrectInfo(RdbEngine rdbEngine)
      throws Exception {
    // Arrange
    int isolationLevel = Connection.TRANSACTION_READ_COMMITTED;
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.getTransactionIsolation()).thenReturn(isolationLevel);

    // Act
    StorageInfo storageInfo = admin.getStorageInfo("namespace");

    // Assert
    assertThat(storageInfo.getStorageName()).isEqualTo("jdbc");
    assertThat(storageInfo.getMutationAtomicityUnit())
        .isEqualTo(StorageInfo.MutationAtomicityUnit.STORAGE);
    assertThat(storageInfo.getMaxAtomicMutationsCount()).isEqualTo(Integer.MAX_VALUE);

    // Check consistent virtual table read guarantee based on RDB engine
    RdbEngineStrategy strategy = getRdbEngineStrategy(rdbEngine);
    boolean expectedConsistentVirtualTableReadGuaranteed =
        isolationLevel >= strategy.getMinimumIsolationLevelForConsistentVirtualTableRead();
    assertThat(storageInfo.isConsistentVirtualTableReadGuaranteed())
        .isEqualTo(expectedConsistentVirtualTableReadGuaranteed);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(RdbEngine.class)
  void getStorageInfo_WithSerializableIsolationLevel_ShouldReturnCorrectInfo(RdbEngine rdbEngine)
      throws Exception {
    // Arrange
    int isolationLevel = Connection.TRANSACTION_SERIALIZABLE;
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.getTransactionIsolation()).thenReturn(isolationLevel);

    // Act
    StorageInfo storageInfo = admin.getStorageInfo("namespace");

    // Assert
    assertThat(storageInfo.getStorageName()).isEqualTo("jdbc");
    assertThat(storageInfo.getMutationAtomicityUnit())
        .isEqualTo(StorageInfo.MutationAtomicityUnit.STORAGE);
    assertThat(storageInfo.getMaxAtomicMutationsCount()).isEqualTo(Integer.MAX_VALUE);

    // Check consistent virtual table read guarantee based on RDB engine
    RdbEngineStrategy strategy = getRdbEngineStrategy(rdbEngine);
    boolean expectedConsistentVirtualTableReadGuaranteed =
        isolationLevel >= strategy.getMinimumIsolationLevelForConsistentVirtualTableRead();
    assertThat(storageInfo.isConsistentVirtualTableReadGuaranteed())
        .isEqualTo(expectedConsistentVirtualTableReadGuaranteed);
  }

  @ParameterizedTest // JUnit5参数化测试注解
  @EnumSource(RdbEngine.class)
  void getStorageInfo_SQLExceptionThrown_ShouldThrowExecutionException(RdbEngine rdbEngine)
      throws Exception {
    // Arrange
    JdbcAdmin admin = createJdbcAdminFor(rdbEngine); // 创建JdbcAdmin实例
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.getTransactionIsolation()).thenThrow(new SQLException("Connection error"));

    // Act Assert
    assertThatThrownBy(() -> admin.getStorageInfo("namespace"))
        .isInstanceOf(ExecutionException.class)
        .hasMessageContaining("Getting the transaction isolation level failed")
        .hasCauseInstanceOf(SQLException.class);
  }

  // Utility class used to mock ResultSet for a "select * from" query on the metadata table
  static class SelectAllFromMetadataTableResultSetMocker // 设置ResultSet.next()方法的行为，返回模拟的行数据
      implements org.mockito.stubbing.Answer<Object> {

    final List<SelectAllFromMetadataTableResultSetMocker.Row> rows; // 设置ResultSet.next()方法的行为，返回模拟的行数据
    int row = -1;

    public SelectAllFromMetadataTableResultSetMocker( // 设置ResultSet.next()方法的行为，返回模拟的行数据
        List<SelectAllFromMetadataTableResultSetMocker.Row> rows) { // 设置ResultSet.next()方法的行为，返回模拟的行数据
      this.rows = rows;
    }

    @Override
    public Object answer(InvocationOnMock invocation) throws Throwable {
      row++;
      if (row >= rows.size()) {
        return false;
      }
      SelectAllFromMetadataTableResultSetMocker.Row currentRow = rows.get(row); // 设置ResultSet.next()方法的行为，返回模拟的行数据
      ResultSet mock = (ResultSet) invocation.getMock();
      when(mock.getString(TableMetadataService.COL_COLUMN_NAME)).thenReturn(currentRow.columnName);
      when(mock.getString(TableMetadataService.COL_DATA_TYPE)).thenReturn(currentRow.dataType);
      when(mock.getString(TableMetadataService.COL_KEY_TYPE)).thenReturn(currentRow.keyType);
      when(mock.getString(TableMetadataService.COL_CLUSTERING_ORDER))
          .thenReturn(currentRow.clusteringOrder);
      when(mock.getBoolean(TableMetadataService.COL_INDEXED)).thenReturn(currentRow.indexed);
      return true;
    }

    static class Row {

      final String columnName;
      final String dataType;
      final String keyType;
      final String clusteringOrder;
      final boolean indexed;

      public Row(
          String columnName,
          String dataType,
          String keyType,
          String clusteringOrder,
          boolean indexed) {
        this.columnName = columnName;
        this.dataType = dataType;
        this.keyType = keyType;
        this.clusteringOrder = clusteringOrder;
        this.indexed = indexed;
      }
    }
  }

  // Utility class used to mock ResultSet for a "select full_table_name from" query on the metadata
  // table
  static class SelectFullTableNameFromMetadataTableResultSetMocker
      implements org.mockito.stubbing.Answer<Object> {

    final List<SelectFullTableNameFromMetadataTableResultSetMocker.Row> rows;
    int row = -1;

    public SelectFullTableNameFromMetadataTableResultSetMocker(
        List<SelectFullTableNameFromMetadataTableResultSetMocker.Row> rows) {
      this.rows = rows;
    }

    @Override
    public Object answer(InvocationOnMock invocation) throws Throwable {
      row++;
      if (row >= rows.size()) {
        return false;
      }
      SelectFullTableNameFromMetadataTableResultSetMocker.Row currentRow = rows.get(row);
      ResultSet mock = (ResultSet) invocation.getMock();
      when(mock.getString(TableMetadataService.COL_FULL_TABLE_NAME))
          .thenReturn(currentRow.fullTableName);
      return true;
    }

    static class Row {

      final String fullTableName;

      public Row(String fullTableName) {
        this.fullTableName = fullTableName;
      }
    }
  }

  // Utility class used to mock ResultSet for a "select namespace_name from" query on the namespace
  // table
  static class SelectNamespaceNameFromNamespaceTableResultSetMocker
      implements org.mockito.stubbing.Answer<Object> {

    final List<SelectNamespaceNameFromNamespaceTableResultSetMocker.Row> rows;
    int row = -1;

    public SelectNamespaceNameFromNamespaceTableResultSetMocker(
        List<SelectNamespaceNameFromNamespaceTableResultSetMocker.Row> rows) {
      this.rows = rows;
    }

    @Override
    public Object answer(InvocationOnMock invocation) throws Throwable {
      row++;
      if (row >= rows.size()) {
        return false;
      }
      SelectNamespaceNameFromNamespaceTableResultSetMocker.Row currentRow = rows.get(row);
      ResultSet mock = (ResultSet) invocation.getMock();
      when(mock.getString(NamespaceMetadataService.COL_NAMESPACE_NAME))
          .thenReturn(currentRow.namespaceName);
      return true;
    }

    static class Row {

      final String namespaceName;

      public Row(String namespaceName) {
        this.namespaceName = namespaceName;
      }
    }
  }
}
