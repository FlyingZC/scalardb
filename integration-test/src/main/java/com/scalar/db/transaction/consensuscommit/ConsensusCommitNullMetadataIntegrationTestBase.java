/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.scalar.db.transaction.consensuscommit;

import com.scalar.db.api.Consistency;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.Get;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Selection;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.TransactionCrudOperable;
import com.scalar.db.api.TransactionState;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.DataType;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.service.StorageFactory;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，表示在测试类级别创建一个实例，所有测试方法共享该实例
public abstract class ConsensusCommitNullMetadataIntegrationTestBase { // 抽象测试基类，用于测试ConsensusCommit协议在元数据为null时的各种场景，包括事务恢复、回滚、前滚等核心功能

  private static final String TEST_NAME = "cc_null"; // 测试名称常量，用于标识当前测试套件
  private static final String NAMESPACE_BASE_NAME = "int_test_"; // 命名空间基础名称常量，用于生成测试命名空间
  private static final String TABLE_1 = "test_table1"; // 第一个测试表名常量
  private static final String TABLE_2 = "test_table2"; // 第二个测试表名常量
  private static final String ACCOUNT_ID = "account_id"; // 账户ID列名常量，作为分区键
  private static final String ACCOUNT_TYPE = "account_type"; // 账户类型列名常量，作为聚类键
  private static final String BALANCE = "balance"; // 账户余额列名常量
  private static final int INITIAL_BALANCE = 1000; // 初始账户余额常量
  private static final int NUM_ACCOUNTS = 4; // 账户数量常量
  private static final int NUM_TYPES = 4; // 账户类型数量常量
  private static final String ANY_ID_1 = "id1"; // 测试用的事务ID常量

  private DistributedStorage originalStorage; // 原始分布式存储实例，用于底层存储操作
  private DistributedStorageAdmin admin; // 分布式存储管理器实例，用于创建、删除表和命名空间
  private DatabaseConfig databaseConfig; // 数据库配置对象，包含数据库连接和配置信息
  private ConsensusCommitConfig consensusCommitConfig; // ConsensusCommit协议配置对象，包含事务相关配置
  private ConsensusCommitAdmin consensusCommitAdmin; // ConsensusCommit协议管理器，用于管理协调器表和事务表
  protected String namespace1; // 第一个测试命名空间，被子类使用
  protected String namespace2; // 第二个测试命名空间，被子类使用
  private ParallelExecutor parallelExecutor; // 并行执行器，用于并行执行存储操作

  private ConsensusCommitManager manager; // ConsensusCommit事务管理器，负责事务的创建、提交和回滚
  private DistributedStorage storage; // 分布式存储实例，可能被spy包装用于验证
  private Coordinator coordinator; // 协调器，负责管理事务状态和恢复
  private RecoveryHandler recovery; // 恢复处理器，负责处理未完成事务的恢复
  private RecoveryExecutor recoveryExecutor; // 恢复执行器，执行具体的恢复逻辑
  @Nullable private CoordinatorGroupCommitter groupCommitter; // 协调器组提交器，可为null，用于批量提交优化

  @BeforeAll // 在所有测试方法执行前运行一次，用于初始化测试环境
  public void beforeAll() throws Exception { // 初始化方法，创建测试所需的表、命名空间和各种组件
    String testName = getTestName(); // 获取测试名称
    initialize(testName); // 调用子类实现的初始化方法

    namespace1 = getNamespaceBaseName() + testName + "1"; // 构建第一个命名空间名称
    namespace2 = getNamespaceBaseName() + testName + "2"; // 构建第二个命名空间名称

    Properties properties = getProperties(testName); // 获取测试属性配置

    // Add testName as a coordinator namespace suffix
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 为协调器命名空间添加测试名称后缀，避免测试间冲突

    StorageFactory factory = StorageFactory.create(properties); // 创建存储工厂
    admin = factory.getStorageAdmin(); // 获取存储管理器
    databaseConfig = new DatabaseConfig(properties); // 创建数据库配置
    consensusCommitConfig = new ConsensusCommitConfig(databaseConfig); // 创建ConsensusCommit配置
    consensusCommitAdmin = new ConsensusCommitAdmin(admin, consensusCommitConfig, false); // 创建ConsensusCommit管理器，false表示不包含元数据
    createTables(); // 创建测试所需的表
    originalStorage = factory.getStorage(); // 获取原始存储实例
    parallelExecutor = new ParallelExecutor(consensusCommitConfig); // 创建并行执行器
  }

  protected void initialize(String testName) throws Exception { // 初始化钩子方法，子类可以重写以执行特定初始化逻辑
  }

