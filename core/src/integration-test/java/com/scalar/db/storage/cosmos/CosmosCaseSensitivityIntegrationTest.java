package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageCaseSensitivityIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class CosmosCaseSensitivityIntegrationTest
    extends DistributedStorageCaseSensitivityIntegrationTestBase { // Cosmos存储大小写敏感性的集成测试类，继承自分布式存储大小写敏感测试基类，用于验证Cosmos数据库对大小写的处理行为

  @Override
  protected Properties getProperties(String testName) { // 获取Cosmos数据库的连接配置属性，包括URI、密码、存储类型等，testName用于区分不同测试的元数据命名空间
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类获取配置属性，包含连接信息、跨分区扫描设置和元数据缓存配置
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取Cosmos容器创建时的选项配置，如请求单位(RU)等性能相关参数
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类获取创建选项，默认包含10000 RU的请求单位配置
  }
}
