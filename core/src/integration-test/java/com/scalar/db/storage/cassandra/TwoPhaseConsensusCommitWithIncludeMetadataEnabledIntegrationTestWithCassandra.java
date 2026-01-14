package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithCassandra // 两阶段共识提交集成测试类，专门针对启用元数据包含功能的Cassandra存储实现进行测试，继承自基础测试类以复用两阶段提交协议的测试逻辑
    extends TwoPhaseConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // 继承基础测试类，该类提供了两阶段共识提交协议的核心测试用例，包括元数据包含功能的各种场景验证
  @Override // 重写父类方法，提供Cassandra特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试配置属性，参数testName用于标识当前测试名称，返回的Properties包含Cassandra连接参数、共识提交配置等
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用Cassandra环境工具类获取测试属性，包括接触点、端口、密钥空间等配置
  } // 方法结束，返回Cassandra环境配置属性

  @Override // 重写父类方法，提供Cassandra特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建时的选项配置，返回键值对映射，用于控制Cassandra表的创建参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回单例映射，设置Cassandra复制因子为1，表示数据在单节点复制，适用于测试环境
  } // 方法结束，返回表创建选项配置
} // 类定义结束，这是一个轻量级的测试适配器类，主要职责是提供Cassandra特定的配置参数
