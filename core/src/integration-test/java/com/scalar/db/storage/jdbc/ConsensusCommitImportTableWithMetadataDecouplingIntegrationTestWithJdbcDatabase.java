package com.scalar.db.storage.jdbc;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitImportTableWithMetadataDecouplingIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;
import org.junit.jupiter.api.condition.DisabledIf;

@DisabledIf("isSqliteOrOracle") // 禁用条件注解，当 isSqliteOrOracle 方法返回 true 时禁用此测试类，因为 SQLite 和 Oracle 数据库不支持某些功能
public class ConsensusCommitImportTableWithMetadataDecouplingIntegrationTestWithJdbcDatabase // JDBC 数据库环境下的一致性提交导入表与元数据解耦集成测试类，用于测试在 JDBC 存储实现中使用元数据解耦功能导入表的场景
    extends ConsensusCommitImportTableWithMetadataDecouplingIntegrationTestBase { // 继承自一致性提交导入表与元数据解耦集成测试基类，复用通用的测试逻辑

  @Override // 重写父类方法，提供 JDBC 数据库特定的配置属性
  protected Properties getProperties(String testName) { // 获取数据库配置属性，参数 testName 为测试名称，用于区分不同测试的配置
    Properties properties = ConsensusCommitJdbcEnv.getProperties(testName); // 从 JDBC 环境获取基础配置属性，基于测试名称生成相应的配置

    // Set the isolation level for consistency reads for virtual tables // 设置虚拟表一致性读取的隔离级别，确保读取操作的一致性
    RdbEngineStrategy rdbEngine = // 创建关系数据库引擎策略对象，用于根据不同数据库类型执行特定操作
        RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 使用配置属性创建 JDBC 配置，再由数据库配置创建 JDBC 配置对象，最终通过工厂创建数据库引擎策略
    properties.setProperty( // 设置属性键值对到 properties 对象中，配置数据库的隔离级别
        JdbcConfig.ISOLATION_LEVEL, // 设置隔离级别的配置键，指定要配置的隔离级别参数
        JdbcTestUtils.getIsolationLevel( // 获取数据库引擎推荐的隔离级别枚举值，确保隔离级别与数据库类型兼容
                rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead()) // 获取数据库引擎支持的虚拟表一致性读取的最低隔离级别
            .name()); // 将隔离级别枚举转换为字符串名称，用于属性设置

    return properties; // 返回配置好的属性对象，供测试使用
  }

  @Override // 重写父类方法，提供 JDBC 数据库特定的管理工具
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理测试工具，参数 testName 为测试名称
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建 JDBC 管理测试工具实例，传入获取到的配置属性，用于执行管理操作
  }

  @SuppressWarnings("unused") // 抑制未使用参数警告，因为方法参数由测试框架使用
  private static boolean isSqliteOrOracle() { // 判断当前数据库是否为 SQLite 或 Oracle，用于条件禁用测试
    return JdbcEnv.isSqlite() || JdbcEnv.isOracle(); // 返回是否为 SQLite 或 Oracle 数据库的判断结果
  }
}
