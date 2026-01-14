package com.scalar.db.exception.transaction;

/**
 * An exception thrown when preparing the transaction fails due to transient faults (e.g., a
 * conflict error). You can retry the transaction from the beginning.
 */
public class PreparationConflictException extends PreparationException { // 事务准备阶段冲突异常类，继承自PreparationException，用于表示事务准备阶段因瞬态故障（如冲突错误）导致的失败，属于Scalardb事务管理框架中的异常处理体系，支持事务重试机制

  public PreparationConflictException(String message, String transactionId) { // 构造函数，接收错误消息和事务ID参数，用于创建仅包含消息的事务准备冲突异常实例，message参数提供错误详情，transactionId参数标识发生冲突的事务
    super(message, transactionId); // 调用父类PreparationException的构造函数，将错误消息和事务ID传递给父类进行初始化，完成异常对象的基本属性设置
  }

  public PreparationConflictException(String message, Throwable cause, String transactionId) { // 构造函数，接收错误消息、异常原因和事务ID参数，用于创建包含原因异常的事务准备冲突异常实例，message参数提供错误详情，cause参数表示导致此异常的底层异常，transactionId参数标识发生冲突的事务
    super(message, cause, transactionId); // 调用父类PreparationException的构造函数，将错误消息、异常原因和事务ID传递给父类进行初始化，完成异常对象的完整属性设置，便于异常链追踪
  }
}
