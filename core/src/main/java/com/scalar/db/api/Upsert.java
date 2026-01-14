package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

/** A command to insert an entry into or update an entry in the underlying storage. */
@NotThreadSafe
public class Upsert extends Mutation { // Upsert类：表示向底层存储插入或更新条目的命令，继承自Mutation基类，支持"存在则更新、不存在则插入"的语义，标记为非线程安全

  private final ImmutableMap<String, Column<?>> columns; // 成员变量：不可变的列映射表，存储列名到列对象的映射，用于保存要插入或更新的所有列数据

  Upsert(
      @Nullable String namespace,
      String tableName,
      Key partitionKey,
      @Nullable Key clusteringKey,
      ImmutableMap<String, String> attributes,
      ImmutableMap<String, Column<?>> columns) { // 构造函数：初始化Upsert对象，接收命名空间、表名、分区键、聚类键、属性映射和列映射，调用父类Mutation构造函数时传入null表示不支持条件、null表示不支持一致性级别
    super(namespace, tableName, partitionKey, clusteringKey, null, attributes, null); // 调用父类Mutation构造函数，传入null表示不支持条件和一致性级别
    this.columns = columns; // 将传入的列映射赋值给成员变量，使用ImmutableMap确保不可变性
  }

  public Map<String, Column<?>> getColumns() { // 方法：获取Upsert操作中的所有列数据，返回不可变的列映射表
    return columns; // 直接返回成员变量columns，由于是ImmutableMap，返回的对象不可被修改
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Nonnull
  @Override
  public Optional<MutationCondition> getCondition() { // 方法：获取条件（已废弃），Upsert操作不支持条件，抛出UnsupportedOperationException异常
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Upsert不允许使用条件
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public Mutation withCondition(MutationCondition condition) { // 方法：设置条件（已废弃），Upsert操作不支持条件，抛出UnsupportedOperationException异常
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Upsert不允许设置条件
  }

  @Override
  public Consistency getConsistency() { // 方法：获取一致性级别，Upsert操作不支持自定义一致性级别，抛出UnsupportedOperationException异常
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Upsert不允许设置一致性级别
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Operation withConsistency(Consistency consistency) { // 方法：设置一致性级别（已废弃），Upsert操作不支持自定义一致性级别，抛出UnsupportedOperationException异常
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Upsert不允许设置一致性级别
  }

  @Override
  public void accept(OperationVisitor v) { // 方法：接受访问者模式的访问，将当前Upsert对象传递给访问者进行处理，实现访问者模式的双向派发
    v.visit(this); // 调用访问者的visit方法，传入当前Upsert对象，让访问者处理Upsert操作
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Upsert} and
   *   <li>both instances have the same values
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 方法：判断两个Upsert对象是否相等，需要满足父类相等且都是Upsert类型且列映射相同
    if (!super.equals(o)) { // 首先调用父类Mutation的equals方法，如果父类不相等则直接返回false
      return false; // 返回false表示不相等
    }
    if (o == this) { // 判断是否为同一个对象引用，如果是则直接返回true
      return true; // 返回true表示相等
    }
    if (!(o instanceof Upsert)) { // 判断对象类型是否为Upsert，如果不是则返回false
      return false; // 返回false表示不相等
    }
    Upsert other = (Upsert) o; // 将对象强制转换为Upsert类型
    return columns.equals(other.columns); // 比较两个Upsert对象的columns成员变量是否相等，返回比较结果
  }

  @Override
  public int hashCode() { // 方法：计算Upsert对象的哈希值，基于父类哈希值和列映射的哈希值组合计算
    return Objects.hash(super.hashCode(), columns); // 使用Objects.hash方法组合父类hashCode和columns的hashCode，确保equals为true的对象hashCode也相同
  }

  @Override
  public String toString() { // 方法：将Upsert对象转换为字符串表示，包含命名空间、表名、分区键、聚类键、属性和列等信息，便于调试和日志输出
    return MoreObjects.toStringHelper(this) // 使用MoreObjects工具类构建字符串表示
        .add("namespace", forNamespace()) // 添加命名空间信息
        .add("table", forTable()) // 添加表名信息
        .add("partitionKey", getPartitionKey()) // 添加分区键信息
        .add("clusteringKey", getClusteringKey()) // 添加聚类键信息
        .add("attributes", getAttributes()) // 添加属性信息
        .add("columns", getColumns()) // 添加列信息
        .toString(); // 生成最终的字符串表示
  }

  /**
   * Build a {@code Upsert} operation using a builder.
   *
   * @return a {@code Upsert} operation builder
   */
  public static UpsertBuilder.Namespace newBuilder() { // 静态方法：创建一个新的UpsertBuilder构建器，用于通过流式API构建Upsert操作对象
    return new UpsertBuilder.Namespace(); // 返回UpsertBuilder的Namespace内部类实例，开始构建流程
  }

  /**
   * Build a {@code Upsert} operation from an existing {@code Upsert} object using a builder. The
   * builder will be parametrized by default with all the existing {@code Upsert} parameters.
   *
   * @param upsert an existing {@code Upsert} operation
   * @return a {@code Upsert} operation builder
   */
  public static UpsertBuilder.BuildableFromExisting newBuilder(Upsert upsert) { // 静态方法：基于现有Upsert对象创建构建器，构建器会预先填充现有Upsert的所有参数，便于修改部分属性
    checkNotNull(upsert); // 检查传入的upsert参数是否为null，如果是null则抛出NullPointerException
    return new UpsertBuilder.BuildableFromExisting(upsert); // 返回UpsertBuilder的BuildableFromExisting内部类实例，传入现有Upsert对象作为初始参数
  }
}