package com.scalar.db.storage.cosmos;

import com.azure.cosmos.ConsistencyLevel;
import com.azure.cosmos.CosmosClient;
import com.azure.cosmos.CosmosClientBuilder;
import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.common.CoreError;
import java.util.Locale;

public final class CosmosUtils { // Cosmos DB工具类，提供Cosmos DB客户端构建和关键字引用等静态工具方法

  private CosmosUtils() {} // 私有构造函数，防止实例化，确保工具类只能通过静态方法调用

  public static String quoteKeyword(String keyword) { // 为关键字添加方括号引用，用于在Cosmos DB SQL中转义保留关键字
    return "[\"" + keyword + "\"]"; // 返回用方括号包裹的关键字字符串格式
  }

  public static CosmosClient buildCosmosClient(CosmosConfig config) { // 根据配置构建Cosmos DB客户端实例
    return new CosmosClientBuilder() // 创建Cosmos客户端构建器
        .endpoint(config.getEndpoint()) // 设置Cosmos DB服务端点URL
        .key(config.getKey()) // 设置访问Cosmos DB的认证密钥
        .directMode() // 使用直接连接模式，提供更好的性能
        .consistencyLevel(getConsistencyLevel(config)) // 设置一致性级别
        .buildClient(); // 构建并返回Cosmos客户端实例
  }

  @VisibleForTesting
  static ConsistencyLevel getConsistencyLevel(CosmosConfig config) { // 从配置中获取并验证一致性级别，仅支持STRONG和BOUNDED_STALENESS
    ConsistencyLevel consistencyLevel = // 声明一致性级别变量
        config
            .getConsistencyLevel() // 从配置中获取可选的一致性级别字符串
            .map(c -> ConsistencyLevel.valueOf(c.toUpperCase(Locale.ROOT))) // 将字符串转换为大写并映射为ConsistencyLevel枚举
            .orElse(ConsistencyLevel.STRONG); // 如果配置中未指定，默认使用强一致性

    // Only STRONG and BOUNDED_STALENESS are supported
    if (consistencyLevel != ConsistencyLevel.STRONG // 检查一致性级别是否为强一致性
        && consistencyLevel != ConsistencyLevel.BOUNDED_STALENESS) { // 检查一致性级别是否为有界陈旧性
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.INVALID_CONSISTENCY_LEVEL.buildMessage(consistencyLevel)); // 构建包含错误一致性级别的错误消息
    }

    return consistencyLevel; // 返回验证后的一致性级别
  }
}
