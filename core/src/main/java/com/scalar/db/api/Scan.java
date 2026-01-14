package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.ScanBuilder.BuildableScanOrScanAllFromExisting;
import com.scalar.db.api.ScanBuilder.Namespace;
import com.scalar.db.io.Key;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A command to retrieve entries from the underlying storage. The scan range is defined with a
 * starting clustering key and an ending clustering key. {@link Ordering} can also be specified to
 * return {@link Result}s in ascending order or descending order of clustering keys. The number of
 * {@link Result} can also be limited. If none of these are set, it will return all the {@link
 * Result}s with a specified partition key in default clustering orders.
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe
public class Scan extends Selection { // Scan类：表示从底层存储检索条目的扫描命令，继承自Selection，定义了扫描范围、排序和结果限制等参数

  @Nullable private Key startClusteringKey; // 起始聚类键，用于定义扫描范围的起始点，可为null表示无起始限制
  private boolean startInclusive; // 起始边界是否包含，true表示包含起始聚类键，false表示不包含
  @Nullable private Key endClusteringKey; // 结束聚类键，用于定义扫描范围的结束点，可为null表示无结束限制
  private boolean endInclusive; // 结束边界是否包含，true表示包含结束聚类键，false表示不包含
  private final List<Ordering> orderings; // 排序规则列表，定义返回结果的排序方式，支持按聚类键升序或降序排列
  private int limit; // 结果数量限制，0表示不限制，大于0表示最多返回的结果数量

  Scan( // Scan类的内部构造函数，用于构建完整的Scan对象，包含所有扫描参数
      @Nullable String namespace, // 命名空间，可为null
      String tableName, // 表名，必填
      Key partitionKey, // 分区键，必填
      @Nullable Consistency consistency, // 一致性级别，可为null
      ImmutableMap<String, String> attributes, // 属性映射，用于传递额外的元数据
      List<String> projections, // 投影列列表，指定需要返回的列
      ImmutableSet<Conjunction> conjunctions, // 条件连接词集合，用于构建过滤条件
      @Nullable Key startClusteringKey, // 起始聚类键，可为null
      boolean startInclusive, // 起始边界是否包含
      @Nullable Key endClusteringKey, // 结束聚类键，可为null
      boolean endInclusive, // 结束边界是否包含
      List<Ordering> orderings, // 排序规则列表
      int limit) { // 结果数量限制
    super( // 调用父类Selection的构造函数，初始化继承的成员变量
        namespace, // 传递命名空间
        tableName, // 传递表名
        partitionKey, // 传递分区键
        null, // 传递null给父类的聚类键参数（Scan使用start/end聚类键代替）
        consistency, // 传递一致性级别
        attributes, // 传递属性映射
        projections, // 传递投影列列表
        conjunctions); // 传递条件连接词集合
    this.startClusteringKey = startClusteringKey; // 初始化起始聚类键
    this.startInclusive = startInclusive; // 初始化起始边界包含标志
    this.endClusteringKey = endClusteringKey; // 初始化结束聚类键
    this.endInclusive = endInclusive; // 初始化结束边界包含标志
    this.orderings = orderings; // 初始化排序规则列表
    this.limit = limit; // 初始化结果数量限制
  }

  /**
   * Constructs a {@code Scan} with the specified partition {@link Key}.
   *
   * @param partitionKey a partition key (it might be composed of multiple values)
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Scan#newBuilder()} instead
   */
  @Deprecated
  @SuppressWarnings("InlineMeSuggester")
  public Scan(Key partitionKey) { // 已废弃的构造函数，仅使用分区键创建Scan对象，推荐使用newBuilder()方法
    super(partitionKey, null); // 调用父类构造函数，传递分区键和null聚类键
    startClusteringKey = null; // 初始化起始聚类键为null
    endClusteringKey = null; // 初始化结束聚类键为null
    orderings = new ArrayList<>(); // 初始化空的排序规则列表
    limit = 0; // 初始化结果数量限制为0（不限制）
  }

  /**
   * Copy a Scan.
   *
   * @param scan a Scan
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Scan#newBuilder(Scan)} instead
   */
  @Deprecated
  @SuppressWarnings("InlineMeSuggester")
  public Scan(Scan scan) { // 已废弃的拷贝构造函数，从现有Scan对象创建副本，推荐使用newBuilder(Scan)方法
    super(scan); // 调用父类拷贝构造函数
    startClusteringKey = scan.startClusteringKey; // 复制起始聚类键
    startInclusive = scan.startInclusive; // 复制起始边界包含标志
    endClusteringKey = scan.endClusteringKey; // 复制结束聚类键
    endInclusive = scan.endInclusive; // 复制结束边界包含标志
    orderings = new ArrayList<>(scan.orderings); // 复制排序规则列表
    limit = scan.limit; // 复制结果数量限制
  }

