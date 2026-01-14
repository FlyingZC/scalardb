# ScalarDB两阶段提交流程分析

## 使用代码
```java
// ScalarDB 在两阶段提交时使用如下 api
TwoPhaseConsensusCommitTransaction transaction = manager.begin();
transaction.prepare();  // 准备阶段
transaction.validate(); // 验证阶段(可串行化隔离)
transaction.commit();   // 提交阶段
```

## 总体流程
```km
两阶段提交流程
    准备阶段(Prepare Phase)
        检查扫描器是否全部关闭
        执行隐式预读(如果启用)
        等待恢复操作完成(如果需要)
        创建PrepareMutationComposer
        将快照中的写操作转换为准备记录
            为每个Put操作创建PREPARED状态记录
            为每个Delete操作创建DELETED状态记录
            保存前镜像数据(Before Image)
            设置版本号和条件更新
        使用MutationsGrouper分组操作
        并行执行准备操作
        发生异常时回滚状态

    验证阶段(Validate Phase)
        仅在SERIALIZABLE隔离级别下执行
        创建验证任务
            重新扫描Scan操作的结果
            重新获取Get操作的结果
            检查反依赖(anti-dependency)
            检查数据是否被其他事务修改
        并行执行验证任务
        发现冲突时抛出ValidationConflictException

    提交阶段(Commit Phase)
        提交事务状态到协调器
            创建COMMITTED状态的协调器记录
            处理提交冲突
        提交数据记录
            创建CommitMutationComposer
            将PREPARED/DELETED状态记录转换为最终状态
            清理前镜像数据
            设置提交时间戳
        并行执行提交操作
        忽略提交阶段的异常(由懒恢复处理)
```

### 调用链路
```
TwoPhaseConsensusCommit.prepare()
  ├── CrudHandler.readIfImplicitPreReadEnabled() - 隐式预读
  ├── CrudHandler.waitForRecoveryCompletionIfNecessary() - 等待恢复完成
  └── CommitHandler.prepareRecords()
      ├── PrepareMutationComposer - 构建准备操作
      ├── MutationsGrouper.groupMutations() - 分组操作
      └── ParallelExecutor.prepareRecords() - 并行执行

TwoPhaseConsensusCommit.validate()
  └── CommitHandler.validateRecords()
      ├── Snapshot.toSerializable() - 串行化验证
      ├── 并行执行验证任务
      └── 发现冲突时抛出ValidationConflictException

TwoPhaseConsensusCommit.commit()
  ├── CommitHandler.commitState() - 提交状态到协调器
  │   ├── 创建COMMITTED状态的Coordinator.State
  │   ├── 处理提交冲突
  │   └── 抛出CommitConflictException或UnknownTransactionStatusException
  └── CommitHandler.commitRecords() - 提交数据记录
      ├── CommitMutationComposer - 构建提交操作
      ├── MutationsGrouper.groupMutations() - 分组操作
      └── ParallelExecutor.commitRecords() - 并行执行
```

## 相关类详细解释

### TwoPhaseConsensusCommit
两阶段提交事务的实现类，实现了TwoPhaseCommitTransaction接口。

```java
@NotThreadSafe
public class TwoPhaseConsensusCommit extends AbstractTwoPhaseCommitTransaction {
  private static final Logger logger = LoggerFactory.getLogger(TwoPhaseConsensusCommit.class);
  private final TransactionContext context;
  private final CrudHandler crud;
  private final CommitHandler commit;
  private final ConsensusCommitOperationChecker operationChecker;
  private boolean validated;
  private boolean needRollback;

  // 准备阶段
  @Override
  public void prepare() throws PreparationException {
    if (!context.areAllScannersClosed()) {
      throw new IllegalStateException(
          CoreError.TWO_PHASE_CONSENSUS_COMMIT_SCANNER_NOT_CLOSED.buildMessage());
    }

    // 执行隐式预读
    try {
      crud.readIfImplicitPreReadEnabled(context);
    } catch (CrudConflictException e) {
      throw new PreparationConflictException(
          CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHILE_IMPLICIT_PRE_READ.buildMessage(e.getMessage()),
          e, getId());
    } catch (CrudException e) {
      throw new PreparationException(
          CoreError.CONSENSUS_COMMIT_EXECUTING_IMPLICIT_PRE_READ_FAILED.buildMessage(e.getMessage()),
          e, getId());
    }

    // 等待恢复完成
    try {
      crud.waitForRecoveryCompletionIfNecessary(context);
    } catch (CrudConflictException e) {
      throw new PreparationConflictException(e.getMessage(), e, getId());
    } catch (CrudException e) {
      throw new PreparationException(e.getMessage(), e, getId());
    }

    // 准备记录
    try {
      commit.prepareRecords(context);
    } finally {
      needRollback = true;
    }
  }

  // 验证阶段
  @Override
  public void validate() throws ValidationException {
    commit.validateRecords(context);
    validated = true;
  }

  // 提交阶段
  @Override
  public void commit() throws CommitConflictException, UnknownTransactionStatusException {
    // 检查是否已验证(可串行化隔离需要)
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

  // 回滚阶段
  @Override
  public void rollback() throws RollbackException {
    try {
      context.closeScanners();
    } catch (CrudException e) {
      logger.warn("Failed to close the scanner. Transaction ID: {}", getId(), e);
    }

    if (!needRollback) {
      return;
    }

    try {
      // 中止状态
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

    // 回滚记录
    commit.rollbackRecords(context);
  }
}
```

