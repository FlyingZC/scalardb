package com.scalar.db.storage.cassandra; // Cassandra存储适配器的大小写敏感性集成测试包

import com.scalar.db.api.DistributedStorageCaseSensitivityIntegrationTestBase; // 导入分布式存储大小写敏感性集成测试基类
import java.util.Collections; // 导入Java集合工具类
import java.util.Map; // 导入Map接口
import java.util.Properties; // 导入Properties类用于配置管理
import org.junit.jupiter.api.Disabled; // 导入JUnit5的禁用测试注解
import org.junit.jupiter.api.Test; // 导入JUnit5的测试注解

public class CassandraCaseSensitivityIntegrationTest // Cassandra存储适配器的大小写敏感性集成测试类，用于验证Cassandra在处理大小写敏感场景时的行为是否符合预期
    extends DistributedStorageCaseSensitivityIntegrationTestBase { // 继承分布式存储大小写敏感性集成测试基类，复用通用的测试逻辑
  @Override // 重写父类方法，提供Cassandra特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试所需的Cassandra连接配置属性，参数testName用于区分不同测试用例的配置
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取测试环境配置，包括连接地址、端口、认证信息等
  }

  @Override // 重写父类方法，提供Cassandra特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建表时的配置选项，用于定义表的复制策略等Cassandra特有参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回包含复制因子的配置，设置为1表示单副本模式，适合测试环境
  }

  @Disabled( // 禁用该测试方法，因为Cassandra的行为与其他适配器不同
      "In Cassandra, if an IS NULL condition is specified for a column in a non-existing record, " // 禁用原因：在Cassandra中，如果对不存在记录的列指定IS NULL条件，该条件被视为满足
          + "the condition is considered satisfied. This behavior differs from that of other adapters") // 这种行为与其他存储适配器的实现不同，因此该测试不适合Cassandra
  @Override // 重写父类测试方法
  @Test // 标记为JUnit测试方法
  public void put_withPutIfIsNullWhenRecordDoesNotExist_shouldThrowNoMutationException() {} // 测试当记录不存在时执行putIfIsNull操作是否应该抛出NoMutationException异常，该方法在Cassandra中被禁用
} // 测试类结束
