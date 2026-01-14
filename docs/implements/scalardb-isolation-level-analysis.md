# ScalarDB隔离级别实现分析

## 使用代码
```java
// ScalarDB 支持三种隔离级别
DatabaseConfig config = DatabaseConfig.newBuilder()
    .withIsolation(com.scalar.db.api.Isolation.SNAPSHOT) // 或 SERIALIZABLE, READ_COMMITTED
    .build();

DistributedTransactionManager manager = new ConsensusCommitManager(storage, admin, config);

// 事务会使用配置的隔离级别
DistributedTransaction transaction = manager.begin();
```

## 总体流程
```km
隔离级别实现流程
    READ_COMMITTED(读已提交)隔离级别
        读操作处理
            直接从存储读取最新已提交数据
            不使用快照缓存
            遇到未提交记录时:
                只读模式:返回已提交结果，不恢复
                读写模式:恢复记录并返回已提交结果
        写操作处理
            写操作暂存到快照
            提交时不需要验证阶段
        并发控制
            允许不可重复读
            允许幻读
            防止脏读

    SNAPSHOT(快照)隔离级别
        读操作处理
            使用快照缓存读取结果
            首次读取时从存储加载并缓存
            后续读取直接从缓存获取
            遇到未提交记录时:恢复记录并返回最新结果
        写操作处理
            写操作暂存到快照
            提交时不需要验证阶段
        并发控制
            防止不可重复读
            允许幻读
            防止脏读

    SERIALIZABLE(可串行化)隔离级别
        读操作处理
            与SNAPSHOT相同，使用快照缓存
            额外保存Get和Scan操作到快照
        写操作处理
            写操作暂存到快照
        验证阶段
            重新执行所有Get和Scan操作
            检查数据是否被其他事务修改
            检查反依赖(anti-dependency)
            发现冲突时抛出ValidationConflictException
        并发控制
            防止不可重复读
            防止幻读
            防止脏读
```

### 调用链路
```
READ_COMMITTED隔离级别
  CrudHandler.get()
  ├── isSnapshotReadRequired() -> false
  ├── read() -> 直接从存储读取
  ├── executeRecovery() -> RETURN_COMMITTED_RESULT_AND_RECOVER
  └── 返回合并后的结果

SNAPSHOT隔离级别
  CrudHandler.get()
  ├── isSnapshotReadRequired() -> true
  ├── readUnread() -> 检查快照缓存
  ├── read() -> 从存储读取并缓存
  ├── executeRecovery() -> RETURN_LATEST_RESULT_AND_RECOVER
  └── snapshot.getResult() -> 从快照获取

SERIALIZABLE隔离级别
  CrudHandler.get()
  ├── 与SNAPSHOT相同
  ├── putIntoGetSetInSnapshot() -> 保存到Get集合
  └── TwoPhaseConsensusCommit.validate()
      ├── snapshot.toSerializable()
      ├── 重新执行Scan操作
      ├── 重新执行Get操作
      └── 检查反依赖
```

## 相关类详细解释

### Isolation枚举
定义ScalarDB支持的三种隔离级别。

```java
public enum Isolation {
  // 读已提交：只能读取已提交的数据，允许不可重复读和幻读
  READ_COMMITTED,
  
  // 快照隔离：事务开始时创建快照，后续读取从快照获取，防止不可重复读但允许幻读
  SNAPSHOT,
  
  // 可串行化：最严格的隔离级别，通过验证阶段防止所有并发异常
  SERIALIZABLE,
}
```

### TransactionContext中的隔离级别判断
事务上下文提供隔离级别相关的方法。

```java
public class TransactionContext {
  // 事务的隔离级别
  public final Isolation isolation;

  // 判断是否需要快照读取
  public boolean isSnapshotReadRequired() {
    return isolation != Isolation.READ_COMMITTED;
  }

  // 判断是否需要验证
  public boolean isValidationRequired() {
    return isolation == Isolation.SERIALIZABLE;
  }
}
```

### CrudHandler中的隔离级别处理
CRUD处理器根据隔离级别采用不同的读取策略。

