package com.scalar.db.storage.objectstorage;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

@SuppressFBWarnings({"EI_EXPOSE_REP", "EI_EXPOSE_REP2"}) // 抑制FindBugs警告：允许直接暴露内部可变引用，因为类是不可变的
@Immutable
public class ObjectStorageTableMetadata { // 对象存储表的元数据类，用于序列化和反序列化表的元数据信息，包括分区键、聚类键、列定义等
  private final LinkedHashSet<String> partitionKeyNames; // 分区键名称集合，使用LinkedHashSet保持插入顺序
  private final LinkedHashSet<String> clusteringKeyNames; // 聚类键名称集合，使用LinkedHashSet保持插入顺序
  private final Map<String, String> clusteringOrders; // 聚类键排序映射，键为列名，值为排序方向（ASC/DESC）
  private final Set<String> secondaryIndexNames; // 二级索引名称集合
  private final Map<String, String> columns; // 列定义映射，键为列名，值为列数据类型名称

  @JsonCreator // Jackson注解，标记此构造函数为JSON反序列化的入口点
  public ObjectStorageTableMetadata( // 用于从JSON反序列化创建ObjectStorageTableMetadata实例的构造函数
      @JsonProperty("partitionKeyNames") @Nullable LinkedHashSet<String> partitionKeyNames, // JSON属性映射：分区键名称集合，可为null
      @JsonProperty("clusteringKeyNames") @Nullable LinkedHashSet<String> clusteringKeyNames, // JSON属性映射：聚类键名称集合，可为null
      @JsonProperty("clusteringOrders") @Nullable Map<String, String> clusteringOrders, // JSON属性映射：聚类键排序映射，可为null
      @JsonProperty("secondaryIndexNames") @Nullable Set<String> secondaryIndexNames, // JSON属性映射：二级索引名称集合，可为null
      @JsonProperty("columns") @Nullable Map<String, String> columns) { // JSON属性映射：列定义映射，可为null
    this.partitionKeyNames = // 初始化分区键名称集合，如果输入为null则创建空集合
        partitionKeyNames != null ? new LinkedHashSet<>(partitionKeyNames) : new LinkedHashSet<>();
    this.clusteringKeyNames = // 初始化聚类键名称集合，如果输入为null则创建空集合
        clusteringKeyNames != null
            ? new LinkedHashSet<>(clusteringKeyNames)
            : new LinkedHashSet<>();
    this.clusteringOrders = // 初始化聚类键排序映射，如果输入为null则创建空不可变映射
        clusteringOrders != null ? new HashMap<>(clusteringOrders) : Collections.emptyMap();
    this.secondaryIndexNames = // 初始化二级索引名称集合，如果输入为null则创建空不可变集合
        secondaryIndexNames != null ? new HashSet<>(secondaryIndexNames) : Collections.emptySet();
    this.columns = columns != null ? new HashMap<>(columns) : Collections.emptyMap(); // 初始化列定义映射，如果输入为null则创建空不可变映射
  }

  public ObjectStorageTableMetadata(TableMetadata tableMetadata) { // 从标准TableMetadata对象创建ObjectStorageTableMetadata实例的构造函数
    Map<String, String> clusteringOrders = // 创建聚类键排序映射，将聚类键名称映射到其排序方向名称
        tableMetadata.getClusteringKeyNames().stream() // 获取聚类键名称流
            .collect( // 收集为Map
                Collectors.toMap( // 使用toMap收集器
                    Function.identity(), c -> tableMetadata.getClusteringOrder(c).name())); // 键为列名本身，值为排序方向名称
    Map<String, String> columnTypeByName = new HashMap<>(); // 创建列类型映射，用于存储列名到数据类型名称的映射
    tableMetadata // 遍历表元数据
        .getColumnNames() // 获取所有列名
        .forEach( // 对每个列名执行操作
            columnName -> // 处理每个列名
                columnTypeByName.put( // 将列名和数据类型名称放入映射
                    columnName, tableMetadata.getColumnDataType(columnName).name().toLowerCase())); // 获取列数据类型并转换为小写名称
    this.partitionKeyNames = tableMetadata.getPartitionKeyNames(); // 从表元数据复制分区键名称集合
    this.clusteringKeyNames = tableMetadata.getClusteringKeyNames(); // 从表元数据复制聚类键名称集合
    this.clusteringOrders = clusteringOrders; // 设置聚类键排序映射
    this.secondaryIndexNames = tableMetadata.getSecondaryIndexNames(); // 从表元数据复制二级索引名称集合
    this.columns = columnTypeByName; // 设置列定义映射
  }

  private ObjectStorageTableMetadata(Builder builder) { // 私有构造函数，通过Builder模式创建实例
    this( // 调用主构造函数
        builder.partitionKeyNames, // 使用Builder中的分区键名称集合
        builder.clusteringKeyNames, // 使用Builder中的聚类键名称集合
        builder.clusteringOrders, // 使用Builder中的聚类键排序映射
        builder.secondaryIndexNames, // 使用Builder中的二级索引名称集合
        builder.columns); // 使用Builder中的列定义映射
  }

  public LinkedHashSet<String> getPartitionKeyNames() { // 获取分区键名称集合的方法
    return partitionKeyNames; // 返回分区键名称集合
  }

  public LinkedHashSet<String> getClusteringKeyNames() { // 获取聚类键名称集合的方法
    return clusteringKeyNames; // 返回聚类键名称集合
  }

  public Map<String, String> getClusteringOrders() { // 获取聚类键排序映射的方法
    return clusteringOrders; // 返回聚类键排序映射
  }

