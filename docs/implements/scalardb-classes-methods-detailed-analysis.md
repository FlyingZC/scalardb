# ScalarDB 分布式事务类和方法详细分析

## 目录
1. [核心管理类分析](#1-核心管理类分析)
2. [事务上下文和快照类](#2-事务上下文和快照类)
3. [协调器和状态管理类](#3-协调器和状态管理类)
4. [提交和恢复处理类](#4-提交和恢复处理类)
5. [并行执行和工具类](#5-并行执行和工具类)
6. [变更组合器类族](#6-变更组合器类族)
7. [验证和检查类](#7-验证和检查类)
8. [异常处理类](#8-异常处理类)
9. [配置和工厂类](#9-配置和工厂类)
10. [工具和辅助类](#10-工具和辅助类)

---

## 1. 核心管理类分析

### 1.1 ConsensusCommitManager 类

**职责**: 分布式事务管理器的核心实现，负责事务的生命周期管理

#### 1.1.1 类结构和依赖

```java
@ThreadSafe
public class ConsensusCommitManager extends AbstractDistributedTransactionManager {
    // 核心依赖组件
    private final DistributedStorage storage;                    // 存储层
    private final DistributedStorageAdmin admin;                  // 存储管理
    private final TransactionTableMetadataManager tableMetadataManager; // 元数据管理
    private final Coordinator coordinator;                        // 协调器
    private final ParallelExecutor parallelExecutor;              // 并行执行器
    private final RecoveryExecutor recoveryExecutor;              // 恢复执行器
    private final CrudHandler crud;                              // CRUD处理器
    protected final CommitHandler commit;                        // 提交处理器
    private final Isolation isolation;                           // 隔离级别
    private final ConsensusCommitOperationChecker operationChecker; // 操作检查器
    @Nullable private final CoordinatorGroupCommitter groupCommitter; // 组提交器
}
```

#### 1.1.2 构造函数详细分析

```java
@Inject
public ConsensusCommitManager(
    DistributedStorage storage, 
    DistributedStorageAdmin admin, 
    DatabaseConfig databaseConfig) {
    
    super(databaseConfig);
    this.storage = storage;
    this.admin = admin;
    
    // 创建配置对象
    ConsensusCommitConfig config = new ConsensusCommitConfig(databaseConfig);
    
    // 初始化协调器
    coordinator = new Coordinator(storage, config);
    
    // 初始化并行执行器
    parallelExecutor = new ParallelExecutor(config);
    
    // 初始化表元数据管理器
    tableMetadataManager = new TransactionTableMetadataManager(
        admin, databaseConfig.getMetadataCacheExpirationTimeSecs());
    
    // 初始化恢复处理器
    RecoveryHandler recovery = new RecoveryHandler(storage, coordinator, tableMetadataManager);
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager);
    
    // 初始化组提交器（可选）
    groupCommitter = CoordinatorGroupCommitter.from(config).orElse(null);
    
    // 初始化CRUD处理器
    crud = new CrudHandler(
        storage,
        recoveryExecutor,
        tableMetadataManager,
        config.isIncludeMetadataEnabled(),
        parallelExecutor);
    
    // 初始化存储信息提供器
    StorageInfoProvider storageInfoProvider = new StorageInfoProvider(admin);
    
    // 创建提交处理器
    commit = createCommitHandler(config, storageInfoProvider);
    
    // 设置隔离级别
    isolation = config.getIsolation();
    
    // 初始化操作检查器
    VirtualTableInfoManager virtualTableInfoManager = 
        new VirtualTableInfoManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs());
    operationChecker = new ConsensusCommitOperationChecker(
        tableMetadataManager,
        virtualTableInfoManager,
        storageInfoProvider,
        config.isIncludeMetadataEnabled());
}
```

**设计要点**:
- 使用依赖注入模式，便于测试和扩展
- 组件间职责清晰，低耦合高内聚
- 配置驱动的设计，支持灵活配置

#### 1.1.3 事务开始方法详解

```java
@VisibleForTesting
DistributedTransaction begin(
    String txId, Isolation isolation, boolean readOnly, boolean oneOperation) {
    
    // 1. 参数校验
    checkArgument(!Strings.isNullOrEmpty(txId));
    checkNotNull(isolation);
    
    // 2. 组提交处理
    if (!readOnly && isGroupCommitEnabled()) {
        assert groupCommitter != null;
        txId = groupCommitter.reserve(txId);  // 预留组提交ID
    }
    
    // 3. 隔离级别一致性检查
    if (!this.isolation.equals(isolation)) {
        logger.warn(
            "Setting different isolation level from the one in DatabaseConfig might cause unexpected anomalies");
    }
    
    // 4. 创建快照对象
    Snapshot snapshot = new Snapshot(txId, isolation, tableMetadataManager, parallelExecutor);
    
    // 5. 创建事务上下文
    TransactionContext context = 
        new TransactionContext(txId, snapshot, isolation, readOnly, oneOperation);
    
    // 6. 创建事务对象
    DistributedTransaction transaction = 
        new ConsensusCommit(context, crud, commit, operationChecker, groupCommitter);
    
    // 7. 只读事务包装
    if (readOnly) {
        transaction = new ReadOnlyDistributedTransaction(transaction);
    }
    
    // 8. 设置默认命名空间和表
    getNamespace().ifPresent(transaction::withNamespace);
    getTable().ifPresent(transaction::withTable);
    
    return transaction;
}
```

**关键特性**:
- 支持组提交优化
- 隔离级别验证
- 只读事务特殊处理
- 默认命名空间和表设置

#### 1.1.4 单操作事务方法

```java
private DistributedTransaction beginOneOperation(boolean readOnly) {
    String txId = UUID.randomUUID().toString();
    return begin(txId, isolation, readOnly, true);  // oneOperation=true
}

@Override
public Optional<Result> get(Get get) throws CrudException, UnknownTransactionStatusException {
    return executeTransaction(t -> t.get(copyAndSetTargetToIfNot(get)), true);
}

@Override
public Scanner getScanner(Scan scan) throws CrudException {
    DistributedTransaction transaction = beginOneOperation(true);  // 只读单操作
    
    TransactionCrudOperable.Scanner scanner;
    try {
        scanner = transaction.getScanner(copyAndSetTargetToIfNot(scan));
    } catch (CrudException e) {
        rollbackTransaction(transaction);  // 异常时回滚
        throw e;
    }
    
    // 返回包装的扫描器，确保资源清理
    return new AbstractTransactionManagerCrudOperableScanner() {
        private final AtomicBoolean closed = new AtomicBoolean();
        
        @Override
        public Optional<Result> one() throws CrudException {
            try {
                return scanner.one();
            } catch (CrudException e) {
                closed.set(true);
                try {
                    scanner.close();
                } catch (CrudException ex) {
                    e.addSuppressed(ex);
                }
                rollbackTransaction(transaction);
                throw e;
            }
        }
        
        @Override
        public void close() throws CrudException {
            if (closed.compareAndSet(false, true)) {
                try {
                    scanner.close();
                } finally {
                    commitTransaction(transaction);  // 正常关闭时提交
                }
            }
        }
    };
}
```

**设计优势**:
- 自动资源管理
- 异常安全保证
- 简化单操作事务的使用

### 1.2 ConsensusCommit 类

**职责**: 具体的事务实现，处理事务的CRUD操作和提交/回滚

#### 1.2.1 类结构

```java
@NotThreadSafe  // 非线程安全，单线程使用
public class ConsensusCommit extends AbstractDistributedTransaction {
    private final TransactionContext context;                    // 事务上下文
    private final CrudHandler crud;                              // CRUD处理器
    private final CommitHandler commit;                          // 提交处理器
    private final ConsensusCommitOperationChecker operationChecker; // 操作检查器
    @Nullable private final CoordinatorGroupCommitter groupCommitter; // 组提交器
}
```

#### 1.2.2 Get操作实现

```java
@Override
public Optional<Result> get(Get get) throws CrudException {
    // 1. 复制并设置目标
    get = copyAndSetTargetToIfNot(get);
    
    // 2. 操作检查
    try {
        operationChecker.check(get, context);
    } catch (ExecutionException e) {
        throw new CrudException(e.getMessage(), e, getId());
    }
    
    // 3. 委托给CRUD处理器
    return crud.get(get, context);
}
```

#### 1.2.3 Scan操作实现

```java
@Override
public List<Result> scan(Scan scan) throws CrudException {
    // 1. 复制并设置目标
    scan = copyAndSetTargetToIfNot(scan);
    
    // 2. 操作检查
    try {
        operationChecker.check(scan, context);
    } catch (ExecutionException e) {
        throw new CrudException(e.getMessage(), e, getId());
    }
    
    // 3. 委托给CRUD处理器
    return crud.scan(scan, context);
}

@Override
public Scanner getScanner(Scan scan) throws CrudException {
    // 1. 复制并设置目标
    scan = copyAndSetTargetToIfNot(scan);
    
    // 2. 操作检查
    try {
        operationChecker.check(scan, context);
    } catch (ExecutionException e) {
        throw new CrudException(e.getMessage(), e, getId());
    }
    
    // 3. 委托给CRUD处理器
    return crud.getScanner(scan, context);
}
```

#### 1.2.4 Put操作实现

```java
@Override
public void put(Put put) throws CrudException {
    // 1. 复制并设置目标
    put = copyAndSetTargetToIfNot(put);
    
    // 2. 变更检查
    checkMutation(put);
    
    // 3. 委托给CRUD处理器
    crud.put(put, context);
}

private void checkMutation(Mutation mutation) throws CrudException {
    try {
        operationChecker.check(mutation);
    } catch (ExecutionException e) {
        throw new CrudException(e.getMessage(), e, getId());
    }
}
```

#### 1.2.5 Delete操作实现

```java
@Override
public void delete(Delete delete) throws CrudException {
    // 1. 复制并设置目标
    delete = copyAndSetTargetToIfNot(delete);
    
    // 2. 变更检查
    checkMutation(delete);
    
    // 3. 委托给CRUD处理器
    crud.delete(delete, context);
}
```

#### 1.2.6 Insert操作实现

```java
@Override
public void insert(Insert insert) throws CrudException {
    // 1. 复制并设置目标
    insert = copyAndSetTargetToIfNot(insert);
    
    // 2. 转换为Put操作
    Put put = ConsensusCommitUtils.createPutForInsert(insert);
    
    // 3. 变更检查
    checkMutation(put);
    
    // 4. 委托给CRUD处理器
    crud.put(put, context);
}
```

#### 1.2.7 Update操作实现

```java
@Override
public void update(Update update) throws CrudException {
    // 1. 复制并设置目标
    update = copyAndSetTargetToIfNot(update);
    
    // 2. Update操作检查
    ScalarDbUtils.checkUpdate(update);
    
    // 3. 转换为Put操作
    Put put = ConsensusCommitUtils.createPutForUpdate(update);
    
    // 4. 变更检查
    checkMutation(put);
    
    // 5. 执行更新
    try {
        crud.put(put, context);
    } catch (UnsatisfiedConditionException e) {
        // 6. 条件不满足时的处理
        if (update.getCondition().isPresent()) {
            throw new UnsatisfiedConditionException(
                ConsensusCommitUtils.convertUnsatisfiedConditionExceptionMessageForUpdate(
                    e, update.getCondition().get()),
                getId());
        }
        
        // 如果没有条件，记录不存在时不做任何操作
    }
}
```

#### 1.2.8 提交操作实现

```java
@Override
public void commit() throws CommitException, UnknownTransactionStatusException {
    // 1. 检查扫描器是否全部关闭
    if (!context.areAllScannersClosed()) {
        throw new IllegalStateException(CoreError.CONSENSUS_COMMIT_SCANNER_NOT_CLOSED.buildMessage());
    }
    
    // 2. 执行隐式预读
    try {
        crud.readIfImplicitPreReadEnabled(context);
    } catch (CrudConflictException e) {
        throw new CommitConflictException(
            CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHILE_IMPLICIT_PRE_READ.buildMessage(
                e.getMessage()),
            e,
            getId());
    } catch (CrudException e) {
        throw new CommitException(
            CoreError.CONSENSUS_COMMIT_EXECUTING_IMPLICIT_PRE_READ_FAILED.buildMessage(
                e.getMessage()),
            e,
            getId());
    }
    
    // 3. 等待恢复完成
    try {
        crud.waitForRecoveryCompletionIfNecessary(context);
    } catch (CrudConflictException e) {
        throw new CommitConflictException(e.getMessage(), e, getId());
    } catch (CrudException e) {
        throw new CommitException(e.getMessage(), e, getId());
    }
    
    // 4. 执行提交
    commit.commit(context);
}
```

#### 1.2.9 回滚操作实现

```java
@Override
public void rollback() {
    // 1. 关闭扫描器
    try {
        context.closeScanners();
    } catch (CrudException e) {
        logger.warn("Failed to close the scanner. Transaction ID: {}", getId(), e);
    }
    
    // 2. 从组提交器中移除
    if (groupCommitter != null && !context.readOnly) {
        groupCommitter.remove(getId());
    }
}
```

---

## 2. 事务上下文和快照类

### 2.1 TransactionContext 类

**职责**: 维护事务的上下文信息和状态

#### 2.1.1 类结构

```java
public class TransactionContext {
    // 事务唯一标识
    public final String transactionId;
    
    // 事务快照，包含所有读写操作
    public final Snapshot snapshot;
    
    // 隔离级别
    public final Isolation isolation;
    
    // 是否为只读事务
    public final boolean readOnly;
    
    // 是否为单操作模式
    public final boolean oneOperation;
    
    // 事务中打开的扫描器列表
    public final List<ConsensusCommitScanner> scanners = new ArrayList<>();
    
    // 恢复操作结果列表
    public final List<RecoveryExecutor.Result> recoveryResults = new ArrayList<>();
}
```

#### 2.1.2 关键方法

```java
// 判断是否需要快照读取
public boolean isSnapshotReadRequired() {
    return isolation != Isolation.READ_COMMITTED;
}

// 判断是否需要验证
public boolean isValidationRequired() {
    return isolation == Isolation.SERIALIZABLE;
}

// 检查所有扫描器是否关闭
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
```

### 2.2 Snapshot 类

**职责**: 管理事务的读写集合，实现快照隔离

#### 2.2.1 类结构

```java
@NotThreadSafe
public class Snapshot {
    private final String id;
    private final Isolation isolation;
    private final TransactionTableMetadataManager tableMetadataManager;
    private final ParallelExecutor parallelExecutor;
    
    // 读集合 - 存储读取的记录信息
    private final ConcurrentMap<Key, Optional<TransactionResult>> readSet;
    
    // Get集合 - 存储Get操作的结果
    private final ConcurrentMap<Get, Optional<TransactionResult>> getSet;
    
    // Scan集合 - 存储Scan操作的结果
    private final Map<Scan, LinkedHashMap<Key, TransactionResult>> scanSet;
    
    // 扫描器集合 - 存储未完全扫描的扫描器
    private final List<ScannerInfo> scannerSet;
    
    // 写集合 - 存储写操作
    private final Map<Key, Put> writeSet;
    
    // 删除集合 - 存储删除操作
    private final Map<Key, Delete> deleteSet;
}
```

#### 2.2.2 Get操作处理

```java
public Optional<TransactionResult> getResult(Get get) throws ExecutionException {
    // 1. 检查Get集合
    if (getSet.containsKey(get)) {
        return getSet.get(get);
    }
    
    // 2. 如果是索引查询，无法直接获取Key
    if (ScalarDbUtils.isSecondaryIndexSpecified(get, getTableMetadata(get))) {
        return Optional.empty();
    }
    
    // 3. 从读集合获取
    Key key = new Key(get);
    return readSet.get(key);
}

public void put(Get get, Optional<TransactionResult> result) {
    getSet.put(get, result);
    
    // 如果不是索引查询，同时更新读集合
    if (!ScalarDbUtils.isSecondaryIndexSpecified(get, getTableMetadata(get))) {
        Key key = new Key(get);
        readSet.put(key, result);
    }
}
```

#### 2.2.3 Scan操作处理

```java
public LinkedHashMap<Key, TransactionResult> get(Scan scan) {
    return scanSet.getOrDefault(scan, new LinkedHashMap<>());
}

public void put(Scan scan, LinkedHashMap<Key, TransactionResult> results) {
    scanSet.put(scan, results);
    
    // 更新读集合
    for (Map.Entry<Key, TransactionResult> entry : results.entrySet()) {
        readSet.put(entry.getKey(), Optional.of(entry.getValue()));
    }
}
```

#### 2.2.4 写操作处理

```java
public void putIntoWriteSet(Key key, Put put) {
    writeSet.put(key, put);
}

public void putIntoDeleteSet(Key key, Delete delete) {
    deleteSet.put(key, delete);
}
```

#### 2.2.5 状态检查方法

```java
// 判断是否有写或删除操作
public boolean hasWritesOrDeletes() {
    return !writeSet.isEmpty() || !deleteSet.isEmpty();
}

// 判断是否有读操作
public boolean hasReads() {
    return !readSet.isEmpty() || !getSet.isEmpty() || !scanSet.isEmpty();
}

// 判断Get集合中是否包含指定操作
public boolean containsKeyInGetSet(Get get) {
    return getSet.containsKey(get);
}

// 判断读集合中是否包含指定Key
public boolean containsKeyInReadSet(Key key) {
    return readSet.containsKey(key);
}
```

#### 2.2.6 串行化验证

```java
public void toSerializable(DistributedStorage storage) throws ExecutionException {
    // 1. 验证Get操作结果
    for (Map.Entry<Get, Optional<TransactionResult>> entry : getSet.entrySet()) {
        Get get = entry.getKey();
        Optional<TransactionResult> originalResult = entry.getValue();
        TableMetadata metadata = getTableMetadata(get);
        
        if (ScalarDbUtils.isSecondaryIndexSpecified(get, metadata)) {
            validateGetWithIndexResult(storage, get, originalResult, metadata);
        } else {
            validateGetResult(storage, get, originalResult, metadata);
        }
    }
    
    // 2. 验证Scan操作结果
    for (Map.Entry<Scan, LinkedHashMap<Key, TransactionResult>> entry : scanSet.entrySet()) {
        Scan scan = entry.getKey();
        LinkedHashMap<Key, TransactionResult> originalResults = entry.getValue();
        boolean notFullyScannedScanner = scannerSet.stream()
            .anyMatch(s -> s.scan.equals(scan));
        
        validateScanResults(storage, scan, originalResults, notFullyScannedScanner);
    }
}
```

#### 2.2.7 变更组合器转换

```java
public void to(MutationComposer composer) throws ExecutionException {
    // 1. 处理写集合
    for (Map.Entry<Key, Put> entry : writeSet.entrySet()) {
        Key key = entry.getKey();
        Put put = entry.getValue();
        Optional<TransactionResult> result = readSet.get(key);
        composer.add(put, result.orElse(null));
    }
    
    // 2. 处理删除集合
    for (Map.Entry<Key, Delete> entry : deleteSet.entrySet()) {
        Key key = entry.getKey();
        Delete delete = entry.getValue();
        Optional<TransactionResult> result = readSet.get(key);
        composer.add(delete, result.orElse(null));
    }
}
```

#### 2.2.8 Key内部类

```java
@Immutable
public static final class Key implements Comparable<Key> {
    private final String namespace;
    private final String table;
    private final com.scalar.db.io.Key partitionKey;
    private final Optional<com.scalar.db.io.Key> clusteringKey;
    
    // 构造函数
    public Key(Get get) {
        this((Operation) get);
    }
    
    public Key(Put put) {
        this((Operation) put);
    }
    
    public Key(Delete delete) {
        this((Operation) delete);
    }
    
    public Key(Scan scan, Result result, TableMetadata tableMetadata) {
        this.namespace = scan.forNamespace().get();
        this.table = scan.forTable().get();
        this.partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata);
        this.clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata);
    }
    
    private Key(Operation operation) {
        namespace = operation.forNamespace().get();
        table = operation.forTable().get();
        partitionKey = operation.getPartitionKey();
        clusteringKey = operation.getClusteringKey();
    }
    
    // 实现Comparable接口
    @Override
    public int compareTo(Key o) {
        return ComparisonChain.start()
            .compare(this.namespace, o.namespace)
            .compare(this.table, o.table)
            .compare(this.partitionKey, o.partitionKey)
            .compare(
                this.clusteringKey.orElse(null),
                o.clusteringKey.orElse(null),
                Comparator.nullsFirst(Comparator.naturalOrder()))
            .result();
    }
    
    // equals和hashCode实现
    @Override
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (!(o instanceof Key)) {
            return false;
        }
        Key another = (Key) o;
        return this.namespace.equals(another.namespace)
            && this.table.equals(another.table)
            && this.partitionKey.equals(another.partitionKey)
            && this.clusteringKey.equals(another.clusteringKey);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(namespace, table, partitionKey, clusteringKey);
    }
}
```

---

## 3. 协调器和状态管理类

### 3.1 Coordinator 类

**职责**: 管理事务的全局状态，处理协调器表的读写操作

#### 3.1.1 类结构

```java
@ThreadSafe
public class Coordinator {
    // 协调器表常量
    public static final String NAMESPACE = "coordinator";
    public static final String TABLE = "state";
    public static final TableMetadata TABLE_METADATA = TableMetadata.newBuilder()
        .addColumn(Attribute.ID, DataType.TEXT)
        .addColumn(Attribute.CHILD_IDS, DataType.TEXT)
        .addColumn(Attribute.STATE, DataType.INT)
        .addColumn(Attribute.CREATED_AT, DataType.BIGINT)
        .addPartitionKey(Attribute.ID)
        .build();
    
    // 重试配置
    private static final int MAX_RETRY_COUNT = 5;
    private static final long SLEEP_BASE_MILLIS = 50;
    
    private final DistributedStorage storage;
    private final String coordinatorNamespace;
    private final CoordinatorGroupCommitKeyManipulator keyManipulator;
}
```

#### 3.1.2 状态获取方法

```java
public Optional<Coordinator.State> getState(String id) throws CoordinatorException {
    // 1. 检查是否为组提交的完整ID
    if (keyManipulator.isFullKey(id)) {
        return getStateForGroupCommit(id);
    }
    
    // 2. 普通状态获取
    return getStateInternal(id);
}

private Optional<Coordinator.State> getStateInternal(String id) throws CoordinatorException {
    Get get = createGetWith(id);
    return get(get, id);
}

private Optional<Coordinator.State> get(Get get, String id) throws CoordinatorException {
    int counter = 0;
    Exception exception = null;
    
    while (true) {
        try {
            Optional<Result> result = storage.get(get);
            if (result.isPresent()) {
                return Optional.of(new State(result.get()));
            } else {
                return Optional.empty();
            }
        } catch (Exception e) {
            if (exception == null) {
                exception = e;
            } else {
                exception.addSuppressed(e);
            }
            
            if (counter + 1 >= MAX_RETRY_COUNT) {
                throw new CoordinatorException("Can't get coordinator state", exception);
            }
            
            logger.warn("Can't get coordinator state. Retrying... Attempt: {}; Transaction ID: {}", 
                       counter, id, e);
            
            exponentialBackoff(counter++);
        }
    }
}

private void exponentialBackoff(int counter) {
    Uninterruptibles.sleepUninterruptibly(
        (long) Math.pow(2, counter) * SLEEP_BASE_MILLIS, TimeUnit.MILLISECONDS);
}
```

#### 3.1.3 组提交状态处理

```java
public Optional<Coordinator.State> getStateForGroupCommit(String fullId) throws CoordinatorException {
    // 1. 解析完整ID
    Keys<String, String, String> idForGroupCommit = keyManipulator.keysFromFullKey(fullId);
    String parentId = idForGroupCommit.parentKey;
    String childId = idForGroupCommit.childKey;
    
    // 2. 尝试用父ID查询（优化大多数情况）
    Optional<State> state = getStateByParentId(parentId);
    
    // 3. 检查是否包含目标子事务
    Optional<State> stateContainingTargetTxId = state.flatMap(s -> {
        if (s.getChildIds().contains(childId)) {
            return state;
        }
        return Optional.empty();
    });
    
    if (stateContainingTargetTxId.isPresent()) {
        return stateContainingTargetTxId;
    }
    
    // 4. 如果没找到，使用完整ID查询（延迟事务情况）
    return getStateByFullId(fullId);
}

public void putStateForGroupCommit(
    String parentId, 
    List<String> fullIds, 
    TransactionState transactionState, 
    long createdAt) throws CoordinatorException {
    
    if (keyManipulator.isFullKey(parentId)) {
        throw new AssertionError("This method is only for normal group commits");
    }
    
    // 构建子事务ID列表
    List<String> childIds = new ArrayList<>(fullIds.size());
    for (String fullId : fullIds) {
        Keys<String, String, String> keys = keyManipulator.keysFromFullKey(fullId);
        childIds.add(keys.childKey);
    }
    
    // 创建包含多个子事务的状态
    State state = new State(parentId, childIds, transactionState, createdAt);
    Put put = createPutWith(state);
    put(put, state.getId());
}
```

#### 3.1.4 懒恢复状态处理

```java
public void putStateForLazyRecoveryRollback(String id) throws CoordinatorException {
    if (keyManipulator.isFullKey(id)) {
        putStateForLazyRecoveryRollbackForGroupCommit(id);
        return;
    }
    
    putState(new Coordinator.State(id, TransactionState.ABORTED));
}

private void putStateForLazyRecoveryRollbackForGroupCommit(String id) throws CoordinatorException {
    Keys<String, String, String> keys = keyManipulator.keysFromFullKey(id);
    
    try {
        // 插入父ID记录，防止组提交冲突
        putStateForGroupCommit(
            keys.parentKey,
            Collections.emptyList(),
            TransactionState.ABORTED,
            System.currentTimeMillis());
    } catch (CoordinatorConflictException e) {
        // 处理冲突情况
        Optional<State> optState = getState(keys.parentKey);
        if (!optState.isPresent()) {
            throw new AssertionError();
        }
        State state = optState.get();
        if (state.getChildIds().contains(keys.childKey)) {
            if (state.getState() == TransactionState.ABORTED) {
                return; // 已经是中止状态
            } else {
                throw e; // 冲突
            }
        }
    }
    
    // 插入完整ID记录，明确标记为中止
    putState(new Coordinator.State(id, TransactionState.ABORTED));
}
```

#### 3.1.5 State内部类

```java
@ThreadSafe
public static class State {
    private static final List<String> EMPTY_CHILD_IDS = Collections.emptyList();
    private static final String CHILD_IDS_DELIMITER = ",";
    
    private final String id;
    private final TransactionState state;
    private final long createdAt;
    private final List<String> childIds;
    
    // 构造函数
    public State(Result result) throws CoordinatorException {
        checkNotMissingRequired(result);
        id = result.getText(Attribute.ID);
        state = TransactionState.getInstance(result.getInt(Attribute.STATE));
        createdAt = result.getBigInt(Attribute.CREATED_AT);
        String childIdsStr = result.getText(Attribute.CHILD_IDS);
        if (childIdsStr != null) {
            childIds = Splitter.on(CHILD_IDS_DELIMITER).omitEmptyStrings().splitToList(childIdsStr);
        } else {
            childIds = EMPTY_CHILD_IDS;
        }
    }
    
    public State(String id, TransactionState state) {
        this(id, state, System.currentTimeMillis());
    }
    
    public State(String id, List<String> childIds, TransactionState state) {
        this(id, childIds, state, System.currentTimeMillis());
    }
    
    State(String id, List<String> childIds, TransactionState state, long createdAt) {
        this.id = checkNotNull(id);
        for (String childId : childIds) {
            if (childId.contains(CHILD_IDS_DELIMITER)) {
                throw new IllegalArgumentException(
                    String.format(
                        "This child transaction ID itself contains the delimiter. ChildTransactionID: %s, Delimiter: %s",
                        childId, CHILD_IDS_DELIMITER));
            }
        }
        this.childIds = childIds;
        this.state = checkNotNull(state);
        this.createdAt = createdAt;
    }
    
    State(String id, TransactionState state, long createdAt) {
        this(id, EMPTY_CHILD_IDS, state, createdAt);
    }
    
    // Getter方法
    @Nonnull
    public String getId() {
        return id;
    }
    
    @Nonnull
    public TransactionState getState() {
        return state;
    }
    
    public long getCreatedAt() {
        return createdAt;
    }
    
    @SuppressFBWarnings("EI_EXPOSE_REP")
    @Nonnull
    public List<String> getChildIds() {
        return childIds;
    }
    
    // 子ID字符串处理
    @VisibleForTesting
    String getChildIdsAsString() {
        return Joiner.on(CHILD_IDS_DELIMITER).join(childIds);
    }
    
    // equals和hashCode（不包含createdAt）
    @Override
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (!(o instanceof State)) {
            return false;
        }
        State other = (State) o;
        return Objects.equals(id, other.id)
            && state == other.state
            && Objects.equals(childIds, other.childIds);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(id, state, childIds);
    }
    
    // 必需字段检查
    private void checkNotMissingRequired(Result result) throws CoordinatorException {
        if (result.isNull(Attribute.ID) || result.getText(Attribute.ID) == null) {
            throw new CoordinatorException("id is missing in the coordinator state");
        }
        if (result.isNull(Attribute.STATE) || result.getInt(Attribute.STATE) == 0) {
            throw new CoordinatorException("state is missing in the coordinator state");
        }
        if (result.isNull(Attribute.CREATED_AT) || result.getBigInt(Attribute.CREATED_AT) == 0) {
            throw new CoordinatorException("created_at is missing in the coordinator state");
        }
    }
}
```

---

## 4. 提交和恢复处理类

### 4.1 CommitHandler 类

**职责**: 处理事务的提交逻辑，包括准备、验证、提交等阶段

#### 4.1.1 类结构

```java
@ThreadSafe
public class CommitHandler {
    private final DistributedStorage storage;
    protected final Coordinator coordinator;
    private final TransactionTableMetadataManager tableMetadataManager;
    private final ParallelExecutor parallelExecutor;
    private final MutationsGrouper mutationsGrouper;
    protected final boolean coordinatorWriteOmissionOnReadOnlyEnabled;
    private final boolean onePhaseCommitEnabled;
    
    @LazyInit @Nullable private BeforePreparationHook beforePreparationHook;
}
```

#### 4.1.2 提交主流程

```java
public void commit(TransactionContext context) throws CommitException, UnknownTransactionStatusException {
    boolean hasWritesOrDeletesInSnapshot = !context.readOnly && context.snapshot.hasWritesOrDeletes();
    
    // 1. 执行准备前钩子
    Optional<Future<Void>> beforePreparationHookFuture = invokeBeforePreparationHook(context);
    
    // 2. 检查是否可以一阶段提交
    if (canOnePhaseCommit(context)) {
        try {
            onePhaseCommitRecords(context);
            return;
        } catch (Exception e) {
            safelyCallOnFailureBeforeCommit(context);
            throw e;
        }
    }
    
    // 3. 准备阶段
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
    
    // 4. 验证阶段（SERIALIZABLE隔离级别）
    if (context.snapshot.hasReads()) {
        try {
            validateRecords(context);
        } catch (ValidationException e) {
            safelyCallOnFailureBeforeCommit(context);
            
            // 如果事务没有写删除操作且启用协调器写省略，不需要中止状态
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
    
    // 5. 等待准备前钩子完成
    waitBeforePreparationHookFuture(context, beforePreparationHookFuture.orElse(null));
    
    // 6. 提交状态
    if (hasWritesOrDeletesInSnapshot || !coordinatorWriteOmissionOnReadOnlyEnabled) {
        commitState(context);
    }
    
    // 7. 提交记录
    if (hasWritesOrDeletesInSnapshot) {
        commitRecords(context);
    }
}
```

#### 4.1.3 一阶段提交检查

```java
@VisibleForTesting
boolean canOnePhaseCommit(TransactionContext context) throws CommitException {
    // 1. 检查是否启用一阶段提交
    if (!onePhaseCommitEnabled) {
        return false;
    }
    
    // 2. SERIALIZABLE隔离级别需要验证，不能一阶段提交
    if (context.isValidationRequired()) {
        return false;
    }
    
    // 3. 没有写删除操作不需要一阶段提交
    if (!context.snapshot.hasWritesOrDeletes()) {
        return false;
    }
    
    Collection<Map.Entry<Snapshot.Key, Delete>> deleteSetEntries = context.snapshot.getDeleteSet();
    
    // 4. 检查删除操作的记录是否存在
    for (Map.Entry<Snapshot.Key, Delete> entry : deleteSetEntries) {
        Delete delete = entry.getValue();
        Optional<TransactionResult> result = context.snapshot.getFromReadSet(new Snapshot.Key(delete));
        
        // 对于删除操作，如果没有在读集合中找到结果，无法进行一阶段提交
        if (!result.isPresent()) {
            return false;
        }
    }
    
    try {
        // 5. 检查是否可以组合所有变更
        return mutationsGrouper.canBeGroupedAltogether(
            Stream.concat(
                    context.snapshot.getWriteSet().stream().map(Map.Entry::getValue),
                    deleteSetEntries.stream().map(Map.Entry::getValue))
                .collect(Collectors.toList()));
    } catch (ExecutionException e) {
        throw new CommitException(
            CoreError.CONSENSUS_COMMIT_COMMITTING_RECORDS_FAILED.buildMessage(e.getMessage()),
            e,
            context.transactionId);
    }
}
```

#### 4.1.4 准备阶段实现

```java
public void prepareRecords(TransactionContext context) throws PreparationException {
    try {
        // 1. 创建准备变更组合器
        PrepareMutationComposer composer = 
            new PrepareMutationComposer(context.transactionId, tableMetadataManager);
        
        // 2. 将快照中的操作转换为准备记录
        context.snapshot.to(composer);
        
        // 3. 分组变更
        List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get());
        
        // 4. 并行执行准备操作
        List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size());
        for (List<Mutation> mutations : groupedMutations) {
            tasks.add(() -> storage.mutate(mutations));
        }
        parallelExecutor.prepareRecords(tasks, context.transactionId);
        
    } catch (NoMutationException e) {
        throw new PreparationConflictException(
            CoreError.CONSENSUS_COMMIT_PREPARING_RECORD_EXISTS.buildMessage(e.getMessage()),
            e,
            context.transactionId);
    } catch (RetriableExecutionException e) {
        throw new PreparationConflictException(
            CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_PREPARING_RECORDS.buildMessage(
                e.getMessage()),
            e,
            context.transactionId);
    } catch (ExecutionException e) {
        throw new PreparationException(
            CoreError.CONSENSUS_COMMIT_PREPARING_RECORDS_FAILED.buildMessage(e.getMessage()),
            e,
            context.transactionId);
    }
}
```

#### 4.1.5 验证阶段实现

```java
public void validateRecords(TransactionContext context) throws ValidationException {
    try {
        // 验证在SERIALIZABLE隔离级别下执行
        context.snapshot.toSerializable(storage);
    } catch (ExecutionException e) {
        throw new ValidationException(
            CoreError.CONSENSUS_COMMIT_VALIDATION_FAILED.buildMessage(e.getMessage()),
            e,
            context.transactionId);
    }
}
```

#### 4.1.6 状态提交实现

```java
public void commitState(TransactionContext context) throws CommitConflictException, UnknownTransactionStatusException {
    String id = context.transactionId;
    try {
        Coordinator.State state = new Coordinator.State(id, TransactionState.COMMITTED);
        coordinator.putState(state);
        logger.debug("Transaction {} is committed successfully at {}", id, System.currentTimeMillis());
    } catch (CoordinatorConflictException e) {
        handleCommitConflict(context, e);
    } catch (CoordinatorException e) {
        throw new UnknownTransactionStatusException(
            CoreError.CONSENSUS_COMMIT_UNKNOWN_COORDINATOR_STATUS.buildMessage(e.getMessage()),
            e,
            id);
    }
}

protected void handleCommitConflict(TransactionContext context, Exception cause) throws CommitConflictException, UnknownTransactionStatusException {
    try {
        Optional<State> s = coordinator.getState(context.transactionId);
        if (s.isPresent()) {
            TransactionState state = s.get().getState();
            if (state.equals(TransactionState.ABORTED)) {
                rollbackRecords(context);
                throw new CommitConflictException(
                    CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_COMMITTING_STATE.buildMessage(
                        cause.getMessage()),
                    cause,
                    context.transactionId);
            }
        } else {
            throw new UnknownTransactionStatusException(
                CoreError
                    .CONSENSUS_COMMIT_COMMITTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST
                    .buildMessage(cause.getMessage()),
                cause,
                context.transactionId);
        }
    } catch (CoordinatorException ex) {
        throw new UnknownTransactionStatusException(
            CoreError.CONSENSUS_COMMIT_CANNOT_GET_COORDINATOR_STATUS.buildMessage(ex.getMessage()),
            ex,
            context.transactionId);
    }
}
```

#### 4.1.7 记录提交实现

```java
public void commitRecords(TransactionContext context) {
    try {
        // 1. 创建提交变更组合器
        CommitMutationComposer composer = 
            new CommitMutationComposer(context.transactionId, tableMetadataManager);
        
        // 2. 将快照中的操作转换为提交记录
        context.snapshot.to(composer);
        
        // 3. 分组变更
        List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get());
        
        // 4. 并行执行提交操作
        List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size());
        for (List<Mutation> mutations : groupedMutations) {
            tasks.add(() -> storage.mutate(mutations));
        }
        parallelExecutor.commitRecords(tasks, context.transactionId);
        
    } catch (Exception e) {
        logger.info("Committing records failed. Transaction ID: {}", context.transactionId, e);
        // 忽略异常，记录将通过懒恢复机制处理
    }
}
```

#### 4.1.8 状态中止实现

```java
public TransactionState abortState(String id) throws UnknownTransactionStatusException {
    try {
        Coordinator.State state = new Coordinator.State(id, TransactionState.ABORTED);
        coordinator.putState(state);
        return TransactionState.ABORTED;
    } catch (CoordinatorConflictException e) {
        try {
            Optional<Coordinator.State> state = coordinator.getState(id);
            if (state.isPresent()) {
                // 成功提交或中止
                return state.get().getState();
            }
            throw new UnknownTransactionStatusException(
                CoreError
                    .CONSENSUS_COMMIT_ABORTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST
                    .buildMessage(e.getMessage()),
                e,
                id);
        } catch (CoordinatorException e1) {
            throw new UnknownTransactionStatusException(
                CoreError.CONSENSUS_COMMIT_CANNOT_GET_COORDINATOR_STATUS.buildMessage(e1.getMessage()),
                e1,
                id);
        }
    } catch (CoordinatorException e) {
        throw new UnknownTransactionStatusException(
            CoreError.CONSENSUS_COMMIT_UNKNOWN_COORDINATOR_STATUS.buildMessage(e.getMessage()),
            e,
            id);
    }
}
```

#### 4.1.9 记录回滚实现

```java
public void rollbackRecords(TransactionContext context) {
    logger.debug("Rollback from snapshot for {}", context.transactionId);
    try {
        // 1. 创建回滚变更组合器
        RollbackMutationComposer composer = 
            new RollbackMutationComposer(context.transactionId, storage, tableMetadataManager);
        
        // 2. 将快照中的操作转换为回滚记录
        context.snapshot.to(composer);
        
        // 3. 分组变更
        List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get());
        
        // 4. 并行执行回滚操作
        List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size());
        for (List<Mutation> mutations : groupedMutations) {
            tasks.add(() -> storage.mutate(mutations));
        }
        parallelExecutor.rollbackRecords(tasks, context.transactionId);
        
    } catch (Exception e) {
        logger.info("Rolling back records failed. Transaction ID: {}", context.transactionId, e);
        // 忽略异常，记录将通过懒恢复机制处理
    }
}
```

### 4.2 RecoveryHandler 类

**职责**: 处理未完成事务的恢复逻辑

#### 4.2.1 类结构

```java
@ThreadSafe
public class RecoveryHandler {
    @VisibleForTesting static final long TRANSACTION_LIFETIME_MILLIS = 15000;
    
    private final DistributedStorage storage;
    private final Coordinator coordinator;
    private final TransactionTableMetadataManager tableMetadataManager;
}
```

#### 4.2.2 恢复主方法

```java
public void recover(
    Selection selection, 
    TransactionResult result, 
    Optional<Coordinator.State> state) throws ExecutionException, CoordinatorException {
    
    if (state.isPresent()) {
        if (state.get().getState().equals(TransactionState.COMMITTED)) {
            rollforwardRecord(selection, result);  // 前滚
        } else {
            rollbackRecord(selection, result);     // 回滚
        }
    } else {
        abortIfExpired(selection, result);         // 检查过期并中止
    }
}
```

#### 4.2.3 记录回滚实现

```java
@VisibleForTesting
void rollbackRecord(Selection selection, TransactionResult result) throws ExecutionException {
    assert selection.forFullTableName().isPresent();
    
    TransactionTableMetadata tableMetadata = 
        getTransactionTableMetadata(tableMetadataManager, selection);
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata());
    Optional<Key> clusteringKey = 
        ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata());
    
    logger.info("Rolling back for a record. Table: {}; Partition Key: {}; Clustering Key: {}; " +
               "Transaction ID that wrote the record: {}",
               selection.forFullTableName().get(), partitionKey, clusteringKey, result.getId());
    
    // 创建回滚变更组合器
    RollbackMutationComposer composer = createRollbackMutationComposer(selection, result);
    
    try {
        mutate(composer.get());
    } catch (NoMutationException e) {
        logger.info("Rolling back for a record failed. Table: {}; Partition Key: {}; " +
                   "Clustering Key: {}; Transaction ID that wrote the record: {}",
                   selection.forFullTableName().get(), partitionKey, clusteringKey, 
                   result.getId(), e);
        // 记录可能已被其他事务回滚，忽略异常
    }
}
```

#### 4.2.4 记录前滚实现

```java
@VisibleForTesting
void rollforwardRecord(Selection selection, TransactionResult result) throws ExecutionException {
    assert selection.forFullTableName().isPresent();
    
    TransactionTableMetadata tableMetadata = 
        getTransactionTableMetadata(tableMetadataManager, selection);
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata());
    Optional<Key> clusteringKey = 
        ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata());
    
    logger.info("Rolling forward for a record. Table: {}; Partition Key: {}; Clustering Key: {}; " +
               "Transaction ID that wrote the record: {}",
               selection.forFullTableName().get(), partitionKey, clusteringKey, result.getId());
    
    // 创建提交变更组合器
    CommitMutationComposer composer = createCommitMutationComposer(selection, result);
    
    try {
        mutate(composer.get());
    } catch (NoMutationException e) {
        logger.info("Rolling forward for a record failed. Table: {}; Partition Key: {}; " +
                   "Clustering Key: {}; Transaction ID that wrote the record: {}",
                   selection.forFullTableName().get(), partitionKey, clusteringKey, 
                   result.getId(), e);
        // 记录可能已被其他事务前滚，忽略异常
    }
}
```

#### 4.2.5 过期事务处理

```java
private void abortIfExpired(Selection selection, TransactionResult result) 
        throws CoordinatorException, ExecutionException {
    assert selection.forFullTableName().isPresent();
    
    if (!isTransactionExpired(result)) {
        return; // 事务未过期，不处理
    }
    
    try {
        // 标记事务为中止状态
        coordinator.putStateForLazyRecoveryRollback(result.getId());
    } catch (CoordinatorConflictException e) {
        // 处理冲突情况
        logger.info("Putting state in coordinator for a record failed. Table: {}; " +
                   "Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}",
                   selection.forFullTableName().get(), 
                   ScalarDbUtils.getPartitionKey(result, tableMetadataManager.getTableMetadata(selection)),
                   ScalarDbUtils.getClusteringKey(result, tableMetadataManager.getTableMetadata(selection)),
                   result.getId(), e);
        return; // 可能已被其他事务处理
    }
    
    // 执行回滚
    rollbackRecord(selection, result);
}

public boolean isTransactionExpired(TransactionResult result) {
    long current = System.currentTimeMillis();
    return current > result.getPreparedAt() + TRANSACTION_LIFETIME_MILLIS;
}
```

---

## 5. 并行执行和工具类

### 5.1 ParallelExecutor 类

**职责**: 提供并行执行能力，优化事务处理的性能

#### 5.1.1 类结构

```java
@ThreadSafe
public class ParallelExecutor {
    @FunctionalInterface
    public interface ParallelExecutorTask {
        void run() throws ExecutionException, ValidationConflictException, CrudException;
    }
    
    private final ConsensusCommitConfig config;
    @Nullable private final ExecutorService parallelExecutorService;
}
```

#### 5.1.2 构造函数

```java
public ParallelExecutor(ConsensusCommitConfig config) {
    this.config = config;
    
    // 根据配置决定是否创建并行执行器
    if (config.isParallelPreparationEnabled()
        || config.isParallelValidationEnabled()
        || config.isParallelCommitEnabled()
        || config.isParallelRollbackEnabled()
        || config.isParallelImplicitPreReadEnabled()) {
        
        parallelExecutorService = Executors.newFixedThreadPool(
            config.getParallelExecutorCount(),
            // 创建守护线程，不阻塞JVM终止
            new ThreadFactoryBuilder()
                .setNameFormat("parallel-executor-%d")
                .setDaemon(true)
                .build());
    } else {
        parallelExecutorService = null;
    }
}
```

#### 5.1.3 任务执行核心方法

```java
private void executeTasks(
    List<ParallelExecutorTask> tasks,
    boolean parallelEnabled,
    boolean asyncEnabled,
    boolean stopOnError,
    String operationName,
    String transactionId) throws ExecutionException, ValidationConflictException, CrudException {
    
    if (tasks.isEmpty()) {
        return;
    }
    
    if (!parallelEnabled || parallelExecutorService == null) {
        // 串行执行
        executeTasksSerially(tasks, stopOnError, operationName, transactionId);
    } else if (asyncEnabled) {
        // 异步并行执行
        executeTasksAsync(tasks, stopOnError, operationName, transactionId);
    } else {
        // 同步并行执行
        executeTasksInParallel(tasks, stopOnError, operationName, transactionId);
    }
}
```

#### 5.1.4 串行执行实现

```java
private void executeTasksSerially(
    List<ParallelExecutorTask> tasks,
    boolean stopOnError,
    String operationName,
    String transactionId) throws ExecutionException, ValidationConflictException, CrudException {
    
    for (ParallelExecutorTask task : tasks) {
        try {
            task.run();
        } catch (Exception e) {
            if (stopOnError) {
                throw e;
            }
            logger.warn("Task failed during {} but continuing. Transaction ID: {}", 
                       operationName, transactionId, e);
        }
    }
}
```

#### 5.1.5 同步并行执行实现

```java
private void executeTasksInParallel(
    List<ParallelExecutorTask> tasks,
    boolean stopOnError,
    String operationName,
    String transactionId) throws ExecutionException, ValidationConflictException, CrudException {
    
    CompletionService<Void> completionService = new ExecutorCompletionService<>(parallelExecutorService);
    List<Future<Void>> futures = new ArrayList<>();
    
    // 提交所有任务
    for (ParallelExecutorTask task : tasks) {
        futures.add(completionService.submit(() -> {
            task.run();
            return null;
        }));
    }
    
    // 等待所有任务完成
    Exception firstException = null;
    for (int i = 0; i < tasks.size(); i++) {
        try {
            completionService.take().get();
        } catch (Exception e) {
            if (firstException == null) {
                firstException = e;
            }
            if (stopOnError) {
                // 取消剩余任务
                for (int j = i + 1; j < futures.size(); j++) {
                    futures.get(j).cancel(true);
                }
                break;
            }
        }
    }
    
    if (firstException != null) {
        if (firstException instanceof ExecutionException) {
            throw (ExecutionException) firstException;
        } else if (firstException instanceof ValidationConflictException) {
            throw (ValidationConflictException) firstException;
        } else if (firstException instanceof CrudException) {
            throw (CrudException) firstException;
        } else {
            throw new ExecutionException("Unexpected exception during " + operationName, firstException);
        }
    }
}
```

#### 5.1.6 异步并行执行实现

```java
private void executeTasksAsync(
    List<ParallelExecutorTask> tasks,
    boolean stopOnError,
    String operationName,
    String transactionId) {
    
    for (ParallelExecutorTask task : tasks) {
        parallelExecutorService.submit(() -> {
            try {
                task.run();
            } catch (Exception e) {
                logger.warn("Async task failed during {}. Transaction ID: {}", 
                           operationName, transactionId, e);
            }
        });
    }
}
```

#### 5.1.7 各种操作的执行方法

```java
public void prepareRecords(List<ParallelExecutorTask> tasks, String transactionId) throws ExecutionException {
    try {
        // 准备阶段的特殊处理：并行时启用stopOnError=false
        boolean stopOnError = !config.isParallelPreparationEnabled();
        
        executeTasks(
            tasks,
            config.isParallelPreparationEnabled(),
            false,
            stopOnError,
            "prepareRecords",
            transactionId);
    } catch (ValidationConflictException | CrudException e) {
        throw new AssertionError(
            "Tasks for preparing a transaction should not throw ValidationConflictException and CrudException",
            e);
    }
}

public void validateRecords(List<ParallelExecutorTask> tasks, String transactionId) 
        throws ExecutionException, ValidationConflictException {
    try {
        executeTasks(
            tasks,
            config.isParallelValidationEnabled(),
            false,
            true,
            "validateRecords",
            transactionId);
    } catch (CrudException e) {
        throw new AssertionError(
            "Tasks for validating a transaction should not throw CrudException", e);
    }
}

public void commitRecords(List<ParallelExecutorTask> tasks, String transactionId) throws ExecutionException {
    try {
        executeTasks(
            tasks,
            config.isParallelCommitEnabled(),
            config.isAsyncCommitEnabled(),
            false,
            "commitRecords",
            transactionId);
    } catch (ValidationConflictException | CrudException e) {
        throw new AssertionError(
            "Tasks for committing a transaction should not throw ValidationConflictException and CrudException",
            e);
    }
}

public void rollbackRecords(List<ParallelExecutorTask> tasks, String transactionId) throws ExecutionException {
    try {
        executeTasks(
            tasks,
            config.isParallelRollbackEnabled(),
            config.isAsyncRollbackEnabled(),
            false,
            "rollbackRecords",
            transactionId);
    } catch (ValidationConflictException | CrudException e) {
        throw new AssertionError(
            "Tasks for rolling back a transaction should not throw ValidationConflictException and CrudException",
            e);
    }
}

public void executeImplicitPreRead(List<ParallelExecutorTask> tasks, String transactionId) throws CrudException {
    try {
        executeTasks(
            tasks,
            config.isParallelImplicitPreReadEnabled(),
            false,
            true,
            "executeImplicitPreRead",
            transactionId);
    } catch (ExecutionException | ValidationConflictException e) {
        throw new AssertionError(
            "Tasks for implicit pre-read should not throw ExecutionException and ValidationConflictException",
            e);
    }
}
```

### 5.2 TransactionTableMetadataManager 类

**职责**: 管理事务表的元数据，提供缓存机制

#### 5.2.1 类结构

```java
@ThreadSafe
public class TransactionTableMetadataManager {
    private final LoadingCache<TableKey, TransactionTableMetadata> tableMetadataCache;
}
```

#### 5.2.2 构造函数

```java
public TransactionTableMetadataManager(
    DistributedStorageAdmin admin, long cacheExpirationTimeSecs) {
    
    Caffeine<Object, Object> builder = Caffeine.newBuilder();
    if (cacheExpirationTimeSecs >= 0) {
        builder.expireAfterWrite(cacheExpirationTimeSecs, TimeUnit.SECONDS);
    }
    
    tableMetadataCache = builder.build(
        key -> {
            TableMetadata tableMetadata = admin.getTableMetadata(key.namespace, key.table);
            if (tableMetadata == null) {
                return null;
            }
            return new TransactionTableMetadata(tableMetadata);
        });
}
```

#### 5.2.3 元数据获取方法

```java
@Nullable
public TransactionTableMetadata getTransactionTableMetadata(Operation operation) throws ExecutionException {
    if (!operation.forNamespace().isPresent() || !operation.forTable().isPresent()) {
        throw new IllegalArgumentException(
            CoreError.OPERATION_DOES_NOT_HAVE_TARGET_NAMESPACE_OR_TABLE_NAME.buildMessage(operation));
    }
    return getTransactionTableMetadata(operation.forNamespace().get(), operation.forTable().get());
}

@Nullable
public TransactionTableMetadata getTransactionTableMetadata(String namespace, String table) throws ExecutionException {
    try {
        TableKey key = new TableKey(namespace, table);
        return tableMetadataCache.get(key);
    } catch (CompletionException e) {
        throw new ExecutionException(
            CoreError.GETTING_TABLE_METADATA_FAILED.buildMessage(
                ScalarDbUtils.getFullTableName(namespace, table)),
            e.getCause());
    }
}
```

#### 5.2.4 TableKey内部类

```java
private static class TableKey {
    public final String namespace;
    public final String table;
    
    public TableKey(String namespace, String table) {
        this.namespace = namespace;
        this.table = table;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TableKey)) {
            return false;
        }
        TableKey tableKey = (TableKey) o;
        return namespace.equals(tableKey.namespace) && table.equals(tableKey.table);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(namespace, table);
    }
}
```

### 5.3 MutationConditionsValidator 类

**职责**: 验证变更操作的条件是否满足

#### 5.3.1 类结构

```java
@ThreadSafe
public class MutationConditionsValidator {
    // 无状态类，所有方法都是线程安全的
}
```

#### 5.3.2 Put条件验证

```java
public void checkIfConditionIsSatisfied(
    Put put, @Nullable TransactionResult existingRecord, String transactionId) throws UnsatisfiedConditionException {
    
    assert put.getCondition().isPresent();
    MutationCondition condition = put.getCondition().get();
    boolean recordExists = existingRecord != null;
    
    if (condition instanceof PutIf) {
        if (recordExists) {
            validateConditionalExpressions(condition.getExpressions(), existingRecord, transactionId);
        } else {
            throwWhenRecordDoesNotExist(condition, transactionId);
        }
    } else if (condition instanceof PutIfExists) {
        if (!recordExists) {
            throwWhenRecordDoesNotExist(condition, transactionId);
        }
    } else if (condition instanceof PutIfNotExists) {
        if (recordExists) {
            throwWhenRecordExists(condition, transactionId);
        }
    } else {
        throw new AssertionError();
    }
}
```

#### 5.3.3 Delete条件验证

```java
public void checkIfConditionIsSatisfied(
    Delete delete, @Nullable TransactionResult existingRecord, String transactionId) throws UnsatisfiedConditionException {
    
    assert delete.getCondition().isPresent();
    MutationCondition condition = delete.getCondition().get();
    boolean recordExists = existingRecord != null;
    
    if (condition instanceof DeleteIf) {
        if (recordExists) {
            validateConditionalExpressions(condition.getExpressions(), existingRecord, transactionId);
        } else {
            throwWhenRecordDoesNotExist(condition, transactionId);
        }
    } else if (condition instanceof DeleteIfExists) {
        if (!recordExists) {
            throwWhenRecordDoesNotExist(condition, transactionId);
        }
    } else {
        throw new AssertionError();
    }
}
```

#### 5.3.4 条件表达式验证

```java
private void validateConditionalExpressions(
    List<ConditionalExpression> expressions, TransactionResult record, String transactionId) 
        throws UnsatisfiedConditionException {
    
    for (ConditionalExpression expression : expressions) {
        if (!validateConditionalExpression(expression, record)) {
            throw new UnsatisfiedConditionException(
                CoreError.CONSENSUS_COMMIT_CONDITION_NOT_SATISFIED.buildMessage(
                    expression.toString()),
                transactionId);
        }
    }
}

private boolean validateConditionalExpression(ConditionalExpression expression, TransactionResult record) {
    Column<?> column = record.getColumn(expression.getName());
    if (column == null) {
        return false;
    }
    
    switch (expression.getOperator()) {
        case EQ:
            return column.getAsObject().equals(expression.getValue().getAsObject());
        case NE:
            return !column.getAsObject().equals(expression.getValue().getAsObject());
        case GT:
            return Ordering.natural().compare(column.getAsObject(), expression.getValue().getAsObject()) > 0;
        case GTE:
            return Ordering.natural().compare(column.getAsObject(), expression.getValue().getAsObject()) >= 0;
        case LT:
            return Ordering.natural().compare(column.getAsObject(), expression.getValue().getAsObject()) < 0;
        case LTE:
            return Ordering.natural().compare(column.getAsObject(), expression.getValue().getAsObject()) <= 0;
        default:
            throw new AssertionError("Unsupported operator: " + expression.getOperator());
    }
}
```

#### 5.3.5 异常抛出方法

```java
private void throwWhenRecordDoesNotExist(MutationCondition condition, String transactionId) throws UnsatisfiedConditionException {
    throw new UnsatisfiedConditionException(
        CoreError.CONSENSUS_COMMIT_CONDITION_NOT_SATISFIED_BECAUSE_RECORD_NOT_EXISTS.buildMessage(
            condition.getClass().getSimpleName()),
        transactionId);
}

private void throwWhenRecordExists(MutationCondition condition, String transactionId) throws UnsatisfiedConditionException {
    throw new UnsatisfiedConditionException(
        CoreError.CONSENSUS_COMMIT_CONDITION_NOT_SATISFIED_BECAUSE_RECORD_EXISTS.buildMessage(
            condition.getClass().getSimpleName()),
        transactionId);
}
```

---

## 总结

本分析报告深入剖析了ScalarDB分布式事务实现中的每个核心类和重要方法，包括：

### **核心架构类**
- `ConsensusCommitManager`: 事务管理器的核心实现
- `ConsensusCommit`: 具体的事务执行逻辑
- `TransactionContext`: 事务上下文管理
- `Snapshot`: 快照隔离实现

### **协调和状态管理**
- `Coordinator`: 事务协调器和状态管理
- `CommitHandler`: 提交处理逻辑
- `RecoveryHandler`: 恢复处理逻辑

### **并行执行和工具**
- `ParallelExecutor`: 并行执行优化
- `TransactionTableMetadataManager`: 元数据管理和缓存
- `MutationConditionsValidator`: 条件验证

### **关键设计特点**
1. **线程安全设计**: 明确标注线程安全级别
2. **异常处理**: 完善的异常层次和处理机制
3. **性能优化**: 并行执行、缓存机制等
4. **资源管理**: 自动资源清理和异常安全
5. **可扩展性**: 接口驱动的设计模式

每个类都承担明确的职责，通过精心设计的接口和依赖关系，构建了一个完整、可靠、高性能的分布式事务系统。