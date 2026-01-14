package com.scalar.db.storage.jdbc;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitWithMetadataDecouplingIntegrationTestBase;
import java.util.Properties;
import org.junit.jupiter.api.condition.DisabledIf;

@DisabledIf("com.scalar.db.storage.jdbc.JdbcEnv#isOracle")
public class ConsensusCommitWithMetadataDecouplingIntegrationTestWithJdbcDatabase
    extends ConsensusCommitWithMetadataDecouplingIntegrationTestBase { // JDBC数据库环境下的事务元数据解耦集成测试类，继承自元数据解耦测试基类，专门用于验证在JDBC存储中启用事务元数据解耦功能后的共识提交事务正确性，通过禁用Oracle数据库来避免其特性导致的测试失败

  @Override
  protected Properties getProps(String testName) { // 获取测试配置属性方法，参数testName用于标识测试名称以隔离不同测试的数据空间，返回包含JDBC连接配置和共识提交元数据解耦配置的Properties对象
    Properties properties = ConsensusCommitJdbcEnv.getProperties(testName); // 从JDBC共识提交环境获取基础配置属性，包含数据库连接信息、协调器命名空间配置以及共识提交相关配置

    // Set the isolation level for consistency reads for virtual tables
    RdbEngineStrategy rdbEngine =
        RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置属性创建对应数据库引擎的策略对象，用于获取特定数据库引擎的行为特性和配置要求
    properties.setProperty(
        JdbcConfig.ISOLATION_LEVEL,
        JdbcTestUtils.getIsolationLevel(
                rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead())
            .name()); // 设置事务隔离级别为数据库引擎支持虚拟表一致性读取所需的最小隔离级别，确保在元数据解耦模式下虚拟表的读取操作能够获得一致的数据视图

    return properties; // 返回配置完成的Properties对象，包含所有必要的JDBC和共识提交配置属性
  }
}
