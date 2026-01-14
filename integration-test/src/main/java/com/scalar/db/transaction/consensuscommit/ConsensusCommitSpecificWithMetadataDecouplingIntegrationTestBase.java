package com.scalar.db.transaction.consensuscommit;

import java.util.HashMap;
import java.util.Map;

public abstract class ConsensusCommitSpecificWithMetadataDecouplingIntegrationTestBase extends ConsensusCommitSpecificIntegrationTestBase { // 抽象测试基类，专门用于测试ConsensusCommit在事务元数据解耦模式下的特定功能，继承自ConsensusCommitSpecificIntegrationTestBase以复用基础测试逻辑

  @Override
  protected String getTestName() { // 获取测试名称，用于标识当前测试用例的名称，便于测试报告和日志追踪
    return "cc_decoupling"; // 返回测试名称为"cc_decoupling"，表示这是针对ConsensusCommit元数据解耦特性的测试
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取创建选项，用于配置测试环境中的存储或事务管理器的创建参数
    Map<String, String> options = new HashMap<>(super.getCreationOptions()); // 创建选项映射，复制父类的创建选项以保留基础配置
    options.put("transaction-metadata-decoupling", "true"); // 设置事务元数据解耦选项为true，启用元数据解耦模式，将事务元数据与用户数据分离存储
    return options; // 返回配置好的创建选项映射
  }
}
