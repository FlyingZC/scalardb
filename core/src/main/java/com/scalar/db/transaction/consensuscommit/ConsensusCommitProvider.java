package com.scalar.db.transaction.consensuscommit;

import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.DistributedTransactionProvider;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.common.ActiveTransactionManagedDistributedTransactionManager;
import com.scalar.db.common.ActiveTransactionManagedTwoPhaseCommitTransactionManager;
import com.scalar.db.common.StateManagedDistributedTransactionManager;
import com.scalar.db.common.StateManagedTwoPhaseCommitTransactionManager;
import com.scalar.db.config.DatabaseConfig;

public class ConsensusCommitProvider implements DistributedTransactionProvider { // 共识提交提供者类，实现分布式事务提供者接口，负责创建基于共识提交协议的分布式事务管理器和管理员实例
  @Override
  public String getName() { // 获取事务管理器名称的方法，返回配置中定义的事务管理器标识符
    return ConsensusCommitConfig.TRANSACTION_MANAGER_NAME; // 返回共识提交配置中定义的事务管理器名称常量
  }

  @Override
  public DistributedTransactionManager createDistributedTransactionManager(DatabaseConfig config) { // 创建分布式事务管理器的方法，基于提供的数据库配置构建事务管理器实例
    return new ActiveTransactionManagedDistributedTransactionManager( // 返回一个带有活跃事务管理功能的分布式事务管理器包装实例，用于处理事务过期和清理
        new StateManagedDistributedTransactionManager(new ConsensusCommitManager(config)), // 内部包装一个状态管理的分布式事务管理器，该管理器核心使用共识提交管理器实现分布式事务逻辑
        config.getActiveTransactionManagementExpirationTimeMillis()); // 从配置中获取活跃事务管理的过期时间（毫秒），用于自动清理长时间未完成的事务
  }

  @Override
  public DistributedTransactionAdmin createDistributedTransactionAdmin(DatabaseConfig config) { // 创建分布式事务管理员的方法，用于管理数据库表结构和事务元数据
    return new ConsensusCommitAdmin(config); // 返回共识提交管理员实例，该管理员负责创建、删除和管理支持共识提交协议的表结构
  }

  @Override
  public TwoPhaseCommitTransactionManager createTwoPhaseCommitTransactionManager( // 创建两阶段提交事务管理器的方法，用于执行两阶段提交协议的分布式事务
      DatabaseConfig config) { // 接收数据库配置参数，包含存储连接信息和事务配置
    return new ActiveTransactionManagedTwoPhaseCommitTransactionManager( // 返回一个带有活跃事务管理功能的两阶段提交事务管理器包装实例
        new StateManagedTwoPhaseCommitTransactionManager( // 内部包装一个状态管理的两阶段提交事务管理器
            new TwoPhaseConsensusCommitManager(config)), // 核心使用两阶段共识提交管理器实现两阶段提交协议的事务逻辑
        config.getActiveTransactionManagementExpirationTimeMillis()); // 从配置中获取活跃事务管理的过期时间（毫秒），用于自动清理长时间未完成的事务
  }
}
