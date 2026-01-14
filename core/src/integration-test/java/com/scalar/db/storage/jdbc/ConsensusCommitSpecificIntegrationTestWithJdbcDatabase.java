package com.scalar.db.storage.jdbc;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitSpecificIntegrationTestBase;
import java.util.Properties;

public class ConsensusCommitSpecificIntegrationTestWithJdbcDatabase extends ConsensusCommitSpecificIntegrationTestBase { // JDBC数据库环境的ConsensusCommit特定功能集成测试类，继承自ConsensusCommitSpecificIntegrationTestBase基类，用于测试JDBC存储适配器在ConsensusCommit协议下的特定功能行为

  @Override
  protected Properties getProperties(String testName) { // 重写基类的getProperties方法，用于获取测试所需的配置属性，参数testName为测试名称，返回包含JDBC数据库连接配置和其他必要参数的Properties对象
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用ConsensusCommitJdbcEnv工具类的getProperties静态方法，根据传入的测试名称获取对应的JDBC环境配置属性，这些属性包括数据库连接URL、用户名、密码等ConsensusCommit协议所需的配置信息
  }
}
