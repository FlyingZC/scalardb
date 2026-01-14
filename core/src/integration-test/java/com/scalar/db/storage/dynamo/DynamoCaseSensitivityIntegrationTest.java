package com.scalar.db.storage.dynamo; // 定义包名，该类位于com.scalar.db.storage.dynamo包下，属于DynamoDB存储实现的测试包

import com.scalar.db.api.DistributedStorageCaseSensitivityIntegrationTestBase; // 导入分布式存储大小写敏感集成测试基类，提供通用测试逻辑
import java.util.Map; // 导入Map接口，用于存储键值对集合
import java.util.Properties; // 导入Properties类，用于配置属性管理
import org.junit.jupiter.api.Disabled; // 导入Disabled注解，用于标记禁用的测试方法

public class DynamoCaseSensitivityIntegrationTest // 定义DynamoDB大小写敏感集成测试类，继承自基类，专门测试DynamoDB存储的大小写敏感行为
    extends DistributedStorageCaseSensitivityIntegrationTestBase { // 继承分布式存储大小写敏感集成测试基类，复用通用测试用例

  @Override // 重写父类方法，提供DynamoDB特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数为测试名称，返回Properties对象
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取指定测试名称的配置属性，包含DynamoDB连接等配置信息
  }

  @Override // 重写父类方法，提供DynamoDB特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回包含创建选项的Map
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取DynamoDB特定的表创建选项配置
  }

  @Disabled("DynamoDB doesn't support putting a null value for a secondary index column") // 禁用该测试方法，因为DynamoDB不支持为二级索引列插入null值
  @Override // 重写父类测试方法
  public void put_PutGivenForIndexedColumnWithNullValue_ShouldPut() {} // 空实现，因为DynamoDB不支持此功能，测试被禁用
} // 类定义结束
