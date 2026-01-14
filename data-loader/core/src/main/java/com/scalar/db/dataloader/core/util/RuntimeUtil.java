package com.scalar.db.dataloader.core.util;

import com.scalar.db.dataloader.core.DataLoaderError;

/** Utils for runtime checks */ // 运行时检查工具类，提供参数校验等运行时辅助功能
public class RuntimeUtil { // 运行时工具类，封装数据加载器运行时的通用检查方法

  /**
   * Argument null check
   *
   * @param values List of arguments
   * @throws NullPointerException when one of the arguments is null
   */ // 参数非空检查方法，用于验证传入的参数是否为null
  public static void checkNotNull(Object... values) { // 静态方法：检查传入的可变参数列表中是否存在null值
    for (Object value : values) { // 遍历传入的所有参数值
      if (value == null) { // 判断当前参数值是否为null
        throw new NullPointerException(DataLoaderError.ERROR_METHOD_NULL_ARGUMENT.buildMessage()); // 如果发现null值，抛出空指针异常，异常信息使用DataLoaderError构建的标准化错误消息
      } // 结束if判断
    } // 结束for循环
  } // 结束方法定义
} // 结束类定义
