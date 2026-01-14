package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageMultiplePartitionKeyIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class CosmosMultiplePartitionKeyIntegrationTest extends DistributedStorageMultiplePartitionKeyIntegrationTestBase { // Cosmos DB存储的多分区键集成测试类，继承自基础测试类，用于验证Cosmos DB在多分区键场景下的功能正确性
  @Override
  protected Properties getProperties(String testName) { // 获取测试环境的配置属性，testName参数用于标识不同的测试用例，返回CosmosEnv提供的配置属性
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类获取指定测试名称对应的配置属性，包含连接信息等
  }

  @Override
  protected int getThreadNum() { // 获取测试时使用的线程数量，用于并发测试场景
    return 3; // 返回固定值3，表示测试将使用3个线程进行并发操作
  }

  @Override
  protected boolean isParallelDdlSupported() { // 判断存储后端是否支持并行DDL操作（数据定义语言，如表创建、删除等）
    return false; // 返回false表示Cosmos DB不支持并行DDL操作，需要串行执行
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取创建表时的额外配置选项，用于自定义Cosmos DB表的行为
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类获取创建选项，可能包含吞吐量、索引等配置
  }
}
