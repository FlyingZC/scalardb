package com.scalar.db.api;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Key;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An abstraction for storage operations. // 存储操作的抽象基类，定义了所有数据库操作（如Get、Put、Delete、Scan等）的公共属性和行为，是ScalarDB API的核心接口之一
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe
public abstract class Operation { // 抽象操作类，表示对数据库的各类操作，非线程安全设计，每个操作实例应在单线程中使用
  private static final Logger logger = LoggerFactory.getLogger(Operation.class); // 日志记录器，用于记录操作相关的警告和调试信息

  private final Key partitionKey; // 分区键，用于标识数据在分布式存储中的分区位置，是所有操作必需的核心字段
  @Nullable private final Key clusteringKey; // 聚类键，用于在分区内进行数据排序和范围查询，可为null表示表没有聚类键
  @Nullable private String namespace; // 命名空间，用于逻辑隔离不同的数据表集合，类似于数据库中的schema概念
  private String tableName; // 表名，指定操作的目标数据表
  private Consistency consistency; // 一致性级别，定义操作的读取一致性要求（如SEQUENTIAL、EVENTUAL等）
  private final ImmutableMap<String, String> attributes; // 操作属性映射，用于存储扩展属性（如元数据、ABAC权限属性等），使用不可变Map确保线程安全

  Operation( // 构造函数，创建一个新的操作实例，初始化操作的基本属性
      @Nullable String namespace, // 命名空间参数，可为null
      String tableName, // 表名参数，不可为null
      Key partitionKey, // 分区键参数，不可为null
      @Nullable Key clusteringKey, // 聚类键参数，可为null
      @Nullable Consistency consistency, // 一致性级别参数，可为null
      ImmutableMap<String, String> attributes) { // 属性映射参数，不可为null
    this.partitionKey = Objects.requireNonNull(partitionKey); // 设置分区键，如果为null则抛出NullPointerException
    this.clusteringKey = clusteringKey; // 设置聚类键，可为null
    this.namespace = namespace; // 设置命名空间，可为null
    this.tableName = Objects.requireNonNull(tableName); // 设置表名，如果为null则抛出NullPointerException
    this.consistency = consistency != null ? consistency : Consistency.SEQUENTIAL; // 设置一致性级别，如果为null则使用默认的SEQUENTIAL级别
    this.attributes = attributes; // 设置属性映射，使用传入的不可变Map
  }

  /**
   * Constructs an {@code Operation}. // 构造函数，仅使用分区键和聚类键创建操作实例（已废弃）
   *
   * @param partitionKey the partition key // 分区键参数
   * @param clusteringKey the clustering key // 聚类键参数
   * @deprecated As of release 3.15.0. Will be removed in release 5.0.0 // 自3.15.0版本起废弃，将在5.0.0版本移除
   */
  @Deprecated
  public Operation(Key partitionKey, @Nullable Key clusteringKey) { // 废弃的构造函数，仅接收分区键和聚类键
    this.partitionKey = Objects.requireNonNull(partitionKey); // 设置分区键，如果为null则抛出异常
    this.clusteringKey = clusteringKey; // 设置聚类键，可为null
    namespace = null; // 命名空间初始化为null
    tableName = null; // 表名初始化为null
    consistency = Consistency.SEQUENTIAL; // 一致性级别设置为默认的SEQUENTIAL
    attributes = ImmutableMap.of(); // 属性映射初始化为空的不可变Map
  }

  /**
   * Constructs an {@code Operation}. // 构造函数，使用命名空间、表名、分区键和聚类键创建操作实例（已废弃）
   *
   * @param namespace the namespace // 命名空间参数
   * @param tableName the table name // 表名参数
   * @param partitionKey the partition key // 分区键参数
   * @param clusteringKey the clustering key // 聚类键参数
   * @deprecated As of release 3.15.0. Will be removed in release 5.0.0 // 自3.15.0版本起废弃，将在5.0.0版本移除
   */
  @Deprecated
  public Operation( // 废弃的构造函数，接收命名空间、表名、分区键和聚类键
      @Nullable String namespace, String tableName, Key partitionKey, @Nullable Key clusteringKey) {
    this.partitionKey = Objects.requireNonNull(partitionKey); // 设置分区键，如果为null则抛出异常
    this.clusteringKey = clusteringKey; // 设置聚类键，可为null
    this.namespace = namespace; // 设置命名空间，可为null
    this.tableName = tableName; // 设置表名
    consistency = Consistency.SEQUENTIAL; // 一致性级别设置为默认的SEQUENTIAL
    attributes = ImmutableMap.of(); // 属性映射初始化为空的不可变Map
  }

