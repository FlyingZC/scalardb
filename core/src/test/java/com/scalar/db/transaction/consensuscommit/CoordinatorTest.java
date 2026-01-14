package com.scalar.db.transaction.consensuscommit;

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写更流畅的断言
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证是否抛出特定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito的参数匹配器，用于匹配任意List类型参数
import static org.mockito.ArgumentMatchers.anyLong; // 导入Mockito的参数匹配器，用于匹配任意long类型参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的参数匹配器，用于匹配任意String类型参数
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito的参数匹配器，用于精确匹配参数值
import static org.mockito.Mockito.doNothing; // 导入Mockito的doNothing方法，用于设置void方法调用时不做任何操作
import static org.mockito.Mockito.doReturn; // 导入Mockito的doReturn方法，用于设置方法调用时的返回值
import static org.mockito.Mockito.doThrow; // 导入Mockito的doThrow方法，用于设置方法调用时抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 导入Mockito的never验证模式，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分模拟对象（可以调用真实方法）
import static org.mockito.Mockito.times; // 导入Mockito的times验证模式，用于验证方法被调用的次数
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法是否被调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.google.common.base.Joiner; // 导入Google Guava的Joiner工具类，用于字符串拼接
import com.scalar.db.api.Consistency; // 导入ScalarDB的一致性级别枚举
import com.scalar.db.api.DistributedStorage; // 导入ScalarDB的分布式存储接口
import com.scalar.db.api.Get; // 导入ScalarDB的Get操作类
import com.scalar.db.api.Put; // 导入ScalarDB的Put操作类
import com.scalar.db.api.PutIfNotExists; // 导入ScalarDB的条件Put操作类（仅当记录不存在时插入）
import com.scalar.db.api.Result; // 导入ScalarDB的查询结果类
import com.scalar.db.api.TransactionState; // 导入ScalarDB的事务状态枚举
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常类
import com.scalar.db.io.BigIntColumn; // 导入ScalarDB的大整数列类型
import com.scalar.db.io.IntColumn; // 导入ScalarDB的整数列类型
import com.scalar.db.transaction.consensuscommit.Coordinator.State; // 导入Coordinator的内部State类，表示事务状态记录
import com.scalar.db.transaction.consensuscommit.CoordinatorGroupCommitter.CoordinatorGroupCommitKeyManipulator; // 导入Group Commit的键操作工具类
import java.util.Arrays; // 导入Java的Arrays工具类
import java.util.Collections; // 导入Java的Collections工具类
import java.util.List; // 导入Java的List接口
import java.util.Optional; // 导入Java的Optional类，用于包装可能为null的值
import java.util.UUID; // 导入Java的UUID类，用于生成唯一标识符
import org.assertj.core.api.Assertions; // 导入AssertJ的核心断言类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法
import org.junit.jupiter.params.ParameterizedTest; // 导入JUnit 5的参数化测试注解
import org.junit.jupiter.params.provider.EnumSource; // 导入JUnit 5的枚举源注解，用于提供枚举参数
import org.mockito.ArgumentCaptor; // 导入Mockito的参数捕获器，用于捕获方法调用的参数
import org.mockito.Captor; // 导入Mockito的Captor注解，用于自动创建参数捕获器
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化类

public class CoordinatorTest { // Coordinator类的单元测试类，用于测试分布式事务协调器的核心功能
  private static final String ANY_ID_1 = "anyid1"; // 定义测试用的任意事务ID常量
  private static final String EMPTY_CHILD_IDS = ""; // 定义空的子事务ID字符串常量
  private static final long ANY_TIME_1 = 1; // 定义测试用的任意时间戳常量

  @Mock private DistributedStorage storage; // 使用Mock注解创建分布式存储的模拟对象，用于测试
  @Mock private ConsensusCommitConfig config; // 使用Mock注解创建共识提交配置的模拟对象，用于测试
  private Coordinator coordinator; // 声明Coordinator实例变量，用于测试
  @Captor private ArgumentCaptor<State> stateArgumentCaptor; // 使用Captor注解创建State参数捕获器，用于捕获方法调用时传入的状态对象
  @Captor private ArgumentCaptor<Get> getArgumentCaptor; // 使用Captor注解创建Get参数捕获器，用于捕获方法调用时传入的Get操作对象

  @BeforeEach // JUnit 5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试方法前执行
    MockitoAnnotations.openMocks(this).close();
    coordinator = new Coordinator(storage, config);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getState_TransactionIdGiven_ShouldReturnState()
      throws ExecutionException, CoordinatorException {
    // Arrange
    Result result = mock(Result.class);
    when(result.getText(Attribute.ID)).thenReturn(ANY_ID_1);
    when(result.getText(Attribute.CHILD_IDS)).thenReturn(EMPTY_CHILD_IDS);
    when(result.getInt(Attribute.STATE)).thenReturn(TransactionState.COMMITTED.get());
    when(result.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result));

