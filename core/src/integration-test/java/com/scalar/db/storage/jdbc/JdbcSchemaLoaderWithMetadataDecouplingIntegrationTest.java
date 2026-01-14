package com.scalar.db.storage.jdbc;

import com.google.common.util.concurrent.Uninterruptibles;
import com.google.errorprone.annotations.concurrent.LazyInit;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.schemaloader.SchemaLoaderWithMetadataDecouplingIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.condition.DisabledIf;

@DisabledIf("com.scalar.db.storage.jdbc.JdbcEnv#isOracle")
public class JdbcSchemaLoaderWithMetadataDecouplingIntegrationTest extends SchemaLoaderWithMetadataDecouplingIntegrationTestBase { // JDBC存储的Schema加载器元数据解耦集成测试类，继承自元数据解耦集成测试基类，用于测试JDBC存储环境下Schema加载器在元数据解耦场景下的功能
  @LazyInit private RdbEngineStrategy rdbEngine; // 延迟初始化的关系数据库引擎策略对象，用于识别和适配不同的RDBMS（如MySQL、PostgreSQL、YugabyteDB等），使用@LazyInit注解表示该变量将在首次使用时才初始化

  @Override
  protected Properties getProperties(String testName) { // 获取测试配置属性方法，根据测试名称构建JDBC连接配置，并设置适当的事务隔离级别以支持虚拟表的一致性读取
    Properties properties = ConsensusCommitJdbcEnv.getProperties(testName); // 从ConsensusCommit JDBC环境获取基础配置属性，包含数据库连接信息、存储配置等
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用属性创建JdbcConfig配置对象，封装JDBC相关配置参数
    rdbEngine = RdbEngineFactory.create(config); // 根据JdbcConfig创建对应的RDBMS引擎策略实例，用于后续的数据库特性判断和适配

    // Set the isolation level for consistency reads for virtual tables
    properties.setProperty( // 设置事务隔离级别属性，确保虚拟表的一致性读取能够正常工作
        JdbcConfig.ISOLATION_LEVEL, // 设置隔离级别配置键
        JdbcTestUtils.getIsolationLevel( // 根据引擎要求的最小隔离级别获取对应的隔离级别枚举值
                rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead()) // 获取该RDBMS引擎支持虚拟表一致性读取所需的最小事务隔离级别
            .name()); // 将隔离级别枚举转换为字符串名称

    return properties; // 返回配置完成的属性对象
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取Admin测试工具类方法，用于执行数据库管理操作（如表创建、删除、schema加载等）
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC管理测试工具实例，传入测试配置属性以初始化数据库连接
  }

  @Override
  protected void waitForCreationIfNecessary() { // 必要时等待创建完成方法，针对某些RDBMS（如YugabyteDB）在表创建后需要额外等待时间以确保元数据同步
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前使用的数据库引擎是否为YugabyteDB
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 如果是YugabyteDB，则无中断地等待1000毫秒，确保表创建操作完全生效
      return; // 等待完成后直接返回，不执行父类的等待逻辑
    }
    super.waitForCreationIfNecessary(); // 如果不是YugabyteDB，则调用父类的等待创建完成方法
  }

  // Reading namespace information right after table deletion could fail with YugabyteDB.
  // It should be retried.
  @Override
  protected boolean couldFailToReadNamespaceAfterDeletingTable() { // 判断删除表后读取命名空间信息是否可能失败的方法，针对YugabyteDB的元数据同步延迟特性
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前使用的数据库引擎是否为YugabyteDB
      return true; // 如果是YugabyteDB，返回true表示删除表后读取命名空间信息可能会失败，需要重试机制
    }
    return super.couldFailToReadNamespaceAfterDeletingTable(); // 如果不是YugabyteDB，则调用父类方法判断是否需要重试
  }
}
