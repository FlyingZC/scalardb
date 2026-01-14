package com.scalar.db.storage.dynamo;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class TwoPhaseConsensusCommitIntegrationTestWithDynamo // 两阶段共识提交在DynamoDB存储上的集成测试类，继承自基础测试类，用于验证两阶段提交协议在DynamoDB环境下的正确性和可靠性
    extends TwoPhaseConsensusCommitIntegrationTestBase {

  @Override // 重写父类方法，提供DynamoDB环境的配置属性
  protected Properties getProps1(String testName) { // 获取第一个测试实例的配置属性，参数testName用于标识当前测试名称，返回包含DynamoDB连接信息和两阶段提交配置的Properties对象
    return ConsensusCommitDynamoEnv.getProperties(testName); // 调用DynamoDB环境工具类获取测试所需的配置属性，包括存储接口、协调器等关键配置
  }

  @Override // 重写父类方法，提供DynamoDB表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建时的额外选项，返回DynamoDB特定的配置映射，如计费模式、容量设置等
    return ConsensusCommitDynamoEnv.getCreationOptions(); // 调用DynamoDB环境工具类获取表创建选项，确保测试表按照DynamoDB的最佳实践创建
  }
}
