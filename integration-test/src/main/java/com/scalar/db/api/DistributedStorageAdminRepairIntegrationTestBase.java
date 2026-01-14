package com.scalar.db.api; // 定义包名，该类位于ScalarDB框架的API层，属于分布式存储管理接口相关的测试基类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试中的断言验证
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ断言库的静态方法，用于验证代码执行是否抛出异常

import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常类，处理存储操作过程中的异常情况
import com.scalar.db.io.DataType; // 导入ScalarDB数据类型枚举，定义支持的各种数据类型（INT、TEXT、BLOB等）
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建DistributedStorage和DistributedStorageAdmin实例
import com.scalar.db.util.AdminTestUtils; // 导入管理测试工具类，提供辅助方法用于测试命名空间、表和元数据操作
import java.util.Collections; // 导入Java集合工具类，提供不可变集合的创建方法
import java.util.Map; // 导入Map接口，用于存储键值对数据
import java.util.Properties; // 导入Properties类，用于存储配置属性信息
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，标记在每个测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，标记在所有测试方法执行前运行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，配置测试实例的生命周期
import org.slf4j.Logger; // 导入SLF4J日志接口，用于记录日志信息
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于获取Logger实例

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即整个测试类只创建一个实例，所有测试方法共享该实例
public abstract class DistributedStorageAdminRepairIntegrationTestBase { // 分布式存储管理修复功能的集成测试基类，用于测试repairTable和repairNamespace方法的各种场景，包括元数据损坏、表不存在、索引缺失等修复场景
  private static final Logger logger = // 声明日志记录器，用于记录测试过程中的警告和错误信息
      LoggerFactory.getLogger(DistributedStorageAdminRepairIntegrationTestBase.class); // 通过工厂方法获取当前类的日志记录器实例

  private static final String TEST_NAME = "storage_admin_repair"; // 定义测试名称常量，用于标识本次测试的场景
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义测试命名空间名称常量，所有测试表都将在该命名空间下创建
  private static final String TABLE = "test_table"; // 定义测试表名称常量，用于在测试中创建和操作表
  protected static final String COL_NAME1 = "c1"; // 定义第一列名称常量，作为分区键的组成部分
  protected static final String COL_NAME2 = "c2"; // 定义第二列名称常量，作为主分区键
  protected static final String COL_NAME3 = "c3"; // 定义第三列名称常量，作为聚簇键的组成部分
  protected static final String COL_NAME4 = "c4"; // 定义第四列名称常量，作为主聚簇键
  protected static final String COL_NAME5 = "c5"; // 定义第五列名称常量，作为普通列和二级索引列
  protected static final String COL_NAME6 = "c6"; // 定义第六列名称常量，作为普通列和二级索引列
  protected static final String COL_NAME7 = "c7"; // 定义第七列名称常量，作为BigInt类型列
  protected static final String COL_NAME8 = "c8"; // 定义第八列名称常量，作为Float类型列
  protected static final String COL_NAME9 = "c9"; // 定义第九列名称常量，作为Double类型列
  protected static final String COL_NAME10 = "c10"; // 定义第十列名称常量，作为Boolean类型列
  protected static final String COL_NAME11 = "c11"; // 定义第十一列名称常量，作为Blob类型列
  protected static final String COL_NAME12 = "c12"; // 定义第十二列名称常量，作为Date类型列
  protected static final String COL_NAME13 = "c13"; // 定义第十三列名称常量，作为Time类型列
  protected static final String COL_NAME14 = "c14"; // 定义第十四列名称常量，作为TimestampTz类型列（带时区的时间戳）
  protected static final String COL_NAME15 = "c15"; // 定义第十五列名称常量，作为Timestamp类型列（不带时区的时间戳）

  protected DistributedStorageAdmin admin; // 声明分布式存储管理接口实例，用于执行命名空间和表的创建、删除、修复等操作

  protected AdminTestUtils adminTestUtils = null; // 声明管理测试工具实例，用于辅助测试操作如删除元数据表、截断元数据表等

