package com.scalar.db.storage.dynamo; // DynamoDB存储实现的日语字符集成测试包

import com.scalar.db.api.DistributedStorageJapaneseIntegrationTestBase; // 导入分布式存储日语字符集成测试基类，用于测试日语字符在分布式存储中的正确处理
import java.util.Map; // 导入Java Map接口，用于存储键值对集合
import java.util.Properties; // 导入Java Properties类，用于存储配置属性

public class DynamoJapaneseIntegrationTest extends DistributedStorageJapaneseIntegrationTestBase { // DynamoDB日语字符集成测试类，继承自分布式存储日语字符集成测试基类，用于验证DynamoDB存储实现对日语字符的支持

  @Override // 重写父类方法，提供DynamoDB特定的测试属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数testName为测试名称，返回DynamoDB环境配置属性
    return DynamoEnv.getProperties(testName); // 委托给DynamoEnv工具类获取DynamoDB特定的测试属性配置，testName用于标识不同测试场景
  }

  @Override // 重写父类方法，提供DynamoDB特定的创建选项配置
  protected Map<String, String> getCreationOptions() { // 获取创建选项配置方法，返回DynamoDB表创建时的特定选项映射
    return DynamoEnv.getCreationOptions(); // 委托给DynamoEnv工具类获取DynamoDB表创建时需要的特定选项配置，如吞吐量设置等
  }
}
