package com.scalar.db.storage.cosmos; // 定义包名，表示该类属于com.scalar.db.storage.cosmos包，用于Cosmos DB存储适配器的集成测试

import com.scalar.db.api.DistributedStorageIntegrationTestBase; // 导入DistributedStorageIntegrationTestBase基类，提供分布式存储集成测试的通用测试框架和测试方法

import java.util.Map; // 导入Map接口，用于存储键值对集合，此处用于返回Cosmos DB的创建选项配置

import java.util.Properties; // 导入Properties类，用于存储配置属性，此处用于返回Cosmos DB的连接和测试配置

public class CosmosIntegrationTest extends DistributedStorageIntegrationTestBase { // CosmosIntegrationTest类是Cosmos DB存储适配器的集成测试类，继承自DistributedStorageIntegrationTestBase基类，通过重写获取配置的方法来提供Cosmos DB特定的测试环境配置，用于验证Cosmos DB存储适配器是否符合ScalarDB的分布式存储接口规范

  @Override // 重写父类DistributedStorageIntegrationTestBase的getProperties方法，用于提供当前测试所需的Cosmos DB配置属性
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，参数testName为测试名称，用于标识不同的测试场景，返回值为Properties对象，包含Cosmos DB的连接配置、认证信息等
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类的静态方法getProperties，根据测试名称获取对应的Cosmos DB配置属性，包括端点、密钥、数据库配置等
  } // 方法结束

  @Override // 重写父类DistributedStorageIntegrationTestBase的getCreationOptions方法，用于提供Cosmos DB创建表和索引时的选项配置
  protected Map<String, String> getCreationOptions() { // 获取创建选项配置方法，无参数，返回值为Map对象，包含Cosmos DB创建表时的各种选项配置，如吞吐量、索引策略等
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类的静态方法getCreationOptions，获取Cosmos DB创建表和索引时的默认选项配置，这些选项会影响表的性能和行为
  } // 方法结束
} // 类结束