  protected TableMetadata getTableMetadata() { // 获取测试表的元数据构建器，定义表的结构包括列、分区键、聚簇键和二级索引
    TableMetadata.Builder builder = // 创建表元数据构建器实例，用于链式调用添加列和键信息
        TableMetadata.newBuilder() // 调用newBuilder方法获取构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加第一列，数据类型为整数类型
            .addColumn(COL_NAME2, DataType.TEXT) // 添加第二列，数据类型为文本类型
            .addColumn(COL_NAME3, DataType.TEXT) // 添加第三列，数据类型为文本类型
            .addColumn(COL_NAME4, DataType.INT) // 添加第四列，数据类型为整数类型
            .addColumn(COL_NAME5, DataType.INT) // 添加第五列，数据类型为整数类型
            .addColumn(COL_NAME6, DataType.TEXT) // 添加第六列，数据类型为文本类型
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加第七列，数据类型为长整数类型
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加第八列，数据类型为浮点数类型
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加第九列，数据类型为双精度浮点数类型
            .addColumn(COL_NAME10, DataType.BOOLEAN) // 添加第十列，数据类型为布尔类型
            .addColumn(COL_NAME11, DataType.BLOB) // 添加第十一列，数据类型为二进制大对象类型
            .addColumn(COL_NAME12, DataType.DATE) // 添加第十二列，数据类型为日期类型
            .addColumn(COL_NAME13, DataType.TIME) // 添加第十三列，数据类型为时间类型
            .addColumn(COL_NAME14, DataType.TIMESTAMPTZ); // 添加第十四列，数据类型为带时区的时间戳类型
    if (isTimestampTypeSupported()) { // 判断当前存储后端是否支持不带时区的时间戳类型
      builder.addColumn(COL_NAME15, DataType.TIMESTAMP); // 如果支持，则添加第十五列，数据类型为不带时区的时间戳类型
    }
    builder // 继续构建表元数据信息
        .addPartitionKey(COL_NAME2) // 添加第二列作为分区键，该键将决定数据在存储节点上的分布
        .addPartitionKey(COL_NAME1) // 添加第一列作为分区键，组合分区键可以更细粒度地控制数据分布
        .addClusteringKey(COL_NAME4, Scan.Ordering.Order.ASC) // 添加第四列作为聚簇键，按升序排列，用于在分区内排序数据
        .addClusteringKey(COL_NAME3, Scan.Ordering.Order.DESC) // 添加第三列作为聚簇键，按降序排列，用于在分区内进一步排序数据
        .addSecondaryIndex(COL_NAME5) // 添加第五列作为二级索引，用于加速基于该列的查询
        .addSecondaryIndex(COL_NAME6) // 添加第六列作为二级索引，用于加速基于该列的查询
        .build(); // 构建并返回表元数据对象
    return builder.build(); // 返回构建完成的表元数据对象
  }

  @BeforeAll // 标注该方法在所有测试方法执行前运行一次
  public void beforeAll() throws Exception { // 测试类初始化方法，用于在所有测试开始前执行必要的初始化操作
    initialize(TEST_NAME); // 调用初始化方法，使用测试名称创建存储管理实例
  }

  protected void initialize(String testName) throws Exception { // 初始化存储管理实例，根据测试名称获取配置并创建admin对象
    StorageFactory factory = StorageFactory.create(getProperties(testName)); // 通过存储工厂创建工厂实例，传入测试配置属性
    admin = factory.getStorageAdmin(); // 从工厂获取分布式存储管理接口实例，用于后续的命名空间和表操作
  }