```java
@ThreadSafe
public class CrudHandler {
  // 处理Get操作
  public Optional<Result> get(Get get, TransactionContext context) throws CrudException {
    TableMetadata metadata = getTableMetadata(get, context.transactionId);

    Snapshot.Key key;
    if (ScalarDbUtils.isSecondaryIndexSpecified(get, metadata)) {
      // 对于使用二级索引的Get，我们不知道key直到读取记录
      key = null;
    } else {
      key = new Snapshot.Key(get);
    }

    if (isSnapshotReadRequired(context)) {
      // SNAPSHOT或SERIALIZABLE隔离级别：需要快照读取
      readUnread(key, get, context, metadata);
      return context.snapshot.getResult(key, get)
          .map(r -> new FilteredResult(r, get.getProjections(), metadata, isIncludeMetadataEnabled));
    } else {
      // READ_COMMITTED隔离级别：直接读取
      Optional<TransactionResult> result = read(key, get, context, metadata);
      return context.snapshot.mergeResult(key, result, get.getConjunctions())
          .map(r -> new FilteredResult(r, get.getProjections(), metadata, isIncludeMetadataEnabled));
    }
  }

  // 执行懒恢复
  private Optional<TransactionResult> executeRecovery(
      Snapshot.Key key, Selection selection, TransactionResult result, TransactionContext context)
      throws CrudException {
    RecoveryExecutor.RecoveryType recoveryType;
    if (context.isolation == Isolation.READ_COMMITTED) {
      // READ_COMMITTED隔离级别的处理
      if (context.readOnly) {
        // 只读模式：不恢复记录，返回已提交结果
        recoveryType = RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_NOT_RECOVER;
      } else {
        // 读写模式：恢复记录并返回已提交结果
        recoveryType = RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER;
      }
    } else {
      // SNAPSHOT或SERIALIZABLE隔离级别：总是恢复记录并返回最新结果
      recoveryType = RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER;
    }

    RecoveryExecutor.Result recoveryResult = 
        recoveryExecutor.execute(key, selection, result, context.transactionId, recoveryType);
    context.recoveryResults.add(recoveryResult);
    return recoveryResult.recoveredResult;
  }

  // 判断是否需要快照读取
  private boolean isSnapshotReadRequired(TransactionContext context) {
    // 单操作模式不需要快照读取
    return !context.oneOperation && context.isSnapshotReadRequired();
  }

  // 判断是否需要验证或快照读取
  private boolean isValidationOrSnapshotReadRequired(TransactionContext context) {
    return context.isValidationRequired() || isSnapshotReadRequired(context);
  }

  // 将结果存入Get集合
  private void putIntoGetSetInSnapshot(
      Get get, Optional<TransactionResult> result, TransactionContext context) {
    // 如果需要验证或快照读取，将结果存入Get集合
    if (isValidationOrSnapshotReadRequired(context)) {
      context.snapshot.putIntoGetSet(get, result);
    }
  }

  // 将结果存入Scan集合
  private void putIntoScanSetInSnapshot(
      Scan scan, LinkedHashMap<Snapshot.Key, TransactionResult> results, TransactionContext context) {
    // 如果需要验证或快照读取，将结果存入Scan集合
    if (isValidationOrSnapshotReadRequired(context)) {
      context.snapshot.putIntoScanSet(scan, results);
    }
  }
}
```

### Snapshot中的快照隔离实现
快照类实现SNAPSHOT和SERIALIZABLE隔离级别的基础。

