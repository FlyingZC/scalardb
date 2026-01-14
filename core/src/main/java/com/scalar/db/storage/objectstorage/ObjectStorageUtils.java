package com.scalar.db.storage.objectstorage;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.objectstorage.blobstorage.BlobStorageConfig;
import com.scalar.db.storage.objectstorage.cloudstorage.CloudStorageConfig;
import com.scalar.db.storage.objectstorage.s3.S3Config;
import java.util.Objects;

public class ObjectStorageUtils { // 对象存储工具类，提供对象存储相关的通用工具方法，用于构建和解析对象键、获取对象存储配置等
  public static final char OBJECT_KEY_DELIMITER = '/'; // 对象键的分隔符，用于在对象存储中构建层级结构的键，例如 namespace/table/partition
  public static final char CONCATENATED_KEY_DELIMITER = '!'; // 拼接键的分隔符，用于将多个键值拼接成一个字符串，例如在记录键中使用

  public static String getObjectKey(String namespace, String table, String partition) { // 构建包含命名空间、表名和分区的完整对象键，用于在对象存储中定位特定分区的数据
    return String.join(String.valueOf(OBJECT_KEY_DELIMITER), namespace, table, partition); // 使用分隔符将命名空间、表名和分区拼接成完整的对象键字符串
  }

  public static String getObjectKey(String namespace, String table) { // 构建包含命名空间和表名的对象键，用于在对象存储中定位表级别的数据（如表元数据）
    return String.join(String.valueOf(OBJECT_KEY_DELIMITER), namespace, table); // 使用分隔符将命名空间和表名拼接成对象键字符串
  }

  public static String[] parseObjectKey(String objectKey) { // 解析对象键，将其拆分为命名空间、表名和分区三个部分，限制最多分割为3段以保留完整的分区键
    return objectKey.split(String.valueOf(OBJECT_KEY_DELIMITER), 3); // 使用分隔符分割对象键字符串，限制分割次数为3，确保分区键中可能包含的额外分隔符不会被错误分割
  }

  public static ObjectStorageConfig getObjectStorageConfig(DatabaseConfig databaseConfig) { // 根据数据库配置创建对应的对象存储配置对象，支持多种对象存储后端（Azure Blob、AWS S3、Google Cloud Storage）
    if (Objects.equals(databaseConfig.getStorage(), BlobStorageConfig.STORAGE_NAME)) { // 检查存储类型是否为 Azure Blob Storage
      return new BlobStorageConfig(databaseConfig); // 创建并返回 Azure Blob Storage 配置对象
    } else if (Objects.equals(databaseConfig.getStorage(), S3Config.STORAGE_NAME)) { // 检查存储类型是否为 AWS S3
      return new S3Config(databaseConfig); // 创建并返回 AWS S3 配置对象
    } else if (Objects.equals(databaseConfig.getStorage(), CloudStorageConfig.STORAGE_NAME)) { // 检查存储类型是否为 Google Cloud Storage
      return new CloudStorageConfig(databaseConfig); // 创建并返回 Google Cloud Storage 配置对象
    } else { // 存储类型不是任何支持的对象存储类型
      throw new IllegalArgumentException( // 抛出非法参数异常，提示不支持的对象存储类型
          "Unsupported Object Storage: " + databaseConfig.getStorage()); // 异常消息包含不支持的存储类型名称
    }
  }
}
