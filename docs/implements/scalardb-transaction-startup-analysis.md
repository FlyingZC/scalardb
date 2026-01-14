# ScalarDB事务启动流程分析

## 使用代码
```java
// ScalarDB 在启动事务时使用如下 api
DistributedTransactionManager manager = new ConsensusCommitManager(storage, admin, config);
DistributedTransaction transaction = manager.begin();
```

## 总体流程
```km
事务启动流程
    生成事务ID (UUID.randomUUID().toString())
    检查是否启用组提交 (Group Commit)
        如果启用: 通过 groupCommitter.reserve(txId) 调整事务ID
    创建快照对象 (Snapshot)
        初始化读集合 (readSet)
        初始化写集合 (writeSet)
        初始化删除集合 (deleteSet)
        初始化Get操作集合 (getSet)
        初始化Scan操作集合 (scanSet)
        初始化扫描器集合 (scannerSet)
    创建事务上下文 (TransactionContext)
        设置事务ID、快照、隔离级别
        设置只读标志和单操作标志
    创建 ConsensusCommit 事务实例
        注入事务上下文、CRUD处理器、提交处理器
        注入操作检查器和组提交器(如果启用)
    如果是只读事务: 包装为 ReadOnlyDistributedTransaction
    设置默认命名空间和表名(如果配置了)
    返回事务实例
```

### 调用链路
```
ConsensusCommitManager.begin()
  ├── UUID.randomUUID().toString() // 生成事务ID
  ├── groupCommitter.reserve(txId) // 组提交ID预留(可选)
  ├── new Snapshot() // 创建事务快照
  ├── new TransactionContext() // 创建事务上下文
  ├── new ConsensusCommit() // 创建事务实例
  ├── new ReadOnlyDistributedTransaction() // 只读包装(可选)
  └── transaction.withNamespace()/withTable() // 设置默认命名空间和表
```

## 相关类详细解释

### ConsensusCommitManager
事务管理器的主要实现类，负责创建和管理分布式事务。

```java
@ThreadSafe
public class ConsensusCommitManager extends AbstractDistributedTransactionManager {
  // 分布式存储接口
  private final DistributedStorage storage;
  // 存储管理接口
  private final DistributedStorageAdmin admin;
  // 事务表元数据管理器
  private final TransactionTableMetadataManager tableMetadataManager;
  // 事务协调器
  private final Coordinator coordinator;
  // 并行执行器
  private final ParallelExecutor parallelExecutor;
  // 恢复执行器
  private final RecoveryExecutor recoveryExecutor;
  // CRUD处理器
  private final CrudHandler crud;
  // 提交处理器
  protected final CommitHandler commit;
  // 隔离级别
  private final Isolation isolation;
  // 操作检查器
  private final ConsensusCommitOperationChecker operationChecker;
  // 组提交器(可选)
  @Nullable private final CoordinatorGroupCommitter groupCommitter;

  // 启动一个新事务
  public DistributedTransaction begin() {
    String txId = UUID.randomUUID().toString();
    return begin(txId);
  }

  // 使用指定ID启动事务
  public DistributedTransaction begin(String txId) {
    return begin(txId, isolation, false, false);
  }

  // 启动只读事务
  public DistributedTransaction beginReadOnly() {
    String txId = UUID.randomUUID().toString();
    return beginReadOnly(txId);
  }

  // 内部事务启动方法
  DistributedTransaction begin(String txId, Isolation isolation, boolean readOnly, boolean oneOperation) {
    // 检查参数有效性
    checkArgument(!Strings.isNullOrEmpty(txId));
    checkNotNull(isolation);
    
    // 如果启用组提交且非只读，预留事务ID
    if (!readOnly && isGroupCommitEnabled()) {
      assert groupCommitter != null;
      txId = groupCommitter.reserve(txId);
    }
    
    // 创建快照对象
    Snapshot snapshot = new Snapshot(txId, isolation, tableMetadataManager, parallelExecutor);
    
    // 创建事务上下文
    TransactionContext context = new TransactionContext(txId, snapshot, isolation, readOnly, oneOperation);
    
    // 创建事务实例
    DistributedTransaction transaction = new ConsensusCommit(context, crud, commit, operationChecker, groupCommitter);
    
    // 如果是只读事务，包装为只读事务
    if (readOnly) {
      transaction = new ReadOnlyDistributedTransaction(transaction);
    }
    
    // 设置默认命名空间和表名
    getNamespace().ifPresent(transaction::withNamespace);
    getTable().ifPresent(transaction::withTable);
    
    return transaction;
  }
}
```

### TransactionContext
事务上下文类，保存事务运行时的状态信息。

