package com.scalar.db.api;

import com.scalar.db.common.CoreError;

public enum TransactionState { // 事务状态枚举类，定义了分布式事务中事务可能存在的各种状态，用于在事务协调和恢复过程中标识事务的当前状态
  PREPARED(1), // 已准备状态，表示事务已完成准备阶段，等待提交或中止
  DELETED(2), // 已删除状态，表示事务记录已被标记为删除，用于清理过期事务
  COMMITTED(3), // 已提交状态，表示事务已成功提交完成
  ABORTED(4), // 已中止状态，表示事务被中止或回滚
  UNKNOWN(5); // 未知状态，表示无法确定事务的当前状态，通常出现在异常或数据损坏情况下

  private final int id; // 状态的唯一标识符，用于在持久化存储中序列化和反序列化事务状态，每个状态值都是唯一的整数

  TransactionState(final int id) { // 构造方法，初始化枚举实例并设置对应的状态ID值
    this.id = id; // 将传入的ID值赋给成员变量，建立枚举常量与数字ID的映射关系
  }

  public int get() { // 获取当前事务状态的数字ID值，用于序列化存储或与其他系统交互
    return id; // 返回该状态对应的唯一标识符整数
  }

  public static TransactionState getInstance(int id) { // 根据数字ID值获取对应的事务状态枚举实例，实现从持久化存储中反序列化事务状态
    for (TransactionState state : TransactionState.values()) { // 遍历所有事务状态枚举值，查找与给定ID匹配的状态
      if (state.get() == id) { // 比较当前状态的ID与目标ID是否相等
        return state; // 如果找到匹配的状态，直接返回该枚举实例
      }
    }
    throw new IllegalArgumentException( // 如果遍历完所有状态都没有找到匹配的ID，抛出非法参数异常
        CoreError.TRANSACTION_STATE_INSTANTIATION_ERROR_INVALID_ID.buildMessage(id)); // 使用核心错误工具构建详细的错误消息，说明ID无效
  }
}
