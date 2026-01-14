package com.scalar.db.common; // 包声明，CommonDistributedStorageAdminTest类的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ异常断言，用于验证异常抛出
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map，用于创建不可变的键值对集合
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口，用于管理命名空间和表
import com.scalar.db.api.Scan.Ordering.Order; // 导入扫描排序枚举，用于定义排序顺序
import com.scalar.db.api.StorageInfo; // 导入存储信息类，用于获取存储配置信息
import com.scalar.db.api.TableMetadata; // 导入表元数据类，用于描述表的结构
import com.scalar.db.api.VirtualTableInfo; // 导入虚拟表信息类，用于描述虚拟表的配置
import com.scalar.db.api.VirtualTableJoinType; // 导入虚拟表连接类型枚举，用于定义连接方式
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于读取数据库配置信息
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作异常
import com.scalar.db.io.DataType; // 导入数据类型枚举，用于定义列的数据类型
import java.util.Arrays; // 导入Java数组工具类，用于数组操作
import java.util.Collections; // 导入Java集合工具类，用于创建不可变集合
import java.util.HashSet; // 导入Java HashSet集合类，用于存储唯一元素
import java.util.Map; // 导入Java Map接口，用于键值对映射
import java.util.Optional; // 导入Java Optional类，用于可能为空的值包装
import java.util.Set; // 导入Java Set接口，用于存储不重复的元素集合
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解处理器，用于初始化Mock注解

public class CommonDistributedStorageAdminTest { // 测试类：CommonDistributedStorageAdmin的单元测试类，用于测试通用分布式存储管理器的功能

  private static final String SYSTEM_NAMESPACE = "scalardb"; // 定义系统命名空间常量，ScalarDB内部使用的系统命名空间名称

  @Mock private DistributedStorageAdmin admin; // 使用Mock注解创建DistributedStorageAdmin模拟对象，用于测试时模拟底层存储管理器
  @Mock private DatabaseConfig databaseConfig; // 使用Mock注解创建DatabaseConfig模拟对象，用于测试时模拟数据库配置

  private CommonDistributedStorageAdmin commonDistributedStorageAdmin; // 声明被测试的CommonDistributedStorageAdmin实例变量

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行
  public void setUp() throws Exception { // 测试初始化方法，用于设置测试环境和初始化模拟对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建@Mock注解标记的模拟对象

    // Arrange // 测试准备阶段注释
    when(databaseConfig.getSystemNamespaceName()).thenReturn(SYSTEM_NAMESPACE); // 设置模拟配置返回系统命名空间名称
    commonDistributedStorageAdmin = new CommonDistributedStorageAdmin(admin, databaseConfig); // 创建被测试的CommonDistributedStorageAdmin实例，传入模拟的admin和databaseConfig
  }

  @Test // JUnit5注解，标记测试方法
  public void createNamespace_SystemNamespaceNameGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证尝试创建系统命名空间时抛出IllegalArgumentException异常
    // Arrange // 测试准备阶段注释

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy(() -> commonDistributedStorageAdmin.createNamespace(SYSTEM_NAMESPACE)) // 使用AssertJ验证调用createNamespace方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  @Test // JUnit5注解，标记测试方法
  public void dropNamespace_SystemNamespaceNameGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证尝试删除系统命名空间时抛出IllegalArgumentException异常
    // Arrange // 测试准备阶段注释

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy(() -> commonDistributedStorageAdmin.dropNamespace(SYSTEM_NAMESPACE)) // 使用AssertJ验证调用dropNamespace方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  @Test // JUnit5注解，标记测试方法
  public void createTable_ShouldCallAdminProperly() throws ExecutionException { // 测试方法：验证createTable方法正确调用底层admin
    // Arrange // 测试准备阶段注释
    String namespaceName = "ns"; // 定义测试用的命名空间名称
    String tableName = "tbl"; // 定义测试用的表名称
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据模拟对象
    Map<String, String> options = ImmutableMap.of("name", "value"); // 创建包含表选项的不可变Map

    when(admin.namespaceExists(namespaceName)).thenReturn(true); // 设置模拟admin返回命名空间存在
    when(admin.tableExists(namespaceName, tableName)).thenReturn(true); // 设置模拟admin返回表存在

    // Act // 测试执行阶段注释
    commonDistributedStorageAdmin.createTable(namespaceName, tableName, tableMetadata, options); // 调用被测试的createTable方法创建表

    // Assert // 测试断言阶段注释
    verify(admin).createTable(namespaceName, tableName, tableMetadata, options); // 验证底层admin的createTable方法被正确调用且参数匹配
  }

