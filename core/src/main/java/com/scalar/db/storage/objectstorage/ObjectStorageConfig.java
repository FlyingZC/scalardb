package com.scalar.db.storage.objectstorage;

public interface ObjectStorageConfig { // 对象存储配置接口，定义了对象存储连接和操作所需的核心配置参数，用于提供存储名称、认证密码、存储桶名称和元数据命名空间等关键信息

  /**
   * Returns the storage name.
   *
   * @return the storage name
   */
  String getStorageName(); // 获取存储名称，用于标识对象存储服务的名称，例如 S3、Azure Blob Storage 等

  /**
   * Returns the password for authentication.
   *
   * @return the password
   */
  String getPassword(); // 获取认证密码，用于访问对象存储服务的身份验证凭证

  /**
   * Returns the bucket name.
   *
   * @return the bucket name
   */
  String getBucket(); // 获取存储桶名称，对象存储中的容器名称，用于组织和管理存储的数据对象

  /**
   * Returns the metadata namespace.
   *
   * @return the metadata namespace
   */
  String getMetadataNamespace(); // 获取元数据命名空间，用于存储和管理表元数据的命名空间，实现元数据与实际数据的分离存储
}
