package com.scalar.db.storage.objectstorage.blobstorage;

import static com.scalar.db.config.ConfigUtils.getInt;
import static com.scalar.db.config.ConfigUtils.getLong;

import com.scalar.db.common.CoreError;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.objectstorage.ObjectStorageConfig;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BlobStorageConfig implements ObjectStorageConfig { // Blob存储配置类，用于解析和管理Blob存储相关的配置参数，实现了ObjectStorageConfig接口
  public static final String STORAGE_NAME = "blob-storage"; // 存储类型名称常量，标识当前使用的存储为blob-storage
  public static final String PREFIX = DatabaseConfig.PREFIX + STORAGE_NAME + "."; // 配置属性前缀，用于构建所有Blob存储相关配置项的键名前缀

  public static final String PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES = // 并行上传时每个数据块的大小（字节）配置项键名
      PREFIX + "parallel_upload_block_size_in_bytes";
  public static final String PARALLEL_UPLOAD_MAX_PARALLELISM = // 并行上传的最大并发数配置项键名
      PREFIX + "parallel_upload_max_parallelism";
  public static final String PARALLEL_UPLOAD_THRESHOLD_IN_BYTES = // 触发并行上传的文件大小阈值（字节）配置项键名
      PREFIX + "parallel_upload_threshold_in_bytes";
  public static final String REQUEST_TIMEOUT_IN_SECONDS = PREFIX + "request_timeout_in_seconds"; // 请求超时时间（秒）配置项键名

  private static final Logger logger = LoggerFactory.getLogger(BlobStorageConfig.class); // 日志记录器，用于记录配置相关的警告和错误信息
  private final String endpoint; // Blob存储服务的端点地址（URL），不包含容器名称
  private final String username; // 访问Blob存储服务的用户名，用于身份认证
  private final String password; // 访问Blob存储服务的密码，用于身份认证
  private final String bucket; // Blob存储容器/桶的名称，用于存储实际的数据对象
  private final String metadataNamespace; // 元数据命名空间，用于存储ScalarDB的系统元数据表

  private final Long parallelUploadBlockSizeInBytes; // 并行上传时每个数据块的大小（字节），用于大文件分块上传
  private final Integer parallelUploadMaxParallelism; // 并行上传的最大并发数，控制同时上传的块数
  private final Long parallelUploadThresholdInBytes; // 触发并行上传的文件大小阈值（字节），超过此大小才使用并行上传
  private final Integer requestTimeoutInSeconds; // 请求超时时间（秒），用于控制Blob存储操作的超时限制

  public BlobStorageConfig(DatabaseConfig databaseConfig) { // 构造函数，接收DatabaseConfig对象并解析Blob存储相关的配置参数
    String storage = databaseConfig.getStorage(); // 获取配置中指定的存储类型名称
    if (!storage.equals(STORAGE_NAME)) { // 验证存储类型是否为blob-storage，确保配置正确
      throw new IllegalArgumentException( // 如果存储类型不匹配，抛出非法参数异常
          DatabaseConfig.STORAGE + " should be '" + STORAGE_NAME + "'");
    }
    if (databaseConfig.getContactPoints().isEmpty()) { // 检查联系点（contact points）是否为空，这是必需的配置项
      throw new IllegalArgumentException(CoreError.INVALID_CONTACT_POINTS.buildMessage()); // 如果联系点为空，抛出异常提示配置无效
    }
    String fullEndpoint = databaseConfig.getContactPoints().get(0); // 获取第一个联系点，格式应为BLOB_URI/CONTAINER_NAME
    int lastSlashIndex = fullEndpoint.lastIndexOf('/'); // 查找最后一个斜杠的位置，用于分割端点和容器名称
    if (lastSlashIndex != -1 && lastSlashIndex < fullEndpoint.length() - 1) { // 验证斜杠位置有效且不是最后一个字符
      endpoint = fullEndpoint.substring(0, lastSlashIndex); // 提取斜杠之前的部分作为端点地址
      bucket = fullEndpoint.substring(lastSlashIndex + 1); // 提取斜杠之后的部分作为容器名称
    } else { // 如果格式不符合预期（没有斜杠或斜杠位置不正确）
      throw new IllegalArgumentException( // 抛出异常，提示联系点格式错误
          "Invalid contact points format. Expected: BLOB_URI/CONTAINER_NAME");
    }
    username = databaseConfig.getUsername().orElse(null); // 获取用户名，如果没有配置则为null
    password = databaseConfig.getPassword().orElse(null); // 获取密码，如果没有配置则为null
    metadataNamespace = databaseConfig.getSystemNamespaceName(); // 获取系统命名空间名称，用于存储元数据

    if (databaseConfig.getScanFetchSize() != DatabaseConfig.DEFAULT_SCAN_FETCH_SIZE) { // 检查是否配置了非默认的扫描获取大小
      logger.warn( // 如果配置了非默认值，记录警告日志，因为该配置对Blob存储不适用
          "The configuration property \""
              + DatabaseConfig.SCAN_FETCH_SIZE
              + "\" is not applicable to Blob Storage and will be ignored.");
    }

    parallelUploadBlockSizeInBytes = // 从配置中读取并行上传块大小，如果未配置则为null
        getLong(databaseConfig.getProperties(), PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, null);
    parallelUploadMaxParallelism = // 从配置中读取并行上传最大并发数，如果未配置则为null
        getInt(databaseConfig.getProperties(), PARALLEL_UPLOAD_MAX_PARALLELISM, null);
    parallelUploadThresholdInBytes = // 从配置中读取并行上传阈值，如果未配置则为null
        getLong(databaseConfig.getProperties(), PARALLEL_UPLOAD_THRESHOLD_IN_BYTES, null);
    requestTimeoutInSeconds = // 从配置中读取请求超时时间，如果未配置则为null
        getInt(databaseConfig.getProperties(), REQUEST_TIMEOUT_IN_SECONDS, null);
  }

  @Override
  public String getStorageName() { // 获取存储类型名称，实现ObjectStorageConfig接口方法
    return STORAGE_NAME; // 返回存储类型常量"blob-storage"
  }

  @Override
  public String getPassword() { // 获取密码，实现ObjectStorageConfig接口方法
    return password; // 返回配置的密码，可能为null
  }

  @Override
  public String getBucket() { // 获取容器名称，实现ObjectStorageConfig接口方法
    return bucket; // 返回从联系点中解析出的容器名称
  }

  @Override
  public String getMetadataNamespace() { // 获取元数据命名空间，实现ObjectStorageConfig接口方法
    return metadataNamespace; // 返回系统命名空间名称
  }

  public String getEndpoint() { // 获取端点地址
    return endpoint; // 返回Blob存储服务的端点URL
  }

  public String getUsername() { // 获取用户名
    return username; // 返回配置的用户名，可能为null
  }

  public Optional<Long> getParallelUploadBlockSizeInBytes() { // 获取并行上传块大小，返回Optional包装
    return Optional.ofNullable(parallelUploadBlockSizeInBytes); // 返回Optional包装的块大小，可能为空
  }

  public Optional<Integer> getParallelUploadMaxParallelism() { // 获取并行上传最大并发数，返回Optional包装
    return Optional.ofNullable(parallelUploadMaxParallelism); // 返回Optional包装的最大并发数，可能为空
  }

  public Optional<Long> getParallelUploadThresholdInBytes() { // 获取并行上传阈值，返回Optional包装
    return Optional.ofNullable(parallelUploadThresholdInBytes); // 返回Optional包装的阈值，可能为空
  }

  public Optional<Integer> getRequestTimeoutInSeconds() { // 获取请求超时时间，返回Optional包装
    return Optional.ofNullable(requestTimeoutInSeconds); // 返回Optional包装的超时时间，可能为空
  }
}