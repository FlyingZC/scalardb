package com.scalar.db.api;

import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.UnsatisfiedConditionException;
import java.util.List;
import java.util.Optional;

/** An interface for transactional CRUD operations for transactions. */ // 定义事务性CRUD操作的接口，扩展自CrudOperable接口，用于在事务上下文中执行增删改查操作
public interface TransactionCrudOperable extends CrudOperable<CrudException> { // 事务性CRUD操作接口，继承CrudOperable并指定异常类型为CrudException，提供事务安全的数据库操作方法

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   */
  @Override // 重写父接口方法，提供事务性查询操作
  Optional<Result> get(Get get) throws CrudConflictException, CrudException; // 根据Get操作对象查询单条记录，返回Optional包装的Result结果，可能抛出冲突异常或通用CRUD异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   */
  @Override // 重写父接口方法，提供事务性范围查询操作
  List<Result> scan(Scan scan) throws CrudConflictException, CrudException; // 根据Scan操作对象执行范围查询，返回结果列表，可能抛出冲突异常或通用CRUD异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   */
  @Override // 重写父接口方法，提供事务性游标查询操作
  Scanner getScanner(Scan scan) throws CrudConflictException, CrudException; // 根据Scan操作对象创建游标扫描器，用于流式处理大量数据，可能抛出冲突异常或通用CRUD异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnsatisfiedConditionException if a condition is specified, and if the condition is not
   *     satisfied or the entry does not exist
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0.
   */
  @Deprecated // 标记为已弃用，建议使用mutate方法替代
  @Override // 重写父接口方法，提供事务性插入或更新操作
  void put(Put put) throws CrudConflictException, CrudException, UnsatisfiedConditionException; // 执行Put操作（插入或更新单条记录），可能抛出冲突异常、通用CRUD异常或条件不满足异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnsatisfiedConditionException if a condition is specified, and if the condition is not
   *     satisfied or the entry does not exist
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0. Use {@link #mutate(List)}
   *     instead.
   */
  @Deprecated // 标记为已弃用，建议使用mutate方法替代
  @Override // 重写父接口方法，提供事务性批量插入或更新操作
  void put(List<Put> puts) // 批量执行Put操作（插入或更新多条记录），提高批量操作效率
      throws CrudConflictException, CrudException, UnsatisfiedConditionException; // 可能抛出冲突异常、通用CRUD异常或条件不满足异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   */
  @Override // 重写父接口方法，提供事务性插入操作
  void insert(Insert insert) throws CrudConflictException, CrudException; // 执行Insert操作（仅插入新记录，如果记录已存在则失败），可能抛出冲突异常或通用CRUD异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   */
  @Override // 重写父接口方法，提供事务性插入或更新操作（如果存在则更新，不存在则插入）
  void upsert(Upsert upsert) throws CrudConflictException, CrudException; // 执行Upsert操作（更新或插入），确保记录存在，可能抛出冲突异常或通用CRUD异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnsatisfiedConditionException if a condition is specified, and if the condition is not
   *     satisfied or the entry does not exist
   */
  @Override // 重写父接口方法，提供事务性更新操作
  void update(Update update) // 执行Update操作（仅更新已存在的记录），支持条件更新
      throws CrudConflictException, CrudException, UnsatisfiedConditionException; // 可能抛出冲突异常、通用CRUD异常或条件不满足异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnsatisfiedConditionException if a condition is specified, and if the condition is not
   *     satisfied or the entry does not exist
   */
  @Override // 重写父接口方法，提供事务性删除操作
  void delete(Delete delete) // 执行Delete操作（删除记录），支持条件删除
      throws CrudConflictException, CrudException, UnsatisfiedConditionException; // 可能抛出冲突异常、通用CRUD异常或条件不满足异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnsatisfiedConditionException if a condition is specified, and if the condition is not
   *     satisfied or the entry does not exist
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0. Use {@link #mutate(List)}
   *     instead.
   */
  @Deprecated // 标记为已弃用，建议使用mutate方法替代
  @Override // 重写父接口方法，提供事务性批量删除操作
  void delete(List<Delete> deletes) // 批量执行Delete操作（删除多条记录），提高批量操作效率
      throws CrudConflictException, CrudException, UnsatisfiedConditionException; // 可能抛出冲突异常、通用CRUD异常或条件不满足异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnsatisfiedConditionException if a condition is specified in a {@link Put}, {@link
   *     Delete}, or {@link Update} command, and if the condition is not satisfied or the entry does
   *     not exist
   */
  @Override // 重写父接口方法，提供事务性混合变更操作
  void mutate(List<? extends Mutation> mutations) // 执行混合变更操作（可包含Put、Delete、Update的任意组合），原子性执行多个变更
      throws CrudConflictException, CrudException, UnsatisfiedConditionException; // 可能抛出冲突异常、通用CRUD异常或条件不满足异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnsatisfiedConditionException if a condition is specified in a {@link Put}, {@link
   *     Delete}, or {@link Update} command, and if the condition is not satisfied or the entry does
   *     not exist
   */
  @Override // 重写父接口方法，提供事务性批量操作
  List<BatchResult> batch(List<? extends Operation> operations) // 执行批量操作（可包含读和写操作的任意组合），返回每个操作的结果
      throws CrudConflictException, CrudException, UnsatisfiedConditionException; // 可能抛出冲突异常、通用CRUD异常或条件不满足异常

  interface Scanner extends CrudOperable.Scanner<CrudException> { // 事务性扫描器接口，继承自CrudOperable.Scanner，用于流式处理查询结果
    /**
     * {@inheritDoc}
     *
     * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
     *     (e.g., a conflict error). You can retry the transaction from the beginning
     * @throws CrudException if the transaction CRUD operation fails due to transient or
     *     nontransient faults. You can try retrying the transaction from the beginning, but the
     *     transaction may still fail if the cause is nontransient
     */
    @Override // 重写父接口方法，获取单个结果
    Optional<Result> one() throws CrudConflictException, CrudException; // 返回下一个查询结果，如果没有更多结果则返回空Optional，可能抛出冲突异常或通用CRUD异常

    /**
     * {@inheritDoc}
     *
     * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
     *     (e.g., a conflict error). You can retry the transaction from the beginning
     * @throws CrudException if the transaction CRUD operation fails due to transient or
     *     nontransient faults. You can try retrying the transaction from the beginning, but the
     *     transaction may still fail if the cause is nontransient
     */
    @Override // 重写父接口方法，获取所有剩余结果
    List<Result> all() throws CrudConflictException, CrudException; // 返回所有剩余的查询结果列表，可能抛出冲突异常或通用CRUD异常

    /**
     * {@inheritDoc}
     *
     * @throws CrudException if closing the scanner fails
     */
    @Override // 重写父接口方法，关闭扫描器
    void close() throws CrudException; // 关闭扫描器并释放相关资源，可能抛出通用CRUD异常
  }
}
