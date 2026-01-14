package com.scalar.db.api; // 定义包路径，位于com.scalar.db.api包下

import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类，用于处理事务操作中的异常情况
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常类，用于处理事务不存在的情况
import java.util.Optional; // 导入Optional类，用于可能为空的返回值包装

public interface DistributedTransactionManager // 分布式事务管理器接口，定义了分布式事务管理的核心操作，包括事务的开始、恢复、状态查询、回滚等，继承自TransactionManagerCrudOperable和AutoCloseable接口
    extends TransactionManagerCrudOperable, AutoCloseable { // 继承事务管理器CRUD操作接口和AutoCloseable接口，支持CRUD操作和自动资源关闭

  /**
   * Sets the specified namespace and the table name as default values in the instance.
   *
   * @param namespace default namespace to operate for
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，自3.6.0版本起将不再推荐使用，将在5.0.0版本中移除
  void with(String namespace, String tableName); // 设置默认的命名空间和表名，后续操作将使用这些默认值，简化操作参数

  /**
   * Sets the specified namespace as a default value in the instance.
   *
   * @param namespace default namespace to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，自3.6.0版本起将不再推荐使用，将在5.0.0版本中移除
  void withNamespace(String namespace); // 设置默认的命名空间，后续操作将使用此默认命名空间

  /**
   * Returns the namespace.
   *
   * @return an {@code Optional} with the namespace
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，自3.6.0版本起将不再推荐使用，将在5.0.0版本中移除
  Optional<String> getNamespace(); // 获取当前设置的默认命名空间，返回Optional包装的字符串，可能为空

  /**
   * Sets the specified table name as a default value in the instance.
   *
   * @param tableName default table name to operate for
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，自3.6.0版本起将不再推荐使用，将在5.0.0版本中移除
  void withTable(String tableName); // 设置默认的表名，后续操作将使用此默认表名

  /**
   * Returns the table name.
   *
   * @return an {@code Optional} with the table name
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated // 标记为已弃用，自3.6.0版本起将不再推荐使用，将在5.0.0版本中移除
  Optional<String> getTable(); // 获取当前设置的默认表名，返回Optional包装的字符串，可能为空

  /**
   * Begins a new transaction.
   *
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to begin due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to begin due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to begin the
   *     transaction due to nontransient faults
   */
  DistributedTransaction begin() throws TransactionNotFoundException, TransactionException; // 开始一个新的分布式事务，返回DistributedTransaction对象用于执行事务操作，可能抛出事务未找到异常或事务异常

  /**
   * Begins a new transaction with the specified transaction ID. It is users' responsibility to
   * guarantee uniqueness of the ID, so it is not recommended to use this method unless you know
   * exactly what you are doing.
   *
   * @param txId an user-provided unique transaction ID
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to begin due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to begin due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to begin the
   *     transaction due to nontransient faults
   */
  DistributedTransaction begin(String txId) // 使用指定的事务ID开始一个新的分布式事务，用户需保证ID的唯一性，不推荐普通用户使用此方法
      throws TransactionNotFoundException, TransactionException; // 可能抛出事务未找到异常或事务异常

  /**
   * Begins a new transaction in read-only mode.
   *
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to begin due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to begin due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to begin the
   *     transaction due to nontransient faults
   */
  DistributedTransaction beginReadOnly() throws TransactionNotFoundException, TransactionException; // 以只读模式开始一个新的分布式事务，只读事务不会修改数据，用于查询操作，可能抛出事务未找到异常或事务异常

  /**
   * Begins a new transaction with the specified transaction ID in read-only mode. It is users'
   * responsibility to guarantee uniqueness of the ID, so it is not recommended to use this method
   * unless you know exactly what you are doing.
   *
   * @param txId an user-provided unique transaction ID
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to begin due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to begin due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to begin the
   *     transaction due to nontransient faults
   */
  DistributedTransaction beginReadOnly(String txId) // 使用指定的事务ID以只读模式开始一个新的分布式事务，用户需保证ID的唯一性，不推荐普通用户使用此方法
      throws TransactionNotFoundException, TransactionException; // 可能抛出事务未找到异常或事务异常

  /**
   * Starts a new transaction. This method is an alias of {@link #begin()}.
   *
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to start due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to start due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to start the
   *     transaction due to nontransient faults
   */
  default DistributedTransaction start() throws TransactionNotFoundException, TransactionException { // 开始一个新的分布式事务，这是begin()方法的别名，提供更语义化的方法名
    return begin(); // 调用begin()方法开始事务
  }

  /**
   * Starts a new transaction with the specified transaction ID. This method is an alias of {@link
   * #begin(String)}.
   *
   * @param txId an user-provided unique transaction ID
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to start due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to start due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to start the
   *     transaction due to nontransient faults
   */
  default DistributedTransaction start(String txId) // 使用指定的事务ID开始一个新的分布式事务，这是begin(String)方法的别名
      throws TransactionNotFoundException, TransactionException { // 可能抛出事务未找到异常或事务异常
    return begin(txId); // 调用begin(String)方法开始事务
  }

  /**
   * Starts a new transaction in read-only mode. This method is an alias of {@link
   * #beginReadOnly()}.
   *
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to start due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to start due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to start the
   *     transaction due to nontransient faults
   */
  default DistributedTransaction startReadOnly() // 以只读模式开始一个新的分布式事务，这是beginReadOnly()方法的别名
      throws TransactionNotFoundException, TransactionException { // 可能抛出事务未找到异常或事务异常
    return beginReadOnly(); // 调用beginReadOnly()方法开始只读事务
  }

  /**
   * Starts a new transaction with the specified transaction ID in read-only mode. This method is an
   * alias of {@link #beginReadOnly(String)}.
   *
   * @param txId an user-provided unique transaction ID
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction fails to start due to transient faults.
   *     You can retry the transaction
   * @throws TransactionException if the transaction fails to start due to transient or nontransient
   *     faults. You can try retrying the transaction, but you may not be able to start the
   *     transaction due to nontransient faults
   */
  default DistributedTransaction startReadOnly(String txId) // 使用指定的事务ID以只读模式开始一个新的分布式事务，这是beginReadOnly(String)方法的别名
      throws TransactionNotFoundException, TransactionException { // 可能抛出事务未找到异常或事务异常
    return beginReadOnly(txId); // 调用beginReadOnly(String)方法开始只读事务
  }

  /**
   * Starts a new transaction with the specified {@link Isolation} level.
   *
   * @param isolation an isolation level
   * @return {@link DistributedTransaction}
   * @throws TransactionException if starting the transaction fails
   * @deprecated As of release 2.4.0. Will be removed in release 4.0.0.
   */
  @Deprecated // 标记为已弃用，自2.4.0版本起将不再推荐使用，将在4.0.0版本中移除
  DistributedTransaction start(Isolation isolation) throws TransactionException; // 使用指定的隔离级别开始一个新的分布式事务，隔离级别决定了事务之间的隔离程度

  /**
   * Starts a new transaction with the specified transaction ID and {@link Isolation} level. It is
   * users' responsibility to guarantee uniqueness of the ID, so it is not recommended to use this
   * method unless you know exactly what you are doing.
   *
   * @param txId an user-provided unique transaction ID
   * @param isolation an isolation level
   * @return {@link DistributedTransaction}
   * @throws TransactionException if starting the transaction fails
   * @deprecated As of release 2.4.0. Will be removed in release 4.0.0.
   */
  @Deprecated // 标记为已弃用，自2.4.0版本起将不再推荐使用，将在4.0.0版本中移除
  DistributedTransaction start(String txId, Isolation isolation) throws TransactionException; // 使用指定的事务ID和隔离级别开始一个新的分布式事务，用户需保证ID的唯一性

  /**
   * Starts a new transaction with the specified {@link Isolation} level and {@link
   * SerializableStrategy}. If the isolation is not SERIALIZABLE, the serializable strategy is
   * ignored.
   *
   * @param isolation an isolation level
   * @param strategy a serializable strategy
   * @return {@link DistributedTransaction}
   * @throws TransactionException if starting the transaction fails
   * @deprecated As of release 2.4.0. Will be removed in release 4.0.0.
   */
  @Deprecated // 标记为已弃用，自2.4.0版本起将不再推荐使用，将在4.0.0版本中移除
  DistributedTransaction start(Isolation isolation, SerializableStrategy strategy) // 使用指定的隔离级别和可序列化策略开始一个新的分布式事务，如果隔离级别不是SERIALIZABLE，则忽略可序列化策略
      throws TransactionException; // 可能抛出事务异常

  /**
   * Starts a new transaction with Serializable isolation level and the specified {@link
   * SerializableStrategy}.
   *
   * @param strategy a serializable strategy
   * @return {@link DistributedTransaction}
   * @throws TransactionException if starting the transaction fails
   * @deprecated As of release 2.4.0. Will be removed in release 4.0.0.
   */
  @Deprecated // 标记为已弃用，自2.4.0版本起将不再推荐使用，将在4.0.0版本中移除
  DistributedTransaction start(SerializableStrategy strategy) throws TransactionException; // 使用SERIALIZABLE隔离级别和指定的可序列化策略开始一个新的分布式事务

  /**
   * Starts a new transaction with the specified transaction ID, Serializable isolation level and
   * the specified {@link SerializableStrategy}. It is users' responsibility to guarantee uniqueness
   * of the ID, so it is not recommended to use this method unless you know exactly what you are
   * doing.
   *
   * @param txId an user-provided unique transaction ID
   * @param strategy a serializable strategy
   * @return {@link DistributedTransaction}
   * @throws TransactionException if starting the transaction fails
   * @deprecated As of release 2.4.0. Will be removed in release 4.0.0.
   */
  @Deprecated // 标记为已弃用，自2.4.0版本起将不再推荐使用，将在4.0.0版本中移除
  DistributedTransaction start(String txId, SerializableStrategy strategy) // 使用指定的事务ID、SERIALIZABLE隔离级别和可序列化策略开始一个新的分布式事务，用户需保证ID的唯一性
      throws TransactionException; // 可能抛出事务异常

  /**
   * Starts a new transaction with the specified transaction ID, {@link Isolation} level and {@link
   * SerializableStrategy}. It is users' responsibility to guarantee uniqueness of the ID, so it is
   * not recommended to use this method unless you know exactly what you are doing. If the isolation
   * is not SERIALIZABLE, the serializable strategy is ignored.
   *
   * @param txId an user-provided unique transaction ID
   * @param isolation an isolation level
   * @param strategy a serializable strategy
   * @return {@link DistributedTransaction}
   * @throws TransactionException if starting the transaction fails
   * @deprecated As of release 2.4.0. Will be removed in release 4.0.0.
   */
  @Deprecated // 标记为已弃用，自2.4.0版本起将不再推荐使用，将在4.0.0版本中移除
  DistributedTransaction start(String txId, Isolation isolation, SerializableStrategy strategy) // 使用指定的事务ID、隔离级别和可序列化策略开始一个新的分布式事务，用户需保证ID的唯一性，如果隔离级别不是SERIALIZABLE则忽略可序列化策略
      throws TransactionException; // 可能抛出事务异常

  /**
   * Joins an ongoing transaction associated with the specified transaction ID.
   *
   * @param txId the transaction ID
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction associated with the specified
   *     transaction ID is not found. You can retry the transaction from the beginning
   */
  default DistributedTransaction join(String txId) throws TransactionNotFoundException { // 加入一个正在进行的事务，通过事务ID获取事务对象，这是resume()方法的别名
    return resume(txId); // 调用resume()方法恢复事务
  }

  /**
   * Resumes an ongoing transaction associated with the specified transaction ID.
   *
   * @param txId the transaction ID
   * @return {@link DistributedTransaction}
   * @throws TransactionNotFoundException if the transaction associated with the specified
   *     transaction ID is not found. You can retry the transaction from the beginning
   */
  DistributedTransaction resume(String txId) throws TransactionNotFoundException; // 恢复一个正在进行的事务，通过事务ID获取事务对象，用于跨方法或跨线程继续执行同一事务

  /**
   * Returns the state of a given transaction.
   *
   * @param txId a transaction ID
   * @return {@link TransactionState}
   * @throws TransactionException if getting the state of a given transaction fails
   */
  TransactionState getState(String txId) throws TransactionException; // 获取指定事务的状态，返回TransactionState枚举值表示事务当前所处的状态

  /**
   * Rolls back a given transaction.
   *
   * @param txId a transaction ID
   * @return {@link TransactionState}
   * @throws TransactionException if rolling back the given transaction fails
   */
  TransactionState rollback(String txId) throws TransactionException; // 回滚指定的事务，撤销事务中所有已执行的操作，返回事务的最终状态

  /**
   * Aborts a given transaction. This method is an alias of {@link #rollback(String)}.
   *
   * @param txId a transaction ID
   * @return {@link TransactionState}
   * @throws TransactionException if aborting the given transaction fails
   */
  default TransactionState abort(String txId) throws TransactionException { // 中止指定的事务，这是rollback()方法的别名，提供更语义化的方法名
    return rollback(txId); // 调用rollback()方法回滚事务
  }

  /**
   * Closes connections to the cluster. The connections are shared among multiple services such as
   * StorageService and TransactionService, thus this should only be used when closing applications.
   */
  @Override // 重写AutoCloseable接口的close方法
  void close(); // 关闭与集群的连接，释放资源，连接在StorageService和TransactionService等多个服务之间共享，因此只在应用程序关闭时使用
}