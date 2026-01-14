package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class DeleteStatementHandlerWithoutPrefixTest extends DeleteStatementHandlerTestBase { // DeleteStatementHandler的测试类，专门用于测试不带命名空间前缀的场景，继承自DeleteStatementHandlerTestBase基类，复用所有测试用例
  @Override
  Optional<String> getNamespacePrefix() { // 重写基类的抽象方法，返回空的Optional，表示此测试类不使用命名空间前缀，用于测试DynamoDB表名不包含前缀的情况
    return Optional.empty(); // 返回空的Optional，表示没有命名空间前缀，表名将直接使用namespace.table的格式
  }
}
