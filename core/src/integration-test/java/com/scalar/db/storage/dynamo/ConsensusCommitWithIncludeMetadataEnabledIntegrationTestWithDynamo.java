package com.scalar.db.storage.dynamo;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithDynamo // 这是一个针对DynamoDB存储后端的集成测试类，专门用于测试在启用元数据包含功能时的共识提交事务行为，继承自基础测试类以复用通用的测试逻辑
    extends ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase {

  @Override // 重写父类方法，用于获取测试环境的配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取DynamoDB的配置属性，包括访问凭证、端点地址等连接信息
    return ConsensusCommitDynamoEnv.getProperties(testName); // 调用DynamoDB环境工具类获取测试所需的属性配置
  }

  @Override // 重写父类方法，用于获取表创建时的选项配置
  protected Map<String, String> getCreationOptions() { // 获取创建DynamoDB表时所需的配置选项，如计费模式、流配置等
    return ConsensusCommitDynamoEnv.getCreationOptions(); // 调用DynamoDB环境工具类获取表创建选项
  }
}
