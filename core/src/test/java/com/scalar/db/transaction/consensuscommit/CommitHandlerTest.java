package com.scalar.db.transaction.consensuscommit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Put;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TransactionState;
import com.scalar.db.common.StorageInfoImpl;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.ValidationConflictException;
import com.scalar.db.io.Key;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class CommitHandlerTest { // 测试ConsensusCommit框架中的CommitHandler类,验证事务提交的各种场景
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 任意命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 任意表名常量
  private static final String ANY_NAME_1 = "name1"; // 任意名称1常量
  private static final String ANY_NAME_2 = "name2"; // 任意名称2常量
  private static final String ANY_NAME_3 = "name3"; // 任意名称3常量
  private static final String ANY_TEXT_1 = "text1"; // 任意文本1常量
  private static final String ANY_TEXT_2 = "text2"; // 任意文本2常量
  private static final String ANY_TEXT_3 = "text3"; // 任意文本3常量
  private static final String ANY_TEXT_4 = "text4"; // 任意文本4常量
  private static final String ANY_ID = "id"; // 任意ID常量
  private static final int ANY_INT_1 = 100; // 任意整数1常量
  private static final int ANY_INT_2 = 200; // 任意整数2常量

  @Mock protected DistributedStorage storage; // 模拟的分布式存储接口
  @Mock protected Coordinator coordinator; // 模拟的协调器,用于管理事务状态
  @Mock protected TransactionTableMetadataManager tableMetadataManager; // 模拟的事务表元数据管理器
  @Mock protected StorageInfoProvider storageInfoProvider; // 模拟的存储信息提供者
  @Mock protected ConsensusCommitConfig config; // 模拟的ConsensusCommit配置
  @Mock protected BeforePreparationHook beforePreparationHook; // 模拟的准备前钩子
  @Mock protected Future<Void> beforePreparationHookFuture; // 模拟的准备前钩子Future

  private CommitHandler handler; // 被测试的CommitHandler实例
  protected ParallelExecutor parallelExecutor; // 并行执行器,用于并行执行操作
  protected MutationsGrouper mutationsGrouper; // 变更分组器,用于对变更进行分组

  protected String anyId() { // 返回任意事务ID
    return ANY_ID;
  }

  protected void extraInitialize() {} // 额外的初始化方法,供子类重写

  protected void extraCleanup() {} // 额外的清理方法,供子类重写

  protected CommitHandler createCommitHandler(boolean coordinatorWriteOmissionOnReadOnlyEnabled) { // 创建CommitHandler实例
    return new CommitHandler(
        storage,
        coordinator,
        tableMetadataManager,
        parallelExecutor,
        new MutationsGrouper(storageInfoProvider),
        coordinatorWriteOmissionOnReadOnlyEnabled,
        false);
  }

  protected CommitHandler createCommitHandlerWithOnePhaseCommit() { // 创建启用一阶段提交的CommitHandler实例
    return new CommitHandler(
        storage, coordinator, tableMetadataManager, parallelExecutor, mutationsGrouper, true, true);
  }

  @BeforeEach
  void setUp() throws Exception { // 每个测试方法执行前的初始化
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解

    parallelExecutor = new ParallelExecutor(config); // 创建并行执行器
    handler = spy(createCommitHandler(true)); // 创建并监视CommitHandler实例
    mutationsGrouper = spy(new MutationsGrouper(storageInfoProvider)); // 创建并监视变更分组器

    extraInitialize(); // 执行额外的初始化

    // Arrange
    when(storageInfoProvider.getStorageInfo(ANY_NAMESPACE_NAME)) // 任意命名空间名称常量
        .thenReturn(
            new StorageInfoImpl(
                "storage1", StorageInfo.MutationAtomicityUnit.PARTITION, Integer.MAX_VALUE, false));
  }

  @AfterEach
  void tearDown() { // 每个测试方法执行后的清理
    extraCleanup(); // 执行额外的清理

    parallelExecutor.close(); // 关闭并行执行器
  }

  private Put preparePut1() { // 准备第一个Put操作
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 任意名称1常量
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 任意名称2常量
    return Put.newBuilder() // 构建Put操作
        .namespace(ANY_NAMESPACE_NAME) // 任意命名空间名称常量
        .table(ANY_TABLE_NAME) // 任意表名常量
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 任意名称3常量
        .build();
  }

  private Put preparePut2() { // 准备第二个Put操作
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_3); // 任意名称1常量
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_4); // 任意名称2常量
    return Put.newBuilder() // 构建Put操作
        .namespace(ANY_NAMESPACE_NAME) // 任意命名空间名称常量
        .table(ANY_TABLE_NAME) // 任意表名常量
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_2) // 任意名称3常量
        .build();
  }

  private Put preparePut3() { // 准备第三个Put操作
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 任意名称1常量
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_3); // 任意名称2常量
    return Put.newBuilder() // 构建Put操作
        .namespace(ANY_NAMESPACE_NAME) // 任意命名空间名称常量
        .table(ANY_TABLE_NAME) // 任意表名常量
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_2) // 任意名称3常量
        .build();
  }

  private Get prepareGet() { // 准备Get操作
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 任意名称1常量
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_3); // 任意名称2常量
    return Get.newBuilder()
        .namespace(ANY_NAMESPACE_NAME) // 任意命名空间名称常量
        .table(ANY_TABLE_NAME) // 任意表名常量
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build();
  }

  private Delete prepareDelete() { // 准备Delete操作
    return Delete.newBuilder()
        .namespace(ANY_NAMESPACE_NAME) // 任意命名空间名称常量
        .table(ANY_TABLE_NAME) // 任意表名常量
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 任意名称1常量
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 任意名称2常量
        .build();
  }

  private Snapshot prepareSnapshotWithDifferentPartitionPut() { // 准备包含不同分区Put操作的快照
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    // different partition
    Put put1 = preparePut1(); // 准备第一个Put
    Put put2 = preparePut2(); // 准备第二个Put
    snapshot.putIntoWriteSet(new Snapshot.Key(put1), put1); // 将put1加入写集
    snapshot.putIntoWriteSet(new Snapshot.Key(put2), put2); // 将put2加入写集

    Get get = prepareGet(); // 准备Get操作
    snapshot.putIntoGetSet(get, Optional.empty()); // 将get加入读集

    return snapshot;
  }

  private Snapshot prepareSnapshotWithSamePartitionPut() { // 准备包含相同分区Put操作的快照
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    // same partition
    Put put1 = preparePut1(); // 准备第一个Put
    Put put3 = preparePut3(); // 准备第三个Put
    snapshot.putIntoWriteSet(new Snapshot.Key(put1), put1); // 将put1加入写集
    snapshot.putIntoWriteSet(new Snapshot.Key(put3), put3); // 将put3加入写集

    Get get = prepareGet(); // 准备Get操作
    snapshot.putIntoGetSet(get, Optional.empty()); // 将get加入读集

    return snapshot;
  }

  private Snapshot prepareSnapshotWithoutWrites() { // 准备不包含写操作的快照
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    Get get = prepareGet(); // 准备Get操作
    snapshot.putIntoGetSet(get, Optional.empty()); // 将get加入读集

    return snapshot;
  }

  private Snapshot prepareSnapshotWithoutReads() { // 准备不包含读操作的快照
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    // same partition
    Put put1 = preparePut1(); // 准备第一个Put
    Put put3 = preparePut3(); // 准备第三个Put
    snapshot.putIntoWriteSet(new Snapshot.Key(put1), put1); // 将put1加入写集
    snapshot.putIntoWriteSet(new Snapshot.Key(put3), put3); // 将put3加入写集

    return snapshot;
  }

  private Snapshot prepareSnapshotWithIsolation(Isolation isolation) { // 准备指定隔离级别的快照
    return new Snapshot(anyId(), isolation, tableMetadataManager, new ParallelExecutor(config));
  }

  private Snapshot prepareSnapshot() { // 准备默认快照
    return new Snapshot(
        anyId(), Isolation.SNAPSHOT, tableMetadataManager, new ParallelExecutor(config));
  }

  private void setBeforePreparationHookIfNeeded(boolean withBeforePreparationHook) { // 根据条件设置准备前钩子
    if (withBeforePreparationHook) { // 如果需要设置钩子
      doReturn(beforePreparationHookFuture).when(beforePreparationHook).handle(any(), any()); // 模拟钩子处理
      handler.setBeforePreparationHook(beforePreparationHook); // 设置钩子
    }
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void commit_SnapshotWithDifferentPartitionPutsGiven_ShouldCommitRespectively( // 测试不同分区的Put操作应分别提交
      boolean withBeforePreparationHook)
      throws CommitException, UnknownTransactionStatusException, ExecutionException,
          CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithDifferentPartitionPut()); // 准备包含不同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doNothingWhenCoordinatorPutState(); // 模拟协调器状态写入
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(storage, times(4)).mutate(anyList()); // 验证存储变更被调用4次(每个分区两次:准备+提交)
    verify(snapshot).toSerializable(storage); // 验证快照序列化
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void commit_SnapshotWithSamePartitionPutsGiven_ShouldCommitAtOnce( // 测试相同分区的Put操作应一次性提交
      boolean withBeforePreparationHook)
      throws CommitException, UnknownTransactionStatusException, ExecutionException,
          CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithSamePartitionPut()); // 准备包含相同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doNothingWhenCoordinatorPutState(); // 模拟协调器状态写入
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verify(snapshot).toSerializable(storage); // 验证快照序列化
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void commit_InReadOnlyMode_ShouldNotPrepareRecordsAndCommitStateAndCommitRecords( // 测试只读模式下不应准备记录和提交状态
      boolean withBeforePreparationHook)
      throws CommitException, UnknownTransactionStatusException, ExecutionException,
          CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithoutWrites()); // 准备不包含写操作的快照
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, true, false); // 创建只读事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(storage, never()).mutate(anyList()); // 验证存储变更未被调用
    verify(snapshot).toSerializable(storage); // 验证快照序列化
    verify(coordinator, never()).putState(any()); // 验证协调器状态写入未被调用
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void
      commit_NoWritesAndDeletesInSnapshot_ShouldNotPrepareRecordsAndCommitStateAndCommitRecords( // 测试无写和删除操作时不应准备记录和提交状态
          boolean withBeforePreparationHook)
          throws CommitException, UnknownTransactionStatusException, ExecutionException,
              CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithoutWrites()); // 准备不包含写操作的快照
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(storage, never()).mutate(anyList()); // 验证存储变更未被调用
    verify(snapshot).toSerializable(storage); // 验证快照序列化
    verify(coordinator, never()).putState(any()); // 验证协调器状态写入未被调用
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void
      commit_NoWritesAndDeletesInSnapshot_CoordinatorWriteOmissionOnReadOnlyDisabled_ShouldNotPrepareRecordsAndCommitRecordsButShouldCommitState( // 测试禁用协调器只读省略时应提交状态但不提交记录
          boolean withBeforePreparationHook)
          throws CommitException, UnknownTransactionStatusException, ExecutionException,
              CoordinatorException, ValidationConflictException {
    // Arrange
    handler = spy(createCommitHandler(false)); // 创建禁用协调器只读省略的handler
    Snapshot snapshot = spy(prepareSnapshotWithoutWrites()); // 准备不包含写操作的快照
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(storage, never()).mutate(anyList()); // 验证存储变更未被调用
    verify(snapshot).toSerializable(storage); // 验证快照序列化
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void
      commit_NoWritesAndDeletesInSnapshot_ValidationFailed_ShouldNotPrepareRecordsAndAbortStateAndRollbackRecords( // 测试验证失败时应中止状态并回滚记录
          boolean withBeforePreparationHook)
          throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithoutWrites()); // 准备不包含写操作的快照
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    doThrow(ValidationConflictException.class).when(snapshot).toSerializable(storage); // 模拟验证冲突异常
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act Assert
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitConflictException.class); // 执行并验证抛出CommitConflictException

    // Assert
    verify(storage, never()).mutate(anyList()); // 验证存储变更未被调用
    verify(snapshot).toSerializable(storage); // 验证快照序列化
    verify(coordinator, never()).putState(any()); // 验证协调器状态写入未被调用
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler).onFailureBeforeCommit(any());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void
      commit_NoWritesAndDeletesInSnapshot_ValidationFailed_CoordinatorWriteOmissionOnReadOnlyDisabled_ShouldNotPrepareRecordsAndRollbackRecordsButShouldAbortState( // 测试禁用协调器只读省略且验证失败时应中止状态
          boolean withBeforePreparationHook)
          throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    handler = spy(createCommitHandler(false)); // 创建禁用协调器只读省略的handler
    Snapshot snapshot = spy(prepareSnapshotWithoutWrites()); // 准备不包含写操作的快照
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    doThrow(ValidationConflictException.class).when(snapshot).toSerializable(storage); // 模拟验证冲突异常
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act Assert
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitConflictException.class); // 执行并验证抛出CommitConflictException

    // Assert
    verify(storage, never()).mutate(anyList()); // 验证存储变更未被调用
    verify(snapshot).toSerializable(storage); // 验证快照序列化
    verify(coordinator).putState(any());
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler).onFailureBeforeCommit(any());
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  public void commit_NoReadsInSnapshot_ShouldNotValidateRecords(boolean withBeforePreparationHook) // 测试无读操作时不应验证记录
      throws CommitException, UnknownTransactionStatusException, ExecutionException,
          CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithoutReads()); // 准备不包含读操作的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doNothingWhenCoordinatorPutState(); // 模拟协调器状态写入
    setBeforePreparationHookIfNeeded(withBeforePreparationHook); // 设置准备前钩子
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verify(snapshot, never()).toSerializable(storage); // 验证快照序列化未被调用
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verifyBeforePreparationHook(withBeforePreparationHook, context); // 验证准备前钩子
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @Test
  public void commit_NoMutationExceptionThrownInPrepareRecords_ShouldThrowCCException()
      throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(NoMutationException.class).when(storage).mutate(anyList()); // 模拟抛出NoMutationException
    doNothing().when(coordinator).putState(any(Coordinator.State.class)); // 模拟协调器状态写入
    doNothing().when(handler).rollbackRecords(any(TransactionContext.class)); // 模拟回滚记录
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitConflictException.class); // 执行并验证抛出CommitConflictException

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void commit_RetriableExecutionExceptionThrownInPrepareRecords_ShouldThrowCCException()
      throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(RetriableExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出RetriableExecutionException
    doNothing().when(coordinator).putState(any(Coordinator.State.class)); // 模拟协调器状态写入
    doNothing().when(handler).rollbackRecords(any(TransactionContext.class)); // 模拟回滚记录
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitConflictException.class); // 执行并验证抛出CommitConflictException

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void commit_ExceptionThrownInPrepareRecords_ShouldAbortAndRollbackRecords()
      throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(ExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出ExecutionException
    doNothing().when(coordinator).putState(any(Coordinator.State.class)); // 模拟协调器状态写入
    doNothing().when(handler).rollbackRecords(any(TransactionContext.class)); // 模拟回滚记录
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInPrepareRecordsAndCoordinatorConflictExceptionThrownInCoordinatorAbortThenAbortedReturnedInGetState_ShouldRollbackRecords()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(ExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出ExecutionException
    doThrow(CoordinatorConflictException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    doReturn(Optional.of(new Coordinator.State(anyId(), TransactionState.ABORTED)))
        .when(coordinator)
        .getState(anyId());
    doNothing().when(handler).rollbackRecords(any(TransactionContext.class)); // 模拟回滚记录
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(coordinator).getState(anyId());
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInPrepareRecordsAndCoordinatorConflictExceptionThrownInCoordinatorAbortThenNothingReturnedInGetState_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(ExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出ExecutionException
    doThrow(CoordinatorConflictException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    doReturn(Optional.empty()).when(coordinator).getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(coordinator).getState(anyId());
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInPrepareRecordsAndCoordinatorConflictExceptionThrownInCoordinatorAbortThenExceptionThrownInGetState_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(ExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出ExecutionException
    doThrow(CoordinatorConflictException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    doThrow(CoordinatorException.class).when(coordinator).getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(coordinator).getState(anyId());
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInPrepareRecordsAndCoordinatorExceptionThrownInCoordinatorAbort_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(ExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出ExecutionException
    doThrow(CoordinatorException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void commit_ValidationConflictExceptionThrownInValidation_ShouldAbortAndRollbackRecords()
      throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithDifferentPartitionPut()); // 准备包含不同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrow(ValidationConflictException.class).when(snapshot).toSerializable(storage); // 模拟验证冲突异常
    doNothing().when(coordinator).putState(any(Coordinator.State.class)); // 模拟协调器状态写入
    doNothing().when(handler).rollbackRecords(any(TransactionContext.class)); // 模拟回滚记录
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void commit_ExceptionThrownInValidation_ShouldAbortAndRollbackRecords()
      throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithDifferentPartitionPut()); // 准备包含不同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrow(ExecutionException.class).when(snapshot).toSerializable(storage);
    doNothing().when(coordinator).putState(any(Coordinator.State.class)); // 模拟协调器状态写入
    doNothing().when(handler).rollbackRecords(any(TransactionContext.class)); // 模拟回滚记录
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInValidationAndCoordinatorConflictExceptionThrownInCoordinatorAbortThenAbortedReturnedInGetState_ShouldRollbackRecords()
          throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithDifferentPartitionPut()); // 准备包含不同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrow(ExecutionException.class).when(snapshot).toSerializable(storage);
    doThrow(CoordinatorConflictException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    doReturn(Optional.of(new Coordinator.State(anyId(), TransactionState.ABORTED)))
        .when(coordinator)
        .getState(anyId());
    doNothing().when(handler).rollbackRecords(any(TransactionContext.class)); // 模拟回滚记录
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(coordinator).getState(anyId());
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInValidationAndCoordinatorConflictExceptionThrownInCoordinatorAbortThenNothingReturnedInGetState_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithDifferentPartitionPut()); // 准备包含不同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrow(ExecutionException.class).when(snapshot).toSerializable(storage);
    doThrow(CoordinatorConflictException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    doReturn(Optional.empty()).when(coordinator).getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(coordinator).getState(anyId());
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInValidationAndCoordinatorConflictExceptionThrownInCoordinatorAbortThenExceptionThrownInGetState_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithDifferentPartitionPut()); // 准备包含不同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrow(ExecutionException.class).when(snapshot).toSerializable(storage);
    doThrow(CoordinatorConflictException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    doThrow(CoordinatorException.class).when(coordinator).getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(coordinator).getState(anyId());
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_ExceptionThrownInValidationAndCoordinatorExceptionThrownInCoordinatorAbort_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException, ValidationConflictException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithDifferentPartitionPut()); // 准备包含不同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrow(ExecutionException.class).when(snapshot).toSerializable(storage);
    doThrow(CoordinatorException.class)
        .when(coordinator)
        .putState(new Coordinator.State(anyId(), TransactionState.ABORTED));
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert

    // An exception is thrown before group commit even when it's enabled. So, the normal
    // `putState(ABORT)` must be called.
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void
      commit_CoordinatorConflictExceptionThrownInCoordinatorCommitAndThenCommittedReturnedInGetState_ShouldBeIgnored()
          throws ExecutionException, CoordinatorException, CommitException,
              UnknownTransactionStatusException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrowExceptionWhenCoordinatorPutState(
        TransactionState.COMMITTED, CoordinatorConflictException.class);
    doReturn(Optional.of(new Coordinator.State(anyId(), TransactionState.COMMITTED)))
        .when(coordinator)
        .getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(storage, times(4)).mutate(anyList()); // 验证存储变更被调用4次(每个分区两次:准备+提交)
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verify(coordinator).getState(anyId());
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @Test
  public void
      commit_CoordinatorConflictExceptionThrownInCoordinatorCommitAndThenAbortedReturnedInGetState_ShouldRollbackRecords()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrowExceptionWhenCoordinatorPutState(
        TransactionState.COMMITTED, CoordinatorConflictException.class);
    doReturn(Optional.of(new Coordinator.State(anyId(), TransactionState.ABORTED)))
        .when(coordinator)
        .getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verify(coordinator).getState(anyId());
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @Test
  public void
      commit_CoordinatorConflictExceptionThrownInCoordinatorCommitAndThenNothingReturnedInGetState_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrowExceptionWhenCoordinatorPutState(
        TransactionState.COMMITTED, CoordinatorConflictException.class);
    doReturn(Optional.empty()).when(coordinator).getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verify(coordinator).getState(anyId());
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @Test
  public void
      commit_CoordinatorConflictExceptionThrownInCoordinatorCommitAndThenExceptionThrownInGetState_ShouldThrowUnknown()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrowExceptionWhenCoordinatorPutState(
        TransactionState.COMMITTED, CoordinatorConflictException.class);
    doThrow(CoordinatorException.class).when(coordinator).getState(anyId());
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verify(coordinator).getState(anyId());
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @Test
  public void commit_ExceptionThrownInCoordinatorCommit_ShouldThrowUnknown()
      throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrowExceptionWhenCoordinatorPutState(TransactionState.COMMITTED, CoordinatorException.class);
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @Test
  public void
      commit_BeforePreparationHookGiven_ShouldWaitBeforePreparationHookFinishesBeforeCommitState()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrowExceptionWhenCoordinatorPutState(TransactionState.COMMITTED, CoordinatorException.class);
    // Lambda can't be spied...
    BeforePreparationHook delayedBeforePreparationHook =
        spy(
            new BeforePreparationHook() {
              @Override
              public Future<Void> handle(
                  TransactionTableMetadataManager tableMetadataManager,
                  TransactionContext context) {
                Uninterruptibles.sleepUninterruptibly(Duration.ofSeconds(2));
                return beforePreparationHookFuture;
              }
            });
    handler.setBeforePreparationHook(delayedBeforePreparationHook);
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    Instant start = Instant.now();
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);
    Instant end = Instant.now();

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verifyCoordinatorPutState(TransactionState.COMMITTED); // 验证协调器状态为已提交
    verify(handler, never()).rollbackRecords(context); // 验证回滚记录未被调用
    verify(delayedBeforePreparationHook).handle(tableMetadataManager, context);
    // This means `commit()` waited until the callback was completed before throwing
    // an exception from `commitState()`.
    assertThat(Duration.between(start, end)).isGreaterThanOrEqualTo(Duration.ofSeconds(2));
    verify(handler, never()).onFailureBeforeCommit(any()); // 验证提交前失败处理未被调用
  }

  @Test
  public void commit_FailingBeforePreparationHookGiven_ShouldThrowCommitException()
      throws ExecutionException, CoordinatorException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doThrow(new RuntimeException("Something is wrong"))
        .when(beforePreparationHook)
        .handle(any(), any());
    handler.setBeforePreparationHook(beforePreparationHook); // 设置钩子
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert
    verify(storage, never()).mutate(anyList()); // 验证存储变更未被调用
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(any());
  }

  @Test
  public void commit_FailingBeforePreparationHookFutureGiven_ShouldThrowCommitException()
      throws ExecutionException, CoordinatorException, java.util.concurrent.ExecutionException,
          InterruptedException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithDifferentPartitionPut();
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    doThrow(new RuntimeException("Something is wrong")).when(beforePreparationHookFuture).get();
    setBeforePreparationHookIfNeeded(true);
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    assertThatThrownBy(() -> handler.commit(context)).isInstanceOf(CommitException.class);

    // Assert
    verify(storage, times(2)).mutate(anyList()); // 验证存储变更被调用2次(准备+提交)
    verify(coordinator).putState(new Coordinator.State(anyId(), TransactionState.ABORTED)); // 验证协调器状态为已中止
    verify(coordinator, never())
        .putState(new Coordinator.State(anyId(), TransactionState.COMMITTED));
    verify(handler).rollbackRecords(context); // 验证回滚记录被调用
    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  @Test
  public void canOnePhaseCommit_WhenOnePhaseCommitDisabled_ShouldReturnFalse() throws Exception { // 测试禁用一阶段提交时应返回false
    // Arrange
    Snapshot snapshot = prepareSnapshot(); // 创建快照
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    boolean actual = handler.canOnePhaseCommit(context);

    // Assert
    assertThat(actual).isFalse();
    verify(mutationsGrouper, never()).canBeGroupedAltogether(anyList());
  }

  @Test
  public void canOnePhaseCommit_WhenValidationRequired_ShouldReturnFalse() throws Exception { // 测试需要验证时应返回false
    // Arrange
    CommitHandler handler = createCommitHandlerWithOnePhaseCommit();
    Snapshot snapshot = prepareSnapshotWithIsolation(Isolation.SERIALIZABLE);
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SERIALIZABLE, false, false);

    // Act
    boolean actual = handler.canOnePhaseCommit(context);

    // Assert
    assertThat(actual).isFalse();
    verify(mutationsGrouper, never()).canBeGroupedAltogether(anyList());
  }

  @Test
  public void canOnePhaseCommit_WhenNoWritesAndDeletes_ShouldReturnFalse() throws Exception { // 测试无写和删除操作时应返回false
    // Arrange
    CommitHandler handler = createCommitHandlerWithOnePhaseCommit();
    Snapshot snapshot = prepareSnapshotWithoutWrites();
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    boolean actual = handler.canOnePhaseCommit(context);

    // Assert
    assertThat(actual).isFalse();
    verify(mutationsGrouper, never()).canBeGroupedAltogether(anyList());
  }

  @Test
  public void canOnePhaseCommit_WhenDeleteWithoutExistingRecord_ShouldReturnFalse() // 测试删除不存在的记录时应返回false
      throws Exception {
    // Arrange
    CommitHandler handler = createCommitHandlerWithOnePhaseCommit();
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    // Setup a delete with no corresponding record in read set
    Delete delete = prepareDelete();
    snapshot.putIntoDeleteSet(new Snapshot.Key(delete), delete);
    snapshot.putIntoReadSet(new Snapshot.Key(delete), Optional.empty());

    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    boolean actual = handler.canOnePhaseCommit(context);

    // Assert
    assertThat(actual).isFalse();
    verify(mutationsGrouper, never()).canBeGroupedAltogether(anyList());
  }

  @Test
  public void canOnePhaseCommit_WhenMutationsCanBeGrouped_ShouldReturnTrue() throws Exception { // 测试变更可以分组时应返回true
    // Arrange
    CommitHandler handler = createCommitHandlerWithOnePhaseCommit();
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    Delete delete = prepareDelete();
    snapshot.putIntoDeleteSet(new Snapshot.Key(delete), delete);
    TransactionResult result = mock(TransactionResult.class);
    snapshot.putIntoReadSet(new Snapshot.Key(delete), Optional.of(result));

    doReturn(true).when(mutationsGrouper).canBeGroupedAltogether(anyList());

    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    boolean actual = handler.canOnePhaseCommit(context);

    // Assert
    assertThat(actual).isTrue();
    verify(mutationsGrouper).canBeGroupedAltogether(anyList());
  }

  @Test
  public void canOnePhaseCommit_WhenMutationsCannotBeGrouped_ShouldReturnFalse() throws Exception { // 测试变更不能分组时应返回false
    // Arrange
    CommitHandler handler = createCommitHandlerWithOnePhaseCommit();
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    Delete delete = prepareDelete();
    snapshot.putIntoDeleteSet(new Snapshot.Key(delete), delete);
    TransactionResult result = mock(TransactionResult.class);
    snapshot.putIntoReadSet(new Snapshot.Key(delete), Optional.of(result));

    doReturn(false).when(mutationsGrouper).canBeGroupedAltogether(anyList());

    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    boolean actual = handler.canOnePhaseCommit(context);

    // Assert
    assertThat(actual).isFalse();
    verify(mutationsGrouper).canBeGroupedAltogether(anyList());
  }

  @Test
  public void
      canOnePhaseCommit_WhenMutationsGrouperThrowsExecutionException_ShouldThrowCommitException() // 测试变更分组器抛出ExecutionException应抛出CommitException
          throws ExecutionException {
    // Arrange
    CommitHandler handler = createCommitHandlerWithOnePhaseCommit();
    Snapshot snapshot = prepareSnapshot(); // 创建快照

    Delete delete = prepareDelete();
    snapshot.putIntoDeleteSet(new Snapshot.Key(delete), delete);
    TransactionResult result = mock(TransactionResult.class);
    snapshot.putIntoReadSet(new Snapshot.Key(delete), Optional.of(result));

    doThrow(ExecutionException.class).when(mutationsGrouper).canBeGroupedAltogether(anyList());

    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act Assert
    assertThatThrownBy(() -> handler.canOnePhaseCommit(context))
        .isInstanceOf(CommitException.class)
        .hasCauseInstanceOf(ExecutionException.class);
  }

  @Test
  public void onePhaseCommitRecords_WhenSuccessful_ShouldMutateUsingComposerMutations() // 测试一阶段提交成功时应使用Composer的变更进行mutate
      throws CommitConflictException, UnknownTransactionStatusException, ExecutionException {
    // Arrange
    Snapshot snapshot = spy(prepareSnapshotWithSamePartitionPut()); // 准备包含相同分区Put的快照
    doNothing().when(storage).mutate(anyList()); // 模拟存储变更操作
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act
    handler.onePhaseCommitRecords(context);

    // Assert
    verify(storage).mutate(anyList());
    verify(snapshot).to(any(OnePhaseCommitMutationComposer.class));
  }

  @Test
  public void
      onePhaseCommitRecords_WhenNoMutationExceptionThrown_ShouldThrowCommitConflictException() // 测试一阶段提交记录时抛出NoMutationException应抛出CommitConflictException
          throws ExecutionException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithSamePartitionPut();
    doThrow(NoMutationException.class).when(storage).mutate(anyList()); // 模拟抛出NoMutationException
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act Assert
    assertThatThrownBy(() -> handler.onePhaseCommitRecords(context))
        .isInstanceOf(CommitConflictException.class)
        .hasCauseInstanceOf(NoMutationException.class);
  }

  @Test
  public void
      onePhaseCommitRecords_WhenRetriableExecutionExceptionThrown_ShouldThrowCommitConflictException() // 测试一阶段提交记录时抛出RetriableExecutionException应抛出CommitConflictException
          throws ExecutionException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithSamePartitionPut();
    doThrow(RetriableExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出RetriableExecutionException
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act Assert
    assertThatThrownBy(() -> handler.onePhaseCommitRecords(context))
        .isInstanceOf(CommitConflictException.class)
        .hasCauseInstanceOf(RetriableExecutionException.class);
  }

  @Test
  public void
      onePhaseCommitRecords_WhenExecutionExceptionThrown_ShouldThrowUnknownTransactionStatusException() // 测试一阶段提交记录时抛出ExecutionException应抛出UnknownTransactionStatusException
          throws ExecutionException {
    // Arrange
    Snapshot snapshot = prepareSnapshotWithSamePartitionPut();
    doThrow(ExecutionException.class).when(storage).mutate(anyList()); // 模拟抛出ExecutionException
    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, false, false); // 创建事务上下文

    // Act Assert
    assertThatThrownBy(() -> handler.onePhaseCommitRecords(context))
        .isInstanceOf(UnknownTransactionStatusException.class)
        .hasCauseInstanceOf(ExecutionException.class);
  }

  @Test
  public void commit_OnePhaseCommitted_ShouldNotThrowAnyException() // 测试一阶段提交成功不应抛出异常
      throws CommitException, UnknownTransactionStatusException {
    // Arrange
    CommitHandler handler = spy(createCommitHandlerWithOnePhaseCommit());
    Snapshot snapshot = prepareSnapshotWithSamePartitionPut();

    doReturn(true).when(handler).canOnePhaseCommit(any(TransactionContext.class));
    doNothing().when(handler).onePhaseCommitRecords(any(TransactionContext.class));

    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, true, false); // 创建只读事务上下文

    // Act
    handler.commit(context); // 执行提交

    // Assert
    verify(handler).canOnePhaseCommit(context);
    verify(handler).onePhaseCommitRecords(context);
  }

  @Test
  public void
      commit_OnePhaseCommitted_UnknownTransactionStatusExceptionThrown_ShouldThrowUnknownTransactionStatusException() // 测试一阶段提交时抛出UnknownTransactionStatusException应继续抛出
          throws CommitException, UnknownTransactionStatusException {
    // Arrange
    CommitHandler handler = spy(createCommitHandlerWithOnePhaseCommit());
    Snapshot snapshot = prepareSnapshotWithSamePartitionPut();

    doReturn(true).when(handler).canOnePhaseCommit(any(TransactionContext.class));
    doThrow(UnknownTransactionStatusException.class)
        .when(handler)
        .onePhaseCommitRecords(any(TransactionContext.class));

    TransactionContext context = // 创建事务上下文
        new TransactionContext(anyId(), snapshot, Isolation.SNAPSHOT, true, false); // 创建只读事务上下文

    // Act Assert
    assertThatThrownBy(() -> handler.commit(context))
        .isInstanceOf(UnknownTransactionStatusException.class);

    verify(handler).onFailureBeforeCommit(context); // 验证提交前失败处理被调用
  }

  protected void doThrowExceptionWhenCoordinatorPutState( // 模拟协调器状态写入时抛出异常
      TransactionState targetState, Class<? extends Exception> exceptionClass)
      throws CoordinatorException {
    doThrow(exceptionClass).when(coordinator).putState(new Coordinator.State(anyId(), targetState));
  }

  protected void doNothingWhenCoordinatorPutState() throws CoordinatorException { // 模拟协调器状态写入不做任何操作
    doNothing().when(coordinator).putState(any(Coordinator.State.class)); // 模拟协调器状态写入
  }

  protected void verifyCoordinatorPutState(TransactionState expectedTransactionState) // 验证协调器状态写入
      throws CoordinatorException {
    verify(coordinator).putState(new Coordinator.State(anyId(), expectedTransactionState));
  }

  private void verifyBeforePreparationHook( // 验证准备前钩子
      boolean withBeforePreparationHook, TransactionContext context) {
    if (withBeforePreparationHook) { // 如果需要设置钩子
      verify(beforePreparationHook).handle(eq(tableMetadataManager), eq(context)); // 验证钩子被调用
    } else {
      verify(beforePreparationHook, never()).handle(any(), any()); // 验证钩子未被调用
    }
  }
}
