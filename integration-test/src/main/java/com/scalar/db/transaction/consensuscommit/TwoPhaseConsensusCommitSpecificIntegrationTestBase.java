package com.scalar.db.transaction.consensuscommit; // 两阶段提交共识提交事务的专用集成测试基类包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入断言工具类的方法
import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入断言工具类的方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入断言工具类的方法
import static org.assertj.core.api.Assertions.catchThrowable; // 静态导入断言工具类的方法

import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口
import com.scalar.db.api.Get; // 导入获取操作类
import com.scalar.db.api.Put; // 导入插入/更新操作类
import com.scalar.db.api.Result; // 导入查询结果类
import com.scalar.db.api.Scan; // 导入扫描操作类
import com.scalar.db.api.TableMetadata; // 导入表元数据类
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入两阶段提交事务接口
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常
import com.scalar.db.exception.transaction.PreparationConflictException; // 导入准备冲突异常
import com.scalar.db.exception.transaction.PreparationException; // 导入准备异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.exception.transaction.ValidationException; // 导入验证异常
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.Key; // 导入键类
import com.scalar.db.service.StorageFactory; // 导入存储工厂类
import com.scalar.db.transaction.consensuscommit.Coordinator.State; // 导入协调器状态类
import java.util.Collections; // 导入集合工具类
import java.util.List; // 导入列表接口
import java.util.Map; // 导入映射接口
import java.util.Optional; // 导入可选值类
import java.util.Properties; // 导入属性类
import org.assertj.core.api.Assertions; // 导入断言工具类
import org.junit.jupiter.api.AfterAll; // 导入测试后所有测试执行后的注解
import org.junit.jupiter.api.BeforeAll; // 导入测试前所有测试执行前的注解
import org.junit.jupiter.api.BeforeEach; // 导入每个测试方法执行前的注解
import org.junit.jupiter.api.Test; // 导入测试方法注解
import org.junit.jupiter.api.TestInstance; // 导入测试实例生命周期注解

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为每个测试类一个实例
public abstract class TwoPhaseConsensusCommitSpecificIntegrationTestBase { // 两阶段提交共识提交事务的专用集成测试基类

  private static final String TEST_NAME = "2pcc"; // 测试名称常量
  private static final String NAMESPACE_1 = "int_test_" + TEST_NAME + "1"; // 第一个命名空间常量
  private static final String NAMESPACE_2 = "int_test_" + TEST_NAME + "2"; // 第二个命名空间常量
  private static final String TABLE_1 = "tx_test_table1"; // 第一个表名常量
  private static final String TABLE_2 = "tx_test_table2"; // 第二个表名常量
  private static final String ACCOUNT_ID = "account_id"; // 账户ID列名常量
  private static final String ACCOUNT_TYPE = "account_type"; // 账户类型列名常量
  private static final String BALANCE = "balance"; // 余额列名常量
  private static final int INITIAL_BALANCE = 1000; // 初始余额常量
  private static final int NUM_ACCOUNTS = 4; // 账户数量常量
  private static final int NUM_TYPES = 4; // 账户类型数量常量
  private static final String ANY_ID_1 = "id1"; // 任意ID常量1
  private static final String ANY_ID_2 = "id2"; // 任意ID常量2

  private TwoPhaseConsensusCommitManager manager1; // 第一个两阶段提交共识提交管理器实例
  private TwoPhaseConsensusCommitManager manager2; // 第二个两阶段提交共识提交管理器实例
  private DistributedStorage storage1; // 第一个分布式存储实例
  private DistributedStorage storage2; // 第二个分布式存储实例
  private ConsensusCommitAdmin consensusCommitAdmin1; // 第一个共识提交管理实例
  private ConsensusCommitAdmin consensusCommitAdmin2; // 第二个共识提交管理实例
  private Coordinator coordinatorForStorage1; // 第一个存储的协调器实例
  private String namespace1; // 第一个命名空间变量
  private String namespace2; // 第二个命名空间变量

  @BeforeAll // 在所有测试方法执行前执行一次
  public void beforeAll() throws Exception { // 测试类初始化方法
    initialize(); // 调用子类实现的初始化方法
    Properties properties1 = getProperties1(TEST_NAME); // 获取第一个配置属性
    // Add testName as a coordinator namespace suffix // 将测试名称作为协调器命名空间后缀添加
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties1, TEST_NAME); // 添加协调器命名空间后缀

