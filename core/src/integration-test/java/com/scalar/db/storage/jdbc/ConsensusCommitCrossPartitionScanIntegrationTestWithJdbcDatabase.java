package com.scalar.db.storage.jdbc; // 指定当前类所在的包路径，属于JDBC存储模块

import com.scalar.db.transaction.consensuscommit.ConsensusCommitCrossPartitionScanIntegrationTestBase; // 导入跨分区扫描集成测试的基类，提供测试框架和通用测试方法
import java.util.Properties; // 导入Java Properties类，用于存储配置属性

public class ConsensusCommitCrossPartitionScanIntegrationTestWithJdbcDatabase // 基于JDBC数据库的共识提交跨分区扫描集成测试类，继承自基类并使用JDBC环境进行测试
    extends ConsensusCommitCrossPartitionScanIntegrationTestBase { // 继承跨分区扫描集成测试基类，复用其测试逻辑和断言

  @Override // 重写父类方法，提供JDBC环境的特定配置
  protected Properties getProps(String testName) { // 获取测试所需的属性配置，参数testName用于标识当前测试名称
    return ConsensusCommitJdbcEnv.getProperties(testName); // 返回由JDBC环境工具类生成的属性配置，包含数据库连接信息和共识提交相关配置
  } // 方法结束，返回配置属性
} // 类定义结束，这是一个轻量级的测试实现类，主要职责是提供JDBC环境的配置
