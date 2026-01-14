package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class SelectStatementHandlerWithoutPrefixTest extends SelectStatementHandlerTestBase { // SelectStatementHandler不带命名空间前缀的测试类,继承自测试基类,用于验证在不使用命名空间前缀的情况下SelectStatementHandler的行为

  @Override
  Optional<String> getNamespacePrefix() { // 重写基类方法,返回命名空间前缀配置,此处返回空的Optional表示不使用命名空间前缀
    return Optional.empty(); // 返回空Optional,表示不使用命名空间前缀,直接使用原始的命名空间和表名进行DynamoDB操作
  }
}
