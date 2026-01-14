package com.scalar.db.schemaloader; // 声明测试类所属的包路径，位于scalardb的schema-loader模块中

import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的anyString匹配器，用于匹配任意字符串参数
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito的eq匹配器，用于精确匹配参数值
import static org.mockito.ArgumentMatchers.refEq; // 导入Mockito的refEq匹配器，用于通过引用相等性匹配参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的never验证模式，用于验证方法从未被调用
import static org.mockito.Mockito.times; // 导入Mockito的times验证模式，用于验证方法被调用的次数
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证模拟对象的交互行为
import static org.mockito.Mockito.verifyNoInteractions; // 导入Mockito的verifyNoInteractions方法，用于验证模拟对象没有发生任何交互
import static org.mockito.Mockito.verifyNoMoreInteractions; // 导入Mockito的verifyNoMoreInteractions方法，用于验证模拟对象没有其他未验证的交互
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为和返回值

import com.google.common.collect.ImmutableMap; // 导入Google Guava的ImmutableMap，用于创建不可变的Map集合
import com.google.common.collect.ImmutableSet; // 导入Google Guava的ImmutableSet，用于创建不可变的Set集合
import com.scalar.db.api.DistributedStorageAdmin; // 导入ScalarDB的分布式存储管理接口，用于管理非事务表
import com.scalar.db.api.DistributedTransactionAdmin; // 导入ScalarDB的分布式事务管理接口，用于管理事务表和协调器表
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口，描述表的结构信息
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常，表示存储操作失败
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举，定义支持的列数据类型
import com.scalar.db.schemaloader.alteration.TableMetadataAlteration; // 导入表元数据变更接口，描述表的变更内容
import com.scalar.db.schemaloader.alteration.TableMetadataAlterationProcessor; // 导入表元数据变更处理器，用于计算表的变更
import com.scalar.db.service.StorageFactory; // 导入存储工厂接口，用于创建存储管理实例
import com.scalar.db.service.TransactionFactory; // 导入事务工厂接口，用于创建事务管理实例
import java.util.Arrays; // 导入Java的Arrays工具类，用于数组操作
import java.util.Collections; // 导入Java的Collections工具类，用于不可变集合操作
import java.util.LinkedHashSet; // 导入Java的LinkedHashSet类，用于保持插入顺序的Set集合
import java.util.List; // 导入Java的List接口，用于有序列表集合
import java.util.Map; // 导入Java的Map接口，用于键值对映射
import javax.annotation.Nullable; // 导入javax的Nullable注解，用于标记可空参数
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，在每个测试方法执行前运行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock注解

public class SchemaOperatorTest { // SchemaOperator类的单元测试类，测试SchemaOperator的各种操作方法

  @Mock private DistributedStorageAdmin storageAdmin; // 模拟的分布式存储管理对象，用于测试非事务表操作
  @Mock private DistributedTransactionAdmin transactionAdmin; // 模拟的分布式事务管理对象，用于测试事务表和协调器表操作
  @Mock private TableMetadataAlterationProcessor alterationProcessor; // 模拟的表元数据变更处理器，用于测试表变更计算
  @Mock private TableSchema tableSchema; // 模拟的表模式对象，用于测试表操作
  @Mock private ImportTableSchema importTableSchema; // 模拟的导入表模式对象，用于测试表导入操作
  @Mock private Map<String, String> options; // 模拟的配置选项Map，用于传递表操作的额外配置
  @Mock private TableMetadataAlteration metadataAlteration; // 模拟的表元数据变更对象，用于测试表变更操作
  private SchemaOperator operator; // 被测试的SchemaOperator实例，执行实际的schema操作

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试初始化方法，设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的模拟对象

