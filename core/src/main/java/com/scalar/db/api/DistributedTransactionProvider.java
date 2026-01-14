package com.scalar.db.api;

import com.scalar.db.config.DatabaseConfig;
import javax.annotation.Nullable;

/**
 * A class that creates {@link DistributedTransactionManager}, {@link DistributedTransactionAdmin},
 * and {@link TwoPhaseCommitTransactionManager} instances. Each transaction manager should implement
 * this class to instantiate its implementations of {@link DistributedTransactionManager}, {@link
 * DistributedTransactionAdmin}, and {@link TwoPhaseCommitTransactionManager}. The implementations
 * are assumed to be loaded by {@link java.util.ServiceLoader}. // 分布式事务提供者接口，用于创建分布式事务管理器、分布式事务管理器和两阶段提交事务管理器实例，每个事务管理器应实现此接口以实例化其对应的管理器实现，这些实现通过ServiceLoader加载
 */
public interface DistributedTransactionProvider { // 分布式事务提供者接口，定义了创建各类事务管理器的工厂方法，是ScalarDB框架中事务管理器的SPI（Service Provider Interface）接口

  /**
   * Returns the name of the adapter. This is for the configuration {@link
   * DatabaseConfig#TRANSACTION_MANAGER}.
   *
   * @return the name of the adapter
   */
  String getName(); // 返回适配器名称，用于DatabaseConfig配置中的TRANSACTION_MANAGER属性，标识具体的事务管理器实现类型（如"consensus-commit"、"jdbc"等）

  /**
   * Creates an instance of {@link DistributedTransactionManager} for the transaction manager.
   *
   * @param config a database config
   * @return an instance of {@link DistributedTransactionManager} for the transaction manager
   */
  DistributedTransactionManager createDistributedTransactionManager(DatabaseConfig config); // 根据数据库配置创建分布式事务管理器实例，该管理器负责执行基于Consensus Commit协议的单阶段分布式事务操作

  /**
   * Creates an instance of {@link DistributedTransactionAdmin} for the transaction manager.
   *
   * @param config a database config
   * @return an instance of {@link DistributedTransactionAdmin} for the transaction manager
   */
  DistributedTransactionAdmin createDistributedTransactionAdmin(DatabaseConfig config); // 根据数据库配置创建分布式事务管理器实例，该管理器负责执行Consensus Commit协议所需的元数据表（如coordinator和namespaces表）的创建、删除等管理操作

  /**
   * Creates an instance of {@link TwoPhaseCommitTransactionManager} for the transaction manager.
   *
   * @param config a database config
   * @return an instance of {@link TwoPhaseCommitTransactionManager} for the transaction manager. If
   *     the transaction manager does not support the two-phase commit interface, returns {@code
   *     null}.
   */
  @Nullable
  TwoPhaseCommitTransactionManager createTwoPhaseCommitTransactionManager(DatabaseConfig config); // 根据数据库配置创建两阶段提交事务管理器实例，该管理器提供标准的两阶段提交接口（prepare和commit/rollback），如果不支持两阶段提交接口则返回null
}
