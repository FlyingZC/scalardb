package com.scalar.db.transaction.consensuscommit;

import static com.scalar.db.transaction.consensuscommit.ConsensusCommitOperationAttributes.isImplicitPreReadEnabled;
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitOperationAttributes.isInsertModeEnabled;
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.getTransactionTableMetadata;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import com.google.common.collect.Iterators;
import com.scalar.db.api.ConditionSetBuilder;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutBuilder;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanAll;
import com.scalar.db.api.ScanWithIndex;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.ValidationConflictException;
import com.scalar.db.io.Column;
import com.scalar.db.transaction.consensuscommit.ParallelExecutor.ParallelExecutorTask;
import com.scalar.db.util.ScalarDbUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;
import javax.annotation.concurrent.NotThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NotThreadSafe
public class Snapshot { // 快照类，用于管理事务执行过程中的读写集合，实现可串行化隔离级别的快照读和冲突检测
  private static final Logger logger = LoggerFactory.getLogger(Snapshot.class); // 日志记录器，用于记录该类的日志信息
  private final String id; // 事务ID，用于标识当前事务
  private final Isolation isolation; // 隔离级别，决定事务的并发控制策略（如可串行化、可重复读等）
  private final TransactionTableMetadataManager tableMetadataManager; // 事务表元数据管理器，用于获取表元数据信息
  private final ParallelExecutor parallelExecutor; // 并行执行器，用于并行执行验证任务

  // The read set stores information about the records that are read in this transaction. This is
  // used as a previous version for write operations.
  private final ConcurrentMap<Key, Optional<TransactionResult>> readSet; // 读集合，存储事务中读取的记录信息，用作写操作的前置版本，用于冲突检测和结果合并

  // The get set stores information about the records retrieved by Get operations in this
  // transaction. This is used for validation and snapshot reads.
  private final ConcurrentMap<Get, Optional<TransactionResult>> getSet; // Get集合，存储通过Get操作获取的记录，用于可串行化验证和快照读取

  // The scan set stores information about the records retrieved by Scan operations in this
  // transaction. This is used for validation and snapshot reads.
  private final Map<Scan, LinkedHashMap<Key, TransactionResult>> scanSet; // Scan集合，存储通过Scan操作获取的记录，用于可串行化验证和快照读取，使用LinkedHashMap保持扫描顺序

  // The scanner set stores information about scanners that are not fully scanned. This is used for
  // validation.
  private final List<ScannerInfo> scannerSet; // Scanner集合，存储未完全扫描的Scanner信息，用于可串行化验证

  // The write set stores information about writes in this transaction.
  private final Map<Key, Put> writeSet; // 写集合，存储事务中的Put操作，用于提交阶段的数据持久化

  // The delete set stores information about deletes in this transaction.
  private final Map<Key, Delete> deleteSet; // 删除集合，存储事务中的Delete操作，用于提交阶段的数据删除

  public Snapshot( // 构造函数，创建一个新的快照实例
      String id, // 事务ID
      Isolation isolation, // 隔离级别
      TransactionTableMetadataManager tableMetadataManager, // 表元数据管理器
      ParallelExecutor parallelExecutor) { // 并行执行器
    this.id = id; // 初始化事务ID
    this.isolation = isolation; // 初始化隔离级别
    this.tableMetadataManager = tableMetadataManager; // 初始化表元数据管理器
    this.parallelExecutor = parallelExecutor; // 初始化并行执行器
    readSet = new ConcurrentHashMap<>(); // 初始化读集合，使用ConcurrentHashMap支持并发访问
    getSet = new ConcurrentHashMap<>(); // 初始化Get集合，使用ConcurrentHashMap支持并发访问
    scanSet = new HashMap<>(); // 初始化Scan集合
    writeSet = new HashMap<>(); // 初始化写集合
    deleteSet = new HashMap<>(); // 初始化删除集合
    scannerSet = new ArrayList<>(); // 初始化Scanner集合
  }

  @VisibleForTesting
  Snapshot( // 测试用构造函数，允许注入所有集合
      String id, // 事务ID
      Isolation isolation, // 隔离级别
      TransactionTableMetadataManager tableMetadataManager, // 表元数据管理器
      ParallelExecutor parallelExecutor, // 并行执行器
      ConcurrentMap<Key, Optional<TransactionResult>> readSet, // 读集合
      ConcurrentMap<Get, Optional<TransactionResult>> getSet, // Get集合
      Map<Scan, LinkedHashMap<Key, TransactionResult>> scanSet, // Scan集合
      Map<Key, Put> writeSet, // 写集合
      Map<Key, Delete> deleteSet, // 删除集合
      List<ScannerInfo> scannerSet) { // Scanner集合
    this.id = id; // 初始化事务ID
    this.isolation = isolation; // 初始化隔离级别
    this.tableMetadataManager = tableMetadataManager; // 初始化表元数据管理器
    this.parallelExecutor = parallelExecutor; // 初始化并行执行器
    this.readSet = readSet; // 使用注入的读集合
    this.getSet = getSet; // 使用注入的Get集合
    this.scanSet = scanSet; // 使用注入的Scan集合
    this.writeSet = writeSet; // 使用注入的写集合
    this.deleteSet = deleteSet; // 使用注入的删除集合
    this.scannerSet = scannerSet; // 使用注入的Scanner集合
  }

  // Although this class is not thread-safe, this method is actually thread-safe because the readSet
  // is a concurrent map
  public void putIntoReadSet(Key key, Optional<TransactionResult> result) { // 将记录添加到读集合，此方法实际是线程安全的，因为readSet是ConcurrentMap
    readSet.put(key, result); // 将键值对存入读集合
  }

  // Although this class is not thread-safe, this method is actually thread-safe because the getSet
  // is a concurrent map
  public void putIntoGetSet(Get get, Optional<TransactionResult> result) { // 将Get操作结果添加到Get集合，此方法实际是线程安全的，因为getSet是ConcurrentMap
    getSet.put(get, result); // 将Get操作和结果存入Get集合
  }

