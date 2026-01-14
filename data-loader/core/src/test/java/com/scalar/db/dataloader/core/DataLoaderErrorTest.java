package com.scalar.db.dataloader.core;

import java.util.Arrays;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class DataLoaderErrorTest { // 数据加载器错误测试类，用于验证DataLoaderError枚举类的错误码配置是否正确

  @Test // JUnit测试注解，标记该方法为测试方法
  public void checkDuplicateErrorCode() { // 测试方法：检查DataLoaderError枚举中是否存在重复的错误码，确保每个错误类型都有唯一的错误码标识
    Assertions.assertThat(Arrays.stream(DataLoaderError.values()).map(DataLoaderError::buildCode)) // 使用断言库验证：获取DataLoaderError所有枚举值，转换为错误码流，检查是否存在重复项
        .doesNotHaveDuplicates(); // 断言错误码列表中没有重复项，确保错误码的唯一性
  }
}
