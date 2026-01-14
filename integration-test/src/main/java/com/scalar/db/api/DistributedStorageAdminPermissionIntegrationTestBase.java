package com.scalar.db.api; // 声明包名，该类属于ScalarDB的API层

import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的断言工具，用于验证代码执行是否抛出异常

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于解析和管理数据库连接配置
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作中的异常
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的数据类型
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建存储和管理员实例
import com.scalar.db.util.AdminTestUtils; // 导入管理员测试工具类，提供测试辅助功能如删除元数据表
import com.scalar.db.util.PermissionTestUtils; // 导入权限测试工具类，提供用户创建和权限授予功能
import java.util.Collections; // 导入Java集合工具类，用于创建空集合
import java.util.Map; // 导入Map接口，用于存储键值对配置选项
import java.util.Properties; // 导入Properties类，用于管理数据库连接属性
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，标记在所有测试后执行的方法
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，标记在每个测试后执行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，标记在所有测试前执行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，控制测试实例的生命周期
import org.slf4j.Logger; // 导入SLF4J日志接口，用于记录日志
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建Logger实例

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即整个测试类使用同一个实例
public abstract class DistributedStorageAdminPermissionIntegrationTestBase { // 抽象基类，用于测试分布式存储管理员的权限集成测试，验证各种管理操作在具有足够权限时是否成功

  protected static final String TEST_NAME = "storage_admin"; // 静态常量，定义测试名称，用于标识测试环境
  protected static final String NAMESPACE = "test_" + TEST_NAME + "_1"; // 静态常量，定义测试命名空间名称
  protected static final String TABLE = "test_table_1"; // 静态常量，定义测试表名称

  private static final Logger logger = // 声明静态日志记录器，用于记录测试执行过程中的信息和错误
      LoggerFactory.getLogger(DistributedStorageAdminPermissionIntegrationTestBase.class); // 通过工厂类创建Logger实例，绑定到当前测试类
  protected static final String COL_NAME1 = "c1"; // 静态常量，定义第一列名称，用作分区键
  protected static final String COL_NAME2 = "c2"; // 静态常量，定义第二列名称，用作聚类键
  protected static final String COL_NAME3 = "c3"; // 静态常量，定义第三列名称，用于创建索引和列操作测试
  protected static final String COL_NAME4 = "c4"; // 静态常量，定义第四列名称，用作二级索引
  protected static final String RAW_COL_NAME = "raw_col"; // 静态常量，定义原始列名称，用于列重命名测试
  protected static final String NEW_COL_NAME = "new_col"; // 静态常量，定义新列名称，用于添加列和列重命名测试
  protected static final TableMetadata TABLE_METADATA = // 静态常量，定义测试表的元数据，包含列定义、键和索引信息
      TableMetadata.newBuilder() // 创建TableMetadata构建器，用于构建表元数据
          .addColumn(COL_NAME1, DataType.INT) // 添加第一列，数据类型为INT
          .addColumn(COL_NAME2, DataType.TEXT) // 添加第二列，数据类型为TEXT
          .addColumn(COL_NAME3, DataType.INT) // 添加第三列，数据类型为INT
          .addColumn(COL_NAME4, DataType.INT) // 添加第四列，数据类型为INT
          .addPartitionKey(COL_NAME1) // 将第一列设置为分区键
          .addClusteringKey(COL_NAME2, Scan.Ordering.Order.ASC) // 将第二列设置为聚类键，排序方式为升序
          .addSecondaryIndex(COL_NAME4) // 为第四列添加二级索引
          .build(); // 构建TableMetadata对象

  protected DistributedStorageAdmin adminForRootUser; // 受保护的成员变量，存储root用户的管理员实例，用于执行需要管理员权限的操作
  protected DistributedStorageAdmin adminForNormalUser; // 受保护的成员变量，存储普通用户的管理员实例，用于测试普通用户的权限
  private String normalUserName; // 私有成员变量，存储普通用户的用户名
  private String normalUserPassword; // 私有成员变量，存储普通用户的密码

