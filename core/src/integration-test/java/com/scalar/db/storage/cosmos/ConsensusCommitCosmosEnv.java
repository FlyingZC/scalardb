package com.scalar.db.storage.cosmos; // 定义包路径，表示该类属于Cosmos存储适配器的测试环境配置模块

import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils; // 导入共识提交事务测试工具类，用于提供测试配置辅助方法
import java.util.Map; // 导入Map接口，用于存储键值对形式的配置选项
import java.util.Properties; // 导入Properties类，用于存储和传递数据库配置属性

public final class ConsensusCommitCosmosEnv { // Cosmos数据库的共识提交事务测试环境配置类，提供测试所需的属性配置和创建选项
  private ConsensusCommitCosmosEnv() {} // 私有构造函数，防止实例化，该类仅作为工具类提供静态方法

  public static Properties getProperties(String testName) { // 获取共识提交事务测试所需的数据库属性配置，参数testName用于区分不同测试的命名空间
    Properties properties = CosmosEnv.getProperties(testName); // 从Cosmos基础环境配置中获取基础属性配置，包含Cosmos数据库连接信息

    // Add testName as a coordinator schema suffix // 将测试名称作为协调器命名空间的唯一后缀，确保不同测试使用独立的协调器表
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用工具类方法，将测试名称后缀添加到协调器命名空间配置中，实现测试隔离

    return ConsensusCommitTestUtils.loadConsensusCommitProperties(properties); // 加载并返回完整的共识提交事务属性配置，包含协调器、元数据等所有必要配置
  }

  public static Map<String, String> getCreationOptions() { // 获取Cosmos数据库表创建时的选项配置，用于控制表的行为和特性
    return CosmosEnv.getCreationOptions(); // 返回从Cosmos基础环境配置中获取的表创建选项，确保与基础环境配置保持一致
  }
}
