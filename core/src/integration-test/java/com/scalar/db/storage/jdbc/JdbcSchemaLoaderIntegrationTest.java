package com.scalar.db.storage.jdbc;

import com.google.common.util.concurrent.Uninterruptibles;
import com.google.errorprone.annotations.concurrent.LazyInit;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.schemaloader.SchemaLoaderIntegrationTestBase;
import com.scalar.db.util.AdminTestUtils;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

public class JdbcSchemaLoaderIntegrationTest extends SchemaLoaderIntegrationTestBase { // JDBC Schema Loader集成测试类，用于测试JDBC存储适配器中的Schema加载功能，继承自SchemaLoaderIntegrationTestBase基类，提供针对关系型数据库的Schema加载测试验证
  @LazyInit private RdbEngineStrategy rdbEngine; // 延迟初始化的关系型数据库引擎策略对象，用于识别和处理不同RDBMS（如MySQL、PostgreSQL、YugabyteDB等）的特定行为差异，使用@LazyInit注解确保仅在首次使用时初始化

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回对应的数据库连接配置属性，用于初始化测试环境
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用ConsensusCommitJdbcEnv获取指定测试名称的属性配置，包含JDBC连接URL、用户名、密码等必要参数
  }

  @Override
  protected void initialize(String testName) throws Exception { // 初始化测试环境方法，执行测试前的准备工作，包括调用父类初始化和配置RDBMS引擎策略
    super.initialize(testName); // 调用父类SchemaLoaderIntegrationTestBase的初始化方法，执行通用的测试环境设置
    Properties properties = getProperties(testName); // 获取当前测试的属性配置
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 创建JdbcConfig配置对象，封装数据库连接参数和JDBC特定配置
    rdbEngine = RdbEngineFactory.create(config); // 使用RdbEngineFactory根据配置创建对应的RDBMS引擎策略，用于处理不同数据库的差异化行为
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取Admin测试工具类方法，返回用于执行管理操作（如创建/删除表、命名空间）的工具实例
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JdbcAdminTestUtils实例，封装JDBC特定的管理操作实现
  }

  @Override
  protected void waitForCreationIfNecessary() { // 等待表创建完成方法，针对某些数据库需要额外等待时间以确保表创建操作完全生效
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 检查当前RDBMS引擎是否为YugabyteDB，YugabyteDB在表创建后需要额外时间来同步元数据
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 无中断地休眠1000毫秒，等待YugabyteDB完成表创建和元数据同步
      return; // 直接返回，跳过父类的默认等待逻辑
    }
    super.waitForCreationIfNecessary(); // 非YugabyteDB数据库调用父类的默认等待逻辑
  }

  // Reading namespace information right after table deletion could fail with YugabyteDB.
  // It should be retried.
  @Override
  protected boolean couldFailToReadNamespaceAfterDeletingTable() { // 判断删除表后读取命名空间信息是否可能失败的方法，针对YugabyteDB的特定行为进行特殊处理
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 检查当前RDBMS引擎是否为YugabyteDB
      return true; // 返回true表示YugabyteDB在删除表后立即读取命名空间信息可能会失败，需要重试机制
    }
    return super.couldFailToReadNamespaceAfterDeletingTable(); // 非YugabyteDB数据库调用父类的默认判断逻辑
  }
}
