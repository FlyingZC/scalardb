package com.scalar.db.storage.jdbc; // 包声明，定义该类所在的包路径为com.scalar.db.storage.jdbc，属于JDBC存储模块

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于管理数据库连接和配置参数
import com.scalar.db.transaction.consensuscommit.ConsensusCommitSpecificWithMetadataDecouplingIntegrationTestBase; // 导入共识提交特定元数据解耦集成测试基类，提供测试框架和基础功能
import java.util.Properties; // 导入Java Properties类，用于存储和管理键值对形式的配置属性
import org.junit.jupiter.api.condition.DisabledIf; // 导入JUnit条件注解，用于根据条件禁用测试

@DisabledIf("com.scalar.db.storage.jdbc.JdbcEnv#isOracle") // 条件注解，当JdbcEnv的isOracle方法返回true时禁用该测试类，避免在Oracle数据库上运行
public class ConsensusCommitSpecificWithMetadataDecouplingIntegrationTestWithJdbcDatabase // 类定义，针对JDBC数据库的共识提交特定元数据解耦集成测试类，继承自基类以复用测试逻辑
    extends ConsensusCommitSpecificWithMetadataDecouplingIntegrationTestBase { // 继承自共识提交特定元数据解耦集成测试基类，获取测试框架的核心功能

  @Override // 重写注解，表示该方法覆盖父类的方法，提供JDBC特定的实现
  protected Properties getProperties(String testName) { // 方法定义，根据测试名称获取配置属性，返回包含数据库连接和隔离级别设置的Properties对象
    Properties properties = ConsensusCommitJdbcEnv.getProperties(testName); // 调用ConsensusCommitJdbcEnv的静态方法获取基础配置属性，传入测试名称以获取特定配置

    // Set the isolation level for consistency reads for virtual tables // 设置虚拟表一致性读取的隔离级别，确保读取操作的数据一致性
    RdbEngineStrategy rdbEngine = // 声明关系数据库引擎策略对象，用于根据不同数据库类型执行特定操作
        RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据配置属性创建JdbcConfig对象，再创建DatabaseConfig对象，最后通过RdbEngineFactory创建对应数据库引擎策略实例
    properties.setProperty( // 设置Properties对象的属性，用于配置数据库连接参数
        JdbcConfig.ISOLATION_LEVEL, // 设置隔离级别配置项的键，指定要配置的属性为数据库隔离级别
        JdbcTestUtils.getIsolationLevel( // 调用JdbcTestUtils方法获取隔离级别枚举值
                rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead()) // 获取数据库引擎支持的最小隔离级别，用于确保虚拟表的一致性读取
            .name()); // 将隔离级别枚举转换为字符串名称，便于存储到Properties对象中

    return properties; // 返回配置好的Properties对象，包含数据库连接参数和隔离级别设置
  }
} // 类结束，该类提供了针对JDBC数据库的共识提交特定元数据解耦集成测试实现