  /**
   * Build a {@code Scan} or {@code ScanAll} operation using a builder.
   *
   * @return a {@code Scan} operation builder
   */
  public static Namespace newBuilder() { // 静态工厂方法，创建一个新的Scan构建器，用于链式式构建Scan对象
    return new Namespace(); // 返回Namespace构建器实例，支持设置命名空间
  }

  /**
   * Build a {@code Scan} operation from an existing {@code Scan} object using a builder. The
   * builder will be parametrized by default with all the existing {@code Scan} parameters.
   *
   * @param scan an existing {@code Scan} operation
   * @return a {@code Scan} operation builder
   */
  public static BuildableScanOrScanAllFromExisting newBuilder(Scan scan) { // 静态工厂方法，从现有Scan对象创建构建器，预填充所有参数
    checkNotNull(scan); // 检查scan参数不为null
    return new BuildableScanOrScanAllFromExisting(scan); // 返回预填充参数的构建器实例
  }

  /**
   * Sets the specified clustering key as a starting point for scan. The boundary is inclusive.
   *
   * @param clusteringKey a starting clustering key
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Deprecated
  public Scan withStart(Key clusteringKey) { // 已废弃的方法，设置扫描起始点（包含边界），推荐使用构建器的setter方法
    return withStart(clusteringKey, true); // 调用重载方法，设置起始聚类键并指定包含边界
  }

  /**
   * Sets the specified clustering key with the specified boundary as a starting point for scan.
   *
   * @param clusteringKey a starting clustering key
   * @param inclusive indicates whether the boundary is inclusive or not
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Deprecated
  public Scan withStart(Key clusteringKey, boolean inclusive) { // 已废弃的方法，设置扫描起始点并指定边界是否包含，推荐使用构建器的setter方法
    startClusteringKey = clusteringKey; // 设置起始聚类键
    startInclusive = inclusive; // 设置起始边界是否包含
    return this; // 返回this对象以支持链式调用
  }

  /**
   * Returns the starting clustering {@link Key} for scan.
   *
   * @return an {@code Optional} with the starting clustering {@code Key}
   */
  @Nonnull
  public Optional<Key> getStartClusteringKey() { // 获取扫描的起始聚类键
    return Optional.ofNullable(startClusteringKey); // 返回Optional包装的起始聚类键，可能为空
  }

  /**
   * Indicates whether the starting point of the scan range is inclusive or not.
   *
   * @return {@code true} if it is inclusive otherwise {@code false}
   */
  public boolean getStartInclusive() { // 获取起始边界是否包含
    return startInclusive; // 返回起始边界包含标志
  }

  /**
   * Sets the specified clustering key as an ending point for scan. The boundary is inclusive.
   *
   * @param clusteringKey an ending clustering key
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Deprecated
  public Scan withEnd(Key clusteringKey) { // 已废弃的方法，设置扫描结束点（包含边界），推荐使用构建器的setter方法
    return withEnd(clusteringKey, true); // 调用重载方法，设置结束聚类键并指定包含边界
  }

  /**
   * Sets the specified clustering key with the specified boundary as an ending point for scan.
   *
   * @param clusteringKey an ending clustering key
   * @param inclusive indicates whether the boundary is inclusive or not
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Deprecated
  public Scan withEnd(Key clusteringKey, boolean inclusive) { // 已废弃的方法，设置扫描结束点并指定边界是否包含，推荐使用构建器的setter方法
    endClusteringKey = clusteringKey; // 设置结束聚类键
    endInclusive = inclusive; // 设置结束边界是否包含
    return this; // 返回this对象以支持链式调用
  }

  /**
   * Returns the ending clustering {@link Key} for scan.
   *
   * @return an {@code Optional} with the ending clustering {@code Key}
   */
  @Nonnull
  public Optional<Key> getEndClusteringKey() { // 获取扫描的结束聚类键
    return Optional.ofNullable(endClusteringKey); // 返回Optional包装的结束聚类键，可能为空
  }

  /**
   * Indicates whether the end range of clustering key is inclusive or not.
   *
   * @return {@code true} if it is inclusive otherwise {@code false}
   */
  public boolean getEndInclusive() { // 获取结束边界是否包含
    return endInclusive; // 返回结束边界包含标志
  }

