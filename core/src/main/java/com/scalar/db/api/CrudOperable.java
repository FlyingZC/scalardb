package com.scalar.db.api;

import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.PreparationConflictException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.UnsatisfiedConditionException;
import java.util.List;
import java.util.Optional;

/**
 * An interface for transactional CRUD operations. Note that the LINEARIZABLE consistency level is
 * always used in transactional CRUD operations, so {@link Consistency} specified for CRUD
 * operations is ignored.
 *
 * @param <E> the type of {@link TransactionException} that the implementation throws if the
 *     operation fails
 */
public interface CrudOperable<E extends TransactionException> { // 定义事务性CRUD操作的接口，规定了所有事务性读写操作的基本契约，支持Get、Scan、Put、Insert、Update、Delete等操作，使用LINEARIZABLE一致性级别

  /**
   * Retrieves a result from the storage through a transaction with the specified {@link Get}
   * command with a primary key and returns the result.
   *
   * @param get a {@code Get} command
   * @return an {@code Optional} with the returned result
   * @throws E if the transaction CRUD operation fails
   */
  Optional<Result> get(Get get) throws E; // 通过事务根据主键从存储中检索单个结果，返回Optional包装的结果对象，操作失败时抛出指定类型的事务异常

  /**
   * Retrieves results from the storage through a transaction with the specified {@link Scan} or
   * {@link ScanAll} or {@link ScanWithIndex} command with a partition key and returns a list of
   * {@link Result}. Results can be filtered by specifying a range of clustering keys.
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
   * @param scan a {@code Scan} command
   * @return a list of {@link Result}
   * @throws E if the transaction CRUD operation fails
   */
  List<Result> scan(Scan scan) throws E; // 通过事务执行扫描操作，支持Scan（按分区键扫描）、ScanAll（全表扫描）、ScanWithIndex（按索引扫描）三种模式，返回结果列表

  /**
   * Retrieves results from the storage through a transaction with the specified {@link Scan} or
   * {@link ScanAll} or {@link ScanWithIndex} command with a partition key and returns a {@link
   * Scanner} to iterate over the results. Results can be filtered by specifying a range of
   * clustering keys.
   *
   * @param scan a {@code Scan} command
   * @return a {@code Scanner} to iterate over the results
   * @throws E if the transaction CRUD operation fails
   */
  Scanner<E> getScanner(Scan scan) throws E; // 通过事务执行扫描操作并返回Scanner对象，支持流式迭代结果，适用于大数据量场景

  /**
   * Inserts an entry into or updates an entry in the underlying storage through a transaction with
   * the specified {@link Put} command. If a condition is specified in the {@link Put} command, and
   * if the condition is not satisfied or the entry does not exist, it throws {@link
   * UnsatisfiedConditionException}.
   *
   * @param put a {@code Put} command
   * @throws E if the transaction CRUD operation fails
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  void put(Put put) throws E; // 通过事务插入或更新单个记录，如果指定了条件且条件不满足或记录不存在则抛出UnsatisfiedConditionException，已废弃请使用mutate方法

  /**
   * Inserts multiple entries into or updates multiple entries in the underlying storage through a
   * transaction with the specified list of {@link Put} commands. If a condition is specified in the
   * {@link Put} command, and if the condition is not satisfied or the entry does not exist, it
   * throws {@link UnsatisfiedConditionException}.
   *
   * @param puts a list of {@code Put} commands
   * @throws E if the transaction CRUD operation fails
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0. Use {@link #mutate(List)}
   *     instead.
   */
  @Deprecated
  void put(List<Put> puts) throws E; // 通过事务批量插入或更新多个记录，如果指定了条件且条件不满足或记录不存在则抛出UnsatisfiedConditionException，已废弃请使用mutate方法

  /**
   * Inserts an entry into the underlying storage through a transaction with the specified {@link
   * Insert} command. If the entry already exists, a conflict error occurs. Note that the location
   * where the conflict error is thrown depends on the implementation of the transaction manager.
   * This method may throw {@link CrudConflictException}. Alternatively, {@link
   * DistributedTransaction#commit()} or {@link TwoPhaseCommitTransaction#prepare()} may throw
   * {@link CommitConflictException} or {@link PreparationConflictException} respectively in case of
   * a conflict error.
   *
   * @param insert a {@code Insert} command
   * @throws E if the transaction CRUD operation fails
   */
  void insert(Insert insert) throws E; // 通过事务插入单个记录，如果记录已存在则抛出冲突异常，冲突异常可能在当前方法抛出，也可能在commit或prepare阶段抛出

  /**
   * Inserts an entry into or updates an entry in the underlying storage through a transaction with
   * the specified {@link Upsert} command. If the entry already exists, it is updated; otherwise, it
   * is inserted.
   *
   * @param upsert a {@code Upsert} command
   * @throws E if the transaction CRUD operation fails
   */
  void upsert(Upsert upsert) throws E; // 通过事务执行插入或更新操作，记录存在则更新，不存在则插入

