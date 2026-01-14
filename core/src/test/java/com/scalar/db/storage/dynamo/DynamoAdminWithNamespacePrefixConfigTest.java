package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class DynamoAdminWithNamespacePrefixConfigTest extends DynamoAdminTestBase { // DynamoAdmin的带命名空间前缀配置测试类，继承自DynamoAdminTestBase，用于测试在启用命名空间前缀配置时的DynamoDB管理功能

  @Override
  Optional<String> getNamespacePrefixConfig() { // 重写父类方法，返回命名空间前缀配置，用于在测试中启用命名空间前缀功能
    return Optional.of("my_prefix_"); // 返回包含命名空间前缀"my_prefix_"的Optional对象，表示所有表名都会添加此前缀以实现命名空间隔离
  }
}
