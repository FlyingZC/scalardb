package com.scalar.db.exception.transaction;

import javax.annotation.Nullable;

/**
 * An exception thrown when validating a transaction fails due to transient or nontransient faults. // 当事务验证失败时抛出的异常，故障可能是暂时的也可能是永久性的
 * You can try retrying the transaction from the beginning, but the transaction may still fail if // 可以尝试从头开始重试事务，但如果原因是永久性的，事务可能仍然会失败
 * the cause is nontransient.
 */
public class ValidationException extends TransactionException { // 事务验证异常类，继承自事务异常基类，表示在验证阶段出现错误

  public ValidationException(String message, String transactionId) { // 构造函数：使用错误消息和事务ID创建验证异常
    super(message, transactionId); // 调用父类TransactionException的构造函数，传入消息和事务ID
  }

  public ValidationException(String message, Throwable cause, String transactionId) { // 构造函数：使用错误消息、原因异常和事务ID创建验证异常
    super(message, cause, transactionId); // 调用父类TransactionException的构造函数，传入消息、原因和事务ID
  }

  public ValidationException( // 构造函数：使用错误消息、事务ID和认证错误标志创建验证异常
      String message, @Nullable String transactionId, boolean authenticationError) { // 参数：错误消息，可为空的事务ID，是否为认证错误的标志
    super(message, transactionId, authenticationError, false, false, null); // 调用父类构造函数，设置认证错误标志，其他标志设为false
  }

  public ValidationException( // 构造函数：使用错误消息、原因异常、事务ID和认证错误标志创建验证异常
      String message, // 参数：错误消息
      Throwable cause, // 参数：导致异常的原因（另一个异常）
      @Nullable String transactionId, // 参数：可为空的事务ID
      boolean authenticationError) { // 参数：是否为认证错误的标志
    super(message, cause, transactionId, authenticationError, false, false, null); // 调用父类构造函数，设置认证错误标志，其他标志设为false
  }
}