  @AfterAll // 标注该方法在所有测试方法执行后运行一次
  public void afterAll() throws Exception { // 测试类清理方法，用于在所有测试结束后释放资源
    try { // 尝试执行关闭操作，使用try-catch捕获可能的异常
      if (admin != null) { // 检查admin实例是否不为空
        admin.close(); // 关闭存储管理实例，释放底层资源如数据库连接
      }
    } catch (Exception e) { // 捕获关闭过程中可能抛出的异常
      logger.warn("Failed to close admin", e); // 记录警告日志，提示admin关闭失败但不会中断测试流程
    }

    try { // 尝试执行关闭操作，使用try-catch捕获可能的异常
      if (adminTestUtils != null) { // 检查adminTestUtils实例是否不为空
        adminTestUtils.close(); // 关闭测试工具实例，释放相关资源
      }
    } catch (Exception e) { // 捕获关闭过程中可能抛出的异常
      logger.warn("Failed to close admin test utils", e); // 记录警告日志，提示测试工具关闭失败但不会中断测试流程
    }
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，要求子类实现以获取测试配置属性，不同存储后端有不同的配置需求

  protected String getNamespace() { // 获取测试使用的命名空间名称
    return NAMESPACE; // 返回预定义的命名空间名称常量
  }

  protected String getTable() { // 获取测试使用的表名称
    return TABLE; // 返回预定义的表名称常量
  }

  private void createTable() throws ExecutionException { // 创建测试命名空间和表，用于为每个测试准备初始环境
    Map<String, String> options = getCreationOptions(); // 获取创建表的选项配置，如复制因子、一致性级别等
    admin.createNamespace(getNamespace(), options); // 创建命名空间，传入命名空间名称和配置选项
    admin.createTable(getNamespace(), getTable(), getTableMetadata(), options); // 在命名空间下创建表，传入表名、元数据和配置选项
  }

  protected Map<String, String> getCreationOptions() { // 获取创建表的配置选项，子类可以重写此方法提供特定存储后端的配置
    return Collections.emptyMap(); // 默认返回空配置选项，子类可以根据需要提供具体配置
  }

  private void dropTable() throws ExecutionException { // 删除测试表和命名空间，用于在每个测试完成后清理环境
    admin.dropTable(getNamespace(), getTable(), true); // 删除表，true参数表示强制删除，即使表不存在也不会抛出异常
    admin.dropNamespace(getNamespace(), true); // 删除命名空间，true参数表示强制删除，即使命名空间不存在也不会抛出异常
  }

  @BeforeEach // 标注该方法在每个测试方法执行前运行
  protected void setUp() throws Exception { // 每个测试的设置方法，用于在测试开始前创建测试表
    createTable(); // 调用createTable方法创建命名空间和表
  }

  @AfterEach // 标注该方法在每个测试方法执行后运行
  protected void afterEach() throws Exception { // 每个测试的清理方法，用于在测试结束后删除测试表和命名空间
    dropTable(); // 调用dropTable方法删除表和命名空间
  }

  protected void waitForDifferentSessionDdl() { // 等待不同会话的DDL操作完成，某些存储后端需要时间来同步元数据变更
    // No wait by default. // 默认不等待，子类可以根据存储后端的特性重写此方法添加等待逻辑
  }

  @Test // 标注该方法为测试方法
  public void repairTable_ForExistingTableAndMetadata_ShouldDoNothing() throws Exception { // 测试场景：当表和元数据都正常存在时，repairTable操作应该什么都不做
    // Act // 执行阶段：调用repairTable方法
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用repairTable方法修复表，传入命名空间、表名、元数据和配置选项

    // Assert // 断言阶段：验证repairTable操作的结果
    assertThat(adminTestUtils.tableExists(getNamespace(), getTable())).isTrue(); // 断言测试表仍然存在，验证repairTable没有误删表
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表的元数据与预期一致，验证repairTable没有修改元数据
  }

  @Test // 标注该方法为测试方法
  public void repairTable_ForDeletedMetadataTable_ShouldRepairProperly() throws Exception { // 测试场景：当元数据表被删除时，repairTable应该能够正确修复元数据
    // Arrange // 准备阶段：模拟元数据表被删除的情况
    adminTestUtils.dropMetadataTable(); // 删除存储表元数据的元数据表，模拟元数据丢失的场景

    // Act // 执行阶段：调用repairTable方法
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话间同步，确保元数据删除操作生效
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用repairTable方法，期望能够重建元数据表并恢复元数据信息

    // Assert // 断言阶段：验证repairTable操作的结果
    waitForDifferentSessionDdl(); // 再次等待，确保repairTable操作的DDL变更已同步
    assertThat(adminTestUtils.tableExists(getNamespace(), getTable())).isTrue(); // 断言测试表仍然存在，验证repairTable没有删除实际数据表
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表的元数据已恢复并与预期一致，验证repairTable成功重建了元数据
  }

  @Test // 标注该方法为测试方法
  public void repairTable_ForTruncatedMetadataTable_ShouldRepairProperly() throws Exception { // 测试场景：当元数据表被截清空时，repairTable应该能够正确修复元数据
    // Arrange // 准备阶段：模拟元数据表被截清空的情况
    adminTestUtils.truncateMetadataTable(); // 截清空元数据表，删除所有元数据记录但保留表结构

    // Act // 执行阶段：调用repairTable方法
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用repairTable方法，期望能够重新填充元数据表

    // Assert // 断言阶段：验证repairTable操作的结果
    assertThat(adminTestUtils.tableExists(getNamespace(), getTable())).isTrue(); // 断言测试表仍然存在
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表的元数据已恢复并与预期一致，验证repairTable成功重新填充了元数据
  }

  @Test // 标注该方法为测试方法
  public void repairTable_ForCorruptedMetadataTable_ShouldRepairProperly() throws Exception { // 测试场景：当元数据表中的元数据损坏时，repairTable应该能够正确修复元数据
    // Arrange // 准备阶段：模拟元数据损坏的情况
    adminTestUtils.corruptMetadata(getNamespace(), getTable()); // 破坏指定表的元数据，模拟元数据损坏的场景

    // Act // 执行阶段：调用repairTable方法
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用repairTable方法，期望能够修复损坏的元数据

    // Assert // 断言阶段：验证repairTable操作的结果
    assertThat(adminTestUtils.tableExists(getNamespace(), getTable())).isTrue(); // 断言测试表仍然存在
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表的元数据已修复并与预期一致，验证repairTable成功修复了损坏的元数据
  }

  @Test // 标注该方法为测试方法
  public void repairTable_ForNonExistingTableButExistingMetadata_ShouldCreateTable() // 测试场景：当表不存在但元数据存在时，repairTable应该能够重建表
      throws Exception {
    // Arrange // 准备阶段：模拟表被删除但元数据仍然存在的情况
    adminTestUtils.dropTable(getNamespace(), getTable()); // 删除实际的表，但保留元数据表中的元数据记录

    // Act // 执行阶段：调用repairTable方法
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话间同步，确保表删除操作生效
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用repairTable方法，期望能够根据元数据重建表

    // Assert // 断言阶段：验证repairTable操作的结果
    waitForDifferentSessionDdl(); // 再次等待，确保repairTable操作的DDL变更已同步
    assertThat(adminTestUtils.tableExists(getNamespace(), getTable())).isTrue(); // 断言表已被重建，验证repairTable成功创建了表
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表的元数据与预期一致，验证重建的表结构正确
  }

  @Test // 标注该方法为测试方法
  public void // 测试场景：当表已存在但没有索引，而元数据指定了索引时，repairTable应该能够创建缺失的索引
      repairTable_WhenTableAlreadyExistsWithoutIndexAndMetadataSpecifiesIndex_ShouldCreateIndex()
          throws Exception {
    // Arrange // 准备阶段：模拟表存在但索引缺失的情况
    admin.dropIndex(getNamespace(), getTable(), COL_NAME5); // 删除第五列上的二级索引，模拟索引丢失的场景

    // Act // 执行阶段：调用repairTable方法
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用repairTable方法，期望能够检测并创建缺失的索引

    // Assert // 断言阶段：验证repairTable操作的结果
    assertThatCode(() -> admin.dropIndex(getNamespace(), getTable(), COL_NAME5)) // 尝试删除索引，如果索引存在则删除操作应该成功
        .doesNotThrowAnyException(); // 断言删除索引操作没有抛出异常，验证索引已被repairTable成功创建
  }

  @Test // 标注该方法为测试方法
  public void repairNamespace_ForExistingNamespace_ShouldDoNothing() throws Exception { // 测试场景：当命名空间正常存在时，repairNamespace操作应该什么都不做
    // Act // 执行阶段：调用repairNamespace方法
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 调用repairNamespace方法修复命名空间，传入命名空间名称和配置选项

    // Assert // 断言阶段：验证repairNamespace操作的结果
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间仍然存在，验证repairNamespace没有误删命名空间
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 再次断言命名空间存在，通过admin接口验证，确保元数据一致
  }

  @Test // 标注该方法为测试方法
  public void repairNamespace_ForExistingNamespaceButDeletedNamespacesTable_ShouldCreateMetadata() // 测试场景：当命名空间存在但命名空间元数据表被删除时，repairNamespace应该能够重建元数据
      throws Exception {
    // Arrange // 准备阶段：模拟命名空间元数据表被删除的情况
    adminTestUtils.dropNamespacesTable(); // 删除存储命名空间元数据的元数据表，模拟命名空间元数据丢失的场景

    // Act // 执行阶段：调用repairNamespace方法
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话间同步，确保元数据表删除操作生效
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 调用repairNamespace方法，期望能够重建命名空间元数据表并恢复元数据

    // Assert // 断言阶段：验证repairNamespace操作的结果
    waitForDifferentSessionDdl(); // 再次等待，确保repairNamespace操作的DDL变更已同步
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间仍然存在
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 再次断言命名空间存在，通过admin接口验证，确保元数据已恢复
  }

  @Test // 标注该方法为测试方法
  public void repairNamespace_ForExistingNamespaceButTruncatedNamespacesTable_ShouldCreateMetadata() // 测试场景：当命名空间存在但命名空间元数据表被截清空时，repairNamespace应该能够恢复元数据
      throws Exception {
    // Arrange // 准备阶段：模拟命名空间元数据表被截清空的情况
    adminTestUtils.truncateNamespacesTable(); // 截清空命名空间元数据表，删除所有命名空间元数据记录但保留表结构

    // Act // 执行阶段：调用repairNamespace方法
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 调用repairNamespace方法，期望能够重新填充命名空间元数据表

    // Assert // 断言阶段：验证repairNamespace操作的结果
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间仍然存在
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 再次断言命名空间存在，验证命名空间元数据已恢复
  }

  @Test // 标注该方法为测试方法
  public void repairNamespace_ForNonExistingNamespaceButExistingMetadata_ShouldCreateNamespace() // 测试场景：当命名空间不存在但元数据存在时，repairNamespace应该能够重建命名空间
      throws Exception {
    // Prepare // 准备阶段：模拟命名空间被删除但元数据仍然存在的情况
    admin.dropTable(getNamespace(), getTable()); // 先删除表，避免删除命名空间时因表存在而失败
    adminTestUtils.dropNamespace(getNamespace()); // 删除实际的命名空间，但保留元数据表中的元数据记录

    // Act // 执行阶段：调用repairNamespace方法
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话间同步，确保命名空间删除操作生效
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 调用repairNamespace方法，期望能够根据元数据重建命名空间

    // Assert // 断言阶段：验证repairNamespace操作的结果
    waitForDifferentSessionDdl(); // 再次等待，确保repairNamespace操作的DDL变更已同步
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间已被重建
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 再次断言命名空间存在，通过admin接口验证，确保重建的命名空间正确
  }

  @Test // 标注该方法为测试方法
  public void repairNamespace_ForNonExistingNamespaceAndMetadata_ShouldCreateNamespaceAndMetadata() // 测试场景：当命名空间和元数据都不存在时，repairNamespace应该能够创建命名空间和元数据
      throws Exception {
    // Prepare // 准备阶段：模拟命名空间和元数据都不存在的情况
    admin.dropTable(getNamespace(), getTable()); // 先删除表
    admin.dropNamespace(getNamespace()); // 删除命名空间，同时也会删除相关的元数据

    // Act // 执行阶段：调用repairNamespace方法
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话间同步，确保删除操作生效
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 调用repairNamespace方法，期望能够创建命名空间和元数据

    // Assert // 断言阶段：验证repairNamespace操作的结果
    waitForDifferentSessionDdl(); // 再次等待，确保repairNamespace操作的DDL变更已同步
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间已被创建
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 再次断言命名空间存在，验证命名空间和元数据都已成功创建
  }

  protected boolean isTimestampTypeSupported() { // 判断当前存储后端是否支持不带时区的时间戳类型
    return true; // 默认返回true，子类可以根据存储后端的特性重写此方法
  }
}