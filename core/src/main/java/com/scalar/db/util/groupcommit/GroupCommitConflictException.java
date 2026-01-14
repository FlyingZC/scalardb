package com.scalar.db.util.groupcommit;

/**
 * An exception thrown when the current state of a target group or slot does not match the expected
 * state in a group commit operation.
 */
public class GroupCommitConflictException extends GroupCommitException { // 组提交冲突异常类，用于在组提交操作中，当目标组或槽的当前状态与预期状态不匹配时抛出异常，继承自GroupCommitException基类
  public GroupCommitConflictException(String message) { // 构造函数，接收错误消息参数，用于创建组提交冲突异常实例
    super(message); // 调用父类GroupCommitException的构造函数，传递错误消息以初始化异常对象
  }
}
