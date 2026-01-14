package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitTestUtils;
import java.util.Properties;

public final class ConsensusCommitCassandraEnv { // 用于ConsensusCommit与Cassandra集成的测试环境配置类，提供测试所需的属性配置，继承自CassandraEnv并添加一致性提交事务相关配置
  private ConsensusCommitCassandraEnv() {} // 私有构造函数，防止实例化，该类仅作为工具类提供静态方法

  public static Properties getProperties(String testName) { // 获取测试属性配置的方法，参数testName用于区分不同测试场景，返回包含Cassandra和ConsensusCommit完整配置的Properties对象
    Properties properties = CassandraEnv.getProperties(testName); // 从CassandraEnv获取基础Cassandra存储配置，包含连接信息、命名空间等

    // Add testName as a coordinator schema suffix // 将测试名称添加到协调器命名空间后缀，确保不同测试使用独立的协调器表，避免测试间数据冲突
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 调用工具类方法，将testName作为后缀添加到协调器命名空间配置中，实现测试隔离

    return ConsensusCommitTestUtils.loadConsensusCommitProperties(properties); // 加载并返回完整的ConsensusCommit配置，包含事务相关配置如隔离级别、重试策略等
  }
}