    // Arrange // 测试准备阶段注释，用于组织测试代码结构
    operator = new SchemaOperator(storageAdmin, transactionAdmin, alterationProcessor); // 创建SchemaOperator实例，注入模拟的依赖对象
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void createTables_WithTransactionTables_ShouldCallProperMethods() throws Exception { // 测试创建事务表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema, tableSchema, tableSchema); // 创建包含3个表模式的列表
    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(true); // 模拟表模式标识为事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据

    // Act // 测试执行阶段，调用被测试的方法
    operator.createTables(tableSchemaList); // 调用SchemaOperator的createTables方法创建表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin, times(3)).createNamespace("ns", true, options); // 验证事务管理器的createNamespace方法被调用3次
    verify(transactionAdmin, times(3)).tableExists("ns", "tb"); // 验证事务管理器的tableExists方法被调用3次
    verify(transactionAdmin, times(3)).createTable("ns", "tb", tableMetadata, options); // 验证事务管理器的createTable方法被调用3次
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void createTables_WithNonTransactionTables_ShouldCallProperMethods() throws Exception { // 测试创建非事务表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema, tableSchema, tableSchema); // 创建包含3个表模式的列表
    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(false); // 模拟表模式标识为非事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据

    // Act // 测试执行阶段，调用被测试的方法
    operator.createTables(tableSchemaList); // 调用SchemaOperator的createTables方法创建表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin, times(3)).createNamespace("ns", true, options); // 验证事务管理器的createNamespace方法被调用3次（创建命名空间）
    verify(storageAdmin, times(3)).tableExists("ns", "tb"); // 验证存储管理器的tableExists方法被调用3次
    verify(storageAdmin, times(3)).createTable("ns", "tb", tableMetadata, options); // 验证存储管理器的createTable方法被调用3次
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void // 测试方法声明开始
      createCoordinatorTables_IfCoordinatorTablesNotExist_ShouldCallCreateCoordinatorTables() // 测试协调器表不存在时是否正确调用创建方法
          throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.coordinatorTablesExist()).thenReturn(false); // 模拟协调器表不存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.createCoordinatorTables(options); // 调用SchemaOperator的createCoordinatorTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).coordinatorTablesExist(); // 验证事务管理器的coordinatorTablesExist方法被调用
    verify(transactionAdmin).createCoordinatorTables(options); // 验证事务管理器的createCoordinatorTables方法被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void // 测试方法声明开始
      createCoordinatorTables_IfCoordinatorTablesExist_ShouldNotCallCreateCoordinatorTables() // 测试协调器表已存在时是否不调用创建方法
          throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.coordinatorTablesExist()).thenReturn(true); // 模拟协调器表已存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.createCoordinatorTables(options); // 调用SchemaOperator的createCoordinatorTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).coordinatorTablesExist(); // 验证事务管理器的coordinatorTablesExist方法被调用
    verify(transactionAdmin, never()).createCoordinatorTables(options); // 验证事务管理器的createCoordinatorTables方法从未被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void // 测试方法声明开始
      createReplicationTables_IfReplicationTablesNotExist_ShouldCallCreateReplicationTables() // 测试复制表不存在时是否正确调用创建方法
          throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.replicationTablesExist()).thenReturn(false); // 模拟复制表不存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.createReplicationTables(options); // 调用SchemaOperator的createReplicationTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).replicationTablesExist(); // 验证事务管理器的replicationTablesExist方法被调用
    verify(transactionAdmin).createReplicationTables(options); // 验证事务管理器的createReplicationTables方法被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void // 测试方法声明开始
      createReplicationTables_IfReplicationTablesExist_ShouldNotCallCreateReplicationTables() // 测试复制表已存在时是否不调用创建方法
          throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.replicationTablesExist()).thenReturn(true); // 模拟复制表已存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.createReplicationTables(options); // 调用SchemaOperator的createReplicationTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).replicationTablesExist(); // 验证事务管理器的replicationTablesExist方法被调用
    verify(transactionAdmin, never()).createReplicationTables(options); // 验证事务管理器的createReplicationTables方法从未被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void deleteTables_WithTableList_ShouldCallProperMethods() throws Exception { // 测试删除表列表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema, tableSchema, tableSchema); // 创建包含3个表模式的列表
    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(true); // 模拟表模式标识为事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据
    when(transactionAdmin.tableExists("ns", "tb")).thenReturn(true); // 模拟事务管理器确认表存在
    when(transactionAdmin.getNamespaceTableNames("ns")).thenReturn(ImmutableSet.of()); // 模拟命名空间中没有其他表

    // Act // 测试执行阶段，调用被测试的方法
    operator.deleteTables(tableSchemaList); // 调用SchemaOperator的deleteTables方法删除表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin, times(3)).tableExists("ns", "tb"); // 验证事务管理器的tableExists方法被调用3次
    verify(transactionAdmin, times(3)).dropTable("ns", "tb"); // 验证事务管理器的dropTable方法被调用3次
    verify(transactionAdmin).getNamespaceTableNames("ns"); // 验证事务管理器的getNamespaceTableNames方法被调用
    verify(transactionAdmin).dropNamespace("ns", true); // 验证事务管理器的dropNamespace方法被调用，删除命名空间
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void deleteTables_TableStillInNamespace_ShouldNotDropNamespace() throws Exception { // 测试命名空间中仍有表时是否不删除命名空间
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema, tableSchema, tableSchema); // 创建包含3个表模式的列表
    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(true); // 模拟表模式标识为事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据
    when(transactionAdmin.tableExists("ns", "tb")).thenReturn(true); // 模拟事务管理器确认表存在
    when(transactionAdmin.getNamespaceTableNames("ns")).thenReturn(ImmutableSet.of("tbl")); // 模拟命名空间中仍有其他表

    // Act // 测试执行阶段，调用被测试的方法
    operator.deleteTables(tableSchemaList); // 调用SchemaOperator的deleteTables方法删除表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin, times(3)).tableExists("ns", "tb"); // 验证事务管理器的tableExists方法被调用3次
    verify(transactionAdmin, times(3)).dropTable("ns", "tb"); // 验证事务管理器的dropTable方法被调用3次
    verify(transactionAdmin).getNamespaceTableNames("ns"); // 验证事务管理器的getNamespaceTableNames方法被调用
    verify(transactionAdmin, never()).dropNamespace("ns", true); // 验证事务管理器的dropNamespace方法从未被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void dropCoordinatorTables_IfCoordinatorTablesExist_ShouldCallDropCoordinatorTables() // 测试协调器表存在时是否正确调用删除方法
      throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.coordinatorTablesExist()).thenReturn(true); // 模拟协调器表存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.dropCoordinatorTables(); // 调用SchemaOperator的dropCoordinatorTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).coordinatorTablesExist(); // 验证事务管理器的coordinatorTablesExist方法被调用
    verify(transactionAdmin).dropCoordinatorTables(); // 验证事务管理器的dropCoordinatorTables方法被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void dropCoordinatorTables_IfCoordinatorTablesNotExist_ShouldCallNotDropCoordinatorTables() // 测试协调器表不存在时是否不调用删除方法
      throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.coordinatorTablesExist()).thenReturn(false); // 模拟协调器表不存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.dropCoordinatorTables(); // 调用SchemaOperator的dropCoordinatorTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).coordinatorTablesExist(); // 验证事务管理器的coordinatorTablesExist方法被调用
    verify(transactionAdmin, never()).dropCoordinatorTables(); // 验证事务管理器的dropCoordinatorTables方法从未被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void dropReplicationTables_IfReplicationTablesExist_ShouldCallDropReplicationTables() // 测试复制表存在时是否正确调用删除方法
      throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.replicationTablesExist()).thenReturn(true); // 模拟复制表存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.dropReplicationTables(); // 调用SchemaOperator的dropReplicationTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).replicationTablesExist(); // 验证事务管理器的replicationTablesExist方法被调用
    verify(transactionAdmin).dropReplicationTables(); // 验证事务管理器的dropReplicationTables方法被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void dropReplicationTables_IfReplicationTablesNotExist_ShouldCallNotDropReplicationTables() // 测试复制表不存在时是否不调用删除方法
      throws Exception { // 可能抛出异常的方法声明
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    when(transactionAdmin.replicationTablesExist()).thenReturn(false); // 模拟复制表不存在

    // Act // 测试执行阶段，调用被测试的方法
    operator.dropReplicationTables(); // 调用SchemaOperator的dropReplicationTables方法

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).replicationTablesExist(); // 验证事务管理器的replicationTablesExist方法被调用
    verify(transactionAdmin, never()).dropReplicationTables(); // 验证事务管理器的dropReplicationTables方法从未被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void repairTables_WithTransactionTables_ShouldCallProperMethods() throws Exception { // 测试修复事务表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema, tableSchema, tableSchema); // 创建包含3个表模式的列表
    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(true); // 模拟表模式标识为事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据

    // Act // 测试执行阶段，调用被测试的方法
    operator.repairTables(tableSchemaList); // 调用SchemaOperator的repairTables方法修复表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin, times(3)).repairTable("ns", "tb", tableMetadata, options); // 验证事务管理器的repairTable方法被调用3次
    verifyNoInteractions(storageAdmin); // 验证存储管理器没有任何交互（因为是事务表）
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void repairTables_WithoutTransactionTables_ShouldCallProperMethods() throws Exception { // 测试修复非事务表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema, tableSchema, tableSchema); // 创建包含3个表模式的列表
    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(false); // 模拟表模式标识为非事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据

    // Act // 测试执行阶段，调用被测试的方法
    operator.repairTables(tableSchemaList); // 调用SchemaOperator的repairTables方法修复表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(storageAdmin, times(3)).repairTable("ns", "tb", tableMetadata, options); // 验证存储管理器的repairTable方法被调用3次
    verifyNoInteractions(transactionAdmin); // 验证事务管理器没有任何交互（因为是非事务表）
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void repairCoordinatorTables_ShouldCallProperMethods() throws Exception { // 测试修复协调器表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为

    // Act // 测试执行阶段，调用被测试的方法
    operator.repairCoordinatorTables(options); // 调用SchemaOperator的repairCoordinatorTables方法修复协调器表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).repairCoordinatorTables(options); // 验证事务管理器的repairCoordinatorTables方法被调用
    verifyNoInteractions(storageAdmin); // 验证存储管理器没有任何交互（协调器表由事务管理器管理）
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void repairReplicationTables_ShouldCallProperMethods() throws Exception { // 测试修复复制表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为

    // Act // 测试执行阶段，调用被测试的方法
    operator.repairReplicationTables(options); // 调用SchemaOperator的repairReplicationTables方法修复复制表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).repairReplicationTables(options); // 验证事务管理器的repairReplicationTables方法被调用
    verifyNoInteractions(storageAdmin); // 验证存储管理器没有任何交互（复制表由事务管理器管理）
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void alterTables_WithoutChanges_ShouldDoNothing() // 测试表没有变更时是否不执行任何操作
      throws SchemaLoaderException, ExecutionException { // 可能抛出SchemaLoaderException和ExecutionException
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<TableSchema> tableSchemaList = Collections.singletonList(tableSchema); // 创建包含1个表模式的列表
    String namespace = "ns"; // 定义命名空间变量
    String table = "tb"; // 定义表名变量
    when(transactionAdmin.tableExists(anyString(), anyString())).thenReturn(true); // 模拟事务管理器确认表存在
    when(tableSchema.getNamespace()).thenReturn(namespace); // 模拟表模式返回命名空间
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(true); // 模拟表模式标识为事务表
    when(tableSchema.getTable()).thenReturn(table); // 模拟表模式返回表名
    TableMetadata oldMetadata = mock(TableMetadata.class); // 创建旧表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(oldMetadata); // 模拟表模式返回表元数据
    when(metadataAlteration.hasAlterations()).thenReturn(false); // 模拟表元数据变更对象返回无变更
    when(alterationProcessor.computeAlteration(anyString(), anyString(), any(), any())) // 模拟变更处理器计算变更
        .thenReturn(metadataAlteration); // 返回无变更的元数据变更对象
    TableMetadata newMetadata = mock(TableMetadata.class); // 创建新表元数据的模拟对象
    when(transactionAdmin.getTableMetadata(anyString(), anyString())).thenReturn(newMetadata); // 模拟事务管理器返回新表元数据

    // Act // 测试执行阶段，调用被测试的方法
    operator.alterTables(tableSchemaList, options); // 调用SchemaOperator的alterTables方法变更表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).tableExists(namespace, table); // 验证事务管理器的tableExists方法被调用
    verify(transactionAdmin).getTableMetadata(namespace, table); // 验证事务管理器的getTableMetadata方法被调用
    verifyNoMoreInteractions(transactionAdmin); // 验证事务管理器没有其他未验证的交互
    verify(alterationProcessor) // 验证变更处理器
        .computeAlteration(eq("ns"), eq("tb"), refEq(oldMetadata), refEq(newMetadata)); // 验证computeAlteration方法被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void alterTables_WithTwoTablesButChangesOnOneTableOnly_ShouldCallAdminCorrectly() // 测试两个表只有一个表有变更时是否正确调用管理器
      throws SchemaLoaderException, ExecutionException { // 可能抛出SchemaLoaderException和ExecutionException
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    TableSchema tableSchema1 = mock(TableSchema.class); // 创建第一个表模式的模拟对象
    TableSchema tableSchema2 = mock(TableSchema.class); // 创建第二个表模式的模拟对象
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema1, tableSchema2); // 创建包含两个表模式的列表

    // Table 1 // 第一个表的配置
    String namespace1 = "ns1"; // 定义第一个表的命名空间
    String table1 = "tb1"; // 定义第一个表的表名

    when(storageAdmin.tableExists(anyString(), anyString())).thenReturn(true); // 模拟存储管理器确认表存在
    when(tableSchema1.getNamespace()).thenReturn(namespace1); // 模拟第一个表模式返回命名空间
    when(tableSchema1.isTransactionTable()).thenReturn(false); // 模拟第一个表模式标识为非事务表
    when(tableSchema1.getTable()).thenReturn(table1); // 模拟第一个表模式返回表名
    TableMetadata oldMetadataForTable1 = mock(TableMetadata.class); // 创建第一个表的旧元数据模拟对象
    TableMetadata newMetadataForTable1 = mock(TableMetadata.class); // 创建第一个表的新元数据模拟对象
    when(tableSchema1.getTableMetadata()).thenReturn(oldMetadataForTable1); // 模拟第一个表模式返回旧元数据
    TableMetadataAlteration metadataAlteration1 = mock(TableMetadataAlteration.class); // 创建第一个表的元数据变更模拟对象
    when(metadataAlteration1.hasAlterations()).thenReturn(false); // 模拟第一个表无变更

    // Table 2 // 第二个表的配置
    String namespace2 = "ns2"; // 定义第二个表的命名空间
    String table2 = "tb2"; // 定义第二个表的表名

    when(transactionAdmin.tableExists(anyString(), anyString())).thenReturn(true); // 模拟事务管理器确认表存在
    when(tableSchema2.getNamespace()).thenReturn(namespace2); // 模拟第二个表模式返回命名空间
    when(tableSchema2.isTransactionTable()).thenReturn(true); // 模拟第二个表模式标识为事务表
    when(tableSchema2.getTable()).thenReturn(table2); // 模拟第二个表模式返回表名
    TableMetadata oldMetadataForTable2 = mock(TableMetadata.class); // 创建第二个表的旧元数据模拟对象
    TableMetadata newMetadataForTable2 = mock(TableMetadata.class); // 创建第二个表的新元数据模拟对象
    when(tableSchema2.getTableMetadata()).thenReturn(oldMetadataForTable2); // 模拟第二个表模式返回旧元数据
    TableMetadataAlteration metadataAlteration2 = mock(TableMetadataAlteration.class); // 创建第二个表的元数据变更模拟对象
    when(metadataAlteration2.hasAlterations()).thenReturn(true); // 模拟第二个表有变更
    LinkedHashSet<String> addedColumnsOfTable2 = new LinkedHashSet<>(); // 创建第二个表新增列的有序集合
    addedColumnsOfTable2.add("c4"); // 添加新增列名"c4"
    addedColumnsOfTable2.add("c5"); // 添加新增列名"c5"
    when(metadataAlteration2.getAddedColumnNames()).thenReturn(addedColumnsOfTable2); // 模拟返回新增列名集合
    when(metadataAlteration2.getAddedColumnDataTypes()) // 模拟返回新增列的数据类型映射
        .thenReturn(ImmutableMap.of("c4", DataType.FLOAT, "c5", DataType.INT)); // c4为FLOAT类型，c5为INT类型
    when(metadataAlteration2.getAddedSecondaryIndexNames()).thenReturn(ImmutableSet.of("c4", "c5")); // 模拟返回新增的二级索引列名
    when(metadataAlteration2.getDeletedSecondaryIndexNames()) // 模拟返回删除的二级索引列名
        .thenReturn(ImmutableSet.of("c2", "c3")); // 删除c2和c3的索引

    when(storageAdmin.getTableMetadata(anyString(), anyString())).thenReturn(oldMetadataForTable1); // 模拟存储管理器返回第一个表的旧元数据
    when(transactionAdmin.getTableMetadata(anyString(), anyString())) // 模拟事务管理器返回第二个表的新元数据
        .thenReturn(newMetadataForTable2); // 返回第二个表的新元数据

    when(alterationProcessor.computeAlteration(anyString(), anyString(), any(), any())) // 模拟变更处理器计算变更
        .thenReturn(metadataAlteration1) // 第一次调用返回第一个表的变更对象
        .thenReturn(metadataAlteration2); // 第二次调用返回第二个表的变更对象

    // Act // 测试执行阶段，调用被测试的方法
    operator.alterTables(tableSchemaList, options); // 调用SchemaOperator的alterTables方法变更表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    // Table 1 // 验证第一个表的操作
    verify(storageAdmin).tableExists(namespace1, table1); // 验证存储管理器的tableExists方法被调用
    verify(storageAdmin).getTableMetadata(namespace1, table1); // 验证存储管理器的getTableMetadata方法被调用
    verify(alterationProcessor) // 验证变更处理器
        .computeAlteration( // 验证computeAlteration方法被调用
            eq(namespace1), eq(table1), refEq(oldMetadataForTable1), refEq(newMetadataForTable1)); // 传入第一个表的参数

    // Table 2 // 验证第二个表的操作
    verify(transactionAdmin).tableExists(namespace2, table2); // 验证事务管理器的tableExists方法被调用
    verify(transactionAdmin).getTableMetadata(namespace2, table2); // 验证事务管理器的getTableMetadata方法被调用
    verify(alterationProcessor) // 验证变更处理器
        .computeAlteration( // 验证computeAlteration方法被调用
            eq(namespace2), eq(table2), refEq(oldMetadataForTable2), refEq(newMetadataForTable2)); // 传入第二个表的参数
    verify(transactionAdmin).addNewColumnToTable(namespace2, table2, "c4", DataType.FLOAT); // 验证事务管理器添加c4列（FLOAT类型）
    verify(transactionAdmin).addNewColumnToTable(namespace2, table2, "c5", DataType.INT); // 验证事务管理器添加c5列（INT类型）
    verify(transactionAdmin).createIndex(namespace2, table2, "c4", options); // 验证事务管理器为c4列创建索引
    verify(transactionAdmin).createIndex(namespace2, table2, "c5", options); // 验证事务管理器为c5列创建索引
    verify(transactionAdmin).dropIndex(namespace2, table2, "c2"); // 验证事务管理器删除c2列的索引
    verify(transactionAdmin).dropIndex(namespace2, table2, "c3"); // 验证事务管理器删除c3列的索引
    verifyNoMoreInteractions(transactionAdmin); // 验证事务管理器没有其他未验证的交互
    verifyNoMoreInteractions(storageAdmin); // 验证存储管理器没有其他未验证的交互
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void alterTables_WithChangesOnTwoTables_ShouldCallAdminCorrectly() // 测试两个表都有变更时是否正确调用管理器
      throws SchemaLoaderException, ExecutionException { // 可能抛出SchemaLoaderException和ExecutionException
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    TableSchema tableSchema1 = mock(TableSchema.class); // 创建第一个表模式的模拟对象
    TableSchema tableSchema2 = mock(TableSchema.class); // 创建第二个表模式的模拟对象
    List<TableSchema> tableSchemaList = Arrays.asList(tableSchema1, tableSchema2); // 创建包含两个表模式的列表

    // Table 1 // 第一个表的配置
    String namespace1 = "ns1"; // 定义第一个表的命名空间
    String table1 = "tb1"; // 定义第一个表的表名

    when(storageAdmin.tableExists(anyString(), anyString())).thenReturn(true); // 模拟存储管理器确认表存在
    when(tableSchema1.getNamespace()).thenReturn(namespace1); // 模拟第一个表模式返回命名空间
    when(tableSchema1.isTransactionTable()).thenReturn(false); // 模拟第一个表模式标识为非事务表
    when(tableSchema1.getTable()).thenReturn(table1); // 模拟第一个表模式返回表名
    TableMetadata oldMetadataForTable1 = mock(TableMetadata.class); // 创建第一个表的旧元数据模拟对象
    TableMetadata newMetadataForTable1 = mock(TableMetadata.class); // 创建第一个表的新元数据模拟对象
    when(tableSchema1.getTableMetadata()).thenReturn(oldMetadataForTable1); // 模拟第一个表模式返回旧元数据
    TableMetadataAlteration metadataAlteration1 = mock(TableMetadataAlteration.class); // 创建第一个表的元数据变更模拟对象
    when(metadataAlteration1.hasAlterations()).thenReturn(true); // 模拟第一个表有变更
    LinkedHashSet<String> addedColumnsOfTable1 = new LinkedHashSet<>(); // 创建第一个表新增列的有序集合
    addedColumnsOfTable1.add("c2"); // 添加新增列名"c2"
    when(metadataAlteration1.getAddedColumnNames()).thenReturn(addedColumnsOfTable1); // 模拟返回新增列名集合
    when(metadataAlteration1.getAddedColumnDataTypes()) // 模拟返回新增列的数据类型映射
        .thenReturn(ImmutableMap.of("c2", DataType.BOOLEAN)); // c2为BOOLEAN类型
    when(metadataAlteration1.getAddedSecondaryIndexNames()).thenReturn(Collections.emptySet()); // 模拟返回空的新增索引集合
    when(metadataAlteration1.getDeletedSecondaryIndexNames()).thenReturn(Collections.emptySet()); // 模拟返回空的删除索引集合

    // Table 2 // 第二个表的配置
    String namespace2 = "ns2"; // 定义第二个表的命名空间
    String table2 = "tb2"; // 定义第二个表的表名

    when(transactionAdmin.tableExists(anyString(), anyString())).thenReturn(true); // 模拟事务管理器确认表存在
    when(tableSchema2.getNamespace()).thenReturn(namespace2); // 模拟第二个表模式返回命名空间
    when(tableSchema2.isTransactionTable()).thenReturn(true); // 模拟第二个表模式标识为事务表
    when(tableSchema2.getTable()).thenReturn(table2); // 模拟第二个表模式返回表名
    TableMetadata oldMetadataForTable2 = mock(TableMetadata.class); // 创建第二个表的旧元数据模拟对象
    TableMetadata newMetadataForTable2 = mock(TableMetadata.class); // 创建第二个表的新元数据模拟对象
    when(tableSchema2.getTableMetadata()).thenReturn(oldMetadataForTable2); // 模拟第二个表模式返回旧元数据
    TableMetadataAlteration metadataAlteration2 = mock(TableMetadataAlteration.class); // 创建第二个表的元数据变更模拟对象
    when(metadataAlteration2.hasAlterations()).thenReturn(true); // 模拟第二个表有变更
    LinkedHashSet<String> addedColumnsOfTable2 = new LinkedHashSet<>(); // 创建第二个表新增列的有序集合
    addedColumnsOfTable2.add("c4"); // 添加新增列名"c4"
    when(metadataAlteration2.getAddedColumnNames()).thenReturn(addedColumnsOfTable2); // 模拟返回新增列名集合
    when(metadataAlteration2.getAddedColumnDataTypes()) // 模拟返回新增列的数据类型映射
        .thenReturn(ImmutableMap.of("c4", DataType.FLOAT)); // c4为FLOAT类型
    when(metadataAlteration2.getAddedSecondaryIndexNames()).thenReturn(ImmutableSet.of("c4")); // 模拟返回新增的二级索引列名
    when(metadataAlteration2.getDeletedSecondaryIndexNames()).thenReturn(ImmutableSet.of("c3")); // 模拟返回删除的二级索引列名

    when(storageAdmin.getTableMetadata(anyString(), anyString())).thenReturn(oldMetadataForTable1); // 模拟存储管理器返回第一个表的旧元数据
    when(transactionAdmin.getTableMetadata(anyString(), anyString())) // 模拟事务管理器返回第二个表的新元数据
        .thenReturn(newMetadataForTable2); // 返回第二个表的新元数据

    when(alterationProcessor.computeAlteration(anyString(), anyString(), any(), any())) // 模拟变更处理器计算变更
        .thenReturn(metadataAlteration1) // 第一次调用返回第一个表的变更对象
        .thenReturn(metadataAlteration2); // 第二次调用返回第二个表的变更对象

    // Act // 测试执行阶段，调用被测试的方法
    operator.alterTables(tableSchemaList, options); // 调用SchemaOperator的alterTables方法变更表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    // Table 1 // 验证第一个表的操作
    verify(storageAdmin).tableExists(namespace1, table1); // 验证存储管理器的tableExists方法被调用
    verify(storageAdmin).getTableMetadata(namespace1, table1); // 验证存储管理器的getTableMetadata方法被调用
    verify(alterationProcessor) // 验证变更处理器
        .computeAlteration( // 验证computeAlteration方法被调用
            eq(namespace1), eq(table1), refEq(oldMetadataForTable1), refEq(newMetadataForTable1)); // 传入第一个表的参数
    verify(storageAdmin).addNewColumnToTable(namespace1, table1, "c2", DataType.BOOLEAN); // 验证存储管理器添加c2列（BOOLEAN类型）

    // Table 2 // 验证第二个表的操作
    verify(transactionAdmin).tableExists(namespace2, table2); // 验证事务管理器的tableExists方法被调用
    verify(transactionAdmin).getTableMetadata(namespace2, table2); // 验证事务管理器的getTableMetadata方法被调用
    verify(alterationProcessor) // 验证变更处理器
        .computeAlteration( // 验证computeAlteration方法被调用
            eq(namespace2), eq(table2), refEq(oldMetadataForTable2), refEq(newMetadataForTable2)); // 传入第二个表的参数
    verify(transactionAdmin).addNewColumnToTable(namespace2, table2, "c4", DataType.FLOAT); // 验证事务管理器添加c4列（FLOAT类型）
    verify(transactionAdmin).createIndex(namespace2, table2, "c4", options); // 验证事务管理器为c4列创建索引
    verify(transactionAdmin).dropIndex(namespace2, table2, "c3"); // 验证事务管理器删除c3列的索引
    verifyNoMoreInteractions(transactionAdmin); // 验证事务管理器没有其他未验证的交互
    verifyNoMoreInteractions(storageAdmin); // 验证存储管理器没有其他未验证的交互
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void constructor_ShouldNotCreateAdmins() { // 测试构造函数是否不立即创建管理器实例（延迟初始化）
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    StorageFactory storageFactory = mock(StorageFactory.class); // 创建存储工厂的模拟对象
    TransactionFactory transactionFactory = mock(TransactionFactory.class); // 创建事务工厂的模拟对象

    // Act // 测试执行阶段，调用被测试的方法
    operator = new SchemaOperator(storageFactory, transactionFactory); // 使用工厂创建SchemaOperator实例

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(storageFactory, never()).getStorageAdmin(); // 验证存储工厂的getStorageAdmin方法从未被调用（延迟初始化）
    verify(transactionFactory, never()).getTransactionAdmin(); // 验证事务工厂的getTransactionAdmin方法从未被调用（延迟初始化）
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void createTables_ForNonTransactionTable_ShouldCreateBothAdmins() // 测试创建非事务表时是否同时创建两个管理器
      throws SchemaLoaderException { // 可能抛出SchemaLoaderException
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    StorageFactory storageFactory = mock(StorageFactory.class); // 创建存储工厂的模拟对象
    when(storageFactory.getStorageAdmin()).thenReturn(storageAdmin); // 模拟存储工厂返回存储管理器
    TransactionFactory transactionFactory = mock(TransactionFactory.class); // 创建事务工厂的模拟对象
    when(transactionFactory.getTransactionAdmin()).thenReturn(transactionAdmin); // 模拟事务工厂返回事务管理器
    operator = new SchemaOperator(storageFactory, transactionFactory); // 使用工厂创建SchemaOperator实例

    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(false); // 模拟表模式标识为非事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据

    // Act // 测试执行阶段，调用被测试的方法
    operator.createTables(Collections.singletonList(tableSchema)); // 调用SchemaOperator的createTables方法创建表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(storageFactory).getStorageAdmin(); // 验证存储工厂的getStorageAdmin方法被调用
    verify(transactionFactory).getTransactionAdmin(); // 验证事务工厂的getTransactionAdmin方法被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void createTables_ForTransactionTable_ShouldCreateOnlyTransactionAdmin() // 测试创建事务表时是否只创建事务管理器
      throws SchemaLoaderException { // 可能抛出SchemaLoaderException
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    StorageFactory storageFactory = mock(StorageFactory.class); // 创建存储工厂的模拟对象
    TransactionFactory transactionFactory = mock(TransactionFactory.class); // 创建事务工厂的模拟对象
    when(transactionFactory.getTransactionAdmin()).thenReturn(transactionAdmin); // 模拟事务工厂返回事务管理器
    operator = new SchemaOperator(storageFactory, transactionFactory); // 使用工厂创建SchemaOperator实例

    when(tableSchema.getNamespace()).thenReturn("ns"); // 模拟表模式返回命名空间"ns"
    when(tableSchema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    when(tableSchema.isTransactionTable()).thenReturn(true); // 模拟表模式标识为事务表
    when(tableSchema.getTable()).thenReturn("tb"); // 模拟表模式返回表名"tb"
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建表元数据的模拟对象
    when(tableSchema.getTableMetadata()).thenReturn(tableMetadata); // 模拟表模式返回表元数据

    // Act // 测试执行阶段，调用被测试的方法
    operator.createTables(Collections.singletonList(tableSchema)); // 调用SchemaOperator的createTables方法创建表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(storageFactory, never()).getStorageAdmin(); // 验证存储工厂的getStorageAdmin方法从未被调用（事务表不需要存储管理器）
    verify(transactionFactory).getTransactionAdmin(); // 验证事务工厂的getTransactionAdmin方法被调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void importTables_WithTransactionTables_ShouldCallProperMethods() throws Exception { // 测试导入事务表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<ImportTableSchema> tableSchemaList = // 创建导入表模式列表
        Arrays.asList(importTableSchema, importTableSchema, importTableSchema); // 包含3个导入表模式
    when(importTableSchema.getNamespace()).thenReturn("ns"); // 模拟导入表模式返回命名空间"ns"
    when(importTableSchema.isTransactionTable()).thenReturn(true); // 模拟导入表模式标识为事务表
    when(importTableSchema.getTable()).thenReturn("tb"); // 模拟导入表模式返回表名"tb"
    Map<String, DataType> overrideColumnsType = ImmutableMap.of("c1", DataType.INT); // 创建列类型覆盖映射，c1为INT类型
    when(importTableSchema.getOverrideColumnsType()).thenReturn(overrideColumnsType); // 模拟导入表模式返回列类型覆盖映射
    when(importTableSchema.getOptions()).thenReturn(options); // 模拟导入表模式返回配置选项

    // Act // 测试执行阶段，调用被测试的方法
    operator.importTables(tableSchemaList); // 调用SchemaOperator的importTables方法导入表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin, times(3)).importTable("ns", "tb", options, overrideColumnsType); // 验证事务管理器的importTable方法被调用3次
    verifyNoInteractions(storageAdmin); // 验证存储管理器没有任何交互（因为是事务表）
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void importTables_WithoutTransactionTables_ShouldCallProperMethods() throws Exception { // 测试导入非事务表时是否正确调用相应方法
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    List<ImportTableSchema> tableSchemaList = // 创建导入表模式列表
        Arrays.asList(importTableSchema, importTableSchema, importTableSchema); // 包含3个导入表模式
    when(importTableSchema.getNamespace()).thenReturn("ns"); // 模拟导入表模式返回命名空间"ns"
    when(importTableSchema.isTransactionTable()).thenReturn(false); // 模拟导入表模式标识为非事务表
    when(importTableSchema.getTable()).thenReturn("tb"); // 模拟导入表模式返回表名"tb"
    Map<String, DataType> overrideColumnsType = ImmutableMap.of("c1", DataType.INT); // 创建列类型覆盖映射，c1为INT类型
    when(importTableSchema.getOverrideColumnsType()).thenReturn(overrideColumnsType); // 模拟导入表模式返回列类型覆盖映射
    when(importTableSchema.getOptions()).thenReturn(options); // 模拟导入表模式返回配置选项

    // Act // 测试执行阶段，调用被测试的方法
    operator.importTables(tableSchemaList); // 调用SchemaOperator的importTables方法导入表

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(storageAdmin, times(3)).importTable("ns", "tb", options, overrideColumnsType); // 验证存储管理器的importTable方法被调用3次
    verifyNoInteractions(transactionAdmin); // 验证事务管理器没有任何交互（因为是非事务表）
  }

  @Test // JUnit5注解，标记此方法为测试方法
  @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
  public void // 测试方法声明开始
      repairNamespaces_WithSeveralTablesPerNamespace_ShouldRepairWithOptionsOfTheCorrectTable() // 测试每个命名空间有多张表时是否使用正确表的选项进行修复
          throws SchemaLoaderException, ExecutionException { // 可能抛出SchemaLoaderException和ExecutionException
    // Arrange // 测试准备阶段，设置测试数据和模拟行为
    Map<String, String> ns1SchemaOptions = mock(Map.class); // 创建ns1命名空间的配置选项模拟对象
    Map<String, String> ns2SchemaOptions = mock(Map.class); // 创建ns2命名空间的配置选项模拟对象
    Map<String, String> ns3SchemaOptions = mock(Map.class); // 创建ns3命名空间的配置选项模拟对象
    // ns1Schema1, ns2Schema2 and ns3Schema1 will be selected to repair respectively the ns1, ns2 // 注释说明：ns1Schema1、ns2Schema2和ns3Schema1将分别被选中用于修复ns1、ns2
    // and ns3 namespaces // 和ns3命名空间
    TableSchema ns1Schema1 = prepareTableSchemaMock("ns1", true, ns1SchemaOptions); // 准备ns1命名空间的第一个表模式（事务表，有配置选项）
    TableSchema ns1Schema2 = prepareTableSchemaMock("ns1", true, null); // 准备ns1命名空间的第二个表模式（事务表，无配置选项）
    TableSchema ns2Schema1 = prepareTableSchemaMock("ns2", false, null); // 准备ns2命名空间的第一个表模式（非事务表，无配置选项）
    TableSchema ns2Schema2 = prepareTableSchemaMock("ns2", true, ns2SchemaOptions); // 准备ns2命名空间的第二个表模式（事务表，有配置选项）
    TableSchema ns2Schema3 = prepareTableSchemaMock("ns2", true, null); // 准备ns2命名空间的第三个表模式（事务表，无配置选项）
    TableSchema ns2Schema4 = prepareTableSchemaMock("ns2", false, null); // 准备ns2命名空间的第四个表模式（非事务表，无配置选项）
    TableSchema ns3Schema1 = prepareTableSchemaMock("ns3", false, ns3SchemaOptions); // 准备ns3命名空间的第一个表模式（非事务表，有配置选项）
    TableSchema ns3Schema2 = prepareTableSchemaMock("ns3", false, null); // 准备ns3命名空间的第二个表模式（非事务表，无配置选项）

    List<TableSchema> tableSchemaList = // 创建表模式列表
        Arrays.asList( // 使用Arrays.asList创建列表
            ns1Schema1, // 添加ns1Schema1
            ns1Schema2, // 添加ns1Schema2
            ns2Schema1, // 添加ns2Schema1
            ns2Schema2, // 添加ns2Schema2
            ns2Schema3, // 添加ns2Schema3
            ns2Schema4, // 添加ns2Schema4
            ns3Schema1, // 添加ns3Schema1
            ns3Schema2); // 添加ns3Schema2

    // Act // 测试执行阶段，调用被测试的方法
    operator.repairNamespaces(tableSchemaList); // 调用SchemaOperator的repairNamespaces方法修复命名空间

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).repairNamespace("ns1", ns1SchemaOptions); // 验证事务管理器使用ns1SchemaOptions修复ns1命名空间
    verify(transactionAdmin).repairNamespace("ns2", ns2SchemaOptions); // 验证事务管理器使用ns2SchemaOptions修复ns2命名空间
    verifyNoMoreInteractions(transactionAdmin); // 验证事务管理器没有其他未验证的交互
    verify(storageAdmin).repairNamespace("ns3", ns3SchemaOptions); // 验证存储管理器使用ns3SchemaOptions修复ns3命名空间
    verifyNoMoreInteractions(storageAdmin); // 验证存储管理器没有其他未验证的交互
  }

  private TableSchema prepareTableSchemaMock( // 私有辅助方法，用于准备表模式的模拟对象
      String namespace, boolean isTransactionTable, @Nullable Map<String, String> options) { // 方法参数：命名空间、是否为事务表、配置选项（可空）
    TableSchema schema = mock(TableSchema.class); // 创建表模式的模拟对象
    when(schema.getNamespace()).thenReturn(namespace); // 模拟表模式返回命名空间
    when(schema.isTransactionTable()).thenReturn(isTransactionTable); // 模拟表模式返回是否为事务表
    if (options != null) { // 如果配置选项不为空
      when(schema.getOptions()).thenReturn(options); // 模拟表模式返回配置选项
    }
    return schema; // 返回准备好的表模式模拟对象
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void upgrade_ShouldCallTransactionAdminProperly() throws Exception { // 测试升级操作是否正确调用事务管理器
    // Act // 测试执行阶段，调用被测试的方法
    operator.upgrade(options); // 调用SchemaOperator的upgrade方法执行升级

    // Assert // 测试断言阶段，验证方法调用是否符合预期
    verify(transactionAdmin).upgrade(options); // 验证事务管理器的upgrade方法被调用
    verifyNoInteractions(storageAdmin); // 验证存储管理器没有任何交互（升级操作只涉及事务管理器）
  }
}