  public void putIntoScanSet(Scan scan, LinkedHashMap<Key, TransactionResult> results) { // 将Scan操作结果添加到Scan集合
    scanSet.put(scan, results); // 将Scan操作和结果存入Scan集合，使用LinkedHashMap保持扫描顺序
  }

  public void putIntoWriteSet(Key key, Put put) { // 将Put操作添加到写集合，处理合并和冲突检测
    if (deleteSet.containsKey(key)) { // 检查该键是否已在删除集合中
      throw new IllegalArgumentException( // 抛出异常，不允许对已删除的数据进行写操作
          CoreError.CONSENSUS_COMMIT_WRITING_ALREADY_DELETED_DATA_NOT_ALLOWED.buildMessage());
    }
    if (writeSet.containsKey(key)) { // 检查该键是否已在写集合中
      if (isInsertModeEnabled(put)) { // 检查新Put是否启用了插入模式
        throw new IllegalArgumentException( // 抛出异常，不允许对已写入的数据进行插入操作
            CoreError.CONSENSUS_COMMIT_INSERTING_ALREADY_WRITTEN_DATA_NOT_ALLOWED.buildMessage());
      }

      // merge the previous put in the write set and the new put
      Put originalPut = writeSet.get(key); // 获取写集合中原有的Put操作
      PutBuilder.BuildableFromExisting putBuilder = Put.newBuilder(originalPut); // 基于原有Put创建构建器
      for (Column<?> value : put.getColumns().values()) { // 遍历新Put的所有列
        putBuilder = putBuilder.value(value); // 将新列值合并到构建器中
      }

      // If the implicit pre-read is enabled for the new put, it should also be enabled for the
      // merged put. However, if the previous put is in insert mode, this doesn't apply. This is
      // because, in insert mode, the read set is not used during the preparation phase. Therefore,
      // we only need to enable the implicit pre-read if the previous put is not in insert mode
      if (isImplicitPreReadEnabled(put) && !isInsertModeEnabled(originalPut)) { // 如果新Put启用了隐式预读且原Put不是插入模式
        putBuilder = putBuilder.enableImplicitPreRead(); // 为合并后的Put启用隐式预读
      }

      writeSet.put(key, putBuilder.build()); // 将合并后的Put存入写集合
    } else { // 如果键不在写集合中
      writeSet.put(key, put); // 直接将Put存入写集合
    }
  }

  public void putIntoDeleteSet(Key key, Delete delete) { // 将Delete操作添加到删除集合，处理与写集合的冲突
    Put put = writeSet.get(key); // 检查该键是否在写集合中
    if (put != null) { // 如果键在写集合中
      if (isInsertModeEnabled(put)) { // 检查Put是否启用了插入模式
        throw new IllegalArgumentException( // 抛出异常，不允许删除已插入的数据
            CoreError.CONSENSUS_COMMIT_DELETING_ALREADY_INSERTED_DATA_NOT_ALLOWED.buildMessage());
      }

      writeSet.remove(key); // 从写集合中移除该键
    }

    deleteSet.put(key, delete); // 将Delete操作存入删除集合
  }

  public void putIntoScannerSet(Scan scan, LinkedHashMap<Key, TransactionResult> results) { // 将Scanner信息添加到Scanner集合，用于未完全扫描的情况
    scannerSet.add(new ScannerInfo(scan, results)); // 创建ScannerInfo对象并添加到集合中
  }

  public Collection<Map.Entry<Key, Put>> getWriteSet() { // 获取写集合的所有条目
    return new ArrayList<>(writeSet.entrySet()); // 返回写集合条目的新列表
  }

  public Collection<Map.Entry<Key, Delete>> getDeleteSet() { // 获取删除集合的所有条目
    return new ArrayList<>(deleteSet.entrySet()); // 返回删除集合条目的新列表
  }

  public Collection<Map.Entry<Scan, LinkedHashMap<Key, TransactionResult>>> getScanSet() { // 获取Scan集合的所有条目
    return new ArrayList<>(scanSet.entrySet()); // 返回Scan集合条目的新列表
  }

  public Collection<ScannerInfo> getScannerSet() { // 获取Scanner集合的所有条目
    return new ArrayList<>(scannerSet); // 返回Scanner集合的新列表
  }

  public Collection<Map.Entry<Get, Optional<TransactionResult>>> getGetSet() { // 获取Get集合的所有条目
    return new ArrayList<>(getSet.entrySet()); // 返回Get集合条目的新列表
  }

  public boolean containsKeyInReadSet(Key key) { // 检查键是否在读集合中
    return readSet.containsKey(key); // 返回读集合是否包含该键
  }

  @Nullable
  public Optional<TransactionResult> getFromReadSet(Key key) { // 从读集合中获取指定键的结果
    return readSet.get(key); // 返回读集合中该键对应的结果
  }

  public boolean containsKeyInGetSet(Get get) { // 检查Get操作是否在Get集合中
    return getSet.containsKey(get); // 返回Get集合是否包含该Get操作
  }

  public boolean containsKeyInWriteSet(Key key) { // 检查键是否在写集合中
    return writeSet.containsKey(key); // 返回写集合是否包含该键
  }

  public boolean containsKeyInDeleteSet(Key key) { // 检查键是否在删除集合中
    return deleteSet.containsKey(key); // 返回删除集合是否包含该键
  }

  public boolean hasWritesOrDeletes() { // 检查事务是否有写或删除操作
    return !writeSet.isEmpty() || !deleteSet.isEmpty(); // 返回写集合或删除集合是否非空
  }

  public boolean hasReads() { // 检查事务是否有读操作
    return !getSet.isEmpty() || !scanSet.isEmpty() || !scannerSet.isEmpty(); // 返回Get集合、Scan集合或Scanner集合是否非空
  }

