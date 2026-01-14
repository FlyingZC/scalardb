package com.scalar.db.storage.objectstorage; // 指定该类所在的包路径，位于objectstorage存储实现包下

import com.scalar.db.transaction.consensuscommit.ConsensusCommitNullMetadataIntegrationTestBase; // 导入共识提交空元数据集成测试基类，提供测试框架和通用测试逻辑
import java.util.Properties; // 导入Java Properties类，用于存储配置属性

public class ConsensusCommitNullMetadataIntegrationTestWithObjectStorage // 针对ObjectStorage存储实现的共识提交空元数据集成测试类，验证在元数据为null情况下的行为
    extends ConsensusCommitNullMetadataIntegrationTestBase { // 继承共识提交空元数据集成测试基类，复用测试框架和测试方法

  @Override // 重写父类方法，提供ObjectStorage特定的配置属性
  protected Properties getProperties(String testName) { // 获取测试所需的配置属性，参数testName用于标识测试名称
    return ConsensusCommitObjectStorageEnv.getProperties(testName); // 返回ConsensusCommitObjectStorageEnv环境类提供的配置属性，包含ObjectStorage相关的连接和共识提交配置
  }
}
