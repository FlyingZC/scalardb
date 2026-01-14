package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageSingleClusteringKeyScanIntegrationTestBase;
import com.scalar.db.io.DataType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class CosmosSingleClusteringKeyScanIntegrationTest // Cosmos数据库单聚类键扫描集成测试类，继承自分布式存储单聚类键扫描集成测试基类，用于验证Cosmos存储实现的单聚类键扫描功能是否正确
    extends DistributedStorageSingleClusteringKeyScanIntegrationTestBase {
  @Override // 重写父类方法，获取测试所需的Cosmos数据库配置属性
  protected Properties getProperties(String testName) { // 方法注释：根据测试名称获取Cosmos环境的配置属性，包括数据库连接、认证等必要配置
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类获取指定测试名称对应的配置属性对象
  }

  @Override // 重写父类方法，获取支持的聚类键数据类型列表
  protected List<DataType> getClusteringKeyTypes() { // 方法注释：获取Cosmos支持的聚类键数据类型，排除BLOB类型因为Cosmos当前不支持BLOB作为聚类键
    // Return types without BLOB because blob is not supported for clustering key for now
    List<DataType> clusteringKeyTypes = new ArrayList<>(); // 创建用于存储支持的聚类键数据类型的列表
    for (DataType dataType : DataType.values()) { // 遍历所有可用的数据类型
      if (dataType == DataType.BLOB) { // 检查当前数据类型是否为BLOB类型
        continue; // 如果是BLOB类型则跳过，因为Cosmos不支持BLOB作为聚类键
      }
      clusteringKeyTypes.add(dataType); // 将非BLOB类型添加到支持列表中
    }
    return clusteringKeyTypes; // 返回支持的所有聚类键数据类型列表
  }

  @Override // 重写父类方法，获取Cosmos数据库的创建选项
  protected Map<String, String> getCreationOptions() { // 方法注释：获取创建Cosmos表时所需的额外选项配置，如吞吐量、索引设置等
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类获取Cosmos数据库的创建选项配置映射
  }
}
