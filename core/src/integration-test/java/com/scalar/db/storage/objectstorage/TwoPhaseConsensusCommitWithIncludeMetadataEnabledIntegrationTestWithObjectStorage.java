package com.scalar.db.storage.objectstorage;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase;
import java.util.Properties;

public class TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithObjectStorage
    extends TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 两阶段共识提交集成测试类，针对启用包含元数据特性的ObjectStorage存储实现，继承自基础测试类以复用测试逻辑

  @Override
  protected Properties getProperties(String testName) { // 重写获取测试属性配置的方法，参数testName为测试名称，返回包含数据库连接配置的Properties对象
    return ConsensusCommitObjectStorageEnv.getProperties(testName); // 返回ObjectStorage共识提交环境的属性配置，根据测试名称获取对应的配置信息
  }
}
