package com.scalar.db.api; // 定义 ScalarDB API 包名，包含分布式数据库的核心 API 接口

import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类，用于处理事务执行过程中发生的各种异常情况
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常类，用于处理事务不存在的情况
import java.util.Optional; // 导入 Java 的 Optional 类，用于可能为空的返回值包装

/**
 * A transaction manager based on a two-phase commit protocol. // 基于2PC（两阶段提交）协议的事务管理器接口
 *
 * <p>Just like a well-known two-phase commit protocol, there are two roles, a coordinator and a // 就像经典的两阶段提交协议一样，该接口定义了协调者和参与者两个角色
 * participant, that execute a single transaction collaboratively. A coordinator process first // 它们协同执行单个事务，协调者进程首先通过 start() 或 start(String) 启动事务
 * starts a transaction with {@link #start()} or {@link #start(String)}, and participant processes // 参与者进程通过 join(String) 使用事务ID加入事务，参与者还可以通过 resume(String) 恢复事务
 * join the transaction with {@link #join(String)} with the transaction ID. Also, participants can
 * resume the transaction with {@link #resume(String)} with the transaction ID.
 */
public interface TwoPhaseCommitTransactionManager // 定义两阶段提交事务管理器接口，继承事务管理器CRUD操作接口和自动关闭接口，提供分布式事务管理能力
    extends TransactionManagerCrudOperable, AutoCloseable { // 继承 CRUD 操作接口以支持基本数据操作，继承 AutoCloseable 以支持资源自动释放

  /**
   * Sets the specified namespace and the table name as default values in the instance. // 设置指定的命名空间和表名作为实例中的默认值，避免每次操作都需要指定
   *
   * @param namespace default namespace to operate for // 参数：要操作的默认命名空间
   * @param tableName default table name to operate for // 参数：要操作的默认表名
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
   */
  @Deprecated // 标记为已弃用的方法，建议使用新的 API
  void with(String namespace, String tableName); // 设置默认命名空间和表名的方法声明，简化后续操作

  /**
   * Sets the specified namespace as a default value in the instance. // 设置指定的命名空间作为实例中的默认值
   *
   * @param namespace default namespace to operate for // 参数：要操作的默认命名空间
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
   */
  @Deprecated // 标记为已弃用的方法
  void withNamespace(String namespace); // 设置默认命名空间的方法声明

  /**
   * Returns the namespace. // 返回当前设置的默认命名空间
   *
   * @return an {@code Optional} with the namespace // 返回值：包含命名空间的 Optional 对象，可能为空
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
   */
  @Deprecated // 标记为已弃用的方法
  Optional<String> getNamespace(); // 获取默认命名空间的方法声明，返回 Optional 包装的字符串

  /**
   * Sets the specified table name as a default value in the instance. // 设置指定的表名作为实例中的默认值
   *
   * @param tableName default table name to operate for // 参数：要操作的默认表名
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
   */
  @Deprecated // 标记为已弃用的方法
  void withTable(String tableName); // 设置默认表名的方法声明

  /**
   * Returns the table name. // 返回当前设置的默认表名
   *
   * @return an {@code Optional} with the table name // 返回值：包含表名的 Optional 对象，可能为空
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
   */
  @Deprecated // 标记为已弃用的方法
  Optional<String> getTable(); // 获取默认表名的方法声明，返回 Optional 包装的字符串

  /**
   * Begins a new transaction. This method is assumed to be called by a coordinator process. // 开始一个新事务，此方法预期由协调者进程调用
   *
   * @return {@link DistributedTransaction} // 返回值：返回一个分布式事务对象，用于执行事务操作
   * @throws TransactionNotFoundException if the transaction fails to begin due to transient faults. // 异常：如果事务因临时故障启动失败，抛出事务未找到异常
   *     You can retry the transaction // 可以重试该事务
   * @throws TransactionException if the transaction fails to begin due to transient or nontransient // 异常：如果事务因临时或非临时故障启动失败，抛出事务异常
   *     faults. You can try retrying the transaction, but you may not be able to begin the // 可以尝试重试事务，但由于非临时故障可能无法启动事务
   *     transaction due to nontransient faults
   */
  TwoPhaseCommitTransaction begin() throws TransactionNotFoundException, TransactionException; // 开始新事务的方法声明，由协调者调用，返回两阶段提交事务对象

  /**
   * Begins a new transaction with the specified transaction ID. It is users' responsibility to // 使用指定的事务ID开始一个新事务，用户有责任保证ID的唯一性
   * guarantee uniqueness of the ID, so it is not recommended to use this method unless you know // 除非完全了解其含义，否则不建议使用此方法
   * exactly what you are doing. This method is assumed to be called by a coordinator process. // 此方法预期由协调者进程调用
   *
   * @param txId an user-provided unique transaction ID // 参数：用户提供的唯一事务ID
   * @return {@link DistributedTransaction} // 返回值：返回一个分布式事务对象
   * @throws TransactionNotFoundException if the transaction fails to begin due to transient faults. // 异常：如果事务因临时故障启动失败
   *     You can retry the transaction // 可以重试该事务
   * @throws TransactionException if the transaction fails to begin due to transient or nontransient // 异常：如果事务因临时或非临时故障启动失败
   *     faults. You can try retrying the transaction, but you may not be able to begin the // 可以尝试重试，但可能因非临时故障无法启动
   *     transaction due to nontransient faults
   */
  TwoPhaseCommitTransaction begin(String txId) // 使用指定事务ID开始新事务的方法声明
      throws TransactionNotFoundException, TransactionException; // 可能抛出事务未找到异常和事务异常

  /**
   * Starts a new transaction. This method is an alias of {@link #begin()}. // 开始一个新事务，此方法是 begin() 的别名
   *
   * @return {@link DistributedTransaction} // 返回值：返回一个分布式事务对象
   * @throws TransactionNotFoundException if the transaction fails to start due to transient faults. // 异常：如果事务因临时故障启动失败
   *     You can retry the transaction // 可以重试该事务
   * @throws TransactionException if the transaction fails to start due to transient or nontransient // 异常：如果事务因临时或非临时故障启动失败
   *     faults. You can try retrying the transaction, but you may not be able to start the // 可以尝试重试，但可能因非临时故障无法启动
   *     transaction due to nontransient faults
   */
  default TwoPhaseCommitTransaction start() // start() 方法的默认实现，作为 begin() 的别名
      throws TransactionNotFoundException, TransactionException { // 声明可能抛出的异常类型
    return begin(); // 调用 begin() 方法开始新事务
  }

  /**
   * Starts a new transaction with the specified transaction ID. This method is an alias of { // 使用指定事务ID开始新事务，此方法是 begin(String) 的别名
   * #begin(String)}.
   *
   * @param txId an user-provided unique transaction ID // 参数：用户提供的唯一事务ID
   * @return {@link DistributedTransaction} // 返回值：返回一个分布式事务对象
   * @throws TransactionNotFoundException if the transaction fails to start due to transient faults. // 异常：如果事务因临时故障启动失败
   *     You can retry the transaction // 可以重试该事务
   * @throws TransactionException if the transaction fails to start due to transient or nontransient // 异常：如果事务因临时或非临时故障启动失败
   *     faults. You can try retrying the transaction, but you may not be able to start the // 可以尝试重试，但可能因非临时故障无法启动
   *     transaction due to nontransient faults
   */
  default TwoPhaseCommitTransaction start(String txId) // start(String) 方法的默认实现，作为 begin(String) 的别名
      throws TransactionNotFoundException, TransactionException { // 声明可能抛出的异常类型
    return begin(txId); // 调用 begin(txId) 方法开始新事务
  }

  /**
   * Joins a transaction associated with the specified transaction ID. The transaction should be // 加入与指定事务ID关联的事务，该事务应由协调者进程启动
   * started by a coordinator process. This method is assumed to be called by a participant process. // 此方法预期由参与者进程调用
   *
   * @param txId the transaction ID // 参数：要加入的事务ID
   * @return {@link TwoPhaseCommitTransaction} // 返回值：返回一个两阶段提交事务对象
   * @throws TransactionNotFoundException if joining the transaction fails due to transient faults. // 异常：如果加入事务因临时故障失败
   *     You can retry the transaction from the beginning // 可以从头重试该事务
   * @throws TransactionException if joining the transaction fails due to transient or nontransient // 异常：如果加入事务因临时或非临时故障失败
   *     faults. You can try retrying the transaction from the beginning, but the transaction may // 可以尝试从头重试，但如果原因是非临时故障，事务可能仍会失败
   *     still fail if the cause is nontransient
   */
  TwoPhaseCommitTransaction join(String txId) // 加入现有事务的方法声明，由参与者调用
      throws TransactionNotFoundException, TransactionException; // 可能抛出事务未找到异常和事务异常

  /**
   * Resumes an ongoing transaction associated with the specified transaction ID. // 恢复与指定事务ID关联的进行中的事务
   *
   * @param txId the transaction ID // 参数：要恢复的事务ID
   * @return {@link TwoPhaseCommitTransaction} // 返回值：返回一个两阶段提交事务对象
   * @throws TransactionNotFoundException if the transaction associated with the specified // 异常：如果找不到与指定事务ID关联的事务
   *     transaction ID is not found. You can retry the transaction from the beginning // 可以从头重试该事务
   */
  TwoPhaseCommitTransaction resume(String txId) throws TransactionNotFoundException; // 恢复事务的方法声明，可能抛出事务未找到异常

  /**
   * Returns the state of a given transaction. // 返回给定事务的状态
   *
   * @param txId a transaction ID // 参数：要查询状态的事务ID
   * @return {@link TransactionState} // 返回值：返回事务状态枚举值
   * @throws TransactionException if getting the state of a given transaction fails // 异常：如果获取事务状态失败
   */
  TransactionState getState(String txId) throws TransactionException; // 获取事务状态的方法声明，可能抛出事务异常

  /**
   * Rolls back a given transaction. // 回滚给定的事务
   *
   * @param txId a transaction ID // 参数：要回滚的事务ID
   * @return {@link TransactionState} // 返回值：返回事务状态
   * @throws TransactionException if rolling back the given transaction fails // 异常：如果回滚事务失败
   */
  TransactionState rollback(String txId) throws TransactionException; // 回滚事务的方法声明，可能抛出事务异常

  /**
   * Aborts a given transaction. This method is an alias of {@link #rollback(String)}. // 中止给定的事务，此方法是 rollback(String) 的别名
   *
   * @param txId a transaction ID // 参数：要中止的事务ID
   * @return {@link TransactionState} // 返回值：返回事务状态
   * @throws TransactionException if aborting the given transaction fails // 异常：如果中止事务失败
   */
  default TransactionState abort(String txId) throws TransactionException { // abort() 方法的默认实现，作为 rollback() 的别名
    return rollback(txId); // 调用 rollback(txId) 方法回滚事务
  }

  /**
   * Closes connections to the cluster. The connections are shared among multiple services such as // 关闭到集群的连接，连接在多个服务之间共享，如 StorageService 和 TransactionService
   * StorageService and TransactionService, thus this should only be used when closing applications. // 因此应仅在关闭应用程序时使用
   */
  @Override // 重写 AutoCloseable 接口的 close 方法
  void close(); // 关闭连接的方法声明，用于释放资源
}
