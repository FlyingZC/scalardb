// Copyright 2023-2024 The ScalarDB Authors. All rights reserved.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

package com.scalar.db.transaction.consensuscommit; // 声明包名，该类位于consensuscommit事务包下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试断言
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.never; // 导入Mockito的never验证方法，用于验证从未被调用
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava的不可中断工具类，用于线程睡眠
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作API
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口
import com.scalar.db.api.Get; // 导入获取操作API
import com.scalar.db.api.Put; // 导入插入/更新操作API
import com.scalar.db.api.Result; // 导入查询结果接口
import com.scalar.db.api.Scan; // 导入扫描操作API
import com.scalar.db.api.Selection; // 导入选择操作接口（Get和Scan的父接口）
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.common.StorageInfoProvider; // 导入存储信息提供者
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常
import com.scalar.db.io.BigIntColumn; // 导入大整数列类型
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.IntColumn; // 导入整数列类型
import com.scalar.db.io.Key; // 导入键类型
import com.scalar.db.io.TextColumn; // 导入文本列类型
import com.scalar.db.service.StorageFactory; // 导入存储工厂类
import com.scalar.db.util.AdminTestUtils; // 导入管理测试工具类
import java.util.ArrayList; // 导入ArrayList列表类
import java.util.Collections; // 导入Collections集合工具类
import java.util.HashMap; // 导入HashMap哈希映射类
import java.util.List; // 导入List列表接口
import java.util.Map; // 导入Map映射接口
import java.util.Optional; // 导入Optional包装类
import java.util.Properties; // 导入Properties属性类
import java.util.concurrent.TimeUnit; // 导入时间单位枚举
import java.util.stream.IntStream; // 导入IntStream整数流类
import javax.annotation.Nullable; // 导入可空注解
import org.assertj.core.api.Assertions; // 导入AssertJ断言类
import org.junit.jupiter.api.AfterAll; // 导入JUnit5的AfterAll注解，用于所有测试后执行
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，用于每个测试后执行
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，用于所有测试前执行
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于每个测试前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，用于配置测试实例生命周期

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为每个测试类一个实例
public abstract class ConsensusCommitImportTableIntegrationTestBase { // 定义抽象测试基类，用于测试ConsensusCommit事务管理器的导入表功能

  private static final String TEST_NAME = "cc_import"; // 定义测试名称常量
  private static final String NAMESPACE_BASE_NAME = "int_test_"; // 定义命名空间基础名称常量
  protected static final String TABLE = "test_table"; // 定义测试表名常量，protected允许子类访问
  private static final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
  private static final String BALANCE = "balance"; // 定义余额列名常量
  private static final int INITIAL_BALANCE = 1000; // 定义初始余额常量
  private static final int NUM_ACCOUNTS = 4; // 定义账户数量常量
  private static final String ANY_ID_1 = "id1"; // 定义任意事务ID常量

  private static final TableMetadata TABLE_METADATA = // 定义表元数据常量，包含account_id和balance两列
      TableMetadata.newBuilder() // 创建表元数据构建器
          .addColumn(ACCOUNT_ID, DataType.INT) // 添加account_id列，类型为INT
          .addColumn(BALANCE, DataType.INT) // 添加balance列，类型为INT
          .addPartitionKey(ACCOUNT_ID) // 将account_id设置为分区键
          .build(); // 构建表元数据

  private DistributedStorage originalStorage; // 声明原始分布式存储对象，用于底层存储操作
  private DistributedStorageAdmin admin; // 声明分布式存储管理对象，用于表和命名空间管理
  private DatabaseConfig databaseConfig; // 声明数据库配置对象
  private ConsensusCommitConfig consensusCommitConfig; // 声明ConsensusCommit配置对象
  private ConsensusCommitAdmin consensusCommitAdmin; // 声明ConsensusCommit管理对象，用于协调器表管理
  protected String namespace; // 声明命名空间变量，protected允许子类访问
  private ParallelExecutor parallelExecutor; // 声明并行执行器，用于并行执行操作

  private ConsensusCommitManager manager; // 声明ConsensusCommit事务管理器，用于事务操作
  private DistributedStorage storage; // 声明分布式存储对象，可能是被spy的存储对象
  private Coordinator coordinator; // 声明协调器对象，用于管理事务状态
  private RecoveryHandler recovery; // 声明恢复处理器，用于处理事务恢复
  private RecoveryExecutor recoveryExecutor; // 声明恢复执行器，用于执行恢复逻辑
  @Nullable private CoordinatorGroupCommitter groupCommitter; // 声明协调器组提交器，可为空，用于组提交功能

