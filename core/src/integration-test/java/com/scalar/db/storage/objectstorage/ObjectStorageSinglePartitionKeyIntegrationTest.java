package com.scalar.db.storage.objectstorage; // ObjectStorage存储相关的测试包

import com.scalar.db.api.DistributedStorageSinglePartitionKeyIntegrationTestBase; // 分布式存储单分区键集成测试基类
import java.util.Properties; // Java属性类，用于配置管理

public class ObjectStorageSinglePartitionKeyIntegrationTest // ObjectStorage单分区键集成测试类，用于验证ObjectStorage在单分区键场景下的功能正确性
    extends DistributedStorageSinglePartitionKeyIntegrationTestBase { // 继承分布式存储单分区键集成测试基类，复用通用测试逻辑
  @Override // 重写父类方法，提供ObjectStorage特定的配置属性
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数testName为测试名称用于区分不同测试场景
    return ObjectStorageEnv.getProperties(testName); // 返回ObjectStorage环境配置属性，根据测试名称生成对应的数据库连接配置
  }
}
