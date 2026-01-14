package com.scalar.db.storage.objectstorage; // 定义ObjectStorage存储模块的包路径，包含所有与ObjectStorage相关的集成测试类

import com.scalar.db.api.DistributedStorageColumnValueIntegrationTestBase; // 导入分布式存储列值集成测试的基类，提供测试框架和通用测试方法
import java.util.Properties; // 导入Java Properties类，用于存储配置属性和连接参数

public class ObjectStorageColumnValueIntegrationTest // ObjectStorage列值集成测试类，继承自基类用于测试ObjectStorage在各种列值类型场景下的正确性和兼容性，属于存储模块的集成测试套件
    extends DistributedStorageColumnValueIntegrationTestBase { // 继承分布式存储列值集成测试基类，复用测试逻辑和验证方法
  @Override // 重写父类方法，提供ObjectStorage特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数testName为测试名称，返回包含ObjectStorage连接配置的Properties对象
    return ObjectStorageEnv.getProperties(testName); // 调用ObjectStorageEnv工具类获取特定测试名称对应的属性配置，包括存储连接参数、认证信息等
  } // 方法结束
} // 类定义结束
