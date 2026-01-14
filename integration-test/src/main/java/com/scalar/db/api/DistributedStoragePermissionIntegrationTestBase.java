package com.scalar.db.api; // 定义包名，该类位于com.scalar.db.api包下，是ScalarDB框架的API层测试基类

import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的断言工具，用于验证代码执行不抛出异常

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于解析和管理数据库连接配置
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作过程中的异常
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的数据类型
import com.scalar.db.io.Key; // 导入键类，用于表示分区键和聚类键
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建DistributedStorage和DistributedStorageAdmin实例
import com.scalar.db.util.AdminTestUtils; // 导入管理员测试工具类，提供测试相关的辅助方法
import com.scalar.db.util.PermissionTestUtils; // 导入权限测试工具类，用于创建和管理测试用户的权限
import java.util.Arrays; // 导入数组工具类，用于处理数组操作
import java.util.Collections; // 导入集合工具类，用于创建不可修改的空集合
import java.util.Map; // 导入Map接口，用于存储键值对
import java.util.Properties; // 导入Properties类，用于加载和管理配置属性
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，用于在所有测试方法执行后执行清理操作
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，用于在所有测试方法执行前执行初始化操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法执行前执行初始化操作
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，用于配置测试实例的生命周期
import org.slf4j.Logger; // 导入SLF4J的Logger接口，用于日志记录
import org.slf4j.LoggerFactory; // 导入SLF4J的LoggerFactory类，用于创建Logger实例

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即整个测试类只创建一个实例，用于在测试方法间共享状态
public abstract class DistributedStoragePermissionIntegrationTestBase { // 抽象测试基类，用于测试分布式存储的权限管理功能，验证不同权限级别下的操作是否正常
  protected static final String TEST_NAME = "storage"; // 定义测试名称常量，用于标识存储相关的测试
  protected static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义测试命名空间常量，用于隔离不同测试的数据
  protected static final String TABLE = "test_table"; // 定义测试表名常量，用于测试操作的表名

  private static final Logger logger = // 创建日志记录器实例，用于记录测试过程中的信息和错误
      LoggerFactory.getLogger(DistributedStoragePermissionIntegrationTestBase.class); // 通过LoggerFactory获取当前类的Logger实例
  private static final String COL_NAME1 = "c1"; // 定义第一列名称常量，作为分区键
  private static final String COL_NAME2 = "c2"; // 定义第二列名称常量，作为聚类键
  private static final String COL_NAME3 = "c3"; // 定义第三列名称常量，作为普通列和二级索引
  private static final String COL_NAME4 = "c4"; // 定义第四列名称常量，作为普通列
  private static final int PARTITION_KEY_VALUE = 1; // 定义分区键值常量，用于测试数据
  private static final String CLUSTERING_KEY_VALUE1 = "value1"; // 定义第一个聚类键值常量，用于测试数据
  private static final String CLUSTERING_KEY_VALUE2 = "value2"; // 定义第二个聚类键值常量，用于测试数据
  private static final int INT_COLUMN_VALUE1 = 1; // 定义第一个整型列值常量，用于测试数据
  private static final int INT_COLUMN_VALUE2 = 1; // 定义第二个整型列值常量，用于测试数据

  private DistributedStorage storageForNormalUser; // 普通用户的存储实例，用于执行数据操作
  private DistributedStorageAdmin adminForRootUser; // 根用户的管理员实例，用于执行DDL操作
  private String namespace; // 命名空间变量，存储当前测试使用的命名空间
  private String normalUserName; // 普通用户名变量，存储从配置中解析出的用户名
  private String normalUserPassword; // 普通用户密码变量，存储从配置中解析出的密码

