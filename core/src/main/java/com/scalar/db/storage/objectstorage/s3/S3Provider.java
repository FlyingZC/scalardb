package com.scalar.db.storage.objectstorage.s3;

import com.scalar.db.storage.objectstorage.ObjectStorageProvider;

public class S3Provider implements ObjectStorageProvider { // S3存储提供者实现类，负责提供S3存储服务的名称标识，作为ObjectStorageProvider接口的具体实现，用于在scalardb框架中标识使用Amazon S3作为底层对象存储

  @Override
  public String getName() { // 获取存储提供者的名称标识，用于在配置和运行时识别当前使用的是S3存储实现
    return S3Config.STORAGE_NAME; // 返回S3Config中定义的存储名称常量，该常量标识了S3存储类型
  }
}
