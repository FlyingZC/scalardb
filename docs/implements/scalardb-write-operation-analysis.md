# ScalarDB写操作处理分析

## 使用代码
```java
// ScalarDB 在写操作时使用如下 api
DistributedTransaction transaction = manager.begin();
transaction.put(put);
transaction.delete(delete);
transaction.insert(insert);
transaction.update(update);
transaction.upsert(upsert);
```

## 总体流程
```km
写操作处理流程
    接收写操作请求(Put/Delete/Insert/Update/Upsert)
    转换为Put或Delete操作
    获取表元数据信息
    创建Snapshot.Key对象
    检查条件操作
        如果有条件且未启用隐式预读: 抛出异常
        如果有条件且记录未读: 执行预读
        验证条件是否满足
    将操作加入快照
        对于Put: 加入writeSet
        对于Delete: 加入deleteSet
    在事务提交时
        使用PrepareMutationComposer准备记录
        使用CommitMutationComposer提交记录
        或使用RollbackMutationComposer回滚记录
```

### 调用链路
```
ConsensusCommit.put()
  ├── CrudHandler.put()
  │   ├── 获取表元数据
  │   ├── 创建Snapshot.Key
  │   ├── 检查条件操作
  │   │   ├── 检查是否需要隐式预读
  │   │   ├── 执行预读(如果需要)
  │   │   └── 验证条件是否满足
  │   └── snapshot.putIntoWriteSet() - 加入写集合

ConsensusCommit.delete()
  ├── CrudHandler.delete()
  │   ├── 获取表元数据
  │   ├── 创建Snapshot.Key
  │   ├── 检查条件操作
  │   │   ├── 执行预读(如果需要)
  │   │   └── 验证条件是否满足
  │   └── snapshot.putIntoDeleteSet() - 加入删除集合

ConsensusCommit.commit()
  ├── CommitHandler.commit()
  │   ├── prepareRecords() - 准备记录
  │   │   └── PrepareMutationComposer - 构建准备操作
  │   ├── validateRecords() - 验证记录(可串行化隔离)
  │   ├── commitState() - 提交状态到协调器
  │   └── commitRecords() - 提交记录
  │       └── CommitMutationComposer - 构建提交操作

ConsensusCommit.rollback()
  ├── CommitHandler.rollbackRecords()
  │   └── RollbackMutationComposer - 构建回滚操作
```

## 相关类详细解释

### CrudHandler中的写操作处理
处理Put和Delete操作的核心逻辑。

```java
@ThreadSafe
public class CrudHandler {
  // 处理Put操作
  public void put(Put put, TransactionContext context) throws CrudException {
    TableMetadata metadata = getTableMetadata(put, context.transactionId);
    Snapshot.Key key = new Snapshot.Key(put);

    // 检查条件操作
    if (put.getCondition().isPresent() && 
        (!isImplicitPreReadEnabled(put) && !context.snapshot.containsKeyInReadSet(key))) {
      throw new IllegalArgumentException(
          CoreError.CONSENSUS_COMMIT_PUT_CANNOT_HAVE_CONDITION_WHEN_TARGET_RECORD_UNREAD_AND_IMPLICIT_PRE_READ_DISABLED.buildMessage(put));
    }

    if (put.getCondition().isPresent()) {
      // 如果有条件且启用隐式预读，先读取记录
      if (isImplicitPreReadEnabled(put) && !context.snapshot.containsKeyInReadSet(key)) {
        read(key, createGet(key), context, metadata);
      }
      // 验证条件是否满足
      mutationConditionsValidator.checkIfConditionIsSatisfied(
          put, context.snapshot.getResult(key).orElse(null), context.transactionId);
    }

    // 将Put操作加入写集合
    context.snapshot.putIntoWriteSet(key, put);
  }

  // 处理Delete操作
  public void delete(Delete delete, TransactionContext context) throws CrudException {
    TableMetadata metadata = getTableMetadata(delete, context.transactionId);
    Snapshot.Key key = new Snapshot.Key(delete);

    if (delete.getCondition().isPresent()) {
      // 对于Delete操作，总是需要先读取记录
      if (!context.snapshot.containsKeyInReadSet(key)) {
        read(key, createGet(key), context, metadata);
      }
      // 验证条件是否满足
      mutationConditionsValidator.checkIfConditionIsSatisfied(
          delete, context.snapshot.getResult(key).orElse(null), context.transactionId);
    }

    // 将Delete操作加入删除集合
    context.snapshot.putIntoDeleteSet(key, delete);
  }

  // 创建Get操作用于预读
  private Get createGet(Snapshot.Key key) {
    GetBuilder.BuildableGet buildableGet = Get.newBuilder()
        .namespace(key.getNamespace())
        .table(key.getTable())
        .partitionKey(key.getPartitionKey());
    key.getClusteringKey().ifPresent(buildableGet::clusteringKey);
    return buildableGet.consistency(Consistency.LINEARIZABLE).build();
  }
}
```

