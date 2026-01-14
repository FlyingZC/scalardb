package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionIntegrationTestBase;
import java.util.Properties;

public class SingleCrudOperationTransactionIntegrationTestWithJdbcDatabase // JDBC数据库的单次CRUD操作事务集成测试类，继承自基础测试类，用于验证在JDBC数据库环境下单次CRUD操作事务的正确性和一致性
    extends SingleCrudOperationTransactionIntegrationTestBase {

  @Override // 重写父类方法，提供JDBC数据库特定的属性配置
  protected Properties getProps(String testName) { // 根据测试名称获取JDBC数据库的连接属性配置，包括数据库URL、用户名、密码等
    return JdbcEnv.getProperties(testName); // 调用JdbcEnv工具类获取测试环境所需的数据库属性配置
  }
}
