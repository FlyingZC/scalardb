package com.scalar.db.storage.jdbc; // 声明包名，指定该类属于JDBC存储模块

import static org.assertj.core.api.Assertions.assertThat; // 导入静态断言方法，用于测试验证
import static org.assertj.core.api.Assertions.assertThatCode; // 导入静态断言方法，用于验证代码执行不抛异常
import static org.assertj.core.api.Assertions.catchThrowable; // 导入静态方法，用于捕获执行中的异常

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava工具类，用于不可中断的休眠操作
import com.scalar.db.api.Insert; // 导入插入操作接口
import com.scalar.db.api.InsertBuilder; // 导入插入操作构建器接口
import com.scalar.db.api.Result; // 导入查询结果接口
import com.scalar.db.api.Scan; // 导入扫描操作接口
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，描述表结构
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于读取数据库连接配置
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入键类，用于表示分区键和聚簇键
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdminIntegrationTestBase; // 导入Consensus Commit管理员集成测试基类，提供通用测试方法
import com.scalar.db.util.AdminTestUtils; // 导入管理员测试工具类，提供测试辅助方法
import java.io.IOException; // 导入IO异常类
import java.nio.charset.StandardCharsets; // 导入标准字符集常量，用于字符串编码
import java.time.Instant; // 导入时间戳类，表示UTC时间点
import java.time.LocalDate; // 导入本地日期类，表示不含时区的日期
import java.time.LocalDateTime; // 导入本地日期时间类，表示不含时区的日期时间
import java.time.LocalTime; // 导入本地时间类，表示不含时区的时间
import java.time.ZoneId; // 导入时区ID类，用于指定时区
import java.time.ZoneOffset; // 导入时区偏移类，用于指定UTC偏移
import java.util.List; // 导入列表接口，用于存储结果集合
import java.util.Map; // 导入映射接口，用于存储配置选项键值对
import java.util.Properties; // 导入属性类，用于存储数据库连接属性
import java.util.concurrent.TimeUnit; // 导入时间单位枚举，用于指定休眠时间单位
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解，标记测试方法
import org.junit.jupiter.api.condition.DisabledIf; // 导入条件禁用测试注解，当条件为真时禁用测试
import org.junit.jupiter.api.condition.EnabledIf; // 导入条件启用测试注解，当条件为真时启用测试

