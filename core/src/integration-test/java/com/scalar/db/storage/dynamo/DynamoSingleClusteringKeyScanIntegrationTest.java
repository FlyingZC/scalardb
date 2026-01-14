package com.scalar.db.storage.dynamo; // 定义包名，该类属于DynamoDB存储实现的测试包

import com.scalar.db.api.DistributedStorageSingleClusteringKeyScanIntegrationTestBase; // 导入单集群键扫描集成测试的基类，提供了通用的测试方法
import com.scalar.db.io.Column; // 导入Column类，用于表示数据库表的列
import com.scalar.db.io.DataType; // 导入DataType枚举，定义了支持的数据类型
import java.util.ArrayList; // 导入ArrayList类，用于创建动态数组
import java.util.List; // 导入List接口，用于存储数据类型列表
import java.util.Map; // 导入Map接口，用于存储创建选项
import java.util.Properties; // 导入Properties类，用于存储配置属性
import java.util.Random; // 导入Random类，用于生成随机值

public class DynamoSingleClusteringKeyScanIntegrationTest // 测试类，用于验证DynamoDB存储实现中单个集群键的扫描功能，继承自通用测试基类
    extends DistributedStorageSingleClusteringKeyScanIntegrationTestBase { // 继承基类，复用通用的单集群键扫描测试逻辑

  @Override // 重写基类方法，获取测试所需的配置属性
  protected Properties getProperties(String testName) { // 方法：根据测试名称获取DynamoDB的配置属性，包括连接信息、凭证等
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取配置属性，testName用于标识不同的测试场景
  }

  @Override // 重写基类方法，获取支持的集群键数据类型
  protected List<DataType> getClusteringKeyTypes() { // 方法：返回DynamoDB支持的集群键数据类型列表，排除不支持的类型
    // Return types without BLOB because blob is not supported for clustering key for now // 注释说明：返回的数据类型列表不包含BLOB类型，因为BLOB类型当前不支持作为集群键
    List<DataType> clusteringKeyTypes = new ArrayList<>(); // 创建ArrayList用于存储支持的集群键数据类型
    for (DataType dataType : DataType.values()) { // 遍历所有定义的数据类型
      if (dataType == DataType.BLOB) { // 检查当前数据类型是否为BLOB类型
        continue; // 如果是BLOB类型，跳过该类型，不添加到列表中
      }
      clusteringKeyTypes.add(dataType); // 将非BLOB类型的数据类型添加到集群键类型列表中
    }
    return clusteringKeyTypes; // 返回支持的集群键数据类型列表
  }

  @Override // 重写基类方法，获取表创建选项
  protected Map<String, String> getCreationOptions() { // 方法：返回DynamoDB表创建时的配置选项，如吞吐量、计费模式等
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取创建选项，这些选项会影响DynamoDB表的性能和成本
  }

  @Override // 重写基类方法，生成具有随机值的列
  protected Column<?> getColumnWithRandomValue( // 方法：生成具有随机值的列对象，用于测试数据插入和扫描
      Random random, String columnName, DataType dataType) { // 参数：random-随机数生成器，columnName-列名，dataType-数据类型
    if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE类型
      return DynamoTestUtils.getRandomDynamoDoubleValue(random, columnName); // 如果是DOUBLE类型，使用DynamoDB特定的工具方法生成随机双精度值，处理DynamoDB对DOUBLE类型的特殊要求
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于其他数据类型，调用父类方法生成随机值
  }

  @Override // 重写基类方法，生成具有最小值的列
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 方法：生成具有该数据类型最小值的列对象，用于测试边界条件
    if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE类型
      return DynamoTestUtils.getMinDynamoDoubleValue(columnName); // 如果是DOUBLE类型，使用DynamoDB特定的工具方法获取最小双精度值
    }
    return super.getColumnWithMinValue(columnName, dataType); // 对于其他数据类型，调用父类方法获取最小值
  }

  @Override // 重写基类方法，生成具有最大值的列
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 方法：生成具有该数据类型最大值的列对象，用于测试边界条件
    if (dataType == DataType.DOUBLE) { // 检查数据类型是否为DOUBLE类型
      return DynamoTestUtils.getMaxDynamoDoubleValue(columnName); // 如果是DOUBLE类型，使用DynamoDB特定的工具方法获取最大双精度值
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于其他数据类型，调用父类方法获取最大值
  }
}
