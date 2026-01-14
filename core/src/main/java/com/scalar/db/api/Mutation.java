package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Key;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * An abstraction for mutation operations such as {@link Put}, {@link Delete}, {@link Insert},
 * {@link Upsert}, and {@link Update}.
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe
public abstract class Mutation extends Operation { // 变更操作的抽象基类，封装了Put、Delete、Insert、Upsert和Update等数据修改操作的公共属性和行为，继承自Operation类作为scalardb框架中所有数据变更操作的顶层抽象

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated @Nullable private MutationCondition condition; // 变更条件，用于条件性更新操作（如CAS操作），已标记为废弃，将在5.0.0版本中移除

  Mutation(
      @Nullable String namespace,
      String tableName,
      Key partitionKey,
      @Nullable Key clusteringKey,
      @Nullable Consistency consistency,
      ImmutableMap<String, String> attributes,
      @Nullable MutationCondition condition) { // 构造函数，初始化变更操作的基本参数，包括命名空间、表名、分区键、聚类键、一致性级别、属性映射和变更条件
    super(namespace, tableName, partitionKey, clusteringKey, consistency, attributes); // 调用父类Operation的构造函数初始化公共属性
    this.condition = condition; // 设置变更条件
  }

  /**
   * @param partitionKey a partition key
   * @param clusteringKey a clustering key
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  public Mutation(Key partitionKey, Key clusteringKey) { // 已废弃的构造函数，仅使用分区键和聚类键创建变更操作，将在5.0.0版本中移除
    super(partitionKey, clusteringKey); // 调用父类构造函数初始化键值
    condition = null; // 初始化变更条件为null
  }

  /**
   * @param mutation a mutation
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  public Mutation(Mutation mutation) { // 已废弃的拷贝构造函数，基于现有Mutation对象创建新对象，将在5.0.0版本中移除
    super(mutation); // 调用父类构造函数复制属性
    condition = mutation.condition; // 复制变更条件
  }

  /**
   * Returns the {@link MutationCondition}
   *
   * @return {@code MutationCondition}
   * @deprecated As of release 3.13.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  @Nonnull
  public Optional<MutationCondition> getCondition() { // 获取变更条件，返回Optional包装的MutationCondition对象，已废弃
    return Optional.ofNullable(condition); // 将可能为null的condition包装为Optional返回
  }

  /**
   * Sets the specified {@link MutationCondition}
   *
   * @param condition a {@code MutationCondition}
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0.
   */
  @Deprecated
  public Mutation withCondition(MutationCondition condition) { // 设置变更条件，采用链式调用风格，已废弃
    this.condition = condition; // 设置变更条件
    return this; // 返回当前对象以支持链式调用
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Mutation} and
   *   <li>both instances have the same condition
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，判断两个Mutation对象是否相等，需满足父类相等、类型相同且变更条件相同
    if (!super.equals(o)) { // 先调用父类equals方法判断父类属性是否相等
      return false; // 父类不相等则直接返回false
    }
    if (o == this) { // 判断是否为同一对象引用
      return true; // 同一对象引用则返回true
    }
    if (!(o instanceof Mutation)) { // 判断对象类型是否为Mutation
      return false; // 类型不匹配则返回false
    }
    Mutation other = (Mutation) o; // 将对象转换为Mutation类型
    return Objects.equals(condition, other.condition); // 比较变更条件是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，基于父类hashCode和变更条件生成哈希码
    return Objects.hash(super.hashCode(), condition); // 组合父类hashCode和condition生成哈希码
  }

  @Override
  public String toString() { // 重写toString方法，生成对象的字符串表示，便于调试和日志输出
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建toString字符串
        .add("namespace", forNamespace()) // 添加命名空间信息
        .add("table", forTable()) // 添加表名信息
        .add("partitionKey", getPartitionKey()) // 添加分区键信息
        .add("clusteringKey", getClusteringKey()) // 添加聚类键信息
        .add("consistency", getConsistency()) // 添加一致性级别信息
        .add("condition", condition) // 添加变更条件信息
        .toString(); // 生成最终的字符串表示
  }
}
