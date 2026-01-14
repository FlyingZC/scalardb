package com.scalar.db.api; // 分布式存储虚拟表集成测试基类的包声明

import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.StorageFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为每个测试类一个实例
public abstract class DistributedStorageVirtualTablesIntegrationTestBase { // 分布式存储虚拟表集成测试基类，提供虚拟表功能的集成测试框架
  private static final Logger logger = // 日志记录器，用于记录测试过程中的警告和错误信息
      LoggerFactory.getLogger(DistributedStorageVirtualTablesIntegrationTestBase.class); // 根据当前类创建日志记录器

  private static final String TEST_NAME = "storage_vtable"; // 测试名称常量，用于生成命名空间
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 命名空间常量，用于隔离测试数据
  private static final String LEFT_SOURCE_TABLE = "left_source_table"; // 左源表名称常量，虚拟表的左连接表
  private static final String RIGHT_SOURCE_TABLE = "right_source_table"; // 右源表名称常量，虚拟表的右连接表
  private static final String VIRTUAL_TABLE = "virtual_table"; // 虚拟表名称常量，连接两个源表的虚拟表

  private DistributedStorageAdmin admin; // 分布式存储管理员实例，用于创建和管理表、命名空间等元数据操作
  private DistributedStorage storage; // 分布式存储实例，用于执行数据读写操作
  private String namespace; // 当前测试使用的命名空间名称

