package com.scalar.db.storage.cassandra;

import com.scalar.db.exception.storage.ExecutionException;

public class ReadRepairableExecutionException extends ExecutionException { // Cassandra存储特有的可读修复执行异常类，继承自ExecutionException，用于标识可通过读修复机制恢复的执行错误

  public ReadRepairableExecutionException(String message) { // 构造函数：仅包含错误消息的异常，用于创建不需要链式异常原因的实例
    super(message); // 调用父类ExecutionException的构造函数，设置错误消息
  }

  public ReadRepairableExecutionException(String message, Throwable cause) { // 构造函数：包含错误消息和异常原因的异常，用于创建需要保留原始异常堆栈的实例
    super(message, cause); // 调用父类ExecutionException的构造函数，设置错误消息和底层异常原因
  }
}
