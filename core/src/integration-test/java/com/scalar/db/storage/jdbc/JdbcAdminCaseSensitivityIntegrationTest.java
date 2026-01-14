package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的存储实现类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言验证
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ断言库的静态方法，用于验证代码执行是否抛出异常
import static org.assertj.core.api.Assertions.catchThrowable; // 导入AssertJ断言库的静态方法，用于捕获抛出的异常

import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口，定义了基本的存储操作
import com.scalar.db.api.DistributedStorageAdminCaseSensitivityIntegrationTestBase; // 导入分布式存储管理员大小写敏感集成测试基类，提供通用的测试方法
import com.scalar.db.api.Put; // 导入Put操作类，用于插入或更新数据
import com.scalar.db.api.PutBuilder; // 导入Put操作构建器，用于构建Put操作
import com.scalar.db.api.Result; // 导入Result类，表示查询结果
import com.scalar.db.api.Scan; // 导入Scan操作类，用于扫描查询数据
import com.scalar.db.api.Scanner; // 导入Scanner接口，用于迭代扫描结果
import com.scalar.db.api.TableMetadata; // 导入表元数据类，描述表的结构信息
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于配置数据库连接参数
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，表示存储操作执行失败
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入Key类，用于表示主键或聚类键
import com.scalar.db.util.AdminTestUtils; // 导入管理员测试工具类，提供测试辅助方法
import java.io.IOException; // 导入IO异常类，处理输入输出异常
import java.nio.charset.StandardCharsets; // 导入标准字符集类，用于字符编码转换
import java.time.Instant; // 导入Instant类，表示时间戳
import java.time.LocalDate; // 导入LocalDate类，表示日期
import java.time.LocalDateTime; // 导入LocalDateTime类，表示本地日期时间
import java.time.LocalTime; // 导入LocalTime类，表示本地时间
import java.time.ZoneId; // 导入ZoneId类，表示时区ID
import java.time.ZoneOffset; // 导入ZoneOffset类，表示时区偏移量
import java.util.List; // 导入List接口，表示列表集合
import java.util.Map; // 导入Map接口，表示键值对映射
import java.util.Properties; // 导入Properties类，用于管理配置属性
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.condition.DisabledIf; // 导入JUnit5的条件注解，根据条件禁用测试
import org.junit.jupiter.api.condition.EnabledIf; // 导入JUnit5的条件注解，根据条件启用测试

