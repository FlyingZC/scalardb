package com.scalar.db.storage.jdbc;

import com.scalar.db.api.DistributedStorageVirtualTablesIntegrationTestBase;
import java.util.Properties;

public class JdbcDatabaseVirtualTablesIntegrationTest
    extends DistributedStorageVirtualTablesIntegrationTestBase { // JDBC数据库虚拟表集成测试类，继承自虚拟表集成测试基类，用于测试JDBC存储实现的虚拟表功能

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，重写父类方法，返回JDBC环境的测试配置属性
    return JdbcEnv.getProperties(testName); // 调用JdbcEnv工具类获取指定测试名称的属性配置，包含数据库连接信息等
  }
}
