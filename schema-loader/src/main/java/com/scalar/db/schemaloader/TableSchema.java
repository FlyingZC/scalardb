package com.scalar.db.schemaloader;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import com.scalar.db.storage.cassandra.CassandraAdmin;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.HashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import javax.annotation.concurrent.Immutable;

@SuppressFBWarnings("JCIP_FIELD_ISNT_FINAL_IN_IMMUTABLE_CLASS") // 忽略FindBugs警告：不可变类中的字段不是final，因为某些字段需要在构造时动态赋值
@Immutable // 标记该类为不可变类，保证线程安全
public class TableSchema { // 表模式类，用于封装从JSON配置文件解析出的表结构定义信息，包括表名、列定义、分区键、聚簇键、二级索引以及事务表标识等核心元数据

  static final String COLUMNS = "columns"; // JSON配置中表示列定义的键名常量
  static final String TRANSACTION = "transaction"; // JSON配置中表示是否为事务表的键名常量
  static final String PARTITION_KEY = "partition-key"; // JSON配置中表示分区键的键名常量
  static final String CLUSTERING_KEY = "clustering-key"; // JSON配置中表示聚簇键的键名常量
  static final String SECONDARY_INDEX = "secondary-index"; // JSON配置中表示二级索引的键名常量
  static final ImmutableMap<String, DataType> DATA_MAP_TYPE = // 不可变映射，存储字符串类型名称到DataType枚举的映射关系，用于将JSON中的类型字符串转换为ScalarDB内部的数据类型
      ImmutableMap.<String, DataType>builder()
          .put("BOOLEAN", DataType.BOOLEAN)
          .put("INT", DataType.INT)
          .put("BIGINT", DataType.BIGINT)
          .put("FLOAT", DataType.FLOAT)
          .put("DOUBLE", DataType.DOUBLE)
          .put("TEXT", DataType.TEXT)
          .put("BLOB", DataType.BLOB)
          .put("DATE", DataType.DATE)
          .put("TIME", DataType.TIME)
          .put("TIMESTAMP", DataType.TIMESTAMP)
          .put("TIMESTAMPTZ", DataType.TIMESTAMPTZ)
          .build();
  private static final ImmutableMap<String, Order> ORDER_MAP = // 不可变映射，存储排序方向字符串到Order枚举的映射关系，用于解析聚簇键的排序顺序
      ImmutableMap.<String, Order>builder().put("ASC", Order.ASC).put("DESC", Order.DESC).build();

  private String namespace; // 表所属的命名空间名称
  private String tableName; // 表名称
  private TableMetadata tableMetadata; // 表元数据对象，包含完整的表结构信息（列、分区键、聚簇键等）
  private ImmutableMap<String, String> options; // 表级别配置选项的不可变映射，用于存储额外的表配置参数（如复制策略、压缩选项等）
  private boolean isTransactionTable = true; // 标识该表是否为事务表，默认为true，支持ScalarDB的分布式事务特性
  private Set<String> traveledKeys; // 已处理的JSON键名集合，用于区分已解析的标准字段和自定义选项字段

  @VisibleForTesting // 仅对测试可见的构造函数，用于单元测试中创建空对象
  TableSchema() {} // 无参构造函数，用于测试场景

  @VisibleForTesting // 仅对测试可见的构造函数，用于单元测试中指定已处理的键集合
  TableSchema(Set<String> traveledKeys) { // 带参数的构造函数，接收已处理的键集合
    this.traveledKeys = traveledKeys; // 初始化已处理的键集合
  }

  public TableSchema( // 主构造函数，根据表全名、表定义JSON对象和选项映射创建TableSchema实例
      String tableFullName, JsonObject tableDefinition, Map<String, String> options) { // 参数：表全名（格式：namespace.tableName）、表定义JSON对象、默认选项映射
    traveledKeys = new HashSet<>(); // 初始化已处理键集合为空集

    String[] fullName = tableFullName.split("\\.", -1); // 使用点号分割表全名，获取命名空间和表名
    if (fullName.length < 2) { // 验证分割后的数组长度是否包含命名空间和表名两部分
      throw new IllegalArgumentException( // 如果表名格式不正确，抛出非法参数异常
          SchemaLoaderError.PARSE_ERROR_TABLE_NAME_MUST_CONTAIN_NAMESPACE_AND_TABLE.buildMessage( // 构建错误消息
              tableFullName)); // 包含错误的表全名
    }
    namespace = fullName[0]; // 提取并设置命名空间名称
    tableName = fullName[1]; // 提取并设置表名称
    tableMetadata = buildTableMetadata(tableFullName, tableDefinition); // 调用方法构建表元数据对象
    this.options = buildOptions(tableDefinition, options); // 调用方法构建表选项映射
  }

