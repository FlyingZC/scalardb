package com.scalar.db.storage.objectstorage.cloudstorage;

enum CloudStorageErrorCode { // 云存储错误码枚举，定义了ObjectStorage与云存储交互时可能遇到的错误类型，用于将云存储返回的HTTP状态码映射为可识别的错误类型
  NOT_FOUND(404), // 资源未找到错误，表示请求的存储对象不存在，对应HTTP 404状态码
  PRECONDITION_FAILED(412); // 前置条件失败错误，表示请求的元数据版本不匹配或条件不满足，对应HTTP 412状态码，用于实现乐观并发控制

  private final int code; // 存储HTTP状态码的整数值，用于与云存储服务返回的状态码进行比较和匹配

  CloudStorageErrorCode(int code) { // 构造函数，用于初始化错误码枚举实例，将HTTP状态码值赋给code成员变量
    this.code = code; // 将传入的HTTP状态码参数赋值给当前枚举实例的code成员变量
  }

  public int get() { // 获取当前错误码对应的HTTP状态码值，用于与云存储服务返回的实际状态码进行比较
    return this.code; // 返回当前枚举实例存储的HTTP状态码值
  }
}
