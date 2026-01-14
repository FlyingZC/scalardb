package com.scalar.db.storage.cassandra;

import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedStorageProvider;
import com.scalar.db.common.CommonDistributedStorageAdmin;
import com.scalar.db.config.DatabaseConfig;

public class CassandraProvider implements DistributedStorageProvider { // Cassandra存储提供者类，实现了DistributedStorageProvider接口，负责创建Cassandra存储和管理实例，作为Scalardb框架中Cassandra存储的工厂类
  @Override
  public String getName() { // 获取存储提供者的名称，用于标识当前提供者类型
    return CassandraConfig.STORAGE_NAME; // 返回Cassandra配置中定义的存储名称常量，该名称用于在配置文件中指定使用Cassandra作为底层存储
  }

  @Override
  public DistributedStorage createDistributedStorage(DatabaseConfig config) { // 根据提供的数据库配置创建DistributedStorage实例，该实例用于执行分布式存储操作（如增删改查）
    return new Cassandra(config); // 创建并返回Cassandra存储实例，传入配置对象以初始化连接参数和存储行为
  }

  @Override
  public DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config) { // 根据提供的数据库配置创建DistributedStorageAdmin实例，该实例用于管理存储模式（如表的创建、删除、索引管理等）
    return new CommonDistributedStorageAdmin(new CassandraAdmin(config), config); // 创建通用分布式存储管理器，内部包装了CassandraAdmin实例和配置对象，CommonDistributedStorageAdmin提供了跨存储的一致性管理接口
  }
}
