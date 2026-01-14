package com.scalar.db.dataloader.core.exception;

/**
 * An exception that is thrown when an error occurs while trying to create a ScalarDB key from a
 * value.
 *
 * <p>This exception is typically used to indicate a problem with parsing or converting data into a
 * format that can be used to create a key in ScalarDB.
 */
public class KeyParsingException extends Exception { // KeyParsingException是ScalarDB数据加载器核心模块中的异常类，用于在尝试从值创建ScalarDB键时发生错误时抛出，继承自Exception，属于解析验证模块

  /**
   * Constructs a new {@code KeyParsingException} with the specified detail message.
   *
   * @param message the detail message explaining the cause of the exception
   */
  public KeyParsingException(String message) { // 构造函数，接收详细消息参数，用于创建包含错误描述的KeyParsingException实例，message参数说明异常的具体原因
    super(message); // 调用父类Exception的构造方法，将详细消息传递给父类，初始化异常对象的基本信息
  }

  /**
   * Constructs a new {@code KeyParsingException} with the specified detail message and cause.
   *
   * @param message the detail message explaining the cause of the exception
   * @param cause the cause of the exception (can be {@code null})
   */
  public KeyParsingException(String message, Throwable cause) { // 构造函数，接收详细消息和原因参数，用于创建包含错误描述和根本原因的KeyParsingException实例，message参数说明异常的具体原因，cause参数表示导致此异常的底层异常
    super(message, cause); // 调用父类Exception的构造方法，将详细消息和根本原因传递给父类，初始化异常对象的完整信息，便于异常链追踪
  }
}