  /**
   * Constructs an {@code Operation}. // 拷贝构造函数，基于另一个操作实例创建新实例（已废弃）
   *
   * @param operation the operation // 要拷贝的操作实例
   * @deprecated As of release 3.15.0. Will be removed in release 5.0.0 // 自3.15.0版本起废弃，将在5.0.0版本移除
   */
  @Deprecated
  public Operation(Operation operation) { // 废弃的拷贝构造函数
    this.partitionKey = operation.partitionKey; // 从原操作拷贝分区键
    this.clusteringKey = operation.clusteringKey; // 从原操作拷贝聚类键
    namespace = operation.namespace; // 从原操作拷贝命名空间
    tableName = operation.tableName; // 从原操作拷贝表名
    consistency = operation.consistency; // 从原操作拷贝一致性级别
    attributes = operation.attributes; // 从原操作拷贝属性映射（引用同一个不可变Map）
  }

  /**
   * Returns the namespace for this operation // 获取此操作的命名空间
   *
   * @return an {@code Optional} with the returned namespace // 返回包含命名空间的Optional对象，如果未设置则返回empty
   */
  @Nonnull
  public Optional<String> forNamespace() { // 获取操作的命名空间，使用Optional包装以安全处理null值
    return Optional.ofNullable(namespace); // 将可能为null的namespace转换为Optional
  }

  /**
   * Returns the table name for this operation // 获取此操作的表名
   *
   * @return an {@code Optional} with the returned table name // 返回包含表名的Optional对象，如果未设置则返回empty
   */
  @Nonnull
  public Optional<String> forTable() { // 获取操作的表名，使用Optional包装以安全处理null值
    return Optional.ofNullable(tableName); // 将可能为null的tableName转换为Optional
  }

  /**
   * Returns the full table name with the full namespace for this operation // 获取包含完整命名空间的完整表名（格式：namespace.tableName）
   *
   * @return an {@code Optional} with the returned the full table name // 返回包含完整表名的Optional对象，如果命名空间或表名未设置则返回empty
   */
  @Nonnull
  public Optional<String> forFullTableName() { // 获取完整表名（命名空间.表名），用于日志和错误信息
    if (namespace == null || tableName == null) { // 检查命名空间或表名是否为null
      logger.warn("Namespace or table name isn't specified"); // 如果为null则记录警告日志
      return Optional.empty(); // 返回空的Optional
    }
    return Optional.of(namespace + "." + tableName); // 返回拼接后的完整表名（命名空间.表名）
  }

  /**
   * Sets the specified target namespace for this operation // 设置此操作的目标命名空间（已废弃）
   *
   * @param namespace target namespace for this operation // 要设置的命名空间
   * @return this object // 返回当前操作对象以支持链式调用
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起废弃，将在5.0.0版本移除
   */
  @Deprecated
  public Operation forNamespace(String namespace) { // 废弃的setter方法，设置操作的命名空间
    this.namespace = namespace; // 设置命名空间
    return this; // 返回this以支持链式调用
  }

  /**
   * Sets the specified target table for this operation // 设置此操作的目标表名（已废弃）
   *
   * @param tableName target table name for this operation // 要设置的表名
   * @return this object // 返回当前操作对象以支持链式调用
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起废弃，将在5.0.0版本移除
   */
  @Deprecated
  public Operation forTable(String tableName) { // 废弃的setter方法，设置操作的表名
    this.tableName = tableName; // 设置表名
    return this; // 返回this以支持链式调用
  }

