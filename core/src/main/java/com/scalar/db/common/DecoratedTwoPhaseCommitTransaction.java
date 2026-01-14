package com.scalar.db.common;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TwoPhaseCommitTransaction;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.exception.transaction.AbortException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.PreparationException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.ValidationException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Optional;

public abstract class DecoratedTwoPhaseCommitTransaction implements TwoPhaseCommitTransaction { // 装饰器模式的抽象基类，用于包装TwoPhaseCommitTransaction实例，提供可扩展的事务操作接口，支持在原有事务功能基础上添加额外的行为（如日志记录、性能监控、权限检查等）

  private final TwoPhaseCommitTransaction transaction; // 被包装的原始两阶段提交事务对象，所有实际操作都委托给该对象执行

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public DecoratedTwoPhaseCommitTransaction(TwoPhaseCommitTransaction transaction) { // 构造函数，接收一个TwoPhaseCommitTransaction实例进行包装，初始化被装饰的事务对象
    this.transaction = transaction; // 将传入的事务对象赋值给成员变量，后续所有操作都委托给该对象
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void with(String namespace, String tableName) { // 已废弃方法：同时设置命名空间和表名，委托给被包装的事务对象执行，建议在3.6.0版本后使用新的API
    transaction.with(namespace, tableName); // 调用被包装事务对象的with方法
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withNamespace(String namespace) { // 已废弃方法：设置命名空间，委托给被包装的事务对象执行，建议在3.6.0版本后使用新的API
    transaction.withNamespace(namespace); // 调用被包装事务对象的withNamespace方法
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getNamespace() { // 已废弃方法：获取当前设置的命名空间，委托给被包装的事务对象执行，返回Optional包装的命名空间字符串
    return transaction.getNamespace(); // 调用被包装事务对象的getNamespace方法
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withTable(String tableName) { // 已废弃方法：设置表名，委托给被包装的事务对象执行，建议在3.6.0版本后使用新的API
    transaction.withTable(tableName); // 调用被包装事务对象的withTable方法
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getTable() { // 已废弃方法：获取当前设置的表名，委托给被包装的事务对象执行，返回Optional包装的表名字符串
    return transaction.getTable(); // 调用被包装事务对象的getTable方法
  }

  @Override
  public String getId() { // 获取事务的唯一标识符，委托给被包装的事务对象执行，用于在分布式环境中追踪和标识特定的事务
    return transaction.getId(); // 调用被包装事务对象的getId方法
  }

  @Override
  public Optional<Result> get(Get get) throws CrudException { // 执行获取操作，根据Get对象指定的条件从数据库中读取单条记录，委托给被包装的事务对象执行
    return transaction.get(get); // 调用被包装事务对象的get方法，返回Optional包装的查询结果
  }

  @Override
  public List<Result> scan(Scan scan) throws CrudException { // 执行扫描操作，根据Scan对象指定的条件从数据库中读取多条记录，委托给被包装的事务对象执行
    return transaction.scan(scan); // 调用被包装事务对象的scan方法，返回结果列表
  }

  @Override
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器对象，用于流式扫描数据，避免一次性加载大量数据到内存，委托给被包装的事务对象执行
    return transaction.getScanner(scan); // 调用被包装事务对象的getScanner方法，返回Scanner对象
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void put(Put put) throws CrudException { // 已废弃方法：执行单个Put操作，插入或更新记录，委托给被包装的事务对象执行，建议在3.13.0版本后使用mutate方法
    transaction.put(put); // 调用被包装事务对象的put方法
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void put(List<Put> puts) throws CrudException { // 已废弃方法：批量执行Put操作，插入或更新多条记录，委托给被包装的事务对象执行，建议在3.13.0版本后使用mutate方法
    transaction.put(puts); // 调用被包装事务对象的put方法
  }

  @Override
  public void delete(Delete delete) throws CrudException { // 执行删除操作，根据Delete对象指定的条件删除记录，委托给被包装的事务对象执行
    transaction.delete(delete); // 调用被包装事务对象的delete方法
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void delete(List<Delete> deletes) throws CrudException { // 已废弃方法：批量执行删除操作，删除多条记录，委托给被包装的事务对象执行，建议在3.13.0版本后使用mutate方法
    transaction.delete(deletes); // 调用被包装事务对象的delete方法
  }

  @Override
  public void insert(Insert insert) throws CrudException { // 执行插入操作，根据Insert对象插入新记录，如果记录已存在则抛出异常，委托给被包装的事务对象执行
    transaction.insert(insert); // 调用被包装事务对象的insert方法
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException { // 执行更新插入操作，根据Upsert对象更新已存在的记录，如果不存在则插入新记录，委托给被包装的事务对象执行
    transaction.upsert(upsert); // 调用被包装事务对象的upsert方法
  }

  @Override
  public void update(Update update) throws CrudException { // 执行更新操作，根据Update对象更新已存在的记录，如果记录不存在则抛出异常，委托给被包装的事务对象执行
    transaction.update(update); // 调用被包装事务对象的update方法
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) throws CrudException { // 执行批量变更操作，支持Put、Delete、Insert、Update、Upsert等多种操作的混合批量执行，委托给被包装的事务对象执行
    transaction.mutate(mutations); // 调用被包装事务对象的mutate方法
  }

  @Override
  public List<BatchResult> batch(List<? extends Operation> operations) throws CrudException { // 执行批量操作，支持Get、Put、Delete等多种操作的混合批量执行，返回每个操作的结果，委托给被包装的事务对象执行
    return transaction.batch(operations); // 调用被包装事务对象的batch方法，返回批量操作结果列表
  }

  @Override
  public void prepare() throws PreparationException { // 两阶段提交的第一阶段：准备阶段，将事务的所有操作持久化到存储中，使事务进入可提交状态，委托给被包装的事务对象执行
    transaction.prepare(); // 调用被包装事务对象的prepare方法
  }

  @Override
  public void validate() throws ValidationException { // 验证事务状态，检查事务是否仍然有效，用于在提交前确认事务没有被其他事务修改，委托给被包装的事务对象执行
    transaction.validate(); // 调用被包装事务对象的validate方法
  }

  @Override
  public void commit() throws CommitException, UnknownTransactionStatusException { // 两阶段提交的第二阶段：提交阶段，正式提交事务，使所有操作生效，委托给被包装的事务对象执行
    transaction.commit(); // 调用被包装事务对象的commit方法
  }

  @Override
  public void rollback() throws RollbackException { // 回滚事务，撤销事务中的所有操作，使数据库恢复到事务开始前的状态，委托给被包装的事务对象执行
    transaction.rollback(); // 调用被包装事务对象的rollback方法
  }

  @Override
  public void abort() throws AbortException { // 中止事务，强制结束事务并释放相关资源，通常用于处理异常情况或超时，委托给被包装的事务对象执行
    transaction.abort(); // 调用被包装事务对象的abort方法
  }

  @SuppressFBWarnings("EI_EXPOSE_REP")
  public TwoPhaseCommitTransaction getOriginalTransaction() { // 获取原始的事务对象，如果当前对象是装饰器，则递归获取最底层的事务对象，用于访问未装饰的原始实现
    if (transaction instanceof DecoratedTwoPhaseCommitTransaction) { // 检查被包装的事务对象是否也是DecoratedTwoPhaseCommitTransaction的实例
      return ((DecoratedTwoPhaseCommitTransaction) transaction).getOriginalTransaction(); // 如果是装饰器，则递归调用getOriginalTransaction方法获取最底层的事务对象
    }
    return transaction; // 如果不是装饰器，则直接返回当前的事务对象
  }
}