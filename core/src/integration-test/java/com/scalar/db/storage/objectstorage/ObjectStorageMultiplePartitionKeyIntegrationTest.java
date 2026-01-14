package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.DistributedStorageMultiplePartitionKeyIntegrationTestBase;
import java.util.Properties;

public class ObjectStorageMultiplePartitionKeyIntegrationTest // ObjectStorage存储的多分区键集成测试类，继承自多分区键集成测试基类，用于验证ObjectStorage在多分区键场景下的功能正确性
    extends DistributedStorageMultiplePartitionKeyIntegrationTestBase {

  @Override
  protected Properties getProperties(String testName) { // 根据测试名称获取ObjectStorage的配置属性，包括连接信息、认证凭证等
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取指定测试名称对应的配置属性对象
  }

  @Override
  protected int getThreadNum() { // 返回集成测试使用的并发线程数量，用于模拟并发访问场景
    return 3; // 返回固定线程数3，表示测试将使用3个线程并发执行
  }

  @Override
  protected boolean isParallelDdlSupported() { // 判断ObjectStorage存储是否支持并行DDL操作（如并发表创建、删除等）
    return false; // 返回false，表示ObjectStorage不支持并行DDL操作，相关操作需要串行执行
  }
}
