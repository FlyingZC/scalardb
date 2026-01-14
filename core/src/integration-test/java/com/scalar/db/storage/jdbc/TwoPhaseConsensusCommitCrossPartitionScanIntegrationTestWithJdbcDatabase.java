package com.scalar.db.storage.jdbc; // JDBC 存储实现包，包含基于 JDBC 数据库的存储适配器和相关测试类

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitCrossPartitionScanIntegrationTestBase; // 导入两阶段提交共识提交跨分区扫描集成测试基类，定义了跨分区扫描的测试用例模板
import java.util.Properties; // 导入 Java Properties 类，用于存储配置属性

public class TwoPhaseConsensusCommitCrossPartitionScanIntegrationTestWithJdbcDatabase // 针对 JDBC 数据库的两阶段提交共识提交跨分区扫描集成测试类，继承自抽象基类并提供 JDBC 特定的配置实现，用于验证在 JDBC 存储上两阶段提交事务的跨分区扫描功能正确性
    extends TwoPhaseConsensusCommitCrossPartitionScanIntegrationTestBase { // 继承两阶段提交共识提交跨分区扫描集成测试基类，复用基类中定义的测试用例和测试逻辑

  @Override // 重写父类方法，提供 JDBC 数据库特定的配置属性获取逻辑
  protected Properties getProps1(String testName) { // 获取第一个事务管理器的配置属性，参数 testName 为测试名称，用于区分不同测试的配置空间，返回包含 JDBC 配置和共识提交配置的 Properties 对象
    return ConsensusCommitJdbcEnv.getProperties(testName); // 调用 JDBC 共识提交环境配置类的静态方法获取配置属性，该方法会返回包含数据库连接信息、协调器配置、事务隔离级别等完整配置
  } // 方法结束，返回配置属性供父类测试用例使用
} // 类定义结束，该类作为 JDBC 存储的两阶段提交跨分区扫描测试实现，所有测试逻辑由父类基类提供
