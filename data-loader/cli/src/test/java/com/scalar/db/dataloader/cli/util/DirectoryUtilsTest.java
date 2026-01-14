package com.scalar.db.dataloader.cli.util;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.scalar.db.dataloader.cli.exception.DirectoryValidationException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** This class tests the DirectoryValidationUtil class. */ // 测试DirectoryUtils工具类的单元测试类，用于验证目录创建和验证功能的正确性
class DirectoryUtilsTest { // DirectoryUtils工具类的测试类，负责测试目录验证和创建的各种场景

  private static final Logger logger = LoggerFactory.getLogger(DirectoryUtilsTest.class); // 日志记录器，用于记录测试过程中的错误信息和调试信息

  @TempDir Path tempDir; // JUnit5提供的临时目录注解，自动创建并在测试后清理的临时目录路径

  @AfterEach // 在每个测试方法执行后运行的清理方法
  public void cleanup() throws IOException { // 清理测试过程中创建的临时文件和目录
    cleanUpTempDir(); // 调用内部清理方法删除临时目录下的所有内容
  }

  @Test // 标记这是一个测试方法
  void validateTargetDirectory_ValidDirectory_NoExceptionThrown() // 测试场景：验证已存在且有效的目录，预期不抛出异常
      throws DirectoryValidationException { // 可能抛出目录验证异常
    DirectoryUtils.validateOrCreateTargetDirectory(tempDir.toString()); // 验证临时目录是否有效，如果有效则不抛出异常
  }

  @Test // 标记这是一个测试方法
  void validateOrCreateTargetDirectory_DirectoryDoesNotExist_CreatesDirectory() // 测试场景：验证不存在的目录，预期会自动创建该目录
      throws DirectoryValidationException { // 可能抛出目录验证异常
    Path newDirectory = Paths.get(tempDir.toString(), "newDir"); // 在临时目录下构建一个新的子目录路径
    DirectoryUtils.validateOrCreateTargetDirectory(newDirectory.toString()); // 验证或创建该目录，如果不存在则创建
    assertTrue(Files.exists(newDirectory)); // 断言新目录已被成功创建并存在
  }

  @Test // 标记这是一个测试方法
  void validateOrCreateTargetDirectory_DirectoryNotWritable_ThrowsException() throws IOException { // 测试场景：验证只读目录，预期抛出目录验证异常
    Path readOnlyDirectory = Files.createDirectory(Paths.get(tempDir.toString(), "readOnlyDir")); // 创建一个只读目录
    readOnlyDirectory.toFile().setWritable(false); // 将目录设置为只读权限，模拟不可写的情况

    assertThrows( // 断言调用会抛出指定类型的异常
        DirectoryValidationException.class, // 预期抛出目录验证异常
        () -> { // 使用Lambda表达式执行可能抛出异常的代码块
          DirectoryUtils.validateOrCreateTargetDirectory(readOnlyDirectory.toString()); // 验证只读目录，预期因不可写而抛出异常
        });
  }

  @Test // 标记这是一个测试方法
  void validateTargetDirectory_NullDirectory_ThrowsException() { // 测试场景：传入null作为目录路径，预期抛出非法参数异常
    assertThrows( // 断言调用会抛出指定类型的异常
        IllegalArgumentException.class, // 预期抛出非法参数异常
        () -> { // 使用Lambda表达式执行可能抛出异常的代码块
          DirectoryUtils.validateOrCreateTargetDirectory(null); // 传入null值进行验证，预期抛出异常
        });
  }

  @Test // 标记这是一个测试方法
  void validateOrCreateTargetDirectory_EmptyDirectory_ThrowsException() { // 测试场景：传入空字符串作为目录路径，预期抛出非法参数异常
    assertThrows( // 断言调用会抛出指定类型的异常
        IllegalArgumentException.class, // 预期抛出非法参数异常
        () -> { // 使用Lambda表达式执行可能抛出异常的代码块
          DirectoryUtils.validateOrCreateTargetDirectory(""); // 传入空字符串进行验证，预期抛出异常
        });
  }

  private void cleanUpTempDir() throws IOException { // 私有方法：清理临时目录下的所有文件和子目录
    try (Stream<Path> paths = Files.list(tempDir)) { // 使用try-with-resources列出临时目录下的所有路径，确保资源自动关闭
      paths.forEach(this::deleteFile); // 遍历每个路径并调用删除方法
    }
  }

  private void deleteFile(Path file) { // 私有方法：删除指定的文件或目录
    try { // 尝试执行删除操作
      Files.deleteIfExists(file); // 如果文件存在则删除，不存在则忽略
    } catch (IOException e) { // 捕获删除过程中可能出现的IO异常
      logger.error("Failed to delete file: {}", file, e); // 记录删除失败的错误信息，包括文件路径和异常堆栈
    }
  }
}