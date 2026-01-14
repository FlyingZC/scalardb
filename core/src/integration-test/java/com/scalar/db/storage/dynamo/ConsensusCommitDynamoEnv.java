package com.scalar.db.storage.dynamo; // 定义包名，位于 DynamoDB 存储实现包下，用于 Consensus Commit 事务测试环境配置

import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils; // 导入 Consensus Commit 测试工具类，提供测试属性配置和命名空间后缀添加功能
import java.util.Map; // 导入 Map 接口，用于返回创建选项的键值对集合
import java.util.Properties; // 导入 Properties 类，用于存储和管理配置属性

public final class ConsensusCommitDynamoEnv { // 定义 Consensus Commit 与 DynamoDB 集成的测试环境配置类，提供静态方法获取测试属性和创建选项
  private ConsensusCommitDynamoEnv() {} // 私有构造函数，防止实例化，该类仅提供静态工具方法

  public static Properties getProperties(String testName) { // 获取测试属性，参数为测试名称，用于生成唯一的协调器命名空间后缀，返回配置好的 Properties 对象
    Properties properties = DynamoEnv.getProperties(testName); // 调用 DynamoEnv 获取基础 DynamoDB 配置属性，传入测试名称以支持多测试隔离

    // Add testName as a coordinator schema suffix // 原英文注释保留，说明将测试名称作为协调器模式后缀
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用测试工具方法，将测试名称添加到协调器命名空间后缀，确保不同测试使用独立的协调器表，避免冲突

    return ConsensusCommitTestUtils.loadConsensusCommitProperties(properties); // 加载并返回完整的 Consensus Commit 配置属性，包含协调器、存储和事务相关配置
  }

  public static Map<String, String> getCreationOptions() { // 获取 DynamoDB 表创建选项，返回包含创建配置的键值对映射，用于测试表的初始化
    return DynamoEnv.getCreationOptions(); // 委托给 DynamoEnv 获取创建选项，复用 DynamoDB 的表创建配置，如计费模式、容量模式等
  }
}
