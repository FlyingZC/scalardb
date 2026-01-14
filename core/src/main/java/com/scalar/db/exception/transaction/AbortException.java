package com.scalar.db.exception.transaction;

import javax.annotation.Nullable;

/**
 * An exception thrown when aborting (rolling back) a transaction fails due to transient or
 * nontransient faults.
 */
public class AbortException extends TransactionException { // 事务中止异常类，用于表示在回滚事务时因临时或非临时故障而失败的异常情况，继承自 TransactionException 作为事务异常体系的一部分

  public AbortException(String message, String transactionId) { // 构造函数，接收错误消息和事务ID，创建一个简单的中止异常实例
    super(message, transactionId); // 调用父类 TransactionException 的构造函数，传递错误消息和事务ID
  }

  public AbortException(String message, Throwable cause, String transactionId) { // 构造函数，接收错误消息、异常原因和事务ID，用于创建包含底层异常链的中止异常
    super(message, cause, transactionId); // 调用父类 TransactionException 的构造函数，传递错误消息、异常原因和事务ID
  }

  public AbortException( // 构造函数，接收错误消息、可能为空的事务ID和认证错误标志，用于处理认证相关的中止异常
      String message, @Nullable String transactionId, boolean authenticationError) { // 参数说明：message-错误描述信息，transactionId-事务标识符（可能为null），authenticationError-是否为认证错误
    super(message, transactionId, authenticationError, false, false, null); // 调用父类构造函数，传递消息、事务ID、认证错误标志，其余参数设为默认值（非不可重试、非未知、无命名空间）
  }

  public AbortException( // 构造函数，接收错误消息、异常原因、可能为空的事务ID和认证错误标志，用于创建包含底层异常链的认证相关中止异常
      String message, // 错误描述信息
      Throwable cause, // 底层异常原因，用于构建异常链
      @Nullable String transactionId, // 事务标识符，可能为null
      boolean authenticationError) { // 认证错误标志，标识是否因认证问题导致事务中止
    super(message, cause, transactionId, authenticationError, false, false, null); // 调用父类构造函数，传递所有参数，其余参数设为默认值（非不可重试、非未知、无命名空间）
  }
}
