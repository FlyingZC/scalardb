package com.scalar.db.api; // 定义包名，该接口位于com.scalar.db.api包下

import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类，用于处理存储操作失败时的异常
import java.util.List; // 导入List集合类，用于处理批量操作时的命令列表
import java.util.Optional; // 导入Optional类，用于包装可能为空的返回值，避免空指针异常

/**
 * A storage abstraction for interacting with distributed storage implementations. The user can
 * execute CRUD operations to the storage by passing {@link Operation} commands such as {@link Get},
 * {@link Scan}, {@link Put} and {@link Delete}, which specify the location of storage entries and
 * optional information.
 *
 * <p>The data model behind this abstraction is a multi-dimensional map based on key-value data
 * model. A logical record (or entry) is composed of partition key, clustering key and a set of
 * columns. The column value is uniquely mapped by a primary key composed of partition key,
 * clustering key and column name as described in the following scheme.
 *
 * <p>(partition key, clustering key, column name) {@code =>} column value
 *
 * <p>The physical data model is a multi-dimensional map distributed to multiple nodes by key-based
 * hash partitioning. Entries are assumed to be hash-partitioned by partition key (even though an
 * underlying implementation supports range partitioning). Records with the same partition key,
 * which we call a partition, are sorted by clustering key. Thus, each entry in the storage can be
 * located with the partition key and the clustering key, which we call it primary key. Both a
 * partition key and a clustering key also comprise a list of values. Having clustering key is
 * optional, so in that case, primary key is composed of only partition key.
 *
 * <h3>Usage Examples</h3>
 *
 * Here is a simple example to demonstrate how to use them. (Exception handling is omitted for
 * readability.)
 *
 * <pre>{@code
 * StorageFactory factory = StorageFactory.create(configFilePath);
 * DistributedStorage storage = factory.getStorage();
 *
 * // Inserts a new entry which has the primary key value 0 to the storage.
 * // Assumes that the namespace name and the table name are NAMESPACE and TABLE respectively, and
 * // the primary key is composed of a integer column named COL_NAME.
 * Put put =
 *     Put.newBuilder()
 *         .namespace(NAMESPACE)
 *         .table(TABLE)
 *         .partitionKey(Key.ofInt(COL_NAME, 0))
 *         ...
 *         .build();
 * storage.put(put);
 *
 * // Retrieves the entry from the storage.
 * Get get =
 *     Get.newBuilder()
 *         .namespace(NAMESPACE)
 *         .table(TABLE)
 *         .partitionKey(Key.ofInt(COL_NAME, 0))
 *         .build();
 * Optional<Result> result = storage.get(get);
 *
 * // Deletes an entry which has the primary key value 1.
 * Delete delete =
 *     Delete.newBuilder()
 *         .namespace(NAMESPACE)
 *         .table(TABLE)
 *         .partitionKey(Key.ofInt(COL_NAME, 0))
 *         .build();
 * storage.delete(delete);
 * }</pre>
 *
 * @author Hiroyuki Yamada
 */
public interface DistributedStorage extends AutoCloseable { // 分布式存储接口，定义了与分布式存储系统交互的核心抽象，继承AutoCloseable以支持资源自动关闭，支持Get、Scan、Put、Delete等CRUD操作
  /**
   * Sets the specified namespace and the table name as default values in the instance.
   *
   * @param namespace default namespace to operate for
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，从3.6.0版本开始弃用，将在5.0.0版本移除
  void with(String namespace, String tableName); // 设置默认的命名空间和表名，后续操作可以省略这些参数，已弃用

  /**
   * Sets the specified namespace as a default value in the instance.
   *
   * @param namespace default namespace to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，从3.6.0版本开始弃用，将在5.0.0版本移除
  void withNamespace(String namespace); // 设置默认的命名空间，后续操作可以省略命名空间参数，已弃用

  /**
   * Returns the namespace.
   *
   * @return an {@code Optional} with the namespace
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，从3.6.0版本开始弃用，将在5.0.0版本移除
  Optional<String> getNamespace(); // 获取当前设置的默认命名空间，返回Optional包装的字符串，已弃用

  /**
   * Sets the specified table name as a default value in the instance.
   *
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，从3.6.0版本开始弃用，将在5.0.0版本移除
  void withTable(String tableName); // 设置默认的表名，后续操作可以省略表名参数，已弃用

  /**
   * Returns the table name.
   *
   * @return an {@code Optional} with the table name
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，从3.6.0版本开始弃用，将在5.0.0版本移除
  Optional<String> getTable(); // 获取当前设置的默认表名，返回Optional包装的字符串，已弃用

  /**
   * Retrieves a result from the underlying storage with the specified {@link Get} command with a
   * primary key and returns the result.
   *
   * @param get a {@code Get} command
   * @return an {@code Optional} with the returned result
   * @throws ExecutionException if the operation fails
   */
  Optional<Result> get(Get get) throws ExecutionException; // 根据Get命令指定的主键从底层存储中获取单个结果，返回Optional包装的Result对象，操作失败时抛出ExecutionException

