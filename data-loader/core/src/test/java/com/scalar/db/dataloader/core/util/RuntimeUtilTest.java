package com.scalar.db.dataloader.core.util;

import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import com.scalar.db.dataloader.core.DataLoaderError;
import org.junit.jupiter.api.Test;

/** RuntimeUtils unit tests */
class RuntimeUtilTest { // RuntimeUtil工具类的单元测试类，用于验证运行时工具方法的正确性

  @Test
  void checkNotNull_HasNullValues_ShouldThrowException() { // 测试方法：当checkNotNull方法接收到null参数时应该抛出异常
    assertThatThrownBy(() -> RuntimeUtil.checkNotNull(null, null)) // 验证调用RuntimeUtil.checkNotNull方法并传入null参数时是否会抛出异常
        .isExactlyInstanceOf(NullPointerException.class) // 断言抛出的异常类型严格为NullPointerException
        .hasMessage(DataLoaderError.ERROR_METHOD_NULL_ARGUMENT.buildMessage()); // 断言异常消息为DataLoaderError中定义的方法参数为null的错误消息
  }

  @Test
  void checkNotNull_HasNoNullValues_ShouldNotThrowException() { // 测试方法：当checkNotNull方法接收到非null参数时应该正常执行不抛出异常
    String string = "1"; // 创建一个非null的字符串测试数据
    Object object = new Object(); // 创建一个非null的对象测试数据
    RuntimeUtil.checkNotNull(string, object); // 调用RuntimeUtil.checkNotNull方法传入非null参数，验证方法正常执行不抛出异常
  }
}