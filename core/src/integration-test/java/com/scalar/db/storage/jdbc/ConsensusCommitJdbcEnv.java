package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils;
import java.util.Properties;

public final class ConsensusCommitJdbcEnv { // 基于 JDBC 的共识提交测试环境配置类，用于提供共识提交事务所需的配置属性，继承自 JDBC 环境配置并添加共识提交相关配置
  private ConsensusCommitJdbcEnv() {} // 私有构造函数，防止实例化，该类仅作为静态工具类提供配置属性

  public static Properties getProperties(String testName) { // 获取共识提交测试的配置属性，参数 testName 为测试名称，用于区分不同测试的配置空间，返回包含 JDBC 配置和共识提交配置的 Properties 对象
    Properties properties = JdbcEnv.getProperties(testName); // 从基础 JDBC 环境获取配置属性，包含数据库连接等基础信息

    // Add testName as a coordinator schema suffix
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 将测试名称添加为协调器命名空间的后缀，确保不同测试使用独立的协调器表空间，避免测试间冲突

    return ConsensusCommitTestUtils.loadConsensusCommitProperties(properties); // 加载并返回完整的共识提交配置属性，包含协调器配置、事务隔离级别、超时时间等共识提交所需的所有配置
  }
}
