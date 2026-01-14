package com.scalar.db.exception.transaction;

/**
 * An exception thrown when a transaction you are trying to resume is not found or
 * beginning/starting/joining a transaction fails due to transient faults. You can retry the
 * transaction from the beginning. // 这是一个异常类，当尝试恢复的事务未找到时抛出，或由于瞬态故障导致开始/启动/加入事务失败时抛出，可以从头开始重试事务
 */
public class TransactionNotFoundException extends TransactionException { // 事务未找到异常类，继承自TransactionException，用于表示在scalardb分布式事务管理中事务对象不存在或无法恢复的错误情况

  public TransactionNotFoundException(String message, String transactionId) { // 构造函数，接收错误消息和事务ID作为参数，用于创建异常实例
    super(message, transactionId); // 调用父类TransactionException的构造函数，传递错误消息和事务ID，初始化异常的基本信息
  }

  public TransactionNotFoundException(String message, Throwable cause, String transactionId) { // 构造函数，接收错误消息、异常原因和事务ID作为参数，用于创建包含异常链的异常实例
    super(message, cause, transactionId); // 调用父类TransactionException的构造函数，传递错误消息、异常原因和事务ID，初始化异常的基本信息和异常链
  }
}
