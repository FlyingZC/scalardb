package com.scalar.db.exception.transaction;

import javax.annotation.Nullable;

/**
 * An exception thrown when rolling back a transaction fails due to transient or nontransient
 * faults. // 当事务回滚因瞬时故障或非瞬时故障失败时抛出的异常
 */
public class RollbackException extends TransactionException { // 回滚异常类，继承自事务异常基类，用于表示事务回滚操作失败的情况

  public RollbackException(String message, String transactionId) { // 构造函数：使用错误消息和事务ID创建回滚异常
    super(message, transactionId); // 调用父类TransactionException的构造函数，传入错误消息和事务ID
  }

  public RollbackException(String message, Throwable cause, String transactionId) { // 构造函数：使用错误消息、异常原因和事务ID创建回滚异常
    super(message, cause, transactionId); // 调用父类TransactionException的构造函数，传入错误消息、异常原因和事务ID
  }

  public RollbackException(
      String message, @Nullable String transactionId, boolean authenticationError) { // 构造函数：使用错误消息、可为空的事务ID和认证错误标志创建回滚异常
    super(message, transactionId, authenticationError, false, false, null); // 调用父类TransactionException的构造函数，传入错误消息、事务ID、认证错误标志，并将其他标志设为false
  }

  public RollbackException(
      String message,
      Throwable cause,
      @Nullable String transactionId,
      boolean authenticationError) { // 构造函数：使用错误消息、异常原因、可为空的事务ID和认证错误标志创建回滚异常
    super(message, cause, transactionId, authenticationError, false, false, null); // 调用父类TransactionException的构造函数，传入错误消息、异常原因、事务ID、认证错误标志，并将其他标志设为false
  }
}
