package com.scalar.db.storage.objectstorage;

public class ObjectStorageWrapperResponse { // ObjectStorage包装器响应类，用于封装对象存储操作的响应数据，包含payload和version两个字段
  private final String payload; // 响应负载数据，存储实际的业务数据内容，使用final确保不可变性
  private final String version; // 版本号，用于标识数据的版本信息，支持并发控制和数据一致性校验，使用final确保不可变性

  public ObjectStorageWrapperResponse(String payload, String version) { // 构造函数，初始化响应对象，设置payload和version两个核心字段
    this.payload = payload; // 将传入的payload参数赋值给成员变量，存储响应负载数据
    this.version = version; // 将传入的version参数赋值给成员变量，存储版本信息
  }

  public String getPayload() { // 获取payload数据的getter方法，返回响应负载数据
    return payload; // 直接返回成员变量payload，提供对响应负载数据的只读访问
  }

  public String getVersion() { // 获取version数据的getter方法，返回版本号信息
    return version; // 直接返回成员变量version，提供对版本信息的只读访问
  }
}