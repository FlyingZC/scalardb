package com.scalar.db.api; // 定义包名，该类位于com.scalar.db.api包下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试断言

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于解析和管理数据库配置属性
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作中的异常
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的各种数据类型
import com.scalar.db.service.StorageFactory; // 导入存储工厂类，用于创建存储相关的实例
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类，用于创建事务相关的实例
import com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig; // 导入共识提交配置类，用于配置共识提交协议的参数
import com.scalar.db.transaction.consensuscommit.Coordinator; // 导入协调器类，负责协调分布式事务的提交和恢复
import com.scalar.db.util.AdminTestUtils; // 导入管理测试工具类，提供测试辅助方法
import java.util.Collections; // 导入Java集合工具类，提供不可变集合的创建方法
import java.util.Map; // 导入Map接口，用于存储键值对
import java.util.Properties; // 导入Properties类，用于管理配置属性
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，标记在每个测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，标记在所有测试方法执行前运行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，用于配置测试实例的生命周期
import org.slf4j.Logger; // 导入SLF4J日志接口，用于日志记录
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建Logger实例

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，即整个测试类使用同一个实例
public abstract class DistributedTransactionAdminRepairIntegrationTestBase { // 分布式事务管理器修复功能的集成测试基类，提供测试表和协调器表修复功能的测试框架
  private static final Logger logger = // 创建日志记录器实例，用于记录测试过程中的日志信息
      LoggerFactory.getLogger(DistributedTransactionAdminRepairIntegrationTestBase.class); // 通过日志工厂获取当前类的日志记录器

  protected static final String TEST_NAME = "tx_admin_repair"; // 定义测试名称常量，用于标识此测试套件
  protected static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义命名空间常量，用于存储测试数据，格式为int_test_前缀加上测试名称

  protected static final String TABLE = "test_table"; // 定义测试表名常量
  protected static final String COL_NAME1 = "c1"; // 定义第1列的列名常量，用于表结构定义
  protected static final String COL_NAME2 = "c2"; // 定义第2列的列名常量，用于表结构定义
  protected static final String COL_NAME3 = "c3"; // 定义第3列的列名常量，用于表结构定义
  protected static final String COL_NAME4 = "c4"; // 定义第4列的列名常量，用于表结构定义
  protected static final String COL_NAME5 = "c5"; // 定义第5列的列名常量，用于表结构定义
  protected static final String COL_NAME6 = "c6"; // 定义第6列的列名常量，用于表结构定义
  protected static final String COL_NAME7 = "c7"; // 定义第7列的列名常量，用于表结构定义
  protected static final String COL_NAME8 = "c8"; // 定义第8列的列名常量，用于表结构定义
  protected static final String COL_NAME9 = "c9"; // 定义第9列的列名常量，用于表结构定义
  protected static final String COL_NAME10 = "c10"; // 定义第10列的列名常量，用于表结构定义
  protected static final String COL_NAME11 = "c11"; // 定义第11列的列名常量，用于表结构定义
  protected static final String COL_NAME12 = "c12"; // 定义第12列的列名常量，用于表结构定义
  protected static final String COL_NAME13 = "c13"; // 定义第13列的列名常量，用于表结构定义
  protected static final String COL_NAME14 = "c14"; // 定义第14列的列名常量，用于表结构定义
  protected static final String COL_NAME15 = "c15"; // 定义第15列的列名常量，用于表结构定义

  protected DistributedTransactionAdmin admin; // 分布式事务管理器实例，用于执行事务管理操作
  protected DistributedStorageAdmin storageAdmin; // 分布式存储管理器实例，用于执行底层存储操作
  protected AdminTestUtils adminTestUtils = null; // 管理测试工具实例，提供测试辅助功能，初始为null

