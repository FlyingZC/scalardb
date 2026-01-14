package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class TwoPhaseConsensusCommitIntegrationTestWithCassandra // 两阶段共识提交在Cassandra存储上的集成测试类，继承自基础测试类，用于验证两阶段提交协议在Cassandra环境下的正确性
    extends TwoPhaseConsensusCommitIntegrationTestBase {
  @Override // 重写父类方法，获取第一个数据库实例的配置属性
  protected Properties getProps1(String testName) { // 参数testName用于标识测试名称，返回Cassandra环境的配置属性
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用Cassandra环境工具类获取配置属性，包含连接信息、共识提交相关配置等
  }

  @Override // 重写父类方法，获取表创建时的选项配置
  protected Map<String, String> getCreationOptions() { // 返回用于创建表的选项映射，包含Cassandra特定的配置参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 设置Cassandra的复制因子为1，表示数据只在单副本上存储，用于测试环境
  }

  @Override // 重写父类方法，判断是否支持时间戳类型
  protected boolean isTimestampTypeSupported() { // 返回是否支持时间戳数据类型的布尔值
    return false; // Cassandra存储在此测试中不支持时间戳类型，返回false
  }
}