```java
@NotThreadSafe
public class Snapshot {
  // Get集合：存储Get操作的结果，用于验证
  private final ConcurrentMap<Get, Optional<TransactionResult>> getSet;

  // Scan集合：存储Scan操作的结果，用于验证
  private final Map<Scan, LinkedHashMap<Key, TransactionResult>> scanSet;

  // 读取结果
  public Optional<TransactionResult> getResult(Key key, Get get) throws CrudException {
    Optional<TransactionResult> result = getSet.getOrDefault(get, Optional.empty());
    return mergeResult(key, result, get.getConjunctions());
  }

  // 合并结果
  public Optional<TransactionResult> mergeResult(
      Key key, Optional<TransactionResult> result, Set<Conjunction> conjunctions)
      throws CrudException {
    Optional<TransactionResult> ret = mergeResult(key, result);

    if (conjunctions.isEmpty()) {
      // 如果没有条件，直接返回结果
      return ret;
    }

    return ret.filter(r ->
        // 对于合并结果，需要应用条件
        !r.isMergedResult() || 
        ScalarDbUtils.columnsMatchAnyOfConjunctions(r.getColumns(), conjunctions));
  }

  private Optional<TransactionResult> mergeResult(Key key, Optional<TransactionResult> result)
      throws CrudException {
    if (deleteSet.containsKey(key)) {
      // 记录在删除集合中，返回空
      return Optional.empty();
    } else if (writeSet.containsKey(key)) {
      // 记录在写集合中，合并读集合和写集合的结果
      return Optional.of(new TransactionResult(
          new MergedResult(result, writeSet.get(key), getTableMetadata(key))));
    } else {
      // 直接返回结果
      return result;
    }
  }

  // SERIALIZABLE隔离级别的验证
  @VisibleForTesting
  void toSerializable(DistributedStorage storage)
      throws ExecutionException, ValidationConflictException {
    if (isolation != Isolation.SERIALIZABLE) {
      return;
    }

    List<ParallelExecutorTask> tasks = new ArrayList<>();

    // 重新验证Scan集合以检查反依赖
    for (Map.Entry<Scan, LinkedHashMap<Key, TransactionResult>> entry : scanSet.entrySet()) {
      tasks.add(() -> validateScanResults(storage, entry.getKey(), entry.getValue(), false));
    }

    // 重新验证Scanner集合以检查反依赖
    for (ScannerInfo scannerInfo : scannerSet) {
      tasks.add(() -> validateScanResults(storage, scannerInfo.scan, scannerInfo.results, true));
    }

    // 重新验证Get集合以检查反依赖
    for (Map.Entry<Get, Optional<TransactionResult>> entry : getSet.entrySet()) {
      Get get = entry.getKey();
      TableMetadata metadata = getTableMetadata(get);

      if (ScalarDbUtils.isSecondaryIndexSpecified(get, metadata)) {
        // 对于使用二级索引的Get
        tasks.add(() -> validateGetWithIndexResult(storage, get, entry.getValue(), metadata));
      } else {
        // 对于其他Get
        Key key = new Key(get);
        if (writeSet.containsKey(key) || deleteSet.containsKey(key)) {
          continue;
        }
        tasks.add(() -> validateGetResult(storage, get, entry.getValue(), metadata));
      }
    }

    parallelExecutor.validateRecords(tasks, id);
  }

  // 验证Scan结果
  private void validateScanResults(
      DistributedStorage storage,
      Scan scan,
      LinkedHashMap<Key, TransactionResult> results,
      boolean notFullyScannedScanner)
      throws ExecutionException, ValidationConflictException {
    Scanner scanner = null;
    try {
      TableMetadata metadata = getTableMetadata(scan);
      scanner = storage.scan(ConsensusCommitUtils.prepareScanForStorage(scan, metadata));

      // 初始化最新扫描结果的迭代器
      Optional<Result> latestResult = getNextResult(scanner, scan);

      // 初始化原始扫描结果的迭代器
      Iterator<Entry<Key, TransactionResult>> originalResultIterator = results.entrySet().iterator();
      Entry<Key, TransactionResult> originalResultEntry = 
          Iterators.getNext(originalResultIterator, null);

      // 比较迭代器的记录
      while (latestResult.isPresent() && originalResultEntry != null) {
        TransactionResult latestTxResult = new TransactionResult(latestResult.get());
        Key key = new Key(scan, latestTxResult, metadata);

        if (latestTxResult.getId() != null && latestTxResult.getId().equals(id)) {
          // 记录被当前事务插入/删除/更新
          latestResult = getNextResult(scanner, scan);

          if (originalResultEntry.getKey().equals(key)) {
            // 记录被当前事务更新
            originalResultEntry = Iterators.getNext(originalResultIterator, null);
          } else {
            // 记录被当前事务插入/删除
          }
          continue;
        }

        // 比较原始扫描结果和最新扫描结果的记录
        if (!originalResultEntry.getKey().equals(key)) {
          if (writeSet.containsKey(originalResultEntry.getKey()) ||
              deleteSet.containsKey(originalResultEntry.getKey())) {
            // 记录被当前事务插入/删除/更新
            originalResultEntry = Iterators.getNext(originalResultIterator, null);
            continue;
          }

          // 记录被其他事务插入/删除
          throwExceptionDueToAntiDependency();
        }
        
        if (isChanged(latestTxResult, originalResultEntry.getValue())) {
          // 记录被其他事务更新
          throwExceptionDueToAntiDependency();
        }

        // 继续下一个记录
        latestResult = getNextResult(scanner, scan);
        originalResultEntry = Iterators.getNext(originalResultIterator, null);
      }

      // 检查剩余记录
      while (originalResultEntry != null) {
        if (writeSet.containsKey(originalResultEntry.getKey()) ||
            deleteSet.containsKey(originalResultEntry.getKey())) {
          originalResultEntry = Iterators.getNext(originalResultIterator, null);
        } else {
          // 记录被其他事务插入/删除
          throwExceptionDueToAntiDependency();
        }
      }

      // 检查最新扫描结果中的剩余记录
      while (latestResult.isPresent()) {
        TransactionResult latestTxResult = new TransactionResult(latestResult.get());
        if (latestTxResult.getId() != null && latestTxResult.getId().equals(id)) {
          // 记录被当前事务插入/删除
          latestResult = getNextResult(scanner, scan);
        } else {
          // 记录被其他事务插入
          throwExceptionDueToAntiDependency();
        }
      }
    } finally {
      if (scanner != null) {
        try {
          scanner.close();
        } catch (IOException e) {
          logger.warn("Failed to close the scanner. Transaction ID: {}", id, e);
        }
      }
    }
  }

  // 因反依赖抛出异常
  private void throwExceptionDueToAntiDependency() throws ValidationConflictException {
    throw new ValidationConflictException(
        "Serializable validation failed: anti-dependency detected", id);
  }
}
```