  protected TableMetadata getTableMetadata() { // 获取测试表的元数据定义，构建包含各种数据类型的表结构
    TableMetadata.Builder builder = // 创建表元数据构建器，用于构建表的结构定义
        TableMetadata.newBuilder() // 调用newBuilder方法获取构建器实例
            .addColumn(COL_NAME1, DataType.INT) // 添加第1列，数据类型为INT整数类型
            .addColumn(COL_NAME2, DataType.TEXT) // 添加第2列，数据类型为TEXT文本类型
            .addColumn(COL_NAME3, DataType.TEXT) // 添加第3列，数据类型为TEXT文本类型
            .addColumn(COL_NAME4, DataType.INT) // 添加第4列，数据类型为INT整数类型
            .addColumn(COL_NAME5, DataType.INT) // 添加第5列，数据类型为INT整数类型
            .addColumn(COL_NAME6, DataType.TEXT) // 添加第6列，数据类型为TEXT文本类型
            .addColumn(COL_NAME7, DataType.BIGINT) // 添加第7列，数据类型为BIGINT长整型
            .addColumn(COL_NAME8, DataType.FLOAT) // 添加第8列，数据类型为FLOAT浮点类型
            .addColumn(COL_NAME9, DataType.DOUBLE) // 添加第9列，数据类型为DOUBLE双精度浮点类型
            .addColumn(COL_NAME10, DataType.BOOLEAN) // 添加第10列，数据类型为BOOLEAN布尔类型
            .addColumn(COL_NAME11, DataType.BLOB) // 添加第11列，数据类型为BLOB二进制大对象类型
            .addColumn(COL_NAME12, DataType.DATE) // 添加第12列，数据类型为DATE日期类型
            .addColumn(COL_NAME13, DataType.TIME) // 添加第13列，数据类型为TIME时间类型
            .addColumn(COL_NAME14, DataType.TIMESTAMPTZ); // 添加第14列，数据类型为TIMESTAMPTZ带时区的时间戳类型
    if (isTimestampTypeSupported()) { // 检查当前存储是否支持TIMESTAMP数据类型
      builder.addColumn(COL_NAME15, DataType.TIMESTAMP); // 如果支持，添加第15列，数据类型为TIMESTAMP时间戳类型
    }
    builder // 继续配置表的结构定义
        .addPartitionKey(COL_NAME2) // 添加COL_NAME2作为分区键，用于数据分片
        .addPartitionKey(COL_NAME1) // 添加COL_NAME1作为分区键，用于数据分片，形成复合分区键
        .addClusteringKey(COL_NAME4, Scan.Ordering.Order.ASC) // 添加COL_NAME4作为聚类键，按升序排列
        .addClusteringKey(COL_NAME3, Scan.Ordering.Order.DESC) // 添加COL_NAME3作为聚类键，按降序排列
        .addSecondaryIndex(COL_NAME5) // 为COL_NAME5添加二级索引，支持按此列的快速查询
        .addSecondaryIndex(COL_NAME6) // 为COL_NAME6添加二级索引，支持按此列的快速查询
        .build(); // 构建并返回表元数据对象
    return builder.build(); // 返回构建完成的表元数据对象
  }

  @BeforeAll // 标记在所有测试方法执行前运行的方法，用于初始化测试环境
  public void beforeAll() throws Exception { // 测试前的初始化方法，可能抛出异常
    initialize(TEST_NAME); // 调用初始化方法，传入测试名称
  }

  protected void initialize(String testName) throws Exception { // 初始化测试环境，创建事务管理器和存储管理器实例
    TransactionFactory factory = TransactionFactory.create(getProperties(TEST_NAME)); // 使用配置属性创建事务工厂实例
    admin = factory.getTransactionAdmin(); // 从工厂获取分布式事务管理器实例

    StorageFactory storageFactory = StorageFactory.create(getProperties(TEST_NAME)); // 使用配置属性创建存储工厂实例
    storageAdmin = storageFactory.getStorageAdmin(); // 从工厂获取分布式存储管理器实例
  }