### CommitHandler中的两阶段提交处理
处理两阶段提交的核心逻辑。

```java
@ThreadSafe
public class CommitHandler {
  // 提交事务的完整流程
  public void commit(TransactionContext context)
      throws CommitException, UnknownTransactionStatusException {
    boolean hasWritesOrDeletesInSnapshot = !context.readOnly && context.snapshot.hasWritesOrDeletes();
    
    // 调用准备前钩子(如果配置)
    Optional<Future<Void>> beforePreparationHookFuture = invokeBeforePreparationHook(context);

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

    // 验证阶段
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

    // 等待准备前钩子完成
    waitBeforePreparationHookFuture(context, beforePreparationHookFuture.orElse(null));

    // 提交阶段
    if (hasWritesOrDeletesInSnapshot || !coordinatorWriteOmissionOnReadOnlyEnabled) {
      commitState(context);
    }
    if (hasWritesOrDeletesInSnapshot) {
      commitRecords(context);
    }
  }

  // 准备记录
  public void prepareRecords(TransactionContext context) throws PreparationException {
    try {
      // 创建准备变更组合器
      PrepareMutationComposer composer = 
          new PrepareMutationComposer(context.transactionId, tableMetadataManager);
      
      // 将快照中的操作转换为准备记录
      context.snapshot.to(composer);
      
      // 分组操作
      List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get());

      // 创建并行任务
      List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size());
      for (List<Mutation> mutations : groupedMutations) {
        tasks.add(() -> storage.mutate(mutations));
      }
      
      // 并行执行准备操作
      parallelExecutor.prepareRecords(tasks, context.transactionId);
    } catch (NoMutationException e) {
      throw new PreparationConflictException(
          CoreError.CONSENSUS_COMMIT_PREPARING_RECORD_EXISTS.buildMessage(e.getMessage()),
          e, context.transactionId);
    } catch (RetriableExecutionException e) {
      throw new PreparationConflictException(
          CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_PREPARING_RECORDS.buildMessage(e.getMessage()),
          e, context.transactionId);
    } catch (ExecutionException e) {
      throw new PreparationException(
          CoreError.CONSENSUS_COMMIT_PREPARING_RECORDS_FAILED.buildMessage(e.getMessage()),
          e, context.transactionId);
    }
  }

  // 验证记录
  public void validateRecords(TransactionContext context) throws ValidationException {
    try {
      // 在SERIALIZABLE隔离级别下执行验证
      context.snapshot.toSerializable(storage);
    } catch (ExecutionException e) {
      throw new ValidationException(
          CoreError.CONSENSUS_COMMIT_VALIDATION_FAILED.buildMessage(e.getMessage()),
          e, context.transactionId);
    }
  }

  // 提交状态到协调器
  public void commitState(TransactionContext context)
      throws CommitConflictException, UnknownTransactionStatusException {
    String id = context.transactionId;
    try {
      // 创建提交状态
      Coordinator.State state = new Coordinator.State(id, TransactionState.COMMITTED);
      coordinator.putState(state);
      logger.debug("Transaction {} is committed successfully at {}", id, System.currentTimeMillis());
    } catch (CoordinatorConflictException e) {
      handleCommitConflict(context, e);
    } catch (CoordinatorException e) {
      throw new UnknownTransactionStatusException(
          CoreError.CONSENSUS_COMMIT_UNKNOWN_COORDINATOR_STATUS.buildMessage(e.getMessage()),
          e, id);
    }
  }

  // 提交数据记录
  public void commitRecords(TransactionContext context) {
    try {
      // 创建提交变更组合器
      CommitMutationComposer composer = 
          new CommitMutationComposer(context.transactionId, tableMetadataManager);
      
      // 将快照中的操作转换为提交记录
      context.snapshot.to(composer);
      
      // 分组操作
      List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get());

      // 创建并行任务
      List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size());
      for (List<Mutation> mutations : groupedMutations) {
        tasks.add(() -> storage.mutate(mutations));
      }
      
      // 并行执行提交操作
      parallelExecutor.commitRecords(tasks, context.transactionId);
    } catch (Exception e) {
      // 提交阶段异常忽略，由懒恢复处理
      logger.info("Committing records failed. Transaction ID: {}", context.transactionId, e);
    }
  }

  // 检查是否可以一阶段提交
  @VisibleForTesting
  boolean canOnePhaseCommit(TransactionContext context) throws CommitException {
    if (!onePhaseCommitEnabled) {
      return false;
    }

    // SERIALIZABLE隔离级别不能一阶段提交
    if (context.isValidationRequired()) {
      return false;
    }

    // 没有写操作不能一阶段提交
    if (!context.snapshot.hasWritesOrDeletes()) {
      return false;
    }

    Collection<Map.Entry<Snapshot.Key, Delete>> deleteSetEntries = context.snapshot.getDeleteSet();

    // 检查删除操作是否可以一阶段提交
    for (Map.Entry<Snapshot.Key, Delete> entry : deleteSetEntries) {
      Delete delete = entry.getValue();
      Optional<TransactionResult> result = 
          context.snapshot.getFromReadSet(new Snapshot.Key(delete));

      if (!result.isPresent()) {
        return false;
      }
    }

    try {
      // 检查是否可以分组所有操作
      return mutationsGrouper.canBeGroupedAltogether(
          Stream.concat(
                  context.snapshot.getWriteSet().stream().map(Map.Entry::getValue),
                  deleteSetEntries.stream().map(Map.Entry::getValue))
              .collect(Collectors.toList()));
    } catch (ExecutionException e) {
      throw new CommitException(
          CoreError.CONSENSUS_COMMIT_COMMITTING_RECORDS_FAILED.buildMessage(e.getMessage()),
          e, context.transactionId);
    }
  }

  // 一阶段提交
  @VisibleForTesting
  void onePhaseCommitRecords(TransactionContext context)
      throws CommitConflictException, UnknownTransactionStatusException {
    try {
      // 创建一阶段提交变更组合器
      OnePhaseCommitMutationComposer composer = 
          new OnePhaseCommitMutationComposer(context.transactionId, tableMetadataManager);
      
      // 将快照中的操作转换为一阶段提交记录
      context.snapshot.to(composer);

      // 一阶段提交不需要分组，总是在单个mutate API调用中执行
      storage.mutate(composer.get());
    } catch (NoMutationException e) {
      throw new CommitConflictException(
          CoreError.CONSENSUS_COMMIT_PREPARING_RECORD_EXISTS.buildMessage(e.getMessage()),
          e, context.transactionId);
    } catch (RetriableExecutionException e) {
      throw new CommitConflictException(
          CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_COMMITTING_RECORDS.buildMessage(e.getMessage()),
          e, context.transactionId);
    } catch (ExecutionException e) {
      throw new UnknownTransactionStatusException(
          CoreError.CONSENSUS_COMMIT_ONE_PHASE_COMMITTING_RECORDS_FAILED.buildMessage(e.getMessage()),
          e, context.transactionId);
    }
  }
}
```