  /**
   * Returns the partition key // 获取分区键
   *
   * @return the partition {@code Key} // 返回分区键对象
   */
  @Nonnull
  public Key getPartitionKey() { // 获取操作的分区键，分区键是所有操作必需的字段
    return partitionKey; // 返回分区键
  }

  /**
   * Returns the clustering key // 获取聚类键
   *
   * @return the clustering {@code Key} // 返回包含聚类键的Optional对象，如果未设置则返回empty
   */
  @Nonnull
  public Optional<Key> getClusteringKey() { // 获取操作的聚类键，使用Optional包装以安全处理null值
    return Optional.ofNullable(clusteringKey); // 将可能为null的clusteringKey转换为Optional
  }

  /**
   * Returns the consistency level for this operation // 获取此操作的一致性级别
   *
   * @return the consistency level // 返回一致性级别枚举值（如SEQUENTIAL、EVENTUAL等）
   */
  public Consistency getConsistency() { // 获取操作的一致性级别，定义读取操作的数据一致性保证
    return consistency; // 返回一致性级别
  }

  /**
   * Sets the specified consistency level for this operation // 设置此操作的一致性级别（已废弃）
   *
   * @param consistency consistency level to set // 要设置的一致性级别
   * @return this object // 返回当前操作对象以支持链式调用
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起废弃，将在5.0.0版本移除
   */
  @Deprecated
  public Operation withConsistency(Consistency consistency) { // 废弃的setter方法，设置操作的一致性级别
    this.consistency = consistency; // 设置一致性级别
    return this; // 返回this以支持链式调用
  }

  /**
   * Returns the attributes for this operation. // 获取此操作的所有属性
   *
   * @return the attributes // 返回属性映射Map
   */
  public Map<String, String> getAttributes() { // 获取操作的所有属性，包括元数据、权限信息等扩展属性
    return attributes; // 返回不可变的属性映射
  }

  /**
   * Returns the value of the specified attribute. // 获取指定名称的属性值
   *
   * @param name the name of the attribute // 属性名称
   * @return the value of the specified attribute // 返回包含属性值的Optional对象，如果属性不存在则返回empty
   */
  public Optional<String> getAttribute(String name) { // 根据属性名称获取属性值
    return Optional.ofNullable(attributes.get(name)); // 从属性Map中查找并返回Optional包装的值
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与此对象相等，相等条件包括：
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code Operation} and // 对象也是Operation实例
   *   <li>both instances have the same partition key, clustering key, namespace, table name and // 两个实例具有相同的分区键、聚类键、命名空间、表名和一致性级别
   *       consistency
   * </ul>
   *
   * @param o an object to be tested for equality // 要测试相等性的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果对象相等返回true，否则返回false
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，定义操作对象的相等性判断逻辑
    if (o == this) { // 检查是否为同一个对象引用
      return true; // 同一引用直接返回true
    }
    if (!(o instanceof Operation)) { // 检查是否为Operation类型
      return false; // 不是Operation类型则返回false
    }
    Operation other = (Operation) o; // 强制转换为Operation类型
    return Objects.equals(partitionKey, other.partitionKey) // 比较分区键是否相等
        && Objects.equals(clusteringKey, other.clusteringKey) // 比较聚类键是否相等
        && Objects.equals(namespace, other.namespace) // 比较命名空间是否相等
        && Objects.equals(tableName, other.tableName) // 比较表名是否相等
        && Objects.equals(consistency, other.consistency) // 比较一致性级别是否相等
        && Objects.equals(attributes, other.attributes); // 比较属性映射是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，基于所有关键字段生成哈希码
    return Objects.hash(partitionKey, clusteringKey, namespace, tableName, consistency, attributes); // 使用Objects.hash方法组合所有关键字的哈希值
  }

  /**
   * Access the specified visitor // 访问指定的访问者，实现访问者设计模式
   *
   * @param v a visitor object to access // 要访问的访问者对象
   */
  public abstract void accept(OperationVisitor v); // 抽象方法，接受访问者对象以执行特定操作，子类必须实现此方法以定义访问者如何处理该操作类型
}
