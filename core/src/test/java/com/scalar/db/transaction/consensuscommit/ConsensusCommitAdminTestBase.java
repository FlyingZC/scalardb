package com.scalar.db.transaction.consensuscommit; // 定义测试类所在的包路径，属于共识提交事务模块

import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.getBeforeImageColumnName; // 静态导入：获取Before镜像列名称的工具方法
import static org.assertj.core.api.Assertions.assertThat; // 静态导入：断言库的断言方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入：断言库的异常断言方法
import static org.mockito.ArgumentMatchers.any; // 静态导入：Mockito的任意参数匹配器
import static org.mockito.ArgumentMatchers.anyMap; // 静态导入：Mockito的任意Map参数匹配器
import static org.mockito.ArgumentMatchers.anyString; // 静态导入：Mockito的任意字符串参数匹配器
import static org.mockito.Mockito.doNothing; // 静态导入：Mockito的doNothing方法，用于模拟void方法
import static org.mockito.Mockito.never; // 静态导入：Mockito的never方法，用于验证方法从未被调用
import static org.mockito.Mockito.verify; // 静态导入：Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 静态导入：Mockito的when方法，用于模拟方法返回值

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类
import com.google.common.collect.ImmutableSet; // 导入Google Guava的不可变Set类
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口
import com.scalar.db.api.StorageInfo; // 导入存储信息类
import com.scalar.db.api.StorageInfo.MutationAtomicityUnit; // 导入存储信息中的变更原子性单元枚举
import com.scalar.db.api.TableMetadata; // 导入表元数据类
import com.scalar.db.api.VirtualTableInfo; // 导入虚拟表信息接口
import com.scalar.db.api.VirtualTableJoinType; // 导入虚拟表连接类型枚举
import com.scalar.db.common.StorageInfoImpl; // 导入存储信息实现类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import java.util.Collections; // 导入Java集合工具类
import java.util.Map; // 导入Map接口
import java.util.Map.Entry; // 导入Map.Entry接口
import java.util.Optional; // 导入Optional类
import java.util.Set; // 导入Set接口
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解
import org.mockito.Mock; // 导入Mockito的Mock注解
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类

/**
 * Abstraction that defines unit tests for the {@link ConsensusCommitAdmin}. The class purpose is to
 * be able to run the {@link ConsensusCommitAdmin} unit tests with different values for the {@link
 * ConsensusCommitConfig}, notably {@link ConsensusCommitConfig#COORDINATOR_NAMESPACE}.
 */ // 定义测试基类的文档注释：为ConsensusCommitAdmin定义单元测试的抽象类，目的是能够使用不同的ConsensusCommitConfig值运行测试
public abstract class ConsensusCommitAdminTestBase { // 定义抽象测试基类，用于测试ConsensusCommitAdmin的各种功能

  private static final String NAMESPACE = "test_namespace"; // 定义测试用的命名空间常量
  private static final String TABLE = "test_table"; // 定义测试用的表名常量

  @Mock private DistributedStorageAdmin distributedStorageAdmin; // 使用Mock注解创建分布式存储管理器的模拟对象
  @Mock private ConsensusCommitConfig config; // 使用Mock注解创建共识提交配置的模拟对象
  private ConsensusCommitAdmin admin; // 声明共识提交管理器实例
  private String coordinatorNamespaceName; // 声明协调器命名空间名称变量

  @BeforeEach // 在每个测试方法执行前执行
  public void setUp() throws Exception { // 设置测试环境的初始化方法
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建模拟对象
    when(config.getCoordinatorNamespace()).thenReturn(getCoordinatorNamespaceConfig()); // 模拟配置对象返回协调器命名空间配置
    admin = new ConsensusCommitAdmin(distributedStorageAdmin, config, false); // 创建共识提交管理器实例，传入存储管理器、配置和是否包含元数据的标志
    coordinatorNamespaceName = getCoordinatorNamespaceConfig().orElse(Coordinator.NAMESPACE); // 获取协调器命名空间名称，如果配置中没有则使用默认值
  } // setUp方法结束

  protected abstract Optional<String> getCoordinatorNamespaceConfig(); // 定义抽象方法，用于获取协调器命名空间配置，由子类实现