### MutationsGrouper
变更分组器，将多个变更操作分组以优化性能。

```java
public class MutationsGrouper {
  private final StorageInfoProvider storageInfoProvider;

  // 分组变更操作
  public List<List<Mutation>> groupMutations(List<Mutation> mutations) throws ExecutionException {
    if (mutations.isEmpty()) {
      return Collections.emptyList();
    }

    // 按表和分区键分组
    Map<String, Map<Key, List<Mutation>>> tablePartitionMap = new HashMap<>();
    
    for (Mutation mutation : mutations) {
      String namespace = mutation.forNamespace().orElse("");
      String table = mutation.forTable().orElse("");
      String fullTableName = namespace + "." + table;
      
      Key partitionKey = mutation.getPartitionKey();
      
      tablePartitionMap
          .computeIfAbsent(fullTableName, k -> new HashMap<>())
          .computeIfAbsent(partitionKey, k -> new ArrayList<>())
          .add(mutation);
    }

    // 将分组转换为列表
    List<List<Mutation>> groupedMutations = new ArrayList<>();
    for (Map<String, Map<Key, List<Mutation>>> tableMap : 
         Collections.singleton(tablePartitionMap)) {
      for (Map<Key, List<Mutation>> partitionMap : tableMap.values()) {
        for (List<Mutation> partitionMutations : partitionMap.values()) {
          groupedMutations.add(partitionMutations);
        }
      }
    }

    return groupedMutations;
  }

  // 检查是否可以全部组合在一起
  public boolean canBeGroupedAltogether(List<Mutation> mutations) throws ExecutionException {
    if (mutations.isEmpty()) {
      return true;
    }

    // 检查是否所有操作都在同一个表和分区
    String firstNamespace = mutations.get(0).forNamespace().orElse("");
    String firstTable = mutations.get(0).forTable().orElse("");
    Key firstPartitionKey = mutations.get(0).getPartitionKey();

    for (Mutation mutation : mutations) {
      if (!mutation.forNamespace().orElse("").equals(firstNamespace) ||
          !mutation.forTable().orElse("").equals(firstTable) ||
          !mutation.getPartitionKey().equals(firstPartitionKey)) {
        return false;
      }
    }

    return true;
  }
}
```

