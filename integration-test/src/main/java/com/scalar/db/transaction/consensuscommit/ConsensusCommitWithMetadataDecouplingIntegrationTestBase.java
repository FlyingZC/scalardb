package com.scalar.db.transaction.consensuscommit;

import java.util.HashMap;
import java.util.Map;

public abstract class ConsensusCommitWithMetadataDecouplingIntegrationTestBase extends ConsensusCommitIntegrationTestBase { // 集成测试基类，专门用于测试ConsensusCommit在事务元数据解耦模式下的功能，继承自ConsensusCommitIntegrationTestBase以复用通用测试逻辑

  @Override
  protected String getTestName() { // 获取测试名称，用于标识当前测试套件为事务元数据解耦模式测试
    return "tx_cc_decoupling"; // 返回测试名称标识符，表示这是使用事务元数据解耦功能的ConsensusCommit测试
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取创建选项配置，用于初始化ConsensusCommitManager时指定事务元数据解耦功能
    Map<String, String> options = new HashMap<>(super.getCreationOptions()); // 创建选项Map并继承父类的默认配置，确保基础功能配置得以保留
    options.put("transaction-metadata-decoupling", "true"); // 设置事务元数据解耦选项为true，启用元数据解耦功能以支持独立管理事务元数据表
    return options; // 返回配置完成的选项Map，用于ConsensusCommitManager的初始化
  }
}