```java
public class TransactionContext {
  // 事务ID
  public final String transactionId;
  
  // 事务快照
  public final Snapshot snapshot;
  
  // 隔离级别
  public final Isolation isolation;
  
  // 是否为只读事务
  public final boolean readOnly;
  
  // 是否为单操作模式(直接通过DistributedTransactionManager执行CRUD操作)
  public final boolean oneOperation;
  
  // 事务中打开的扫描器列表
  public final List<ConsensusCommitScanner> scanners = new ArrayList<>();
  
  // 事务中执行的恢复操作结果列表
  public final List<RecoveryExecutor.Result> recoveryResults = new ArrayList<>();

  // 判断是否需要快照读取
  public boolean isSnapshotReadRequired() {
    return isolation != Isolation.READ_COMMITTED;
  }

  // 判断是否需要验证
  public boolean isValidationRequired() {
    return isolation == Isolation.SERIALIZABLE;
  }

  // 检查所有扫描器是否已关闭
  public boolean areAllScannersClosed() {
    return scanners.stream().allMatch(ConsensusCommitScanner::isClosed);
  }

  // 关闭所有扫描器
  public void closeScanners() throws CrudException {
    for (ConsensusCommitScanner scanner : scanners) {
      if (!scanner.isClosed()) {
        scanner.close();
      }
    }
  }
}
```

### Snapshot
事务快照类，维护事务执行过程中的读写操作记录。

```java
@NotThreadSafe
public class Snapshot {
  private final String id; // 事务ID
  private final Isolation isolation; // 隔离级别
  private final TransactionTableMetadataManager tableMetadataManager; // 表元数据管理器
  private final ParallelExecutor parallelExecutor; // 并行执行器

  // 读集合: 存储事务中读取的记录信息，用作写操作的前版本
  private final ConcurrentMap<Key, Optional<TransactionResult>> readSet;

  // Get集合: 存储Get操作获取的记录信息，用于验证和快照读取
  private final ConcurrentMap<Get, Optional<TransactionResult>> getSet;

  // Scan集合: 存储Scan操作获取的记录信息，用于验证和快照读取
  private final Map<Scan, LinkedHashMap<Key, TransactionResult>> scanSet;

  // 扫描器集合: 存储未完全扫描的扫描器信息，用于验证
  private final List<ScannerInfo> scannerSet;

  // 写集合: 存储事务中的写操作
  private final Map<Key, Put> writeSet;

  // 删除集合: 存储事务中的删除操作
  private final Map<Key, Delete> deleteSet;

  // 构造函数
  public Snapshot(String id, Isolation isolation, TransactionTableMetadataManager tableMetadataManager, ParallelExecutor parallelExecutor) {
    this.id = id;
    this.isolation = isolation;
    this.tableMetadataManager = tableMetadataManager;
    this.parallelExecutor = parallelExecutor;
    
    // 初始化各种集合
    readSet = new ConcurrentHashMap<>();
    getSet = new ConcurrentHashMap<>();
    scanSet = new HashMap<>();
    writeSet = new HashMap<>();
    deleteSet = new HashMap<>();
    scannerSet = new ArrayList<>();
  }

  // 将记录加入读集合
  public void putIntoReadSet(Key key, Optional<TransactionResult> result) {
    readSet.put(key, result);
  }

  // 将记录加入写集合
  public void putIntoWriteSet(Key key, Put put) {
    if (deleteSet.containsKey(key)) {
      throw new IllegalArgumentException(CoreError.CONSENSUS_COMMIT_WRITING_ALREADY_DELETED_DATA_NOT_ALLOWED.buildMessage());
    }
    if (writeSet.containsKey(key)) {
      // 合并写集合中的已有Put和新Put
      Put originalPut = writeSet.get(key);
      PutBuilder.BuildableFromExisting putBuilder = Put.newBuilder(originalPut);
      for (Column<?> value : put.getColumns().values()) {
        putBuilder = putBuilder.value(value);
      }
      // 处理隐式预读标志
      if (isImplicitPreReadEnabled(put) && !isInsertModeEnabled(originalPut)) {
        putBuilder = putBuilder.enableImplicitPreRead();
      }
      writeSet.put(key, putBuilder.build());
    } else {
      writeSet.put(key, put);
    }
  }

  // 将记录加入删除集合
  public void putIntoDeleteSet(Key key, Delete delete) {
    Put put = writeSet.get(key);
    if (put != null) {
      if (isInsertModeEnabled(put)) {
        throw new IllegalArgumentException(CoreError.CONSENSUS_COMMIT_DELETING_ALREADY_INSERTED_DATA_NOT_ALLOWED.buildMessage());
      }
      writeSet.remove(key);
    }
    deleteSet.put(key, delete);
  }

  // 检查是否有写或删除操作
  public boolean hasWritesOrDeletes() {
    return !writeSet.isEmpty() || !deleteSet.isEmpty();
  }

  // 检查是否有读操作
  public boolean hasReads() {
    return !getSet.isEmpty() || !scanSet.isEmpty() || !scannerSet.isEmpty();
  }
}
```

