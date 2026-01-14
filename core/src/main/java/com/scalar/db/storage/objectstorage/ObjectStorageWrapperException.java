package com.scalar.db.storage.objectstorage;

public class ObjectStorageWrapperException extends Exception { // ObjectStorageWrapperException是ObjectStorage模块的包装异常类，继承自Exception，用于封装ObjectStorage操作过程中发生的异常，提供统一的异常处理机制

  public ObjectStorageWrapperException(String message, Throwable cause) { // 构造函数，接收异常消息和原始异常对象，用于包装底层异常并传递给上层调用者，message参数描述异常的具体信息，cause参数是导致此异常的原始 Throwable 对象
    super(message, cause); // 调用父类Exception的构造函数，将异常消息和原始异常对象传递给父类进行初始化
  }

  public ObjectStorageWrapperException(String message) { // 构造函数，仅接收异常消息，用于创建不包含原始异常的包装异常，message参数描述异常的具体信息
    super(message); // 调用父类Exception的构造函数，将异常消息传递给父类进行初始化
  }
}
