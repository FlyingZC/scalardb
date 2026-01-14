# ScalarDB故障恢复机制分析

## 使用代码
```java
// ScalarDB 在故障恢复时使用如下机制
// 读取时遇到未提交记录，触发懒恢复
Optional<TransactionResult> result = storage.get(get);
if (result.isPresent() && !result.get().isCommitted()) {
    // 触发懒恢复
    RecoveryExecutor.Result recoveryResult = recoveryExecutor.execute(
        key, selection, result.get(), transactionId, recoveryType);
    
    // 等待恢复完成
    recoveryResult.recoveryFuture.get();
    
    // 获取恢复后的结果
    result = recoveryResult.recoveredResult;
}
```

## 总体流程
```km
故障恢复流程
    懒恢复触发
        读取操作遇到未提交记录
        检查事务是否过期
            未过期:抛出UncommittedRecordException
            已过期:执行恢复流程
        根据隔离级别选择恢复策略
            READ_COMMITTED只读:返回已提交结果，不恢复
            READ_COMMITTED读写:恢复记录并返回已提交结果
            SNAPSHOT/SERIALIZABLE:恢复记录并返回最新结果

    恢复策略执行
        获取协调器中的事务状态
        状态为COMMITTED:前滚到提交状态
        状态为ABORTED或不存在:回滚到前镜像状态
        异步执行恢复操作
        返回适当的读取结果

    前滚操作
        创建提交后的记录
        将状态从PREPARED改为COMMITTED
        设置提交时间戳
        清理前镜像数据
        保留后镜像数据

    回滚操作
        检查是否有前镜像数据
        有前镜像:恢复到前镜像状态
        无前镜像:删除记录
        清理事务元数据

    事务超时处理
        检查记录的准备时间戳
        当前时间 - 准备时间 > 15秒:视为过期
        过期事务可以被懒恢复处理
        插入ABORTED状态到协调器表

    并发恢复控制
        使用线程池异步执行恢复
        避免阻塞读取操作
        处理恢复过程中的异常
        保证恢复操作的幂等性
```

### 调用链路
```
懒恢复触发
  CrudHandler.read()
  ├── 检查result.isCommitted()
  ├── executeRecovery()
  │   ├── 根据隔离级别选择RecoveryType
  │   ├── recoveryExecutor.execute()
  │   ├── getCoordinatorState()
  │   ├── createRecoveredResult()
  │   └── 异步提交恢复任务
  └── 返回恢复后的结果

恢复执行
  RecoveryExecutor.execute()
  ├── switch (recoveryType)
  │   ├── RETURN_LATEST_RESULT_AND_RECOVER
  │   ├── RETURN_COMMITTED_RESULT_AND_RECOVER
  │   └── RETURN_COMMITTED_RESULT_AND_NOT_RECOVER
  ├── getCoordinatorState()
  ├── createRecoveredResult()
  ├── 提交异步恢复任务
  └── 返回Result对象

RecoveryHandler.recover()
  ├── 检查协调器状态
  ├── 状态为COMMITTED:rollforwardRecord()
  ├── 状态为ABORTED或不存在:rollbackRecord()
  └── 状态不存在且未过期:abortIfExpired()
```

## 相关类详细解释

### RecoveryExecutor
恢复执行器，处理懒恢复的核心逻辑。