### ConsensusCommit
基于共识的事务实现类，实现了DistributedTransaction接口。

```java
@NotThreadSafe
public class ConsensusCommit extends AbstractDistributedTransaction {
  private static final Logger logger = LoggerFactory.getLogger(ConsensusCommit.class);
  
  // 事务上下文
  private final TransactionContext context;
  // CRUD处理器
  private final CrudHandler crud;
  // 提交处理器
  private final CommitHandler commit;
  // 操作检查器
  private final ConsensusCommitOperationChecker operationChecker;
  // 组提交器(可选)
  @Nullable private final CoordinatorGroupCommitter groupCommitter;

  // 构造函数
  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public ConsensusCommit(
      TransactionContext context,
      CrudHandler crud,
      CommitHandler commit,
      ConsensusCommitOperationChecker operationChecker,
      @Nullable CoordinatorGroupCommitter groupCommitter) {
    this.context = checkNotNull(context);
    this.crud = checkNotNull(crud);
    this.commit = checkNotNull(commit);
    this.operationChecker = operationChecker;
    this.groupCommitter = groupCommitter;
  }

  // 获取事务ID
  @Override
  public String getId() {
    return context.transactionId;
  }

  // 提交事务
  @Override
  public void commit() throws CommitException, UnknownTransactionStatusException {
    // 检查扫描器是否全部关闭
    if (!context.areAllScannersClosed()) {
      throw new IllegalStateException(CoreError.CONSENSUS_COMMIT_SCANNER_NOT_CLOSED.buildMessage());
    }

    // 执行隐式预读
    try {
      crud.readIfImplicitPreReadEnabled(context);
    } catch (CrudConflictException e) {
      throw new CommitConflictException(CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHILE_IMPLICIT_PRE_READ.buildMessage(e.getMessage()), e, getId());
    } catch (CrudException e) {
      throw new CommitException(CoreError.CONSENSUS_COMMIT_EXECUTING_IMPLICIT_PRE_READ_FAILED.buildMessage(e.getMessage()), e, getId());
    }

    // 等待恢复完成(如果需要)
    try {
      crud.waitForRecoveryCompletionIfNecessary(context);
    } catch (CrudConflictException e) {
      throw new CommitConflictException(e.getMessage(), e, getId());
    } catch (CrudException e) {
      throw new CommitException(e.getMessage(), e, getId());
    }

    // 提交事务
    commit.commit(context);
  }

  // 回滚事务
  @Override
  public void rollback() {
    try {
      context.closeScanners();
    } catch (CrudException e) {
      logger.warn("Failed to close the scanner. Transaction ID: {}", getId(), e);
    }

    // 如果是组提交事务，从事务组中移除
    if (groupCommitter != null && !context.readOnly) {
      groupCommitter.remove(getId());
    }
  }
}
```

## 关键机制分析

### 1. 事务ID生成与组提交
- 每个事务开始时生成一个UUID作为事务ID
- 如果启用组提交功能，会通过`groupCommitter.reserve(txId)`调整事务ID，以便将多个事务组合在一起提交

### 2. 快照初始化
- 快照(Snapshot)是事务执行过程中的核心数据结构
- 初始化时会创建多个集合来跟踪不同类型的操作:
  - readSet: 存储读操作的记录
  - writeSet: 存储写操作的记录
  - deleteSet: 存储删除操作的记录
  - getSet: 存储Get操作的结果
  - scanSet: 存储Scan操作的结果
  - scannerSet: 存储未完全扫描的扫描器

### 3. 事务上下文
- TransactionContext保存事务的元数据和运行时状态
- 包含事务ID、隔离级别、是否只读、是否单操作模式等信息
- 提供检查方法判断是否需要快照读取和验证

### 4. 只读事务优化
- 对于只读事务，会包装为ReadOnlyDistributedTransaction
- 只读事务不需要执行两阶段提交，优化了性能

### 5. 默认命名空间和表名
- 可以在事务管理器级别设置默认的命名空间和表名
- 新创建的事务会自动继承这些默认值

## 总结

ScalarDB的事务启动流程精心设计了多个组件协同工作，确保了分布式事务的正确性和性能。通过快照机制跟踪事务的读写操作，通过组提交优化性能，通过只读事务优化查询场景，为后续的事务执行、提交和恢复奠定了坚实的基础。