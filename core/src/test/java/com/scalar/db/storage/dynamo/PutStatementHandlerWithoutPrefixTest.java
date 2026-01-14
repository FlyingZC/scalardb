package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class PutStatementHandlerWithoutPrefixTest extends PutStatementHandlerTestBase { // 测试类，专门用于测试PutStatementHandler在没有命名空间前缀配置下的行为，继承自抽象测试基类PutStatementHandlerTestBase，重写getNamespacePrefix方法返回空Optional以模拟无命名空间前缀的场景
  @Override
  Optional<String> getNamespacePrefix() { // 重写基类的抽象方法，返回空的Optional，表示该测试类专门测试不使用命名空间前缀的情况
    return Optional.empty(); // 返回空的Optional，表示没有命名空间前缀，这样表名将直接使用"namespace.table"格式，而不是"prefix.namespace.table"格式
  }
}
