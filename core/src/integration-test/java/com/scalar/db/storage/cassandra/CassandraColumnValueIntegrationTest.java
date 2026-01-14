package com.scalar.db.storage.cassandra;

import com.scalar.db.api.DistributedStorageColumnValueIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class CassandraColumnValueIntegrationTest // Cassandra存储列值集成测试类，用于验证Cassandra存储引擎对各种数据类型列值的支持情况，继承自分布式存储列值集成测试基类
    extends DistributedStorageColumnValueIntegrationTestBase {
  @Override // 重写父类方法，提供测试环境所需的Cassandra配置属性
  protected Properties getProperties(String testName) { // 获取Cassandra测试环境的属性配置，参数testName用于标识测试用例名称
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取指定测试名称的配置属性，包含连接信息等
  }

  @Override // 重写父类方法，提供创建表时的配置选项
  protected Map<String, String> getCreationOptions() { // 获取创建Cassandra表时的配置选项，用于设置表的复制因子等参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回包含复制因子的配置映射，设置为1表示单副本，适用于测试环境
  }

  @Override // 重写父类方法，判断是否支持时间戳类型
  protected boolean isTimestampTypeSupported() { // 检查Cassandra存储引擎是否支持时间戳数据类型
    return false; // 返回false表示Cassandra不支持时间戳类型，该测试将跳过相关测试用例
  }
}
