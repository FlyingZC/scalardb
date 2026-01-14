package com.scalar.db.storage.objectstorage; // 定义包名，表示该接口属于对象存储模块

import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口，用于创建分布式存储实例
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口，用于创建分布式存储管理实例
import com.scalar.db.api.DistributedStorageProvider; // 导入分布式存储提供者接口，本接口继承自该接口
import com.scalar.db.common.CommonDistributedStorageAdmin; // 导入通用分布式存储管理类，用于包装具体的管理实现
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于提供配置信息

public interface ObjectStorageProvider extends DistributedStorageProvider { // 定义对象存储提供者接口，继承自分布式存储提供者接口，用于创建对象存储相关的实例

  @Override
  default DistributedStorage createDistributedStorage(DatabaseConfig config) { // 重写创建分布式存储的方法，使用默认实现
    return new ObjectStorage(config); // 创建并返回一个新的 ObjectStorage 实例，传入配置对象
  }

  @Override
  default DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config) { // 重写创建分布式存储管理的方法，使用默认实现
    return new CommonDistributedStorageAdmin(new ObjectStorageAdmin(config), config); // 创建并返回一个 CommonDistributedStorageAdmin 实例，内部包装 ObjectStorageAdmin 实例，同时传入配置对象
  }
}
