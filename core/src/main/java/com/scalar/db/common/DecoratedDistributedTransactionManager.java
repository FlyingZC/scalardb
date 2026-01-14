package com.scalar.db.common;

import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Isolation;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.SerializableStrategy;
import com.scalar.db.api.TransactionState;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.TransactionNotFoundException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

public abstract class DecoratedDistributedTransactionManager // 分布式事务管理器的装饰器抽象类，用于为分布式事务管理器提供额外的功能扩展，采用装饰器模式，允许在不修改原有事务管理器的情况下增强其功能
    implements DistributedTransactionManager, DistributedTransactionExpirationHandlerSettable { // 实现分布式事务管理器接口和事务过期处理器可设置接口

  private final DistributedTransactionManager transactionManager; // 被装饰的原始分布式事务管理器实例，所有实际的事务操作都委托给该对象执行

  public DecoratedDistributedTransactionManager(DistributedTransactionManager transactionManager) { // 构造函数，接收一个分布式事务管理器实例作为被装饰对象
    this.transactionManager = transactionManager; // 将传入的事务管理器实例赋值给成员变量，用于后续的委托调用
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void with(String namespace, String tableName) { // 设置默认的命名空间和表名（已废弃，3.6.0版本起，将在5.0.0版本移除）
    transactionManager.with(namespace, tableName); // 委托给原始事务管理器执行设置操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withNamespace(String namespace) { // 设置默认的命名空间（已废弃，3.6.0版本起，将在5.0.0版本移除）
    transactionManager.withNamespace(namespace); // 委托给原始事务管理器执行设置操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getNamespace() { // 获取当前设置的默认命名空间（已废弃，3.6.0版本起，将在5.0.0版本移除）
    return transactionManager.getNamespace(); // 委托给原始事务管理器获取命名空间
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withTable(String tableName) { // 设置默认的表名（已废弃，3.6.0版本起，将在5.0.0版本移除）
    transactionManager.withTable(tableName); // 委托给原始事务管理器执行设置操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getTable() { // 获取当前设置的默认表名（已废弃，3.6.0版本起，将在5.0.0版本移除）
    return transactionManager.getTable(); // 委托给原始事务管理器获取表名
  }

  @Override
  public DistributedTransaction begin() throws TransactionException { // 开始一个新的分布式事务，使用自动生成的事务ID
    return decorateTransactionOnBeginOrStart(transactionManager.begin()); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  @Override
  public DistributedTransaction begin(String txId) throws TransactionException { // 使用指定的事务ID开始一个新的分布式事务
    return decorateTransactionOnBeginOrStart(transactionManager.begin(txId)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  @Override
  public DistributedTransaction beginReadOnly() throws TransactionException { // 开始一个只读的分布式事务，使用自动生成的事务ID
    return decorateTransactionOnBeginOrStart(transactionManager.beginReadOnly()); // 调用原始事务管理器开始只读事务，然后对返回的事务对象进行装饰处理
  }

  @Override
  public DistributedTransaction beginReadOnly(String txId) throws TransactionException { // 使用指定的事务ID开始一个只读的分布式事务
    return decorateTransactionOnBeginOrStart(transactionManager.beginReadOnly(txId)); // 调用原始事务管理器开始只读事务，然后对返回的事务对象进行装饰处理
  }

  @Override
  public DistributedTransaction start() throws TransactionException { // 开始一个新的分布式事务（与begin方法功能相同），使用自动生成的事务ID
    return decorateTransactionOnBeginOrStart(transactionManager.start()); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  @Override
  public DistributedTransaction start(String txId) throws TransactionException { // 使用指定的事务ID开始一个新的分布式事务（与begin方法功能相同）
    return decorateTransactionOnBeginOrStart(transactionManager.start(txId)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  @Override
  public DistributedTransaction startReadOnly(String txId) throws TransactionException { // 使用指定的事务ID开始一个只读的分布式事务（与beginReadOnly方法功能相同）
    return decorateTransactionOnBeginOrStart(transactionManager.startReadOnly(txId)); // 调用原始事务管理器开始只读事务，然后对返回的事务对象进行装饰处理
  }

  @Override
  public DistributedTransaction startReadOnly() throws TransactionException { // 开始一个只读的分布式事务，使用自动生成的事务ID（与beginReadOnly方法功能相同）
    return decorateTransactionOnBeginOrStart(transactionManager.startReadOnly()); // 调用原始事务管理器开始只读事务，然后对返回的事务对象进行装饰处理
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(Isolation isolation) throws TransactionException { // 开始一个指定隔离级别的分布式事务（已废弃，2.4.0版本起，将在4.0.0版本移除）
    return decorateTransactionOnBeginOrStart(transactionManager.start(isolation)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(String txId, Isolation isolation) // 使用指定的事务ID和隔离级别开始一个新的分布式事务（已废弃）
      throws TransactionException {
    return decorateTransactionOnBeginOrStart(transactionManager.start(txId, isolation)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(Isolation isolation, SerializableStrategy strategy) // 开始一个指定隔离级别和序列化策略的分布式事务（已废弃）
      throws TransactionException {
    return decorateTransactionOnBeginOrStart(transactionManager.start(isolation, strategy)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(SerializableStrategy strategy) throws TransactionException { // 开始一个指定序列化策略的分布式事务（已废弃）
    return decorateTransactionOnBeginOrStart(transactionManager.start(strategy)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(String txId, SerializableStrategy strategy) // 使用指定的事务ID和序列化策略开始一个新的分布式事务（已废弃）
      throws TransactionException {
    return decorateTransactionOnBeginOrStart(transactionManager.start(txId, strategy)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start( // 使用指定的事务ID、隔离级别和序列化策略开始一个新的分布式事务（已废弃）
      String txId, Isolation isolation, SerializableStrategy strategy) throws TransactionException {
    return decorateTransactionOnBeginOrStart(transactionManager.start(txId, isolation, strategy)); // 调用原始事务管理器开始事务，然后对返回的事务对象进行装饰处理
  }

  protected DistributedTransaction decorateTransactionOnBeginOrStart( // 装饰事务对象的保护方法，子类可以重写此方法以提供自定义的事务装饰逻辑
      DistributedTransaction transaction) throws TransactionException { // 接收原始事务对象作为参数
    return transaction; // 默认实现直接返回原始事务对象，不进行任何装饰，子类可以重写以添加额外功能
  }

  @Override
  public DistributedTransaction resume(String txId) throws TransactionNotFoundException { // 恢复一个已存在的分布式事务，允许继续执行该事务
    return transactionManager.resume(txId); // 委托给原始事务管理器执行恢复操作
  }

  @Override
  public DistributedTransaction join(String txId) throws TransactionNotFoundException { // 加入一个已存在的分布式事务，允许多个参与者协同执行同一个事务
    return transactionManager.join(txId); // 委托给原始事务管理器执行加入操作
  }

  @Override
  public Optional<Result> get(Get get) throws CrudException, UnknownTransactionStatusException { // 执行Get操作，从数据库中获取单条记录
    return transactionManager.get(get); // 委托给原始事务管理器执行Get操作
  }

  @Override
  public List<Result> scan(Scan scan) throws CrudException, UnknownTransactionStatusException { // 执行Scan操作，从数据库中扫描多条记录
    return transactionManager.scan(scan); // 委托给原始事务管理器执行Scan操作
  }

  @Override
  public Scanner getScanner(Scan scan) throws CrudException { // 获取一个扫描器对象，用于流式地读取Scan操作的结果
    return transactionManager.getScanner(scan); // 委托给原始事务管理器获取扫描器
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(Put put) throws CrudException, UnknownTransactionStatusException { // 执行Put操作，插入或更新单条记录（已废弃，3.13.0版本起，将在5.0.0版本移除）
    transactionManager.put(put); // 委托给原始事务管理器执行Put操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(List<Put> puts) throws CrudException, UnknownTransactionStatusException { // 批量执行Put操作，插入或更新多条记录（已废弃）
    transactionManager.put(puts); // 委托给原始事务管理器执行批量Put操作
  }

  @Override
  public void insert(Insert insert) throws CrudException, UnknownTransactionStatusException { // 执行Insert操作，插入单条新记录
    transactionManager.insert(insert); // 委托给原始事务管理器执行Insert操作
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException, UnknownTransactionStatusException { // 执行Upsert操作，如果记录存在则更新，不存在则插入
    transactionManager.upsert(upsert); // 委托给原始事务管理器执行Upsert操作
  }

  @Override
  public void update(Update update) throws CrudException, UnknownTransactionStatusException { // 执行Update操作，更新已存在的记录
    transactionManager.update(update); // 委托给原始事务管理器执行Update操作
  }

  @Override
  public void delete(Delete delete) throws CrudException, UnknownTransactionStatusException { // 执行Delete操作，删除单条记录
    transactionManager.delete(delete); // 委托给原始事务管理器执行Delete操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void delete(List<Delete> deletes) throws CrudException, UnknownTransactionStatusException { // 批量执行Delete操作，删除多条记录（已废弃）
    transactionManager.delete(deletes); // 委托给原始事务管理器执行批量Delete操作
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) // 执行批量变异操作，可以包含多种类型的Mutation（Insert、Update、Delete等）
      throws CrudException, UnknownTransactionStatusException {
    transactionManager.mutate(mutations); // 委托给原始事务管理器执行批量变异操作
  }

  @Override
  public List<BatchResult> batch(List<? extends Operation> operations) // 执行批量操作，可以包含多种类型的Operation（Get、Put、Delete等），返回批量操作的结果
      throws CrudException, UnknownTransactionStatusException {
    return transactionManager.batch(operations); // 委托给原始事务管理器执行批量操作
  }

  @Override
  public TransactionState getState(String txId) throws TransactionException { // 获取指定事务ID的事务状态
    return transactionManager.getState(txId); // 委托给原始事务管理器获取事务状态
  }

  @Override
  public TransactionState rollback(String txId) throws TransactionException { // 回滚指定的事务，撤销该事务的所有操作
    return transactionManager.rollback(txId); // 委托给原始事务管理器执行回滚操作
  }

  @Override
  public TransactionState abort(String txId) throws TransactionException { // 中止指定的事务，强制结束该事务
    return transactionManager.abort(txId); // 委托给原始事务管理器执行中止操作
  }

  @Override
  public void close() { // 关闭事务管理器，释放相关资源
    transactionManager.close(); // 委托给原始事务管理器执行关闭操作
  }

  public DistributedTransactionManager getOriginalTransactionManager() { // 获取最原始的事务管理器对象，如果当前管理器也是装饰器则递归获取直到找到原始管理器
    if (transactionManager instanceof DecoratedDistributedTransactionManager) { // 检查当前事务管理器是否也是装饰器实例
      return ((DecoratedDistributedTransactionManager) transactionManager) // 如果是装饰器，则递归调用其getOriginalTransactionManager方法
          .getOriginalTransactionManager(); // 继续向下查找原始事务管理器
    }
    return transactionManager; // 如果不是装饰器，则直接返回当前事务管理器作为原始管理器
  }

  @Override
  public void setTransactionExpirationHandler(BiConsumer<String, DistributedTransaction> handler) { // 设置事务过期处理器，用于处理事务过期时的回调逻辑
    if (transactionManager instanceof DistributedTransactionExpirationHandlerSettable) { // 检查当前事务管理器是否支持设置事务过期处理器
      ((DistributedTransactionExpirationHandlerSettable) transactionManager) // 如果支持，则将当前管理器转换为该接口类型
          .setTransactionExpirationHandler(handler); // 委托给原始事务管理器设置事务过期处理器
    }
  }
}