  /**
   * Returns the scan orderings
   *
   * @return a {@code List} of scan ordering
   */
  @Nonnull
  public List<Ordering> getOrderings() { // 获取扫描的排序规则列表
    return ImmutableList.copyOf(orderings); // 返回排序规则的不可变副本，防止外部修改
  }

  /**
   * Sets the specified scan ordering. Ordering can only be specified with clustering keys. To sort
   * results by multiple clustering keys, call this method multiple times in the order of sorting.
   *
   * @param ordering a scan ordering
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Deprecated
  public Scan withOrdering(Ordering ordering) { // 已废弃的方法，添加排序规则，推荐使用构建器的setter方法
    orderings.add(ordering); // 将排序规则添加到列表中
    return this; // 返回this对象以支持链式调用
  }

  /**
   * Returns the number of results to be returned
   *
   * @return the number of results to be returned
   */
  public int getLimit() { // 获取结果数量限制
    return limit; // 返回limit值，0表示不限制
  }

  /**
   * Sets the specified number of results to be returned
   *
   * @param limit the number of results to be returned
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Deprecated
  public Scan withLimit(int limit) { // 已废弃的方法，设置结果数量限制，推荐使用构建器的setter方法
    this.limit = limit; // 设置结果数量限制
    return this; // 返回this对象以支持链式调用
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override
  @Deprecated
  public Scan forNamespace(String namespace) { // 已废弃的重写方法，设置命名空间，推荐使用构建器的setter方法
    return (Scan) super.forNamespace(namespace); // 调用父类方法并返回Scan类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override
  @Deprecated
  public Scan forTable(String tableName) { // 已废弃的重写方法，设置表名，推荐使用构建器的setter方法
    return (Scan) super.forTable(tableName); // 调用父类方法并返回Scan类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override
  @Deprecated
  public Scan withConsistency(Consistency consistency) { // 已废弃的重写方法，设置一致性级别，推荐使用构建器的setter方法
    return (Scan) super.withConsistency(consistency); // 调用父类方法并返回Scan类型
  }

  @Override
  public void accept(OperationVisitor v) { // 重写accept方法，实现访问者模式
    v.visit(this); // 调用访问者的visit方法，将当前Scan对象传递给访问者处理
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override
  @Deprecated
  public Scan withProjection(String projection) { // 已废弃的重写方法，设置单个投影列，推荐使用构建器的setter方法
    return (Scan) super.withProjection(projection); // 调用父类方法并返回Scan类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Scan builder instead; to create a Scan builder, use {@link Scan#newBuilder()}
   */
  @Override
  @Deprecated
  public Scan withProjections(Collection<String> projections) { // 已废弃的重写方法，设置投影列集合，推荐使用构建器的setter方法
    return (Scan) super.withProjections(projections); // 调用父类方法并返回Scan类型
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Scan} and
   *   <li>both instances have the same clustering key range, orderings and limit
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，判断两个Scan对象是否相等
    if (!super.equals(o)) { // 先调用父类的equals方法判断父类部分是否相等
      return false; // 父类部分不相等，直接返回false
    }
    if (o == this) { // 判断是否是同一个对象引用
      return true; // 同一个对象引用，返回true
    }
    if (!(o instanceof Scan)) { // 判断对象类型是否为Scan
      return false; // 不是Scan类型，返回false
    }
    Scan other = (Scan) o; // 将对象转换为Scan类型
    return Objects.equals(startClusteringKey, other.startClusteringKey) // 比较起始聚类键是否相等
        && startInclusive == other.startInclusive // 比较起始边界包含标志是否相等
        && endInclusive == other.endInclusive // 比较结束边界包含标志是否相等
        && Objects.equals(endClusteringKey, other.endClusteringKey) // 比较结束聚类键是否相等
        && orderings.equals(other.orderings) // 比较排序规则列表是否相等
        && limit == other.limit; // 比较结果数量限制是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，与equals方法保持一致
    return Objects.hash( // 使用Objects.hash方法生成哈希码
        super.hashCode(), // 包含父类的哈希码
        startClusteringKey, // 包含起始聚类键
        startInclusive, // 包含起始边界包含标志
        endClusteringKey, // 包含结束聚类键
        endInclusive, // 包含结束边界包含标志
        orderings, // 包含排序规则列表
        limit); // 包含结果数量限制
  }

  @Override
  public String toString() { // 重写toString方法，返回Scan对象的字符串表示
    return MoreObjects.toStringHelper(this) // 使用MoreObjects工具类构建字符串
        .add("namespace", forNamespace()) // 添加命名空间
        .add("table", forTable()) // 添加表名
        .add("partitionKey", getPartitionKey()) // 添加分区键
        .add("consistency", getConsistency()) // 添加一致性级别
        .add("attributes", getAttributes()) // 添加属性
        .add("projections", getProjections()) // 添加投影列
        .add("conjunctions", getConjunctions()) // 添加条件连接词
        .add("startClusteringKey", startClusteringKey) // 添加起始聚类键
        .add("startInclusive", startInclusive) // 添加起始边界包含标志
        .add("endClusteringKey", endClusteringKey) // 添加结束聚类键
        .add("endInclusive", endInclusive) // 添加结束边界包含标志
        .add("orderings", orderings) // 添加排序规则列表
        .add("limit", limit) // 添加结果数量限制
        .toString(); // 生成最终的字符串
  }

  /** An optional parameter of {@link Scan} command to specify ordering of returned results. */
  @Immutable
  public static class Ordering { // Ordering内部类：表示Scan命令的排序参数，用于指定返回结果的排序方式，不可变对象
    private final String columnName; // 列名，指定按哪个聚类键列进行排序
    private final Order order; // 排序方向，升序或降序

    /**
     * Constructs a {@code Ordering} with the specified name of a clustering key of an entry and the
     * given order
     *
     * @param columnName the column name of a clustering key in an entry to order
     * @param order the {@code Order} of results
     * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #asc(String)}
     *     or {@link #desc(String)} to create an Ordering object
     */
    @Deprecated
    public Ordering(String columnName, Order order) { // 已废弃的构造函数，创建Ordering对象，推荐使用asc()或desc()静态工厂方法
      this.columnName = columnName; // 初始化列名
      this.order = order; // 初始化排序方向
    }

    /**
     * Creates an Ordering object for ASC order with the specified column.
     *
     * @param columnName a name of a target column
     * @return an Ordering object
     */
    public static Ordering asc(String columnName) { // 静态工厂方法，创建升序排序的Ordering对象
      return new Ordering(columnName, Order.ASC); // 返回指定列的升序Ordering对象
    }

    /**
     * Creates an Ordering object for DESC order with the specified column.
     *
     * @param columnName a name of a target column
     * @return an Ordering object
     */
    public static Ordering desc(String columnName) { // 静态工厂方法，创建降序排序的Ordering对象
      return new Ordering(columnName, Order.DESC); // 返回指定列的降序Ordering对象
    }

    /**
     * Returns the column name of the ordering clustering key
     *
     * @return the column name of the ordering clustering key
     * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
     */
    @Deprecated
    public String getName() { // 已废弃的方法，获取排序列名，推荐使用getColumnName()方法
      return columnName; // 返回列名
    }

    /**
     * Returns the column name of the ordering clustering key
     *
     * @return the column name of the ordering clustering key
     */
    public String getColumnName() { // 获取排序列名
      return columnName; // 返回列名
    }

    /**
     * Returns the order of the ordering clustering key
     *
     * @return the order of the ordering clustering key
     */
    public Order getOrder() { // 获取排序方向
      return order; // 返回排序方向（ASC或DESC）
    }

    /**
     * Indicates whether some other object is "equal to" this object. The other object is considered
     * equal if:
     *
     * <ul>
     *   <li>it is also an {@code Ordering}
     *   <li>both instances have the same column name and order
     * </ul>
     *
     * @param o an object to be tested for equality
     * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
     */
    @Override
    public boolean equals(Object o) { // 重写equals方法，判断两个Ordering对象是否相等
      if (o == this) { // 判断是否是同一个对象引用
        return true; // 同一个对象引用，返回true
      }
      if (!(o instanceof Ordering)) { // 判断对象类型是否为Ordering
        return false; // 不是Ordering类型，返回false
      }
      Ordering other = (Ordering) o; // 将对象转换为Ordering类型
      return (columnName.equals(other.columnName) && order.equals(other.order)); // 比较列名和排序方向是否都相等
    }

    @Override
    public int hashCode() { // 重写hashCode方法，与equals方法保持一致
      return Objects.hash(columnName, order); // 使用列名和排序方向生成哈希码
    }

    @Override
    public String toString() { // 重写toString方法，返回Ordering对象的字符串表示
      return columnName + "-" + order; // 返回"列名-排序方向"格式的字符串
    }

    public enum Order { // Order枚举：定义排序方向，包含升序和降序两种选项
      ASC, // 升序（Ascending）
      DESC, // 降序（Descending）
    }
  }
}