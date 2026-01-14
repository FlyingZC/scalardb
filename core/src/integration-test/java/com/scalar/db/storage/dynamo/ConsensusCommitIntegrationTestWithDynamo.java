package com.scalar.db.storage.dynamo; // 包声明，定义该类属于 DynamoDB 存储模块

import com.scalar.db.transaction.consensuscommit.ConsensusCommitIntegrationTestBase; // 导入 ConsensusCommit 集成测试基类，提供通用的测试框架
import java.util.Map; // 导入 Map 接口，用于存储键值对集合
import java.util.Properties; // 导入 Properties 类，用于存储配置属性

public class ConsensusCommitIntegrationTestWithDynamo extends ConsensusCommitIntegrationTestBase { // 基于 DynamoDB 的共识提交集成测试类，继承自基础测试类，用于验证 DynamoDB 存储下的共识提交事务功能

  @Override // 覆盖父类方法，提供 DynamoDB 特定的配置属性
  protected Properties getProps(String testName) { // 获取测试所需的配置属性，参数 testName 为测试名称，返回包含 DynamoDB 连接和配置信息的 Properties 对象
    return ConsensusCommitDynamoEnv.getProperties(testName); // 调用 DynamoDB 环境工具类获取测试配置属性
  } // 方法结束

  @Override // 覆盖父类方法，提供 DynamoDB 特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建 DynamoDB 表时的选项配置，返回包含表创建参数的键值对映射
    return ConsensusCommitDynamoEnv.getCreationOptions(); // 调用 DynamoDB 环境工具类获取表创建选项
  } // 方法结束
} // 类定义结束
