package com.scalar.db.storage.cosmos; // 定义包路径，表示该类属于Cosmos存储适配器的集成测试模块

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase; // 导入两阶段共识提交事务启用元数据包含功能的集成测试基类，提供通用的测试逻辑和验证方法
import java.util.Map; // 导入Map接口，用于存储键值对形式的数据库表创建选项配置
import java.util.Properties; // 导入Properties类，用于存储和传递数据库连接属性配置

public class TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithCosmos // Cosmos数据库的两阶段共识提交事务启用元数据包含功能的集成测试类，继承自基类并提供Cosmos特定的配置实现
    extends TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 继承基类，复用所有测试用例和验证逻辑，仅需提供Cosmos特定的配置方法

  @Override // 重写父类方法，提供Cosmos数据库特定的属性配置
  protected Properties getProperties(String testName) { // 获取两阶段共识提交事务测试所需的Cosmos数据库属性配置，参数testName用于区分不同测试的命名空间以实现测试隔离
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用Cosmos环境配置工具类获取完整的属性配置，包含Cosmos连接信息、协调器配置、元数据包含设置等
  }

  @Override // 重写父类方法，提供Cosmos数据库特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取Cosmos数据库表创建时的选项配置，用于控制表的行为特性如吞吐量、索引等
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 调用Cosmos环境配置工具类获取表创建选项，确保与Cosmos环境配置保持一致
  }
}
