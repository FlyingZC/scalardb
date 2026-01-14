package com.scalar.db.storage.objectstorage;

public class ConflictOccurredException extends ObjectStorageWrapperException { // ObjectStorage存储包装器的冲突异常类，用于表示在ObjectStorage操作过程中发生的冲突情况，继承自ObjectStorageWrapperException以保持异常层次结构的一致性

  public ConflictOccurredException(String message, Throwable cause) { // 构造函数，用于创建冲突异常实例，接收错误消息和原始异常作为参数
    super(message, cause); // 调用父类ObjectStorageWrapperException的构造函数，传递消息和原因异常以初始化异常链
  }
}
