package com.scalar.db.storage.cosmos; // 定义包路径，表示该类属于Cosmos存储适配器的集成测试模块

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitSpecificIntegrationTestBase; // 导入两阶段共识提交事务的特定集成测试基类，提供测试框架和通用测试方法
import java.util.Map; // 导入Map接口，用于存储键值对形式的表创建选项配置
import java.util.Properties; // 导入Properties类，用于存储和传递数据库连接配置属性

public class TwoPhaseConsensusCommitSpecificIntegrationTestWithCosmos // Cosmos数据库的两阶段共识提交事务特定集成测试类，继承自基类以测试Cosmos存储适配器上的两阶段提交功能
    extends TwoPhaseConsensusCommitSpecificIntegrationTestBase { // 继承两阶段共识提交事务的特定集成测试基类，复用测试逻辑和断言方法

  @Override // 重写基类的getProperties1方法，提供Cosmos数据库的配置属性
  protected Properties getProperties1(String testName) { // 获取第一个数据库实例的配置属性，参数testName用于区分不同测试的命名空间
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用Cosmos环境配置工具类获取完整的数据库属性配置，包含连接信息、协调器配置等
  } // 方法结束，返回配置属性对象

  @Override // 重写基类的getCreationOptions方法，提供Cosmos数据库的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取Cosmos数据库表创建时的选项配置，用于控制表的行为和特性
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 调用Cosmos环境配置工具类获取表创建选项，确保与基础环境配置保持一致
  } // 方法结束，返回表创建选项映射
} // 类定义结束
