package com.scalar.db.storage.objectstorage; // 对象存储包，包含对象存储相关的实现类

import com.scalar.db.api.DistributedStorageMutationAtomicityUnitIntegrationTestBase; // 导入分布式存储原子性单元集成测试基类，提供测试框架和通用测试方法
import java.util.Map; // 导入Map接口，用于存储键值对集合
import java.util.Properties; // 导入Properties类，用于存储配置属性

public class ObjectStorageMutationAtomicityUnitIntegrationTest // 对象存储原子性单元集成测试类，专门用于验证对象存储实现中各种原子性单元级别（记录、分区、表、命名空间、存储）的变更操作行为
    extends DistributedStorageMutationAtomicityUnitIntegrationTestBase { // 继承分布式存储原子性单元集成测试基类，复用通用的测试逻辑和断言方法

  @Override // 重写父类方法，提供对象存储特定的配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取对象存储的配置属性，用于初始化存储连接和测试环境
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类的静态方法，获取包含端点、用户名、密码等配置的Properties对象
  }

  @Override // 重写父类方法，提供对象存储特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取对象存储创建命名空间和表时的额外选项配置
    return ObjectStorageEnv.getCreationOptions(); // 调用ObjectStorageEnv工具类的静态方法，返回空Map表示不使用额外创建选项
  }
}
