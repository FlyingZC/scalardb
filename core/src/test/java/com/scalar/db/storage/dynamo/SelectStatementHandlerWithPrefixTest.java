package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class SelectStatementHandlerWithPrefixTest extends SelectStatementHandlerTestBase { // SelectStatementHandler带命名空间前缀的测试类，继承自SelectStatementHandlerTestBase基类，用于测试在DynamoDB中使用命名空间前缀时的SELECT语句处理逻辑

  @Override
  Optional<String> getNamespacePrefix() { // 重写基类的抽象方法，返回命名空间前缀配置，用于测试带前缀的表名拼接逻辑
    return Optional.of("my_prefix_"); // 返回包含"my_prefix_"前缀的Optional对象，该前缀会被拼接到DynamoDB表名前面
  }
}
