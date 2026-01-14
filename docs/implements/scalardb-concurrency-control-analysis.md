# ScalarDB并发控制机制分析

## 使用代码
```java
// ScalarDB 在并发控制时使用如下机制
DistributedTransaction transaction1 = manager.begin();
DistributedTransaction transaction2 = manager.begin();

// 事务1写入记录
transaction1.put(put);

// 事务2尝试写入相同记录
transaction2.put(putWithCondition);  // 可能抛出CommitConflictException

// 事务1提交
transaction1.commit();

// 事务2提交(可能失败)
transaction2.commit();  // 可能抛出CommitConflictException
```

## 总体流程
```km
并发控制流程
    写-写冲突检测
        准备阶段使用条件更新
        检查记录的事务ID和状态
        如果记录被其他事务修改:抛出NoMutationException
        转换为CommitConflictException

    读-写冲突检测
        快照隔离级别:读取时保存记录版本
        写入时检查版本是否变化
        可串行化隔离级别:验证阶段重新检查

    写-读冲突检测
        快照隔离级别:允许读取已提交但未验证的数据
        可串行化隔离级别:验证阶段检查反依赖

    条件操作验证
        PutIf/DeleteIf:检查条件表达式
        PutIfExists/DeleteIfExists:检查记录存在性
        PutIfNotExists:检查记录不存在性
        条件不满足时抛出UnsatisfiedConditionException

    版本控制机制
        每次修改增加版本号
        准备阶段设置条件检查版本
        提交时验证版本一致性

    事务状态管理
        协调器维护事务状态
        状态转换:ACTIVE->PREPARED->COMMITTED/ABORTED
        状态冲突时抛出相应异常

    死锁预防
        使用事务ID排序预防死锁
        条件更新而非悲观锁
        超时机制释放资源
```

### 调用链路
```
写-写冲突检测
  PrepareMutationComposer.add()
  ├── 检查result.getId()是否等于当前事务ID
  ├── 设置条件更新ConditionBuilder.putIf()
  └── 存储执行时检测冲突

读-写冲突检测
  Snapshot.putIntoWriteSet()
  ├── 检查记录是否在deleteSet中
  ├── 合并写操作(如果存在)
  └── 保存到快照

条件操作验证
  MutationConditionsValidator.checkIfConditionIsSatisfied()
  ├── 检查记录存在性
  ├── 验证条件表达式
  └── 抛出UnsatisfiedConditionException

版本控制
  PrepareMutationComposer.add()
  ├── 获取result.getVersion()
  ├── putBuilder.intValue(Attribute.VERSION, getNextTxVersion(version))
  └── 设置条件检查版本号
```

## 相关类详细解释

### MutationConditionsValidator
变更条件验证器，验证条件操作是否满足。

