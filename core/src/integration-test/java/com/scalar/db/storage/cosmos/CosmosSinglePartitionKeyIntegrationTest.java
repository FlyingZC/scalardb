package com.scalar.db.storage.cosmos; // Cosmos存储相关的集成测试包，包含针对Cosmos DB特性的测试类

import com.scalar.db.api.DistributedStorageSinglePartitionKeyIntegrationTestBase; // 导入分布式存储单分区键集成测试基类，提供通用的测试框架和测试方法
import java.util.Map; // 导入Java标准Map接口，用于返回创建选项配置映射
import java.util.Properties; // 导入Java标准Properties类，用于存储和传递数据库连接配置属性

public class CosmosSinglePartitionKeyIntegrationTest // Cosmos DB单分区键集成测试类，继承自通用测试基类，专门用于验证Cosmos DB在单分区键场景下的存储操作正确性
    extends DistributedStorageSinglePartitionKeyIntegrationTestBase { // 继承分布式存储单分区键集成测试基类，复用其测试框架和测试用例实现，实现测试逻辑在不同存储后端之间的复用
  @Override // 重写基类的抽象方法，提供Cosmos DB特定的配置属性实现
  protected Properties getProperties(String testName) { // 获取Cosmos DB集成测试所需的配置属性，参数testName用于标识不同测试实例，实现测试间的配置隔离
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类的静态方法获取Cosmos DB特定的配置属性，包括连接URI、密码、存储类型等关键配置项
  }

  @Override // 重写基类的抽象方法，提供Cosmos DB特定的容器创建选项实现
  protected Map<String, String> getCreationOptions() { // 获取Cosmos DB容器创建时所需的配置选项映射，用于控制容器的性能参数和行为特性
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类的静态方法获取Cosmos DB特定的创建选项，如请求单位(Throughput)等性能相关配置
  }
} // 类结束，该类作为Cosmos DB存储实现的适配器，通过提供特定配置实现，使通用测试用例能够在Cosmos DB环境下执行验证
