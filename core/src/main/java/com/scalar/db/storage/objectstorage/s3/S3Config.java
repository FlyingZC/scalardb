package com.scalar.db.storage.objectstorage.s3; // S3存储实现的配置类包路径

import static com.scalar.db.config.ConfigUtils.getInt; // 导入获取整型配置的工具方法
import static com.scalar.db.config.ConfigUtils.getLong; // 导入获取长整型配置的工具方法

import com.google.common.base.Splitter; // 导入Google Guava的字符串分割工具
import com.scalar.db.common.CoreError; // 导入ScalarDB核心错误定义
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置基类
import com.scalar.db.storage.objectstorage.ObjectStorageConfig; // 导入对象存储配置接口
import java.util.List; // 导入Java集合List接口
import java.util.Optional; // 导入Java Optional容器类
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类

public class S3Config implements ObjectStorageConfig { // S3配置类，实现对象存储配置接口，负责解析和管理S3相关的所有配置参数
  public static final String STORAGE_NAME = "s3"; // 存储类型名称常量，标识为S3存储
  public static final String PREFIX = DatabaseConfig.PREFIX + STORAGE_NAME + "."; // S3配置项前缀，用于构建完整的配置键名

  public static final String PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES = // 并行上传时每个分块的大小（字节）配置键名
      PREFIX + "parallel_upload_block_size_in_bytes";
  public static final String PARALLEL_UPLOAD_MAX_PARALLELISM = // 并行上传的最大并发数配置键名
      PREFIX + "parallel_upload_max_parallelism";
  public static final String PARALLEL_UPLOAD_THRESHOLD_IN_BYTES = // 触发并行上传的文件大小阈值（字节）配置键名
      PREFIX + "parallel_upload_threshold_in_bytes";
  public static final String REQUEST_TIMEOUT_IN_SECONDS = PREFIX + "request_timeout_in_seconds"; // S3请求超时时间（秒）配置键名

  private static final Logger logger = LoggerFactory.getLogger(S3Config.class); // 日志记录器，用于输出配置相关的警告和信息
  private final String username; // S3访问用户名（可选），用于AWS凭证认证
  private final String password; // S3访问密码（可选），用于AWS凭证认证
  private final String bucket; // S3存储桶名称，用于存储对象数据
  private final String metadataNamespace; // 元数据命名空间，用于存储表元数据信息
  private final String region; // AWS区域，指定S3服务所在的地理区域

  private final Long parallelUploadBlockSizeInBytes; // 并行上传分块大小（字节），用于大文件分片上传
  private final Integer parallelUploadMaxParallelism; // 并行上传最大并发数，控制同时上传的分片数量
  private final Long parallelUploadThresholdInBytes; // 并行上传阈值（字节），超过此大小的文件将启用并行上传
  private final Integer requestTimeoutInSeconds; // 请求超时时间（秒），控制S3 API调用的超时

