package com.scalar.db.storage.dynamo; // 定义DynamoDB存储实现的列值集成测试包路径

import com.scalar.db.api.DistributedStorageColumnValueIntegrationTestBase; // 导入分布式存储列值集成测试基类，提供测试框架和通用测试方法
import com.scalar.db.io.Column; // 导入列数据结构，用于表示数据库中的列及其值
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义ScalarDB支持的各种数据类型（如INT、TEXT、DOUBLE等）
import java.util.Map; // 导入Map接口，用于存储键值对集合，此处用于存储表创建选项
import java.util.Properties; // 导入Properties类，用于存储配置属性，如数据库连接参数和测试配置
import java.util.Random; // 导入Random类，用于生成随机值，用于测试各种数据类型的边界值和随机值

public class DynamoColumnValueIntegrationTest // DynamoDB列值集成测试类，专门测试DynamoDB存储实现中各种数据类型的列值处理能力，包括随机值、最小值、最大值的正确性，继承自基类以复用通用测试逻辑
    extends DistributedStorageColumnValueIntegrationTestBase { // 继承分布式存储列值集成测试基类，获得通用的测试框架和测试方法，专注于DynamoDB特定的列值处理行为
  @Override // 重写基类方法，提供DynamoDB特定的属性配置
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回DynamoDB环境的配置属性，包括连接信息、认证凭证等
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取DynamoDB测试环境的属性配置，确保测试使用正确的DynamoDB实例和配置
  } // 方法结束

  @Override // 重写基类方法，提供DynamoDB特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回DynamoDB特定的创建选项，如吞吐量配置、计费模式等
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取DynamoDB表创建选项，确保测试表使用正确的DynamoDB配置
  } // 方法结束

  @Override // 重写基类方法，提供DynamoDB特定的随机值生成逻辑
  protected Column<?> getColumnWithRandomValue( // 获取具有随机值的列方法，生成指定数据类型的随机值列，用于测试随机值的存储和检索
      Random random, String columnName, DataType dataType) { // 参数：random-随机数生成器，columnName-列名称，dataType-数据类型
    if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE类型，因为DynamoDB对DOUBLE类型的处理有特殊要求
      return DynamoTestUtils.getRandomDynamoDoubleValue(random, columnName); // 使用DynamoDB特定的工具方法生成符合DynamoDB规范的DOUBLE类型随机值列
    } // 条件判断结束
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于非DOUBLE类型，调用父类方法生成随机值列，使用通用的随机值生成逻辑
  } // 方法结束

  @Override // 重写基类方法，提供DynamoDB特定的最小值生成逻辑
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 获取具有最小值的列方法，生成指定数据类型的最小值列，用于测试边界值的正确性
    if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE类型，因为DynamoDB对DOUBLE类型的最小值有特定限制
      return DynamoTestUtils.getMinDynamoDoubleValue(columnName); // 使用DynamoDB特定的工具方法生成符合DynamoDB规范的DOUBLE类型最小值列
    } // 条件判断结束
    return super.getColumnWithMinValue(columnName, dataType); // 对于非DOUBLE类型，调用父类方法生成最小值列，使用通用的最小值生成逻辑
  } // 方法结束

  @Override // 重写基类方法，提供DynamoDB特定的最大值生成逻辑
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 获取具有最大值的列方法，生成指定数据类型的最大值列，用于测试边界值的正确性
    if (dataType == DataType.DOUBLE) { // 判断数据类型是否为DOUBLE类型，因为DynamoDB对DOUBLE类型的最大值有特定限制
      return DynamoTestUtils.getMaxDynamoDoubleValue(columnName); // 使用DynamoDB特定的工具方法生成符合DynamoDB规范的DOUBLE类型最大值列
    } // 条件判断结束
    return super.getColumnWithMaxValue(columnName, dataType); // 对于非DOUBLE类型，调用父类方法生成最大值列，使用通用的最大值生成逻辑
  } // 方法结束
} // 类定义结束，DynamoDB列值集成测试类完成，通过重写关键方法确保测试覆盖DynamoDB特定的列值处理行为
