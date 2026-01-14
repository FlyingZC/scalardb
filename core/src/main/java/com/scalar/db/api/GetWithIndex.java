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

/** A command to retrieve an entry from the underlying storage by using an index. */ // 通过索引从底层存储中检索条目的命令类，继承自Get基类，专门用于索引查询场景
@NotThreadSafe // 标记该类不是线程安全的，多线程环境下需要外部同步
public class GetWithIndex extends Get { // GetWithIndex类，用于通过索引键执行Get操作，是ScalarDB API中专门支持索引查询的命令类

  GetWithIndex( // 构造函数，用于创建GetWithIndex实例，由Builder模式调用，参数包含查询所需的所有信息
      @Nullable String namespace, // 命名空间参数，可为空，用于标识数据所属的逻辑命名空间
      String tableName, // 表名参数，指定要查询的表名
      Key indexKey, // 索引键参数，用于通过索引定位数据记录
      @Nullable Consistency consistency, // 一致性级别参数，可为空，指定读操作的线性一致性或最终一致性要求
      ImmutableMap<String, String> attributes, // 属性映射参数，不可变的键值对集合，用于传递额外的查询属性或元数据
      List<String> projections, // 投影列表参数，指定需要返回的列名列表，用于列裁剪优化
      ImmutableSet<Conjunction> conjunctions) { // 连词集合参数，不可变的条件集合，用于构建复杂的查询条件
    super(namespace, tableName, indexKey, null, consistency, attributes, projections, conjunctions); // 调用父类Get的构造函数，注意将分区键设为null，因为使用索引查询
  }

  /**
   * Constructs an {@code GetWithIndex} with the specified index {@code Key}.
   *
   * @param indexKey an index key
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link Get#newBuilder()}
   *     instead
   */ // 使用指定的索引键构造GetWithIndex实例，已废弃，推荐使用Builder模式
  @Deprecated // 标记该构造函数已废弃，自3.6.0版本起，将在5.0.0版本移除
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告，表示不推荐使用该构造函数
  public GetWithIndex(Key indexKey) { // 公共构造函数，仅接受索引键参数，用于快速创建索引查询实例
    super(indexKey); // 调用父类Get的构造函数，传入索引键作为查询条件
  }

  /**
   * Copy a GetWithIndex.
   *
   * @param getWithIndex a GetWithIndex
   * @deprecated Use {@link Get#newBuilder(Get)} instead
   */ // 复制构造函数，用于创建GetWithIndex的副本，已废弃，推荐使用Builder模式
  @Deprecated // 标记该构造函数已废弃，推荐使用Get.newBuilder(Get)方法
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告，表示不推荐使用该构造函数
  public GetWithIndex(GetWithIndex getWithIndex) { // 复制构造函数，接受一个GetWithIndex实例作为参数
    super(getWithIndex); // 调用父类Get的复制构造函数，复制所有属性到新实例
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */ // 设置命名空间的方法，已废弃，推荐使用Builder模式的setter方法
  @Deprecated // 标记该方法已废弃，自3.6.0版本起，将在5.0.0版本移除
  @Override // 重写父类Get的forNamespace方法
  public GetWithIndex forNamespace(String namespace) { // 设置命名空间方法，返回GetWithIndex实例以支持链式调用
    return (GetWithIndex) super.forNamespace(namespace); // 调用父类方法并强转返回类型为GetWithIndex，保持链式调用
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */ // 设置表名的方法，已废弃，推荐使用Builder模式的setter方法
  @Deprecated // 标记该方法已废弃，自3.6.0版本起，将在5.0.0版本移除
  @Override // 重写父类Get的forTable方法
  public GetWithIndex forTable(String tableName) { // 设置表名方法，返回GetWithIndex实例以支持链式调用
    return (GetWithIndex) super.forTable(tableName); // 调用父类方法并强转返回类型为GetWithIndex，保持链式调用
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */ // 设置一致性级别的方法，已废弃，推荐使用Builder模式的setter方法
  @Deprecated // 标记该方法已废弃，自3.6.0版本起，将在5.0.0版本移除
  @Override // 重写父类Get的withConsistency方法
  public GetWithIndex withConsistency(Consistency consistency) { // 设置一致性级别方法，返回GetWithIndex实例以支持链式调用
    return (GetWithIndex) super.withConsistency(consistency); // 调用父类方法并强转返回类型为GetWithIndex，保持链式调用
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */ // 设置单个投影列的方法，已废弃，推荐使用Builder模式的setter方法
  @Deprecated // 标记该方法已废弃，自3.6.0版本起，将在5.0.0版本移除
  @Override // 重写父类Get的withProjection方法
  public GetWithIndex withProjection(String projection) { // 设置单个投影列方法，返回GetWithIndex实例以支持链式调用
    return (GetWithIndex) super.withProjection(projection); // 调用父类方法并强转返回类型为GetWithIndex，保持链式调用
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Get builder instead; to create a Get builder, use {@link Get#newBuilder()}
   */ // 设置多个投影列的方法，已废弃，推荐使用Builder模式的setter方法
  @Deprecated // 标记该方法已废弃，自3.6.0版本起，将在5.0.0版本移除
  @Override // 重写父类Get的withProjections方法
  public GetWithIndex withProjections(Collection<String> projections) { // 设置多个投影列方法，返回GetWithIndex实例以支持链式调用
    return (GetWithIndex) super.withProjections(projections); // 调用父类方法并强转返回类型为GetWithIndex，保持链式调用
  }

  @Override // 重写Object类的equals方法，用于比较两个GetWithIndex实例是否相等
  public boolean equals(Object o) { // equals方法实现，判断当前对象与传入对象是否相等
    if (!super.equals(o)) { // 首先调用父类Get的equals方法，如果父类判断不相等则直接返回false
      return false; // 返回false，表示两个对象不相等
    }
    if (o == this) { // 检查对象引用是否相同，如果是同一个对象实例则直接返回true
      return true; // 返回true，表示两个对象相等（同一个实例）
    }
    return o instanceof GetWithIndex; // 检查传入对象是否是GetWithIndex类型，是则返回true，否则返回false
  }

  @Override // 重写Object类的hashCode方法，用于生成对象的哈希码
  public int hashCode() { // hashCode方法实现，返回对象的哈希值
    return Objects.hash(super.hashCode()); // 调用Objects.hash方法，基于父类的hashCode生成哈希码，确保与equals方法保持一致
  }

  @Override // 重写Object类的toString方法，用于生成对象的字符串表示
  public String toString() { // toString方法实现，返回GetWithIndex对象的详细信息字符串
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类创建toString辅助对象
        .add("namespace", forNamespace()) // 添加命名空间信息到字符串表示中
        .add("table", forTable()) // 添加表名信息到字符串表示中
        .add("indexKey", getPartitionKey()) // 添加索引键信息到字符串表示中，注意这里使用getPartitionKey获取索引键
        .add("consistency", getConsistency()) // 添加一致性级别信息到字符串表示中
        .add("attributes", getAttributes()) // 添加属性映射信息到字符串表示中
        .add("projections", getProjections()) // 添加投影列列表信息到字符串表示中
        .add("conjunctions", getConjunctions()) // 添加连词集合信息到字符串表示中
        .toString(); // 生成最终的字符串表示并返回
  }
} // 类定义结束，GetWithIndex类提供了通过索引查询数据的能力，所有方法都保持行号不变
