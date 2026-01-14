package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageSecondaryIndexIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class CosmosSecondaryIndexIntegrationTest // Cosmos数据库的二级索引集成测试类，继承自分布式存储二级索引集成测试基类，用于验证Cosmos存储实现的二级索引功能是否符合预期
    extends DistributedStorageSecondaryIndexIntegrationTestBase {
  @Override // 重写父类方法，获取测试所需的配置属性
  protected Properties getProperties(String testName) { // 获取Cosmos数据库的连接配置属性，testName参数用于区分不同的测试场景
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类的getProperties方法获取测试配置，包括数据库连接信息、认证凭证等
  }

  @Override // 重写父类方法，获取创建表的选项配置
  protected Map<String, String> getCreationOptions() { // 获取创建Cosmos表时的额外选项配置，用于控制表的创建行为和特性
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类的getCreationOptions方法返回创建选项映射，可能包含吞吐量、索引策略等配置
  }
}
