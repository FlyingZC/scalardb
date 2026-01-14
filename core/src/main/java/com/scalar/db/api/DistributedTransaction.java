package com.scalar.db.api;

import com.scalar.db.exception.transaction.AbortException;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import java.util.Optional;

/**
 * A transaction abstraction for interacting with the underlying storage and database
 * implementations. // 用于与底层存储和数据库实现交互的事务抽象接口
 */
public interface DistributedTransaction extends TransactionCrudOperable { // 分布式事务接口，继承自 TransactionCrudOperable 提供基础的 CRUD 操作能力，定义了分布式事务的核心生命周期方法（提交、回滚、中止）

  /**
   * Returns the ID of a transaction.
   *
   * @return the ID of a transaction
   */
  String getId(); // 获取当前事务的唯一标识符，用于追踪和识别事务

  /**
   * Sets the specified namespace and the table name as default values in the instance.
   *
   * @param namespace default namespace to operate for
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  void with(String namespace, String tableName); // 在事务实例中设置默认的命名空间和表名，后续操作可以省略这些参数（已废弃，将在 5.0.0 版本移除）

  /**
   * Sets the specified namespace as a default value in the instance.
   *
   * @param namespace default namespace to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  void withNamespace(String namespace); // 在事务实例中设置默认的命名空间，后续操作可以省略命名空间参数（已废弃，将在 5.0.0 版本移除）

  /**
   * Returns the namespace.
   *
   * @return an {@code Optional} with the namespace
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  Optional<String> getNamespace(); // 获取当前事务实例设置的默认命名空间（已废弃，将在 5.0.0 版本移除）

  /**
   * Sets the specified table name as a default value in the instance.
   *
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  void withTable(String tableName); // 在事务实例中设置默认的表名，后续操作可以省略表名参数（已废弃，将在 5.0.0 版本移除）

  /**
   * Returns the table name.
   *
   * @return an {@code Optional} with the table name
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  Optional<String> getTable(); // 获取当前事务实例设置的默认表名（已废弃，将在 5.0.0 版本移除）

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
  void commit() throws CommitConflictException, CommitException, UnknownTransactionStatusException; // 提交事务，使事务中的所有修改永久生效，可能抛出提交冲突异常（可重试）、提交异常（可能不可重试）或未知事务状态异常

  /**
   * Rolls back a transaction.
   *
   * @throws RollbackException if the transaction fails to roll back due to transient or
   *     nontransient faults
   */
  void rollback() throws RollbackException; // 回滚事务，撤销事务中的所有修改，恢复到事务开始前的状态，可能抛出回滚异常

  /**
   * Aborts a transaction. This method is an alias of {@link #rollback()}.
   *
   * @throws AbortException if the transaction fails to abort due to transient or nontransient
   *     faults
   */
  default void abort() throws AbortException { // 中止事务，这是 rollback() 方法的别名，用于显式地中止事务执行
    try { // 尝试执行回滚操作
      rollback(); // 调用 rollback() 方法撤销事务的所有修改
    } catch (RollbackException e) { // 捕获回滚异常
      throw new AbortException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 将回滚异常转换为中止异常，保留原始异常信息和事务 ID
    }
  }
}
