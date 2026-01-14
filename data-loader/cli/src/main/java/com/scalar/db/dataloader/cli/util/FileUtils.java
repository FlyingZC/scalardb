package com.scalar.db.dataloader.cli.util; // 定义文件工具类的包路径，属于data-loader CLI工具模块的util子包

import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器核心错误类，用于构建错误消息
import java.nio.file.Path; // 导入Java NIO的Path接口，用于表示文件系统路径
import java.nio.file.Paths; // 导入Java NIO的Paths工具类，用于将路径字符串转换为Path对象
import org.apache.commons.lang3.StringUtils; // 导入Apache Commons Lang的StringUtils工具类，用于字符串操作

public class FileUtils { // 文件工具类，提供文件路径验证等基础文件操作功能，是data-loader CLI工具的核心工具类之一

  /**
   * Validates the provided file path. // 验证提供的文件路径是否有效，检查路径是否为空以及文件是否存在
   *
   * @param filePath the file path to validate // 参数：需要验证的文件路径字符串
   * @throws InvalidFilePathException if the file path is invalid // 异常：当文件路径无效时抛出无效文件路径异常
   */
  public static void validateFilePath(String filePath) throws InvalidFilePathException { // 静态方法：验证文件路径，接收文件路径字符串参数，可能抛出无效文件路径异常
    if (StringUtils.isBlank(filePath)) { // 检查文件路径字符串是否为空或仅包含空白字符，这是路径验证的第一步
      throw new IllegalArgumentException(DataLoaderError.FILE_PATH_IS_BLANK.buildMessage()); // 如果路径为空，抛出非法参数异常，错误消息由DataLoaderError枚举构建
    } // if语句结束，完成空路径检查
    Path pathToCheck = Paths.get(filePath); // 将文件路径字符串转换为Path对象，用于后续的文件存在性检查

    if (!pathToCheck.toFile().exists()) { // 检查路径对应的文件是否实际存在于文件系统中，使用toFile()转换为File对象后调用exists()方法
      throw new InvalidFilePathException(DataLoaderError.FILE_NOT_FOUND.buildMessage(pathToCheck)); // 如果文件不存在，抛出无效文件路径异常，错误消息包含具体的文件路径信息
    } // if语句结束，完成文件存在性检查
  } // 方法结束，完成文件路径验证逻辑
} // 类定义结束，FileUtils工具类提供基础的文件路径验证功能
