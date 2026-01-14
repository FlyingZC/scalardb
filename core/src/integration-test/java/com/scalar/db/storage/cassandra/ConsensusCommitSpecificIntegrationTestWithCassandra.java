package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitSpecificIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitSpecificIntegrationTestWithCassandra // Cassandra存储实现的ConsensusCommit特定集成测试类，继承自ConsensusCommitSpecificIntegrationTestBase基类，用于测试Cassandra存储后端在ConsensusCommit协议下的特定功能
    extends ConsensusCommitSpecificIntegrationTestBase {

  @Override // 重写父类方法，用于获取测试属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置的方法，参数testName为测试名称，返回Properties对象包含Cassandra连接配置等
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用Cassandra环境配置工具类获取指定测试名称的属性配置
  }

  @Override // 重写父类方法，用于获取表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项的方法，返回包含创建选项的Map集合
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含复制因子配置的单元素Map，设置Cassandra表复制因子为1
  }
}
