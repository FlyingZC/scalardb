package com.scalar.db.dataloader.cli.exception;

/** Exception thrown when there is an error validating a directory. */ // 当目录验证过程中出现错误时抛出此异常，用于标记目录相关的验证失败情况
public class DirectoryValidationException extends Exception { // 目录验证异常类，继承自Exception，专门用于处理目录验证过程中出现的错误

  public DirectoryValidationException(String message) { // 构造函数，接收错误消息参数并传递给父类Exception，用于创建带有指定错误消息的异常实例
    super(message); // 调用父类Exception的构造函数，传入错误消息以初始化异常对象
  }
} // 类定义结束
