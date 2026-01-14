package com.scalar.db.exception.transaction;

/**
 * An exception thrown when validating a transaction fails due to transient faults (e.g., a conflict
 * error). You can retry the transaction from the beginning.
 */
public class ValidationConflictException extends ValidationException { // 验证冲突异常类，继承自ValidationException，用于表示事务验证阶段因瞬态故障（如冲突错误）而失败的情况，该异常允许事务重试，是ScalarDB事务管理中处理并发冲突的关键异常类型

  public ValidationConflictException(String message, String transactionId) { // 构造函数，用于创建验证冲突异常实例，接收错误消息和事务ID两个参数，message参数用于描述具体的冲突原因，transactionId参数用于标识发生冲突的事务，便于问题追踪和日志记录
    super(message, transactionId); // 调用父类ValidationException的构造函数，将错误消息和事务ID传递给父类进行初始化，确保异常信息能够正确传递和处理
  }

  public ValidationConflictException(String message, Throwable cause, String transactionId) { // 重载构造函数，用于创建包含原始异常原因的验证冲突异常实例，接收错误消息、原始异常对象和事务ID三个参数，cause参数用于保存导致验证冲突的根本异常，便于异常链追踪和问题根因分析
    super(message, cause, transactionId); // 调用父类ValidationException的构造函数，将错误消息、原始异常对象和事务ID传递给父类进行初始化，确保完整的异常链信息能够被保留
  }
}
