package com.scalar.db.exception.transaction;

/**
 * An exception thrown when committing a transaction fails due to transient faults (e.g., a conflict
 * error). You can retry the transaction from the beginning.
 */
public class CommitConflictException extends CommitException { // 提交冲突异常类，继承自CommitException，表示在事务提交过程中因瞬态故障（如冲突错误）导致的失败，允许从开始重试事务

  public CommitConflictException(String message, String transactionId) { // 构造函数，接收异常消息和事务ID作为参数，创建提交冲突异常实例
    super(message, transactionId); // 调用父类CommitException的构造函数，传递消息和事务ID
  }

  public CommitConflictException(String message, Throwable cause, String transactionId) { // 构造函数，接收异常消息、根本原因和事务ID作为参数，创建提交冲突异常实例
    super(message, cause, transactionId); // 调用父类CommitException的构造函数，传递消息、根本原因和事务ID
  }
}
