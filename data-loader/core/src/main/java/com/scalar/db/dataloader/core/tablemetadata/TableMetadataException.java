package com.scalar.db.dataloader.core.tablemetadata;

/** A custom exception that encapsulates errors thrown by the TableMetaDataService */
public class TableMetadataException extends Exception { // 自定义异常类，用于封装TableMetaDataService抛出的错误，继承自Exception，属于数据加载器核心模块的表元数据服务异常处理机制

  /**
   * Class constructor
   *
   * @param message error message
   * @param cause reason for exception
   */
  public TableMetadataException(String message, Throwable cause) { // 构造函数，接收错误消息和异常原因，用于创建包含详细错误信息和根本原因的异常实例
    super(message, cause); // 调用父类Exception的构造函数，传递错误消息和异常原因，完成异常对象的初始化
  }

  /**
   * Class constructor
   *
   * @param message error message
   */
  public TableMetadataException(String message) { // 构造函数，仅接收错误消息，用于创建包含错误信息的异常实例，不包含根本原因
    super(message); // 调用父类Exception的构造函数，传递错误消息，完成异常对象的初始化
  }
}
