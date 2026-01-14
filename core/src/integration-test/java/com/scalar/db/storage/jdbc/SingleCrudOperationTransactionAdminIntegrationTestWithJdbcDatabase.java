package com.scalar.db.storage.jdbc; // 包声明，定义该类所属的包路径

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库的assertThat方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入AssertJ的assertThatCode方法，用于验证代码执行时的异常行为
import static org.assertj.core.api.Assertions.catchThrowable; // 静态导入AssertJ的catchThrowable方法，用于捕获执行代码时抛出的异常

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava库的Uninterruptibles工具类，用于不可中断的线程休眠操作
import com.scalar.db.api.Insert; // 导入ScalarDB的Insert接口，用于定义插入操作
import com.scalar.db.api.InsertBuilder; // 导入ScalarDB的InsertBuilder接口，用于构建插入操作
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示查询结果
import com.scalar.db.api.Scan; // 导入ScalarDB的Scan接口，用于定义扫描查询操作
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata接口，表示表的元数据信息
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的DatabaseConfig类，用于配置数据库连接参数
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的ExecutionException异常类，表示存储执行异常
import com.scalar.db.exception.transaction.TransactionException; // 导入ScalarDB的TransactionException异常类，表示事务异常
import com.scalar.db.io.DataType; // 导入ScalarDB的DataType枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入ScalarDB的Key类，用于表示主键或聚类键
import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionAdminIntegrationTestBase; // 导入单CRUD操作事务管理器集成测试基类，提供通用的测试方法
import com.scalar.db.util.AdminTestUtils; // 导入ScalarDB的AdminTestUtils工具类，提供管理操作测试的辅助方法
import java.io.IOException; // 导入Java IO异常类
import java.nio.charset.StandardCharsets; // 导入标准字符集类，用于字符编码转换
import java.time.Instant; // 导入Instant类，表示时间戳
import java.time.LocalDate; // 导入LocalDate类，表示本地日期
import java.time.LocalDateTime; // 导入LocalDateTime类，表示本地日期时间
import java.time.LocalTime; // 导入LocalTime类，表示本地时间
import java.time.ZoneId; // 导入ZoneId类，表示时区ID
import java.time.ZoneOffset; // 导入ZoneOffset类，表示时区偏移量
import java.util.List; // 导入List接口，表示列表集合
import java.util.Map; // 导入Map接口，表示键值对映射
import java.util.Properties; // 导入Properties类，用于管理配置属性
import java.util.concurrent.TimeUnit; // 导入TimeUnit枚举，表示时间单位
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import org.junit.jupiter.api.condition.DisabledIf; // 导入JUnit 5的DisabledIf注解，根据条件禁用测试
import org.junit.jupiter.api.condition.EnabledIf; // 导入JUnit 5的EnabledIf注解，根据条件启用测试

