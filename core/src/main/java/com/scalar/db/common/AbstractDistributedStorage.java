package com.scalar.db.common;

import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.ScalarDbUtils;
import java.util.List;
import java.util.Optional;

public abstract class AbstractDistributedStorage implements DistributedStorage { // 分布式存储的抽象基类，实现了DistributedStorage接口，提供默认命名空间和表名的管理功能，为具体存储实现提供统一的操作上下文管理

  private Optional<String> namespace; // 存储默认的命名空间名称，用于在操作未指定命名空间时使用，线程安全，生命周期与存储实例相同
  private Optional<String> tableName; // 存储默认的表名称，用于在操作未指定表名时使用，线程安全，生命周期与存储实例相同

  public AbstractDistributedStorage(DatabaseConfig config) { // 构造函数，初始化分布式存储实例，从配置中读取默认命名空间名称
    namespace = config.getDefaultNamespaceName(); // 从数据库配置中获取默认命名空间名称并赋值给成员变量
    tableName = Optional.empty(); // 初始化表名为空的Optional，表示默认不设置表名
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void with(String namespace, String tableName) { // 已废弃：同时设置默认命名空间和表名，该方法将在5.0.0版本中移除，建议直接在操作对象上设置目标
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional并赋值，允许传入null值
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional并赋值，允许传入null值
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withNamespace(String namespace) { // 已废弃：设置默认命名空间，该方法将在5.0.0版本中移除
    this.namespace = Optional.ofNullable(namespace); // 将传入的命名空间转换为Optional并赋值，允许传入null值
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getNamespace() { // 已废弃：获取当前设置的默认命名空间，该方法将在5.0.0版本中移除
    return namespace; // 返回当前存储的命名空间Optional对象
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public void withTable(String tableName) { // 已废弃：设置默认表名，该方法将在5.0.0版本中移除
    this.tableName = Optional.ofNullable(tableName); // 将传入的表名转换为Optional并赋值，允许传入null值
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<String> getTable() { // 已废弃：获取当前设置的默认表名，该方法将在5.0.0版本中移除
    return tableName; // 返回当前存储的表名Optional对象
  }

  protected <T extends Mutation> List<T> copyAndSetTargetToIfNot(List<T> mutations) { // 泛型方法：复制变更操作列表并设置目标命名空间和表名（如果原操作未设置），类型T继承自Mutation，返回设置后的操作列表
    return ScalarDbUtils.copyAndSetTargetToIfNot(mutations, namespace, tableName); // 调用ScalarDbUtils工具方法批量处理，确保每个变更操作都有明确的命名空间和表名目标
  }

  protected Get copyAndSetTargetToIfNot(Get get) { // 复制Get操作并设置目标命名空间和表名（如果原操作未设置），返回设置后的Get对象
    return ScalarDbUtils.copyAndSetTargetToIfNot(get, namespace, tableName); // 调用ScalarDbUtils工具方法处理，确保Get操作有明确的命名空间和表名目标
  }

  protected Scan copyAndSetTargetToIfNot(Scan scan) { // 复制Scan操作并设置目标命名空间和表名（如果原操作未设置），返回设置后的Scan对象
    return ScalarDbUtils.copyAndSetTargetToIfNot(scan, namespace, tableName); // 调用ScalarDbUtils工具方法处理，确保Scan操作有明确的命名空间和表名目标
  }

  protected Put copyAndSetTargetToIfNot(Put put) { // 复制Put操作并设置目标命名空间和表名（如果原操作未设置），返回设置后的Put对象
    return ScalarDbUtils.copyAndSetTargetToIfNot(put, namespace, tableName); // 调用ScalarDbUtils工具方法处理，确保Put操作有明确的命名空间和表名目标
  }

  protected Delete copyAndSetTargetToIfNot(Delete delete) { // 复制Delete操作并设置目标命名空间和表名（如果原操作未设置），返回设置后的Delete对象
    return ScalarDbUtils.copyAndSetTargetToIfNot(delete, namespace, tableName); // 调用ScalarDbUtils工具方法处理，确保Delete操作有明确的命名空间和表名目标
  }
}
