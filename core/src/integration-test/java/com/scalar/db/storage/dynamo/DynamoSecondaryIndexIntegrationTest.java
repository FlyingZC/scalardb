package com.scalar.db.storage.dynamo;

import com.scalar.db.api.DistributedStorageSecondaryIndexIntegrationTestBase;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.util.TestUtils;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;

public class DynamoSecondaryIndexIntegrationTest // DynamoDB二级索引集成测试类，继承自分布式存储二级索引集成测试基类，专门用于验证DynamoDB存储引擎的二级索引功能，包括索引创建、查询、数据类型支持等核心特性
    extends DistributedStorageSecondaryIndexIntegrationTestBase {
  @Override // 覆盖父类方法，获取测试配置属性
  protected Properties getProperties(String testName) { // 获取DynamoDB测试环境配置属性，参数testName用于标识测试名称，返回包含DynamoDB连接配置的Properties对象
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类获取指定测试名称的配置属性，包括端点、区域、凭证等DynamoDB连接所需参数
  }

  @Override // 覆盖父类方法，获取支持的二级索引数据类型集合
  protected Set<DataType> getSecondaryIndexTypes() { // 获取DynamoDB支持的二级索引数据类型集合，返回不包含BOOLEAN类型的数据类型集合，因为DynamoDB当前不支持布尔类型的二级索引
    // Return types without BOOLEAN because boolean is not supported for secondary index for now // 返回不包含BOOLEAN的数据类型，因为布尔类型当前不支持用于二级索引
    Set<DataType> clusteringKeyTypes = new HashSet<>(); // 创建HashSet集合用于存储支持的数据类型，HashSet确保数据类型唯一且查找效率高
    for (DataType dataType : DataType.values()) { // 遍历所有可用的数据类型枚举值
      if (dataType == DataType.BOOLEAN) { // 判断当前数据类型是否为布尔类型
        continue; // 如果是布尔类型则跳过，不添加到支持集合中
      }
      clusteringKeyTypes.add(dataType); // 将非布尔类型的数据类型添加到支持集合中
    }
    return clusteringKeyTypes; // 返回支持二级索引的数据类型集合
  }

  @Override // 覆盖父类方法，获取表创建选项
  protected Map<String, String> getCreationOptions() { // 获取DynamoDB表创建时所需的配置选项，返回包含表创建参数的Map对象，如计费模式、流配置等
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类获取DynamoDB特定的表创建选项配置
  }

  @Override // 覆盖父类方法，生成具有随机值的列
  protected Column<?> getColumnWithRandomValue( // 生成具有随机值的列对象，用于测试数据的插入，参数random提供随机数生成器，columnName指定列名，dataType指定列的数据类型
      Random random, String columnName, DataType dataType) { // 方法签名定义，接收随机数生成器、列名和数据类型三个参数，返回填充了随机值的Column对象
    if (dataType == DataType.DOUBLE) { // 判断当前数据类型是否为双精度浮点类型
      return DynamoTestUtils.getRandomDynamoDoubleValue(random, columnName); // 如果是DOUBLE类型，调用DynamoTestUtils生成符合DynamoDB要求的随机双精度值，避免精度问题
    }
    // don't allow empty value since secondary index cannot contain empty value // 不允许空值，因为二级索引不能包含空值
    return TestUtils.getColumnWithRandomValue(random, columnName, dataType, false); // 调用通用工具类生成随机值列，最后一个参数false表示不允许生成空值，确保二级索引列始终有值
  }

  @Override // 覆盖父类方法，获取具有最小值的列
  protected Column<?> getColumnWithMinValue(String columnName, DataType dataType) { // 生成具有数据类型最小值的列对象，用于测试边界条件，参数columnName指定列名，dataType指定列的数据类型
    if (dataType == DataType.DOUBLE) { // 判断当前数据类型是否为双精度浮点类型
      return DynamoTestUtils.getMinDynamoDoubleValue(columnName); // 如果是DOUBLE类型，调用DynamoTestUtils获取DynamoDB支持的最小双精度值，避免超出范围
    }
    // don't allow empty value since secondary index cannot contain empty value // 不允许空值，因为二级索引不能包含空值
    return TestUtils.getColumnWithMinValue(columnName, dataType, false); // 调用通用工具类获取最小值列，最后一个参数false表示不允许生成空值
  }

  @Override // 覆盖父类方法，获取具有最大值的列
  protected Column<?> getColumnWithMaxValue(String columnName, DataType dataType) { // 生成具有数据类型最大值的列对象，用于测试边界条件，参数columnName指定列名，dataType指定列的数据类型
    if (dataType == DataType.DOUBLE) { // 判断当前数据类型是否为双精度浮点类型
      return DynamoTestUtils.getMaxDynamoDoubleValue(columnName); // 如果是DOUBLE类型，调用DynamoTestUtils获取DynamoDB支持的最大双精度值，避免超出范围
    }
    return super.getColumnWithMaxValue(columnName, dataType); // 对于非DOUBLE类型，调用父类方法获取最大值列，使用通用实现
  }
}
