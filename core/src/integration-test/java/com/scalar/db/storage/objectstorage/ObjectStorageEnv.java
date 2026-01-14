package com.scalar.db.storage.objectstorage;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.objectstorage.blobstorage.BlobStorageConfig;
import com.scalar.db.storage.objectstorage.cloudstorage.CloudStorageConfig;
import com.scalar.db.storage.objectstorage.s3.S3Config;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class ObjectStorageEnv { // 对象存储环境配置类，用于集成测试环境中配置对象存储（如Blob Storage、Cloud Storage、S3）的连接参数和性能选项
  private static final String PROP_OBJECT_STORAGE_STORAGE = "scalardb.object_storage.storage"; // 系统属性键，用于指定对象存储类型（如blob、cloud、s3）
  private static final String PROP_OBJECT_STORAGE_ENDPOINT = "scalardb.object_storage.endpoint"; // 系统属性键，用于指定对象存储服务的端点地址
  private static final String PROP_OBJECT_STORAGE_USERNAME = "scalardb.object_storage.username"; // 系统属性键，用于指定对象存储服务的用户名或账户名
  private static final String PROP_OBJECT_STORAGE_PASSWORD = "scalardb.object_storage.password"; // 系统属性键，用于指定对象存储服务的密码或账户密钥

  private static final String DEFAULT_OBJECT_STORAGE_STORAGE = BlobStorageConfig.STORAGE_NAME; // 默认对象存储类型为Blob Storage
  private static final String DEFAULT_OBJECT_STORAGE_ENDPOINT =
      "http://localhost:10000/test/test-container"; // 默认对象存储端点地址，指向本地测试容器
  private static final String DEFAULT_OBJECT_STORAGE_USERNAME = "test"; // 默认用户名
  private static final String DEFAULT_OBJECT_STORAGE_PASSWORD = "test"; // 默认密码

  private ObjectStorageEnv() {} // 私有构造函数，防止实例化，该类仅作为工具类提供静态方法

  public static Properties getProperties(String testName) { // 根据测试名称获取对象存储配置属性，用于初始化DatabaseConfig
    String storage =
        System.getProperty(PROP_OBJECT_STORAGE_STORAGE, DEFAULT_OBJECT_STORAGE_STORAGE); // 从系统属性获取存储类型，若未设置则使用默认值Blob Storage
    String accountName =
        System.getProperty(PROP_OBJECT_STORAGE_USERNAME, DEFAULT_OBJECT_STORAGE_USERNAME); // 从系统属性获取账户名，若未设置则使用默认值test
    String accountKey =
        System.getProperty(PROP_OBJECT_STORAGE_PASSWORD, DEFAULT_OBJECT_STORAGE_PASSWORD); // 从系统属性获取账户密钥，若未设置则使用默认值test
    String endpoint =
        System.getProperty(PROP_OBJECT_STORAGE_ENDPOINT, DEFAULT_OBJECT_STORAGE_ENDPOINT); // 从系统属性获取端点地址，若未设置则使用默认值localhost:10000

    Properties properties = new Properties(); // 创建Properties对象用于存储配置项
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, endpoint); // 设置连接点地址为端点URL
    properties.setProperty(DatabaseConfig.USERNAME, accountName); // 设置用户名为账户名
    properties.setProperty(DatabaseConfig.PASSWORD, accountKey); // 设置密码为账户密钥
    properties.setProperty(DatabaseConfig.STORAGE, storage); // 设置存储类型
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, "true"); // 启用跨分区扫描时的过滤功能
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, "false"); // 禁用跨分区扫描时的排序功能

    // Add testName as a metadata namespace suffix
    properties.setProperty(
        DatabaseConfig.SYSTEM_NAMESPACE_NAME,
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 设置系统命名空间名称，在默认命名空间后追加测试名称后缀以避免测试间冲突

    return properties; // 返回配置好的Properties对象
  }

  public static Properties getPropertiesWithPerformanceOptions(String testName) { // 获取包含性能优化选项的配置属性，用于性能测试场景
    Properties properties = getProperties(testName); // 先获取基础配置属性

    // For Blob Storage
    properties.setProperty(BlobStorageConfig.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, "5242880"); // 5MB // 设置Blob Storage并行上传的块大小为5MB
    properties.setProperty(BlobStorageConfig.PARALLEL_UPLOAD_MAX_PARALLELISM, "4"); // 设置Blob Storage并行上传的最大并行度为4
    properties.setProperty(
        BlobStorageConfig.PARALLEL_UPLOAD_THRESHOLD_IN_BYTES, "10485760"); // 10MB // 设置Blob Storage启用并行上传的阈值为10MB
    properties.setProperty(BlobStorageConfig.REQUEST_TIMEOUT_IN_SECONDS, "30"); // 设置Blob Storage请求超时时间为30秒

    // For S3
    properties.setProperty(S3Config.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, "5242880"); // 5MB // 设置S3并行上传的块大小为5MB
    properties.setProperty(S3Config.PARALLEL_UPLOAD_MAX_PARALLELISM, "4"); // 设置S3并行上传的最大并行度为4
    properties.setProperty(S3Config.PARALLEL_UPLOAD_THRESHOLD_IN_BYTES, "10485760"); // 10MB // 设置S3启用并行上传的阈值为10MB
    properties.setProperty(S3Config.REQUEST_TIMEOUT_IN_SECONDS, "30"); // 设置S3请求超时时间为30秒

    return properties; // 返回包含性能优化选项的Properties对象
  }

  public static Map<String, String> getCreationOptions() { // 获取对象存储创建选项，返回空Map表示不使用额外创建选项
    return Collections.emptyMap(); // 返回不可变的空Map
  }

  public static boolean isBlobStorage() { // 判断当前配置是否为Blob Storage
    return System.getProperty(PROP_OBJECT_STORAGE_STORAGE, DEFAULT_OBJECT_STORAGE_STORAGE)
        .equals(BlobStorageConfig.STORAGE_NAME); // 比较存储类型是否等于Blob Storage的存储名称
  }

  public static boolean isCloudStorage() { // 判断当前配置是否为Cloud Storage
    return System.getProperty(PROP_OBJECT_STORAGE_STORAGE, DEFAULT_OBJECT_STORAGE_STORAGE)
        .equals(CloudStorageConfig.STORAGE_NAME); // 比较存储类型是否等于Cloud Storage的存储名称
  }

  public static boolean isS3() { // 判断当前配置是否为S3
    return System.getProperty(PROP_OBJECT_STORAGE_STORAGE, DEFAULT_OBJECT_STORAGE_STORAGE)
        .equals(S3Config.STORAGE_NAME); // 比较存储类型是否等于S3的存储名称
  }
}
