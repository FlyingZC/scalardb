package com.scalar.db.transaction.consensuscommit; // 定义包名，属于共识提交事务模块

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库，用于验证测试结果
import static org.mockito.ArgumentMatchers.any; // 导入Mockito参数匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito参数匹配器，用于匹配任意列表
import static org.mockito.ArgumentMatchers.anyLong; // 导入Mockito参数匹配器，用于匹配任意长整型
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito参数匹配器，用于匹配任意字符串
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito参数匹配器，用于匹配相等参数
import static org.mockito.Mockito.clearInvocations; // 导入Mockito工具方法，用于清除Mock对象的调用记录
import static org.mockito.Mockito.doNothing; // 导入Mockito工具方法，用于设置Mock对象方法不执行任何操作
import static org.mockito.Mockito.doThrow; // 导入Mockito工具方法，用于设置Mock对象方法抛出异常
import static org.mockito.Mockito.never; // 导入Mockito验证方法，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 导入Mockito工具方法，用于创建部分Mock对象
import static org.mockito.Mockito.verify; // 导入Mockito验证方法，用于验证方法调用

import com.scalar.db.api.TransactionState; // 导入事务状态枚举类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常类
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常类
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常类
import com.scalar.db.exception.transaction.ValidationConflictException; // 导入验证冲突异常类
import com.scalar.db.transaction.consensuscommit.CoordinatorGroupCommitter.CoordinatorGroupCommitKeyManipulator; // 导入协调器组提交键操作器
import com.scalar.db.util.groupcommit.GroupCommitConfig; // 导入组提交配置类
import java.util.List; // 导入List集合接口
import java.util.UUID; // 导入UUID工具类，用于生成唯一标识符
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解
import org.junit.jupiter.params.ParameterizedTest; // 导入JUnit5参数化测试注解
import org.junit.jupiter.params.provider.ValueSource; // 导入JUnit5参数源注解
import org.mockito.ArgumentCaptor; // 导入Mockito参数捕获器，用于捕获方法调用参数
import org.mockito.Captor; // 导入Mockito注解，用于自动注入参数捕获器

class CommitHandlerWithGroupCommitTest extends CommitHandlerTest { // 测试类，继承自CommitHandlerTest，专门测试支持组提交功能的提交处理器
  private final CoordinatorGroupCommitKeyManipulator keyManipulator = // 声明组提交键操作器，用于解析和生成组提交键
      new CoordinatorGroupCommitKeyManipulator(); // 创建键操作器实例
  private String parentKey; // 声明父键，用于标识组提交的父组
  private String childKey; // 声明子键，用于标识组提交中的单个事务
  private CoordinatorGroupCommitter groupCommitter; // 声明协调器组提交器，负责管理组提交逻辑
  @Captor private ArgumentCaptor<List<String>> groupCommitFullIdsArgumentCaptor; // 使用Mockito注解注入参数捕获器，用于捕获组提交完整ID列表

  @Override // 重写父类方法
  protected void extraInitialize() { // 额外初始化方法，在父类初始化后执行
    childKey = UUID.randomUUID().toString(); // 生成随机UUID作为子键
    String fullKey = groupCommitter.reserve(childKey); // 在组提交器中预留子键并获取完整键
    parentKey = keyManipulator.keysFromFullKey(fullKey).parentKey; // 从完整键中解析出父键
  }

  @Override // 重写父类方法
  protected String anyId() { // 生成任意ID的方法，用于测试
    return keyManipulator.fullKey(parentKey, childKey); // 使用键操作器组合父键和子键生成完整键
  }

  @Override // 重写父类方法
  protected void extraCleanup() { // 额外清理方法，在父类清理后执行
    groupCommitter.close(); // 关闭组提交器，释放资源
  }

  private void createGroupCommitterIfNotExists() { // 如果组提交器不存在则创建的私有方法
    if (groupCommitter == null) { // 检查组提交器是否为空
      groupCommitter = // 创建组提交器实例
          spy(new CoordinatorGroupCommitter(new GroupCommitConfig(4, 100, 500, 60000, 10))); // 使用spy包装，配置参数为：队列大小4、延迟时间100ms、间隔500ms、超时60000ms、并行度10
    }
  }