### TwoPhaseConsensusCommit中的验证处理
两阶段提交事务实现SERIALIZABLE隔离级别的验证。

```java
@NotThreadSafe
public class TwoPhaseConsensusCommit extends AbstractTwoPhaseCommitTransaction {
  private boolean validated;

  // 验证阶段
  @Override
  public void validate() throws ValidationException {
    commit.validateRecords(context);
    validated = true;
  }

  // 提交阶段
  @Override
  public void commit() throws CommitConflictException, UnknownTransactionStatusException {
    // 检查是否已验证(SERIALIZABLE隔离级别需要)
    if (context.isValidationRequired() && !validated) {
      throw new IllegalStateException(
          CoreError.CONSENSUS_COMMIT_TRANSACTION_NOT_VALIDATED_IN_SERIALIZABLE.buildMessage());
    }

    try {
      // 提交状态到协调器
      commit.commitState(context);
    } catch (CommitConflictException | UnknownTransactionStatusException e) {
      // 状态提交失败，无需回滚记录
      needRollback = false;
      throw e;
    }

    // 提交数据记录
    commit.commitRecords(context);
  }
}
```

### CommitHandler中的隔离级别处理
提交处理器根据隔离级别决定是否执行验证。

```java
@ThreadSafe
public class CommitHandler {
  // 提交事务
  public void commit(TransactionContext context)
      throws CommitException, UnknownTransactionStatusException {
    boolean hasWritesOrDeletesInSnapshot = !context.readOnly && context.snapshot.hasWritesOrDeletes();
    
    // 检查是否可以一阶段提交
    if (canOnePhaseCommit(context)) {
      try {
        onePhaseCommitRecords(context);
        return;
      } catch (Exception e) {
        safelyCallOnFailureBeforeCommit(context);
        throw e;
      }
    }

    // 准备阶段
    if (hasWritesOrDeletesInSnapshot) {
      try {
        prepareRecords(context);
      } catch (PreparationException e) {
        safelyCallOnFailureBeforeCommit(context);
        abortState(context.transactionId);
        rollbackRecords(context);
        if (e instanceof PreparationConflictException) {
          throw new CommitConflictException(e.getMessage(), e, e.getTransactionId().orElse(null));
        }
        throw new CommitException(e.getMessage(), e, e.getTransactionId().orElse(null));
      } catch (Exception e) {
        safelyCallOnFailureBeforeCommit(context);
        throw e;
      }
    }

    // 验证阶段(仅SERIALIZABLE隔离级别需要)
    if (context.snapshot.hasReads()) {
      try {
        validateRecords(context);
      } catch (ValidationException e) {
        safelyCallOnFailureBeforeCommit(context);

        // 如果事务没有写操作，且启用了协调器写省略，无需中止状态和回滚记录
        if (hasWritesOrDeletesInSnapshot || !coordinatorWriteOmissionOnReadOnlyEnabled) {
          abortState(context.transactionId);
        }
        if (hasWritesOrDeletesInSnapshot) {
          rollbackRecords(context);
        }

        if (e instanceof ValidationConflictException) {
          throw new CommitConflictException(e.getMessage(), e, e.getTransactionId().orElse(null));
        }
        throw new CommitException(e.getMessage(), e, e.getTransactionId().orElse(null));
      } catch (Exception e) {
        safelyCallOnFailureBeforeCommit(context);
        throw e;
      }
    }

    // 提交阶段
    if (hasWritesOrDeletesInSnapshot || !coordinatorWriteOmissionOnReadOnlyEnabled) {
      commitState(context);
    }
    if (hasWritesOrDeletesInSnapshot) {
      commitRecords(context);
    }
  }

  // 检查是否可以一阶段提交
  @VisibleForTesting
  boolean canOnePhaseCommit(TransactionContext context) throws CommitException {
    if (!onePhaseCommitEnabled) {
      return false;
    }

    // SERIALIZABLE隔离级别不能一阶段提交(需要验证)
    if (context.isValidationRequired()) {
      return false;
    }

    // 没有写操作不能一阶段提交
    if (!context.snapshot.hasWritesOrDeletes()) {
      return false;
    }

    // 其他检查...
    return true;
  }
}
```

