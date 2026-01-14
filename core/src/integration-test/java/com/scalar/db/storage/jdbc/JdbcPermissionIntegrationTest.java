package com.scalar.db.storage.jdbc;

import static com.scalar.db.storage.jdbc.JdbcPermissionTestUtils.DDL_WAIT_SECONDS;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.DistributedStoragePermissionIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.AdminTestUtils;
import com.scalar.db.util.PermissionTestUtils;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

public class JdbcPermissionIntegrationTest extends DistributedStoragePermissionIntegrationTestBase { // JDBC权限集成测试类，继承自分布式存储权限集成测试基类，用于测试JDBC存储的权限管理功能
  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略实例，用于识别不同的数据库类型（如MySQL、PostgreSQL、Yugabyte等）

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回JDBC环境的属性配置
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv获取指定测试名称的属性配置
    rdbEngine = RdbEngineFactory.create(new JdbcConfig(new DatabaseConfig(properties))); // 根据属性配置创建对应的数据库引擎策略实例，用于后续识别数据库类型
    return properties; // 返回获取的属性配置
  }

  @Override
  protected Properties getPropertiesForNormalUser(String testName) { // 获取普通用户的属性配置方法，用于测试权限时模拟普通用户的配置
    return JdbcEnv.getPropertiesForNormalUser(testName); // 从JdbcEnv获取指定测试名称的普通用户属性配置
  }

  @Override
  protected PermissionTestUtils getPermissionTestUtils(String testName) { // 获取权限测试工具类方法，用于执行权限相关的测试操作
    return new JdbcPermissionTestUtils(getProperties(testName)); // 创建并返回JDBC权限测试工具实例，传入测试属性配置
  }

  @Override
  protected AdminTestUtils getAdminTestUtils(String testName) { // 获取管理测试工具类方法，用于执行管理相关的测试操作
    return new JdbcAdminTestUtils(getProperties(testName)); // 创建并返回JDBC管理测试工具实例，传入测试属性配置
  }

  @Override
  protected void waitForDdlCompletion() { // 等待DDL操作完成方法，确保数据库结构变更生效后再继续执行测试
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前数据库引擎是否为Yugabyte，Yugabyte需要特殊的等待时间来避免版本不匹配错误
      // This is needed to avoid schema or catalog version mismatch database errors. // 原有注释说明：为了避免schema或catalog版本不匹配的数据库错误，需要进行等待
      Uninterruptibles.sleepUninterruptibly(DDL_WAIT_SECONDS, TimeUnit.SECONDS); // 不可中断地休眠指定的DDL等待秒数，确保Yugabyte数据库完成schema版本同步
    }
  }
}
