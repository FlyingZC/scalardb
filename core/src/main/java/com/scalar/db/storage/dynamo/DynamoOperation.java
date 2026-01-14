package com.scalar.db.storage.dynamo;

import com.scalar.db.api.Operation;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.storage.dynamo.bytes.KeyBytesEncoder;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

/** A utility class for an operation */
@Immutable
public class DynamoOperation { // DynamoDB操作工具类，用于将ScalarDB的Operation对象转换为DynamoDB所需的键值映射和索引名称等
  static final String PARTITION_KEY = "concatenatedPartitionKey"; // DynamoDB表中用于存储拼接后的分区键的字段名常量
  static final String CLUSTERING_KEY = "concatenatedClusteringKey"; // DynamoDB表中用于存储拼接后的聚类键的字段名常量
  static final String PARTITION_KEY_ALIAS = ":pk"; // DynamoDB查询语句中分区键值的占位符别名常量
  static final String START_CLUSTERING_KEY_ALIAS = ":sck"; // DynamoDB查询语句中起始聚类键值的占位符别名常量
  static final String END_CLUSTERING_KEY_ALIAS = ":eck"; // DynamoDB查询语句中结束聚类键值的占位符别名常量
  static final String CONDITION_VALUE_ALIAS = ":cval"; // DynamoDB条件表达式中条件值的占位符别名常量
  static final String VALUE_ALIAS = ":val"; // DynamoDB查询语句中字段值的占位符别名常量
  static final String COLUMN_NAME_ALIAS = "#col"; // DynamoDB查询语句中字段名的占位符别名常量
  static final String CONDITION_COLUMN_NAME_ALIAS = "#ccol"; // DynamoDB条件表达式中字段名的占位符别名常量
  static final String INDEX_NAME_PREFIX = "index"; // 本地索引名称的前缀常量
  static final String GLOBAL_INDEX_NAME_PREFIX = "global_index"; // 全局索引名称的前缀常量

  private final Operation operation; // ScalarDB操作对象，包含操作类型、键值、条件等信息
  private final TableMetadata metadata; // 表元数据，包含表的分区键、聚类键、列定义等信息

  public DynamoOperation(Operation operation, TableMetadata metadata) { // 构造函数，初始化DynamoDB操作包装器
    this.operation = operation; // 保存ScalarDB操作对象引用
    this.metadata = metadata; // 保存表元数据引用
  }

  @Nonnull
  public Operation getOperation() { // 获取原始的ScalarDB操作对象
    return operation; // 返回操作对象
  }

  @Nonnull
  public TableMetadata getMetadata() { // 获取表的元数据信息
    return metadata; // 返回表元数据对象
  }

  @Nonnull
  public String getTableName() { // 获取操作的完整表名（包含命名空间）
    return operation.forFullTableName().get(); // 从操作对象中提取并返回完整表名
  }

  @Nonnull
  public String getIndexName(String clusteringKey) { // 根据聚类键生成本地索引名称
    return operation.forFullTableName().get() + "." + INDEX_NAME_PREFIX + "." + clusteringKey; // 拼接表名、索引前缀和聚类键生成唯一索引名
  }

  @Nonnull
  public String getGlobalIndexName(String column) { // 根据列名生成全局索引名称
    return operation.forFullTableName().get() + "." + GLOBAL_INDEX_NAME_PREFIX + "." + column; // 拼接表名、全局索引前缀和列名生成唯一全局索引名
  }

  @Nonnull
  public Map<String, AttributeValue> getKeyMap() { // 将ScalarDB的键转换为DynamoDB的AttributeValue键值映射
    Map<String, AttributeValue> keyMap = new HashMap<>(); // 创建空的键值映射容器
    ByteBuffer partitionKey = getConcatenatedPartitionKey(); // 获取拼接后的分区键字节数组
    keyMap.put( // 将分区键放入映射中
        PARTITION_KEY, AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用DynamoDB的AttributeValue包装字节数组

    getConcatenatedClusteringKey() // 获取拼接后的聚类键
        .ifPresent( // 如果聚类键存在
            k -> // 则执行以下操作
                keyMap.put( // 将聚类键放入映射中
                    CLUSTERING_KEY, // 使用聚类键字段名
                    AttributeValue.builder().b(SdkBytes.fromByteBuffer(k)).build())); // 使用DynamoDB的AttributeValue包装字节数组

    return keyMap; // 返回包含分区键和可选聚类键的键值映射
  }

  ByteBuffer getConcatenatedPartitionKey() { // 获取拼接后的分区键字节数组
    return new KeyBytesEncoder().encode(operation.getPartitionKey()); // 使用KeyBytesEncoder将分区键对象编码为字节数组
  }

  Optional<ByteBuffer> getConcatenatedClusteringKey() { // 获取拼接后的聚类键字节数组（可选）
    if (!operation.getClusteringKey().isPresent()) { // 检查操作对象中是否包含聚类键
      return Optional.empty(); // 如果没有聚类键则返回空Optional
    }
    return Optional.of( // 返回包含拼接后聚类键的Optional
        new KeyBytesEncoder() // 创建KeyBytesEncoder编码器
            .encode(operation.getClusteringKey().get(), metadata.getClusteringOrders())); // 使用聚类键和排序顺序信息进行编码
  }
}
