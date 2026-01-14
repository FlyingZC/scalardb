package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitIntegrationTestBase;
import java.util.Properties;

public class TwoPhaseConsensusCommitIntegrationTestWithJdbcDatabase extends TwoPhaseConsensusCommitIntegrationTestBase { // 这是一个基于JDBC数据库的两阶段提交共识一致性集成测试类，继承自TwoPhaseConsensusCommitIntegrationTestBase基类，用于验证两阶段提交协议在JDBC存储实现上的正确性

  @Override
  protected Properties getProps1(String testName) { // 重写基类方法，用于获取第一个测试实例的配置属性，参数testName标识当前测试名称，返回包含JDBC连接等配置的Properties对象
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用ConsensusCommitJdbcEnv工具类的静态方法获取JDBC环境配置属性，该配置包含数据库连接信息、共识一致性相关参数等
  }
}
