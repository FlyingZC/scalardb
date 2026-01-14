package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase;
import java.util.Properties;

public class ConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithJdbcDatabase // 基于 JDBC 数据库的共识提交集成测试类，用于测试在启用元数据包含功能时，共识提交事务在 JDBC 存储上的正确性，继承自共识提交元数据包含集成测试基类
    extends ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 继承基类以复用测试逻辑，该类仅负责提供 JDBC 特定的配置属性

  @Override // 重写基类方法，提供 JDBC 数据库特定的配置属性
  protected Properties getProperties(String testName) { // 获取测试所需的配置属性，参数 testName 为测试名称，用于区分不同测试的配置空间，返回包含 JDBC 连接配置和共识提交配置的 Properties 对象
    return ConsensusCommitJdbcEnv.getProperties(testName); // 委托给 ConsensusCommitJdbcEnv 工具类获取配置属性，该方法会返回包含 JDBC 数据库连接信息、协调器表配置、事务隔离级别等完整配置
  } // 方法结束，返回 JDBC 环境的配置属性供基类测试使用
} // 类定义结束，该类作为 JDBC 存储的测试入口，所有实际测试逻辑由基类提供
