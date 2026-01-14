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

/** A command to insert an entry into the underlying storage. */ // 用于向底层存储插入条目的命令，是Mutation的子类，表示插入操作
@NotThreadSafe // 标记该类不是线程安全的，多线程环境下需要外部同步
public class Insert extends Mutation { // Insert类继承自Mutation，封装了向数据库表插入数据的操作逻辑

  private final ImmutableMap<String, Column<?>> columns; // 不可变的列映射表，存储要插入的列名到列对象的映射，使用ImmutableMap保证线程安全性和不可变性

  Insert( // Insert构造函数，用于创建插入操作对象，包级私有访问权限
      @Nullable String namespace, // 命名空间参数，可以为null，表示数据库的命名空间
      String tableName, // 表名参数，指定要插入数据的目标表
      Key partitionKey, // 分区键参数，标识数据分区的键值
      @Nullable Key clusteringKey, // 聚簇键参数，可以为null，用于在分区内排序和定位数据
      ImmutableMap<String, String> attributes, // 属性映射表，存储操作相关的元数据属性
      ImmutableMap<String, Column<?>> columns) { // 列映射表，存储要插入的具体列数据
    super(namespace, tableName, partitionKey, clusteringKey, null, attributes, null); // 调用父类Mutation的构造函数，传入null作为condition和consistency参数，因为Insert不需要这些
    this.columns = columns; // 将传入的列映射表赋值给成员变量，使用ImmutableMap保证数据不可变
  }

  public Map<String, Column<?>> getColumns() { // 获取要插入的列映射表的方法，返回包含所有列数据的Map
    return columns; // 返回不可变的列映射表，调用方可以读取但不能修改
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已废弃的方法，从3.13.0版本开始废弃，将在5.0.0版本移除
  @Deprecated // 标记该方法已废弃，不建议使用
  @Nonnull // 注解表示返回值不会为null
  @Override // 重写父类Mutation的方法
  public Optional<MutationCondition> getCondition() { // 获取条件的方法，Insert操作不支持条件插入
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Insert操作不支持条件
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0. */ // 已废弃的方法，从3.6.0版本开始废弃，将在5.0.0版本移除
  @Deprecated // 标记该方法已废弃，不建议使用
  @Override // 重写父类Mutation的方法
  public Mutation withCondition(MutationCondition condition) { // 设置条件的方法，Insert操作不支持条件插入
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Insert操作不支持条件
  }

  @Override // 重写父类Mutation的方法
  public Consistency getConsistency() { // 获取一致性级别的方法，Insert操作不支持设置一致性级别
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Insert操作不支持自定义一致性级别
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 已废弃的方法，从3.6.0版本开始废弃，将在5.0.0版本移除
  @Deprecated // 标记该方法已废弃，不建议使用
  @Override // 重写父类Mutation的方法
  public Operation withConsistency(Consistency consistency) { // 设置一致性级别的方法，Insert操作不支持设置一致性级别
    throw new UnsupportedOperationException(); // 抛出不支持操作异常，因为Insert操作不支持自定义一致性级别
  }

  @Override // 重写父类Operation的方法，实现访问者模式
  public void accept(OperationVisitor v) { // 接受访问者对象的方法，用于让访问者处理当前Insert操作
    v.visit(this); // 调用访问者的visit方法，将当前Insert对象传入，实现访问者模式的分发逻辑
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Insert} and
   *   <li>both instances have the same values
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override // 重写Object类的equals方法，用于比较两个Insert对象是否相等
  public boolean equals(Object o) { // equals方法实现，判断当前对象与传入对象是否相等
    if (!super.equals(o)) { // 首先调用父类Mutation的equals方法，检查父类属性是否相等
      return false; // 如果父类属性不相等，直接返回false
    }
    if (o == this) { // 检查是否是同一个对象引用（自反性）
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof Insert)) { // 检查传入对象是否是Insert类的实例
      return false; // 如果不是Insert实例，返回false
    }
    Insert other = (Insert) o; // 将传入对象强制转换为Insert类型
    return columns.equals(other.columns); // 比较两个Insert对象的columns成员变量是否相等，返回比较结果
  }

  @Override // 重写Object类的hashCode方法，用于支持基于哈希的集合操作
  public int hashCode() { // hashCode方法实现，返回当前对象的哈希码
    return Objects.hash(super.hashCode(), columns); // 使用Objects工具类组合父类hashCode和columns的hashCode，生成唯一的哈希码
  }

  @Override // 重写Object类的toString方法，用于返回对象的字符串表示
  public String toString() { // toString方法实现，返回Insert对象的详细字符串表示
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建toString字符串
        .add("namespace", forNamespace()) // 添加命名空间信息
        .add("table", forTable()) // 添加表名信息
        .add("partitionKey", getPartitionKey()) // 添加分区键信息
        .add("clusteringKey", getClusteringKey()) // 添加聚簇键信息
        .add("attributes", getAttributes()) // 添加属性信息
        .add("columns", getColumns()) // 添加列信息
        .toString(); // 构建并返回最终的字符串表示
  }

  /**
   * Build a {@code Insert} operation using a builder.
   *
   * @return a {@code Insert} operation builder
   */
  public static InsertBuilder.Namespace newBuilder() { // 静态工厂方法，创建一个新的InsertBuilder用于构建Insert操作
    return new InsertBuilder.Namespace(); // 返回InsertBuilder的Namespace内部类实例，开始构建流程
  }

  /**
   * Build a {@code Insert} operation from an existing {@code Insert} object using a builder. The
   * builder will be parametrized by default with all the existing {@code Insert} parameters.
   *
   * @param insert an existing {@code Insert} operation
   * @return a {@code Insert} operation builder
   */
  public static InsertBuilder.BuildableFromExisting newBuilder(Insert insert) { // 静态工厂方法，基于现有Insert对象创建构建器
    checkNotNull(insert); // 使用Preconditions检查insert参数不为null，否则抛出NullPointerException
    return new InsertBuilder.BuildableFromExisting(insert); // 返回InsertBuilder的BuildableFromExisting内部类实例，预填充现有Insert的参数
  }
}