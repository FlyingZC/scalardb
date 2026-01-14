package com.scalar.db.storage.cassandra; // Cassandra存储相关的集成测试包

import com.scalar.db.api.DistributedStorageMutationAtomicityUnitIntegrationTestBase; // 导入分布式存储变更原子性单元集成测试基类
import java.util.Collections; // 导入Java集合工具类
import java.util.Map; // 导入Map接口
import java.util.Properties; // 导入Properties配置类

public class CassandraMutationAtomicityUnitIntegrationTest // Cassandra存储的变更原子性单元集成测试类，用于验证Cassandra存储实现的原子性保证
    extends DistributedStorageMutationAtomicityUnitIntegrationTestBase { // 继承自分布式存储变更原子性单元集成测试基类，复用通用测试逻辑

  @Override // 重写父类方法，提供Cassandra特定的测试属性配置
  protected Properties getProperties(String testName) { // 获取测试用例所需的Cassandra连接配置属性，testName参数用于标识当前测试名称
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取测试环境配置属性，包含Cassandra连接信息等
  }

  @Override // 重写父类方法，提供Cassandra特定的表创建选项配置
  protected Map<String, String> getCreationOptions() { // 获取创建Cassandra表时所需的配置选项，用于控制表的存储特性
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含复制因子的配置映射，设置为1表示单副本，适合集成测试环境
  }
} // 类定义结束，该测试类主要验证Cassandra存储在变更操作时的原子性保证能力