## 关键机制分析

### 1. READ_COMMITTED隔离级别
- **读取策略**: 直接从存储读取最新已提交数据
- **缓存机制**: 不使用快照缓存，每次都访问存储
- **懒恢复**: 只读模式不恢复，读写模式恢复并返回已提交结果
- **并发异常**: 允许不可重复读和幻读，防止脏读

### 2. SNAPSHOT隔离级别
- **读取策略**: 使用快照缓存，首次读取时加载并缓存
- **缓存机制**: 后续读取直接从缓存获取，保证一致性
- **懒恢复**: 总是恢复记录并返回最新结果
- **并发异常**: 防止不可重复读，允许幻读，防止脏读

### 3. SERIALIZABLE隔离级别
- **读取策略**: 与SNAPSHOT相同，使用快照缓存
- **验证机制**: 提交前验证所有读取操作
- **反依赖检测**: 检查其他事务是否读取了当前事务修改的数据
- **并发异常**: 防止所有并发异常，包括不可重复读和幻读

### 4. 验证阶段实现
- **Scan验证**: 重新执行Scan操作，比较结果
- **Get验证**: 重新执行Get操作，检查数据变化
- **Scanner验证**: 处理未完全扫描的扫描器
- **冲突处理**: 发现冲突时抛出ValidationConflictException

### 5. 性能优化
- **条件验证**: 只在SERIALIZABLE隔离级别执行验证
- **并行验证**: 使用并行执行器加速验证
- **缓存复用**: SNAPSHOT和SERIALIZABLE共享缓存机制
- **懒恢复优化**: 根据隔离级别采用不同的恢复策略

### 6. 一阶段提交限制
- **SERIALIZABLE限制**: 不能使用一阶段提交(需要验证)
- **验证依赖**: 验证阶段必须在一阶段提交前执行
- **性能权衡**: 牺牲性能换取更高的隔离级别

### 7. 隔离级别选择
- **READ_COMMITTED**: 适合读多写少，对一致性要求不高的场景
- **SNAPSHOT**: 平衡性能和一致性，适合大多数应用场景
- **SERIALIZABLE**: 对一致性要求极高，可以接受性能损失的场景

## 总结

ScalarDB通过精心设计的隔离级别实现，在性能和一致性之间提供了灵活的平衡。READ_COMMITTED提供基本的一致性保证，SNAPSHOT通过快照机制防止不可重复读，SERIALIZABLE通过验证阶段防止所有并发异常。每种隔离级别都有其适用场景，用户可以根据应用需求选择合适的级别。整个实现既保证了正确性，又通过各种优化技术提高了性能。