package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class BatchHandleWithNamespacePrefixTest extends BatchHandlerTestBase { // 测试类：继承BatchHandlerTestBase，用于测试BatchHandler在配置命名空间前缀场景下的行为
  @Override
  Optional<String> getNamespacePrefix() { // 重写父类方法：返回命名空间前缀配置，用于测试带前缀的表名处理逻辑
    return Optional.of("my_prefix_"); // 返回包含"my_prefix_"前缀的Optional对象，模拟配置了命名空间前缀的场景
  }
}
