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

/** A command to update an entry in the underlying storage. */ // 一个用于更新底层存储中条目的命令
@NotThreadSafe // 标注此类不是线程安全的，需要在单线程环境下使用
public class Update extends Mutation { // Update类继承自Mutation，表示更新操作，是ScalarDB API中的核心数据修改操作之一

  private final ImmutableMap<String, Column<?>> columns; // 存储要更新的列名到列值的不可变映射，使用ImmutableMap确保线程安全性和不可变性

  Update( // Update类的构造函数，用于创建一个更新操作实例
      @Nullable String namespace, // 命名空间参数，可为空，用于标识数据库中的命名空间
      String tableName, // 表名参数，必填，指定要操作的表名
      Key partitionKey, // 分区键参数，必填，用于定位数据所在的分区
      @Nullable Key clusteringKey, // 聚类键参数，可为空，用于在分区内部进一步定位数据
      ImmutableMap<String, String> attributes, // 属性映射参数，用于传递额外的操作属性
      @Nullable MutationCondition condition, // 更新条件参数，可为空，用于实现条件更新（类似CAS操作）
      ImmutableMap<String, Column<?>> columns) { // 要更新的列数据映射参数，包含列名和对应的列值
    super(namespace, tableName, partitionKey, clusteringKey, null, attributes, condition); // 调用父类Mutation的构造函数，初始化基础信息，注意第5个参数传null是因为Update不包含值（value）
    this.columns = columns; // 将传入的列数据映射赋值给成员变量
  }

  public Map<String, Column<?>> getColumns() { // 获取要更新的列数据映射的方法
    return columns; // 返回存储的不可变列数据映射
  }

  @Nonnull // 注解表示该方法返回值不为null
  @Override // 重写父类方法
  public Optional<MutationCondition> getCondition() { // 获取更新条件的方法，返回Optional包装的条件对象
    return super.getCondition(); // 调用父类Mutation的getCondition方法获取条件
  }

  @Override // 重写父类方法
  public Consistency getConsistency() { // 获取一致性级别的方法
    throw new UnsupportedOperationException(); // Update操作不支持一致性级别设置，因此抛出不支持操作异常（一致性级别由底层存储决定）
  }

  /** @deprecated As of release 3.6.0. Will be removed in release 5.0.0 */ // 从3.6.0版本开始废弃，将在5.0.0版本中移除
  @Deprecated // 标注该方法已废弃
  @Override // 重写父类方法
  public Operation withConsistency(Consistency consistency) { // 设置一致性级别的方法（已废弃）
    throw new UnsupportedOperationException(); // Update操作不支持设置一致性级别，抛出不支持操作异常
  }

  @Override // 重写父类方法
  public void accept(OperationVisitor v) { // 接受访问者模式的方法，用于让访问者处理当前操作
    v.visit(this); // 调用访问者的visit方法，传入当前Update实例，实现访问者模式
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Update} and
   *   <li>both instances have the same values
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */ // 判断其他对象是否与当前对象"相等"的说明文档，相等条件包括：父类实例相等、都是Update类型、具有相同的值
  @Override // 重写Object类的equals方法
  public boolean equals(Object o) { // 判断对象相等性的方法
    if (!super.equals(o)) { // 首先调用父类Mutation的equals方法判断父类部分是否相等
      return false; // 如果父类部分不相等，直接返回false
    }
    if (o == this) { // 判断是否是同一个对象引用
      return true; // 如果是同一个引用，直接返回true
    }
    if (!(o instanceof Update)) { // 判断对象是否是Update类型
      return false; // 如果不是Update类型，返回false
    }
    Update other = (Update) o; // 将对象强制转换为Update类型
    return columns.equals(other.columns); // 比较两个Update对象的columns字段是否相等
  }

  @Override // 重写Object类的hashCode方法
  public int hashCode() { // 计算对象哈希值的方法
    return Objects.hash(super.hashCode(), columns); // 使用Objects工具类组合父类哈希值和columns字段的哈希值，确保equals相等的对象hashCode也相等
  }

  @Override // 重写Object类的toString方法
  public String toString() { // 将对象转换为字符串表示的方法
    return MoreObjects.toStringHelper(this) // 使用MoreObjects工具类构建字符串表示
        .add("namespace", forNamespace()) // 添加命名空间信息
        .add("table", forTable()) // 添加表名信息
        .add("partitionKey", getPartitionKey()) // 添加分区键信息
        .add("clusteringKey", getClusteringKey()) // 添加聚类键信息
        .add("attributes", getAttributes()) // 添加属性信息
        .add("condition", getCondition()) // 添加条件信息
        .add("columns", getColumns()) // 添加列数据信息
        .toString(); // 生成最终的字符串表示
  }

  /**
   * Build a {@code Update} operation using a builder.
   *
   * @return a {@code Update} operation builder
   */ // 使用构建器模式创建Update操作的说明文档
  public static UpdateBuilder.Namespace newBuilder() { // 创建一个新的Update操作构建器的方法
    return new UpdateBuilder.Namespace(); // 返回UpdateBuilder的Namespace内部类实例，开始构建器链式调用
  }

  /**
   * Build a {@code Update} operation from an existing {@code Update} object using a builder. The
   * builder will be parametrized by default with all the existing {@code Update} parameters.
   *
   * @param update an existing {@code Update} operation
   * @return a {@code Update} operation builder
   */ // 从现有Update对象创建Update操作构建器的说明文档，构建器会默认使用现有Update的所有参数
  public static UpdateBuilder.BuildableFromExisting newBuilder(Update update) { // 基于现有Update对象创建构建器的方法
    checkNotNull(update); // 检查update参数不为null，如果为null则抛出NullPointerException
    return new UpdateBuilder.BuildableFromExisting(update); // 返回UpdateBuilder的BuildableFromExisting内部类实例，预填充现有Update的参数
  }
}