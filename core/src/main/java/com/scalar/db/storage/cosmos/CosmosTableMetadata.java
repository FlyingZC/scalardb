package com.scalar.db.storage.cosmos;

import com.google.common.base.MoreObjects;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/**
 * A metadata class for a table of ScalarDB to know the type of each column
 *
 * @author Yuji Ito
 */
@SuppressFBWarnings({"EI_EXPOSE_REP", "EI_EXPOSE_REP2"}) // 抑制FindBugs警告，允许暴露内部可变字段（用于Jackson反序列化）
@Immutable // 标记类为不可变对象，确保线程安全
public class CosmosTableMetadata { // Cosmos数据库表的元数据类，用于描述表结构信息，包括分区键、聚类键、列定义等
  private final String id; // 表的唯一标识符
  private final LinkedHashSet<String> partitionKeyNames; // 分区键名称集合，使用LinkedHashSet保持插入顺序
  private final LinkedHashSet<String> clusteringKeyNames; // 聚类键名称集合，使用LinkedHashSet保持插入顺序
  private final Map<String, String> clusteringOrders; // 聚类键排序规则映射，键为列名，值为排序方向（ASC/DESC）
  private final Set<String> secondaryIndexNames; // 二级索引名称集合
  private final Map<String, String> columns; // 列定义映射，键为列名，值为列的数据类型
  // The default constructor  is required by the Cosmos SDK which uses Jackson to deserialize JSON
  // object
  public CosmosTableMetadata() { // 默认无参构造函数，供Cosmos SDK使用Jackson反序列化JSON对象时调用
    this(null, null, null, null, null, null); // 调用全参构造函数，传入null值触发默认值初始化
  }

  public CosmosTableMetadata( // 全参构造函数，用于创建表元数据对象
      @Nullable String id, // 表ID，可为空
      @Nullable LinkedHashSet<String> partitionKeyNames, // 分区键集合，可为空
      @Nullable LinkedHashSet<String> clusteringKeyNames, // 聚类键集合，可为空
      @Nullable Map<String, String> clusteringOrders, // 聚类键排序映射，可为空
      @Nullable Set<String> secondaryIndexNames, // 二级索引集合，可为空
      @Nullable Map<String, String> columns) { // 列定义映射，可为空
    this.id = id != null ? id : ""; // 如果id为null则使用空字符串，否则使用传入的id
    this.partitionKeyNames = partitionKeyNames != null ? partitionKeyNames : new LinkedHashSet<>(); // 如果分区键为null则创建空集合，否则使用传入的集合
    this.clusteringKeyNames =
        clusteringKeyNames != null ? clusteringKeyNames : new LinkedHashSet<>(); // 如果聚类键为null则创建空集合，否则使用传入的集合
    this.clusteringOrders = clusteringOrders != null ? clusteringOrders : Collections.emptyMap(); // 如果排序映射为null则使用空不可变Map，否则使用传入的映射
    this.secondaryIndexNames =
        secondaryIndexNames != null ? secondaryIndexNames : Collections.emptySet(); // 如果二级索引为null则使用空不可变Set，否则使用传入的集合
    this.columns = columns != null ? columns : Collections.emptyMap(); // 如果列定义为null则使用空不可变Map，否则使用传入的映射
  }

  private CosmosTableMetadata(Builder builder) { // 私有构造函数，通过Builder模式创建对象
    this( // 委托给全参构造函数
        builder.id, // 使用Builder中的id
        builder.partitionKeyNames, // 使用Builder中的分区键
        builder.clusteringKeyNames, // 使用Builder中的聚类键
        builder.clusteringOrders, // 使用Builder中的排序规则
        builder.secondaryIndexNames, // 使用Builder中的二级索引
        builder.columns); // 使用Builder中的列定义
  }

  public String getId() { // 获取表ID
    return id; // 返回表标识符
  }

  public LinkedHashSet<String> getPartitionKeyNames() { // 获取分区键名称集合
    return partitionKeyNames; // 返回分区键集合
  }

