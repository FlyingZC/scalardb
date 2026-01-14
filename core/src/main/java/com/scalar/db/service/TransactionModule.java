package com.scalar.db.service;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.TwoPhaseCommitTransactionManager;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.cassandra.Cassandra;
import com.scalar.db.storage.cassandra.CassandraAdmin;
import com.scalar.db.storage.cosmos.Cosmos;
import com.scalar.db.storage.cosmos.CosmosAdmin;
import com.scalar.db.storage.dynamo.Dynamo;
import com.scalar.db.storage.dynamo.DynamoAdmin;
import com.scalar.db.storage.jdbc.JdbcAdmin;
import com.scalar.db.storage.jdbc.JdbcDatabase;
import com.scalar.db.storage.multistorage.MultiStorage;
import com.scalar.db.storage.multistorage.MultiStorageAdmin;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdmin;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitManager;
import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitManager;
import com.scalar.db.transaction.jdbc.JdbcTransactionAdmin;
import com.scalar.db.transaction.jdbc.JdbcTransactionManager;

/** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 已弃用：自3.6.0版本起弃用，将在5.0.0版本中移除
@Deprecated // 标记为已弃用的注解
public class TransactionModule extends AbstractModule { // 事务模块类：基于Google Guice的依赖注入模块，负责配置和绑定分布式事务相关的存储和管理器实现

  private final DatabaseConfig config; // 数据库配置对象：存储数据库连接和配置信息，用于确定使用哪种存储实现和事务管理器

  public TransactionModule(DatabaseConfig config) { // 构造函数：接收数据库配置对象并初始化模块
    this.config = config; // 将传入的配置对象赋值给成员变量
  }

  @Override // 重写父类AbstractModule的configure方法
  protected void configure() { // 配置依赖注入绑定关系：根据配置文件中的存储类型和事务管理器类型，绑定相应的实现类
    Class<? extends DistributedStorage> storageClass; // 存储实现类变量：用于存储根据配置选定的分布式存储实现类
    Class<? extends DistributedStorageAdmin> storageAdminClass; // 存储管理器实现类变量：用于存储根据配置选定的分布式存储管理器实现类
    switch (config.getStorage().toLowerCase()) { // 根据配置中的存储类型进行分支判断，转换为小写以忽略大小写
      case "cassandra": // 如果存储类型是cassandra
        storageClass = Cassandra.class; // 绑定Cassandra存储实现类
        storageAdminClass = CassandraAdmin.class; // 绑定Cassandra存储管理器实现类
        break; // 跳出switch语句
      case "cosmos": // 如果存储类型是cosmos
        storageClass = Cosmos.class; // 绑定Cosmos存储实现类
        storageAdminClass = CosmosAdmin.class; // 绑定Cosmos存储管理器实现类
        break; // 跳出switch语句
      case "dynamo": // 如果存储类型是dynamo
        storageClass = Dynamo.class; // 绑定Dynamo存储实现类
        storageAdminClass = DynamoAdmin.class; // 绑定Dynamo存储管理器实现类
        break; // 跳出switch语句
      case "jdbc": // 如果存储类型是jdbc
        storageClass = JdbcDatabase.class; // 绑定JdbcDatabase存储实现类
        storageAdminClass = JdbcAdmin.class; // 绑定JdbcAdmin存储管理器实现类
        break; // 跳出switch语句
      case "multi-storage": // 如果存储类型是multi-storage
        storageClass = MultiStorage.class; // 绑定MultiStorage存储实现类
        storageAdminClass = MultiStorageAdmin.class; // 绑定MultiStorageAdmin存储管理器实现类
        break; // 跳出switch语句
      default: // 如果存储类型不是以上任何一种
        throw new IllegalArgumentException("Storage '" + config.getStorage() + "' isn't supported"); // 抛出非法参数异常，提示不支持的存储类型
    }

    bind(DistributedStorage.class).to(storageClass); // 将DistributedStorage接口绑定到选定的存储实现类
    bind(DistributedStorageAdmin.class).to(storageAdminClass); // 将DistributedStorageAdmin接口绑定到选定的存储管理器实现类

    Class<? extends DistributedTransactionManager> transactionManagerClass; // 事务管理器实现类变量：用于存储根据配置选定的分布式事务管理器实现类
    Class<? extends DistributedTransactionAdmin> transactionAdminClass; // 事务管理器管理类变量：用于存储根据配置选定的分布式事务管理器管理类
    Class<? extends TwoPhaseCommitTransactionManager> twoPhaseCommitTransactionManagerClass; // 两阶段提交事务管理器实现类变量：用于存储根据配置选定的两阶段提交事务管理器实现类
    switch (config.getTransactionManager().toLowerCase()) { // 根据配置中的事务管理器类型进行分支判断，转换为小写以忽略大小写
      case "consensus-commit": // 如果事务管理器类型是consensus-commit
        transactionManagerClass = ConsensusCommitManager.class; // 绑定ConsensusCommitManager事务管理器实现类
        transactionAdminClass = ConsensusCommitAdmin.class; // 绑定ConsensusCommitAdmin事务管理器管理类
        twoPhaseCommitTransactionManagerClass = TwoPhaseConsensusCommitManager.class; // 绑定TwoPhaseConsensusCommitManager两阶段提交事务管理器实现类
        break; // 跳出switch语句
      case "jdbc": // 如果事务管理器类型是jdbc
        transactionManagerClass = JdbcTransactionManager.class; // 绑定JdbcTransactionManager事务管理器实现类
        transactionAdminClass = JdbcTransactionAdmin.class; // 绑定JdbcTransactionAdmin事务管理器管理类
        twoPhaseCommitTransactionManagerClass = null; // JDBC事务管理器不支持两阶段提交，设置为null
        break; // 跳出switch语句
      default: // 如果事务管理器类型不是以上任何一种
        throw new IllegalArgumentException( // 抛出非法参数异常
            "Transaction manager '" + config.getTransactionManager() + "' isn't supported"); // 提示不支持的事务管理器类型
    }

    bind(DistributedTransactionManager.class).to(transactionManagerClass); // 将DistributedTransactionManager接口绑定到选定的事务管理器实现类
    bind(DistributedTransactionAdmin.class).to(transactionAdminClass); // 将DistributedTransactionAdmin接口绑定到选定的事务管理器管理类
    if (twoPhaseCommitTransactionManagerClass != null) { // 如果两阶段提交事务管理器实现类不为null
      bind(TwoPhaseCommitTransactionManager.class).to(twoPhaseCommitTransactionManagerClass); // 将TwoPhaseCommitTransactionManager接口绑定到选定的两阶段提交事务管理器实现类
    } // 结束if条件判断
  } // 结束configure方法

  @Singleton // 标记为单例注解：确保DatabaseConfig实例在整个应用中只创建一次
  @Provides // 标记为提供者注解：表示该方法用于提供依赖注入的对象
  DatabaseConfig provideDatabaseConfig() { // 提供数据库配置对象的方法
    return config; // 返回成员变量中的数据库配置对象
  } // 结束provideDatabaseConfig方法
} // 结束TransactionModule类定义