  /**
   * Retrieves results from the underlying storage with the specified {@link Scan} or {@link
   * ScanAll} or {@link ScanWithIndex} command and returns {@link Scanner} to iterate the results.
   *
   * <ul>
   *   <li>{@link Scan} : by specifying a partition key, it will return results within the
   *       partition. Results can be filtered by specifying a range of clustering keys.
   *   <li>{@link ScanAll} : for a given table, it will return all its records even if they span
   *       several partitions.
   *   <li>{@link ScanWithIndex} : by specifying an index key, it will return results within the
   *       index.
   * </ul>
   *
   * @param scan a {@code Scan} or {@code ScanAll} command
   * @return {@link Scanner} to iterate results
   * @throws ExecutionException if the operation fails
   */
  Scanner scan(Scan scan) throws ExecutionException; // 根据Scan命令执行扫描操作，Scan支持分区键扫描、ScanAll全表扫描、ScanWithIndex索引扫描，返回Scanner迭代器以遍历结果，操作失败时抛出ExecutionException

  /**
   * Inserts an entry into or updates an entry to the underlying storage with the specified {@link
   * Put} command.
   *
   * @param put a {@code Put} command
   * @throws ExecutionException if the operation fails
   */
  void put(Put put) throws ExecutionException; // 根据Put命令向底层存储插入新条目或更新现有条目，操作失败时抛出ExecutionException

  /**
   * Inserts multiple entries into or updates multiple entries within the same partition to the
   * underlying storage with the specified list of {@link Put} commands. When entries spanning
   * multiple partitions are inserted, this will throw {@code MultiPartitionException}.
   *
   * @param puts a list of {@code Put} commands
   * @throws ExecutionException if the operation fails
   */
  void put(List<Put> puts) throws ExecutionException; // 批量执行Put操作，插入或更新同一分区的多个条目，如果跨越多个分区会抛出MultiPartitionException，操作失败时抛出ExecutionException

  /**
   * Deletes an entry from the underlying storage with the specified {@link Delete} command.
   *
   * @param delete a {@code Delete} command
   * @throws ExecutionException if the operation fails
   */
  void delete(Delete delete) throws ExecutionException; // 根据Delete命令从底层存储中删除单个条目，操作失败时抛出ExecutionException

  /**
   * Deletes entries from the underlying storage with the specified list of {@link Delete} commands.
   *
   * @param deletes a list of {@code Delete} commands
   * @throws ExecutionException if the operation fails
   */
  void delete(List<Delete> deletes) throws ExecutionException; // 批量执行Delete操作，删除多个条目，操作失败时抛出ExecutionException

  /**
   * Mutates entries of the underlying storage with the specified list of {@link Mutation} commands.
   *
   * <p>Note that this method only supports mutations within the atomicity unit specified by {@link
   * StorageInfo#getMutationAtomicityUnit()}. For example, if the atomicity unit of the storage is
   * {@link StorageInfo.MutationAtomicityUnit#PARTITION}, the mutations must occur within the same
   * partition. Also note that the maximum number of mutations that can be performed atomically is
   * defined by {@link StorageInfo#getMaxAtomicMutationsCount()}.
   *
   * <p>To retrieve storage information, use {@link DistributedStorageAdmin#getStorageInfo(String)}.
   *
   * @param mutations a list of {@code Mutation} commands
   * @throws ExecutionException if the operation fails
   */
  void mutate(List<? extends Mutation> mutations) throws ExecutionException; // 根据Mutation命令列表执行变异操作（包括Put和Delete），所有变异必须在同一原子性单元内执行（如同一分区），原子变异的最大数量由StorageInfo#getMaxAtomicMutationsCount()定义，操作失败时抛出ExecutionException

  /**
   * Closes connections to the cluster. The connections are shared among multiple services such as
   * StorageService and TransactionService, thus this should only be used when closing applications.
   */
  @Override // 重写AutoCloseable接口的close方法
  void close(); // 关闭与集群的连接，连接在StorageService和TransactionService等服务间共享，仅在关闭应用程序时使用此方法
}