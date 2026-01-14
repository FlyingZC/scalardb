package com.scalar.db.common;

import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.transaction.TransactionNotFoundException;
import com.scalar.db.util.ScalarDbUtils;
import java.util.List;
import java.util.Optional;

public abstract class AbstractDistributedTransactionManager // 分布式事务管理器的抽象基类，实现了DistributedTransactionManager接口，为具体的事务管理器实现提供通用功能，包括默认命名空间和表名管理、操作目标设置等，属于scalardb框架的事务管理核心模块
    implements DistributedTransactionManager {

  private Optional<String> namespace; // 存储默认的命名空间名称，用于在操作未明确指定命名空间时使用，类型为Optional表示可能为空
  private Optional<String> tableName; // 存储默认的表名称，用于在操作未明确指定表名时使用，类型为Optional表示可能为空

  public AbstractDistributedTransactionManager(DatabaseConfig config) { // 构造函数，从数据库配置中初始化默认命名空间和表名
    namespace = config.getDefaultNamespaceName(); // 从配置中获取默认命名空间名称并赋值
    tableName = Optional.empty(); // 初始化表名为空，表示默认不设置表名
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已过时的注解，从3.6.0版本开始废弃，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不建议使用
  @Override
  public void with(String namespace, String tableName) { // 设置默认的命名空间和表名，已废弃，建议在操作级别直接指定
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional，允许null值
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional，允许null值
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已过时的注解，从3.6.0版本开始废弃，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不建议使用
  @Override
  public void withNamespace(String namespace) { // 设置默认的命名空间，已废弃，建议在操作级别直接指定
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional，允许null值
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已过时的注解，从3.6.0版本开始废弃，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不建议使用
  @Override
  public Optional<String> getNamespace() { // 获取当前设置的默认命名空间，已废弃
    return namespace; // 返回存储的命名空间Optional对象
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已过时的注解，从3.6.0版本开始废弃，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不建议使用
  @Override
  public void withTable(String tableName) { // 设置默认的表名，已废弃，建议在操作级别直接指定
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional，允许null值
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 标记为已过时的注解，从3.6.0版本开始废弃，将在5.0.0版本中移除
  @Deprecated // Java废弃注解，表示该方法已过时，不建议使用
  @Override
  public Optional<String> getTable() { // 获取当前设置的默认表名，已废弃
    return tableName; // 返回存储的表名Optional对象
  }

  @Override
  public DistributedTransaction join(String txId) throws TransactionNotFoundException { // 加入一个已存在的事务，默认不支持此操作，抛出UnsupportedOperationException
    throw new UnsupportedOperationException("join is not supported in this implementation"); // 抛出不支持操作异常，表明此实现不支持join功能
  }

  @Override
  public DistributedTransaction resume(String txId) throws TransactionNotFoundException { // 恢复一个已存在的事务，默认不支持此操作，抛出UnsupportedOperationException
    throw new UnsupportedOperationException("resume is not supported in this implementation"); // 抛出不支持操作异常，表明此实现不支持resume功能
  }

  protected <T extends Operation> List<T> copyAndSetTargetToIfNot(List<T> operations) { // 保护方法，复制操作列表并设置目标命名空间和表名（如果操作中未指定），用于确保所有操作都有明确的目标
    return ScalarDbUtils.copyAndSetTargetToIfNot(operations, namespace, tableName); // 调用ScalarDbUtils工具类方法，批量设置操作的目标命名空间和表名
  }

  protected Get copyAndSetTargetToIfNot(Get get) { // 保护方法，复制Get操作并设置目标命名空间和表名（如果操作中未指定）
    return ScalarDbUtils.copyAndSetTargetToIfNot(get, namespace, tableName); // 调用ScalarDbUtils工具类方法，设置Get操作的目标命名空间和表名
  }

  protected Scan copyAndSetTargetToIfNot(Scan scan) { // 保护方法，复制Scan操作并设置目标命名空间和表名（如果操作中未指定）
    return ScalarDbUtils.copyAndSetTargetToIfNot(scan, namespace, tableName); // 调用ScalarDbUtils工具类方法，设置Scan操作的目标命名空间和表名
  }

  protected Put copyAndSetTargetToIfNot(Put put) { // 保护方法，复制Put操作并设置目标命名空间和表名（如果操作中未指定）
    return ScalarDbUtils.copyAndSetTargetToIfNot(put, namespace, tableName); // 调用ScalarDbUtils工具类方法，设置Put操作的目标命名空间和表名
  }

  protected Delete copyAndSetTargetToIfNot(Delete delete) { // 保护方法，复制Delete操作并设置目标命名空间和表名（如果操作中未指定）
    return ScalarDbUtils.copyAndSetTargetToIfNot(delete, namespace, tableName); // 调用ScalarDbUtils工具类方法，设置Delete操作的目标命名空间和表名
  }

  protected Insert copyAndSetTargetToIfNot(Insert insert) { // 保护方法，复制Insert操作并设置目标命名空间和表名（如果操作中未指定）
    return ScalarDbUtils.copyAndSetTargetToIfNot(insert, namespace, tableName); // 调用ScalarDbUtils工具类方法，设置Insert操作的目标命名空间和表名
  }

  protected Upsert copyAndSetTargetToIfNot(Upsert upsert) { // 保护方法，复制Upsert操作并设置目标命名空间和表名（如果操作中未指定）
    return ScalarDbUtils.copyAndSetTargetToIfNot(upsert, namespace, tableName); // 调用ScalarDbUtils工具类方法，设置Upsert操作的目标命名空间和表名
  }

  protected Update copyAndSetTargetToIfNot(Update update) { // 保护方法，复制Update操作并设置目标命名空间和表名（如果操作中未指定）
    return ScalarDbUtils.copyAndSetTargetToIfNot(update, namespace, tableName); // 调用ScalarDbUtils工具类方法，设置Update操作的目标命名空间和表名
  }
}