  @BeforeAll // 在所有测试方法执行前执行一次的初始化方法
  public void beforeAll() throws Exception { // 测试类初始化方法，设置测试环境
    initialize(TEST_NAME); // 调用子类实现的初始化方法
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 根据测试属性创建存储工厂
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理员实例
    namespace = getNamespace(); // 获取测试使用的命名空间
    storage = factory.getStorage(); // 从工厂获取存储实例
    admin.createNamespace(namespace, true, getCreationOptions()); // 创建命名空间，如果已存在则忽略
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，由子类重写以执行特定初始化逻辑

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现以返回测试配置属性

  protected String getNamespace() { // 获取测试命名空间的方法
    return NAMESPACE; // 返回默认命名空间常量
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项的方法
    return Collections.emptyMap(); // 返回空的创建选项映射，子类可重写以提供自定义选项
  }

  @BeforeEach // 在每个测试方法执行前执行
  public void setUp() throws Exception { // 设置测试数据的方法
    // Create left source table with partition key (pk1, pk2), clustering key (ck1) and columns
    // (col1, col2, col3, col4, col5)
    TableMetadata leftSourceTableMetadata = // 左源表元数据构建器，定义表结构
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("pk1") // 添加第一个分区键pk1，类型为INT
            .addPartitionKey("pk2") // 添加第二个分区键pk2，类型为TEXT
            .addClusteringKey("ck1") // 添加聚类键ck1，类型为TEXT
            .addColumn("pk1", DataType.INT) // 添加pk1列定义
            .addColumn("pk2", DataType.TEXT) // 添加pk2列定义
            .addColumn("ck1", DataType.TEXT) // 添加ck1列定义
            .addColumn("col1", DataType.INT) // 添加col1列，类型为INT
            .addColumn("col2", DataType.TEXT) // 添加col2列，类型为TEXT
            .addColumn("col3", DataType.BIGINT) // 添加col3列，类型为BIGINT
            .addColumn("col4", DataType.FLOAT) // 添加col4列，类型为FLOAT
            .addColumn("col5", DataType.BOOLEAN) // 添加col5列，类型为BOOLEAN
            .build(); // 完成元数据构建
    admin.createTable( // 创建左源表
        namespace, LEFT_SOURCE_TABLE, leftSourceTableMetadata, true, getCreationOptions()); // 在指定命名空间创建表，如果已存在则忽略

    // Create right source table with the same partition key (pk1, pk2), clustering key (ck1) and
    // different columns (col6, col7, col8, col9, col10)
    TableMetadata rightSourceTableMetadata = // 右源表元数据构建器，定义表结构
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("pk1") // 添加第一个分区键pk1，类型为INT
            .addPartitionKey("pk2") // 添加第二个分区键pk2，类型为TEXT
            .addClusteringKey("ck1") // 添加聚类键ck1，类型为TEXT
            .addColumn("pk1", DataType.INT) // 添加pk1列定义
            .addColumn("pk2", DataType.TEXT) // 添加pk2列定义
            .addColumn("ck1", DataType.TEXT) // 添加ck1列定义
            .addColumn("col6", DataType.DOUBLE) // 添加col6列，类型为DOUBLE（右表特有列）
            .addColumn("col7", DataType.TEXT) // 添加col7列，类型为TEXT（右表特有列）
            .addColumn("col8", DataType.INT) // 添加col8列，类型为INT（右表特有列）
            .addColumn("col9", DataType.BOOLEAN) // 添加col9列，类型为BOOLEAN（右表特有列）
            .addColumn("col10", DataType.BIGINT) // 添加col10列，类型为BIGINT（右表特有列）
            .build(); // 完成元数据构建
    admin.createTable( // 创建右源表
        namespace, RIGHT_SOURCE_TABLE, rightSourceTableMetadata, true, getCreationOptions()); // 在指定命名空间创建表，如果已存在则忽略

    // Create virtual table
    admin.createVirtualTable( // 创建虚拟表
        namespace, // 虚拟表所在的命名空间
        VIRTUAL_TABLE, // 虚拟表名称
        namespace, // 左源表所在的命名空间
        LEFT_SOURCE_TABLE, // 左源表名称
        namespace, // 右源表所在的命名空间
        RIGHT_SOURCE_TABLE, // 右源表名称
        VirtualTableJoinType.INNER, // 连接类型为内连接
        true, // 如果虚拟表已存在则忽略
        getCreationOptions()); // 获取创建选项
  }

  @AfterEach // 在每个测试方法执行后执行
  public void tearDown() throws Exception { // 清理测试数据的方法
    try { // 尝试删除虚拟表
      admin.dropTable(namespace, VIRTUAL_TABLE, true); // 删除虚拟表，如果不存在则忽略
    } catch (Exception e) { // 捕获删除异常
      logger.warn("Failed to drop virtual table", e); // 记录警告日志
    }
    try { // 尝试删除右源表
      admin.dropTable(namespace, RIGHT_SOURCE_TABLE, true); // 删除右源表，如果不存在则忽略
    } catch (Exception e) { // 捕获删除异常
      logger.warn("Failed to drop right source table", e); // 记录警告日志
    }
    try { // 尝试删除左源表
      admin.dropTable(namespace, LEFT_SOURCE_TABLE, true); // 删除左源表，如果不存在则忽略
    } catch (Exception e) { // 捕获删除异常
      logger.warn("Failed to drop left source table", e); // 记录警告日志
    }
  }

  @AfterAll // 在所有测试方法执行后执行一次
  public void afterAll() throws Exception { // 清理测试环境的方法
    if (admin != null) { // 如果管理员实例不为空
      try { // 尝试删除命名空间
        admin.dropNamespace(namespace, true); // 删除命名空间，如果不存在则忽略
      } catch (Exception e) { // 捕获删除异常
        logger.warn("Failed to drop namespace", e); // 记录警告日志
      }
      try { // 尝试关闭管理员
        admin.close(); // 关闭管理员，释放资源
      } catch (Exception e) { // 捕获关闭异常
        logger.warn("Failed to close admin", e); // 记录警告日志
      }
    }

    try { // 尝试关闭存储实例
      if (storage != null) { // 如果存储实例不为空
        storage.close(); // 关闭存储，释放资源
      }
    } catch (Exception e) { // 捕获关闭异常
      logger.warn("Failed to close storage", e); // 记录警告日志
    }
  }

  @Test // 测试方法注解
  public void getTableMetadata_ForVirtualTable_ShouldReturnCorrectMetadata() throws Exception { // 测试获取虚拟表元数据的方法
    // Arrange
    TableMetadata expectedMetadata = // 预期的虚拟表元数据
        TableMetadata.newBuilder() // 开始构建预期元数据
            .addPartitionKey("pk1") // 添加第一个分区键
            .addPartitionKey("pk2") // 添加第二个分区键
            .addClusteringKey("ck1") // 添加聚类键
            .addColumn("pk1", DataType.INT) // 添加pk1列
            .addColumn("pk2", DataType.TEXT) // 添加pk2列
            .addColumn("ck1", DataType.TEXT) // 添加ck1列
            .addColumn("col1", DataType.INT) // 添加col1列（来自左表）
            .addColumn("col2", DataType.TEXT) // 添加col2列（来自左表）
            .addColumn("col3", DataType.BIGINT) // 添加col3列（来自左表）
            .addColumn("col4", DataType.FLOAT) // 添加col4列（来自左表）
            .addColumn("col5", DataType.BOOLEAN) // 添加col5列（来自左表）
            .addColumn("col6", DataType.DOUBLE) // 添加col6列（来自右表）
            .addColumn("col7", DataType.TEXT) // 添加col7列（来自右表）
            .addColumn("col8", DataType.INT) // 添加col8列（来自右表）
            .addColumn("col9", DataType.BOOLEAN) // 添加col9列（来自右表）
            .addColumn("col10", DataType.BIGINT) // 添加col10列（来自右表）
            .build(); // 完成预期元数据构建

    // Act
    TableMetadata virtualTableMetadata = admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 获取虚拟表的实际元数据

    // Assert
    assertThat(virtualTableMetadata).isEqualTo(expectedMetadata); // 验证实际元数据与预期元数据相等
  }

  @Test // 测试方法注解
  public void getVirtualTableInfo_ForVirtualTable_ShouldReturnCorrectInfo() throws Exception { // 测试获取虚拟表信息的方法
    // Arrange

    // Act
    Optional<VirtualTableInfo> tableInfo = admin.getVirtualTableInfo(namespace, VIRTUAL_TABLE); // 获取虚拟表信息

    // Assert
    assertThat(tableInfo).isPresent(); // 验证虚拟表信息存在
    assertThat(tableInfo.get().getLeftSourceNamespaceName()).isEqualTo(namespace); // 验证左源表命名空间正确
    assertThat(tableInfo.get().getLeftSourceTableName()).isEqualTo(LEFT_SOURCE_TABLE); // 验证左源表名称正确
    assertThat(tableInfo.get().getRightSourceNamespaceName()).isEqualTo(namespace); // 验证右源表命名空间正确
    assertThat(tableInfo.get().getRightSourceTableName()).isEqualTo(RIGHT_SOURCE_TABLE); // 验证右源表名称正确
    assertThat(tableInfo.get().getJoinType()).isEqualTo(VirtualTableJoinType.INNER); // 验证连接类型为内连接
  }

  @Test // 测试方法注解
  public void getNamespaceTableNames_ShouldIncludeVirtualTable() throws Exception { // 测试获取命名空间表名列表包含虚拟表
    // Arrange - create additional regular tables
    String regularTable1 = "regular_table1"; // 第一个常规表名称
    String regularTable2 = "regular_table2"; // 第二个常规表名称
    TableMetadata regularTableMetadata = // 常规表元数据
        TableMetadata.newBuilder() // 开始构建常规表元数据
            .addPartitionKey("pk") // 添加分区键
            .addColumn("pk", DataType.INT) // 添加pk列
            .addColumn("col", DataType.TEXT) // 添加col列
            .build(); // 完成元数据构建

    try { // 尝试创建常规表并测试
      admin.createTable(namespace, regularTable1, regularTableMetadata, true, getCreationOptions()); // 创建第一个常规表
      admin.createTable(namespace, regularTable2, regularTableMetadata, true, getCreationOptions()); // 创建第二个常规表

      // Act
      Set<String> tableNames = admin.getNamespaceTableNames(namespace); // 获取命名空间中的所有表名

      // Assert - should include source tables, virtual table, and regular tables
      assertThat(tableNames) // 验证表名集合
          .containsExactlyInAnyOrder( // 包含且仅包含以下表名（顺序无关）
              LEFT_SOURCE_TABLE, RIGHT_SOURCE_TABLE, VIRTUAL_TABLE, regularTable1, regularTable2); // 左源表、右源表、虚拟表和两个常规表
    } finally { // 无论测试成功与否都执行清理
      // Clean up
      try { // 尝试删除第一个常规表
        admin.dropTable(namespace, regularTable1, true); // 删除第一个常规表
      } catch (Exception e) { // 捕获删除异常
        logger.warn("Failed to drop regular_table1", e); // 记录警告日志
      }
      try { // 尝试删除第二个常规表
        admin.dropTable(namespace, regularTable2, true); // 删除第二个常规表
      } catch (Exception e) { // 捕获删除异常
        logger.warn("Failed to drop regular_table2", e); // 记录警告日志
      }
    }
  }

  @Test // 测试方法注解
  public void truncateTable_ForVirtualTable_ShouldTruncateSourceTables() throws Exception { // 测试清空虚拟表会清空源表
    // Arrange - insert data into both source tables via virtual table
    storage.put( // 通过虚拟表插入第一条数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "aaa")) // 设置聚类键
            .intValue("col1", 100) // 设置col1值
            .textValue("col2", "data1") // 设置col2值
            .bigIntValue("col3", 1000L) // 设置col3值
            .floatValue("col4", 10.5f) // 设置col4值
            .booleanValue("col5", true) // 设置col5值
            .doubleValue("col6", 20.5) // 设置col6值
            .textValue("col7", "data2") // 设置col7值
            .intValue("col8", 200) // 设置col8值
            .booleanValue("col9", false) // 设置col9值
            .bigIntValue("col10", 2000L) // 设置col10值
            .build()); // 完成Put操作构建
    storage.put( // 通过虚拟表插入第二条数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 2, "pk2", "2")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "bbb")) // 设置聚类键
            .intValue("col1", 101) // 设置col1值
            .textValue("col2", "data3") // 设置col2值
            .bigIntValue("col3", 1001L) // 设置col3值
            .floatValue("col4", 11.5f) // 设置col4值
            .booleanValue("col5", false) // 设置col5值
            .doubleValue("col6", 21.5) // 设置col6值
            .textValue("col7", "data4") // 设置col7值
            .intValue("col8", 201) // 设置col8值
            .booleanValue("col9", true) // 设置col9值
            .bigIntValue("col10", 2001L) // 设置col10值
            .build()); // 完成Put操作构建

    // Verify data exists
    Scanner scanner = // 扫描虚拟表验证数据存在
        storage.scan( // 执行扫描操作
            Scan.newBuilder() // 开始构建Scan操作
                .namespace(namespace) // 设置命名空间
                .table(VIRTUAL_TABLE) // 设置虚拟表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .build()); // 完成Scan操作构建
    assertThat(scanner.all()).isNotEmpty(); // 验证扫描结果不为空
    scanner.close(); // 关闭扫描器

    // Act
    admin.truncateTable(namespace, VIRTUAL_TABLE); // 清空虚拟表（应该同时清空两个源表）

    // Assert - verify both source tables are empty
    Scanner leftScanner = // 扫描左源表验证数据已清空
        storage.scan( // 执行扫描操作
            Scan.newBuilder() // 开始构建Scan操作
                .namespace(namespace) // 设置命名空间
                .table(LEFT_SOURCE_TABLE) // 设置左源表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .build()); // 完成Scan操作构建
    assertThat(leftScanner.all()).isEmpty(); // 验证左源表为空
    leftScanner.close(); // 关闭扫描器

    Scanner rightScanner = // 扫描右源表验证数据已清空
        storage.scan( // 执行扫描操作
            Scan.newBuilder() // 开始构建Scan操作
                .namespace(namespace) // 设置命名空间
                .table(RIGHT_SOURCE_TABLE) // 设置右源表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .build()); // 完成Scan操作构建
    assertThat(rightScanner.all()).isEmpty(); // 验证右源表为空
    rightScanner.close(); // 关闭扫描器

    // Verify via virtual table
    Scanner virtualScanner = // 通过虚拟表扫描验证数据已清空
        storage.scan( // 执行扫描操作
            Scan.newBuilder() // 开始构建Scan操作
                .namespace(namespace) // 设置命名空间
                .table(VIRTUAL_TABLE) // 设置虚拟表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .build()); // 完成Scan操作构建
    assertThat(virtualScanner.all()).isEmpty(); // 验证虚拟表为空
    virtualScanner.close(); // 关闭扫描器
  }

  @Test // 测试方法注解
  public void dropTable_ForVirtualTable_ShouldDropVirtualTableSuccessfully() throws Exception { // 测试删除虚拟表成功
    // Arrange - verify virtual table exists
    assertThat(admin.tableExists(namespace, VIRTUAL_TABLE)).isTrue(); // 验证虚拟表存在
    Optional<VirtualTableInfo> virtualTableInfoBefore = // 获取删除前的虚拟表信息
        admin.getVirtualTableInfo(namespace, VIRTUAL_TABLE); // 调用获取虚拟表信息方法
    assertThat(virtualTableInfoBefore).isPresent(); // 验证虚拟表信息存在

    // Act
    admin.dropTable(namespace, VIRTUAL_TABLE); // 删除虚拟表

    // Assert - verify virtual table no longer exists
    assertThat(admin.tableExists(namespace, VIRTUAL_TABLE)).isFalse(); // 验证虚拟表已不存在

    // Verify source tables still exist
    assertThat(admin.tableExists(namespace, LEFT_SOURCE_TABLE)).isTrue(); // 验证左源表仍然存在
    assertThat(admin.tableExists(namespace, RIGHT_SOURCE_TABLE)).isTrue(); // 验证右源表仍然存在
  }

  @Test // 测试方法注解
  public void
      dropTable_ForSourceTable_WhenReferencedByVirtualTable_ShouldThrowIllegalArgumentException() // 测试删除被虚拟表引用的源表应抛出异常
          throws Exception { // 方法签名
    // Arrange - verify virtual table and source tables exist
    assertThat(admin.tableExists(namespace, VIRTUAL_TABLE)).isTrue(); // 验证虚拟表存在
    assertThat(admin.tableExists(namespace, LEFT_SOURCE_TABLE)).isTrue(); // 验证左源表存在
    assertThat(admin.tableExists(namespace, RIGHT_SOURCE_TABLE)).isTrue(); // 验证右源表存在

    // Act Assert - try to drop left source table
    assertThatThrownBy(() -> admin.dropTable(namespace, LEFT_SOURCE_TABLE)) // 验证删除左源表抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为非法参数异常
        .hasMessageContaining(LEFT_SOURCE_TABLE) // 验证异常消息包含左源表名
        .hasMessageContaining(VIRTUAL_TABLE); // 验证异常消息包含虚拟表名

    // Act Assert - try to drop right source table
    assertThatThrownBy(() -> admin.dropTable(namespace, RIGHT_SOURCE_TABLE)) // 验证删除右源表抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为非法参数异常
        .hasMessageContaining(RIGHT_SOURCE_TABLE) // 验证异常消息包含右源表名
        .hasMessageContaining(VIRTUAL_TABLE); // 验证异常消息包含虚拟表名

    // Assert - verify all tables still exist
    assertThat(admin.tableExists(namespace, LEFT_SOURCE_TABLE)).isTrue(); // 验证左源表仍然存在
    assertThat(admin.tableExists(namespace, RIGHT_SOURCE_TABLE)).isTrue(); // 验证右源表仍然存在
    assertThat(admin.tableExists(namespace, VIRTUAL_TABLE)).isTrue(); // 验证虚拟表仍然存在
  }

  @Test // 测试方法注解
  public void createIndex_OnLeftSourceTableColumn_ShouldCreateIndexSuccessfully() throws Exception { // 测试在左源表列上创建索引
    // Arrange
    String columnName = "col1"; // col1 belongs to left source table

    TableMetadata leftSourceTableMetadataBefore = // 获取左源表创建索引前的元数据
        admin.getTableMetadata(namespace, LEFT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(leftSourceTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(leftSourceTableMetadataBefore.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列

    TableMetadata virtualTableMetadataBefore = // 获取虚拟表创建索引前的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataBefore.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列

    // Act
    admin.createIndex(namespace, VIRTUAL_TABLE, columnName, true); // 通过虚拟表创建索引（实际在左源表上创建）

    // Assert
    TableMetadata leftSourceTableMetadataAfter = // 获取左源表创建索引后的元数据
        admin.getTableMetadata(namespace, LEFT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(leftSourceTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(leftSourceTableMetadataAfter.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列

    TableMetadata virtualTableMetadataAfter = // 获取虚拟表创建索引后的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataAfter.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列
  }

  @Test // 测试方法注解
  public void createIndex_OnRightSourceTableColumn_ShouldCreateIndexSuccessfully() // 测试在右源表列上创建索引
      throws Exception { // 方法签名
    // Arrange
    String columnName = "col6"; // col6 belongs to right source table

    TableMetadata rightSourceTableMetadataBefore = // 获取右源表创建索引前的元数据
        admin.getTableMetadata(namespace, RIGHT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(rightSourceTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(rightSourceTableMetadataBefore.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列

    TableMetadata virtualTableMetadataBefore = // 获取虚拟表创建索引前的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataBefore.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列

    // Act
    admin.createIndex(namespace, VIRTUAL_TABLE, columnName, true); // 通过虚拟表创建索引（实际在右源表上创建）

    // Assert
    TableMetadata rightSourceTableMetadataAfter = // 获取右源表创建索引后的元数据
        admin.getTableMetadata(namespace, RIGHT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(rightSourceTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(rightSourceTableMetadataAfter.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列

    TableMetadata virtualTableMetadataAfter = // 获取虚拟表创建索引后的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataAfter.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列
  }

  @Test // 测试方法注解
  public void dropIndex_OnLeftSourceTableColumn_ShouldDropIndexSuccessfully() throws Exception { // 测试删除左源表列上的索引
    // Arrange
    String columnName = "col1"; // col1 belongs to left source table
    admin.createIndex(namespace, VIRTUAL_TABLE, columnName, true); // 先创建索引

    TableMetadata leftSourceTableMetadataBefore = // 获取左源表删除索引前的元数据
        admin.getTableMetadata(namespace, LEFT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(leftSourceTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(leftSourceTableMetadataBefore.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列

    TableMetadata virtualTableMetadataBefore = // 获取虚拟表删除索引前的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataBefore.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列

    // Act
    admin.dropIndex(namespace, VIRTUAL_TABLE, columnName); // 通过虚拟表删除索引（实际在左源表上删除）

    // Assert
    TableMetadata leftSourceTableMetadataAfter = // 获取左源表删除索引后的元数据
        admin.getTableMetadata(namespace, LEFT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(leftSourceTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(leftSourceTableMetadataAfter.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列

    TableMetadata virtualTableMetadataAfter = // 获取虚拟表删除索引后的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataAfter.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列
  }

  @Test // 测试方法注解
  public void dropIndex_OnRightSourceTableColumn_ShouldDropIndexSuccessfully() throws Exception { // 测试删除右源表列上的索引
    // Arrange
    String columnName = "col6"; // col6 belongs to right source table
    admin.createIndex(namespace, VIRTUAL_TABLE, columnName, true); // 先创建索引

    TableMetadata rightSourceTableMetadataBefore = // 获取右源表删除索引前的元数据
        admin.getTableMetadata(namespace, RIGHT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(rightSourceTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(rightSourceTableMetadataBefore.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列

    TableMetadata virtualTableMetadataBefore = // 获取虚拟表删除索引前的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataBefore).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataBefore.getSecondaryIndexNames()).contains(columnName); // 验证索引列表包含该列

    // Act
    admin.dropIndex(namespace, VIRTUAL_TABLE, columnName); // 通过虚拟表删除索引（实际在右源表上删除）

    // Assert
    TableMetadata rightSourceTableMetadataAfter = // 获取右源表删除索引后的元数据
        admin.getTableMetadata(namespace, RIGHT_SOURCE_TABLE); // 调用获取表元数据方法
    assertThat(rightSourceTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(rightSourceTableMetadataAfter.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列

    TableMetadata virtualTableMetadataAfter = // 获取虚拟表删除索引后的元数据
        admin.getTableMetadata(namespace, VIRTUAL_TABLE); // 调用获取表元数据方法
    assertThat(virtualTableMetadataAfter).isNotNull(); // 验证元数据不为空
    assertThat(virtualTableMetadataAfter.getSecondaryIndexNames()).doesNotContain(columnName); // 验证索引列表不包含该列
  }

  @Test // 测试方法注解
  public void get_ForVirtualTable_ShouldGetProperly() throws Exception { // 测试通过虚拟表获取数据
    // Arrange
    storage.put( // 插入测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "aaa")) // 设置聚类键
            .intValue("col1", 100) // 设置col1值
            .textValue("col2", "data1") // 设置col2值
            .bigIntValue("col3", 1000L) // 设置col3值
            .floatValue("col4", 10.5f) // 设置col4值
            .booleanValue("col5", true) // 设置col5值
            .doubleValue("col6", 20.5) // 设置col6值
            .textValue("col7", "data2") // 设置col7值
            .intValue("col8", 200) // 设置col8值
            .booleanValue("col9", false) // 设置col9值
            .bigIntValue("col10", 2000L) // 设置col10值
            .build()); // 完成Put操作构建

    // Act
    Optional<Result> result = // 获取数据结果
        storage.get( // 执行Get操作
            Get.newBuilder() // 开始构建Get操作
                .namespace(namespace) // 设置命名空间
                .table(VIRTUAL_TABLE) // 设置虚拟表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .clusteringKey(Key.ofText("ck1", "aaa")) // 设置聚类键
                .build()); // 完成Get操作构建

    // Assert
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(result.get().getInt("pk1")).isEqualTo(1); // 验证pk1值
    assertThat(result.get().getText("pk2")).isEqualTo("1"); // 验证pk2值
    assertThat(result.get().getText("ck1")).isEqualTo("aaa"); // 验证ck1值
    assertThat(result.get().getInt("col1")).isEqualTo(100); // 验证col1值
    assertThat(result.get().getText("col2")).isEqualTo("data1"); // 验证col2值
    assertThat(result.get().getBigInt("col3")).isEqualTo(1000L); // 验证col3值
    assertThat(result.get().getFloat("col4")).isEqualTo(10.5f); // 验证col4值
    assertThat(result.get().getBoolean("col5")).isEqualTo(true); // 验证col5值
    assertThat(result.get().getDouble("col6")).isEqualTo(20.5); // 验证col6值
    assertThat(result.get().getText("col7")).isEqualTo("data2"); // 验证col7值
    assertThat(result.get().getInt("col8")).isEqualTo(200); // 验证col8值
    assertThat(result.get().getBoolean("col9")).isEqualTo(false); // 验证col9值
    assertThat(result.get().getBigInt("col10")).isEqualTo(2000L); // 验证col10值
  }

  @Test // 测试方法注解
  public void get_ForVirtualTable_WithProjection_ShouldGetOnlyProjectedColumns() throws Exception { // 测试通过虚拟表获取指定列的数据
    // Arrange
    storage.put( // 插入测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "aaa")) // 设置聚类键
            .intValue("col1", 100) // 设置col1值
            .textValue("col2", "data1") // 设置col2值
            .bigIntValue("col3", 1000L) // 设置col3值
            .floatValue("col4", 10.5f) // 设置col4值
            .booleanValue("col5", true) // 设置col5值
            .doubleValue("col6", 20.5) // 设置col6值
            .textValue("col7", "data2") // 设置col7值
            .intValue("col8", 200) // 设置col8值
            .booleanValue("col9", false) // 设置col9值
            .bigIntValue("col10", 2000L) // 设置col10值
            .build()); // 完成Put操作构建

    // Act - project only col1, col2 from left table and col6, col7 from right table
    Optional<Result> result = // 获取投影列的数据结果
        storage.get( // 执行Get操作
            Get.newBuilder() // 开始构建Get操作
                .namespace(namespace) // 设置命名空间
                .table(VIRTUAL_TABLE) // 设置虚拟表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .clusteringKey(Key.ofText("ck1", "aaa")) // 设置聚类键
                .projections("col1", "col2", "col6", "col7") // 设置投影列（只返回这些列）
                .build()); // 完成Get操作构建

    // Assert
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(result.get().getContainedColumnNames()).containsOnly("col1", "col2", "col6", "col7"); // 验证只包含投影的列
    assertThat(result.get().getInt("col1")).isEqualTo(100); // 验证col1值
    assertThat(result.get().getText("col2")).isEqualTo("data1"); // 验证col2值
    assertThat(result.get().getDouble("col6")).isEqualTo(20.5); // 验证col6值
    assertThat(result.get().getText("col7")).isEqualTo("data2"); // 验证col7值
  }

  @Test // 测试方法注解
  public void scan_ForVirtualTable_ShouldScanProperly() throws Exception { // 测试通过虚拟表扫描数据
    // Arrange
    storage.put( // 插入第一条测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "aaa")) // 设置聚类键
            .intValue("col1", 100) // 设置col1值
            .textValue("col2", "data1") // 设置col2值
            .bigIntValue("col3", 1000L) // 设置col3值
            .floatValue("col4", 10.5f) // 设置col4值
            .booleanValue("col5", true) // 设置col5值
            .doubleValue("col6", 20.5) // 设置col6值
            .textValue("col7", "data2") // 设置col7值
            .intValue("col8", 200) // 设置col8值
            .booleanValue("col9", false) // 设置col9值
            .bigIntValue("col10", 2000L) // 设置col10值
            .build()); // 完成Put操作构建
    storage.put( // 插入第二条测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "bbb")) // 设置聚类键
            .intValue("col1", 101) // 设置col1值
            .textValue("col2", "data3") // 设置col2值
            .bigIntValue("col3", 1001L) // 设置col3值
            .floatValue("col4", 11.5f) // 设置col4值
            .booleanValue("col5", false) // 设置col5值
            .doubleValue("col6", 21.5) // 设置col6值
            .textValue("col7", "data4") // 设置col7值
            .intValue("col8", 201) // 设置col8值
            .booleanValue("col9", true) // 设置col9值
            .bigIntValue("col10", 2001L) // 设置col10值
            .build()); // 完成Put操作构建
    storage.put( // 插入第三条测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "ccc")) // 设置聚类键
            .intValue("col1", 102) // 设置col1值
            .textValue("col2", "data5") // 设置col2值
            .bigIntValue("col3", 1002L) // 设置col3值
            .floatValue("col4", 12.5f) // 设置col4值
            .booleanValue("col5", true) // 设置col5值
            .doubleValue("col6", 22.5) // 设置col6值
            .textValue("col7", "data6") // 设置col7值
            .intValue("col8", 202) // 设置col8值
            .booleanValue("col9", false) // 设置col9值
            .bigIntValue("col10", 2002L) // 设置col10值
            .build()); // 完成Put操作构建

    // Act
    Scanner scanner = // 执行扫描操作
        storage.scan( // 执行Scan操作
            Scan.newBuilder() // 开始构建Scan操作
                .namespace(namespace) // 设置命名空间
                .table(VIRTUAL_TABLE) // 设置虚拟表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .build()); // 完成Scan操作构建
    List<Result> results = scanner.all(); // 获取所有扫描结果
    scanner.close(); // 关闭扫描器

    // Assert
    assertThat(results).hasSize(3); // 验证返回3条记录
    // First record
    assertThat(results.get(0).getInt("pk1")).isEqualTo(1); // 验证第一条记录的pk1值
    assertThat(results.get(0).getText("pk2")).isEqualTo("1"); // 验证第一条记录的pk2值
    assertThat(results.get(0).getText("ck1")).isEqualTo("aaa"); // 验证第一条记录的ck1值
    assertThat(results.get(0).getInt("col1")).isEqualTo(100); // 验证第一条记录的col1值
    assertThat(results.get(0).getText("col2")).isEqualTo("data1"); // 验证第一条记录的col2值
    assertThat(results.get(0).getBigInt("col3")).isEqualTo(1000L); // 验证第一条记录的col3值
    assertThat(results.get(0).getFloat("col4")).isEqualTo(10.5f); // 验证第一条记录的col4值
    assertThat(results.get(0).getBoolean("col5")).isEqualTo(true); // 验证第一条记录的col5值
    assertThat(results.get(0).getDouble("col6")).isEqualTo(20.5); // 验证第一条记录的col6值
    assertThat(results.get(0).getText("col7")).isEqualTo("data2"); // 验证第一条记录的col7值
    assertThat(results.get(0).getInt("col8")).isEqualTo(200); // 验证第一条记录的col8值
    assertThat(results.get(0).getBoolean("col9")).isEqualTo(false); // 验证第一条记录的col9值
    assertThat(results.get(0).getBigInt("col10")).isEqualTo(2000L); // 验证第一条记录的col10值
    // Second record
    assertThat(results.get(1).getInt("pk1")).isEqualTo(1); // 验证第二条记录的pk1值
    assertThat(results.get(1).getText("pk2")).isEqualTo("1"); // 验证第二条记录的pk2值
    assertThat(results.get(1).getText("ck1")).isEqualTo("bbb"); // 验证第二条记录的ck1值
    assertThat(results.get(1).getInt("col1")).isEqualTo(101); // 验证第二条记录的col1值
    assertThat(results.get(1).getText("col2")).isEqualTo("data3"); // 验证第二条记录的col2值
    assertThat(results.get(1).getBigInt("col3")).isEqualTo(1001L); // 验证第二条记录的col3值
    assertThat(results.get(1).getFloat("col4")).isEqualTo(11.5f); // 验证第二条记录的col4值
    assertThat(results.get(1).getBoolean("col5")).isEqualTo(false); // 验证第二条记录的col5值
    assertThat(results.get(1).getDouble("col6")).isEqualTo(21.5); // 验证第二条记录的col6值
    assertThat(results.get(1).getText("col7")).isEqualTo("data4"); // 验证第二条记录的col7值
    assertThat(results.get(1).getInt("col8")).isEqualTo(201); // 验证第二条记录的col8值
    assertThat(results.get(1).getBoolean("col9")).isEqualTo(true); // 验证第二条记录的col9值
    assertThat(results.get(1).getBigInt("col10")).isEqualTo(2001L); // 验证第二条记录的col10值
    // Third record
    assertThat(results.get(2).getInt("pk1")).isEqualTo(1); // 验证第三条记录的pk1值
    assertThat(results.get(2).getText("pk2")).isEqualTo("1"); // 验证第三条记录的pk2值
    assertThat(results.get(2).getText("ck1")).isEqualTo("ccc"); // 验证第三条记录的ck1值
    assertThat(results.get(2).getInt("col1")).isEqualTo(102); // 验证第三条记录的col1值
    assertThat(results.get(2).getText("col2")).isEqualTo("data5"); // 验证第三条记录的col2值
    assertThat(results.get(2).getBigInt("col3")).isEqualTo(1002L); // 验证第三条记录的col3值
    assertThat(results.get(2).getFloat("col4")).isEqualTo(12.5f); // 验证第三条记录的col4值
    assertThat(results.get(2).getBoolean("col5")).isEqualTo(true); // 验证第三条记录的col5值
    assertThat(results.get(2).getDouble("col6")).isEqualTo(22.5); // 验证第三条记录的col6值
    assertThat(results.get(2).getText("col7")).isEqualTo("data6"); // 验证第三条记录的col7值
    assertThat(results.get(2).getInt("col8")).isEqualTo(202); // 验证第三条记录的col8值
    assertThat(results.get(2).getBoolean("col9")).isEqualTo(false); // 验证第三条记录的col9值
    assertThat(results.get(2).getBigInt("col10")).isEqualTo(2002L); // 验证第三条记录的col10值
  }

  @Test // 测试方法注解
  public void scan_ForVirtualTable_WithProjection_ShouldScanOnlyProjectedColumns() // 测试通过虚拟表扫描指定列的数据
      throws Exception { // 方法签名
    // Arrange
    storage.put( // 插入第一条测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "aaa")) // 设置聚类键
            .intValue("col1", 100) // 设置col1值
            .textValue("col2", "data1") // 设置col2值
            .bigIntValue("col3", 1000L) // 设置col3值
            .floatValue("col4", 10.5f) // 设置col4值
            .booleanValue("col5", true) // 设置col5值
            .doubleValue("col6", 20.5) // 设置col6值
            .textValue("col7", "data2") // 设置col7值
            .intValue("col8", 200) // 设置col8值
            .booleanValue("col9", false) // 设置col9值
            .bigIntValue("col10", 2000L) // 设置col10值
            .build()); // 完成Put操作构建
    storage.put( // 插入第二条测试数据
        Put.newBuilder() // 开始构建Put操作
            .namespace(namespace) // 设置命名空间
            .table(VIRTUAL_TABLE) // 设置虚拟表名
            .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
            .clusteringKey(Key.ofText("ck1", "bbb")) // 设置聚类键
            .intValue("col1", 101) // 设置col1值
            .textValue("col2", "data3") // 设置col2值
            .bigIntValue("col3", 1001L) // 设置col3值
            .floatValue("col4", 11.5f) // 设置col4值
            .booleanValue("col5", false) // 设置col5值
            .doubleValue("col6", 21.5) // 设置col6值
            .textValue("col7", "data4") // 设置col7值
            .intValue("col8", 201) // 设置col8值
            .booleanValue("col9", true) // 设置col9值
            .bigIntValue("col10", 2001L) // 设置col10值
            .build()); // 完成Put操作构建

    // Act - project only col1, col5 from left table and col8, col9 from right table
    Scanner scanner = // 执行扫描操作
        storage.scan( // 执行Scan操作
            Scan.newBuilder() // 开始构建Scan操作
                .namespace(namespace) // 设置命名空间
                .table(VIRTUAL_TABLE) // 设置虚拟表名
                .partitionKey(Key.of("pk1", 1, "pk2", "1")) // 设置分区键
                .projections("col1", "col5", "col8", "col9") // 设置投影列（只返回这些列）
                .build()); // 完成Scan操作构建
    List<Result> results = scanner.all(); // 获取所有扫描结果
    scanner.close(); // 关闭扫描器

    // Assert
    assertThat(results).hasSize(2); // 验证返回2条记录
    // First record
    assertThat(results.get(0).getContainedColumnNames()) // 验证第一条记录只包含投影的列
        .containsOnly("col1", "col5", "col8", "col9"); // 验证列名集合
    assertThat(results.get(0).getInt("col1")).isEqualTo(100); // 验证第一条记录的col1值
    assertThat(results.get(0).getBoolean("col5")).isEqualTo(true); // 验证第一条记录的col5值
    assertThat(results.get(0).getInt("col8")).isEqualTo(200); // 验证第一条记录的col8值
    assertThat(results.get(0).getBoolean("col9")).isEqualTo(false); // 验证第一条记录的col9值
    // Second record
    assertThat(results.get(1).getContainedColumnNames())
        .containsOnly("col1", "col5", "col8", "col9");
    assertThat(results.get(1).getInt("col1")).isEqualTo(101);
    assertThat(results.get(1).getBoolean("col5")).isEqualTo(false);
    assertThat(results.get(1).getInt("col8")).isEqualTo(201);
    assertThat(results.get(1).getBoolean("col9")).isEqualTo(true);
  }

  @Test
  public void put_ForVirtualTable_ShouldStoreProperly() throws Exception {
    // Arrange
    Put put =
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build();

    // Act
    storage.put(put);

    // Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isPresent();
    assertThat(result.get().getInt("pk1")).isEqualTo(1);
    assertThat(result.get().getText("pk2")).isEqualTo("1");
    assertThat(result.get().getText("ck1")).isEqualTo("aaa");
    assertThat(result.get().getInt("col1")).isEqualTo(100);
    assertThat(result.get().getText("col2")).isEqualTo("data1");
    assertThat(result.get().getBigInt("col3")).isEqualTo(1000L);
    assertThat(result.get().getFloat("col4")).isEqualTo(10.5f);
    assertThat(result.get().getBoolean("col5")).isEqualTo(true);
    assertThat(result.get().getDouble("col6")).isEqualTo(20.5);
    assertThat(result.get().getText("col7")).isEqualTo("data2");
    assertThat(result.get().getInt("col8")).isEqualTo(200);
    assertThat(result.get().getBoolean("col9")).isEqualTo(false);
    assertThat(result.get().getBigInt("col10")).isEqualTo(2000L);
  }

  @Test
  public void delete_ForVirtualTable_ShouldDeleteProperly() throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act
    storage.delete(
        Delete.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .build());

    // Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isEmpty();
  }

  @Test
  public void mutate_ForVirtualTable_ShouldMutateProperly() throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act
    storage.mutate(
        Arrays.asList(
            Put.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 2, "pk2", "2"))
                .clusteringKey(Key.ofText("ck1", "bbb"))
                .intValue("col1", 101)
                .textValue("col2", "data3")
                .bigIntValue("col3", 1001L)
                .floatValue("col4", 11.5f)
                .booleanValue("col5", false)
                .doubleValue("col6", 21.5)
                .textValue("col7", "data4")
                .intValue("col8", 201)
                .booleanValue("col9", true)
                .bigIntValue("col10", 2001L)
                .build(),
            Delete.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build()));

    // Assert
    Optional<Result> result1 =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 2, "pk2", "2"))
                .clusteringKey(Key.ofText("ck1", "bbb"))
                .build());
    assertThat(result1).isPresent();
    assertThat(result1.get().getInt("pk1")).isEqualTo(2);
    assertThat(result1.get().getText("pk2")).isEqualTo("2");
    assertThat(result1.get().getText("ck1")).isEqualTo("bbb");
    assertThat(result1.get().getInt("col1")).isEqualTo(101);
    assertThat(result1.get().getText("col2")).isEqualTo("data3");
    assertThat(result1.get().getBigInt("col3")).isEqualTo(1001L);
    assertThat(result1.get().getFloat("col4")).isEqualTo(11.5f);
    assertThat(result1.get().getBoolean("col5")).isEqualTo(false);
    assertThat(result1.get().getDouble("col6")).isEqualTo(21.5);
    assertThat(result1.get().getText("col7")).isEqualTo("data4");
    assertThat(result1.get().getInt("col8")).isEqualTo(201);
    assertThat(result1.get().getBoolean("col9")).isEqualTo(true);
    assertThat(result1.get().getBigInt("col10")).isEqualTo(2001L);

    Optional<Result> result2 =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result2).isEmpty();
  }

  @Test
  public void putIfExists_ForVirtualTable_ShouldUpdateProperly() throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 111)
            .textValue("col2", "updated1")
            .bigIntValue("col3", 1111L)
            .floatValue("col4", 11.5f)
            .booleanValue("col5", false)
            .doubleValue("col6", 21.5)
            .textValue("col7", "updated2")
            .intValue("col8", 211)
            .booleanValue("col9", true)
            .bigIntValue("col10", 2111L)
            .condition(ConditionBuilder.putIfExists())
            .build());

    // Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isPresent();
    assertThat(result.get().getInt("col1")).isEqualTo(111);
    assertThat(result.get().getText("col2")).isEqualTo("updated1");
    assertThat(result.get().getBigInt("col3")).isEqualTo(1111L);
    assertThat(result.get().getFloat("col4")).isEqualTo(11.5f);
    assertThat(result.get().getBoolean("col5")).isEqualTo(false);
    assertThat(result.get().getDouble("col6")).isEqualTo(21.5);
    assertThat(result.get().getText("col7")).isEqualTo("updated2");
    assertThat(result.get().getInt("col8")).isEqualTo(211);
    assertThat(result.get().getBoolean("col9")).isEqualTo(true);
    assertThat(result.get().getBigInt("col10")).isEqualTo(2111L);
  }

  @Test
  public void putIfNotExists_ForVirtualTable_ShouldInsertProperly() throws Exception {
    // Arrange - no existing data

    // Act
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .condition(ConditionBuilder.putIfNotExists())
            .build());

    // Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isPresent();
    assertThat(result.get().getInt("col1")).isEqualTo(100);
    assertThat(result.get().getText("col2")).isEqualTo("data1");
    assertThat(result.get().getBigInt("col3")).isEqualTo(1000L);
    assertThat(result.get().getFloat("col4")).isEqualTo(10.5f);
    assertThat(result.get().getBoolean("col5")).isEqualTo(true);
    assertThat(result.get().getDouble("col6")).isEqualTo(20.5);
    assertThat(result.get().getText("col7")).isEqualTo("data2");
    assertThat(result.get().getInt("col8")).isEqualTo(200);
    assertThat(result.get().getBoolean("col9")).isEqualTo(false);
    assertThat(result.get().getBigInt("col10")).isEqualTo(2000L);
  }

  @Test
  public void putIf_ForVirtualTable_ShouldUpdateConditionally() throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 111)
            .textValue("col2", "updated1")
            .bigIntValue("col3", 1111L)
            .floatValue("col4", 11.5f)
            .booleanValue("col5", false)
            .doubleValue("col6", 21.5)
            .textValue("col7", "updated2")
            .intValue("col8", 211)
            .booleanValue("col9", true)
            .bigIntValue("col10", 2111L)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column("col1").isEqualToInt(100))
                    .and(ConditionBuilder.column("col5").isEqualToBoolean(true))
                    .build())
            .build());

    // Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isPresent();
    assertThat(result.get().getInt("col1")).isEqualTo(111);
    assertThat(result.get().getText("col2")).isEqualTo("updated1");
    assertThat(result.get().getBigInt("col3")).isEqualTo(1111L);
    assertThat(result.get().getFloat("col4")).isEqualTo(11.5f);
    assertThat(result.get().getBoolean("col5")).isEqualTo(false);
    assertThat(result.get().getDouble("col6")).isEqualTo(21.5);
    assertThat(result.get().getText("col7")).isEqualTo("updated2");
    assertThat(result.get().getInt("col8")).isEqualTo(211);
    assertThat(result.get().getBoolean("col9")).isEqualTo(true);
    assertThat(result.get().getBigInt("col10")).isEqualTo(2111L);
  }

  @Test
  public void putIfExists_ForVirtualTable_WhenRecordDoesNotExist_ShouldThrowNoMutationException()
      throws Exception {
    // Arrange - no existing data

    // Act Assert
    assertThatThrownBy(
            () ->
                storage.put(
                    Put.newBuilder()
                        .namespace(namespace)
                        .table(VIRTUAL_TABLE)
                        .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                        .clusteringKey(Key.ofText("ck1", "aaa"))
                        .intValue("col1", 100)
                        .textValue("col2", "data1")
                        .bigIntValue("col3", 1000L)
                        .floatValue("col4", 10.5f)
                        .booleanValue("col5", true)
                        .doubleValue("col6", 20.5)
                        .textValue("col7", "data2")
                        .intValue("col8", 200)
                        .booleanValue("col9", false)
                        .bigIntValue("col10", 2000L)
                        .condition(ConditionBuilder.putIfExists())
                        .build()))
        .isInstanceOf(NoMutationException.class);

    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isEmpty();
  }

  @Test
  public void putIfNotExists_ForVirtualTable_WhenRecordExists_ShouldThrowNoMutationException()
      throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act Assert
    assertThatThrownBy(
            () ->
                storage.put(
                    Put.newBuilder()
                        .namespace(namespace)
                        .table(VIRTUAL_TABLE)
                        .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                        .clusteringKey(Key.ofText("ck1", "aaa"))
                        .intValue("col1", 111)
                        .textValue("col2", "updated1")
                        .bigIntValue("col3", 1111L)
                        .floatValue("col4", 11.5f)
                        .booleanValue("col5", false)
                        .doubleValue("col6", 21.5)
                        .textValue("col7", "updated2")
                        .intValue("col8", 211)
                        .booleanValue("col9", true)
                        .bigIntValue("col10", 2111L)
                        .condition(ConditionBuilder.putIfNotExists())
                        .build()))
        .isInstanceOf(NoMutationException.class);

    // Verify original data remains unchanged
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isPresent();
    assertThat(result.get().getInt("col1")).isEqualTo(100);
    assertThat(result.get().getText("col2")).isEqualTo("data1");
  }

  @Test
  public void putIf_ForVirtualTable_WhenConditionNotMet_ShouldThrowNoMutationException()
      throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act Assert - condition col1 == 999 should fail
    assertThatThrownBy(
            () ->
                storage.put(
                    Put.newBuilder()
                        .namespace(namespace)
                        .table(VIRTUAL_TABLE)
                        .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                        .clusteringKey(Key.ofText("ck1", "aaa"))
                        .intValue("col1", 111)
                        .textValue("col2", "updated1")
                        .bigIntValue("col3", 1111L)
                        .floatValue("col4", 11.5f)
                        .booleanValue("col5", false)
                        .doubleValue("col6", 21.5)
                        .textValue("col7", "updated2")
                        .intValue("col8", 211)
                        .booleanValue("col9", true)
                        .bigIntValue("col10", 2111L)
                        .condition(
                            ConditionBuilder.putIf(
                                    ConditionBuilder.column("col1").isEqualToInt(999))
                                .build())
                        .build()))
        .isInstanceOf(NoMutationException.class);

    // Verify original data remains unchanged
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isPresent();
    assertThat(result.get().getInt("col1")).isEqualTo(100);
    assertThat(result.get().getText("col2")).isEqualTo("data1");
  }

  @Test
  public void deleteIfExists_ForVirtualTable_ShouldDeleteProperly() throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act
    storage.delete(
        Delete.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .condition(ConditionBuilder.deleteIfExists())
            .build());

    // Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isEmpty();
  }

  @Test
  public void deleteIf_ForVirtualTable_ShouldDeleteConditionally() throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act
    storage.delete(
        Delete.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .condition(
                ConditionBuilder.deleteIf(ConditionBuilder.column("col1").isEqualToInt(100))
                    .and(ConditionBuilder.column("col5").isEqualToBoolean(true))
                    .build())
            .build());

    // Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isEmpty();
  }

  @Test
  public void deleteIfExists_ForVirtualTable_WhenRecordDoesNotExist_ShouldThrowNoMutationException()
      throws Exception {
    // Arrange - no existing data

    // Act Assert
    assertThatThrownBy(
            () ->
                storage.delete(
                    Delete.newBuilder()
                        .namespace(namespace)
                        .table(VIRTUAL_TABLE)
                        .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                        .clusteringKey(Key.ofText("ck1", "aaa"))
                        .condition(ConditionBuilder.deleteIfExists())
                        .build()))
        .isInstanceOf(NoMutationException.class);

    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isEmpty();
  }

  @Test
  public void deleteIf_ForVirtualTable_WhenConditionNotMet_ShouldThrowNoMutationException()
      throws Exception {
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(VIRTUAL_TABLE)
            .partitionKey(Key.of("pk1", 1, "pk2", "1"))
            .clusteringKey(Key.ofText("ck1", "aaa"))
            .intValue("col1", 100)
            .textValue("col2", "data1")
            .bigIntValue("col3", 1000L)
            .floatValue("col4", 10.5f)
            .booleanValue("col5", true)
            .doubleValue("col6", 20.5)
            .textValue("col7", "data2")
            .intValue("col8", 200)
            .booleanValue("col9", false)
            .bigIntValue("col10", 2000L)
            .build());

    // Act Assert - condition col1 == 999 should fail
    assertThatThrownBy(
            () ->
                storage.delete(
                    Delete.newBuilder()
                        .namespace(namespace)
                        .table(VIRTUAL_TABLE)
                        .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                        .clusteringKey(Key.ofText("ck1", "aaa"))
                        .condition(
                            ConditionBuilder.deleteIf(
                                    ConditionBuilder.column("col1").isEqualToInt(999))
                                .build())
                        .build()))
        .isInstanceOf(NoMutationException.class);

    // Verify original data remains unchanged
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(VIRTUAL_TABLE)
                .partitionKey(Key.of("pk1", 1, "pk2", "1"))
                .clusteringKey(Key.ofText("ck1", "aaa"))
                .build());
    assertThat(result).isPresent();
    assertThat(result.get().getInt("col1")).isEqualTo(100);
  }
}
