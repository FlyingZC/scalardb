package com.scalar.db.api;

import com.scalar.db.exception.transaction.AbortException;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.PreparationConflictException;
import com.scalar.db.exception.transaction.PreparationException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.ValidationConflictException;
import com.scalar.db.exception.transaction.ValidationException;
import java.util.Optional;

/**
 * A transaction abstraction based on a two-phase commit protocol for interacting with the
 * underlying storage and database implementations.
 */
public interface TwoPhaseCommitTransaction extends TransactionCrudOperable { // 基于两阶段提交协议的事务抽象接口，用于与底层存储和数据库实现进行交互，继承自TransactionCrudOperable接口以获得CRUD操作能力

  /**
   * Returns the ID of a transaction.
   *
   * @return the ID of a transaction
   */
  String getId(); // 获取当前事务的唯一标识符，用于事务追踪和恢复

  /**
   * Sets the specified namespace and the table name as default values in the instance.
   *
   * @param namespace default namespace to operate for
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  void with(String namespace, String tableName); // 设置默认的命名空间和表名，后续操作可省略这些参数，已废弃，将在5.0.0版本移除

  /**
   * Sets the specified namespace as a default value in the instance.
   *
   * @param namespace default namespace to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  void withNamespace(String namespace); // 设置默认的命名空间，后续操作可省略该参数，已废弃，将在5.0.0版本移除

  /**
   * Returns the namespace.
   *
   * @return an {@code Optional} with the namespace
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  Optional<String> getNamespace(); // 获取当前设置的默认命名空间，返回Optional以处理可能为空的情况，已废弃，将在5.0.0版本移除

  /**
   * Sets the specified table name as a default value in the instance.
   *
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  void withTable(String tableName); // 设置默认的表名，后续操作可省略该参数，已废弃，将在5.0.0版本移除

  /**
   * Returns the table name.
   *
   * @return an {@code Optional} with the table name
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  Optional<String> getTable(); // 获取当前设置的默认表名，返回Optional以处理可能为空的情况，已废弃，将在5.0.0版本移除

  /**
   * Prepares a transaction.
   *
   * @throws PreparationConflictException if the transaction fails to prepare due to transient
   *     faults (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws PreparationException if the transaction fails to prepare due to transient or
   *     nontransient faults. You can try retrying the transaction from the beginning, but the
   *     transaction may still fail if the cause is nontransient
   */
  void prepare() throws PreparationConflictException, PreparationException; // 两阶段提交协议的第一阶段：准备阶段，将事务的所有操作持久化到存储中，为提交做准备

  /**
   * Validates a transaction. Depending on the concurrency control algorithm, you need a validation
   * phase for a transaction.
   *
   * @throws ValidationConflictException if the transaction fails to validate due to transient
   *     faults (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws ValidationException if the transaction fails to validate due to transient or
   *     nontransient faults. You can try retrying the transaction from the beginning, but the
   *     transaction may still fail if the cause is nontransient
   */
  void validate() throws ValidationConflictException, ValidationException; // 验证事务，根据并发控制算法，某些事务需要验证阶段来检查是否与其他事务冲突

  /**
   * Commits a transaction.
   *
   * @throws CommitConflictException if the transaction fails to commit due to transient faults
   *     (e.g., a conflict error). You can retry the transaction from the beginning
   * @throws CommitException if the transaction fails to commit due to transient or nontransient
   *     faults. You can try retrying the transaction from the beginning, but the transaction may
   *     still fail if the cause is nontransient
   * @throws UnknownTransactionStatusException if the status of the commit is unknown
   */
  void commit() throws CommitConflictException, CommitException, UnknownTransactionStatusException; // 两阶段提交协议的第二阶段：提交阶段，正式提交事务，使所有操作对其他事务可见

  /**
   * Rolls back a transaction.
   *
   * @throws RollbackException if the transaction fails to roll back due to transient or
   *     nontransient faults
   */
  void rollback() throws RollbackException; // 回滚事务，撤销事务的所有操作，释放资源

  /**
   * Aborts a transaction. This method is an alias of {@link #rollback()}.
   *
   * @throws AbortException if the transaction fails to abort due to transient or nontransient
   *     faults
   */
  default void abort() throws AbortException { // 终止事务，这是rollback方法的别名，提供更语义化的终止操作
    try { // 尝试执行回滚操作
      rollback(); // 调用rollback方法执行实际的回滚逻辑
    } catch (RollbackException e) { // 捕获回滚异常
      throw new AbortException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 将RollbackException转换为AbortException，保留原始异常信息和事务ID
    }
  }
}
