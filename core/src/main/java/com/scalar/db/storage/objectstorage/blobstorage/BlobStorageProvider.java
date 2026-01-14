package com.scalar.db.storage.objectstorage.blobstorage; // Blob存储提供者所在的包路径

import com.scalar.db.storage.objectstorage.ObjectStorageProvider; // 导入对象存储提供者接口

public class BlobStorageProvider implements ObjectStorageProvider { // Blob存储提供者实现类，实现ObjectStorageProvider接口，用于提供基于Blob的存储服务

  @Override // 重写接口方法，提供存储名称
  public String getName() { // 获取存储提供者的名称，返回存储类型标识符
    return BlobStorageConfig.STORAGE_NAME; // 返回Blob存储配置中定义的存储名称常量
  }
} // 类定义结束
