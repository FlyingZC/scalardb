package com.scalar.db.dataloader.cli.util;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scalar.db.dataloader.core.DataLoaderError;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

public class FileUtilsTest { // 文件工具类测试类，用于测试FileUtils类中文件路径验证相关方法的正确性

  private static final String currentPath = Paths.get("").toAbsolutePath().toString(); // 获取当前工作目录的绝对路径字符串，作为测试用例中的有效文件路径

  @Test
  void validateFilePath_withValidFilePath_shouldNotThrowException() // 测试方法：验证当提供有效文件路径时，validateFilePath方法不应抛出异常
      throws InvalidFilePathException { // 声明该方法可能抛出InvalidFilePathException异常
    FileUtils.validateFilePath(currentPath); // 调用FileUtils的validateFilePath方法验证当前路径，预期不会抛出异常
  }

  @Test
  void validateFilePath_withInvalidFilePath_shouldThrowException() { // 测试方法：验证当提供无效文件路径时，validateFilePath方法应抛出InvalidFilePathException异常
    assertThatThrownBy(() -> FileUtils.validateFilePath(currentPath + "/demo")) // 使用AssertJ的断言工具，验证执行lambda表达式时会抛出异常，lambda中调用validateFilePath传入一个不存在的路径
        .isInstanceOf(InvalidFilePathException.class) // 断言抛出的异常类型为InvalidFilePathException
        .hasMessage(DataLoaderError.FILE_NOT_FOUND.buildMessage(currentPath + "/demo")); // 断言异常消息为指定的文件未找到错误信息
  }

  @Test
  void validateFilePath_withBlankFilePath_shouldThrowException() { // 测试方法：验证当提供空白文件路径时，validateFilePath方法应抛出IllegalArgumentException异常
    assertThatThrownBy(() -> FileUtils.validateFilePath("")) // 使用AssertJ的断言工具，验证执行lambda表达式时会抛出异常，lambda中调用validateFilePath传入空字符串
        .isInstanceOf(IllegalArgumentException.class) // 断言抛出的异常类型为IllegalArgumentException
        .hasMessage(DataLoaderError.FILE_PATH_IS_BLANK.buildMessage()); // 断言异常消息为指定的文件路径为空白错误信息
  }
}