  protected String getTestName() { // 获取测试名称的方法，子类可以重写
    return TEST_NAME; // 返回默认测试名称
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，子类必须实现，返回测试所需的属性配置

  protected String getNamespaceBaseName() { // 获取命名空间基础名称的方法
    return NAMESPACE_BASE_NAME; // 返回默认命名空间基础名称
  }

  private void createTables() throws ExecutionException { // 创建测试表的方法，包括协调器表和业务表
    Map<String, String> options = getCreationOptions(); // 获取表创建选项
    consensusCommitAdmin.createCoordinatorTables(true, options); // 创建协调器表，true表示如果不存在则创建
    TableMetadata tableMetadata = // 构建业务表的元数据
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，类型为INT
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为聚类键
            .build(); // 构建元数据对象
    consensusCommitAdmin.createNamespace(namespace1, true, options); // 创建第一个命名空间
    consensusCommitAdmin.createTable(namespace1, TABLE_1, tableMetadata, true, options); // 在第一个命名空间创建第一个表
    consensusCommitAdmin.createNamespace(namespace2, true, options); // 创建第二个命名空间
    consensusCommitAdmin.createTable(namespace2, TABLE_2, tableMetadata, true, options); // 在第二个命名空间创建第二个表
  }

  protected Map<String, String> getCreationOptions() { // 获取表创建选项的方法，子类可以重写
    return Collections.emptyMap(); // 返回空选项集合
  }

  @BeforeEach // 在每个测试方法执行前运行
  public void setUp() throws Exception { // 设置方法，初始化每个测试所需的组件
    truncateTables(); // 清空所有测试表数据
    storage = spy(originalStorage); // 使用spy包装原始存储，以便验证方法调用
    coordinator = spy(new Coordinator(storage, consensusCommitConfig)); // 创建协调器并用spy包装
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器，-1表示不缓存
        new TransactionTableMetadataManager(admin, -1);
    recovery = spy(new RecoveryHandler(storage, coordinator, tableMetadataManager)); // 创建恢复处理器并用spy包装
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 创建恢复执行器
    groupCommitter = CoordinatorGroupCommitter.from(consensusCommitConfig).orElse(null); // 根据配置创建组提交器，如果配置不支持则返回null
    CrudHandler crud = // 创建CRUD处理器，负责读写操作
        new CrudHandler(
            storage,
            recoveryExecutor,
            tableMetadataManager,
            consensusCommitConfig.isIncludeMetadataEnabled(), // 是否包含元数据
            parallelExecutor);
    CommitHandler commit = spy(createCommitHandler(tableMetadataManager, groupCommitter)); // 创建提交处理器并用spy包装
    manager = // 创建ConsensusCommit事务管理器
        new ConsensusCommitManager(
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
      TransactionTableMetadataManager tableMetadataManager,
      @Nullable CoordinatorGroupCommitter groupCommitter) {
    MutationsGrouper mutationsGrouper = new MutationsGrouper(new StorageInfoProvider(admin)); // 创建变更分组器
    if (groupCommitter != null) { // 如果组提交器存在
      return new CommitHandlerWithGroupCommit( // 创建支持组提交的提交处理器
          storage,
          coordinator,
          tableMetadataManager,
          parallelExecutor,
          mutationsGrouper,
          true, // 是否启用前镜像
          false, // 是否启用前镜像ID
          groupCommitter);
    } else { // 如果组提交器不存在
      return new CommitHandler( // 创建普通提交处理器
          storage,
          coordinator,
          tableMetadataManager,
          parallelExecutor,
          mutationsGrouper,
          true, // 是否启用前镜像
          false); // 是否启用前镜像ID
    }
  }

  @AfterEach // 在每个测试方法执行后运行
  public void tearDown() { // 清理方法，释放测试资源
    if (groupCommitter != null) { // 如果组提交器存在
      groupCommitter.close(); // 关闭组提交器
    }
  }

  private void truncateTables() throws ExecutionException { // 清空所有测试表数据的方法
    consensusCommitAdmin.truncateTable(namespace1, TABLE_1); // 清空第一个表
    consensusCommitAdmin.truncateTable(namespace2, TABLE_2); // 清空第二个表
    consensusCommitAdmin.truncateCoordinatorTables(); // 清空协调器表
  }

  @AfterAll // 在所有测试方法执行后运行一次
  public void afterAll() throws Exception { // 清理方法，删除测试表和关闭资源
    dropTables(); // 删除所有测试表
    consensusCommitAdmin.close(); // 关闭ConsensusCommit管理器
    originalStorage.close(); // 关闭原始存储
    parallelExecutor.close(); // 关闭并行执行器
    recoveryExecutor.close(); // 关闭恢复执行器
  }

  private void dropTables() throws ExecutionException { // 删除所有测试表的方法
    consensusCommitAdmin.dropTable(namespace1, TABLE_1); // 删除第一个表
    consensusCommitAdmin.dropNamespace(namespace1); // 删除第一个命名空间
    consensusCommitAdmin.dropTable(namespace2, TABLE_2); // 删除第二个表
    consensusCommitAdmin.dropNamespace(namespace2); // 删除第二个命名空间
    consensusCommitAdmin.dropCoordinatorTables(); // 删除协调器表
  }

  private void populateRecordsWithNullMetadata(String namespace, String table) // 向表中填充不带元数据的记录
      throws ExecutionException {
    for (int i = 0; i < NUM_ACCOUNTS; i++) { // 遍历所有账户
      for (int j = 0; j < NUM_TYPES; j++) { // 遍历所有账户类型
        Put put = // 构建Put操作
            Put.newBuilder()
                .namespace(namespace) // 设置命名空间
                .table(table) // 设置表名
                .partitionKey(Key.ofInt(ACCOUNT_ID, i)) // 设置分区键：账户ID
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, j)) // 设置聚类键：账户类型
                .value(IntColumn.of(BALANCE, INITIAL_BALANCE)) // 设置余额值
                .build(); // 构建Put对象
        storage.put(put); // 执行Put操作，插入记录
      }
    }
  }