```java
@ThreadSafe
public class MutationConditionsValidator {
  
  /**
   * 检查Put操作的条件是否满足
   * @param put Put操作
   * @param existingRecord 目标记录的当前值(如果存在)
   * @param transactionId 事务ID
   * @throws UnsatisfiedConditionException 如果条件不满足
   */
  public void checkIfConditionIsSatisfied(
      Put put, @Nullable TransactionResult existingRecord, String transactionId)
      throws UnsatisfiedConditionException {
    assert put.getCondition().isPresent();
    MutationCondition condition = put.getCondition().get();
    boolean recordExists = existingRecord != null;
    
    if (condition instanceof PutIf) {
      if (recordExists) {
        // 记录存在，验证条件表达式
        validateConditionalExpressions(condition.getExpressions(), existingRecord, transactionId);
      } else {
        // 记录不存在，条件不满足
        throwWhenRecordDoesNotExist(condition, transactionId);
      }
    } else if (condition instanceof PutIfExists) {
      if (!recordExists) {
        // 记录不存在，条件不满足
        throwWhenRecordDoesNotExist(condition, transactionId);
      }
    } else if (condition instanceof PutIfNotExists) {
      if (recordExists) {
        // 记录已存在，条件不满足
        throwWhenRecordExists(condition, transactionId);
      }
    } else {
      throw new AssertionError();
    }
  }

  /**
   * 检查Delete操作的条件是否满足
   * @param delete Delete操作
   * @param existingRecord 目标记录的当前值(如果存在)
   * @param transactionId 事务ID
   * @throws UnsatisfiedConditionException 如果条件不满足
   */
  public void checkIfConditionIsSatisfied(
      Delete delete, @Nullable TransactionResult existingRecord, String transactionId)
      throws UnsatisfiedConditionException {
    assert delete.getCondition().isPresent();
    MutationCondition condition = delete.getCondition().get();
    boolean recordExists = existingRecord != null;
    
    if (condition instanceof DeleteIf) {
      if (recordExists) {
        // 记录存在，验证条件表达式
        validateConditionalExpressions(condition.getExpressions(), existingRecord, transactionId);
      } else {
        // 记录不存在，条件不满足
        throwWhenRecordDoesNotExist(condition, transactionId);
      }
    } else if (condition instanceof DeleteIfExists) {
      if (!recordExists) {
        // 记录不存在，条件不满足
        throwWhenRecordDoesNotExist(condition, transactionId);
      }
    } else {
      throw new AssertionError();
    }
  }

  // 验证条件表达式
  private void validateConditionalExpressions(
      List<ConditionalExpression> conditionalExpressions,
      TransactionResult existingRecord,
      String transactionId)
      throws UnsatisfiedConditionException {
    for (ConditionalExpression conditionalExpression : conditionalExpressions) {
      if (!shouldMutate(
          existingRecord.getColumns().get(conditionalExpression.getColumn().getName()),
          conditionalExpression.getColumn(),
          conditionalExpression.getOperator())) {
        throw new UnsatisfiedConditionException(
            CoreError.CONSENSUS_COMMIT_CONDITION_NOT_SATISFIED.buildMessage(
                conditionalExpression.getColumn().getName()),
            transactionId);
      }
    }
  }

  // 判断是否应该执行变更
  private boolean shouldMutate(
      Column<?> existingRecordColumn, Column<?> conditionalExpressionColumn, Operator operator) {
    switch (operator) {
      case IS_NULL:
        return existingRecordColumn.hasNullValue();
      case IS_NOT_NULL:
        return !existingRecordColumn.hasNullValue();
      case EQ:
        return Ordering.natural().compare(existingRecordColumn, conditionalExpressionColumn) == 0;
      case NE:
        return Ordering.natural().compare(existingRecordColumn, conditionalExpressionColumn) != 0;
      case GT:
        return !existingRecordColumn.hasNullValue()
            && Ordering.natural().compare(existingRecordColumn, conditionalExpressionColumn) > 0;
      case GTE:
        return !existingRecordColumn.hasNullValue()
            && Ordering.natural().compare(existingRecordColumn, conditionalExpressionColumn) >= 0;
      case LT:
        return !existingRecordColumn.hasNullValue()
            && Ordering.natural().compare(existingRecordColumn, conditionalExpressionColumn) < 0;
      case LTE:
        return !existingRecordColumn.hasNullValue()
            && Ordering.natural().compare(existingRecordColumn, conditionalExpressionColumn) <= 0;
      default:
        throw new AssertionError();
    }
  }
}
```

### PrepareMutationComposer中的并发控制
准备阶段变更组合器实现写-写冲突检测。

```java
@NotThreadSafe
public class PrepareMutationComposer extends AbstractMutationComposer {
  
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
        // 记录被视为已提交状态
        putBuilder.condition(
            ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build());
      } else {
        // 检查记录是否被当前事务修改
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
}
```

### Snapshot中的读写冲突管理
快照类管理读写操作，检测冲突。

