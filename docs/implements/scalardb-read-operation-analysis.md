# ScalarDB读操作处理分析

## 使用代码
```java
// ScalarDB 在读操作时使用如下 api
DistributedTransaction transaction = manager.begin();
Optional<Result> result = transaction.get(get);
List<Result> results = transaction.scan(scan);
Scanner scanner = transaction.getScanner(scan);
```

## 总体流程
```km
读操作处理流程
    接收读操作请求(Get/Scan)
    获取表元数据信息
    判断是否需要快照读取
        如果需要快照读取:
            检查快照中是否已有结果
            如果没有: 从存储读取数据
            处理未提交记录(懒恢复)
            将结果存入快照
            返回快照中的结果
        如果不需要快照读取:
            直接从存储读取数据
            处理未提交记录(懒恢复)
            合并快照中的写操作
            返回合并后的结果
    对于Scan操作:
        验证读写操作无重叠
        返回扫描结果
    对于Scanner:
        创建存储扫描器或快照扫描器
        支持流式读取
    返回结果给调用方
```

### 调用链路
```
ConsensusCommit.get()
  ├── CrudHandler.get()
  │   ├── 获取表元数据
  │   ├── 判断是否需要快照读取
  │   ├── readUnread() (如果需要快照)
  │   │   └── read()
  │   │       ├── getFromStorage() - 从存储读取
  │   │       ├── executeRecovery() - 懒恢复(如果需要)
  │   │       ├── putIntoReadSetInSnapshot() - 存入读集合
  │   │       └── putIntoGetSetInSnapshot() - 存入Get集合
  │   └── snapshot.getResult() - 从快照获取结果
  └── 返回FilteredResult

ConsensusCommit.scan()
  ├── CrudHandler.scan()
  │   ├── 获取表元数据
  │   ├── scanInternal()
  │   │   ├── 检查快照中是否已有结果
  │   │   ├── scanFromStorage() - 从存储扫描
  │   │   ├── processScanResult() - 处理每个扫描结果
  │   │   │   ├── executeRecovery() - 懒恢复(如果需要)
  │   │   │   └── putIntoReadSetInSnapshot() - 存入读集合
  │   │   └── putIntoScanSetInSnapshot() - 存入Scan集合
  │   └── verifyNoOverlap() - 验证读写操作无重叠
  └── 返回FilteredResult列表

ConsensusCommit.getScanner()
  ├── CrudHandler.getScanner()
  │   ├── 获取表元数据
  │   ├── 检查快照中是否已有结果
  │   ├── 创建ConsensusCommitStorageScanner或ConsensusCommitSnapshotScanner
  │   └── 将扫描器加入上下文
  └── 返回Scanner实例
```

## 相关类详细解释

### CrudHandler
CRUD操作处理器，负责处理事务中的读写操作。

