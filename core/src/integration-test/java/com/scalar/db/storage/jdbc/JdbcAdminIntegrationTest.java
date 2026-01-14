package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdminIntegrationTestBase;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutBuilder;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.util.AdminTestUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;
import org.junit.jupiter.api.condition.EnabledIf;

public class JdbcAdminIntegrationTest extends DistributedStorageAdminIntegrationTestBase { // JDBC存储管理相关的集成测试类，继承自分布式存储管理集成测试基类，用于测试JDBC后端的管理功能如表/命名空间的创建、删除、修改等操作
  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略实例，用于适配不同数据库（如MySQL、PostgreSQL、Oracle等）的特定行为和SQL方言差异

  @Override
  protected Properties getProperties(String testName) { // 重写父类方法，根据测试名称获取测试用的数据库配置属性
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境配置中获取指定测试名称对应的数据库连接属性
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据数据库配置创建对应的关系型数据库引擎策略实例，用于后续判断数据库类型
    return properties; // 返回获取到的数据库配置属性
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 重写父类方法，获取管理员测试工具类实例
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC专用的管理员测试工具类，传入测试名称对应的数据库配置属性
  }

  @Override
  protected boolean isCreateIndexOnTextColumnEnabled() { // 重写父类方法，判断是否在TEXT类型列上创建索引
    // "admin.createIndex()" for TEXT columns fails (the "create index" query runs
    // indefinitely) on Db2 community edition version but works on Db2 hosted on IBM Cloud.
    // So we disable these tests until the issue is resolved.
    return !JdbcTestUtils.isDb2(rdbEngine); // Db2社区版在TEXT列上创建索引会无限期挂起，因此如果是Db2则返回false禁用相关测试
  }

  @SuppressWarnings("unused")
  private boolean isOracle() { // 判断当前数据库是否为Oracle的辅助方法，用于条件测试
    return JdbcEnv.isOracle(); // 通过JDBC环境工具判断当前数据库是否为Oracle
  }

  @SuppressWarnings("unused")
  private boolean isDb2() { // 判断当前数据库是否为Db2的辅助方法，用于条件测试
    return JdbcEnv.isDb2(); // 通过JDBC环境工具判断当前数据库是否为Db2
  }

  @SuppressWarnings("unused")
  private boolean isSqlite() { // 判断当前数据库是否为SQLite的辅助方法，用于条件测试
    return JdbcEnv.isSqlite(); // 通过JDBC环境工具判断当前数据库是否为SQLite
  }

  @SuppressWarnings("unused")
  private boolean isTidb() { // 判断当前数据库是否为TiDB的辅助方法，用于条件测试
    return JdbcTestUtils.isTidb(rdbEngine); // 通过JDBC测试工具判断当前数据库是否为TiDB
  }

  @SuppressWarnings("unused")
  private boolean isColumnTypeConversionToTextNotFullySupported() { // 判断当前数据库是否不完全支持列类型转换为TEXT类型的辅助方法
    return JdbcTestUtils.isDb2(rdbEngine) // Db2不支持某些类型到TEXT的转换
        || JdbcTestUtils.isOracle(rdbEngine) // Oracle不支持某些类型到TEXT的转换
        || JdbcTestUtils.isSqlite(rdbEngine) // SQLite不支持某些类型到TEXT的转换
        || isTidb(); // TiDB不支持某些类型到TEXT的转换
  }

  @SuppressWarnings("unused")
  private boolean isWideningColumnTypeConversionNotFullySupported() { // 判断当前数据库是否不完全支持列类型拓宽转换的辅助方法
    return JdbcTestUtils.isOracle(rdbEngine) || JdbcTestUtils.isSqlite(rdbEngine); // Oracle和SQLite不支持某些类型拓宽转换
  }

  @Test
  @Override
  @DisabledIf("isSqlite")
  public void
      dropNamespace_ForNamespaceWithNonScalarDBManagedTables_ShouldThrowIllegalArgumentException() {} // 测试删除包含非ScalarDB管理表的命名空间时应抛出IllegalArgumentException的测试方法，对SQLite禁用

  @Test
  @Override
  @DisabledIf("isDb2")
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly() // 测试重命名主键列应正确重命名列的测试方法，对Db2禁用
      throws ExecutionException {
    super.renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly(); // 调用父类的测试方法执行主键列重命名测试
  }

