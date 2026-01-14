package com.scalar.db.storage.cosmos; // 定义包路径，表示该类属于Cosmos存储适配器的集成测试模块

import com.scalar.db.transaction.consensuscommit.ConsensusCommitSpecificIntegrationTestBase; // 导入共识提交事务特定集成测试基类，提供通用的测试用例模板和测试基础设施
import java.util.Map; // 导入Map接口，用于存储键值对形式的数据库表创建选项
import java.util.Properties; // 导入Properties类，用于存储和传递数据库配置属性

public class ConsensusCommitSpecificIntegrationTestWithCosmos // Cosmos数据库的共识提交事务特定集成测试类，继承自通用测试基类，实现Cosmos存储适配器特有的配置逻辑
    extends ConsensusCommitSpecificIntegrationTestBase { // 继承共识提交事务特定集成测试基类，获得所有标准测试用例和测试基础设施

  @Override // 覆盖基类方法，提供Cosmos数据库特定的属性配置
  protected Properties getProperties(String testName) { // 获取共识提交事务测试所需的数据库属性配置，参数testName用于区分不同测试并实现测试隔离
    return ConsensusCommitCosmosEnv.getProperties(testName); // 调用Cosmos环境配置工具类获取包含Cosmos连接信息、协调器配置等的完整属性对象
  }

  @Override // 覆盖基类方法，提供Cosmos数据库特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取Cosmos数据库表创建时的选项配置，用于控制表的吞吐量、索引等特性
    return ConsensusCommitCosmosEnv.getCreationOptions(); // 调用Cosmos环境配置工具类获取表创建选项，确保与Cosmos环境配置保持一致
  }
}
