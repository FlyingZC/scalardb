package com.scalar.db.storage.cassandra;

import com.scalar.db.api.DistributedStorageIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

public class CassandraIntegrationTest extends DistributedStorageIntegrationTestBase { // Cassandra存储适配器的集成测试类，继承自分布式存储集成测试基类，用于验证Cassandra存储实现是否符合ScalarDB规范
  @Override
  protected Properties getProperties(String testName) { // 获取Cassandra测试环境的配置属性，根据测试名称返回对应的连接配置
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取测试环境的配置属性，包含连接信息、认证等
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取创建表的选项配置，用于在测试中创建表时指定Cassandra特定的参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含复制因子配置的Map，设置为1表示单副本，用于集成测试环境
  }

  @Disabled(
      "In Cassandra, if an IS NULL condition is specified for a column in a non-existing record, "
          + "the condition is considered satisfied. This behavior differs from that of other adapters") // 禁用此测试，因为Cassandra对不存在的记录执行IS NULL条件时会认为条件满足，这与其他存储适配器的行为不一致
  @Override
  @Test
  public void put_withPutIfIsNullWhenRecordDoesNotExist_shouldThrowNoMutationException() {} // 测试当记录不存在时使用putIfIsNull条件写入是否抛出NoMutationException，因Cassandra行为差异而被禁用
}