### ParallelExecutor
并行执行器，用于并行执行事务操作。

```java
@ThreadSafe
public class ParallelExecutor {
  private final ExecutorService executorService;
  private final int parallelExecutorCount;

  // 并行执行准备操作
  public void prepareRecords(List<ParallelExecutorTask> tasks, String txId) 
      throws ExecutionException {
    executeTasks("prepareRecords", tasks, txId);
  }

  // 并行执行验证操作
  public void validateRecords(List<ParallelExecutorTask> tasks, String txId) 
      throws ExecutionException {
    executeTasks("validateRecords", tasks, txId);
  }

  // 并行执行提交操作
  public void commitRecords(List<ParallelExecutorTask> tasks, String txId) {
    try {
      executeTasks("commitRecords", tasks, txId);
    } catch (ExecutionException e) {
      // 提交阶段的异常被忽略
      logger.warn("Committing records failed. Transaction ID: {}", txId, e);
    }
  }

  // 并行执行回滚操作
  public void rollbackRecords(List<ParallelExecutorTask> tasks, String txId) {
    try {
      executeTasks("rollbackRecords", tasks, txId);
    } catch (ExecutionException e) {
      // 回滚阶段的异常被忽略
      logger.warn("Rolling back records failed. Transaction ID: {}", txId, e);
    }
  }

  // 执行任务列表
  private void executeTasks(String operationType, List<ParallelExecutorTask> tasks, String txId)
      throws ExecutionException {
    if (tasks.isEmpty()) {
      return;
    }

    List<Future<Void>> futures = new ArrayList<>(tasks.size());
    
    // 提交任务到线程池
    for (ParallelExecutorTask task : tasks) {
      futures.add(executorService.submit(() -> {
        task.run();
        return null;
      }));
    }

    // 等待所有任务完成
    List<Exception> exceptions = new ArrayList<>();
    for (int i = 0; i < futures.size(); i++) {
      try {
        futures.get(i).get();
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        exceptions.add(new ExecutionException("Task interrupted", e));
      } catch (java.util.concurrent.ExecutionException e) {
        exceptions.add(new ExecutionException("Task failed", e.getCause()));
      }
    }

    // 如果有异常，抛出第一个
    if (!exceptions.isEmpty()) {
      throw exceptions.get(0);
    }
  }

  // 并行执行任务接口
  @FunctionalInterface
  public interface ParallelExecutorTask {
    void run() throws ExecutionException;
  }
}
```

## 关键机制分析

### 1. 两阶段提交协议实现
- **准备阶段**: 将写操作转换为PREPARED/DELETED状态的记录，保存前镜像
- **验证阶段**: 仅在SERIALIZABLE隔离级别下执行，检查反依赖和数据修改
- **提交阶段**: 将状态记录更新为COMMITTED，清理前镜像数据

### 2. 一阶段提交优化
- 在特定条件下(无验证需求、有写操作、可全部分组)使用一阶段提交
- 减少网络往返和存储操作，提高性能
- 通过canOnePhaseCommit方法判断是否可以使用

### 3. 并行执行优化
- 使用MutationsGrouper按表和分区键分组操作
- 通过ParallelExecutor并行执行不同分组的操作
- 提高事务处理的吞吐量

### 4. 异常处理机制
- 准备阶段异常：中止状态并回滚记录
- 验证阶段异常：中止状态并回滚记录(如果有写操作)
- 提交阶段异常：忽略，由懒恢复处理

### 5. 条件更新保证原子性
- 准备阶段：检查记录状态并设置条件
- 提交阶段：验证PREPARED/DELETED状态
- 回滚阶段：验证事务ID和状态

### 6. 协调器状态管理
- 状态记录持久化事务状态
- 处理提交冲突和未知状态
- 支持懒恢复机制

### 7. 隐式预读优化
- 在准备阶段前自动读取需要的记录
- 避免条件操作的额外读取
- 提高事务处理的效率

## 总结

ScalarDB的两阶段提交流程通过精心设计的准备、验证和提交阶段，实现了分布式事务的ACID特性。一阶段提交优化、并行执行、条件更新等机制提高了性能，而完善的异常处理和协调器状态管理保证了可靠性。整个实现既遵循了两阶段提交协议的标准，又针对实际场景进行了优化，是分布式事务处理的优秀实践。