package com.scalar.db.common; // 包声明，定义该类所属的包路径

import com.scalar.db.api.Delete; // 导入Delete操作类，用于删除数据
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口，定义分布式事务的基本行为
import com.scalar.db.api.Get; // 导入Get操作类，用于获取单条数据
import com.scalar.db.api.Insert; // 导入Insert操作类，用于插入数据
import com.scalar.db.api.Mutation; // 导入Mutation基类，表示数据变更操作的抽象
import com.scalar.db.api.Operation; // 导入Operation基类，表示所有数据库操作的抽象
import com.scalar.db.api.Put; // 导入Put操作类，用于插入或更新数据
import com.scalar.db.api.Result; // 导入Result类，表示查询结果
import com.scalar.db.api.Scan; // 导入Scan操作类，用于扫描多条数据
import com.scalar.db.api.Update; // 导入Update操作类，用于更新数据
import com.scalar.db.api.Upsert; // 导入Upsert操作类，用于插入或更新数据（不存在则插入，存在则更新）
import com.scalar.db.exception.transaction.AbortException; // 导入事务中止异常，表示事务被中止
import com.scalar.db.exception.transaction.CommitException; // 导入事务提交异常，表示事务提交失败
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD操作异常，表示增删改查操作失败
import com.scalar.db.exception.transaction.RollbackException; // 导入事务回滚异常，表示事务回滚失败
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常，表示无法确定事务状态
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制静态分析工具的警告
import java.util.List; // 导入List接口，用于表示有序集合
import java.util.Optional; // 导入Optional类，用于可能为空的值

public abstract class DecoratedDistributedTransaction implements DistributedTransaction { // 装饰器模式的抽象基类，用于包装分布式事务实例，提供额外的功能或行为扩展，实现了DistributedTransaction接口