  /**
   * Updates an entry in the underlying storage through a transaction with the specified {@link
   * Update} command. If the entry does not exist, it does nothing. If a condition is specified in
   * the {@link Update} command, and if the condition is not satisfied or the entry does not exist,
   * it throws {@link UnsatisfiedConditionException}.
   *
   * @param update an {@code Update} command
   * @throws E if the transaction CRUD operation fails
   */
  void update(Update update) throws E; // 通过事务更新单个已存在的记录，记录不存在时不做任何操作，如果指定了条件且条件不满足或记录不存在则抛出UnsatisfiedConditionException

  /**
   * Deletes an entry from the underlying storage through a transaction with the specified {@link
   * Delete} command. If a condition is specified in the {@link Delete} command, and if the
   * condition is not satisfied or the entry does not exist, it throws {@link
   * UnsatisfiedConditionException}.
   *
   * @param delete a {@code Delete} command
   * @throws E if the transaction CRUD operation fails
   */
  void delete(Delete delete) throws E; // 通过事务删除单个记录，如果指定了条件且条件不满足或记录不存在则抛出UnsatisfiedConditionException

  /**
   * Deletes entries from the underlying storage through a transaction with the specified list of
   * {@link Delete} commands. If a condition is specified in the {@link Delete} command, and if the
   * condition is not satisfied or the entry does not exist, it throws {@link
   * UnsatisfiedConditionException}.
   *
   * @param deletes a list of {@code Delete} commands
   * @throws E if the transaction CRUD operation fails
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0. Use {@link #mutate(List)}
   *     instead.
   */
  @Deprecated
  void delete(List<Delete> deletes) throws E; // 通过事务批量删除多个记录，如果指定了条件且条件不满足或记录不存在则抛出UnsatisfiedConditionException，已废弃请使用mutate方法

  /**
   * Mutates entries of the underlying storage through a transaction with the specified list of
   * {@link Mutation} commands.
   *
   * @param mutations a list of {@code Mutation} commands
   * @throws E if the transaction CRUD operation fails
   */
  void mutate(List<? extends Mutation> mutations) throws E; // 通过事务执行批量变更操作，支持Put、Insert、Upsert、Update、Delete等多种Mutation类型的混合操作

  /**
   * Executes multiple operations in a batch through a transaction with the specified list of {@link
   * Operation} commands and returns a list of {@link BatchResult} that contains results of the
   * operations. Note that the order of the results corresponds to the order of the operations.
   *
   * @param operations a list of {@code Operation} commands
   * @return a list of {@code BatchResult} that contains results of the operations
   * @throws E if any of the transaction CRUD operations fails
   */
  List<BatchResult> batch(List<? extends Operation> operations) throws E; // 通过事务执行批量操作，支持读操作和写操作的混合执行，返回与操作顺序对应的批量结果列表

  /** A scanner abstraction for iterating results. */
  interface Scanner<E extends TransactionException> extends AutoCloseable, Iterable<Result> { // 定义扫描器接口，用于流式迭代扫描结果，支持自动关闭和迭代器模式

    /**
     * Returns the next result.
     *
     * @return an {@code Optional} containing the next result if available, or empty if no more
     *     results
     * @throws E if the operation fails
     */
    Optional<Result> one() throws E; // 返回下一个结果，如果没有更多结果则返回空Optional，操作失败时抛出异常

    /**
     * Returns all remaining results.
     *
     * @return a {@code List} containing all remaining results
     * @throws E if the operation fails
     */
    List<Result> all() throws E; // 返回所有剩余的结果列表，操作失败时抛出异常

    /**
     * Closes the scanner.
     *
     * @throws E if closing the scanner fails
     */
    @Override
    void close() throws E; // 关闭扫描器并释放相关资源，操作失败时抛出异常
  }

  /** A batch operation result returned by {@link CrudOperable#batch(List)}. */
  interface BatchResult { // 定义批量操作结果接口，用于封装batch操作中每个操作的结果

    /**
     * Returns the type of the operation.
     *
     * @return the operation type
     */
    Type getType(); // 返回操作的类型，包括GET、SCAN、PUT、INSERT、UPSERT、UPDATE、DELETE

    /**
     * Returns a result of a get operation.
     *
     * @return an {@code Optional} with the returned result
     */
    Optional<Result> getGetResult(); // 返回GET操作的结果，使用Optional包装

    /**
     * Returns a list of results of a scan operation.
     *
     * @return a list of {@link Result}
     */
    List<Result> getScanResult(); // 返回SCAN操作的结果列表

    enum Type { // 定义操作类型的枚举，标识批量操作中每个操作的具体类型
      GET, // 表示GET操作类型
      SCAN, // 表示SCAN操作类型
      PUT, // 表示PUT操作类型
      INSERT, // 表示INSERT操作类型
      UPSERT, // 表示UPSERT操作类型
      UPDATE, // 表示UPDATE操作类型
      DELETE // 表示DELETE操作类型
    }
  }
}