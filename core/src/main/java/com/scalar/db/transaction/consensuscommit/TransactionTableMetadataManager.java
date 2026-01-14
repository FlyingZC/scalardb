package com.scalar.db.transaction.consensuscommit; // 包声明，定义类所属的包路径

import com.github.benmanes.caffeine.cache.Caffeine; // 导入Caffeine缓存库，用于构建高性能缓存
import com.github.benmanes.caffeine.cache.LoadingCache; // 导入LoadingCache接口，支持自动加载的缓存
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口，用于获取表元数据
import com.scalar.db.api.Operation; // 导入操作接口，表示数据库操作
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，包含表的schema信息
import com.scalar.db.common.CoreError; // 导入核心错误枚举，定义标准错误消息
import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常，表示存储操作失败
import com.scalar.db.util.ScalarDbUtils; // 导入工具类，提供通用辅助方法
import java.util.Objects; // 导入Objects工具类，用于equals和hashCode
import java.util.concurrent.CompletionException; // 导入完成异常，用于异步操作异常处理
import java.util.concurrent.TimeUnit; // 导入时间单位枚举，用于缓存过期时间配置
import javax.annotation.Nullable; // 导入可空注解，标记可能为null的返回值
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，声明类是线程安全的

@ThreadSafe // 标记此类为线程安全的，可以在多线程环境下安全使用
public class TransactionTableMetadataManager { // 事务表元数据管理器，负责缓存和管理TransactionTableMetadata，使用Caffeine缓存提高性能，支持自动加载和过期策略

  private final LoadingCache<TableKey, TransactionTableMetadata> tableMetadataCache; // 缓存对象，以TableKey为键，TransactionTableMetadata为值，支持自动加载和过期策略，提高元数据访问性能

  public TransactionTableMetadataManager( // 构造函数，初始化事务表元数据管理器，配置缓存策略和加载逻辑
      DistributedStorageAdmin admin, long cacheExpirationTimeSecs) { // 参数：admin用于获取表元数据的存储管理接口，cacheExpirationTimeSecs为缓存过期时间（秒）

    Caffeine<Object, Object> builder = Caffeine.newBuilder(); // 创建Caffeine缓存构建器，用于配置缓存的各种参数
    if (cacheExpirationTimeSecs >= 0) { // 检查缓存过期时间是否有效（非负数）
      builder.expireAfterWrite(cacheExpirationTimeSecs, TimeUnit.SECONDS); // 配置写入后过期策略，指定缓存项在写入后多久过期
    }
    tableMetadataCache = // 初始化缓存对象，构建LoadingCache实例
        builder.build( // 使用构建器创建缓存
            key -> { // 定义缓存加载逻辑，当缓存中不存在指定key时自动执行
              TableMetadata tableMetadata = admin.getTableMetadata(key.namespace, key.table); // 通过存储管理接口获取指定namespace和table的元数据
              if (tableMetadata == null) { // 检查获取的表元数据是否为空
                return null; // 如果表不存在，返回null
              }
              return new TransactionTableMetadata(tableMetadata); // 将原始表元数据包装为事务表元数据对象并返回
            });
  }

  /**
   * Returns a transaction table metadata corresponding to the specified operation.
   *
   * @param operation an operation
   * @return a table metadata. null if the table is not found.
   * @throws ExecutionException if the operation fails
   */
  @Nullable // 标记方法可能返回null值
  public TransactionTableMetadata getTransactionTableMetadata(Operation operation) // 根据操作对象获取对应的事务表元数据，从操作中提取namespace和table信息
      throws ExecutionException { // 声明可能抛出执行异常
    if (!operation.forNamespace().isPresent() || !operation.forTable().isPresent()) { // 检查操作是否包含namespace和table信息
      throw new IllegalArgumentException( // 如果缺少必要信息，抛出非法参数异常
          CoreError.OPERATION_DOES_NOT_HAVE_TARGET_NAMESPACE_OR_TABLE_NAME.buildMessage(operation)); // 使用核心错误枚举构建错误消息
    }
    return getTransactionTableMetadata(operation.forNamespace().get(), operation.forTable().get()); // 调用重载方法，使用提取的namespace和table获取元数据
  }

  /**
   * Returns a transaction table metadata corresponding to the specified namespace and table.
   *
   * @param namespace a namespace
   * @param table a table
   * @return a table metadata. null if the table is not found.
   * @throws ExecutionException if the operation fails
   */
  @Nullable // 标记方法可能返回null值
  public TransactionTableMetadata getTransactionTableMetadata(String namespace, String table) // 根据指定的namespace和table名称获取事务表元数据，优先从缓存获取
      throws ExecutionException { // 声明可能抛出执行异常
    try { // 尝试执行缓存查询
      TableKey key = new TableKey(namespace, table); // 创建表键对象，用于缓存查询
      return tableMetadataCache.get(key); // 从缓存中获取元数据，如果不存在则自动触发加载逻辑
    } catch (CompletionException e) { // 捕获缓存加载过程中的异常
      throw new ExecutionException( // 将异常包装为执行异常
          CoreError.GETTING_TABLE_METADATA_FAILED.buildMessage( // 使用核心错误枚举构建错误消息
              ScalarDbUtils.getFullTableName(namespace, table)), // 获取完整表名用于错误消息
          e.getCause()); // 获取原始异常原因
    }
  }

  private static class TableKey { // 表键内部类，用作缓存的键，封装namespace和table信息
    public final String namespace; // 命名空间字段，不可变，存储表的命名空间
    public final String table; // 表名字段，不可变，存储表的名称

    public TableKey(String namespace, String table) { // 构造函数，初始化表键对象
      this.namespace = namespace; // 设置命名空间字段
      this.table = table; // 设置表名字段
    }

    @Override // 重写Object类的equals方法
    public boolean equals(Object o) { // 判断两个TableKey对象是否相等
      if (this == o) { // 检查是否为同一对象引用
        return true; // 如果是同一引用，返回true
      }
      if (!(o instanceof TableKey)) { // 检查对象是否为TableKey类型
        return false; // 如果类型不匹配，返回false
      }
      TableKey tableKey = (TableKey) o; // 将对象转换为TableKey类型
      return namespace.equals(tableKey.namespace) && table.equals(tableKey.table); // 比较namespace和table字段是否相等
    }

    @Override // 重写Object类的hashCode方法
    public int hashCode() { // 计算对象的哈希值，用于HashMap等集合
      return Objects.hash(namespace, table); // 使用Objects工具类计算基于namespace和table的哈希值
    }
  }
}