# ScalarDB事务回滚机制分析

## 使用代码
```java
// ScalarDB 在事务回滚时使用如下 api
DistributedTransaction transaction = manager.begin();
try {
    // 执行事务操作
    transaction.put(put);
    transaction.delete(delete);
    transaction.commit();  // 提交成功
} catch (Exception e) {
    transaction.rollback(); // 回滚事务
}
```

## 总体流程
```km
事务回滚流程
    触发回滚操作
        显式调用rollback()
        准备阶段异常
        验证阶段异常
        提交阶段异常(状态已提交时不回滚记录)
    
    关闭扫描器
        遍历上下文中的扫描器列表
        调用每个扫描器的close()方法
        记录关闭失败的警告日志
    
    组提交事务处理
        如果是组提交事务:从事务组中移除
        避免组提交器尝试提交已回滚的事务
    
    回滚状态到协调器
        创建ABORTED状态的Coordinator.State
        尝试插入协调器表
        处理协调器冲突
            如果状态已COMMITTED:抛出RollbackException
            如果状态已ABORTED:返回ABORTED状态
            如果状态不存在:抛出UnknownTransactionStatusException
    
    回滚数据记录
        创建RollbackMutationComposer
        遍历快照中的写集合和删除集合
        对每个记录执行回滚操作
            检查记录的最新状态
            如果记录未被此事务准备:跳过
            如果有前镜像:恢复到前镜像状态
            如果无前镜像:删除记录
        分组回滚操作并并行执行
        忽略回滚阶段的异常(由懒恢复处理)
```

### 调用链路
```
ConsensusCommit.rollback()
  ├── context.closeScanners() - 关闭扫描器
  ├── groupCommitter.remove() - 从组提交中移除(如果适用)
  └── commit.abortState() - 回滚状态到协调器
      ├── 创建ABORTED状态的Coordinator.State
      ├── coordinator.putState() - 尝试插入状态
      ├── 处理CoordinatorConflictException
      └── 抛出RollbackException或UnknownTransactionStatusException

TwoPhaseConsensusCommit.rollback()
  ├── context.closeScanners() - 关闭扫描器
  ├── commit.abortState() - 回滚状态到协调器
  └── commit.rollbackRecords() - 回滚数据记录
      ├── RollbackMutationComposer - 构建回滚操作
      ├── MutationsGrouper.groupMutations() - 分组操作
      └── ParallelExecutor.rollbackRecords() - 并行执行

CommitHandler.rollbackRecords()
  ├── 创建RollbackMutationComposer
  ├── context.snapshot.to(composer) - 转换快照操作为回滚操作
  ├── mutationsGrouper.groupMutations() - 分组回滚操作
  └── parallelExecutor.rollbackRecords() - 并行执行回滚
```

## 相关类详细解释

### ConsensusCommit中的回滚实现
基于共识的事务回滚实现。

```java
@NotThreadSafe
public class ConsensusCommit extends AbstractDistributedTransaction {
  // 回滚事务
  @Override
  public void rollback() {
    try {
      // 关闭所有扫描器
      context.closeScanners();
    } catch (CrudException e) {
      logger.warn("Failed to close the scanner. Transaction ID: {}", getId(), e);
    }

    // 如果是组提交事务，从事务组中移除
    if (groupCommitter != null && !context.readOnly) {
      groupCommitter.remove(getId());
    }
  }

  // 注意：ConsensusCommit的回滚不直接处理状态和记录回滚，
  // 这些操作由CommitHandler在异常处理时执行
}
```

### TwoPhaseConsensusCommit中的回滚实现
两阶段提交事务的回滚实现。

```java
@NotThreadSafe
public class TwoPhaseConsensusCommit extends AbstractTwoPhaseCommitTransaction {
  private boolean validated;
  private boolean needRollback;

  // 回滚事务
  @Override
  public void rollback() throws RollbackException {
    try {
      // 关闭所有扫描器
      context.closeScanners();
    } catch (CrudException e) {
      logger.warn("Failed to close the scanner. Transaction ID: {}", getId(), e);
    }

    // 如果不需要回滚，直接返回
    if (!needRollback) {
      return;
    }

    try {
      // 回滚状态到协调器
      TransactionState state = commit.abortState(getId());
      if (state == TransactionState.COMMITTED) {
        throw new RollbackException(
            CoreError.CONSENSUS_COMMIT_ROLLBACK_FAILED_BECAUSE_TRANSACTION_ALREADY_COMMITTED.buildMessage(),
            getId());
      }
    } catch (UnknownTransactionStatusException e) {
      throw new RollbackException(
          CoreError.CONSENSUS_COMMIT_ROLLBACK_FAILED.buildMessage(), e, getId());
    }

    // 回滚数据记录
    commit.rollbackRecords(context);
  }

  // 准备阶段设置needRollback标志
  @Override
  public void prepare() throws PreparationException {
    // ... 准备逻辑
    try {
      commit.prepareRecords(context);
    } finally {
      needRollback = true; // 准备后需要回滚
    }
  }
}
```

