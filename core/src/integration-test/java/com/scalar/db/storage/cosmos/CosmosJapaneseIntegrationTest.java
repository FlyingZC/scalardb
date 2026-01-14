package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageJapaneseIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class CosmosJapaneseIntegrationTest extends DistributedStorageJapaneseIntegrationTestBase { // Cosmos存储的日语字符集成测试类，继承自日语字符集成测试基类，用于验证Cosmos存储对日语字符的支持

  @Override
  protected Properties getProperties(String testName) { // 重写获取测试属性的方法，参数testName为测试名称，返回Cosmos环境的属性配置
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv的静态方法获取指定测试名称的属性配置
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 重写获取创建选项的方法，返回用于创建Cosmos容器或表的配置选项
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv的静态方法获取创建选项配置
  }
}
