package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class BatchHandleWithoutNamespacePrefixTest extends BatchHandlerTestBase { // 测试BatchHandler在不使用命名空间前缀时的行为，继承自BatchHandlerTestBase基类
  @Override
  Optional<String> getNamespacePrefix() { // 重写父类方法，返回空的命名空间前缀，表示不使用命名空间前缀
    return Optional.empty(); // 返回空的Optional对象，表示没有命名空间前缀
  }
}
