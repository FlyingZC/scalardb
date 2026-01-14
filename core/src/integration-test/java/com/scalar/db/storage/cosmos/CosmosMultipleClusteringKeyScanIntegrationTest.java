package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageMultipleClusteringKeyScanIntegrationTestBase;
import com.scalar.db.io.DataType;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

public class CosmosMultipleClusteringKeyScanIntegrationTest extends DistributedStorageMultipleClusteringKeyScanIntegrationTestBase { // Cosmos数据库多聚类键扫描集成测试类，继承自分布式存储多聚类键扫描测试基类，用于验证Cosmos存储在处理多聚类键场景下的扫描功能

  @Override
  protected Properties getProperties(String testName) { // 获取测试配置属性，用于初始化Cosmos存储连接和测试环境
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类获取指定测试名称的配置属性，包含连接字符串、认证信息等
  }

  @Override
  protected List<DataType> getDataTypes() { // 获取支持的数据类型列表，用于多聚类键扫描测试的数据类型覆盖
    // Return types without BLOB because blob is not supported for clustering key for now // 返回不包含BLOB类型的数据类型列表，因为Cosmos目前不支持BLOB类型作为聚类键
    return super.getDataTypes().stream() // 调用父类获取所有支持的数据类型，并转换为流以便进行过滤操作
        .filter(type -> type != DataType.BLOB) // 过滤掉BLOB类型，保留其他所有数据类型用于测试
        .collect(Collectors.toList()); // 将过滤后的数据类型流收集为List列表并返回
  }

  @Override
  protected int getThreadNum() { // 获取并发测试的线程数量，用于多线程场景下的扫描功能验证
    return 3; // 返回固定值3，表示使用3个并发线程进行测试，以验证Cosmos在并发场景下的行为
  }

  @Override
  protected boolean isParallelDdlSupported() { // 检查是否支持并行DDL操作，用于决定测试中是否可以并发执行数据定义语言操作
    return false; // 返回false表示Cosmos不支持并行DDL操作，测试需要串行执行DDL语句
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建时的配置选项，用于在测试中创建表时指定Cosmos特定的配置参数
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类获取表创建选项，包含吞吐量、索引配置等Cosmos特定参数
  }
}