```java
@ThreadSafe
public class CrudHandler {
  private static final Logger logger = LoggerFactory.getLogger(CrudHandler.class);
  // 分布式存储接口
  private final DistributedStorage storage;
  // 恢复执行器
  private final RecoveryExecutor recoveryExecutor;
  // 事务表元数据管理器
  private final TransactionTableMetadataManager tableMetadataManager;
  // 是否包含元数据标志
  private final boolean isIncludeMetadataEnabled;
  // 变更条件验证器
  private final MutationConditionsValidator mutationConditionsValidator;
  // 并行执行器
  private final ParallelExecutor parallelExecutor;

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
      // 如果需要快照读取
      readUnread(key, get, context, metadata);
      return context.snapshot.getResult(key, get)
          .map(r -> new FilteredResult(r, get.getProjections(), metadata, isIncludeMetadataEnabled));
    } else {
      // 如果不需要快照读取
      Optional<TransactionResult> result = read(key, get, context, metadata);
      return context.snapshot.mergeResult(key, result, get.getConjunctions())
          .map(r -> new FilteredResult(r, get.getProjections(), metadata, isIncludeMetadataEnabled));
    }
  }

  // 处理Scan操作
  public List<Result> scan(Scan scan, TransactionContext context) throws CrudException {
    TableMetadata metadata = getTableMetadata(scan, context.transactionId);
    LinkedHashMap<Snapshot.Key, TransactionResult> results = scanInternal(scan, context, metadata);
    verifyNoOverlap(scan, results, context);
    return results.values().stream()
        .map(r -> new FilteredResult(r, scan.getProjections(), metadata, isIncludeMetadataEnabled))
        .collect(Collectors.toList());
  }

  // 处理Scanner创建
  public TransactionCrudOperable.Scanner getScanner(Scan scan, TransactionContext context)
      throws CrudException {
    TableMetadata metadata = getTableMetadata(scan, context.transactionId);
    ConsensusCommitScanner scanner;
    Optional<LinkedHashMap<Snapshot.Key, TransactionResult>> resultsInSnapshot = 
        context.snapshot.getResults(scan);
    
    if (resultsInSnapshot.isPresent()) {
      // 如果快照中已有结果，创建快照扫描器
      scanner = new ConsensusCommitSnapshotScanner(scan, context, metadata, resultsInSnapshot.get());
    } else {
      // 否则创建存储扫描器
      scanner = new ConsensusCommitStorageScanner(scan, context, metadata);
    }

    context.scanners.add(scanner);
    return scanner;
  }

  // 从存储读取数据
  @VisibleForTesting
  Optional<TransactionResult> read(
      @Nullable Snapshot.Key key, Get get, TransactionContext context, TableMetadata metadata)
      throws CrudException {
    // 从存储获取数据
    Optional<TransactionResult> result = getFromStorage(get, metadata, context.transactionId);
    
    if (result.isPresent() && !result.get().isCommitted()) {
      // 如果记录未提交，执行懒恢复
      if (key == null) {
        // 对于使用二级索引的Get，从结果创建key
        key = new Snapshot.Key(get, result.get(), metadata);
      }
      result = executeRecovery(key, get, result.get(), context);
    }

    // 检查条件是否满足
    if (!get.getConjunctions().isEmpty()) {
      result = result.filter(r -> 
          ScalarDbUtils.columnsMatchAnyOfConjunctions(r.getColumns(), get.getConjunctions()));
    }

    // 将结果存入快照
    if (result.isPresent() || get.getConjunctions().isEmpty()) {
      if (key != null) {
        putIntoReadSetInSnapshot(key, result, context);
      } else {
        // 对于使用二级索引的Get
        if (result.isPresent()) {
          key = new Snapshot.Key(get, result.get(), metadata);
          putIntoReadSetInSnapshot(key, result, context);
        }
      }
    }
    putIntoGetSetInSnapshot(get, result, context);
    return result;
  }

  // 执行懒恢复
  private Optional<TransactionResult> executeRecovery(
      Snapshot.Key key, Selection selection, TransactionResult result, TransactionContext context)
      throws CrudException {
    RecoveryExecutor.RecoveryType recoveryType;
    if (context.isolation == Isolation.READ_COMMITTED) {
      // 在READ_COMMITTED隔离级别下
      if (context.readOnly) {
        // 只读模式：不恢复记录，返回已提交结果
        recoveryType = RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_NOT_RECOVER;
      } else {
        // 读写模式：恢复记录并返回已提交结果
        recoveryType = RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER;
      }
    } else {
      // 在SNAPSHOT或SERIALIZABLE隔离级别下，总是恢复记录并返回最新结果
      recoveryType = RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER;
    }

    RecoveryExecutor.Result recoveryResult = 
        recoveryExecutor.execute(key, selection, result, context.transactionId, recoveryType);
    context.recoveryResults.add(recoveryResult);
    return recoveryResult.recoveredResult;
  }
}
```

### ConsensusCommitStorageScanner
基于存储的扫描器实现，支持流式读取。

```java
@NotThreadSafe
private class ConsensusCommitStorageScanner extends AbstractTransactionCrudOperableScanner
    implements ConsensusCommitScanner {

  private final Scan scan;
  private final TransactionContext context;
  private final TableMetadata metadata;
  private final Scanner scanner;

  @Nullable private final LinkedHashMap<Snapshot.Key, TransactionResult> results;
  private final AtomicInteger scanCount = new AtomicInteger();
  private final AtomicBoolean fullyScanned = new AtomicBoolean();
  private final AtomicBoolean closed = new AtomicBoolean();

  // 读取下一个结果
  @Override
  public Optional<Result> one() throws CrudException {
    if (fullyScanned.get()) {
      return Optional.empty();
    }

    try {
      while (true) {
        Optional<Result> r = scanner.one();
        if (!r.isPresent()) {
          fullyScanned.set(true);
          return Optional.empty();
        }

        Snapshot.Key key = new Snapshot.Key(scan, r.get(), metadata);
        TransactionResult result = new TransactionResult(r.get());

        // 处理扫描结果
        Optional<TransactionResult> processedScanResult = 
            processScanResult(key, scan, result, context);
        if (!processedScanResult.isPresent()) {
          continue;
        }

        if (results != null) {
          results.put(key, processedScanResult.get());
        }
        scanCount.incrementAndGet();

        // 检查是否达到限制
        if (scan.getLimit() > 0 && scanCount.get() >= scan.getLimit()) {
          fullyScanned.set(true);
        }

        return Optional.of(new FilteredResult(
            processedScanResult.get(), scan.getProjections(), metadata, isIncludeMetadataEnabled));
      }
    } catch (ExecutionException e) {
      closeScanner();
      throw new CrudException(
          CoreError.CONSENSUS_COMMIT_SCANNING_RECORDS_FROM_STORAGE_FAILED.buildMessage(e.getMessage()),
          e, context.transactionId);
    } catch (CrudException e) {
      closeScanner();
      throw e;
    }
  }

  // 读取所有结果
  @Override
  public List<Result> all() throws CrudException {
    List<Result> results = new ArrayList<>();
    while (true) {
      Optional<Result> result = one();
      if (!result.isPresent()) {
        break;
      }
      results.add(result.get());
    }
    return results;
  }

  // 关闭扫描器
  @Override
  public void close() {
    if (closed.get()) {
      return;
    }
    closeScanner();

    if (fullyScanned.get()) {
      // 如果扫描器已完全扫描，将结果存入scan集合
      putIntoScanSetInSnapshot(scan, results, context);
    } else {
      // 如果扫描器未完全扫描，将结果存入scanner集合
      putIntoScannerSetInSnapshot(scan, results, context);
    }
    verifyNoOverlap(scan, results, context);
  }
}
```

