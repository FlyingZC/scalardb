package com.scalar.db.storage.cosmos;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/**
 * A record class that Cosmos DB uses for storing a document based on ScalarDB data model. // 一个记录类，Cosmos DB使用它来基于ScalarDB数据模型存储文档
 *
 * @author Yuji Ito
 */
@SuppressFBWarnings({"EI_EXPOSE_REP", "EI_EXPOSE_REP2"})
@Immutable
public class Record { // 记录类，表示Cosmos DB中的文档记录，基于ScalarDB数据模型，用于存储分区键、聚类键和值
  private final String id; // 文档的唯一标识符，对应Cosmos DB中的id字段
  private final String concatenatedPartitionKey; // 拼接后的分区键，用于优化查询性能
  private final Map<String, Object> partitionKey; // 分区键映射，包含分区键的名称和值
  private final Map<String, Object> clusteringKey; // 聚类键映射，包含聚类键的名称和值
  private final Map<String, Object> values; // 值映射，包含非键列的名称和值

  // The default constructor  is required by the Cosmos SDK which uses Jackson to deserialize JSON
  // object // 默认构造函数，Cosmos SDK需要它来使用Jackson反序列化JSON对象
  public Record() { // 默认构造函数，所有参数初始化为null
    this(null, null, null, null, null); // 调用主构造函数，传入null参数
  }

  public Record( // 主构造函数，用于初始化记录对象
      @Nullable String id, // 文档唯一标识符
      @Nullable String concatenatedPartitionKey, // 拼接后的分区键
      @Nullable Map<String, Object> partitionKey, // 分区键映射
      @Nullable Map<String, Object> clusteringKey, // 聚类键映射
      @Nullable Map<String, Object> values) { // 值映射
    this.id = id != null ? id : ""; // 如果id为null则使用空字符串，否则使用传入的id
    this.concatenatedPartitionKey = // 初始化拼接分区键
        concatenatedPartitionKey != null ? concatenatedPartitionKey : ""; // 如果拼接分区键为null则使用空字符串，否则使用传入的值
    this.partitionKey = partitionKey != null ? partitionKey : Collections.emptyMap(); // 如果分区键为null则使用空Map，否则使用传入的分区键
    this.clusteringKey = clusteringKey != null ? clusteringKey : Collections.emptyMap(); // 如果聚类键为null则使用空Map，否则使用传入的聚类键
    this.values = values != null ? values : Collections.emptyMap(); // 如果值为null则使用空Map，否则使用传入的值
  }

  public String getId() { // 获取文档唯一标识符
    return id; // 返回id字段
  }

  public String getConcatenatedPartitionKey() { // 获取拼接后的分区键
    return concatenatedPartitionKey; // 返回拼接分区键字段
  }

  public Map<String, Object> getPartitionKey() { // 获取分区键映射
    return partitionKey; // 返回分区键Map
  }

  public Map<String, Object> getClusteringKey() { // 获取聚类键映射
    return clusteringKey; // 返回聚类键Map
  }

  public Map<String, Object> getValues() { // 获取值映射
    return values; // 返回值Map
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个Record对象是否相等
    if (o == this) { // 如果比较对象是自身，直接返回true
      return true; // 返回true
    }
    if (!(o instanceof Record)) { // 如果比较对象不是Record类型，返回false
      return false; // 返回false
    }

    Record other = (Record) o; // 将比较对象转换为Record类型
    if (!other.getConcatenatedPartitionKey().equals(concatenatedPartitionKey)) { // 比较拼接分区键是否相等
      return false; // 如果不相等，返回false
    }
    if (!other.getId().equals(id)) { // 比较id是否相等
      return false; // 如果不相等，返回false
    }
    if (!other.getPartitionKey().equals(partitionKey)) { // 比较分区键是否相等
      return false; // 如果不相等，返回false
    }
    if (!other.getClusteringKey().equals(clusteringKey)) { // 比较聚类键是否相等
      return false; // 如果不相等，返回false
    }
    return other.getValues().equals(values); // 比较值是否相等，返回比较结果
  }

  @Override
  public int hashCode() { // 重写hashCode方法，用于生成对象的哈希码
    return Objects.hash(id, concatenatedPartitionKey, partitionKey, clusteringKey, values); // 使用Objects.hash方法基于所有字段生成哈希码
  }
}