### Snapshot中的写操作管理
维护事务的写集合和删除集合。

```java
@NotThreadSafe
public class Snapshot {
  // 写集合: 存储事务中的写操作
  private final Map<Key, Put> writeSet;
  
  // 删除集合: 存储事务中的删除操作
  private final Map<Key, Delete> deleteSet;

  // 将记录加入写集合
  public void putIntoWriteSet(Key key, Put put) {
    // 检查记录是否已被删除
    if (deleteSet.containsKey(key)) {
      throw new IllegalArgumentException(
          CoreError.CONSENSUS_COMMIT_WRITING_ALREADY_DELETED_DATA_NOT_ALLOWED.buildMessage());
    }
    
    // 检查记录是否已在写集合中
    if (writeSet.containsKey(key)) {
      // 合并写集合中的已有Put和新Put
      Put originalPut = writeSet.get(key);
      PutBuilder.BuildableFromExisting putBuilder = Put.newBuilder(originalPut);
      
      // 合并列值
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
      // 如果记录在写集合中，检查是否为插入模式
      if (isInsertModeEnabled(put)) {
        throw new IllegalArgumentException(
            CoreError.CONSENSUS_COMMIT_DELETING_ALREADY_INSERTED_DATA_NOT_ALLOWED.buildMessage());
      }
      // 从写集合中移除
      writeSet.remove(key);
    }
    deleteSet.put(key, delete);
  }

  // 检查是否有写或删除操作
  public boolean hasWritesOrDeletes() {
    return !writeSet.isEmpty() || !deleteSet.isEmpty();
  }
}
```

### PrepareMutationComposer
准备阶段的变更组合器，构建准备记录的变更操作。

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
      throw new AssertionError("PrepareMutationComposer.add only accepts Put, Delete, or Get");
    }
  }

  // 处理Put操作
  private void add(Put base, @Nullable TransactionResult result) throws ExecutionException {
    PutBuilder.Buildable putBuilder = Put.newBuilder()
        .namespace(base.forNamespace().get())
        .table(base.forTable().get())
        .partitionKey(base.getPartitionKey())
        .consistency(Consistency.LINEARIZABLE);
    
    base.getClusteringKey().ifPresent(putBuilder::clusteringKey);
    base.getColumns().values().forEach(putBuilder::value);

    // 添加事务元数据
    putBuilder.textValue(Attribute.ID, id);
    putBuilder.intValue(Attribute.STATE, TransactionState.PREPARED.get());
    putBuilder.bigIntValue(Attribute.PREPARED_AT, current);

    if (!isInsertModeEnabled(base) && result != null) {
      // 覆盖现有记录
      createBeforeColumns(base, result).forEach(putBuilder::value);
      int version = result.getVersion();
      putBuilder.intValue(Attribute.VERSION, getNextTxVersion(version));

      // 检查记录是否被其他冲突事务中断
      if (result.isDeemedAsCommitted()) {
        putBuilder.condition(
            ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build());
      } else {
        putBuilder.condition(
            ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(result.getId())).build());
      }
    } else {
      // 初始记录或启用插入模式
      putBuilder.intValue(Attribute.VERSION, getNextTxVersion(null));
      putBuilder.condition(ConditionBuilder.putIfNotExists());
    }

    mutations.add(putBuilder.build());
  }

  // 处理Delete操作
  private void add(Delete base, @Nullable TransactionResult result) throws ExecutionException {
    PutBuilder.Buildable putBuilder = Put.newBuilder()
        .namespace(base.forNamespace().get())
        .table(base.forTable().get())
        .partitionKey(base.getPartitionKey())
        .consistency(Consistency.LINEARIZABLE);
    
    base.getClusteringKey().ifPresent(putBuilder::clusteringKey);

    // 添加事务元数据
    putBuilder.textValue(Attribute.ID, id);
    putBuilder.intValue(Attribute.STATE, TransactionState.DELETED.get());
    putBuilder.bigIntValue(Attribute.PREPARED_AT, current);

    if (result != null) {
      createBeforeColumns(base, result).forEach(putBuilder::value);
      int version = result.getVersion();
      putBuilder.intValue(Attribute.VERSION, getNextTxVersion(version));

      // 检查记录是否被其他冲突事务中断
      if (result.isDeemedAsCommitted()) {
        putBuilder.condition(
            ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build());
      } else {
        putBuilder.condition(
            ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(result.getId())).build());
      }
    } else {
      putBuilder.intValue(Attribute.VERSION, getNextTxVersion(null));
      putBuilder.condition(ConditionBuilder.putIfNotExists());
    }

    mutations.add(putBuilder.build());
  }

  // 创建前镜像列
  private List<Column<?>> createBeforeColumns(Mutation base, TransactionResult result)
      throws ExecutionException {
    List<Column<?>> columns = new ArrayList<>();
    for (Column<?> column : result.getColumns().values()) {
      if (isBeforeRequired(base, column.getName())) {
        if (column.getName().equals(Attribute.VERSION) && column.hasNullValue()) {
          // 对于版本列的特殊处理
          columns.add(IntColumn.of(Attribute.BEFORE_VERSION, 0));
        } else {
          columns.add(column.copyWith(Attribute.BEFORE_PREFIX + column.getName()));
        }
      }
    }
    return columns;
  }
}
```

### CommitMutationComposer
提交阶段的变更组合器，构建提交记录的变更操作。

```java
@NotThreadSafe
public class CommitMutationComposer extends AbstractMutationComposer {
  