  @BeforeAll // 标注在所有测试方法执行前运行一次的方法
  public void beforeAll() throws Exception { // 测试前初始化方法，设置测试环境包括创建管理员实例和普通用户
    Properties propertiesForRootUser = getProperties(TEST_NAME); // 获取root用户的数据库连接属性
    Properties propertiesForNormalUser = getPropertiesForNormalUser(TEST_NAME); // 获取普通用户的数据库连接属性

    try { // 开始try块，捕获初始化过程中的异常
      // Initialize the admin for root user // 初始化root用户的管理员实例
      StorageFactory factoryForRootUser = StorageFactory.create(propertiesForRootUser); // 使用root用户属性创建存储工厂
      adminForRootUser = factoryForRootUser.getStorageAdmin(); // 从工厂获取root用户的管理员实例

      // Create normal user and give permissions // 创建普通用户并授予权限
      DatabaseConfig config = new DatabaseConfig(propertiesForNormalUser); // 创建数据库配置对象，解析普通用户的属性
      normalUserName = getUserNameFromConfig(config); // 从配置中提取普通用户名
      normalUserPassword = getPasswordFromConfig(config); // 从配置中提取普通用户密码
      setUpNormalUser(); // 设置普通用户，包括创建用户和授予权限

      // Initialize the admin for normal user // 初始化普通用户的管理员实例
      StorageFactory factoryForNormalUser = StorageFactory.create(propertiesForNormalUser); // 使用普通用户属性创建存储工厂
      adminForNormalUser = factoryForNormalUser.getStorageAdmin(); // 从工厂获取普通用户的管理员实例
    } catch (Exception e) { // 捕获初始化过程中的异常
      logger.error("Failed to set up the test environment", e); // 记录错误日志，输出异常信息
      throw e; // 重新抛出异常，终止测试
    }
  }

  @AfterAll // 标注在所有测试方法执行后运行一次的方法
  public void afterAll() throws Exception { // 测试后清理方法，删除测试资源并关闭管理员实例
    try { // 开始try块，捕获清理过程中的异常
      adminForRootUser.dropTable(NAMESPACE, TABLE, true); // 使用root用户删除测试表，true表示强制删除
      adminForRootUser.dropNamespace(NAMESPACE, true); // 使用root用户删除测试命名空间，true表示强制删除
    } catch (Exception e) { // 捕获删除资源时的异常
      logger.warn("Failed to clean up resources", e); // 记录警告日志，输出异常信息
    }

    try { // 开始try块，捕获关闭root用户管理员实例时的异常
      if (adminForRootUser != null) { // 检查root用户管理员实例是否不为null
        adminForRootUser.close(); // 关闭root用户的管理员实例，释放资源
      }
    } catch (Exception e) { // 捕获关闭时的异常
      logger.warn("Failed to close admin for root user", e); // 记录警告日志，输出异常信息
    }

    try { // 开始try块，捕获关闭普通用户管理员实例时的异常
      if (adminForNormalUser != null) { // 检查普通用户管理员实例是否不为null
        adminForNormalUser.close(); // 关闭普通用户的管理员实例，释放资源
      }
    } catch (Exception e) { // 捕获关闭时的异常
      logger.warn("Failed to close admin for normal user", e); // 记录警告日志，输出异常信息
    }

    cleanUpNormalUser(); // 清理普通用户，删除测试创建的普通用户
  }

  @BeforeEach // 标注在每个测试方法执行前运行的方法
  public void beforeEach() throws ExecutionException { // 每个测试前的清理方法，确保测试环境干净
    dropTableByRootIfExists(); // 如果测试表存在则删除
    dropNamespaceByRootIfExists(); // 如果测试命名空间存在则删除
  }

  @AfterEach // 标注在每个测试方法执行后运行的方法
  public void afterEach() { // 每个测试后的清理方法，在测试之间添加延迟
    sleepBetweenTests(); // 在测试之间休眠，避免测试间相互影响
  }

