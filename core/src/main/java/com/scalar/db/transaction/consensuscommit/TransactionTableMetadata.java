package com.scalar.db.transaction.consensuscommit;

import com.google.common.collect.Streams;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.DataType;
import com.scalar.db.util.ImmutableLinkedHashSet;

import javax.annotation.concurrent.Immutable;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Immutable
public class TransactionTableMetadata { // 事务表元数据类，封装了共识提交事务中表的元数据信息，包括主键、事务元数据列、前后镜像列等关键信息，用于事务执行过程中的数据验证和恢复

  private final TableMetadata tableMetadata; // 原始表元数据对象，包含表的基本结构信息如列名、数据类型、分区键、聚簇键等
  private final ImmutableLinkedHashSet<String> primaryKeyColumnNames; // 主键列名集合，包含分区键和聚簇键的联合列名，用于标识记录的唯一性
  private final ImmutableLinkedHashSet<String> transactionMetaColumnNames; // 事务元数据列名集合，存储事务状态相关的列如状态码、提交时间戳等
  private final ImmutableLinkedHashSet<String> beforeImageColumnNames; // 前镜像列名集合，存储记录修改前的数据，用于事务回滚
  private final ImmutableLinkedHashSet<String> afterImageColumnNames; // 后镜像列名集合，存储记录修改后的数据，用于事务提交验证

  public TransactionTableMetadata(TableMetadata tableMetadata) { // 构造函数，根据原始表元数据初始化事务表元数据，解析并分类各种列名
    this.tableMetadata = tableMetadata; // 保存原始表元数据引用
    primaryKeyColumnNames = // 初始化主键列名集合，将分区键和聚簇键合并为主键
        new ImmutableLinkedHashSet<>(
            Streams.concat( // 使用Guava Streams工具类连接分区键和聚簇键流
                    tableMetadata.getPartitionKeyNames().stream(), // 获取分区键列名流
                    tableMetadata.getClusteringKeyNames().stream()) // 获取聚簇键列名流
                .collect(Collectors.toCollection(LinkedHashSet::new))); // 收集到LinkedHashSet保持顺序并转为不可变集合
    transactionMetaColumnNames = // 初始化事务元数据列名集合，筛选出所有事务相关的元数据列
        new ImmutableLinkedHashSet<>(
            tableMetadata.getColumnNames().stream() // 获取所有列名流
                .filter(c -> ConsensusCommitUtils.isTransactionMetaColumn(c, tableMetadata)) // 过滤出事务元数据列
                .collect(Collectors.toList())); // 收集为列表并转为不可变集合
    beforeImageColumnNames = // 初始化前镜像列名集合，筛选出所有存储修改前数据的列
        new ImmutableLinkedHashSet<>(
            tableMetadata.getColumnNames().stream() // 获取所有列名流
                .filter(c -> ConsensusCommitUtils.isBeforeImageColumn(c, tableMetadata)) // 过滤出前镜像列
                .collect(Collectors.toList())); // 收集为列表并转为不可变集合
    afterImageColumnNames = // 初始化后镜像列名集合，筛选出所有存储修改后数据的列
        new ImmutableLinkedHashSet<>(
            tableMetadata.getColumnNames().stream() // 获取所有列名流
                .filter(c -> ConsensusCommitUtils.isAfterImageColumn(c, tableMetadata)) // 过滤出后镜像列
                .collect(Collectors.toList())); // 收集为列表并转为不可变集合
  }

  public TableMetadata getTableMetadata() { // 获取原始表元数据对象
    return tableMetadata; // 返回原始表元数据引用
  }

  public LinkedHashSet<String> getColumnNames() { // 获取表中所有列名
    return tableMetadata.getColumnNames(); // 委托给原始表元数据获取列名集合
  }

  public DataType getColumnDataType(String columnName) { // 获取指定列的数据类型
    return tableMetadata.getColumnDataType(columnName); // 委托给原始表元数据获取列数据类型
  }

  public LinkedHashSet<String> getPartitionKeyNames() { // 获取分区键列名集合
    return tableMetadata.getPartitionKeyNames(); // 委托给原始表元数据获取分区键列名
  }

  public LinkedHashSet<String> getClusteringKeyNames() { // 获取聚簇键列名集合
    return tableMetadata.getClusteringKeyNames(); // 委托给原始表元数据获取聚簇键列名
  }

  public Scan.Ordering.Order getClusteringOrder(String clusteringKeyName) { // 获取指定聚簇键的排序顺序
    return tableMetadata.getClusteringOrder(clusteringKeyName); // 委托给原始表元数据获取聚簇键排序顺序
  }

  public Map<String, Order> getClusteringOrders() { // 获取所有聚簇键的排序顺序映射
    return tableMetadata.getClusteringOrders(); // 委托给原始表元数据获取聚簇键排序映射
  }

  public Set<String> getSecondaryIndexNames() { // 获取二级索引名称集合
    return tableMetadata.getSecondaryIndexNames(); // 委托给原始表元数据获取二级索引名称
  }

  public LinkedHashSet<String> getPrimaryKeyColumnNames() { // 获取主键列名集合（分区键+聚簇键）
    return primaryKeyColumnNames; // 返回构造时计算的主键列名集合
  }

  public LinkedHashSet<String> getTransactionMetaColumnNames() { // 获取事务元数据列名集合
    return transactionMetaColumnNames; // 返回构造时筛选的事务元数据列名集合
  }

  public LinkedHashSet<String> getBeforeImageColumnNames() { // 获取前镜像列名集合
    return beforeImageColumnNames; // 返回构造时筛选的前镜像列名集合
  }

  public LinkedHashSet<String> getAfterImageColumnNames() { // 获取后镜像列名集合
    return afterImageColumnNames; // 返回构造时筛选的后镜像列名集合
  }
}
