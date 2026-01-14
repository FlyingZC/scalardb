# ScalarDB 分布式事务实现机制深度分析

## 目录
1. [项目架构概览](#1-项目架构概览)
2. [核心接口与抽象类](#2-核心接口与抽象类)
3. [共识提交协议详细实现](#3-共识提交协议详细实现)
4. [事务协调器机制深度剖析](#4-事务协调器机制深度剖析)
5. [全局可见性保证机制](#5-全局可见性保证机制)
6. [两阶段提交实现细节](#6-两阶段提交实现细节)
7. [事务日志与恢复机制](#7-事务日志与恢复机制)
8. [并发控制与冲突检测](#8-并发控制与冲突检测)
9. [性能优化机制](#9-性能优化机制)
10. [隔离级别实现](#10-隔离级别实现)
11. [错误处理与容错机制](#11-错误处理与容错机制)
12. [总结与设计优势](#12-总结与设计优势)

---

## 1. 项目架构概览

### 1.1 整体架构设计

ScalarDB采用分层架构设计，分布式事务功能位于核心层：

```
scalardb/
├── core/src/main/java/com/scalar/db/
│   ├── api/                    # API接口层
│   │   ├── DistributedTransaction.java
│   │   ├── TwoPhaseCommitTransaction.java
│   │   └── TransactionState.java
│   ├── transaction/            # 事务实现层
│   │   └── consensuscommit/    # 共识提交实现
│   │       ├── ConsensusCommit.java
│   │       ├── Coordinator.java
│   │       ├── CommitHandler.java
│   │       ├── RecoveryHandler.java
│   │       ├── TransactionContext.java
│   │       ├── Snapshot.java
│   │       └── ...
│   ├── storage/                # 存储抽象层
│   ├── common/                 # 公共组件
│   └── config/                 # 配置管理
```

### 1.2 核心组件关系图

```mermaid
graph TB
    A[Client Application] --> B[DistributedTransaction]
    B --> C[ConsensusCommit]
    C --> D[TransactionContext]
    C --> E[Snapshot]
    C --> F[CommitHandler]
    F --> G[Coordinator]
    F --> H[CrudHandler]
    F --> I[RecoveryHandler]
    G --> J[DistributedStorage]
    H --> J
    I --> J
```

### 1.3 关键设计原则

1. **接口分离**: 将事务接口与具体实现分离
2. **状态机模式**: 事务状态通过状态机管理
3. **组合模式**: 使用组合器模式处理不同阶段的操作
4. **策略模式**: 支持不同的隔离级别和恢复策略

---

## 2. 核心接口与抽象类

### 2.1 DistributedTransaction 接口

`DistributedTransaction` 是标准分布式事务的核心接口：

```java
public interface DistributedTransaction extends TransactionCrudOperable {
    /**
     * 获取事务ID
     */
    String getId();
    
    /**
     * 提交事务
     * @throws CommitConflictException 冲突异常
     * @throws CommitException 提交异常
     * @throws UnknownTransactionStatusException 状态未知异常
     */
    void commit() throws CommitConflictException, CommitException, 
                     UnknownTransactionStatusException;
    
    /**
     * 回滚事务
     * @throws RollbackException 回滚异常
     */
    void rollback() throws RollbackException;
    
    /**
     * 中止事务（rollback的别名）
     */
    default void abort() throws AbortException {
        try {
            rollback();
        } catch (RollbackException e) {
            throw new AbortException(e.getMessage(), e, 
                e.getTransactionId().orElse(null));
        }
    }
}
```

**设计要点**:
- 提供简单的事务操作接口
- 异常层次清晰，便于错误处理
- 默认实现简化中止操作

### 2.2 TwoPhaseCommitTransaction 接口

两阶段提交事务接口提供更细粒度的控制：

```java
public interface TwoPhaseCommitTransaction extends TransactionCrudOperable {
    /**
     * 准备阶段 - 第一阶段
     */
    void prepare() throws PreparationConflictException, PreparationException;
    
    /**
     * 验证阶段 - 用于SERIALIZABLE隔离级别
     */
    void validate() throws ValidationConflictException, ValidationException;
    
    /**
     * 提交阶段 - 第二阶段
     */
    void commit() throws CommitConflictException, CommitException, 
                     UnknownTransactionStatusException;
    
    /**
     * 回滚阶段
     */
    void rollback() throws RollbackException;
}
```

**关键特性**:
- 显式的两阶段提交控制
- 支持验证阶段确保串行化
- 与标准2PC协议对应

### 2.3 事务状态枚举

```java
public enum TransactionState {
    PREPARED(1),    // 准备完成，等待提交
    DELETED(2),     // 已删除（用于删除操作）
    COMMITTED(3),   // 已提交，对其他事务可见
    ABORTED(4),     // 已中止，需要回滚
    UNKNOWN(5);     // 状态未知，需要恢复
    
    private final int id;
    
    TransactionState(final int id) {
        this.id = id;
    }
    
    public int get() {
        return id;
    }
    
    public static TransactionState getInstance(int id) {
        for (TransactionState state : TransactionState.values()) {
            if (state.get() == id) {
                return state;
            }
        }
        throw new IllegalArgumentException(
            "Invalid transaction state ID: " + id);
    }
}
```

**状态转换图**:
```mermaid
stateDiagram-v2
    [*] --> PREPARED: prepare()
    PREPARED --> COMMITTED: commit()
    PREPARED --> ABORTED: rollback()/timeout
    COMMITTED --> [*]
    ABORTED --> [*]
    PREPARED --> UNKNOWN: failure
    UNKNOWN --> COMMITTED: recovery
    UNKNOWN --> ABORTED: recovery
```

---

## 3. 共识提交协议详细实现

### 3.1 ConsensusCommit 主类分析

`ConsensusCommit` 是共识提交协议的核心实现：

```java
@NotThreadSafe
public class ConsensusCommit extends AbstractDistributedTransaction {
    private final TransactionContext context;
    private final CrudHandler crud;
    private final CommitHandler commit;
    private final ConsensusCommitOperationChecker operationChecker;
    @Nullable private final CoordinatorGroupCommitter groupCommitter;
    
    @Override
    public void commit() throws CommitException, UnknownTransactionStatusException {
        // 1. 检查扫描器是否关闭
        if (!context.areAllScannersClosed()) {
            throw new IllegalStateException("All scanners must be closed before commit");
        }
        
        // 2. 执行隐式预读
        try {
            crud.readIfImplicitPreReadEnabled(context);
        } catch (CrudConflictException e) {
            throw new CommitConflictException("Conflict during implicit pre-read", e, getId());
        }
        
        // 3. 等待恢复完成
        try {
            crud.waitForRecoveryCompletionIfNecessary(context);
        } catch (CrudConflictException e) {
            throw new CommitConflictException("Conflict during recovery", e, getId());
        }
        
        // 4. 执行提交
        commit.commit(context);
    }
}
```

**关键设计**:
- **非线程安全**: 单个事务实例不支持并发操作
- **组合模式**: 将不同职责委托给专门的处理器
- **状态检查**: 提交前进行完整性检查

### 3.2 事务上下文管理

`TransactionContext` 维护事务的完整上下文：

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

### 3.3 操作检查器

`ConsensusCommitOperationChecker` 负责验证操作的有效性：

```java
public class ConsensusCommitOperationChecker {
    public void check(Operation operation, TransactionContext context) 
            throws ExecutionException {
        // 1. 检查操作类型
        if (!(operation instanceof Get || operation instanceof Put || 
              operation instanceof Delete || operation instanceof Scan)) {
            throw new IllegalArgumentException("Unsupported operation type");
        }
        
        // 2. 检查表名和命名空间
        if (!operation.forNamespace().isPresent() || 
            !operation.forTable().isPresent()) {
            throw new IllegalArgumentException("Namespace and table must be specified");
        }
        
        // 3. 检查分区键
        if (operation.getPartitionKey() == null) {
            throw new IllegalArgumentException("Partition key must be specified");
        }
        
        // 4. 检查事务兼容性
        if (context.isValidationRequired() && operation instanceof Scan) {
            // 对于SERIALIZABLE隔离级别的扫描操作进行特殊检查
            checkScanCompatibility((Scan) operation, context);
        }
    }
}
```

---

## 4. 事务协调器机制深度剖析

### 4.1 Coordinator 类架构

协调器是分布式事务的核心组件，负责状态管理和冲突检测：

```java
@ThreadSafe
public class Coordinator {
    // 协调器表的命名空间
    public static final String NAMESPACE = "coordinator";
    public static final String TABLE = "state";
    
    // 协调器表元数据
    public static final TableMetadata TABLE_METADATA =
        TableMetadata.newBuilder()
            .addColumn(Attribute.ID, DataType.TEXT)           // 事务ID
            .addColumn(Attribute.CHILD_IDS, DataType.TEXT)    // 子事务ID列表
            .addColumn(Attribute.STATE, DataType.INT)         // 事务状态
            .addColumn(Attribute.CREATED_AT, DataType.BIGINT) // 创建时间
            .addPartitionKey(Attribute.ID)
            .build();
    
    private final DistributedStorage storage;
    private final String coordinatorNamespace;
    private final CoordinatorGroupCommitKeyManipulator keyManipulator;
    
    // 重试配置
    private static final int MAX_RETRY_COUNT = 5;
    private static final long SLEEP_BASE_MILLIS = 50;
}
```

### 4.2 状态管理机制

#### 4.2.1 状态获取

```java
public Optional<Coordinator.State> getState(String id) throws CoordinatorException {
    if (keyManipulator.isFullKey(id)) {
        return getStateForGroupCommit(id);
    }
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
```

#### 4.2.2 状态更新

```java
public void putState(Coordinator.State state) throws CoordinatorException {
    Put put = createPutWith(state);
    put(put, state.getId());
}

private Put createPutWith(Coordinator.State state) {
    String childIds = state.getChildIdsAsString();
    PutBuilder.Buildable builder =
        Put.newBuilder()
            .namespace(coordinatorNamespace)
            .table(TABLE)
            .partitionKey(Key.ofText(Attribute.ID, state.getId()))
            .intValue(Attribute.STATE, state.getState().get())
            .bigIntValue(Attribute.CREATED_AT, state.getCreatedAt())
            .consistency(Consistency.LINEARIZABLE)
            .condition(ConditionBuilder.putIfNotExists());
    
    if (!childIds.isEmpty()) {
        builder = builder.textValue(Attribute.CHILD_IDS, childIds);
    }
    return builder.build();
}
```

### 4.3 组提交机制

#### 4.3.1 组提交状态管理

```java
void putStateForGroupCommit(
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

#### 4.3.2 组提交状态查询

```java
public Optional<Coordinator.State> getStateForGroupCommit(String fullId) 
        throws CoordinatorException {
    
    // 解析完整ID
    Keys<String, String, String> idForGroupCommit = keyManipulator.keysFromFullKey(fullId);
    String parentId = idForGroupCommit.parentKey;
    String childId = idForGroupCommit.childKey;
    
    // 首先尝试用父ID查询（优化大多数情况）
    Optional<State> state = getStateByParentId(parentId);
    
    // 检查是否包含目标子事务
    Optional<State> stateContainingTargetTxId = state.flatMap(s -> {
        if (s.getChildIds().contains(childId)) {
            return state;
        }
        return Optional.empty();
    });
    
    if (stateContainingTargetTxId.isPresent()) {
        return stateContainingTargetTxId;
    }
    
    // 如果没找到，使用完整ID查询（延迟事务情况）
    return getStateByFullId(fullId);
}
```

### 4.4 懒恢复状态处理

```java
public void putStateForLazyRecoveryRollback(String id) throws CoordinatorException {
    if (keyManipulator.isFullKey(id)) {
        putStateForLazyRecoveryRollbackForGroupCommit(id);
        return;
    }
    
    putState(new Coordinator.State(id, TransactionState.ABORTED));
}

private void putStateForLazyRecoveryRollbackForGroupCommit(String id) 
        throws CoordinatorException {
    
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

---

## 5. 全局可见性保证机制

### 5.1 事务结果封装

`TransactionResult` 封装了事务相关的元数据：

```java
@Immutable
public class TransactionResult extends AbstractResult {
    private final Result result;
    
    // 获取事务ID
    @Nullable
    public String getId() {
        return getText(Attribute.ID);
    }
    
    // 获取事务状态
    public TransactionState getState() {
        if (isNull(Attribute.STATE)) {
            // 处理现有数据库中不存在事务元数据的情况
            return TransactionState.COMMITTED;
        }
        return TransactionState.getInstance(getInt(Attribute.STATE));
    }
    
    // 获取版本号
    public int getVersion() {
        return getInt(Attribute.VERSION);
    }
    
    // 获取准备时间
    public long getPreparedAt() {
        return getBigInt(Attribute.PREPARED_AT);
    }
    
    // 获取提交时间
    public long getCommittedAt() {
        return getBigInt(Attribute.COMMITTED_AT);
    }
    
    // 判断是否已提交
    public boolean isCommitted() {
        return getState().equals(TransactionState.COMMITTED);
    }
    
    // 判断是否被视为已提交（兼容旧数据）
    public boolean isDeemedAsCommitted() {
        return getId() == null;
    }
    
    // 判断是否有前像数据
    public boolean hasBeforeImage() {
        return !getBeforeIdColumn().hasNullValue() || 
               !getBeforeVersionColumn().hasNullValue();
    }
}
```

### 5.2 快照管理机制

`Snapshot` 类管理事务的读写集合：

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
    
    // 判断是否有写或删除操作
    public boolean hasWritesOrDeletes() {
        return !writeSet.isEmpty() || !deleteSet.isEmpty();
    }
    
    // 判断是否有读操作
    public boolean hasReads() {
        return !readSet.isEmpty() || !getSet.isEmpty() || !scanSet.isEmpty();
    }
}
```

### 5.3 可见性控制实现

#### 5.3.1 读取可见性判断

```java
public Optional<Result> get(Get get, TransactionContext context) throws CrudException {
    // 1. 检查快照中是否有结果
    Optional<TransactionResult> snapshotResult = context.snapshot.get(get);
    if (snapshotResult.isPresent()) {
        return Optional.of(snapshotResult.get());
    }
    
    // 2. 从存储中读取
    Optional<Result> storageResult = storage.get(get);
    if (!storageResult.isPresent()) {
        return Optional.empty();
    }
    
    // 3. 创建事务结果包装
    TransactionResult transactionResult = new TransactionResult(storageResult.get());
    
    // 4. 检查可见性
    if (isVisible(transactionResult, context)) {
        // 5. 更新快照
        context.snapshot.put(get, transactionResult);
        return Optional.of(transactionResult);
    }
    
    return Optional.empty();
}

private boolean isVisible(TransactionResult result, TransactionContext context) {
    // 1. 已提交记录总是可见
    if (result.isCommitted()) {
        return true;
    }
    
    // 2. 被视为已提交的记录可见（兼容性）
    if (result.isDeemedAsCommitted()) {
        return true;
    }
    
    // 3. 准备状态的记录仅对创建事务可见
    if (result.getState() == TransactionState.PREPARED) {
        return result.getId().equals(context.transactionId);
    }
    
    // 4. 已删除的记录不可见
    if (result.getState() == TransactionState.DELETED) {
        return false;
    }
    
    // 5. 其他状态不可见
    return false;
}
```

#### 5.3.2 合并结果处理

`MergedResult` 处理快照和存储结果的合并：

```java
@Immutable
public class MergedResult extends AbstractResult {
    private final Optional<TransactionResult> result;
    private final Put put;
    private final Map<String, Column<?>> putColumns;
    private final TableMetadata metadata;
    
    public MergedResult(Optional<TransactionResult> result, Put put, TableMetadata metadata) {
        this.result = result;
        this.put = put;
        
        // 构建Put操作的列映射
        putColumns = new HashMap<>();
        putColumns.putAll(put.getColumns());
        put.getPartitionKey().getColumns().forEach(c -> putColumns.put(c.getName(), c));
        put.getClusteringKey().ifPresent(k -> 
            k.getColumns().forEach(c -> putColumns.put(c.getName(), c)));
        
        this.metadata = metadata;
    }
    
    @Override
    public boolean isNull(String columnName) {
        checkIfExists(columnName);
        
        // 优先返回Put操作的值
        if (putColumns.containsKey(columnName)) {
            return putColumns.get(columnName).hasNullValue();
        }
        
        // 其次返回存储中的值
        return result.map(transactionResult -> transactionResult.isNull(columnName))
                    .orElse(true);
    }
    
    @Override
    public String getText(String columnName) {
        checkIfExists(columnName);
        
        // 优先返回Put操作的值
        if (putColumns.containsKey(columnName)) {
            return putColumns.get(columnName).getTextValue();
        }
        
        // 其次返回存储中的值
        return result.map(r -> r.getText(columnName)).orElse(null);
    }
}
```

### 5.4 版本控制机制

#### 5.4.1 版本号生成

```java
public class ConsensusCommitUtils {
    public static int getNextTxVersion(@Nullable Integer currentVersion) {
        if (currentVersion == null) {
            return 1;
        }
        return currentVersion + 1;
    }
}
```

#### 5.4.2 冲突检测

```java
private void add(Put base, @Nullable TransactionResult result) throws ExecutionException {
    PutBuilder.Buildable putBuilder = createPutBuilder(base);
    
    if (!isInsertModeEnabled(base) && result != null) {
        // 覆盖现有记录
        createBeforeColumns(base, result).forEach(putBuilder::value);
        int version = result.getVersion();
        putBuilder.intValue(Attribute.VERSION, getNextTxVersion(version));
        
        // 检查记录是否被其他事务干扰
        if (result.isDeemedAsCommitted()) {
            // 记录被视为已提交状态
            putBuilder.condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build());
        } else {
            // 检查事务ID是否匹配
            putBuilder.condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(result.getId()))
                    .build());
        }
    } else {
        // 初始记录或插入模式
        putBuilder.intValue(Attribute.VERSION, getNextTxVersion(null));
        putBuilder.condition(ConditionBuilder.putIfNotExists());
    }
    
    mutations.add(putBuilder.build());
}
```

---

## 6. 两阶段提交实现细节

### 6.1 提交处理器架构

`CommitHandler` 负责处理两阶段提交的各个阶段：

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
    
    public void commit(TransactionContext context) 
            throws CommitException, UnknownTransactionStatusException {
        
        boolean hasWritesOrDeletesInSnapshot = 
            !context.readOnly && context.snapshot.hasWritesOrDeletes();
        
        // 1. 执行准备前钩子
        Optional<Future<Void>> beforePreparationHookFuture = 
            invokeBeforePreparationHook(context);
        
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
                throw convertToCommitException(e);
            }
        }
        
        // 4. 验证阶段（SERIALIZABLE隔离级别）
        if (context.snapshot.hasReads()) {
            try {
                validateRecords(context);
            } catch (ValidationException e) {
                safelyCallOnFailureBeforeCommit(context);
                
                if (hasWritesOrDeletesInSnapshot || !coordinatorWriteOmissionOnReadOnlyEnabled) {
                    abortState(context.transactionId);
                }
                if (hasWritesOrDeletesInSnapshot) {
                    rollbackRecords(context);
                }
                throw convertToCommitException(e);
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
}
```

### 6.2 一阶段提交优化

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
    
    // 3. 没有写操作不需要一阶段提交
    if (!context.snapshot.hasWritesOrDeletes()) {
        return false;
    }
    
    Collection<Map.Entry<Snapshot.Key, Delete>> deleteSetEntries = 
        context.snapshot.getDeleteSet();
    
    // 4. 检查删除操作的记录是否存在
    for (Map.Entry<Snapshot.Key, Delete> entry : deleteSetEntries) {
        Delete delete = entry.getValue();
        Optional<TransactionResult> result = 
            context.snapshot.getFromReadSet(new Snapshot.Key(delete));
        
        if (!result.isPresent()) {
            return false; // 记录不存在，无法检测冲突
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
        throw new CommitException("Failed to check if mutations can be grouped", e, 
                                 context.transactionId);
    }
}
```

### 6.3 准备阶段实现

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
        throw new PreparationConflictException("Preparation record already exists", e, 
                                              context.transactionId);
    } catch (RetriableExecutionException e) {
        throw new PreparationConflictException("Conflict during preparation", e, 
                                              context.transactionId);
    } catch (ExecutionException e) {
        throw new PreparationException("Failed to prepare records", e, context.transactionId);
    }
}
```

### 6.4 准备变更组合器

```java
@NotThreadSafe
public class PrepareMutationComposer extends AbstractMutationComposer {
    
    @Override
    public void add(Operation base, @Nullable TransactionResult result) throws ExecutionException {
        if (base instanceof Put) {
            add((Put) base, result);
        } else if (base instanceof Delete) {
            add((Delete) base, result);
        } else {
            throw new AssertionError("PrepareMutationComposer.add only accepts Put or Delete");
        }
    }
    
    private void add(Put base, @Nullable TransactionResult result) throws ExecutionException {
        PutBuilder.Buildable putBuilder = createPutBuilder(base);
        
        // 添加事务元数据
        putBuilder.textValue(Attribute.ID, id);
        putBuilder.intValue(Attribute.STATE, TransactionState.PREPARED.get());
        putBuilder.bigIntValue(Attribute.PREPARED_AT, current);
        
        if (!isInsertModeEnabled(base) && result != null) {
            // 覆盖现有记录
            createBeforeColumns(base, result).forEach(putBuilder::value);
            int version = result.getVersion();
            putBuilder.intValue(Attribute.VERSION, getNextTxVersion(version));
            
            // 设置条件检查
            if (result.isDeemedAsCommitted()) {
                putBuilder.condition(
                    ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build());
            } else {
                putBuilder.condition(
                    ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(result.getId()))
                        .build());
            }
        } else {
            // 初始记录
            putBuilder.intValue(Attribute.VERSION, getNextTxVersion(null));
            putBuilder.condition(ConditionBuilder.putIfNotExists());
        }
        
        mutations.add(putBuilder.build());
    }
}
```

### 6.5 提交阶段实现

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

### 6.6 提交变更组合器

```java
@NotThreadSafe
public class CommitMutationComposer extends AbstractMutationComposer {
    
    private Put composePut(Operation base, @Nullable TransactionResult result) 
            throws ExecutionException {
        PutBuilder.Buildable putBuilder =
            Put.newBuilder()
                .namespace(base.forNamespace().get())
                .table(base.forTable().get())
                .partitionKey(getPartitionKey(base, result))
                .condition(
                    ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(id))
                        .and(ConditionBuilder.column(STATE)
                            .isEqualToInt(TransactionState.PREPARED.get()))
                        .build())
                .bigIntValue(Attribute.COMMITTED_AT, current)
                .intValue(STATE, TransactionState.COMMITTED.get())
                .consistency(Consistency.LINEARIZABLE);
        
        // 添加用户定义的列值
        for (Column<?> column : base.getColumns().values()) {
            putBuilder.value(column);
        }
        
        // 添加前像数据
        if (result != null && result.hasBeforeImage()) {
            putBuilder.textValue(Attribute.BEFORE_ID, result.getId());
            putBuilder.intValue(Attribute.BEFORE_VERSION, result.getVersion());
        }
        
        return putBuilder.build();
    }
}
```

---

## 7. 事务日志与恢复机制

### 7.1 恢复处理器架构

`RecoveryHandler` 负责处理未完成事务的恢复：

```java
@ThreadSafe
public class RecoveryHandler {
    @VisibleForTesting static final long TRANSACTION_LIFETIME_MILLIS = 15000;
    
    private final DistributedStorage storage;
    private final Coordinator coordinator;
    private final TransactionTableMetadataManager tableMetadataManager;
    
    public void recover(Selection selection, TransactionResult result, 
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
}
```

### 7.2 记录回滚实现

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

### 7.3 记录前滚实现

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

### 7.4 过期事务处理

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

### 7.5 回滚变更组合器

```java
@NotThreadSafe
public class RollbackMutationComposer extends AbstractMutationComposer {
    private final DistributedStorage storage;
    
    public RollbackMutationComposer(String id, DistributedStorage storage, 
                                  TransactionTableMetadataManager tableMetadataManager) {
        super(id, tableMetadataManager);
        this.storage = storage;
    }
    
    @Override
    public void add(Operation base, @Nullable TransactionResult result) throws ExecutionException {
        if (base instanceof Put) {
            add((Put) base, result);
        } else if (base instanceof Delete) {
            add((Delete) base, result);
        } else if (base instanceof Selection) {
            add((Selection) base, result);
        } else {
            throw new AssertionError("RollbackMutationComposer.add only accepts Put, Delete, or Selection");
        }
    }
    
    private void add(Put base, @Nullable TransactionResult result) throws ExecutionException {
        if (result != null && result.hasBeforeImage()) {
            // 恢复前像数据
            Put beforePut = createBeforePut(base, result);
            mutations.add(beforePut);
        } else {
            // 删除记录
            Delete delete = createDelete(base);
            mutations.add(delete);
        }
    }
    
    private void add(Delete base, @Nullable TransactionResult result) throws ExecutionException {
        if (result != null && result.hasBeforeImage()) {
            // 恢复前像数据
            Put beforePut = createBeforePut(base, result);
            mutations.add(beforePut);
        }
        // 如果没有前像数据，不需要操作
    }
}
```

---

## 8. 并发控制与冲突检测

### 8.1 并行执行器

`ParallelExecutor` 负责并行执行多个操作：

```java
public class ParallelExecutor {
    private final ExecutorService executorService;
    
    public void prepareRecords(List<ParallelExecutorTask> tasks, String transactionId) 
            throws ExecutionException {
        List<Future<Void>> futures = new ArrayList<>(tasks.size());
        
        // 提交所有任务
        for (ParallelExecutorTask task : tasks) {
            futures.add(executorService.submit(() -> {
                task.run();
                return null;
            }));
        }
        
        // 等待所有任务完成
        for (Future<Void> future : futures) {
            try {
                future.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ExecutionException("Interrupted during parallel execution", e);
            } catch (ExecutionException e) {
                throw e;
            }
        }
    }
}
```

### 8.2 变更分组器

`MutationsGrouper` 将变更按分区键分组以优化性能：

```java
public class MutationsGrouper {
    public List<List<Mutation>> groupMutations(List<Mutation> mutations) 
            throws ExecutionException {
        Map<String, List<Mutation>> groupedMutations = new LinkedHashMap<>();
        
        for (Mutation mutation : mutations) {
            String key = getGroupingKey(mutation);
            groupedMutations.computeIfAbsent(key, k -> new ArrayList<>()).add(mutation);
        }
        
        return new ArrayList<>(groupedMutations.values());
    }
    
    private String getGroupingKey(Mutation mutation) throws ExecutionException {
        String namespace = mutation.forNamespace().orElseThrow(
            () -> new ExecutionException("Namespace is not specified"));
        String table = mutation.forTable().orElseThrow(
            () -> new ExecutionException("Table is not specified"));
        Key partitionKey = mutation.getPartitionKey();
        
        return namespace + ":" + table + ":" + partitionKey;
    }
    
    public boolean canBeGroupedAltogether(List<Mutation> mutations) 
            throws ExecutionException {
        if (mutations.isEmpty()) {
            return true;
        }
        
        // 检查所有变更是否属于同一分区
        String firstKey = getGroupingKey(mutations.get(0));
        for (int i = 1; i < mutations.size(); i++) {
            if (!getGroupingKey(mutations.get(i)).equals(firstKey)) {
                return false;
            }
        }
        
        return true;
    }
}
```

### 8.3 冲突检测策略

#### 8.3.1 乐观并发控制

```java
public class ConflictDetector {
    public boolean detectConflict(Put put, TransactionResult existingResult) {
        // 1. 检查记录是否存在
        if (existingResult == null) {
            return false; // 无冲突
        }
        
        // 2. 检查事务状态
        if (existingResult.isCommitted()) {
            return true; // 已提交记录冲突
        }
        
        // 3. 检查是否为同一事务
        if (existingResult.getId().equals(put.getTransactionId())) {
            return false; // 同一事务无冲突
        }
        
        // 4. 检查版本号
        if (existingResult.getVersion() >= put.getVersion()) {
            return true; // 版本冲突
        }
        
        return false;
    }
}
```

#### 8.3.2 写偏斜检测

```java
public class WriteSkewDetector {
    public boolean detectWriteSkew(TransactionContext context) {
        // 检查写偏斜条件：
        // 1. 两个事务读取相同的记录
        // 2. 两个事务修改不同的记录
        // 3. 修改后的记录违反业务约束
        
        Set<Key> readKeys = context.snapshot.getReadSet().keySet();
        Set<Key> writeKeys = context.snapshot.getWriteSet().keySet();
        
        // 检查读写集合是否有重叠
        for (Key readKey : readKeys) {
            if (writeKeys.contains(readKey)) {
                return true; // 存在写偏斜
            }
        }
        
        return false;
    }
}
```

---

## 9. 性能优化机制

### 9.1 组提交优化

#### 9.1.1 组提交协调器

```java
public class CoordinatorGroupCommitter {
    private final Map<String, GroupCommitQueue> queues = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler;
    
    public CompletableFuture<Void> commitAsync(String transactionId, 
                                            List<Mutation> mutations) {
        // 1. 确定组ID
        String groupId = determineGroupId(mutations);
        
        // 2. 获取或创建组提交队列
        GroupCommitQueue queue = queues.computeIfAbsent(groupId, 
            k -> new GroupCommitQueue(k, scheduler));
        
        // 3. 添加到队列
        return queue.addTransaction(transactionId, mutations);
    }
    
    private String determineGroupId(List<Mutation> mutations) {
        // 基于分区键确定组ID
        if (mutations.isEmpty()) {
            return UUID.randomUUID().toString();
        }
        
        Key partitionKey = mutations.get(0).getPartitionKey();
        return partitionKey.toString();
    }
}
```

#### 9.1.2 组提交队列

```java
public class GroupCommitQueue {
    private final String groupId;
    private final Queue<PendingTransaction> pendingTransactions = new ConcurrentLinkedQueue<>();
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean processing = new AtomicBoolean(false);
    
    public CompletableFuture<Void> addTransaction(String transactionId, 
                                                List<Mutation> mutations) {
        PendingTransaction pending = new PendingTransaction(transactionId, mutations);
        pendingTransactions.offer(pending);
        
        // 尝试触发处理
        tryProcess();
        
        return pending.getFuture();
    }
    
    private void tryProcess() {
        if (processing.compareAndSet(false, true)) {
            scheduler.schedule(this::processBatch, 10, TimeUnit.MILLISECONDS);
        }
    }
    
    private void processBatch() {
        try {
            List<PendingTransaction> batch = new ArrayList<>();
            PendingTransaction transaction;
            
            // 收集批次
            while ((transaction = pendingTransactions.poll()) != null && 
                   batch.size() < MAX_BATCH_SIZE) {
                batch.add(transaction);
            }
            
            if (!batch.isEmpty()) {
                // 执行组提交
                executeGroupCommit(batch);
            }
        } finally {
            processing.set(false);
            
            // 如果还有待处理事务，继续处理
            if (!pendingTransactions.isEmpty()) {
                tryProcess();
            }
        }
    }
}
```

### 9.2 批量操作优化

#### 9.2.1 批量读取

```java
public class BatchReader {
    public Map<Key, Optional<Result>> batchRead(List<Get> gets) throws ExecutionException {
        Map<Key, Optional<Result>> results = new HashMap<>();
        
        // 按表分组
        Map<String, List<Get>> groupedGets = gets.stream()
            .collect(Collectors.groupingBy(this::getTableKey));
        
        // 并行读取每个表
        List<Future<Map<Key, Optional<Result>>>> futures = new ArrayList<>();
        for (Map.Entry<String, List<Get>> entry : groupedGets.entrySet()) {
            futures.add(executorService.submit(() -> 
                readTable(entry.getValue())));
        }
        
        // 合并结果
        for (Future<Map<Key, Optional<Result>>> future : futures) {
            results.putAll(future.get());
        }
        
        return results;
    }
    
    private Map<Key, Optional<Result>> readTable(List<Get> gets) throws ExecutionException {
        // 使用存储的批量读取接口
        return storage.batchGet(gets).stream()
            .collect(Collectors.toMap(
                result -> new Key(result.getPartitionKey(), result.getClusteringKey().orElse(null)),
                Optional::of
            ));
    }
}
```

#### 9.2.2 批量写入

```java
public class BatchWriter {
    public void batchWrite(List<Mutation> mutations) throws ExecutionException {
        // 按表和分区键分组
        Map<String, Map<Key, List<Mutation>>> groupedMutations = mutations.stream()
            .collect(Collectors.groupingBy(
                this::getTableKey,
                Collectors.groupingBy(Mutation::getPartitionKey)
            ));
        
        // 并行写入每个分区
        List<Future<Void>> futures = new ArrayList<>();
        for (Map.Entry<String, Map<Key, List<Mutation>>> tableEntry : groupedMutations.entrySet()) {
            for (Map.Entry<Key, List<Mutation>> partitionEntry : tableEntry.getValue().entrySet()) {
                futures.add(executorService.submit(() -> {
                    storage.mutate(partitionEntry.getValue());
                    return null;
                }));
            }
        }
        
        // 等待所有写入完成
        for (Future<Void> future : futures) {
            try {
                future.get();
            } catch (Exception e) {
                throw new ExecutionException("Batch write failed", e);
            }
        }
    }
}
```

### 9.3 缓存优化

#### 9.3.1 结果缓存

```java
public class ResultCache {
    private final Cache<Key, Optional<TransactionResult>> cache;
    
    public ResultCache(long maxSize, long expireAfterAccess) {
        this.cache = Caffeine.newBuilder()
            .maximumSize(maxSize)
            .expireAfterAccess(expireAfterAccess, TimeUnit.MILLISECONDS)
            .build();
    }
    
    public Optional<TransactionResult> get(Key key) {
        return cache.getIfPresent(key);
    }
    
    public void put(Key key, Optional<TransactionResult> result) {
        cache.put(key, result);
    }
    
    public void invalidate(Key key) {
        cache.invalidate(key);
    }
    
    public void invalidateAll() {
        cache.invalidateAll();
    }
}
```

#### 9.3.2 元数据缓存

```java
public class MetadataCache {
    private final Cache<String, TableMetadata> metadataCache;
    
    public MetadataCache() {
        this.metadataCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(1, TimeUnit.HOURS)
            .build();
    }
    
    public TableMetadata getTableMetadata(String namespace, String table) 
            throws ExecutionException {
        String key = namespace + "." + table;
        return metadataCache.get(key, k -> {
            // 从存储加载元数据
            return storage.getTableMetadata(namespace, table);
        });
    }
    
    public void invalidateTableMetadata(String namespace, String table) {
        String key = namespace + "." + table;
        metadataCache.invalidate(key);
    }
}
```

---

## 10. 隔离级别实现

### 10.1 隔离级别定义

```java
public enum Isolation {
    READ_COMMITTED(1),  // 读已提交
    SNAPSHOT(2),        // 快照隔离
    SERIALIZABLE(3);    // 串行化
    
    private final int id;
    
    Isolation(int id) {
        this.id = id;
    }
    
    public int get() {
        return id;
    }
    
    public static Isolation getInstance(int id) {
        for (Isolation isolation : Isolation.values()) {
            if (isolation.get() == id) {
                return isolation;
            }
        }
        throw new IllegalArgumentException("Invalid isolation level ID: " + id);
    }
}
```

### 10.2 读已提交实现

```java
public class ReadCommittedHandler {
    public Optional<Result> get(Get get, TransactionContext context) throws CrudException {
        // 直接从存储读取，不使用快照
        Optional<Result> result = storage.get(get);
        
        if (result.isPresent()) {
            TransactionResult transactionResult = new TransactionResult(result.get());
            
            // 只返回已提交的记录
            if (transactionResult.isCommitted() || transactionResult.isDeemedAsCommitted()) {
                return result;
            }
        }
        
        return Optional.empty();
    }
    
    public List<Result> scan(Scan scan, TransactionContext context) throws CrudException {
        List<Result> results = storage.scan(scan);
        
        // 过滤未提交的记录
        return results.stream()
            .filter(result -> {
                TransactionResult transactionResult = new TransactionResult(result);
                return transactionResult.isCommitted() || transactionResult.isDeemedAsCommitted();
            })
            .collect(Collectors.toList());
    }
}
```

### 10.3 快照隔离实现

```java
public class SnapshotIsolationHandler {
    public Optional<Result> get(Get get, TransactionContext context) throws CrudException {
        // 1. 检查快照
        Optional<TransactionResult> snapshotResult = context.snapshot.get(get);
        if (snapshotResult.isPresent()) {
            return Optional.of(snapshotResult.get());
        }
        
        // 2. 从存储读取
        Optional<Result> storageResult = storage.get(get);
        if (!storageResult.isPresent()) {
            return Optional.empty();
        }
        
        // 3. 创建事务结果
        TransactionResult transactionResult = new TransactionResult(storageResult.get());
        
        // 4. 检查可见性
        if (isVisible(transactionResult, context)) {
            // 5. 更新快照
            context.snapshot.put(get, transactionResult);
            return Optional.of(transactionResult);
        }
        
        return Optional.empty();
    }
    
    private boolean isVisible(TransactionResult result, TransactionContext context) {
        // 快照隔离的可见性规则
        if (result.isCommitted() || result.isDeemedAsCommitted()) {
            return true;
        }
        
        if (result.getState() == TransactionState.PREPARED) {
            return result.getId().equals(context.transactionId);
        }
        
        return false;
    }
}
```

### 10.4 串行化实现

```java
public class SerializableHandler {
    public void validate(TransactionContext context) throws ValidationException {
        // 串行化需要验证阶段确保可串行化
        
        // 1. 检查写偏斜
        if (detectWriteSkew(context)) {
            throw new ValidationConflictException("Write skew detected", context.transactionId);
        }
        
        // 2. 检查幻读
        if (detectPhantomReads(context)) {
            throw new ValidationConflictException("Phantom read detected", context.transactionId);
        }
        
        // 3. 验证读取的记录是否仍然有效
        validateReadSet(context);
    }
    
    private void validateReadSet(TransactionContext context) throws ValidationException {
        for (Map.Entry<Snapshot.Key, Optional<TransactionResult>> entry : 
             context.snapshot.getReadSet().entrySet()) {
            
            Snapshot.Key key = entry.getKey();
            Optional<TransactionResult> snapshotResult = entry.getValue();
            
            // 重新读取记录
            Optional<TransactionResult> currentResult = readCurrent(key);
            
            if (!snapshotResult.equals(currentResult)) {
                throw new ValidationConflictException(
                    "Read set validation failed for key: " + key, context.transactionId);
            }
        }
    }
    
    private boolean detectWriteSkew(TransactionContext context) {
        // 实现写偏斜检测逻辑
        Set<Key> readKeys = context.snapshot.getReadSet().keySet();
        Set<Key> writeKeys = context.snapshot.getWriteSet().keySet();
        
        // 检查读写集合是否有重叠
        return readKeys.stream().anyMatch(writeKeys::contains);
    }
    
    private boolean detectPhantomReads(TransactionContext context) {
        // 实现幻读检测逻辑
        for (Map.Entry<Scan, LinkedHashMap<Key, TransactionResult>> entry : 
             context.snapshot.getScanSet().entrySet()) {
            
            Scan scan = entry.getKey();
            Map<Key, TransactionResult> originalResults = entry.getValue();
            
            // 重新执行扫描
            List<TransactionResult> currentResults = executeScan(scan);
            
            // 比较结果
            if (originalResults.size() != currentResults.size()) {
                return true;
            }
            
            for (TransactionResult result : currentResults) {
                Key key = new Key(result);
                if (!originalResults.containsKey(key)) {
                    return true;
                }
            }
        }
        
        return false;
    }
}
```

---

## 11. 错误处理与容错机制

### 11.1 异常层次结构

```java
// 基础异常
public class TransactionException extends Exception {
    private final String transactionId;
    
    public TransactionException(String message, String transactionId) {
        super(message);
        this.transactionId = transactionId;
    }
    
    public Optional<String> getTransactionId() {
        return Optional.ofNullable(transactionId);
    }
}

// 提交异常
public class CommitException extends TransactionException {
    public CommitException(String message, String transactionId) {
        super(message, transactionId);
    }
}

public class CommitConflictException extends CommitException {
    public CommitConflictException(String message, String transactionId) {
        super(message, transactionId);
    }
}

// 未知状态异常
public class UnknownTransactionStatusException extends TransactionException {
    public UnknownTransactionStatusException(String message, String transactionId) {
        super(message, transactionId);
    }
}
```

### 11.2 重试机制

```java
public class RetryHandler {
    private static final int MAX_RETRY_COUNT = 3;
    private static final long BASE_DELAY_MS = 100;
    
    public <T> T executeWithRetry(Supplier<T> operation, String operationName) 
            throws TransactionException {
        int retryCount = 0;
        Exception lastException = null;
        
        while (retryCount < MAX_RETRY_COUNT) {
            try {
                return operation.get();
            } catch (RetriableException e) {
                lastException = e;
                retryCount++;
                
                if (retryCount < MAX_RETRY_COUNT) {
                    long delay = BASE_DELAY_MS * (1L << retryCount); // 指数退避
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new TransactionException("Interrupted during retry", null);
                    }
                }
            }
        }
        
        throw new TransactionException(
            "Operation failed after " + MAX_RETRY_COUNT + " retries: " + operationName, null);
    }
}
```

### 11.3 断路器模式

```java
public class CircuitBreaker {
    private enum State { CLOSED, OPEN, HALF_OPEN }
    
    private volatile State state = State.CLOSED;
    private final int failureThreshold;
    private final long timeoutMillis;
    private int failureCount = 0;
    private long lastFailureTime = 0;
    
    public CircuitBreaker(int failureThreshold, long timeoutMillis) {
        this.failureThreshold = failureThreshold;
        this.timeoutMillis = timeoutMillis;
    }
    
    public <T> T execute(Supplier<T> operation) throws Exception {
        if (state == State.OPEN) {
            if (System.currentTimeMillis() - lastFailureTime > timeoutMillis) {
                state = State.HALF_OPEN;
            } else {
                throw new CircuitBreakerOpenException("Circuit breaker is open");
            }
        }
        
        try {
            T result = operation.get();
            onSuccess();
            return result;
        } catch (Exception e) {
            onFailure();
            throw e;
        }
    }
    
    private void onSuccess() {
        failureCount = 0;
        state = State.CLOSED;
    }
    
    private void onFailure() {
        failureCount++;
        lastFailureTime = System.currentTimeMillis();
        
        if (failureCount >= failureThreshold) {
            state = State.OPEN;
        }
    }
}
```

### 11.4 超时处理

```java
public class TimeoutHandler {
    private final long timeoutMillis;
    private final ScheduledExecutorService scheduler;
    
    public TimeoutHandler(long timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
        this.scheduler = Executors.newScheduledThreadPool(1);
    }
    
    public <T> CompletableFuture<T> executeWithTimeout(Supplier<CompletableFuture<T>> operation) {
        CompletableFuture<T> future = operation.get();
        
        // 设置超时
        CompletableFuture<T> timeoutFuture = new CompletableFuture<>();
        ScheduledFuture<?> timeoutTask = scheduler.schedule(() -> {
            timeoutFuture.completeExceptionally(new TimeoutException(
                "Operation timed out after " + timeoutMillis + " ms"));
        }, timeoutMillis, TimeUnit.MILLISECONDS);
        
        // 竞争完成或超时
        future.whenComplete((result, throwable) -> {
            timeoutTask.cancel(false);
            if (throwable == null) {
                timeoutFuture.complete(result);
            } else {
                timeoutFuture.completeExceptionally(throwable);
            }
        });
        
        return timeoutFuture;
    }
}
```

---

## 12. 总结与设计优势

### 12.1 核心设计优势

1. **无单点故障**
   - 协调器状态分布式存储
   - 懒恢复机制确保系统可用性
   - 多副本协调器表提供高可用性

2. **强一致性保证**
   - 基于共识的严格一致性
   - 线性化协调器操作
   - 原子性事务提交

3. **高性能设计**
   - 组提交优化减少协调器开销
   - 并行执行提高吞吐量
   - 批量操作减少网络开销

4. **灵活的隔离级别**
   - 支持READ_COMMITTED、SNAPSHOT、SERIALIZABLE
   - 可根据业务需求选择合适级别
   - 验证机制确保串行化语义

5. **完善的容错机制**
   - 自动故障检测和恢复
   - 重试机制处理临时故障
   - 断路器模式防止级联故障

### 12.2 技术创新点

1. **共识提交协议**
   - 改进的两阶段提交协议
   - 避免传统2PC的单点故障
   - 支持跨存储系统的事务

2. **全局可见性机制**
   - 事务元数据控制可见性
   - 多版本并发控制实现
   - 前像数据支持回滚

3. **懒恢复策略**
   - 按需恢复减少开销
   - 超时机制自动清理
   - 并行恢复提高效率

4. **组提交优化**
   - 批量处理减少协调器写入
   - 延迟处理支持特殊情况
   - 动态分组适应负载变化

### 12.3 适用场景

1. **微服务架构**
   - 跨服务数据一致性
   - 分布式事务管理
   - 服务间协调

2. **金融系统**
   - 强一致性要求
   - 事务完整性保证
   - 高可用性需求

3. **电商系统**
   - 订单和库存一致性
   - 支付事务处理
   - 用户体验优化

4. **物联网平台**
   - 设备数据一致性
   - 分布式协调
   - 故障容错

### 12.4 未来发展方向

1. **性能优化**
   - 更智能的组提交策略
   - 自适应批量大小调整
   - 缓存策略优化

2. **功能扩展**
   - 支持更多隔离级别
   - 分布式死锁检测
   - 事务优先级管理

3. **运维支持**
   - 事务监控和追踪
   - 性能指标收集
   - 自动化故障诊断

4. **生态集成**
   - 更多存储后端支持
   - 云原生部署优化
   - 标准协议兼容

ScalarDB的分布式事务实现通过创新的设计和精心的工程实现，为分布式系统提供了可靠的事务处理能力，是现代分布式数据库技术的重要贡献。