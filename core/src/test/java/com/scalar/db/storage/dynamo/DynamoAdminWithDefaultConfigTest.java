package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class DynamoAdminWithDefaultConfigTest extends DynamoAdminTestBase { // DynamoAdmin使用默认配置的测试类，继承自DynamoAdminTestBase基类，用于测试不使用命名空间前缀配置时的DynamoDB管理功能

  @Override
  Optional<String> getNamespacePrefixConfig() { // 重写父类方法，获取命名空间前缀配置，返回Optional.empty()表示不使用命名空间前缀
    return Optional.empty(); // 返回空的Optional对象，表示没有配置命名空间前缀，这是默认配置场景
  }
}