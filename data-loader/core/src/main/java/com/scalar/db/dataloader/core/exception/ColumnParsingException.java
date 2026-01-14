package com.scalar.db.dataloader.core.exception; // 定义异常类所在的包路径，属于数据加载器核心模块的异常处理包

/**
 * An exception that is thrown when an error occurs while trying to create a ScalarDB column from a
 * value. // 当尝试从值创建ScalarDB列时发生错误而抛出的异常
 *
 * <p>This exception is typically used to indicate a problem with parsing or converting data into a
 * format that can be used to create a column in ScalarDB. // 此异常通常用于指示在解析或将数据转换为可用于在ScalarDB中创建列的格式时出现问题
 */
public class ColumnParsingException extends Exception { // 定义列解析异常类，继承自Java标准异常类Exception，专门用于处理ScalarDB数据加载过程中的列解析错误

  /**
   * Constructs a new {@code ColumnParsingException} with the specified detail message. // 构造一个新的ColumnParsingException，包含指定的详细信息
   *
   * @param message the detail message explaining the cause of the exception // 解释异常原因的详细信息
   */
  public ColumnParsingException(String message) { // 构造函数，接收一个字符串类型的错误消息参数
    super(message); // 调用父类Exception的构造函数，传入错误消息
  } // 构造函数结束

  /**
   * Constructs a new {@code ColumnParsingException} with the specified detail message and cause. // 构造一个新的ColumnParsingException，包含指定的详细信息和根本原因
   *
   * @param message the detail message explaining the cause of the exception // 解释异常原因的详细信息
   * @param cause the cause of the exception (can be {@code null}) // 异常的根本原因（可以为null）
   */
  public ColumnParsingException(String message, Throwable cause) { // 构造函数，接收错误消息和异常原因两个参数
    super(message, cause); // 调用父类Exception的构造函数，传入错误消息和异常原因
  } // 构造函数结束
} // 类定义结束