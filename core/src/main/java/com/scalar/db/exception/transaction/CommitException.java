package com.scalar.db.exception.transaction;

import com.scalar.db.api.AuthAdmin;
import javax.annotation.Nullable;

/**
 * An exception thrown when committing a transaction fails due to transient or nontransient faults.
 * You can try retrying the transaction from the beginning, but the transaction may still fail if
 * the cause is nontransient.
 */
public class CommitException extends TransactionException { // 提交异常类，用于表示事务提交失败时的异常，可能是由于暂时性或非暂时性故障导致

  public CommitException(String message, String transactionId) { // 构造函数：仅包含错误消息和事务ID的提交异常
    super(message, transactionId); // 调用父类TransactionException的构造函数，传递消息和事务ID
  }

  public CommitException(String message, Throwable cause, String transactionId) { // 构造函数：包含错误消息、原因异常和事务ID的提交异常
    super(message, cause, transactionId); // 调用父类TransactionException的构造函数，传递消息、原因异常和事务ID
  }

  public CommitException(
      String message, @Nullable String transactionId, boolean authenticationError) { // 构造函数：包含错误消息、事务ID和认证错误的提交异常
    super(message, transactionId, authenticationError, false, false, null); // 调用父类构造函数，设置认证错误标志，其他标志设为默认值
  }

  public CommitException(
      String message,
      Throwable cause,
      @Nullable String transactionId,
      boolean authenticationError) { // 构造函数：包含错误消息、原因异常、事务ID和认证错误的提交异常
    super(message, cause, transactionId, authenticationError, false, false, null); // 调用父类构造函数，设置认证错误标志，其他标志设为默认值
  }

  public CommitException(
      String message,
      @Nullable String transactionId,
      boolean authenticationError,
      boolean authorizationError,
      @Nullable AuthAdmin.Privilege requiredPrivileges) { // 构造函数：包含错误消息、事务ID、认证错误、授权错误和所需权限的提交异常
    super(
        message, transactionId, authenticationError, authorizationError, false, requiredPrivileges); // 调用父类构造函数，设置认证和授权错误标志，传递所需权限信息
  }

  public CommitException(
      String message,
      Throwable cause,
      @Nullable String transactionId,
      boolean authenticationError,
      boolean authorizationError,
      @Nullable AuthAdmin.Privilege requiredPrivileges) { // 构造函数：包含所有参数的完整提交异常，包括错误消息、原因异常、事务ID、认证错误、授权错误和所需权限
    super(
        message,
        cause,
        transactionId,
        authenticationError,
        authorizationError,
        false,
        requiredPrivileges); // 调用父类构造函数，设置所有错误标志和所需权限信息
  }
}
