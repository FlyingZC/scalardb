package com.scalar.db.storage.cosmos; // Cosmos存储提供者所在的包路径，专门用于Azure Cosmos DB的适配实现

import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口，定义了基本的CRUD操作规范
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口，用于表和命名空间的管理操作
import com.scalar.db.api.DistributedStorageProvider; // 导入分布式存储提供者接口，用于创建存储和管理实例的工厂接口
import com.scalar.db.common.CommonDistributedStorageAdmin; // 导入通用分布式存储管理实现，提供跨存储的通用管理功能封装
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，包含连接参数和存储配置信息

public class CosmosProvider implements DistributedStorageProvider { // Cosmos存储提供者实现类，负责创建Cosmos存储和管理实例，实现DistributedStorageProvider接口以支持SPI机制
  @Override // 重写接口方法，获取存储提供者的名称标识
  public String getName() { // 获取存储提供者的名称，用于标识当前使用的是Cosmos DB存储
    return CosmosConfig.STORAGE_NAME; // 返回Cosmos配置中定义的存储名称常量，通常为"cosmos"
  } // getName方法结束

  @Override // 重写接口方法，根据配置创建分布式存储实例
  public DistributedStorage createDistributedStorage(DatabaseConfig config) { // 创建并返回Cosmos分布式存储实例，用于执行数据读写操作
    return new Cosmos(config); // 实例化Cosmos类并传入配置对象，返回配置好的Cosmos存储实例
  } // createDistributedStorage方法结束

  @Override // 重写接口方法，根据配置创建分布式存储管理实例
  public DistributedStorageAdmin createDistributedStorageAdmin(DatabaseConfig config) { // 创建并返回Cosmos分布式存储管理实例，用于执行表和命名空间的管理操作
    return new CommonDistributedStorageAdmin(new CosmosAdmin(config), config); // 使用通用存储管理包装CosmosAdmin实例，提供统一的管理接口，传入原始CosmosAdmin和配置对象
  } // createDistributedStorageAdmin方法结束
} // CosmosProvider类结束