  public Optional<TransactionResult> getResult(Key key) throws CrudException { // 获取指定键的事务结果，合并读集合和写集合的数据
    Optional<TransactionResult> result = readSet.getOrDefault(key, Optional.empty()); // 从读集合获取结果，如果不存在则返回空
    return mergeResult(key, result); // 合并读集合和写集合的结果
  }

  public Optional<TransactionResult> getResult(Key key, Get get) throws CrudException { // 获取指定键和Get操作的事务结果，考虑条件过滤
    Optional<TransactionResult> result = getSet.getOrDefault(get, Optional.empty()); // 从Get集合获取结果，如果不存在则返回空
    return mergeResult(key, result, get.getConjunctions()); // 合并结果并应用条件过滤
  }

  public Optional<LinkedHashMap<Key, TransactionResult>> getResults(Scan scan) { // 获取Scan操作的结果集
    if (!scanSet.containsKey(scan)) { // 检查Scan操作是否在Scan集合中
      return Optional.empty(); // 返回空Optional
    }
    return Optional.of(scanSet.get(scan)); // 返回Scan操作对应的结果集
  }

  private Optional<TransactionResult> mergeResult(Key key, Optional<TransactionResult> result) // 合并读集合和写集合的结果
      throws CrudException {
    if (deleteSet.containsKey(key)) { // 检查键是否在删除集合中
      return Optional.empty(); // 返回空Optional，表示记录已被删除
    } else if (writeSet.containsKey(key)) { // 检查键是否在写集合中
      // merge the result in the read set and the put in the write set
      return Optional.of( // 返回合并后的结果
          new TransactionResult( // 创建新的事务结果对象
              new MergedResult(result, writeSet.get(key), getTableMetadata(key)))); // 使用MergedResult合并读结果和写操作
    } else { // 如果键不在删除集合和写集合中
      return result; // 直接返回读集合的结果
    }
  }

  public Optional<TransactionResult> mergeResult( // 合并结果并应用条件过滤
      Key key, Optional<TransactionResult> result, Set<Conjunction> conjunctions) // 键、结果和条件集合
      throws CrudException {
    Optional<TransactionResult> ret = mergeResult(key, result); // 先合并读集合和写集合的结果

    if (conjunctions.isEmpty()) { // 检查条件集合是否为空
      // We can just return the result without checking the condition if there is no condition.
      return ret; // 直接返回合并结果，无需检查条件
    }

    return ret.filter( // 过滤结果，应用条件检查
        r -> // 对每个结果
            // We need to apply conditions if it is a merged result because the transaction's write
            // makes the record no longer match the conditions.
            !r.isMergedResult() // 如果不是合并结果，或者
                || ScalarDbUtils.columnsMatchAnyOfConjunctions(r.getColumns(), conjunctions)); // 合并结果的列匹配任一条件
  }