```java
public class RecoveryExecutor implements AutoCloseable {
  private final Coordinator coordinator;
  private final RecoveryHandler recovery;
  private final TransactionTableMetadataManager tableMetadataManager;
  private final ExecutorService executorService;

  // 执行恢复操作
  public Result execute(
      Snapshot.Key key,
      Selection selection,
      TransactionResult result,
      String transactionId,
      RecoveryType recoveryType)
      throws CrudException {
    assert !result.isCommitted();

    Optional<TransactionResult> recoveredResult;
    Future<Void> future;

    switch (recoveryType) {
      case RETURN_LATEST_RESULT_AND_RECOVER:
        // SNAPSHOT/SERIALIZABLE隔离级别:返回最新结果并恢复
        Optional<Coordinator.State> state = getCoordinatorState(result.getId());

        // 检查事务是否过期
        throwUncommittedRecordExceptionIfTransactionNotExpired(
            state, selection, result, transactionId);

        // 返回最新结果
        recoveredResult = createRecoveredResult(state, selection, result, transactionId);

        // 异步恢复记录
        future = executorService.submit(() -> {
          recovery.recover(selection, result, state);
          return null;
        });
        break;

      case RETURN_COMMITTED_RESULT_AND_RECOVER:
        // READ_COMMITTED读写模式:返回已提交结果并恢复
        recoveredResult = createRecordFromBeforeImage(selection, result, transactionId);

        // 异步恢复记录
        future = executorService.submit(() -> {
          Optional<Coordinator.State> s = getCoordinatorState(result.getId());
          throwUncommittedRecordExceptionIfTransactionNotExpired(
              s, selection, result, transactionId);
          recovery.recover(selection, result, s);
          return null;
        });
        break;

      case RETURN_COMMITTED_RESULT_AND_NOT_RECOVER:
        // READ_COMMITTED只读模式:返回已提交结果，不恢复
        recoveredResult = createRecordFromBeforeImage(selection, result, transactionId);
        future = Futures.immediateFuture(null);
        break;

      default:
        throw new AssertionError("Unknown recovery type: " + recoveryType);
    }

    return new Result(key, recoveredResult, future);
  }

  // 创建恢复后的结果
  private Optional<TransactionResult> createRecoveredResult(
      Optional<Coordinator.State> state,
      Selection selection,
      TransactionResult result,
      String transactionId)
      throws CrudException {
    if (!state.isPresent() || state.get().getState() == TransactionState.ABORTED) {
      // 状态不存在或已中止，返回前镜像
      return createRecordFromBeforeImage(selection, result, transactionId);
    } else {
      assert state.get().getState() == TransactionState.COMMITTED;
      // 状态已提交，返回后镜像
      return createResultFromAfterImage(selection, result, transactionId);
    }
  }

  // 检查事务是否过期
  private void throwUncommittedRecordExceptionIfTransactionNotExpired(
      Optional<Coordinator.State> state,
      Selection selection,
      TransactionResult result,
      String transactionId)
      throws CrudException {
    assert selection.forFullTableName().isPresent();

    if (!state.isPresent() && !recovery.isTransactionExpired(result)) {
      // 状态不存在且事务未过期，抛出异常
      TransactionTableMetadata transactionTableMetadata =
          getTransactionTableMetadata(selection, transactionId);
      throw new UncommittedRecordException(
          selection,
          result,
          CoreError.CONSENSUS_COMMIT_READ_UNCOMMITTED_RECORD.buildMessage(
              selection.forFullTableName().get(),
              ScalarDbUtils.getPartitionKey(result, transactionTableMetadata.getTableMetadata()),
              ScalarDbUtils.getClusteringKey(result, transactionTableMetadata.getTableMetadata()),
              result.getId()),
          transactionId);
    }
  }

  // 从前镜像创建记录
  private Optional<TransactionResult> createRecordFromBeforeImage(
      Selection selection, TransactionResult result, String transactionId) throws CrudException {
    if (!result.hasBeforeImage()) {
      return Optional.empty();
    }

    TransactionTableMetadata transactionTableMetadata =
        getTransactionTableMetadata(selection, transactionId);
    LinkedHashSet<String> beforeImageColumnNames =
        transactionTableMetadata.getBeforeImageColumnNames();
    TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata();

    Map<String, Column<?>> columns = new HashMap<>();

    // 从前镜像创建后镜像列
    createAfterImageColumnsFromBeforeImage(columns, result, beforeImageColumnNames);

    // 添加主键列
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata);
    partitionKey.getColumns().forEach(c -> columns.put(c.getName(), c));

    Optional<Key> clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata);
    clusteringKey.ifPresent(k -> k.getColumns().forEach(c -> columns.put(c.getName(), c)));

    // 将前镜像列设置为null
    addNullBeforeImageColumns(columns, beforeImageColumnNames, tableMetadata);

    return Optional.of(new TransactionResult(new ResultImpl(columns, tableMetadata)));
  }

  // 从后镜像创建记录
  private Optional<TransactionResult> createResultFromAfterImage(
      Selection selection, TransactionResult result, String transactionId) throws CrudException {
    if (result.getState() == TransactionState.DELETED) {
      return Optional.empty();
    }

    assert result.getState() == TransactionState.PREPARED;

    TransactionTableMetadata transactionTableMetadata =
        getTransactionTableMetadata(selection, transactionId);
    TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata();

    Map<String, Column<?>> columns = new HashMap<>();
    result.getColumns().forEach((columnName, column) -> {
      if (columnName.equals(Attribute.STATE)) {
        // 设置状态为COMMITTED
        columns.put(Attribute.STATE,
            IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get()));
      } else {
        columns.put(columnName, column);
      }
    });

    // 设置提交时间戳
    long committedAt = getCommittedAt();
    columns.put(Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, committedAt));

    // 将前镜像列设置为null
    addNullBeforeImageColumns(columns, transactionTableMetadata.getBeforeImageColumnNames(), tableMetadata);

    return Optional.of(new TransactionResult(new ResultImpl(columns, tableMetadata)));
  }

  // 获取提交时间戳
  @VisibleForTesting
  long getCommittedAt() {
    // 使用当前时间作为提交时间戳
    return System.currentTimeMillis();
  }

  // 添加null前镜像列
  private void addNullBeforeImageColumns(
      Map<String, Column<?>> columns,
      LinkedHashSet<String> beforeImageColumnNames,
      TableMetadata tableMetadata) {
    for (String beforeImageColumnName : beforeImageColumnNames) {
      DataType columnDataType = tableMetadata.getColumnDataType(beforeImageColumnName);
      switch (columnDataType) {
        case BOOLEAN:
          columns.put(beforeImageColumnName, BooleanColumn.ofNull(beforeImageColumnName));
          break;
        case INT:
          columns.put(beforeImageColumnName, IntColumn.ofNull(beforeImageColumnName));
          break;
        case BIGINT:
          columns.put(beforeImageColumnName, BigIntColumn.ofNull(beforeImageColumnName));
          break;
        case FLOAT:
          columns.put(beforeImageColumnName, FloatColumn.ofNull(beforeImageColumnName));
          break;
        case DOUBLE:
          columns.put(beforeImageColumnName, DoubleColumn.ofNull(beforeImageColumnName));
          break;
        case TEXT:
          columns.put(beforeImageColumnName, TextColumn.ofNull(beforeImageColumnName));
          break;
        case BLOB:
          columns.put(beforeImageColumnName, BlobColumn.ofNull(beforeImageColumnName));
          break;
        case DATE:
          columns.put(beforeImageColumnName, DateColumn.ofNull(beforeImageColumnName));
          break;
        case TIME:
          columns.put(beforeImageColumnName, TimeColumn.ofNull(beforeImageColumnName));
          break;
        case TIMESTAMP:
          columns.put(beforeImageColumnName, TimestampColumn.ofNull(beforeImageColumnName));
          break;
        case TIMESTAMPTZ:
          columns.put(beforeImageColumnName, TimestampTZColumn.ofNull(beforeImageColumnName));
          break;
        default:
          throw new AssertionError("Unknown data type: " + columnDataType);
      }
    }
  }

  // 结果类
  public static class Result {
    public final Snapshot.Key key;
    public final Optional<TransactionResult> recoveredResult;
    public final Future<Void> recoveryFuture;

    public Result(
        Snapshot.Key key,
        Optional<TransactionResult> recoveredResult,
        Future<Void> recoveryFuture) {
      this.key = key;
      this.recoveredResult = recoveredResult;
      this.recoveryFuture = recoveryFuture;
    }
  }

  // 恢复类型枚举
  public enum RecoveryType {
    // 返回最新结果并恢复
    RETURN_LATEST_RESULT_AND_RECOVER,
    // 返回已提交结果并恢复
    RETURN_COMMITTED_RESULT_AND_RECOVER,
    // 返回已提交结果但不恢复
    RETURN_COMMITTED_RESULT_AND_NOT_RECOVER
  }
}
```

