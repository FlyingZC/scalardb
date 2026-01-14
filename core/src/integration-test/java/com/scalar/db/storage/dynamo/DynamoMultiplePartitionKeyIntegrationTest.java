package com.scalar.db.storage.dynamo;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import com.scalar.db.api.DistributedStorageMultiplePartitionKeyIntegrationTestBase;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import java.util.Map;
import java.util.Properties;
import java.util.Random;

public class DynamoMultiplePartitionKeyIntegrationTest // Dynamo数据库多分区键集成测试类，继承自分布式存储多分区键集成测试基类，用于验证DynamoDB在多分区键场景下的功能正确性
    extends DistributedStorageMultiplePartitionKeyIntegrationTestBase {
  @Override // 重写父类方法，用于获取测试配置属性
  protected Properties getProperties(String testName) { // 获取DynamoDB测试环境的配置属性，包括连接信息、认证凭据等，参数testName用于区分不同测试用例的配置
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取测试属性，该类封装了DynamoDB环境的配置逻辑
  }

  @Override // 重写父类方法，用于获取表创建选项
  protected Map<String, String> getCreationOptions() { // 获取DynamoDB表创建时的选项配置，如读写容量单位、计费模式等
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取创建选项，返回包含DynamoDB特定配置键值对的Map
  }

  @Override // 重写父类方法，用于获取分区键类型组合
  protected ListMultimap<DataType, DataType> getPartitionKeyTypes() { // 获取DynamoDB支持的分区键类型组合，使用ListMultimap存储以允许重复的类型组合，用于测试不同数据类型的分区键
    ListMultimap<DataType, DataType> clusteringKeyTypes = ArrayListMultimap.create(); // 创建一个ArrayListMultimap实例，用于存储第一个和第二个分区键的数据类型组合
    for (DataType firstClusteringKeyType : DataType.values()) { // 遍历所有支持的数据类型，作为第一个分区键的类型
      // BLOB type is supported only for the last value in partition key
      if (firstClusteringKeyType == DataType.BLOB) { // 检查第一个分区键类型是否为BLOB类型，DynamoDB不支持BLOB作为非最后一个键
        continue; // 如果是BLOB类型则跳过，因为DynamoDB要求BLOB类型只能作为最后一个键
      }
      for (DataType secondClusteringKeyType : DataType.values()) { // 遍历所有支持的数据类型，作为第二个分区键的类型
        clusteringKeyTypes.put(firstClusteringKeyType, secondClusteringKeyType); // 将第一个和第二个分区键的类型组合添加到multimap中，用于生成测试用例
      }
    }
    return clusteringKeyTypes; // 返回包含所有有效分区键类型组合的multimap，供测试框架使用
  }

  @Override // 重写父类方法，用于获取具有随机值的列
  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列对象，用于测试数据的生成，支持DynamoDB的特殊数据类型处理
      Random random, String columnName, DataType dataType) { // 参数random用于生成随机数，columnName指定列名，dataType指定列的数据类型
    if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE，DynamoDB对DOUBLE类型有特殊的精度和范围限制
      return DynamoTestUtils.getRandomDynamoDoubleValue(random, columnName); // 调用DynamoTestUtils生成符合DynamoDB规范的DOUBLE类型随机值，确保精度和范围在DynamoDB支持范围内
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于非DOUBLE类型，调用父类方法生成随机值列，使用默认的随机值生成逻辑
  }

  @Override // 重写父类方法，用于获取具有最小值的列
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列对象，用于测试边界条件，参数columnName指定列名，dataType指定列的数据类型
    if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE，需要使用DynamoDB支持的最小DOUBLE值
      return DynamoTestUtils.getMinDynamoDoubleValue(columnName); // 调用DynamoTestUtils获取DynamoDB支持的最小DOUBLE值，确保在DynamoDB的数值范围内
    }
    return super.getColumnWithMinValue(columnName, dataType); // 对于非DOUBLE类型，调用父类方法获取最小值列，使用默认的最小值生成逻辑
  }

  @Override // 重写父类方法，用于获取具有最大值的列
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列对象，用于测试边界条件，参数columnName指定列名，dataType指定列的数据类型
    if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE，需要使用DynamoDB支持的最大DOUBLE值
      return DynamoTestUtils.getMaxDynamoDoubleValue(columnName); // 调用DynamoTestUtils获取DynamoDB支持的最大DOUBLE值，确保在DynamoDB的数值范围内
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于非DOUBLE类型，调用父类方法获取最大值列，使用默认的最大值生成逻辑
  }
}
