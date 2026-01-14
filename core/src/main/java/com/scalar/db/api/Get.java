package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.GetBuilder.BuildableGetOrGetWithIndexFromExisting;
import com.scalar.db.api.GetBuilder.Namespace;
import com.scalar.db.io.Key;
import java.util.Collection;
import java.util.List;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A command to retrieve an entry from the underlying storage.
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe
public class Get extends Selection { // Get类表示从底层存储中检索条目的命令，继承自Selection基类，用于定义查询操作的基本结构，标记为非线程安全

  Get( // Get类的全参构造函数，用于创建一个完整的Get操作实例，包含所有必要的查询参数
      @Nullable String namespace, // 命名空间参数，可为空，表示数据库的逻辑命名空间
      String tableName, // 表名参数，必填，指定要查询的表
      Key partitionKey, // 分区键参数，必填，用于定位数据所在的分区
      @Nullable Key clusteringKey, // 聚类键参数，可为空，用于在分区内定位具体数据行
      @Nullable Consistency consistency, // 一致性级别参数，可为空，定义读取操作的一致性要求（如LINEARIZABLE/EVENTUAL）
      ImmutableMap<String, String> attributes, // 属性映射参数，不可变Map，存储操作的额外属性信息
      List<String> projections, // 投影列表参数，指定要返回的列名列表，用于列裁剪优化
      ImmutableSet<Conjunction> conjunctions) { // 联合条件集合参数，不可变Set，存储查询的过滤条件组合
    super( // 调用父类Selection的构造函数，将所有参数传递给父类进行初始化
        namespace, // 传递命名空间参数
        tableName, // 传递表名参数
        partitionKey, // 传递分区键参数
        clusteringKey, // 传递聚类键参数
        consistency, // 传递一致性级别参数
        attributes, // 传递属性映射参数
        projections, // 传递投影列表参数
        conjunctions); // 传递联合条件集合参数
  }

  /**
   * Constructs a {@code Get} with the specified partition {@code Key}.
   *
   * @param partitionKey a partition key (it might be composed of multiple values)
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link Get#newBuilder()}
   *     instead
   */
  @Deprecated
  @SuppressWarnings("InlineMeSuggester")
  public Get(Key partitionKey) { // 已过时的构造函数，仅使用分区键创建Get实例，推荐使用newBuilder()方法替代
    this(partitionKey, null); // 调用双参构造函数，聚类键设为null
  }

  /**
   * Constructs a {@code Get} with the specified partition {@link Key} and the clustering {@link
   * Key}.
   *
   * @param partitionKey a partition {@code Key} (it might be composed of multiple values)
   * @param clusteringKey a clustering {@code Key} (it might be composed of multiple values)
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link Get#newBuilder()}
   *     instead
   */
  @Deprecated
  @SuppressWarnings("InlineMeSuggester")
  public Get(Key partitionKey, Key clusteringKey) { // 已过时的构造函数，使用分区键和聚类键创建Get实例，推荐使用newBuilder()方法替代
    super(partitionKey, clusteringKey); // 调用父类Selection的构造函数，传递分区键和聚类键
  }

  /**
   * Copy a Get.
   *
   * @param get a Get
   * @deprecated Use {@link Get#newBuilder(Get)} instead
   */
  @Deprecated
  @SuppressWarnings("InlineMeSuggester")
  public Get(Get get) { // 已过时的拷贝构造函数，基于现有Get对象创建新实例，推荐使用newBuilder(Get)方法替代
    super(get); // 调用父类Selection的拷贝构造函数，复制所有属性
  }

  /**
   * Build a {@code Get} operation using a builder.
   *
   * @return a {@code Get} operation builder
   */
  public static Namespace newBuilder() { // 创建一个新的Get操作构建器，返回Namespace构建器作为构建链的起点
    return new Namespace(); // 实例化并返回Namespace构建器对象
  }

  /**
   * Build a {@code Get} operation from an existing {@code Get} object using a builder. The builder
   * will be parametrized by default with all the existing {@code Get} parameters.
   *
   * @param get an existing {@code Get} operation
   * @return a {@code Get} operation builder
   */
  public static BuildableGetOrGetWithIndexFromExisting newBuilder(Get get) { // 基于现有Get对象创建构建器，预设所有现有参数
    checkNotNull(get); // 校验get参数不为空，使用Guava的Preconditions工具
    return new BuildableGetOrGetWithIndexFromExisting(get); // 返回已预设参数的构建器实例
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */
  @Deprecated
  @Override
  public Get forNamespace(String namespace) { // 已过时的方法，设置命名空间，推荐使用Get builder的setter方法
    return (Get) super.forNamespace(namespace); // 调用父类方法并强制转换为Get类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */
  @Deprecated
  @Override
  public Get forTable(String tableName) { // 已过时的方法，设置表名，推荐使用Get builder的setter方法
    return (Get) super.forTable(tableName); // 调用父类方法并强制转换为Get类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */
  @Deprecated
  @Override
  public Get withConsistency(Consistency consistency) { // 已过时的方法，设置一致性级别，推荐使用Get builder的setter方法
    return (Get) super.withConsistency(consistency); // 调用父类方法并强制转换为Get类型
  }

  @Override
  public void accept(OperationVisitor v) { // 访问者模式方法，接受操作访问者对象，用于遍历和操作Get实例
    v.visit(this); // 调用访问者的visit方法，将当前Get实例传递给访问者处理
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */
  @Deprecated
  @Override
  public Get withProjection(String projection) { // 已过时的方法，添加单个投影列，推荐使用Get builder的setter方法
    return (Get) super.withProjection(projection); // 调用父类方法并强制转换为Get类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */
  @Deprecated
  @Override
  public Get withProjections(Collection<String> projections) { // 已过时的方法，设置投影列集合，推荐使用Get builder的setter方法
    return (Get) super.withProjections(projections); // 调用父类方法并强制转换为Get类型
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Get}
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较Get对象的相等性
    if (!super.equals(o)) { // 首先调用父类的equals方法检查父类属性是否相等
      return false; // 如果父类属性不相等，直接返回false
    }
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 如果是同一引用，返回true
    }
    return o instanceof Get; // 最后检查对象是否是Get类的实例
  }

  @Override
  public String toString() { // 重写toString方法，用于生成Get对象的字符串表示，便于调试和日志输出
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects工具类构建toString字符串
        .add("namespace", forNamespace()) // 添加命名空间信息
        .add("table", forTable()) // 添加表名信息
        .add("partitionKey", getPartitionKey()) // 添加分区键信息
        .add("clusteringKey", getClusteringKey()) // 添加聚类键信息
        .add("consistency", getConsistency()) // 添加一致性级别信息
        .add("attributes", getAttributes()) // 添加属性映射信息
        .add("projections", getProjections()) // 添加投影列表信息
        .add("conjunctions", getConjunctions()) // 添加联合条件集合信息
        .toString(); // 生成最终的字符串表示
  }
}
