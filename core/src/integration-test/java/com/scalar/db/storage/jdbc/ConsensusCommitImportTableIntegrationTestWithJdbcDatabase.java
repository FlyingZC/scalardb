package com.scalar.db.storage.jdbc;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitImportTableIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;
import org.junit.jupiter.api.condition.DisabledIf;

@DisabledIf("isSqliteOrOracle")
public class ConsensusCommitImportTableIntegrationTestWithJdbcDatabase
    extends ConsensusCommitImportTableIntegrationTestBase { // 基于JDBC数据库的ConsensusCommit导入表集成测试类，继承自基础测试类，用于测试在JDBC存储环境下导入表功能的一致性

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回配置好的Properties对象
    Properties properties = ConsensusCommitJdbcEnv.getProperties(testName); // 从JDBC环境获取基础属性配置

    // Set the isolation level for consistency reads for virtual tables
    RdbEngineStrategy rdbEngine =
        RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 创建关系数据库引擎策略实例，用于根据配置识别具体的数据库类型
    properties.setProperty(
        JdbcConfig.ISOLATION_LEVEL,
        JdbcTestUtils.getIsolationLevel(
                rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead()) // 获取该数据库引擎支持虚拟表一致性读取所需的最小隔离级别
            .name()); // 将隔离级别枚举转换为名称字符串并设置到属性中

    return properties; // 返回配置完成的属性对象
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理工具测试实例方法，用于执行表管理等操作
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC管理工具测试实例，传入配置好的属性
  }

  @SuppressWarnings("unused")
  private static boolean isSqliteOrOracle() { // 判断是否为SQLite或Oracle数据库的静态方法，用于条件禁用测试
    return JdbcEnv.isSqlite() || JdbcEnv.isOracle(); // 返回当前环境是否为SQLite或Oracle数据库的判断结果
  }
}
