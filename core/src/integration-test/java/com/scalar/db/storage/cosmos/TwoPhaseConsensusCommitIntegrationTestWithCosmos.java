package com.scalar.db.storage.cosmos; // 指定该类所在的包路径，属于Cosmos数据库存储模块的测试包

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitIntegrationTestBase; // 导入两阶段共识提交集成测试基类，提供通用的两阶段提交测试框架
import java.util.Map; // 导入Java集合框架的Map接口，用于存储键值对映射
import java.util.Properties; // 导入Java属性类，用于存储配置属性

public class TwoPhaseConsensusCommitIntegrationTestWithCosmos // 针对Cosmos数据库的两阶段共识提交集成测试类，继承自通用测试基类以复用测试逻辑
    extends TwoPhaseConsensusCommitIntegrationTestBase { // 继承两阶段共识提交集成测试基类，获得通用的测试方法和测试基础设施

  @Override // 重写父类方法，提供Cosmos特定的配置属性
  protected Properties getProps1(String testName) { // 获取第一个测试实例的配置属性，参数testName用于标识具体测试名称
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用Cosmos环境工具类获取测试配置属性，包括数据库连接信息和两阶段提交相关配置
  } // 方法结束

  @Override // 重写父类方法，提供Cosmos特定的创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，返回包含Cosmos特定配置的键值对映射
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 调用Cosmos环境工具类获取创建选项，包括吞吐量、一致性级别等Cosmos配置参数
  } // 方法结束
} // 类定义结束
