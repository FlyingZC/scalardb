package com.scalar.db.service; // 定义包名，该类位于服务层，负责两阶段提交事务服务的实现

import com.google.inject.Inject; // 导入Google依赖注入注解，用于构造函数注入依赖
import com.scalar.db.api.Delete; // 导入删除操作API
import com.scalar.db.api.Get; // 导入获取操作API
import com.scalar.db.api.Insert; // 导入插入操作API
import com.scalar.db.api.Mutation; // 导入变更操作基类API
import com.scalar.db.api.Operation; // 导入操作基类API
import com.scalar.db.api.Put; // 导入Put操作API
import com.scalar.db.api.Result; // 导入查询结果API
import com.scalar.db.api.Scan; // 导入扫描操作API
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入两阶段提交事务接口
import com.scalar.db.api.TwoPhaseCommitTransactionManager; // 导入两阶段提交事务管理器接口
import com.scalar.db.api.Update; // 导入更新操作API
import com.scalar.db.api.Upsert; // 导入Upsert操作API（插入或更新）
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD操作异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入事务状态未知异常
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制警告
import java.util.List; // 导入Java集合列表接口
import java.util.Optional; // 导入Java可选值容器类
import javax.annotation.concurrent.Immutable; // 导入不可变注解，标记该类为线程安全的不可变类

