package com.scalar.db.service; // 定义包名，表示该类属于服务层

import com.google.inject.Inject; // 导入Google Guice的Inject注解，用于依赖注入
import com.scalar.db.api.Delete; // 导入Delete操作类
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.Get; // 导入Get操作类
import com.scalar.db.api.Mutation; // 导入Mutation基类，表示变更操作
import com.scalar.db.api.Put; // 导入Put操作类
import com.scalar.db.api.Result; // 导入Result结果类
import com.scalar.db.api.Scan; // 导入Scan扫描操作类
import com.scalar.db.api.Scanner; // 导入Scanner扫描器接口
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs警告抑制注解
import java.util.List; // 导入Java集合List接口
import java.util.Optional; // 导入Java Optional类，用于可能为空的值
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解

/** @deprecated As of release 3.5.0. Will be removed in release 5.0.0 */ // 标记该类已废弃，将在5.0.0版本移除
@Deprecated // Java废弃注解，表示该类已过时
@ThreadSafe // 线程安全注解，表示该类是线程安全的
public class StorageService implements DistributedStorage { // 存储服务类，实现DistributedStorage接口，作为分布式存储的包装器，提供依赖注入支持
  private final DistributedStorage storage; // 底层分布式存储实例，使用final修饰确保初始化后不可变

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露可变的外部引用
  @Inject // 使用Guice依赖注入注解，标记构造函数用于自动注入依赖
  public StorageService(DistributedStorage storage) { // 构造函数，通过依赖注入接收DistributedStorage实例
    this.storage = storage; // 将注入的存储实例赋值给成员变量
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已废弃
  @Deprecated // Java废弃注解
  @Override // 重写接口方法注解
  public void with(String namespace, String tableName) { // 设置命名空间和表名，已废弃方法
    storage.with(namespace, tableName); // 委托给底层存储实例执行with操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已废弃
  @Deprecated // Java废弃注解
  @Override // 重写接口方法注解
  public void withNamespace(String namespace) { // 设置命名空间，已废弃方法
    storage.withNamespace(namespace); // 委托给底层存储实例执行withNamespace操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已废弃
  @Deprecated // Java废弃注解
  @Override // 重写接口方法注解
  public Optional<String> getNamespace() { // 获取当前设置的命名空间，已废弃方法
    return storage.getNamespace(); // 委托给底层存储实例获取命名空间
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已废弃
  @Deprecated // Java废弃注解
  @Override // 重写接口方法注解
  public void withTable(String tableName) { // 设置表名，已废弃方法
    storage.withTable(tableName); // 委托给底层存储实例执行withTable操作
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记该方法已废弃
  @Deprecated // Java废弃注解
  @Override // 重写接口方法注解
  public Optional<String> getTable() { // 获取当前设置的表名，已废弃方法
    return storage.getTable(); // 委托给底层存储实例获取表名
  }

  @Override // 重写接口方法注解
  public Optional<Result> get(Get get) throws ExecutionException { // 执行Get操作，根据主键获取单条记录，可能抛出执行异常
    return storage.get(get); // 委托给底层存储实例执行get操作
  }

  @Override // 重写接口方法注解
  public Scanner scan(Scan scan) throws ExecutionException { // 执行Scan操作，扫描多条记录，返回扫描器，可能抛出执行异常
    return storage.scan(scan); // 委托给底层存储实例执行scan操作
  }

  @Override // 重写接口方法注解
  public void put(Put put) throws ExecutionException { // 执行单个Put操作，插入或更新记录，可能抛出执行异常
    storage.put(put); // 委托给底层存储实例执行put操作
  }

  @Override // 重写接口方法注解
  public void put(List<Put> puts) throws ExecutionException { // 执行批量Put操作，插入或更新多条记录，可能抛出执行异常
    storage.put(puts); // 委托给底层存储实例执行批量put操作
  }

  @Override // 重写接口方法注解
  public void delete(Delete delete) throws ExecutionException { // 执行单个Delete操作，删除记录，可能抛出执行异常
    storage.delete(delete); // 委托给底层存储实例执行delete操作
  }

  @Override // 重写接口方法注解
  public void delete(List<Delete> deletes) throws ExecutionException { // 执行批量Delete操作，删除多条记录，可能抛出执行异常
    storage.delete(deletes); // 委托给底层存储实例执行批量delete操作
  }

  @Override // 重写接口方法注解
  public void mutate(List<? extends Mutation> mutations) throws ExecutionException { // 执行批量Mutation操作，包含Put和Delete的混合操作，可能抛出执行异常
    storage.mutate(mutations); // 委托给底层存储实例执行批量mutate操作
  }

  @Override // 重写接口方法注解
  public void close() { // 关闭存储服务，释放资源
    storage.close(); // 委托给底层存储实例执行close操作
  }
} // 类结束