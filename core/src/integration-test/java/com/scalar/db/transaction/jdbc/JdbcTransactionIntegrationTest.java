package com.scalar.db.transaction.jdbc;

import com.scalar.db.api.DistributedTransactionIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.jdbc.JdbcConfig;
import com.scalar.db.storage.jdbc.JdbcEnv;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

public class JdbcTransactionIntegrationTest extends DistributedTransactionIntegrationTestBase { // JDBC事务集成测试类，继承自分布式事务集成测试基类，用于测试基于JDBC存储的事务功能

  @Override
  protected String getTestName() { // 重写获取测试名称的方法，返回当前测试的标识符
    return "tx_jdbc"; // 返回JDBC事务测试的名称标识
  }

  @Override
  protected Properties getProperties(String testName) { // 重写获取测试配置属性的方法，根据测试名称构建配置属性对象
    Properties properties = new Properties(); // 创建一个新的Properties对象用于存储配置属性
    properties.putAll(JdbcEnv.getProperties(testName)); // 从JdbcEnv获取指定测试名称的基础配置属性并全部添加到properties中
    properties.setProperty(DatabaseConfig.TRANSACTION_MANAGER, JdbcConfig.TRANSACTION_MANAGER_NAME); // 设置事务管理器配置为JDBC事务管理器名称
    return properties; // 返回配置好的Properties对象
  }

  @Disabled("JDBC transactions don't support getState()")
  @Override
  @Test
  public void getState_forSuccessfulTransaction_ShouldReturnCommittedState() {} // 禁用的测试方法：验证成功事务获取状态应返回已提交状态（JDBC事务不支持getState功能）

  @Disabled("JDBC transactions don't support getState()")
  @Override
  @Test
  public void getState_forFailedTransaction_ShouldReturnAbortedState() {} // 禁用的测试方法：验证失败事务获取状态应返回已中止状态（JDBC事务不支持getState功能）

  @Disabled("JDBC transactions don't support abort()")
  @Override
  @Test
  public void abort_forOngoingTransaction_ShouldAbortCorrectly() {} // 禁用的测试方法：验证中止进行中的事务应正确中止（JDBC事务不支持abort功能）

  @Disabled("JDBC transactions don't support rollback()")
  @Override
  @Test
  public void rollback_forOngoingTransaction_ShouldRollbackCorrectly() {} // 禁用的测试方法：验证回滚进行中的事务应正确回滚（JDBC事务不支持rollback功能）
}
