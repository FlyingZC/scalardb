package com.scalar.db.exception.transaction;

import javax.annotation.Nullable;

/**
 * An exception thrown when preparing a transaction fails due to transient or nontransient faults.
 * You can try retrying the transaction from the beginning, but the transaction may still fail if
 * the cause is nontransient.
 */
public class PreparationException extends TransactionException { // 准备阶段异常类，用于表示事务准备阶段失败的异常，继承自TransactionException，是ScalarDB分布式事务框架中两阶段提交协议准备阶段的核心异常类型

  public PreparationException(String message, String transactionId) { // 构造函数，仅使用错误消息和事务ID创建准备异常，用于简单的错误场景，message参数包含错误描述信息，transactionId参数标识失败的事务ID
    super(message, transactionId); // 调用父类TransactionException的构造函数，传递错误消息和事务ID，初始化异常的基本信息
  }

  public PreparationException(String message, Throwable cause, String transactionId) { // 构造函数，使用错误消息、根本原因和事务ID创建准备异常，用于需要保留异常链的场景，cause参数表示导致此异常的底层异常对象
    super(message, cause, transactionId); // 调用父类TransactionException的构造函数，传递错误消息、根本原因和事务ID，保留完整的异常调用栈信息
  }

  public PreparationException(
      String message, @Nullable String transactionId, boolean authenticationError) { // 构造函数，使用错误消息、可为空的事务ID和认证错误标志创建准备异常，authenticationError参数标识是否为认证相关错误，transactionId可为null表示事务尚未分配ID
    super(message, transactionId, authenticationError, false, false, null); // 调用父类TransactionException的构造函数，传递错误消息、事务ID、认证错误标志，并设置其他标志为默认值（非重试、非不可重试、无额外错误信息）
  }

  public PreparationException(
      String message,
      Throwable cause,
      @Nullable String transactionId,
      boolean authenticationError) { // 构造函数，使用错误消息、根本原因、可为空的事务ID和认证错误标志创建准备异常，这是最完整的构造函数，适用于需要完整异常信息和认证状态判断的场景
    super(message, cause, transactionId, authenticationError, false, false, null); // 调用父类TransactionException的构造函数，传递所有参数，包括错误消息、根本原因、事务ID、认证错误标志，并设置其他标志为默认值，确保异常信息完整
  }
}