### CommitHandler中的回滚处理
处理回滚状态和数据记录的核心逻辑。

```java
@ThreadSafe
public class CommitHandler {
  // 中止事务状态
  public TransactionState abortState(String id) throws UnknownTransactionStatusException {
    try {
      // 创建ABORTED状态
      Coordinator.State state = new Coordinator.State(id, TransactionState.ABORTED);
      coordinator.putState(state);
      return TransactionState.ABORTED;
    } catch (CoordinatorConflictException e) {
      // 处理冲突
      try {
        Optional<Coordinator.State> state = coordinator.getState(id);
        if (state.isPresent()) {
          // 已成功COMMITTED或ABORTED
          return state.get().getState();
        }
        throw new UnknownTransactionStatusException(
            CoreError.CONSENSUS_COMMIT_ABORTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST.buildMessage(e.getMessage()),
            e, id);
      } catch (CoordinatorException e1) {
        throw new UnknownTransactionStatusException(
            CoreError.CONSENSUS_COMMIT_CANNOT_GET_COORDINATOR_STATUS.buildMessage(e1.getMessage()),
            e1, id);
      }
    } catch (CoordinatorException e) {
      throw new UnknownTransactionStatusException(
          CoreError.CONSENSUS_COMMIT_UNKNOWN_COORDINATOR_STATUS.buildMessage(e.getMessage()),
          e, id);
    }
  }

  // 回滚数据记录
  public void rollbackRecords(TransactionContext context) {
    logger.debug("Rollback from snapshot for {}", context.transactionId);
    try {
      // 创建回滚变更组合器
      RollbackMutationComposer composer = 
          new RollbackMutationComposer(context.transactionId, storage, tableMetadataManager);
      
      // 将快照中的操作转换为回滚操作
      context.snapshot.to(composer);
      
      // 分组回滚操作
      List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get());

      // 创建并行任务
      List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size());
      for (List<Mutation> mutations : groupedMutations) {
        tasks.add(() -> storage.mutate(mutations));
      }
      
      // 并行执行回滚操作
      parallelExecutor.rollbackRecords(tasks, context.transactionId);
    } catch (Exception e) {
      // 回滚阶段的异常被忽略，由懒恢复处理
      logger.info("Rolling back records failed. Transaction ID: {}", context.transactionId, e);
    }
  }

  // 处理提交冲突
  protected void handleCommitConflict(TransactionContext context, Exception cause)
      throws CommitConflictException, UnknownTransactionStatusException {
    try {
      Optional<State> s = coordinator.getState(context.transactionId);
      if (s.isPresent()) {
        TransactionState state = s.get().getState();
        if (state.equals(TransactionState.ABORTED)) {
          // 状态已ABORTED，回滚记录
          rollbackRecords(context);
          throw new CommitConflictException(
              CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_COMMITTING_STATE.buildMessage(cause.getMessage()),
              cause, context.transactionId);
        }
      } else {
        throw new UnknownTransactionStatusException(
            CoreError.CONSENSUS_COMMIT_COMMITTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST.buildMessage(cause.getMessage()),
            cause, context.transactionId);
      }
    } catch (CoordinatorException ex) {
      throw new UnknownTransactionStatusException(
          CoreError.CONSENSUS_COMMIT_CANNOT_GET_COORDINATOR_STATUS.buildMessage(ex.getMessage()),
          ex, context.transactionId);
    }
  }
}
```

### RollbackMutationComposer详解
回滚变更组合器，构建回滚操作的具体实现。