  public LinkedHashSet<String> getClusteringKeyNames() { // 获取聚类键名称集合
    return clusteringKeyNames; // 返回聚类键集合
  }

  public Map<String, String> getClusteringOrders() { // 获取聚类键排序规则
    return clusteringOrders; // 返回排序映射
  }

  public Set<String> getSecondaryIndexNames() { // 获取二级索引名称集合
    return secondaryIndexNames; // 返回二级索引集合
  }

  public Map<String, String> getColumns() { // 获取列定义映射
    return columns; // 返回列定义
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，用于对象相等性比较
    if (this == o) { // 如果是同一个对象引用
      return true; // 直接返回true
    }
    if (!(o instanceof CosmosTableMetadata)) { // 如果对象类型不匹配
      return false; // 返回false
    }
    CosmosTableMetadata that = (CosmosTableMetadata) o; // 类型转换
    return Objects.equals(id, that.id) // 比较id是否相等
        && Objects.equals(partitionKeyNames, that.partitionKeyNames) // 比较分区键是否相等
        && Objects.equals(clusteringKeyNames, that.clusteringKeyNames) // 比较聚类键是否相等
        && Objects.equals(clusteringOrders, that.clusteringOrders) // 比较排序规则是否相等
        && Objects.equals(secondaryIndexNames, that.secondaryIndexNames) // 比较二级索引是否相等
        && Objects.equals(columns, that.columns); // 比较列定义是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，与equals方法保持一致
    return Objects.hash( // 使用Objects.hash生成哈希码
        id, partitionKeyNames, clusteringKeyNames, clusteringOrders, secondaryIndexNames, columns); // 包含所有关键字段
  }

  @Override
  public String toString() { // 重写toString方法，用于对象字符串表示
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects构建字符串
        .add("id", id) // 添加id字段
        .add("partitionKeyNames", partitionKeyNames) // 添加分区键字段
        .add("clusteringKeyNames", clusteringKeyNames) // 添加聚类键字段
        .add("clusteringOrders", clusteringOrders) // 添加排序规则字段
        .add("secondaryIndexNames", secondaryIndexNames) // 添加二级索引字段
        .add("columns", columns) // 添加列定义字段
        .toString(); // 生成最终字符串
  }

  public static Builder newBuilder() { // 静态工厂方法，创建Builder实例
    return new Builder(); // 返回新的Builder对象
  }

  public static final class Builder { // Builder内部类，用于构建不可变的CosmosTableMetadata对象

    private String id; // Builder中的id字段
    private LinkedHashSet<String> partitionKeyNames; // Builder中的分区键字段
    private LinkedHashSet<String> clusteringKeyNames; // Builder中的聚类键字段
    private Map<String, String> clusteringOrders; // Builder中的排序规则字段
    private Set<String> secondaryIndexNames; // Builder中的二级索引字段
    private Map<String, String> columns; // Builder中的列定义字段

    private Builder() {} // 私有构造函数，只能通过newBuilder()创建

    public Builder id(String val) { // 设置id的方法
      id = val; // 保存id值
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder partitionKeyNames(LinkedHashSet<String> val) { // 设置分区键的方法
      partitionKeyNames = val; // 保存分区键集合
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder clusteringKeyNames(LinkedHashSet<String> val) { // 设置聚类键的方法
      clusteringKeyNames = val; // 保存聚类键集合
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder clusteringOrders(Map<String, String> val) { // 设置排序规则的方法
      clusteringOrders = val; // 保存排序映射
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder secondaryIndexNames(Set<String> val) { // 设置二级索引的方法
      secondaryIndexNames = val; // 保存二级索引集合
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder columns(Map<String, String> val) { // 设置列定义的方法
      columns = val; // 保存列定义映射
      return this; // 返回Builder实例以支持链式调用
    }

    public CosmosTableMetadata build() { // 构建CosmosTableMetadata对象的方法
      return new CosmosTableMetadata(this); // 调用私有构造函数创建并返回不可变对象
    }
  }
}