  public S3Config(DatabaseConfig databaseConfig) { // 构造函数，从DatabaseConfig中解析和初始化所有S3配置参数
    String storage = databaseConfig.getStorage(); // 获取配置的存储类型名称
    if (!storage.equals(STORAGE_NAME)) { // 验证存储类型是否为S3
      throw new IllegalArgumentException( // 如果不是S3则抛出非法参数异常
          DatabaseConfig.STORAGE + " should be '" + STORAGE_NAME + "'");
    }
    if (databaseConfig.getContactPoints().isEmpty()) { // 检查连接点配置是否为空
      throw new IllegalArgumentException(CoreError.INVALID_CONTACT_POINTS.buildMessage()); // 如果为空则抛出异常，提示连接点无效
    }
    String contactPoints = databaseConfig.getContactPoints().get(0); // 获取第一个连接点（格式应为：REGION/BUCKET_NAME）
    List<String> contactPointsParts = Splitter.on('/').splitToList(contactPoints); // 使用斜杠分割连接点字符串
    if (contactPointsParts.size() == 2 // 验证分割后的部分数量是否为2
        && !contactPointsParts.get(0).isEmpty() // 验证区域部分不为空
        && !contactPointsParts.get(1).isEmpty()) { // 验证桶名部分不为空
      region = contactPointsParts.get(0); // 提取并设置AWS区域
      bucket = contactPointsParts.get(1); // 提取并设置S3存储桶名称
    } else { // 如果格式不符合要求
      throw new IllegalArgumentException( // 抛出非法参数异常
          "Invalid contact points format. Expected: S3_REGION/BUCKET_NAME");
    }
    username = databaseConfig.getUsername().orElse(null); // 获取用户名，如果不存在则设为null
    password = databaseConfig.getPassword().orElse(null); // 获取密码，如果不存在则设为null
    metadataNamespace = databaseConfig.getSystemNamespaceName(); // 获取系统命名空间名称，用于存储元数据

    if (databaseConfig.getScanFetchSize() != DatabaseConfig.DEFAULT_SCAN_FETCH_SIZE) { // 检查是否配置了非默认的扫描获取大小
      logger.warn( // 输出警告日志
          "The configuration property \"" // 警告该配置项不适用于S3
              + DatabaseConfig.SCAN_FETCH_SIZE
              + "\" is not applicable to S3 and will be ignored.");
    }

    parallelUploadBlockSizeInBytes = // 从配置中获取并行上传分块大小，如果未配置则为null
        getLong(databaseConfig.getProperties(), PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, null);
    parallelUploadMaxParallelism = // 从配置中获取并行上传最大并发数，如果未配置则为null
        getInt(databaseConfig.getProperties(), PARALLEL_UPLOAD_MAX_PARALLELISM, null);
    parallelUploadThresholdInBytes = // 从配置中获取并行上传阈值，如果未配置则为null
        getLong(databaseConfig.getProperties(), PARALLEL_UPLOAD_THRESHOLD_IN_BYTES, null);
    requestTimeoutInSeconds = // 从配置中获取请求超时时间，如果未配置则为null
        getInt(databaseConfig.getProperties(), REQUEST_TIMEOUT_IN_SECONDS, null);
  }

  @Override // 重写接口方法
  public String getStorageName() { // 获取存储类型名称
    return STORAGE_NAME; // 返回"s3"字符串
  }

  @Override // 重写接口方法
  public String getPassword() { // 获取访问密码
    return password; // 返回配置的密码或null
  }

  @Override // 重写接口方法
  public String getBucket() { // 获取S3存储桶名称
    return bucket; // 返回配置的存储桶名称
  }

  @Override // 重写接口方法
  public String getMetadataNamespace() { // 获取元数据命名空间
    return metadataNamespace; // 返回系统命名空间名称
  }

  public String getRegion() { // 获取AWS区域
    return region; // 返回配置的区域名称
  }

  public String getUsername() { // 获取访问用户名
    return username; // 返回配置的用户名或null
  }

  public Optional<Long> getParallelUploadBlockSizeInBytes() { // 获取并行上传分块大小（可选）
    return Optional.ofNullable(parallelUploadBlockSizeInBytes); // 返回Optional包装的值，可能为空
  }

  public Optional<Integer> getParallelUploadMaxParallelism() { // 获取并行上传最大并发数（可选）
    return Optional.ofNullable(parallelUploadMaxParallelism); // 返回Optional包装的值，可能为空
  }

  public Optional<Long> getParallelUploadThresholdInBytes() { // 获取并行上传阈值（可选）
    return Optional.ofNullable(parallelUploadThresholdInBytes); // 返回Optional包装的值，可能为空
  }

  public Optional<Integer> getRequestTimeoutInSeconds() { // 获取请求超时时间（可选）
    return Optional.ofNullable(requestTimeoutInSeconds); // 返回Optional包装的值，可能为空
  }
}
