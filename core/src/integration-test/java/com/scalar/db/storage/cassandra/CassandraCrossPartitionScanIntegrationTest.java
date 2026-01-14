package com.scalar.db.storage.cassandra; // 定义Cassandra存储相关的包路径

import com.scalar.db.api.DistributedStorageCrossPartitionScanIntegrationTestBase; // 导入分布式存储跨分区扫描集成测试基类
import java.util.Collections; // 导入Java集合工具类
import java.util.Map; // 导入Map接口
import java.util.Properties; // 导入Properties类用于配置管理
import org.junit.jupiter.api.Disabled; // 导入JUnit5的Disabled注解用于禁用测试
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解用于标记测试方法

public class CassandraCrossPartitionScanIntegrationTest // Cassandra跨分区扫描集成测试类，用于验证Cassandra存储的跨分区扫描功能
    extends DistributedStorageCrossPartitionScanIntegrationTestBase { // 继承分布式存储跨分区扫描集成测试基类，复用通用测试逻辑

  @Override // 重写父类方法，提供Cassandra特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试用例所需的Cassandra连接配置属性
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取测试环境属性配置
  }

  @Override // 重写父类方法，提供Cassandra特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取创建表时的配置选项，如副本因子等
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含副本因子的配置，设置为1表示单副本模式
  }

  @Test // 标记为JUnit测试方法
  @Override // 重写父类测试方法
  @Disabled("Cross partition scan with ordering is not supported in Cassandra") // 禁用此测试，因为Cassandra不支持带排序的跨分区扫描
  public void scan_WithOrderingForNonPrimaryColumns_ShouldReturnProperResult() {} // 空方法体，因功能不支持而禁用

  @Override // 重写父类方法，返回Cassandra对时间戳类型的支持状态
  protected boolean isTimestampTypeSupported() { // 判断Cassandra是否支持时间戳数据类型
    return false; // 返回false表示Cassandra不支持时间戳类型
  }
}
