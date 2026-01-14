package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.DistributedStorageConditionalMutationIntegrationTestBase;
import java.util.Properties;

public class ObjectStorageConditionalMutationIntegrationTest
    extends DistributedStorageConditionalMutationIntegrationTestBase { // ObjectStorage存储的条件变更操作集成测试类，继承自通用条件变更测试基类，用于验证ObjectStorage在有条件更新场景下的正确性

  @Override
  protected int getThreadNum() { // 重写获取并发线程数的方法，用于配置测试的并发级别
    return 3; // 返回3个线程，表示测试将使用3个并发线程来模拟并发条件变更操作
  }

  @Override
  protected Properties getProperties(String testName) { // 重写获取测试配置属性的方法，根据测试名称返回对应的ObjectStorage配置
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取指定测试名称的属性配置，包含连接信息等
  }
}
