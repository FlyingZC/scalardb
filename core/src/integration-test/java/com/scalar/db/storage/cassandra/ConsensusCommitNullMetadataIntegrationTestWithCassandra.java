package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitNullMetadataIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitNullMetadataIntegrationTestWithCassandra
    extends ConsensusCommitNullMetadataIntegrationTestBase { // 继承自ConsensusCommitNullMetadataIntegrationTestBase，专门用于测试Cassandra存储后端在ConsensusCommit协议下处理空元数据场景的集成测试类，验证事务元数据为null时的各种恢复和回滚逻辑

  @Override
  protected Properties getProperties(String testName) { // 重写基类方法，获取针对Cassandra存储的测试属性配置，参数testName用于区分不同测试场景以实现测试隔离
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用Cassandra环境配置类获取完整的属性配置，包含Cassandra连接参数、ConsensusCommit事务配置以及测试名称后缀
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 重写基类方法，返回表创建时的额外配置选项，用于控制Cassandra表的存储特性
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含复制因子的配置映射，设置为1表示单副本，用于集成测试环境以简化部署和加速测试
  }
}