  public Set<String> getSecondaryIndexNames() { // 获取二级索引名称集合的方法
    return secondaryIndexNames; // 返回二级索引名称集合
  }

  public Map<String, String> getColumns() { // 获取列定义映射的方法
    return columns; // 返回列定义映射
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个ObjectStorageTableMetadata实例是否相等
    if (this == o) { // 如果是同一个对象引用
      return true; // 直接返回true
    }
    if (!(o instanceof ObjectStorageTableMetadata)) { // 如果对象类型不匹配
      return false; // 返回false
    }
    ObjectStorageTableMetadata that = (ObjectStorageTableMetadata) o; // 将对象转换为ObjectStorageTableMetadata类型
    return Objects.equals(partitionKeyNames, that.partitionKeyNames) // 比较分区键名称集合是否相等
        && Objects.equals(clusteringKeyNames, that.clusteringKeyNames) // 比较聚类键名称集合是否相等
        && Objects.equals(clusteringOrders, that.clusteringOrders) // 比较聚类键排序映射是否相等
        && Objects.equals(secondaryIndexNames, that.secondaryIndexNames) // 比较二级索引名称集合是否相等
        && Objects.equals(columns, that.columns); // 比较列定义映射是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，用于支持HashMap等基于哈希的集合
    return Objects.hash( // 使用Objects.hash生成哈希码
        partitionKeyNames, clusteringKeyNames, clusteringOrders, secondaryIndexNames, columns); // 使用所有关键字段生成哈希码
  }

  public TableMetadata toTableMetadata() { // 将ObjectStorageTableMetadata转换为标准TableMetadata对象的方法
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建TableMetadata构建器
    partitionKeyNames.forEach(builder::addPartitionKey); // 将所有分区键添加到构建器
    clusteringKeyNames.forEach( // 遍历所有聚类键
        n -> builder.addClusteringKey(n, Scan.Ordering.Order.valueOf(clusteringOrders.get(n)))); // 将每个聚类键及其排序方向添加到构建器
    secondaryIndexNames.forEach(builder::addSecondaryIndex); // 将所有二级索引添加到构建器
    columns.forEach((key, value) -> builder.addColumn(key, convertDataType(value))); // 将所有列及其数据类型添加到构建器
    return builder.build(); // 构建并返回TableMetadata对象
  }

  private DataType convertDataType(String columnType) { // 将字符串类型名称转换为DataType枚举值的私有方法
    switch (columnType) { // 根据类型名称进行匹配
      case "int": // 如果是int类型
        return DataType.INT; // 返回INT枚举值
      case "bigint": // 如果是bigint类型
        return DataType.BIGINT; // 返回BIGINT枚举值
      case "float": // 如果是float类型
        return DataType.FLOAT; // 返回FLOAT枚举值
      case "double": // 如果是double类型
        return DataType.DOUBLE; // 返回DOUBLE枚举值
      case "text": // 如果是text类型
        return DataType.TEXT; // 返回TEXT枚举值
      case "boolean": // 如果是boolean类型
        return DataType.BOOLEAN; // 返回BOOLEAN枚举值
      case "blob": // 如果是blob类型
        return DataType.BLOB; // 返回BLOB枚举值
      case "date": // 如果是date类型
        return DataType.DATE; // 返回DATE枚举值
      case "time": // 如果是time类型
        return DataType.TIME; // 返回TIME枚举值
      case "timestamp": // 如果是timestamp类型
        return DataType.TIMESTAMP; // 返回TIMESTAMP枚举值
      case "timestamptz": // 如果是timestamptz类型
        return DataType.TIMESTAMPTZ; // 返回TIMESTAMPTZ枚举值
      default: // 如果是未知类型
        throw new AssertionError("Unknown column type: " + columnType); // 抛出断言错误
    }
  }

  public static Builder newBuilder() { // 创建新的Builder实例的静态工厂方法
    return new Builder(); // 返回新的Builder对象
  }

  public static final class Builder { // 静态内部Builder类，用于构建ObjectStorageTableMetadata实例
    private LinkedHashSet<String> partitionKeyNames; // 分区键名称集合
    private LinkedHashSet<String> clusteringKeyNames; // 聚类键名称集合
    private Map<String, String> clusteringOrders; // 聚类键排序映射
    private Set<String> secondaryIndexNames; // 二级索引名称集合
    private Map<String, String> columns; // 列定义映射

    private Builder() {} // 私有构造函数，防止外部直接创建

    public Builder partitionKeyNames(LinkedHashSet<String> val) { // 设置分区键名称集合的方法
      partitionKeyNames = val; // 设置分区键名称集合
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder clusteringKeyNames(LinkedHashSet<String> val) { // 设置聚类键名称集合的方法
      clusteringKeyNames = val; // 设置聚类键名称集合
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder clusteringOrders(Map<String, String> val) { // 设置聚类键排序映射的方法
      clusteringOrders = val; // 设置聚类键排序映射
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder secondaryIndexNames(Set<String> val) { // 设置二级索引名称集合的方法
      secondaryIndexNames = val; // 设置二级索引名称集合
      return this; // 返回Builder实例以支持链式调用
    }

    public Builder columns(Map<String, String> val) { // 设置列定义映射的方法
      columns = val; // 设置列定义映射
      return this; // 返回Builder实例以支持链式调用
    }

    public ObjectStorageTableMetadata build() { // 构建ObjectStorageTableMetadata实例的方法
      return new ObjectStorageTableMetadata(this); // 使用当前Builder实例创建ObjectStorageTableMetadata对象
    }
  }
}
