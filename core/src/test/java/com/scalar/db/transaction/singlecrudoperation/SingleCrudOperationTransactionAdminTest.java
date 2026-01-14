package com.scalar.db.transaction.singlecrudoperation; // 单次CRUD操作事务管理器测试类的包声明

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码断言方法，用于验证代码执行不抛出异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.verify; // 导入Mockito的验证方法，用于验证mock对象的方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置mock对象的行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于创建不可修改的映射
import com.google.common.collect.ImmutableSet; // 导入Google Guava的不可变Set类，用于创建不可修改的集合
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口，用于管理命名空间和表
import com.scalar.db.api.TableMetadata; // 导入表元数据类，用于描述表的结构信息
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，用于处理存储操作中的错误
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的数据类型
import java.util.Collections; // 导入Java集合工具类，用于创建空集合
import java.util.Map; // 导入Map接口，用于键值对存储
import java.util.Set; // 导入Set接口，用于无序集合存储
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建mock对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化mock对象

public class SingleCrudOperationTransactionAdminTest { // 单次CRUD操作事务管理器的测试类，用于验证其代理行为是否正确

  @Mock private DistributedStorageAdmin distributedStorageAdmin; // 创建分布式存储管理器的mock对象，用于模拟底层存储操作
  private SingleCrudOperationTransactionAdmin admin; // 声明被测试的单次CRUD操作事务管理器实例

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试初始化方法，抛出异常以处理可能的初始化错误
    MockitoAnnotations.openMocks(this).close(); // 初始化所有带@Mock注解的字段，close()用于自动关闭mock资源
    admin = new SingleCrudOperationTransactionAdmin(distributedStorageAdmin); // 创建被测试的管理器实例，传入mock的分布式存储管理器
  } // setUp方法结束

  @Test // 标记为测试方法
  public void createNamespace_ShouldCallDistributedStorageAdminProperly() // 测试创建命名空间功能，验证是否正确调用底层存储管理器
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置测试所需的数据和状态

    // Act // 执行阶段：调用被测试的方法
    admin.createNamespace("ns", Collections.emptyMap()); // 调用被测试管理器的创建命名空间方法，传入命名空间名和空选项

    // Assert // 断言阶段：验证执行结果是否符合预期
    verify(distributedStorageAdmin).createNamespace("ns", Collections.emptyMap()); // 验证底层存储管理器的createNamespace方法被正确调用，参数匹配
  } // 测试方法结束

  @Test // 标记为测试方法
  public void createTable_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试创建表功能，验证代理调用是否正确
    // Arrange // 准备阶段：构建表元数据对象
    TableMetadata metadata = // 创建表元数据构建器
        TableMetadata.newBuilder().addColumn("c1", DataType.INT).addPartitionKey("c1").build(); // 添加列c1（INT类型）作为分区键并构建元数据

    // Act // 执行阶段：调用创建表方法
    admin.createTable("ns", "tbl", metadata, Collections.emptyMap()); // 调用被测试管理器的创建表方法，传入命名空间、表名、元数据和空选项

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).createTable("ns", "tbl", metadata, Collections.emptyMap()); // 验证底层存储管理器的createTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void dropTable_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试删除表功能，验证代理调用是否正确
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：调用删除表方法
    admin.dropTable("ns", "tbl"); // 调用被测试管理器的删除表方法，传入命名空间和表名

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).dropTable("ns", "tbl"); // 验证底层存储管理器的dropTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void dropNamespace_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试删除命名空间功能，验证代理调用是否正确
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：调用删除命名空间方法
    admin.dropNamespace("ns"); // 调用被测试管理器的删除命名空间方法，传入命名空间名

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).dropNamespace("ns"); // 验证底层存储管理器的dropNamespace方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void truncateTable_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试清空表功能，验证代理调用是否正确
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：调用清空表方法
    admin.truncateTable("ns", "tbl"); // 调用被测试管理器的清空表方法，传入命名空间和表名

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).truncateTable("ns", "tbl"); // 验证底层存储管理器的truncateTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void createIndex_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试创建索引功能，验证代理调用是否正确
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：调用创建索引方法
    admin.createIndex("ns", "tbl", "col", Collections.emptyMap()); // 调用被测试管理器的创建索引方法，传入命名空间、表名、列名和空选项

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).createIndex("ns", "tbl", "col", Collections.emptyMap()); // 验证底层存储管理器的createIndex方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void dropIndex_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试删除索引功能，验证代理调用是否正确
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：调用删除索引方法
    admin.dropIndex("ns", "tbl", "col"); // 调用被测试管理器的删除索引方法，传入命名空间、表名和列名

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).dropIndex("ns", "tbl", "col"); // 验证底层存储管理器的dropIndex方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void getTableMetadata_ShouldCallDistributedStorageAdminProperly() // 测试获取表元数据功能，验证代理调用和返回值是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置mock对象的行为
    TableMetadata metadata = // 创建表元数据构建器
        TableMetadata.newBuilder().addColumn("c1", DataType.INT).addPartitionKey("c1").build(); // 添加列c1（INT类型）作为分区键并构建元数据
    when(distributedStorageAdmin.getTableMetadata(any(), any())).thenReturn(metadata); // 设置mock对象在调用getTableMetadata时返回预设的元数据

    // Act // 执行阶段：调用获取表元数据方法
    TableMetadata actual = admin.getTableMetadata("ns", "tbl"); // 调用被测试管理器的获取表元数据方法，传入命名空间和表名

    // Assert // 断言阶段：验证调用和返回值
    verify(distributedStorageAdmin).getTableMetadata("ns", "tbl"); // 验证底层存储管理器的getTableMetadata方法被正确调用
    assertThat(actual).isEqualTo(metadata); // 断言返回的元数据与预设的元数据相等
  } // 测试方法结束

  @Test // 标记为测试方法
  public void getNamespaceTableNames_ShouldCallDistributedStorageAdminProperly() // 测试获取命名空间下所有表名功能，验证代理调用和返回值是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置mock对象的行为
    Set<String> tableNames = ImmutableSet.of("tbl1", "tbl2", "tbl3"); // 创建不可变的表名集合
    when(distributedStorageAdmin.getNamespaceTableNames(any())).thenReturn(tableNames); // 设置mock对象在调用getNamespaceTableNames时返回预设的表名集合

    // Act // 执行阶段：调用获取命名空间表名方法
    Set<String> actual = admin.getNamespaceTableNames("ns"); // 调用被测试管理器的获取命名空间表名方法，传入命名空间名

    // Assert // 断言阶段：验证调用和返回值
    verify(distributedStorageAdmin).getNamespaceTableNames("ns"); // 验证底层存储管理器的getNamespaceTableNames方法被正确调用
    assertThat(actual).isEqualTo(tableNames); // 断言返回的表名集合与预设的集合相等
  } // 测试方法结束

  @Test // 标记为测试方法
  public void namespaceExists_ShouldCallDistributedStorageAdminProperly() // 测试命名空间是否存在功能，验证代理调用和返回值是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置mock对象的行为
    when(distributedStorageAdmin.namespaceExists(any())).thenReturn(true); // 设置mock对象在调用namespaceExists时返回true

    // Act // 执行阶段：调用命名空间是否存在方法
    boolean actual = admin.namespaceExists("ns"); // 调用被测试管理器的命名空间是否存在方法，传入命名空间名

    // Assert // 断言阶段：验证调用和返回值
    verify(distributedStorageAdmin).namespaceExists("ns"); // 验证底层存储管理器的namespaceExists方法被正确调用
    assertThat(actual).isTrue(); // 断言返回值为true
  } // 测试方法结束

  @Test // 标记为测试方法
  public void createCoordinatorTables_ShouldDoNothing() { // 测试创建协调器表功能，验证单次CRUD模式下不执行任何操作
    // Arrange // 准备阶段：无需额外准备

    // Act Assert // 执行和断言阶段合并
    assertThatCode(() -> admin.createCoordinatorTables(Collections.emptyMap())) // 使用assertThatCode验证执行代码块
        .doesNotThrowAnyException(); // 断言代码执行不抛出任何异常
  } // 测试方法结束

  @Test // 标记为测试方法
  public void dropCoordinatorTables_ShouldDoNothing() { // 测试删除协调器表功能，验证单次CRUD模式下不执行任何操作
    // Arrange // 准备阶段：无需额外准备

    // Act Assert // 执行和断言阶段合并
    assertThatCode(() -> admin.dropCoordinatorTables()).doesNotThrowAnyException(); // 使用assertThatCode验证执行代码块不抛出任何异常
  } // 测试方法结束

  @Test // 标记为测试方法
  public void truncateCoordinatorTables_ShouldDoNothing() { // 测试清空协调器表功能，验证单次CRUD模式下不执行任何操作
    // Arrange // 准备阶段：无需额外准备

    // Act Assert // 执行和断言阶段合并
    assertThatCode(() -> admin.truncateCoordinatorTables()).doesNotThrowAnyException(); // 使用assertThatCode验证执行代码块不抛出任何异常
  } // 测试方法结束

  @Test // 标记为测试方法
  public void coordinatorTablesExist_ShouldReturnTrue() { // 测试协调器表是否存在功能，验证单次CRUD模式下始终返回true
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：调用协调器表是否存在方法
    boolean actual = admin.coordinatorTablesExist(); // 调用被测试管理器的协调器表是否存在方法

    // Assert // 断言阶段：验证返回值
    assertThat(actual).isTrue(); // 断言返回值为true
  } // 测试方法结束

  @Test // 标记为测试方法
  public void repairTable_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试修复表功能，验证代理调用是否正确
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    String table = "tbl"; // 定义表名
    TableMetadata metadata = // 创建表元数据构建器
        TableMetadata.newBuilder().addColumn("c1", DataType.INT).addPartitionKey("c1").build(); // 添加列c1（INT类型）作为分区键并构建元数据
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建不可变的选项映射

    // Act // 执行阶段：调用修复表方法
    admin.repairTable(namespace, table, metadata, options); // 调用被测试管理器的修复表方法，传入命名空间、表名、元数据和选项

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).repairTable(namespace, table, metadata, options); // 验证底层存储管理器的repairTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void repairCoordinatorTables_ShouldDoNothing() { // 测试修复协调器表功能，验证单次CRUD模式下不执行任何操作
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：使用assertThatCode验证执行代码块
    assertThatCode(() -> admin.repairCoordinatorTables(Collections.emptyMap())) // 验证执行代码块
        .doesNotThrowAnyException(); // 断言代码执行不抛出任何异常
  } // 测试方法结束

  @Test // 标记为测试方法
  public void addNewColumnToTable_ShouldCallDistributedStorageAdminProperly() // 测试向表添加新列功能，验证代理调用是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    String table = "tbl"; // 定义表名
    String column = "c1"; // 定义列名
    DataType dataType = DataType.TEXT; // 定义数据类型为TEXT

    // Act // 执行阶段：调用添加新列方法
    admin.addNewColumnToTable(namespace, table, column, dataType); // 调用被测试管理器的添加新列方法，传入命名空间、表名、列名和数据类型

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).addNewColumnToTable(namespace, table, column, dataType); // 验证底层存储管理器的addNewColumnToTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void dropColumnFromTable_ShouldCallDistributedStorageAdminProperly() // 测试从表删除列功能，验证代理调用是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    String table = "tbl"; // 定义表名
    String column = "c1"; // 定义列名

    // Act // 执行阶段：调用删除列方法
    admin.dropColumnFromTable(namespace, table, column); // 调用被测试管理器的删除列方法，传入命名空间、表名和列名

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).dropColumnFromTable(namespace, table, column); // 验证底层存储管理器的dropColumnFromTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void renameColumn_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试重命名列功能，验证代理调用是否正确
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    String table = "tbl"; // 定义表名
    String columnName1 = "c1"; // 定义原列名
    String columnName2 = "c2"; // 定义新列名

    // Act // 执行阶段：调用重命名列方法
    admin.renameColumn(namespace, table, columnName1, columnName2); // 调用被测试管理器的重命名列方法，传入命名空间、表名、原列名和新列名

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).renameColumn(namespace, table, columnName1, columnName2); // 验证底层存储管理器的renameColumn方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void alterColumnType_ShouldCallDistributedStorageAdminProperly() // 测试修改列类型功能，验证代理调用是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    String table = "tbl"; // 定义表名
    String columnName = "col"; // 定义列名
    DataType columnType = DataType.BIGINT; // 定义新的列类型为BIGINT

    // Act // 执行阶段：调用修改列类型方法
    admin.alterColumnType(namespace, table, columnName, columnType); // 调用被测试管理器的修改列类型方法，传入命名空间、表名、列名和新类型

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).alterColumnType(namespace, table, columnName, columnType); // 验证底层存储管理器的alterColumnType方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void renameTable_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试重命名表功能，验证代理调用是否正确
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    String oldTableName = "old_tbl"; // 定义原表名
    String newTableName = "new_tbl"; // 定义新表名

    // Act // 执行阶段：调用重命名表方法
    admin.renameTable(namespace, oldTableName, newTableName); // 调用被测试管理器的重命名表方法，传入命名空间、原表名和新表名

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).renameTable(namespace, oldTableName, newTableName); // 验证底层存储管理器的renameTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void importTable_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试导入表功能，验证代理调用是否正确
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    String table = "tbl"; // 定义表名
    Map<String, String> options = ImmutableMap.of("a", "b"); // 创建不可变的选项映射
    Map<String, DataType> overrideColumnsType = ImmutableMap.of("c", DataType.TIMESTAMPTZ); // 创建不可变的列类型覆盖映射

    // Act // 执行阶段：调用导入表方法
    admin.importTable(namespace, table, options, overrideColumnsType); // 调用被测试管理器的导入表方法，传入命名空间、表名、选项和列类型覆盖

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).importTable(namespace, table, options, overrideColumnsType); // 验证底层存储管理器的importTable方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void getNamespaceNames_ShouldCallDistributedStorageAdminProperly() // 测试获取所有命名空间名称功能，验证代理调用和返回值是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置mock对象的行为
    Set<String> namespaceNames = ImmutableSet.of("n1", "n2"); // 创建不可变的命名空间名集合
    when(distributedStorageAdmin.getNamespaceNames()).thenReturn(namespaceNames); // 设置mock对象在调用getNamespaceNames时返回预设的命名空间集合

    // Act // 执行阶段：调用获取命名空间名方法
    Set<String> actualNamespaces = admin.getNamespaceNames(); // 调用被测试管理器的获取命名空间名方法

    // Assert // 断言阶段：验证调用和返回值
    verify(distributedStorageAdmin).getNamespaceNames(); // 验证底层存储管理器的getNamespaceNames方法被正确调用
    assertThat(actualNamespaces).containsOnly("n1", "n2"); // 断言返回的命名空间集合只包含"n1"和"n2"
  } // 测试方法结束

  @Test // 标记为测试方法
  public void repairNamespace_ShouldCallDistributedStorageAdminProperly() // 测试修复命名空间功能，验证代理调用是否正确
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备阶段：设置测试参数
    String namespace = "ns"; // 定义命名空间名
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建不可变的选项映射

    // Act // 执行阶段：调用修复命名空间方法
    admin.repairNamespace(namespace, options); // 调用被测试管理器的修复命名空间方法，传入命名空间名和选项

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).repairNamespace(namespace, options); // 验证底层存储管理器的repairNamespace方法被正确调用
  } // 测试方法结束

  @Test // 标记为测试方法
  public void upgrade_ShouldCallDistributedStorageAdminProperly() throws ExecutionException { // 测试升级功能，验证代理调用是否正确
    // Arrange // 准备阶段：设置测试参数
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建不可变的选项映射

    // Act // 执行阶段：调用升级方法
    admin.upgrade(options); // 调用被测试管理器的升级方法，传入选项

    // Assert // 断言阶段：验证调用
    verify(distributedStorageAdmin).upgrade(options); // 验证底层存储管理器的upgrade方法被正确调用
  } // 测试方法结束
} // 测试类结束