package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitSpecificIntegrationTestBase;
import java.util.Properties;

public class TwoPhaseConsensusCommitSpecificIntegrationTestWithJdbcDatabase extends TwoPhaseConsensusCommitSpecificIntegrationTestBase { // JDBC数据库的两阶段共识提交特定集成测试类，继承自两阶段共识提交特定集成测试基类，提供针对JDBC存储后端的专用测试配置，用于验证两阶段共识提交协议在JDBC环境下的正确性和可靠性

  @Override
  protected Properties getProperties1(String testName) { // 获取第一个测试环境的配置属性，参数 testName 为测试名称用于区分不同测试的配置空间，返回包含JDBC连接配置和共识提交配置的Properties对象
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用JDBC共识提交环境工具类获取配置属性，包含数据库连接信息、协调器配置、事务隔离级别等共识提交所需的所有配置
  }
}
