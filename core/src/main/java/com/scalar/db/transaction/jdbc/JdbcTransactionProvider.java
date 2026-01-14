package com.scalar.db.transaction.jdbc;

import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.DistributedTransactionProvider;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.common.ActiveTransactionManagedDistributedTransactionManager;
import com.scalar.db.common.StateManagedDistributedTransactionManager;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.jdbc.JdbcConfig;
import javax.annotation.Nullable;

public class JdbcTransactionProvider implements DistributedTransactionProvider { // JDBC事务提供者实现类，负责创建基于JDBC的事务管理器和事务管理器，实现了DistributedTransactionProvider接口以提供分布式事务服务
  @Override
  public String getName() { // 获取事务管理器的名称，用于标识当前使用的事务管理器类型
    return JdbcConfig.TRANSACTION_MANAGER_NAME; // 返回JDBC配置中定义的事务管理器名称常量，标识这是JDBC事务管理器
  }

  @Override
  public DistributedTransactionManager createDistributedTransactionManager(DatabaseConfig config) { // 创建分布式事务管理器实例，根据传入的数据库配置初始化JDBC事务管理器
    return new ActiveTransactionManagedDistributedTransactionManager( // 返回支持活跃事务管理的分布式事务管理器，该管理器包装了状态管理的事务管理器以提供活跃事务过期管理功能
        new StateManagedDistributedTransactionManager(new JdbcTransactionManager(config)), // 创建状态管理的分布式事务管理器，内部包装了JDBC事务管理器实例，该实例使用传入的数据库配置进行初始化
        config.getActiveTransactionManagementExpirationTimeMillis()); // 从配置中获取活跃事务管理的过期时间（毫秒），用于设置事务超时清理机制
  }

  @Override
  public DistributedTransactionAdmin createDistributedTransactionAdmin(DatabaseConfig config) { // 创建分布式事务管理器实例，用于执行表结构创建、删除等管理操作
    return new JdbcTransactionAdmin(config); // 返回JDBC事务管理器实例，该实例使用传入的数据库配置进行初始化，可以执行JDBC相关的管理操作
  }

  @Nullable
  @Override
  public TwoPhaseCommitTransactionManager createTwoPhaseCommitTransactionManager( // 创建两阶段提交事务管理器，用于支持两阶段提交协议的分布式事务
      DatabaseConfig config) { // 数据库配置参数，用于初始化事务管理器
    return null; // 返回null表示JDBC事务提供者不支持两阶段提交事务管理器，JDBC事务管理器使用单阶段提交机制
  }
}