  protected TableMetadata buildTableMetadata(String tableFullName, JsonObject tableDefinition) { // 构建表元数据对象的核心方法，解析JSON配置并创建TableMetadata实例
    TableMetadata.Builder tableBuilder = TableMetadata.newBuilder(); // 创建TableMetadata构建器，使用建造者模式构建复杂对象

    // 添加分区键
    if (!tableDefinition.keySet().contains(PARTITION_KEY)) { // 检查JSON配置中是否包含分区键定义
      throw new IllegalArgumentException( // 如果缺少分区键定义，抛出非法参数异常
          SchemaLoaderError.PARSE_ERROR_PARTITION_KEY_MUST_BE_SPECIFIED.buildMessage( // 构建错误消息
              tableFullName)); // 包含错误的表全名
    }
    JsonArray partitionKeys = tableDefinition.get(PARTITION_KEY).getAsJsonArray(); // 获取分区键JSON数组
    traveledKeys.add(PARTITION_KEY); // 将分区键标记为已处理，避免后续重复处理
    for (JsonElement partitionKey : partitionKeys) { // 遍历分区键数组中的每个元素
      tableBuilder.addPartitionKey(partitionKey.getAsString()); // 将分区键名称添加到表构建器中
    }

    // 添加聚簇键
    if (tableDefinition.keySet().contains(CLUSTERING_KEY)) { // 检查JSON配置中是否包含聚簇键定义（可选）
      JsonArray clusteringKeys = tableDefinition.get(CLUSTERING_KEY).getAsJsonArray(); // 获取聚簇键JSON数组
      traveledKeys.add(CLUSTERING_KEY); // 将聚簇键标记为已处理
      for (JsonElement clusteringKeyRaw : clusteringKeys) { // 遍历聚簇键数组中的每个元素
        String clusteringKey; // 声明聚簇键名称变量
        String order; // 声明排序顺序变量
        String[] clusteringKeyFull = clusteringKeyRaw.getAsString().split("\\s+", -1); // 分割聚簇键字符串，提取名称和排序方向（格式：col_name ASC/DESC）
        if (clusteringKeyFull.length < 2) { // 如果只提供了列名，没有指定排序方向
          clusteringKey = clusteringKeyFull[0]; // 提取列名
          tableBuilder.addClusteringKey(clusteringKey); // 使用默认排序方向添加聚簇键
        } else if (clusteringKeyFull.length == 2 // 如果提供了列名和排序方向两部分
            && (clusteringKeyFull[1].equalsIgnoreCase("ASC") // 验证排序方向是否为ASC（升序）
                || clusteringKeyFull[1].equalsIgnoreCase("DESC"))) { // 或DESC（降序）
          clusteringKey = clusteringKeyFull[0]; // 提取列名
          order = clusteringKeyFull[1]; // 提取排序方向字符串
          tableBuilder.addClusteringKey(clusteringKey, ORDER_MAP.get(order.toUpperCase())); // 根据映射关系添加带排序方向的聚簇键
        } else { // 如果聚簇键格式不符合预期
          throw new IllegalArgumentException( // 抛出非法参数异常
              SchemaLoaderError.PARSE_ERROR_INVALID_CLUSTERING_KEY_FORMAT.buildMessage( // 构建错误消息
                  tableFullName, clusteringKeyRaw.getAsString())); // 包含表全名和错误的聚簇键定义
        }
      }
    }

    if (tableDefinition.keySet().contains(TRANSACTION)) { // 检查JSON配置中是否包含事务表标识
      isTransactionTable = tableDefinition.get(TRANSACTION).getAsBoolean(); // 读取并设置事务表标识
      traveledKeys.add(TRANSACTION); // 将事务标识标记为已处理
    }

    // 添加列定义
    if (!tableDefinition.keySet().contains(COLUMNS)) { // 检查JSON配置中是否包含列定义
      throw new IllegalArgumentException( // 如果缺少列定义，抛出非法参数异常
          SchemaLoaderError.PARSE_ERROR_COLUMNS_NOT_SPECIFIED.buildMessage(tableFullName)); // 构建错误消息
    }
    JsonObject columns = tableDefinition.get(COLUMNS).getAsJsonObject(); // 获取列定义JSON对象
    traveledKeys.add(COLUMNS); // 将列定义标记为已处理
    for (Entry<String, JsonElement> column : columns.entrySet()) { // 遍历列定义中的每个条目（列名到类型定义的映射）
      String columnName = column.getKey(); // 提取列名

      String[] columnDataTypeAndEncrypted = column.getValue().getAsString().split("\\s+", -1); // 分割列类型定义字符串，提取数据类型和加密标识（格式：type ENCRYPTED）
      String columnDataType = columnDataTypeAndEncrypted[0]; // 提取数据类型字符串
      boolean encrypted = // 检查是否指定了加密标识
          columnDataTypeAndEncrypted.length > 1 // 如果分割结果包含多个部分
              && columnDataTypeAndEncrypted[1].equalsIgnoreCase("ENCRYPTED"); // 并且第二部分是ENCRYPTED（不区分大小写）

      DataType dataType = DATA_MAP_TYPE.get(columnDataType.toUpperCase()); // 根据类型映射获取对应的DataType枚举值
      if (dataType == null) { // 如果数据类型不存在于映射中
        throw new IllegalArgumentException( // 抛出非法参数异常
            SchemaLoaderError.PARSE_ERROR_INVALID_COLUMN_TYPE.buildMessage( // 构建错误消息
                tableFullName, columnName, column.getValue().getAsString())); // 包含表全名、列名和错误的类型定义
      }

      tableBuilder.addColumn(columnName, dataType, encrypted); // 将列定义添加到表构建器中，包括列名、数据类型和加密标识
    }

    // 添加二级索引
    if (tableDefinition.keySet().contains(SECONDARY_INDEX)) { // 检查JSON配置中是否包含二级索引定义（可选）
      JsonArray secondaryIndexes = tableDefinition.get(SECONDARY_INDEX).getAsJsonArray(); // 获取二级索引JSON数组
      traveledKeys.add(SECONDARY_INDEX); // 将二级索引标记为已处理
      for (JsonElement sIdx : secondaryIndexes) { // 遍历二级索引数组中的每个元素
        tableBuilder.addSecondaryIndex(sIdx.getAsString()); // 将二级索引列名添加到表构建器中
      }
    }

    return tableBuilder.build(); // 构建并返回完整的TableMetadata对象
  }

