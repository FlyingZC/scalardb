package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitNullMetadataIntegrationTestBase;
import java.util.Properties;

public class ConsensusCommitNullMetadataIntegrationTestWithJdbcDatabase // 基于 JDBC 数据库的共识提交空元数据集成测试类，继承自基类用于测试在元数据为空时的共识提交事务行为，验证 JDBC 存储后端在处理空元数据场景下的正确性
    extends ConsensusCommitNullMetadataIntegrationTestBase {

  @Override
  protected Properties getProperties(String testName) { // 获取 JDBC 数据库的配置属性，参数 testName 为测试名称用于区分不同测试的配置空间，返回包含 JDBC 连接配置和共识提交配置的 Properties 对象
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用 JDBC 环境配置工具类获取配置属性，包含数据库连接信息和共识提交相关配置
  }
}