    Properties properties2 = getProperties2(TEST_NAME); // 获取第二个配置属性
    // Add testName as a coordinator namespace suffix // 将测试名称作为协调器命名空间后缀添加
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties2, TEST_NAME); // 添加协调器命名空间后缀

    namespace1 = getNamespace1(); // 获取第一个命名空间
    namespace2 = getNamespace2(); // 获取第二个命名空间
    StorageFactory factory1 = StorageFactory.create(properties1); // 创建第一个存储工厂
    StorageFactory factory2 = StorageFactory.create(properties2); // 创建第二个存储工厂
    DistributedStorageAdmin admin1 = factory1.getStorageAdmin(); // 获取第一个存储管理器
    DistributedStorageAdmin admin2 = factory2.getStorageAdmin(); // 获取第二个存储管理器
    DatabaseConfig databaseConfig1 = new DatabaseConfig(properties1); // 创建第一个数据库配置
    DatabaseConfig databaseConfig2 = new DatabaseConfig(properties2); // 创建第二个数据库配置
    ConsensusCommitConfig consensusCommitConfig1 = new ConsensusCommitConfig(databaseConfig1); // 创建第一个共识提交配置
    ConsensusCommitConfig consensusCommitConfig2 = new ConsensusCommitConfig(databaseConfig2); // 创建第二个共识提交配置
    consensusCommitAdmin1 = new ConsensusCommitAdmin(admin1, consensusCommitConfig1, false); // 创建第一个共识提交管理器
    consensusCommitAdmin2 = new ConsensusCommitAdmin(admin2, consensusCommitConfig2, false); // 创建第二个共识提交管理器
    createTables(); // 创建测试所需的表
    storage1 = factory1.getStorage(); // 获取第一个存储实例
    storage2 = factory2.getStorage(); // 获取第二个存储实例
    manager1 = new TwoPhaseConsensusCommitManager(storage1, admin1, databaseConfig1); // 创建第一个两阶段提交管理器
    manager2 = new TwoPhaseConsensusCommitManager(storage2, admin2, databaseConfig2); // 创建第二个两阶段提交管理器
    coordinatorForStorage1 = new Coordinator(storage1, consensusCommitConfig1); // 创建第一个存储的协调器
  }

  protected void initialize() throws Exception {} // 初始化方法,由子类可选实现

  protected abstract Properties getProperties1(String testName); // 获取第一个配置属性的抽象方法

  protected Properties getProperties2(String testName) { // 获取第二个配置属性的方法
    return getProperties1(testName); // 默认返回与第一个相同的配置
  }

  protected String getNamespace1() { // 获取第一个命名空间的方法
    return NAMESPACE_1; // 返回第一个命名空间常量
  }

  protected String getNamespace2() { // 获取第二个命名空间的方法
    return NAMESPACE_2; // 返回第二个命名空间常量
  }

  private void createTables() throws ExecutionException { // 创建测试表的私有方法
    Map<String, String> options = getCreationOptions(); // 获取创建选项
    consensusCommitAdmin1.createCoordinatorTables(true, options); // 创建协调器表
    TableMetadata tableMetadata = // 构建表元数据
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列为整数类型
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列为整数类型
            .addColumn(BALANCE, DataType.INT) // 添加余额列为整数类型
            .addPartitionKey(ACCOUNT_ID) // 添加账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 添加账户类型为聚类键
            .build(); // 构建表元数据
    consensusCommitAdmin1.createNamespace(namespace1, true, options); // 创建第一个命名空间
    consensusCommitAdmin1.createTable(namespace1, TABLE_1, tableMetadata, true, options); // 在第一个命名空间创建第一个表
    consensusCommitAdmin2.createNamespace(namespace2, true, options); // 创建第二个命名空间
    consensusCommitAdmin2.createTable(namespace2, TABLE_2, tableMetadata, true, options); // 在第二个命名空间创建第二个表
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项的方法
    return Collections.emptyMap(); // 返回空的创建选项
  }

  @BeforeEach // 在每个测试方法执行前执行
  public void setUp() throws Exception { // 测试方法设置方法
    truncateTables(); // 清空表数据
  }

  private void truncateTables() throws ExecutionException { // 清空表数据的私有方法
    consensusCommitAdmin1.truncateTable(namespace1, TABLE_1); // 清空第一个命名空间的第一个表
    consensusCommitAdmin1.truncateCoordinatorTables(); // 清空协调器表
    consensusCommitAdmin2.truncateTable(namespace2, TABLE_2); // 清空第二个命名空间的第二个表
  }

  @AfterAll // 在所有测试方法执行后执行一次
  public void afterAll() throws Exception { // 测试类清理方法
    dropTables(); // 删除测试表
    consensusCommitAdmin1.close(); // 关闭第一个共识提交管理器
    consensusCommitAdmin2.close(); // 关闭第二个共识提交管理器
    storage1.close(); // 关闭第一个存储
    storage2.close(); // 关闭第二个存储
    manager1.close(); // 关闭第一个两阶段提交管理器
    manager2.close(); // 关闭第二个两阶段提交管理器
  }

  private void dropTables() throws ExecutionException { // 删除测试表的私有方法
    consensusCommitAdmin2.dropTable(namespace2, TABLE_2); // 删除第二个命名空间的第二个表
    consensusCommitAdmin2.dropNamespace(namespace2); // 删除第二个命名空间
    consensusCommitAdmin1.dropTable(namespace1, TABLE_1); // 删除第一个命名空间的第一个表
    consensusCommitAdmin1.dropNamespace(namespace1); // 删除第一个命名空间
    consensusCommitAdmin1.dropCoordinatorTables(); // 删除协调器表
  }

  @Test // 测试方法注解
  public void get_GetGivenForCommittedRecord_ShouldReturnRecord() throws TransactionException { // 测试获取已提交记录应返回记录
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    Optional<Result> result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取指定记录
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE); // 验证余额为初始值
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForCommittedRecord_ShouldReturnRecord() throws TransactionException { // 测试扫描已提交记录应返回记录
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    List<Result> results = transaction.scan(prepareScan(0, 0, 0, namespace1, TABLE_1)); // 扫描指定范围的记录
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(results.size()).isEqualTo(1); // 验证返回1条记录
    assertThat(getAccountId(results.get(0))).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(results.get(0))).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(results.get(0))).isEqualTo(INITIAL_BALANCE); // 验证余额为初始值
  }

  @Test // 测试方法注解
  public void // 测试两次调用获取且中间有另一个事务提交应从快照中返回
      get_CalledTwiceAndAnotherTransactionCommitsInBetween_ShouldReturnFromSnapshotInSecondTime()
          throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    Optional<Result> result1 = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 第一次获取记录
    populate(manager1, namespace1, TABLE_1); // 填充表数据
    Optional<Result> result2 = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 第二次获取记录
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result1).isEqualTo(result2); // 验证两次获取结果相同,说明从快照读取
  }

  @Test // 测试方法注解
  public void get_GetGivenForNonExisting_ShouldReturnEmpty() throws TransactionException { // 测试获取不存在的记录应返回空
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    Optional<Result> result = transaction.get(prepareGet(0, 4, namespace1, TABLE_1)); // 获取不存在的记录

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isFalse(); // 验证结果为空
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForNonExisting_ShouldReturnEmpty() throws TransactionException { // 测试扫描不存在的记录应返回空
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    List<Result> results = transaction.scan(prepareScan(0, 4, 4, namespace1, TABLE_1)); // 扫描不存在的范围
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(results.size()).isEqualTo(0); // 验证返回0条记录
  }

  private void selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward( // 测试选择操作对已准备且协调器状态为已提交的记录应前滚
      SelectionType selectionType)
      throws ExecutionException, TransactionException, CoordinatorException {
    // Arrange // 准备测试数据
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已准备记录和协调器状态记录
        TransactionState.PREPARED, current, TransactionState.COMMITTED); // 设置记录状态为已准备,协调器状态为已提交

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    Optional<Result> result; // 声明结果变量
    if (selectionType == SelectionType.GET) { // 如果选择类型是获取
      result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
    } else { // 如果选择类型是扫描
      Scan scan = // 构建扫描操作
          selectionType == SelectionType.SCAN // 根据选择类型
              ? prepareScan(0, 0, 0, namespace1, TABLE_1) // 构建范围扫描
              : prepareScanAll(namespace1, TABLE_1); // 构建全表扫描
      List<Result> results = transaction.scan(scan); // 执行扫描操作
      assertThat(results.size()).isEqualTo(1); // 验证返回1条记录
      result = Optional.of(results.get(0)); // 获取第一条记录
    }

    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE); // 验证余额为初始值,这是前滚后的值
  }

  @Test // 测试方法注解
  public void get_GetGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试获取已准备且协调器状态为已提交的记录应前滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward( // 调用通用测试方法
        SelectionType.GET); // 传入获取类型
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试扫描已准备且协调器状态为已提交的记录应前滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  private void selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback( // 测试选择操作对已准备且协调器状态为已中止的记录应回滚
      SelectionType selectionType)
      throws ExecutionException, TransactionException, CoordinatorException {
    // Arrange // 准备测试数据
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已准备记录和协调器状态记录
        TransactionState.PREPARED, current, TransactionState.ABORTED); // 设置记录状态为已准备,协调器状态为已中止

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    Optional<Result> result; // 声明结果变量
    if (selectionType == SelectionType.GET) { // 如果选择类型是获取
      result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
    } else { // 如果选择类型是扫描
      Scan scan = // 构建扫描操作
          selectionType == SelectionType.SCAN // 根据选择类型
              ? prepareScan(0, 0, 0, namespace1, TABLE_1) // 构建范围扫描
              : prepareScanAll(namespace1, TABLE_1); // 构建全表扫描
      List<Result> results = transaction.scan(scan); // 执行扫描操作
      assertThat(results.size()).isEqualTo(1); // 验证返回1条记录
      result = Optional.of(results.get(0)); // 获取第一条记录
    }

    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(0); // 验证余额为0,这是回滚后的值
  }

  @Test // 测试方法注解
  public void get_GetGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() // 测试获取已准备且协调器状态为已中止的记录应回滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback( // 调用通用测试方法
        SelectionType.GET); // 传入获取类型
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() // 测试扫描已准备且协调器状态为已中止的记录应回滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  private void // 测试选择操作对已准备且协调器状态不存在未过期的不应中止事务
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction(
          SelectionType selectionType)
          throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange // 准备测试数据
    long prepared_at = System.currentTimeMillis(); // 获取当前时间作为准备时间
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已准备记录和协调器状态记录
        TransactionState.PREPARED, prepared_at, null); // 设置记录状态为已准备,协调器状态为null(不存在)

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    assertThatThrownBy( // 验证抛出异常
            () -> {
              if (selectionType == SelectionType.GET) { // 如果选择类型是获取
                transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
              } else if (selectionType == SelectionType.SCAN) { // 如果选择类型是扫描
                transaction.scan(prepareScan(0, 0, 0, namespace1, TABLE_1)); // 执行范围扫描操作
              } else { // 否则是全表扫描
                transaction.scan(prepareScanAll(namespace1, TABLE_1)); // 执行全表扫描操作
              }
            })
        .isInstanceOf(UncommittedRecordException.class); // 验证抛出未提交记录异常
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(coordinatorForStorage1.getState(ANY_ID_2).isPresent()).isFalse(); // 验证协调器状态不存在
  }

  @Test // 测试方法注解
  public void // 测试获取已准备且协调器状态不存在未过期的不应中止事务
      get_GetGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        SelectionType.GET); // 传入获取类型
  }

  @Test // 测试方法注解
  public void // 测试扫描已准备且协调器状态不存在未过期的不应中止事务
      scan_ScanGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  private void // 测试选择操作对已准备且协调器状态不存在已过期的应中止事务
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction(
          SelectionType selectionType)
          throws ExecutionException, TransactionException, CoordinatorException {
    // Arrange // 准备测试数据
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 设置准备时间为事务生命周期之前,表示已过期
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已准备记录和协调器状态记录
        TransactionState.PREPARED, prepared_at, null); // 设置记录状态为已准备,协调器状态为null(不存在)

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    Optional<Result> result; // 声明结果变量
    if (selectionType == SelectionType.GET) { // 如果选择类型是获取
      result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
    } else { // 如果选择类型是扫描
      Scan scan = // 构建扫描操作
          selectionType == SelectionType.SCAN // 根据选择类型
              ? prepareScan(0, 0, 0, namespace1, TABLE_1) // 构建范围扫描
              : prepareScanAll(namespace1, TABLE_1); // 构建全表扫描
      List<Result> results = transaction.scan(scan); // 执行扫描操作
      assertThat(results.size()).isEqualTo(1); // 验证返回1条记录
      result = Optional.of(results.get(0)); // 获取第一条记录
    }
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(0); // 验证余额为0,这是回滚后的值

    // Wait for the recovery to complete // 等待恢复完成
    ((TwoPhaseConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    assertThat(coordinatorForStorage1.getState(ANY_ID_2).isPresent()).isTrue(); // 验证协调器状态存在
    assertThat(coordinatorForStorage1.getState(ANY_ID_2).get().getState()) // 验证协调器状态
        .isEqualTo(TransactionState.ABORTED); // 验证状态为已中止
  }

  @Test // 测试方法注解
  public void get_GetGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试获取已准备且协调器状态不存在已过期的应中止事务
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        SelectionType.GET); // 传入获取类型
  }

  @Test // 测试方法注解
  public void // 测试扫描已准备且协调器状态不存在已过期的应中止事务
      scan_ScanGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction()
          throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  private void selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward( // 测试选择操作对已删除且协调器状态为已提交的记录应前滚
      SelectionType selectionType)
      throws ExecutionException, TransactionException, CoordinatorException {
    // Arrange // 准备测试数据
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已删除记录和协调器状态记录
        TransactionState.DELETED, current, TransactionState.COMMITTED); // 设置记录状态为已删除,协调器状态为已提交

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    if (selectionType == SelectionType.GET) { // 如果选择类型是获取
      Optional<Result> result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
      assertThat(result.isPresent()).isFalse(); // 验证结果不存在,记录已删除
    } else { // 如果选择类型是扫描
      Scan scan = // 构建扫描操作
          selectionType == SelectionType.SCAN // 根据选择类型
              ? prepareScan(0, 0, 0, namespace1, TABLE_1) // 构建范围扫描
              : prepareScanAll(namespace1, TABLE_1); // 构建全表扫描
      List<Result> results = transaction.scan(scan); // 执行扫描操作
      assertThat(results.size()).isEqualTo(0); // 验证返回0条记录,记录已删除
    }
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void get_GetGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试获取已删除且协调器状态为已提交的记录应前滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward( // 调用通用测试方法
        SelectionType.GET); // 传入获取类型
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试扫描已删除且协调器状态为已提交的记录应前滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  private void selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback( // 测试选择操作对已删除且协调器状态为已中止的记录应回滚
      SelectionType selectionType)
      throws ExecutionException, TransactionException, CoordinatorException {
    // Arrange // 准备测试数据
    long current = System.currentTimeMillis(); // 获取当前时间戳
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已删除记录和协调器状态记录
        TransactionState.DELETED, current, TransactionState.ABORTED); // 设置记录状态为已删除,协调器状态为已中止

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    Optional<Result> result; // 声明结果变量
    if (selectionType == SelectionType.GET) { // 如果选择类型是获取
      result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
    } else { // 如果选择类型是扫描
      Scan scan = // 构建扫描操作
          selectionType == SelectionType.SCAN // 根据选择类型
              ? prepareScan(0, 0, 0, namespace1, TABLE_1) // 构建范围扫描
              : prepareScanAll(namespace1, TABLE_1); // 构建全表扫描
      List<Result> results = transaction.scan(scan); // 执行扫描操作
      assertThat(results.size()).isEqualTo(1); // 验证返回1条记录
      result = Optional.of(results.get(0)); // 获取第一条记录
    }
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(0); // 验证余额为0,这是回滚后的值
  }

  @Test // 测试方法注解
  public void get_GetGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() // 测试获取已删除且协调器状态为已中止的记录应回滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback(SelectionType.GET); // 调用通用测试方法
  }

  @Test // 测试方法注解
  public void scan_ScanGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() // 测试扫描已删除且协调器状态为已中止的记录应回滚
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  private void // 测试选择操作对已删除且协调器状态不存在未过期的不应中止事务
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction(
          SelectionType selectionType)
          throws ExecutionException, CoordinatorException, TransactionException {
    // Arrange // 准备测试数据
    long prepared_at = System.currentTimeMillis(); // 获取当前时间作为准备时间
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已删除记录和协调器状态记录
        TransactionState.DELETED, prepared_at, null); // 设置记录状态为已删除,协调器状态为null(不存在)

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    assertThatThrownBy( // 验证抛出异常
            () -> {
              if (selectionType == SelectionType.GET) { // 如果选择类型是获取
                transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
              } else if (selectionType == SelectionType.SCAN) { // 如果选择类型是扫描
                transaction.scan(prepareScan(0, 0, 0, namespace1, TABLE_1)); // 执行范围扫描操作
              } else { // 否则是全表扫描
                transaction.scan(prepareScanAll(namespace1, TABLE_1)); // 执行全表扫描操作
              }
            })
        .isInstanceOf(UncommittedRecordException.class); // 验证抛出未提交记录异常
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(coordinatorForStorage1.getState(ANY_ID_2).isPresent()).isFalse(); // 验证协调器状态不存在
  }

  @Test // 测试方法注解
  public void // 测试获取已删除且协调器状态不存在未过期的不应中止事务
      get_GetGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        SelectionType.GET); // 传入获取类型
  }

  @Test // 测试方法注解
  public void // 测试扫描已删除且协调器状态不存在未过期的不应中止事务
      scan_ScanGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  private void // 测试选择操作对已删除且协调器状态不存在已过期的应中止事务
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction(
          SelectionType selectionType)
      throws ExecutionException, TransactionException, CoordinatorException {
    // Arrange // 准备测试数据
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 设置准备时间为事务生命周期之前,表示已过期
    populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已删除记录和协调器状态记录
        TransactionState.DELETED, prepared_at, null); // 设置记录状态为已删除,协调器状态为null(不存在)

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    Optional<Result> result; // 声明结果变量
    if (selectionType == SelectionType.GET) { // 如果选择类型是获取
      result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 执行获取操作
    } else { // 如果选择类型是扫描
      Scan scan = // 构建扫描操作
          selectionType == SelectionType.SCAN // 根据选择类型
              ? prepareScan(0, 0, 0, namespace1, TABLE_1) // 构建范围扫描
              : prepareScanAll(namespace1, TABLE_1); // 构建全表扫描
      List<Result> results = transaction.scan(scan); // 执行扫描操作
      assertThat(results.size()).isEqualTo(1); // 验证返回1条记录
      result = Optional.of(results.get(0)); // 获取第一条记录
    }
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(0); // 验证余额为0,这是回滚后的值

    // Wait for the recovery to complete // 等待恢复完成
    ((TwoPhaseConsensusCommit) transaction).waitForRecoveryCompletion(); // 等待恢复完成

    assertThat(coordinatorForStorage1.getState(ANY_ID_2).isPresent()).isTrue(); // 验证协调器状态存在
    assertThat(coordinatorForStorage1.getState(ANY_ID_2).get().getState()) // 验证协调器状态
        .isEqualTo(TransactionState.ABORTED); // 验证状态为已中止
  }

  @Test // 测试方法注解
  public void get_GetGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction() // 测试获取已删除且协调器状态不存在已过期的应中止事务
      throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        SelectionType.GET); // 传入获取类型
  }

  @Test // 测试方法注解
  public void // 测试扫描已删除且协调器状态不存在已过期的应中止事务
      scan_ScanGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction()
          throws ExecutionException, TransactionException, CoordinatorException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN); // 传入扫描类型
  }

  @Test // 测试方法注解
  public void getThenScanAndGet_CommitHappenedInBetween_OnlyGetShouldReadRepeatably() // 测试获取然后扫描再获取,中间发生提交,只有获取应可重复读
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    Optional<Result> result1 = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 第一次获取记录

    TwoPhaseCommitTransaction transaction2 = manager1.begin(); // 开始第二个两阶段提交事务
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction2.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 设置余额为2
    transaction2.prepare(); // 准备提交事务
    transaction2.commit(); // 提交事务

    // Act // 执行测试操作
    Result result2 = transaction1.scan(prepareScan(0, 0, 0, namespace1, TABLE_1)).get(0); // 扫描记录
    Optional<Result> result3 = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 第二次获取记录
    transaction1.prepare(); // 准备提交事务
    transaction1.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result1).isPresent(); // 验证第一次获取结果存在
    assertThat(result1.get()).isNotEqualTo(result2); // 验证第一次获取结果不等于扫描结果
    assertThat(result2.getInt(BALANCE)).isEqualTo(2); // 验证扫描结果的余额为2
    assertThat(result1).isEqualTo(result3); // 验证第一次获取结果等于第二次获取结果,说明可重复读
  }

  @Test // 测试方法注解
  public void putAndCommit_PutGivenForNonExisting_ShouldCreateRecord() throws TransactionException { // 测试插入不存在的记录应创建记录
    // Arrange // 准备测试数据
    int expected = INITIAL_BALANCE; // 设置期望余额
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, expected).build()); // 设置期望余额
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another = manager1.begin(); // 开始另一个两阶段提交事务
    Optional<Result> result = another.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    another.prepare(); // 准备提交事务
    another.commit(); // 提交事务

    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值
  }

  @Test // 测试方法注解
  public void putAndCommit_PutWithImplicitPreReadEnabledGivenForNonExisting_ShouldCreateRecord() // 测试启用隐式预读的插入不存在的记录应创建记录
      throws TransactionException {
    // Arrange // 准备测试数据
    int expected = INITIAL_BALANCE; // 设置期望余额
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    Put put = // 构建插入操作
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, expected) // 设置期望余额
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建插入操作
    transaction.put(put); // 执行插入操作
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another = manager1.begin(); // 开始另一个两阶段提交事务
    Optional<Result> result = another.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    another.prepare(); // 准备提交事务
    another.commit(); // 提交事务

    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值
  }

  @Test // 测试方法注解
  public void putAndCommit_PutGivenForExistingAfterRead_ShouldUpdateRecord() throws TransactionException { // 测试读取后插入已存在的记录应更新记录
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表

    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备获取操作

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    Optional<Result> result = transaction.get(get); // 获取记录
    assertThat(result.isPresent()).isTrue(); // 验证结果存在

    int afterBalance = getBalance(result.get()) + 100; // 计算更新后的余额
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, afterBalance) // 设置更新后的余额
            .build()); // 构建插入操作
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another = manager1.begin(); // 开始另一个两阶段提交事务
    result = another.get(get); // 获取记录
    another.prepare(); // 准备提交事务
    another.commit(); // 提交事务

    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(afterBalance); // 验证余额为更新后的值
  }

  @Test // 测试方法注解
  public void putAndCommit_PutWithImplicitPreReadEnabledGivenForExisting_ShouldUpdateRecord() // 测试启用隐式预读的插入已存在的记录应更新记录
      throws TransactionException {
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    int afterBalance = INITIAL_BALANCE + 100; // 计算更新后的余额
    Put put = // 构建插入操作
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, afterBalance) // 设置更新后的余额
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建插入操作
    transaction.put(put); // 执行插入操作
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another = manager1.begin(); // 开始另一个两阶段提交事务
    Optional<Result> result = another.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    another.prepare(); // 准备提交事务
    another.commit(); // 提交事务

    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getAccountId(result.get())).isEqualTo(0); // 验证账户ID为0
    assertThat(getAccountType(result.get())).isEqualTo(0); // 验证账户类型为0
    assertThat(getBalance(result.get())).isEqualTo(afterBalance); // 验证余额为更新后的值
  }

  @Test // 测试方法注解
  public void putAndCommit_PutGivenForExisting_ShouldThrowPreparationConflictException() // 测试插入已存在的记录应抛出准备冲突异常
      throws TransactionException {
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    Put put = // 构建插入操作
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, INITIAL_BALANCE + 100) // 设置余额
            .build(); // 构建插入操作
    transaction.put(put); // 执行插入操作
    assertThatThrownBy(transaction::prepare).isInstanceOf(PreparationConflictException.class); // 验证准备时抛出准备冲突异常
    transaction.rollback(); // 回滚事务
  }

  @Test // 测试方法注解
  public void putAndCommit_PutWithInsertModeEnabledGivenForNonExisting_ShouldCreateRecord() // 测试启用插入模式的插入不存在的记录应创建记录
      throws TransactionException {
    // Arrange // 准备测试数据
    int expected = INITIAL_BALANCE; // 设置期望余额
    Put put = // 构建插入操作
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, expected) // 设置期望余额
            .enableInsertMode() // 启用插入模式
            .build(); // 构建插入操作
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    transaction.put(put); // 执行插入操作
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备获取操作
    TwoPhaseCommitTransaction another = manager1.begin(); // 开始另一个两阶段提交事务
    Optional<Result> r = another.get(get); // 获取记录
    another.prepare(); // 准备提交事务
    another.commit(); // 提交事务

    assertThat(r).isPresent(); // 验证结果存在
    TransactionResult result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取事务结果
    assertThat(getBalance(result)).isEqualTo(expected); // 验证余额为期望值
    Assertions.assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 验证状态为已提交
    assertThat(result.getVersion()).isEqualTo(1); // 验证版本为1
  }

  @Test // 测试方法注解
  public void putAndCommit_PutWithInsertModeEnabledGivenForNonExistingAfterRead_ShouldCreateRecord() // 测试读取后启用插入模式的插入不存在的记录应创建记录
      throws TransactionException {
    // Arrange // 准备测试数据
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备获取操作

    int expected = INITIAL_BALANCE; // 设置期望余额
    Put put = // 构建插入操作
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, expected) // 设置期望余额
            .enableInsertMode() // 启用插入模式
            .build(); // 构建插入操作

    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    Optional<Result> result = transaction.get(get); // 获取记录
    assertThat(result).isNotPresent(); // 验证结果不存在

    transaction.put(put); // 执行插入操作
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another = manager1.begin(); // 开始另一个两阶段提交事务
    Optional<Result> r = another.get(get); // 获取记录
    another.prepare(); // 准备提交事务
    another.commit(); // 提交事务

    assertThat(r).isPresent(); // 验证结果存在
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 获取事务结果
    assertThat(getBalance(actual)).isEqualTo(expected); // 验证余额为期望值
    Assertions.assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 验证状态为已提交
    assertThat(actual.getVersion()).isEqualTo(1); // 验证版本为1
  }

  @Test // 测试方法注解
  public void // 测试读取后启用插入模式的插入已存在的记录应抛出准备冲突异常
      putAndCommit_PutWithInsertModeGivenForExistingAfterRead_ShouldThrowPreparationConflictException()
          throws TransactionException {
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备获取操作
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act Assert // 执行并验证测试操作
    Optional<Result> result = transaction.get(get); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在

    Put put = // 构建插入操作
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, getBalance(result.get()) + 100) // 设置余额
            .enableInsertMode() // 启用插入模式
            .build(); // 构建插入操作
    transaction.put(put); // 执行插入操作
    assertThatThrownBy(transaction::prepare).isInstanceOf(PreparationConflictException.class); // 验证准备时抛出准备冲突异常
    transaction.rollback(); // 回滚事务
  }

  @Test // 测试方法注解
  public void putAndCommit_GetsAndPutsGiven_ShouldCommitProperly() throws TransactionException { // 测试获取和插入操作应正确提交
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    populate(manager2, namespace2, TABLE_2); // 填充第二个管理器的第二个表

    int amount = 100; // 设置转账金额
    int fromBalance = INITIAL_BALANCE - amount; // 计算转出账户余额
    int toBalance = INITIAL_BALANCE + amount; // 计算转入账户余额
    int fromId = 0; // 设置转出账户ID
    int fromType = 0; // 设置转出账户类型
    int toId = 1; // 设置转入账户ID
    int toType = 0; // 设置转入账户类型

    TwoPhaseCommitTransaction fromTx = manager1.begin(); // 开始转出事务
    TwoPhaseCommitTransaction toTx = manager2.join(fromTx.getId()); // 加入转出事务ID开始转入事务
    transfer( // 执行转账操作
        fromId, // 转出账户ID
        fromType, // 转出账户类型
        namespace1, // 转出命名空间
        TABLE_1, // 转出表
        fromTx, // 转出事务
        toId, // 转入账户ID
        toType, // 转入账户类型
        namespace2, // 转入命名空间
        TABLE_2, // 转入表
        toTx, // 转入事务
        amount); // 转账金额

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              fromTx.prepare(); // 准备提交转出事务
              toTx.prepare(); // 准备提交转入事务
              fromTx.commit(); // 提交转出事务
              toTx.commit(); // 提交转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入转出事务ID开始另一个转入事务

    Optional<Result> result = another1.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(fromBalance); // 验证转出账户余额

    result = another2.get(prepareGet(toId, toType, namespace2, TABLE_2)); // 获取转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(toBalance); // 验证转入账户余额

    another1.prepare(); // 准备提交转出事务
    another2.prepare(); // 准备提交转入事务
    another1.commit(); // 提交转出事务
    another2.commit(); // 提交转入事务
  }

  @Test // 测试方法注解
  public void commit_ConflictingPutsGivenForNonExisting_ShouldCommitOneAndAbortTheOther() // 测试对不存在的记录进行冲突插入应提交一个中止另一个
      throws TransactionException {
    // Arrange // 准备测试数据
    int expected = INITIAL_BALANCE; // 设置期望余额
    int fromId = 0; // 设置第一个账户ID
    int fromType = 0; // 设置第一个账户类型
    int toId = 1; // 设置第二个账户ID
    int toType = 0; // 设置第二个账户类型
    int anotherFromId = toId; // 设置另一个转出账户ID
    int anotherFromType = toType; // 设置另一个转出账户类型
    int anotherToId = 2; // 设置另一个转入账户ID
    int anotherToType = 0; // 设置另一个转入账户类型

    TwoPhaseCommitTransaction fromTx = manager1.begin(); // 开始第一个转出事务
    TwoPhaseCommitTransaction toTx = manager2.join(fromTx.getId()); // 加入第一个转出事务ID开始第一个转入事务
    fromTx.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取第一个转出账户记录
    toTx.get(prepareGet(toId, toType, namespace2, TABLE_2)); // 获取第一个转入账户记录
    fromTx.put( // 插入第一个转出账户记录
        Put.newBuilder(preparePut(fromId, fromType, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, expected) // 设置期望余额
            .build()); // 构建插入操作
    toTx.put( // 插入第一个转入账户记录
        Put.newBuilder(preparePut(toId, toType, namespace2, TABLE_2)) // 指定键
            .intValue(BALANCE, expected) // 设置期望余额
            .build()); // 构建插入操作

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction anotherFromTx = manager2.begin(); // 开始另一个转出事务
              TwoPhaseCommitTransaction anotherToTx = manager1.join(anotherFromTx.getId()); // 加入另一个转出事务ID开始另一个转入事务
              anotherFromTx.put( // 插入另一个转出账户记录
                  Put.newBuilder(preparePut(anotherFromId, anotherFromType, namespace2, TABLE_2)) // 指定键
                      .intValue(BALANCE, expected) // 设置期望余额
                      .build()); // 构建插入操作
              anotherToTx.put( // 插入另一个转入账户记录
                  Put.newBuilder(preparePut(anotherToId, anotherToType, namespace1, TABLE_1)) // 指定键
                      .intValue(BALANCE, expected) // 设置期望余额
                      .build()); // 构建插入操作
              anotherFromTx.prepare(); // 准备提交另一个转出事务
              anotherToTx.prepare(); // 准备提交另一个转入事务
              anotherFromTx.commit(); // 提交另一个转出事务
              anotherToTx.commit(); // 提交另一个转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    assertThatThrownBy( // 验证抛出异常
            () -> {
              fromTx.prepare(); // 准备提交第一个转出事务
              toTx.prepare(); // 准备提交第一个转入事务
            })
        .isInstanceOf(PreparationException.class); // 验证抛出准备异常
    fromTx.rollback(); // 回滚第一个转出事务
    toTx.rollback(); // 回滚第一个转入事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入另一个转出事务ID开始另一个转入事务

    Optional<Result> result = another1.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取第一个转出账户记录
    assertThat(result).isNotPresent(); // 验证结果不存在

    result = another2.get(prepareGet(toId, toType, namespace2, TABLE_2)); // 获取第一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值

    result = another1.get(prepareGet(anotherToId, anotherToType, namespace1, TABLE_1)); // 获取另一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值

    another1.prepare(); // 准备提交另一个转出事务
    another2.prepare(); // 准备提交另一个转入事务
    another1.commit(); // 提交另一个转出事务
    another2.commit(); // 提交另一个转入事务
  }

  @Test // 测试方法注解
  public void commit_ConflictingPutAndDeleteGivenForExisting_ShouldCommitPutAndAbortDelete() // 测试对已存在的记录进行冲突插入和删除应提交插入中止删除
      throws TransactionException {
    // Arrange // 准备测试数据
    int amount = 200; // 设置转账金额
    int fromId = 0; // 设置第一个账户ID
    int fromType = 0; // 设置第一个账户类型
    int toId = 1; // 设置第二个账户ID
    int toType = 0; // 设置第二个账户类型
    int anotherFromId = toId; // 设置另一个转出账户ID
    int anotherFromType = toType; // 设置另一个转出账户类型
    int anotherToId = 2; // 设置另一个转入账户ID
    int anotherToType = 0; // 设置另一个转入账户类型

    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    populate(manager2, namespace2, TABLE_2); // 填充第二个管理器的第二个表

    TwoPhaseCommitTransaction fromTx = manager1.begin(); // 开始第一个转出事务
    TwoPhaseCommitTransaction toTx = manager2.join(fromTx.getId()); // 加入第一个转出事务ID开始第一个转入事务
    fromTx.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取第一个转出账户记录
    fromTx.delete(prepareDelete(fromId, fromType, namespace1, TABLE_1)); // 删除第一个转出账户记录
    toTx.get(prepareGet(toId, toType, namespace2, TABLE_2)); // 获取第一个转入账户记录
    toTx.delete(prepareDelete(toId, toType, namespace2, TABLE_2)); // 删除第一个转入账户记录

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction anotherFromTx = manager2.begin(); // 开始另一个转出事务
              TwoPhaseCommitTransaction anotherToTx = manager1.join(anotherFromTx.getId()); // 加入另一个转出事务ID开始另一个转入事务
              transfer( // 执行转账操作
                  anotherFromId, // 另一个转出账户ID
                  anotherFromType, // 另一个转出账户类型
                  namespace2, // 另一个转出命名空间
                  TABLE_2, // 另一个转出表
                  anotherFromTx, // 另一个转出事务
                  anotherToId, // 另一个转入账户ID
                  anotherToType, // 另一个转入账户类型
                  namespace1, // 另一个转入命名空间
                  TABLE_1, // 另一个转入表
                  anotherToTx, // 另一个转入事务
                  amount); // 转账金额

              anotherFromTx.prepare(); // 准备提交另一个转出事务
              anotherToTx.prepare(); // 准备提交另一个转入事务
              anotherFromTx.commit(); // 提交另一个转出事务
              anotherToTx.commit(); // 提交另一个转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    assertThatThrownBy( // 验证抛出异常
            () -> {
              fromTx.prepare(); // 准备提交第一个转出事务
              toTx.prepare(); // 准备提交第一个转入事务
            })
        .isInstanceOf(PreparationException.class); // 验证抛出准备异常
    fromTx.rollback(); // 回滚第一个转出事务
    toTx.rollback(); // 回滚第一个转入事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入另一个转出事务ID开始另一个转入事务

    Optional<Result> result = another1.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取第一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE); // 验证余额为初始值

    result = another2.get(prepareGet(anotherFromId, anotherFromType, namespace2, TABLE_2)); // 获取另一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE - amount); // 验证余额为初始值减去转账金额

    result = another1.get(prepareGet(anotherToId, anotherToType, namespace1, TABLE_1)); // 获取另一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE + amount); // 验证余额为初始值加上转账金额

    another1.prepare(); // 准备提交另一个转出事务
    another2.prepare(); // 准备提交另一个转入事务
    another1.commit(); // 提交另一个转出事务
    another2.commit(); // 提交另一个转入事务
  }

  @Test // 测试方法注解
  public void commit_ConflictingPutsGivenForExisting_ShouldCommitOneAndAbortTheOther() // 测试对已存在的记录进行冲突插入应提交一个中止另一个
      throws TransactionException {
    // Arrange // 准备测试数据
    int amount1 = 100; // 设置第一个转账金额
    int amount2 = 200; // 设置第二个转账金额
    int fromId = 0; // 设置第一个账户ID
    int fromType = 0; // 设置第一个账户类型
    int toId = 1; // 设置第二个账户ID
    int toType = 0; // 设置第二个账户类型
    int anotherFromId = toId; // 设置另一个转出账户ID
    int anotherFromType = toType; // 设置另一个转出账户类型
    int anotherToId = 2; // 设置另一个转入账户ID
    int anotherToType = 0; // 设置另一个转入账户类型

    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    populate(manager2, namespace2, TABLE_2); // 填充第二个管理器的第二个表

    TwoPhaseCommitTransaction fromTx = manager1.begin(); // 开始第一个转出事务
    TwoPhaseCommitTransaction toTx = manager2.join(fromTx.getId()); // 加入第一个转出事务ID开始第一个转入事务
    transfer( // 执行转账操作
        fromId, // 第一个转出账户ID
        fromType, // 第一个转出账户类型
        namespace1, // 第一个转出命名空间
        TABLE_1, // 第一个转出表
        fromTx, // 第一个转出事务
        toId, // 第一个转入账户ID
        toType, // 第一个转入账户类型
        namespace2, // 第一个转入命名空间
        TABLE_2, // 第一个转入表
        toTx, // 第一个转入事务
        amount1); // 第一个转账金额

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction anotherFromTx = manager2.begin(); // 开始另一个转出事务
              TwoPhaseCommitTransaction anotherToTx = manager1.join(anotherFromTx.getId()); // 加入另一个转出事务ID开始另一个转入事务
              transfer( // 执行转账操作
                  anotherFromId, // 另一个转出账户ID
                  anotherFromType, // 另一个转出账户类型
                  namespace2, // 另一个转出命名空间
                  TABLE_2, // 另一个转出表
                  anotherFromTx, // 另一个转出事务
                  anotherToId, // 另一个转入账户ID
                  anotherToType, // 另一个转入账户类型
                  namespace1, // 另一个转入命名空间
                  TABLE_1, // 另一个转入表
                  anotherToTx, // 另一个转入事务
                  amount2); // 第二个转账金额

              anotherFromTx.prepare(); // 准备提交另一个转出事务
              anotherToTx.prepare(); // 准备提交另一个转入事务
              anotherFromTx.commit(); // 提交另一个转出事务
              anotherToTx.commit(); // 提交另一个转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    assertThatThrownBy( // 验证抛出异常
            () -> {
              fromTx.prepare(); // 准备提交第一个转出事务
              toTx.prepare(); // 准备提交第一个转入事务
            })
        .isInstanceOf(PreparationException.class); // 验证抛出准备异常
    fromTx.rollback(); // 回滚第一个转出事务
    toTx.rollback(); // 回滚第一个转入事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入另一个转出事务ID开始另一个转入事务

    Optional<Result> result = another1.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取第一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE); // 验证余额为初始值

    result = another2.get(prepareGet(anotherFromId, anotherFromType, namespace2, TABLE_2)); // 获取另一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE - amount2); // 验证余额为初始值减去第二个转账金额

    result = another1.get(prepareGet(anotherToId, anotherToType, namespace1, TABLE_1)); // 获取另一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE + amount2); // 验证余额为初始值加上第二个转账金额

    another1.prepare(); // 准备提交另一个转出事务
    another2.prepare(); // 准备提交另一个转入事务
    another1.commit(); // 提交另一个转出事务
    another2.commit(); // 提交另一个转入事务
  }

  @Test // 测试方法注解
  public void commit_NonConflictingPutsGivenForExisting_ShouldCommitBoth() // 测试对已存在的记录进行非冲突插入应都提交
      throws TransactionException {
    // Arrange // 准备测试数据
    int amount1 = 100; // 设置第一个转账金额
    int amount2 = 200; // 设置第二个转账金额
    int fromId = 0; // 设置第一个账户ID
    int fromType = 0; // 设置第一个账户类型
    int toId = 1; // 设置第二个账户ID
    int toType = 0; // 设置第二个账户类型
    int anotherFromId = 2; // 设置另一个转出账户ID
    int anotherFromType = 0; // 设置另一个转出账户类型
    int anotherToId = 3; // 设置另一个转入账户ID
    int anotherToType = 0; // 设置另一个转入账户类型

    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    populate(manager2, namespace2, TABLE_2); // 填充第二个管理器的第二个表

    TwoPhaseCommitTransaction fromTx = manager1.begin(); // 开始第一个转出事务
    TwoPhaseCommitTransaction toTx = manager2.join(fromTx.getId()); // 加入第一个转出事务ID开始第一个转入事务
    transfer( // 执行转账操作
        fromId, // 第一个转出账户ID
        fromType, // 第一个转出账户类型
        namespace1, // 第一个转出命名空间
        TABLE_1, // 第一个转出表
        fromTx, // 第一个转出事务
        toId, // 第一个转入账户ID
        toType, // 第一个转入账户类型
        namespace2, // 第一个转入命名空间
        TABLE_2, // 第一个转入表
        toTx, // 第一个转入事务
        amount1); // 第一个转账金额

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction anotherFromTx = manager2.begin(); // 开始另一个转出事务
              TwoPhaseCommitTransaction anotherToTx = manager1.join(anotherFromTx.getId()); // 加入另一个转出事务ID开始另一个转入事务
              transfer( // 执行转账操作
                  anotherFromId, // 另一个转出账户ID
                  anotherFromType, // 另一个转出账户类型
                  namespace2, // 另一个转出命名空间
                  TABLE_2, // 另一个转出表
                  anotherFromTx, // 另一个转出事务
                  anotherToId, // 另一个转入账户ID
                  anotherToType, // 另一个转入账户类型
                  namespace1, // 另一个转入命名空间
                  TABLE_1, // 另一个转入表
                  anotherToTx, // 另一个转入事务
                  amount2); // 第二个转账金额

              anotherFromTx.prepare(); // 准备提交另一个转出事务
              anotherToTx.prepare(); // 准备提交另一个转入事务
              anotherFromTx.commit(); // 提交另一个转出事务
              anotherToTx.commit(); // 提交另一个转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    assertThatCode( // 验证不抛出异常
            () -> {
              fromTx.prepare(); // 准备提交第一个转出事务
              toTx.prepare(); // 准备提交第一个转入事务
              fromTx.commit(); // 提交第一个转出事务
              toTx.commit(); // 提交第一个转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入另一个转出事务ID开始另一个转入事务

    Optional<Result> result = another1.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取第一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE - amount1); // 验证余额为初始值减去第一个转账金额

    result = another2.get(prepareGet(toId, toType, namespace2, TABLE_2)); // 获取第一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE + amount1); // 验证余额为初始值加上第一个转账金额

    result = another2.get(prepareGet(anotherFromId, anotherFromType, namespace2, TABLE_2)); // 获取另一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE - amount2); // 验证余额为初始值减去第二个转账金额

    result = another1.get(prepareGet(anotherToId, anotherToType, namespace1, TABLE_1)); // 获取另一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE + amount2); // 验证余额为初始值加上第二个转账金额

    another1.prepare(); // 准备提交另一个转出事务
    another2.prepare(); // 准备提交另一个转入事务
    another1.commit(); // 提交另一个转出事务
    another2.commit(); // 提交另一个转入事务
  }

  @Test // 测试方法注解
  public void putAndCommit_GetsAndPutsForSameKeyButDifferentTablesGiven_ShouldCommitBoth() // 测试对相同键但不同表的获取和插入应都提交
      throws TransactionException {
    // Arrange // 准备测试数据
    int expected = INITIAL_BALANCE; // 设置期望余额
    int fromId = 0; // 设置第一个账户ID
    int fromType = 0; // 设置第一个账户类型
    int toId = 1; // 设置第二个账户ID
    int toType = 0; // 设置第二个账户类型
    int anotherFromId = fromId; // 设置另一个转出账户ID
    int anotherFromType = fromType; // 设置另一个转出账户类型
    int anotherToId = toId; // 设置另一个转入账户ID
    int anotherToType = toType; // 设置另一个转入账户类型

    TwoPhaseCommitTransaction fromTx = manager1.begin(); // 开始第一个转出事务
    TwoPhaseCommitTransaction toTx = manager2.join(fromTx.getId()); // 加入第一个转出事务ID开始第一个转入事务
    fromTx.put( // 插入第一个转出账户记录
        Put.newBuilder(preparePut(fromId, fromType, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, expected) // 设置期望余额
            .build()); // 构建插入操作
    toTx.put( // 插入第一个转入账户记录
        Put.newBuilder(preparePut(toId, toType, namespace2, TABLE_2)) // 指定键
            .intValue(BALANCE, expected) // 设置期望余额
            .build()); // 构建插入操作

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction anotherFromTx = manager2.begin(); // 开始另一个转出事务
              TwoPhaseCommitTransaction anotherToTx = manager1.join(anotherFromTx.getId()); // 加入另一个转出事务ID开始另一个转入事务
              anotherFromTx.put( // 插入另一个转出账户记录
                  Put.newBuilder(preparePut(anotherFromId, anotherFromType, namespace2, TABLE_2)) // 指定键
                      .intValue(BALANCE, expected) // 设置期望余额
                      .build()); // 构建插入操作
              anotherToTx.put( // 插入另一个转入账户记录
                  Put.newBuilder(preparePut(anotherToId, anotherToType, namespace1, TABLE_1)) // 指定键
                      .intValue(BALANCE, expected) // 设置期望余额
                      .build()); // 构建插入操作

              anotherFromTx.prepare(); // 准备提交另一个转出事务
              anotherToTx.prepare(); // 准备提交另一个转入事务
              anotherFromTx.commit(); // 提交另一个转出事务
              anotherToTx.commit(); // 提交另一个转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    assertThatCode( // 验证不抛出异常
            () -> {
              fromTx.prepare(); // 准备提交第一个转出事务
              toTx.prepare(); // 准备提交第一个转入事务
              fromTx.commit(); // 提交第一个转出事务
              toTx.commit(); // 提交第一个转入事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入另一个转出事务ID开始另一个转入事务

    Optional<Result> result = another1.get(prepareGet(fromId, fromType, namespace1, TABLE_1)); // 获取第一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值

    result = another2.get(prepareGet(toId, toType, namespace2, TABLE_2)); // 获取第一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值

    result = another2.get(prepareGet(anotherFromId, anotherFromType, namespace2, TABLE_2)); // 获取另一个转出账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值

    result = another1.get(prepareGet(anotherToId, anotherToType, namespace1, TABLE_1)); // 获取另一个转入账户记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(expected); // 验证余额为期望值

    another1.prepare(); // 准备提交另一个转出事务
    another2.prepare(); // 准备提交另一个转入事务
    another1.commit(); // 提交另一个转出事务
    another2.commit(); // 提交另一个转入事务
  }

  @Test // 测试方法注解
  public void prepare_DeleteGivenWithoutRead_ShouldNotThrowAnyExceptions() // 测试未读取的删除操作不应抛出异常
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              transaction.prepare(); // 准备提交事务
              transaction.commit(); // 提交事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  @Test // 测试方法注解
  public void prepare_DeleteGivenForNonExisting_ShouldNotThrowAnyExceptions() // 测试对不存在的记录进行删除操作不应抛出异常
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              transaction.prepare(); // 准备提交事务
              transaction.commit(); // 提交事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  @Test // 测试方法注解
  public void commit_DeleteGivenForExistingAfterRead_ShouldDeleteRecord() throws TransactionException { // 测试读取后删除已存在的记录应删除记录
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    Optional<Result> result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(result.isPresent()).isTrue(); // 验证结果存在

    TwoPhaseCommitTransaction another = manager1.begin(); // 开始另一个两阶段提交事务
    result = another.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    another.prepare(); // 准备提交事务
    another.commit(); // 提交事务

    assertThat(result.isPresent()).isFalse(); // 验证结果不存在,记录已删除
  }

  @Test // 测试方法注解
  public void commit_ConflictingDeletesGivenForExisting_ShouldCommitOneAndAbortTheOther() // 测试对已存在的记录进行冲突删除应提交一个中止另一个
      throws TransactionException {
    // Arrange // 准备测试数据
    int account1Id = 0; // 设置第一个账户ID
    int account1Type = 0; // 设置第一个账户类型
    int account2Id = 1; // 设置第二个账户ID
    int account2Type = 0; // 设置第二个账户类型
    int account3Id = 2; // 设置第三个账户ID
    int account3Type = 0; // 设置第三个账户类型

    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    populate(manager2, namespace2, TABLE_2); // 填充第二个管理器的第二个表

    TwoPhaseCommitTransaction tx1 = manager1.begin(); // 开始第一个事务
    TwoPhaseCommitTransaction tx2 = manager2.join(tx1.getId()); // 加入第一个事务ID开始第二个事务
    deletes( // 执行删除操作
        account1Id, // 第一个账户ID
        account1Type, // 第一个账户类型
        namespace1, // 第一个命名空间
        TABLE_1, // 第一个表
        tx1, // 第一个事务
        account2Id, // 第二个账户ID
        account2Type, // 第二个账户类型
        namespace2, // 第二个命名空间
        TABLE_2, // 第二个表
        tx2); // 第二个事务

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction tx3 = manager2.begin(); // 开始第三个事务
              TwoPhaseCommitTransaction tx4 = manager1.join(tx3.getId()); // 加入第三个事务ID开始第四个事务
              deletes( // 执行删除操作
                  account2Id, // 第二个账户ID
                  account2Type, // 第二个账户类型
                  namespace2, // 第二个命名空间
                  TABLE_2, // 第二个表
                  tx3, // 第三个事务
                  account3Id, // 第三个账户ID
                  account3Type, // 第三个账户类型
                  namespace1, // 第一个命名空间
                  TABLE_1, // 第一个表
                  tx4); // 第四个事务

              tx3.prepare(); // 准备提交第三个事务
              tx4.prepare(); // 准备提交第四个事务
              tx3.commit(); // 提交第三个事务
              tx4.commit(); // 提交第四个事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    assertThatThrownBy( // 验证抛出异常
            () -> {
              tx1.prepare(); // 准备提交第一个事务
              tx2.prepare(); // 准备提交第二个事务
            })
        .isInstanceOf(PreparationException.class); // 验证抛出准备异常
    tx1.rollback(); // 回滚第一个事务
    tx2.rollback(); // 回滚第二个事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入另一个转出事务ID开始另一个转入事务

    Optional<Result> result = // 获取第一个账户记录
        another1.get(prepareGet(account1Id, account1Type, namespace1, TABLE_1));
    assertThat(result).isPresent(); // 验证结果存在

    result = another2.get(prepareGet(account2Id, account2Type, namespace2, TABLE_2)); // 获取第二个账户记录
    assertThat(result).isNotPresent(); // 验证结果不存在,记录已删除

    result = another1.get(prepareGet(account3Id, account3Type, namespace1, TABLE_1)); // 获取第三个账户记录
    assertThat(result).isNotPresent(); // 验证结果不存在,记录已删除

    another1.prepare(); // 准备提交另一个转出事务
    another2.prepare(); // 准备提交另一个转入事务
    another1.commit(); // 提交另一个转出事务
    another2.commit(); // 提交另一个转入事务
  }

  @Test // 测试方法注解
  public void commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth() // 测试对已存在的记录进行非冲突删除应都提交
      throws TransactionException {
    // Arrange // 准备测试数据
    int account1Id = 0; // 设置第一个账户ID
    int account1Type = 0; // 设置第一个账户类型
    int account2Id = 1; // 设置第二个账户ID
    int account2Type = 0; // 设置第二个账户类型
    int account3Id = 2; // 设置第三个账户ID
    int account3Type = 0; // 设置第三个账户类型
    int account4Id = 3; // 设置第四个账户ID
    int account4Type = 0; // 设置第四个账户类型

    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    populate(manager2, namespace2, TABLE_2); // 填充第二个管理器的第二个表

    TwoPhaseCommitTransaction tx1 = manager1.begin(); // 开始第一个事务
    TwoPhaseCommitTransaction tx2 = manager2.join(tx1.getId()); // 加入第一个事务ID开始第二个事务
    deletes( // 执行删除操作
        account1Id, // 第一个账户ID
        account1Type, // 第一个账户类型
        namespace1, // 第一个命名空间
        TABLE_1, // 第一个表
        tx1, // 第一个事务
        account2Id, // 第二个账户ID
        account2Type, // 第二个账户类型
        namespace2, // 第二个命名空间
        TABLE_2, // 第二个表
        tx2); // 第二个事务

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction tx3 = manager2.begin(); // 开始第三个事务
              TwoPhaseCommitTransaction tx4 = manager1.join(tx3.getId()); // 加入第三个事务ID开始第四个事务
              deletes( // 执行删除操作
                  account3Id, // 第三个账户ID
                  account3Type, // 第三个账户类型
                  namespace2, // 第二个命名空间
                  TABLE_2, // 第二个表
                  tx3, // 第三个事务
                  account4Id, // 第四个账户ID
                  account4Type, // 第四个账户类型
                  namespace1, // 第一个命名空间
                  TABLE_1, // 第一个表
                  tx4); // 第四个事务

              tx3.prepare(); // 准备提交第三个事务
              tx4.prepare(); // 准备提交第四个事务
              tx3.commit(); // 提交第三个事务
              tx4.commit(); // 提交第四个事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    assertThatCode( // 验证不抛出异常
            () -> {
              tx1.prepare(); // 准备提交第一个事务
              tx2.prepare(); // 准备提交第二个事务
              tx1.commit(); // 提交第一个事务
              tx2.commit(); // 提交第二个事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction another1 = manager1.begin(); // 开始另一个转出事务
    TwoPhaseCommitTransaction another2 = manager2.join(another1.getId()); // 加入另一个转出事务ID开始另一个转入事务

    Optional<Result> result = // 获取第一个账户记录
        another1.get(prepareGet(account1Id, account1Type, namespace1, TABLE_1));
    assertThat(result).isNotPresent(); // 验证结果不存在,记录已删除

    result = another2.get(prepareGet(account2Id, account2Type, namespace2, TABLE_2)); // 获取第二个账户记录
    assertThat(result).isNotPresent(); // 验证结果不存在,记录已删除

    result = another2.get(prepareGet(account3Id, account3Type, namespace2, TABLE_2)); // 获取第三个账户记录
    assertThat(result).isNotPresent(); // 验证结果不存在,记录已删除

    result = another1.get(prepareGet(account4Id, account4Type, namespace1, TABLE_1)); // 获取第四个账户记录
    assertThat(result).isNotPresent(); // 验证结果不存在,记录已删除

    another1.prepare(); // 准备提交另一个转出事务
    another2.prepare(); // 准备提交另一个转入事务
    another1.commit(); // 提交另一个转出事务
    another2.commit(); // 提交另一个转入事务
  }

  @Test // 测试方法注解
  public void commit_WriteSkewOnExistingRecordsWithSnapshot_ShouldProduceNonSerializableResult() // 测试对已存在记录的快照写偏斜应产生非可串行化结果
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个事务
    TwoPhaseCommitTransaction transaction2 = manager2.join(transaction1.getId()); // 加入第一个事务ID开始第二个事务
    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction2.put( // 插入记录
        Put.newBuilder(preparePut(1, 0, namespace2, TABLE_2)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction1.prepare(); // 准备提交第一个事务
    transaction2.prepare(); // 准备提交第二个事务
    transaction1.commit(); // 提交第一个事务
    transaction2.commit(); // 提交第二个事务

    // Act // 执行测试操作
    TwoPhaseCommitTransaction tx1Sub1 = manager1.begin(); // 开始第一个子事务1
    TwoPhaseCommitTransaction tx1Sub2 = manager2.join(tx1Sub1.getId()); // 加入第一个子事务1 ID开始第一个子事务2
    Optional<Result> result = tx1Sub2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    int current1 = getBalance(result.get()); // 获取当前余额
    tx1Sub1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    tx1Sub1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, current1 + 1) // 设置余额加1
            .build()); // 构建插入操作

    TwoPhaseCommitTransaction tx2Sub1 = manager1.begin(); // 开始第二个子事务1
    TwoPhaseCommitTransaction tx2Sub2 = manager2.join(tx2Sub1.getId()); // 加入第二个子事务1 ID开始第二个子事务2
    result = tx2Sub1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    int current2 = getBalance(result.get()); // 获取当前余额
    tx2Sub2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    tx2Sub2.put( // 插入记录
        Put.newBuilder(preparePut(1, 0, namespace2, TABLE_2)) // 指定键
            .intValue(BALANCE, current2 + 1) // 设置余额加1
            .build()); // 构建插入操作

    tx1Sub1.prepare(); // 准备提交第一个子事务1
    tx1Sub2.prepare(); // 准备提交第一个子事务2
    tx1Sub1.commit(); // 提交第一个子事务1
    tx1Sub2.commit(); // 提交第一个子事务2

    tx2Sub1.prepare(); // 准备提交第二个子事务1
    tx2Sub2.prepare(); // 准备提交第二个子事务2
    tx2Sub1.commit(); // 提交第二个子事务1
    tx2Sub2.commit(); // 提交第二个子事务2

    // Assert // 验证测试结果
    transaction1 = manager1.begin(); // 开始第一个事务
    transaction2 = manager2.join(transaction1.getId()); // 加入第一个事务ID开始第二个事务

    // the results can not be produced by executing the transactions serially // 这些结果不能通过串行执行事务产生
    result = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(current1 + 1); // 验证余额为current1+1
    result = transaction2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(current2 + 1); // 验证余额为current2+1

    transaction1.prepare(); // 准备提交第一个事务
    transaction2.prepare(); // 准备提交第二个事务
    transaction1.commit(); // 提交第一个事务
    transaction2.commit(); // 提交第二个事务
  }

  @Test // 测试方法注解
  public void // 测试对已存在记录的可串行化写偏斜应提交一个另一个抛出验证异常
      commit_WriteSkewOnExistingRecordsWithSerializable_OneShouldCommitTheOtherShouldThrowValidationException()
          throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个事务
    TwoPhaseCommitTransaction transaction2 = manager2.join(transaction1.getId()); // 加入第一个事务ID开始第二个事务
    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction2.put( // 插入记录
        Put.newBuilder(preparePut(1, 0, namespace2, TABLE_2)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction1.prepare(); // 准备提交第一个事务
    transaction2.prepare(); // 准备提交第二个事务
    transaction1.commit(); // 提交第一个事务
    transaction2.commit(); // 提交第二个事务

    // Act Assert // 执行并验证测试操作
    TwoPhaseCommitTransaction tx1Sub1 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第一个子事务1
    TwoPhaseCommitTransaction tx1Sub2 = manager2.join(tx1Sub1.getId(), Isolation.SERIALIZABLE); // 使用可串行化隔离级别加入第一个子事务1 ID开始第一个子事务2
    Optional<Result> result = tx1Sub2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    int current1 = getBalance(result.get()); // 获取当前余额
    tx1Sub1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    tx1Sub1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, current1 + 1) // 设置余额加1
            .build()); // 构建插入操作

    TwoPhaseCommitTransaction tx2Sub1 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第二个子事务1
    TwoPhaseCommitTransaction tx2Sub2 = manager2.join(tx2Sub1.getId(), Isolation.SERIALIZABLE); // 使用可串行化隔离级别加入第二个子事务1 ID开始第二个子事务2
    result = tx2Sub1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    int current2 = getBalance(result.get()); // 获取当前余额
    tx2Sub2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    tx2Sub2.put( // 插入记录
        Put.newBuilder(preparePut(1, 0, namespace2, TABLE_2)) // 指定键
            .intValue(BALANCE, current2 + 1) // 设置余额加1
            .build()); // 构建插入操作

    tx1Sub1.prepare(); // 准备提交第一个子事务1
    tx1Sub2.prepare(); // 准备提交第一个子事务2
    tx1Sub1.validate(); // 验证第一个子事务1
    tx1Sub2.validate(); // 验证第一个子事务2
    tx1Sub1.commit(); // 提交第一个子事务1
    tx1Sub2.commit(); // 提交第一个子事务2

    tx2Sub1.prepare(); // 准备提交第二个子事务1
    tx2Sub2.prepare(); // 准备提交第二个子事务2
    assertThatThrownBy( // 验证抛出异常
            () -> {
              tx2Sub1.validate(); // 验证第二个子事务1
              tx2Sub2.validate(); // 验证第二个子事务2
            })
        .isInstanceOf(ValidationException.class); // 验证抛出验证异常
    tx2Sub1.rollback(); // 回滚第二个子事务1
    tx2Sub2.rollback(); // 回滚第二个子事务2

    // Assert // 验证测试结果
    transaction1 = manager1.begin(); // 开始第一个事务
    transaction2 = manager2.join(transaction1.getId()); // 加入第一个事务ID开始第二个事务

    result = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(current1 + 1); // 验证余额为current1+1
    result = transaction2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(current2); // 验证余额为current2

    transaction1.prepare(); // 准备提交第一个事务
    transaction2.prepare(); // 准备提交第二个事务
    transaction1.commit(); // 提交第一个事务
    transaction2.commit(); // 提交第二个事务
  }

  @Test // 测试方法注解
  public void // 测试对不存在记录的可串行化写偏斜应提交一个另一个抛出验证异常
      commit_WriteSkewOnNonExistingRecordsWithSerializable_OneShouldCommitTheOtherShouldThrowValidationException()
          throws TransactionException {
    // Arrange // 准备测试数据

    // Act // 执行测试操作
    TwoPhaseCommitTransaction tx1Sub1 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第一个子事务1
    TwoPhaseCommitTransaction tx1Sub2 = manager2.join(tx1Sub1.getId(), Isolation.SERIALIZABLE); // 使用可串行化隔离级别加入第一个子事务1 ID开始第一个子事务2
    Optional<Result> result = tx1Sub2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    assertThat(result).isNotPresent(); // 验证结果不存在
    int current1 = 0; // 设置当前余额为0
    tx1Sub1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    tx1Sub1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, current1 + 1) // 设置余额加1
            .build()); // 构建插入操作

    TwoPhaseCommitTransaction tx2Sub1 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第二个子事务1
    TwoPhaseCommitTransaction tx2Sub2 = manager2.join(tx2Sub1.getId(), Isolation.SERIALIZABLE); // 使用可串行化隔离级别加入第二个子事务1 ID开始第二个子事务2
    result = tx2Sub1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isNotPresent(); // 验证结果不存在
    int current2 = 0; // 设置当前余额为0
    tx2Sub2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    tx2Sub2.put( // 插入记录
        Put.newBuilder(preparePut(1, 0, namespace2, TABLE_2)) // 指定键
            .intValue(BALANCE, current2 + 1) // 设置余额加1
            .build()); // 构建插入操作

    tx1Sub1.prepare(); // 准备提交第一个子事务1
    tx1Sub2.prepare(); // 准备提交第一个子事务2
    tx1Sub1.validate(); // 验证第一个子事务1
    tx1Sub2.validate(); // 验证第一个子事务2
    tx1Sub1.commit(); // 提交第一个子事务1
    tx1Sub2.commit(); // 提交第一个子事务2

    tx2Sub1.prepare(); // 准备提交第二个子事务1
    tx2Sub2.prepare(); // 准备提交第二个子事务2
    assertThatThrownBy( // 验证抛出异常
            () -> {
              tx2Sub1.validate(); // 验证第二个子事务1
              tx2Sub2.validate(); // 验证第二个子事务2
            })
        .isInstanceOf(ValidationException.class); // 验证抛出验证异常
    tx2Sub1.rollback(); // 回滚第二个子事务1
    tx2Sub2.rollback(); // 回滚第二个子事务2

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个事务
    TwoPhaseCommitTransaction transaction2 = manager2.join(transaction1.getId()); // 加入第一个事务ID开始第二个事务

    result = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(current1 + 1); // 验证余额为current1+1
    result = transaction2.get(prepareGet(1, 0, namespace2, TABLE_2)); // 获取记录
    assertThat(result).isNotPresent(); // 验证结果不存在

    transaction1.prepare(); // 准备提交第一个事务
    transaction2.prepare(); // 准备提交第二个事务
    transaction1.commit(); // 提交第一个事务
    transaction2.commit(); // 提交第二个事务
  }

  @Test // 测试方法注解
  public void // 测试对不存在记录的可串行化扫描写偏斜应抛出验证异常
      commit_WriteSkewWithScanOnNonExistingRecordsWithSerializable_ShouldThrowValidationException()
          throws TransactionException {
    // Arrange // 准备测试数据

    // Act Assert // 执行并验证测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第一个事务
    List<Result> results = transaction1.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 扫描记录
    assertThat(results).isEmpty(); // 验证结果为空
    int count1 = 0; // 设置计数为0
    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, count1 + 1) // 设置余额加1
            .build()); // 构建插入操作

    TwoPhaseCommitTransaction transaction2 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第二个事务
    results = transaction2.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 扫描记录
    assertThat(results).isEmpty(); // 验证结果为空
    int count2 = 0; // 设置计数为0
    transaction2.put( // 插入记录
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, count2 + 1) // 设置余额加1
            .build()); // 构建插入操作

    assertThatCode( // 验证不抛出异常
            () -> {
              transaction1.prepare(); // 准备提交第一个事务
              transaction1.validate(); // 验证第一个事务
              transaction1.commit(); // 提交第一个事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    transaction2.prepare(); // 准备提交第二个事务
    assertThatThrownBy(transaction2::validate).isInstanceOf(ValidationException.class); // 验证验证时抛出验证异常
    transaction2.rollback(); // 回滚第二个事务

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个事务
    Optional<Result> result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(count1 + 1); // 验证余额为count1+1
    result = transaction.get(prepareGet(0, 1, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isNotPresent(); // 验证结果不存在

    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void // 测试对已存在记录的可串行化扫描写偏斜应抛出验证异常
      commit_WriteSkewWithScanOnExistingRecordsWithSerializable_ShouldThrowValidationException()
          throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act Assert // 执行并验证测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第一个事务
    List<Result> results = transaction1.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 扫描记录
    assertThat(results.size()).isEqualTo(2); // 验证返回2条记录
    int count1 = results.size(); // 设置计数为记录数量
    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, count1 + 1) // 设置余额加1
            .build()); // 构建插入操作

    TwoPhaseCommitTransaction transaction2 = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始第二个事务
    results = transaction2.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 扫描记录
    assertThat(results.size()).isEqualTo(2); // 验证返回2条记录
    int count2 = results.size(); // 设置计数为记录数量
    transaction2.put( // 插入记录
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, count2 + 1) // 设置余额加1
            .build()); // 构建插入操作

    assertThatCode( // 验证不抛出异常
            () -> {
              transaction1.prepare(); // 准备提交第一个事务
              transaction1.validate(); // 验证第一个事务
              transaction1.commit(); // 提交第一个事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    transaction2.prepare(); // 准备提交第二个事务
    assertThatThrownBy(transaction2::validate).isInstanceOf(ValidationException.class); // 验证验证时抛出验证异常
    transaction2.rollback(); // 回滚第二个事务

    // Assert // 验证测试结果
    transaction = manager1.begin(); // 开始一个事务
    Optional<Result> result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(count1 + 1); // 验证余额为count1+1
    result = transaction.get(prepareGet(0, 1, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(1); // 验证余额为1

    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void scanAndCommit_MultipleScansGivenInTransactionWithSerializable_ShouldCommitProperly() // 测试可串行化事务中的多次扫描应正确提交
      throws TransactionException {
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表

    // Act Assert // 执行并验证测试操作
    TwoPhaseCommitTransaction transaction = manager1.begin(Isolation.SERIALIZABLE); // 使用可串行化隔离级别开始一个事务
    transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 扫描记录
    transaction.scan(prepareScan(1, namespace1, TABLE_1)); // 扫描记录
    assertThatCode( // 验证不抛出异常
            () -> {
              transaction.prepare(); // 准备提交事务
              transaction.validate(); // 验证事务
              transaction.commit(); // 提交事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  @Test // 测试方法注解
  public void putAndCommit_DeleteGivenInBetweenTransactions_ShouldProduceSerializableResults() // 测试事务间删除操作应产生可串行化结果
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 设置余额为2
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act // 执行测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个事务
    Optional<Result> result = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    int balance1 = getBalance(result.get()); // 获取余额
    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, balance1 + 1) // 设置余额加1
            .build()); // 构建插入操作

    TwoPhaseCommitTransaction transaction2 = manager1.begin(); // 开始第二个事务
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction2.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录
    transaction2.prepare(); // 准备提交第二个事务
    transaction2.commit(); // 提交第二个事务

    // the same transaction processing as transaction1 // 与transaction1相同的事务处理
    TwoPhaseCommitTransaction transaction3 = manager1.begin(); // 开始第三个事务
    result = transaction3.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isNotPresent(); // 验证结果不存在
    int balance3 = 0; // 设置余额为0
    transaction3.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, balance3 + 1) // 设置余额加1
            .build()); // 构建插入操作
    transaction3.prepare(); // 准备提交第三个事务
    transaction3.commit(); // 提交第三个事务

    assertThatThrownBy(transaction1::prepare).isInstanceOf(PreparationException.class); // 验证准备时抛出准备异常
    transaction1.rollback(); // 回滚第一个事务

    // Assert // 验证测试结果
    transaction = manager1.begin(); // 开始一个事务
    result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(1); // 验证余额为1

    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void deleteAndCommit_DeleteGivenInBetweenTransactions_ShouldProduceSerializableResults() // 测试事务间删除操作应产生可串行化结果
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 设置余额为2
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act // 执行测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个事务
    transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录

    TwoPhaseCommitTransaction transaction2 = manager1.begin(); // 开始第二个事务
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction2.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录
    transaction2.prepare(); // 准备提交第二个事务
    transaction2.commit(); // 提交第二个事务

    TwoPhaseCommitTransaction transaction3 = manager1.begin(); // 开始第三个事务
    Optional<Result> result = transaction3.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isNotPresent(); // 验证结果不存在
    int balance3 = 0; // 设置余额为0
    transaction3.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
            .intValue(BALANCE, balance3 + 1) // 设置余额加1
            .build()); // 构建插入操作
    transaction3.prepare(); // 准备提交第三个事务
    transaction3.commit(); // 提交第三个事务

    assertThatThrownBy(transaction1::prepare).isInstanceOf(PreparationException.class); // 验证准备时抛出准备异常
    transaction1.rollback(); // 回滚第一个事务

    // Assert // 验证测试结果
    transaction = manager1.begin(); // 开始一个事务
    result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(1); // 验证余额为1

    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void get_PutCalledBefore_ShouldGet() throws TransactionException { // 测试插入后获取应能获取到
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务

    // Act // 执行测试操作
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备获取操作
    Optional<Result> result = transaction.get(get); // 获取记录
    assertThatCode( // 验证不抛出异常
            () -> {
              transaction.prepare(); // 准备提交事务
              transaction.commit(); // 提交事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证测试结果
    assertThat(result).isPresent(); // 验证结果存在
    assertThat(getBalance(result.get())).isEqualTo(1); // 验证余额为1
  }

  @Test // 测试方法注解
  public void get_DeleteCalledBefore_ShouldReturnEmpty() throws TransactionException { // 测试删除后获取应返回空
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act // 执行测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    Optional<Result> resultBefore = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 删除前获取记录
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录
    Optional<Result> resultAfter = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 删除后获取记录

    assertThatCode( // 验证不抛出异常
            () -> {
              transaction1.prepare(); // 准备提交事务
              transaction1.commit(); // 提交事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证测试结果
    assertThat(resultBefore.isPresent()).isTrue(); // 验证删除前结果存在
    assertThat(resultAfter.isPresent()).isFalse(); // 验证删除后结果不存在
  }

  @Test // 测试方法注解
  public void delete_PutCalledBefore_ShouldDelete() throws TransactionException { // 测试插入后删除应删除
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act Assert // 执行并验证测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    Optional<Result> resultBefore = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 插入前获取记录
    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 设置余额为2
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录

    assertThatCode( // 验证不抛出异常
            () -> {
              transaction1.prepare(); // 准备提交事务
              transaction1.commit(); // 提交事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证测试结果
    TwoPhaseCommitTransaction transaction2 = manager1.begin(); // 开始第二个两阶段提交事务
    Optional<Result> resultAfter = transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录

    assertThat(resultBefore.isPresent()).isTrue(); // 验证插入前结果存在
    assertThat(resultAfter.isPresent()).isFalse(); // 验证删除后结果不存在

    transaction2.prepare(); // 准备提交事务
    transaction2.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void put_DeleteCalledBefore_ShouldThrowIllegalArgumentException() // 测试删除后插入应抛出非法参数异常
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act // 执行测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 准备获取操作
    transaction1.get(get); // 获取记录
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录
    Throwable thrown = // 捕获异常
        catchThrowable(
            () ->
                transaction1.put( // 尝试插入记录
                    Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 指定键
                        .intValue(BALANCE, 2) // 设置余额
                        .build())); // 构建插入操作
    transaction1.rollback(); // 回滚事务

    // Assert // 验证测试结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证抛出非法参数异常
  }

  @Test // 测试方法注解
  public void scan_OverlappingPutGivenBefore_ShouldIllegalArgumentException() // 测试重叠的插入后扫描应抛出非法参数异常
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1

    // Act Assert // 执行并验证测试操作
    assertThatThrownBy(() -> transaction.scan(prepareScan(0, 0, 0, namespace1, TABLE_1))) // 验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出非法参数异常

    transaction.rollback(); // 回滚事务
  }

  @Test // 测试方法注解
  public void scan_NonOverlappingPutGivenBefore_ShouldScan() throws TransactionException { // 测试非重叠的插入后扫描应能扫描
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1

    // Act Assert // 执行并验证测试操作
    assertThatCode(() -> transaction.scan(prepareScan(0, 1, 1, namespace1, TABLE_1))) // 验证不抛出异常
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务
  }

  @Test // 测试方法注解
  public void scan_DeleteGivenBefore_ShouldThrowIllegalArgumentException() // 测试删除后扫描应抛出非法参数异常
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act Assert // 执行并验证测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录
    Scan scan = prepareScan(0, 0, 1, namespace1, TABLE_1); // 准备扫描操作
    assertThatThrownBy(() -> transaction1.scan(scan)).isInstanceOf(IllegalArgumentException.class); // 验证抛出非法参数异常
    transaction1.rollback(); // 回滚事务
  }

  @Test // 测试方法注解
  public void start_CorrectTransactionIdGiven_ShouldNotThrowAnyExceptions() { // 测试正确的交易ID不应抛出异常
    // Arrange // 准备测试数据
    String transactionId = ANY_ID_1; // 设置交易ID

    // Act Assert // 执行并验证测试操作
    assertThatCode( // 验证不抛出异常
            () -> {
              TwoPhaseCommitTransaction transaction = manager1.begin(transactionId); // 使用指定交易ID开始事务
              transaction.prepare(); // 准备提交事务
              transaction.commit(); // 提交事务
            })
        .doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  @Test // 测试方法注解
  public void start_EmptyTransactionIdGiven_ShouldThrowIllegalArgumentException() { // 测试空的交易ID应抛出非法参数异常
    // Arrange // 准备测试数据
    String transactionId = ""; // 设置空交易ID

    // Act Assert // 执行并验证测试操作
    assertThatThrownBy(() -> manager1.begin(transactionId)) // 验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出非法参数异常
  }

  @Test // 测试方法注解
  public void getState_forSuccessfulTransaction_ShouldReturnCommittedState() // 测试成功事务的状态应返回已提交状态
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act // 执行测试操作
    TransactionState state = manager1.getState(transaction.getId()); // 获取事务状态

    // Assert // 验证测试结果
    assertThat(state).isEqualTo(TransactionState.COMMITTED); // 验证状态为已提交
  }

  @Test // 测试方法注解
  public void getState_forFailedTransaction_ShouldReturnAbortedState() throws TransactionException { // 测试失败事务的状态应返回已中止状态
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1

    TwoPhaseCommitTransaction transaction2 = manager1.begin(); // 开始第二个两阶段提交事务
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction2.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction2.prepare(); // 准备提交第二个事务
    transaction2.commit(); // 提交第二个事务

    assertThatCode(transaction1::prepare).isInstanceOf(PreparationException.class); // 验证准备时抛出准备异常
    transaction1.rollback(); // 回滚第一个事务

    // Act // 执行测试操作
    TransactionState state = manager1.getState(transaction1.getId()); // 获取事务状态

    // Assert // 验证测试结果
    assertThat(state).isEqualTo(TransactionState.ABORTED); // 验证状态为已中止
  }

  @Test // 测试方法注解
  public void abort_forOngoingTransaction_ShouldAbortCorrectly() throws TransactionException { // 测试中止进行中的事务应正确中止
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 获取记录
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1

    // Act // 执行测试操作
    manager1.abort(transaction.getId()); // 中止事务

    transaction.prepare(); // 准备提交事务
    assertThatCode(transaction::commit).isInstanceOf(CommitException.class); // 验证提交时抛出提交异常
    transaction.rollback(); // 回滚事务

    // Assert // 验证测试结果
    TransactionState state = manager1.getState(transaction.getId()); // 获取事务状态
    assertThat(state).isEqualTo(TransactionState.ABORTED); // 验证状态为已中止
  }

  @Test // 测试方法注解
  public void scanAll_DeleteGivenBefore_ShouldThrowIllegalArgumentException() // 测试删除后全表扫描应抛出非法参数异常
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Act Assert // 执行并验证测试操作
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 删除记录
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 准备全表扫描操作
    assertThatThrownBy(() -> transaction1.scan(scanAll)) // 验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出非法参数异常
    transaction1.rollback(); // 回滚事务
  }

  @Test // 测试方法注解
  public void scanAll_NonOverlappingPutGivenBefore_ShouldScanAll() throws TransactionException { // 测试非重叠的插入后全表扫描应能全表扫描
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction1 = manager1.begin(); // 开始第一个两阶段提交事务
    TwoPhaseCommitTransaction transaction2 = manager2.join(transaction1.getId()); // 加入第一个事务ID开始第二个两阶段提交事务

    transaction1.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1

    // Act // 执行测试操作
    assertThatCode(() -> transaction2.scan(prepareScanAll(namespace2, TABLE_2))) // 验证不抛出异常
        .doesNotThrowAnyException(); // 验证不抛出任何异常

    transaction1.rollback(); // 回滚第一个事务
    transaction2.rollback(); // 回滚第二个事务
  }

  @Test // 测试方法注解
  public void scanAll_OverlappingPutGivenBefore_ShouldThrowIllegalArgumentException() // 测试重叠的插入后全表扫描应抛出非法参数异常
      throws TransactionException {
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    transaction.put( // 插入记录
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 设置余额为1

    // Act // 执行测试操作
    assertThatThrownBy(() -> transaction.scan(prepareScanAll(namespace1, TABLE_1))) // 验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出非法参数异常

    transaction.rollback(); // 回滚事务
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForCommittedRecord_ShouldReturnRecord() // 测试全表扫描已提交记录应返回记录
      throws TransactionException {
    // Arrange // 准备测试数据
    populate(manager1, namespace1, TABLE_1); // 填充第一个管理器的第一个表
    TwoPhaseCommitTransaction transaction = manager1.begin(); // 开始一个两阶段提交事务
    Scan scanAll = Scan.newBuilder(prepareScanAll(namespace1, TABLE_1)).limit(1).build(); // 准备全表扫描操作,限制返回1条

    // Act // 执行测试操作
    List<Result> results = transaction.scan(scanAll); // 执行全表扫描
    transaction.prepare(); // 准备提交事务
    transaction.rollback(); // 回滚事务

    // Assert // 验证测试结果
    assertThat(results.size()).isEqualTo(1); // 验证返回1条记录
    Assertions.assertThat( // 验证事务状态
            ((TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult()).getState())
        .isEqualTo(TransactionState.COMMITTED); // 验证状态为已提交
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback() // 测试全表扫描已删除且协调器状态为已中止的记录应回滚
      throws TransactionException, CoordinatorException, ExecutionException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldRollback( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试全表扫描已删除且协调器状态为已提交的记录应前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldRollforward( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  @Test // 测试方法注解
  public void // 测试全表扫描已删除且协调器状态不存在已过期的应中止事务
      scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  @Test // 测试方法注解
  public void // 测试全表扫描已删除且协调器状态不存在未过期的应中止事务
      scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForNonExisting_ShouldReturnEmpty() throws TransactionException { // 测试全表扫描不存在的记录应返回空
    // Arrange // 准备测试数据
    TwoPhaseCommitTransaction putTransaction = manager1.begin(); // 开始一个两阶段提交事务
    putTransaction.put(preparePut(0, 0, namespace1, TABLE_1)); // 插入记录
    putTransaction.prepare(); // 准备提交事务
    putTransaction.commit(); // 提交事务

    TwoPhaseCommitTransaction transaction = manager2.begin(); // 开始第二个两阶段提交事务
    Scan scanAll = // 准备全表扫描操作
        Scan.newBuilder()
            .namespace(namespace2) // 指定命名空间
            .table(TABLE_2) // 指定表
            .all() // 扫描所有记录
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
            .build(); // 构建扫描操作

    // Act // 执行测试操作
    List<Result> results = transaction.scan(scanAll); // 执行全表扫描
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务

    // Assert // 验证测试结果
    assertThat(results.size()).isEqualTo(0); // 验证返回0条记录
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback() // 测试全表扫描已准备且协调器状态为已中止的记录应回滚
      throws TransactionException, CoordinatorException, ExecutionException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldRollback( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  @Test // 测试方法注解
  public void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward() // 测试全表扫描已准备且协调器状态为已提交的记录应前滚
      throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldRollforward( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  @Test // 测试方法注解
  public void // 测试全表扫描已准备且协调器状态不存在已过期的应中止事务
      scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  @Test // 测试方法注解
  public void // 测试全表扫描已准备且协调器状态不存在未过期的应中止事务
      scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction()
          throws ExecutionException, CoordinatorException, TransactionException {
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldNotAbortTransaction( // 调用通用测试方法
        SelectionType.SCAN_ALL); // 传入全表扫描类型
  }

  private void populate(TwoPhaseConsensusCommitManager manager, String namespace, String table) // 填充表的私有方法
      throws TransactionException {
    TwoPhaseCommitTransaction transaction = manager.begin(); // 开始一个两阶段提交事务
    for (int i = 0; i < NUM_ACCOUNTS; i++) { // 循环账户数量
      for (int j = 0; j < NUM_TYPES; j++) { // 循环账户类型数量
        Key partitionKey = Key.ofInt(ACCOUNT_ID, i); // 构建分区键
        Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, j); // 构建聚类键
        transaction.put( // 插入记录
            Put.newBuilder()
                .namespace(namespace) // 指定命名空间
                .table(table) // 指定表
                .partitionKey(partitionKey) // 指定分区键
                .clusteringKey(clusteringKey) // 指定聚类键
                .intValue(BALANCE, INITIAL_BALANCE) // 设置初始余额
                .build()); // 构建插入操作
      }
    }
    transaction.prepare(); // 准备提交事务
    transaction.commit(); // 提交事务
  }

  private Scan prepareScanAll(String namespace, String table) { // 准备全表扫描操作的私有方法
    return Scan.newBuilder()
        .namespace(namespace) // 指定命名空间
        .table(table) // 指定表
        .all() // 扫描所有记录
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
        .build(); // 构建扫描操作
  }

  private void populatePreparedRecordAndCoordinatorStateRecordForStorage1( // 填充已准备记录和协调器状态记录的私有方法
      TransactionState recordState, long preparedAt, TransactionState coordinatorState)
      throws ExecutionException, CoordinatorException {
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 构建分区键
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 构建聚类键
    Put put = // 构建插入操作
        Put.newBuilder()
            .namespace(namespace1) // 指定命名空间
            .table(TABLE_1) // 指定表
            .partitionKey(partitionKey) // 指定分区键
            .clusteringKey(clusteringKey) // 指定聚类键
            .intValue(BALANCE, INITIAL_BALANCE) // 设置初始余额
            .textValue(Attribute.ID, ANY_ID_2) // 设置事务ID属性
            .intValue(Attribute.STATE, recordState.get()) // 设置记录状态属性
            .intValue(Attribute.VERSION, 2) // 设置版本属性
            .bigIntValue(Attribute.PREPARED_AT, preparedAt) // 设置准备时间属性
            .textValue(Attribute.BEFORE_ID, ANY_ID_1) // 设置之前事务ID属性
            .intValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()) // 设置之前状态属性
            .intValue(Attribute.BEFORE_VERSION, 1) // 设置之前版本属性
            .bigIntValue(Attribute.BEFORE_PREPARED_AT, 1) // 设置之前准备时间属性
            .bigIntValue(Attribute.BEFORE_COMMITTED_AT, 1) // 设置之前提交时间属性
            .build(); // 构建插入操作
    storage1.put(put); // 执行插入操作

    if (coordinatorState == null) { // 如果协调器状态为null
      return; // 直接返回
    }
    State state = new State(ANY_ID_2, coordinatorState); // 创建协调器状态
    coordinatorForStorage1.putState(state); // 设置协调器状态
  }

  private void transfer( // 执行转账操作的私有方法
      int fromId, // 转出账户ID
      int fromType, // 转出账户类型
      String fromNamespace, // 转出命名空间
      String fromTable, // 转出表
      TwoPhaseCommitTransaction fromTx, // 转出事务
      int toId, // 转入账户ID
      int toType, // 转入账户类型
      String toNamespace, // 转入命名空间
      String toTable, // 转入表
      TwoPhaseCommitTransaction toTx, // 转入事务
      int amount) // 转账金额
      throws TransactionException {
    int fromBalance =
        fromTx.get(prepareGet(fromId, fromType, fromNamespace, fromTable)).get().getInt(BALANCE); // 获取转出账户余额
    int toBalance = toTx.get(prepareGet(toId, toType, toNamespace, toTable)).get().getInt(BALANCE); // 获取转入账户余额
    fromTx.put( // 更新转出账户余额
        Put.newBuilder(preparePut(fromId, fromType, fromNamespace, fromTable)) // 指定键
            .intValue(BALANCE, fromBalance - amount) // 设置余额减去转账金额
            .build()); // 构建插入操作
    toTx.put( // 更新转入账户余额
        Put.newBuilder(preparePut(toId, toType, toNamespace, toTable)) // 指定键
            .intValue(BALANCE, toBalance + amount) // 设置余额加上转账金额
            .build()); // 构建插入操作
  }

  private void deletes( // 执行删除操作的私有方法
      int id, // 第一个账户ID
      int type, // 第一个账户类型
      String namespace, // 第一个命名空间
      String table, // 第一个表
      TwoPhaseCommitTransaction tx, // 第一个事务
      int anotherId, // 第二个账户ID
      int anotherType, // 第二个账户类型
      String anotherNamespace, // 第二个命名空间
      String anotherTable, // 第二个表
      TwoPhaseCommitTransaction anotherTx) // 第二个事务
      throws TransactionException {
    tx.get(prepareGet(id, type, namespace, table)); // 获取第一个账户记录
    anotherTx.get(prepareGet(anotherId, anotherType, anotherNamespace, anotherTable)); // 获取第二个账户记录
    tx.delete(prepareDelete(id, type, namespace, table)); // 删除第一个账户记录
    anotherTx.delete(prepareDelete(anotherId, anotherType, anotherNamespace, anotherTable)); // 删除第二个账户记录
  }

  private Get prepareGet(int id, int type, String namespace, String table) { // 准备获取操作的私有方法
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 构建分区键
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 构建聚类键
    return Get.newBuilder()
        .namespace(namespace) // 指定命名空间
        .table(table) // 指定表
        .partitionKey(partitionKey) // 指定分区键
        .clusteringKey(clusteringKey) // 指定聚类键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
        .build(); // 构建获取操作
  }

  private Scan prepareScan(int id, int fromType, int toType, String namespace, String table) { // 准备范围扫描操作的私有方法
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 构建分区键
    return Scan.newBuilder()
        .namespace(namespace) // 指定命名空间
        .table(table) // 指定表
        .partitionKey(partitionKey) // 指定分区键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
        .start(Key.ofInt(ACCOUNT_TYPE, fromType)) // 设置扫描起始位置
        .end(Key.ofInt(ACCOUNT_TYPE, toType)) // 设置扫描结束位置
        .build(); // 构建扫描操作
  }

  private Scan prepareScan(int id, String namespace, String table) { // 准备扫描操作的私有方法
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 构建分区键
    return Scan.newBuilder()
        .namespace(namespace) // 指定命名空间
        .table(table) // 指定表
        .partitionKey(partitionKey) // 指定分区键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
        .build(); // 构建扫描操作
  }

  private Put preparePut(int id, int type, String namespace, String table) { // 准备插入操作的私有方法
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 构建分区键
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 构建聚类键
    return Put.newBuilder()
        .namespace(namespace) // 指定命名空间
        .table(table) // 指定表
        .partitionKey(partitionKey) // 指定分区键
        .clusteringKey(clusteringKey) // 指定聚类键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
        .build(); // 构建插入操作
  }

  private Delete prepareDelete(int id, int type, String namespace, String table) { // 准备删除操作的私有方法
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 构建分区键
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 构建聚类键
    return Delete.newBuilder()
        .namespace(namespace) // 指定命名空间
        .table(table) // 指定表
        .partitionKey(partitionKey) // 指定分区键
        .clusteringKey(clusteringKey) // 指定聚类键
        .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
        .build(); // 构建删除操作
  }

  private int getAccountId(Result result) { // 获取账户ID的私有方法
    assertThat(result.contains(ACCOUNT_ID)).isTrue(); // 验证结果包含账户ID
    return result.getInt(ACCOUNT_ID); // 返回账户ID
  }

  private int getAccountType(Result result) { // 获取账户类型的私有方法
    assertThat(result.contains(ACCOUNT_TYPE)).isTrue(); // 验证结果包含账户类型
    return result.getInt(ACCOUNT_TYPE); // 返回账户类型
  }

  private int getBalance(Result result) { // 获取余额的私有方法
    assertThat(result.contains(BALANCE)).isTrue(); // 验证结果包含余额
    return result.getInt(BALANCE); // 返回余额
  }

  private enum SelectionType { // 选择类型枚举
    GET, // 获取类型
    SCAN, // 扫描类型
    SCAN_ALL // 全表扫描类型
  }
}