package com.scalar.db.dataloader.core.dataimport.dao;

/** A custom DAO exception that encapsulates errors thrown by ScalarDB operations */ // 自定义 DAO 异常类，用于封装 ScalarDB 操作抛出的错误
public class ScalarDbDaoException extends Exception { // 继承自 Exception，作为数据访问层（DAO）操作的异常基类，用于统一处理 ScalarDB 相关的错误

  /**
   * Class constructor
   *
   * @param message error message
   * @param cause reason for exception
   */
  public ScalarDbDaoException(String message, Throwable cause) { // 构造函数，接收错误消息和原始异常原因，用于创建 DAO 异常实例
    super(message, cause); // 调用父类 Exception 的构造函数，传递错误消息和原始异常原因，保留完整的异常链
  }
}
