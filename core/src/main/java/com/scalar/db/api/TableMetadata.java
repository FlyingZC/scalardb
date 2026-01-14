package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.DataType;
import com.scalar.db.util.ImmutableLinkedHashSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.concurrent.Immutable;

/** A class that represents the table metadata. */ // 表示表元数据的类，封装了表的结构信息，包括列定义、分区键、聚类键、排序方式、二级索引和加密列等核心属性
@Immutable // 使用不可变注解，确保该类实例一旦创建就不能被修改，保证线程安全和数据一致性
public class TableMetadata { // 表元数据类，用于存储和访问表的结构定义信息，是ScalarDB中表定义的核心数据结构

  private final ImmutableLinkedHashSet<String> columnNames; // 表中所有列的名称集合，使用不可变LinkedHashSet保持插入顺序
  private final ImmutableMap<String, DataType> columnDataTypes; // 列名到数据类型的不可变映射，存储每列的数据类型信息
  private final ImmutableLinkedHashSet<String> partitionKeyNames; // 分区键列名集合，使用不可变LinkedHashSet保持定义顺序，用于数据分片
  private final ImmutableLinkedHashSet<String> clusteringKeyNames; // 聚类键列名集合，使用不可变LinkedHashSet保持定义顺序，用于同一分区内的数据排序
  private final ImmutableMap<String, Order> clusteringOrders; // 聚类键到排序方向的不可变映射，指定每个聚类键是升序还是降序
  private final ImmutableSet<String> secondaryIndexNames; // 二级索引列名集合，使用不可变Set存储，用于快速查询非主键列
  private final ImmutableSet<String> encryptedColumnNames; // 加密列名集合，使用不可变Set存储，标记需要加密存储的列

  private TableMetadata( // 私有构造函数，通过Builder模式创建实例，确保对象的完整性和一致性
      LinkedHashMap<String, DataType> columns, // 列定义映射，包含列名和对应的数据类型
      LinkedHashSet<String> partitionKeyNames, // 分区键列名集合
      LinkedHashSet<String> clusteringKeyNames, // 聚类键列名集合
      Map<String, Order> clusteringOrders, // 聚类键排序方式映射
      Set<String> secondaryIndexNames, // 二级索引列名集合
      Set<String> encryptedColumnNames) { // 加密列名集合
    columnNames = new ImmutableLinkedHashSet<>(Objects.requireNonNull(columns.keySet())); // 从列定义中提取列名并创建不可变集合，要求输入非空
    columnDataTypes = ImmutableMap.copyOf(Objects.requireNonNull(columns)); // 创建列名到数据类型的不可变映射副本，要求输入非空
    this.partitionKeyNames = // 初始化分区键集合
        new ImmutableLinkedHashSet<>(Objects.requireNonNull(partitionKeyNames)); // 创建不可变的分区键集合，保持原有顺序，要求输入非空
    this.clusteringKeyNames = // 初始化聚类键集合
        new ImmutableLinkedHashSet<>(Objects.requireNonNull(clusteringKeyNames)); // 创建不可变的聚类键集合，保持原有顺序，要求输入非空
    this.clusteringOrders = ImmutableMap.copyOf(Objects.requireNonNull(clusteringOrders)); // 创建不可变的聚类键排序映射，要求输入非空
    this.secondaryIndexNames = ImmutableSet.copyOf(Objects.requireNonNull(secondaryIndexNames)); // 创建不可变的二级索引集合，要求输入非空
    this.encryptedColumnNames = ImmutableSet.copyOf(Objects.requireNonNull(encryptedColumnNames)); // 创建不可变的加密列集合，要求输入非空
  }

  /**
   * Creates a new builder instance.
   *
   * @return a new builder instance
   */
  public static Builder newBuilder() { // 创建一个新的Builder实例，用于构建TableMetadata对象
    return new Builder(); // 返回一个新的Builder对象
  }

  /**
   * Creates a new builder instance based on a prototype.
   *
   * @param prototype a prototype for a new builder
   * @return a new builder instance
   */
  public static Builder newBuilder(TableMetadata prototype) { // 基于现有的TableMetadata原型创建新的Builder实例，用于复制和修改
    return new Builder(prototype); // 返回一个以原型为初始状态的Builder对象
  }