  private AdminTestUtils adminTestUtils; // 声明管理测试工具对象

  @BeforeAll // 在所有测试方法执行前执行一次
  public void beforeAll() throws Exception { // 初始化测试环境
    String testName = getTestName(); // 获取测试名称
    initialize(testName); // 调用初始化方法，子类可覆盖

    namespace = getNamespaceBaseName() + testName; // 构造命名空间名称

    Properties properties = getProperties(testName); // 获取配置属性，子类实现

    // Add testName as a coordinator namespace suffix
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 将测试名称添加到协调器命名空间后缀

    StorageFactory factory = StorageFactory.create(properties); // 创建存储工厂
    admin = factory.getStorageAdmin(); // 获取存储管理对象
    databaseConfig = new DatabaseConfig(properties); // 创建数据库配置对象
    consensusCommitConfig = new ConsensusCommitConfig(databaseConfig); // 创建ConsensusCommit配置对象
    consensusCommitAdmin = new ConsensusCommitAdmin(admin, consensusCommitConfig, false); // 创建ConsensusCommit管理对象，false表示不强制协调
    originalStorage = factory.getStorage(); // 获取原始存储对象
    parallelExecutor = new ParallelExecutor(consensusCommitConfig); // 创建并行执行器

    adminTestUtils = getAdminTestUtils(testName); // 获取管理测试工具，子类实现
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法，子类可覆盖，默认为空实现

  protected String getTestName() { // 获取测试名称方法，子类可覆盖
    return TEST_NAME; // 返回默认测试名称
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，子类必须实现，返回测试配置属性

  protected String getNamespaceBaseName() { // 获取命名空间基础名称方法，子类可覆盖
    return NAMESPACE_BASE_NAME; // 返回默认命名空间基础名称
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项方法，子类可覆盖
    return Collections.emptyMap(); // 返回空映射，表示没有特殊创建选项
  }

  protected abstract AdminTestUtils getAdminTestUtils(String testName); // 抽象方法，子类必须实现，返回管理测试工具

  @BeforeEach // 在每个测试方法执行前执行
  public void setUp() throws Exception { // 设置测试环境
    dropTables(); // 删除已存在的表
    storage = spy(originalStorage); // 使用spy包装原始存储对象，以便验证方法调用
    coordinator = spy(new Coordinator(storage, consensusCommitConfig)); // 创建协调器对象并spy
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器
        new TransactionTableMetadataManager(admin, -1); // -1表示不缓存
    recovery = spy(new RecoveryHandler(storage, coordinator, tableMetadataManager)); // 创建恢复处理器并spy
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 创建恢复执行器
    groupCommitter = CoordinatorGroupCommitter.from(consensusCommitConfig).orElse(null); // 创建组提交器，如果配置启用
    CrudHandler crud = // 创建CRUD处理器
        new CrudHandler( // 传入存储、恢复执行器、表元数据管理器等参数
            storage,
            recoveryExecutor,
            tableMetadataManager,
            consensusCommitConfig.isIncludeMetadataEnabled(), // 是否包含元数据
            parallelExecutor);
    CommitHandler commit = spy(createCommitHandler(tableMetadataManager, groupCommitter)); // 创建提交处理器并spy
    manager = // 创建ConsensusCommit事务管理器
        new ConsensusCommitManager( // 传入所有必要的组件
            storage,
            admin,
            consensusCommitConfig,
            databaseConfig,
            coordinator,
            parallelExecutor,
            recoveryExecutor,
            crud,
            commit,
            consensusCommitConfig.getIsolation(), // 隔离级别
            groupCommitter);
  }

  private CommitHandler createCommitHandler( // 创建提交处理器的私有方法
      TransactionTableMetadataManager tableMetadataManager, // 事务表元数据管理器
      @Nullable CoordinatorGroupCommitter groupCommitter) { // 组提交器，可为空
    MutationsGrouper mutationsGrouper = new MutationsGrouper(new StorageInfoProvider(admin)); // 创建变更分组器
    if (groupCommitter != null) { // 如果组提交器不为空
      return new CommitHandlerWithGroupCommit( // 创建支持组提交的提交处理器
          storage,
          coordinator,
          tableMetadataManager,
          parallelExecutor,
          mutationsGrouper,
          true, // 是否启用
          false, // 是否强制
          groupCommitter);
    } else { // 如果组提交器为空
      return new CommitHandler( // 创建普通的提交处理器
          storage,
          coordinator,
          tableMetadataManager,
          parallelExecutor,
          mutationsGrouper,
          true, // 是否启用
          false); // 是否强制
    }
  }

  @AfterEach // 在每个测试方法执行后执行
  public void tearDown() { // 清理测试环境
    if (groupCommitter != null) { // 如果组提交器不为空
      groupCommitter.close(); // 关闭组提交器
    }
  }

  @AfterAll // 在所有测试方法执行后执行一次
  public void afterAll() throws Exception { // 清理测试环境
    dropTables(); // 删除所有表
    consensusCommitAdmin.close(); // 关闭ConsensusCommit管理对象
    originalStorage.close(); // 关闭原始存储对象
    parallelExecutor.close(); // 关闭并行执行器
    recoveryExecutor.close(); // 关闭恢复执行器
    adminTestUtils.close(); // 关闭管理测试工具
  }

  private void dropTables() throws ExecutionException { // 删除表的私有方法
    consensusCommitAdmin.dropTable(namespace, getImportedTableName(), true); // 删除导入的表，true表示级联删除
    consensusCommitAdmin.dropNamespace(namespace, true); // 删除命名空间，true表示级联删除
    consensusCommitAdmin.dropCoordinatorTables(true); // 删除协调器表，true表示级联删除
  }

  protected String getImportedTableName() { // 获取导入表名方法，子类可覆盖
    return TABLE; // 返回默认表名
  }

  private void prepareImportedTableAndRecords() throws Exception { // 准备导入表和记录的私有方法
    createStorageTable(); // 创建底层存储表

    for (int i = 0; i < NUM_ACCOUNTS; i++) { // 循环创建账户记录
      Put put = // 创建Put操作
          Put.newBuilder() // 使用构建器模式
              .namespace(namespace) // 设置命名空间
              .table(TABLE) // 设置表名
              .partitionKey(Key.ofInt(ACCOUNT_ID, i)) // 设置分区键，account_id为i
              .value(IntColumn.of(BALANCE, INITIAL_BALANCE)) // 设置余额值
              .build(); // 构建Put对象
      originalStorage.put(put); // 执行插入操作
    }

    adminTestUtils.truncateNamespacesTable(); // 清空命名空间表
    adminTestUtils.truncateMetadataTable(); // 清空元数据表
    importTable(); // 导入表到ConsensusCommit

    consensusCommitAdmin.createCoordinatorTables(true, getCreationOptions()); // 创建协调器表

    // Wait for cache expiry
    Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 等待1秒，使缓存过期
  }

  private void prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和带有指定状态的记录
      TransactionState recordState, long preparedAt, TransactionState coordinatorState) // 参数：记录状态、准备时间、协调器状态
      throws Exception {
    createStorageTable(); // 创建底层存储表
    adminTestUtils.truncateNamespacesTable(); // 清空命名空间表
    adminTestUtils.truncateMetadataTable(); // 清空元数据表
    importTable(); // 导入表到ConsensusCommit

    Put put = // 创建Put操作，插入带有事务元数据的记录
        Put.newBuilder() // 使用构建器模式
            .namespace(namespace) // 设置命名空间
            .table(getImportedTableName()) // 设置表名
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 设置分区键，account_id为0
            .value(IntColumn.of(BALANCE, INITIAL_BALANCE)) // 设置余额值
            .value(TextColumn.of(Attribute.ID, ANY_ID_1)) // 设置事务ID属性
            .value(IntColumn.of(Attribute.STATE, recordState.get())) // 设置事务状态属性
            .value(IntColumn.of(Attribute.VERSION, 1)) // 设置版本号属性
            .value(BigIntColumn.of(Attribute.PREPARED_AT, preparedAt)) // 设置准备时间属性
            .value(TextColumn.ofNull(Attribute.BEFORE_ID)) // 设置前置事务ID属性为空
            .value(IntColumn.ofNull(Attribute.BEFORE_STATE)) // 设置前置状态属性为空
            .value(IntColumn.of(Attribute.BEFORE_VERSION, 0)) // 设置前置版本号属性为0
            .value(BigIntColumn.ofNull(Attribute.BEFORE_PREPARED_AT)) // 设置前置准备时间属性为空
            .value(BigIntColumn.ofNull(Attribute.BEFORE_COMMITTED_AT)) // 设置前置提交时间属性为空
            .build(); // 构建Put对象
    originalStorage.put(put); // 执行插入操作

    consensusCommitAdmin.createCoordinatorTables(true, getCreationOptions()); // 创建协调器表

    if (coordinatorState == null) { // 如果协调器状态为空
      return; // 直接返回，不设置协调器状态
    }
    Coordinator.State state = new Coordinator.State(ANY_ID_1, coordinatorState); // 创建协调器状态对象
    coordinator.putState(state); // 将协调器状态写入协调器表
  }

  private void createStorageTable() throws ExecutionException { // 创建底层存储表的私有方法
    Map<String, String> options = getCreationOptions(); // 获取创建选项
    admin.createNamespace(this.namespace, true, options); // 创建命名空间，true表示如果已存在则忽略
    admin.createTable(namespace, TABLE, TABLE_METADATA, true, options); // 创建表，true表示如果已存在则忽略
  }

  private void importTable() throws ExecutionException { // 导入表的私有方法
    Map<String, String> options = new HashMap<>(getCreationOptions()); // 获取创建选项并复制到新映射
    consensusCommitAdmin.importTable(namespace, TABLE, options); // 调用导入表方法
  }

  private Get prepareGet(int id) { // 准备Get操作的私有方法
    return Get.newBuilder() // 使用构建器模式
        .namespace(namespace) // 设置命名空间
        .table(getImportedTableName()) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键，account_id为id
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Get对象
  }

  private List<Get> prepareGets() { // 准备多个Get操作的私有方法
    List<Get> gets = new ArrayList<>(); // 创建Get列表
    IntStream.range(0, NUM_ACCOUNTS).forEach(i -> gets.add(prepareGet(i))); // 为每个账户创建Get操作
    return gets; // 返回Get列表
  }

  private Scan prepareScanAll() { // 准备扫描所有记录的Scan操作的私有方法
    return Scan.newBuilder() // 使用构建器模式
        .namespace(namespace) // 设置命名空间
        .table(getImportedTableName()) // 设置表名
        .all() // 扫描所有记录
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Scan对象
  }

  private Put preparePut(int id) { // 准备Put操作的私有方法
    return Put.newBuilder() // 使用构建器模式
        .namespace(namespace) // 设置命名空间
        .table(getImportedTableName()) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键，account_id为id
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Put对象
  }

  private Put preparePut(int id, int balance) { // 准备带余额值的Put操作的私有方法
    return Put.newBuilder() // 使用构建器模式
        .namespace(namespace) // 设置命名空间
        .table(getImportedTableName()) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键，account_id为id
        .value(IntColumn.of(BALANCE, balance)) // 设置余额值
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Put对象
  }

  private List<Put> preparePuts() { // 准备多个Put操作的私有方法
    List<Put> puts = new ArrayList<>(); // 创建Put列表
    IntStream.range(0, NUM_ACCOUNTS).forEach(i -> puts.add(preparePut(i))); // 为每个账户创建Put操作
    return puts; // 返回Put列表
  }

  private Delete prepareDelete(int id) { // 准备Delete操作的私有方法
    return Delete.newBuilder() // 使用构建器模式
        .namespace(namespace) // 设置命名空间
        .table(getImportedTableName()) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键，account_id为id
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Delete对象
  }

  private List<Delete> prepareDeletes() { // 准备多个Delete操作的私有方法
    List<Delete> deletes = new ArrayList<>(); // 创建Delete列表
    IntStream.range(0, NUM_ACCOUNTS).forEach(i -> deletes.add(prepareDelete(i))); // 为每个账户创建Delete操作
    return deletes; // 返回Delete列表
  }

  private int getBalance(Result result) { // 从结果中获取余额的私有方法
    assertThat(result.getColumns()).containsKey(BALANCE); // 断言结果包含balance列
    assertThat(result.getColumns().get(BALANCE).hasNullValue()).isFalse(); // 断言balance列不为空
    return result.getColumns().get(BALANCE).getIntValue(); // 返回balance列的整数值
  }

  private DistributedTransaction prepareTransfer(int fromId, int toId, int amount) // 准备转账事务的私有方法
      throws TransactionException {
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    List<Get> gets = prepareGets(); // 准备所有账户的Get操作
    Optional<Result> fromResult = transaction.get(gets.get(fromId)); // 获取转出账户的结果
    assertThat(fromResult).isPresent(); // 断言转出账户存在
    int fromBalance = getBalance(fromResult.get()) - amount; // 计算转出账户的新余额
    Optional<Result> toResult = transaction.get(gets.get(toId)); // 获取转入账户的结果
    assertThat(toResult).isPresent(); // 断言转入账户存在
    int toBalance = getBalance(toResult.get()) + amount; // 计算转入账户的新余额

    List<Put> puts = preparePuts(); // 准备所有账户的Put操作
    Put fromPut = // 创建转出账户的Put操作
        Put.newBuilder(puts.get(fromId)).value(IntColumn.of(BALANCE, fromBalance)).build(); // 设置新余额
    Put toPut = Put.newBuilder(puts.get(toId)).value(IntColumn.of(BALANCE, toBalance)).build(); // 创建转入账户的Put操作，设置新余额
    transaction.put(fromPut); // 执行转出账户的Put操作
    transaction.put(toPut); // 执行转入账户的Put操作

    return transaction; // 返回准备好的事务
  }

  private DistributedTransaction prepareDeletes(int one, int another) throws TransactionException { // 准备删除两个账户的事务的私有方法
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    List<Get> gets = prepareGets(); // 准备所有账户的Get操作
    transaction.get(gets.get(one)); // 获取第一个账户
    transaction.get(gets.get(another)); // 获取第二个账户

    List<Delete> deletes = prepareDeletes(); // 准备所有账户的Delete操作
    transaction.delete(deletes.get(one)); // 删除第一个账户
    transaction.delete(deletes.get(another)); // 删除第二个账户

    return transaction; // 返回准备好的事务
  }

  @Test // 标记为测试方法
  public void get_GetGivenForCommittedRecord_ShouldReturnRecord() throws Exception { // 测试：获取已提交记录应该返回记录
    // Arrange
    prepareImportedTableAndRecords(); // 准备导入表和记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作

    // Act
    Optional<Result> result = transaction.get(get); // 执行Get操作
    transaction.commit(); // 提交事务

    // Assert
    assertThat(result.isPresent()).isTrue(); // 断言结果存在
    Assertions.assertThat( // 断言事务状态为已提交
            ((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState())
        .isEqualTo(TransactionState.COMMITTED);
  }

  @Test // 标记为测试方法
  public void get_CalledTwice_ShouldReturnFromSnapshotInSecondTime() throws Exception { // 测试：两次调用Get应该从快照返回第二次结果
    // Arrange
    prepareImportedTableAndRecords(); // 准备导入表和记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作

    // Act
    Optional<Result> result1 = transaction.get(get); // 第一次执行Get操作
    Optional<Result> result2 = transaction.get(get); // 第二次执行Get操作
    transaction.commit(); // 提交事务

    // Assert
    verify(storage).get(any(Get.class)); // 验证底层存储只被调用了一次
    assertThat(result1).isEqualTo(result2); // 断言两次结果相等，说明第二次从快照返回
  }

  @Test // 标记为测试方法
  public void scanAll_ScanAllGivenForCommittedRecord_ShouldReturnRecord() throws Exception { // 测试：扫描已提交记录应该返回记录
    // Arrange
    prepareImportedTableAndRecords(); // 准备导入表和记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Scan scanAll = Scan.newBuilder(prepareScanAll()).limit(1).build(); // 准备扫描操作，限制返回1条记录

    // Act
    List<Result> results = transaction.scan(scanAll); // 执行扫描操作
    transaction.commit(); // 提交事务

    // Assert
    assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
    Assertions.assertThat( // 断言事务状态为已提交
            ((TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult()).getState())
        .isEqualTo(TransactionState.COMMITTED);
  }

  private void selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward( // 测试选择操作：当记录状态为PREPARED且协调器状态为COMMITTED时应该前滚
      Selection s) throws Exception {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为PREPARED，协调器状态为COMMITTED
        TransactionState.PREPARED, current, TransactionState.COMMITTED);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果变量
    if (s instanceof Get) { // 如果选择操作是Get
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果选择操作是Scan
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isEqualTo(ANY_ID_1); // 断言事务ID匹配
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为已提交
    assertThat(result.getVersion()).isEqualTo(1); // 断言版本号为1
    assertThat(result.getCommittedAt()).isGreaterThan(0); // 断言提交时间大于0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了恢复方法
    verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了前滚记录方法
  }

  @Test // 标记为测试方法
  public void get_GetGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：当记录状态为PREPARED且协调器状态为COMMITTED时应该前滚
      throws Exception {
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward(get); // 调用通用测试方法
  }

  @Test // 标记为测试方法
  public void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：当记录状态为PREPARED且协调器状态为COMMITTED时应该前滚
      throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward(scanAll); // 调用通用测试方法
  }

  private void selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback( // 测试选择操作：当记录状态为PREPARED且协调器状态为ABORTED时应该回滚
      Selection s) throws Exception {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为PREPARED，协调器状态为ABORTED
        TransactionState.PREPARED, current, TransactionState.ABORTED);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果变量
    if (s instanceof Get) { // 如果选择操作是Get
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果选择操作是Scan
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为空
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为已提交
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了恢复方法
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了回滚记录方法
  }

  @Test // 标记为测试方法
  public void get_GetGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() throws Exception { // 测试：当记录状态为PREPARED且协调器状态为ABORTED时应该回滚
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback(get); // 调用通用测试方法
  }

  @Test // 标记为测试方法
  public void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() // 测试：当记录状态为PREPARED且协调器状态为ABORTED时应该回滚
      throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback(scanAll); // 调用通用测试方法
  }

  private void // 测试选择操作：当记录状态为PREPARED且协调器状态不存在且未过期时不应中止事务
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction(
          Selection s) throws Exception {
    // Arrange
    long prepared_at = System.currentTimeMillis(); // 获取当前时间戳作为准备时间
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为PREPARED，协调器状态为null
        TransactionState.PREPARED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    assertThatThrownBy( // 断言会抛出异常
            () -> {
              if (s instanceof Get) { // 如果选择操作是Get
                transaction.get((Get) s); // 执行Get操作
              } else { // 如果选择操作是Scan
                transaction.scan((Scan) s); // 执行Scan操作
              }
            })
        .isInstanceOf(UncommittedRecordException.class); // 断言抛出未提交记录异常

    transaction.rollback(); // 回滚事务

    // Assert
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证从未调用恢复方法
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证从未调用回滚记录方法
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 验证从未调用设置协调器状态方法
  }

  @Test // 标记为测试方法
  public void // 测试：当记录状态为PREPARED且协调器状态不存在且未过期时不应中止事务
      get_GetGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws Exception {
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 标记为测试方法
  public void // 测试：当记录状态为PREPARED且协调器状态不存在且未过期时不应中止事务
      scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  private void // 测试选择操作：当记录状态为PREPARED且协调器状态不存在且已过期时应该中止事务
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction(
          Selection s) throws Exception {
    // Arrange
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 计算过期时间戳
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为PREPARED，协调器状态为null
        TransactionState.PREPARED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果变量
    if (s instanceof Get) { // 如果选择操作是Get
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果选择操作是Scan
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为空
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为已提交
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了恢复方法
    verify(coordinator).putState(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 验证设置了协调器状态为ABORTED
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了回滚记录方法
  }

  @Test // 标记为测试方法
  public void get_GetGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：当记录状态为PREPARED且协调器状态不存在且已过期时应该中止事务
      throws Exception {
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 标记为测试方法
  public void // 测试：当记录状态为PREPARED且协调器状态不存在且已过期时应该中止事务
      scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction()
          throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  private void selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward( // 测试选择操作：当记录状态为DELETED且协调器状态为COMMITTED时应该前滚
      Selection s) throws Exception {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为DELETED，协调器状态为COMMITTED
        TransactionState.DELETED, current, TransactionState.COMMITTED);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    if (s instanceof Get) { // 如果选择操作是Get
      assertThat(transaction.get((Get) s).isPresent()).isFalse(); // 断言结果不存在（记录已删除）
    } else { // 如果选择操作是Scan
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(0); // 断言返回0条记录
    }

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了恢复方法
    verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了前滚记录方法
  }

  @Test // 标记为测试方法
  public void get_GetGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：当记录状态为DELETED且协调器状态为COMMITTED时应该前滚
      throws Exception {
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward(get); // 调用通用测试方法
  }

  @Test // 标记为测试方法
  public void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：当记录状态为DELETED且协调器状态为COMMITTED时应该前滚
      throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward(scanAll); // 调用通用测试方法
  }

  private void selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback( // 测试选择操作：当记录状态为DELETED且协调器状态为ABORTED时应该回滚
      Selection s) throws Exception {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为DELETED，协调器状态为ABORTED
        TransactionState.DELETED, current, TransactionState.ABORTED);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果变量
    if (s instanceof Get) { // 如果选择操作是Get
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果选择操作是Scan
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为空
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为已提交
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了恢复方法
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了回滚记录方法
  }

  @Test // 标记为测试方法
  public void get_GetGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() throws Exception { // 测试：当记录状态为DELETED且协调器状态为ABORTED时应该回滚
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback(get); // 调用通用测试方法
  }

  @Test // 标记为测试方法
  public void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() // 测试：当记录状态为DELETED且协调器状态为ABORTED时应该回滚
      throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback(scanAll); // 调用通用测试方法
  }

  private void // 测试选择操作：当记录状态为DELETED且协调器状态不存在且未过期时不应中止事务
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction(
          Selection s) throws Exception {
    // Arrange
    long prepared_at = System.currentTimeMillis(); // 获取当前时间戳作为准备时间
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为DELETED，协调器状态为null
        TransactionState.DELETED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    assertThatThrownBy( // 断言会抛出异常
            () -> {
              if (s instanceof Get) { // 如果选择操作是Get
                transaction.get((Get) s); // 执行Get操作
              } else { // 如果选择操作是Scan
                transaction.scan((Scan) s); // 执行Scan操作
              }
            })
        .isInstanceOf(UncommittedRecordException.class); // 断言抛出未提交记录异常

    transaction.rollback(); // 回滚事务

    // Assert
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证从未调用恢复方法
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证从未调用回滚记录方法
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 验证从未调用设置协调器状态方法
  }

  @Test // 标记为测试方法
  public void // 测试：当记录状态为DELETED且协调器状态不存在且未过期时不应中止事务
      get_GetGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws Exception {
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 标记为测试方法
  public void // 测试：当记录状态为DELETED且协调器状态不存在且未过期时不应中止事务
      scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  private void // 测试选择操作：当记录状态为DELETED且协调器状态不存在且已过期时应该中止事务
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction(
          Selection s) throws Exception {
    // Arrange
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 计算过期时间戳
    prepareImportedTableAndPreparedRecordWithNullAndCoordinatorStateRecord( // 准备导入表和记录，记录状态为DELETED，协调器状态为null
        TransactionState.DELETED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果变量
    if (s instanceof Get) { // 如果选择操作是Get
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果选择操作是Scan
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为空
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为已提交
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了恢复方法
    verify(coordinator).putState(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 验证设置了协调器状态为ABORTED
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了回滚记录方法
  }

  @Test // 标记为测试方法
  public void get_GetGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：当记录状态为DELETED且协调器状态不存在且已过期时应该中止事务
      throws Exception {
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 标记为测试方法
  public void // 测试：当记录状态为DELETED且协调器状态不存在且已过期时应该中止事务
      scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction()
          throws Exception {
    Scan scanAll = prepareScanAll(); // 准备扫描所有记录的Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  @Test // 标记为测试方法
  public void putAndCommit_PutGivenForExistingAfterRead_ShouldUpdateRecord() throws Exception { // 测试：读取后对已存在记录执行Put应该更新记录
    // Arrange
    prepareImportedTableAndRecords(); // 准备导入表和记录
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    Optional<Result> result = transaction.get(get); // 执行Get操作
    assertThat(result).isPresent(); // 断言结果存在
    int expected = getBalance(result.get()) + 100; // 计算期望余额（当前余额+100）
    Put put = preparePut(0, expected); // 准备Put操作，设置新余额
    transaction.put(put); // 执行Put操作
    transaction.commit(); // 提交事务

    // Assert
    DistributedTransaction another = manager.begin(); // 开始另一个新事务
    Optional<Result> r = another.get(get); // 执行Get操作
    another.commit(); // 提交事务

    assertThat(r).isPresent(); // 断言结果存在
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    assertThat(getBalance(actual)).isEqualTo(expected); // 断言余额等于期望值
    Assertions.assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为已提交
    assertThat(actual.getVersion()).isEqualTo(1); // 断言版本号为1
  }

  @Test // 标记为测试方法
  public void putAndCommit_PutWithImplicitPreReadEnabledGivenForExisting_ShouldUpdateRecord() // 测试：启用隐式预读取的Put操作应该更新记录
      throws Exception {
    // Arrange
    prepareImportedTableAndRecords(); // 准备导入表和记录

    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    int expected = INITIAL_BALANCE + 100; // 计算期望余额（初始余额+100）
    Put put = Put.newBuilder(preparePut(0, expected)).enableImplicitPreRead().build(); // 准备Put操作，启用隐式预读取
    transaction.put(put); // 执行Put操作
    transaction.commit(); // 提交事务

    // Assert
    DistributedTransaction another = manager.begin(); // 开始另一个新事务
    Optional<Result> r = another.get(prepareGet(0)); // 执行Get操作
    another.commit(); // 提交事务

    assertThat(r).isPresent(); // 断言结果存在
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    assertThat(getBalance(actual)).isEqualTo(expected); // 断言余额等于期望值
    Assertions.assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为已提交
    assertThat(actual.getVersion()).isEqualTo(1); // 断言版本号为1
  }

  @Test // 标记为测试方法
  public void putAndCommit_GetsAndPutsGiven_ShouldCommitProperly() throws Exception { // 测试：多次Get和Put操作应该正确提交
    // Arrange
    prepareImportedTableAndRecords(); // 准备导入表和记录

    List<Get> gets = prepareGets(); // 准备所有账户的Get操作

    int amount = 100; // 设置转账金额
    int fromBalance = INITIAL_BALANCE - amount; // 计算转出账户余额
    int toBalance = INITIAL_BALANCE + amount; // 计算转入账户余额
    int from = 0; // 设置转出账户索引
    int to = 1; // 设置转入账户索引

    // Act
    prepareTransfer(from, to, amount).commit(); // 执行转账事务并提交

    // Assert
    DistributedTransaction another = manager.begin(); // 开始另一个新事务
    Optional<Result> fromResult = another.get(gets.get(from)); // 获取转出账户的结果
    assertThat(fromResult).isPresent(); // 断言转出账户存在
    assertThat(fromResult.get().getColumns()).containsKey(BALANCE); // 断言结果包含balance列
    assertThat(fromResult.get().getInt(BALANCE)).isEqualTo(fromBalance); // 断言余额等于期望值
    Optional<Result> toResult = another.get(gets.get(to)); // 获取转入账户的结果
    assertThat(toResult).isPresent(); // 断言转入账户存在
    assertThat(toResult.get().getColumns()).containsKey(BALANCE); // 断言结果包含balance列
    assertThat(toResult.get().getInt(BALANCE)).isEqualTo(toBalance); // 断言余额等于期望值
    another.commit(); // 提交事务
  }

  @Test // 标记为测试方法
  public void commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth() throws Exception { // 测试：对已存在记录执行非冲突删除应该两个都提交
    // Arrange
    int account1 = 0; // 设置第一个账户索引
    int account2 = 1; // 设置第二个账户索引
    int account3 = 2; // 设置第三个账户索引
    int account4 = 3; // 设置第四个账户索引

    prepareImportedTableAndRecords(); // 准备导入表和记录

    DistributedTransaction transaction = prepareDeletes(account1, account2); // 准备删除账户1和账户2的事务

    // Act
    assertThatCode(() -> prepareDeletes(account3, account4).commit()).doesNotThrowAnyException(); // 断言删除账户3和账户4的事务提交不抛出异常

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 断言删除账户1和账户2的事务提交不抛出异常

    // Assert
    List<Get> gets = prepareGets(); // 准备所有账户的Get操作
    DistributedTransaction another = manager.begin(); // 开始另一个新事务
    assertThat(another.get(gets.get(account1)).isPresent()).isFalse(); // 断言账户1不存在
    assertThat(another.get(gets.get(account2)).isPresent()).isFalse(); // 断言账户2不存在
    assertThat(another.get(gets.get(account3)).isPresent()).isFalse(); // 断言账户3不存在
    assertThat(another.get(gets.get(account4)).isPresent()).isFalse(); // 断言账户4不存在
    another.commit(); // 提交事务
  }

  @Test // 标记为测试方法
  public void commit_DeleteGivenForExistingAfterRead_ShouldDeleteRecord() throws Exception { // 测试：读取后对已存在记录执行Delete应该删除记录
    // Arrange
    prepareImportedTableAndRecords(); // 准备导入表和记录
    Get get = prepareGet(0); // 准备获取第一个账户的Get操作
    Delete delete = prepareDelete(0); // 准备删除第一个账户的Delete操作
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    Optional<Result> result = transaction.get(get); // 执行Get操作
    transaction.delete(delete); // 执行Delete操作
    transaction.commit(); // 提交事务

    // Assert
    assertThat(result.isPresent()).isTrue(); // 断言原结果存在
    DistributedTransaction another = manager.begin(); // 开始另一个新事务
    assertThat(another.get(get).isPresent()).isFalse(); // 断言记录已被删除
    another.commit(); // 提交事务
  }
}