package com.scalar.db.storage.dynamo;

import com.scalar.db.api.DistributedStorageIntegrationTestBase;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;

public class DynamoIntegrationTest extends DistributedStorageIntegrationTestBase { // DynamoDB存储的集成测试类，继承自分布式存储集成测试基类，用于验证DynamoDB存储实现的各种功能

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置，用于构建DynamoDB存储连接，参数testName为测试方法名称
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv获取DynamoDB环境配置属性，包括端点、区域、访问密钥等连接信息
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，用于定制DynamoDB表的创建参数，如计费模式、流设置等
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv获取DynamoDB特有的表创建选项配置
  }

  @Disabled("DynamoDB doesn't support putting a null value for a secondary index column") // 禁用此测试，因为DynamoDB不支持为二级索引列插入null值
  @Override
  public void put_PutGivenForIndexedColumnWithNullValue_ShouldPut() {} // 覆盖父类测试方法，测试向索引列插入null值的行为，在DynamoDB中不支持此操作
}
