package com.scalar.db.storage.cassandra;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdmin;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitAdminRepairIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitAdminRepairIntegrationTestWithCassandra extends ConsensusCommitAdminRepairIntegrationTestBase { // 测试类：针对Cassandra存储后端的ConsensusCommit管理器修复功能的集成测试，继承自基础测试类，用于验证事务元数据修复机制在Cassandra环境中的正确性和可靠性

  @Override
  protected Properties getProps(String testName) { // 方法：获取指定测试名称对应的Cassandra配置属性，从CassandraEnv环境中提取测试所需的连接和配置参数
    return CassandraEnv.getProperties(testName);
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 方法：获取Cassandra命名空间创建选项，设置复制因子为1以确保测试环境的数据一致性
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1");
  }

  @Override
  protected void initialize(String testName) { // 方法：初始化测试环境，创建Cassandra集群管理器、存储管理器和ConsensusCommit管理器实例，确保测试基础设施就绪
    Properties properties = getProperties(testName);
    ClusterManager clusterManager = new ClusterManager(new DatabaseConfig(properties));
    // Share the ClusterManager so that the keyspace metadata stay consistent between the Admin and AdminTestUtils
    storageAdmin = new CassandraAdmin(clusterManager, new DatabaseConfig(properties));
    admin = new ConsensusCommitAdmin(storageAdmin, new DatabaseConfig(properties));
    adminTestUtils = new CassandraAdminTestUtils(getProperties(testName), clusterManager);
  }

  @Override
  protected boolean isTimestampTypeSupported() { // 方法：判断Cassandra存储后端是否支持时间戳类型，返回false表示不支持，这是Cassandra特有的类型限制
    return false;
  }
}
