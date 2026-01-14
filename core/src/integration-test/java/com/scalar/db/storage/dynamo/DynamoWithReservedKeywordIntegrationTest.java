package com.scalar.db.storage.dynamo;

import com.scalar.db.api.DistributedStorageWithReservedKeywordIntegrationTestBase;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Disabled;

public class DynamoWithReservedKeywordIntegrationTest // DynamoDB存储实现的保留关键字集成测试类，继承自基础测试类，用于验证DynamoDB如何处理保留关键字作为命名空间、表名和列名的情况
    extends DistributedStorageWithReservedKeywordIntegrationTestBase {

  @Override
  protected String getNamespace() { // 获取测试使用的命名空间名称，返回DynamoDB的保留关键字"space"
    // a reserved keyword in DynamoDB
    return "space"; // 返回保留关键字"space"作为命名空间名称，用于测试DynamoDB对保留关键字作为命名空间的处理能力
  }

  @Override
  protected String getTableName() { // 获取测试使用的表名称，返回DynamoDB的保留关键字"table"
    // a reserved keyword in DynamoDB
    return "table"; // 返回保留关键字"table"作为表名称，用于测试DynamoDB对保留关键字作为表名的处理能力
  }

  @Override
  protected String getColumnName1() { // 获取第一个列名，返回DynamoDB的保留关键字"from"
    // a reserved keyword in DynamoDB
    return "from"; // 返回保留关键字"from"作为列名，用于测试DynamoDB对保留关键字作为列名的处理能力
  }

  @Override
  protected String getColumnName2() { // 获取第二个列名，返回DynamoDB的保留关键字"to"
    // a reserved keyword in DynamoDB
    return "to"; // 返回保留关键字"to"作为列名，用于测试DynamoDB对保留关键字作为列名的处理能力
  }

  @Override
  protected String getColumnName3() { // 获取第三个列名，返回DynamoDB的保留关键字"values"
    // a reserved keyword in DynamoDB
    return "values"; // 返回保留关键字"values"作为列名，用于测试DynamoDB对保留关键字作为列名的处理能力
  }

  @Override
  protected String getColumnName4() { // 获取第四个列名，返回DynamoDB的保留关键字"like"
    // a reserved keyword in DynamoDB
    return "like"; // 返回保留关键字"like"作为列名，用于测试DynamoDB对保留关键字作为列名的处理能力
  }

  @Override
  protected String getColumnName5() { // 获取第五个列名，返回DynamoDB的保留关键字"status"
    // a reserved keyword in DynamoDB
    return "status"; // 返回保留关键字"status"作为列名，用于测试DynamoDB对保留关键字作为列名的处理能力
  }

  @Override
  protected Properties getProperties(String testName) { // 获取测试所需的配置属性，从DynamoEnv环境配置中获取
    return DynamoEnv.getProperties(testName); // 调用DynamoEnv工具类的getProperties方法，根据测试名称获取对应的DynamoDB连接配置属性
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取创建表的选项配置，从DynamoEnv环境配置中获取
    return DynamoEnv.getCreationOptions(); // 调用DynamoEnv工具类的getCreationOptions方法，获取DynamoDB表创建时的配置选项（如吞吐量、计费模式等）
  }

  @Disabled("DynamoDB doesn't support putting a null value for a secondary index column") // 禁用此测试方法，因为DynamoDB不支持为二级索引列插入null值
  @Override
  public void put_PutGivenForIndexedColumnWithNullValue_ShouldPut() {} // 空实现，测试向索引列插入null值的方法被禁用，因为DynamoDB不支持此操作
}
