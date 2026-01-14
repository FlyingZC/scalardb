package com.scalar.db.storage.cosmos;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitNullMetadataIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitNullMetadataIntegrationTestWithCosmos // 针对Cosmos DB存储的Consensus Commit事务无元数据集成测试类，继承自基础测试类，用于验证在元数据为null时的事务行为
    extends ConsensusCommitNullMetadataIntegrationTestBase { // 继承Consensus Commit无元数据集成测试基类，复用通用测试逻辑

  @Override // 重写基类方法，提供Cosmos DB特定的配置属性
  protected Properties getProperties(String testName) { // 获取Cosmos DB的配置属性，参数testName为测试名称，用于标识不同的测试场景
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用Cosmos环境工具类获取测试所需的属性配置，包含连接信息、凭证等
  }

  @Override // 重写基类方法，提供Cosmos DB特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建Cosmos DB资源时的选项配置，返回键值对映射
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 调用Cosmos环境工具类获取创建选项，如吞吐量、一致性级别等配置
  }
}
