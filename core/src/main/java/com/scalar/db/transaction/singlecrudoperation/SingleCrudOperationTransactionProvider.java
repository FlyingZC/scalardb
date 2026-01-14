package com.scalar.db.transaction.singlecrudoperation;

import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.DistributedTransactionProvider;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.config.DatabaseConfig;
import javax.annotation.Nullable;

public class SingleCrudOperationTransactionProvider implements DistributedTransactionProvider { // 单次CRUD操作事务提供者，实现了DistributedTransactionProvider接口，用于创建单次CRUD操作的事务管理器和管理员，是ScalarDB事务框架中的一种轻量级事务实现方式

  @Override
  public String getName() { // 获取事务管理器的名称，返回配置中定义的事务管理器名称标识符
    return SingleCrudOperationTransactionConfig.TRANSACTION_MANAGER_NAME; // 返回单次CRUD操作事务管理器的名称常量，用于标识该事务类型
  }

  @Override
  public DistributedTransactionManager createDistributedTransactionManager(DatabaseConfig config) { // 创建分布式事务管理器实例，根据传入的数据库配置初始化单次CRUD操作事务管理器
    return new SingleCrudOperationTransactionManager(config); // 实例化并返回SingleCrudOperationTransactionManager对象，该管理器负责执行单次CRUD操作的事务逻辑
  }

  @Override
  public DistributedTransactionAdmin createDistributedTransactionAdmin(DatabaseConfig config) { // 创建分布式事务管理员实例，根据传入的数据库配置初始化单次CRUD操作事务管理员
    return new SingleCrudOperationTransactionAdmin(config); // 实例化并返回SingleCrudOperationTransactionAdmin对象，该管理员负责管理单次CRUD操作的事务相关元数据和表结构
  }

  @Nullable
  @Override
  public TwoPhaseCommitTransactionManager createTwoPhaseCommitTransactionManager( // 创建两阶段提交事务管理器，该方法返回null表示单次CRUD操作事务不支持两阶段提交协议
      DatabaseConfig config) { // 数据库配置参数，虽然传入但不会被使用
    return null; // 返回null，因为单次CRUD操作事务不需要两阶段提交机制，每次操作都是独立的原子操作
  }
}
