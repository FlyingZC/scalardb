package com.scalar.db.transaction.consensuscommit; // 声明包名，位于consensuscommit事务模块下

import com.scalar.db.api.TwoPhaseCommitTransactionIntegrationTestBase; // 导入两阶段提交事务集成测试基类
import java.util.Properties; // 导入Java Properties类用于配置属性管理

public abstract class TwoPhaseConsensusCommitIntegrationTestBase // 两阶段提交一致性提交集成测试基类，为基于一致性协议的两阶段提交事务提供测试框架，继承自TwoPhaseCommitTransactionIntegrationTestBase以复用两阶段提交测试逻辑
    extends TwoPhaseCommitTransactionIntegrationTestBase { // 继承两阶段提交事务集成测试基类

  @Override // 重写父类方法
  protected String getTestName() { // 获取测试名称，用于标识当前测试的类型
    return "tx_2pcc"; // 返回两阶段提交一致性提交的测试名称标识
  }

  @Override // 重写父类方法
  protected final Properties getProperties1(String testName) { // 获取第一个测试实例的配置属性，final修饰禁止子类重写
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置属性
    properties.putAll(getProps1(testName)); // 将通过getProps1方法获取的基础配置属性全部添加到properties对象中

    // Add testName as a coordinator namespace suffix // 将测试名称作为协调器命名空间的后缀，确保不同测试使用独立的协调器命名空间
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用工具类方法为协调器命名空间添加测试名称后缀，避免测试间的命名冲突

    return properties; // 返回配置好的Properties对象
  }

  @Override // 重写父类方法
  protected final Properties getProperties2(String testName) { // 获取第二个测试实例的配置属性，final修饰禁止子类重写
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置属性
    properties.putAll(getProps2(testName)); // 将通过getProps2方法获取的基础配置属性全部添加到properties对象中

    // Add testName as a coordinator namespace suffix // 将测试名称作为协调器命名空间的后缀，确保不同测试使用独立的协调器命名空间
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用工具类方法为协调器命名空间添加测试名称后缀，避免测试间的命名冲突

    return properties; // 返回配置好的Properties对象
  }

  protected abstract Properties getProps1(String testName); // 抽象方法，要求子类实现以提供第一个测试实例的基础配置属性，参数testName用于标识当前测试

  protected Properties getProps2(String testName) { // 获取第二个测试实例的配置属性，默认实现复用第一个测试实例的配置
    return getProps1(testName); // 直接调用getProps1方法返回相同的配置属性，子类可以重写此方法提供不同的配置
  }
}