```java
@NotThreadSafe
public class Snapshot {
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

  // 验证读写操作无重叠
  public void verifyNoOverlap(Scan scan, Map<Snapshot.Key, TransactionResult> results) {
    if (isWriteSetOrDeleteSetOverlappedWith(scan, results)) {
      throw new IllegalArgumentException(
          CoreError.CONSENSUS_COMMIT_SCANNING_ALREADY_WRITTEN_OR_DELETED_DATA_NOT_ALLOWED.buildMessage());
    }
  }

  // 检查写集合或删除集合是否与扫描重叠
  private boolean isWriteSetOrDeleteSetOverlappedWith(
      Scan scan, Map<Snapshot.Key, TransactionResult> results) {
    if (isDeleteSetOverlappedWith(results)) {
      return true;
    }

    if (scan instanceof ScanWithIndex) {
      return isWriteSetOverlappedWith((ScanWithIndex) scan, results);
    } else if (scan instanceof ScanAll) {
      return isWriteSetOverlappedWith((ScanAll) scan, results);
    } else {
      return isWriteSetOverlappedWith(scan, results);
    }
  }

  // 检查删除集合是否重叠
  private boolean isDeleteSetOverlappedWith(Map<Snapshot.Key, TransactionResult> results) {
    for (Map.Entry<Key, Delete> entry : deleteSet.entrySet()) {
      if (results.containsKey(entry.getKey())) {
        return true;
      }
    }
    return false;
  }

  // 检查写集合是否重叠
  private boolean isWriteSetOverlappedWith(Scan scan, Map<Snapshot.Key, TransactionResult> results) {
    for (Map.Entry<Key, Put> entry : writeSet.entrySet()) {
      if (results.containsKey(entry.getKey())) {
        return true;
      }

      Put put = entry.getValue();
      if (!put.forNamespace().equals(scan.forNamespace()) ||
          !put.forTable().equals(scan.forTable()) ||
          !put.getPartitionKey().equals(scan.getPartitionKey())) {
        continue;
      }

      if (!areConjunctionsOverlapped(put, scan)) {
        continue;
      }

      // 检查聚类键范围是否重叠
      if (!put.getClusteringKey().isPresent()) {
        return true;
      }

      com.scalar.db.io.Key writtenKey = put.getClusteringKey().get();
      boolean isStartGiven = scan.getStartClusteringKey().isPresent();
      boolean isEndGiven = scan.getEndClusteringKey().isPresent();

      if (!isStartGiven && !isEndGiven) {
        return true;
      }

      if (isStartGiven && isEndGiven) {
        com.scalar.db.io.Key startKey = scan.getStartClusteringKey().get();
        com.scalar.db.io.Key endKey = scan.getEndClusteringKey().get();
        if ((scan.getStartInclusive() && writtenKey.equals(startKey)) ||
            (writtenKey.compareTo(startKey) > 0 && writtenKey.compareTo(endKey) < 0) ||
            (scan.getEndInclusive() && writtenKey.equals(endKey))) {
          return true;
        }
      }

      if (isStartGiven && !isEndGiven) {
        com.scalar.db.io.Key startKey = scan.getStartClusteringKey().get();
        if ((scan.getStartInclusive() && startKey.equals(writtenKey)) ||
            writtenKey.compareTo(startKey) > 0) {
          return true;
        }
      }

      if (!isStartGiven) {
        com.scalar.db.io.Key endKey = scan.getEndClusteringKey().get();
        if ((scan.getEndInclusive() && writtenKey.equals(endKey)) ||
            writtenKey.compareTo(endKey) < 0) {
          return true;
        }
      }
    }
    return false;
  }
}
```

### Coordinator中的状态并发控制
协调器管理事务状态，处理状态冲突。

