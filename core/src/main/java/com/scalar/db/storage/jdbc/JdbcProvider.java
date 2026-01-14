package com.scalar.db.storage.jdbc;

import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedStorageProvider;
import com.scalar.db.common.CommonDistributedStorageAdmin;
import com.scalar.db.config.DatabaseConfig;

public class JdbcProvider implements DistributedStorageProvider { // JDBC存储提供者，负责创建JDBC数据库的存储实例和管理员实例，实现DistributedStorageProvider接口以支持服务提供者机制
  @Override
  public String getName() { // 获取存储提供者的名称标识，用于在配置和日志中识别该存储类型
    return JdbcConfig.STORAGE_NAME; // 返回JDBC存储的固定名称常量，标识这是一个JDBC数据库存储
  }

  @Override
  public DistributedStorage createDistributedStorage(DatabaseConfig config) { // 根据提供的数据库配置创建分布式存储实例，用于执行CRUD操作
    return new JdbcDatabase(config); // 实例化JdbcDatabase对象，传入配置以初始化数据库连接和操作能力
  }

  @Override
  public DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config) { // 根据提供的数据库配置创建分布式存储管理员实例，用于执行schema管理操作
    return new CommonDistributedStorageAdmin(new JdbcAdmin(config), config); // 使用CommonDistributedStorageAdmin包装JdbcAdmin，提供通用的管理员功能接口，传入JdbcAdmin实例和配置
  }
}
