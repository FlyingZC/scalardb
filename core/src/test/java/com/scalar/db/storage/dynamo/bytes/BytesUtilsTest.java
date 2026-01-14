package com.scalar.db.storage.dynamo.bytes;

import java.nio.ByteBuffer;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class BytesUtilsTest { // BytesUtils工具类的单元测试类，用于测试字节序列的最近相邻字节计算功能

  @Test
  public void getClosestNextBytes_EmptyBytesGiven_ShouldReturnClosestNextBytesCorrectly() { // 测试方法：验证当给定空字节数组时，getClosestNextBytes方法能正确返回最近的下一个字节序列
    // Arrange
    ByteBuffer bytes = ByteBuffer.wrap(new byte[] {}); // 准备测试数据：创建一个空的ByteBuffer对象

    // Act
    Optional<ByteBuffer> actual = BytesUtils.getClosestNextBytes(bytes); // 执行测试：调用BytesUtils.getClosestNextBytes方法获取最近的下一个字节序列

    // Assert
    Assertions.assertThat(actual).isPresent(); // 验证结果：断言返回的Optional对象不为空，即存在有效的下一个字节序列
    Assertions.assertThat(actual.get()).isEqualTo(ByteBuffer.wrap(new byte[] {0})); // 验证结果：断言返回的字节序列等于包含一个0字节的ByteBuffer，即空字节的下一个字节是0x00
  }

  @Test
  public void getClosestNextBytes_All00sBytesGiven_ShouldReturnClosestNextBytesCorrectly() { // 测试方法：验证当给定全0字节数组时，getClosestNextBytes方法能正确返回最近的下一个字节序列
    // Arrange
    ByteBuffer bytes = ByteBuffer.wrap(new byte[] {0, 0, 0}); // 准备测试数据：创建一个包含三个0字节的ByteBuffer对象

    // Act
    Optional<ByteBuffer> actual = BytesUtils.getClosestNextBytes(bytes); // 执行测试：调用BytesUtils.getClosestNextBytes方法获取最近的下一个字节序列

    // Assert
    Assertions.assertThat(actual).isPresent(); // 验证结果：断言返回的Optional对象不为空，即存在有效的下一个字节序列
    Assertions.assertThat(actual.get()).isEqualTo(ByteBuffer.wrap(new byte[] {0, 0, 1})); // 验证结果：断言返回的字节序列等于[0, 0, 1]，即通过将最后一个字节从0递增到1得到
  }

  @Test
  public void
      getClosestNextBytes_BytesWithFFsBytesInTheTailGiven_ShouldReturnClosestNextBytesCorrectly() { // 测试方法：验证当给定尾部包含0xFF字节的数组时，getClosestNextBytes方法能正确处理进位并返回最近的下一个字节序列
    // Arrange
    ByteBuffer bytes = ByteBuffer.wrap(new byte[] {0, 0, (byte) 0xff}); // 准备测试数据：创建一个包含[0, 0, 0xFF]的ByteBuffer对象，最后一个字节是最大值

    // Act
    Optional<ByteBuffer> actual = BytesUtils.getClosestNextBytes(bytes); // 执行测试：调用BytesUtils.getClosestNextBytes方法获取最近的下一个字节序列

    // Assert
    Assertions.assertThat(actual).isPresent(); // 验证结果：断言返回的Optional对象不为空，即存在有效的下一个字节序列
    Assertions.assertThat(actual.get()).isEqualTo(ByteBuffer.wrap(new byte[] {0, 1})); // 验证结果：断言返回的字节序列等于[0, 1]，即通过进位操作将0xFF递增导致长度减少
  }

  @Test
  public void getClosestNextBytes_AllFFsBytesGiven_ShouldReturnEmpty() { // 测试方法：验证当给定全0xFF字节数组时，getClosestNextBytes方法应返回空Optional，因为无法再递增
    // Arrange
    ByteBuffer bytes = ByteBuffer.wrap(new byte[] {(byte) 0xff, (byte) 0xff, (byte) 0xff}); // 准备测试数据：创建一个包含三个0xFF字节的ByteBuffer对象，所有字节都是最大值

    // Act
    Optional<ByteBuffer> actual = BytesUtils.getClosestNextBytes(bytes); // 执行测试：调用BytesUtils.getClosestNextBytes方法获取最近的下一个字节序列

    // Assert
    Assertions.assertThat(actual).isNotPresent(); // 验证结果：断言返回的Optional对象为空，因为全0xFF无法递增
  }

  @Test
  public void getClosestPreviousBytes_EmptyBytesGiven_ShouldReturnEmpty() { // 测试方法：验证当给定空字节数组时，getClosestPreviousBytes方法应返回空Optional，因为无法再递减
    // Arrange
    ByteBuffer bytes = ByteBuffer.wrap(new byte[] {}); // 准备测试数据：创建一个空的ByteBuffer对象

    // Act
    Optional<ByteBuffer> actual = BytesUtils.getClosestPreviousBytes(bytes); // 执行测试：调用BytesUtils.getClosestPreviousBytes方法获取最近的上一个字节序列

    // Assert
    Assertions.assertThat(actual).isNotPresent(); // 验证结果：断言返回的Optional对象为空，因为空字节无法递减
  }

  @Test
  public void getClosestPreviousBytes_All00sBytesGiven_ShouldReturnClosestNextBytesCorrectly() { // 测试方法：验证当给定全0字节数组时，getClosestPreviousBytes方法能正确返回最近的上一个字节序列
    // Arrange
    ByteBuffer bytes = ByteBuffer.wrap(new byte[] {0, 0, 0}); // 准备测试数据：创建一个包含三个0字节的ByteBuffer对象

    // Act
    Optional<ByteBuffer> actual = BytesUtils.getClosestPreviousBytes(bytes); // 执行测试：调用BytesUtils.getClosestPreviousBytes方法获取最近的上一个字节序列

    // Assert
    Assertions.assertThat(actual).isPresent(); // 验证结果：断言返回的Optional对象不为空，即存在有效的上一个字节序列
    Assertions.assertThat(actual.get()).isEqualTo(ByteBuffer.wrap(new byte[] {0, 0})); // 验证结果：断言返回的字节序列等于[0, 0]，即通过移除最后一个字节得到
  }

  @Test
  public void
      getClosestPreviousBytes_BytesWithFFsBytesInTheTailGiven_ShouldReturnClosestNextBytesCorrectly() { // 测试方法：验证当给定尾部包含0xFF字节的数组时，getClosestPreviousBytes方法能正确返回最近的上一个字节序列
    // Arrange
    ByteBuffer bytes = ByteBuffer.wrap(new byte[] {0, 0, (byte) 0xff}); // 准备测试数据：创建一个包含[0, 0, 0xFF]的ByteBuffer对象

    // Act
    Optional<ByteBuffer> actual = BytesUtils.getClosestPreviousBytes(bytes); // 执行测试：调用BytesUtils.getClosestPreviousBytes方法获取最近的上一个字节序列

    // Assert
    Assertions.assertThat(actual).isPresent(); // 验证结果：断言返回的Optional对象不为空，即存在有效的上一个字节序列
    Assertions.assertThat(actual.get()).isEqualTo(ByteBuffer.wrap(new byte[] {0, 0, (byte) 0xfe})); // 验证结果：断言返回的字节序列等于[0, 0, 0xFE]，即通过将最后一个字节从0xFF递减到0xFE得到
  }
}