### RecoveryHandler
恢复处理器，执行具体的恢复操作。

```java
@ThreadSafe
public class RecoveryHandler {
  @VisibleForTesting static final long TRANSACTION_LIFETIME_MILLIS = 15000;
  private static final Logger logger = LoggerFactory.getLogger(RecoveryHandler.class);
  private final DistributedStorage storage;
  private final Coordinator coordinator;
  private final TransactionTableMetadataManager tableMetadataManager;

  // 执行恢复
  public void recover(
      Selection selection, TransactionResult result, Optional<Coordinator.State> state)
      throws ExecutionException, CoordinatorException {
    if (state.isPresent()) {
      if (state.get().getState().equals(TransactionState.COMMITTED)) {
        // 状态已提交，前滚记录
        rollforwardRecord(selection, result);
      } else {
        // 状态已中止，回滚记录
        rollbackRecord(selection, result);
      }
    } else {
      // 状态不存在，检查是否过期
      abortIfExpired(selection, result);
    }
  }

  // 前滚记录
  @VisibleForTesting
  void rollforwardRecord(Selection selection, TransactionResult result) throws ExecutionException {
    assert selection.forFullTableName().isPresent();

    TransactionTableMetadata tableMetadata =
        getTransactionTableMetadata(tableMetadataManager, selection);
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata());
    Optional<Key> clusteringKey =
        ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata());

    logger.info(
        "Rolling forward for a record. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}",
        selection.forFullTableName().get(),
        partitionKey,
        clusteringKey,
        result.getId());

    // 创建前滚变更组合器
    CommitMutationComposer composer = createCommitMutationComposer(selection, result);

    try {
      mutate(composer.get());
    } catch (NoMutationException e) {
      logger.info(
          "Rolling forward for a record failed. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}",
          selection.forFullTableName().get(),
          partitionKey,
          clusteringKey,
          result.getId(),
          e);
      // 记录可能已被其他事务前滚，忽略
    }
  }

  // 回滚记录
  @VisibleForTesting
  void rollbackRecord(Selection selection, TransactionResult result) throws ExecutionException {
    assert selection.forFullTableName().isPresent();

    TransactionTableMetadata tableMetadata =
        getTransactionTableMetadata(tableMetadataManager, selection);
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata());
    Optional<Key> clusteringKey =
        ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata());

    logger.info(
        "Rolling back for a record. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}",
        selection.forFullTableName().get(),
        partitionKey,
        clusteringKey,
        result.getId());

    // 创建回滚变更组合器
    RollbackMutationComposer composer = createRollbackMutationComposer(selection, result);

    try {
      mutate(composer.get());
    } catch (NoMutationException e) {
      logger.info(
          "Rolling back for a record failed. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}",
          selection.forFullTableName().get(),
          partitionKey,
          clusteringKey,
          result.getId(),
          e);
      // 记录可能已被其他事务回滚，忽略
    }
  }

  // 如果过期则中止
  private void abortIfExpired(Selection selection, TransactionResult result)
      throws CoordinatorException, ExecutionException {
    assert selection.forFullTableName().isPresent();

    if (!isTransactionExpired(result)) {
      return;
    }

    try {
      // 为懒恢复回滚插入状态
      coordinator.putStateForLazyRecoveryRollback(result.getId());
    } catch (CoordinatorConflictException e) {
      TransactionTableMetadata tableMetadata =
          getTransactionTableMetadata(tableMetadataManager, selection);
      Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata());
      Optional<Key> clusteringKey =
          ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata());

      logger.info(
          "Putting state in coordinator for a record failed. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}",
          selection.forFullTableName().get(),
          partitionKey,
          clusteringKey,
          result.getId(),
          e);
      // 记录可能已被其他事务回滚，忽略
      return;
    }

    rollbackRecord(selection, result);
  }

  // 检查事务是否过期
  public boolean isTransactionExpired(TransactionResult result) {
    long current = System.currentTimeMillis();
    return current > result.getPreparedAt() + TRANSACTION_LIFETIME_MILLIS;
  }

  // 执行变更操作
  private void mutate(List<Mutation> mutations) throws ExecutionException {
    if (mutations.isEmpty()) {
      return;
    }
    storage.mutate(mutations);
  }
}
```

