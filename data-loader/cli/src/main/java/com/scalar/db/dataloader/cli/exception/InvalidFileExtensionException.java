package com.scalar.db.dataloader.cli.exception;

/** An exception thrown when the file extension is invalid. */
public class InvalidFileExtensionException extends Exception { // 异常类：当文件扩展名无效时抛出的异常，属于ScalarDB数据加载器CLI工具的异常处理模块，用于标识文件格式验证失败

  public InvalidFileExtensionException(String message) { // 构造方法：接收错误消息参数，用于创建包含详细错误信息的异常实例
    super(message); // 调用父类Exception的构造方法，将错误消息传递给父类以初始化异常对象
  }
}
