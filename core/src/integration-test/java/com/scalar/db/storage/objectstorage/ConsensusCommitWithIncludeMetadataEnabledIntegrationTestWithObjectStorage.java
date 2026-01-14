package com.scalar.db.storage.objectstorage; // 声明包名，该类位于objectstorage存储实现包下

import com.scalar.db.transaction.consensuscommit.ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase; // 导入基础测试类，提供启用元数据包含功能的共识提交事务测试框架
import java.util.Properties; // 导入Properties类，用于配置数据库连接参数

public class ConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithObjectStorage // 这是一个集成测试类，用于验证在启用元数据包含功能时，基于ObjectStorage的共识提交事务的正确性，继承自基础测试类以复用测试逻辑
    extends ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 继承基础测试类，获得所有测试用例和测试工具方法

  @Override // 重写父类方法，提供ObjectStorage特定的配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取ObjectStorage环境的配置属性，包含连接信息、认证凭证等测试所需参数
    return ConsensusCommitObjectStorageEnv.getProperties(testName); // 调用ObjectStorage环境工具类获取配置，返回包含数据库连接参数的Properties对象
  } // 方法结束
} // 类定义结束