```java
@NotThreadSafe
public class RollbackMutationComposer extends AbstractMutationComposer {
  private final DistributedStorage storage;

  // 回滚在提交准备阶段或读操作中的懒恢复阶段
  @Override
  public void add(Operation base, @Nullable TransactionResult result) throws ExecutionException {
    TransactionResult latest;
    if (result == null || !Objects.equals(result.getId(), id)) {
      // 对于提交准备阶段的回滚，需要检查记录的最新状态
      latest = getLatestResult(base, result).orElse(null);
      if (latest == null) {
        // 记录未被此事务准备或已被回滚删除
        return;
      }
      if (!Objects.equals(latest.getId(), id)) {
        // 记录未被此事务准备或已被回滚
        return;
      }
    } else {
      // 对于懒恢复阶段的回滚，可以直接使用结果
      latest = result;
    }

    if (latest.hasBeforeImage()) {
      // 有前镜像，恢复到前镜像状态
      mutations.add(composePut(base, latest));
    } else {
      // 无前镜像，删除记录
      mutations.add(composeDelete(base, latest));
    }
  }

  // 构建回滚Put操作
  private Put composePut(Operation base, TransactionResult result) throws ExecutionException {
    assert result != null
        && (result.getState().equals(TransactionState.PREPARED)
            || result.getState().equals(TransactionState.DELETED));

    TransactionTableMetadata transactionTableMetadata =
        getTransactionTableMetadata(tableMetadataManager, base);
    LinkedHashSet<String> beforeImageColumnNames =
        transactionTableMetadata.getBeforeImageColumnNames();
    TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata();

    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata);
    Optional<Key> clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata);

    PutBuilder.Buildable putBuilder = Put.newBuilder()
        .namespace(base.forNamespace().get())
        .table(base.forTable().get())
        .partitionKey(partitionKey)
        .condition(
            ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(id))
                .and(ConditionBuilder.column(STATE).isEqualToInt(result.getState().get()))
                .build())
        .consistency(Consistency.LINEARIZABLE);
    
    clusteringKey.ifPresent(putBuilder::clusteringKey);

    Map<String, Column<?>> columns = new HashMap<>();
    createAfterImageColumnsFromBeforeImage(columns, result, beforeImageColumnNames);
    columns.values().forEach(putBuilder::value);

    // 将前镜像列设置为null
    setBeforeImageColumnsToNull(putBuilder, beforeImageColumnNames, tableMetadata);

    return putBuilder.build();
  }

  // 构建回滚Delete操作
  private Delete composeDelete(Operation base, TransactionResult result) throws ExecutionException {
    assert result != null
        && (result.getState().equals(TransactionState.PREPARED)
            || result.getState().equals(TransactionState.DELETED));

    TransactionTableMetadata transactionTableMetadata =
        getTransactionTableMetadata(tableMetadataManager, base);
    TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata();
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata);
    Optional<Key> clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata);

    DeleteBuilder.Buildable deleteBuilder = Delete.newBuilder()
        .namespace(base.forNamespace().get())
        .table(base.forTable().get())
        .partitionKey(partitionKey)
        .condition(
            ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(id))
                .and(ConditionBuilder.column(STATE).isEqualToInt(result.getState().get()))
                .build())
        .consistency(Consistency.LINEARIZABLE);
    
    clusteringKey.ifPresent(deleteBuilder::clusteringKey);

    return deleteBuilder.build();
  }

  // 获取记录的最新状态
  private Optional<TransactionResult> getLatestResult(
      Operation operation, @Nullable TransactionResult result) throws ExecutionException {
    Key partitionKey;
    @Nullable Key clusteringKey;
    if (operation instanceof Mutation) {
      // 对于常规回滚
      partitionKey = operation.getPartitionKey();
      clusteringKey = operation.getClusteringKey().orElse(null);
    } else {
      assert operation instanceof Selection;
      if (result != null) {
        // 对于懒恢复中的回滚
        TransactionTableMetadata metadata =
            tableMetadataManager.getTransactionTableMetadata(operation);
        partitionKey = ScalarDbUtils.getPartitionKey(result, metadata.getTableMetadata());
        clusteringKey = ScalarDbUtils.getClusteringKey(result, metadata.getTableMetadata()).orElse(null);
      } else {
        throw new AssertionError("This path should not be reached since the EXTRA_WRITE strategy is deleted");
      }
    }

    GetBuilder.BuildableGetWithPartitionKey getBuilder = Get.newBuilder()
        .namespace(operation.forNamespace().get())
        .table(operation.forTable().get())
        .partitionKey(partitionKey)
        .consistency(Consistency.LINEARIZABLE);
    if (clusteringKey != null) {
      getBuilder.clusteringKey(clusteringKey);
    }

    return storage.get(getBuilder.build()).map(TransactionResult::new);
  }
}
```

