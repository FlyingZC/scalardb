package com.scalar.db.storage.cassandra;

import com.scalar.db.api.DistributedStorageMultiplePartitionKeyIntegrationTestBase;
import com.scalar.db.io.DataType;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

public class CassandraMultiplePartitionKeyIntegrationTest extends DistributedStorageMultiplePartitionKeyIntegrationTestBase { // Cassandra多分区键集成测试类，继承自分布式存储多分区键集成测试基类，用于验证Cassandra存储在处理多分区键场景下的功能正确性
  @Override // 重写父类方法，获取测试用的Cassandra配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取Cassandra环境配置属性，包含连接信息、认证信息等
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类获取指定测试名称的配置属性对象
  }

  @Override // 重写父类方法，获取表创建时的配置选项
  protected Map<String, String> getCreationOptions() { // 返回表创建时的Cassandra特定配置选项，用于控制表的存储特性
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 设置复制因子为1，表示数据在集群中只保存一份副本，适用于单节点测试环境
  }

  @Override // 重写父类方法，获取支持的数据类型列表
  protected List<DataType> getDataTypes() { // 返回Cassandra支持的数据类型列表，用于测试不同数据类型的读写操作
    return super.getDataTypes().stream() // 获取父类定义的所有数据类型并转换为流，以便进行过滤操作
        .filter(type -> type != DataType.TIMESTAMP) // 过滤掉TIMESTAMP类型，因为Cassandra对TIMESTAMP的处理可能存在兼容性问题或测试限制
        .collect(Collectors.toList()); // 将过滤后的数据类型流收集为List列表返回
  }
}
