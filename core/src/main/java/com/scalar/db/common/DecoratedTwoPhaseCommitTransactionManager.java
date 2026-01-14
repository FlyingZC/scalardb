package com.scalar.db.common;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TransactionState;
import com.scalar.db.api.TwoPhaseCommitTransaction;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.TransactionNotFoundException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

public abstract class DecoratedTwoPhaseCommitTransactionManager // 两阶段提交事务管理器的装饰器基类，用于在不修改原有实现的情况下扩展功能，支持设置事务过期处理器
    implements TwoPhaseCommitTransactionManager, // 实现两阶段提交事务管理器接口
        TwoPhaseCommitTransactionExpirationHandlerSettable { // 实现事务过期处理器设置接口

  private final TwoPhaseCommitTransactionManager transactionManager; // 被装饰的原始两阶段提交事务管理器实例，用于委托实际的事务操作

  public DecoratedTwoPhaseCommitTransactionManager( // 构造函数，接收一个两阶段提交事务管理器实例进行装饰
      TwoPhaseCommitTransactionManager transactionManager) { // 参数：被装饰的原始事务管理器
    this.transactionManager = transactionManager; // 将传入的事务管理器保存到成员变量中，后续所有操作都委托给该实例
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void with(String namespace, String tableName) { // 设置事务操作的命名空间和表名，已废弃，将在5.0.0版本移除
    transactionManager.with(namespace, tableName); // 委托给被装饰的事务管理器执行
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withNamespace(String namespace) { // 设置事务操作的命名空间，已废弃，将在5.0.0版本移除
    transactionManager.withNamespace(namespace); // 委托给被装饰的事务管理器执行
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getNamespace() { // 获取当前设置的命名空间，已废弃，将在5.0.0版本移除
    return transactionManager.getNamespace(); // 委托给被装饰的事务管理器执行
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withTable(String tableName) { // 设置事务操作的表名，已废弃，将在5.0.0版本移除
    transactionManager.withTable(tableName); // 委托给被装饰的事务管理器执行
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getTable() { // 获取当前设置的表名，已废弃，将在5.0.0版本移除
    return transactionManager.getTable(); // 委托给被装饰的事务管理器执行
  }

  @Override
  public TwoPhaseCommitTransaction begin() throws TransactionException { // 开始一个新的两阶段提交事务，自动生成事务ID
    return decorateTransactionOnBeginOrStart(transactionManager.begin()); // 委托给被装饰的事务管理器创建事务，并对返回的事务对象进行装饰
  }

  @Override
  public TwoPhaseCommitTransaction begin(String txId) throws TransactionException { // 使用指定的事务ID开始一个新的两阶段提交事务
    return decorateTransactionOnBeginOrStart(transactionManager.begin(txId)); // 委托给被装饰的事务管理器创建事务，并对返回的事务对象进行装饰
  }

  @Override
  public TwoPhaseCommitTransaction start() throws TransactionException { // 启动一个新的两阶段提交事务，自动生成事务ID（与begin方法功能相同）
    return decorateTransactionOnBeginOrStart(transactionManager.start()); // 委托给被装饰的事务管理器创建事务，并对返回的事务对象进行装饰
  }

  @Override
  public TwoPhaseCommitTransaction start(String txId) throws TransactionException { // 使用指定的事务ID启动一个新的两阶段提交事务（与begin方法功能相同）
    return decorateTransactionOnBeginOrStart(transactionManager.start(txId)); // 委托给被装饰的事务管理器创建事务，并对返回的事务对象进行装饰
  }

  protected TwoPhaseCommitTransaction decorateTransactionOnBeginOrStart( // 保护方法，用于装饰begin或start方法创建的事务对象，子类可以重写此方法以添加自定义装饰逻辑
      TwoPhaseCommitTransaction transaction) throws TransactionException { // 参数：需要被装饰的事务对象
    return transaction; // 默认实现直接返回原事务对象，子类可以重写以返回装饰后的事务对象
  }

  @Override
  public TwoPhaseCommitTransaction resume(String txId) throws TransactionNotFoundException { // 恢复一个已存在的事务，用于继续执行之前暂停的事务操作
    return transactionManager.resume(txId); // 委托给被装饰的事务管理器执行
  }

  @Override
  public TwoPhaseCommitTransaction join(String txId) throws TransactionException { // 加入一个已存在的事务，用于多客户端协作的场景
    return transactionManager.join(txId); // 委托给被装饰的事务管理器执行
  }

  @Override
  public Optional<Result> get(Get get) throws CrudException, UnknownTransactionStatusException { // 执行获取操作，从数据库中读取指定键的数据
    return transactionManager.get(get); // 委托给被装饰的事务管理器执行
  }

  @Override
  public List<Result> scan(Scan scan) throws CrudException, UnknownTransactionStatusException { // 执行扫描操作，从数据库中读取符合条件的多条数据
    return transactionManager.scan(scan); // 委托给被装饰的事务管理器执行
  }

  @Override
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器对象，用于流式读取大量数据，避免一次性加载到内存
    return transactionManager.getScanner(scan); // 委托给被装饰的事务管理器执行
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(Put put) throws CrudException, UnknownTransactionStatusException { // 执行单个Put操作，已废弃，建议使用insert、upsert或update方法
    transactionManager.put(put); // 委托给被装饰的事务管理器执行
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(List<Put> puts) throws CrudException, UnknownTransactionStatusException { // 执行批量Put操作，已废弃，建议使用insert、upsert或update方法
    transactionManager.put(puts); // 委托给被装饰的事务管理器执行
  }

  @Override
  public void insert(Insert insert) throws CrudException, UnknownTransactionStatusException { // 执行插入操作，仅当记录不存在时才插入，如果记录已存在则抛出异常
    transactionManager.insert(insert); // 委托给被装饰的事务管理器执行
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException, UnknownTransactionStatusException { // 执行更新或插入操作，如果记录存在则更新，不存在则插入
    transactionManager.upsert(upsert); // 委托给被装饰的事务管理器执行
  }

  @Override
  public void update(Update update) throws CrudException, UnknownTransactionStatusException { // 执行更新操作，仅当记录存在时才更新，如果记录不存在则抛出异常
    transactionManager.update(update); // 委托给被装饰的事务管理器执行
  }

  @Override
  public void delete(Delete delete) throws CrudException, UnknownTransactionStatusException { // 执行删除操作，删除指定键的记录
    transactionManager.delete(delete); // 委托给被装饰的事务管理器执行
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void delete(List<Delete> deletes) throws CrudException, UnknownTransactionStatusException { // 执行批量删除操作，已废弃
    transactionManager.delete(deletes); // 委托给被装饰的事务管理器执行
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) // 执行批量变更操作，可以包含Insert、Upsert、Update、Delete等多种操作的混合
      throws CrudException, UnknownTransactionStatusException { // 抛出CRUD异常或事务状态未知异常
    transactionManager.mutate(mutations); // 委托给被装饰的事务管理器执行
  }

  @Override
  public List<BatchResult> batch(List<? extends Operation> operations) // 执行批量操作，可以包含Get、Scan、Insert、Upsert、Update、Delete等多种操作的混合
      throws CrudException, UnknownTransactionStatusException { // 抛出CRUD异常或事务状态未知异常
    return transactionManager.batch(operations); // 委托给被装饰的事务管理器执行，返回每个操作的结果
  }

  @Override
  public TransactionState getState(String txId) throws TransactionException { // 获取指定事务ID的当前状态，用于查询事务是提交、中止还是其他状态
    return transactionManager.getState(txId); // 委托给被装饰的事务管理器执行
  }

  @Override
  public TransactionState rollback(String txId) throws TransactionException { // 回滚指定的事务，撤销事务中所有已执行的操作
    return transactionManager.rollback(txId); // 委托给被装饰的事务管理器执行，返回回滚后的状态
  }

  @Override
  public TransactionState abort(String txId) throws TransactionException { // 中止指定的事务，与rollback功能相同，用于强制终止事务
    return transactionManager.abort(txId); // 委托给被装饰的事务管理器执行，返回中止后的状态
  }

  @Override
  public void close() { // 关闭事务管理器，释放相关资源
    transactionManager.close(); // 委托给被装饰的事务管理器执行
  }

  public TwoPhaseCommitTransactionManager getOriginalTransactionManager() { // 获取最原始的事务管理器对象，如果当前管理器也是一个装饰器，则递归获取直到找到非装饰器的原始实现
    if (transactionManager instanceof DecoratedTwoPhaseCommitTransactionManager) { // 检查被装饰的事务管理器是否也是一个装饰器
      return ((DecoratedTwoPhaseCommitTransactionManager) transactionManager) // 如果是装饰器，则递归调用其getOriginalTransactionManager方法
          .getOriginalTransactionManager(); // 继续递归查找，直到找到最原始的事务管理器
    }
    return transactionManager; // 如果不是装饰器，则直接返回当前的事务管理器
  }

  @Override
  public void setTransactionExpirationHandler( // 设置事务过期处理器，用于处理事务超时的情况
      BiConsumer<String, TwoPhaseCommitTransaction> handler) { // 参数：一个双参数消费者，接收事务ID和事务对象，用于处理过期事务
    if (transactionManager instanceof TwoPhaseCommitTransactionExpirationHandlerSettable) { // 检查被装饰的事务管理器是否支持设置过期处理器
      ((TwoPhaseCommitTransactionExpirationHandlerSettable) transactionManager) // 如果支持，则转换为对应的接口类型
          .setTransactionExpirationHandler(handler); // 委托给被装饰的事务管理器设置过期处理器
    }
  }
}
