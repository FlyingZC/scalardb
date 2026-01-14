package com.scalar.db.storage.dynamo;

import com.scalar.db.api.DistributedStorageSinglePartitionKeyIntegrationTestBase;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import java.util.Map;
import java.util.Properties;
import java.util.Random;

public class DynamoSinglePartitionKeyIntegrationTest // DynamoDB单分区键集成测试类，继承自分布式存储单分区键集成测试基类，用于验证DynamoDB存储在单分区键场景下的功能正确性
    extends DistributedStorageSinglePartitionKeyIntegrationTestBase {
  @Override // 重写父类方法，获取测试所需的DynamoDB配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取DynamoDB环境配置属性，包括访问密钥、区域、端点等连接信息
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取指定测试名称对应的配置属性对象
  }

  @Override // 重写父类方法，获取创建表时的选项配置
  protected Map<String, String> getCreationOptions() { // 获取DynamoDB表创建时的配置选项，如计费模式、流模式等特定配置
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取DynamoDB特定的表创建选项映射
  }

  @Override // 重写父类方法，生成具有随机值的列对象
  protected Column<?> getColumnWithRandomValue( // 生成包含随机值的列对象，用于测试数据插入和查询功能
      Random random, String columnName, DataType dataType) { // 接收随机数生成器、列名和数据类型作为参数，返回包含随机值的列对象
    if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE类型，因为DynamoDB对DOUBLE类型有特殊处理要求
      return DynamoTestUtils.getRandomDynamoDoubleValue(random, columnName); // 使用DynamoDB特定的工具方法生成符合DynamoDB要求的随机DOUBLE值
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于非DOUBLE类型，调用父类方法生成随机值，保持与其他存储实现的一致性
  }

  @Override // 重写父类方法，生成包含最小值的列对象
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 生成包含数据类型最小值的列对象，用于测试边界值处理
    if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE类型
      return DynamoTestUtils.getMinDynamoDoubleValue(columnName); // 使用DynamoDB特定的工具方法获取DOUBLE类型的最小值
    }
    return super.getColumnWithMinValue(columnName, dataType); // 对于非DOUBLE类型，调用父类方法获取最小值
  }

  @Override // 重写父类方法，生成包含最大值的列对象
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 生成包含数据类型最大值的列对象，用于测试边界值处理
    if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE类型
      return DynamoTestUtils.getMaxDynamoDoubleValue(columnName); // 使用DynamoDB特定的工具方法获取DOUBLE类型的最大值
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于非DOUBLE类型，调用父类方法获取最大值
  }
}
