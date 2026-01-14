package com.scalar.db.storage.jdbc; // 指定该类所在的包路径，属于JDBC存储模块的测试包

import com.scalar.db.transaction.consensuscommit.ConsensusCommitIntegrationTestBase; // 导入ConsensusCommit集成测试的基类，提供基础的分布式事务测试逻辑
import java.util.Properties; // 导入Java标准库的Properties类，用于配置属性管理

public class ConsensusCommitIntegrationTestWithJdbcDatabase // 该类是ConsensusCommit集成测试在JDBC数据库环境下的具体实现类，继承自基类以复用测试逻辑
    extends ConsensusCommitIntegrationTestBase { // 继承ConsensusCommit集成测试基类，获得所有分布式事务测试用例

  @Override // 重写父类的抽象方法，提供JDBC数据库特定的属性配置
  protected Properties getProps(String testName) { // 获取测试所需的属性配置，参数testName用于标识不同的测试用例，确保测试隔离
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用JDBC环境的工具类方法，获取包含JDBC连接配置和ConsensusCommit事务配置的Properties对象
  } // 方法结束，返回配置好的Properties对象供基类使用
} // 类定义结束，该类仅负责提供JDBC环境的配置，所有测试逻辑由基类提供