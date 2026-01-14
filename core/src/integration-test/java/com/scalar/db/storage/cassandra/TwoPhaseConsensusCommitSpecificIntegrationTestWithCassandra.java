package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.TwoPhaseConsensusCommitSpecificIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class TwoPhaseConsensusCommitSpecificIntegrationTestWithCassandra // 两阶段共识提交特定集成测试的Cassandra实现类，继承自基础测试类，用于在Cassandra存储上执行两阶段提交协议的特定场景集成测试
    extends TwoPhaseConsensusCommitSpecificIntegrationTestBase {

  @Override
  protected Properties getProperties1(String testName) { // 获取第一个测试环境的配置属性，参数testName为测试名称，返回包含Cassandra连接配置的Properties对象
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用Cassandra环境工具类获取测试属性配置
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，返回包含Cassandra特定配置的映射，用于在创建表时指定存储参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 创建单元素映射，设置Cassandra的复制因子为1，表示单副本存储
  }
}
