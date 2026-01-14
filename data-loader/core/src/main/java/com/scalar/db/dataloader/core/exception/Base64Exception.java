package com.scalar.db.dataloader.core.exception;

/** Exception thrown when an error occurs while trying to encode or decode base64 values. */ // 当尝试对base64值进行编码或解码时发生错误抛出的异常，属于data-loader模块的异常处理机制，用于封装base64编解码过程中的错误信息
public class Base64Exception extends Exception { // Base64异常类，继承自Java标准Exception类，专门用于处理Base64编解码过程中的异常情况，提供统一的错误信息传递机制

  /**
   * Class constructor
   *
   * @param message Exception message
   */ // 类构造函数，用于创建Base64Exception异常实例，接收异常消息参数
  public Base64Exception(String message) { // 构造函数，初始化Base64Exception实例，message参数用于描述具体的异常信息，帮助定位base64编解码失败的原因
    super(message); // 调用父类Exception的构造函数，将异常消息传递给父类，确保异常信息能够正确记录和传播
  } // 构造函数结束
} // 类定义结束