  /**
   * Returns the column names of the table.
   *
   * @return an {@code LinkedHashSet} of the column names
   */
  public LinkedHashSet<String> getColumnNames() { // 获取表中所有列的名称集合
    return columnNames; // 返回不可变的列名集合
  }

  /**
   * Returns the data type of the specified column.
   *
   * @param columnName a column name to retrieve the data type
   * @return the {@code DataType} of the specified column
   */
  public DataType getColumnDataType(String columnName) { // 获取指定列的数据类型
    return columnDataTypes.get(columnName); // 从列数据类型映射中返回指定列的数据类型
  }

  /**
   * Returns the map of the columns names and the data types.
   *
   * @return the map of the columns names and the data types
   */
  public Map<String, DataType> getColumnDataTypes() { // 获取列名到数据类型的完整映射
    return columnDataTypes; // 返回不可变的列数据类型映射
  }

  /**
   * Returns the partition-key column names.
   *
   * @return an {@code LinkedHashSet} of the partition-key column names
   */
  public LinkedHashSet<String> getPartitionKeyNames() { // 获取分区键列名集合
    return partitionKeyNames; // 返回不可变的分区键集合
  }

  /**
   * Returns the clustering-key column names.
   *
   * @return an {@code LinkedHashSet} of the clustering-key column names
   */
  public LinkedHashSet<String> getClusteringKeyNames() { // 获取聚类键列名集合
    return clusteringKeyNames; // 返回不可变的聚类键集合
  }

  /**
   * Returns the clustering order of the specified clustering-key column.
   *
   * @param clusteringKeyName a clustering-key column name to retrieve the order
   * @return the clustering order of the specified clustering-key column
   */
  public Scan.Ordering.Order getClusteringOrder(String clusteringKeyName) { // 获取指定聚类键列的排序方向
    return clusteringOrders.get(clusteringKeyName); // 从排序映射中返回指定聚类键的排序方式
  }

  /**
   * Returns the map of the clustering-key column names and the clustering orders.
   *
   * @return the map of the clustering-key column names and the clustering orders
   */
  public Map<String, Scan.Ordering.Order> getClusteringOrders() { // 获取聚类键列名到排序方向的完整映射
    return clusteringOrders; // 返回不可变的聚类键排序映射
  }

  /**
   * Returns the secondary-index column names.
   *
   * @return an {@code Set} of the secondary-index column names
   */
  public Set<String> getSecondaryIndexNames() { // 获取二级索引列名集合
    return secondaryIndexNames; // 返回不可变的二级索引集合
  }

  /**
   * Returns the encrypted column names.
   *
   * @return an {@code Set} of the encrypted column names
   */
  public Set<String> getEncryptedColumnNames() { // 获取加密列名集合
    return encryptedColumnNames; // 返回不可变的加密列集合
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个TableMetadata对象是否相等
    if (this == o) { // 如果是同一个对象引用
      return true; // 直接返回true
    }
    if (!(o instanceof TableMetadata)) { // 如果对象类型不是TableMetadata
      return false; // 返回false
    }

    TableMetadata metadata = (TableMetadata) o; // 将对象转换为TableMetadata类型
    return Objects.equals(columnNames, metadata.columnNames) // 比较列名集合是否相等
        && Objects.equals(columnDataTypes, metadata.columnDataTypes) // 比较列数据类型映射是否相等
        && Objects.equals(partitionKeyNames, metadata.partitionKeyNames) // 比较分区键集合是否相等
        && Objects.equals(clusteringKeyNames, metadata.clusteringKeyNames) // 比较聚类键集合是否相等
        && Objects.equals(clusteringOrders, metadata.clusteringOrders) // 比较聚类键排序映射是否相等
        && Objects.equals(secondaryIndexNames, metadata.secondaryIndexNames) // 比较二级索引集合是否相等
        && Objects.equals(encryptedColumnNames, metadata.encryptedColumnNames); // 比较加密列集合是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，用于支持基于内容的哈希操作
    return Objects.hash( // 使用Objects.hash方法计算哈希值
        columnNames, // 包含列名集合
        columnDataTypes, // 包含列数据类型映射
        partitionKeyNames, // 包含分区键集合
        clusteringKeyNames, // 包含聚类键集合
        clusteringOrders, // 包含聚类键排序映射
        secondaryIndexNames, // 包含二级索引集合
        encryptedColumnNames); // 包含加密列集合
  }

