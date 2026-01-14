package com.scalar.db.storage.dynamo;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithDynamo // 这是一个针对DynamoDB存储的两阶段共识提交集成测试类，专门测试启用包含元数据模式下的两阶段提交事务功能，继承自基础测试类以复用通用测试逻辑
    extends TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 继承自两阶段共识提交启用元数据包含模式的基础集成测试类，该基类定义了测试两阶段提交事务的标准测试用例

  @Override // 重写父类方法，提供针对DynamoDB环境的配置属性
  protected Properties getProperties(String testName) { // 获取测试配置属性，参数testName为测试用例名称，用于返回DynamoDB特定的连接配置和事务设置
    return ConsensusCommitDynamoEnv.getProperties(testName); // 委托给DynamoDB共识提交环境类获取测试属性，该方法会返回包含DynamoDB端点、凭证、表配置等信息的Properties对象
  } // 方法结束，返回配置属性对象

  @Override // 重写父类方法，提供DynamoDB表的创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，返回DynamoDB特定的表创建配置参数，如计费模式、流配置等
    return ConsensusCommitDynamoEnv.getCreationOptions(); // 委托给DynamoDB共识提交环境类获取创建选项，该方法返回DynamoDB表创建所需的配置映射
  } // 方法结束，返回创建选项映射
} // 类定义结束，这是一个轻量级的测试适配器类，主要作用是将通用测试逻辑适配到DynamoDB存储环境
