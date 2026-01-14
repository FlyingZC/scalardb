package com.scalar.db.storage.objectstorage;

import com.scalar.db.storage.objectstorage.blobstorage.BlobStorageConfig;
import com.scalar.db.storage.objectstorage.blobstorage.BlobStorageWrapper;
import com.scalar.db.storage.objectstorage.cloudstorage.CloudStorageConfig;
import com.scalar.db.storage.objectstorage.cloudstorage.CloudStorageWrapper;
import com.scalar.db.storage.objectstorage.s3.S3Config;
import com.scalar.db.storage.objectstorage.s3.S3Wrapper;
import java.util.Objects;

public class ObjectStorageWrapperFactory { // 对象存储包装器工厂类，负责根据配置创建对应的具体对象存储包装器实例，采用工厂模式实现对象创建的解耦

  public static ObjectStorageWrapper create(ObjectStorageConfig objectStorageConfig) { // 根据传入的对象存储配置创建对应的包装器实例，是工厂类的核心静态方法
    if (Objects.equals(objectStorageConfig.getStorageName(), BlobStorageConfig.STORAGE_NAME)) { // 判断配置的存储名称是否为Blob存储类型
      assert objectStorageConfig instanceof BlobStorageConfig; // 断言配置对象确实是BlobStorageConfig类型，确保类型安全
      return new BlobStorageWrapper((BlobStorageConfig) objectStorageConfig); // 创建并返回Blob存储包装器实例，将配置对象强制类型转换后传入构造函数
    } else if (Objects.equals(objectStorageConfig.getStorageName(), S3Config.STORAGE_NAME)) { // 判断配置的存储名称是否为S3存储类型
      assert objectStorageConfig instanceof S3Config; // 断言配置对象确实是S3Config类型，确保类型安全
      return new S3Wrapper((S3Config) objectStorageConfig); // 创建并返回S3存储包装器实例，将配置对象强制类型转换后传入构造函数
    } else if (Objects.equals(
        objectStorageConfig.getStorageName(), CloudStorageConfig.STORAGE_NAME)) { // 判断配置的存储名称是否为云存储类型
      assert objectStorageConfig instanceof CloudStorageConfig; // 断言配置对象确实是CloudStorageConfig类型，确保类型安全
      return new CloudStorageWrapper((CloudStorageConfig) objectStorageConfig); // 创建并返回云存储包装器实例，将配置对象强制类型转换后传入构造函数
    } else { // 如果配置的存储名称不匹配任何已知的存储类型
      throw new IllegalArgumentException( // 抛出非法参数异常，提示不支持的对象存储类型
          "Unsupported Object Storage: " + objectStorageConfig.getStorageName()); // 拼接异常消息，包含不支持的存储名称
    }
  }
}
