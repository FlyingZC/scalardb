package com.scalar.db.exception.transaction;

/** An exception thrown when a mutation fails because its condition is not satisfied. */
public class UnsatisfiedConditionException extends CrudException { // 表示条件未满足异常，是CrudException的子类，专门用于处理事务中条件操作（如PutIf、DeleteIf等）因条件不满足而导致的失败情况

  public UnsatisfiedConditionException(String message, String transactionId) { // 构造函数：创建条件未满足异常实例，接收错误消息和事务ID作为参数
    super(message, transactionId); // 调用父类CrudException的构造函数，传递错误消息和事务ID以初始化异常对象
  }

  public UnsatisfiedConditionException(String message, Throwable cause, String transactionId) { // 构造函数：创建条件未满足异常实例，接收错误消息、原始异常原因和事务ID作为参数
    super(message, cause, transactionId); // 调用父类CrudException的构造函数，传递错误消息、原始异常原因和事务ID以初始化异常对象，便于异常链追踪
  }
} // 类定义结束
