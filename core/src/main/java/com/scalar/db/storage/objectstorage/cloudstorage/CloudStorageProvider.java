package com.scalar.db.storage.objectstorage.cloudstorage;

import com.scalar.db.storage.objectstorage.ObjectStorageProvider;

public class CloudStorageProvider implements ObjectStorageProvider { // 云存储提供者实现类，实现 ObjectStorageProvider 接口，用于标识和提供云存储服务的名称

  @Override
  public String getName() { // 获取云存储提供者的名称标识符，用于在系统中唯一标识云存储类型
    return CloudStorageConfig.STORAGE_NAME; // 返回 CloudStorageConfig 中定义的存储名称常量，标识这是云存储类型
  }
}
