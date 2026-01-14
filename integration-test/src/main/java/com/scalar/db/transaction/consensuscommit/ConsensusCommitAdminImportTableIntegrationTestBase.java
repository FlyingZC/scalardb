package com.scalar.db.transaction.consensuscommit; // 定义包名，所属的包为com.scalar.db.transaction.consensuscommit，这是scalardb框架中基于共识提交机制的分布式事务实现包

import com.scalar.db.api.DistributedTransactionAdminImportTableIntegrationTestBase; // 导入分布式事务管理员导入表集成测试基类，用于提供测试基础设施和通用测试方法
import java.util.Properties; // 导入Java标准库的Properties类，用于存储和管理键值对形式的配置属性

public abstract class ConsensusCommitAdminImportTableIntegrationTestBase // 这是一个抽象基类，用于测试ConsensusCommit事务管理器的管理员导入表功能，继承自分布式事务管理员导入表集成测试基类，为具体的ConsensusCommit存储实现（如Cassandra、JDBC等）提供统一的测试框架
    extends DistributedTransactionAdminImportTableIntegrationTestBase { // 继承分布式事务管理员导入表集成测试基类，复用其测试基础设施和通用测试方法

  @Override // 重写父类方法，提供ConsensusCommit特定的测试名称
  protected String getTestName() { // 获取当前测试的名称，用于标识测试配置和资源
    return "tx_cc_import"; // 返回固定的测试名称字符串"tx_cc_import"，表示这是ConsensusCommit事务的导入表测试
  } // 方法结束，返回测试名称

  @Override // 重写父类方法，提供ConsensusCommit特定的属性配置
  protected final Properties getProperties(String testName) { // 获取测试所需的配置属性，参数testName为测试名称，返回值为包含所有配置的Properties对象
    Properties properties = new Properties(); // 创建一个新的Properties对象，用于存储配置属性
    properties.putAll(getProps(testName)); // 调用抽象方法getProps获取基础配置属性，并将其全部添加到properties对象中

    // Add testName as a coordinator namespace suffix // 添加测试名称作为协调器命名空间的后缀，以避免不同测试之间的命名冲突
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 使用ConsensusCommitTestUtils工具类将testName作为后缀添加到协调器命名空间配置中，确保每个测试使用独立的协调器命名空间

    return properties; // 返回配置好的Properties对象，包含所有必要的ConsensusCommit事务配置
  } // 方法结束，返回配置属性

  protected abstract Properties getProps(String testName); // 抽象方法，要求子类实现以获取特定存储实现的基础配置属性，参数testName为测试名称，返回值为包含基础配置的Properties对象
} // 类定义结束，这是一个抽象基类，为ConsensusCommit事务的导入表功能提供测试框架
