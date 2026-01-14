package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageColumnValueIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class CosmosColumnValueIntegrationTest
    extends DistributedStorageColumnValueIntegrationTestBase { // Cosmos DB存储实现的列值集成测试类，继承自基础测试类，用于验证Cosmos DB对各种列值类型的支持，包括不同数据类型的读写操作
  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回Cosmos DB的连接配置和测试环境参数
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类的getProperties静态方法，传入测试名称获取对应的属性配置对象，包含数据库连接信息、认证凭据等
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取创建选项配置方法，返回创建表或容器时需要的额外配置选项
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类的getCreationOptions静态方法，获取Cosmos DB创建表时的配置选项，如吞吐量、索引策略等
  }
}