  @Test // JUnit5注解，标记测试方法
  public void
      createTable_TableMetadataWithEncryptedColumns_ShouldThrowUnsupportedOperationException() // 测试方法：验证使用加密列创建表时抛出UnsupportedOperationException异常
          throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespaceName = "ns"; // 定义测试用的命名空间名称
    String tableName = "tbl"; // 定义测试用的表名称

    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据模拟对象
    when(tableMetadata.getEncryptedColumnNames()).thenReturn(Collections.singleton("col")); // 设置模拟表元数据返回加密列名称集合

    Map<String, String> options = ImmutableMap.of("name", "value"); // 创建包含表选项的不可变Map

    when(admin.namespaceExists(namespaceName)).thenReturn(true); // 设置模拟admin返回命名空间存在
    when(admin.tableExists(namespaceName, tableName)).thenReturn(true); // 设置模拟admin返回表存在

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy( // 使用AssertJ验证调用createTable方法时抛出异常
            () ->
                commonDistributedStorageAdmin.createTable(
                    namespaceName, tableName, tableMetadata, options)) // 调用被测试的createTable方法
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
  }

  @Test // JUnit5注解，标记测试方法
  public void namespaceExists_SystemNamespaceNameGiven_ShouldReturnTrue() // 测试方法：验证检查系统命名空间是否存在时返回true
      throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释

    // Act // 测试执行阶段注释
    boolean actual = commonDistributedStorageAdmin.namespaceExists(SYSTEM_NAMESPACE); // 调用namespaceExists方法检查系统命名空间是否存在

    // Assert // 测试断言阶段注释
    assertThat(actual).isTrue(); // 断言返回值为true
  }

  @Test // JUnit5注解，标记测试方法
  public void getNamespaceNames_ShouldReturnListWithSystemNamespaceName() // 测试方法：验证获取命名空间名称列表时包含系统命名空间
      throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    when(admin.getNamespaceNames()).thenReturn(Collections.emptySet()); // 设置模拟admin返回空的命名空间集合

    // Act // 测试执行阶段注释
    Set<String> actual = commonDistributedStorageAdmin.getNamespaceNames(); // 调用getNamespaceNames方法获取命名空间名称集合

    // Assert // 测试断言阶段注释
    assertThat(actual).containsExactly(SYSTEM_NAMESPACE); // 断言返回的集合只包含系统命名空间名称
  }

  @Test // JUnit5注解，标记测试方法
  public void repairTable_ShouldCallAdminProperly() throws ExecutionException { // 测试方法：验证repairTable方法正确调用底层admin
    // Arrange // 测试准备阶段注释
    String namespaceName = "ns"; // 定义测试用的命名空间名称
    String tableName = "tbl"; // 定义测试用的表名称

    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据模拟对象
    Map<String, String> options = ImmutableMap.of("name", "value"); // 创建包含表选项的不可变Map

    // Act // 测试执行阶段注释
    commonDistributedStorageAdmin.repairTable(namespaceName, tableName, tableMetadata, options); // 调用被测试的repairTable方法修复表

    // Assert // 测试断言阶段注释
    verify(admin).repairTable(namespaceName, tableName, tableMetadata, options); // 验证底层admin的repairTable方法被正确调用且参数匹配
  }

  @Test // JUnit5注解，标记测试方法
  public void
      repairTable_TableMetadataWithEncryptedColumns_ShouldThrowUnsupportedOperationException() { // 测试方法：验证使用加密列修复表时抛出UnsupportedOperationException异常
    // Arrange // 测试准备阶段注释
    String namespaceName = "ns"; // 定义测试用的命名空间名称
    String tableName = "tbl"; // 定义测试用的表名称

    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据模拟对象
    when(tableMetadata.getEncryptedColumnNames()).thenReturn(Collections.singleton("col")); // 设置模拟表元数据返回加密列名称集合

    Map<String, String> options = ImmutableMap.of("name", "value"); // 创建包含表选项的不可变Map

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy( // 使用AssertJ验证调用repairTable方法时抛出异常
            () ->
                commonDistributedStorageAdmin.repairTable(
                    namespaceName, tableName, tableMetadata, options)) // 调用被测试的repairTable方法
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出的异常类型为UnsupportedOperationException
  }

  @Test // JUnit5注解，标记测试方法
  public void createVirtualTable_ProperArgumentsGiven_ShouldCallAdminProperly() // 测试方法：验证使用正确参数创建虚拟表时正确调用底层admin
      throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "vtable"; // 定义测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 定义左源表的命名空间名称
    String leftSourceTable = "left_table"; // 定义左源表的表名称
    String rightSourceNamespace = "ns"; // 定义右源表的命名空间名称
    String rightSourceTable = "right_table"; // 定义右源表的表名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 定义连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项Map

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建存储信息模拟对象
    when(storageInfo.getStorageName()).thenReturn("test-storage"); // 设置模拟存储信息返回存储名称
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟存储信息返回原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.NAMESPACE); // 返回命名空间级别的原子性单位
    when(admin.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfo); // 设置模拟admin返回存储信息
    when(admin.namespaceExists(namespace)).thenReturn(true); // 设置模拟admin返回命名空间存在

    // Mock getNamespaceTableNames for tableExists() to work // 注释说明：模拟getNamespaceTableNames方法以使tableExists方法正常工作
    // All tables (namespace, leftSourceNamespace, rightSourceNamespace) are in "ns" // 注释说明：所有表都在"ns"命名空间中
    // Return source tables that exist, but not the target table // 注释说明：返回存在的源表，但不返回目标表
    when(admin.getNamespaceTableNames("ns")) // 设置模拟admin返回命名空间中的表名集合
        .thenReturn(new HashSet<>(Arrays.asList(leftSourceTable, rightSourceTable))); // 返回包含左源表和右源表的集合

    TableMetadata leftTableMetadata = // 创建左源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addClusteringKey("ck1", Order.ASC) // 添加聚类键ck1，设置为升序
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，数据类型为TEXT
            .addColumn("col1", DataType.INT) // 添加col1列，数据类型为INT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(leftSourceNamespace, leftSourceTable)) // 设置模拟admin返回左源表的元数据
        .thenReturn(leftTableMetadata); // 返回左源表元数据

    TableMetadata rightTableMetadata = // 创建右源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addClusteringKey("ck1", Order.ASC) // 添加聚类键ck1，设置为升序
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("ck1", DataType.TEXT) // 添加ck1列，数据类型为TEXT
            .addColumn("col2", DataType.TEXT) // 添加col2列，数据类型为TEXT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(rightSourceNamespace, rightSourceTable)) // 设置模拟admin返回右源表的元数据
        .thenReturn(rightTableMetadata); // 返回右源表元数据

    when(admin.getVirtualTableInfo(leftSourceNamespace, leftSourceTable)) // 设置模拟admin返回左源表的虚拟表信息
        .thenReturn(Optional.empty()); // 返回空的Optional，表示不是虚拟表
    when(admin.getVirtualTableInfo(rightSourceNamespace, rightSourceTable)) // 设置模拟admin返回右源表的虚拟表信息
        .thenReturn(Optional.empty()); // 返回空的Optional，表示不是虚拟表

    // Act // 测试执行阶段注释
    commonDistributedStorageAdmin.createVirtualTable( // 调用被测试的createVirtualTable方法创建虚拟表
        namespace, // 传入命名空间名称
        table, // 传入虚拟表名称
        leftSourceNamespace, // 传入左源表命名空间
        leftSourceTable, // 传入左源表名称
        rightSourceNamespace, // 传入右源表命名空间
        rightSourceTable, // 传入右源表名称
        joinType, // 传入连接类型
        options); // 传入选项Map

    // Assert // 测试断言阶段注释
    verify(admin) // 验证底层admin的createVirtualTable方法被正确调用
        .createVirtualTable( // 验证createVirtualTable方法调用
            namespace, // 验证命名空间参数
            table, // 验证虚拟表名称参数
            leftSourceNamespace, // 验证左源表命名空间参数
            leftSourceTable, // 验证左源表名称参数
            rightSourceNamespace, // 验证右源表命名空间参数
            rightSourceTable, // 验证右源表名称参数
            joinType, // 验证连接类型参数
            options); // 验证选项参数
  }

  @Test // JUnit5注解，标记测试方法
  public void
      createVirtualTable_SourceTablesWithDifferentPartitionKeys_ShouldThrowIllegalArgumentException() // 测试方法：验证源表分区键不同时抛出IllegalArgumentException异常
          throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "vtable"; // 定义测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 定义左源表的命名空间名称
    String leftSourceTable = "left_table"; // 定义左源表的表名称
    String rightSourceNamespace = "ns"; // 定义右源表的命名空间名称
    String rightSourceTable = "right_table"; // 定义右源表的表名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 定义连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项Map

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建存储信息模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟存储信息返回原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.NAMESPACE); // 返回命名空间级别的原子性单位
    when(admin.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfo); // 设置模拟admin返回存储信息
    when(admin.namespaceExists(namespace)).thenReturn(true); // 设置模拟admin返回命名空间存在
    when(admin.tableExists(namespace, table)).thenReturn(false); // 设置模拟admin返回表不存在

    TableMetadata leftTableMetadata = // 创建左源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("col1", DataType.INT) // 添加col1列，数据类型为INT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(leftSourceNamespace, leftSourceTable)) // 设置模拟admin返回左源表的元数据
        .thenReturn(leftTableMetadata); // 返回左源表元数据

    TableMetadata rightTableMetadata = // 创建右源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk2") // 添加分区键pk2（与左源表不同）
            .addColumn("pk2", DataType.INT) // 添加pk2列，数据类型为INT
            .addColumn("col2", DataType.TEXT) // 添加col2列，数据类型为TEXT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(rightSourceNamespace, rightSourceTable)) // 设置模拟admin返回右源表的元数据
        .thenReturn(rightTableMetadata); // 返回右源表元数据

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy( // 使用AssertJ验证调用createVirtualTable方法时抛出异常
            () ->
                commonDistributedStorageAdmin.createVirtualTable( // 调用被测试的createVirtualTable方法
                    namespace, // 传入命名空间名称
                    table, // 传入虚拟表名称
                    leftSourceNamespace, // 传入左源表命名空间
                    leftSourceTable, // 传入左源表名称
                    rightSourceNamespace, // 传入右源表命名空间
                    rightSourceTable, // 传入右源表名称
                    joinType, // 传入连接类型
                    options)) // 传入选项Map
        .isInstanceOf(IllegalArgumentException.class) // 断言抛出的异常类型为IllegalArgumentException
        .hasMessageContaining("must have the same primary key"); // 断言异常消息包含"must have the same primary key"
  }

  @Test // JUnit5注解，标记测试方法
  public void
      createVirtualTable_SourceTablesWithDifferentPrimaryKeyTypes_ShouldThrowIllegalArgumentException() // 测试方法：验证源表主键类型不同时抛出IllegalArgumentException异常
          throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "vtable"; // 定义测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 定义左源表的命名空间名称
    String leftSourceTable = "left_table"; // 定义左源表的表名称
    String rightSourceNamespace = "ns"; // 定义右源表的命名空间名称
    String rightSourceTable = "right_table"; // 定义右源表的表名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 定义连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项Map

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建存储信息模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟存储信息返回原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.NAMESPACE); // 返回命名空间级别的原子性单位
    when(admin.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfo); // 设置模拟admin返回存储信息
    when(admin.namespaceExists(namespace)).thenReturn(true); // 设置模拟admin返回命名空间存在
    when(admin.tableExists(namespace, table)).thenReturn(false); // 设置模拟admin返回表不存在

    TableMetadata leftTableMetadata = // 创建左源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("col1", DataType.INT) // 添加col1列，数据类型为INT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(leftSourceNamespace, leftSourceTable)) // 设置模拟admin返回左源表的元数据
        .thenReturn(leftTableMetadata); // 返回左源表元数据

    TableMetadata rightTableMetadata = // 创建右源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1（名称相同但类型不同）
            .addColumn("pk1", DataType.TEXT) // 添加pk1列，数据类型为TEXT（与左源表INT类型不同）
            .addColumn("col2", DataType.TEXT) // 添加col2列，数据类型为TEXT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(rightSourceNamespace, rightSourceTable)) // 设置模拟admin返回右源表的元数据
        .thenReturn(rightTableMetadata); // 返回右源表元数据

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy( // 使用AssertJ验证调用createVirtualTable方法时抛出异常
            () ->
                commonDistributedStorageAdmin.createVirtualTable( // 调用被测试的createVirtualTable方法
                    namespace, // 传入命名空间名称
                    table, // 传入虚拟表名称
                    leftSourceNamespace, // 传入左源表命名空间
                    leftSourceTable, // 传入左源表名称
                    rightSourceNamespace, // 传入右源表命名空间
                    rightSourceTable, // 传入右源表名称
                    joinType, // 传入连接类型
                    options)) // 传入选项Map
        .isInstanceOf(IllegalArgumentException.class) // 断言抛出的异常类型为IllegalArgumentException
        .hasMessageContaining("must have the same data types for primary key column"); // 断言异常消息包含"must have the same data types for primary key column"
  }

  @Test // JUnit5注解，标记测试方法
  public void
      createVirtualTable_SourceTablesWithConflictingColumnNames_ShouldThrowIllegalArgumentException() // 测试方法：验证源表列名冲突时抛出IllegalArgumentException异常
          throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "vtable"; // 定义测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 定义左源表的命名空间名称
    String leftSourceTable = "left_table"; // 定义左源表的表名称
    String rightSourceNamespace = "ns"; // 定义右源表的命名空间名称
    String rightSourceTable = "right_table"; // 定义右源表的表名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 定义连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项Map

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建存储信息模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟存储信息返回原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.NAMESPACE); // 返回命名空间级别的原子性单位
    when(admin.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfo); // 设置模拟admin返回存储信息
    when(admin.namespaceExists(namespace)).thenReturn(true); // 设置模拟admin返回命名空间存在

    // Mock getNamespaceTableNames for tableExists() to work // 注释说明：模拟getNamespaceTableNames方法以使tableExists方法正常工作
    // All tables are in "ns" namespace // 注释说明：所有表都在"ns"命名空间中
    when(admin.getNamespaceTableNames("ns")) // 设置模拟admin返回命名空间中的表名集合
        .thenReturn(new HashSet<>(Arrays.asList(leftSourceTable, rightSourceTable))); // 返回包含左源表和右源表的集合

    TableMetadata leftTableMetadata = // 创建左源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("col1", DataType.INT) // 添加col1列，数据类型为INT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(leftSourceNamespace, leftSourceTable)) // 设置模拟admin返回左源表的元数据
        .thenReturn(leftTableMetadata); // 返回左源表元数据

    TableMetadata rightTableMetadata = // 创建右源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("col1", DataType.TEXT) // 添加col1列，数据类型为TEXT（与左源表列名相同但类型不同）
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(rightSourceNamespace, rightSourceTable)) // 设置模拟admin返回右源表的元数据
        .thenReturn(rightTableMetadata); // 返回右源表元数据

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy( // 使用AssertJ验证调用createVirtualTable方法时抛出异常
            () ->
                commonDistributedStorageAdmin.createVirtualTable( // 调用被测试的createVirtualTable方法
                    namespace, // 传入命名空间名称
                    table, // 传入虚拟表名称
                    leftSourceNamespace, // 传入左源表命名空间
                    leftSourceTable, // 传入左源表名称
                    rightSourceNamespace, // 传入右源表命名空间
                    rightSourceTable, // 传入右源表名称
                    joinType, // 传入连接类型
                    options)) // 传入选项Map
        .isInstanceOf(IllegalArgumentException.class) // 断言抛出的异常类型为IllegalArgumentException
        .hasMessageContaining("have conflicting non-key column names"); // 断言异常消息包含"have conflicting non-key column names"
  }

  @Test // JUnit5注解，标记测试方法
  public void createVirtualTable_VirtualTableUsedAsSource_ShouldThrowIllegalArgumentException() // 测试方法：验证使用虚拟表作为源表时抛出IllegalArgumentException异常
      throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "vtable"; // 定义测试用的虚拟表名称
    String leftSourceNamespace = "ns"; // 定义左源表的命名空间名称
    String leftSourceTable = "left_vtable"; // 定义左源表的表名称（虚拟表）
    String rightSourceNamespace = "ns"; // 定义右源表的命名空间名称
    String rightSourceTable = "right_table"; // 定义右源表的表名称
    VirtualTableJoinType joinType = VirtualTableJoinType.INNER; // 定义连接类型为内连接
    Map<String, String> options = Collections.emptyMap(); // 创建空的选项Map

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建存储信息模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟存储信息返回原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.NAMESPACE); // 返回命名空间级别的原子性单位
    when(admin.getStorageInfo(leftSourceNamespace)).thenReturn(storageInfo); // 设置模拟admin返回存储信息
    when(admin.namespaceExists(namespace)).thenReturn(true); // 设置模拟admin返回命名空间存在

    // Mock getNamespaceTableNames for tableExists() to work // 注释说明：模拟getNamespaceTableNames方法以使tableExists方法正常工作
    // All tables are in "ns" namespace // 注释说明：所有表都在"ns"命名空间中
    when(admin.getNamespaceTableNames("ns")) // 设置模拟admin返回命名空间中的表名集合
        .thenReturn(new HashSet<>(Arrays.asList(leftSourceTable, rightSourceTable))); // 返回包含左源表和右源表的集合

    TableMetadata leftTableMetadata = // 创建左源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("col1", DataType.INT) // 添加col1列，数据类型为INT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(leftSourceNamespace, leftSourceTable)) // 设置模拟admin返回左源表的元数据
        .thenReturn(leftTableMetadata); // 返回左源表元数据

    TableMetadata rightTableMetadata = // 创建右源表的元数据
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addPartitionKey("pk1") // 添加分区键pk1
            .addColumn("pk1", DataType.INT) // 添加pk1列，数据类型为INT
            .addColumn("col2", DataType.TEXT) // 添加col2列，数据类型为TEXT
            .build(); // 构建表元数据对象
    when(admin.getTableMetadata(rightSourceNamespace, rightSourceTable)) // 设置模拟admin返回右源表的元数据
        .thenReturn(rightTableMetadata); // 返回右源表元数据

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建虚拟表信息模拟对象
    when(admin.getVirtualTableInfo(leftSourceNamespace, leftSourceTable)) // 设置模拟admin返回左源表的虚拟表信息
        .thenReturn(Optional.of(virtualTableInfo)); // 返回包含虚拟表信息的Optional，表示左源表是虚拟表

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy( // 使用AssertJ验证调用createVirtualTable方法时抛出异常
            () ->
                commonDistributedStorageAdmin.createVirtualTable( // 调用被测试的createVirtualTable方法
                    namespace, // 传入命名空间名称
                    table, // 传入虚拟表名称
                    leftSourceNamespace, // 传入左源表命名空间
                    leftSourceTable, // 传入左源表名称
                    rightSourceNamespace, // 传入右源表命名空间
                    rightSourceTable, // 传入右源表名称
                    joinType, // 传入连接类型
                    options)) // 传入选项Map
        .isInstanceOf(IllegalArgumentException.class) // 断言抛出的异常类型为IllegalArgumentException
        .hasMessageContaining("Virtual tables cannot be used as source tables"); // 断言异常消息包含"Virtual tables cannot be used as source tables"
  }

  @Test // JUnit5注解，标记测试方法
  public void getVirtualTableInfo_ProperArgumentsGiven_ShouldCallAdminProperly() // 测试方法：验证使用正确参数获取虚拟表信息时正确调用底层admin
      throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "vtable"; // 定义测试用的虚拟表名称

    // Mock getNamespaceTableNames for tableExists() to work // 注释说明：模拟getNamespaceTableNames方法以使tableExists方法正常工作
    when(admin.getNamespaceTableNames(namespace)) // 设置模拟admin返回命名空间中的表名集合
        .thenReturn(new HashSet<>(Collections.singletonList(table))); // 返回包含虚拟表名称的集合

    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据模拟对象
    when(admin.getTableMetadata(namespace, table)).thenReturn(tableMetadata); // 设置模拟admin返回表元数据

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建虚拟表信息模拟对象
    when(admin.getVirtualTableInfo(namespace, table)).thenReturn(Optional.of(virtualTableInfo)); // 设置模拟admin返回虚拟表信息

    // Act // 测试执行阶段注释
    Optional<VirtualTableInfo> result = // 声明结果变量用于接收返回的虚拟表信息
        commonDistributedStorageAdmin.getVirtualTableInfo(namespace, table); // 调用被测试的getVirtualTableInfo方法获取虚拟表信息

    // Assert // 测试断言阶段注释
    assertThat(result).isPresent(); // 断言返回的Optional包含值
    assertThat(result.get()).isEqualTo(virtualTableInfo); // 断言返回的虚拟表信息与模拟对象相等
    verify(admin).getVirtualTableInfo(namespace, table); // 验证底层admin的getVirtualTableInfo方法被正确调用且参数匹配
  }

  @Test // JUnit5注解，标记测试方法
  public void getVirtualTableInfo_TableDoesNotExist_ShouldThrowIllegalArgumentException() // 测试方法：验证表不存在时获取虚拟表信息抛出IllegalArgumentException异常
      throws ExecutionException { // 声明可能抛出ExecutionException异常
    // Arrange // 测试准备阶段注释
    String namespace = "ns"; // 定义测试用的命名空间名称
    String table = "vtable"; // 定义测试用的虚拟表名称

    // Mock getNamespaceTableNames for tableExists() to return false // 注释说明：模拟getNamespaceTableNames方法以使tableExists返回false
    when(admin.getNamespaceTableNames(namespace)).thenReturn(Collections.emptySet()); // 设置模拟admin返回空的表名集合

    when(admin.getTableMetadata(namespace, table)).thenReturn(null); // 设置模拟admin返回null表示表不存在

    // Act Assert // 测试执行和断言阶段注释
    assertThatThrownBy(() -> commonDistributedStorageAdmin.getVirtualTableInfo(namespace, table)) // 使用AssertJ验证调用getVirtualTableInfo方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 断言抛出的异常类型为IllegalArgumentException
        .hasMessageContaining("does not exist"); // 断言异常消息包含"does not exist"
  }
}