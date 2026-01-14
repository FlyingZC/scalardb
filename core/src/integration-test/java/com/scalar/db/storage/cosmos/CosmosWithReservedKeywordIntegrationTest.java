package com.scalar.db.storage.cosmos;

import com.scalar.db.api.DistributedStorageWithReservedKeywordIntegrationTestBase;
import java.util.Map;
import java.util.Properties;

public class CosmosWithReservedKeywordIntegrationTest
    extends DistributedStorageWithReservedKeywordIntegrationTestBase { // Cosmos DB保留关键字集成测试类，继承自分布式存储保留关键字集成测试基类，用于验证Cosmos DB存储适配器对SQL保留关键字作为表名和列名的正确处理能力

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回Cosmos DB环境配置属性，包含连接信息、认证凭证等测试所需配置
    return CosmosEnv.getProperties(testName); // 调用CosmosEnv工具类的getProperties静态方法，传入测试名称参数，返回对应的Properties配置对象
  }

  @Override
  protected String getNamespace() { // 获取命名空间方法，返回用于测试的命名空间名称，在Cosmos DB中对应数据库或容器集合的命名空间
    return "reserved_keyword_test"; // 返回固定字符串"reserved_keyword_test"作为测试命名空间，该命名空间用于存放所有保留关键字测试相关的表
  }

  @Override
  protected String getTableName() { // 获取表名方法，返回使用保留关键字作为表名的字符串，用于测试Cosmos DB能否正确处理保留关键字表名
    // a reserved keyword in Cosmos DB
    return "distinct"; // 返回"distinct"作为表名，这是Cosmos DB的SQL保留关键字之一，用于测试系统对保留关键字表名的转义和引用处理
  }

  @Override
  protected String getColumnName1() { // 获取第一个列名方法，返回使用保留关键字作为列名的字符串，用于测试列名使用保留关键字的情况
    // a reserved keyword in Cosmos DB
    return "from"; // 返回"from"作为第一个列名，这是SQL查询语句中的保留关键字，用于测试系统对保留关键字列名的正确引用和转义
  }

  @Override
  protected String getColumnName2() { // 获取第二个列名方法，返回使用保留关键字作为列名的字符串
    // a reserved keyword in Cosmos DB
    return "to"; // 返回"to"作为第二个列名，这是SQL语句中的保留关键字，测试系统在INSERT、UPDATE等操作中对该保留关键字列名的处理
  }

  @Override
  protected String getColumnName3() { // 获取第三个列名方法，返回使用保留关键字作为列名的字符串
    // a reserved keyword in Cosmos DB
    return "value"; // 返回"value"作为第三个列名，这是SQL中的保留关键字，测试系统在查询条件和数据操作中对保留关键字列名的处理能力
  }

  @Override
  protected String getColumnName4() { // 获取第四个列名方法，返回使用保留关键字作为列名的字符串
    // a reserved keyword in Cosmos DB
    return "like"; // 返回"like"作为第四个列名，这是SQL模式匹配操作符的保留关键字，测试系统在WHERE子句中对保留关键字列名的处理
  }

  @Override
  protected String getColumnName5() { // 获取第五个列名方法，返回使用保留关键字作为列名的字符串
    // a reserved keyword in Cosmos DB
    return "top"; // 返回"top"作为第五个列名，这是SQL中用于限制结果集行数的保留关键字，测试系统对保留关键字列名的引用处理
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建选项方法，返回创建表时需要的额外配置选项映射
    return CosmosEnv.getCreationOptions(); // 调用CosmosEnv工具类的getCreationOptions静态方法，返回Cosmos DB表创建所需的配置选项，如吞吐量、索引策略等
  }
}