  @Test
  @Override
  @DisabledIf("isDb2")
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly() // 测试重命名索引键列应正确重命名列和索引的测试方法，对Db2禁用
      throws ExecutionException {
    super.renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly(); // 调用父类的测试方法执行索引键列重命名测试
  }

  @Test
  @EnabledIf("isDb2")
  public void renameColumn_Db2_ForPrimaryOrIndexKeyColumn_ShouldThrowUnsupportedOperationException() // Db2专用测试：重命名主键或索引键列时应抛出UnsupportedOperationException异常
      throws ExecutionException {
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 构建当前表的元数据，包含三个列：两个INT类型作为分区键和聚簇键，一个TEXT类型作为二级索引
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个INT类型列作为分区键
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个INT类型列作为聚簇键
              .addColumn(getColumnName3(), DataType.TEXT) // 添加第三个TEXT类型列作为二级索引
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2()) // 设置第二个列为聚簇键
              .addSecondaryIndex(getColumnName3()) // 设置第三个列为二级索引
              .build(); // 构建表元数据
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员接口创建测试表

      // Act Assert
      assertThatCode( // 验证重命名分区键列时应抛出UnsupportedOperationException异常
              () ->
                  admin.renameColumn(
                      getNamespace1(), getTable4(), getColumnName1(), getColumnName4())) // 尝试重命名分区键列
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证重命名聚簇键列时应抛出UnsupportedOperationException异常
              () ->
                  admin.renameColumn(
                      getNamespace1(), getTable4(), getColumnName2(), getColumnName4())) // 尝试重命名聚簇键列
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证重命名二级索引列时应抛出UnsupportedOperationException异常
              () ->
                  admin.renameColumn(
                      getNamespace1(), getTable4(), getColumnName3(), getColumnName4())) // 尝试重命名二级索引列
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
    } finally {
      admin.dropTable(getNamespace1(), getTable4(), true); // 清理测试表，true表示强制删除
    }
  }

  @Test
  @Override
  @DisabledIf("isColumnTypeConversionToTextNotFullySupported")
  public void
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly() // 测试将各种现有数据类型转换为TEXT类型应正确转换列类型的测试方法，对不完全支持的数据库禁用
          throws ExecutionException, IOException {
    super
        .alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly(); // 调用父类的测试方法执行列类型转换测试
  }

  @Test
  @EnabledIf("isOracle")
  public void
      alterColumnType_Oracle_AlterColumnTypeFromEachExistingDataTypeToText_ShouldThrowUnsupportedOperationException() // Oracle专用测试：将各种现有数据类型转换为TEXT类型时应抛出UnsupportedOperationException异常
          throws ExecutionException {
    try (DistributedStorage storage = storageFactory.getStorage()) { // 获取分布式存储实例并使用try-with-resources确保资源释放
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 构建当前表的元数据，包含所有ScalarDB支持的数据类型列
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型列作为分区键
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型列作为聚簇键
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型列待转换
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加BIGINT类型列待转换
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加FLOAT类型列待转换
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加DOUBLE类型列待转换
              .addColumn(getColumnName7(), DataType.TEXT) // 添加TEXT类型列待转换
              .addColumn(getColumnName8(), DataType.BLOB) // 添加BLOB类型列待转换
              .addColumn(getColumnName9(), DataType.DATE) // 添加DATE类型列待转换
              .addColumn(getColumnName10(), DataType.TIME) // 添加TIME类型列待转换
              .addColumn(getColumnName11(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型列待转换
              .addColumn(getColumnName12(), DataType.TIMESTAMP) // 添加TIMESTAMP类型列待转换
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为升序聚簇键
              .build(); // 构建表元数据
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员接口创建测试表
      PutBuilder.Buildable put = // 构建Put操作，为所有列插入测试数据
          Put.newBuilder()
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键值为1
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚簇键值为2
              .intValue(getColumnName3(), 1) // 设置INT列值为1
              .bigIntValue(getColumnName4(), 2L) // 设置BIGINT列值为2
              .floatValue(getColumnName5(), 3.0f) // 设置FLOAT列值为3.0
              .doubleValue(getColumnName6(), 4.0d) // 设置DOUBLE列值为4.0
              .textValue(getColumnName7(), "5") // 设置TEXT列值为"5"
              .blobValue(getColumnName8(), "6".getBytes(StandardCharsets.UTF_8)) // 设置BLOB列值为"6"的字节数组
              .dateValue(getColumnName9(), LocalDate.now(ZoneId.of("UTC"))) // 设置DATE列值为当前UTC日期
              .timeValue(getColumnName10(), LocalTime.now(ZoneId.of("UTC"))) // 设置TIME列值为当前UTC时间
              .timestampTZValue(getColumnName11(), Instant.now()) // 设置TIMESTAMPTZ列值为当前即时时间
              .timestampValue(getColumnName12(), LocalDateTime.now(ZoneOffset.UTC)); // 设置TIMESTAMP列值为当前UTC日期时间
      storage.put(put.build()); // 执行Put操作插入数据
      storage.close(); // 关闭存储连接

      // Act Assert
      assertThatCode( // 验证将INT列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 尝试将INT列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将BIGINT列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName4(), DataType.TEXT)) // 尝试将BIGINT列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将FLOAT列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName5(), DataType.TEXT)) // 尝试将FLOAT列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将DOUBLE列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName6(), DataType.TEXT)) // 尝试将DOUBLE列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将TEXT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName7(), DataType.TEXT)) // 尝试将TEXT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将BLOB列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName8(), DataType.TEXT)) // 尝试将BLOB列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将DATE列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName9(), DataType.TEXT)) // 尝试将DATE列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将TIME列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName10(), DataType.TEXT)) // 尝试将TIME列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将TIMESTAMPTZ列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName11(), DataType.TEXT)) // 尝试将TIMESTAMPTZ列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将TIMESTAMP列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName12(), DataType.TEXT)) // 尝试将TIMESTAMP列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
    } finally {
      admin.dropTable(getNamespace1(), getTable4(), true); // 清理测试表，true表示强制删除
    }
  }

  @Test
  @EnabledIf("isDb2")
  public void
      alterColumnType_Db2_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported() // Db2专用测试：将各种现有数据类型转换为TEXT类型应在支持的情况下正确转换列类型
          throws ExecutionException {
    try (DistributedStorage storage = storageFactory.getStorage()) { // 获取分布式存储实例并使用try-with-resources确保资源释放
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 构建当前表的元数据，包含所有ScalarDB支持的数据类型列
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型列作为分区键
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型列作为聚簇键
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型列待转换
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加BIGINT类型列待转换
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加FLOAT类型列待转换
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加DOUBLE类型列待转换
              .addColumn(getColumnName7(), DataType.TEXT) // 添加TEXT类型列待转换
              .addColumn(getColumnName8(), DataType.BLOB) // 添加BLOB类型列待转换
              .addColumn(getColumnName9(), DataType.DATE) // 添加DATE类型列待转换
              .addColumn(getColumnName10(), DataType.TIME) // 添加TIME类型列待转换
              .addColumn(getColumnName11(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型列待转换
              .addColumn(getColumnName12(), DataType.TIMESTAMP) // 添加TIMESTAMP类型列待转换
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为升序聚簇键
              .build(); // 构建表元数据
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员接口创建测试表
      Put put = // 构建Put操作，为所有列插入测试数据
          Put.newBuilder()
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键值为1
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚簇键值为2
              .intValue(getColumnName3(), 1) // 设置INT列值为1
              .bigIntValue(getColumnName4(), 2L) // 设置BIGINT列值为2
              .floatValue(getColumnName5(), 3.0f) // 设置FLOAT列值为3.0
              .doubleValue(getColumnName6(), 4.0d) // 设置DOUBLE列值为4.0
              .textValue(getColumnName7(), "5") // 设置TEXT列值为"5"
              .blobValue(getColumnName8(), "6".getBytes(StandardCharsets.UTF_8)) // 设置BLOB列值为"6"的字节数组
              .dateValue(getColumnName9(), LocalDate.now(ZoneId.of("UTC"))) // 设置DATE列值为当前UTC日期
              .timeValue(getColumnName10(), LocalTime.now(ZoneId.of("UTC"))) // 设置TIME列值为当前UTC时间
              .timestampTZValue(getColumnName11(), Instant.now()) // 设置TIMESTAMPTZ列值为当前即时时间
              .timestampValue(getColumnName12(), LocalDateTime.now(ZoneOffset.UTC)) // 设置TIMESTAMP列值为当前UTC日期时间
              .build(); // 构建Put操作
      storage.put(put); // 执行Put操作插入数据
      storage.close(); // 关闭存储连接

      // Act Assert
      assertThatCode( // 验证将INT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 尝试将INT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将BIGINT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName4(), DataType.TEXT)) // 尝试将BIGINT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将FLOAT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName5(), DataType.TEXT)) // 尝试将FLOAT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将DOUBLE列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName6(), DataType.TEXT)) // 尝试将DOUBLE列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TEXT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName7(), DataType.TEXT)) // 尝试将TEXT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将BLOB列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName8(), DataType.TEXT)) // 尝试将BLOB列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将DATE列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName9(), DataType.TEXT)) // 尝试将DATE列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TIME列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName10(), DataType.TEXT)) // 尝试将TIME列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TIMESTAMPTZ列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName11(), DataType.TEXT)) // 尝试将TIMESTAMPTZ列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TIMESTAMP列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName12(), DataType.TEXT)) // 尝试将TIMESTAMP列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 构建期望的表元数据，所有列（除BLOB外）都应为TEXT类型
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 分区键保持INT类型
              .addColumn(getColumnName2(), DataType.INT) // 聚簇键保持INT类型
              .addColumn(getColumnName3(), DataType.TEXT) // INT列转换为TEXT
              .addColumn(getColumnName4(), DataType.TEXT) // BIGINT列转换为TEXT
              .addColumn(getColumnName5(), DataType.TEXT) // FLOAT列转换为TEXT
              .addColumn(getColumnName6(), DataType.TEXT) // DOUBLE列转换为TEXT
              .addColumn(getColumnName7(), DataType.TEXT) // TEXT列保持TEXT类型
              .addColumn(getColumnName8(), DataType.BLOB) // BLOB列保持BLOB类型（不支持转换）
              .addColumn(getColumnName9(), DataType.TEXT) // DATE列转换为TEXT
              .addColumn(getColumnName10(), DataType.TEXT) // TIME列转换为TEXT
              .addColumn(getColumnName11(), DataType.TEXT) // TIMESTAMPTZ列转换为TEXT
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为升序聚簇键
              .addColumn(getColumnName12(), DataType.TEXT) // TIMESTAMP列转换为TEXT
              .build(); // 构建期望的表元数据
      assertThat(admin.getTableMetadata(getNamespace1(), getTable4())) // 获取表的元数据并验证
          .isEqualTo(expectedTableMetadata); // 断言实际元数据与期望元数据相等
    } finally {
      admin.dropTable(getNamespace1(), getTable4(), true); // 清理测试表，true表示强制删除
    }
  }

  @Test
  @EnabledIf("isTidb")
  public void
      alterColumnType_Tidb_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported() // TiDB专用测试：将各种现有数据类型转换为TEXT类型应在支持的情况下正确转换列类型
          throws ExecutionException {
    try (DistributedStorage storage = storageFactory.getStorage()) { // 获取分布式存储实例并使用try-with-resources确保资源释放
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 构建当前表的元数据，包含所有ScalarDB支持的数据类型列
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加INT类型列作为分区键
              .addColumn(getColumnName2(), DataType.INT) // 添加INT类型列作为聚簇键
              .addColumn(getColumnName3(), DataType.INT) // 添加INT类型列待转换
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加BIGINT类型列待转换
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加FLOAT类型列待转换
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加DOUBLE类型列待转换
              .addColumn(getColumnName7(), DataType.TEXT) // 添加TEXT类型列待转换
              .addColumn(getColumnName8(), DataType.BLOB) // 添加BLOB类型列待转换
              .addColumn(getColumnName9(), DataType.DATE) // 添加DATE类型列待转换
              .addColumn(getColumnName10(), DataType.TIME) // 添加TIME类型列待转换
              .addColumn(getColumnName11(), DataType.TIMESTAMP) // 添加TIMESTAMP类型列待转换
              .addColumn(getColumnName12(), DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型列待转换
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为升序聚簇键
              .build(); // 构建表元数据

      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员接口创建测试表
      PutBuilder.Buildable put = // 构建Put操作，为所有列插入测试数据
          Put.newBuilder()
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键值为1
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚簇键值为2
              .intValue(getColumnName3(), 1) // 设置INT列值为1
              .bigIntValue(getColumnName4(), 2L) // 设置BIGINT列值为2
              .floatValue(getColumnName5(), 3.0f) // 设置FLOAT列值为3.0
              .doubleValue(getColumnName6(), 4.0d) // 设置DOUBLE列值为4.0
              .textValue(getColumnName7(), "5") // 设置TEXT列值为"5"
              .blobValue(getColumnName8(), "6".getBytes(StandardCharsets.UTF_8)) // 设置BLOB列值为"6"的字节数组
              .dateValue(getColumnName9(), LocalDate.now(ZoneId.of("UTC"))) // 设置DATE列值为当前UTC日期
              .timeValue(getColumnName10(), LocalTime.now(ZoneId.of("UTC"))) // 设置TIME列值为当前UTC时间
              .timestampValue(getColumnName11(), LocalDateTime.now(ZoneOffset.UTC)) // 设置TIMESTAMP列值为当前UTC日期时间
              .timestampTZValue(getColumnName12(), Instant.now()); // 设置TIMESTAMPTZ列值为当前即时时间

      storage.put(put.build()); // 执行Put操作插入数据
      storage.close(); // 关闭存储连接

      // Act Assert
      assertThatCode( // 验证将INT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 尝试将INT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将BIGINT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName4(), DataType.TEXT)) // 尝试将BIGINT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将FLOAT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName5(), DataType.TEXT)) // 尝试将FLOAT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将DOUBLE列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName6(), DataType.TEXT)) // 尝试将DOUBLE列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TEXT列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName7(), DataType.TEXT)) // 尝试将TEXT列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将BLOB列转换为TEXT类型时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName8(), DataType.TEXT)) // 尝试将BLOB列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode( // 验证将DATE列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName9(), DataType.TEXT)) // 尝试将DATE列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TIME列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName10(), DataType.TEXT)) // 尝试将TIME列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TIMESTAMP列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName11(), DataType.TEXT)) // 尝试将TIMESTAMP列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证将TIMESTAMPTZ列转换为TEXT类型时应不抛出异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName12(), DataType.TEXT)) // 尝试将TIMESTAMPTZ列转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 构建期望的表元数据，所有列（除BLOB外）都应为TEXT类型
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 分区键保持INT类型
              .addColumn(getColumnName2(), DataType.INT) // 聚簇键保持INT类型
              .addColumn(getColumnName3(), DataType.TEXT) // INT列转换为TEXT
              .addColumn(getColumnName4(), DataType.TEXT) // BIGINT列转换为TEXT
              .addColumn(getColumnName5(), DataType.TEXT) // FLOAT列转换为TEXT
              .addColumn(getColumnName6(), DataType.TEXT) // DOUBLE列转换为TEXT
              .addColumn(getColumnName7(), DataType.TEXT) // TEXT列保持TEXT类型
              .addColumn(getColumnName8(), DataType.BLOB) // BLOB列保持BLOB类型（不支持转换）
              .addColumn(getColumnName9(), DataType.TEXT) // DATE列转换为TEXT
              .addColumn(getColumnName10(), DataType.TEXT) // TIME列转换为TEXT
              .addColumn(getColumnName11(), DataType.TEXT) // TIMESTAMP列转换为TEXT
              .addColumn(getColumnName12(), DataType.TEXT) // TIMESTAMPTZ列转换为TEXT
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为升序聚簇键
              .build(); // 构建期望的表元数据
      assertThat(admin.getTableMetadata(getNamespace1(), getTable4())) // 获取表的元数据并验证
          .isEqualTo(expectedTableMetadata); // 断言实际元数据与期望元数据相等
    } finally {
      admin.dropTable(getNamespace1(), getTable4(), true); // 清理测试表，true表示强制删除
    }
  }

  @Test
  @Override
  @DisabledIf("isWideningColumnTypeConversionNotFullySupported")
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试列类型拓宽转换应正确转换列类型的测试方法，对不完全支持的数据库禁用
      throws ExecutionException, IOException {
    super.alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly(); // 调用父类的测试方法执行列类型拓宽转换测试
  }

  @Test
  @EnabledIf("isOracle")
  public void alterColumnType_Oracle_WideningConversion_ShouldAlterColumnTypesCorrectly() // Oracle专用测试：列类型拓宽转换应正确转换列类型
      throws ExecutionException, IOException {
    try (DistributedStorage storage = storageFactory.getStorage()) { // 获取分布式存储实例并使用try-with-resources确保资源释放
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 构建当前表的元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个INT类型列作为分区键
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个INT类型列作为聚簇键
              .addColumn(getColumnName3(), DataType.INT) // 添加第三个INT类型列待转换为BIGINT
              .addColumn(getColumnName4(), DataType.FLOAT) // 添加第四个FLOAT类型列待转换为DOUBLE
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 设置第二个列为升序聚簇键
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员接口创建测试表

      int expectedColumn3Value = 1; // 期望的第三个列的值为1
      float expectedColumn4Value = 4.0f; // 期望的第四个列的值为4.0
      PutBuilder.Buildable put = // 构建Put操作，插入测试数据
          Put.newBuilder()
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键值为1
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚簇键值为2
              .intValue(getColumnName3(), expectedColumn3Value) // 设置第三个列值为1
              .floatValue(getColumnName4(), expectedColumn4Value); // 设置第四个列值为4.0
      storage.put(put.build()); // 执行Put操作插入数据

      // Act
      admin.alterColumnType(getNamespace1(), getTable4(), getColumnName3(), DataType.BIGINT); // 将第三个列从INT类型转换为BIGINT类型
      Throwable exception = // 尝试将第四个列从FLOAT类型转换为DOUBLE类型并捕获异常
          catchThrowable(
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName4(), DataType.DOUBLE)); // 尝试将FLOAT列转换为DOUBLE

      // Wait for cache expiry
      Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 等待1秒使缓存过期，确保元数据更新生效

      // Assert
      assertThat(exception).isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为UnsupportedOperationException
      TableMetadata.Builder expectedTableMetadataBuilder = // 构建期望的表元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 分区键保持INT类型
              .addColumn(getColumnName2(), DataType.INT) // 聚簇键保持INT类型
              .addColumn(getColumnName3(), DataType.BIGINT) // 第三个列期望为BIGINT类型
              .addColumn(getColumnName4(), DataType.FLOAT) // 第四个列保持FLOAT类型（转换失败）
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 设置第二个列为升序聚簇键
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建期望的表元数据
      assertThat(admin.getTableMetadata(getNamespace1(), getTable4())) // 获取表的元数据并验证
          .isEqualTo(expectedTableMetadata); // 断言实际元数据与期望元数据相等

      Scan scan = // 构建Scan操作，查询测试数据
          Scan.newBuilder()
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置分区键值为1
              .build(); // 构建Scan操作
      try (Scanner scanner = storage.scan(scan)) { // 执行Scan操作并使用try-with-resources确保资源释放
        List<Result> results = scanner.all(); // 获取所有扫描结果
        assertThat(results).hasSize(1); // 断言结果列表只有1条记录
        Result result = results.get(0); // 获取第一条结果
        assertThat(result.getBigInt(getColumnName3())).isEqualTo(expectedColumn3Value); // 断言第三个列的BIGINT值为1
      }
    } finally {
      admin.dropTable(getNamespace1(), getTable4(), true); // 清理测试表，true表示强制删除
    }
  }

  @Test
  @EnabledIf("isSqlite")
  public void alterColumnType_Sqlite_AlterColumnType_ShouldThrowUnsupportedOperationException() // SQLite专用测试：列类型转换应抛出UnsupportedOperationException异常
      throws ExecutionException {
    try {
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 构建当前表的元数据构建器
          TableMetadata.newBuilder()
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个INT类型列作为分区键
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个INT类型列作为聚簇键
              .addColumn(getColumnName3(), DataType.INT) // 添加第三个INT类型列待转换
              .addPartitionKey(getColumnName1()) // 设置第一个列为分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 设置第二个列为升序聚簇键
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员接口创建测试表

      // Act Assert
      assertThatCode( // 验证列类型转换时应抛出UnsupportedOperationException异常
              () ->
                  admin.alterColumnType(
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 尝试将INT列转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
    } finally {
      admin.dropTable(getNamespace1(), getTable4(), true); // 清理测试表，true表示强制删除
    }
  }

  @Override
  protected boolean isIndexOnBlobColumnSupported() { // 重写父类方法，判断是否支持在BLOB类型列上创建索引
    return !(JdbcTestUtils.isDb2(rdbEngine) || JdbcTestUtils.isOracle(rdbEngine)); // Db2和Oracle不支持在BLOB列上创建索引，其他数据库支持
  }
}