public class ConsensusCommitAdminIntegrationTestWithJdbcDatabase // 定义针对JDBC数据库的Consensus Commit管理员集成测试类，继承自通用基类以复用测试逻辑
    extends ConsensusCommitAdminIntegrationTestBase { // 继承Consensus Commit管理员集成测试基类，获得通用的测试方法和框架
  private RdbEngineStrategy rdbEngine; // 声明关系数据库引擎策略成员变量，用于识别和处理不同数据库引擎的特殊行为

  @Override // 标注重写父类方法，用于获取测试用的数据库属性配置
  protected Properties getProps(String testName) { // 重写获取属性方法，根据测试名称返回对应的数据库配置属性
    Properties properties = JdbcEnv.getProperties(testName); // 从Jdbc环境获取测试名称对应的属性配置
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置创建关系数据库引擎策略实例，用于后续判断数据库类型
    return properties; // 返回获取到的属性配置
  }

  @Override // 标注重写父类方法，用于获取管理员测试工具类实例
  protected AdminTestUtils getAdminTestUtils(String testName) { // 重写获取测试工具方法，返回JDBC专用的管理员测试工具
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC管理员测试工具实例，传入测试名称对应的属性配置
  }

  @Override // 标注重写父类方法，用于判断是否启用在TEXT列上创建索引的功能
  protected boolean isCreateIndexOnTextColumnEnabled() { // 重写判断方法，返回是否支持在TEXT列上创建索引
    // "admin.createIndex()" for TEXT column fails (the "create index" query runs // 原英文注释说明：在Db2社区版Docker版本上，TEXT列的索引创建会失败（创建索引查询无限期运行）
    // indefinitely) on the Db2 community edition docker version which we use for the CI. // 原英文注释说明：这是我们CI环境使用的Db2社区版Docker版本
    // However, the index creation is successful on Db2 hosted on IBM Cloud. // 原英文注释说明：但在IBM Cloud托管的Db2上，索引创建是成功的
    // So we disable these tests until the issue with the Db2 community edition is resolved. // 原英文注释说明：因此在Db2社区版问题解决之前，我们禁用这些测试
    return !JdbcTestUtils.isDb2(rdbEngine); // 返回非Db2的判断结果，Db2时返回false禁用相关测试
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被条件注解引用而非直接调用
  private boolean isOracle() { // 定义私有方法，用于判断当前数据库是否为Oracle数据库
    return JdbcEnv.isOracle(); // 调用JdbcEnv工具类判断是否为Oracle数据库并返回结果
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被条件注解引用而非直接调用
  private boolean isDb2() { // 定义私有方法，用于判断当前数据库是否为Db2数据库
    return JdbcEnv.isDb2(); // 调用JdbcEnv工具类判断是否为Db2数据库并返回结果
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被条件注解引用而非直接调用
  private boolean isSqlite() { // 定义私有方法，用于判断当前数据库是否为SQLite数据库
    return JdbcEnv.isSqlite(); // 调用JdbcEnv工具类判断是否为SQLite数据库并返回结果
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被条件注解引用而非直接调用
  private boolean isTidb() { // 定义私有方法，用于判断当前数据库是否为TiDB数据库
    return JdbcTestUtils.isTidb(rdbEngine); // 调用JdbcTestUtils工具类判断是否为TiDB数据库并返回结果
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被条件注解引用而非直接调用
  private boolean isColumnTypeConversionToTextNotFullySupported() { // 定义私有方法，用于判断列类型转换为TEXT是否不完全支持
    return JdbcTestUtils.isDb2(rdbEngine) // 判断是否为Db2数据库
        || JdbcTestUtils.isOracle(rdbEngine) // 或判断是否为Oracle数据库
        || JdbcTestUtils.isSqlite(rdbEngine) // 或判断是否为SQLite数据库
        || isTidb(); // 或判断是否为TiDB数据库，任一为真则返回true表示不完全支持
  }

  @SuppressWarnings("unused") // 抑制未使用警告，该方法被条件注解引用而非直接调用
  private boolean isWideningColumnTypeConversionNotFullySupported() { // 定义私有方法，用于判断列类型拓宽转换是否不完全支持
    return JdbcTestUtils.isOracle(rdbEngine) || JdbcTestUtils.isSqlite(rdbEngine); // 判断是否为Oracle或SQLite数据库，任一为真则返回true表示不完全支持
  }

  @Test // 标记为JUnit5测试方法
  @Override // 标注重写父类测试方法
  @DisabledIf("isDb2") // 当isDb2方法返回true时禁用此测试，即Db2数据库不运行此测试
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly() // 测试重命名主键列的功能，验证列重命名是否正确执行
      throws ExecutionException { // 声明可能抛出执行异常
    super.renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly(); // 调用父类的测试方法执行实际的测试逻辑
  }

  @Test // 标记为JUnit5测试方法
  @Override // 标注重写父类测试方法
  @DisabledIf("isDb2") // 当isDb2方法返回true时禁用此测试，即Db2数据库不运行此测试
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly() // 测试重命名索引键列的功能，验证列和索引重命名是否正确执行
      throws ExecutionException { // 声明可能抛出执行异常
    super.renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly(); // 调用父类的测试方法执行实际的测试逻辑
  }

  @Test // 标记为JUnit5测试方法
  @EnabledIf("isDb2") // 当isDb2方法返回true时启用此测试，即仅在Db2数据库上运行此测试
  public void renameColumn_Db2_ForPrimaryOrIndexKeyColumn_ShouldThrowUnsupportedOperationException() // 测试Db2数据库上重命名主键或索引键列应抛出不支持操作异常
      throws ExecutionException { // 声明可能抛出执行异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 测试准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 定义当前表元数据变量
          TableMetadata.newBuilder() // 开始构建表元数据
              .addColumn(COL_NAME1, DataType.INT) // 添加第一列为整数类型
              .addColumn(COL_NAME2, DataType.INT) // 添加第二列为整数类型
              .addColumn(COL_NAME3, DataType.TEXT) // 添加第三列为文本类型
              .addPartitionKey(COL_NAME1) // 设置第一列为分区键
              .addClusteringKey(COL_NAME2) // 设置第二列为聚簇键
              .addSecondaryIndex(COL_NAME3) // 为第三列添加二级索引
              .build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员在命名空间1中创建TABLE4表

      // Act Assert // 测试执行和断言阶段
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME1, COL_NAME4)) // 验证重命名分区键列应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME2, COL_NAME4)) // 验证重命名聚簇键列应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.renameColumn(namespace1, TABLE4, COL_NAME3, COL_NAME4)) // 验证重命名索引键列应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
    } finally { // finally块确保无论测试成功或失败都执行清理
      admin.dropTable(namespace1, TABLE4, true); // 删除创建的测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit5测试方法
  @Override // 标注重写父类测试方法
  @DisabledIf("isColumnTypeConversionToTextNotFullySupported") // 当列类型转换为TEXT不完全支持时禁用此测试
  public void // 测试将各种现有数据类型转换为TEXT类型的功能
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly() // 方法名描述测试目的：验证将各数据类型转换为TEXT是否正确
          throws ExecutionException, IOException, TransactionException { // 声明可能抛出执行异常、IO异常和事务异常
    super // 调用父类的测试方法执行实际的测试逻辑
        .alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly(); // 父类方法实现具体的列类型转换测试
  }

  @Test // 标记为JUnit5测试方法
  @EnabledIf("isOracle") // 当isOracle方法返回true时启用此测试，即仅在Oracle数据库上运行此测试
  public void // 测试Oracle数据库上将各种现有数据类型转换为TEXT类型应抛出不支持操作异常
      alterColumnType_Oracle_AlterColumnTypeFromEachExistingDataTypeToText_ShouldThrowUnsupportedOperationException() // 方法名描述测试目的：验证Oracle对类型转换的限制
          throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 测试准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 定义当前表元数据变量
          TableMetadata.newBuilder() // 开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.INT) // 添加c3列为整数类型
              .addColumn("c4", DataType.BIGINT) // 添加c4列为长整数类型
              .addColumn("c5", DataType.FLOAT) // 添加c5列为浮点类型
              .addColumn("c6", DataType.DOUBLE) // 添加c6列为双精度浮点类型
              .addColumn("c7", DataType.TEXT) // 添加c7列为文本类型
              .addColumn("c8", DataType.BLOB) // 添加c8列为二进制大对象类型
              .addColumn("c9", DataType.DATE) // 添加c9列为日期类型
              .addColumn("c10", DataType.TIME) // 添加c10列为时间类型
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加c11列为带时区的时间戳类型
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2列为聚簇键，升序排列
              .addColumn("c12", DataType.TIMESTAMP) // 添加c12列为时间戳类型
              .build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员在命名空间1中创建TABLE4表
      Insert insert = // 定义插入操作变量
          Insert.newBuilder() // 开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚簇键c2值为2
              .intValue("c3", 1) // 设置c3整数值为1
              .bigIntValue("c4", 2L) // 设置c4长整数值为2
              .floatValue("c5", 3.0f) // 设置c5浮点值为3.0
              .doubleValue("c6", 4.0d) // 设置c6双精度值为4.0
              .textValue("c7", "5") // 设置c7文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置c8二进制值为"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置c9日期值为当前UTC日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置c10时间值为当前UTC时间
              .timestampTZValue("c11", Instant.now()) // 设置c11带时区时间戳值为当前UTC时间点
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)) // 设置c12时间戳值为当前UTC日期时间
              .build(); // 构建插入操作对象
      transactionalInsert(insert); // 事务性地执行插入操作

      // Act Assert // 测试执行和断言阶段
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将整数列c3转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将长整数列c4转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将浮点列c5转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将双精度浮点列c6转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将文本列c7转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将二进制列c8转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将日期列c9转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将时间列c10转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将带时区时间戳列c11转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将时间戳列c12转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
    } finally { // finally块确保无论测试成功或失败都执行清理
      admin.dropTable(namespace1, TABLE4, true); // 删除创建的测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit5测试方法
  @EnabledIf("isDb2") // 当isDb2方法返回true时启用此测试，即仅在Db2数据库上运行此测试
  public void // 测试Db2数据库上将各种现有数据类型转换为TEXT类型，如果支持则应正确转换
      alterColumnType_Db2_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported() // 方法名描述测试目的：验证Db2对类型转换的支持情况
          throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 测试准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 定义表元数据构建器变量
          TableMetadata.newBuilder() // 开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.INT) // 添加c3列为整数类型
              .addColumn("c4", DataType.BIGINT) // 添加c4列为长整数类型
              .addColumn("c5", DataType.FLOAT) // 添加c5列为浮点类型
              .addColumn("c6", DataType.DOUBLE) // 添加c6列为双精度浮点类型
              .addColumn("c7", DataType.TEXT) // 添加c7列为文本类型
              .addColumn("c8", DataType.BLOB) // 添加c8列为二进制大对象类型
              .addColumn("c9", DataType.DATE) // 添加c9列为日期类型
              .addColumn("c10", DataType.TIME) // 添加c10列为时间类型
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加c11列为带时区的时间戳类型
              .addColumn("c12", DataType.TIMESTAMP) // 添加c12列为时间戳类型
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2列为聚簇键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员在命名空间1中创建TABLE4表
      InsertBuilder.Buildable insert = // 定义可构建的插入操作变量
          Insert.newBuilder() // 开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚簇键c2值为2
              .intValue("c3", 1) // 设置c3整数值为1
              .bigIntValue("c4", 2L) // 设置c4长整数值为2
              .floatValue("c5", 3.0f) // 设置c5浮点值为3.0
              .doubleValue("c6", 4.0d) // 设置c6双精度值为4.0
              .textValue("c7", "5") // 设置c7文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置c8二进制值为"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置c9日期值为当前UTC日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置c10时间值为当前UTC时间
              .timestampTZValue("c11", Instant.now()) // 设置c11带时区时间戳值为当前UTC时间点
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)); // 设置c12时间戳值为当前UTC日期时间
      transactionalInsert(insert.build()); // 构建插入操作并事务性地执行

      // Act Assert // 测试执行和断言阶段
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将整数列c3转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将长整数列c4转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将浮点列c5转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将双精度浮点列c6转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将文本列c7转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将二进制列c8转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将日期列c9转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将时间列c10转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将带时区时间戳列c11转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将时间戳列c12转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 定义期望的表元数据变量
          TableMetadata.newBuilder() // 开始构建期望的表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.TEXT) // 添加c3列为文本类型（已转换）
              .addColumn("c4", DataType.TEXT) // 添加c4列为文本类型（已转换）
              .addColumn("c5", DataType.TEXT) // 添加c5列为文本类型（已转换）
              .addColumn("c6", DataType.TEXT) // 添加c6列为文本类型（已转换）
              .addColumn("c7", DataType.TEXT) // 添加c7列为文本类型
              .addColumn("c8", DataType.BLOB) // 添加c8列为二进制大对象类型（未转换）
              .addColumn("c9", DataType.TEXT) // 添加c9列为文本类型（已转换）
              .addColumn("c10", DataType.TEXT) // 添加c10列为文本类型（已转换）
              .addColumn("c11", DataType.TEXT) // 添加c11列为文本类型（已转换）
              .addColumn("c12", DataType.TEXT) // 添加c12列为文本类型（已转换）
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2列为聚簇键，升序排列
              .build(); // 构建期望的表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际表元数据与期望表元数据相等
    } finally { // finally块确保无论测试成功或失败都执行清理
      admin.dropTable(namespace1, TABLE4, true); // 删除创建的测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit5测试方法
  @EnabledIf("isTidb") // 当isTidb方法返回true时启用此测试，即仅在TiDB数据库上运行此测试
  public void // 测试TiDB数据库上将各种现有数据类型转换为TEXT类型，如果支持则应正确转换
      alterColumnType_Tidb_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported() // 方法名描述测试目的：验证TiDB对类型转换的支持情况
          throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 测试准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 定义表元数据构建器变量
          TableMetadata.newBuilder() // 开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.INT) // 添加c3列为整数类型
              .addColumn("c4", DataType.BIGINT) // 添加c4列为长整数类型
              .addColumn("c5", DataType.FLOAT) // 添加c5列为浮点类型
              .addColumn("c6", DataType.DOUBLE) // 添加c6列为双精度浮点类型
              .addColumn("c7", DataType.TEXT) // 添加c7列为文本类型
              .addColumn("c8", DataType.BLOB) // 添加c8列为二进制大对象类型
              .addColumn("c9", DataType.DATE) // 添加c9列为日期类型
              .addColumn("c10", DataType.TIME) // 添加c10列为时间类型
              .addColumn("c11", DataType.TIMESTAMPTZ) // 添加c11列为带时区的时间戳类型
              .addColumn("c12", DataType.TIMESTAMP) // 添加c12列为时间戳类型
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2列为聚簇键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员在命名空间1中创建TABLE4表
      InsertBuilder.Buildable insert = // 定义可构建的插入操作变量
          Insert.newBuilder() // 开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚簇键c2值为2
              .intValue("c3", 1) // 设置c3整数值为1
              .bigIntValue("c4", 2L) // 设置c4长整数值为2
              .floatValue("c5", 3.0f) // 设置c5浮点值为3.0
              .doubleValue("c6", 4.0d) // 设置c6双精度值为4.0
              .textValue("c7", "5") // 设置c7文本值为"5"
              .blobValue("c8", "6".getBytes(StandardCharsets.UTF_8)) // 设置c8二进制值为"6"的UTF-8编码字节数组
              .dateValue("c9", LocalDate.now(ZoneId.of("UTC"))) // 设置c9日期值为当前UTC日期
              .timeValue("c10", LocalTime.now(ZoneId.of("UTC"))) // 设置c10时间值为当前UTC时间
              .timestampTZValue("c11", Instant.now()) // 设置c11带时区时间戳值为当前UTC时间点
              .timestampValue("c12", LocalDateTime.now(ZoneOffset.UTC)); // 设置c12时间戳值为当前UTC日期时间
      transactionalInsert(insert.build()); // 构建插入操作并事务性地执行

      // Act Assert // 测试执行和断言阶段
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证将整数列c3转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.TEXT)) // 验证将长整数列c4转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c5", DataType.TEXT)) // 验证将浮点列c5转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c6", DataType.TEXT)) // 验证将双精度浮点列c6转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c7", DataType.TEXT)) // 验证将文本列c7转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c8", DataType.TEXT)) // 验证将二进制列c8转换为TEXT应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c9", DataType.TEXT)) // 验证将日期列c9转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c10", DataType.TEXT)) // 验证将时间列c10转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c11", DataType.TEXT)) // 验证将带时区时间戳列c11转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c12", DataType.TEXT)) // 验证将时间戳列c12转换为TEXT不应抛出异常
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 定义期望的表元数据变量
          TableMetadata.newBuilder() // 开始构建期望的表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.TEXT) // 添加c3列为文本类型（已转换）
              .addColumn("c4", DataType.TEXT) // 添加c4列为文本类型（已转换）
              .addColumn("c5", DataType.TEXT) // 添加c5列为文本类型（已转换）
              .addColumn("c6", DataType.TEXT) // 添加c6列为文本类型（已转换）
              .addColumn("c7", DataType.TEXT) // 添加c7列为文本类型
              .addColumn("c8", DataType.BLOB) // 添加c8列为二进制大对象类型（未转换）
              .addColumn("c9", DataType.TEXT) // 添加c9列为文本类型（已转换）
              .addColumn("c10", DataType.TEXT) // 添加c10列为文本类型（已转换）
              .addColumn("c11", DataType.TEXT) // 添加c11列为文本类型（已转换）
              .addColumn("c12", DataType.TEXT) // 添加c12列为文本类型（已转换）
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC) // 设置c2列为聚簇键，升序排列
              .build(); // 构建期望的表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际表元数据与期望表元数据相等
    } finally { // finally块确保无论测试成功或失败都执行清理
      admin.dropTable(namespace1, TABLE4, true); // 删除创建的测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit5测试方法
  @Override // 标注重写父类测试方法
  @DisabledIf("isWideningColumnTypeConversionNotFullySupported") // 当列类型拓宽转换不完全支持时禁用此测试
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试列类型拓宽转换的功能，验证拓宽转换是否正确执行
      throws ExecutionException, IOException, TransactionException { // 声明可能抛出执行异常、IO异常和事务异常
    super.alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly(); // 调用父类的测试方法执行实际的测试逻辑
  }

  @Test // 标记为JUnit5测试方法
  @EnabledIf("isOracle") // 当isOracle方法返回true时启用此测试，即仅在Oracle数据库上运行此测试
  public void alterColumnType_Oracle_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试Oracle数据库上的列类型拓宽转换功能
      throws ExecutionException, TransactionException { // 声明可能抛出执行异常和事务异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 测试准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 定义表元数据构建器变量
          TableMetadata.newBuilder() // 开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.INT) // 添加c3列为整数类型，将被拓宽为BIGINT
              .addColumn("c4", DataType.FLOAT) // 添加c4列为浮点类型，将被拓宽为DOUBLE
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2列为聚簇键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员在命名空间1中创建TABLE4表

      int expectedColumn3Value = 1; // 定义c3列的期望值为1
      float expectedColumn4Value = 4.0f; // 定义c4列的期望值为4.0
      InsertBuilder.Buildable insert = // 定义可构建的插入操作变量
          Insert.newBuilder() // 开始构建插入操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1值为1
              .clusteringKey(Key.ofInt("c2", 2)) // 设置聚簇键c2值为2
              .intValue("c3", expectedColumn3Value) // 设置c3整数值为期望值1
              .floatValue("c4", expectedColumn4Value); // 设置c4浮点值为期望值4.0
      transactionalInsert(insert.build()); // 构建插入操作并事务性地执行

      // Act // 测试执行阶段
      admin.alterColumnType(namespace1, TABLE4, "c3", DataType.BIGINT); // 将c3列类型从INT拓宽为BIGINT
      Throwable exception = // 定义异常变量，用于捕获类型转换时抛出的异常
          catchThrowable(() -> admin.alterColumnType(namespace1, TABLE4, "c4", DataType.DOUBLE)); // 尝试将c4列类型从FLOAT拓宽为DOUBLE并捕获异常

      // Wait for cache expiry // 等待缓存过期
      Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地休眠1秒，等待元数据缓存过期

      // Assert // 测试断言阶段
      assertThat(exception).isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常，Oracle不支持FLOAT到DOUBLE的拓宽
      TableMetadata.Builder expectedTableMetadataBuilder = // 定义期望的表元数据构建器变量
          TableMetadata.newBuilder() // 开始构建期望的表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.BIGINT) // 添加c3列为长整数类型（已转换）
              .addColumn("c4", DataType.FLOAT) // 添加c4列为浮点类型（未转换，因为Oracle不支持FLOAT到DOUBLE的拓宽）
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2列为聚簇键，升序排列
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建期望的表元数据对象
      assertThat(admin.getTableMetadata(namespace1, TABLE4)).isEqualTo(expectedTableMetadata); // 断言实际表元数据与期望表元数据相等

      Scan scan = // 定义扫描操作变量
          Scan.newBuilder() // 开始构建扫描操作
              .namespace(namespace1) // 设置命名空间
              .table(TABLE4) // 设置表名
              .partitionKey(Key.ofInt("c1", 1)) // 设置分区键c1值为1
              .build(); // 构建扫描操作对象
      List<Result> results = transactionalScan(scan); // 事务性地执行扫描操作并获取结果列表
      assertThat(results).hasSize(1); // 断言结果列表大小为1
      Result result = results.get(0); // 获取结果列表中的第一个结果
      assertThat(result.getBigInt("c3")).isEqualTo(expectedColumn3Value); // 断言c3列的长整数值等于期望值1，验证类型转换后数据正确
    } finally { // finally块确保无论测试成功或失败都执行清理
      admin.dropTable(namespace1, TABLE4, true); // 删除创建的测试表，true表示强制删除
    }
  }

  @Test // 标记为JUnit5测试方法
  @EnabledIf("isSqlite") // 当isSqlite方法返回true时启用此测试，即仅在SQLite数据库上运行此测试
  public void alterColumnType_Sqlite_AlterColumnType_ShouldThrowUnsupportedOperationException() // 测试SQLite数据库上修改列类型应抛出不支持操作异常
      throws ExecutionException { // 声明可能抛出执行异常
    try { // 开始try块，用于捕获异常并确保资源清理
      // Arrange // 测试准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 定义表元数据构建器变量
          TableMetadata.newBuilder() // 开始构建表元数据
              .addColumn("c1", DataType.INT) // 添加c1列为整数类型
              .addColumn("c2", DataType.INT) // 添加c2列为整数类型
              .addColumn("c3", DataType.INT) // 添加c3列为整数类型，将被尝试修改为TEXT
              .addPartitionKey("c1") // 设置c1列为分区键
              .addClusteringKey("c2", Scan.Ordering.Order.ASC); // 设置c2列为聚簇键，升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(namespace1, TABLE4, currentTableMetadata, options); // 使用管理员在命名空间1中创建TABLE4表

      // Act Assert // 测试执行和断言阶段
      assertThatCode(() -> admin.alterColumnType(namespace1, TABLE4, "c3", DataType.TEXT)) // 验证SQLite上修改列类型应抛出不支持操作异常
          .isInstanceOf(UnsupportedOperationException.class); // 断言捕获的异常类型为不支持操作异常
    } finally { // finally块确保无论测试成功或失败都执行清理
      admin.dropTable(namespace1, TABLE4, true); // 删除创建的测试表，true表示强制删除
    }
  }

  @Override // 标注重写父类方法，用于判断是否支持在BLOB列上创建索引
  protected boolean isIndexOnBlobColumnSupported() { // 重写判断方法，返回是否支持在BLOB列上创建索引
    return !(JdbcTestUtils.isDb2(rdbEngine) || JdbcTestUtils.isOracle(rdbEngine)); // 返回非Db2且非Oracle的判断结果，Db2和Oracle不支持在BLOB列上创建索引
  }
} // 类定义结束