  @Override
  public void add(Operation base, @Nullable TransactionResult result) throws ExecutionException {
    if (base instanceof Put) {
      add((Put) base, result);
    } else if (base instanceof Delete) {
      add((Delete) base, result);
    } else { // Selection
      assert base instanceof Selection;
      add((Selection) base, result);
    }
  }

  // 处理Put操作
  private void add(Put base, @Nullable TransactionResult result) throws ExecutionException {
    mutations.add(composePut(base, result));
  }

  // 构建提交Put操作
  private Put composePut(Operation base, @Nullable TransactionResult result)
      throws ExecutionException {
    PutBuilder.Buildable putBuilder = Put.newBuilder()
        .namespace(base.forNamespace().get())
        .table(base.forTable().get())
        .partitionKey(getPartitionKey(base, result))
        .condition(
            ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(id))
                .and(ConditionBuilder.column(STATE).isEqualToInt(TransactionState.PREPARED.get()))
                .build())
        .bigIntValue(COMMITTED_AT, current)
        .intValue(STATE, TransactionState.COMMITTED.get())
        .consistency(Consistency.LINEARIZABLE);
    
    getClusteringKey(base, result).ifPresent(putBuilder::clusteringKey);

    // 将前镜像列设置为null
    if (result != null) {
      TransactionTableMetadata transactionTableMetadata =
          getTransactionTableMetadata(tableMetadataManager, base);
      LinkedHashSet<String> beforeImageColumnNames =
          transactionTableMetadata.getBeforeImageColumnNames();
      TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata();
      setBeforeImageColumnsToNull(putBuilder, beforeImageColumnNames, tableMetadata);
    }

    return putBuilder.build();
  }

  // 构建提交Delete操作
  private Delete composeDelete(Operation base, @Nullable TransactionResult result)
      throws ExecutionException {
    DeleteBuilder.Buildable deleteBuilder = Delete.newBuilder()
        .namespace(base.forNamespace().get())
        .table(base.forTable().get())
        .partitionKey(getPartitionKey(base, result))
        .consistency(Consistency.LINEARIZABLE)
        .condition(
            ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(id))
                .and(ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get()))
                .build());
    
    getClusteringKey(base, result).ifPresent(deleteBuilder::clusteringKey);

    return deleteBuilder.build();
  }
}
```

### RollbackMutationComposer
回滚阶段的变更组合器，构建回滚记录的变更操作。

```java
@NotThreadSafe
public class RollbackMutationComposer extends AbstractMutationComposer {
  private final DistributedStorage storage;

  @Override
  public void add(Operation base, @Nullable TransactionResult result) throws ExecutionException {
    TransactionResult latest;
    if (result == null || !Objects.equals(result.getId(), id)) {
      // 对于准备阶段的回滚，需要检查记录的最新状态
      latest = getLatestResult(base, result).orElse(null);
      if (latest == null || !Objects.equals(latest.getId(), id)) {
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
}
```

## 关键机制分析

### 1. 写操作暂存机制
- 写操作不会立即应用到存储，而是暂存在快照的写集合和删除集合中
- 这允许事务在提交前进行验证和回滚
- 支持同一记录的多次写操作合并

### 2. 条件操作处理
- 条件操作需要先读取记录以验证条件
- 支持隐式预读机制，自动读取记录
- 条件验证失败会抛出异常

### 3. 前镜像和后镜像
- 前镜像记录修改前的数据状态，用于回滚
- 后镜像记录修改后的数据状态，用于提交
- 通过属性前缀区分(before_和after_)

### 4. 变更组合器模式
- PrepareMutationComposer构建准备阶段的操作
- CommitMutationComposer构建提交阶段的操作
- RollbackMutationComposer构建回滚阶段的操作
- 统一的接口简化了不同阶段的处理逻辑

### 5. 版本控制
- 每次修改增加版本号
- 版本号用于并发控制和冲突检测
- 支持版本号的特殊处理(如NULL版本)

### 6. 条件更新
- 使用条件更新确保原子性
- 准备阶段检查记录状态
- 提交阶段验证准备状态
- 回滚阶段验证事务ID和状态

### 7. 隐式预读优化
- 对于带条件的写操作，自动读取记录
- 避免用户手动预读的繁琐
- 提高API的易用性

## 总结

ScalarDB的写操作处理机制通过暂存、镜像、版本控制和条件更新等技术，实现了分布式事务的ACID特性。变更组合器模式优雅地处理了事务的不同阶段，隐式预读优化了用户体验，整体设计既保证了正确性，又提供了良好的性能。