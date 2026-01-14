package com.scalar.db.transaction.consensuscommit;

import java.util.HashMap;
import java.util.Map;

public abstract class ConsensusCommitImportTableWithMetadataDecouplingIntegrationTestBase extends ConsensusCommitImportTableIntegrationTestBase { // 抽象测试基类，用于测试在启用事务元数据解耦配置下的Consensus Commit导入表功能，继承自ConsensusCommitImportTableIntegrationTestBase以复用基础测试逻辑

  @Override
  protected String getTestName() { // 重写获取测试名称的方法，返回当前测试的标识名称
    return "cc_import_decoupling"; // 返回测试名称字符串，标识这是Consensus Commit导入表与元数据解耦的集成测试
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 重写获取创建选项的方法，返回启用事务元数据解耦的配置选项
    Map<String, String> options = new HashMap<>(super.getCreationOptions()); // 调用父类方法获取基础创建选项，并使用HashMap复制一份以避免修改父类返回的Map
    options.put("transaction-metadata-decoupling", "true"); // 设置事务元数据解耦配置为true，启用元数据与业务数据的解耦存储模式
    return options; // 返回配置好的创建选项Map，包含启用的元数据解耦配置
  }

  @Override
  protected String getImportedTableName() { // 重写获取导入表名的方法，返回导入后的目标表名称
    return TABLE + "_scalardb"; // 返回导入后的表名，在原表名基础上追加"_scalardb"后缀以标识为Scalardb管理的表
  }
}