  protected ImmutableMap<String, String> buildOptions( // 构建表选项映射的方法，合并默认选项和自定义选项
      JsonObject tableDefinition, Map<String, String> options) { // 参数：表定义JSON对象、默认选项映射
    ImmutableMap.Builder<String, String> builder = ImmutableMap.builder(); // 创建不可变映射构建器
    builder.putAll(options); // 首先添加所有默认选项

    for (Map.Entry<String, JsonElement> option : tableDefinition.entrySet()) { // 遍历表定义JSON中的所有条目
      if (!traveledKeys.contains(option.getKey())) { // 检查该键是否未被处理过（即不是标准字段）
        // 为了向后兼容
        if (option.getKey().equals("network-strategy")) { // 如果键名是旧的network-strategy（向后兼容处理）
          builder.put(CassandraAdmin.REPLICATION_STRATEGY, option.getValue().getAsString()); // 将其映射为新的复制策略键名
        } else { // 对于其他未处理的键
          builder.put(option.getKey(), option.getValue().getAsString()); // 直接添加到选项映射中作为自定义配置
        }
      }
    }
    return builder.build(); // 构建并返回完整的不可变选项映射
  }

  public String getNamespace() { // 获取表所属的命名空间名称
    return namespace; // 返回命名空间名称
  }

  public String getTable() { // 获取表名称
    return tableName; // 返回表名称
  }

  public TableMetadata getTableMetadata() { // 获取表的完整元数据对象
    return tableMetadata; // 返回TableMetadata对象
  }

  public Map<String, String> getOptions() { // 获取表的配置选项映射
    return options; // 返回不可变的选项映射
  }

  public boolean isTransactionTable() { // 检查该表是否为事务表
    return isTransactionTable; // 返回事务表标识
  }
}