  @Test // 标注为测试方法
  public void createCoordinatorTables_shouldCreateCoordinatorTableProperly() // 测试创建协调器表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.createCoordinatorTables(); // 调用管理器的创建协调器表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .createNamespace(coordinatorNamespaceName, Collections.emptyMap()); // 验证创建了协调器命名空间，使用空配置
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .createTable( // 验证创建了协调器表
            coordinatorNamespaceName, // 在协调器命名空间中
            Coordinator.TABLE, // 创建协调器表
            Coordinator.TABLE_METADATA, // 使用协调器表的元数据
            Collections.emptyMap()); // 使用空配置
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试协调器表已存在时抛出异常
      createCoordinatorTables_CoordinatorTablesAlreadyExist_shouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.tableExists(coordinatorNamespaceName, Coordinator.TABLE)) // 模拟表存在检查
        .thenReturn(true); // 返回true表示表已存在

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.createCoordinatorTables()) // 断言调用创建协调器表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void createCoordinatorTables_WithOptions_shouldCreateCoordinatorTableProperly() // 测试使用选项创建协调器表
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = ImmutableMap.of("name", "value"); // 创建包含选项的不可变Map

    // Act // 执行被测试的方法
    admin.createCoordinatorTables(options); // 调用管理器的创建协调器表方法，传入选项

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).createNamespace(coordinatorNamespaceName, options); // 验证使用选项创建了协调器命名空间
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .createTable( // 验证创建了协调器表
            coordinatorNamespaceName, Coordinator.TABLE, Coordinator.TABLE_METADATA, options); // 使用传入的选项
  } // 测试方法结束

  @Test // 标注为测试方法
  public void truncateCoordinatorTables_shouldTruncateCoordinatorTableProperly() // 测试清空协调器表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.tableExists(coordinatorNamespaceName, Coordinator.TABLE)) // 模拟表存在检查
        .thenReturn(true); // 返回true表示表存在

    // Act // 执行被测试的方法
    admin.truncateCoordinatorTables(); // 调用管理器的清空协调器表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).truncateTable(coordinatorNamespaceName, Coordinator.TABLE); // 验证清空了协调器表
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试协调器表不存在时抛出异常
      truncateCoordinatorTables_CoordinatorTablesNotExist_shouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.tableExists(coordinatorNamespaceName, Coordinator.TABLE)) // 模拟表存在检查
        .thenReturn(false); // 返回false表示表不存在

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.truncateCoordinatorTables()) // 断言调用清空协调器表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropCoordinatorTables_shouldDropCoordinatorTableProperly() // 测试删除协调器表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.tableExists(coordinatorNamespaceName, Coordinator.TABLE)) // 模拟表存在检查
        .thenReturn(true); // 返回true表示表存在

    // Act // 执行被测试的方法
    admin.dropCoordinatorTables(); // 调用管理器的删除协调器表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).dropTable(coordinatorNamespaceName, Coordinator.TABLE); // 验证删除了协调器表
    verify(distributedStorageAdmin).dropNamespace(coordinatorNamespaceName); // 验证删除了协调器命名空间
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropCoordinatorTables_CoordinatorTablesNotExist_shouldThrowIllegalArgumentException() // 测试协调器表不存在时抛出异常
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.tableExists(coordinatorNamespaceName, Coordinator.TABLE)) // 模拟表存在检查
        .thenReturn(false); // 返回false表示表不存在

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.dropCoordinatorTables()) // 断言调用删除协调器表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void coordinatorTablesExist_WhenCoordinatorTableNotExist_shouldReturnFalse() // 测试协调器表不存在时返回false
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.tableExists(any(), any())).thenReturn(false); // 模拟表存在检查返回false

    // Act // 执行被测试的方法
    boolean actual = admin.coordinatorTablesExist(); // 调用管理器的协调器表存在检查方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).tableExists(coordinatorNamespaceName, Coordinator.TABLE); // 验证检查了协调器表是否存在
    assertThat(actual).isFalse(); // 断言返回值为false
  } // 测试方法结束

  @Test // 标注为测试方法
  public void coordinatorTablesExist_WhenCoordinatorTableExists_shouldReturnTrue() // 测试协调器表存在时返回true
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.tableExists(any(), any())).thenReturn(true); // 模拟表存在检查返回true

    // Act // 执行被测试的方法
    boolean actual = admin.coordinatorTablesExist(); // 调用管理器的协调器表存在检查方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).tableExists(coordinatorNamespaceName, Coordinator.TABLE); // 验证检查了协调器表是否存在
    assertThat(actual).isTrue(); // 断言返回值为true
  } // 测试方法结束

  @Test // 标注为测试方法
  public void createTable_tableMetadataGiven_shouldCreateTransactionTableProperly() // 测试创建事务表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建表元数据对象

    TableMetadata expected = // 创建期望的表元数据
        TableMetadata.newBuilder() // 开始构建期望的表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，类型为TEXT
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态元数据列，类型为INT
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本元数据列，类型为INT
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加事务准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加事务提交时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额的Before镜像列，类型为INT
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加Before镜像ID元数据列，类型为TEXT
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加Before镜像状态元数据列，类型为INT
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加Before镜像版本元数据列，类型为INT
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加Before镜像准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加Before镜像提交时间元数据列，类型为BIGINT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建期望的表元数据对象

    // Act // 执行被测试的方法
    admin.createTable(NAMESPACE, TABLE, tableMetadata); // 调用管理器的创建表方法，传入命名空间、表名和元数据

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).createTable(NAMESPACE, TABLE, expected, Collections.emptyMap()); // 验证创建了包含事务元数据的表
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试表元数据包含事务元数据列时抛出异常
      createTable_tableMetadataThatHasTransactionMetaColumnGiven_shouldThrowIllegalArgumentException() { // 测试方法名
    // Arrange // 准备测试数据阶段

    // Act Assert // 执行并验证阶段
    assertThatThrownBy( // 断言抛出异常
            () -> // 使用lambda表达式
                admin.createTable( // 调用创建表方法
                    NAMESPACE, // 命名空间
                    TABLE, // 表名
                    TableMetadata.newBuilder() // 构建包含事务元数据列的表元数据
                        .addColumn("col1", DataType.INT) // 添加列1
                        .addColumn("col2", DataType.INT) // 添加列2
                        .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，这是不允许的
                        .addPartitionKey("col1") // 设置分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试非主键列使用before_前缀时抛出异常
      createTable_tableMetadataThatHasNonPrimaryKeyColumnWithBeforePrefixGiven_shouldThrowIllegalArgumentException() { // 测试方法名
    // Arrange // 准备测试数据阶段

    // Act Assert // 执行并验证阶段
    assertThatThrownBy( // 断言抛出异常
            () -> // 使用lambda表达式
                admin.createTable( // 调用创建表方法
                    NAMESPACE, // 命名空间
                    TABLE, // 表名
                    TableMetadata.newBuilder() // 构建包含before_前缀列的表元数据
                        .addColumn("col1", DataType.INT) // 添加列1
                        .addColumn("col2", DataType.INT) // 添加列2
                        .addColumn( // 添加带有before_前缀的非主键列，这是不允许的
                            Attribute.BEFORE_PREFIX + "col2", // 使用before_前缀
                            DataType.INT) // 类型为INT
                        .addPartitionKey("col1") // 设置分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void createNamespace_ShouldCallJdbcAdminProperly() // 测试创建命名空间的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.createNamespace("ns", Collections.emptyMap()); // 调用管理器的创建命名空间方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).createNamespace("ns", Collections.emptyMap()); // 验证调用了存储管理器的创建命名空间方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropTable_ShouldCallJdbcAdminProperly() // 测试删除表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.dropTable("ns", "tbl"); // 调用管理器的删除表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).dropTable("ns", "tbl"); // 验证调用了存储管理器的删除表方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropNamespace_ShouldCallJdbcAdminProperly() // 测试删除命名空间的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.dropNamespace("ns"); // 调用管理器的删除命名空间方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).dropNamespace("ns"); // 验证调用了存储管理器的删除命名空间方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void truncateTable_ShouldCallJdbcAdminProperly() // 测试清空表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.truncateTable("ns", "tbl"); // 调用管理器的清空表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).truncateTable("ns", "tbl"); // 验证调用了存储管理器的清空表方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void createIndex_ShouldCallJdbcAdminProperly() // 测试创建索引的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.createIndex("ns", "tbl", "col", Collections.emptyMap()); // 调用管理器的创建索引方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).createIndex("ns", "tbl", "col", Collections.emptyMap()); // 验证调用了存储管理器的创建索引方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropIndex_ShouldCallJdbcAdminProperly() // 测试删除索引的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.dropIndex("ns", "tbl", "col"); // 调用管理器的删除索引方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).dropIndex("ns", "tbl", "col"); // 验证调用了存储管理器的删除索引方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void getTableMetadata_ShouldCallJdbcAdminProperly() // 测试获取表元数据的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata tableMetadata = // 创建包含事务元数据的表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，类型为TEXT
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态元数据列，类型为INT
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本元数据列，类型为INT
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加事务准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加事务提交时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额的Before镜像列，类型为INT
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加Before镜像ID元数据列，类型为TEXT
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加Before镜像状态元数据列，类型为INT
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加Before镜像版本元数据列，类型为INT
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加Before镜像准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加Before镜像提交时间元数据列，类型为BIGINT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建表元数据对象

    TableMetadata expected = // 创建期望的表元数据（不包含事务元数据列）
        TableMetadata.newBuilder() // 开始构建期望的表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建期望的表元数据对象

    when(distributedStorageAdmin.getTableMetadata(any(), any())).thenReturn(tableMetadata); // 模拟存储管理器返回包含事务元数据的表元数据

    // Act // 执行被测试的方法
    TableMetadata actual = admin.getTableMetadata("ns", "tbl"); // 调用管理器的获取表元数据方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getTableMetadata("ns", "tbl"); // 验证调用了存储管理器的获取表元数据方法
    assertThat(actual).isEqualTo(expected); // 断言返回的表元数据与期望的表元数据相等（不包含事务元数据列）
  } // 测试方法结束

  @Test // 标注为测试方法
  public void getTableMetadata_WithIncludeMetadataEnabled_ShouldCallJdbcAdminProperly() // 测试启用包含元数据选项时获取表元数据的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata tableMetadata = // 创建包含事务元数据的表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，类型为TEXT
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态元数据列，类型为INT
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本元数据列，类型为INT
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加事务准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加事务提交时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额的Before镜像列，类型为INT
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加Before镜像ID元数据列，类型为TEXT
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加Before镜像状态元数据列，类型为INT
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加Before镜像版本元数据列，类型为INT
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加Before镜像准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加Before镜像提交时间元数据列，类型为BIGINT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建表元数据对象

    when(distributedStorageAdmin.getTableMetadata(any(), any())).thenReturn(tableMetadata); // 模拟存储管理器返回包含事务元数据的表元数据
    ConsensusCommitAdmin adminWithIncludeMetadataEnabled = // 创建启用包含元数据选项的管理器实例
        new ConsensusCommitAdmin(distributedStorageAdmin, config, true); // 传入true表示启用包含元数据选项

    // Act // 执行被测试的方法
    TableMetadata actual = adminWithIncludeMetadataEnabled.getTableMetadata("ns", "tbl"); // 调用管理器的获取表元数据方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getTableMetadata("ns", "tbl"); // 验证调用了存储管理器的获取表元数据方法
    assertThat(actual).isEqualTo(tableMetadata); // 断言返回的表元数据与原始表元数据相等（包含事务元数据列）
  } // 测试方法结束

  @Test // 标注为测试方法
  public void getTableMetadata_ForNonTransactionTable_ShouldReturnNull() // 测试非事务表时返回null
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    TableMetadata tableMetadata = // 创建非事务表的元数据（不包含事务元数据列）
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("pk1") // 设置分区键
            .addColumn("pk1", DataType.TEXT) // 添加分区键列，类型为TEXT
            .addColumn("c1", DataType.BOOLEAN) // 添加列1，类型为BOOLEAN
            .build(); // 构建表元数据对象
    when(distributedStorageAdmin.getTableMetadata(any(), any())).thenReturn(tableMetadata); // 模拟存储管理器返回非事务表的元数据

    // Act // 执行被测试的方法
    TableMetadata actual = admin.getTableMetadata(NAMESPACE, TABLE); // 调用管理器的获取表元数据方法

    // Assert // 验证结果阶段
    assertThat(actual).isNull(); // 断言返回值为null，因为这不是事务表
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void getTableMetadata_ForNonExistingTable_ShouldReturnNull() // 测试不存在的表时返回null
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.getTableMetadata(any(), any())).thenReturn(null); // 模拟存储管理器返回null，表示表不存在

    // Act // 执行被测试的方法
    TableMetadata actual = admin.getTableMetadata(NAMESPACE, TABLE); // 调用管理器的获取表元数据方法

    // Assert // 验证结果阶段
    assertThat(actual).isNull(); // 断言返回值为null，因为表不存在
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试获取命名空间表名时只返回事务表
      getNamespaceTableNames_ForNamespaceContainingTransactionAndStorageTables_ShouldCallReturnOnlyTransactionTables() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    TableMetadata storageTableMetadata = // 创建存储表的元数据（不包含事务元数据列）
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("id") // 设置分区键
            .addColumn("id", DataType.TEXT) // 添加ID列，类型为TEXT
            .addColumn("created_at", DataType.BIGINT) // 添加创建时间列，类型为BIGINT
            .build(); // 构建存储表元数据对象
    TableMetadata transactionTableMetadata = // 创建事务表的元数据（包含事务元数据列）
        TableMetadata.newBuilder() // 开始构建表元数据
            .addPartitionKey("account_id") // 设置分区键
            .addColumn("account_id", DataType.INT) // 添加账户ID列，类型为INT
            .addColumn("balance", DataType.INT) // 添加余额列，类型为INT
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，类型为TEXT
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态元数据列，类型为INT
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本元数据列，类型为INT
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加事务准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加事务提交时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_PREFIX + "balance", DataType.INT) // 添加余额的Before镜像列，类型为INT
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加Before镜像ID元数据列，类型为TEXT
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加Before镜像状态元数据列，类型为INT
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加Before镜像版本元数据列，类型为INT
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加Before镜像准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加Before镜像提交时间元数据列，类型为BIGINT
            .build(); // 构建事务表元数据对象

    when(distributedStorageAdmin.getNamespaceTableNames(any())) // 模拟获取命名空间表名
        .thenReturn(ImmutableSet.of("tbl1", "tbl2", "tbl3")); // 返回三个表名
    when(distributedStorageAdmin.getTableMetadata(NAMESPACE, "tbl1")) // 模拟获取tbl1的元数据
        .thenReturn(transactionTableMetadata); // 返回事务表元数据
    when(distributedStorageAdmin.getTableMetadata(NAMESPACE, "tbl2")) // 模拟获取tbl2的元数据
        .thenReturn(storageTableMetadata); // 返回存储表元数据
    when(distributedStorageAdmin.getTableMetadata(NAMESPACE, "tbl3")) // 模拟获取tbl3的元数据
        .thenReturn(transactionTableMetadata); // 返回事务表元数据

    // Act // 执行被测试的方法
    Set<String> actual = admin.getNamespaceTableNames(NAMESPACE); // 调用管理器的获取命名空间表名方法

    // Assert // 验证结果阶段
    assertThat(actual).containsExactlyInAnyOrder("tbl1", "tbl3"); // 断言返回的表名只包含事务表名
    verify(distributedStorageAdmin).getNamespaceTableNames(NAMESPACE); // 验证调用了存储管理器的获取命名空间表名方法
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, "tbl1"); // 验证调用了存储管理器的获取tbl1元数据方法
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, "tbl2"); // 验证调用了存储管理器的获取tbl2元数据方法
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, "tbl3"); // 验证调用了存储管理器的获取tbl3元数据方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void namespaceExists_ShouldCallJdbcAdminProperly() // 测试命名空间是否存在的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.namespaceExists(any())).thenReturn(true); // 模拟命名空间存在检查返回true

    // Act // 执行被测试的方法
    boolean actual = admin.namespaceExists("ns"); // 调用管理器的命名空间存在检查方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).namespaceExists("ns"); // 验证调用了存储管理器的命名空间存在检查方法
    assertThat(actual).isTrue(); // 断言返回值为true
  } // 测试方法结束

  @Test // 标注为测试方法
  public void repairTable_withMetadataGiven_shouldRepairWithTransactionColumnsAdded() // 测试修复表的方法，添加事务列
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建表元数据对象

    TableMetadata expected = // 创建期望的表元数据（包含事务元数据列）
        TableMetadata.newBuilder() // 开始构建期望的表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，类型为TEXT
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态元数据列，类型为INT
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本元数据列，类型为INT
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加事务准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加事务提交时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额的Before镜像列，类型为INT
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加Before镜像ID元数据列，类型为TEXT
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加Before镜像状态元数据列，类型为INT
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加Before镜像版本元数据列，类型为INT
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加Before镜像准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加Before镜像提交时间元数据列，类型为BIGINT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建期望的表元数据对象
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建选项Map

    // Act // 执行被测试的方法
    admin.repairTable(NAMESPACE, TABLE, tableMetadata, options); // 调用管理器的修复表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).repairTable(NAMESPACE, TABLE, expected, options); // 验证调用了存储管理器的修复表方法，传入包含事务元数据的元数据
  } // 测试方法结束

  @Test // 标注为测试方法
  public void repairCoordinatorTables_ShouldCallJdbcAdminProperly() // 测试修复协调器表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建选项Map

    // Act // 执行被测试的方法
    admin.repairCoordinatorTables(options); // 调用管理器的修复协调器表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).repairNamespace(coordinatorNamespaceName, options); // 验证调用了存储管理器的修复命名空间方法
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .repairTable( // 验证修复了协调器表
            coordinatorNamespaceName, Coordinator.TABLE, Coordinator.TABLE_METADATA, options); // 使用协调器表的元数据
  } // 测试方法结束

  @Test // 标注为测试方法
  public void addNewColumnToTable_ShouldCallJdbcAdminProperly() // 测试向表添加新列的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    String newColumn = "c2"; // 定义新列名
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder().addColumn("col1", DataType.INT).addPartitionKey("col1").build(); // 构建包含一个列的表元数据
    when(distributedStorageAdmin.getTableMetadata(any(), any())) // 模拟获取表元数据
        .thenReturn(ConsensusCommitUtils.buildTransactionTableMetadata(tableMetadata)); // 返回包含事务元数据的表元数据

    // Act // 执行被测试的方法
    admin.addNewColumnToTable(NAMESPACE, TABLE, newColumn, DataType.TEXT); // 调用管理器的添加新列方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
    verify(distributedStorageAdmin).addNewColumnToTable(NAMESPACE, TABLE, newColumn, DataType.TEXT); // 验证调用了存储管理器的添加新列方法
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .addNewColumnToTable( // 验证添加了Before镜像列
            NAMESPACE, TABLE, Attribute.BEFORE_PREFIX + newColumn, DataType.TEXT); // 使用before_前缀
  } // 测试方法结束

  @Test // 标注为测试方法
  public void addNewColumnToTable_WithEncrypted_ShouldThrowUnsupportedOperationException() // 测试加密列时抛出不支持操作异常
  { // 测试方法开始
    // Arrange // 准备测试数据阶段

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.addNewColumnToTable(NAMESPACE, TABLE, "c2", DataType.TEXT, true)) // 断言调用添加加密列方法时抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 验证异常类型为不支持操作异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropColumnFromTable_ShouldCallJdbcAdminProperly() // 测试从表删除列的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    String targetColumn = "col2"; // 定义目标列名
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn("col1", DataType.INT) // 添加列1，类型为INT
            .addColumn(targetColumn, DataType.INT) // 添加目标列，类型为INT
            .addPartitionKey("col1") // 设置分区键
            .build(); // 构建表元数据对象
    when(distributedStorageAdmin.getTableMetadata(any(), any())) // 模拟获取表元数据
        .thenReturn(ConsensusCommitUtils.buildTransactionTableMetadata(tableMetadata)); // 返回包含事务元数据的表元数据

    // Act // 执行被测试的方法
    admin.dropColumnFromTable(NAMESPACE, TABLE, targetColumn); // 调用管理器的删除列方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
    verify(distributedStorageAdmin).dropColumnFromTable(NAMESPACE, TABLE, targetColumn); // 验证调用了存储管理器的删除列方法
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .dropColumnFromTable( // 验证删除了Before镜像列
            NAMESPACE, TABLE, Attribute.BEFORE_PREFIX + targetColumn); // 使用before_前缀
  } // 测试方法结束

  @Test // 标注为测试方法
  public void renameColumn_ShouldCallJdbcAdminProperly() // 测试重命名列的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    String existingColumnName = "col2"; // 定义现有列名
    String newColumnName = "col3"; // 定义新列名
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn("col1", DataType.INT) // 添加列1，类型为INT
            .addColumn(existingColumnName, DataType.INT) // 添加现有列，类型为INT
            .addPartitionKey("col1") // 设置分区键
            .build(); // 构建表元数据对象
    when(distributedStorageAdmin.getTableMetadata(any(), any())) // 模拟获取表元数据
        .thenReturn(ConsensusCommitUtils.buildTransactionTableMetadata(tableMetadata)); // 返回包含事务元数据的表元数据

    // Act // 执行被测试的方法
    admin.renameColumn(NAMESPACE, TABLE, existingColumnName, newColumnName); // 调用管理器的重命名列方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .renameColumn( // 验证重命名了列
            NAMESPACE, TABLE, existingColumnName, newColumnName); // 使用现有列名和新列名
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .renameColumn( // 验证重命名了Before镜像列
            NAMESPACE, // 命名空间
            TABLE, // 表名
            Attribute.BEFORE_PREFIX + existingColumnName, // 现有Before镜像列名
            Attribute.BEFORE_PREFIX + newColumnName); // 新Before镜像列名
  } // 测试方法结束

  @Test // 标注为测试方法
  public void alterColumnType_ShouldCallJdbcAdminProperly() // 测试修改列类型的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    String columnName = "col2"; // 定义列名
    DataType columnType = DataType.BIGINT; // 定义列类型为BIGINT
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn("col1", DataType.INT) // 添加列1，类型为INT
            .addColumn(columnName, DataType.INT) // 添加目标列，类型为INT
            .addPartitionKey("col1") // 设置分区键
            .build(); // 构建表元数据对象
    when(distributedStorageAdmin.getTableMetadata(any(), any())) // 模拟获取表元数据
        .thenReturn(ConsensusCommitUtils.buildTransactionTableMetadata(tableMetadata)); // 返回包含事务元数据的表元数据

    // Act // 执行被测试的方法
    admin.alterColumnType(NAMESPACE, TABLE, columnName, columnType); // 调用管理器的修改列类型方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
    verify(distributedStorageAdmin).alterColumnType(NAMESPACE, TABLE, columnName, columnType); // 验证调用了存储管理器的修改列类型方法
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .alterColumnType( // 验证修改了Before镜像列的类型
            NAMESPACE, TABLE, Attribute.BEFORE_PREFIX + columnName, columnType); // 使用before_前缀
  } // 测试方法结束

  @Test // 标注为测试方法
  public void renameTable_ShouldCallJdbcAdminProperly() // 测试重命名表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    String existingTableName = "tbl1"; // 定义现有表名
    String newTableName = "tbl2"; // 定义新表名

    // Act // 执行被测试的方法
    admin.renameTable(NAMESPACE, existingTableName, newTableName); // 调用管理器的重命名表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).renameTable(NAMESPACE, existingTableName, newTableName); // 验证调用了存储管理器的重命名表方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void importTable_ShouldCallStorageAdminProperly() // 测试导入表的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建选项Map
    Map<String, DataType> overrideColumnsType = ImmutableMap.of("col", DataType.TEXT); // 创建覆盖列类型Map
    String primaryKeyColumn = "pk"; // 定义主键列名
    String column = "col"; // 定义列名
    TableMetadata metadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(primaryKeyColumn, DataType.INT) // 添加主键列，类型为INT
            .addColumn(column, DataType.INT) // 添加列，类型为INT
            .addPartitionKey(primaryKeyColumn) // 设置主键列为分区键
            .build(); // 构建表元数据对象
    doNothing() // 模拟void方法
        .when(distributedStorageAdmin) // 当存储管理器调用时
        .importTable(anyString(), anyString(), anyMap(), anyMap()); // 导入表方法不做任何操作
    when(distributedStorageAdmin.getTableMetadata(NAMESPACE, TABLE)).thenReturn(metadata); // 模拟获取表元数据返回元数据
    doNothing() // 模拟void方法
        .when(distributedStorageAdmin) // 当存储管理器调用时
        .addNewColumnToTable(anyString(), anyString(), anyString(), any(DataType.class)); // 添加新列方法不做任何操作

    // Act // 执行被测试的方法
    admin.importTable(NAMESPACE, TABLE, options, overrideColumnsType); // 调用管理器的导入表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).importTable(NAMESPACE, TABLE, options, overrideColumnsType); // 验证调用了存储管理器的导入表方法
    for (Entry<String, DataType> entry : // 遍历事务元数据列
        ConsensusCommitUtils.getTransactionMetaColumns().entrySet()) { // 获取事务元数据列的Map
      verify(distributedStorageAdmin) // 验证存储管理器被调用
          .addNewColumnToTable(NAMESPACE, TABLE, entry.getKey(), entry.getValue()); // 验证添加了事务元数据列
    } // 循环结束
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .addNewColumnToTable( // 验证添加了Before镜像列
            NAMESPACE, TABLE, getBeforeImageColumnName(column, metadata), DataType.INT); // 使用before_前缀
    verify(distributedStorageAdmin, never()) // 验证存储管理器从未调用
        .addNewColumnToTable(NAMESPACE, TABLE, primaryKeyColumn, DataType.INT); // 验证没有为主键列添加Before镜像列
  } // 测试方法结束

  @Test // 标注为测试方法
  public void getNamespacesNames_ShouldCallJdbcAdminProperly() // 测试获取命名空间名称的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Set<String> namespaces = ImmutableSet.of("n1", "n2", coordinatorNamespaceName); // 创建包含协调器命名空间的命名空间集合
    when(distributedStorageAdmin.getNamespaceNames()).thenReturn(namespaces); // 模拟获取命名空间名称返回包含协调器命名空间的集合

    // Act // 执行被测试的方法
    Set<String> actualNamespaces = admin.getNamespaceNames(); // 调用管理器的获取命名空间名称方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getNamespaceNames(); // 验证调用了存储管理器的获取命名空间名称方法
    assertThat(actualNamespaces).containsOnly("n1", "n2"); // 断言返回的命名空间名称不包含协调器命名空间
  } // 测试方法结束

  @Test // 标注为测试方法
  public void repairNamespace_ShouldCallJdbcAdminProperly() // 测试修复命名空间的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段

    // Act // 执行被测试的方法
    admin.repairNamespace("ns", Collections.emptyMap()); // 调用管理器的修复命名空间方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).repairNamespace("ns", Collections.emptyMap()); // 验证调用了存储管理器的修复命名空间方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void upgrade_ShouldCallJdbcAdminProperly() // 测试升级的方法
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = ImmutableMap.of("foo", "bar"); // 创建选项Map

    // Act // 执行被测试的方法
    admin.upgrade(options); // 调用管理器的升级方法

    // Arrange // 准备测试数据阶段（这里应该是Assert）
    verify(distributedStorageAdmin).upgrade(options); // 验证调用了存储管理器的升级方法
  } // 测试方法结束

  @Test // 标注为测试方法
  public void coordinatorNamespaceShouldHandleCorrectly() // 测试协调器命名空间的正确处理
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    when(distributedStorageAdmin.getNamespaceNames()) // 模拟获取命名空间名称
        .thenReturn(ImmutableSet.of(coordinatorNamespaceName, "ns1", "ns2")); // 返回包含协调器命名空间和其他命名空间的集合

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.createNamespace(coordinatorNamespaceName)) // 断言创建协调器命名空间时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy(() -> admin.dropNamespace(coordinatorNamespaceName)) // 断言删除协调器命名空间时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy( // 断言在协调器命名空间中创建表时抛出异常
            () -> // 使用lambda表达式
                admin.createTable( // 调用创建表方法
                    coordinatorNamespaceName, // 在协调器命名空间中
                    "tbl", // 表名
                    TableMetadata.newBuilder() // 构建表元数据
                        .addColumn("id", DataType.INT) // 添加ID列，类型为INT
                        .addColumn("col", DataType.INT) // 添加列，类型为INT
                        .addPartitionKey("id") // 设置分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy(() -> admin.truncateTable(coordinatorNamespaceName, "tbl")) // 断言清空协调器命名空间中的表时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy(() -> admin.dropTable(coordinatorNamespaceName, "tbl")) // 断言删除协调器命名空间中的表时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy(() -> admin.createIndex(coordinatorNamespaceName, "tbl", "col")) // 断言在协调器命名空间中创建索引时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy(() -> admin.dropIndex(coordinatorNamespaceName, "tbl", "col")) // 断言删除协调器命名空间中的索引时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThat(admin.getTableMetadata(coordinatorNamespaceName, "tbl")).isNull(); // 断言获取协调器命名空间中的表元数据返回null
    assertThat(admin.getNamespaceTableNames(coordinatorNamespaceName)).isEmpty(); // 断言获取协调器命名空间中的表名返回空集合
    assertThat(admin.namespaceExists(coordinatorNamespaceName)).isFalse(); // 断言协调器命名空间存在检查返回false
    assertThatThrownBy( // 断言修复协调器命名空间时抛出异常
            () -> admin.repairNamespace(coordinatorNamespaceName, Collections.emptyMap())) // 调用修复命名空间方法
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy( // 断言修复协调器命名空间中的表时抛出异常
            () -> // 使用lambda表达式
                admin.repairTable( // 调用修复表方法
                    coordinatorNamespaceName, // 在协调器命名空间中
                    "tbl", // 表名
                    TableMetadata.newBuilder() // 构建表元数据
                        .addColumn("id", DataType.INT) // 添加ID列，类型为INT
                        .addColumn("col", DataType.INT) // 添加列，类型为INT
                        .addPartitionKey("id") // 设置分区键
                        .build(), // 构建表元数据
                    Collections.emptyMap())) // 使用空配置
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThatThrownBy( // 断言向协调器命名空间中的表添加新列时抛出异常
            () -> admin.addNewColumnToTable(coordinatorNamespaceName, "tbl", "col", DataType.INT)) // 调用添加新列方法
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
    assertThat(admin.getNamespaceNames()).containsOnly("ns1", "ns2"); // 断言获取命名空间名称不包含协调器命名空间
    assertThatThrownBy( // 断言导入表到协调器命名空间时抛出异常
            () -> admin.importTable(coordinatorNamespaceName, "tbl", Collections.emptyMap())) // 调用导入表方法
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦时创建数据表、元数据表和虚拟表
      createTable_WithTransactionMetadataDecouplingEnabled_ShouldCreateDataTableAndMetadataTableAndVirtualTable() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建表元数据对象

    TableMetadata expectedTxMetadataTableMetadata = // 创建期望的事务元数据表元数据
        TableMetadata.newBuilder() // 开始构建期望的事务元数据表元数据
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，类型为TEXT
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态元数据列，类型为INT
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本元数据列，类型为INT
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加事务准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加事务提交时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额的Before镜像列，类型为INT
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加Before镜像ID元数据列，类型为TEXT
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加Before镜像状态元数据列，类型为INT
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加Before镜像版本元数据列，类型为INT
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加Before镜像准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加Before镜像提交时间元数据列，类型为BIGINT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为集群键
            .build(); // 构建期望的事务元数据表元数据对象

    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，原子性单元为STORAGE，最大项目数为Integer.MAX_VALUE，保证一致性读取
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回JDBC存储信息

    // Act // 执行被测试的方法
    admin.createTable(NAMESPACE, TABLE, tableMetadata, options); // 调用管理器的创建表方法，传入启用事务元数据解耦的选项

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getStorageInfo(NAMESPACE); // 验证调用了存储管理器的获取存储信息方法
    verify(distributedStorageAdmin).createTable(NAMESPACE, TABLE + "_data", tableMetadata, options); // 验证创建了数据表（表名加上_data后缀）
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .createTable( // 验证创建了事务元数据表
            NAMESPACE, TABLE + "_tx_metadata", expectedTxMetadataTableMetadata, options); // 表名加上_tx_metadata后缀
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .createVirtualTable( // 验证创建了虚拟表
            NAMESPACE, // 虚拟表命名空间
            TABLE, // 虚拟表名
            NAMESPACE, // 左源表命名空间
            TABLE + "_data", // 左源表名（数据表）
            NAMESPACE, // 右源表命名空间
            TABLE + "_tx_metadata", // 右源表名（事务元数据表）
            VirtualTableJoinType.INNER, // 连接类型为INNER
            options); // 使用传入的选项
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但不支持的存储时抛出异常
      createTable_WithTransactionMetadataDecouplingEnabledAndUnsupportedStorage_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn("col1", DataType.INT) // 添加列1，类型为INT
            .addColumn("col2", DataType.INT) // 添加列2，类型为INT
            .addPartitionKey("col1") // 设置分区键
            .build(); // 构建表元数据对象

    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项

    // Unsupported atomicity unit (RECORD) // 不支持的原子性单元（RECORD）
    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("cassandra", MutationAtomicityUnit.PARTITION, Integer.MAX_VALUE, true); // 创建Cassandra存储信息，原子性单元为PARTITION，不支持事务元数据解耦
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回Cassandra存储信息

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.createTable(NAMESPACE, TABLE, tableMetadata, options)) // 断言调用创建表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但不保证一致性读取时抛出异常
      createTable_WithTransactionMetadataDecouplingEnabledAndConsistentReadsNotGuaranteed_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn("col1", DataType.INT) // 添加列1，类型为INT
            .addColumn("col2", DataType.INT) // 添加列2，类型为INT
            .addPartitionKey("col1") // 设置分区键
            .build(); // 构建表元数据对象

    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("dynamodb", MutationAtomicityUnit.STORAGE, 100, false); // 创建DynamoDB存储信息，原子性单元为STORAGE，但不保证一致性读取
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回DynamoDB存储信息

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.createTable(NAMESPACE, TABLE, tableMetadata, options)) // 断言调用创建表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但数据表已存在时抛出异常
      createTable_WithTransactionMetadataDecouplingEnabledAndDataTableAlreadyExists_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn("col1", DataType.INT) // 添加列1，类型为INT
            .addColumn("col2", DataType.INT) // 添加列2，类型为INT
            .addPartitionKey("col1") // 设置分区键
            .build(); // 构建表元数据对象

    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，支持事务元数据解耦
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回JDBC存储信息
    when(distributedStorageAdmin.tableExists(NAMESPACE, TABLE + "_data")).thenReturn(true); // 模拟数据表已存在

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.createTable(NAMESPACE, TABLE, tableMetadata, options)) // 断言调用创建表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但元数据表已存在时抛出异常
      createTable_WithTransactionMetadataDecouplingEnabledAndMetadataTableAlreadyExists_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    TableMetadata tableMetadata = // 创建表元数据
        TableMetadata.newBuilder() // 开始构建表元数据
            .addColumn("col1", DataType.INT) // 添加列1，类型为INT
            .addColumn("col2", DataType.INT) // 添加列2，类型为INT
            .addPartitionKey("col1") // 设置分区键
            .build(); // 构建表元数据对象

    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，支持事务元数据解耦
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回JDBC存储信息
    when(distributedStorageAdmin.tableExists(NAMESPACE, TABLE + "_data")).thenReturn(false); // 模拟数据表不存在
    when(distributedStorageAdmin.tableExists(NAMESPACE, TABLE + "_tx_metadata")).thenReturn(true); // 模拟元数据表已存在

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.createTable(NAMESPACE, TABLE, tableMetadata, options)) // 断言调用创建表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropTable_ForVirtualTable_ShouldDropVirtualTableAndSourceTables() // 测试删除虚拟表时同时删除虚拟表和源表
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    VirtualTableInfo virtualTableInfo = // 创建虚拟表信息
        createVirtualTableInfo( // 调用创建虚拟表信息方法
            NAMESPACE, // 虚拟表命名空间
            TABLE, // 虚拟表名
            NAMESPACE, // 左源表命名空间
            TABLE + "_data", // 左源表名（数据表）
            NAMESPACE, // 右源表命名空间
            TABLE + "_tx_metadata", // 右源表名（事务元数据表）
            VirtualTableJoinType.INNER); // 连接类型为INNER
    when(distributedStorageAdmin.getVirtualTableInfo(NAMESPACE, TABLE)) // 模拟获取虚拟表信息
        .thenReturn(Optional.of(virtualTableInfo)); // 返回虚拟表信息

    // Act // 执行被测试的方法
    admin.dropTable(NAMESPACE, TABLE); // 调用管理器的删除表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getVirtualTableInfo(NAMESPACE, TABLE); // 验证调用了存储管理器的获取虚拟表信息方法
    verify(distributedStorageAdmin).dropTable(NAMESPACE, TABLE); // 验证删除了虚拟表
    verify(distributedStorageAdmin).dropTable(NAMESPACE, TABLE + "_data"); // 验证删除了数据表
    verify(distributedStorageAdmin).dropTable(NAMESPACE, TABLE + "_tx_metadata"); // 验证删除了事务元数据表
  } // 测试方法结束

  @Test // 标注为测试方法
  public void dropTable_ForImportedVirtualTable_ShouldDropVirtualTableAndSourceTables() // 测试删除导入的虚拟表时同时删除虚拟表和源表
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    String importedTableName = TABLE + "_scalardb"; // 定义导入的虚拟表名
    VirtualTableInfo virtualTableInfo = // 创建虚拟表信息
        createVirtualTableInfo( // 调用创建虚拟表信息方法
            NAMESPACE, // 虚拟表命名空间
            importedTableName, // 虚拟表名（导入的表名）
            NAMESPACE, // 左源表命名空间
            TABLE, // 左源表名（原始表名）
            NAMESPACE, // 右源表命名空间
            TABLE + "_tx_metadata", // 右源表名（事务元数据表）
            VirtualTableJoinType.LEFT_OUTER); // 连接类型为LEFT_OUTER
    when(distributedStorageAdmin.getVirtualTableInfo(NAMESPACE, importedTableName)) // 模拟获取虚拟表信息
        .thenReturn(Optional.of(virtualTableInfo)); // 返回虚拟表信息

    // Act // 执行被测试的方法
    admin.dropTable(NAMESPACE, importedTableName); // 调用管理器的删除表方法

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getVirtualTableInfo(NAMESPACE, importedTableName); // 验证调用了存储管理器的获取虚拟表信息方法
    verify(distributedStorageAdmin).dropTable(NAMESPACE, importedTableName); // 验证删除了导入的虚拟表
    verify(distributedStorageAdmin).dropTable(NAMESPACE, TABLE); // 验证删除了原始表
    verify(distributedStorageAdmin).dropTable(NAMESPACE, TABLE + "_tx_metadata"); // 验证删除了事务元数据表
  } // 测试方法结束

  private VirtualTableInfo createVirtualTableInfo( // 创建虚拟表信息的私有方法
      String namespace, // 虚拟表命名空间
      String table, // 虚拟表名
      String leftSourceNamespace, // 左源表命名空间
      String leftSourceTable, // 左源表名
      String rightSourceNamespace, // 右源表命名空间
      String rightSourceTable, // 右源表名
      VirtualTableJoinType joinType) { // 连接类型
    return new VirtualTableInfo() { // 返回虚拟表信息的匿名实现
      @Override // 重写方法
      public String getNamespaceName() { // 获取虚拟表命名空间名称
        return namespace; // 返回命名空间
      } // 方法结束

      @Override // 重写方法
      public String getTableName() { // 获取虚拟表名称
        return table; // 返回表名
      } // 方法结束

      @Override // 重写方法
      public String getLeftSourceNamespaceName() { // 获取左源表命名空间名称
        return leftSourceNamespace; // 返回左源表命名空间
      } // 方法结束

      @Override // 重写方法
      public String getLeftSourceTableName() { // 获取左源表名称
        return leftSourceTable; // 返回左源表名
      } // 方法结束

      @Override // 重写方法
      public String getRightSourceNamespaceName() { // 获取右源表命名空间名称
        return rightSourceNamespace; // 返回右源表命名空间
      } // 方法结束

      @Override // 重写方法
      public String getRightSourceTableName() { // 获取右源表名称
        return rightSourceTable; // 返回右源表名
      } // 方法结束

      @Override // 重写方法
      public VirtualTableJoinType getJoinType() { // 获取连接类型
        return joinType; // 返回连接类型
      } // 方法结束
    }; // 匿名类结束
  } // 方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦时导入表、创建元数据表和虚拟表
      importTable_WithTransactionMetadataDecouplingEnabled_ShouldImportAndCreateMetadataTableAndVirtualTable() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    String primaryKeyColumn = "pk"; // 定义主键列名
    String column = "col"; // 定义列名
    TableMetadata dataTableMetadata = // 创建数据表元数据
        TableMetadata.newBuilder() // 开始构建数据表元数据
            .addColumn(primaryKeyColumn, DataType.INT) // 添加主键列，类型为INT
            .addColumn(column, DataType.INT) // 添加列，类型为INT
            .addPartitionKey(primaryKeyColumn) // 设置主键列为分区键
            .build(); // 构建数据表元数据对象

    TableMetadata expectedTxMetadataTableMetadata = // 创建期望的事务元数据表元数据
        TableMetadata.newBuilder() // 开始构建期望的事务元数据表元数据
            .addColumn(primaryKeyColumn, DataType.INT) // 添加主键列，类型为INT
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID元数据列，类型为TEXT
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态元数据列，类型为INT
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本元数据列，类型为INT
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加事务准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加事务提交时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_PREFIX + column, DataType.INT) // 添加列的Before镜像列，类型为INT
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加Before镜像ID元数据列，类型为TEXT
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加Before镜像状态元数据列，类型为INT
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加Before镜像版本元数据列，类型为INT
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加Before镜像准备时间元数据列，类型为BIGINT
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加Before镜像提交时间元数据列，类型为BIGINT
            .addPartitionKey(primaryKeyColumn) // 设置主键列为分区键
            .build(); // 构建期望的事务元数据表元数据对象

    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项
    Map<String, DataType> overrideColumnsType = Collections.emptyMap(); // 创建空的覆盖列类型Map

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，支持事务元数据解耦

    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回JDBC存储信息
    when(distributedStorageAdmin.getTableMetadata(NAMESPACE, TABLE)).thenReturn(dataTableMetadata); // 模拟获取表元数据返回数据表元数据

    // Act // 执行被测试的方法
    admin.importTable(NAMESPACE, TABLE, options, overrideColumnsType); // 调用管理器的导入表方法，传入启用事务元数据解耦的选项

    // Assert // 验证结果阶段
    verify(distributedStorageAdmin).getStorageInfo(NAMESPACE); // 验证调用了存储管理器的获取存储信息方法
    verify(distributedStorageAdmin).importTable(NAMESPACE, TABLE, options, overrideColumnsType); // 验证调用了存储管理器的导入表方法
    verify(distributedStorageAdmin).getTableMetadata(NAMESPACE, TABLE); // 验证调用了存储管理器的获取表元数据方法
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .createTable( // 验证创建了事务元数据表
            NAMESPACE, TABLE + "_tx_metadata", expectedTxMetadataTableMetadata, options); // 表名加上_tx_metadata后缀
    verify(distributedStorageAdmin) // 验证存储管理器被调用
        .createVirtualTable( // 验证创建了虚拟表
            NAMESPACE, // 虚拟表命名空间
            TABLE + "_scalardb", // 虚拟表名（加上_scalardb后缀）
            NAMESPACE, // 左源表命名空间
            TABLE, // 左源表名（导入的原始表）
            NAMESPACE, // 右源表命名空间
            TABLE + "_tx_metadata", // 右源表名（事务元数据表）
            VirtualTableJoinType.LEFT_OUTER, // 连接类型为LEFT_OUTER
            options); // 使用传入的选项
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但不支持的存储时抛出异常
      importTable_WithTransactionMetadataDecouplingEnabledAndUnsupportedStorage_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项
    Map<String, DataType> overrideColumnsType = Collections.emptyMap(); // 创建空的覆盖列类型Map

    // Unsupported atomicity unit (PARTITION) // 不支持的原子性单元（PARTITION）
    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("cassandra", MutationAtomicityUnit.PARTITION, Integer.MAX_VALUE, true); // 创建Cassandra存储信息，原子性单元为PARTITION，不支持事务元数据解耦
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回Cassandra存储信息

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.importTable(NAMESPACE, TABLE, options, overrideColumnsType)) // 断言调用导入表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但不保证一致性读取时抛出异常
      importTable_WithTransactionMetadataDecouplingEnabledAndConsistentReadsNotGuaranteed_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项
    Map<String, DataType> overrideColumnsType = Collections.emptyMap(); // 创建空的覆盖列类型Map

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("dynamodb", MutationAtomicityUnit.STORAGE, 100, false); // 创建DynamoDB存储信息，原子性单元为STORAGE，但不保证一致性读取
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回DynamoDB存储信息

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.importTable(NAMESPACE, TABLE, options, overrideColumnsType)) // 断言调用导入表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但元数据表已存在时抛出异常
      importTable_WithTransactionMetadataDecouplingEnabledAndMetadataTableAlreadyExists_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项
    Map<String, DataType> overrideColumnsType = Collections.emptyMap(); // 创建空的覆盖列类型Map

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，支持事务元数据解耦
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回JDBC存储信息
    when(distributedStorageAdmin.tableExists(NAMESPACE, TABLE + "_tx_metadata")).thenReturn(true); // 模拟元数据表已存在

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.importTable(NAMESPACE, TABLE, options, overrideColumnsType)) // 断言调用导入表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束

  @Test // 标注为测试方法
  public void // 测试启用事务元数据解耦但导入的表已存在时抛出异常
      importTable_WithTransactionMetadataDecouplingEnabledAndImportedTableAlreadyExists_ShouldThrowIllegalArgumentException() // 测试方法名
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 准备测试数据阶段
    Map<String, String> options = // 创建选项Map
        ImmutableMap.of(ConsensusCommitAdmin.TRANSACTION_METADATA_DECOUPLING, "true"); // 启用事务元数据解耦选项
    Map<String, DataType> overrideColumnsType = Collections.emptyMap(); // 创建空的覆盖列类型Map

    StorageInfo storageInfo = // 创建存储信息
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，支持事务元数据解耦
    when(distributedStorageAdmin.getStorageInfo(NAMESPACE)).thenReturn(storageInfo); // 模拟获取存储信息返回JDBC存储信息
    when(distributedStorageAdmin.tableExists(NAMESPACE, TABLE + "_tx_metadata")).thenReturn(false); // 模拟元数据表不存在
    when(distributedStorageAdmin.tableExists(NAMESPACE, TABLE + "_scalardb")).thenReturn(true); // 模拟导入的表已存在

    // Act Assert // 执行并验证阶段
    assertThatThrownBy(() -> admin.importTable(NAMESPACE, TABLE, options, overrideColumnsType)) // 断言调用导入表方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为非法参数异常
  } // 测试方法结束
} // 类结束