### Coordinator中的懒恢复支持
协调器提供懒恢复回滚的特殊处理。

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
    // 懒恢复不知道创建PREPARE记录的事务使用父ID还是完整ID
    
    // 情况a：事务及时变为"ready for commit"，将在使用tx_id: <parent tx ID>的组中提交
    // 情况b：事务延迟，将在使用tx_id: <full tx ID>的独立组中提交
    
    // 如果懒恢复只插入tx_id: <full tx ID>的记录来中止事务，
    // 它不会与使用tx_id: <parent tx ID>的组提交冲突。
    
    Keys<String, String, String> keys = keyManipulator.keysFromFullKey(id);
    try {
      // 插入父ID记录以防止组提交冲突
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
          throw e;
        }
      }
    }
    // 插入完整ID记录表示事务被中止
    putState(new Coordinator.State(id, TransactionState.ABORTED));
  }
}
```

## 关键机制分析

### 1. 懒恢复触发机制
- **触发条件**: 读取操作遇到未提交记录
- **过期检查**: 未过期事务抛出异常，过期事务执行恢复
- **隔离级别影响**: 不同隔离级别采用不同的恢复策略

### 2. 恢复策略选择
- **RETURN_LATEST_RESULT_AND_RECOVER**: 返回最新结果并恢复(SNAPSHOT/SERIALIZABLE)
- **RETURN_COMMITTED_RESULT_AND_RECOVER**: 返回已提交结果并恢复(READ_COMMITTED读写)
- **RETURN_COMMITTED_RESULT_AND_NOT_RECOVER**: 返回已提交结果不恢复(READ_COMMITTED只读)

### 3. 前滚操作实现
- **状态检查**: 验证协调器状态为COMMITTED
- **记录更新**: 将PREPARED状态更新为COMMITTED
- **时间戳设置**: 添加提交时间戳
- **前镜像清理**: 将前镜像列设置为null

### 4. 回滚操作实现
- **状态检查**: 验证协调器状态为ABORTED或不存在
- **前镜像恢复**: 有前镜像时恢复到前镜像状态
- **记录删除**: 无前镜像时直接删除记录
- **元数据清理**: 清理事务相关元数据

### 5. 事务超时处理
- **超时判断**: 准备时间超过15秒视为过期
- **状态插入**: 为过期事务插入ABORTED状态
- **组提交特殊处理**: 处理组提交事务的超时恢复

### 6. 异步恢复机制
- **线程池执行**: 使用独立线程池执行恢复操作
- **非阻塞读取**: 读取操作不会被恢复阻塞
- **Future跟踪**: 通过Future跟踪恢复完成状态
- **异常处理**: 恢复异常不影响读取结果

### 7. 幂等性保证
- **条件更新**: 使用条件更新确保幂等性
- **状态验证**: 恢复前验证记录状态
- **异常忽略**: 已恢复记录的异常被忽略

### 8. 性能优化
- **懒恢复策略**: 只在需要时执行恢复
- **异步执行**: 恢复操作异步执行不阻塞读取
- **批量处理**: 支持批量恢复多个记录
- **缓存利用**: 利用快照缓存减少恢复需求

## 总结

ScalarDB的故障恢复机制通过懒恢复策略，在保证数据一致性的同时最大化性能。根据隔离级别和事务状态选择不同的恢复策略，通过异步执行避免阻塞正常操作，通过幂等性保证恢复的可靠性。整个机制设计精巧，既处理了各种故障场景，又优化了性能，是分布式事务系统可靠性的重要保障。