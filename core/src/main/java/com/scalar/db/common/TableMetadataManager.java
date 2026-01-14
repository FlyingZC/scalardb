package com.scalar.db.common;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.scalar.db.api.Admin;
import com.scalar.db.api.Operation;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.util.ScalarDbUtils;
import com.scalar.db.util.ThrowableFunction;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;

/** A class that manages and caches table metadata */ // 一个用于管理和缓存表元数据的类，使用Caffeine缓存框架提高性能
@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class TableMetadataManager { // 表元数据管理器，负责获取、缓存和管理ScalarDB中的表元数据信息

  private final LoadingCache<TableKey, TableMetadata> tableMetadataCache; // 使用Caffeine的LoadingCache缓存表元数据，键为TableKey(namespace+table)，值为TableMetadata对象，支持自动加载和过期

  public TableMetadataManager(Admin admin, long cacheExpirationTimeSecs) { // 构造函数，接收Admin接口和缓存过期时间(秒)，用于初始化表元数据管理器
    this(key -> admin.getTableMetadata(key.namespace, key.table), cacheExpirationTimeSecs); // 调用另一个构造函数，传入一个lambda函数作为元数据加载器，该函数通过Admin接口获取指定namespace和table的元数据
  }

  public TableMetadataManager( // 构造函数，接收自定义的元数据获取函数和缓存过期时间，提供更灵活的元数据加载方式
      ThrowableFunction<TableKey, TableMetadata, Exception> getTableMetadataFunc, // 自定义的表元数据获取函数，允许注入不同的元数据加载逻辑
      long cacheExpirationTimeSecs) { // 缓存过期时间(秒)，负数表示永不过期
    Caffeine<Object, Object> builder = Caffeine.newBuilder(); // 创建Caffeine缓存构建器，用于配置缓存的各种参数
    if (cacheExpirationTimeSecs >= 0) { // 检查缓存过期时间是否为非负数
      builder.expireAfterWrite(cacheExpirationTimeSecs, TimeUnit.SECONDS); // 如果过期时间有效，则设置写入后过期策略，指定时间后缓存项自动失效
    }
    tableMetadataCache = builder.build(getTableMetadataFunc::apply); // 构建LoadingCache实例，使用传入的函数作为缓存加载器，当缓存中不存在某个key时会自动调用该函数加载
  }

  /**
   * Returns a table metadata corresponding to the specified operation.
   *
   * @param operation an operation
   * @return a table metadata. null if the table is not found.
   * @throws ExecutionException if the operation fails
   */
  public TableMetadata getTableMetadata(Operation operation) throws ExecutionException { // 根据操作对象获取对应的表元数据，从操作中提取namespace和table名称
    if (!operation.forNamespace().isPresent() || !operation.forTable().isPresent()) { // 检查操作对象是否包含namespace和table信息
      throw new IllegalArgumentException( // 如果缺少必要信息，抛出非法参数异常
          CoreError.OPERATION_DOES_NOT_HAVE_TARGET_NAMESPACE_OR_TABLE_NAME.buildMessage(operation)); // 使用CoreError构建错误消息，提示操作缺少目标namespace或table名称
    }
    return getTableMetadata(operation.forNamespace().get(), operation.forTable().get()); // 调用另一个重载方法，使用提取出的namespace和table名称获取元数据
  }

  /**
   * Returns a table metadata corresponding to the specified namespace and table.
   *
   * @param namespace a namespace to retrieve
   * @param table a table to retrieve
   * @return a table metadata. null if the table is not found.
   * @throws ExecutionException if the operation fails
   */
  @Nullable // 标注返回值可能为null，表示表可能不存在
  public TableMetadata getTableMetadata(String namespace, String table) throws ExecutionException { // 根据namespace和table名称获取表元数据，这是核心的获取方法
    try { // 开始try-catch块，处理可能的异常
      TableKey key = new TableKey(namespace, table); // 创建TableKey对象作为缓存的键，组合namespace和table
      return tableMetadataCache.get(key); // 从缓存中获取元数据，如果缓存中不存在则自动调用加载函数获取
    } catch (CompletionException e) { // 捕获CompletionException，这是异步加载过程中可能抛出的异常
      throw new ExecutionException( // 将CompletionException转换为ExecutionException抛出，符合ScalarDB的异常处理规范
          CoreError.GETTING_TABLE_METADATA_FAILED.buildMessage( // 使用CoreError构建获取元数据失败的错误消息
              ScalarDbUtils.getFullTableName(namespace, table)), // 获取完整的表名(namespace.table)用于错误消息
          e.getCause()); // 传递原始异常的cause作为新异常的cause
    }
  }

  public static class TableKey { // 静态内部类，用作缓存键，组合namespace和table名称，确保能够唯一标识一个表
    public final String namespace; // 表所在的命名空间，final字段保证不可变
    public final String table; // 表名称，final字段保证不可变

    public TableKey(String namespace, String table) { // 构造函数，初始化namespace和table字段
      this.namespace = namespace; // 设置namespace字段
      this.table = table; // 设置table字段
    }

    @Override
    public boolean equals(Object o) { // 重写equals方法，用于比较两个TableKey对象是否相等
      if (this == o) { // 首先检查是否是同一个对象引用
        return true; // 如果是同一个引用，直接返回true
      }
      if (!(o instanceof TableKey)) { // 检查传入对象是否是TableKey类型
        return false; // 如果不是TableKey类型，返回false
      }
      TableKey tableKey = (TableKey) o; // 将对象转换为TableKey类型
      return namespace.equals(tableKey.namespace) && table.equals(tableKey.table); // 比较namespace和table字段是否都相等
    }

    @Override
    public int hashCode() { // 重写hashCode方法，确保与equals方法一致，用于在哈希表(如缓存)中正确存储和查找
      return Objects.hash(namespace, table); // 使用Objects.hash方法组合namespace和table的哈希值
    }
  }
}