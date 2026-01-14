package com.scalar.db.api;

import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.UnsatisfiedConditionException;
import java.util.List;
import java.util.Optional;

/** An interface for transactional CRUD operations for transaction managers. */
public interface TransactionManagerCrudOperable extends CrudOperable<TransactionException> { // 事务管理器的CRUD操作接口，继承自CrudOperable接口并指定异常类型为TransactionException，定义了在事务上下文中执行增删改查操作的方法规范

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的get方法
  Optional<Result> get(Get get) // 执行单条记录的读取操作，返回Optional包装的Result对象，如果记录不存在则返回Optional.empty()
      throws CrudConflictException, CrudException, UnknownTransactionStatusException; // 可能抛出事务冲突异常、CRUD异常或未知事务状态异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的scan方法
  List<Result> scan(Scan scan) // 执行范围扫描操作，返回符合条件的Result列表，支持分页和过滤
      throws CrudConflictException, CrudException, UnknownTransactionStatusException; // 可能抛出事务冲突异常、CRUD异常或未知事务状态异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   */
  @Override // 重写父接口的getScanner方法
  Scanner getScanner(Scan scan) throws CrudConflictException, CrudException; // 获取扫描器对象，用于流式处理大量扫描结果，避免一次性加载所有数据到内存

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
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0.
   */
  @Deprecated // 标记为已过时，建议使用mutate方法替代
  @Override // 重写父接口的put方法
  void put(Put put) // 执行单条记录的插入或更新操作（Put语义），如果记录已存在则覆盖
      throws CrudConflictException, CrudException, UnsatisfiedConditionException, // 可能抛出事务冲突异常、CRUD异常、条件不满足异常
          UnknownTransactionStatusException; // 或未知事务状态异常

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
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0. Use {@link #mutate(List)}
   *     instead.
   */
  @Deprecated // 标记为已过时，建议使用mutate方法替代以获得更好的批量处理性能
  @Override // 重写父接口的批量put方法
  void put(List<Put> puts) // 执行批量插入或更新操作，原子性地处理多条Put记录
      throws CrudConflictException, CrudException, UnsatisfiedConditionException, // 可能抛出事务冲突异常、CRUD异常、条件不满足异常
          UnknownTransactionStatusException; // 或未知事务状态异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的insert方法
  void insert(Insert insert) // 执行单条记录的插入操作，如果记录已存在则失败（与Put不同）
      throws CrudConflictException, CrudException, UnknownTransactionStatusException; // 可能抛出事务冲突异常、CRUD异常或未知事务状态异常

  /**
   * {@inheritDoc}
   *
   * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CrudException if the transaction CRUD operation fails due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的upsert方法
  void upsert(Upsert upsert) // 执行插入或更新操作（Update+Insert组合），如果记录存在则更新，不存在则插入
      throws CrudConflictException, CrudException, UnknownTransactionStatusException; // 可能抛出事务冲突异常、CRUD异常或未知事务状态异常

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
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的update方法
  void update(Update update) // 执行单条记录的更新操作，仅更新记录中指定的列，记录必须已存在
      throws CrudConflictException, CrudException, UnsatisfiedConditionException, // 可能抛出事务冲突异常、CRUD异常、条件不满足异常
          UnknownTransactionStatusException; // 或未知事务状态异常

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
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的delete方法
  void delete(Delete delete) // 执行单条记录的删除操作，支持条件删除
      throws CrudConflictException, CrudException, UnsatisfiedConditionException, // 可能抛出事务冲突异常、CRUD异常、条件不满足异常
          UnknownTransactionStatusException; // 或未知事务状态异常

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
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0. Use {@link #mutate(List)}
   *     instead.
   */
  @Deprecated // 标记为已过时，建议使用mutate方法替代
  @Override // 重写父接口的批量delete方法
  void delete(List<Delete> deletes) // 执行批量删除操作，原子性地处理多条Delete记录
      throws CrudConflictException, CrudException, UnsatisfiedConditionException, // 可能抛出事务冲突异常、CRUD异常、条件不满足异常
          UnknownTransactionStatusException; // 或未知事务状态异常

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
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的mutate方法
  void mutate(List<? extends Mutation> mutations) // 执行混合变更操作，支持在一个调用中同时处理Put、Delete、Update等多种变更类型，原子性更强
      throws CrudConflictException, CrudException, UnsatisfiedConditionException, // 可能抛出事务冲突异常、CRUD异常、条件不满足异常
          UnknownTransactionStatusException; // 或未知事务状态异常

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
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  @Override // 重写父接口的batch方法
  List<BatchResult> batch(List<? extends Operation> operations) // 批量执行多种操作（包括读和写），返回每个操作的结果，支持更复杂的批量处理场景
      throws CrudConflictException, CrudException, UnsatisfiedConditionException, // 可能抛出事务冲突异常、CRUD异常、条件不满足异常
          UnknownTransactionStatusException; // 或未知事务状态异常

  interface Scanner extends CrudOperable.Scanner<TransactionException> { // 内部扫描器接口，继承自CrudOperable.Scanner，用于流式处理扫描结果，支持事务异常处理
    /**
     * {@inheritDoc}
     *
     * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
     *     (e.g., a conflict error). You can retry the transaction from the beginning
     * @throws CrudException if the transaction CRUD operation fails due to transient or
     *     nontransient faults. You can try retrying the transaction from the beginning, but the
     *     transaction may still fail if the cause is nontransient
     */
    @Override // 重写父接口的one方法
    Optional<Result> one() throws CrudConflictException, CrudException; // 从扫描器中获取下一个结果，返回Optional包装，如果没有更多结果则返回Optional.empty()

    /**
     * {@inheritDoc}
     *
     * @throws CrudConflictException if the transaction CRUD operation fails due to transient faults
     *     (e.g., a conflict error). You can retry the transaction from the beginning
     * @throws CrudException if the transaction CRUD operation fails due to transient or
     *     nontransient faults. You can try retrying the transaction from the beginning, but the
     *     transaction may still fail if the cause is nontransient
     */
    @Override // 重写父接口的all方法
    List<Result> all() throws CrudConflictException, CrudException; // 获取扫描器中所有剩余的结果，一次性返回列表

    /**
     * {@inheritDoc}
     *
     * @throws CrudException if closing the scanner fails
     * @throws UnknownTransactionStatusException if the status of the commit is unknown
     */
    @Override // 重写父接口的close方法
    void close() throws CrudException, UnknownTransactionStatusException; // 关闭扫描器并释放相关资源，必须在使用完毕后调用以避免资源泄漏
  }
}
