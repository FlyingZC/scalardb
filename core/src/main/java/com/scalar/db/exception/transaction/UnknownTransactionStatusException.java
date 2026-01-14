package com.scalar.db.exception.transaction;

import java.util.Optional;

/** An exception thrown when the transaction status of the committing transaction is unknown. */ // 定义一个异常类，当正在提交的事务的事务状态未知时抛出该异常，继承自 TransactionException 基类
public class UnknownTransactionStatusException extends TransactionException { // 异常类声明，表示事务状态未知异常，用于处理分布式事务中无法确定事务最终状态的情况

  public UnknownTransactionStatusException(String message, String transactionId) { // 构造函数，接收错误消息和事务ID作为参数，用于创建包含指定消息和事务ID的异常实例
    super(message, transactionId); // 调用父类 TransactionException 的构造函数，传递消息和事务ID以初始化异常对象
  } // 构造函数结束

  public UnknownTransactionStatusException(String message, Throwable cause, String transactionId) { // 重载构造函数，接收错误消息、异常原因和事务ID作为参数，用于创建包含指定消息、原因和事务ID的异常实例
    super(message, cause, transactionId); // 调用父类 TransactionException 的构造函数，传递消息、异常原因和事务ID以初始化异常对象
  } // 构造函数结束

  /**
   * @return the transaction ID associated with the transaction whose status is unknown
   * @deprecated As of release 3.9.0. Will be removed in release 5.0.0
   */ // 方法文档注释，说明返回值是状态未知的事务关联的事务ID，并标记为已废弃，将在5.0.0版本中移除
  @Deprecated // 标记该方法为已废弃，建议使用 getTransactionId() 方法替代
  @SuppressWarnings("InlineMeSuggester") // 抑制编译器关于内联建议的警告，表示不希望被建议内联该方法
  public Optional<String> getUnknownTransactionId() { // 获取状态未知的事务ID的方法，返回 Optional 包装的字符串，可能为空
    return getTransactionId(); // 直接调用父类的 getTransactionId() 方法返回事务ID
  } // 方法结束
} // 类定义结束
