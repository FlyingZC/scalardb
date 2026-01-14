package com.scalar.db.schemaloader;

public class SchemaLoaderException extends Exception { // SchemaLoader模块的异常基类，用于封装SchemaLoader在加载、解析或验证数据库Schema时发生的所有异常情况，继承自标准Exception类以支持异常链

  public SchemaLoaderException(String message) { // 构造函数，接收错误消息字符串，用于创建只包含错误描述信息的异常对象，适用于可预知的业务异常场景
    super(message); // 调用父类Exception的构造函数，将错误消息传递给父类保存，以便后续通过getMessage()方法获取
  }

  public SchemaLoaderException(String message, Throwable cause) { // 构造函数，接收错误消息字符串和原始异常对象，用于创建包含错误描述和异常链的异常对象，适用于需要保留底层异常堆栈信息的场景
    super(message, cause); // 调用父类Exception的构造函数，将错误消息和原始异常传递给父类，建立异常链关系以便追踪根本原因
  }
}
