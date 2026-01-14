package com.scalar.db.storage.objectstorage.cloudstorage; // 云存储配置类的包声明，属于对象存储模块的云存储子包

import static com.scalar.db.config.ConfigUtils.getInt; // 静态导入配置工具类中的整数获取方法

import com.google.auth.Credentials; // 导入Google认证凭据接口，用于云存储的身份验证
import com.google.auth.oauth2.ServiceAccountCredentials; // 导入Google服务账号凭据类，用于从JSON密钥创建认证凭据
import com.scalar.db.common.CoreError; // 导入ScalarDB核心错误枚举，定义各种错误类型的错误消息
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置基类，提供配置属性的访问方法
import com.scalar.db.storage.objectstorage.ObjectStorageConfig; // 导入对象存储配置接口，定义对象存储的通用配置方法
import java.io.ByteArrayInputStream; // 导入字节数组输入流类，用于将字符串转换为输入流
import java.io.IOException; // 导入IO异常类，处理输入输出操作中的异常
import java.nio.charset.StandardCharsets; // 导入标准字符集类，指定UTF-8编码
import java.util.Optional; // 导入Optional类，用于包装可能为空的值
import org.slf4j.Logger; // 导入SLF4J日志接口，提供日志记录功能
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建Logger实例

public class CloudStorageConfig implements ObjectStorageConfig { // 云存储配置类，实现对象存储配置接口，负责管理云存储的配置参数
  public static final String STORAGE_NAME = "cloud-storage"; // 定义存储类型名称常量，标识这是云存储实现
  public static final String PREFIX = DatabaseConfig.PREFIX + STORAGE_NAME + "."; // 定义配置属性前缀常量，用于构建云存储特定的配置属性名

  public static final String PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES = // 定义并行上传块大小配置属性名常量，用于控制大文件上传时的分块大小
      PREFIX + "parallel_upload_block_size_in_bytes";

  private static final Logger logger = LoggerFactory.getLogger(CloudStorageConfig.class); // 创建日志记录器实例，用于记录配置相关的警告和错误信息
  private final String password; // 存储服务账号密钥的JSON字符串，用于Google Cloud身份验证
  private final String bucket; // 存储云存储桶的名称，作为数据存储的容器
  private final String metadataNamespace; // 存储元数据命名空间名称，用于存储ScalarDB的元数据表
  private final String projectId; // 存储Google Cloud项目ID，用于标识云资源所属的项目
  private final Integer parallelUploadBlockSizeInBytes; // 存储并行上传时的块大小（字节），用于优化大文件上传性能

  public CloudStorageConfig(DatabaseConfig databaseConfig) { // 构造函数，接收数据库配置对象并初始化云存储配置
    String storage = databaseConfig.getStorage(); // 从数据库配置中获取存储类型名称
    if (!storage.equals(STORAGE_NAME)) { // 验证存储类型是否为云存储
      throw new IllegalArgumentException( // 如果不是云存储，抛出非法参数异常
          DatabaseConfig.STORAGE + " should be '" + STORAGE_NAME + "'"); // 提示用户storage配置应该设置为cloud-storage
    }
    if (databaseConfig.getContactPoints().isEmpty()) { // 检查是否配置了连接点（云存储桶名称）
      throw new IllegalArgumentException("Contact points are not specified."); // 如果没有配置连接点，抛出非法参数异常
    }
    bucket = databaseConfig.getContactPoints().get(0); // 从连接点列表中获取第一个元素作为云存储桶名称
    projectId = databaseConfig.getUsername().orElse(null); // 从配置中获取用户名作为项目ID，如果不存在则设为null
    password = databaseConfig.getPassword().orElse(null); // 从配置中获取密码作为服务账号密钥，如果不存在则设为null
    metadataNamespace = databaseConfig.getSystemNamespaceName(); // 从配置中获取系统命名空间名称作为元数据命名空间

    if (databaseConfig.getScanFetchSize() != DatabaseConfig.DEFAULT_SCAN_FETCH_SIZE) { // 检查是否配置了扫描获取大小
      logger.warn( // 如果配置了非默认的扫描获取大小，记录警告日志
          "The configuration property \"" // 警告消息开始，提示配置属性不适用
              + DatabaseConfig.SCAN_FETCH_SIZE // 拼接扫描获取大小的配置属性名
              + "\" is not applicable to Cloud Storage and will be ignored."); // 提示该属性对云存储不适用将被忽略
    }

    parallelUploadBlockSizeInBytes = // 从配置属性中获取并行上传块大小，如果未配置则为null
        getInt(databaseConfig.getProperties(), PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, null); // 使用配置工具类获取整数类型的配置值
  }

  @Override
  public String getStorageName() { // 获取存储类型名称的方法，实现ObjectStorageConfig接口
    return STORAGE_NAME; // 返回云存储的存储类型名称常量
  }

  @Override
  public String getPassword() { // 获取密码（服务账号密钥）的方法，实现ObjectStorageConfig接口
    return password; // 返回存储的服务账号密钥JSON字符串
  }

  @Override
  public String getBucket() { // 获取云存储桶名称的方法，实现ObjectStorageConfig接口
    return bucket; // 返回存储的云存储桶名称
  }

  @Override
  public String getMetadataNamespace() { // 获取元数据命名空间名称的方法，实现ObjectStorageConfig接口
    return metadataNamespace; // 返回存储的元数据命名空间名称
  }

  public String getProjectId() { // 获取Google Cloud项目ID的方法
    return projectId; // 返回存储的项目ID
  }

  public Credentials getCredentials() { // 获取Google Cloud认证凭据的方法，用于云存储API的身份验证
    String serviceAccountJson = getPassword(); // 获取服务账号密钥的JSON字符串
    if (serviceAccountJson == null) { // 检查服务账号密钥是否存在
      throw new IllegalArgumentException( // 如果不存在，抛出非法参数异常
          CoreError.OBJECT_STORAGE_CLOUD_STORAGE_SERVICE_ACCOUNT_KEY_NOT_FOUND.buildMessage()); // 使用核心错误枚举构建错误消息
    }
    try (ByteArrayInputStream keyStream = // 尝试将服务账号JSON字符串转换为字节输入流
        new ByteArrayInputStream(serviceAccountJson.getBytes(StandardCharsets.UTF_8))) { // 使用UTF-8编码将字符串转换为字节数组并创建输入流
      return ServiceAccountCredentials.fromStream(keyStream); // 从输入流中解析并创建服务账号凭据对象
    } catch (IOException e) { // 捕获IO异常，处理凭据加载失败的情况
      throw new IllegalArgumentException( // 如果加载失败，抛出非法参数异常
          CoreError.OBJECT_STORAGE_CLOUD_STORAGE_SERVICE_ACCOUNT_KEY_LOAD_FAILED.buildMessage()); // 使用核心错误枚举构建加载失败的错误消息
    }
  }

  public Optional<Integer> getParallelUploadBlockSizeInBytes() { // 获取并行上传块大小的方法，返回Optional包装的值
    return Optional.ofNullable(parallelUploadBlockSizeInBytes); // 将可能为null的块大小包装为Optional对象返回
  }
}
