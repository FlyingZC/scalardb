package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.DeleteBuilder.BuildableFromExisting;
import com.scalar.db.api.DeleteBuilder.Namespace;
import com.scalar.db.io.Key;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A command to delete an entry from the underlying storage.
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe
public class Delete extends Mutation { // 删除操作类，用于从底层存储中删除一条记录，继承自Mutation基类，表示一种变异操作

  Delete( // 构造函数，用于创建Delete对象，由Builder模式调用，不对外暴露
      @Nullable String namespace, // 命名空间参数，可为null，表示数据库的逻辑命名空间
      String tableName, // 表名参数，指定要操作的目标表
      Key partitionKey, // 分区键参数，用于标识数据所在的分区，是删除操作的核心定位条件
      @Nullable Key clusteringKey, // 聚簇键参数，可为null，用于在分区内精确定位记录
      @Nullable Consistency consistency, // 一致性级别参数，可为null，指定读操作的一致性要求
      ImmutableMap<String, String> attributes, // 属性映射参数，用于传递额外的元数据或配置信息
      @Nullable MutationCondition condition) { // 条件参数，可为null，用于实现条件删除（CAS操作）
    super(namespace, tableName, partitionKey, clusteringKey, consistency, attributes, condition); // 调用父类Mutation的构造函数初始化基础字段
  }

  /**
   * Constructs a {@code Delete} with the specified partition {@code Key}.
   *
   * @param partitionKey a partition key (it might be composed of multiple values)
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Delete#newBuilder()} instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Delete(Key partitionKey) { // 已废弃的构造函数，仅使用分区键创建Delete对象
    this(partitionKey, null); // 调用双参数构造函数，聚簇键设为null
  }

  /**
   * Constructs a {@code Delete} with the specified partition {@link Key} and the clustering {@link
   * Key}.
   *
   * @param partitionKey a partition {@code Key} (it might be composed of multiple values)
   * @param clusteringKey a clustering {@code Key} (it might be composed of multiple values)
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Delete#newBuilder()} instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Delete(Key partitionKey, Key clusteringKey) { // 已废弃的构造函数，使用分区键和聚簇键创建Delete对象
    super(partitionKey, clusteringKey); // 调用父类Mutation的构造函数初始化键值
  }

  /**
   * Copy a Delete.
   *
   * @param delete a Delete
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Delete#newBuilder(Delete)} instead.
   */
  @Deprecated
  public Delete(Delete delete) { // 已废弃的拷贝构造函数，用于复制现有Delete对象
    super(delete); // 调用父类Mutation的拷贝构造函数
  }

  /**
   * Build a {@code Delete} operation using a builder.
   *
   * @return a {@code Delete} operation builder
   */
  public static Namespace newBuilder() { // 静态工厂方法，创建Delete操作的Builder实例，使用Builder模式构建对象
    return new Namespace(); // 返回Namespace类型的Builder，用于链式调用设置删除操作的各种参数
  }

  /**
   * Build a {@code Delete} operation from an existing {@code Delete} object using a builder. The
   * builder will be parametrized by default with all the existing {@code Delete} parameters.
   *
   * @param delete an existing {@code Delete} operation
   * @return a {@code Delete} operation builder
   */
  public static BuildableFromExisting newBuilder(Delete delete) { // 静态工厂方法，基于现有Delete对象创建Builder，用于修改或复制现有删除操作
    checkNotNull(delete); // 检查delete参数不为null，使用Guava的前置条件检查
    return new BuildableFromExisting(delete); // 返回BuildableFromExisting类型的Builder，预填充了现有Delete的所有参数
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Delete builder instead; to create a Delete builder, use {@link Delete#newBuilder()}
   */
  @Override
  @Deprecated
  public Delete forNamespace(String namespace) { // 已废弃的方法，设置命名空间并返回当前对象，支持链式调用
    return (Delete) super.forNamespace(namespace); // 调用父类方法并强制转换为Delete类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Delete builder instead; to create a Delete builder, use {@link Delete#newBuilder()}
   */
  @Override
  @Deprecated
  public Delete forTable(String tableName) { // 已废弃的方法，设置表名并返回当前对象，支持链式调用
    return (Delete) super.forTable(tableName); // 调用父类方法并强制转换为Delete类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Delete builder instead; to create a Delete builder, use {@link Delete#newBuilder()}
   */
  @Override
  @Deprecated
  public Delete withConsistency(Consistency consistency) { // 已废弃的方法，设置一致性级别并返回当前对象，支持链式调用
    return (Delete) super.withConsistency(consistency); // 调用父类方法并强制转换为Delete类型
  }

  @Override
  public void accept(OperationVisitor v) { // 访问者模式方法，让访问者对象处理当前Delete操作
    v.visit(this); // 调用访问者的visit方法，将自身作为参数传入
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Delete builder instead; to create a Delete builder, use {@link Delete#newBuilder()}
   */
  @Override
  @Deprecated
  public Delete withCondition(MutationCondition condition) { // 已废弃的方法，设置删除条件并返回当前对象，支持链式调用
    return (Delete) super.withCondition(condition); // 调用父类方法并强制转换为Delete类型
  }

  @Nonnull
  @Override
  public Optional<MutationCondition> getCondition() { // 获取删除条件，返回Optional包装的条件对象
    return super.getCondition(); // 调用父类方法获取条件，Optional保证不会返回null
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Delete}
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，判断两个Delete对象是否相等
    if (!super.equals(o)) { // 首先调用父类的equals方法判断父类字段是否相等
      return false; // 父类字段不相等则直接返回false
    }
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 同一引用则返回true
    }
    return o instanceof Delete; // 最后检查对象是否是Delete类型
  }

  @Override
  public String toString() { // 重写toString方法，生成Delete对象的字符串表示，用于调试和日志
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects工具类构建toString字符串
        .add("namespace", forNamespace()) // 添加命名空间字段
        .add("table", forTable()) // 添加表名字段
        .add("partitionKey", getPartitionKey()) // 添加分区键字段
        .add("clusteringKey", getClusteringKey()) // 添加聚簇键字段
        .add("consistency", getConsistency()) // 添加一致性级别字段
        .add("attributes", getAttributes()) // 添加属性映射字段
        .add("condition", getCondition()) // 添加条件字段
        .toString(); // 生成最终的字符串
  }
}