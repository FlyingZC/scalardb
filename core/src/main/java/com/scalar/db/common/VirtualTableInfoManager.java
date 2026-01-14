package com.scalar.db.common;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.Operation;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.util.ScalarDbUtils;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;

/** A class that manages and caches virtual table information. */ // 虚拟表信息管理类，负责管理和缓存虚拟表的元数据信息，使用Caffeine缓存提高性能
@ThreadSafe
public class VirtualTableInfoManager { // 虚拟表信息管理器，提供线程安全的虚拟表信息查询和缓存功能

  private final LoadingCache<TableKey, Optional<VirtualTableInfo>> virtualTableInfoCache; // 虚拟表信息缓存，使用Caffeine的LoadingCache实现，以TableKey为键，Optional<VirtualTableInfo>为值，支持自动加载和过期策略

  public VirtualTableInfoManager(DistributedStorageAdmin admin, long cacheExpirationTimeSecs) { // 构造函数，初始化虚拟表信息管理器，参数admin用于获取虚拟表信息，cacheExpirationTimeSecs指定缓存过期时间（秒）
    Caffeine<Object, Object> builder = Caffeine.newBuilder(); // 创建Caffeine缓存构建器
    if (cacheExpirationTimeSecs >= 0) { // 如果缓存过期时间大于等于0，则设置写入后过期策略
      builder.expireAfterWrite(cacheExpirationTimeSecs, TimeUnit.SECONDS); // 设置缓存项在写入后指定秒数后过期
    }
    virtualTableInfoCache = // 构建缓存并指定加载逻辑
        builder.build(key -> admin.getVirtualTableInfo(key.namespace, key.table)); // 当缓存未命中时，通过admin.getVirtualTableInfo方法从存储中加载虚拟表信息
  }

  /**
   * Returns virtual table information corresponding to the specified operation.
   *
   * @param operation an operation
   * @return the virtual table information or null if the table is not a virtual table
   * @throws ExecutionException if the operation fails
   * @throws IllegalArgumentException if the table does not exist
   */
  @Nullable
  public VirtualTableInfo getVirtualTableInfo(Operation operation) throws ExecutionException { // 根据操作对象获取对应的虚拟表信息，参数operation包含命名空间和表名信息
    if (!operation.forNamespace().isPresent() || !operation.forTable().isPresent()) { // 检查操作对象是否指定了命名空间和表名
      throw new IllegalArgumentException( // 如果缺少命名空间或表名，抛出非法参数异常
          CoreError.OPERATION_DOES_NOT_HAVE_TARGET_NAMESPACE_OR_TABLE_NAME.buildMessage(operation)); // 使用错误消息构建器生成详细的错误信息
    }
    return getVirtualTableInfo(operation.forNamespace().get(), operation.forTable().get()); // 调用重载方法，使用命名空间和表名获取虚拟表信息
  }

  /**
   * Returns virtual table information corresponding to the specified namespace and table.
   *
   * @param namespace a namespace to retrieve
   * @param table a table to retrieve
   * @return the virtual table information or null if the table is not a virtual table
   * @throws ExecutionException if the operation fails
   * @throws IllegalArgumentException if the table does not exist
   */
  @Nullable
  public VirtualTableInfo getVirtualTableInfo(String namespace, String table) // 根据命名空间和表名获取虚拟表信息，参数namespace指定命名空间，参数table指定表名
      throws ExecutionException { // 可能抛出执行异常
    try { // 尝试从缓存中获取虚拟表信息
      TableKey key = new TableKey(namespace, table); // 创建表键对象，用于缓存查询
      Optional<VirtualTableInfo> virtualTableInfo = virtualTableInfoCache.get(key); // 从缓存中获取虚拟表信息，如果缓存未命中则自动加载
      assert virtualTableInfo != null; // 断言获取的Optional对象不为null，这是LoadingCache的保证
      return virtualTableInfo.orElse(null); // 如果Optional中有值则返回VirtualTableInfo，否则返回null（表示不是虚拟表）
    } catch (CompletionException e) { // 捕获缓存加载过程中的异步完成异常
      throw new ExecutionException( // 将CompletionException转换为ExecutionException抛出
          CoreError.GETTING_VIRTUAL_TABLE_INFO_FAILED.buildMessage( // 使用错误消息构建器生成获取虚拟表信息失败的错误信息
              ScalarDbUtils.getFullTableName(namespace, table)), // 获取完整的表名（命名空间.表名）用于错误消息
          e.getCause()); // 获取原始异常原因作为ExecutionException的原因
    }
  }

  @VisibleForTesting
  static class TableKey { // 表键类，用于作为缓存的键，封装命名空间和表名
    public final String namespace; // 命名空间字段，用于标识表的命名空间
    public final String table; // 表名字段，用于标识表名

    public TableKey(String namespace, String table) { // 构造函数，初始化表键对象
      this.namespace = namespace; // 设置命名空间
      this.table = table; // 设置表名
    }

    @Override
    public boolean equals(Object o) { // 重写equals方法，用于比较两个TableKey对象是否相等
      if (this == o) { // 如果是同一个对象引用，直接返回true
        return true;
      }
      if (!(o instanceof TableKey)) { // 如果对象类型不是TableKey，返回false
        return false;
      }
      TableKey tableKey = (TableKey) o; // 将对象强转为TableKey类型
      return namespace.equals(tableKey.namespace) && table.equals(tableKey.table); // 比较命名空间和表名是否都相等
    }

    @Override
    public int hashCode() { // 重写hashCode方法，用于支持基于哈希的集合操作
      return Objects.hash(namespace, table); // 使用Objects.hash方法生成基于命名空间和表名的哈希码
    }
  }
}
