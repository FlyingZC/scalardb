package com.scalar.db.storage.objectstorage; // ObjectStorage单聚类键扫描集成测试类的包声明，位于objectstorage存储实现包下

import com.scalar.db.api.DistributedStorageSingleClusteringKeyScanIntegrationTestBase; // 导入分布式存储单聚类键扫描集成测试基类，提供通用的单聚类键扫描测试用例
import java.util.Properties; // 导入Java Properties类，用于存储配置属性键值对

public class ObjectStorageSingleClusteringKeyScanIntegrationTest // ObjectStorage单聚类键扫描集成测试类，继承自基类用于测试ObjectStorage在单聚类键场景下的扫描功能，验证其与分布式存储接口的兼容性和正确性
    extends DistributedStorageSingleClusteringKeyScanIntegrationTestBase { // 继承分布式存储单聚类键扫描集成测试基类，复用通用的测试方法和逻辑
  @Override // 重写基类方法注解，表示此方法覆盖了父类的getProperties方法
  protected Properties getProperties(String testName) { // 获取测试配置属性的方法，参数testName为测试名称，用于标识不同的测试场景，返回包含ObjectStorage特定配置的Properties对象
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类的getProperties静态方法，根据测试名称获取对应的ObjectStorage环境配置属性，包括存储端点、认证信息等
  } // 方法结束，返回配置属性
} // 类定义结束
