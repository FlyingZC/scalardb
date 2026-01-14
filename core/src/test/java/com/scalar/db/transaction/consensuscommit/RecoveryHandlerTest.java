package com.scalar.db.transaction.consensuscommit; // 定义包名，用于组织RecoveryHandlerTest类的命名空间

import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入AssertJ的断言方法，用于验证代码执行不抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ的断言方法，用于验证代码执行抛出特定异常
import static org.mockito.ArgumentMatchers.any; // 静态导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyString; // 静态导入Mockito的参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.doNothing; // 静态导入Mockito的stubbing方法，用于设置void方法不执行任何操作
import static org.mockito.Mockito.doReturn; // 静态导入Mockito的stubbing方法，用于设置方法返回值
import static org.mockito.Mockito.doThrow; // 静态导入Mockito的stubbing方法，用于设置方法抛出异常
import static org.mockito.Mockito.mock; // 静态导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 静态导入Mockito的验证方法，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 静态导入Mockito的spy方法，用于创建部分模拟对象
import static org.mockito.Mockito.verify; // 静态导入Mockito的验证方法，用于验证方法被调用
import static org.mockito.Mockito.when; // 静态导入Mockito的stubbing方法，用于设置方法返回值

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于构建不可变的键值对集合
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口，定义底层存储操作的抽象
import com.scalar.db.api.Mutation; // 导入变更操作接口，表示对数据的插入、更新、删除等操作
import com.scalar.db.api.Selection; // 导入选择操作接口，表示数据查询操作
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，描述表的结构信息
import com.scalar.db.api.TransactionState; // 导入事务状态枚举，定义事务的PREPARED、COMMITTED、ABORTED等状态
import com.scalar.db.common.ResultImpl; // 导入结果实现类，封装查询返回的数据结果
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作执行失败
import com.scalar.db.exception.storage.NoMutationException; // 导入无变更异常，表示没有执行任何变更操作
import com.scalar.db.io.BigIntColumn; // 导入大整数列类，用于表示长整型数据列
import com.scalar.db.io.Column; // 导入列接口，表示数据库中的数据列
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的各种数据类型
import com.scalar.db.io.IntColumn; // 导入整型列类，用于表示整型数据列
import com.scalar.db.io.TextColumn; // 导入文本列类，用于表示字符串数据列
import java.util.Collections; // 导入集合工具类，提供不可修改的集合视图
import java.util.List; // 导入列表接口，表示有序的数据集合
import java.util.Optional; // 导入Optional类，用于包装可能为null的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入Junit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类，用于初始化Mock注解

public class RecoveryHandlerTest { // 测试类：RecoveryHandler的单元测试类，验证事务恢复处理器的各种恢复场景

  private static final String ANY_NAMESPACE_NAME = "tbl"; // 定义测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "tbl"; // 定义测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 定义测试用的列名常量
  private static final String ANY_TEXT_1 = "text1"; // 定义测试用的文本值常量
  private static final String ANY_ID_1 = "id1"; // 定义测试用的事务ID常量
  private static final long ANY_TIME_1 = 100; // 定义测试用的时间戳常量

