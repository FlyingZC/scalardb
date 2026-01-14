package com.scalar.db.storage.dynamo;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitSpecificIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitSpecificIntegrationTestWithDynamo extends ConsensusCommitSpecificIntegrationTestBase { // ConsensusCommit 协议在 DynamoDB 存储后端上的特定功能集成测试类，继承自 ConsensusCommitSpecificIntegrationTestBase 基类，用于验证 DynamoDB 在共识提交事务协议下的特定行为和兼容性

  @Override
  protected Properties getProperties(String testName) { // 重写基类方法，获取测试所需的配置属性，参数为测试名称用于隔离不同测试的资源，返回包含 DynamoDB 配置和 ConsensusCommit 协议配置的 Properties 对象
    return ConsensusCommitDynamoEnv.getProperties(testName); // 委托给 ConsensusCommitDynamoEnv 静态方法获取配置属性，传入测试名称以确保每个测试使用独立的协调器命名空间
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 重写基类方法，获取 DynamoDB 表的创建选项，返回包含建表配置的键值对映射，如计费模式、容量配置等
    return ConsensusCommitDynamoEnv.getCreationOptions(); // 委托给 ConsensusCommitDynamoEnv 静态方法获取创建选项，复用 DynamoDB 的标准表创建配置
  }
}