### Coordinator中的回滚状态处理
协调器处理回滚状态的逻辑。

```java
@ThreadSafe
public class Coordinator {
  // 为懒恢复回滚插入状态
  public void putStateForLazyRecoveryRollback(String id) throws CoordinatorException {
    if (keyManipulator.isFullKey(id)) {
      putStateForLazyRecoveryRollbackForGroupCommit(id);
      return;
    }

    putState(new Coordinator.State(id, TransactionState.ABORTED));
  }

  // 为组提交的懒恢复回滚插入状态
  private void putStateForLazyRecoveryRollbackForGroupCommit(String id)
      throws CoordinatorException {
    // 懒恢复不知道创建PREPARE记录的事务使用父ID还是完整ID作为tx_id分区键
    
    // 情况a：事务及时变为"ready for commit"，将在使用tx_id: <parent tx ID>的组中提交
    // 情况b：事务延迟，将在使用tx_id: <full tx ID>的独立组中提交
    
    // 如果懒恢复只插入tx_id: <full tx ID>的记录来中止事务，
    // 它不会与使用tx_id: <parent tx ID>的组提交冲突。
    // 因此，懒恢复需要先插入tx_id: <parent tx ID>和空tx_child_ids的记录到Coordinator表。
    
    // 一旦插入tx_id: <parent tx ID>的记录成功，懒恢复将插入另一个tx_id: <full tx ID>的记录。
    
    Keys<String, String, String> keys = keyManipulator.keysFromFullKey(id);
    try {
      // 这个记录是为了防止与相同父ID的潜在组提交冲突
      putStateForGroupCommit(
          keys.parentKey,
          Collections.emptyList(),
          TransactionState.ABORTED,
          System.currentTimeMillis());
    } catch (CoordinatorConflictException e) {
      // 组提交已完成
      Optional<State> optState = getState(keys.parentKey);
      if (!optState.isPresent()) {
        throw new AssertionError();
      }
      State state = optState.get();
      if (state.getChildIds().contains(keys.childKey)) {
        if (state.getState() == TransactionState.ABORTED) {
          return;
        } else {
          // 冲突
          throw e;
        }
      }
    }
    // 这个记录是为了表示事务被中止
    putState(new Coordinator.State(id, TransactionState.ABORTED));
  }
}
```

## 关键机制分析

### 1. 回滚触发时机
- **显式回滚**: 用户直接调用rollback()方法
- **异常回滚**: 准备阶段、验证阶段或提交阶段异常时自动回滚
- **状态检查**: 回滚前检查事务是否已提交，避免回滚已提交的事务

### 2. 扫描器关闭机制
- 回滚时必须关闭所有未关闭的扫描器
- 释放资源并避免后续操作冲突
- 记录关闭失败的警告日志

### 3. 组提交事务特殊处理
- 组提交事务需要从事务组中移除
- 避免组提交器尝试提交已回滚的事务
- 保证组提交的一致性

### 4. 状态回滚机制
- 在协调器表中插入ABORTED状态记录
- 处理状态冲突(已提交、已中止、未知)
- 使用条件更新确保原子性

### 5. 数据记录回滚机制
- 基于前镜像恢复数据
- 无前镜像的记录直接删除
- 检查记录最新状态确保回滚正确性

### 6. 懒恢复回滚处理
- 懒恢复时需要特殊处理组提交事务
- 插入父ID和完整ID两条记录确保正确性
- 处理各种冲突场景

### 7. 并行回滚优化
- 使用MutationsGrouper分组回滚操作
- 通过ParallelExecutor并行执行
- 提高回滚性能

### 8. 异常处理策略
- 回滚阶段异常被忽略，由懒恢复处理
- 避免回滚失败导致数据不一致
- 保证系统的最终一致性

## 总结

ScalarDB的事务回滚机制通过状态回滚和数据记录回滚两个层面，确保事务的原子性。基于前镜像的数据恢复、组提交特殊处理、并行回滚优化等机制，既保证了正确性又提高了性能。懒恢复回滚的特殊处理则展示了系统对各种边界情况的周全考虑。整个回滚机制设计精巧，是分布式事务可靠性的重要保障。