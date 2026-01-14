package com.scalar.db.storage.objectstorage;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

@SuppressFBWarnings({"EI_EXPOSE_REP", "EI_EXPOSE_REP2"}) // 抑制FindBugs警告，允许暴露内部可变状态，因为构造函数中已进行防御性复制
@Immutable
public class ObjectStorageRecord { // 对象存储记录类，用于表示存储在对象存储中的一条记录，包含分区键、聚类键和值等核心信息，是不可变对象
  private final String id; // 记录的唯一标识符，用于在对象存储中定位该记录
  private final Map<String, Object> partitionKey; // 分区键映射，存储列名到值的映射，用于确定记录所在的分区，是分布式存储中数据分片的基础
  private final Map<String, Object> clusteringKey; // 聚类键映射，存储列名到值的映射，用于在分区内对记录进行排序和范围查询
  private final Map<String, Object> values; // 值映射，存储非键列的列名到值的映射，包含记录的实际业务数据

  @JsonCreator // Jackson注解，标记该构造函数用于JSON反序列化，从JSON对象创建ObjectStorageRecord实例
  public ObjectStorageRecord( // 构造函数，使用JSON属性注解将JSON字段映射到构造函数参数，支持从JSON反序列化创建对象
      @JsonProperty("id") @Nullable String id, // 记录ID，可为空，从JSON的"id"字段获取
      @JsonProperty("partitionKey") @Nullable Map<String, Object> partitionKey, // 分区键映射，可为空，从JSON的"partitionKey"字段获取
      @JsonProperty("clusteringKey") @Nullable Map<String, Object> clusteringKey, // 聚类键映射，可为空，从JSON的"clusteringKey"字段获取
      @JsonProperty("values") @Nullable Map<String, Object> values) { // 值映射，可为空，从JSON的"values"字段获取
    this.id = id != null ? id : ""; // 如果id为null则使用空字符串，确保id字段不为null，保证数据一致性
    this.partitionKey = partitionKey != null ? new HashMap<>(partitionKey) : Collections.emptyMap(); // 防御性复制：如果partitionKey不为null则创建新的HashMap副本，否则使用不可变的空Map，防止外部修改影响内部状态
    this.clusteringKey = // 聚类键初始化，同样采用防御性复制策略
        clusteringKey != null ? new HashMap<>(clusteringKey) : Collections.emptyMap(); // 如果clusteringKey不为null则创建新的HashMap副本，否则使用不可变的空Map
    this.values = values != null ? new HashMap<>(values) : Collections.emptyMap(); // 值映射初始化，采用防御性复制策略，确保不可变性
  }

  public ObjectStorageRecord(ObjectStorageRecord record) { // 复制构造函数，基于现有记录创建新的ObjectStorageRecord实例，实现深拷贝
    this(record.getId(), record.getPartitionKey(), record.getClusteringKey(), record.getValues()); // 调用主构造函数，传入源记录的所有字段值，通过构造函数的防御性复制机制确保新记录的独立性
  }

  public String getId() { // 获取记录ID的getter方法
    return id; // 返回记录的唯一标识符
  }

  public Map<String, Object> getPartitionKey() { // 获取分区键的getter方法
    return Collections.unmodifiableMap(partitionKey); // 返回分区键的不可修改视图，防止外部代码修改内部状态，保证不可变性
  }

  public Map<String, Object> getClusteringKey() { // 获取聚类键的getter方法
    return Collections.unmodifiableMap(clusteringKey); // 返回聚类键的不可修改视图，防止外部代码修改内部状态，保证不可变性
  }

  public Map<String, Object> getValues() { // 获取值映射的getter方法
    return Collections.unmodifiableMap(values); // 返回值映射的不可修改视图，防止外部代码修改内部状态，保证不可变性
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个ObjectStorageRecord对象是否相等
    if (o == this) { // 如果比较的是同一个对象引用，直接返回true，优化性能
      return true;
    }
    if (!(o instanceof ObjectStorageRecord)) { // 如果对象不是ObjectStorageRecord类型，返回false
      return false;
    }
    ObjectStorageRecord other = (ObjectStorageRecord) o; // 将对象强制转换为ObjectStorageRecord类型
    if (!other.getId().equals(id)) { // 比较id字段是否相等，如果不相等则返回false
      return false;
    }
    if (!other.getPartitionKey().equals(partitionKey)) { // 比较partitionKey字段是否相等，如果不相等则返回false
      return false;
    }
    if (!other.getClusteringKey().equals(clusteringKey)) { // 比较clusteringKey字段是否相等，如果不相等则返回false
      return false;
    }
    return other.getValues().equals(values); // 比较values字段是否相等，返回最终结果
  }

  @Override
  public int hashCode() { // 重写hashCode方法，用于支持基于哈希的集合操作，必须与equals方法保持一致
    return Objects.hash(id, partitionKey, clusteringKey, values); // 使用Objects.hash方法基于所有关键字段生成哈希码
  }

  public static Builder newBuilder() { // 静态工厂方法，创建新的Builder实例，用于构建ObjectStorageRecord对象
    return new Builder(); // 返回一个新的Builder对象
  }

  public static final class Builder { // Builder内部类，采用建造者模式构建ObjectStorageRecord对象，提供灵活的对象构建方式
    private String id; // 记录ID，默认为null
    private Map<String, Object> partitionKey = new HashMap<>(); // 分区键映射，初始化为空的HashMap
    private Map<String, Object> clusteringKey = new HashMap<>(); // 聚类键映射，初始化为空的HashMap
    private Map<String, Object> values = new HashMap<>(); // 值映射，初始化为空的HashMap

    public Builder id(String id) { // 设置记录ID的方法，返回Builder自身以支持链式调用
      this.id = id; // 设置id字段的值
      return this; // 返回当前Builder对象，支持链式调用
    }

    public Builder partitionKey(Map<String, Object> partitionKey) { // 设置分区键的方法，返回Builder自身以支持链式调用
      this.partitionKey = partitionKey; // 设置partitionKey字段的值
      return this; // 返回当前Builder对象，支持链式调用
    }

    public Builder clusteringKey(Map<String, Object> clusteringKey) { // 设置聚类键的方法，返回Builder自身以支持链式调用
      this.clusteringKey = clusteringKey; // 设置clusteringKey字段的值
      return this; // 返回当前Builder对象，支持链式调用
    }

    public Builder values(Map<String, Object> values) { // 设置值映射的方法，返回Builder自身以支持链式调用
      this.values = values; // 设置values字段的值
      return this; // 返回当前Builder对象，支持链式调用
    }

    public ObjectStorageRecord build() { // 构建ObjectStorageRecord对象的方法，完成对象构建
      return new ObjectStorageRecord(id, partitionKey, clusteringKey, values); // 调用ObjectStorageRecord构造函数创建实例，传入Builder中设置的所有字段
    }
  }
}