  @BeforeAll // 标记在所有测试方法执行前运行的方法
  public void beforeAll() throws Exception { // 测试前初始化方法，设置测试环境，包括创建用户、表等
    Properties propertiesForRootUser = getProperties(TEST_NAME); // 获取根用户的配置属性
    Properties propertiesForNormalUser = getPropertiesForNormalUser(TEST_NAME); // 获取普通用户的配置属性

    try { // 开始异常捕获块，确保资源正确释放
      // Create admin for root user // 为根用户创建管理员实例
      StorageFactory factoryForRootUser = StorageFactory.create(propertiesForRootUser); // 使用根用户配置创建存储工厂
      adminForRootUser = factoryForRootUser.getStorageAdmin(); // 从工厂获取存储管理员实例，用于执行DDL操作

      // Create normal user and give permissions // 创建普通用户并授予权限
      DatabaseConfig config = new DatabaseConfig(propertiesForNormalUser); // 使用普通用户配置创建数据库配置对象
      normalUserName = getUserNameFromConfig(config); // 从配置中提取用户名
      normalUserPassword = getPasswordFromConfig(config); // 从配置中提取密码
      setUpNormalUser(); // 设置普通用户，包括创建用户和授予权限

      // Create storage for normal user // 为普通用户创建存储实例
      StorageFactory factoryForNormalUser = StorageFactory.create(propertiesForNormalUser); // 使用普通用户配置创建存储工厂
      storageForNormalUser = factoryForNormalUser.getStorage(); // 从工厂获取存储实例，用于执行数据操作

      namespace = getNamespace(); // 获取测试使用的命名空间
      createTable(); // 创建测试表
      waitForDdlCompletion(); // 等待DDL操作完成，确保表创建成功
    } catch (Exception e) { // 捕获初始化过程中的异常
      logger.error("Failed to set up the test environment", e); // 记录错误日志
      throw e; // 重新抛出异常，终止测试
    }
  }

  @BeforeEach // 标记在每个测试方法执行前运行的方法
  public void setUp() throws Exception { // 每个测试前的清理方法，清空表数据
    truncateTable(); // 截断表，删除所有数据
    waitForDdlCompletion(); // 等待DDL操作完成，确保数据清空成功
  }

  @AfterAll // 标记在所有测试方法执行后运行的方法
  public void afterAll() throws Exception { // 测试后清理方法，释放资源
    try { // 开始异常捕获块，确保资源正确释放
      dropTable(); // 删除测试表
    } catch (Exception e) { // 捕获删除表时的异常
      logger.warn("Failed to drop table", e); // 记录警告日志
    }

    try { // 开始异常捕获块，确保资源正确释放
      if (adminForRootUser != null) { // 检查根用户管理员实例是否存在
        adminForRootUser.close(); // 关闭管理员实例，释放资源
      }
    } catch (Exception e) { // 捕获关闭管理员时的异常
      logger.warn("Failed to close admin for root user", e); // 记录警告日志
    }

    try { // 开始异常捕获块，确保资源正确释放
      if (storageForNormalUser != null) { // 检查普通用户存储实例是否存在
        storageForNormalUser.close(); // 关闭存储实例，释放资源
      }
    } catch (Exception e) { // 捕获关闭存储时的异常
      logger.warn("Failed to close storage for normal user", e); // 记录警告日志
    }

    cleanUpNormalUser(); // 清理普通用户，删除测试用户
  }

