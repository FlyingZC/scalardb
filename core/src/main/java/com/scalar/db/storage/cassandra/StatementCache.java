package com.scalar.db.storage.cassandra;

import com.datastax.driver.core.PreparedStatement;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import javax.annotation.concurrent.ThreadSafe;

/**
 * A cache for statements. The cache will try to evict entries that haven't been used recently when
 * it reaches or is approaching the size limit.
 *
 * @author Hiroyuki Yamada
 */
@ThreadSafe
public class StatementCache { // 语句缓存类，用于缓存 Cassandra 的 PreparedStatement 以提高性能，采用 LRU 淘汰策略，线程安全
  private static final int DEFAULT_CACHE_SIZE = 128; // 默认缓存大小，表示最多缓存 128 个 PreparedStatement
  private final Cache<String, PreparedStatement> cache; // 使用 Guava Cache 实现的缓存，键为字符串类型的缓存键，值为 PreparedStatement 对象

  /** Constructs a cache with default cache size (= 128). */ // 使用默认缓存大小（128）构造缓存
  public StatementCache() { // 默认构造函数，调用带参数的构造函数并传入默认缓存大小
    this(DEFAULT_CACHE_SIZE); // 调用带 maxSize 参数的构造函数，传入默认值 128
  }

  /**
   * Constructs a cache with the specified max size
   *
   * @param maxSize the max size
   */ // 使用指定的最大缓存大小构造缓存
  public StatementCache(int maxSize) { // 带参数的构造函数，接收缓存的最大大小作为参数
    cache = CacheBuilder.newBuilder().maximumSize(maxSize).build(); // 使用 Guava CacheBuilder 构建缓存，设置最大缓存大小并初始化
  }

  /**
   * Returns a {@link PreparedStatement} associated with the specified cacheKey
   *
   * @param cacheKey a cache key
   * @return a {@code PreparedStatement} associated with the specified cacheKey
   */ // 根据缓存键获取关联的 PreparedStatement
  public PreparedStatement get(String cacheKey) { // 从缓存中获取与指定缓存键关联的 PreparedStatement
    return cache.getIfPresent(cacheKey); // 如果缓存键存在则返回对应的 PreparedStatement，否则返回 null
  }

  /**
   * Associates a {@link PreparedStatement} with a cacheKey in the cache
   *
   * @param cacheKey a cache key
   * @param statement a {@code PreparedStatement}
   */ // 将 PreparedStatement 与缓存键关联并放入缓存
  public void put(String cacheKey, PreparedStatement statement) { // 将指定的 PreparedStatement 存入缓存，使用 cacheKey 作为键
    cache.put(cacheKey, statement); // 将缓存键和 PreparedStatement 对象放入缓存中，如果键已存在则覆盖
  }
}
