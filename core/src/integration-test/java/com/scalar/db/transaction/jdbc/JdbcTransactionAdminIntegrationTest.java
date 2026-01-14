package com.scalar.db.transaction.jdbc; // 包声明，定义该类属于JDBC事务管理器的集成测试包

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionAdminIntegrationTestBase;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Insert;
import com.scalar.db.api.InsertBuilder;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.storage.jdbc.JdbcConfig;
import com.scalar.db.storage.jdbc.JdbcEnv;
import com.scalar.db.storage.jdbc.JdbcTestUtils;
import com.scalar.db.storage.jdbc.RdbEngineFactory;
import com.scalar.db.storage.jdbc.RdbEngineStrategy;
import com.scalar.db.util.AdminTestUtils;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;
import org.junit.jupiter.api.condition.EnabledIf;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

public class JdbcTransactionAdminIntegrationTest // JDBC事务管理员集成测试类，继承自分布式事务管理员集成测试基类，专门用于测试JDBC存储的事务管理员功能
    extends DistributedTransactionAdminIntegrationTestBase { // 继承基类，获得通用的集成测试方法和框架
  RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略成员变量，用于识别和适配不同数据库的特定行为

  @Override // 重写父类方法，提供JDBC特定的测试名称
  protected String getTestName() { // 获取测试名称方法，用于标识当前测试的名称
    return "tx_admin_jdbc"; // 返回JDBC事务管理员测试的标识名称
  }

  @Override // 重写父类方法，提供JDBC特定的配置属性
  protected Properties getProperties(String testName) { // 获取配置属性方法，根据测试名称返回数据库配置属性
    Properties properties = new Properties(); // 创建新的属性对象用于存储配置
    properties.putAll(JdbcEnv.getProperties(testName)); // 从JDBC环境获取基础配置属性并添加到属性对象中
    properties.setProperty(DatabaseConfig.TRANSACTION_MANAGER, JdbcConfig.TRANSACTION_MANAGER_NAME); // 设置事务管理器属性为JDBC事务管理器名称
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置创建关系型数据库引擎策略实例并保存到成员变量
    return properties; // 返回配置好的属性对象
  }

  @Disabled("JDBC transactions don't have Coordinator tables") // 禁用此测试，因为JDBC事务不使用协调器表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void createCoordinatorTables_ShouldCreateCoordinatorTablesCorrectly() // 测试创建协调器表的方法，验证协调器表是否正确创建
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.createCoordinatorTables_ShouldCreateCoordinatorTablesCorrectly(); // 调用父类的测试方法实现
  }

  @Disabled("JDBC transactions don't have Coordinator tables") // 禁用此测试，因为JDBC事务不使用协调器表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void // 测试当协调器表已存在时创建协调器表应该抛出非法参数异常的方法
      createCoordinatorTables_CoordinatorTablesAlreadyExist_ShouldThrowIllegalArgumentException() { // 方法名描述了测试场景和预期行为
    super // 调用父类的测试方法实现
        .createCoordinatorTables_CoordinatorTablesAlreadyExist_ShouldThrowIllegalArgumentException(); // 执行父类的测试逻辑
  }

  @Disabled("JDBC transactions don't have Coordinator tables") // 禁用此测试，因为JDBC事务不使用协调器表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void // 测试使用IF_NOT_EXISTS选项创建协调器表时，如果表已存在不应抛出异常的方法
      createCoordinatorTables_IfNotExist_CoordinatorTablesAlreadyExist_ShouldNotThrowAnyException() { // 方法名描述了测试场景和预期行为
    super // 调用父类的测试方法实现
        .createCoordinatorTables_IfNotExist_CoordinatorTablesAlreadyExist_ShouldNotThrowAnyException(); // 执行父类的测试逻辑
  }

  @Disabled("JDBC transactions don't have Coordinator tables") // 禁用此测试，因为JDBC事务不使用协调器表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void dropCoordinatorTables_ShouldDropCoordinatorTablesCorrectly() // 测试删除协调器表的方法，验证协调器表是否正确删除
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.dropCoordinatorTables_ShouldDropCoordinatorTablesCorrectly(); // 调用父类的测试方法实现
  }

  @Disabled("JDBC transactions don't have Coordinator tables") // 禁用此测试，因为JDBC事务不使用协调器表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void // 测试当协调器表不存在时删除协调器表应该抛出非法参数异常的方法
      dropCoordinatorTables_CoordinatorTablesDoNotExist_ShouldThrowIllegalArgumentException() // 方法名描述了测试场景和预期行为
          throws ExecutionException { // 声明可能抛出存储执行异常
    super.dropCoordinatorTables_CoordinatorTablesDoNotExist_ShouldThrowIllegalArgumentException(); // 调用父类的测试方法实现
  }

  @Disabled("JDBC transactions don't have Coordinator tables") // 禁用此测试，因为JDBC事务不使用协调器表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void dropCoordinatorTables_IfExist_CoordinatorTablesDoNotExist_ShouldNotThrowAnyException() // 测试使用IF_EXISTS选项删除协调器表时，如果表不存在不应抛出异常的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.dropCoordinatorTables_IfExist_CoordinatorTablesDoNotExist_ShouldNotThrowAnyException(); // 调用父类的测试方法实现
  }

  // TODO: implement later // 待实现的方法标记，表示此功能将在后续版本中实现
  @Test // 标记为测试方法
  @Disabled("JDBC transactions don't support upgrade()") // 禁用此测试，因为JDBC事务不支持升级操作
  @Override // 重写父类测试方法
  public void // 测试当元数据表存在但命名空间表不存在时，升级操作应该创建命名空间表并导入现有命名空间的方法
      upgrade_WhenMetadataTableExistsButNotNamespacesTable_ShouldCreateNamespacesTableAndImportExistingNamespaces() {} // 方法体为空，表示功能尚未实现

  @Override // 重写父类方法
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理员测试工具方法，用于提供管理员操作的测试辅助工具
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，表示JDBC事务管理员不使用此工具类
  }

  @Override // 重写父类方法
  protected boolean isCreateIndexOnTextColumnEnabled() { // 检查是否支持在TEXT列上创建索引的方法
    // "admin.createIndex()" for TEXT column fails (the "create index" query runs // 注释说明：在TEXT列上创建索引失败（创建索引查询无限期运行）
    // indefinitely) on the Db2 community edition docker version which we use for the CI. // 这发生在CI环境中使用的Db2社区版Docker版本上
    // However, the index creation is successful on Db2 hosted on IBM Cloud. // 但是在IBM Cloud托管的Db2上，索引创建是成功的
    // So we disable these tests until the issue with the Db2 community edition is resolved. // 因此我们禁用这些测试，直到Db2社区版的问题得到解决
    return !JdbcTestUtils.isDb2(rdbEngine); // 返回是否不是Db2数据库，如果不是Db2则支持在TEXT列上创建索引
  }

  @SuppressWarnings("unused") // 抑制未使用警告注解，表示此方法可能未被使用但保留用于测试条件判断
  private boolean isOracle() { // 检查是否为Oracle数据库的私有方法
    return JdbcEnv.isOracle(); // 调用JDBC环境工具类判断当前数据库是否为Oracle
  }

  @SuppressWarnings("unused") // 抑制未使用警告注解
  private boolean isDb2() { // 检查是否为Db2数据库的私有方法
    return JdbcEnv.isDb2(); // 调用JDBC环境工具类判断当前数据库是否为Db2
  }

  @SuppressWarnings("unused") // 抑制未使用警告注解
  private boolean isSqlite() { // 检查是否为SQLite数据库的私有方法
    return JdbcEnv.isSqlite(); // 调用JDBC环境工具类判断当前数据库是否为SQLite
  }

  @SuppressWarnings("unused") // 抑制未使用警告注解
  private boolean isTidb() { // 检查是否为TiDB数据库的私有方法
    return JdbcTestUtils.isTidb(rdbEngine); // 调用JDBC测试工具类判断当前数据库是否为TiDB
  }

  @SuppressWarnings("unused") // 抑制未使用警告注解
  private boolean isColumnTypeConversionToTextNotFullySupported() { // 检查列类型转换为TEXT是否不完全支持的私有方法
    return JdbcTestUtils.isDb2(rdbEngine) // 如果是Db2数据库则返回true
        || JdbcTestUtils.isOracle(rdbEngine) // 或者是Oracle数据库则返回true
        || JdbcTestUtils.isSqlite(rdbEngine) // 或者是SQLite数据库则返回true
        || isTidb(); // 或者是TiDB数据库则返回true
  }

  @SuppressWarnings("unused") // 抑制未使用警告注解
  private boolean isWideningColumnTypeConversionNotFullySupported() { // 检查列类型扩展转换是否不完全支持的私有方法
    return JdbcTestUtils.isOracle(rdbEngine) || JdbcTestUtils.isSqlite(rdbEngine); // 如果是Oracle或SQLite数据库则返回true，表示不完全支持类型扩展转换
  }

  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isDb2") // 如果是Db2数据库则禁用此测试
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly() // 测试重命名主键列的方法，验证主键列是否正确重命名
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly(); // 调用父类的测试方法实现
  }

  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isDb2") // 如果是Db2数据库则禁用此测试
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly() // 测试重命名索引键列的方法，验证索引键列和索引是否正确重命名
      throws ExecutionException { // 声明可能抛出存储执行异常
    super.renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly(); // 调用父类的测试方法实现
  }

  @Test // 标记为测试方法
  @EnabledIf("isDb2") // 如果是Db2数据库则启用此测试
  public void renameColumn_Db2_ForPrimaryOrIndexKeyColumn_ShouldThrowUnsupportedOperationException() // 测试在Db2数据库中重命名主键或索引键列应该抛出不支持操作异常的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 准备阶段，设置测试数据和环境
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表的元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(COL_NAME1, DataType.INT) // 添加整数类型的列COL_NAME1
              .addColumn(COL_NAME2, DataType.INT) // 添加整数类型的列COL_NAME2
              .addColumn(COL_NAME3, DataType.TEXT) // 添加文本类型的列COL_NAME3
              .addPartitionKey(COL_NAME1) // 设置COL_NAME1为分区键
              .addClusteringKey(COL_NAME2) // 设置COL_NAME2为聚类键
              .addSecondaryIndex(COL_NAME3) // 为COL_NAME3添加二级索引
              .build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员创建测试表

      // Act Assert // 执行并断言阶段，验证方法行为
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME1, COL_NAME4)) // 验证重命名分区键列COL_NAME1为COL_NAME4应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME2, COL_NAME4)) // 验证重命名聚类键列COL_NAME2为COL_NAME4应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME3, COL_NAME4)) // 验证重命名索引键列COL_NAME3为COL_NAME4应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
    } finally { // finally块确保无论是否发生异常都执行清理操作
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isColumnTypeConversionToTextNotFullySupported") // 如果列类型转换为TEXT不完全支持则禁用此测试
  public void // 测试将各种现有数据类型转换为TEXT类型的方法，验证列类型是否正确转换
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly() // 方法名描述了测试场景和预期行为
          throws ExecutionException, IOException, TransactionException { // 声明可能抛出存储执行异常、IO异常或事务异常
    super // 调用父类的测试方法实现
        .alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly(); // 执行父类的测试逻辑
  }

  @Test // 标记为测试方法
  @EnabledIf("isOracle") // 如果是Oracle数据库则启用此测试
  public void // 测试在Oracle数据库中将各种现有数据类型转换为TEXT类型应该抛出不支持操作异常的方法
      alterColumnType_Oracle_AlterColumnTypeFromEachExistingDataTypeToText_ShouldThrowUnsupportedOperationException() // 方法名描述了测试场景和预期行为
          throws ExecutionException, TransactionException { // 声明可能抛出存储执行异常或事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 准备阶段，设置测试数据和环境
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表的元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.INT) // 添加整数类型的列c3
              .addColumn("c4", DataType.BIGINT) // 添加长整数类型的列c4
              .addColumn("c5", DataType.FLOAT) // 添加浮点数类型的列c5
              .addColumn("c6", DataType.DOUBLE) // 添加双精度浮点数类型的列c6
              .addColumn("c7", DataType.TEXT) // 添加文本类型的列c7
              .addColumn("c8", DataType.BLOB) // 添加二进制大对象类型的列c8
              .addColumn("c9", DataType.DATE) // 添加日期类型的列c9
              .addColumn("c10", DataType.TIME) // 添加时间类型的列c10
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加带时区的时间戳类型的列c11
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2为聚类键并按升序排列
              .addColumn("c12", DataType.TIMESTAMP) // 添加时间戳类型的列c12
              .build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员创建测试表
      Insert insert = // 创建插入操作对象
          Insert.newBuilder() // 使用构建器模式创建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", 1) // 设置列c3的整数值为1
              .bigIntValue("c4", 2L) // 设置列c4的长整数值为2
              .floatValue("c5", 3.0f) // 设置列c5的浮点数值为3.0
              .doubleValue("c6", 4.0d) // 设置列c6的双精度浮点数值为4.0
              .textValue("c7", "5") // 设置列c7的文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置列c8的二进制值为"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置列c9的日期值为当前UTC日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置列c10的时间值为当前UTC时间
              .timestampTZValue("c11", Instant.now()) // 设置列c11的带时区时间戳值为当前瞬时时间
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)) // 设置列c12的时间戳值为当前UTC日期时间
              .build(); // 构建插入操作对象
      transactionalInsert(insert); // 使用事务方式执行插入操作

      // Act Assert // 执行并断言阶段，验证方法行为
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将整数列c3转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将长整数列c4转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将浮点数列c5转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将双精度浮点数列c6转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将文本列c7转换为TEXT类型应该不抛出任何异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将二进制大对象列c8转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将日期列c9转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将时间列c10转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将带时区时间戳列c11转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将时间戳列c12转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
    } finally { // finally块确保无论是否发生异常都执行清理操作
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为测试方法
  @EnabledIf("isDb2") // 如果是Db2数据库则启用此测试
  public void // 测试在Db2数据库中将各种现有数据类型转换为TEXT类型的方法，验证支持的类型转换是否正确执行
      alterColumnType_Db2_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported() // 方法名描述了测试场景和预期行为
          throws ExecutionException, TransactionException { // 声明可能抛出存储执行异常或事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 准备阶段，设置测试数据和环境
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据构建器对象
          TableMetadata.newBuilder() // 使用构建器模式开始创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.INT) // 添加整数类型的列c3
              .addColumn("c4", DataType.BIGINT) // 添加长整数类型的列c4
              .addColumn("c5", DataType.FLOAT) // 添加浮点数类型的列c5
              .addColumn("c6", DataType.DOUBLE) // 添加双精度浮点数类型的列c6
              .addColumn("c7", DataType.TEXT) // 添加文本类型的列c7
              .addColumn("c8", DataType.BLOB) // 添加二进制大对象类型的列c8
              .addColumn("c9", DataType.DATE) // 添加日期类型的列c9
              .addColumn("c10", DataType.TIME) // 添加时间类型的列c10
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加带时区的时间戳类型的列c11
              .addColumn("c12", DataType.TIMESTAMP) // 添加时间戳类型的列c12
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键并按升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员创建测试表
      InsertBuilder.Buildable insert = // 创建可构建的插入操作对象
          Insert.newBuilder() // 使用构建器模式开始创建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", 1) // 设置列c3的整数值为1
              .bigIntValue("c4", 2L) // 设置列c4的长整数值为2
              .floatValue("c5", 3.0f) // 设置列c5的浮点数值为3.0
              .doubleValue("c6", 4.0d) // 设置列c6的双精度浮点数值为4.0
              .textValue("c7", "5") // 设置列c7的文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置列c8的二进制值为"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置列c9的日期值为当前UTC日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置列c10的时间值为当前UTC时间
              .timestampTZValue("c11", Instant.now()) // 设置列c11的带时区时间戳值为当前瞬时时间
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)); // 设置列c12的时间戳值为当前UTC日期时间
      transactionalInsert(insert.build()); // 使用事务方式执行插入操作

      // Act Assert // 执行并断言阶段，验证方法行为
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将整数列c3转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将长整数列c4转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将浮点数列c5转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将双精度浮点数列c6转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将文本列c7转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将二进制大对象列c8转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将日期列c9转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将时间列c10转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将带时区时间戳列c11转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将时间戳列c12转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 创建预期的表元数据对象用于验证
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.TEXT) // 添加文本类型的列c3（已转换）
              .addColumn("c4", DataType.TEXT) // 添加文本类型的列c4（已转换）
              .addColumn("c5", DataType.TEXT) // 添加文本类型的列c5（已转换）
              .addColumn("c6", DataType.TEXT) // 添加文本类型的列c6（已转换）
              .addColumn("c7", DataType.TEXT) // 添加文本类型的列c7（已转换）
              .addColumn("c8", DataType.BLOB) // 添加二进制大对象类型的列c8（未转换）
              .addColumn("c9", DataType.TEXT) // 添加文本类型的列c9（已转换）
              .addColumn("c10", DataType.TEXT) // 添加文本类型的列c10（已转换）
              .addColumn("c11", DataType.TEXT) // 添加文本类型的列c11（已转换）
              .addColumn("c12", DataType.TEXT) // 添加文本类型的列c12（已转换）
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2为聚类键并按升序排列
              .build(); // 构建表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际的表元数据与预期的表元数据相等
    } finally { // finally块确保无论是否发生异常都执行清理操作
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为测试方法
  @EnabledIf("isTidb") // 如果是TiDB数据库则启用此测试
  public void // 测试在TiDB数据库中将各种现有数据类型转换为TEXT类型的方法，验证支持的类型转换是否正确执行
      alterColumnType_Tidb_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported() // 方法名描述了测试场景和预期行为
          throws ExecutionException, TransactionException { // 声明可能抛出存储执行异常或事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 准备阶段，设置测试数据和环境
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据构建器对象
          TableMetadata.newBuilder() // 使用构建器模式开始创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.INT) // 添加整数类型的列c3
              .addColumn("c4", DataType.BIGINT) // 添加长整数类型的列c4
              .addColumn("c5", DataType.FLOAT) // 添加浮点数类型的列c5
              .addColumn("c6", DataType.DOUBLE) // 添加双精度浮点数类型的列c6
              .addColumn("c7", DataType.TEXT) // 添加文本类型的列c7
              .addColumn("c8", DataType.BLOB) // 添加二进制大对象类型的列c8
              .addColumn("c9", DataType.DATE) // 添加日期类型的列c9
              .addColumn("c10", DataType.TIME) // 添加时间类型的列c10
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加带时区的时间戳类型的列c11
              .addColumn("c12", DataType.TIMESTAMP) // 添加时间戳类型的列c12
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键并按升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员创建测试表
      InsertBuilder.Buildable insert = // 创建可构建的插入操作对象
          Insert.newBuilder() // 使用构建器模式开始创建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", 1) // 设置列c3的整数值为1
              .bigIntValue("c4", 2L) // 设置列c4的长整数值为2
              .floatValue("c5", 3.0f) // 设置列c5的浮点数值为3.0
              .doubleValue("c6", 4.0d) // 设置列c6的双精度浮点数值为4.0
              .textValue("c7", "5") // 设置列c7的文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置列c8的二进制值为"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置列c9的日期值为当前UTC日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置列c10的时间值为当前UTC时间
              .timestampTZValue("c11", Instant.now()) // 设置列c11的带时区时间戳值为当前瞬时时间
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)); // 设置列c12的时间戳值为当前UTC日期时间
      transactionalInsert(insert.build()); // 使用事务方式执行插入操作

      // Act Assert // 执行并断言阶段，验证方法行为
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将整数列c3转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将长整数列c4转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将浮点数列c5转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将双精度浮点数列c6转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将文本列c7转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将二进制大对象列c8转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将日期列c9转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将时间列c10转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将带时区时间戳列c11转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将时间戳列c12转换为TEXT类型应该不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 创建预期的表元数据对象用于验证
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.TEXT) // 添加文本类型的列c3（已转换）
              .addColumn("c4", DataType.TEXT) // 添加文本类型的列c4（已转换）
              .addColumn("c5", DataType.TEXT) // 添加文本类型的列c5（已转换）
              .addColumn("c6", DataType.TEXT) // 添加文本类型的列c6（已转换）
              .addColumn("c7", DataType.TEXT) // 添加文本类型的列c7（已转换）
              .addColumn("c8", DataType.BLOB) // 添加二进制大对象类型的列c8（未转换）
              .addColumn("c9", DataType.TEXT) // 添加文本类型的列c9（已转换）
              .addColumn("c10", DataType.TEXT) // 添加文本类型的列c10（已转换）
              .addColumn("c11", DataType.TEXT) // 添加文本类型的列c11（已转换）
              .addColumn("c12", DataType.TEXT) // 添加文本类型的列c12（已转换）
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2为聚类键并按升序排列
              .build(); // 构建表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际的表元数据与预期的表元数据相等
    } finally { // finally块确保无论是否发生异常都执行清理操作
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isWideningColumnTypeConversionNotFullySupported") // 如果列类型扩展转换不完全支持则禁用此测试
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试列类型扩展转换的方法，验证列类型是否正确扩展
      throws ExecutionException, IOException, TransactionException { // 声明可能抛出存储执行异常、IO异常或事务异常
    super.alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly(); // 调用父类的测试方法实现
  }

  @Test // 标记为测试方法
  @EnabledIf("isOracle") // 如果是Oracle数据库则启用此测试
  public void alterColumnType_Oracle_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试在Oracle数据库中列类型扩展转换的方法
      throws ExecutionException, TransactionException { // 声明可能抛出存储执行异常或事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 准备阶段，设置测试数据和环境
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据构建器对象
          TableMetadata.newBuilder() // 使用构建器模式开始创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.INT) // 添加整数类型的列c3
              .addColumn("c4", DataType.FLOAT) // 添加浮点数类型的列c4
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键并按升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员创建测试表

      int expectedColumn3Value = 1; // 定义列c3的预期整数值为1
      float expectedColumn4Value = 4.0f; // 定义列c4的预期浮点数值为4.0
      InsertBuilder.Buildable insert = // 创建可构建的插入操作对象
          Insert.newBuilder() // 使用构建器模式开始创建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", expectedColumn3Value) // 设置列c3的整数值为预期值1
              .floatValue("c4", expectedColumn4Value); // 设置列c4的浮点数值为预期值4.0
      transactionalInsert(insert.build()); // 使用事务方式执行插入操作

      // Act // 执行阶段，执行列类型转换操作
      admin.alterColumnType(namespace1, TABLE4, "c3", DataType.BIGINT); // 将列c3从整数类型转换为长整数类型
      Throwable exception = // 捕获异常对象
          catchThrowable(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.DOUBLE)); // 尝试将列c4从浮点数类型转换为双精度浮点数类型并捕获可能抛出的异常

      // Wait for cache expiry // 等待缓存过期
      Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地睡眠1秒，等待缓存过期

      // Assert // 断言阶段，验证执行结果
      assertThat(exception).isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常，表示Oracle不支持FLOAT到DOUBLE的转换
      TableMetadata.Builder expectedTableMetadataBuilder = // 创建预期的表元数据构建器对象
          TableMetadata.newBuilder() // 使用构建器模式开始创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.BIGINT) // 添加长整数类型的列c3（已转换）
              .addColumn("c4", DataType.FLOAT) // 添加浮点数类型的列c4（未转换）
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键并按升序排列
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际的表元数据与预期的表元数据相等

      Scan scan = // 创建扫描操作对象
          Scan.newBuilder() // 使用构建器模式创建扫描操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .build(); // 构建扫描操作对象
      List<Result> results = transactionalScan(scan); // 使用事务方式执行扫描操作并获取结果列表
      assertThat(results).hasSize(1); // 断言结果列表的大小为1
      Result result = results.get(0); // 获取结果列表中的第一个结果
      assertThat(result.getBigInt("c3")).isEqualTo(expectedColumn3Value); // 断言结果中列c3的长整数值等于预期值1
    } finally { // finally块确保无论是否发生异常都执行清理操作
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为测试方法
  @EnabledIf("isSqlite") // 如果是SQLite数据库则启用此测试
  public void alterColumnType_Sqlite_AlterColumnType_ShouldThrowUnsupportedOperationException() // 测试在SQLite数据库中修改列类型应该抛出不支持操作异常的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 准备阶段，设置测试数据和环境
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据构建器对象
          TableMetadata.newBuilder() // 使用构建器模式开始创建表元数据
              .addColumn("c1", DataType.INT) // 添加整数类型的列c1
              .addColumn("c2", DataType.INT) // 添加整数类型的列c2
              .addColumn("c3", DataType.INT) // 添加整数类型的列c3
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键并按升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员创建测试表

      // Act Assert // 执行并断言阶段，验证方法行为
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将列c3转换为TEXT类型应该抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为不支持操作异常
    } finally { // finally块确保无论是否发生异常都执行清理操作
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Override // 重写父类方法
  protected boolean isIndexOnBlobColumnSupported() { // 检查是否支持在BLOB列上创建索引的方法
    return !(JdbcTestUtils.isDb2(rdbEngine) || JdbcTestUtils.isOracle(rdbEngine)); // 返回是否不是Db2或Oracle数据库，如果不是则支持在BLOB列上创建索引
  }

  @Override // 重写父类方法
  protected void transactionalInsert(Insert insert) throws TransactionException { // 事务插入方法，使用事务方式执行插入操作
    // Wait for cache expiry // 等待缓存过期
    Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地睡眠1秒，等待缓存过期以确保元数据更新

    try (DistributedTransactionManager manager = transactionFactory.getTransactionManager()) { // 使用try-with-resources获取事务管理器，确保资源自动关闭
      DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
      transaction.insert(insert); // 在事务中执行插入操作
      transaction.commit(); // 提交事务
    } // 自动关闭事务管理器资源
  }

  @Override // 重写父类方法
  protected List<Result> transactionalScan(Scan scan) throws TransactionException { // 事务扫描方法，使用事务方式执行扫描操作并返回结果列表
    // Wait for cache expiry // 等待缓存过期
    Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地睡眠1秒，等待缓存过期以确保元数据更新

    try (DistributedTransactionManager manager = transactionFactory.getTransactionManager()) { // 使用try-with-resources获取事务管理器，确保资源自动关闭
      DistributedTransaction transaction = manager.start(); // 启动一个新的分布式事务
      List<Result> results = transaction.scan(scan); // 在事务中执行扫描操作并获取结果列表
      transaction.commit(); // 提交事务
      return results; // 返回扫描结果列表
    } // 自动关闭事务管理器资源
  }
}