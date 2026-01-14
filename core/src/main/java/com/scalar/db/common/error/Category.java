package com.scalar.db.common.error;

import java.util.Objects;

public enum Category { // 错误分类枚举，用于标识ScalarDB框架中不同类型的错误类别，包括用户错误、并发错误、内部错误和未知事务状态错误
  USER_ERROR("1"), // 用户错误，表示客户端操作不当或违反业务规则导致的错误，使用ID "1"标识
  CONCURRENCY_ERROR("2"), // 并发错误，表示多事务并发执行时产生的冲突或竞争条件，使用ID "2"标识
  INTERNAL_ERROR("3"), // 内部错误，表示ScalarDB框架或底层存储系统内部的异常情况，使用ID "3"标识
  UNKNOWN_TRANSACTION_STATUS_ERROR("4"); // 未知事务状态错误，表示事务状态无法确定或获取失败，使用ID "4"标识

  private final String id; // 错误分类的唯一标识符，为单字符字符串，用于在错误码中标识错误类别

  Category(String id) { // 枚举构造函数，初始化错误分类的ID标识符
    Objects.requireNonNull(id, "The id must not be null."); // 验证id参数不为空，否则抛出NullPointerException
    if (id.length() != 1) { // 检查id长度是否为1，确保符合单字符标识符的要求
      throw new IllegalArgumentException("The length of the id must be 1"); // 如果id长度不为1，抛出IllegalArgumentException提示格式错误
    }
    this.id = id; // 将验证通过的id赋值给实例变量，完成初始化
  }

  public String getId() { // 获取错误分类的ID标识符方法，用于错误码构建和错误分类识别
    return id; // 返回该错误分类对应的单字符ID标识符
  }
}