  @Override // 重写父类方法
  protected CommitHandler createCommitHandler(boolean coordinatorWriteOmissionOnReadOnlyEnabled) { // 创建提交处理器的方法，参数控制只读模式下是否省略协调器写入
    createGroupCommitterIfNotExists(); // 确保组提交器已创建
    return new CommitHandlerWithGroupCommit( // 创建支持组提交的提交处理器实例
        storage, // 存储接口
        coordinator, // 协调器
        tableMetadataManager, // 表元数据管理器
        parallelExecutor, // 并行执行器
        new MutationsGrouper(storageInfoProvider), // 创建变更分组器
        coordinatorWriteOmissionOnReadOnlyEnabled, // 只读模式下是否省略协调器写入
        false, // 禁用一阶段提交
        groupCommitter); // 组提交器
  }

  @Override // 重写父类方法
  protected CommitHandler createCommitHandlerWithOnePhaseCommit() { // 创建支持一阶段提交的提交处理器的方法
    createGroupCommitterIfNotExists(); // 确保组提交器已创建
    return new CommitHandlerWithGroupCommit( // 创建支持组提交和一阶段提交的提交处理器实例
        storage, // 存储接口
        coordinator, // 协调器
        tableMetadataManager, // 表元数据管理器
        parallelExecutor, // 并行执行器
        mutationsGrouper, // 变更分组器
        true, // 启用一阶段提交
        true, // 启用一阶段提交标志
        groupCommitter); // 组提交器
  }

  private String anyGroupCommitParentId() { // 生成任意组提交父ID的私有方法
    return parentKey; // 返回父键作为组提交父ID
  }

  @Override // 重写父类方法
  protected void doThrowExceptionWhenCoordinatorPutState( // 设置协调器putState方法抛出异常的方法
      TransactionState targetState, Class<? extends Exception> exceptionClass) // 参数：目标事务状态和异常类型
      throws CoordinatorException { // 可能抛出协调器异常

    doThrow(exceptionClass) // 设置Mock对象抛出指定异常
        .when(coordinator) // 当调用协调器时
        .putStateForGroupCommit( // 调用组提交的状态放置方法
            eq(anyGroupCommitParentId()), // 匹配组提交父ID
            anyList(), // 匹配任意列表参数
            eq(targetState), // 匹配目标事务状态
            anyLong()); // 匹配任意长整型参数
  }

  @Override // 重写父类方法
  protected void doNothingWhenCoordinatorPutState() throws CoordinatorException { // 设置协调器putState方法不执行任何操作的方法
    doNothing() // 设置Mock对象不执行任何操作
        .when(coordinator) // 当调用协调器时
        .putStateForGroupCommit(anyString(), anyList(), any(TransactionState.class), anyLong()); // 匹配组提交状态放置方法的所有参数
  }

  @Override // 重写父类方法
  protected void verifyCoordinatorPutState(TransactionState expectedTransactionState) // 验证协调器putState方法调用的方法
      throws CoordinatorException { // 可能抛出协调器异常

    verify(coordinator) // 验证协调器的方法调用
        .putStateForGroupCommit( // 验证组提交状态放置方法被调用
            eq(anyGroupCommitParentId()), // 匹配组提交父ID
            groupCommitFullIdsArgumentCaptor.capture(), // 捕获完整ID列表参数
            eq(expectedTransactionState), // 匹配预期事务状态
            anyLong()); // 匹配任意长整型参数
    List<String> fullIds = groupCommitFullIdsArgumentCaptor.getValue(); // 获取捕获的完整ID列表
    assertThat(fullIds.size()).isEqualTo(1); // 断言完整ID列表大小为1
    assertThat(fullIds.get(0)).isEqualTo(anyId()); // 断言第一个完整ID等于生成的任意ID
  }