public class SingleCrudOperationTransactionAdminIntegrationTestWithJdbcDatabase // 测试类声明，用于测试基于JDBC数据库的单CRUD操作事务管理器的管理功能集成测试
    extends SingleCrudOperationTransactionAdminIntegrationTestBase { // 继承单CRUD操作事务管理器集成测试基类，复用基础测试逻辑
  private RdbEngineStrategy rdbEngine; // 成员变量，存储关系数据库引擎策略对象，用于识别不同数据库类型（如MySQL、PostgreSQL、Oracle等）的特定行为

  @Override // 重写父类方法，提供JDBC数据库特定的属性配置
  protected Properties getProps(String testName) { // 方法：获取测试用的数据库配置属性，参数testName为测试名称，返回配置属性对象
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv环境获取指定测试名称的数据库配置属性
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置属性创建关系数据库引擎策略对象，用于识别数据库类型
    return properties; // 返回获取到的数据库配置属性
  }

  @Override // 重写父类方法，提供JDBC数据库特定的测试工具类
  protected AdminTestUtils getAdminTestUtils(String testName) { // 方法：获取管理操作测试工具类实例，参数testName为测试名称，返回测试工具对象
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC数据库特定的管理测试工具类实例，传入测试名称对应的配置属性
  }

  @Override // 重写父类方法，判断当前数据库是否支持在TEXT类型列上创建索引
  protected boolean isCreateIndexOnTextColumnEnabled() { // 方法：判断是否启用在TEXT列上创建索引的测试，返回布尔值表示是否支持
    // "admin.createIndex()" for TEXT column fails (the "create index" query runs
    // indefinitely) on the Db2 community edition docker version which we use for the CI.
    // However, the index creation is successful on Db2 hosted on IBM Cloud.
    // So we disable these tests until the issue with the Db2 community edition is resolved.
    return !JdbcTestUtils.isDb2(rdbEngine); // 返回非Db2数据库的判断结果，因为Db2社区版在TEXT列上创建索引会无限期挂起
  }

  @SuppressWarnings("unused") // 压缩未使用警告注解，因为该方法被JUnit的条件注解引用
  private boolean isOracle() { // 私有方法：判断当前数据库是否为Oracle数据库，返回布尔值
    return JdbcEnv.isOracle(); // 调用JdbcEnv工具类的静态方法判断是否为Oracle数据库
  }

  @SuppressWarnings("unused") // 压缩未使用警告注解，因为该方法被JUnit的条件注解引用
  private boolean isDb2() { // 私有方法：判断当前数据库是否为Db2数据库，返回布尔值
    return JdbcEnv.isDb2(); // 调用JdbcEnv工具类的静态方法判断是否为Db2数据库
  }

  @SuppressWarnings("unused") // 压缩未使用警告注解，因为该方法被JUnit的条件注解引用
  private boolean isSqlite() { // 私有方法：判断当前数据库是否为SQLite数据库，返回布尔值
    return JdbcEnv.isSqlite(); // 调用JdbcEnv工具类的静态方法判断是否为SQLite数据库
  }

  @SuppressWarnings("unused") // 压缩未使用警告注解，因为该方法被JUnit的条件注解引用
  private boolean isTidb() { // 私有方法：判断当前数据库是否为TiDB数据库，返回布尔值
    return JdbcTestUtils.isTidb(rdbEngine); // 调用JdbcTestUtils工具类的静态方法判断是否为TiDB数据库
  }

  @SuppressWarnings("unused") // 压缩未使用警告注解，因为该方法被JUnit的条件注解引用
  private boolean isColumnTypeConversionToTextNotFullySupported() { // 私有方法：判断当前数据库是否不完全支持将列类型转换为TEXT类型，返回布尔值
    return JdbcTestUtils.isDb2(rdbEngine) // 检查是否为Db2数据库，Db2对某些类型转换有限制
        || JdbcTestUtils.isOracle(rdbEngine) // 检查是否为Oracle数据库，Oracle对某些类型转换有限制
        || JdbcTestUtils.isSqlite(rdbEngine) // 检查是否为SQLite数据库，SQLite对某些类型转换有限制
        || isTidb(); // 检查是否为TiDB数据库，TiDB对某些类型转换有限制
  }

  @SuppressWarnings("unused") // 压缩未使用警告注解，因为该方法被JUnit的条件注解引用
  private boolean isWideningColumnTypeConversionNotFullySupported() { // 私有方法：判断当前数据库是否不完全支持列类型的扩展转换（如INT转BIGINT），返回布尔值
    return JdbcTestUtils.isOracle(rdbEngine) || JdbcTestUtils.isSqlite(rdbEngine); // 检查是否为Oracle或SQLite数据库，这两种数据库对扩展类型转换有限制
  }

  @Test // 标记为JUnit测试方法
  @Override // 重写父类的测试方法
  @DisabledIf("isDb2") // 如果是Db2数据库则禁用此测试，因为Db2不支持重命名主键或索引列
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly() // 测试方法：验证重命名主键列时能正确重命名列名
      throws ExecutionException { // 声明可能抛出执行异常
    super.renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly(); // 调用父类的测试方法执行实际的测试逻辑
  }

  @Test // 标记为JUnit测试方法
  @Override // 重写父类的测试方法
  @DisabledIf("isDb2") // 如果是Db2数据库则禁用此测试，因为Db2不支持重命名主键或索引列
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly() // 测试方法：验证重命名索引键列时能正确重命名列名和索引
      throws ExecutionException { // 声明可能抛出执行异常
    super.renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly(); // 调用父类的测试方法执行实际的测试逻辑
  }

  @Test // 标记为JUnit测试方法
  @EnabledIf("isDb2") // 仅当是Db2数据库时启用此测试，专门测试Db2的不支持行为
  public void renameColumn_Db2_ForPrimaryOrIndexKeyColumn_ShouldThrowUnsupportedOperationException() // 测试方法：验证Db2数据库在尝试重命名主键或索引键列时抛出UnsupportedOperationException异常
      throws ExecutionException { // 声明可能抛出执行异常
    try { // 开始try块，用于捕获异常和清理资源
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表元数据对象，定义表结构
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn(COL_NAME1, DataType.INT) // 添加第一列COL_NAME1，数据类型为INT
              .addColumn(COL_NAME2, DataType.INT) // 添加第二列COL_NAME2，数据类型为INT
              .addColumn(COL_NAME3, DataType.TEXT) // 添加第三列COL_NAME3，数据类型为TEXT
              .addPartitionKey(COL_NAME1) // 设置COL_NAME1为分区键
              .addClusteringKey(COL_NAME2) // 设置COL_NAME2为聚类键
              .addSecondaryIndex(COL_NAME3) // 为COL_NAME3添加二级索引
              .build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员对象创建测试表

      // Act Assert
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME1, COL_NAME4)) // 验证重命名主键列COL_NAME1到COL_NAME4时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME2, COL_NAME4)) // 验证重命名聚类键列COL_NAME2到COL_NAME4时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME3, COL_NAME4)) // 验证重命名索引键列COL_NAME3到COL_NAME4时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
    } finally { // finally块确保资源被清理
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit测试方法
  @Override // 重写父类的测试方法
  @DisabledIf("isColumnTypeConversionToTextNotFullySupported") // 如果数据库不完全支持类型转换为TEXT则禁用此测试
  public void // 测试方法：验证将每种现有数据类型转换为TEXT类型时能正确修改列类型
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly()
          throws ExecutionException, IOException, TransactionException { // 声明可能抛出执行异常、IO异常和事务异常
    super // 调用父类的测试方法执行实际的测试逻辑
        .alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly();
  }

  @Test // 标记为JUnit测试方法
  @EnabledIf("isOracle") // 仅当是Oracle数据库时启用此测试，专门测试Oracle的不支持行为
  public void // 测试方法：验证Oracle数据库在尝试将每种现有数据类型转换为TEXT类型时抛出UnsupportedOperationException异常
      alterColumnType_Oracle_AlterColumnTypeFromEachExistingDataTypeToText_ShouldThrowUnsupportedOperationException()
          throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常和清理资源
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表元数据对象，定义包含各种数据类型的表结构
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT
              .addColumn("c3", DataType.INT) // 添加列c3，数据类型为INT
              .addColumn("c4", DataType.BIGINT) // 添加列c4，数据类型为BIGINT
              .addColumn("c5", DataType.FLOAT) // 添加列c5，数据类型为FLOAT
              .addColumn("c6", DataType.DOUBLE) // 添加列c6，数据类型为DOUBLE
              .addColumn("c7", DataType.TEXT) // 添加列c7，数据类型为TEXT
              .addColumn("c8", DataType.BLOB) // 添加列c8，数据类型为BLOB
              .addColumn("c9", DataType.DATE) // 添加列c9，数据类型为DATE
              .addColumn("c10", DataType.TIME) // 添加列c10，数据类型为TIME
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加列c11，数据类型为TIMESTAMPTZ（带时区的时间戳）
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2为聚类键，升序排列
              .addColumn("c12", DataType.TIMESTAMP) // 添加列c12，数据类型为TIMESTAMP
              .build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员对象创建测试表
      Insert insert = // 创建插入操作对象，用于插入测试数据
          Insert.newBuilder() // 使用建造者模式开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", 1) // 设置列c3的整数值为1
              .bigIntValue("c4", 2L) // 设置列c4的长整数值为2
              .floatValue("c5", 3.0f) // 设置列c5的浮点数值为3.0
              .doubleValue("c6", 4.0d) // 设置列c6的双精度浮点数值为4.0
              .textValue("c7", "5") // 设置列c7的文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置列c8的BLOB值为字符串"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置列c9的日期值为UTC时区的当前日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置列c10的时间值为UTC时区的当前时间
              .timestampTZValue("c11", Instant.now()) // 设置列c11的带时区时间戳值为当前时刻
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)) // 设置列c12的时间戳值为UTC偏移量的当前日期时间
              .build(); // 构建插入操作对象
      transactionalInsert(insert); // 执行事务性插入操作

      // Act Assert
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将INT类型列c3转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将BIGINT类型列c4转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将FLOAT类型列c5转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将DOUBLE类型列c6转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将已经是TEXT类型的列c7转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将BLOB类型列c8转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将DATE类型列c9转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将TIME类型列c10转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将TIMESTAMPTZ类型列c11转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将TIMESTAMP类型列c12转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
    } finally { // finally块确保资源被清理
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit测试方法
  @EnabledIf("isDb2") // 仅当是Db2数据库时启用此测试，专门测试Db2的部分支持行为
  public void // 测试方法：验证Db2数据库在尝试将每种现有数据类型转换为TEXT类型时，对于支持的类型能正确修改列类型
      alterColumnType_Db2_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported()
          throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常和清理资源
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据建造者对象
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT
              .addColumn("c3", DataType.INT) // 添加列c3，数据类型为INT
              .addColumn("c4", DataType.BIGINT) // 添加列c4，数据类型为BIGINT
              .addColumn("c5", DataType.FLOAT) // 添加列c5，数据类型为FLOAT
              .addColumn("c6", DataType.DOUBLE) // 添加列c6，数据类型为DOUBLE
              .addColumn("c7", DataType.TEXT) // 添加列c7，数据类型为TEXT
              .addColumn("c8", DataType.BLOB) // 添加列c8，数据类型为BLOB
              .addColumn("c9", DataType.DATE) // 添加列c9，数据类型为DATE
              .addColumn("c10", DataType.TIME) // 添加列c10，数据类型为TIME
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加列c11，数据类型为TIMESTAMPTZ
              .addColumn("c12", DataType.TIMESTAMP) // 添加列c12，数据类型为TIMESTAMP
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员对象创建测试表
      InsertBuilder.Buildable insert = // 创建插入操作建造者对象
          Insert.newBuilder() // 使用建造者模式开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", 1) // 设置列c3的整数值为1
              .bigIntValue("c4", 2L) // 设置列c4的长整数值为2
              .floatValue("c5", 3.0f) // 设置列c5的浮点数值为3.0
              .doubleValue("c6", 4.0d) // 设置列c6的双精度浮点数值为4.0
              .textValue("c7", "5") // 设置列c7的文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置列c8的BLOB值为字符串"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置列c9的日期值为UTC时区的当前日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置列c10的时间值为UTC时区的当前时间
              .timestampTZValue("c11", Instant.now()) // 设置列c11的带时区时间戳值为当前时刻
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)); // 设置列c12的时间戳值为UTC偏移量的当前日期时间
      transactionalInsert(insert.build()); // 构建插入操作对象并执行事务性插入

      // Act Assert
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将INT类型列c3转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将BIGINT类型列c4转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将FLOAT类型列c5转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将DOUBLE类型列c6转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将已经是TEXT类型的列c7转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将BLOB类型列c8转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将DATE类型列c9转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将TIME类型列c10转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将TIMESTAMPTZ类型列c11转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将TIMESTAMP类型列c12转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 创建期望的表元数据对象，定义转换后的表结构
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT（未转换）
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT（未转换）
              .addColumn("c3", DataType.TEXT) // 添加列c3，数据类型为TEXT（已转换）
              .addColumn("c4", DataType.TEXT) // 添加列c4，数据类型为TEXT（已转换）
              .addColumn("c5", DataType.TEXT) // 添加列c5，数据类型为TEXT（已转换）
              .addColumn("c6", DataType.TEXT) // 添加列c6，数据类型为TEXT（已转换）
              .addColumn("c7", DataType.TEXT) // 添加列c7，数据类型为TEXT（未转换）
              .addColumn("c8", DataType.BLOB) // 添加列c8，数据类型为BLOB（未转换）
              .addColumn("c9", DataType.TEXT) // 添加列c9，数据类型为TEXT（已转换）
              .addColumn("c10", DataType.TEXT) // 添加列c10，数据类型为TEXT（已转换）
              .addColumn("c11", DataType.TEXT) // 添加列c11，数据类型为TEXT（已转换）
              .addColumn("c12", DataType.TEXT) // 添加列c12，数据类型为TEXT（已转换）
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2为聚类键，升序排列
              .build(); // 构建期望的表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际表元数据与期望表元数据相等
    } finally { // finally块确保资源被清理
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit测试方法
  @EnabledIf("isTidb") // 仅当是TiDB数据库时启用此测试，专门测试TiDB的部分支持行为
  public void // 测试方法：验证TiDB数据库在尝试将每种现有数据类型转换为TEXT类型时，对于支持的类型能正确修改列类型
      alterColumnType_TiDB_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported()
          throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常和清理资源
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据建造者对象
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT
              .addColumn("c3", DataType.INT) // 添加列c3，数据类型为INT
              .addColumn("c4", DataType.BIGINT) // 添加列c4，数据类型为BIGINT
              .addColumn("c5", DataType.FLOAT) // 添加列c5，数据类型为FLOAT
              .addColumn("c6", DataType.DOUBLE) // 添加列c6，数据类型为DOUBLE
              .addColumn("c7", DataType.TEXT) // 添加列c7，数据类型为TEXT
              .addColumn("c8", DataType.BLOB) // 添加列c8，数据类型为BLOB
              .addColumn("c9", DataType.DATE) // 添加列c9，数据类型为DATE
              .addColumn("c10", DataType.TIME) // 添加列c10，数据类型为TIME
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加列c11，数据类型为TIMESTAMPTZ
              .addColumn("c12", DataType.TIMESTAMP) // 添加列c12，数据类型为TIMESTAMP
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员对象创建测试表
      InsertBuilder.Buildable insert = // 创建插入操作建造者对象
          Insert.newBuilder() // 使用建造者模式开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", 1) // 设置列c3的整数值为1
              .bigIntValue("c4", 2L) // 设置列c4的长整数值为2
              .floatValue("c5", 3.0f) // 设置列c5的浮点数值为3.0
              .doubleValue("c6", 4.0d) // 设置列c6的双精度浮点数值为4.0
              .textValue("c7", "5") // 设置列c7的文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置列c8的BLOB值为字符串"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置列c9的日期值为UTC时区的当前日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置列c10的时间值为UTC时区的当前时间
              .timestampTZValue("c11", Instant.now()) // 设置列c11的带时区时间戳值为当前时刻
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)); // 设置列c12的时间戳值为UTC偏移量的当前日期时间
      transactionalInsert(insert.build()); // 构建插入操作对象并执行事务性插入

      // Act Assert
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将INT类型列c3转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将BIGINT类型列c4转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将FLOAT类型列c5转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将DOUBLE类型列c6转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将已经是TEXT类型的列c7转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将BLOB类型列c8转换为TEXT类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将DATE类型列c9转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将TIME类型列c10转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将TIMESTAMPTZ类型列c11转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将TIMESTAMP类型列c12转换为TEXT类型时不抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 创建期望的表元数据对象，定义转换后的表结构
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT（未转换）
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT（未转换）
              .addColumn("c3", DataType.TEXT) // 添加列c3，数据类型为TEXT（已转换）
              .addColumn("c4", DataType.TEXT) // 添加列c4，数据类型为TEXT（已转换）
              .addColumn("c5", DataType.TEXT) // 添加列c5，数据类型为TEXT（已转换）
              .addColumn("c6", DataType.TEXT) // 添加列c6，数据类型为TEXT（已转换）
              .addColumn("c7", DataType.TEXT) // 添加列c7，数据类型为TEXT（未转换）
              .addColumn("c8", DataType.BLOB) // 添加列c8，数据类型为BLOB（未转换）
              .addColumn("c9", DataType.TEXT) // 添加列c9，数据类型为TEXT（已转换）
              .addColumn("c10", DataType.TEXT) // 添加列c10，数据类型为TEXT（已转换）
              .addColumn("c11", DataType.TEXT) // 添加列c11，数据类型为TEXT（已转换）
              .addColumn("c12", DataType.TEXT) // 添加列c12，数据类型为TEXT（已转换）
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2为聚类键，升序排列
              .build(); // 构建期望的表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际表元数据与期望表元数据相等
    } finally { // finally块确保资源被清理
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit测试方法
  @Override // 重写父类的测试方法
  @DisabledIf("isWideningColumnTypeConversionNotFullySupported") // 如果数据库不完全支持扩展类型转换则禁用此测试
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试方法：验证列类型的扩展转换（如INT转BIGINT）能正确修改列类型
      throws ExecutionException, IOException, TransactionException { // 声明可能抛出执行异常、IO异常和事务异常
    super.alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly(); // 调用父类的测试方法执行实际的测试逻辑
  }

  @Test // 标记为JUnit测试方法
  @EnabledIf("isOracle") // 仅当是Oracle数据库时启用此测试，专门测试Oracle的部分支持行为
  public void alterColumnType_Oracle_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试方法：验证Oracle数据库在执行扩展类型转换时，对于支持的类型能正确修改列类型
      throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常和清理资源
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据建造者对象
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT
              .addColumn("c3", DataType.INT) // 添加列c3，数据类型为INT
              .addColumn("c4", DataType.FLOAT) // 添加列c4，数据类型为FLOAT
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员对象创建测试表

      int expectedColumn3Value = 1; // 定义列c3的期望值为1
      float expectedColumn4Value = 4.0f; // 定义列c4的期望值为4.0
      InsertBuilder.Buildable insert = // 创建插入操作建造者对象
          Insert.newBuilder() // 使用建造者模式开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚类键c2的值为2
              .intValue("c3", expectedColumn3Value) // 设置列c3的整数值为期望值1
              .floatValue("c4", expectedColumn4Value); // 设置列c4的浮点数值为期望值4.0
      transactionalInsert(insert.build()); // 构建插入操作对象并执行事务性插入

      // Act
      admin.alterColumnType(namespace1, TABLE4, "c3", DataType.BIGINT); // 执行列类型转换，将c3从INT转换为BIGINT
      Throwable exception = // 捕获执行列类型转换时抛出的异常
          catchThrowable(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.DOUBLE)); // 尝试将c4从FLOAT转换为DOUBLE并捕获异常

      // Wait for cache expiry
      Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地休眠1秒，等待缓存过期

      // Assert
      assertThat(exception).isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为UnsupportedOperationException
      TableMetadata.Builder expectedTableMetadataBuilder = // 创建期望的表元数据建造者对象
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT（未转换）
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT（未转换）
              .addColumn("c3", DataType.BIGINT) // 添加列c3，数据类型为BIGINT（已转换）
              .addColumn("c4", DataType.FLOAT) // 添加列c4，数据类型为FLOAT（未转换）
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键，升序排列
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建期望的表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际表元数据与期望表元数据相等

      Scan scan = // 创建扫描操作对象
          Scan.newBuilder() // 使用建造者模式开始构建扫描操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1的值为1
              .build(); // 构建扫描操作对象
      List<Result> results = transactionalScan(scan); // 执行事务性扫描操作获取结果列表
      assertThat(results).hasSize(1); // 断言结果列表包含1条记录
      Result result = results.get(0); // 获取结果列表中的第一条记录
      assertThat(result.getBigInt("c3")).isEqualTo(expectedColumn3Value); // 断言列c3的长整数值等于期望值1
    } finally { // finally块确保资源被清理
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit测试方法
  @EnabledIf("isSqlite") // 仅当是SQLite数据库时启用此测试，专门测试SQLite的不支持行为
  public void alterColumnType_Sqlite_AlterColumnType_ShouldThrowUnsupportedOperationException() // 测试方法：验证SQLite数据库在尝试修改列类型时抛出UnsupportedOperationException异常
      throws ExecutionException { // 声明可能抛出执行异常
    try { // 开始try块，用于捕获异常和清理资源
      // Arrange
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据建造者对象
          TableMetadata.newBuilder() // 使用建造者模式开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加列c1，数据类型为INT
              .addColumn("c2", DataType.INT) // 添加列c2，数据类型为INT
              .addColumn("c3", DataType.INT) // 添加列c3，数据类型为INT
              .addPartitionKey("c1") // 设置c1为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2为聚类键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员对象创建测试表

      // Act Assert
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证SQLite在尝试修改列类型时抛出UnsupportedOperationException异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
    } finally { // finally块确保资源被清理
      admin.dropTable(namespace1, TABLE4, true); // 删除测试表，true表示强制删除
    }
  }

  @Override // 重写父类方法，判断当前数据库是否支持在BLOB类型列上创建索引
  protected boolean isIndexOnBlobColumnSupported() { // 方法：判断是否支持在BLOB列上创建索引，返回布尔值
    return !(JdbcTestUtils.isDb2(rdbEngine) || JdbcTestUtils.isOracle(rdbEngine)); // 返回非Db2且非Oracle的判断结果，因为这两种数据库不支持在BLOB列上创建索引
  }
}