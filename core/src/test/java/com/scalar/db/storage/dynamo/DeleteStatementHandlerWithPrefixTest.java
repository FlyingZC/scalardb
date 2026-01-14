package com.scalar.db.storage.dynamo;

import java.util.Optional;

public class DeleteStatementHandlerWithPrefixTest extends DeleteStatementHandlerTestBase { // 测试类，用于验证带有命名空间前缀的DeleteStatementHandler行为，继承自DeleteStatementHandlerTestBase基类，确保在DynamoDB存储中处理带有前缀的命名空间时删除操作的正确性
  @Override // 重写父类方法，提供带有命名空间前缀的配置
  Optional<String> getNamespacePrefix() { // 获取命名空间前缀配置方法，返回Optional包装的字符串，用于在测试中模拟带有前缀的命名空间环境
    return Optional.of("my_prefix_"); // 返回包含固定前缀"my_prefix_"的Optional对象，该前缀将被应用到所有命名空间操作中，用于测试前缀处理逻辑
  }
}