public class JdbcAdminCaseSensitivityIntegrationTest // JDBC存储管理员大小写敏感集成测试类，继承自基类，专门测试JDBC存储在大小写敏感场景下的管理员操作
    extends DistributedStorageAdminCaseSensitivityIntegrationTestBase { // 继承分布式存储管理员大小写敏感集成测试基类，复用通用的测试逻辑
  private RdbEngineStrategy rdbEngine; // 成员变量：关系型数据库引擎策略对象，用于根据不同的数据库类型执行特定的操作

  @Override // 重写父类方法，提供JDBC特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置的方法，参数testName为测试名称
    Properties properties = JdbcEnv.getProperties(testName); // 调用JdbcEnv获取测试环境属性配置
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置创建关系型数据库引擎策略对象，用于识别当前使用的数据库类型
    return properties; // 返回配置属性
  }

  @Override // 重写父类方法，提供JDBC特定的测试工具
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理员测试工具的方法，参数testName为测试名称
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC管理员测试工具对象
  }

  @Override // 重写父类方法，判断是否支持在TEXT列上创建索引
  protected boolean isCreateIndexOnTextColumnEnabled() { // 判断是否启用在TEXT列上创建索引的方法
    // "admin.createIndex()" for TEXT column fails (the "create index" query runs
    // indefinitely) on Db2 community edition version but works on Db2 hosted on IBM Cloud.
    // So we disable these tests until the issue is resolved. // 注释说明：在Db2社区版上，TEXT列的createIndex操作会无限期运行，但在IBM Cloud上的Db2可以正常工作，因此在问题解决前禁用这些测试
    return !JdbcTestUtils.isDb2(rdbEngine); // 如果不是Db2数据库则返回true，否则返回false，即Db2数据库不支持在TEXT列上创建索引
  }

  @SuppressWarnings("unused") // 抑制未使用警告，因为该方法可能被条件注解引用
  private boolean isOracle() { // 判断当前数据库是否为Oracle数据库的方法
    return JdbcEnv.isOracle(); // 调用JdbcEnv判断当前环境是否为Oracle数据库
  }

  @SuppressWarnings("unused") // 抑制未使用警告，因为该方法可能被条件注解引用
  private boolean isDb2() { // 判断当前数据库是否为Db2数据库的方法
    return JdbcEnv.isDb2(); // 调用JdbcEnv判断当前环境是否为Db2数据库
  }

  @SuppressWarnings("unused") // 抑制未使用警告，因为该方法可能被条件注解引用
  private boolean isSqlite() { // 判断当前数据库是否为Sqlite数据库的方法
    return JdbcEnv.isSqlite(); // 调用JdbcEnv判断当前环境是否为Sqlite数据库
  }

  @SuppressWarnings("unused") // 抑制未使用警告，因为该方法可能被条件注解引用
  private boolean isTidb() { // 判断当前数据库是否为TiDB数据库的方法
    return JdbcTestUtils.isTidb(rdbEngine); // 调用JdbcTestUtils判断当前数据库引擎是否为TiDB
  }

  @SuppressWarnings("unused") // 抑制未使用警告，因为该方法可能被条件注解引用
  private boolean isColumnTypeConversionToTextNotFullySupported() { // 判断列类型转换为TEXT是否不完全支持的方法
    return JdbcTestUtils.isDb2(rdbEngine) // 如果是Db2数据库则返回true，表示不完全支持
        || JdbcTestUtils.isOracle(rdbEngine) // 或者是Oracle数据库则返回true，表示不完全支持
        || JdbcTestUtils.isSqlite(rdbEngine) // 或者是Sqlite数据库则返回true，表示不完全支持
        || isTidb(); // 或者是TiDB数据库则返回true，表示不完全支持
  }

  @SuppressWarnings("unused") // 抑制未使用警告，因为该方法可能被条件注解引用
  private boolean isWideningColumnTypeConversionNotFullySupported() { // 判断列类型 widening 转换是否不完全支持的方法
    return JdbcTestUtils.isOracle(rdbEngine) || JdbcTestUtils.isSqlite(rdbEngine); // Oracle或Sqlite数据库不完全支持列类型 widening 转换
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isSqlite") // 如果是Sqlite数据库则禁用该测试
  public void // 测试方法：对于包含非ScalarDB管理表的命名空间，删除命名空间应该抛出IllegalArgumentException异常
      dropNamespace_ForNamespaceWithNonScalarDBManagedTables_ShouldThrowIllegalArgumentException() {} // 空实现，因为Sqlite不支持该操作

  @Test // 测试方法注解，标记这是一个测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isDb2") // 如果是Db2数据库则禁用该测试
  public void renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly() // 测试方法：重命名主键列应该正确重命名列
      throws ExecutionException { // 可能抛出存储执行异常
    super.renameColumn_ForPrimaryKeyColumn_ShouldRenameColumnCorrectly(); // 调用父类的测试方法执行测试
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isDb2") // 如果是Db2数据库则禁用该测试
  public void renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly() // 测试方法：重命名索引键列应该正确重命名列和索引
      throws ExecutionException { // 可能抛出存储执行异常
    super.renameColumn_ForIndexKeyColumn_ShouldRenameColumnAndIndexCorrectly(); // 调用父类的测试方法执行测试
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @EnabledIf("isDb2") // 仅当是Db2数据库时启用该测试
  public void renameColumn_Db2_ForPrimaryOrIndexKeyColumn_ShouldThrowUnsupportedOperationException() // 测试方法：Db2数据库中重命名主键或索引键列应该抛出UnsupportedOperationException异常
      throws ExecutionException { // 可能抛出存储执行异常
    try { // 开始try块，用于捕获异常
      // Arrange // 准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.TEXT) // 添加第三个列，类型为TEXT
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2()) // 设置第二个列为聚类键
              .addSecondaryIndex(getColumnName3()) // 为第三个列添加二级索引
              .build(); // 构建表元数据对象
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员创建表

      // Act Assert // 执行并断言阶段
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行重命名列操作
                  admin.renameColumn( // 调用管理员重命名列方法
                      getNamespace1(), getTable4(), getColumnName1(), getColumnName4())) // 重命名主键列
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行重命名列操作
                  admin.renameColumn( // 调用管理员重命名列方法
                      getNamespace1(), getTable4(), getColumnName2(), getColumnName4())) // 重命名聚类键列
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行重命名列操作
                  admin.renameColumn( // 调用管理员重命名列方法
                      getNamespace1(), getTable4(), getColumnName3(), getColumnName4())) // 重命名索引键列
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
    } finally { // finally块确保资源清理
      admin.dropTable(getNamespace1(), getTable4(), true); // 删除创建的测试表
    }
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isColumnTypeConversionToTextNotFullySupported") // 如果列类型转换为TEXT不完全支持则禁用该测试
  public void // 测试方法：将每种现有数据类型转换为TEXT应该正确更改列类型
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly()
          throws ExecutionException, IOException { // 可能抛出存储执行异常或IO异常
    super // 调用父类的测试方法执行测试
        .alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectly(); // 执行父类的列类型转换测试
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @EnabledIf("isOracle") // 仅当是Oracle数据库时启用该测试
  public void // 测试方法：Oracle数据库中将每种现有数据类型转换为TEXT应该抛出UnsupportedOperationException异常
      alterColumnType_Oracle_AlterColumnTypeFromEachExistingDataTypeToText_ShouldThrowUnsupportedOperationException()
          throws ExecutionException { // 可能抛出存储执行异常
    try (DistributedStorage storage = storageFactory.getStorage()) { // 使用try-with-resources获取分布式存储对象，确保自动关闭
      // Arrange // 准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.INT) // 添加第三个列，类型为INT
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加第四个列，类型为BIGINT
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加第五个列，类型为FLOAT
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加第六个列，类型为DOUBLE
              .addColumn(getColumnName7(), DataType.TEXT) // 添加第七个列，类型为TEXT
              .addColumn(getColumnName8(), DataType.BLOB) // 添加第八个列，类型为BLOB
              .addColumn(getColumnName9(), DataType.DATE) // 添加第九个列，类型为DATE
              .addColumn(getColumnName10(), DataType.TIME) // 添加第十个列，类型为TIME
              .addColumn(getColumnName11(), DataType.TIMESTAMPTZ) // 添加第十一个列，类型为TIMESTAMPTZ
              .addColumn(getColumnName12(), DataType.TIMESTAMP) // 添加第十二个列，类型为TIMESTAMP
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为聚类键，按升序排列
              .build(); // 构建表元数据对象
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员创建表
      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder() // 使用Put构建器
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置主分区键，值为1
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚类键，值为2
              .intValue(getColumnName3(), 1) // 设置第三个列的值为1
              .bigIntValue(getColumnName4(), 2L) // 设置第四个列的值为2L
              .floatValue(getColumnName5(), 3.0f) // 设置第五个列的值为3.0f
              .doubleValue(getColumnName6(), 4.0d) // 设置第六个列的值为4.0d
              .textValue(getColumnName7(), "5") // 设置第七个列的值为"5"
              .blobValue(getColumnName8(), "6".getBytes(StandardCharsets.UTF_8)) // 设置第八个列的值为"6"的字节数组
              .dateValue(getColumnName9(), LocalDate.now(ZoneId.of("UTC"))) // 设置第九个列的值为当前UTC日期
              .timeValue(getColumnName10(), LocalTime.now(ZoneId.of("UTC"))) // 设置第十个列的值为当前UTC时间
              .timestampTZValue(getColumnName11(), Instant.now()) // 设置第十一个列的值为当前时间戳
              .timestampValue(getColumnName12(), LocalDateTime.now(ZoneOffset.UTC)); // 设置第十二个列的值为当前UTC日期时间
      storage.put(put.build()); // 执行Put操作插入数据
      storage.close(); // 关闭存储连接

      // Act Assert // 执行并断言阶段
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 将INT类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName4(), DataType.TEXT)) // 将BIGINT类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName5(), DataType.TEXT)) // 将FLOAT类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName6(), DataType.TEXT)) // 将DOUBLE类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName7(), DataType.TEXT)) // 将TEXT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName8(), DataType.TEXT)) // 将BLOB类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName9(), DataType.TEXT)) // 将DATE类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName10(), DataType.TEXT)) // 将TIME类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName11(), DataType.TEXT)) // 将TIMESTAMPTZ类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName12(), DataType.TEXT)) // 将TIMESTAMP类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
    } finally { // finally块确保资源清理
      admin.dropTable(getNamespace1(), getTable4(), true); // 删除创建的测试表
    }
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @EnabledIf("isDb2") // 仅当是Db2数据库时启用该测试
  public void // 测试方法：Db2数据库中将每种现有数据类型转换为TEXT应该在支持的情况下正确更改列类型
      alterColumnType_Db2_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported()
          throws ExecutionException { // 可能抛出存储执行异常
    try (DistributedStorage storage = storageFactory.getStorage()) { // 使用try-with-resources获取分布式存储对象，确保自动关闭
      // Arrange // 准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.INT) // 添加第三个列，类型为INT
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加第四个列，类型为BIGINT
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加第五个列，类型为FLOAT
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加第六个列，类型为DOUBLE
              .addColumn(getColumnName7(), DataType.TEXT) // 添加第七个列，类型为TEXT
              .addColumn(getColumnName8(), DataType.BLOB) // 添加第八个列，类型为BLOB
              .addColumn(getColumnName9(), DataType.DATE) // 添加第九个列，类型为DATE
              .addColumn(getColumnName10(), DataType.TIME) // 添加第十个列，类型为TIME
              .addColumn(getColumnName11(), DataType.TIMESTAMPTZ) // 添加第十一个列，类型为TIMESTAMPTZ
              .addColumn(getColumnName12(), DataType.TIMESTAMP) // 添加第十二个列，类型为TIMESTAMP
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为聚类键，按升序排列
              .build(); // 构建表元数据对象
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员创建表
      Put put = // 创建Put操作对象
          Put.newBuilder() // 使用Put构建器
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置主分区键，值为1
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚类键，值为2
              .intValue(getColumnName3(), 1) // 设置第三个列的值为1
              .bigIntValue(getColumnName4(), 2L) // 设置第四个列的值为2L
              .floatValue(getColumnName5(), 3.0f) // 设置第五个列的值为3.0f
              .doubleValue(getColumnName6(), 4.0d) // 设置第六个列的值为4.0d
              .textValue(getColumnName7(), "5") // 设置第七个列的值为"5"
              .blobValue(getColumnName8(), "6".getBytes(StandardCharsets.UTF_8)) // 设置第八个列的值为"6"的字节数组
              .dateValue(getColumnName9(), LocalDate.now(ZoneId.of("UTC"))) // 设置第九个列的值为当前UTC日期
              .timeValue(getColumnName10(), LocalTime.now(ZoneId.of("UTC"))) // 设置第十个列的值为当前UTC时间
              .timestampTZValue(getColumnName11(), Instant.now()) // 设置第十一个列的值为当前时间戳
              .timestampValue(getColumnName12(), LocalDateTime.now(ZoneOffset.UTC)) // 设置第十二个列的值为当前UTC日期时间
              .build(); // 构建Put操作对象
      storage.put(put); // 执行Put操作插入数据
      storage.close(); // 关闭存储连接

      // Act Assert // 执行并断言阶段
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 将INT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName4(), DataType.TEXT)) // 将BIGINT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName5(), DataType.TEXT)) // 将FLOAT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName6(), DataType.TEXT)) // 将DOUBLE类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName7(), DataType.TEXT)) // 将TEXT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName8(), DataType.TEXT)) // 将BLOB类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName9(), DataType.TEXT)) // 将DATE类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName10(), DataType.TEXT)) // 将TIME类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName11(), DataType.TEXT)) // 将TIMESTAMPTZ类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName12(), DataType.TEXT)) // 将TIMESTAMP类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 创建期望的表元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.TEXT) // 添加第三个列，类型为TEXT（已转换）
              .addColumn(getColumnName4(), DataType.TEXT) // 添加第四个列，类型为TEXT（已转换）
              .addColumn(getColumnName5(), DataType.TEXT) // 添加第五个列，类型为TEXT（已转换）
              .addColumn(getColumnName6(), DataType.TEXT) // 添加第六个列，类型为TEXT（已转换）
              .addColumn(getColumnName7(), DataType.TEXT) // 添加第七个列，类型为TEXT
              .addColumn(getColumnName8(), DataType.BLOB) // 添加第八个列，类型为BLOB（未转换）
              .addColumn(getColumnName9(), DataType.TEXT) // 添加第九个列，类型为TEXT（已转换）
              .addColumn(getColumnName10(), DataType.TEXT) // 添加第十个列，类型为TEXT（已转换）
              .addColumn(getColumnName11(), DataType.TEXT) // 添加第十一个列，类型为TEXT（已转换）
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为聚类键，按升序排列
              .addColumn(getColumnName12(), DataType.TEXT) // 添加第十二个列，类型为TEXT（已转换）
              .build(); // 构建表元数据对象
      assertThat(admin.getTableMetadata(getNamespace1(), getTable4())) // 获取表的元数据
          .isEqualTo(expectedTableMetadata); // 断言表元数据与期望的元数据相等
    } finally { // finally块确保资源清理
      admin.dropTable(getNamespace1(), getTable4(), true); // 删除创建的测试表
    }
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @EnabledIf("isTidb") // 仅当是TiDB数据库时启用该测试
  public void // 测试方法：TiDB数据库中将每种现有数据类型转换为TEXT应该在支持的情况下正确更改列类型
      alterColumnType_Tidb_AlterColumnTypeFromEachExistingDataTypeToText_ShouldAlterColumnTypesCorrectlyIfSupported()
          throws ExecutionException { // 可能抛出存储执行异常
    try (DistributedStorage storage = storageFactory.getStorage()) { // 使用try-with-resources获取分布式存储对象，确保自动关闭
      // Arrange // 准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata currentTableMetadata = // 创建当前表元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.INT) // 添加第三个列，类型为INT
              .addColumn(getColumnName4(), DataType.BIGINT) // 添加第四个列，类型为BIGINT
              .addColumn(getColumnName5(), DataType.FLOAT) // 添加第五个列，类型为FLOAT
              .addColumn(getColumnName6(), DataType.DOUBLE) // 添加第六个列，类型为DOUBLE
              .addColumn(getColumnName7(), DataType.TEXT) // 添加第七个列，类型为TEXT
              .addColumn(getColumnName8(), DataType.BLOB) // 添加第八个列，类型为BLOB
              .addColumn(getColumnName9(), DataType.DATE) // 添加第九个列，类型为DATE
              .addColumn(getColumnName10(), DataType.TIME) // 添加第十个列，类型为TIME
              .addColumn(getColumnName11(), DataType.TIMESTAMP) // 添加第十一个列，类型为TIMESTAMP
              .addColumn(getColumnName12(), DataType.TIMESTAMPTZ) // 添加第十二个列，类型为TIMESTAMPTZ
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为聚类键，按升序排列
              .build(); // 构建表元数据对象

      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员创建表
      PutBuilder.Buildable put = // 创建Put操作构建器
          Put.newBuilder() // 使用Put构建器
              .namespace(getNamespace1()) // 设置命名空间
              .table(getTable4()) // 设置表名
              .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置主分区键，值为1
              .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚类键，值为2
              .intValue(getColumnName3(), 1) // 设置第三个列的值为1
              .bigIntValue(getColumnName4(), 2L) // 设置第四个列的值为2L
              .floatValue(getColumnName5(), 3.0f) // 设置第五个列的值为3.0f
              .doubleValue(getColumnName6(), 4.0d) // 设置第六个列的值为4.0d
              .textValue(getColumnName7(), "5") // 设置第七个列的值为"5"
              .blobValue(getColumnName8(), "6".getBytes(StandardCharsets.UTF_8)) // 设置第八个列的值为"6"的字节数组
              .dateValue(getColumnName9(), LocalDate.now(ZoneId.of("UTC"))) // 设置第九个列的值为当前UTC日期
              .timeValue(getColumnName10(), LocalTime.now(ZoneId.of("UTC"))) // 设置第十个列的值为当前UTC时间
              .timestampValue(getColumnName11(), LocalDateTime.now(ZoneOffset.UTC)) // 设置第十一个列的值为当前UTC日期时间
              .timestampTZValue(getColumnName12(), Instant.now()); // 设置第十二个列的值为当前时间戳

      storage.put(put.build()); // 执行Put操作插入数据
      storage.close(); // 关闭存储连接

      // Act Assert // 执行并断言阶段
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 将INT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName4(), DataType.TEXT)) // 将BIGINT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName5(), DataType.TEXT)) // 将FLOAT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName6(), DataType.TEXT)) // 将DOUBLE类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName7(), DataType.TEXT)) // 将TEXT类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName8(), DataType.TEXT)) // 将BLOB类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName9(), DataType.TEXT)) // 将DATE类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName10(), DataType.TEXT)) // 将TIME类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName11(), DataType.TEXT)) // 将TIMESTAMP类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName12(), DataType.TEXT)) // 将TIMESTAMPTZ类型转换为TEXT
          .doesNotThrowAnyException(); // 断言不抛出任何异常

      TableMetadata expectedTableMetadata = // 创建期望的表元数据对象
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.TEXT) // 添加第三个列，类型为TEXT（已转换）
              .addColumn(getColumnName4(), DataType.TEXT) // 添加第四个列，类型为TEXT（已转换）
              .addColumn(getColumnName5(), DataType.TEXT) // 添加第五个列，类型为TEXT（已转换）
              .addColumn(getColumnName6(), DataType.TEXT) // 添加第六个列，类型为TEXT（已转换）
              .addColumn(getColumnName7(), DataType.TEXT) // 添加第七个列，类型为TEXT
              .addColumn(getColumnName8(), DataType.BLOB) // 添加第八个列，类型为BLOB（未转换）
              .addColumn(getColumnName9(), DataType.TEXT) // 添加第九个列，类型为TEXT（已转换）
              .addColumn(getColumnName10(), DataType.TEXT) // 添加第十个列，类型为TEXT（已转换）
              .addColumn(getColumnName11(), DataType.TEXT) // 添加第十一个列，类型为TEXT（已转换）
              .addColumn(getColumnName12(), DataType.TEXT) // 添加第十二个列，类型为TEXT（已转换）
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC) // 设置第二个列为聚类键，按升序排列
              .build(); // 构建表元数据对象
      assertThat(admin.getTableMetadata(getNamespace1(), getTable4())) // 获取表的元数据
          .isEqualTo(expectedTableMetadata); // 断言表元数据与期望的元数据相等
    } finally { // finally块确保资源清理
      admin.dropTable(getNamespace1(), getTable4(), true); // 删除创建的测试表
    }
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @Override // 重写父类测试方法
  @DisabledIf("isWideningColumnTypeConversionNotFullySupported") // 如果列类型 widening 转换不完全支持则禁用该测试
  public void alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试方法：widening列类型转换应该正确更改列类型
      throws ExecutionException, IOException { // 可能抛出存储执行异常或IO异常
    super.alterColumnType_WideningConversion_ShouldAlterColumnTypesCorrectly(); // 调用父类的测试方法执行测试
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @EnabledIf("isOracle") // 仅当是Oracle数据库时启用该测试
  public void alterColumnType_Oracle_WideningConversion_ShouldAlterColumnTypesCorrectly() // 测试方法：Oracle数据库中widening列类型转换应该正确更改列类型
      throws ExecutionException, IOException { // 可能抛出存储执行异常或IO异常
    try { // 开始try块，用于捕获异常
      // Arrange // 准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据构建器
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.INT) // 添加第三个列，类型为INT
              .addColumn(getColumnName4(), DataType.FLOAT) // 添加第四个列，类型为FLOAT
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 设置第二个列为聚类键，按升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员创建表

      int expectedColumn3Value = 1; // 设置第三列的期望值为1
      float expectedColumn4Value = 4.0f; // 设置第四列的期望值为4.0f
      try (DistributedStorage storage = storageFactory.getStorage()) { // 使用try-with-resources获取分布式存储对象，确保自动关闭
        PutBuilder.Buildable put = // 创建Put操作构建器
            Put.newBuilder() // 使用Put构建器
                .namespace(getNamespace1()) // 设置命名空间
                .table(getTable4()) // 设置表名
                .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置主分区键，值为1
                .clusteringKey(Key.ofInt(getColumnName2(), 2)) // 设置聚类键，值为2
                .intValue(getColumnName3(), expectedColumn3Value) // 设置第三个列的值为期望值
                .floatValue(getColumnName4(), expectedColumn4Value); // 设置第四个列的值为期望值
        storage.put(put.build()); // 执行Put操作插入数据
      }

      // Act // 执行阶段
      admin.alterColumnType(getNamespace1(), getTable4(), getColumnName3(), DataType.BIGINT); // 将第三列从INT类型转换为BIGINT类型
      Throwable exception = // 捕获异常
          catchThrowable( // 捕获抛出的异常
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName4(), DataType.DOUBLE)); // 将第四列从FLOAT类型转换为DOUBLE类型

      // Assert // 断言阶段
      assertThat(exception).isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
      TableMetadata.Builder expectedTableMetadataBuilder = // 创建期望的表元数据构建器
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.BIGINT) // 添加第三个列，类型为BIGINT（已转换）
              .addColumn(getColumnName4(), DataType.FLOAT) // 添加第四个列，类型为FLOAT（未转换）
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 设置第二个列为聚类键，按升序排列
      TableMetadata expectedTableMetadata = expectedTableMetadataBuilder.build(); // 构建表元数据对象
      assertThat(admin.getTableMetadata(getNamespace1(), getTable4())) // 获取表的元数据
          .isEqualTo(expectedTableMetadata); // 断言表元数据与期望的元数据相等

      try (DistributedStorage storage = storageFactory.getStorage()) { // 使用try-with-resources获取分布式存储对象，确保自动关闭
        Scan scan = // 创建Scan操作对象
            Scan.newBuilder() // 使用Scan构建器
                .namespace(getNamespace1()) // 设置命名空间
                .table(getTable4()) // 设置表名
                .partitionKey(Key.ofInt(getColumnName1(), 1)) // 设置主分区键，值为1
                .build(); // 构建Scan操作对象
        try (Scanner scanner = storage.scan(scan)) { // 使用try-with-resources获取扫描器对象，确保自动关闭
          List<Result> results = scanner.all(); // 获取所有扫描结果
          assertThat(results).hasSize(1); // 断言结果列表大小为1
          Result result = results.get(0); // 获取第一个结果
          assertThat(result.getBigInt(getColumnName3())).isEqualTo(expectedColumn3Value); // 断言第三列的BIGINT值与期望值相等
        }
      }
    } finally { // finally块确保资源清理
      admin.dropTable(getNamespace1(), getTable4(), true); // 删除创建的测试表
    }
  }

  @Test // 测试方法注解，标记这是一个测试方法
  @EnabledIf("isSqlite") // 仅当是Sqlite数据库时启用该测试
  public void alterColumnType_Sqlite_AlterColumnType_ShouldThrowUnsupportedOperationException() // 测试方法：Sqlite数据库中更改列类型应该抛出UnsupportedOperationException异常
      throws ExecutionException { // 可能抛出存储执行异常
    try { // 开始try块，用于捕获异常
      // Arrange // 准备阶段
      Map<String, String> options = getCreationOptions(); // 获取表创建选项配置
      TableMetadata.Builder currentTableMetadataBuilder = // 创建表元数据构建器
          TableMetadata.newBuilder() // 使用构建器模式创建表元数据
              .addColumn(getColumnName1(), DataType.INT) // 添加第一个列，类型为INT
              .addColumn(getColumnName2(), DataType.INT) // 添加第二个列，类型为INT
              .addColumn(getColumnName3(), DataType.INT) // 添加第三个列，类型为INT
              .addPartitionKey(getColumnName1()) // 设置第一个列为主分区键
              .addClusteringKey(getColumnName2(), Scan.Ordering.Order.ASC); // 设置第二个列为聚类键，按升序排列
      TableMetadata currentTableMetadata = currentTableMetadataBuilder.build(); // 构建表元数据对象
      admin.createTable(getNamespace1(), getTable4(), currentTableMetadata, options); // 使用管理员创建表

      // Act Assert // 执行并断言阶段
      assertThatCode( // 验证代码执行结果
              () -> // 使用lambda表达式执行列类型转换操作
                  admin.alterColumnType( // 调用管理员更改列类型方法
                      getNamespace1(), getTable4(), getColumnName3(), DataType.TEXT)) // 将INT类型转换为TEXT
          .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException异常
    } finally { // finally块确保资源清理
      admin.dropTable(getNamespace1(), getTable4(), true); // 删除创建的测试表
    }
  }

  @Override // 重写父类方法，判断是否支持在BLOB列上创建索引
  protected boolean isIndexOnBlobColumnSupported() { // 判断是否支持在BLOB列上创建索引的方法
    return !(JdbcTestUtils.isDb2(rdbEngine) || JdbcTestUtils.isOracle(rdbEngine)); // 如果不是Db2或Oracle数据库则返回true，否则返回false，即Db2和Oracle不支持在BLOB列上创建索引
  }
}