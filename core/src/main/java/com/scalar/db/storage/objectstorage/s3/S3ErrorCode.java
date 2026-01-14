package com.scalar.db.storage.objectstorage.s3;

enum S3ErrorCode { // 定义S3错误码枚举类，用于在ObjectStorage的S3后端中统一管理HTTP状态码对应的错误类型，提供类型安全的错误码映射
  NOT_FOUND(404), // 资源未找到错误码，对应HTTP 404状态码，表示请求的S3对象或存储桶不存在
  CONFLICT(409), // 冲突错误码，对应HTTP 409状态码，表示请求与当前资源状态冲突（如并发修改冲突）
  PRECONDITION_FAILED(412); // 前置条件失败错误码，对应HTTP 412状态码，表示请求未满足指定的前置条件（如条件性更新中的条件不满足）

  private final int code; // 存储HTTP状态码的成员变量，使用final修饰确保不可变，类型为int，用于记录每个错误码对应的HTTP状态码数值

  S3ErrorCode(int code) { // 枚举构造函数，接收HTTP状态码作为参数，用于初始化每个枚举常量的code字段
    this.code = code; // 将传入的HTTP状态码参数赋值给当前枚举实例的code成员变量
  }

  public int get() { // 获取当前错误码对应的HTTP状态码数值的公共方法，返回int类型的状态码
    return this.code; // 返回当前枚举实例存储的HTTP状态码值
  }
}
