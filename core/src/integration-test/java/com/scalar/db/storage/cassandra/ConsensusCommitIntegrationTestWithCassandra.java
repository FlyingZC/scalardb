package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.consensuscommit.ConsensusCommitIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class ConsensusCommitIntegrationTestWithCassandra // 基于Cassandra存储实现的ConsensusCommit集成测试类，继承自ConsensusCommitIntegrationTestBase基类，用于测试分布式事务在Cassandra上的正确性和一致性
    extends ConsensusCommitIntegrationTestBase {
  @Override // 重写父类方法，获取测试用的配置属性对象
  protected Properties getProps(String testName) { // 获取指定测试名称对应的Cassandra环境配置属性，包含连接信息、一致性设置等测试所需的配置参数
    return ConsensusCommitCassandraEnv.getProperties(testName); // 调用ConsensusCommitCassandraEnv工具类的静态方法，根据测试名称获取预配置的Cassandra连接属性和ConsensusCommit相关配置
  }

  @Override // 重写父类方法，获取表创建时的额外选项
  protected Map<String, String> getCreationOptions() { // 获取创建数据库表时所需的配置选项，用于控制表的存储属性和复制策略
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回单元素映射，设置Cassandra表的复制因子为1，表示数据只在单节点复制，适用于单节点测试环境
  }

  @Override // 重写父类方法，判断是否支持时间戳类型
  protected boolean isTimestampTypeSupported() { // 检查当前存储实现是否支持时间戳数据类型，用于决定是否跳过相关的时间戳类型测试用例
    return false; // 返回false表示Cassandra存储实现不支持时间戳类型，测试框架会据此跳过时间戳相关的测试验证
  }
}
