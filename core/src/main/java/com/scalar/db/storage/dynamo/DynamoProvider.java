package com.scalar.db.storage.dynamo;

import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedStorageProvider;
import com.scalar.db.common.CommonDistributedStorageAdmin;
import com.scalar.db.config.DatabaseConfig;

public class DynamoProvider implements DistributedStorageProvider { // DynamoDB存储提供者，实现了DistributedStorageProvider接口，负责创建DynamoDB存储实例和管理器实例
  @Override
  public String getName() { // 获取存储提供者的名称，用于标识当前提供者类型
    return DynamoConfig.STORAGE_NAME; // 返回DynamoDB存储的名称常量，用于在配置和运行时识别存储类型
  }

  @Override
  public DistributedStorage createDistributedStorage(DatabaseConfig config) { // 根据数据库配置创建DynamoDB分布式存储实例，该方法由框架在初始化存储时调用
    return new Dynamo(config); // 实例化Dynamo类并返回，该类封装了与Amazon DynamoDB交互的核心逻辑
  }

  @Override
  public DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config) { // 根据数据库配置创建DynamoDB分布式存储管理器实例，该管理器用于执行表和命名空间的创建、删除等管理操作
    return new CommonDistributedStorageAdmin(new DynamoAdmin(config), config); // 创建DynamoAdmin实例并用CommonDistributedStorageAdmin包装，CommonDistributedStorageAdmin提供了通用的管理功能增强
  }
}
