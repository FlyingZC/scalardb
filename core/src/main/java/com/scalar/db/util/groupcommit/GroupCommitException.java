package com.scalar.db.util.groupcommit; // 组提交工具包，提供批量提交的异常处理支持

/** An exception thrown in a group commit operation. */ // 组提交操作中抛出的异常，用于处理批量提交过程中出现的各种错误情况，继承自RuntimeException表示这是一个运行时异常
public class GroupCommitException extends RuntimeException { // 组提交异常类，定义了在group commit功能执行期间可能抛出的异常，用于标识与批量提交操作相关的错误
  public GroupCommitException(String message) { // 构造函数，使用指定的错误消息创建组提交异常实例
    super(message); // 调用父类RuntimeException的构造方法，传递错误消息参数
  } // 构造函数结束

  public GroupCommitException(String message, Throwable cause) { // 构造函数，使用指定的错误消息和根本原因创建组提交异常实例，用于包装底层异常
    super(message, cause); // 调用父类RuntimeException的构造方法，传递错误消息和根本原因参数
  } // 构造函数结束
} // 类定义结束
