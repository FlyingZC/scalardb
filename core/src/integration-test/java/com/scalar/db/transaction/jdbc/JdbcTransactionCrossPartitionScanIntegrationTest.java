package com.scalar.db.transaction.jdbc;

import com.scalar.db.api.DistributedTransactionCrossPartitionScanIntegrationTestBase;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.jdbc.JdbcConfig;
import com.scalar.db.storage.jdbc.JdbcEnv;
import java.util.Properties;

public class JdbcTransactionCrossPartitionScanIntegrationTest // JDBC事务跨分区扫描集成测试类，继承自分布式事务跨分区扫描测试基类，用于验证在JDBC存储实现下事务跨分区扫描功能的正确性
    extends DistributedTransactionCrossPartitionScanIntegrationTestBase {

  @Override
  protected String getTestName() { // 获取测试名称，用于标识当前测试实例，返回JDBC事务测试的标识符
    return "tx_jdbc"; // 返回JDBC事务测试的名称标识符，用于配置和日志记录
  }

  @Override
  protected Properties getProperties(String testName) { // 获取测试配置属性，用于构建数据库配置对象，参数testName为测试名称
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置属性
    properties.putAll(JdbcEnv.getProperties(testName)); // 从JdbcEnv获取JDBC环境的基础配置属性并添加到properties中，包括数据库连接信息等
    properties.setProperty(DatabaseConfig.TRANSACTION_MANAGER, JdbcConfig.TRANSACTION_MANAGER_NAME); // 设置事务管理器类型为JDBC事务管理器，确保使用JDBC事务实现
    return properties; // 返回完整的配置属性对象，包含JDBC连接和事务管理器配置
  }
}
