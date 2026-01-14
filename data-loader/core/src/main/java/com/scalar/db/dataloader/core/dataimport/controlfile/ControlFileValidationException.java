package com.scalar.db.dataloader.core.dataimport.controlfile;

/** Represents the control file */
public class ControlFileValidationException extends Exception { // 控制文件验证异常类，继承自Exception，用于在控制文件验证失败时抛出异常，属于scalardb数据加载器核心模块中的异常处理机制

  /**
   * Class constructor
   *
   * @param message error message
   */
  public ControlFileValidationException(String message) { // 构造函数，接收错误消息参数并调用父类Exception的构造函数初始化异常信息
    super(message); // 调用父类Exception的构造函数，传入错误消息字符串，用于初始化异常对象的详细信息
  }
}
