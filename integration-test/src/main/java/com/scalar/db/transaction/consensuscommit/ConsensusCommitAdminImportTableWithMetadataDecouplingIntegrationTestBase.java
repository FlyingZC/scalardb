package com.scalar.db.transaction.consensuscommit;

import java.util.HashMap;
import java.util.Map;

public abstract class ConsensusCommitAdminImportTableWithMetadataDecouplingIntegrationTestBase // 这是一个抽象测试基类，用于测试Consensus Commit模式下启用事务元数据解耦特性的表导入功能，继承自ConsensusCommitAdminImportTableIntegrationTestBase基类
    extends ConsensusCommitAdminImportTableIntegrationTestBase {

  @Override
  protected String getTestName() { // 获取测试名称，用于标识当前测试用例的名称
    return "tx_cc_import_decoupling"; // 返回测试名称字符串，表示这是Consensus Commit导入表且启用了元数据解耦的测试
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建选项配置，用于在创建表时设置特定的配置参数
    Map<String, String> options = new HashMap<>(super.getCreationOptions()); // 创建一个新的HashMap对象，并复制父类的创建选项作为基础配置
    options.put("transaction-metadata-decoupling", "true"); // 设置事务元数据解耦选项为true，启用元数据与业务数据的分离存储机制
    return options; // 返回配置好的创建选项Map，供表创建时使用
  }

  @Override
  protected String getImportedTableName(String table) { // 获取导入表的名称，用于确定导入后的表名
    return table + "_scalardb"; // 在原表名后追加"_scalardb"后缀，生成导入后的新表名
  }
}