  @Test // 标注为测试方法
  public void createNamespace_WithSufficientPermission_ShouldSucceed() { // 测试用例：验证具有足够权限时创建命名空间应该成功
    // Arrange // 准备阶段，无需额外准备

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.createNamespace(NAMESPACE, getCreationOptions())) // 断言创建命名空间的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void createTable_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时创建表应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间

    // Act Assert // 执行和断言阶段
    assertThatCode( // 断言创建表的代码不抛出异常
            () -> // 使用lambda表达式执行创建表操作
                adminForNormalUser.createTable( // 调用普通用户管理员创建表
                    NAMESPACE, TABLE, TABLE_METADATA, getCreationOptions())) // 传入命名空间、表名、表元数据和创建选项
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void dropTable_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时删除表应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.dropTable(NAMESPACE, TABLE)) // 断言删除表的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void dropNamespace_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时删除命名空间应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.dropNamespace(NAMESPACE, true)) // 断言删除命名空间的代码不抛出异常，true表示强制删除
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void truncateTable_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时清空表应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.truncateTable(NAMESPACE, TABLE)) // 断言清空表的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void createIndex_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时创建索引应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode( // 断言创建索引的代码不抛出异常
            () -> adminForNormalUser.createIndex(NAMESPACE, TABLE, COL_NAME3, getCreationOptions())) // 调用普通用户管理员为第三列创建索引
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void dropIndex_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时删除索引应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.dropIndex(NAMESPACE, TABLE, COL_NAME4)) // 断言删除第四列索引的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void indexExists_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时检查索引是否存在应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.indexExists(NAMESPACE, TABLE, COL_NAME4)) // 断言检查第四列索引是否存在的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void getTableMetadata_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时获取表元数据应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.getTableMetadata(NAMESPACE, TABLE)) // 断言获取表元数据的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void getNamespaceTableNames_WithSufficientPermission_ShouldSucceed() // 测试用例：验证具有足够权限时获取命名空间下的表名列表应该成功
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.getNamespaceTableNames(NAMESPACE)) // 断言获取命名空间表名列表的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void namespaceExists_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时检查命名空间是否存在应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.namespaceExists(NAMESPACE)) // 断言检查命名空间是否存在的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void tableExists_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时检查表是否存在应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.tableExists(NAMESPACE, TABLE)) // 断言检查表是否存在的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void repairNamespace_WithSufficientPermission_ShouldSucceed() throws Exception { // 测试用例：验证具有足够权限时修复命名空间应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    // Drop the namespaces table to simulate a repair scenario // 删除命名空间表以模拟需要修复的场景
    AdminTestUtils adminTestUtils = getAdminTestUtils(TEST_NAME); // 获取管理员测试工具实例
    try { // 开始try块，确保工具被正确关闭
      adminTestUtils.dropNamespacesTable(); // 删除命名空间表，模拟元数据损坏场景
    } finally { // 无论是否抛出异常都执行finally块
      adminTestUtils.close(); // 关闭管理员测试工具，释放资源
    }

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.repairNamespace(NAMESPACE, getCreationOptions())) // 断言修复命名空间的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void repairTable_WithSufficientPermission_ShouldSucceed() throws Exception { // 测试用例：验证具有足够权限时修复表应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表
    // Drop the metadata table to simulate a repair scenario // 删除元数据表以模拟需要修复的场景
    AdminTestUtils adminTestUtils = getAdminTestUtils(TEST_NAME); // 获取管理员测试工具实例
    try { // 开始try块，确保工具被正确关闭
      adminTestUtils.dropMetadataTable(); // 删除元数据表，模拟元数据损坏场景
    } finally { // 无论是否抛出异常都执行finally块
      adminTestUtils.close(); // 关闭管理员测试工具，释放资源
    }

    // Act Assert // 执行和断言阶段
    assertThatCode( // 断言修复表的代码不抛出异常
            () -> // 使用lambda表达式执行修复表操作
                adminForNormalUser.repairTable( // 调用普通用户管理员修复表
                    NAMESPACE, TABLE, TABLE_METADATA, getCreationOptions())) // 传入命名空间、表名、表元数据和创建选项
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void addNewColumnToTable_WithSufficientPermission_ShouldSucceed() // 测试用例：验证具有足够权限时向表添加新列应该成功
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode( // 断言添加新列的代码不抛出异常
            () -> // 使用lambda表达式执行添加列操作
                adminForNormalUser.addNewColumnToTable( // 调用普通用户管理员添加新列
                    NAMESPACE, TABLE, NEW_COL_NAME, DataType.INT)) // 传入命名空间、表名、新列名和数据类型
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void dropColumnFromTable_WithSufficientPermission_ShouldSucceed() // 测试用例：验证具有足够权限时从表删除列应该成功
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.dropColumnFromTable(NAMESPACE, TABLE, COL_NAME3)) // 断言删除第三列的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void renameColumn_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时重命名列应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.renameColumn(NAMESPACE, TABLE, COL_NAME3, NEW_COL_NAME)) // 断言重命名第三列的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void alterColumnType_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时修改列类型应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表

    // Act Assert // 执行和断言阶段
    assertThatCode( // 断言修改列类型的代码不抛出异常
            () -> adminForNormalUser.alterColumnType(NAMESPACE, TABLE, COL_NAME3, DataType.BIGINT)) // 调用普通用户管理员将第三列类型改为BIGINT
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void renameTable_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时重命名表应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表
    String newTableName = "new_" + TABLE; // 定义新表名，用于重命名测试

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.renameTable(NAMESPACE, TABLE, newTableName)) // 断言重命名表的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void importTable_WithSufficientPermission_ShouldSucceed() throws Exception { // 测试用例：验证具有足够权限时导入表应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表
    AdminTestUtils adminTestUtils = getAdminTestUtils(TEST_NAME); // 获取管理员测试工具实例
    try { // 开始try块，确保工具被正确关闭
      adminTestUtils.dropNamespacesTable(); // 删除命名空间表，模拟元数据损坏场景
      adminTestUtils.dropMetadataTable(); // 删除元数据表，模拟元数据损坏场景
    } finally { // 无论是否抛出异常都执行finally块
      adminTestUtils.close(); // 关闭管理员测试工具，释放资源
    }

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.importTable(NAMESPACE, TABLE, getCreationOptions())) // 断言导入表的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void getNamespaceNames_WithSufficientPermission_ShouldSucceed() throws ExecutionException { // 测试用例：验证具有足够权限时获取所有命名空间名称应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.getNamespaceNames()) // 断言获取命名空间名称列表的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  @Test // 标注为测试方法
  public void upgrade_WithSufficientPermission_ShouldSucceed() throws Exception { // 测试用例：验证具有足够权限时升级系统应该成功
    // Arrange // 准备阶段
    createNamespaceByRoot(); // 使用root用户创建测试命名空间
    createTableByRoot(); // 使用root用户创建测试表
    AdminTestUtils adminTestUtils = getAdminTestUtils(TEST_NAME); // 获取管理员测试工具实例
    try { // 开始try块，确保工具被正确关闭
      adminTestUtils.dropNamespacesTable(); // 删除命名空间表，模拟需要升级的场景
    } finally { // 无论是否抛出异常都执行finally块
      adminTestUtils.close(); // 关闭管理员测试工具，释放资源
    }

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> adminForNormalUser.upgrade(getCreationOptions())) // 断言升级系统的代码不抛出异常
        .doesNotThrowAnyException(); // 验证没有抛出任何异常
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现，返回指定测试名称的数据库连接属性

  protected abstract Properties getPropertiesForNormalUser(String testName); // 抽象方法，由子类实现，返回指定测试名称的普通用户数据库连接属性

  protected abstract AdminTestUtils getAdminTestUtils(String testName); // 抽象方法，由子类实现，返回指定测试名称的管理员测试工具实例

  protected abstract PermissionTestUtils getPermissionTestUtils(String testName); // 抽象方法，由子类实现，返回指定测试名称的权限测试工具实例

  protected Map<String, String> getCreationOptions() { // 受保护方法，返回创建选项，默认返回空Map
    return Collections.emptyMap(); // 返回空的不可变Map，表示没有额外的创建选项
  }

  protected void waitForTableCreation() { // 受保护方法，等待表创建完成，默认实现为空
    // Default do nothing // 默认不做任何操作，由子类根据需要重写
  }

  protected void waitForNamespaceCreation() { // 受保护方法，等待命名空间创建完成，默认实现为空
    // Default do nothing // 默认不做任何操作，由子类根据需要重写
  }

  protected void waitForTableDeletion() { // 受保护方法，等待表删除完成，默认实现为空
    // Default do nothing // 默认不做任何操作，由子类根据需要重写
  }

  protected void waitForNamespaceDeletion() { // 受保护方法，等待命名空间删除完成，默认实现为空
    // Default do nothing // 默认不做任何操作，由子类根据需要重写
  }

  protected void sleepBetweenTests() { // 受保护方法，在测试之间休眠，默认实现为空
    // Default do nothing // 默认不做任何操作，由子类根据需要重写
  }

  protected void createNamespaceByRoot() throws ExecutionException { // 受保护方法，使用root用户创建测试命名空间
    adminForRootUser.createNamespace(NAMESPACE, getCreationOptions()); // 调用root用户管理员创建命名空间
    waitForNamespaceCreation(); // 等待命名空间创建完成
  }

  protected void createTableByRoot() throws ExecutionException { // 受保护方法，使用root用户创建测试表
    adminForRootUser.createTable(NAMESPACE, TABLE, TABLE_METADATA, getCreationOptions()); // 调用root用户管理员创建表
    waitForTableCreation(); // 等待表创建完成
  }

  private void dropNamespaceByRootIfExists() throws ExecutionException { // 私有方法，如果测试命名空间存在则删除
    adminForRootUser.dropNamespace(NAMESPACE, true); // 调用root用户管理员删除命名空间，true表示强制删除
    waitForNamespaceDeletion(); // 等待命名空间删除完成
  }

  private void dropTableByRootIfExists() throws ExecutionException { // 私有方法，如果测试表存在则删除
    adminForRootUser.dropTable(NAMESPACE, TABLE, true); // 调用root用户管理员删除表，true表示强制删除
    waitForTableDeletion(); // 等待表删除完成
  }

  private String getUserNameFromConfig(DatabaseConfig config) { // 私有方法，从配置对象中提取用户名
    return config // 返回配置中的用户名
        .getUsername() // 获取用户名Optional
        .orElseThrow(() -> new IllegalArgumentException("Username must be set in the properties")); // 如果用户名不存在则抛出异常
  }

  private String getPasswordFromConfig(DatabaseConfig config) { // 私有方法，从配置对象中提取密码
    return config // 返回配置中的密码
        .getPassword() // 获取密码Optional
        .orElseThrow(() -> new IllegalArgumentException("Password must be set in the properties")); // 如果密码不存在则抛出异常
  }

  private void setUpNormalUser() { // 私有方法，设置普通用户，包括创建用户和授予权限
    PermissionTestUtils permissionTestUtils = getPermissionTestUtils(TEST_NAME); // 获取权限测试工具实例
    try { // 开始try块，确保工具被正确关闭
      permissionTestUtils.createNormalUser(normalUserName, normalUserPassword); // 创建普通用户
      permissionTestUtils.grantRequiredPermission(normalUserName); // 为普通用户授予所需权限
    } finally { // 无论是否抛出异常都执行finally块
      permissionTestUtils.close(); // 关闭权限测试工具，释放资源
    }
  }

  private void cleanUpNormalUser() { // 私有方法，清理普通用户，删除测试创建的普通用户
    PermissionTestUtils permissionTestUtils = getPermissionTestUtils(TEST_NAME); // 获取权限测试工具实例
    try { // 开始try块，确保工具被正确关闭
      permissionTestUtils.dropNormalUser(normalUserName); // 删除普通用户
    } finally { // 无论是否抛出异常都执行finally块
      permissionTestUtils.close(); // 关闭权限测试工具，释放资源
    }
  }
}