  @AfterAll // 标记在所有测试方法执行后运行的方法，用于清理测试环境
  public void afterAll() throws Exception { // 测试后的清理方法，可能抛出异常
    try { // 尝试执行清理操作
      if (admin != null) { // 检查事务管理器实例是否不为null
        admin.close(); // 关闭事务管理器，释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close admin", e); // 记录警告日志，提示关闭事务管理器失败
    }

    try { // 尝试执行清理操作
      if (storageAdmin != null) { // 检查存储管理器实例是否不为null
        storageAdmin.close(); // 关闭存储管理器，释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close storage admin", e); // 记录警告日志，提示关闭存储管理器失败
    }

    try { // 尝试执行清理操作
      if (adminTestUtils != null) { // 检查测试工具实例是否不为null
        adminTestUtils.close(); // 关闭测试工具，释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close admin test utils", e); // 记录警告日志，提示关闭测试工具失败
    }
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现，返回测试所需的配置属性

  protected void waitForDifferentSessionDdl() { // 等待不同会话的DDL操作完成，默认实现不等待
    // No wait by default. // 默认不执行任何等待操作
  }

  protected String getNamespace() { // 获取测试使用的命名空间名称
    return NAMESPACE; // 返回预定义的命名空间常量
  }

  protected String getTable() { // 获取测试使用的表名
    return TABLE; // 返回预定义的表名常量
  }

  private void createTable() throws ExecutionException { // 创建协调器表、命名空间和测试表
    Map<String, String> options = getCreationOptions(); // 获取创建表的选项配置
    admin.createCoordinatorTables(options); // 创建协调器表，用于管理分布式事务的协调信息
    admin.createNamespace(getNamespace(), options); // 创建命名空间，作为表的逻辑容器
    admin.createTable(getNamespace(), getTable(), getTableMetadata(), options); // 在指定命名空间下创建测试表
  }

  protected Map<String, String> getCreationOptions() { // 获取创建表的选项配置，默认返回空map
    return Collections.emptyMap(); // 返回不可变的空map，表示使用默认创建选项
  }

  private void dropTable() throws ExecutionException { // 删除测试表、命名空间和协调器表
    admin.dropTable(getNamespace(), getTable(), true); // 删除测试表，true参数表示强制删除
    admin.dropNamespace(getNamespace(), true); // 删除命名空间，true参数表示强制删除
    admin.dropCoordinatorTables(true); // 删除协调器表，true参数表示强制删除
  }

  @BeforeEach // 标记在每个测试方法执行前运行的方法，用于准备测试数据
  protected void setUp() throws Exception { // 每个测试前的准备方法，可能抛出异常
    createTable(); // 创建测试所需的表结构
  }

  @AfterEach // 标记在每个测试方法执行后运行的方法，用于清理测试数据
  protected void afterEach() throws Exception { // 每个测试后的清理方法，可能抛出异常
    dropTable(); // 删除测试创建的表结构
  }

  @Test // 标记测试方法
  public void repairTable_ForExistingTableAndMetadata_ShouldDoNothing() throws Exception { // 测试修复已存在且元数据正常的表，应该不执行任何操作
    // Act // 执行测试操作
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 调用修复表方法，传入命名空间、表名、表元数据和创建选项

    // Assert // 验证测试结果
    assertThat(adminTestUtils.tableExists(getNamespace(), getTable())).isTrue(); // 断言表存在，验证表未被删除或修改
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表元数据与预期一致，验证元数据未被修改
  }

  @Test // 标记测试方法
  public void repairTableAndCoordinatorTables_ForDeletedMetadataTable_ShouldRepairProperly() // 测试修复元数据表被删除的情况，应该能够正确修复
      throws Exception { // 可能抛出异常
    // Arrange // 准备测试数据
    adminTestUtils.dropMetadataTable(); // 删除元数据表，模拟元数据丢失的场景

    // Act // 执行测试操作
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保元数据表删除生效
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 修复测试表，重建元数据
    admin.repairCoordinatorTables(getCreationOptions()); // 修复协调器表，确保协调器功能正常

    // Assert // 验证测试结果
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保修复操作生效
    assertThat(admin.tableExists(getNamespace(), TABLE)).isTrue(); // 断言表存在，验证表已成功修复
    assertThat(admin.getTableMetadata(getNamespace(), TABLE)).isEqualTo(getTableMetadata()); // 断言表元数据与预期一致，验证元数据已正确重建
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isTrue(); // 断言协调器表及其元数据存在，验证协调器表已正确修复
  }

  @Test // 标记测试方法
  public void repairTableAndCoordinatorTables_ForTruncatedMetadataTable_ShouldRepairProperly() // 测试修复元数据表被清空的情况，应该能够正确修复
      throws Exception { // 可能抛出异常
    // Arrange // 准备测试数据
    adminTestUtils.truncateMetadataTable(); // 清空元数据表，模拟元数据损坏的场景

    // Act // 执行测试操作
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 修复测试表，重建元数据
    admin.repairCoordinatorTables(getCreationOptions()); // 修复协调器表，确保协调器功能正常

    // Assert // 验证测试结果
    assertThat(admin.tableExists(getNamespace(), TABLE)).isTrue(); // 断言表存在，验证表已成功修复
    assertThat(admin.getTableMetadata(getNamespace(), TABLE)).isEqualTo(getTableMetadata()); // 断言表元数据与预期一致，验证元数据已正确重建
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isTrue(); // 断言协调器表及其元数据存在，验证协调器表已正确修复
  }

  @Test // 标记测试方法
  public void repairTable_ForCorruptedMetadataTable_ShouldRepairProperly() throws Exception { // 测试修复元数据表损坏的情况，应该能够正确修复
    // Arrange // 准备测试数据
    adminTestUtils.corruptMetadata(getNamespace(), getTable()); // 损坏元数据表，模拟元数据损坏的场景

    // Act // 执行测试操作
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 修复测试表，重建元数据

    // Assert // 验证测试结果
    assertThat(admin.tableExists(getNamespace(), getTable())).isTrue(); // 断言表存在，验证表已成功修复
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表元数据与预期一致，验证元数据已正确重建
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isTrue(); // 断言协调器表及其元数据存在，验证协调器表已正确修复
  }

  @Test // 标记测试方法
  public void repairCoordinatorTables_CoordinatorTablesExist_ShouldDoNothing() throws Exception { // 测试修复已存在的协调器表，应该不执行任何操作
    // Act // 执行测试操作
    admin.repairCoordinatorTables(getCreationOptions()); // 调用修复协调器表方法，传入创建选项

    // Assert // 验证测试结果
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isTrue(); // 断言协调器表及其元数据存在，验证协调器表未被修改
  }

  @Test // 标记测试方法
  public void repairCoordinatorTables_CoordinatorTablesDoNotExist_ShouldCreateCoordinatorTables() // 测试修复不存在的协调器表，应该能够创建协调器表
      throws Exception { // 可能抛出异常
    // Arrange // 准备测试数据
    admin.dropCoordinatorTables(); // 删除协调器表，模拟协调器表不存在的场景

    // Act // 执行测试操作
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保协调器表删除生效
    admin.repairCoordinatorTables(getCreationOptions()); // 修复协调器表，创建新的协调器表

    // Assert // 验证测试结果
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保创建操作生效
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isTrue(); // 断言协调器表及其元数据存在，验证协调器表已成功创建
  }

  @Test // 标记测试方法
  public void repairTable_ForNonExistingTableButExistingMetadata_ShouldCreateTable() // 测试修复表不存在但元数据存在的情况，应该能够创建表
      throws Exception { // 可能抛出异常
    // Arrange // 准备测试数据
    adminTestUtils.dropTable(getNamespace(), getTable()); // 删除测试表，模拟表不存在但元数据存在的场景

    // Act // 执行测试操作
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保表删除生效
    admin.repairTable(getNamespace(), getTable(), getTableMetadata(), getCreationOptions()); // 修复测试表，根据元数据重建表

    // Assert // 验证测试结果
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保创建操作生效
    assertThat(adminTestUtils.tableExists(getNamespace(), getTable())).isTrue(); // 断言表存在，验证表已成功创建
    assertThat(admin.getTableMetadata(getNamespace(), getTable())).isEqualTo(getTableMetadata()); // 断言表元数据与预期一致，验证元数据正确
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isTrue(); // 断言协调器表及其元数据存在，验证协调器表正常
  }

  @Test // 标记测试方法
  public void repairNamespace_ForExistingNamespace_ShouldDoNothing() throws Exception { // 测试修复已存在的命名空间，应该不执行任何操作
    // Act // 执行测试操作
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 调用修复命名空间方法，传入命名空间和创建选项

    // Assert // 验证测试结果
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，验证命名空间未被删除或修改
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，通过admin接口再次验证
  }

  @Test // 标记测试方法
  public void // 测试修复命名空间存在但命名空间表被删除的情况，应该能够创建元数据
      repairNamespaceAndCoordinatorTables_ForExistingNamespaceButDeletedNamespacesTable_ShouldCreateMetadata()
          throws Exception { // 可能抛出异常
    // Arrange // 准备测试数据
    adminTestUtils.dropNamespacesTable(); // 删除命名空间表，模拟命名空间元数据丢失的场景

    // Act // 执行测试操作
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保命名空间表删除生效
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 修复命名空间，重建元数据
    admin.repairCoordinatorTables(getCreationOptions()); // 修复协调器表，确保协调器功能正常

    // Assert // 验证测试结果
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保修复操作生效
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，验证命名空间已成功修复
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，通过admin接口再次验证
    assertThat(coordinatorNamespaceMetadataExits()).isTrue(); // 断言协调器命名空间元数据存在，验证元数据已正确重建
  }

  @Test // 标记测试方法
  public void repairNamespaceAndCoordinatorTables_ForTruncatedNamespacesTable_ShouldRepairProperly() // 测试修复命名空间表被清空的情况，应该能够正确修复
      throws Exception { // 可能抛出异常
    // Arrange // 准备测试数据
    adminTestUtils.truncateNamespacesTable(); // 清空命名空间表，模拟命名空间元数据损坏的场景

    // Act // 执行测试操作
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 修复命名空间，重建元数据
    admin.repairCoordinatorTables(getCreationOptions()); // 修复协调器表，确保协调器功能正常

    // Assert // 验证测试结果
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，验证命名空间已成功修复
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，通过admin接口再次验证
    assertThat(coordinatorNamespaceMetadataExits()).isTrue(); // 断言协调器命名空间元数据存在，验证元数据已正确重建
  }

  @Test // 标记测试方法
  public void repairNamespace_ForNonExistingNamespaceButExistingMetadata_ShouldCreateNamespace() // 测试修复命名空间不存在但元数据存在的情况，应该能够创建命名空间
      throws Exception { // 可能抛出异常
    // Arrange // 准备测试数据
    admin.dropTable(getNamespace(), getTable()); // 删除测试表，清理测试数据
    adminTestUtils.dropNamespace(getNamespace()); // 删除命名空间，模拟命名空间不存在但元数据存在的场景

    // Act // 执行测试操作
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保命名空间删除生效
    admin.repairNamespace(getNamespace(), getCreationOptions()); // 修复命名空间，根据元数据重建命名空间

    // Assert // 验证测试结果
    waitForDifferentSessionDdl(); // 等待DDL操作在不同会话中完成，确保创建操作生效
    assertThat(adminTestUtils.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，验证命名空间已成功创建
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 断言命名空间存在，通过admin接口再次验证
  }

  private boolean coordinatorNamespaceMetadataExits() throws ExecutionException { // 检查协调器命名空间元数据是否存在
    String coordinatorNamespace = // 获取协调器命名空间名称
        new ConsensusCommitConfig(new DatabaseConfig(getProperties(TEST_NAME))) // 创建共识提交配置实例，传入数据库配置
            .getCoordinatorNamespace() // 获取协调器命名空间配置
            .orElse(Coordinator.NAMESPACE); // 如果未配置，使用默认的协调器命名空间
    return storageAdmin.namespaceExists(coordinatorNamespace); // 检查协调器命名空间是否存在，返回检查结果
  }

  protected boolean isTimestampTypeSupported() { // 检查当前存储是否支持TIMESTAMP数据类型
    return true; // 默认返回true，表示支持TIMESTAMP数据类型
  }
}