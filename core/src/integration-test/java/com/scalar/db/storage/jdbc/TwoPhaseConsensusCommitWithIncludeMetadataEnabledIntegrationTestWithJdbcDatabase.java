package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase;
import java.util.Properties;

public class TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithJdbcDatabase // 针对 JDBC 数据库的两阶段共识提交集成测试类，启用元数据包含功能，继承自基类并实现 JDBC 特定的配置属性获取
    extends TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 继承两阶段共识提交集成测试基类，该基类提供了启用元数据包含功能时的测试用例实现

  @Override // 重写父类方法，提供 JDBC 数据库特定的配置属性
  protected Properties getProperties(String testName) { // 获取测试配置属性，参数 testName 为测试名称，用于区分不同测试的配置空间，返回包含 JDBC 配置和共识提交配置的 Properties 对象
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用 JDBC 环境配置类获取共识提交测试所需的配置属性，包含数据库连接、协调器配置等
  }
}