    // Act
    Optional<Coordinator.State> state = coordinator.getState(ANY_ID_1);

    // Assert
    assertThat(state.get().getId()).isEqualTo(ANY_ID_1);
    assertThat(state.get().getChildIds()).isEmpty();
    assertThat(state.get().getChildIdsAsString()).isEmpty();
    Assertions.assertThat(state.get().getState()).isEqualTo(TransactionState.COMMITTED);
    assertThat(state.get().getCreatedAt()).isEqualTo(ANY_TIME_1);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getState_TransactionIdGivenAndExceptionThrownInGet_ShouldThrowCoordinatorException()
      throws ExecutionException {
    // Arrange
    String id = ANY_ID_1;
    ExecutionException toThrow = mock(ExecutionException.class);
    when(storage.get(any(Get.class))).thenThrow(toThrow);

    // Act Assert
    assertThatThrownBy(() -> coordinator.getState(id)).isInstanceOf(CoordinatorException.class);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getStateByParentId_GroupCommitParentIdGiven_ShouldReturnStateUsingItParent()
      throws ExecutionException, CoordinatorException {
    // Arrange
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childIdsStr =
        String.join(
            ",",
            UUID.randomUUID().toString(),
            UUID.randomUUID().toString(),
            UUID.randomUUID().toString());

    Result result = mock(Result.class);
    when(result.getText(Attribute.ID)).thenReturn(parentId);
    when(result.getText(Attribute.CHILD_IDS)).thenReturn(childIdsStr);
    when(result.getInt(Attribute.STATE)).thenReturn(TransactionState.ABORTED.get());
    when(result.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result));

    // Act
    Optional<Coordinator.State> state = coordinator.getStateByParentId(parentId);

    // Assert
    assertThat(state.get().getId()).isEqualTo(parentId);
    assertThat(state.get().getChildIds()).isEqualTo(Arrays.asList(childIdsStr.split(",")));
    assertThat(state.get().getChildIdsAsString()).isEqualTo(childIdsStr);
    Assertions.assertThat(state.get().getState()).isEqualTo(TransactionState.ABORTED);
    assertThat(state.get().getCreatedAt()).isEqualTo(ANY_TIME_1);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getStateByFullId_GroupCommitFullIdGiven_ShouldReturnStateUsingItParent()
      throws ExecutionException, CoordinatorException {
    // Arrange
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String fullId =
        keyManipulator.fullKey(keyManipulator.generateParentKey(), UUID.randomUUID().toString());

    Result result = mock(Result.class);
    when(result.getText(Attribute.ID)).thenReturn(fullId);
    when(result.getText(Attribute.CHILD_IDS)).thenReturn(EMPTY_CHILD_IDS);
    when(result.getInt(Attribute.STATE)).thenReturn(TransactionState.ABORTED.get());
    when(result.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result));

    // Act
    Optional<Coordinator.State> state = coordinator.getStateByFullId(fullId);

    // Assert
    assertThat(state.get().getId()).isEqualTo(fullId);
    assertThat(state.get().getChildIds()).isEmpty();
    assertThat(state.get().getChildIdsAsString()).isEmpty();
    Assertions.assertThat(state.get().getState()).isEqualTo(TransactionState.ABORTED);
    assertThat(state.get().getCreatedAt()).isEqualTo(ANY_TIME_1);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void putState_StateGiven_ShouldPutWithCorrectValues()
      throws ExecutionException, CoordinatorException {
    // Arrange
    coordinator = spy(new Coordinator(storage, config));
    long current = System.currentTimeMillis();
    Coordinator.State state = new Coordinator.State(ANY_ID_1, TransactionState.COMMITTED, current);
    doNothing().when(storage).put(any(Put.class));

    // Act
    coordinator.putState(state);

    // Assert
    verify(coordinator).createPutWith(state);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void createPutWith_StateGiven_ShouldCreateWithCorrectValues() throws ExecutionException {
    // Arrange
    long current = System.currentTimeMillis();
    Coordinator.State state = new Coordinator.State(ANY_ID_1, TransactionState.COMMITTED, current);
    doNothing().when(storage).put(any(Put.class));

    // Act
    Put put = coordinator.createPutWith(state);

    // Assert
    assertThat(put.getPartitionKey().getColumnName(0)).isEqualTo(Attribute.ID);
    assertThat(put.getPartitionKey().getTextValue(0)).isEqualTo(ANY_ID_1);
    assertThat(put.getColumns().get(Attribute.STATE))
        .isEqualTo(IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get()));
    assertThat(put.getColumns().get(Attribute.CREATED_AT))
        .isEqualTo(BigIntColumn.of(Attribute.CREATED_AT, current));
    assertThat(put.getConsistency()).isEqualTo(Consistency.LINEARIZABLE);
    assertThat(put.getCondition().get()).isExactlyInstanceOf(PutIfNotExists.class);
    assertThat(put.forNamespace().get()).isEqualTo(Coordinator.NAMESPACE);
    assertThat(put.forTable().get()).isEqualTo(Coordinator.TABLE);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void putState_StateGivenAndExceptionThrownInPut_ShouldThrowCoordinatorException()
      throws ExecutionException {
    // Arrange
    coordinator = spy(new Coordinator(storage, config));
    long current = System.currentTimeMillis();
    Coordinator.State state = new Coordinator.State(ANY_ID_1, TransactionState.COMMITTED, current);
    ExecutionException toThrow = mock(ExecutionException.class);
    doThrow(toThrow).when(storage).put(any(Put.class));

    // Act
    assertThatThrownBy(() -> coordinator.putState(state)).isInstanceOf(CoordinatorException.class);

    // Assert
    verify(coordinator).createPutWith(state);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getState_WithCoordinatorNamespaceChanged_ShouldGetWithChangedNamespace()
      throws ExecutionException, CoordinatorException {
    // Arrange
    when(config.getCoordinatorNamespace()).thenReturn(Optional.of("changed_coordinator"));
    coordinator = new Coordinator(storage, config);

    Result result = mock(Result.class);
    when(result.getText(Attribute.ID)).thenReturn(ANY_ID_1);
    when(result.getText(Attribute.CHILD_IDS)).thenReturn(EMPTY_CHILD_IDS);
    when(result.getInt(Attribute.STATE)).thenReturn(TransactionState.COMMITTED.get());
    when(result.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result));

    // Act
    Optional<Coordinator.State> state = coordinator.getState(ANY_ID_1);

    // Assert
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class);
    verify(storage).get(captor.capture());
    assertThat(captor.getValue().forNamespace().get()).isEqualTo("changed_coordinator");
    assertThat(captor.getValue().forTable().get()).isEqualTo(Coordinator.TABLE);

    assertThat(state.get().getId()).isEqualTo(ANY_ID_1);
    assertThat(state.get().getChildIds()).isEmpty();
    assertThat(state.get().getChildIdsAsString()).isEmpty();
    Assertions.assertThat(state.get().getState()).isEqualTo(TransactionState.COMMITTED);
    assertThat(state.get().getCreatedAt()).isEqualTo(ANY_TIME_1);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void putState_WithCoordinatorNamespaceChanged_ShouldPutWithChangedNamespace()
      throws ExecutionException, CoordinatorException {
    // Arrange
    when(config.getCoordinatorNamespace()).thenReturn(Optional.of("changed_coordinator"));
    coordinator = spy(new Coordinator(storage, config));

    long current = System.currentTimeMillis();
    Coordinator.State state = new Coordinator.State(ANY_ID_1, TransactionState.COMMITTED, current);
    doNothing().when(storage).put(any(Put.class));

    // Act
    coordinator.putState(state);

    // Assert
    verify(coordinator).createPutWith(state);

    ArgumentCaptor<Put> captor = ArgumentCaptor.forClass(Put.class);
    verify(storage).put(captor.capture());
    assertThat(captor.getValue().forNamespace().get()).isEqualTo("changed_coordinator");
    assertThat(captor.getValue().forTable().get()).isEqualTo(Coordinator.TABLE);
  }

  // For group commit

  private void assertGetArgumentCaptorForGetState(
      List<Get> gets, List<String> expectedPartitionIds) {
    assertThat(gets).hasSize(expectedPartitionIds.size());
    for (int i = 0; i < gets.size(); i++) {
      Get get = gets.get(i);
      String expectedPartitionId = expectedPartitionIds.get(i);
      assertThat(get.getPartitionKey().size()).isEqualTo(1);
      assertThat(get.getPartitionKey().getTextValue(0)).isEqualTo(expectedPartitionId);
      assertThat(get.getClusteringKey()).isEmpty();
    }
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void getState_TransactionIdForGroupCommitGivenAndParentIdAndChildIdMatch_ShouldReturnState(
      TransactionState transactionState) throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childId1 = UUID.randomUUID().toString();
    String fullId1 = keyManipulator.fullKey(parentId, childId1);
    String childId2 = UUID.randomUUID().toString();
    String fullId2 = keyManipulator.fullKey(parentId, childId2);
    List<String> childIds = Arrays.asList(childId1, childId2);

    Result resultForGroupCommitState = mock(Result.class);
    when(resultForGroupCommitState.getText(Attribute.ID)).thenReturn(parentId);
    when(resultForGroupCommitState.getText(Attribute.CHILD_IDS))
        .thenReturn(Joiner.on(',').join(childIds));
    when(resultForGroupCommitState.getInt(Attribute.STATE)).thenReturn(transactionState.get());
    when(resultForGroupCommitState.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);

    // Assuming these states exist:
    //
    //      id   |      child_ids       |  state
    // ----------+----------------------+----------
    //  parentId | [childId1, childId2] | COMMITTED
    //
    // The IDs used to find the state are:
    // - parentId:childId1
    // - parentId:childId2
    doReturn(Optional.of(resultForGroupCommitState))
        .when(storage)
        .get(coordinator.createGetWith(parentId));

    // Act
    Optional<Coordinator.State> state1 = spiedCoordinator.getState(fullId1);
    Optional<Coordinator.State> state2 = spiedCoordinator.getState(fullId2);

    // Assert
    assertThat(state1).isEqualTo(state2);
    assertThat(state1.get().getId()).isEqualTo(parentId);
    assertThat(state1.get().getChildIds()).isEqualTo(childIds);
    assertThat(state1.get().getChildIdsAsString()).isEqualTo(String.join(",", childIds));
    Assertions.assertThat(state1.get().getState()).isEqualTo(transactionState);
    assertThat(state1.get().getCreatedAt()).isEqualTo(ANY_TIME_1);
    verify(spiedCoordinator).getStateForGroupCommit(fullId1);
    verify(spiedCoordinator).getStateForGroupCommit(fullId2);
    verify(storage, times(2)).get(getArgumentCaptor.capture());
    assertGetArgumentCaptorForGetState(
        getArgumentCaptor.getAllValues(), Arrays.asList(parentId, parentId));
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void getState_TransactionIdForSingleCommitGivenAndFullIdMatches_ShouldReturnState(
      TransactionState transactionState) throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childId = UUID.randomUUID().toString();
    String fullId = keyManipulator.fullKey(parentId, childId);
    List<String> childIds = Collections.emptyList();
    String dummyChildId1 = UUID.randomUUID().toString();
    String dummyChildId2 = UUID.randomUUID().toString();
    List<String> dummyChildIds = Arrays.asList(dummyChildId1, dummyChildId2);

    Result resultForGroupCommitState = mock(Result.class);
    when(resultForGroupCommitState.getText(Attribute.ID)).thenReturn(parentId);
    when(resultForGroupCommitState.getText(Attribute.CHILD_IDS))
        .thenReturn(Joiner.on(',').join(dummyChildIds));
    when(resultForGroupCommitState.getInt(Attribute.STATE)).thenReturn(transactionState.get());
    when(resultForGroupCommitState.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);

    Result resultForSingleCommitState = mock(Result.class);
    when(resultForSingleCommitState.getText(Attribute.ID)).thenReturn(fullId);
    when(resultForSingleCommitState.getText(Attribute.CHILD_IDS)).thenReturn(EMPTY_CHILD_IDS);
    when(resultForSingleCommitState.getInt(Attribute.STATE)).thenReturn(transactionState.get());
    when(resultForSingleCommitState.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);

    // Assuming these states exist:
    //
    //         id        |       child_ids      |  state
    // ------------------+----------------------+----------
    //  parentId:childId | [childId1, childId2] | COMMITTED
    //
    // The IDs used to find the state are:
    // - parentId:childId
    doReturn(Optional.of(resultForGroupCommitState))
        .when(storage)
        .get(coordinator.createGetWith(parentId));
    doReturn(Optional.of(resultForSingleCommitState))
        .when(storage)
        .get(coordinator.createGetWith(fullId));

    // Act
    Optional<Coordinator.State> state = spiedCoordinator.getState(fullId);

    // Assert
    assertThat(state.get().getId()).isEqualTo(fullId);
    assertThat(state.get().getChildIds()).isEqualTo(childIds);
    assertThat(state.get().getChildIdsAsString()).isEqualTo(String.join(",", childIds));
    Assertions.assertThat(state.get().getState()).isEqualTo(transactionState);
    assertThat(state.get().getCreatedAt()).isEqualTo(ANY_TIME_1);
    verify(spiedCoordinator).getStateForGroupCommit(fullId);
    verify(storage, times(2)).get(getArgumentCaptor.capture());
    assertGetArgumentCaptorForGetState(
        getArgumentCaptor.getAllValues(), Arrays.asList(parentId, fullId));
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void getState_TransactionIdForGroupCommitGivenAndOnlyParentIdMatches_ShouldReturnEmpty(
      TransactionState transactionState) throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    List<String> childIds =
        Arrays.asList(UUID.randomUUID().toString(), UUID.randomUUID().toString());

    Result resultForGroupCommitState = mock(Result.class);
    when(resultForGroupCommitState.getText(Attribute.ID)).thenReturn(parentId);
    when(resultForGroupCommitState.getText(Attribute.CHILD_IDS))
        .thenReturn(Joiner.on(',').join(childIds));
    when(resultForGroupCommitState.getInt(Attribute.STATE)).thenReturn(transactionState.get());
    when(resultForGroupCommitState.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);

    // Look up with the same parent ID and a wrong child ID.
    String targetFullId = keyManipulator.fullKey(parentId, UUID.randomUUID().toString());

    // Assuming these states exist:
    //
    //      id   |      child_ids       |  state
    // ----------+----------------------+----------
    //  parentId | [childId1, childId2] | COMMITTED
    //
    // The IDs used to find the state are:
    // - parentId:childIdX
    doReturn(Optional.of(resultForGroupCommitState))
        .when(storage)
        .get(coordinator.createGetWith(parentId));

    doReturn(Optional.empty()).when(storage).get(coordinator.createGetWith(targetFullId));

    // Act
    Optional<Coordinator.State> state = spiedCoordinator.getState(targetFullId);

    // Assert
    assertThat(state).isEmpty();
    verify(spiedCoordinator).getStateForGroupCommit(targetFullId);
    verify(storage, times(2)).get(getArgumentCaptor.capture());
    assertGetArgumentCaptorForGetState(
        getArgumentCaptor.getAllValues(), Arrays.asList(parentId, targetFullId));
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void
      getState_TransactionIdForSingleCommitGivenAndOnlyParentIdMatchesButFullIdMatches_ShouldReturnState(
          TransactionState transactionState) throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    List<String> childIds =
        Arrays.asList(UUID.randomUUID().toString(), UUID.randomUUID().toString());

    // Look up with the same parent ID and a wrong child ID.
    // But the full ID matches the single committed state.
    String targetFullId = keyManipulator.fullKey(parentId, UUID.randomUUID().toString());

    Result resultForGroupCommitState = mock(Result.class);
    when(resultForGroupCommitState.getText(Attribute.ID)).thenReturn(parentId);
    when(resultForGroupCommitState.getText(Attribute.CHILD_IDS))
        .thenReturn(Joiner.on(',').join(childIds));
    when(resultForGroupCommitState.getInt(Attribute.STATE)).thenReturn(transactionState.get());
    when(resultForGroupCommitState.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);

    Result resultForSingleCommitState = mock(Result.class);
    when(resultForSingleCommitState.getText(Attribute.ID)).thenReturn(targetFullId);
    when(resultForSingleCommitState.getText(Attribute.CHILD_IDS)).thenReturn(EMPTY_CHILD_IDS);
    when(resultForSingleCommitState.getInt(Attribute.STATE)).thenReturn(transactionState.get());
    when(resultForSingleCommitState.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);

    // Assuming these states exist:
    //
    //          id        |      child_ids       |  state
    // -------------------+----------------------+----------
    //  parentId          | [childId1, childId2] | COMMITTED
    //  parentId:childIdX | []                   | COMMITTED
    //
    // The IDs used to find the state are:
    // - parentId:childIdX
    doReturn(Optional.of(resultForGroupCommitState))
        .when(storage)
        .get(coordinator.createGetWith(parentId));
    doReturn(Optional.of(resultForSingleCommitState))
        .when(storage)
        .get(coordinator.createGetWith(targetFullId));

    // Act
    Optional<Coordinator.State> state = spiedCoordinator.getState(targetFullId);

    // Assert
    assertThat(state.get().getId()).isEqualTo(targetFullId);
    assertThat(state.get().getChildIds()).isEmpty();
    assertThat(state.get().getChildIdsAsString()).isEmpty();
    Assertions.assertThat(state.get().getState()).isEqualTo(transactionState);
    assertThat(state.get().getCreatedAt()).isEqualTo(ANY_TIME_1);
    verify(spiedCoordinator).getStateForGroupCommit(targetFullId);
    verify(storage, times(2)).get(getArgumentCaptor.capture());
    assertGetArgumentCaptorForGetState(
        getArgumentCaptor.getAllValues(), Arrays.asList(parentId, targetFullId));
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void getState_TransactionIdGivenButNoIdMatches_ShouldReturnEmpty(
      TransactionState transactionState) throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    List<String> childIds =
        Arrays.asList(UUID.randomUUID().toString(), UUID.randomUUID().toString());

    Result resultForGroupCommitState = mock(Result.class);
    when(resultForGroupCommitState.getText(Attribute.ID)).thenReturn(parentId);
    when(resultForGroupCommitState.getText(Attribute.CHILD_IDS))
        .thenReturn(Joiner.on(',').join(childIds));
    when(resultForGroupCommitState.getInt(Attribute.STATE)).thenReturn(transactionState.get());
    when(resultForGroupCommitState.getBigInt(Attribute.CREATED_AT)).thenReturn(ANY_TIME_1);

    // Look up with the same parent ID and a wrong child ID.
    // Also, the full ID doesn't match any single committed state.
    String targetFullId = keyManipulator.fullKey(parentId, UUID.randomUUID().toString());

    // Assuming these states exist:
    //
    //          id        |      child_ids       |  state
    // -------------------+----------------------+----------
    //  parentId          | [childId1, childId2] | COMMITTED
    //  parentId:childIdX | []                   | COMMITTED
    //
    // The IDs used to find the state are:
    // - parentId:childIdY
    doReturn(Optional.of(resultForGroupCommitState))
        .when(storage)
        .get(coordinator.createGetWith(parentId));
    doReturn(Optional.empty()).when(storage).get(coordinator.createGetWith(targetFullId));

    // Act
    Optional<Coordinator.State> state = spiedCoordinator.getState(targetFullId);

    // Assert
    assertThat(state).isEmpty();
    verify(spiedCoordinator).getStateForGroupCommit(targetFullId);
    verify(storage, times(2)).get(getArgumentCaptor.capture());
    assertGetArgumentCaptorForGetState(
        getArgumentCaptor.getAllValues(), Arrays.asList(parentId, targetFullId));
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void
      getState_TransactionIdForGroupCommitGivenAndFullIdMatchesAndExceptionThrownInGet_ShouldThrowCoordinatorException()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childId = UUID.randomUUID().toString();
    String fullId = keyManipulator.fullKey(parentId, childId);

    ExecutionException toThrow = mock(ExecutionException.class);
    when(storage.get(any(Get.class))).thenThrow(toThrow);

    // Act Assert
    assertThatThrownBy(() -> spiedCoordinator.getState(fullId))
        .isInstanceOf(CoordinatorException.class);
    verify(spiedCoordinator).getStateForGroupCommit(fullId);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void
      getState_TransactionIdForGroupCommitGivenAndParentIdMatchesAndExceptionThrownInGet_ShouldThrowCoordinatorException()
          throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childId = UUID.randomUUID().toString();
    String fullId = keyManipulator.fullKey(parentId, childId);

    ExecutionException toThrow = mock(ExecutionException.class);
    when(storage.get(any(Get.class)))
        //   The first get with the full ID should fail (== not found).
        .thenReturn(Optional.empty())
        //   The second (and later) gets with the parent ID should throw the exception.
        .thenThrow(toThrow);

    // Act Assert
    assertThatThrownBy(() -> spiedCoordinator.getState(fullId))
        .isInstanceOf(CoordinatorException.class);
    verify(spiedCoordinator).getStateForGroupCommit(fullId);
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void putStateForGroupCommit_ParentIdGiven_ShouldPutWithCorrectValues(
      TransactionState transactionState) throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childId1 = UUID.randomUUID().toString();
    String childId2 = UUID.randomUUID().toString();
    List<String> fullIds =
        Arrays.asList(
            keyManipulator.fullKey(parentId, childId1), keyManipulator.fullKey(parentId, childId2));
    long current = System.currentTimeMillis();
    doNothing().when(storage).put(any(Put.class));

    // Act
    spiedCoordinator.putStateForGroupCommit(parentId, fullIds, transactionState, current);

    // Assert
    verify(spiedCoordinator).createPutWith(stateArgumentCaptor.capture());
    State state = stateArgumentCaptor.getValue();
    assertThat(state.getId()).isEqualTo(parentId);
    assertThat(state.getChildIds()).hasSize(2);
    assertThat(state.getChildIds().get(0)).isEqualTo(childId1);
    assertThat(state.getChildIds().get(1)).isEqualTo(childId2);
    assertThat(state.getChildIdsAsString()).isEqualTo(childId1 + "," + childId2);
    assertThat(state.getState()).isEqualTo(transactionState);
    assertThat(state.getCreatedAt()).isEqualTo(current);
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void putStateForGroupCommit_FullIdGiven_ShouldThrowAssertionError(
      TransactionState transactionState) throws ExecutionException, CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childId = UUID.randomUUID().toString();
    String fullId = keyManipulator.fullKey(parentId, childId);
    List<String> fullIds = Collections.singletonList(fullId);
    long current = System.currentTimeMillis();
    doNothing().when(storage).put(any(Put.class));

    // Act
    // Assert
    assertThatThrownBy(
            () ->
                spiedCoordinator.putStateForGroupCommit(fullId, fullIds, transactionState, current))
        .isInstanceOf(AssertionError.class);
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void
      putStateForGroupCommit_StateGivenAndExceptionThrownInPut_ShouldThrowCoordinatorException(
          TransactionState transactionState) throws ExecutionException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String childId1 = UUID.randomUUID().toString();
    String childId2 = UUID.randomUUID().toString();
    List<String> fullIds =
        Arrays.asList(
            keyManipulator.fullKey(parentId, childId1), keyManipulator.fullKey(parentId, childId2));
    long current = System.currentTimeMillis();
    ExecutionException toThrow = mock(ExecutionException.class);
    doThrow(toThrow).when(storage).put(any(Put.class));

    // Act
    // Assert
    assertThatThrownBy(
            () ->
                spiedCoordinator.putStateForGroupCommit(
                    parentId, fullIds, transactionState, current))
        .isInstanceOf(CoordinatorException.class);
    verify(spiedCoordinator).createPutWith(stateArgumentCaptor.capture());

    State state = stateArgumentCaptor.getValue();
    assertThat(state.getId()).isEqualTo(parentId);
    assertThat(state.getChildIds()).hasSize(2);
    assertThat(state.getChildIds().get(0)).isEqualTo(childId1);
    assertThat(state.getChildIds().get(1)).isEqualTo(childId2);
    assertThat(state.getChildIdsAsString()).isEqualTo(childId1 + "," + childId2);
    assertThat(state.getState()).isEqualTo(transactionState);
    assertThat(state.getCreatedAt()).isEqualTo(current);
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  public void
      putStateForGroupCommit_StateWithChildIdsContainingDelimiterGiven_ShouldThrowIllegalArgumentException(
          TransactionState transactionState) throws ExecutionException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    List<String> fullIds =
        Arrays.asList(
            keyManipulator.fullKey(parentId, UUID.randomUUID().toString()),
            keyManipulator.fullKey(parentId, UUID.randomUUID().toString().replaceFirst("-", ",")));
    long current = System.currentTimeMillis();
    ExecutionException toThrow = mock(ExecutionException.class);
    doThrow(toThrow).when(storage).put(any(Put.class));

    // Act
    // Assert
    assertThatThrownBy(
            () ->
                spiedCoordinator.putStateForGroupCommit(
                    parentId, fullIds, transactionState, current))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  void putStateForLazyRecoveryRollback_NormalIdGiven_ShouldCallPutState()
      throws CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);

    // Act
    spiedCoordinator.putStateForLazyRecoveryRollback(ANY_ID_1);

    // Assert
    verify(spiedCoordinator).putState(new State(ANY_ID_1, TransactionState.ABORTED));
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  void
      putStateForLazyRecoveryRollback_FullIdGivenWhenTransactionIsInGroupCommitWhenGroupCommitIsNotCommitted_ShouldInsertTwoRecordsWithParentIdAndFullId()
          throws CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String fullId = keyManipulator.fullKey(parentId, ANY_ID_1);

    // Act
    spiedCoordinator.putStateForLazyRecoveryRollback(fullId);

    // Assert
    verify(spiedCoordinator)
        .putStateForGroupCommit(
            eq(parentId), eq(Collections.emptyList()), eq(TransactionState.ABORTED), anyLong());
    verify(spiedCoordinator).putState(new State(fullId, TransactionState.ABORTED));
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  void
      putStateForLazyRecoveryRollback_FullIdGivenWhenTransactionIsInGroupCommitWhenGroupCommitIsCommitted_ShouldThrowCoordinatorConflictException()
          throws CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String fullId = keyManipulator.fullKey(parentId, ANY_ID_1);

    doThrow(CoordinatorConflictException.class)
        .when(spiedCoordinator)
        .putStateForGroupCommit(anyString(), anyList(), any(), anyLong());
    doReturn(
            Optional.of(
                new State(
                    parentId,
                    Collections.singletonList(ANY_ID_1),
                    TransactionState.COMMITTED,
                    System.currentTimeMillis())))
        .when(spiedCoordinator)
        .getState(parentId);

    // Act
    assertThatThrownBy(() -> spiedCoordinator.putStateForLazyRecoveryRollback(fullId))
        .isInstanceOf(CoordinatorConflictException.class);

    // Assert
    verify(spiedCoordinator)
        .putStateForGroupCommit(
            eq(parentId), eq(Collections.emptyList()), eq(TransactionState.ABORTED), anyLong());
    verify(spiedCoordinator, never()).putState(new State(fullId, TransactionState.ABORTED));
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  void
      putStateForLazyRecoveryRollback_FullIdGivenWhenTransactionIsInGroupCommitWhenGroupCommitIsAbort_ShouldDoNothing()
          throws CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String fullId = keyManipulator.fullKey(parentId, ANY_ID_1);

    doThrow(CoordinatorConflictException.class)
        .when(spiedCoordinator)
        .putStateForGroupCommit(anyString(), anyList(), any(), anyLong());
    doReturn(
            Optional.of(
                new State(
                    parentId,
                    Collections.singletonList(ANY_ID_1),
                    TransactionState.ABORTED,
                    System.currentTimeMillis())))
        .when(spiedCoordinator)
        .getState(parentId);

    // Act
    spiedCoordinator.putStateForLazyRecoveryRollback(fullId);

    // Assert
    verify(spiedCoordinator)
        .putStateForGroupCommit(
            eq(parentId), eq(Collections.emptyList()), eq(TransactionState.ABORTED), anyLong());
    verify(spiedCoordinator, never()).putState(new State(fullId, TransactionState.ABORTED));
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  void
      putStateForLazyRecoveryRollback_FullIdGivenWhenTransactionIsInDelayedGroupCommitWhenGroupCommitFinished_ShouldInsertRecordWithFullId(
          TransactionState transactionState) throws CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String fullId = keyManipulator.fullKey(parentId, ANY_ID_1);

    doThrow(CoordinatorConflictException.class)
        .when(spiedCoordinator)
        .putStateForGroupCommit(anyString(), anyList(), any(), anyLong());
    doReturn(
            Optional.of(
                new State(
                    parentId,
                    Collections.singletonList("other-id"),
                    transactionState,
                    System.currentTimeMillis())))
        .when(spiedCoordinator)
        .getState(parentId);

    // Act
    spiedCoordinator.putStateForLazyRecoveryRollback(fullId);

    // Assert
    verify(spiedCoordinator)
        .putStateForGroupCommit(
            eq(parentId), eq(Collections.emptyList()), eq(TransactionState.ABORTED), anyLong());
    verify(spiedCoordinator).putState(new State(fullId, TransactionState.ABORTED));
  }

  @ParameterizedTest // JUnit 5注解，标记这是一个参数化测试方法
  @EnumSource( // 枚举源注解，提供枚举参数
      value = TransactionState.class,
      names = {"COMMITTED", "ABORTED"})
  void
      putStateForLazyRecoveryRollback_FullIdGivenWhenTransactionIsInDelayedGroupCommitWhenGroupCommitAndDelayedGroupCommitFinished_ShouldCoordinatorConflictException(
          TransactionState transactionState) throws CoordinatorException {
    // Arrange
    Coordinator spiedCoordinator = spy(coordinator);
    CoordinatorGroupCommitKeyManipulator keyManipulator =
        new CoordinatorGroupCommitKeyManipulator();
    String parentId = keyManipulator.generateParentKey();
    String fullId = keyManipulator.fullKey(parentId, ANY_ID_1);

    doThrow(CoordinatorConflictException.class)
        .when(spiedCoordinator)
        .putStateForGroupCommit(anyString(), anyList(), any(), anyLong());
    doReturn(
            Optional.of(
                new State(
                    parentId,
                    Collections.singletonList("other-id"),
                    transactionState,
                    System.currentTimeMillis())))
        .when(spiedCoordinator)
        .getState(parentId);
    doThrow(CoordinatorConflictException.class)
        .when(spiedCoordinator)
        .putState(new State(fullId, TransactionState.ABORTED));

    // Act
    assertThatThrownBy(() -> spiedCoordinator.putStateForLazyRecoveryRollback(fullId))
        .isInstanceOf(CoordinatorConflictException.class);

    // Assert
    verify(spiedCoordinator)
        .putStateForGroupCommit(
            eq(parentId), eq(Collections.emptyList()), eq(TransactionState.ABORTED), anyLong());
    verify(spiedCoordinator).putState(new State(fullId, TransactionState.ABORTED));
  }
}
