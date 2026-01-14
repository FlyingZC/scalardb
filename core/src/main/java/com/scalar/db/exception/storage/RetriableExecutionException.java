package com.scalar.db.exception.storage;

public class RetriableExecutionException extends ExecutionException { // 可重试执行异常类，继承自ExecutionException，用于标记可通过重试恢复的存储执行错误，scalardb框架在遇到此异常时会自动进行重试操作以提高系统容错性和可用性

  public RetriableExecutionException(String message) { // 构造函数，使用错误消息创建可重试执行异常实例，message参数用于描述异常的具体错误信息
    super(message); // 调用父类ExecutionException的构造函数，传递错误消息以初始化异常对象
  }

  public RetriableExecutionException(String message, Throwable cause) { // 构造函数，使用错误消息和根本原因创建可重试执行异常实例，message参数描述错误信息，cause参数表示导致此异常的底层异常对象
    super(message, cause); // 调用父类ExecutionException的构造函数，传递错误消息和根本原因以初始化异常对象，便于异常链追踪和问题定位
  }
}
