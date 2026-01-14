package com.scalar.db.storage.cassandra;

import com.scalar.db.api.DistributedStorageSecondaryIndexIntegrationTestBase;
import com.scalar.db.io.DataType;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

public class CassandraSecondaryIndexIntegrationTest // Cassandra存储的二级索引集成测试类，继承自通用的分布式存储二级索引集成测试基类，用于验证Cassandra特定的二级索引功能
    extends DistributedStorageSecondaryIndexIntegrationTestBase {
  @Override
  protected Properties getProperties(String testName) { // 获取Cassandra的配置属性，用于测试环境初始化，参数testName为测试名称用于区分不同测试
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类的getProperties方法获取测试专用的配置属性
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，返回Cassandra特定的配置参数
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 返回只包含复制因子的配置，设置为1表示单副本用于测试环境
  }

  @Override
  protected Set<DataType> getSecondaryIndexTypes() { // 获取支持的二级索引数据类型集合，过滤掉Cassandra不支持的数据类型
    return super.getSecondaryIndexTypes().stream() // 获取父类定义的所有二级索引支持的数据类型并转换为流
        .filter(type -> type != DataType.TIMESTAMP) // 过滤掉TIMESTAMP类型，因为Cassandra的二级索引不支持TIMESTAMP数据类型
        .collect(Collectors.toSet()); // 将过滤后的数据类型流收集为Set集合返回
  }
}