/** @deprecated As of release 3.5.0. Will be removed in release 5.0.0 */ // 标记该类已过时，从3.5.0版本开始，将在5.0.0版本移除
@Deprecated // Java过时注解，编译器会发出警告
@Immutable // 标记该类为不可变类，所有字段都是final的，线程安全
public class TwoPhaseCommitTransactionService implements TwoPhaseCommitTransactionManager { // 两阶段提交事务服务类，实现了事务管理器接口，作为已废弃的包装类委托给实际的管理器实现
  private final TwoPhaseCommitTransactionManager manager; // 内部持有的实际两阶段提交事务管理器引用，所有操作都委托给该管理器执行

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露可变内部状态的警告
  @Inject // 使用依赖注入框架注入TwoPhaseCommitTransactionManager实例
  public TwoPhaseCommitTransactionService(TwoPhaseCommitTransactionManager manager) { // 构造函数，接收实际的事务管理器实例
    this.manager = manager; // 将传入的管理器实例赋值给内部字段，完成依赖注入
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已过时，从3.6.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public void with(String namespace, String tableName) { // 设置默认的命名空间和表名，用于后续操作
    manager.with(namespace, tableName); // 委托给内部管理器执行with操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已过时，从3.6.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public void withNamespace(String namespace) { // 设置默认的命名空间，用于后续操作
    manager.withNamespace(namespace); // 委托给内部管理器执行withNamespace操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已过时，从3.6.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public Optional<String> getNamespace() { // 获取当前设置的默认命名空间
    return manager.getNamespace(); // 委托给内部管理器获取命名空间
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已过时，从3.6.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public void withTable(String tableName) { // 设置默认的表名，用于后续操作
    manager.withTable(tableName); // 委托给内部管理器执行withTable操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已过时，从3.6.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public Optional<String> getTable() { // 获取当前设置的默认表名
    return manager.getTable(); // 委托给内部管理器获取表名
  }

  @Override // 重写接口方法
  public TwoPhaseCommitTransaction begin() throws TransactionException { // 开始一个新的两阶段提交事务，自动生成事务ID
    return manager.start(); // 委托给内部管理器的start方法创建新事务
  }

  @Override // 重写接口方法
  public TwoPhaseCommitTransaction begin(String txId) throws TransactionException { // 使用指定的事务ID开始一个新的两阶段提交事务
    return manager.start(txId); // 委托给内部管理器的start方法创建指定ID的事务
  }

  @Override // 重写接口方法
  public TwoPhaseCommitTransaction start() throws TransactionException { // 开始一个新的两阶段提交事务的别名方法，自动生成事务ID
    return manager.start(); // 委托给内部管理器的start方法创建新事务
  }

  @Override // 重写接口方法
  public TwoPhaseCommitTransaction start(String txId) throws TransactionException { // 使用指定的事务ID开始一个新的两阶段提交事务的别名方法
    return manager.start(txId); // 委托给内部管理器的start方法创建指定ID的事务
  }

  @Override // 重写接口方法
  public TwoPhaseCommitTransaction join(String txId) throws TransactionException { // 加入一个已存在的事务，允许多个参与者协作执行同一个事务
    return manager.join(txId); // 委托给内部管理器的join方法加入指定ID的事务
  }

  @Override // 重写接口方法
  public TwoPhaseCommitTransaction resume(String txId) throws TransactionNotFoundException { // 恢复一个已存在的事务，用于从持久化存储中重新加载事务状态
    return manager.resume(txId); // 委托给内部管理器的resume方法恢复指定ID的事务
  }

  @Override // 重写接口方法
  public TransactionState getState(String txId) throws TransactionException { // 获取指定事务的当前状态（如COMMITTED、ABORTED等）
    return manager.getState(txId); // 委托给内部管理器的getState方法查询事务状态
  }

  @Override // 重写接口方法
  public TransactionState rollback(String txId) throws TransactionException { // 回滚指定的事务，撤销所有已执行的操作
    return manager.rollback(txId); // 委托给内部管理器的rollback方法执行回滚操作
  }

  @Override // 重写接口方法
  public TransactionState abort(String txId) throws TransactionException { // 中止指定的事务，与rollback功能类似但语义上表示主动中止
    return manager.abort(txId); // 委托给内部管理器的abort方法执行中止操作
  }

  @Override // 重写接口方法
  public Optional<Result> get(Get get) throws CrudException, UnknownTransactionStatusException { // 执行获取操作，从数据库中读取单条记录
    return manager.get(get); // 委托给内部管理器的get方法执行获取操作
  }

  @Override // 重写接口方法
  public List<Result> scan(Scan scan) throws CrudException, UnknownTransactionStatusException { // 执行扫描操作，从数据库中读取多条记录
    return manager.scan(scan); // 委托给内部管理器的scan方法执行扫描操作
  }

  @Override // 重写接口方法
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器对象，用于流式读取大量数据
    return manager.getScanner(scan); // 委托给内部管理器的getScanner方法获取扫描器
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记该方法已过时，从3.13.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public void put(Put put) throws CrudException, UnknownTransactionStatusException { // 执行Put操作，插入或更新一条记录（已废弃，建议使用insert/update/upsert）
    manager.put(put); // 委托给内部管理器的put方法执行Put操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记该方法已过时，从3.13.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public void put(List<Put> puts) throws CrudException, UnknownTransactionStatusException { // 批量执行Put操作，插入或更新多条记录（已废弃）
    manager.put(puts); // 委托给内部管理器的put方法执行批量Put操作
  }

  @Override // 重写接口方法
  public void insert(Insert insert) throws CrudException, UnknownTransactionStatusException { // 执行插入操作，仅当记录不存在时插入新记录
    manager.insert(insert); // 委托给内部管理器的insert方法执行插入操作
  }

  @Override // 重写接口方法
  public void upsert(Upsert upsert) throws CrudException, UnknownTransactionStatusException { // 执行Upsert操作，记录不存在时插入，存在时更新
    manager.upsert(upsert); // 委托给内部管理器的upsert方法执行Upsert操作
  }

  @Override // 重写接口方法
  public void update(Update update) throws CrudException, UnknownTransactionStatusException { // 执行更新操作，仅当记录存在时更新记录
    manager.update(update); // 委托给内部管理器的update方法执行更新操作
  }

  @Override // 重写接口方法
  public void delete(Delete delete) throws CrudException, UnknownTransactionStatusException { // 执行删除操作，删除指定的记录
    manager.delete(delete); // 委托给内部管理器的delete方法执行删除操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记该方法已过时，从3.13.0版本开始，将在5.0.0版本移除
  @Deprecated // Java过时注解
  @Override // 重写接口方法
  public void delete(List<Delete> deletes) throws CrudException, UnknownTransactionStatusException { // 批量执行删除操作，删除多条记录（已废弃）
    manager.delete(deletes); // 委托给内部管理器的delete方法执行批量删除操作
  }

  @Override // 重写接口方法
  public void mutate(List<? extends Mutation> mutations) // 执行变异操作，批量执行插入、更新、删除等变更操作
      throws CrudException, UnknownTransactionStatusException { // 可能抛出CRUD异常或事务状态未知异常
    manager.mutate(mutations); // 委托给内部管理器的mutate方法执行批量变异操作
  }

  @Override // 重写接口方法
  public List<BatchResult> batch(List<? extends Operation> operations) // 执行批量操作，可以混合执行读操作和写操作
      throws CrudException, UnknownTransactionStatusException { // 可能抛出CRUD异常或事务状态未知异常
    return manager.batch(operations); // 委托给内部管理器的batch方法执行批量操作并返回结果
  }

  @Override // 重写接口方法
  public void close() { // 关闭事务服务，释放资源
    manager.close(); // 委托给内部管理器的close方法执行关闭操作
  }
}