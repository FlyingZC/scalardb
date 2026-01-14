package com.scalar.db.storage.dynamo; // DynamoDB存储实现的测试包，包含针对DynamoDB存储适配器的集成测试类

import com.scalar.db.api.DistributedStorageMultipleClusteringKeyScanIntegrationTestBase; // 导入分布式存储多聚簇键扫描集成测试的基类，提供测试框架和通用测试方法
import com.scalar.db.io.Column; // 导入Column类，表示数据库表中的列及其值
import com.scalar.db.io.DataType; // 导入DataType枚举，定义支持的数据类型
import java.util.List; // 导入List接口，用于数据类型列表的集合操作
import java.util.Map; // 导入Map接口，用于存储创建选项的键值对
import java.util.Properties; // 导入Properties类，用于存储配置属性
import java.util.Random; // 导入Random类，用于生成随机测试数据
import java.util.stream.Collectors; // 导入Collectors工具类，用于Stream流的收集操作

public class DynamoMultipleClusteringKeyScanIntegrationTest // DynamoDB多聚簇键扫描集成测试类，继承自基类，专门测试DynamoDB存储在多聚簇键场景下的扫描功能
    extends DistributedStorageMultipleClusteringKeyScanIntegrationTestBase { // 继承多聚簇键扫描集成测试基类，复用通用的测试用例和断言逻辑

  @Override // 重写基类方法，提供DynamoDB特定的配置属性
  protected Properties getProperties(String testName) { // 获取测试配置属性，参数为测试名称，返回包含DynamoDB连接信息的Properties对象
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取DynamoDB环境配置，包括endpoint、region、credentials等连接参数
  } // 方法结束，返回配置属性供测试框架使用

  @Override // 重写基类方法，提供DynamoDB支持的数据类型列表
  protected List<DataType> getDataTypes() { // 获取支持的数据类型列表，用于测试不同数据类型的聚簇键扫描功能
    // Return types without BLOB because blob is not supported for clustering key for now // 返回不包含BLOB类型的数据类型列表，因为DynamoDB暂不支持BLOB作为聚簇键
    return super.getDataTypes().stream() // 调用父类获取所有数据类型，并转换为Stream流进行过滤操作
        .filter(type -> type != DataType.BLOB) // 过滤掉BLOB数据类型，因为DynamoDB不支持BLOB作为聚簇键
        .collect(Collectors.toList()); // 将过滤后的Stream流收集为List列表并返回
  } // 方法结束，返回支持的数据类型列表

  @Override // 重写基类方法，提供DynamoDB特定的表创建选项
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，返回包含DynamoDB表配置（如计费模式、容量模式等）的Map
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取DynamoDB表创建选项，如按需计费或预配置容量等配置
  } // 方法结束，返回表创建选项Map

  @Override // 重写基类方法，提供DynamoDB特定的随机值生成逻辑
  protected Column<?> getColumnWithRandomValue( // 生成具有随机值的列对象，用于测试数据插入和扫描验证
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型，返回包含随机值的Column对象
    if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE，则使用DynamoDB特定的随机值生成逻辑
      return DynamoTestUtils.getRandomDynamoDoubleValue(random, columnName); // 调用DynamoTestUtils生成符合DynamoDB要求的随机DOUBLE值，处理精度和范围限制
    } // 如果是DOUBLE类型，返回DynamoDB特定的随机值
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于其他数据类型，调用父类的默认随机值生成方法
  } // 方法结束，返回包含随机值的Column对象

  @Override // 重写基类方法，提供DynamoDB特定的最小值生成逻辑
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 生成具有最小值的列对象，用于测试范围扫描的边界条件
    if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE，则使用DynamoDB特定的最小值生成逻辑
      return DynamoTestUtils.getMinDynamoDoubleValue(columnName); // 调用DynamoTestUtils获取DynamoDB支持的最小DOUBLE值，考虑DynamoDB的数值范围限制
    } // 如果是DOUBLE类型，返回DynamoDB特定的最小值
    return super.getColumnWithMinValue(columnName, dataType); // 对于其他数据类型，调用父类的默认最小值生成方法
  } // 方法结束，返回包含最小值的Column对象

  @Override // 重写基类方法，提供DynamoDB特定的最大值生成逻辑
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 生成具有最大值的列对象，用于测试范围扫描的边界条件
    if (dataType == DataType.DOUBLE) { // 如果数据类型是DOUBLE，则使用DynamoDB特定的最大值生成逻辑
      return DynamoTestUtils.getMaxDynamoDoubleValue(columnName); // 调用DynamoTestUtils获取DynamoDB支持的最大DOUBLE值，考虑DynamoDB的数值范围限制
    } // 如果是DOUBLE类型，返回DynamoDB特定的最大值
    return super.getColumnWithMaxValue(columnName, dataType); // 对于其他数据类型，调用父类的默认最大值生成方法
  } // 方法结束，返回包含最大值的Column对象
} // 类定义结束，该测试类专门验证DynamoDB在多聚簇键场景下的扫描功能正确性
