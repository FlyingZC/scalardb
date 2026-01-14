package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitWithIncludeMetadataEnabledIntegrationTestWithCassandra extends ConsensusCommitWithIncludeMetadataEnabledIntegrationTestBase { // ConsensusCommit启用元数据包含功能的Cassandra集成测试类，继承自基础测试类，用于验证在Cassandra存储上启用元数据包含功能后的分布式事务行为，包括事务元数据列的可见性、投影查询等功能的正确性
  @Override // 重写父类方法，提供Cassandra特定的测试属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置的抽象方法实现，参数testName用于标识测试场景，返回包含Cassandra连接配置和ConsensusCommit事务配置的Properties对象，通过ConsensusCommitCassandraEnv工厂方法获取
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用Cassandra环境配置工具类获取测试属性，包含Cassandra连接信息、协调器命名空间、事务配置等完整测试环境设置
  }

  @Override // 重写父类方法，提供Cassandra特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建表的选项配置的抽象方法实现，返回包含Cassandra特定配置参数的Map对象，主要用于设置表的复制因子等存储层相关参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 创建包含单个键值对的不可变Map，设置Cassandra复制因子为1，表示单副本存储，适用于测试环境以减少资源消耗并提高测试速度
  }
}