  @Test // 标记测试方法
  public void get_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，Get操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofInt(COL_NAME1, PARTITION_KEY_VALUE)) // 设置分区键
            .clusteringKey(Key.ofText(COL_NAME2, CLUSTERING_KEY_VALUE1)) // 设置聚类键
            .build(); // 构建Get操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.get(get)).doesNotThrowAnyException(); // 验证普通用户执行Get操作时不抛出异常
  }

  @Test // 标记测试方法
  public void get_WithIndexKey_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，使用索引键的Get操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .indexKey(Key.ofInt("c3", INT_COLUMN_VALUE1)) // 设置索引键，使用c3列作为索引
            .build(); // 构建Get操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.get(get)).doesNotThrowAnyException(); // 验证普通用户执行索引Get操作时不抛出异常
  }

  @Test // 标记测试方法
  public void scan_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，Scan操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey(Key.ofInt(COL_NAME1, PARTITION_KEY_VALUE)) // 设置分区键
            .build(); // 构建Scan操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.scan(scan).close()).doesNotThrowAnyException(); // 验证普通用户执行Scan操作时不抛出异常，并关闭扫描器
  }

  @Test // 标记测试方法
  public void scan_WithIndexKey_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，使用索引键的Scan操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .indexKey(Key.ofInt("c3", INT_COLUMN_VALUE1)) // 设置索引键，使用c3列作为索引
            .build(); // 构建Scan操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.scan(scan).close()).doesNotThrowAnyException(); // 验证普通用户执行索引Scan操作时不抛出异常，并关闭扫描器
  }

  @Test // 标记测试方法
  public void scanAll_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，ScanAll操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Scan scan = Scan.newBuilder().namespace(namespace).table(TABLE).all().build(); // 创建ScanAll操作对象，扫描整个表

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.scan(scan).close()).doesNotThrowAnyException(); // 验证普通用户执行ScanAll操作时不抛出异常，并关闭扫描器
  }

  @Test // 标记测试方法
  public void put_WithoutCondition_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，无条件的Put操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Put put = createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, null); // 创建Put操作对象，无条件

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.put(put)).doesNotThrowAnyException(); // 验证普通用户执行无条件Put操作时不抛出异常
  }

  @Test // 标记测试方法
  public void put_WithPutIfNotExists_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，PutIfNotExists操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Put putWithPutIfNotExists = // 创建PutIfNotExists操作对象
        createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, ConditionBuilder.putIfNotExists()); // 使用PutIfNotExists条件

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.put(putWithPutIfNotExists)) // 验证普通用户执行PutIfNotExists操作时不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test // 标记测试方法
  public void put_WithPutIfExists_WithSufficientPermission_ShouldSucceed() // 测试方法：验证普通用户有足够权限时，PutIfExists操作应该成功
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 准备阶段：创建测试数据
    Put put = createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, null); // 创建Put操作对象，插入初始数据
    storageForNormalUser.put(put); // 执行Put操作，插入数据
    Put putWithPutIfExists = // 创建PutIfExists操作对象
        createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE2, ConditionBuilder.putIfExists()); // 使用PutIfExists条件

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.put(putWithPutIfExists)).doesNotThrowAnyException(); // 验证普通用户执行PutIfExists操作时不抛出异常
  }

  @Test // 标记测试方法
  public void put_WithPutIf_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试方法：验证普通用户有足够权限时，PutIf操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Put put = createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, null); // 创建Put操作对象，插入初始数据
    storageForNormalUser.put(put); // 执行Put操作，插入数据
    Put putWithPutIf = // 创建PutIf操作对象
        createPut( // 调用createPut方法创建Put对象
            CLUSTERING_KEY_VALUE1, // 设置聚类键值
            INT_COLUMN_VALUE2, // 设置整型列值
            ConditionBuilder.putIf( // 使用PutIf条件
                    ConditionBuilder.column(COL_NAME3).isEqualToInt(INT_COLUMN_VALUE1)) // 设置条件：c3列等于INT_COLUMN_VALUE1
                .build()); // 构建条件对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.put(putWithPutIf)).doesNotThrowAnyException(); // 验证普通用户执行PutIf操作时不抛出异常
  }

  @Test // 标记测试方法
  public void put_WithMultiplePuts_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，批量Put操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Put put1 = createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, null); // 创建第一个Put操作对象
    Put put2 = createPut(CLUSTERING_KEY_VALUE2, INT_COLUMN_VALUE2, null); // 创建第二个Put操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.put(Arrays.asList(put1, put2))) // 验证普通用户执行批量Put操作时不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test // 标记测试方法
  public void delete_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，Delete操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Delete delete = createDelete(CLUSTERING_KEY_VALUE1, null); // 创建Delete操作对象，无条件

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.delete(delete)).doesNotThrowAnyException(); // 验证普通用户执行Delete操作时不抛出异常
  }

  @Test // 标记测试方法
  public void delete_WithDeleteIfExists_WithSufficientPermission_ShouldSucceed() // 测试方法：验证普通用户有足够权限时，DeleteIfExists操作应该成功
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 准备阶段：创建测试数据
    Put put = createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, null); // 创建Put操作对象，插入初始数据
    storageForNormalUser.put(put); // 执行Put操作，插入数据
    Delete delete = createDelete(CLUSTERING_KEY_VALUE1, ConditionBuilder.deleteIfExists()); // 创建DeleteIfExists操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.delete(delete)).doesNotThrowAnyException(); // 验证普通用户执行DeleteIfExists操作时不抛出异常
  }

  @Test // 标记测试方法
  public void delete_WithDeleteIf_WithSufficientPermission_ShouldSucceed() // 测试方法：验证普通用户有足够权限时，DeleteIf操作应该成功
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 准备阶段：创建测试数据
    Put put = createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, null); // 创建Put操作对象，插入初始数据
    storageForNormalUser.put(put); // 执行Put操作，插入数据
    Delete delete = // 创建DeleteIf操作对象
        createDelete( // 调用createDelete方法创建Delete对象
            CLUSTERING_KEY_VALUE1, // 设置聚类键值
            ConditionBuilder.deleteIf( // 使用DeleteIf条件
                    ConditionBuilder.column(COL_NAME3).isEqualToInt(INT_COLUMN_VALUE1)) // 设置条件：c3列等于INT_COLUMN_VALUE1
                .build()); // 构建条件对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.delete(delete)).doesNotThrowAnyException(); // 验证普通用户执行DeleteIf操作时不抛出异常
  }

  @Test // 标记测试方法
  public void delete_WithMultipleDeletes_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，批量Delete操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Delete delete1 = createDelete(CLUSTERING_KEY_VALUE1, null); // 创建第一个Delete操作对象
    Delete delete2 = createDelete(CLUSTERING_KEY_VALUE2, null); // 创建第二个Delete操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.delete(Arrays.asList(delete1, delete2))) // 验证普通用户执行批量Delete操作时不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test // 标记测试方法
  public void mutate_WithSufficientPermission_ShouldSucceed() { // 测试方法：验证普通用户有足够权限时，Mutate操作应该成功
    // Arrange // 准备阶段：创建测试数据
    Put put = createPut(CLUSTERING_KEY_VALUE1, INT_COLUMN_VALUE1, null); // 创建Put操作对象
    Delete delete = createDelete(CLUSTERING_KEY_VALUE2, null); // 创建Delete操作对象

    // Act Assert // 执行和断言阶段：验证操作不抛出异常
    assertThatCode(() -> storageForNormalUser.mutate(Arrays.asList(put, delete))) // 验证普通用户执行Mutate操作时不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  protected abstract Properties getProperties(String testName); // 抽象方法：子类实现，获取根用户的配置属性

  protected abstract Properties getPropertiesForNormalUser(String testName); // 抽象方法：子类实现，获取普通用户的配置属性

  protected abstract PermissionTestUtils getPermissionTestUtils(String testName); // 抽象方法：子类实现，获取权限测试工具实例

  protected abstract AdminTestUtils getAdminTestUtils(String testName); // 抽象方法：子类实现，获取管理员测试工具实例

  protected String getNamespace() { // 获取命名空间方法
    return NAMESPACE; // 返回默认命名空间
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项方法
    return Collections.emptyMap(); // 返回空的创建选项映射
  }

  protected void waitForDdlCompletion() { // 等待DDL完成方法
    // Default do nothing // 默认实现：不做任何操作，子类可以覆盖以实现等待逻辑
  }

  private void createTable() throws ExecutionException { // 创建表方法
    Map<String, String> options = getCreationOptions(); // 获取创建选项
    adminForRootUser.createNamespace(namespace, true, options); // 创建命名空间，如果不存在则创建
    adminForRootUser.createTable( // 创建表
        namespace, // 设置命名空间
        TABLE, // 设置表名
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addColumn(COL_NAME1, DataType.INT) // 添加c1列，类型为INT
            .addColumn(COL_NAME2, DataType.TEXT) // 添加c2列，类型为TEXT
            .addColumn(COL_NAME3, DataType.INT) // 添加c3列，类型为INT
            .addColumn(COL_NAME4, DataType.INT) // 添加c4列，类型为INT
            .addPartitionKey(COL_NAME1) // 设置c1为分区键
            .addClusteringKey(COL_NAME2) // 设置c2为聚类键
            .addSecondaryIndex(COL_NAME3) // 为c3列添加二级索引
            .build(), // 构建表元数据对象
        true, // 如果表已存在则不报错
        options); // 使用创建选项
  }

  private void truncateTable() throws ExecutionException { // 截断表方法
    adminForRootUser.truncateTable(namespace, TABLE); // 截断表，删除所有数据
  }

  private void dropTable() throws ExecutionException { // 删除表方法
    adminForRootUser.dropTable(namespace, TABLE); // 删除表
    adminForRootUser.dropNamespace(namespace); // 删除命名空间
  }

  private Put createPut(String clusteringKey, int intColumnValue, MutationCondition condition) { // 创建Put操作对象方法
    PutBuilder.Buildable buildable = // 创建Put构建器
        Put.newBuilder() // 使用构建器模式创建Put操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey( // 设置分区键
                Key.ofInt( // 创建整型键
                    COL_NAME1, DistributedStoragePermissionIntegrationTestBase.PARTITION_KEY_VALUE)) // 设置c1列值为PARTITION_KEY_VALUE
            .clusteringKey(Key.ofText(COL_NAME2, clusteringKey)) // 设置聚类键，c2列值为clusteringKey参数
            .intValue(COL_NAME3, intColumnValue) // 设置c3列值为intColumnValue参数
            .intValue(COL_NAME4, intColumnValue); // 设置c4列值为intColumnValue参数
    if (condition != null) { // 如果条件不为空
      buildable.condition(condition); // 设置条件
    }
    return buildable.build(); // 构建并返回Put操作对象
  }

  private Delete createDelete(String clusteringKey, MutationCondition condition) { // 创建Delete操作对象方法
    DeleteBuilder.Buildable buildable = // 创建Delete构建器
        Delete.newBuilder() // 使用构建器模式创建Delete操作
            .namespace(namespace) // 设置命名空间
            .table(TABLE) // 设置表名
            .partitionKey( // 设置分区键
                Key.ofInt( // 创建整型键
                    COL_NAME1, DistributedStoragePermissionIntegrationTestBase.PARTITION_KEY_VALUE)) // 设置c1列值为PARTITION_KEY_VALUE
            .clusteringKey(Key.ofText(COL_NAME2, clusteringKey)); // 设置聚类键，c2列值为clusteringKey参数
    if (condition != null) { // 如果条件不为空
      buildable.condition(condition); // 设置条件
    }
    return buildable.build(); // 构建并返回Delete操作对象
  }

  private String getUserNameFromConfig(DatabaseConfig config) { // 从配置中获取用户名方法
    return config // 返回配置中的用户名
        .getUsername() // 获取用户名Optional
        .orElseThrow(() -> new IllegalArgumentException("Username must be set in the properties")); // 如果用户名不存在则抛出异常
  }

  private String getPasswordFromConfig(DatabaseConfig config) { // 从配置中获取密码方法
    return config // 返回配置中的密码
        .getPassword() // 获取密码Optional
        .orElseThrow(() -> new IllegalArgumentException("Password must be set in the properties")); // 如果密码不存在则抛出异常
  }

  private void setUpNormalUser() { // 设置普通用户方法
    PermissionTestUtils permissionTestUtils = getPermissionTestUtils(TEST_NAME); // 获取权限测试工具实例
    try { // 开始异常捕获块，确保资源正确释放
      permissionTestUtils.createNormalUser(normalUserName, normalUserPassword); // 创建普通用户
      permissionTestUtils.grantRequiredPermission(normalUserName); // 为普通用户授予所需权限
    } finally { // 无论是否发生异常都执行
      permissionTestUtils.close(); // 关闭权限测试工具，释放资源
    }
  }

  private void cleanUpNormalUser() { // 清理普通用户方法
    PermissionTestUtils permissionTestUtils = getPermissionTestUtils(TEST_NAME); // 获取权限测试工具实例
    try { // 开始异常捕获块，确保资源正确释放
      permissionTestUtils.dropNormalUser(normalUserName); // 删除普通用户
    } finally { // 无论是否发生异常都执行
      permissionTestUtils.close(); // 关闭权限测试工具，释放资源
    }
  }
}