  private final DistributedTransaction transaction; // 持有被装饰的原始分布式事务实例，通过委托模式调用其方法

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许直接暴露内部可变对象的引用
  public DecoratedDistributedTransaction(DistributedTransaction transaction) { // 构造函数，接收一个分布式事务实例进行包装
    this.transaction = transaction; // 将传入的事务实例赋值给成员变量，建立装饰器与被装饰对象的关联
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已废弃，从3.6.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public void with(String namespace, String tableName) { // 设置操作的命名空间和表名，已废弃的方法
    transaction.with(namespace, tableName); // 委托给被包装的事务实例执行with方法
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已废弃，从3.6.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public void withNamespace(String namespace) { // 设置操作的命名空间，已废弃的方法
    transaction.withNamespace(namespace); // 委托给被包装的事务实例执行withNamespace方法
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已废弃，从3.6.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public Optional<String> getNamespace() { // 获取当前操作的命名空间，已废弃的方法
    return transaction.getNamespace(); // 委托给被包装的事务实例执行getNamespace方法，返回Optional包装的命名空间字符串
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已废弃，从3.6.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public void withTable(String tableName) { // 设置操作的表名，已废弃的方法
    transaction.withTable(tableName); // 委托给被包装的事务实例执行withTable方法
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已废弃，从3.6.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public Optional<String> getTable() { // 获取当前操作的表名，已废弃的方法
    return transaction.getTable(); // 委托给被包装的事务实例执行getTable方法，返回Optional包装的表名字符串
  }

  @Override // 重写接口方法注解
  public String getId() { // 获取事务的唯一标识符
    return transaction.getId(); // 委托给被包装的事务实例执行getId方法，返回事务ID字符串
  }

  @Override // 重写接口方法注解
  public Optional<Result> get(Get get) throws CrudException { // 执行Get操作获取单条数据，可能抛出CRUD异常
    return transaction.get(get); // 委托给被包装的事务实例执行get方法，返回Optional包装的查询结果
  }

  @Override // 重写接口方法注解
  public List<Result> scan(Scan scan) throws CrudException { // 执行Scan操作扫描多条数据，可能抛出CRUD异常
    return transaction.scan(scan); // 委托给被包装的事务实例执行scan方法，返回查询结果列表
  }

  @Override // 重写接口方法注解
  public Scanner getScanner(Scan scan) throws CrudException { // 获取Scanner对象用于流式扫描数据，可能抛出CRUD异常
    return transaction.getScanner(scan); // 委托给被包装的事务实例执行getScanner方法，返回Scanner对象
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记为已废弃，从3.13.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public void put(Put put) throws CrudException { // 执行Put操作插入或更新单条数据，已废弃的方法，可能抛出CRUD异常
    transaction.put(put); // 委托给被包装的事务实例执行put方法
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记为已废弃，从3.13.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public void put(List<Put> puts) throws CrudException { // 批量执行Put操作插入或更新多条数据，已废弃的方法，可能抛出CRUD异常
    transaction.put(puts); // 委托给被包装的事务实例执行批量put方法
  }

  @Override // 重写接口方法注解
  public void delete(Delete delete) throws CrudException { // 执行Delete操作删除单条数据，可能抛出CRUD异常
    transaction.delete(delete); // 委托给被包装的事务实例执行delete方法
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记为已废弃，从3.13.0版本开始，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不应再使用
  @Override // 重写接口方法注解
  public void delete(List<Delete> deletes) throws CrudException { // 批量执行Delete操作删除多条数据，已废弃的方法，可能抛出CRUD异常
    transaction.delete(deletes); // 委托给被包装的事务实例执行批量delete方法
  }

  @Override // 重写接口方法注解
  public void insert(Insert insert) throws CrudException { // 执行Insert操作插入单条数据，可能抛出CRUD异常
    transaction.insert(insert); // 委托给被包装的事务实例执行insert方法
  }

  @Override // 重写接口方法注解
  public void update(Update update) throws CrudException { // 执行Update操作更新单条数据，可能抛出CRUD异常
    transaction.update(update); // 委托给被包装的事务实例执行update方法
  }

  @Override // 重写接口方法注解
  public void upsert(Upsert upsert) throws CrudException { // 执行Upsert操作插入或更新单条数据（不存在则插入，存在则更新），可能抛出CRUD异常
    transaction.upsert(upsert); // 委托给被包装的事务实例执行upsert方法
  }

  @Override // 重写接口方法注解
  public void mutate(List<? extends Mutation> mutations) throws CrudException { // 执行批量变更操作，支持多种Mutation类型的混合操作，可能抛出CRUD异常
    transaction.mutate(mutations); // 委托给被包装的事务实例执行mutate方法
  }

  @Override // 重写接口方法注解
  public List<BatchResult> batch(List<? extends Operation> operations) throws CrudException { // 执行批量操作，支持读和写操作的混合执行，可能抛出CRUD异常
    return transaction.batch(operations); // 委托给被包装的事务实例执行batch方法，返回批量操作的结果列表
  }

  @Override // 重写接口方法注解
  public void commit() throws CommitException, UnknownTransactionStatusException { // 提交事务，使所有操作生效，可能抛出提交异常或未知事务状态异常
    transaction.commit(); // 委托给被包装的事务实例执行commit方法
  }

  @Override // 重写接口方法注解
  public void rollback() throws RollbackException { // 回滚事务，撤销所有未提交的操作，可能抛出回滚异常
    transaction.rollback(); // 委托给被包装的事务实例执行rollback方法
  }

  @Override // 重写接口方法注解
  public void abort() throws AbortException { // 中止事务，强制终止事务执行，可能抛出中止异常
    transaction.abort(); // 委托给被包装的事务实例执行abort方法
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告，允许直接暴露内部对象的引用
  public DistributedTransaction getOriginalTransaction() { // 获取最原始的未被装饰的事务实例，用于访问底层事务对象
    if (transaction instanceof DecoratedDistributedTransaction) { // 判断当前包装的事务是否也是装饰器类型
      return ((DecoratedDistributedTransaction) transaction).getOriginalTransaction(); // 如果是装饰器，递归调用获取最原始的事务实例
    } // 结束if语句块
    return transaction; // 如果不是装饰器，直接返回当前事务实例
  } // 结束getOriginalTransaction方法
} // 结束DecoratedDistributedTransaction类定义