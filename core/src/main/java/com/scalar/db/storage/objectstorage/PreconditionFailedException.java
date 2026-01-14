package com.scalar.db.storage.objectstorage;

public class PreconditionFailedException extends ObjectStorageWrapperException { // PreconditionFailedException是ObjectStorage模块的前置条件失败异常类，继承自ObjectStorageWrapperException，用于表示在对象存储操作中前置条件不满足的情况，例如插入时对象已存在、更新/删除时版本不匹配或对象不存在等乐观并发控制场景，确保数据的一致性和幂等性

  public PreconditionFailedException(String message, Throwable cause) { // 构造函数，接收异常消息和原始异常对象，用于包装底层异常并传递给上层调用者，message参数描述前置条件失败的具体信息，cause参数是导致此异常的原始 Throwable 对象
    super(message, cause); // 调用父类ObjectStorageWrapperException的构造函数，将异常消息和原始异常对象传递给父类进行初始化
  }

  public PreconditionFailedException(String message) { // 构造函数，仅接收异常消息，用于创建不包含原始异常的前置条件失败异常，message参数描述前置条件失败的具体信息
    super(message); // 调用父类ObjectStorageWrapperException的构造函数，将异常消息传递给父类进行初始化
  }
}
