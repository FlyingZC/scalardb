package com.scalar.db.storage.cosmos;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitIntegrationTestWithCosmos extends ConsensusCommitIntegrationTestBase { // 集成测试类，用于在Cosmos DB存储环境中测试ConsensusCommit事务协议的核心功能，继承自基础测试类，提供Cosmos特定的测试配置

  @Override
  protected Properties getProps(String testName) { // 获取测试属性配置方法，根据测试名称返回Cosmos DB的连接配置属性
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用Cosmos环境工具类获取包含连接参数的Properties对象
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取创建选项方法，返回Cosmos DB表创建时的额外配置选项
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 调用Cosmos环境工具类获取表创建选项映射，如吞吐量、索引策略等
  }
}