### ConsensusCommitSnapshotScanner
基于快照的扫描器实现，从快照中读取数据。

```java
@NotThreadSafe
private class ConsensusCommitSnapshotScanner extends AbstractTransactionCrudOperableScanner
    implements ConsensusCommitScanner {

  private final Scan scan;
  private final TransactionContext context;
  private final TableMetadata metadata;
  private final Iterator<Map.Entry<Snapshot.Key, TransactionResult>> resultsIterator;
  private final LinkedHashMap<Snapshot.Key, TransactionResult> results = new LinkedHashMap<>();
  private boolean closed;

  // 读取下一个结果
  @Override
  public Optional<Result> one() {
    if (!resultsIterator.hasNext()) {
      return Optional.empty();
    }

    Map.Entry<Snapshot.Key, TransactionResult> entry = resultsIterator.next();
    results.put(entry.getKey(), entry.getValue());

    return Optional.of(new FilteredResult(
        entry.getValue(), scan.getProjections(), metadata, isIncludeMetadataEnabled));
  }

  // 读取所有结果
  @Override
  public List<Result> all() {
    List<Result> results = new ArrayList<>();
    while (true) {
      Optional<Result> result = one();
      if (!result.isPresent()) {
        break;
      }
      results.add(result.get());
    }
    return results;
  }

  // 关闭扫描器
  @Override
  public void close() {
    closed = true;
    verifyNoOverlap(scan, results, context);
  }
}
```

### FilteredResult
过滤结果类，根据投影列过滤返回的数据。

```java
public class FilteredResult implements Result {
  private final Result result;
  private final Set<String> projections;
  private final TableMetadata metadata;
  private final boolean includeMetadata;

  public FilteredResult(
      Result result,
      Set<String> projections,
      TableMetadata metadata,
      boolean includeMetadata) {
    this.result = result;
    this.projections = projections;
    this.metadata = metadata;
    this.includeMetadata = includeMetadata;
  }

  // 获取列值，只返回投影列中指定的列
  @Override
  public <T> Optional<T> getValue(String columnName) {
    if (!projections.isEmpty() && !projections.contains(columnName)) {
      return Optional.empty();
    }
    return result.getValue(columnName);
  }

  // 获取所有列，但只包含投影列
  @Override
  public Map<String, Column<?>> getColumns() {
    if (projections.isEmpty()) {
      return includeMetadata ? result.getColumns() : filterMetadata(result.getColumns());
    }
    return result.getColumns().entrySet().stream()
        .filter(e -> projections.contains(e.getKey()))
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
  }

  // 过滤元数据列
  private Map<String, Column<?>> filterMetadata(Map<String, Column<?>> columns) {
    return columns.entrySet().stream()
        .filter(e -> !ConsensusCommitUtils.isTransactionMetaColumn(e.getKey(), metadata))
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
  }
}
```

## 关键机制分析

### 1. 快照读取机制
- 在SNAPSHOT和SERIALIZABLE隔离级别下，需要快照读取
- 快照读取确保事务看到一致的数据视图
- 读取的数据会被缓存在快照中，后续相同读取直接从快照获取

### 2. 懒恢复(Lazy Recovery)机制
- 当读取到未提交的记录时，触发懒恢复
- 根据隔离级别和事务模式决定恢复策略:
  - READ_COMMITTED只读模式：不恢复，返回已提交结果
  - READ_COMMITTED读写模式：恢复并返回已提交结果
  - SNAPSHOT/SERIALIZABLE：恢复并返回最新结果

### 3. 读写重叠验证
- 防止事务先写后读导致的不一致结果
- 例如：插入记录后扫描，应包含新插入的记录
- 删除记录后扫描，不应包含已删除的记录

### 4. 条件处理
- 支持带条件的读操作
- 读取后需要验证记录当前状态是否仍满足条件
- 不满足条件的记录会被过滤掉

### 5. 投影列优化
- FilteredResult只返回请求的列
- 减少网络传输和内存使用
- 自动过滤事务元数据列

### 6. 流式扫描支持
- Scanner接口支持流式读取大量数据
- ConsensusCommitStorageScanner直接从存储流式读取
- ConsensusCommitSnapshotScanner从快照流式读取

### 7. 并行处理
- 隐式预读操作可以并行执行
- 提高读取性能

## 总结

ScalarDB的读操作处理机制设计精巧，通过快照机制保证一致性，通过懒恢复处理未提交记录，通过重叠验证防止异常情况，通过投影优化性能，通过流式扫描支持大数据量读取。这些机制协同工作，为分布式事务提供了强大而灵活的读取能力。