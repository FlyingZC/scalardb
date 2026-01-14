package com.scalar.db.storage.cosmos; // 定义包路径，表示该类属于Cosmos存储适配器的测试模块

import com.scalar.db.transaction.consensuscommit.ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase; // 导入基类，该基类包含了启用元数据功能的共识提交事务集成测试的核心逻辑和测试用例
import java.util.Map; // 导入Map接口，用于存储和传递表创建选项的键值对配置
import java.util.Properties; // 导入Properties类，用于存储和传递数据库连接配置属性

public class ConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithCosmos // Cosmos数据库的共识提交事务集成测试类，专门用于测试启用元数据包含功能时的场景，继承自基类以复用测试逻辑
    extends ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 继承基类，获得所有测试用例和测试生命周期管理方法，专注于Cosmos存储的适配实现

  @Override // 重写父类方法，提供Cosmos特定的属性配置实现
  protected Properties getProperties(String testName) { // 获取测试所需的数据库属性配置，参数testName用于区分不同测试实例，确保测试隔离
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用Cosmos环境配置工具类，返回包含Cosmos连接信息、协调器配置和元数据启用设置的完整属性对象
  }

  @Override // 重写父类方法，提供Cosmos特定的表创建选项实现
  protected Map<String, String> getCreationOptions() { // 获取创建数据库表时所需的配置选项，这些选项控制表的性能、索引等特性
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 调用Cosmos环境配置工具类，返回Cosmos数据库特定的表创建选项配置
  }
}