package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.io.Key;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A command to retrieve entries from the underlying storage by using an index. The number of {@link
 * Result} can be limited.
 */
@NotThreadSafe // 标记该类不是线程安全的，在多线程环境下使用需要外部同步
public class ScanWithIndex extends Scan { // 使用索引从底层存储检索数据的命令类，继承自Scan基类，支持限制返回结果数量

  ScanWithIndex( // 构造函数：创建一个使用索引的扫描操作，用于内部构建器模式创建实例
      @Nullable String namespace, // 命名空间，可以为null，表示未指定命名空间
      String tableName, // 表名，必须指定，标识要扫描的表
      Key indexKey, // 索引键，用于指定使用哪个索引进行扫描
      @Nullable Consistency consistency, // 一致性级别，可以为null，表示使用默认一致性
      ImmutableMap<String, String> attributes, // 不可变的属性映射，用于传递额外的配置信息
      List<String> projections, // 投影列表，指定要返回的列
      ImmutableSet<Conjunction> conjunctions, // 不可变的连接条件集合，用于构建WHERE子句
      int limit) { // 限制返回的结果数量，0或负数表示不限制
    super( // 调用父类Scan的构造函数，传递所有必要的参数
        namespace, // 传递命名空间
        tableName, // 传递表名
        indexKey, // 传递索引键作为分区键
        consistency, // 传递一致性级别
        attributes, // 传递属性映射
        projections, // 传递投影列表
        conjunctions, // 传递连接条件集合
        null, // 开始键为null，索引扫描不支持范围扫描的开始键
        false, // 包含开始键标志为false
        null, // 结束键为null，索引扫描不支持范围扫描的结束键
        false, // 包含结束键标志为false
        ImmutableList.of(), // 排序字段列表为空，索引扫描不支持自定义排序
        limit); // 传递结果数量限制
  }

  /**
   * @param indexKey an index key
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Scan#newBuilder()} instead
   */
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议器的警告
  public ScanWithIndex(Key indexKey) { // 已废弃的构造函数：仅使用索引键创建扫描实例
    super(indexKey); // 调用父类构造函数，仅传递索引键
  }

  /**
   * Copy a ScanWithIndex.
   *
   * @param scanWithIndex a ScanWithIndex
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Scan#newBuilder(Scan)} instead
   */
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议器的警告
  public ScanWithIndex(ScanWithIndex scanWithIndex) { // 已废弃的构造函数：复制现有的ScanWithIndex实例
    super(scanWithIndex); // 调用父类构造函数，传递要复制的ScanWithIndex实例
  }

  /**
   * Guaranteed to throw an exception.
   *
   * @throws UnsupportedOperationException always
   * @deprecated Unsupported operation.
   */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public ScanWithIndex withStart(Key clusteringKey) { // 已废弃的方法：设置扫描的开始键，索引扫描不支持此操作
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为索引扫描不支持范围扫描的开始键
  }

  /**
   * Guaranteed to throw an exception.
   *
   * @throws UnsupportedOperationException always
   * @deprecated Unsupported operation.
   */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public ScanWithIndex withStart(Key clusteringKey, boolean inclusive) { // 已废弃的方法：设置扫描的开始键及包含标志，索引扫描不支持此操作
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为索引扫描不支持范围扫描的开始键
  }

  /**
   * Guaranteed to throw an exception.
   *
   * @throws UnsupportedOperationException always
   * @deprecated Unsupported operation.
   */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public ScanWithIndex withEnd(Key clusteringKey) { // 已废弃的方法：设置扫描的结束键，索引扫描不支持此操作
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为索引扫描不支持范围扫描的结束键
  }

  /**
   * Guaranteed to throw an exception.
   *
   * @throws UnsupportedOperationException always
   * @deprecated Unsupported operation.
   */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public ScanWithIndex withEnd(Key clusteringKey, boolean inclusive) { // 已废弃的方法：设置扫描的结束键及包含标志，索引扫描不支持此操作
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为索引扫描不支持范围扫描的结束键
  }

  /**
   * Guaranteed to throw an exception.
   *
   * @throws UnsupportedOperationException always
   * @deprecated Unsupported operation.
   */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public ScanWithIndex withOrdering(Ordering ordering) { // 已废弃的方法：设置扫描的排序方式，索引扫描不支持此操作
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为索引扫描不支持自定义排序
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override // 重写父类方法
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  public ScanWithIndex withLimit(int limit) { // 已废弃的方法：设置扫描结果的数量限制
    return (ScanWithIndex) super.withLimit(limit); // 调用父类的withLimit方法并强制转换为ScanWithIndex类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override // 重写父类方法
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  public ScanWithIndex forNamespace(String namespace) { // 已废弃的方法：设置扫描的命名空间
    return (ScanWithIndex) super.forNamespace(namespace); // 调用父类的forNamespace方法并强制转换为ScanWithIndex类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override // 重写父类方法
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  public ScanWithIndex forTable(String tableName) { // 已废弃的方法：设置扫描的表名
    return (ScanWithIndex) super.forTable(tableName); // 调用父类的forTable方法并强制转换为ScanWithIndex类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override // 重写父类方法
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  public ScanWithIndex withConsistency(Consistency consistency) { // 已废弃的方法：设置扫描的一致性级别
    return (ScanWithIndex) super.withConsistency(consistency); // 调用父类的withConsistency方法并强制转换为ScanWithIndex类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override // 重写父类方法
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  public ScanWithIndex withProjection(String projection) { // 已废弃的方法：添加单个投影列
    return (ScanWithIndex) super.withProjection(projection); // 调用父类的withProjection方法并强制转换为ScanWithIndex类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override // 重写父类方法
  @Deprecated // 标记为已废弃，自3.6.0版本起，将在5.0.0版本移除
  public ScanWithIndex withProjections(Collection<String> projections) { // 已废弃的方法：设置投影列集合
    return (ScanWithIndex) super.withProjections(projections); // 调用父类的withProjections方法并强制转换为ScanWithIndex类型返回
  }

  @Override // 重写Object类的equals方法
  public boolean equals(Object o) { // 判断当前ScanWithIndex对象是否与给定对象相等
    if (!super.equals(o)) { // 首先调用父类的equals方法，如果父类判断不相等则直接返回false
      return false; // 返回false，表示两个对象不相等
    }
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 返回true，表示是同一个对象
    }
    return o instanceof ScanWithIndex; // 检查给定对象是否是ScanWithIndex类型的实例
  }

  @Override // 重写Object类的hashCode方法
  public int hashCode() { // 计算当前ScanWithIndex对象的哈希码
    return Objects.hash(super.hashCode()); // 使用父类的哈希码作为当前对象的哈希码
  }

  @Override // 重写Object类的toString方法
  public String toString() { // 生成当前ScanWithIndex对象的字符串表示
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建字符串
        .add("namespace", forNamespace()) // 添加命名空间信息
        .add("table", forTable()) // 添加表名信息
        .add("indexKey", getPartitionKey()) // 添加索引键信息
        .add("consistency", getConsistency()) // 添加一致性级别信息
        .add("attributes", getAttributes()) // 添加属性信息
        .add("projections", getProjections()) // 添加投影列信息
        .add("conjunctions", getConjunctions()) // 添加连接条件信息
        .add("limit", getLimit()) // 添加结果数量限制信息
        .toString(); // 构建并返回最终的字符串
  }
}