package com.scalar.db.dataloader.cli.util;

public class InvalidFilePathException extends Exception { // 文件路径无效异常类，用于在ScalarDB数据加载CLI工具中标记文件路径验证失败的情况，继承自标准Exception以支持异常链传播

  public InvalidFilePathException(String message) { // 构造函数，接收错误消息字符串，用于创建仅包含错误描述的异常实例，适用于简单的文件路径验证失败场景
    super(message); // 调用父类Exception的构造函数，将错误消息传递给异常对象，以便在异常处理时获取详细的错误信息
  }

  public InvalidFilePathException(String message, Throwable cause) { // 构造函数，接收错误消息字符串和原因异常对象，用于创建包含错误描述和底层原因的异常实例，适用于需要保留原始异常堆栈的场景
    super(message, cause); // 调用父类Exception的构造函数，将错误消息和原因异常传递给异常对象，支持异常链机制以便追溯根本原因
  }
}
