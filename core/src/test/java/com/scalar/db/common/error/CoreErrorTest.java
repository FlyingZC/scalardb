package com.scalar.db.common.error;

import com.scalar.db.api.Put;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.Key;
import java.util.Arrays;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class CoreErrorTest { // CoreError类的单元测试类，用于验证CoreError枚举的错误码构建和错误消息生成功能

  @Test
  public void checkDuplicateErrorCode() { // 测试方法：检查CoreError枚举中是否存在重复的错误码
    Assertions.assertThat(Arrays.stream(CoreError.values()).map(CoreError::buildCode)) // 获取所有CoreError枚举值，提取每个枚举的错误码，转换为流
        .doesNotHaveDuplicates(); // 断言：验证流中的错误码没有重复项，确保每个错误码唯一
  }

  @Test
  public void buildCode_ShouldBuildCorrectCode() { // 测试方法：验证buildCode方法能够正确构建错误码
    // Arrange
    CoreError error = CoreError.OPERATION_CHECK_ERROR_INDEX_ONLY_SINGLE_COLUMN_INDEX_SUPPORTED; // 准备测试数据：获取一个特定的CoreError枚举实例，表示仅支持单列索引的操作检查错误

    // Act
    String code = error.buildCode(); // 执行测试操作：调用buildCode方法构建错误码字符串

    // Assert
    Assertions.assertThat(code).isEqualTo("DB-CORE-10000"); // 断言：验证生成的错误码为"DB-CORE-10000"，符合预期格式
  }

  @Test
  public void buildMessage_ShouldBuildCorrectMessage() { // 测试方法：验证buildMessage方法能够正确构建包含错误码和操作详情的错误消息
    // Arrange
    CoreError error = CoreError.OPERATION_CHECK_ERROR_INDEX_ONLY_SINGLE_COLUMN_INDEX_SUPPORTED; // 准备测试数据：获取一个特定的CoreError枚举实例
    Put put = // 准备测试数据：构建一个Put操作对象，包含命名空间、表名、分区键和列值，用于模拟实际的操作场景
        Put.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofInt("id", 0))
            .intValue("col", 0)
            .build();

    // Act
    String message = error.buildMessage(put); // 执行测试操作：调用buildMessage方法，传入Put对象，构建完整的错误消息

    // Assert
    Assertions.assertThat(message) // 断言：验证生成的错误消息格式正确
        .isEqualTo("DB-CORE-10000: Only a single-column index is supported. Operation: " + put); // 期望错误消息包含错误码、错误描述和操作对象信息
  }
}
