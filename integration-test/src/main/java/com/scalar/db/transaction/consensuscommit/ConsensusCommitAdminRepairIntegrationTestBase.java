package com.scalar.db.transaction.consensuscommit; // 包声明，定义ConsensusCommit事务模块的测试基类所在的包路径

import com.scalar.db.api.DistributedTransactionAdminRepairIntegrationTestBase; // 导入分布式事务管理员修复集成测试基类，提供测试基础设施
import java.util.Properties; // 导入Java标准库的Properties类，用于配置属性管理

public abstract class ConsensusCommitAdminRepairIntegrationTestBase // 抽象基类，用于ConsensusCommit协议的事务管理员修复功能集成测试，继承自分布式事务管理员修复测试基类
    extends DistributedTransactionAdminRepairIntegrationTestBase { // 继承分布式事务管理员修复集成测试基类，复用测试框架的基础功能

  @Override // 重写父类方法，提供ConsensusCommit特定的属性配置逻辑
  protected final Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称生成包含ConsensusCommit配置的Properties对象
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置属性
    properties.putAll(getProps(testName)); // 将子类提供的测试属性复制到properties对象中

    // Add testName as a coordinator namespace suffix // 将测试名称添加为协调器命名空间后缀，确保不同测试使用独立的协调器命名空间
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用ConsensusCommit工具类方法，为协调器命名空间添加测试名称后缀以避免测试间冲突

    return properties; // 返回配置好的Properties对象供测试使用
  } // 方法结束

  protected abstract Properties getProps(String testName); // 抽象方法，要求子类实现以提供特定于测试的属性配置，testName参数用于区分不同测试场景
} // 类定义结束
