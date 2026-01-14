package com.scalar.db.exception.transaction;

/**
 * An exception thrown when a transaction CRUD operation fails due to transient faults (e.g., a
 * conflict error). You can retry the transaction from the beginning.
 */
public class CrudConflictException extends CrudException { // 表示事务CRUD操作因瞬时故障（如冲突错误）而失败时抛出的异常，属于事务异常模块，继承自CrudException，用于处理并发冲突场景

  public CrudConflictException(String message, String transactionId) { // 构造函数，接收异常消息和事务ID，用于创建只有消息和事务ID的冲突异常实例
    super(message, transactionId); // 调用父类CrudException的构造函数，传递消息和事务ID参数
  }

  public CrudConflictException(String message, Throwable cause, String transactionId) { // 构造函数，接收异常消息、异常原因和事务ID，用于创建包含完整错误信息的冲突异常实例
    super(message, cause, transactionId); // 调用父类CrudException的构造函数，传递消息、原因和事务ID参数
  }
}