  private void populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 填充带有null元数据的已准备记录和协调器状态记录
      DistributedStorage storage,
      String namespace,
      String table,
      TransactionState recordState, // 记录状态
      long preparedAt, // 准备时间戳
      TransactionState coordinatorState) // 协调器状态
      throws ExecutionException, CoordinatorException {
    Put put = // 构建Put操作，插入带有事务元数据的记录
        Put.newBuilder()
            .namespace(namespace) // 设置命名空间
            .table(table) // 设置表名
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 设置分区键
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 设置聚类键
            .value(IntColumn.of(BALANCE, INITIAL_BALANCE)) // 设置余额值
            .value(TextColumn.of(Attribute.ID, ANY_ID_1)) // 设置事务ID属性
            .value(IntColumn.of(Attribute.STATE, recordState.get())) // 设置事务状态属性
            .value(IntColumn.of(Attribute.VERSION, 1)) // 设置版本号属性
            .value(BigIntColumn.of(Attribute.PREPARED_AT, preparedAt)) // 设置准备时间戳属性
            .value(TextColumn.ofNull(Attribute.BEFORE_ID)) // 设置前事务ID为null
            .value(IntColumn.ofNull(Attribute.BEFORE_STATE)) // 设置前事务状态为null
            .value(IntColumn.of(Attribute.BEFORE_VERSION, 0)) // 设置前版本号为0
            .value(BigIntColumn.ofNull(Attribute.BEFORE_PREPARED_AT)) // 设置前准备时间戳为null
            .value(BigIntColumn.ofNull(Attribute.BEFORE_COMMITTED_AT)) // 设置前提交时间戳为null
            .build(); // 构建Put对象
    storage.put(put); // 执行Put操作，插入记录

    if (coordinatorState == null) { // 如果协调器状态为null
      return; // 直接返回，不设置协调器状态
    }
    Coordinator.State state = new Coordinator.State(ANY_ID_1, coordinatorState); // 创建协调器状态对象
    coordinator.putState(state); // 将协调器状态写入协调器表
  }

  private Get prepareGet(int id, int type, String namespace, String table) { // 准备Get操作的方法
    return Get.newBuilder() // 构建Get操作
        .namespace(namespace) // 设置命名空间
        .table(table) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键：账户ID
        .clusteringKey(Key.ofInt(ACCOUNT_TYPE, type)) // 设置聚类键：账户类型
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Get对象
  }

  private List<Get> prepareGets(String namespace, String table) { // 准备多个Get操作的方法
    List<Get> gets = new ArrayList<>(); // 创建Get列表
    IntStream.range(0, NUM_ACCOUNTS) // 遍历所有账户
        .forEach( // 对每个账户
            i ->
                IntStream.range(0, NUM_TYPES) // 遍历所有账户类型
                    .forEach( // 对每个账户类型
                        j -> gets.add(prepareGet(i, j, namespace, table)))); // 添加Get操作到列表
    return gets; // 返回Get操作列表
  }

  private Scan prepareScan(int id, int fromType, int toType, String namespace, String table) { // 准备Scan操作的方法
    return Scan.newBuilder() // 构建Scan操作
        .namespace(namespace) // 设置命名空间
        .table(table) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键：账户ID
        .start(Key.ofInt(ACCOUNT_TYPE, fromType)) // 设置扫描起始聚类键：账户类型
        .end(Key.ofInt(ACCOUNT_TYPE, toType)) // 设置扫描结束聚类键：账户类型
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Scan对象
  }

  private Scan prepareScanAll(String namespace, String table) { // 准备扫描全部记录的Scan操作方法
    return Scan.newBuilder() // 构建Scan操作
        .namespace(namespace) // 设置命名空间
        .table(table) // 设置表名
        .all() // 设置扫描所有记录
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Scan对象
  }

  private Put preparePut(int id, int type, String namespace, String table) { // 准备Put操作的方法（不带值）
    return Put.newBuilder() // 构建Put操作
        .namespace(namespace) // 设置命名空间
        .table(table) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键：账户ID
        .clusteringKey(Key.ofInt(ACCOUNT_TYPE, type)) // 设置聚类键：账户类型
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Put对象
  }

  private Put preparePut(int id, int type, int balance, String namespace, String table) { // 准备Put操作的方法（带余额值）
    return Put.newBuilder() // 构建Put操作
        .namespace(namespace) // 设置命名空间
        .table(table) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键：账户ID
        .clusteringKey(Key.ofInt(ACCOUNT_TYPE, type)) // 设置聚类键：账户类型
        .value(IntColumn.of(BALANCE, balance)) // 设置余额值
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Put对象
  }

  private List<Put> preparePuts(String namespace, String table) { // 准备多个Put操作的方法
    List<Put> puts = new ArrayList<>(); // 创建Put列表
    IntStream.range(0, NUM_ACCOUNTS) // 遍历所有账户
        .forEach( // 对每个账户
            i ->
                IntStream.range(0, NUM_TYPES) // 遍历所有账户类型
                    .forEach( // 对每个账户类型
                        j -> puts.add(preparePut(i, j, namespace, table)))); // 添加Put操作到列表
    return puts; // 返回Put操作列表
  }

  private Delete prepareDelete(int id, int type, String namespace, String table) { // 准备Delete操作的方法
    return Delete.newBuilder() // 构建Delete操作
        .namespace(namespace) // 设置命名空间
        .table(table) // 设置表名
        .partitionKey(Key.ofInt(ACCOUNT_ID, id)) // 设置分区键：账户ID
        .clusteringKey(Key.ofInt(ACCOUNT_TYPE, type)) // 设置聚类键：账户类型
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
        .build(); // 构建Delete对象
  }

  private List<Delete> prepareDeletes(String namespace, String table) { // 准备多个Delete操作的方法
    List<Delete> deletes = new ArrayList<>(); // 创建Delete列表
    IntStream.range(0, NUM_ACCOUNTS) // 遍历所有账户
        .forEach( // 对每个账户
            i ->
                IntStream.range(0, NUM_TYPES) // 遍历所有账户类型
                    .forEach( // 对每个账户类型
                        j -> deletes.add(prepareDelete(i, j, namespace, table)))); // 添加Delete操作到列表
    return deletes; // 返回Delete操作列表
  }

  private int getBalance(Result result) { // 从结果中获取余额值的方法
    assertThat(result.getColumns()).containsKey(BALANCE); // 断言结果包含余额列
    assertThat(result.getColumns().get(BALANCE).hasNullValue()).isFalse(); // 断言余额值不为null
    return result.getColumns().get(BALANCE).getIntValue(); // 返回余额的整数值
  }

  private DistributedTransaction prepareTransfer( // 准备转账事务的方法
      int fromId, // 转出账户ID
      String fromNamespace, // 转出命名空间
      String fromTable, // 转出表名
      int toId, // 转入账户ID
      String toNamespace, // 转入命名空间
      String toTable, // 转入表名
      int amount) // 转账金额
      throws TransactionException {
    boolean differentTables = toNamespace.equals(fromNamespace) || !toTable.equals(fromTable); // 判断是否为不同表（逻辑有误，应该是!toNamespace.equals(fromNamespace) || !toTable.equals(fromTable)）

    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    List<Get> fromGets = prepareGets(fromNamespace, fromTable); // 准备转出账户的Get操作列表
    List<Get> toGets = differentTables ? prepareGets(toNamespace, toTable) : fromGets; // 准备转入账户的Get操作列表，如果表不同则重新准备
    Optional<Result> fromResult = transaction.get(fromGets.get(fromId)); // 执行转出账户的Get操作
    assertThat(fromResult).isPresent(); // 断言转出账户存在
    int fromBalance = getBalance(fromResult.get()) - amount; // 计算转出后的余额
    Optional<Result> toResult = transaction.get(toGets.get(toId)); // 执行转入账户的Get操作
    assertThat(toResult).isPresent(); // 断言转入账户存在
    int toBalance = getBalance(toResult.get()) + amount; // 计算转入后的余额

    List<Put> fromPuts = preparePuts(fromNamespace, fromTable); // 准备转出账户的Put操作列表
    List<Put> toPuts = differentTables ? preparePuts(toNamespace, toTable) : fromPuts; // 准备转入账户的Put操作列表，如果表不同则重新准备
    Put fromPut = // 构建转出账户的Put操作
        Put.newBuilder(fromPuts.get(fromId)).value(IntColumn.of(BALANCE, fromBalance)).build(); // 设置转出后的余额
    Put toPut = Put.newBuilder(toPuts.get(toId)).value(IntColumn.of(BALANCE, toBalance)).build(); // 构建转入账户的Put操作，设置转入后的余额
    transaction.put(fromPut); // 执行转出账户的Put操作
    transaction.put(toPut); // 执行转入账户的Put操作

    return transaction; // 返回准备好的事务
  }

  private DistributedTransaction prepareDeletes( // 准备删除事务的方法
      int one, // 第一个删除的账户ID
      String namespace, // 第一个账户的命名空间
      String table, // 第一个账户的表名
      int another, // 第二个删除的账户ID
      String anotherNamespace, // 第二个账户的命名空间
      String anotherTable) // 第二个账户的表名
      throws TransactionException {
    boolean differentTables = !table.equals(anotherTable); // 判断是否为不同表

    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    List<Get> gets = prepareGets(namespace, table); // 准备第一个账户的Get操作列表
    List<Get> anotherGets = differentTables ? prepareGets(anotherNamespace, anotherTable) : gets; // 准备第二个账户的Get操作列表，如果表不同则重新准备
    transaction.get(gets.get(one)); // 执行第一个账户的Get操作
    transaction.get(anotherGets.get(another)); // 执行第二个账户的Get操作

    List<Delete> deletes = prepareDeletes(namespace, table); // 准备第一个账户的Delete操作列表
    List<Delete> anotherDeletes = // 准备第二个账户的Delete操作列表
        differentTables ? prepareDeletes(anotherNamespace, anotherTable) : deletes; // 如果表不同则重新准备
    transaction.delete(deletes.get(one)); // 执行第一个账户的Delete操作
    transaction.delete(anotherDeletes.get(another)); // 执行第二个账户的Delete操作

    return transaction; // 返回准备好的事务
  }

  @Test // 测试方法注解
  public void get_GetGivenForCommittedRecord_ShouldReturnRecord() // 测试：Get操作读取已提交记录时应该返回记录
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作

    // Act
    Optional<Result> result = transaction.get(get); // 执行Get操作
    transaction.commit(); // 提交事务

    // Assert
    assertThat(result.isPresent()).isTrue(); // 断言结果存在
    Assertions.assertThat( // 断言事务状态为COMMITTED
            ((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState())
        .isEqualTo(TransactionState.COMMITTED);
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForCommittedRecord_ShouldReturnRecord() // 测试：Scan操作扫描已提交记录时应该返回记录
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作

    // Act
    List<Result> results = transaction.scan(scan); // 执行Scan操作
    transaction.commit(); // 提交事务

    // Assert
    assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
    Assertions.assertThat( // 断言事务状态为COMMITTED
            ((TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult()).getState())
        .isEqualTo(TransactionState.COMMITTED);
  }

  @Test // 测试方法注解
  public void getScanner_ScanGivenForCommittedRecord_ShouldReturnRecord() // 测试：getScanner方法扫描已提交记录时应该返回记录
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作

    // Act
    List<Result> results; // 声明结果列表
    try (TransactionCrudOperable.Scanner scanner = transaction.getScanner(scan)) { // 获取扫描器，使用try-with-resources确保资源释放
      results = scanner.all(); // 执行扫描，获取所有结果
    }
    transaction.commit(); // 提交事务

    // Assert
    assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
    Assertions.assertThat( // 断言事务状态为COMMITTED
            ((TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult()).getState())
        .isEqualTo(TransactionState.COMMITTED);
  }

  @Test // 测试方法注解
  public void get_CalledTwice_ShouldReturnFromSnapshotInSecondTime() // 测试：Get操作被调用两次时，第二次应该从快照返回结果
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作

    // Act
    Optional<Result> result1 = transaction.get(get); // 第一次执行Get操作
    Optional<Result> result2 = transaction.get(get); // 第二次执行Get操作
    transaction.commit(); // 提交事务

    // Assert
    verify(storage).get(any(Get.class)); // 验证只调用了一次底层存储的get方法
    assertThat(result1).isEqualTo(result2); // 断言两次结果相等
  }

  private void selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward( // 测试：当记录状态为PREPARED且协调器状态为COMMITTED时，应该执行前滚操作
      Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入PREPARED状态的记录和COMMITTED状态的协调器记录
        storage,
        namespace1,
        TABLE_1,
        TransactionState.PREPARED, // 记录状态为PREPARED
        current, // 准备时间
        TransactionState.COMMITTED); // 协调器状态为COMMITTED
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果
    if (s instanceof Get) { // 如果是Get操作
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果是Scan操作
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isEqualTo(ANY_ID_1); // 断言事务ID匹配
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
    assertThat(result.getVersion()).isEqualTo(1); // 断言版本号为1
    assertThat(result.getCommittedAt()).isGreaterThan(0); // 断言提交时间大于0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了recover方法
    verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了rollforwardRecord方法
  }

  @Test // 测试方法注解
  public void get_GetGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：Get操作读取PREPARED状态记录且协调器状态为COMMITTED时，应该执行前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward(get); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：Scan操作扫描PREPARED状态记录且协调器状态为COMMITTED时，应该执行前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward(scan); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：scanAll操作扫描PREPARED状态记录且协调器状态为COMMITTED时，应该执行前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward(scanAll); // 调用通用测试方法
  }

  private void selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback( // 测试：当记录状态为PREPARED且协调器状态为ABORTED时，应该执行回滚操作
      Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入PREPARED状态的记录和ABORTED状态的协调器记录
        storage, namespace1, TABLE_1, TransactionState.PREPARED, current, TransactionState.ABORTED);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果
    if (s instanceof Get) { // 如果是Get操作
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果是Scan操作
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为null
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了recover方法
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了rollbackRecord方法
  }

  @Test // 测试方法注解
  public void get_GetGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() // 测试：Get操作读取PREPARED状态记录且协调器状态为ABORTED时，应该执行回滚
      throws TransactionException, ExecutionException, CoordinatorException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback(get); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() // 测试：Scan操作扫描PREPARED状态记录且协调器状态为ABORTED时，应该执行回滚
      throws TransactionException, ExecutionException, CoordinatorException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback(scan); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() // 测试：scanAll操作扫描PREPARED状态记录且协调器状态为ABORTED时，应该执行回滚
      throws TransactionException, ExecutionException, CoordinatorException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback(scanAll); // 调用通用测试方法
  }

  private void
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 测试：当记录状态为PREPARED且协调器状态不存在且未过期时，不应该中止事务
          Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long prepared_at = System.currentTimeMillis(); // 获取当前时间戳作为准备时间
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入PREPARED状态的记录，协调器状态为null
        storage, namespace1, TABLE_1, TransactionState.PREPARED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    assertThatThrownBy( // 断言抛出异常
            () -> {
              if (s instanceof Get) { // 如果是Get操作
                transaction.get((Get) s); // 执行Get操作
              } else { // 如果是Scan操作
                transaction.scan((Scan) s); // 执行Scan操作
              }
            })
        .isInstanceOf(UncommittedRecordException.class); // 断言抛出UncommittedRecordException异常

    transaction.rollback(); // 回滚事务

    // Assert
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证未调用recover方法
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证未调用rollbackRecord方法
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 验证未调用putState方法
  }

  @Test // 测试方法注解
  public void
      get_GetGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction() // 测试：Get操作读取PREPARED状态记录且协调器状态不存在且未过期时，不应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 测试方法注解
  public void
      scan_ScanGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction() // 测试：Scan操作扫描PREPARED状态记录且协调器状态不存在且未过期时，不应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        scan);
  }

  @Test // 测试方法注解
  public void
      scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction() // 测试：scanAll操作扫描PREPARED状态记录且协调器状态不存在且未过期时，不应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  private void
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 测试：当记录状态为PREPARED且协调器状态不存在且已过期时，应该中止事务
          Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 计算过期时间戳：当前时间减去事务生命周期再减1毫秒
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入PREPARED状态的记录，准备时间为过期时间，协调器状态为null
        storage, namespace1, TABLE_1, TransactionState.PREPARED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果
    if (s instanceof Get) { // 如果是Get操作
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果是Scan操作
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为null
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了recover方法
    verify(coordinator).putState(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 验证将协调器状态设置为ABORTED
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了rollbackRecord方法
  }

  @Test // 测试方法注解
  public void get_GetGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：Get操作读取PREPARED状态记录且协调器状态不存在且已过期时，应该中止事务
      throws ExecutionException, CoordinatorException, TransactionException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 测试方法注解
  public void
      scan_ScanGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：Scan操作扫描PREPARED状态记录且协调器状态不存在且已过期时，应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        scan);
  }

  @Test // 测试方法注解
  public void
      scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：scanAll操作扫描PREPARED状态记录且协调器状态不存在且已过期时，应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  private void selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward( // 测试：当记录状态为DELETED且协调器状态为COMMITTED时，应该执行前滚操作
      Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入DELETED状态的记录和COMMITTED状态的协调器记录
        storage,
        namespace1,
        TABLE_1,
        TransactionState.DELETED, // 记录状态为DELETED
        current, // 准备时间
        TransactionState.COMMITTED); // 协调器状态为COMMITTED
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    if (s instanceof Get) { // 如果是Get操作
      assertThat(transaction.get((Get) s).isPresent()).isFalse(); // 断言Get结果不存在
    } else { // 如果是Scan操作
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(0); // 断言返回0条记录
    }

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了recover方法
    verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了rollforwardRecord方法
  }

  @Test // 测试方法注解
  public void get_GetGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：Get操作读取DELETED状态记录且协调器状态为COMMITTED时，应该执行前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward(get); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：Scan操作扫描DELETED状态记录且协调器状态为COMMITTED时，应该执行前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward(scan); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试：scanAll操作扫描DELETED状态记录且协调器状态为COMMITTED时，应该执行前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward(scanAll); // 调用通用测试方法
  }

  private void selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback( // 测试：当记录状态为DELETED且协调器状态为ABORTED时，应该执行回滚操作
      Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入DELETED状态的记录和ABORTED状态的协调器记录
        storage, namespace1, TABLE_1, TransactionState.DELETED, current, TransactionState.ABORTED);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果
    if (s instanceof Get) { // 如果是Get操作
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果是Scan操作
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为null
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了recover方法
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了rollbackRecord方法
  }

  @Test // 测试方法注解
  public void get_GetGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() // 测试：Get操作读取DELETED状态记录且协调器状态为ABORTED时，应该执行回滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback(get); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() // 测试：Scan操作扫描DELETED状态记录且协调器状态为ABORTED时，应该执行回滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback(scan); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() // 测试：scanAll操作扫描DELETED状态记录且协调器状态为ABORTED时，应该执行回滚
      throws ExecutionException, CoordinatorException, TransactionException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback(scanAll); // 调用通用测试方法
  }

  private void
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 测试：当记录状态为DELETED且协调器状态不存在且未过期时，不应该中止事务
          Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long prepared_at = System.currentTimeMillis(); // 获取当前时间戳作为准备时间
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入DELETED状态的记录，协调器状态为null
        storage, namespace1, TABLE_1, TransactionState.DELETED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    assertThatThrownBy( // 断言抛出异常
            () -> {
              if (s instanceof Get) { // 如果是Get操作
                transaction.get((Get) s); // 执行Get操作
              } else { // 如果是Scan操作
                transaction.scan((Scan) s); // 执行Scan操作
              }
            })
        .isInstanceOf(UncommittedRecordException.class); // 断言抛出UncommittedRecordException异常

    transaction.rollback(); // 回滚事务

    // Assert
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证未调用recover方法
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证未调用rollbackRecord方法
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 验证未调用putState方法
  }

  @Test // 测试方法注解
  public void
      get_GetGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction() // 测试：Get操作读取DELETED状态记录且协调器状态不存在且未过期时，不应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 测试方法注解
  public void
      scan_ScanGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction() // 测试：Scan操作扫描DELETED状态记录且协调器状态不存在且未过期时，不应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        scan);
  }

  @Test // 测试方法注解
  public void
      scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction() // 测试：scanAll操作扫描DELETED状态记录且协调器状态不存在且未过期时，不应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  private void
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 测试：当记录状态为DELETED且协调器状态不存在且已过期时，应该中止事务
          Selection s) throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 计算过期时间戳：当前时间减去事务生命周期再减1毫秒
    populatePreparedRecordWithNullMetadataAndCoordinatorStateRecord( // 准备测试数据：插入DELETED状态的记录，准备时间为过期时间，协调器状态为null
        storage, namespace1, TABLE_1, TransactionState.DELETED, prepared_at, null);
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    TransactionResult result; // 声明事务结果
    if (s instanceof Get) { // 如果是Get操作
      Optional<Result> r = transaction.get((Get) s); // 执行Get操作
      assertThat(r).isPresent(); // 断言结果存在
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    } else { // 如果是Scan操作
      List<Result> results = transaction.scan((Scan) s); // 执行Scan操作
      assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 获取原始事务结果
    }

    assertThat(result.getId()).isNull(); // 断言事务ID为null
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
    assertThat(result.getVersion()).isEqualTo(0); // 断言版本号为0
    assertThat(result.getCommittedAt()).isEqualTo(0); // 断言提交时间为0

    transaction.commit(); // 提交事务

    // Wait for the recovery to complete
    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    // Assert
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 验证调用了recover方法
    verify(coordinator).putState(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 验证将协调器状态设置为ABORTED
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 验证调用了rollbackRecord方法
  }

  @Test // 测试方法注解
  public void get_GetGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：Get操作读取DELETED状态记录且协调器状态不存在且已过期时，应该中止事务
      throws ExecutionException, CoordinatorException, TransactionException {
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        get);
  }

  @Test // 测试方法注解
  public void
      scan_ScanGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：Scan操作扫描DELETED状态记录且协调器状态不存在且已过期时，应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 准备Scan操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        scan);
  }

  @Test // 测试方法注解
  public void
      scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试：scanAll操作扫描DELETED状态记录且协调器状态不存在且已过期时，应该中止事务
          throws ExecutionException, CoordinatorException, TransactionException {
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备scanAll操作
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        scanAll);
  }

  @Test // 测试方法注解
  public void getThenScanAndGet_CommitHappenedInBetween_OnlyGetShouldReadRepeatably() // 测试：在Get和Scan之间发生提交时，只有Get应该可重复读取
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录

    DistributedTransaction transaction1 = manager.begin(); // 开始第一个事务
    Optional<Result> result1 = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 第一个事务执行Get操作

    DistributedTransaction transaction2 = manager.begin(); // 开始第二个事务
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 第二个事务执行Get操作
    transaction2.put(preparePut(0, 0, 2, namespace1, TABLE_1)); // 第二个事务执行Put操作，更新余额为2
    transaction2.commit(); // 提交第二个事务

    // Act
    Result result2 = transaction1.scan(prepareScan(0, 0, 0, namespace1, TABLE_1)).get(0); // 第一个事务执行Scan操作
    Optional<Result> result3 = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 第一个事务再次执行Get操作
    transaction1.commit(); // 提交第一个事务

    // Assert
    assertThat(result1).isPresent(); // 断言第一次Get结果存在
    assertThat(result1.get()).isNotEqualTo(result2); // 断言第一次Get结果与Scan结果不相等
    assertThat(result2.getInt(BALANCE)).isEqualTo(2); // 断言Scan结果中的余额为2（读取到已提交的值）
    assertThat(result1).isEqualTo(result3); // 断言两次Get结果相等（可重复读）
  }

  @Test // 测试方法注解
  public void putAndCommit_PutGivenForExistingAfterRead_ShouldUpdateRecord() // 测试：在读取已存在记录后执行Put操作并提交，应该更新记录
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    Optional<Result> result = transaction.get(get); // 执行Get操作
    assertThat(result).isPresent(); // 断言结果存在
    int expected = getBalance(result.get()) + 100; // 计算期望的余额值：当前余额加100
    Put put = preparePut(0, 0, expected, namespace1, TABLE_1); // 准备Put操作，设置新的余额值
    transaction.put(put); // 执行Put操作
    transaction.commit(); // 提交事务

    // Assert
    DistributedTransaction another = manager.begin(); // 开始另一个事务
    Optional<Result> r = another.get(get); // 执行Get操作
    another.commit(); // 提交事务

    assertThat(r).isPresent(); // 断言结果存在
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    assertThat(getBalance(actual)).isEqualTo(expected); // 断言余额等于期望值
    Assertions.assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
    assertThat(actual.getVersion()).isEqualTo(1); // 断言版本号为1
  }

  @Test // 测试方法注解
  public void putAndCommit_PutWithImplicitPreReadEnabledGivenForExisting_ShouldUpdateRecord() // 测试：对已存在记录执行启用隐式预读的Put操作并提交，应该更新记录
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录

    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    int expected = INITIAL_BALANCE + 100; // 计算期望的余额值：初始余额加100
    Put put = // 准备Put操作，启用隐式预读
        Put.newBuilder(preparePut(0, 0, expected, namespace1, TABLE_1))
            .enableImplicitPreRead() // 启用隐式预读，Put操作会先读取记录
            .build(); // 构建Put对象
    transaction.put(put); // 执行Put操作
    transaction.commit(); // 提交事务

    // Assert
    DistributedTransaction another = manager.begin(); // 开始另一个事务
    Optional<Result> r = another.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行Get操作
    another.commit(); // 提交事务

    assertThat(r).isPresent(); // 断言结果存在
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取原始事务结果
    assertThat(getBalance(actual)).isEqualTo(expected); // 断言余额等于期望值
    Assertions.assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 断言事务状态为COMMITTED
    assertThat(actual.getVersion()).isEqualTo(1); // 断言版本号为1
  }

  private void putAndCommit_GetsAndPutsGiven_ShouldCommitProperly( // 测试：执行多个Get和Put操作并提交，应该正确提交
      String fromNamespace, String fromTable, String toNamespace, String toTable) // 参数：转出命名空间、转出表、转入命名空间、转入表
      throws TransactionException, ExecutionException {
    // Arrange
    boolean differentTables = !fromNamespace.equals(toNamespace) || !fromTable.equals(toTable); // 判断是否为不同表

    populateRecordsWithNullMetadata(fromNamespace, fromTable); // 向转出表填充测试数据
    if (differentTables) { // 如果是不同表
      populateRecordsWithNullMetadata(toNamespace, toTable); // 向转入表填充测试数据
    }

    List<Get> fromGets = prepareGets(fromNamespace, fromTable); // 准备转出账户的Get操作列表
    List<Get> toGets = differentTables ? prepareGets(toNamespace, toTable) : fromGets; // 准备转入账户的Get操作列表

    int amount = 100; // 转账金额
    int fromBalance = INITIAL_BALANCE - amount; // 转出后的余额
    int toBalance = INITIAL_BALANCE + amount; // 转入后的余额
    int from = 0; // 转出账户索引
    int to = NUM_TYPES; // 转入账户索引

    // Act
    prepareTransfer(from, fromNamespace, fromTable, to, toNamespace, toTable, amount).commit(); // 执行转账操作并提交

    // Assert
    DistributedTransaction another = manager.begin(); // 开始另一个事务
    Optional<Result> fromResult = another.get(fromGets.get(from)); // 执行转出账户的Get操作
    assertThat(fromResult).isPresent(); // 断言结果存在
    assertThat(fromResult.get().getColumns()).containsKey(BALANCE); // 断言结果包含余额列
    assertThat(fromResult.get().getInt(BALANCE)).isEqualTo(fromBalance); // 断言转出账户余额正确
    Optional<Result> toResult = another.get(toGets.get(to)); // 执行转入账户的Get操作
    assertThat(toResult).isPresent(); // 断言结果存在
    assertThat(toResult.get().getColumns()).containsKey(BALANCE); // 断言结果包含余额列
    assertThat(toResult.get().getInt(BALANCE)).isEqualTo(toBalance); // 断言转入账户余额正确
    another.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void putAndCommit_GetsAndPutsForSameTableGiven_ShouldCommitProperly() // 测试：对同一表执行多个Get和Put操作并提交，应该正确提交
      throws TransactionException, ExecutionException {
    putAndCommit_GetsAndPutsGiven_ShouldCommitProperly(namespace1, TABLE_1, namespace1, TABLE_1); // 调用通用测试方法，传入同一表
  }

  @Test // 测试方法注解
  public void putAndCommit_GetsAndPutsForDifferentTablesGiven_ShouldCommitProperly() // 测试：对不同表执行多个Get和Put操作并提交，应该正确提交
      throws TransactionException, ExecutionException {
    putAndCommit_GetsAndPutsGiven_ShouldCommitProperly(namespace1, TABLE_1, namespace2, TABLE_2); // 调用通用测试方法，传入不同表
  }

  @Test // 测试方法注解
  public void commit_DeleteGivenForExistingAfterRead_ShouldDeleteRecord() // 测试：在读取已存在记录后执行Delete操作并提交，应该删除记录
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备Get操作
    Delete delete = prepareDelete(0, 0, namespace1, TABLE_1); // 准备Delete操作
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务

    // Act
    Optional<Result> result = transaction.get(get); // 执行Get操作
    transaction.delete(delete); // 执行Delete操作
    transaction.commit(); // 提交事务

    // Assert
    assertThat(result.isPresent()).isTrue(); // 断言Get结果存在
    DistributedTransaction another = manager.begin(); // 开始另一个事务
    assertThat(another.get(get).isPresent()).isFalse(); // 断言Get结果不存在（记录已被删除）
    another.commit(); // 提交事务
  }

  private void commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth( // 测试：对已存在记录执行非冲突的Delete操作并提交，应该两个都提交成功
      String namespace1, String table1, String namespace2, String table2) // 参数：第一个命名空间、第一个表、第二个命名空间、第二个表
      throws TransactionException, ExecutionException {
    // Arrange
    boolean differentTables = !namespace1.equals(namespace2) || !table1.equals(table2); // 判断是否为不同表

    int account1 = 0; // 第一个账户索引
    int account2 = NUM_TYPES; // 第二个账户索引
    int account3 = NUM_TYPES * 2; // 第三个账户索引
    int account4 = NUM_TYPES * 3; // 第四个账户索引

    populateRecordsWithNullMetadata(namespace1, table1); // 向第一个表填充测试数据
    if (differentTables) { // 如果是不同表
      populateRecordsWithNullMetadata(namespace2, table2); // 向第二个表填充测试数据
    }

    DistributedTransaction transaction = // 准备第一个删除事务
        prepareDeletes(account1, namespace1, table1, account2, namespace2, table2);

    // Act
    assertThatCode( // 断言第一个删除操作不会抛出异常
            () ->
                prepareDeletes(account3, namespace2, table2, account4, namespace1, table1).commit()) // 准备第二个删除事务并提交
        .doesNotThrowAnyException(); // 断言不抛出任何异常

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 断言第一个事务提交不抛出任何异常

    // Assert
    List<Get> gets1 = prepareGets(namespace1, table1); // 准备第一个表的Get操作列表
    List<Get> gets2 = differentTables ? prepareGets(namespace2, table2) : gets1; // 准备第二个表的Get操作列表
    DistributedTransaction another = manager.begin(); // 开始另一个事务
    assertThat(another.get(gets1.get(account1)).isPresent()).isFalse(); // 断言第一个账户不存在（已被删除）
    assertThat(another.get(gets2.get(account2)).isPresent()).isFalse(); // 断言第二个账户不存在（已被删除）
    assertThat(another.get(gets2.get(account3)).isPresent()).isFalse(); // 断言第三个账户不存在（已被删除）
    assertThat(another.get(gets1.get(account4)).isPresent()).isFalse(); // 断言第四个账户不存在（已被删除）
    another.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void commit_NonConflictingDeletesForSameTableGivenForExisting_ShouldCommitBoth() // 测试：对同一表中已存在记录执行非冲突的Delete操作并提交，应该两个都提交成功
      throws TransactionException, ExecutionException {
    commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth( // 调用通用测试方法
        namespace1, TABLE_1, namespace1, TABLE_1); // 传入同一表
  }

  @Test // 测试方法注解
  public void commit_NonConflictingDeletesForDifferentTablesGivenForExisting_ShouldCommitBoth() // 测试：对不同表中已存在记录执行非冲突的Delete操作并提交，应该两个都提交成功
      throws TransactionException, ExecutionException {
    commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth( // 调用通用测试方法
        namespace1, TABLE_1, namespace2, TABLE_2); // 传入不同表
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForCommittedRecord_ShouldReturnRecord() // 测试：scanAll操作扫描已提交记录时应该返回记录
      throws TransactionException, ExecutionException {
    // Arrange
    populateRecordsWithNullMetadata(namespace1, TABLE_1); // 准备测试数据：向表中填充不带元数据的记录
    DistributedTransaction transaction = manager.begin(); // 开始一个新事务
    Scan scanAll = Scan.newBuilder(prepareScanAll(namespace1, TABLE_1)).limit(1).build(); // 准备scanAll操作，限制返回1条记录

    // Act
    List<Result> results = transaction.scan(scanAll); // 执行scanAll操作
    transaction.commit(); // 提交事务

    // Assert
    assertThat(results.size()).isEqualTo(1); // 断言返回1条记录
    Assertions.assertThat( // 断言事务状态为COMMITTED
            ((TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult()).getState())
        .isEqualTo(TransactionState.COMMITTED);
  }
}