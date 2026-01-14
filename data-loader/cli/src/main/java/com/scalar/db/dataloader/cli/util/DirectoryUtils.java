package com.scalar.db.dataloader.cli.util;

import com.scalar.db.dataloader.cli.exception.DirectoryValidationException;
import com.scalar.db.dataloader.core.DataLoaderError;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.commons.lang3.StringUtils;

/** Utility class for validating and handling directories. */ // 工具类，用于验证和处理目录操作，在scalardb数据加载器CLI中负责目录的创建、验证和访问权限检查
public final class DirectoryUtils { // 目录工具类，提供静态方法来验证和创建目录，防止外部实例化

  private DirectoryUtils() { // 私有构造函数，防止实例化，确保该类只能作为工具类使用
    // restrict instantiation // 限制实例化，通过私有构造函数确保该类不会被实例化
  }

  /**
   * Validates the current working directory. Ensures that it is writable.
   *
   * @throws DirectoryValidationException if the current working directory is not writable
   */ // 验证当前工作目录，确保目录具有写权限，如果不可写则抛出异常
  public static void validateWorkingDirectory() throws DirectoryValidationException { // 验证当前工作目录是否可写，用于确保数据加载器有权限在当前目录下操作文件
    Path workingDirectoryPath = Paths.get(System.getProperty("user.dir")); // 获取当前工作目录的绝对路径，使用系统属性user.dir

    // Check if the current working directory is writable // 检查当前工作目录是否具有写权限
    if (!Files.isWritable(workingDirectoryPath)) { // 判断当前工作目录是否可写，如果不可写则抛出异常
      throw new DirectoryValidationException( // 抛出目录验证异常，提示用户当前目录不可写
          DataLoaderError.DIRECTORY_WRITE_ACCESS.buildMessage( // 构建错误消息，包含目录绝对路径
              workingDirectoryPath.toAbsolutePath())); // 获取工作目录的绝对路径并构建错误消息
    }
  }

  /**
   * Validates the provided directory path. Ensures that the directory exists and is writable. If
   * the directory doesn't exist, a creation attempt is made.
   *
   * @param directoryPath the directory path to validate
   * @throws DirectoryValidationException if the directory is not writable or cannot be created
   */ // 验证或创建目标目录，确保目录存在且可写，如果目录不存在则尝试创建
  public static void validateOrCreateTargetDirectory(String directoryPath) // 验证或创建目标目录，用于数据导入导出时的目录准备工作
      throws DirectoryValidationException { // 可能抛出目录验证异常，当目录不可写或创建失败时
    if (StringUtils.isBlank(directoryPath)) { // 检查目录路径是否为空或空白
      throw new IllegalArgumentException( // 如果目录路径为空，抛出非法参数异常
          DataLoaderError.MISSING_DIRECTORY_NOT_ALLOWED.buildMessage()); // 构建错误消息，提示不允许缺失目录
    }

    Path path = Paths.get(directoryPath); // 将字符串路径转换为Path对象，便于后续文件系统操作

    if (Files.exists(path)) { // 检查路径是否已存在
      if (!Files.isDirectory(path)) { // 如果路径存在但不是目录
        throw new DirectoryValidationException( // 抛出目录验证异常，提示路径不是目录
            DataLoaderError.PATH_IS_NOT_A_DIRECTORY.buildMessage(path)); // 构建错误消息，包含路径信息
      }
      if (!Files.isWritable(path)) { // 检查目录是否可写
        throw new DirectoryValidationException( // 如果目录不可写，抛出目录验证异常
            DataLoaderError.DIRECTORY_WRITE_ACCESS_NOT_ALLOWED.buildMessage(path.toAbsolutePath())); // 构建错误消息，包含目录绝对路径
      }

    } else { // 如果路径不存在
      // Create the directory if it doesn't exist // 如果目录不存在，则创建目录（包括所有不存在的父目录）
      try {
        Files.createDirectories(path); // 创建目录及其所有不存在的父目录，确保路径完整
      } catch (IOException e) { // 捕获IO异常，处理创建失败的情况
        throw new DirectoryValidationException( // 抛出目录验证异常，提示目录创建失败
            DataLoaderError.DIRECTORY_CREATE_FAILED.buildMessage( // 构建错误消息，包含目录路径和异常信息
                path.toAbsolutePath(), e.getMessage())); // 获取目录绝对路径和异常消息
      }
    }
  }

  /**
   * Returns the current working directory.
   *
   * @return the current working directory
   */ // 获取当前工作目录的绝对路径字符串，用于日志记录或用户提示
  public static String getCurrentWorkingDirectory() { // 获取当前工作目录的绝对路径，返回字符串形式便于显示和日志记录
    return Paths.get(System.getProperty("user.dir")).toAbsolutePath().toString(); // 获取当前工作目录并转换为绝对路径字符串
  }
}
