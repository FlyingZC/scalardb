package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.io.Key;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A command to retrieve all the entries from the underlying storage. The scan range of clustering
 * key and {@link Ordering} cannot be specified for this command. The number of {@link Result} can
 * be limited. // 用于从底层存储中检索所有条目的命令，该命令不能指定聚类键的扫描范围和排序，但可以限制结果数量
 */
@NotThreadSafe // 非线程安全注解，表示该类不是线程安全的
public class ScanAll extends Scan { // ScanAll类，继承自Scan类，表示全表扫描操作，用于扫描表中的所有数据而不指定分区键范围

  private static final Key DUMMY_PARTITION_KEY = Key.of(); // 虚拟分区键常量，用于构造函数中作为占位符，因为ScanAll不需要指定实际的分区键范围

  ScanAll( // ScanAll构造函数，用于创建全表扫描对象
      String namespace, // 命名空间参数，指定数据库的命名空间
      String tableName, // 表名参数，指定要扫描的表名
      @Nullable Consistency consistency, // 一致性级别参数，可为空，用于指定读取操作的一致性要求
      ImmutableMap<String, String> attributes, // 属性映射，用于存储额外的配置属性
      List<String> projections, // 投影列列表，指定要查询的列名
      ImmutableSet<Conjunction> conjunctions, // 条件连接集合，用于存储过滤条件
      List<Scan.Ordering> orderings, // 排序列表，指定结果的排序方式
      int limit) { // 限制参数，指定返回结果的最大数量
    super( // 调用父类Scan的构造函数
        namespace, // 传递命名空间参数
        tableName, // 传递表名参数
        DUMMY_PARTITION_KEY, // 传递虚拟分区键，因为全表扫描不需要实际的分区键
        consistency, // 传递一致性级别参数
        attributes, // 传递属性映射
        projections, // 传递投影列列表
        conjunctions, // 传递条件连接集合
        null, // 传递null作为起始聚类键，表示不限制扫描起始位置
        false, // 传递false表示起始位置不包含
        null, // 传递null作为结束聚类键，表示不限制扫描结束位置
        false, // 传递false表示结束位置不包含
        orderings, // 传递排序列表
        limit); // 传递限制参数
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Scan#newBuilder()} instead // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan.newBuilder()代替
   */
  @Deprecated // 弃用注解，表示该方法已过时
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  public ScanAll() { // 无参构造函数，已弃用
    super(DUMMY_PARTITION_KEY); // 调用父类构造函数，传入虚拟分区键
  }

  /**
   * Copy a ScanAll. // 复制ScanAll对象
   *
   * @param scanAll a ScanAll // 要复制的ScanAll对象
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Scan#newBuilder(Scan)} instead // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan.newBuilder(Scan)代替
   */
  @Deprecated // 弃用注解
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  public ScanAll(ScanAll scanAll) { // 复制构造函数，已弃用
    super(scanAll); // 调用父类构造函数，传入ScanAll对象进行复制
  }

  /**
   * Guaranteed to throw an exception. // 保证抛出异常
   *
   * @throws UnsupportedOperationException always // 总是抛出不支持操作异常
   * @deprecated Unsupported operation. // 不支持的操作，已弃用
   */
  @Deprecated // 弃用注解
  @Override // 重写父类方法注解
  public ScanAll withStart(Key clusteringKey) { // 设置扫描起始聚类键的方法，ScanAll不支持该方法
    throw new UnsupportedOperationException(); // 抛出不支持操作异常
  }

  /**
   * Guaranteed to throw an exception. // 保证抛出异常
   *
   * @throws UnsupportedOperationException always // 总是抛出不支持操作异常
   * @deprecated Unsupported operation. // 不支持的操作，已弃用
   */
  @Deprecated // 弃用注解
  @Override // 重写父类方法注解
  public ScanAll withStart(Key clusteringKey, boolean inclusive) { // 设置扫描起始聚类键和是否包含的方法，ScanAll不支持该方法
    throw new UnsupportedOperationException(); // 抛出不支持操作异常
  }

  /**
   * Guaranteed to throw an exception. // 保证抛出异常
   *
   * @throws UnsupportedOperationException always // 总是抛出不支持操作异常
   * @deprecated Unsupported operation. // 不支持的操作，已弃用
   */
  @Deprecated // 弃用注解
  @Override // 重写父类方法注解
  public ScanAll withEnd(Key clusteringKey) { // 设置扫描结束聚类键的方法，ScanAll不支持该方法
    throw new UnsupportedOperationException(); // 抛出不支持操作异常
  }

  /**
   * Guaranteed to throw an exception. // 保证抛出异常
   *
   * @throws UnsupportedOperationException always // 总是抛出不支持操作异常
   * @deprecated Unsupported operation. // 不支持的操作，已弃用
   */
  @Deprecated // 弃用注解
  @Override // 重写父类方法注解
  public ScanAll withEnd(Key clusteringKey, boolean inclusive) { // 设置扫描结束聚类键和是否包含的方法，ScanAll不支持该方法
    throw new UnsupportedOperationException(); // 抛出不支持操作异常
  }

  /**
   * Sets the specified scan ordering. Ordering can only be specified with arbitrary columns. To
   * sort results by multiple columns, call this method multiple times in the order of sorting. // 设置指定的扫描排序，排序只能使用任意列指定，要按多列排序，请按排序顺序多次调用此方法
   *
   * @param ordering a scan ordering // 扫描排序对象
   * @return this object // 返回当前对象以支持链式调用
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()} // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan构建器的setter方法代替；要创建Scan构建器，请使用Scan.newBuilder()
   */
  @Deprecated // 弃用注解
  @Override // 重写父类方法注解
  public ScanAll withOrdering(Ordering ordering) { // 设置扫描排序的方法
    return (ScanAll) super.withOrdering(ordering); // 调用父类方法并强制转换为ScanAll类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()} // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan构建器的setter方法代替
   */
  @Override // 重写父类方法注解
  @Deprecated // 弃用注解
  public ScanAll withLimit(int limit) { // 设置结果数量限制的方法
    return (ScanAll) super.withLimit(limit); // 调用父类方法并强制转换为ScanAll类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()} // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan构建器的setter方法代替
   */
  @Override // 重写父类方法注解
  @Deprecated // 弃用注解
  public ScanAll forNamespace(String namespace) { // 设置命名空间的方法
    return (ScanAll) super.forNamespace(namespace); // 调用父类方法并强制转换为ScanAll类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()} // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan构建器的setter方法代替
   */
  @Override // 重写父类方法注解
  @Deprecated // 弃用注解
  public ScanAll forTable(String tableName) { // 设置表名的方法
    return (ScanAll) super.forTable(tableName); // 调用父类方法并强制转换为ScanAll类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()} // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan构建器的setter方法代替
   */
  @Override // 重写父类方法注解
  @Deprecated // 弃用注解
  public ScanAll withConsistency(Consistency consistency) { // 设置一致性级别的方法
    return (ScanAll) super.withConsistency(consistency); // 调用父类方法并强制转换为ScanAll类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()} // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan构建器的setter方法代替
   */
  @Override // 重写父类方法注解
  @Deprecated // 弃用注解
  public ScanAll withProjection(String projection) { // 添加单个投影列的方法
    return (ScanAll) super.withProjection(projection); // 调用父类方法并强制转换为ScanAll类型返回
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()} // 自3.6.0版本起已弃用，将在5.0.0版本中移除，请使用Scan构建器的setter方法代替
   */
  @Override // 重写父类方法注解
  @Deprecated // 弃用注解
  public ScanAll withProjections(Collection<String> projections) { // 添加多个投影列的方法
    return (ScanAll) super.withProjections(projections); // 调用父类方法并强制转换为ScanAll类型返回
  }

  @Override // 重写父类方法注解
  public boolean equals(Object o) { // 重写equals方法，用于比较两个ScanAll对象是否相等
    if (!super.equals(o)) { // 首先调用父类的equals方法进行比较
      return false; // 如果父类比较结果为false，直接返回false
    }
    if (o == this) { // 检查对象是否为同一个引用
      return true; // 如果是同一个引用，返回true
    }
    return o instanceof ScanAll; // 检查对象是否为ScanAll类型
  }

  @Override // 重写父类方法注解
  public int hashCode() { // 重写hashCode方法，用于支持HashMap等数据结构
    return Objects.hash(super.hashCode()); // 基于父类的hashCode值生成当前对象的hashCode
  }

  @Override // 重写父类方法注解
  public String toString() { // 重写toString方法，用于生成对象的字符串表示
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建字符串
        .add("namespace", forNamespace()) // 添加命名空间信息
        .add("table", forTable()) // 添加表名信息
        .add("consistency", getConsistency()) // 添加一致性级别信息
        .add("attributes", getAttributes()) // 添加属性信息
        .add("projections", getProjections()) // 添加投影列信息
        .add("conjunctions", getConjunctions()) // 添加条件连接信息
        .add("orderings", getOrderings()) // 添加排序信息
        .add("limit", getLimit()) // 添加限制数量信息
        .toString(); // 生成最终的字符串表示
  }
}