  @ParameterizedTest // 参数化测试注解
  @ValueSource(booleans = {false, true}) // 提供布尔参数源：false和true
  @Override // 重写父类方法
  public void commit_SnapshotWithDifferentPartitionPutsGiven_ShouldCommitRespectively( // 测试方法：当快照包含不同分区的Put操作时，应分别提交
      boolean withBeforePreparationHook) // 参数：是否启用准备前钩子
      throws CommitException, UnknownTransactionStatusException, ExecutionException, // 可能抛出的异常类型
          CoordinatorException, ValidationConflictException { // 可能抛出的异常类型
    super.commit_SnapshotWithDifferentPartitionPutsGiven_ShouldCommitRespectively( // 调用父类的测试方法
        withBeforePreparationHook); // 传递准备前钩子参数

    // Assert // 断言部分
    verify(groupCommitter, never()).remove(anyId()); // 验证组提交器的remove方法从未被调用，因为不同分区的Put操作会被批量处理
  }

  @ParameterizedTest // 参数化测试注解
  @ValueSource(booleans = {false, true}) // 提供布尔参数源：false和true
  @Override // 重写父类方法
  public void commit_SnapshotWithSamePartitionPutsGiven_ShouldCommitAtOnce( // 测试方法：当快照包含相同分区的Put操作时，应一次性提交
      boolean withBeforePreparationHook) // 参数：是否启用准备前钩子
      throws CommitException, UnknownTransactionStatusException, ExecutionException, // 可能抛出的异常类型
          CoordinatorException, ValidationConflictException { // 可能抛出的异常类型
    super.commit_SnapshotWithSamePartitionPutsGiven_ShouldCommitAtOnce(withBeforePreparationHook); // 调用父类的测试方法

    // Assert // 断言部分
    verify(groupCommitter, never()).remove(anyId()); // 验证组提交器的remove方法从未被调用，因为相同分区的Put操作会被批量处理
  }

  @ParameterizedTest // 参数化测试注解
  @ValueSource(booleans = {false, true}) // 提供布尔参数源：false和true
  @Override // 重写父类方法
  public void commit_InReadOnlyMode_ShouldNotPrepareRecordsAndCommitStateAndCommitRecords( // 测试方法：在只读模式下提交时，不应准备记录、提交状态和提交记录
      boolean withBeforePreparationHook) // 参数：是否启用准备前钩子
      throws CommitException, UnknownTransactionStatusException, ExecutionException, // 可能抛出的异常类型
          CoordinatorException, ValidationConflictException { // 可能抛出的异常类型
    // Arrange // 准备阶段
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID
    clearInvocations(groupCommitter); // 清除组提交器的所有调用记录

    super.commit_InReadOnlyMode_ShouldNotPrepareRecordsAndCommitStateAndCommitRecords( // 调用父类的测试方法
        withBeforePreparationHook); // 传递准备前钩子参数

    // Assert // 断言部分
    verify(groupCommitter, never()).remove(anyId()); // 验证组提交器的remove方法从未被调用，因为只读事务不会产生实际的写入操作
  }

  @ParameterizedTest // 参数化测试注解
  @ValueSource(booleans = {false, true}) // 提供布尔参数源：false和true
  @Override // 重写父类方法
  public void // 方法声明换行
      commit_NoWritesAndDeletesInSnapshot_ShouldNotPrepareRecordsAndCommitStateAndCommitRecords( // 测试方法：当快照中没有写入和删除操作时，不应准备记录、提交状态和提交记录
          boolean withBeforePreparationHook) // 参数：是否启用准备前钩子
          throws CommitException, UnknownTransactionStatusException, ExecutionException, // 可能抛出的异常类型
              CoordinatorException, ValidationConflictException { // 可能抛出的异常类型

    super.commit_NoWritesAndDeletesInSnapshot_ShouldNotPrepareRecordsAndCommitStateAndCommitRecords( // 调用父类的测试方法
        withBeforePreparationHook); // 传递准备前钩子参数

    // Assert // 断言部分
    verify(groupCommitter).remove(anyId()); // 验证组提交器的remove方法被调用，因为没有写操作的事务需要从组提交器中移除
  }

