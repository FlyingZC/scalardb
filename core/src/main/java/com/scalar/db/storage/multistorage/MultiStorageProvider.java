package com.scalar.db.storage.multistorage; // 多存储实现的包声明，用于支持将多个存储实例组合在一起

import com.scalar.db.api.DistributedStorage; // 导入ScalarDB的分布式存储接口，定义了基本的存储操作
import com.scalar.db.api.DistributedStorageAdmin; // 导入ScalarDB的分布式存储管理器接口，用于管理存储schema（命名空间、表等）
import com.scalar.db.api.DistributedStorageProvider; // 导入ScalarDB的分布式存储提供者接口，用于创建存储和管理器实例
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类，包含存储实例的配置信息

public class MultiStorageProvider implements DistributedStorageProvider { // 多存储提供者类，实现DistributedStorageProvider接口，负责创建多存储和管理器实例
  @Override // 重写接口方法，获取存储名称
  public String getName() { // 返回该存储提供者的名称标识
    return MultiStorageConfig.STORAGE_NAME; // 返回MultiStorageConfig中定义的存储名称常量"multi-storage"
  }

  @Override // 重写接口方法，创建分布式存储实例
  public DistributedStorage createDistributedStorage(DatabaseConfig config) { // 根据数据库配置创建多存储实例
    return new MultiStorage(config); // 创建并返回MultiStorage实例，该实例会根据配置管理多个底层存储
  }

  @Override // 重写接口方法，创建分布式存储管理器实例
  public DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config) { // 根据数据库配置创建多存储管理器实例
    return new MultiStorageAdmin(config); // 创建并返回MultiStorageAdmin实例，该实例会根据配置管理多个底层存储管理器
  }
}
