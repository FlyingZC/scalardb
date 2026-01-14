package com.scalar.db.storage.objectstorage; // 指定该类所在的包路径，位于ObjectStorage存储适配器的测试包下

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitSpecificIntegrationTestBase; // 导入两阶段共识提交特定集成测试基类，提供两阶段事务的测试框架
import java.util.Properties; // 导入Java Properties类，用于存储配置属性

public class TwoPhaseConsensusCommitSpecificIntegrationTestWithObjectStorage // 针对ObjectStorage存储的两阶段共识提交特定集成测试类，继承基类以复用测试逻辑
    extends TwoPhaseConsensusCommitSpecificIntegrationTestBase { // 继承两阶段共识提交特定集成测试基类，获得测试基础设施和通用测试方法

  @Override // 重写父类方法，提供ObjectStorage特定的配置属性
  protected Properties getProperties1(String testName) { // 获取第一个测试实例的配置属性，参数testName为测试名称用于标识不同测试场景
    return ConsensusCommitObjectStorageEnv.getProperties(testName); // 返回通过ConsensusCommitObjectStorageEnv环境类获取的属性配置，包含ObjectStorage连接参数和两阶段提交配置
  } // 方法结束，返回配置属性供测试框架使用
} // 类定义结束，该类专门用于测试ObjectStorage上的两阶段共识提交特定功能