  @Override
  public String toString() { // 重写toString方法，用于生成对象的字符串表示
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建字符串
        .add("columnNames", columnNames) // 添加列名信息
        .add("columnDataTypes", columnDataTypes) // 添加列数据类型信息
        .add("partitionKeyNames", partitionKeyNames) // 添加分区键信息
        .add("clusteringKeyNames", clusteringKeyNames) // 添加聚类键信息
        .add("clusteringOrders", clusteringOrders) // 添加聚类键排序信息
        .add("secondaryIndexNames", secondaryIndexNames) // 添加二级索引信息
        .add("encryptedColumnNames", encryptedColumnNames) // 添加加密列信息
        .toString(); // 生成最终的字符串
  }

  /** A builder class that creates a TableMetadata instance. */ // Builder内部类，用于构建TableMetadata实例，支持流式API和原型模式
  public static final class Builder { // 静态内部Builder类，提供灵活的表元数据构建方式
    private final LinkedHashMap<String, DataType> columns = new LinkedHashMap<>(); // 列定义映射，使用LinkedHashMap保持插入顺序
    private final LinkedHashSet<String> partitionKeyNames = new LinkedHashSet<>(); // 分区键列名集合，使用LinkedHashSet保持插入顺序
    private final LinkedHashSet<String> clusteringKeyNames = new LinkedHashSet<>(); // 聚类键列名集合，使用LinkedHashSet保持插入顺序
    private final Map<String, Order> clusteringOrders = new HashMap<>(); // 聚类键排序映射，使用HashMap存储
    private final Set<String> secondaryIndexNames = new HashSet<>(); // 二级索引列名集合，使用HashSet存储
    private final Set<String> encryptedColumnNames = new HashSet<>(); // 加密列名集合，使用HashSet存储

    private Builder() {} // 私有默认构造函数，创建空的Builder实例

    private Builder(TableMetadata prototype) { // 私有构造函数，基于原型创建Builder实例
      columns.putAll(prototype.columnDataTypes); // 复制原型的列定义
      partitionKeyNames.addAll(prototype.partitionKeyNames); // 复制原型的分区键
      clusteringKeyNames.addAll(prototype.clusteringKeyNames); // 复制原型的聚类键
      clusteringOrders.putAll(prototype.clusteringOrders); // 复制原型的聚类键排序
      secondaryIndexNames.addAll(prototype.secondaryIndexNames); // 复制原型的二级索引
      encryptedColumnNames.addAll(prototype.encryptedColumnNames); // 复制原型的加密列
    }

    /**
     * Adds a column with the specified name and data type.
     *
     * @param name a column name
     * @param type a data type of the column
     * @return a builder instance
     */
    public Builder addColumn(String name, DataType type) { // 添加列，默认不加密
      return addColumn(name, type, false); // 调用重载方法，加密标志设为false
    }

