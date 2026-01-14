package com.scalar.db.service;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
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

/** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
@Deprecated
public class StorageModule extends AbstractModule { // Google Guice依赖注入模块类，用于配置和绑定分布式存储相关组件，已标记为废弃，将在5.0.0版本中移除

  private final DatabaseConfig config; // 数据库配置对象，包含存储类型、连接参数等配置信息，由构造函数注入且不可变

  public StorageModule(DatabaseConfig config) { // 构造函数，接收数据库配置对象用于初始化模块
    this.config = config; // 将传入的配置对象赋值给成员变量，用于后续的存储类型判断和依赖绑定
  }

  @Override
  protected void configure() { // Guice模块的配置方法，用于定义依赖注入绑定关系
    Class<? extends DistributedStorage> storageClass; // 存储实现类的Class对象，根据配置动态确定具体使用哪种存储实现（Cassandra、Cosmos、Dynamo、JDBC或MultiStorage）
    Class<? extends DistributedStorageAdmin> storageAdminClass; // 存储管理实现类的Class对象，与storageClass对应，用于管理表结构、权限等元数据操作
    switch (config.getStorage().toLowerCase()) { // 根据配置中的存储类型（转换为小写）进行分支判断，确定使用哪种存储实现
      case "cassandra": // 如果存储类型为cassandra
        storageClass = Cassandra.class; // 绑定Cassandra存储实现类
        storageAdminClass = CassandraAdmin.class; // 绑定Cassandra存储管理实现类
        break; // 跳出switch语句
      case "cosmos": // 如果存储类型为cosmos
        storageClass = Cosmos.class; // 绑定Cosmos存储实现类
        storageAdminClass = CosmosAdmin.class; // 绑定Cosmos存储管理实现类
        break; // 跳出switch语句
      case "dynamo": // 如果存储类型为dynamo
        storageClass = Dynamo.class; // 绑定Dynamo存储实现类
        storageAdminClass = DynamoAdmin.class; // 绑定Dynamo存储管理实现类
        break; // 跳出switch语句
      case "jdbc": // 如果存储类型为jdbc
        storageClass = JdbcDatabase.class; // 绑定JdbcDatabase存储实现类
        storageAdminClass = JdbcAdmin.class; // 绑定JdbcAdmin存储管理实现类
        break; // 跳出switch语句
      case "multi-storage": // 如果存储类型为multi-storage
        storageClass = MultiStorage.class; // 绑定MultiStorage存储实现类
        storageAdminClass = MultiStorageAdmin.class; // 绑定MultiStorageAdmin存储管理实现类
        break; // 跳出switch语句
      default: // 如果存储类型不在上述支持范围内
        throw new IllegalArgumentException("Storage '" + config.getStorage() + "' isn't supported"); // 抛出非法参数异常，提示用户该存储类型不被支持
    }

    bind(DistributedStorage.class).to(storageClass); // 将DistributedStorage接口绑定到具体的存储实现类，使Guice在注入时能够创建正确的存储实例
    bind(DistributedStorageAdmin.class).to(storageAdminClass); // 将DistributedStorageAdmin接口绑定到具体的存储管理实现类，使Guice在注入时能够创建正确的管理实例
  }

  @Singleton
  @Provides
  DatabaseConfig provideDatabaseConfig() { // 提供DatabaseConfig实例的Provider方法，标记为Singleton确保整个应用中只有一个配置实例
    return config; // 返回构造函数中注入的配置对象，供其他依赖组件使用
  }
}
