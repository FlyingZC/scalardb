package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.DistributedStorageMultipleClusteringKeyScanIntegrationTestBase;
import java.util.Properties;

public class ObjectStorageMultipleClusteringKeyScanIntegrationTest extends DistributedStorageMultipleClusteringKeyScanIntegrationTestBase { // 对象存储多聚类键扫描集成测试类，继承自分布式存储多聚类键扫描测试基类，用于验证对象存储在多聚类键场景下的扫描功能正确性

  @Override
  protected Properties getProperties(String testName) { // 获取对象存储配置属性，重写基类方法以提供ObjectStorage特定的配置
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取测试配置，包含端点、账户信息和跨分区扫描设置
  }

  @Override
  protected int getThreadNum() { // 获取并发测试线程数，重写基类方法以适应对象存储的并发特性
    return 3; // 返回线程数为3，表示测试中最多并发执行3个线程进行操作
  }

  @Override
  protected boolean isParallelDdlSupported() { // 判断是否支持并行DDL操作，重写基类方法以反映对象存储的DDL执行特性
    return false; // 返回false表示对象存储不支持并行DDL操作，DDL（数据定义语言）操作需要串行执行以避免元数据冲突
  }
}