  private TableMetadata getTableMetadata(Key key) throws CrudException { // 获取指定键对应的表元数据
    try {
      TransactionTableMetadata metadata = // 从表元数据管理器获取事务表元数据
          tableMetadataManager.getTransactionTableMetadata(key.getNamespace(), key.getTable());
      if (metadata == null) { // 检查元数据是否为空
        throw new IllegalArgumentException( // 抛出异常，表未找到
            CoreError.TABLE_NOT_FOUND.buildMessage( // 构建表未找到的错误消息
                ScalarDbUtils.getFullTableName(key.getNamespace(), key.getTable()))); // 获取完整表名
      }
      return metadata.getTableMetadata(); // 返回表元数据
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, id); // 转换为Crud异常并抛出
    }
  }

  public void to(MutationComposer composer) throws ExecutionException { // 将快照中的变更转换为变更组合器的操作
    for (Entry<Key, Put> entry : writeSet.entrySet()) { // 遍历写集合的所有条目
      TransactionResult result = // 获取该键对应的读集合结果
          readSet.containsKey(entry.getKey()) ? readSet.get(entry.getKey()).orElse(null) : null;
      composer.add(entry.getValue(), result); // 将Put操作和前置结果添加到变更组合器
    }
    for (Entry<Key, Delete> entry : deleteSet.entrySet()) { // 遍历删除集合的所有条目
      TransactionResult result = // 获取该键对应的读集合结果
          readSet.containsKey(entry.getKey()) ? readSet.get(entry.getKey()).orElse(null) : null;
      composer.add(entry.getValue(), result); // 将Delete操作和前置结果添加到变更组合器
    }
  }

  /**
   * Verifies that the scan does not overlap with the previous write or delete operations of the
   * same transaction to prevent incorrect results.
   *
   * <p>For instance, consider the following records in the database, where X is the partition key
   * and Y is the clustering key: R1(X=1, Y=1), R2(X=1, Y=2), R3(X=1, Y=3), and R4(X=1, Y=4).
   *
   * <p>If a transaction performs a write (insert) operation for a new record R5(X=1, Y=5) followed
   * by a scan operation with partition key X=1, the overlap check is crucial. Without this check,
   * the scan might return {R1, R2, R3, R4}, which is incorrect. The correct result should include
   * the newly inserted record, yielding {R1, R2, R3, R4, R5}.
   *
   * <p>Similarly, if a transaction deletes R1(X=1, Y=1) and then issues a scan operation with
   * partition key X=1 and a limit of 3, the result without the overlap check would incorrectly
   * return {R2, R3}. The correct result should be {R2, R3, R4}.
   *
   * <p>These examples illustrate basic cases, but the situation becomes more complex when
   * considering the ordering of results and limit constraints. Therefore, ScalarDB currently avoids
   * such overlaps instead of attempting to handle more intricate scenarios.
   *
   * <p>The use of scanned results, in addition to the specified scan range, is necessary because we
   * support arbitrary conditions in the WHERE clause of scan operations with Scan, ScanAll, and
   * ScanWithIndex. Specifically, without knowing the keys obtained in the actual scan, it is
   * impossible to determine whether the scanned results include any records that match the keys
   * from previous writes or deletes.
   *
   * @param scan the scan to be verified
   * @param results the results of the scan
   */
  public void verifyNoOverlap(Scan scan, Map<Snapshot.Key, TransactionResult> results) { // 验证Scan操作是否与之前的写或删除操作重叠
    if (isWriteSetOrDeleteSetOverlappedWith(scan, results)) { // 检查写集合或删除集合是否与Scan结果重叠
      throw new IllegalArgumentException( // 抛出异常，不允许扫描已写入或已删除的数据
          CoreError.CONSENSUS_COMMIT_SCANNING_ALREADY_WRITTEN_OR_DELETED_DATA_NOT_ALLOWED
              .buildMessage()); // 构建错误消息
    }
  }

  private boolean isWriteSetOrDeleteSetOverlappedWith( // 检查写集合或删除集合是否与Scan结果重叠
      Scan scan, Map<Snapshot.Key, TransactionResult> results) { // Scan操作和结果集
    if (isDeleteSetOverlappedWith(results)) { // 检查删除集合是否与结果重叠
      return true; // 返回true，表示重叠
    }

    if (scan instanceof ScanWithIndex) { // 如果是索引Scan
      return isWriteSetOverlappedWith((ScanWithIndex) scan, results); // 检查写集合与索引Scan的重叠
    } else if (scan instanceof ScanAll) { // 如果是全表Scan
      return isWriteSetOverlappedWith((ScanAll) scan, results); // 检查写集合与全表Scan的重叠
    } else { // 普通Scan
      return isWriteSetOverlappedWith(scan, results); // 检查写集合与普通Scan的重叠
    }
  }

  private boolean isDeleteSetOverlappedWith(Map<Snapshot.Key, TransactionResult> results) { // 检查删除集合是否与结果重叠
    for (Map.Entry<Key, Delete> entry : deleteSet.entrySet()) { // 遍历删除集合的所有条目
      if (results.containsKey(entry.getKey())) { // 检查结果集是否包含该键
        return true; // 返回true，表示重叠
      }
    }
    return false; // 返回false，表示无重叠
  }

  private boolean isWriteSetOverlappedWith( // 检查写集合是否与索引Scan重叠
      ScanWithIndex scanWithIndex, Map<Snapshot.Key, TransactionResult> results) { // 索引Scan和结果集
    for (Map.Entry<Key, Put> entry : writeSet.entrySet()) { // 遍历写集合的所有条目
      if (results.containsKey(entry.getKey())) { // 检查结果集是否包含该键
        return true; // 返回true，表示重叠
      }

      Put put = entry.getValue(); // 获取Put操作
      if (!put.forNamespace().equals(scanWithIndex.forNamespace()) // 检查命名空间是否匹配
          || !put.forTable().equals(scanWithIndex.forTable())) { // 检查表名是否匹配
        continue; // 不匹配则继续下一个条目
      }

      if (!areConjunctionsOverlapped(put, scanWithIndex)) { // 检查条件是否重叠
        continue; // 不重叠则继续下一个条目
      }

      Map<String, Column<?>> columns = getAllColumns(put); // 获取Put的所有列
      Column<?> indexColumn = scanWithIndex.getPartitionKey().getColumns().get(0); // 获取索引列
      String indexColumnName = indexColumn.getName(); // 获取索引列名
      if (columns.containsKey(indexColumnName) // 检查Put是否包含索引列
          && columns.get(indexColumnName).equals(indexColumn)) { // 检查索引列值是否匹配
        return true; // 返回true，表示重叠
      }
    }
    return false; // 返回false，表示无重叠
  }

  private boolean isWriteSetOverlappedWith( // 检查写集合是否与全表Scan重叠
      ScanAll scanAll, Map<Snapshot.Key, TransactionResult> results) { // 全表Scan和结果集
    for (Map.Entry<Key, Put> entry : writeSet.entrySet()) { // 遍历写集合的所有条目
      // We need to consider three cases here to prevent scan-after-write.
      //   1) A put operation overlaps the scan range regardless of the update (put) results.
      //   2) A put operation does not overlap the scan range as a result of the update.
      //   3) A put operation overlaps the scan range as a result of the update.
      // See the following examples. Assume that we have a table with two columns whose names are
      // "key" and "value" and two records in the table: (key=1, value=2) and (key=2, value=3).
      // Case 2 covers a transaction that puts (1, 4) and then scans "where value < 3". In this
      // case, there is no overlap, but we intentionally prohibit it due to the consistency and
      // simplicity of snapshot management. We can find case 2 using the scan results.
      // Case 3 covers a transaction that puts (2, 2) and then scans "where value < 3". In this
      // case, we cannot find the overlap using the scan results since the database is not updated
      // yet. Thus, we need to evaluate if the scan condition potentially matches put operations.

      // Check for cases 1 and 2
      if (results.containsKey(entry.getKey())) { // 检查结果集是否包含该键
        return true; // 返回true，表示重叠（情况1和2）
      }

      // Check for case 3
      Put put = entry.getValue(); // 获取Put操作
      if (!put.forNamespace().equals(scanAll.forNamespace()) // 检查命名空间是否匹配
          || !put.forTable().equals(scanAll.forTable())) { // 检查表名是否匹配
        continue; // 不匹配则继续下一个条目
      }

      if (areConjunctionsOverlapped(put, scanAll)) { // 检查条件是否重叠
        return true; // 返回true，表示重叠（情况3）
      }
    }
    return false; // 返回false，表示无重叠
  }

  private boolean isWriteSetOverlappedWith( // 检查写集合是否与普通Scan重叠
      Scan scan, Map<Snapshot.Key, TransactionResult> results) { // 普通Scan和结果集
    for (Map.Entry<Key, Put> entry : writeSet.entrySet()) { // 遍历写集合的所有条目
      if (results.containsKey(entry.getKey())) { // 检查结果集是否包含该键
        return true; // 返回true，表示重叠
      }

      Put put = entry.getValue(); // 获取Put操作
      if (!put.forNamespace().equals(scan.forNamespace()) // 检查命名空间是否匹配
          || !put.forTable().equals(scan.forTable()) // 检查表名是否匹配
          || !put.getPartitionKey().equals(scan.getPartitionKey())) { // 检查分区键是否匹配
        continue; // 不匹配则继续下一个条目
      }

      if (!areConjunctionsOverlapped(put, scan)) { // 检查条件是否重叠
        continue; // 不重叠则继续下一个条目
      }

      // If partition keys match and a primary key does not have a clustering key
      if (!put.getClusteringKey().isPresent()) { // 检查是否有聚类键
        return true; // 无聚类键则返回true，表示重叠
      }

      com.scalar.db.io.Key writtenKey = put.getClusteringKey().get(); // 获取写入的聚类键
      boolean isStartGiven = scan.getStartClusteringKey().isPresent(); // 检查是否指定了起始聚类键
      boolean isEndGiven = scan.getEndClusteringKey().isPresent(); // 检查是否指定了结束聚类键

      // If no range is specified, which means it scans the whole partition space
      if (!isStartGiven && !isEndGiven) { // 如果未指定范围
        return true; // 返回true，表示重叠（扫描整个分区空间）
      }

      if (isStartGiven && isEndGiven) { // 如果同时指定了起始和结束聚类键
        com.scalar.db.io.Key startKey = scan.getStartClusteringKey().get(); // 获取起始聚类键
        com.scalar.db.io.Key endKey = scan.getEndClusteringKey().get(); // 获取结束聚类键
        // If startKey <= writtenKey <= endKey
        if ((scan.getStartInclusive() && writtenKey.equals(startKey)) // 如果起始包含且写入键等于起始键
            || (writtenKey.compareTo(startKey) > 0 && writtenKey.compareTo(endKey) < 0) // 或者写入键在范围内
            || (scan.getEndInclusive() && writtenKey.equals(endKey))) { // 或者结束包含且写入键等于结束键
          return true; // 返回true，表示重叠
        }
      }

      if (isStartGiven && !isEndGiven) { // 如果只指定了起始聚类键
        com.scalar.db.io.Key startKey = scan.getStartClusteringKey().get(); // 获取起始聚类键
        // If startKey <= writtenKey
        if ((scan.getStartInclusive() && startKey.equals(writtenKey)) // 如果起始包含且起始键等于写入键
            || writtenKey.compareTo(startKey) > 0) { // 或者写入键大于起始键
          return true; // 返回true，表示重叠
        }
      }

      if (!isStartGiven) { // 如果只指定了结束聚类键
        com.scalar.db.io.Key endKey = scan.getEndClusteringKey().get(); // 获取结束聚类键
        // If writtenKey <= endKey
        if ((scan.getEndInclusive() && writtenKey.equals(endKey)) // 如果结束包含且写入键等于结束键
            || writtenKey.compareTo(endKey) < 0) { // 或者写入键小于结束键
          return true; // 返回true，表示重叠
        }
      }
    }
    return false; // 返回false，表示无重叠
  }

  private boolean areConjunctionsOverlapped(Put put, Scan scan) { // 检查Put和Scan的条件是否重叠
    if (scan.getConjunctions().isEmpty()) { // 检查Scan是否无条件
      return true; // 返回true，表示重叠（无条件Scan与任何Put都重叠）
    }

    Map<String, Column<?>> columns = getAllColumns(put); // 获取Put的所有列
    return ScalarDbUtils.columnsMatchAnyOfConjunctions(columns, scan.getConjunctions()); // 检查列是否匹配任一条件
  }

  private Map<String, Column<?>> getAllColumns(Put put) { // 获取Put的所有列，包括分区键、聚类键和普通列
    Map<String, Column<?>> columns = new HashMap<>(put.getColumns()); // 创建包含普通列的Map
    put.getPartitionKey().getColumns().forEach(column -> columns.put(column.getName(), column)); // 添加分区键列
    put.getClusteringKey() // 如果有聚类键
        .ifPresent( // 则处理聚类键
            key -> key.getColumns().forEach(column -> columns.put(column.getName(), column))); // 添加聚类键列
    return columns; // 返回包含所有列的Map
  }

  @VisibleForTesting
  void toSerializable(DistributedStorage storage) // 执行可串行化验证，检查是否存在反依赖
      throws ExecutionException, ValidationConflictException {
    if (isolation != Isolation.SERIALIZABLE) { // 检查隔离级别是否为可串行化
      return; // 不是可串行化则直接返回
    }

    List<ParallelExecutorTask> tasks = new ArrayList<>(); // 创建并行任务列表

    // Scan set is re-validated to check if there is no anti-dependency
    for (Map.Entry<Scan, LinkedHashMap<Key, TransactionResult>> entry : scanSet.entrySet()) { // 遍历Scan集合
      tasks.add(() -> validateScanResults(storage, entry.getKey(), entry.getValue(), false)); // 添加Scan结果验证任务
    }

    // Scanner set is re-validated to check if there is no anti-dependency
    for (ScannerInfo scannerInfo : scannerSet) { // 遍历Scanner集合
      tasks.add(() -> validateScanResults(storage, scannerInfo.scan, scannerInfo.results, true)); // 添加Scanner结果验证任务
    }

    // Get set is re-validated to check if there is no anti-dependency
    for (Map.Entry<Get, Optional<TransactionResult>> entry : getSet.entrySet()) { // 遍历Get集合
      Get get = entry.getKey(); // 获取Get操作
      TableMetadata metadata = getTableMetadata(get); // 获取表元数据

      if (ScalarDbUtils.isSecondaryIndexSpecified(get, metadata)) { // 检查是否指定了二级索引
        // For Get with index
        tasks.add(() -> validateGetWithIndexResult(storage, get, entry.getValue(), metadata)); // 添加带索引的Get结果验证任务
      } else { // 普通Get
        // For other Get

        Key key = new Key(get); // 创建键对象
        if (writeSet.containsKey(key) || deleteSet.containsKey(key)) { // 检查键是否在写集合或删除集合中
          continue; // 在集合中则跳过验证
        }

        tasks.add(() -> validateGetResult(storage, get, entry.getValue(), metadata)); // 添加Get结果验证任务
      }
    }

    parallelExecutor.validateRecords(tasks, id); // 并行执行所有验证任务
  }

  /**
   * Validates the scan results to check if there is no anti-dependency.
   *
   * <p>This method scans the latest data and compares it with the scan results. If there is a
   * discrepancy, it means that the scan results are changed by another transaction. In this case,
   * an {@link ValidationConflictException} is thrown.
   *
   * <p>Since the validation is performed after the prepare-record phase, the scan might include
   * prepared records if the transaction has performed operations that affect the scan result. In
   * such cases, those prepared records can be safely ignored.
   *
   * <p>Note that this logic is based on the assumption that identical scans return results in the
   * same order, provided that the underlying data remains unchanged.
   *
   * @param storage a distributed storage
   * @param scan the scan to be validated
   * @param results the results of the scan
   * @param notFullyScannedScanner if this is a validation for a scanner that has not been fully
   *     scanned
   * @throws ExecutionException if a storage operation fails
   * @throws ValidationConflictException if the scan results are changed by another transaction
   */
  private void validateScanResults( // 验证Scan结果，检查是否存在反依赖
      DistributedStorage storage, // 分布式存储
      Scan scan, // Scan操作
      LinkedHashMap<Key, TransactionResult> results, // 原始Scan结果
      boolean notFullyScannedScanner) // 是否为未完全扫描的Scanner
      throws ExecutionException, ValidationConflictException {
    Scanner scanner = null; // 初始化Scanner对象
    try {
      TableMetadata metadata = getTableMetadata(scan); // 获取表元数据

      scanner = storage.scan(ConsensusCommitUtils.prepareScanForStorage(scan, metadata)); // 执行Scan操作获取最新数据

      // Initialize the iterator for the latest scan results
      Optional<Result> latestResult = getNextResult(scanner, scan); // 初始化最新Scan结果的迭代器

      // Initialize the iterator for the original scan results
      Iterator<Entry<Key, TransactionResult>> originalResultIterator = // 初始化原始Scan结果的迭代器
          results.entrySet().iterator();
      Entry<Key, TransactionResult> originalResultEntry = // 获取原始Scan结果的第一个条目
          Iterators.getNext(originalResultIterator, null);

      // Compare the records of the iterators
      while (latestResult.isPresent() && originalResultEntry != null) { // 同时遍历最新结果和原始结果
        TransactionResult latestTxResult = new TransactionResult(latestResult.get()); // 将最新结果转换为事务结果
        Key key = new Key(scan, latestTxResult, metadata); // 从最新结果创建键对象

        if (latestTxResult.getId() != null && latestTxResult.getId().equals(id)) { // 检查记录是否由当前事务插入/删除/更新
          // The record is inserted/deleted/updated by this transaction

          // Skip the record of the latest scan results
          latestResult = getNextResult(scanner, scan); // 跳过最新Scan结果中的该记录

          if (originalResultEntry.getKey().equals(key)) { // 检查原始结果中是否有该键
            // The record is updated by this transaction

            // Skip the record of the original scan results
            originalResultEntry = Iterators.getNext(originalResultIterator, null); // 跳过原始Scan结果中的该记录
          } else { // 记录由当前事务插入或删除
            // The record is inserted/deleted by this transaction
          }

          continue; // 继续下一个记录
        }

        // Compare the records of the original scan results and the latest scan results
        if (!originalResultEntry.getKey().equals(key)) { // 检查原始结果和最新结果的键是否不同
          if (writeSet.containsKey(originalResultEntry.getKey()) // 检查原始结果的键是否在写集合中
              || deleteSet.containsKey(originalResultEntry.getKey())) { // 或在删除集合中
            // The record is inserted/deleted/updated by this transaction

            // Skip the record of the original scan results
            originalResultEntry = Iterators.getNext(originalResultIterator, null); // 跳过原始Scan结果中的该记录
            continue; // 继续下一个记录
          }

          // The record is inserted/deleted by another transaction
          throwExceptionDueToAntiDependency(); // 抛出反依赖异常
        }
        if (isChanged(latestTxResult, originalResultEntry.getValue())) { // 检查记录是否被其他事务更新
          // The record is updated by another transaction
          throwExceptionDueToAntiDependency(); // 抛出反依赖异常
        }

        // Proceed to the next record
        latestResult = getNextResult(scanner, scan); // 移动到下一个最新结果
        originalResultEntry = Iterators.getNext(originalResultIterator, null); // 移动到下一个原始结果
      }

      while (originalResultEntry != null) { // 处理剩余的原始结果
        if (writeSet.containsKey(originalResultEntry.getKey()) // 检查键是否在写集合中
            || deleteSet.containsKey(originalResultEntry.getKey())) { // 或在删除集合中
          // The record is inserted/deleted/updated by this transaction

          // Skip the record of the original scan results
          originalResultEntry = Iterators.getNext(originalResultIterator, null); // 跳过原始Scan结果中的该记录
        } else { // 记录由其他事务插入或删除
          // The record is inserted/deleted by another transaction
          throwExceptionDueToAntiDependency(); // 抛出反依赖异常
        }
      }

      if (!latestResult.isPresent()) { // 检查是否还有最新结果
        return; // 无最新结果则返回
      }

      if (scan.getLimit() != 0 && results.size() == scan.getLimit()) { // 检查是否达到扫描限制
        // We've already checked up to the limit, so no further checks are needed
        return; // 已检查到限制，无需进一步检查
      }

      if (notFullyScannedScanner) { // 检查是否为未完全扫描的Scanner
        // If the scanner is not fully scanned, no further checks are needed
        return; // 未完全扫描则无需进一步检查
      }

      // Check if there are any remaining records in the latest scan results
      while (latestResult.isPresent()) { // 检查剩余的最新结果
        TransactionResult latestTxResult = new TransactionResult(latestResult.get()); // 将最新结果转换为事务结果

        if (latestTxResult.getId() != null && latestTxResult.getId().equals(id)) { // 检查记录是否由当前事务插入/删除
          // The record is inserted/deleted by this transaction

          // Skip the record
          latestResult = getNextResult(scanner, scan); // 跳过该记录
        } else { // 记录由其他事务插入
          // The record is inserted by another transaction
          throwExceptionDueToAntiDependency(); // 抛出反依赖异常
        }
      }
    } finally { // 确保Scanner被关闭
      if (scanner != null) { // 检查Scanner是否非空
        try {
          scanner.close(); // 关闭Scanner
        } catch (IOException e) { // 捕获IO异常
          logger.warn("Failed to close the scanner. Transaction ID: {}", id, e); // 记录警告日志
        }
      }
    }
  }

  private Optional<Result> getNextResult(Scanner scanner, Scan scan) throws ExecutionException { // 获取Scanner的下一个结果，应用条件过滤
    Optional<Result> next = scanner.one(); // 获取下一个结果
    if (!next.isPresent()) { // 检查是否有结果
      return next; // 无结果则返回空Optional
    }

    if (!scan.getConjunctions().isEmpty()) { // 检查Scan是否有条件
      // Because we also get records whose before images match the conjunctions, we need to check if
      // the current status of the records actually match the conjunctions.
      next = // 过滤结果，检查当前状态是否匹配条件
          next.filter(
              r ->
                  ScalarDbUtils.columnsMatchAnyOfConjunctions( // 检查列是否匹配任一条件
                      r.getColumns(), scan.getConjunctions()));
    }

    return next.isPresent() ? next : getNextResult(scanner, scan); // 如果结果匹配条件则返回，否则递归获取下一个结果
  }

  private void validateGetWithIndexResult( // 验证带索引的Get结果
      DistributedStorage storage, // 分布式存储
      Get get, // Get操作
      Optional<TransactionResult> originalResult, // 原始结果
      TableMetadata metadata) // 表元数据
      throws ExecutionException, ValidationConflictException {
    assert get.forNamespace().isPresent() && get.forTable().isPresent(); // 断言命名空间和表名存在

    // If this transaction or another transaction inserts records into the index range,
    // the Get with index operation may retrieve multiple records, which would result in
    // an IllegalArgumentException. Therefore, we use Scan with index instead.
    Scan scanWithIndex = // 创建带索引的Scan操作
        Scan.newBuilder()
            .namespace(get.forNamespace().get()) // 设置命名空间
            .table(get.forTable().get()) // 设置表名
            .indexKey(get.getPartitionKey()) // 设置索引键
            .whereOr( // 设置条件
                get.getConjunctions().stream() // 获取所有条件
                    .map(c -> ConditionSetBuilder.andConditionSet(c.getConditions()).build()) // 构建条件集
                    .collect(Collectors.toSet())) // 收集为Set
            .consistency(get.getConsistency()) // 设置一致性级别
            .attributes(get.getAttributes()) // 设置属性
            .build(); // 构建Scan操作

    LinkedHashMap<Key, TransactionResult> results = new LinkedHashMap<>(1); // 创建结果Map，容量为1
    originalResult.ifPresent(r -> results.put(new Snapshot.Key(scanWithIndex, r, metadata), r)); // 如果有原始结果则添加到Map

    // Validate the result to check if there is no anti-dependency
    validateScanResults(storage, scanWithIndex, results, false); // 验证Scan结果，检查反依赖
  }

  private void validateGetResult( // 验证Get结果
      DistributedStorage storage, // 分布式存储
      Get get, // Get操作
      Optional<TransactionResult> originalResult, // 原始结果
      TableMetadata metadata) // 表元数据
      throws ExecutionException, ValidationConflictException {
    // Check if a read record is not changed
    Optional<TransactionResult> latestResult = // 获取最新结果
        storage
            .get(ConsensusCommitUtils.prepareGetForStorage(get, metadata)) // 执行Get操作
            .map(TransactionResult::new); // 转换为事务结果

    if (!get.getConjunctions().isEmpty()) { // 检查Get是否有条件
      // Because we also get records whose before images match the conjunctions, we need to check if
      // the current status of the records actually match the conjunctions.
      latestResult = // 过滤结果，检查当前状态是否匹配条件
          latestResult.filter(
              r ->
                  ScalarDbUtils.columnsMatchAnyOfConjunctions( // 检查列是否匹配任一条件
                      r.getColumns(), get.getConjunctions()));
    }

    if (isChanged(latestResult, originalResult)) { // 检查结果是否发生变化
      throwExceptionDueToAntiDependency(); // 抛出反依赖异常
    }
  }

  private TableMetadata getTableMetadata(Operation operation) throws ExecutionException { // 获取操作的表元数据
    TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据
        getTransactionTableMetadata(tableMetadataManager, operation);
    return transactionTableMetadata.getTableMetadata(); // 返回表元数据
  }

  private boolean isChanged( // 检查结果是否发生变化
      Optional<TransactionResult> latestResult, // 最新结果
      Optional<TransactionResult> result) { // 原始结果
    if (latestResult.isPresent() != result.isPresent()) { // 检查存在性是否不同
      return true; // 存在性不同则返回true
    }
    if (!latestResult.isPresent()) { // 检查是否都为空
      return false; // 都为空则返回false
    }
    return isChanged(latestResult.get(), result.get()); // 比较具体结果
  }

  private boolean isChanged(TransactionResult latestResult, TransactionResult result) { // 检查具体结果是否发生变化
    return !Objects.equals(latestResult.getId(), result.getId()); // 比较事务ID是否不同
  }

  private void throwExceptionDueToAntiDependency() throws ValidationConflictException { // 抛出反依赖异常
    throw new ValidationConflictException( // 创建验证冲突异常
        CoreError.CONSENSUS_COMMIT_ANTI_DEPENDENCY_FOUND.buildMessage(), id); // 构建错误消息并设置事务ID
  }

  @Immutable
  public static final class Key implements Comparable<Key> { // 键类，用于标识记录，实现Comparable接口以支持排序
    private final String namespace; // 命名空间
    private final String table; // 表名
    private final com.scalar.db.io.Key partitionKey; // 分区键
    private final Optional<com.scalar.db.io.Key> clusteringKey; // 聚类键（可选）

    public Key(Get get) { // 从Get操作创建键
      this((Operation) get); // 调用Operation构造函数
    }

    public Key(Get get, Result result, TableMetadata tableMetadata) { // 从Get操作和结果创建键
      this.namespace = get.forNamespace().get(); // 获取命名空间
      this.table = get.forTable().get(); // 获取表名
      this.partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata); // 从结果获取分区键
      this.clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata); // 从结果获取聚类键
    }

    public Key(Put put) { // 从Put操作创建键
      this((Operation) put); // 调用Operation构造函数
    }

    public Key(Delete delete) { // 从Delete操作创建键
      this((Operation) delete); // 调用Operation构造函数
    }

    public Key(Scan scan, Result result, TableMetadata tableMetadata) { // 从Scan操作和结果创建键
      this.namespace = scan.forNamespace().get(); // 获取命名空间
      this.table = scan.forTable().get(); // 获取表名
      this.partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata); // 从结果获取分区键
      this.clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata); // 从结果获取聚类键
    }

    private Key(Operation operation) { // 从操作创建键（私有构造函数）
      namespace = operation.forNamespace().get(); // 获取命名空间
      table = operation.forTable().get(); // 获取表名
      partitionKey = operation.getPartitionKey(); // 获取分区键
      clusteringKey = operation.getClusteringKey(); // 获取聚类键
    }

    public String getNamespace() { // 获取命名空间
      return namespace; // 返回命名空间
    }

    public String getTable() { // 获取表名
      return table; // 返回表名
    }

    public com.scalar.db.io.Key getPartitionKey() { // 获取分区键
      return partitionKey; // 返回分区键
    }

    public Optional<com.scalar.db.io.Key> getClusteringKey() { // 获取聚类键
      return clusteringKey; // 返回聚类键
    }

    @Override
    public int hashCode() { // 计算哈希码
      return Objects.hash(namespace, table, partitionKey, clusteringKey); // 使用所有字段计算哈希码
    }

    @Override
    public boolean equals(Object o) { // 判断对象是否相等
      if (o == this) { // 检查是否为同一对象
        return true; // 同一对象则返回true
      }
      if (!(o instanceof Key)) { // 检查是否为Key类型
        return false; // 不是Key类型则返回false
      }
      Key another = (Key) o; // 转换为Key类型
      return this.namespace.equals(another.namespace) // 比较命名空间
          && this.table.equals(another.table) // 比较表名
          && this.partitionKey.equals(another.partitionKey) // 比较分区键
          && this.clusteringKey.equals(another.clusteringKey); // 比较聚类键
    }

    @Override
    public int compareTo(Key o) { // 比较两个键的大小
      return ComparisonChain.start() // 创建比较链
          .compare(this.namespace, o.namespace) // 比较命名空间
          .compare(this.table, o.table) // 比较表名
          .compare(this.partitionKey, o.partitionKey) // 比较分区键
          .compare( // 比较聚类键
              this.clusteringKey.orElse(null), // 获取聚类键，如果不存在则为null
              o.clusteringKey.orElse(null), // 获取另一个键的聚类键，如果不存在则为null
              Comparator.nullsFirst(Comparator.naturalOrder())) // 使用null优先的自然顺序比较器
          .result(); // 返回比较结果
    }

    @Override
    public String toString() { // 转换为字符串表示
      return MoreObjects.toStringHelper(this) // 创建字符串帮助器
          .add("namespace", namespace) // 添加命名空间
          .add("table", table) // 添加表名
          .add("partitionKey", partitionKey) // 添加分区键
          .add("clusteringKey", clusteringKey) // 添加聚类键
          .toString(); // 生成字符串
    }
  }

  @VisibleForTesting
  static class ScannerInfo { // Scanner信息类，用于存储未完全扫描的Scanner信息
    public final Scan scan; // Scan操作
    public final LinkedHashMap<Key, TransactionResult> results; // 扫描结果

    public ScannerInfo(Scan scan, LinkedHashMap<Key, TransactionResult> results) { // 构造函数
      this.scan = scan; // 设置Scan操作
      this.results = results; // 设置扫描结果
    }

    @Override
    public boolean equals(Object o) { // 判断对象是否相等
      if (this == o) { // 检查是否为同一对象
        return true; // 同一对象则返回true
      }
      if (!(o instanceof ScannerInfo)) { // 检查是否为ScannerInfo类型
        return false; // 不是ScannerInfo类型则返回false
      }
      ScannerInfo that = (ScannerInfo) o; // 转换为ScannerInfo类型
      return Objects.equals(scan, that.scan) && Objects.equals(results, that.results); // 比较Scan操作和结果
    }

    @Override
    public int hashCode() { // 计算哈希码
      return Objects.hash(scan, results); // 使用Scan操作和结果计算哈希码
    }
  }
}