    /**
     * Adds a column with the specified name, data type, and encryption flag.
     *
     * @param name a column name
     * @param type a data type of the column
     * @param encrypted whether the column is encrypted
     * @return a builder instance
     */
    public Builder addColumn(String name, DataType type, boolean encrypted) { // 添加列，可指定是否加密
      columns.put(name, type); // 将列名和数据类型添加到列定义映射中
      if (encrypted) { // 如果列需要加密
        encryptedColumnNames.add(name); // 将列名添加到加密列集合中
      }
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Removes the column with the specified name.
     *
     * @param name a column name
     * @return a builder instance
     */
    public Builder removeColumn(String name) { // 移除指定列
      columns.remove(name); // 从列定义映射中移除该列
      encryptedColumnNames.remove(name); // 从加密列集合中移除该列
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Renames a column from {@code oldName} to {@code newName}.
     *
     * @param oldName a column name to be renamed
     * @param newName a new column name
     * @return a builder instance
     */
    public Builder renameColumn(String oldName, String newName) { // 重命名列
      if (columns.containsKey(oldName)) { // 如果旧列名存在
        LinkedHashMap<String, DataType> newColumns = new LinkedHashMap<>(); // 创建新的列定义映射
        for (Map.Entry<String, DataType> entry : columns.entrySet()) { // 遍历所有列
          if (entry.getKey().equals(oldName)) { // 如果是目标列
            newColumns.put(newName, entry.getValue()); // 使用新列名保存数据类型
          } else { // 如果不是目标列
            newColumns.put(entry.getKey(), entry.getValue()); // 保持原列名不变
          }
        }
        columns.clear(); // 清空原有列定义
        columns.putAll(newColumns); // 填充更新后的列定义
      }
      if (encryptedColumnNames.contains(oldName)) { // 如果该列在加密列集合中
        encryptedColumnNames.remove(oldName); // 移除旧列名
        encryptedColumnNames.add(newName); // 添加新列名
      }
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Adds a partition-key column with the specified name.
     *
     * @param name a column name
     * @return a builder instance
     */
    public Builder addPartitionKey(String name) { // 添加分区键列
      partitionKeyNames.add(name); // 将列名添加到分区键集合中
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Removes the partition-key column with the specified name.
     *
     * @param name a column name
     * @return a builder instance
     */
    public Builder removePartitionKey(String name) { // 移除分区键列
      partitionKeyNames.remove(name); // 从分区键集合中移除该列名
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Renames a partition-key column from {@code oldName} to {@code newName}.
     *
     * @param oldName a column name to be renamed
     * @param newName a new column name
     * @return a builder instance
     */
    public Builder renamePartitionKey(String oldName, String newName) { // 重命名分区键列
      if (partitionKeyNames.contains(oldName)) { // 如果旧分区键名存在
        LinkedHashSet<String> newPartitionKeyNames = new LinkedHashSet<>(); // 创建新的分区键集合
        for (String name : partitionKeyNames) { // 遍历所有分区键
          if (name.equals(oldName)) { // 如果是目标分区键
            newPartitionKeyNames.add(newName); // 添加新分区键名
          } else { // 如果不是目标分区键
            newPartitionKeyNames.add(name); // 保持原分区键名不变
          }
        }
        partitionKeyNames.clear(); // 清空原有分区键集合
        partitionKeyNames.addAll(newPartitionKeyNames); // 填充更新后的分区键
      }
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Adds a clustering-key column with the specified name and the default order (ASC).
     *
     * @param name a column name
     * @return a builder instance
     */
    public Builder addClusteringKey(String name) { // 添加聚类键列，使用默认升序
      addClusteringKey(name, Scan.Ordering.Order.ASC); // 调用重载方法，排序方式设为ASC
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Adds a clustering-key column with the specified name and the specified order.
     *
     * @param name a column name
     * @param clusteringOrder a clustering order
     * @return a builder instance
     */
    public Builder addClusteringKey(String name, Scan.Ordering.Order clusteringOrder) { // 添加聚类键列，指定排序方式
      clusteringKeyNames.add(name); // 将列名添加到聚类键集合中
      clusteringOrders.put(name, clusteringOrder); // 将列名和排序方式添加到排序映射中
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Removes the clustering-key column with the specified name.
     *
     * @param name a column name
     * @return a builder instance
     */
    public Builder removeClusteringKey(String name) { // 移除聚类键列
      clusteringKeyNames.remove(name); // 从聚类键集合中移除该列名
      clusteringOrders.remove(name); // 从排序映射中移除该列名
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Renames a clustering-key column from {@code oldName} to {@code newName}.
     *
     * @param oldName a column name to be renamed
     * @param newName a new column name
     * @return a builder instance
     */
    public Builder renameClusteringKey(String oldName, String newName) { // 重命名聚类键列
      if (clusteringKeyNames.contains(oldName)) { // 如果旧聚类键名存在
        LinkedHashSet<String> newClusteringKeyNames = new LinkedHashSet<>(); // 创建新的聚类键集合
        LinkedHashMap<String, Order> newClusteringOrders = new LinkedHashMap<>(); // 创建新的排序映射
        for (String name : clusteringKeyNames) { // 遍历所有聚类键
          if (name.equals(oldName)) { // 如果是目标聚类键
            newClusteringKeyNames.add(newName); // 添加新聚类键名
            newClusteringOrders.put(newName, clusteringOrders.get(oldName)); // 使用新键名保留原排序方式
          } else { // 如果不是目标聚类键
            newClusteringKeyNames.add(name); // 保持原聚类键名不变
            newClusteringOrders.put(name, clusteringOrders.get(name)); // 保持原排序方式不变
          }
        }
        clusteringKeyNames.clear(); // 清空原有聚类键集合
        clusteringOrders.clear(); // 清空原有排序映射
        clusteringKeyNames.addAll(newClusteringKeyNames); // 填充更新后的聚类键
        clusteringOrders.putAll(newClusteringOrders); // 填充更新后的排序映射
      }
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Adds a secondary-index column with the specified name.
     *
     * @param name a column name
     * @return a builder instance
     */
    public Builder addSecondaryIndex(String name) { // 添加二级索引列
      secondaryIndexNames.add(name); // 将列名添加到二级索引集合中
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Removes the secondary-index column with the specified name.
     *
     * @param name a column name
     * @return a builder instance
     */
    public Builder removeSecondaryIndex(String name) { // 移除二级索引列
      secondaryIndexNames.remove(name); // 从二级索引集合中移除该列名
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Renames a secondary-index column from {@code oldName} to {@code newName}.
     *
     * @param oldName a column name to be renamed
     * @param newName a new column name
     * @return a builder instance
     */
    public Builder renameSecondaryIndex(String oldName, String newName) { // 重命名二级索引列
      if (secondaryIndexNames.contains(oldName)) { // 如果旧二级索引名存在
        secondaryIndexNames.remove(oldName); // 移除旧索引名
        secondaryIndexNames.add(newName); // 添加新索引名
      }
      return this; // 返回当前Builder实例，支持链式调用
    }

    /**
     * Builds a TableMetadata instance.
     *
     * @throws IllegalStateException if no columns are specified, no partition-key columns are
     *     specified, a partition-key column is not specified in the column definitions, or a
     *     clustering-key column is not specified in the column definitions
     * @return a TableMetadata instance
     */
    public TableMetadata build() { // 构建TableMetadata实例，执行验证逻辑
      if (columns.isEmpty()) { // 如果没有定义任何列
        throw new IllegalStateException( // 抛出非法状态异常
            CoreError.TABLE_METADATA_BUILD_ERROR_NO_COLUMNS_SPECIFIED.buildMessage()); // 使用错误消息构建器生成错误信息
      }
      if (partitionKeyNames.isEmpty()) { // 如果没有定义任何分区键
        throw new IllegalStateException( // 抛出非法状态异常
            CoreError.TABLE_METADATA_BUILD_ERROR_NO_PARTITION_KEYS_SPECIFIED.buildMessage()); // 使用错误消息构建器生成错误信息
      }
      partitionKeyNames.forEach( // 遍历所有分区键
          k -> { // 对每个分区键执行验证
            if (!columns.containsKey(k)) { // 如果分区键在列定义中不存在
              throw new IllegalStateException( // 抛出非法状态异常
                  CoreError.TABLE_METADATA_BUILD_ERROR_PARTITION_KEY_COLUMN_DEFINITION_NOT_SPECIFIED // 使用错误消息构建器生成错误信息
                      .buildMessage(k)); // 传入具体的分区键名
            }
          });
      clusteringKeyNames.forEach( // 遍历所有聚类键
          k -> { // 对每个聚类键执行验证
            if (!columns.containsKey(k)) { // 如果聚类键在列定义中不存在
              throw new IllegalStateException( // 抛出非法状态异常
                  CoreError // 使用错误消息构建器生成错误信息
                      .TABLE_METADATA_BUILD_ERROR_CLUSTERING_KEY_COLUMN_DEFINITION_NOT_SPECIFIED
                      .buildMessage(k)); // 传入具体的聚类键名
            }
          });
      return new TableMetadata( // 创建并返回TableMetadata实例
          columns, // 传入列定义
          partitionKeyNames, // 传入分区键
          clusteringKeyNames, // 传入聚类键
          clusteringOrders, // 传入排序映射
          secondaryIndexNames, // 传入二级索引
          encryptedColumnNames); // 传入加密列
    }
  }
}