  @ParameterizedTest // 参数化测试注解
  @ValueSource(booleans = {false, true}) // 提供布尔参数源：false和true
  @Override // 重写父类方法
  public void // 方法声明换行
      commit_NoWritesAndDeletesInSnapshot_CoordinatorWriteOmissionOnReadOnlyDisabled_ShouldNotPrepareRecordsAndCommitRecordsButShouldCommitState( // 测试方法：当快照中没有写入和删除操作且协调器写入省略功能禁用时，不应准备记录和提交记录，但应提交状态
          boolean withBeforePreparationHook) // 参数：是否启用准备前钩子
          throws CommitException, UnknownTransactionStatusException, ExecutionException, // 可能抛出的异常类型
              CoordinatorException, ValidationConflictException { // 可能抛出的异常类型
    super // 调用父类方法
        .commit_NoWritesAndDeletesInSnapshot_CoordinatorWriteOmissionOnReadOnlyDisabled_ShouldNotPrepareRecordsAndCommitRecordsButShouldCommitState( // 调用父类的测试方法
            withBeforePreparationHook); // 传递准备前钩子参数

    // Assert // 断言部分
    verify(groupCommitter, never()).remove(anyId()); // 验证组提交器的remove方法从未被调用，因为只读事务且协调器写入省略功能禁用
  }