  private static final TableMetadata TABLE_METADATA = // 构建事务表的元数据，包含事务相关的列定义
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用工具类构建事务表元数据
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加文本类型的列
              .addPartitionKey(ANY_NAME_1) // 设置分区键
              .build()); // 构建表元数据对象

  @Mock private DistributedStorage storage; // 模拟的分布式存储对象，用于测试底层存储操作
  @Mock private Coordinator coordinator; // 模拟的协调器对象，用于管理事务状态
  @Mock private TransactionTableMetadataManager transactionTableMetadataManager; // 模拟的事务表元数据管理器
  @Mock private TransactionTableMetadata transactionTableMetadata; // 模拟的事务表元数据对象
  @Mock private Selection selection; // 模拟的选择操作对象，表示数据查询

  private RecoveryHandler handler; // 被测试的恢复处理器对象

  @BeforeEach // 标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试设置方法，初始化测试环境和模拟对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建所有@Mock标注的模拟对象

    // Arrange // 测试准备阶段注释
    handler = spy(new RecoveryHandler(storage, coordinator, transactionTableMetadataManager)); // 创建恢复处理器的spy对象，允许部分方法被模拟

    when(selection.forFullTableName()) // 设置模拟对象的返回值：获取完整表名
        .thenReturn(Optional.of(ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME)); // 返回命名空间和表名的组合
    when(selection.forNamespace()) // 设置模拟对象的返回值：获取命名空间
        .thenReturn(Optional.of(ANY_NAMESPACE_NAME)); // 返回命名空间名称
    when(selection.forTable()) // 设置模拟对象的返回值：获取表名
        .thenReturn(Optional.of(ANY_TABLE_NAME)); // 返回表名
    when(transactionTableMetadataManager.getTransactionTableMetadata(selection)) // 设置模拟对象的返回值：获取事务表元数据
        .thenReturn(transactionTableMetadata); // 返回事务表元数据对象
    when(transactionTableMetadata.getTableMetadata()) // 设置模拟对象的返回值：获取表元数据
        .thenReturn(TABLE_METADATA); // 返回表元数据对象
  }

  private TransactionResult prepareResult(long preparedAt, TransactionState transactionState) { // 辅助方法：创建事务结果对象，用于测试
    ImmutableMap<String, Column<?>> columns = // 构建不可变的列数据映射
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加文本列数据
            .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID_1)) // 添加事务ID属性列
            .put(Attribute.PREPARED_AT, BigIntColumn.of(Attribute.PREPARED_AT, preparedAt)) // 添加准备时间属性列
            .put(Attribute.STATE, IntColumn.of(Attribute.STATE, transactionState.get())) // 添加事务状态属性列
            .put(Attribute.VERSION, IntColumn.of(Attribute.VERSION, 1)) // 添加版本号属性列
            .build(); // 构建不可变Map
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回事务结果对象
  }

  private TransactionResult preparePreparedResult(long preparedAt) { // 辅助方法：创建PREPARED状态的事务结果
    return prepareResult(preparedAt, TransactionState.PREPARED); // 调用prepareResult方法，传入PREPARED状态
  }

  @Test // 标记为测试方法
  public void recover_SelectionAndResultGivenWhenCoordinatorStateCommitted_ShouldRollforward() // 测试方法：验证当协调器状态为COMMITTED时，应该执行前滚操作
      throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = preparePreparedResult(ANY_TIME_1); // 准备PREPARED状态的事务结果
    Optional<Coordinator.State> state = // 创建协调器状态对象
        Optional.of(new Coordinator.State(ANY_ID_1, TransactionState.COMMITTED)); // 设置状态为COMMITTED
    doNothing().when(handler).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 模拟前滚记录方法不执行任何操作

    // Act // 测试执行阶段
    handler.recover(selection, result, state); // 调用恢复方法

    // Assert // 测试断言阶段
    verify(handler).rollforwardRecord(selection, result); // 验证前滚记录方法被调用
  }

  @Test // 标记为测试方法
  public void
      recover_SelectionAndResultGivenWhenCoordinatorStateCommitted_NoMutationExceptionThrownByStorage_ShouldNotThrowAnyException() // 测试方法：验证当存储层抛出NoMutationException时，恢复方法不应抛出异常
          throws ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = preparePreparedResult(ANY_TIME_1); // 准备PREPARED状态的事务结果
    Optional<Coordinator.State> state = // 创建协调器状态对象
        Optional.of(new Coordinator.State(ANY_ID_1, TransactionState.COMMITTED)); // 设置状态为COMMITTED
    CommitMutationComposer composer = mock(CommitMutationComposer.class); // 模拟提交变更组合器
    List<Mutation> mutations = Collections.singletonList(mock(Mutation.class)); // 创建包含一个模拟变更的列表
    doReturn(mutations).when(composer).get(); // 设置组合器返回变更列表
    doReturn(composer).when(handler).createCommitMutationComposer(selection, result); // 设置处理器返回提交变更组合器
    doThrow(NoMutationException.class).when(storage).mutate(any()); // 设置存储层抛出无变更异常

    // Act Assert // 测试执行和断言阶段
    assertThatCode(() -> handler.recover(selection, result, state)).doesNotThrowAnyException(); // 验证恢复方法不抛出任何异常

    verify(handler).rollforwardRecord(selection, result); // 验证前滚记录方法被调用
    verify(composer).get(); // 验证组合器的get方法被调用
    verify(storage).mutate(mutations); // 验证存储层的mutate方法被调用
  }

  @Test // 标记为测试方法
  public void
      recover_SelectionAndResultGivenWhenCoordinatorStateCommitted_ExecutionExceptionThrownByStorage_ShouldThrowExecutionException() // 测试方法：验证当存储层抛出ExecutionException时，恢复方法应抛出ExecutionException
          throws ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = preparePreparedResult(ANY_TIME_1); // 准备PREPARED状态的事务结果
    Optional<Coordinator.State> state = // 创建协调器状态对象
        Optional.of(new Coordinator.State(ANY_ID_1, TransactionState.COMMITTED)); // 设置状态为COMMITTED
    CommitMutationComposer composer = mock(CommitMutationComposer.class); // 模拟提交变更组合器
    List<Mutation> mutations = Collections.singletonList(mock(Mutation.class)); // 创建包含一个模拟变更的列表
    doReturn(mutations).when(composer).get(); // 设置组合器返回变更列表
    doReturn(composer).when(handler).createCommitMutationComposer(selection, result); // 设置处理器返回提交变更组合器
    doThrow(ExecutionException.class).when(storage).mutate(any()); // 设置存储层抛出执行异常

    // Act Assert // 测试执行和断言阶段
    assertThatThrownBy(() -> handler.recover(selection, result, state)) // 验证恢复方法抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常类型为ExecutionException

    verify(handler).rollforwardRecord(selection, result); // 验证前滚记录方法被调用
    verify(composer).get(); // 验证组合器的get方法被调用
    verify(storage).mutate(mutations); // 验证存储层的mutate方法被调用
  }

  @Test // 标记为测试方法
  public void recover_SelectionAndResultGivenWhenCoordinatorStateAborted_ShouldRollback() // 测试方法：验证当协调器状态为ABORTED时，应该执行回滚操作
      throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = preparePreparedResult(ANY_TIME_1); // 准备PREPARED状态的事务结果
    Optional<Coordinator.State> state = // 创建协调器状态对象
        Optional.of(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 设置状态为ABORTED
    doNothing().when(handler).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 模拟回滚记录方法不执行任何操作

    // Act // 测试执行阶段
    handler.recover(selection, result, state); // 调用恢复方法

    // Assert // 测试断言阶段
    verify(handler).rollbackRecord(selection, result); // 验证回滚记录方法被调用
  }

  @Test // 标记为测试方法
  public void
      recover_SelectionAndResultGivenWhenCoordinatorStateAborted_NoMutationExceptionThrownByStorage_ShouldNotThrowAnyException() // 测试方法：验证当存储层抛出NoMutationException时，回滚操作不应抛出异常
          throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = preparePreparedResult(ANY_TIME_1); // 准备PREPARED状态的事务结果
    Optional<Coordinator.State> state = // 创建协调器状态对象
        Optional.of(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 设置状态为ABORTED
    RollbackMutationComposer composer = mock(RollbackMutationComposer.class); // 模拟回滚变更组合器
    List<Mutation> mutations = Collections.singletonList(mock(Mutation.class)); // 创建包含一个模拟变更的列表
    doReturn(mutations).when(composer).get(); // 设置组合器返回变更列表
    doReturn(composer).when(handler).createRollbackMutationComposer(selection, result); // 设置处理器返回回滚变更组合器
    doThrow(NoMutationException.class).when(storage).mutate(any()); // 设置存储层抛出无变更异常

    // Act // 测试执行阶段
    assertThatCode(() -> handler.recover(selection, result, state)).doesNotThrowAnyException(); // 验证恢复方法不抛出任何异常

    // Assert // 测试断言阶段
    verify(handler).rollbackRecord(selection, result); // 验证回滚记录方法被调用
    verify(composer).get(); // 验证组合器的get方法被调用
    verify(storage).mutate(mutations); // 验证存储层的mutate方法被调用
  }

  @Test // 标记为测试方法
  public void
      recover_SelectionAndResultGivenWhenCoordinatorStateAborted_ExecutionExceptionThrownByStorage_ShouldThrowExecutionException() // 测试方法：验证当存储层抛出ExecutionException时，回滚操作应抛出ExecutionException
          throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = preparePreparedResult(ANY_TIME_1); // 准备PREPARED状态的事务结果
    Optional<Coordinator.State> state = // 创建协调器状态对象
        Optional.of(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 设置状态为ABORTED
    RollbackMutationComposer composer = mock(RollbackMutationComposer.class); // 模拟回滚变更组合器
    List<Mutation> mutations = Collections.singletonList(mock(Mutation.class)); // 创建包含一个模拟变更的列表
    doReturn(mutations).when(composer).get(); // 设置组合器返回变更列表
    doReturn(composer).when(handler).createRollbackMutationComposer(selection, result); // 设置处理器返回回滚变更组合器
    doThrow(ExecutionException.class).when(storage).mutate(any()); // 设置存储层抛出执行异常

    // Act // 测试执行阶段
    assertThatThrownBy(() -> handler.recover(selection, result, state)) // 验证恢复方法抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常类型为ExecutionException

    // Assert // 测试断言阶段
    verify(handler).rollbackRecord(selection, result); // 验证回滚记录方法被调用
    verify(composer).get(); // 验证组合器的get方法被调用
    verify(storage).mutate(mutations); // 验证存储层的mutate方法被调用
  }

  @Test // 标记为测试方法
  public void
      recover_SelectionAndResultGivenWhenCoordinatorStateNotExistsAndNotExpired_ShouldDoNothing() // 测试方法：验证当协调器状态不存在且事务未过期时，不应执行任何操作
          throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = preparePreparedResult(System.currentTimeMillis()); // 准备当前时间的事务结果（未过期）
    Optional<Coordinator.State> state = Optional.empty(); // 创建空的协调器状态（状态不存在）
    doNothing().when(handler).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 模拟回滚记录方法不执行任何操作

    // Act // 测试执行阶段
    handler.recover(selection, result, state); // 调用恢复方法

    // Assert // 测试断言阶段
    verify(coordinator, never()) // 验证协调器的putState方法从未被调用
        .putState(new Coordinator.State(ANY_ID_1, TransactionState.ABORTED)); // 验证从未尝试设置ABORTED状态
    verify(handler, never()).rollbackRecord(selection, result); // 验证回滚记录方法从未被调用
  }

  @Test // 标记为测试方法
  public void recover_SelectionAndResultGivenWhenCoordinatorStateNotExistsAndExpired_ShouldAbort() // 测试方法：验证当协调器状态不存在且事务已过期时，应该执行中止操作
      throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = // 准备过期的事务结果
        preparePreparedResult( // 调用preparePreparedResult方法
            System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS * 2); // 使用两倍生命周期之前的时间戳
    Optional<Coordinator.State> state = Optional.empty(); // 创建空的协调器状态（状态不存在）
    doNothing().when(coordinator).putState(any(Coordinator.State.class)); // 模拟协调器的putState方法不执行任何操作
    doNothing().when(handler).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 模拟回滚记录方法不执行任何操作

    // Act // 测试执行阶段
    handler.recover(selection, result, state); // 调用恢复方法

    // Assert // 测试断言阶段
    verify(coordinator).putStateForLazyRecoveryRollback(ANY_ID_1); // 验证协调器的延迟恢复回滚状态设置方法被调用
    verify(handler).rollbackRecord(selection, result); // 验证回滚记录方法被调用
  }

  @Test // 标记为测试方法
  public void
      recover_SelectionAndResultGivenWhenCoordinatorStateNotExistsAndExpired_CoordinatorConflictExceptionByCoordinator_ShouldNotThrowAnyException() // 测试方法：验证当协调器抛出CoordinatorConflictException时，恢复方法不应抛出异常
          throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = // 准备过期的事务结果
        preparePreparedResult( // 调用preparePreparedResult方法
            System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS * 2); // 使用两倍生命周期之前的时间戳
    Optional<Coordinator.State> state = Optional.empty(); // 创建空的协调器状态（状态不存在）
    doThrow(CoordinatorConflictException.class) // 设置协调器抛出协调器冲突异常
        .when(coordinator) // 当调用协调器时
        .putStateForLazyRecoveryRollback(anyString()); // 调用延迟恢复回滚状态设置方法

    // Act // 测试执行阶段
    assertThatCode(() -> handler.recover(selection, result, state)).doesNotThrowAnyException(); // 验证恢复方法不抛出任何异常

    // Assert // 测试断言阶段
    verify(coordinator).putStateForLazyRecoveryRollback(ANY_ID_1); // 验证协调器的延迟恢复回滚状态设置方法被调用
    verify(handler, never()).rollbackRecord(selection, result); // 验证回滚记录方法从未被调用
  }

  @Test // 标记为测试方法
  public void
      recover_SelectionAndResultGivenWhenCoordinatorStateNotExistsAndExpired_CoordinatorExceptionByCoordinator_ShouldThrowCoordinatorException() // 测试方法：验证当协调器抛出CoordinatorException时，恢复方法应抛出CoordinatorException
          throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型
    // Arrange // 测试准备阶段
    TransactionResult result = // 准备过期的事务结果
        preparePreparedResult( // 调用preparePreparedResult方法
            System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS * 2); // 使用两倍生命周期之前的时间戳
    Optional<Coordinator.State> state = Optional.empty(); // 创建空的协调器状态（状态不存在）
    doThrow(CoordinatorException.class) // 设置协调器抛出协调器异常
        .when(coordinator) // 当调用协调器时
        .putStateForLazyRecoveryRollback(anyString()); // 调用延迟恢复回滚状态设置方法

    // Act // 测试执行阶段
    assertThatThrownBy(() -> handler.recover(selection, result, state)) // 验证恢复方法抛出异常
        .isInstanceOf(CoordinatorException.class); // 断言抛出的异常类型为CoordinatorException

    // Assert // 测试断言阶段
    verify(coordinator).putStateForLazyRecoveryRollback(ANY_ID_1); // 验证协调器的延迟恢复回滚状态设置方法被调用
    verify(handler, never()).rollbackRecord(selection, result); // 验证回滚记录方法从未被调用
  }
}