```java
@ThreadSafe
public class Coordinator {
  // 获取事务状态
  public Optional<Coordinator.State> getState(String id) throws CoordinatorException {
    if (keyManipulator.isFullKey(id)) {
      return getStateForGroupCommit(id);
    }
    return getStateInternal(id);
  }

  // 获取组提交的事务状态
  @VisibleForTesting
  Optional<Coordinator.State> getStateForGroupCommit(String fullId) throws CoordinatorException {
    // 使用父ID扫描正常组
    Keys<String, String, String> idForGroupCommit = keyManipulator.keysFromFullKey(fullId);
    String parentId = idForGroupCommit.parentKey;
    String childId = idForGroupCommit.childKey;
    Optional<State> state = getStateByParentId(parentId);
    
    // 优化大多数事务被组提交的情况
    Optional<State> stateContainingTargetTxId = state.flatMap(s -> {
      if (s.getChildIds().contains(childId)) {
        return state;
      }
      return Optional.empty();
    });
    
    if (stateContainingTargetTxId.isPresent()) {
      return stateContainingTargetTxId;
    }

    // 使用完整ID查找
    return getStateByFullId(fullId);
  }

  // 插入事务状态
  public void putState(Coordinator.State state) throws CoordinatorException {
    Put put = createPutWith(state);
    put(put, state.getId());
  }

  // 执行状态插入
  private void put(Put put, String id) throws CoordinatorException {
    int counter = 0;
    Exception exception = null;
    while (true) {
      try {
        storage.put(put);
        break;
      } catch (NoMutationException e) {
        // 变更似乎已应用，抛出冲突异常
        throw new CoordinatorConflictException("Mutation seems applied already", e);
      } catch (Exception e) {
        if (exception == null) {
          exception = e;
        } else {
          exception.addSuppressed(e);
        }

        if (counter + 1 >= MAX_RETRY_COUNT) {
          throw new CoordinatorException("Couldn't put coordinator state", exception);
        }

        logger.warn("Putting state in coordinator failed. Retrying... Attempt: {}; Transaction ID: {}",
            counter, id, e);

        exponentialBackoff(counter++);
      }
    }
  }

  // 状态类
  @ThreadSafe
  public static class State {
    private final String id;
    private final TransactionState state;
    private final long createdAt;
    private final List<String> childIds;

    public State(String id, List<String> childIds, TransactionState state, long createdAt) {
      this.id = checkNotNull(id);
      for (String childId : childIds) {
        if (childId.contains(CHILD_IDS_DELIMITER)) {
          throw new IllegalArgumentException(
              String.format("This child transaction ID itself contains the delimiter. ChildTransactionID: %s, Delimiter: %s",
                  childId, CHILD_IDS_DELIMITER));
        }
      }
      this.childIds = childIds;
      this.state = checkNotNull(state);
      this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
      if (o == this) {
        return true;
      }
      if (!(o instanceof State)) {
        return false;
      }
      State other = (State) o;
      // 注意：createdAt不计入比较
      return Objects.equals(id, other.id)
          && state == other.state
          && Objects.equals(childIds, other.childIds);
    }

    @Override
    public int hashCode() {
      // 注意：createdAt不计入哈希
      return Objects.hash(id, state, childIds);
    }
  }
}
```

## 关键机制分析

### 1. 写-写冲突检测
- **条件更新机制**: 准备阶段使用条件更新确保只有预期状态的记录被修改
- **事务ID检查**: 验证记录的事务ID是否为当前事务
- **版本号验证**: 通过版本号检测并发修改
- **异常转换**: 将存储层异常转换为事务层异常

### 2. 读-写冲突检测
- **快照隔离**: 读取时保存记录版本，写入时检查版本变化
- **可串行化隔离**: 验证阶段重新检查读取的记录
- **重叠检测**: 防止先写后读导致的异常结果

### 3. 写-读冲突检测
- **反依赖检测**: 检查其他事务是否读取了当前事务修改的数据
- **验证阶段**: 在SERIALIZABLE隔离级别下执行反依赖检查
- **重新扫描**: 重新执行扫描操作检查数据变化

### 4. 条件操作验证
- **存在性检查**: PutIfExists/DeleteIfExists检查记录存在
- **非存在性检查**: PutIfNotExists检查记录不存在
- **表达式验证**: PutIf/DeleteIf验证条件表达式
- **原子性保证**: 条件检查和修改在原子操作中完成

### 5. 版本控制机制
- **版本递增**: 每次修改增加版本号
- **条件检查**: 准备阶段检查版本号
- **冲突检测**: 版本不匹配表示并发修改
- **特殊处理**: NULL版本的特殊处理逻辑

### 6. 事务状态管理
- **状态转换**: ACTIVE->PREPARED->COMMITTED/ABORTED
- **持久化**: 状态持久化到协调器表
- **冲突处理**: 处理状态插入和读取冲突
- **组提交**: 组提交事务的特殊状态管理

### 7. 死锁预防
- **事务ID排序**: 使用UUID避免循环等待
- **乐观并发控制**: 使用条件更新而非悲观锁
- **超时机制**: 事务超时自动回滚
- **重试策略**: 指数退避重试机制

### 8. 性能优化
- **并行执行**: 不同分区的操作并行执行
- **批量操作**: 相同分区的操作批量执行
- **条件缓存**: 缓存条件检查结果
- **懒恢复**: 延迟恢复减少开销

## 总结

ScalarDB的并发控制机制通过条件更新、版本控制、状态管理和冲突检测等技术，实现了高效的并发控制。写-写冲突通过条件更新检测，读-写冲突通过版本管理和验证检测，写-读冲突通过反依赖检测。整个机制既保证了数据一致性，又通过并行执行和批量操作等优化提高了性能，是分布式事务并发控制的优秀实现。