  @ParameterizedTest // 参数化测试注解
  @ValueSource(booleans = {false, true}) // 提供布尔参数源：false和true
  @Override // 重写父类方法
  public void commit_NoReadsInSnapshot_ShouldNotValidateRecords(boolean withBeforePreparationHook) // 测试方法：当快照中没有读操作时，不应验证记录
      throws CommitException, UnknownTransactionStatusException, ExecutionException, // 可能抛出的异常类型
          CoordinatorException, ValidationConflictException { // 可能抛出的异常类型
    super.commit_NoReadsInSnapshot_ShouldNotValidateRecords(withBeforePreparationHook); // 调用父类的测试方法

    // Assert // 断言部分
    verify(groupCommitter, never()).remove(anyId()); // 验证组提交器的remove方法从未被调用，因为没有读操作的事务会正常提交
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void onePhaseCommitRecords_WhenSuccessful_ShouldMutateUsingComposerMutations() // 测试方法：当一阶段提交记录成功时，应使用组合器的变更进行变更操作
      throws CommitConflictException, UnknownTransactionStatusException, ExecutionException { // 可能抛出的异常类型
    super.onePhaseCommitRecords_WhenSuccessful_ShouldMutateUsingComposerMutations(); // 调用父类的测试方法

    // Assert // 断言部分
    verify(groupCommitter).remove(anyId()); // 验证组提交器的remove方法被调用，因为一阶段提交成功后需要从组提交器中移除
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void // 方法声明换行
      onePhaseCommitRecords_WhenNoMutationExceptionThrown_ShouldThrowCommitConflictException() // 测试方法：当一阶段提交记录时抛出无变更异常时，应抛出提交冲突异常
          throws ExecutionException { // 可能抛出的异常类型
    super.onePhaseCommitRecords_WhenNoMutationExceptionThrown_ShouldThrowCommitConflictException(); // 调用父类的测试方法

    // Assert // 断言部分
    verify(groupCommitter).remove(anyId()); // 验证组提交器的remove方法被调用，因为一阶段提交失败后需要从组提交器中移除
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void // 方法声明换行
      onePhaseCommitRecords_WhenRetriableExecutionExceptionThrown_ShouldThrowCommitConflictException() // 测试方法：当一阶段提交记录时抛出可重试执行异常时，应抛出提交冲突异常
          throws ExecutionException { // 可能抛出的异常类型
    super // 调用父类方法
        .onePhaseCommitRecords_WhenRetriableExecutionExceptionThrown_ShouldThrowCommitConflictException(); // 调用父类的测试方法

    // Assert // 断言部分
    verify(groupCommitter).remove(anyId()); // 验证组提交器的remove方法被调用，因为一阶段提交失败后需要从组提交器中移除
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void // 方法声明换行
      onePhaseCommitRecords_WhenExecutionExceptionThrown_ShouldThrowUnknownTransactionStatusException() // 测试方法：当一阶段提交记录时抛出执行异常时，应抛出未知事务状态异常
          throws ExecutionException { // 可能抛出的异常类型
    super // 调用父类方法
        .onePhaseCommitRecords_WhenExecutionExceptionThrown_ShouldThrowUnknownTransactionStatusException(); // 调用父类的测试方法

    // Assert // 断言部分
    verify(groupCommitter).remove(anyId()); // 验证组提交器的remove方法被调用，因为一阶段提交失败后需要从组提交器中移除
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void canOnePhaseCommit_WhenOnePhaseCommitDisabled_ShouldReturnFalse() throws Exception { // 测试方法：当一阶段提交功能禁用时，应返回false
    super.canOnePhaseCommit_WhenOnePhaseCommitDisabled_ShouldReturnFalse(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void canOnePhaseCommit_WhenValidationRequired_ShouldReturnFalse() throws Exception { // 测试方法：当需要验证时，应返回false
    super.canOnePhaseCommit_WhenValidationRequired_ShouldReturnFalse(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void canOnePhaseCommit_WhenNoWritesAndDeletes_ShouldReturnFalse() throws Exception { // 测试方法：当没有写入和删除操作时，应返回false
    super.canOnePhaseCommit_WhenNoWritesAndDeletes_ShouldReturnFalse(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void canOnePhaseCommit_WhenDeleteWithoutExistingRecord_ShouldReturnFalse() // 测试方法：当删除不存在的记录时，应返回false
      throws Exception { // 可能抛出的异常类型
    super.canOnePhaseCommit_WhenDeleteWithoutExistingRecord_ShouldReturnFalse(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void canOnePhaseCommit_WhenMutationsCanBeGrouped_ShouldReturnTrue() throws Exception { // 测试方法：当变更操作可以被分组时，应返回true
    super.canOnePhaseCommit_WhenMutationsCanBeGrouped_ShouldReturnTrue(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void canOnePhaseCommit_WhenMutationsCannotBeGrouped_ShouldReturnFalse() throws Exception { // 测试方法：当变更操作不能被分组时，应返回false
    super.canOnePhaseCommit_WhenMutationsCannotBeGrouped_ShouldReturnFalse(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void // 方法声明换行
      canOnePhaseCommit_WhenMutationsGrouperThrowsExecutionException_ShouldThrowCommitException() // 测试方法：当变更分组器抛出执行异常时，应抛出提交异常
          throws ExecutionException { // 可能抛出的异常类型
    super // 调用父类方法
        .canOnePhaseCommit_WhenMutationsGrouperThrowsExecutionException_ShouldThrowCommitException(); // 调用父类的测试方法

    // Assert // 断言部分
    verify(groupCommitter).remove(anyId()); // 验证组提交器的remove方法被调用，因为变更分组器抛出异常后需要从组提交器中移除
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void commit_OnePhaseCommitted_ShouldNotThrowAnyException() // 测试方法：当一阶段提交已提交时，不应抛出任何异常
      throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
    super.commit_OnePhaseCommitted_ShouldNotThrowAnyException(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }

  @Test // 测试注解
  @Override // 重写父类方法
  public void // 方法声明换行
      commit_OnePhaseCommitted_UnknownTransactionStatusExceptionThrown_ShouldThrowUnknownTransactionStatusException() // 测试方法：当一阶段提交已提交时抛出未知事务状态异常时，应抛出未知事务状态异常
          throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
    super // 调用父类方法
        .commit_OnePhaseCommitted_UnknownTransactionStatusExceptionThrown_ShouldThrowUnknownTransactionStatusException(); // 调用父类的测试方法
    groupCommitter.remove(anyId()); // 从组提交器中移除指定ID，清理测试数据
  }
}