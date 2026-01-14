package com.scalar.db.common.checker;

import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanAll;
import com.scalar.db.api.Selection;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import com.scalar.db.util.ScalarDbUtils;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.concurrent.ThreadSafe;

/** A checker for the operations for the storage abstraction. */ // 存储抽象层操作的检查器，负责验证所有操作（Get、Scan、Put、Delete等）的正确性，包括主键验证、投影检查、条件验证等
@ThreadSafe
public class OperationChecker { // 操作检查器类，线程安全，用于验证ScalarDB中各种数据库操作的有效性

  private final DatabaseConfig config; // 数据库配置对象，包含跨分区扫描等功能的开关配置
  private final TableMetadataManager tableMetadataManager; // 表元数据管理器，用于获取表的元数据信息（列定义、主键、聚类键等）
  private final StorageInfoProvider storageInfoProvider; // 存储信息提供者，用于获取命名空间对应的存储信息和原子性单元配置

  public OperationChecker( // 构造函数，初始化操作检查器
      DatabaseConfig config, // 数据库配置参数
      TableMetadataManager tableMetadataManager, // 表元数据管理器参数
      StorageInfoProvider storageInfoProvider) { // 存储信息提供者参数
    this.config = config; // 保存数据库配置到实例变量
    this.tableMetadataManager = tableMetadataManager; // 保存表元数据管理器到实例变量
    this.storageInfoProvider = storageInfoProvider; // 保存存储信息提供者到实例变量
  }

  public void check(Get get) throws ExecutionException { // 检查Get操作的有效性，包括投影、条件、主键和二级索引验证
    TableMetadata metadata = getTableMetadata(get); // 获取Get操作对应表的元数据

    checkProjections(get, metadata); // 检查Get操作中的投影列是否存在于表中

    checkConjunctions(get, metadata); // 检查Get操作中的条件表达式是否有效

    if (ScalarDbUtils.isSecondaryIndexSpecified(get, metadata)) { // 如果Get操作指定了二级索引
      if (get.getPartitionKey().size() != 1) { // 检查分区键是否只有一个列（二级索引只支持单列索引）
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_ONLY_SINGLE_COLUMN_INDEX_SUPPORTED.buildMessage( // 构建只支持单列索引的错误消息
                get)); // 使用Get操作作为上下文
      }

      String name = get.getPartitionKey().getColumns().get(0).getName(); // 获取分区键第一列的名称
      if (!metadata.getSecondaryIndexNames().contains(name)) { // 检查该列是否是二级索引列
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_NON_INDEXED_COLUMN_SPECIFIED.buildMessage(get)); // 构建指定了非索引列的错误消息
      }

      if (!new ColumnChecker(metadata, true, false, false, false) // 创建列检查器，检查列值是否非空且为键列
          .check(get.getPartitionKey().getColumns().get(0))) { // 检查分区键第一列是否符合要求
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_INDEX_KEY_NOT_PROPERLY_SPECIFIED.buildMessage( // 构建索引键未正确指定的错误消息
                get)); // 使用Get操作作为上下文
      }

      // The following check is not needed when we use GetWithIndex. But we need to keep it for // 以下检查在使用GetWithIndex时不需要，但为了向后兼容需要保留
      // backward compatibility. We will remove it in release 5.0.0. // 将在5.0.0版本中移除此检查
      if (get.getClusteringKey().isPresent()) { // 如果Get操作指定了聚类键
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_CLUSTERING_KEY_SPECIFIED.buildMessage(get)); // 构建索引查询中指定了聚类键的错误消息
      }
      return; // 如果是二级索引查询，直接返回，不再检查主键
    }

    checkPrimaryKey(get, metadata); // 检查Get操作的主键（分区键和聚类键）是否有效
  }

  public void check(Scan scan) throws ExecutionException { // 检查Scan操作的有效性，包括投影、条件、主键、聚类键、排序和限制
    if (scan instanceof ScanAll) { // 如果Scan操作是ScanAll类型（跨分区扫描）
      check((ScanAll) scan); // 调用ScanAll专用检查方法
      return; // 直接返回
    }

    TableMetadata metadata = getTableMetadata(scan); // 获取Scan操作对应表的元数据

    checkProjections(scan, metadata); // 检查Scan操作中的投影列是否存在于表中

    checkConjunctions(scan, metadata); // 检查Scan操作中的条件表达式是否有效

    if (ScalarDbUtils.isSecondaryIndexSpecified(scan, metadata)) { // 如果Scan操作指定了二级索引
      if (scan.getPartitionKey().size() != 1) { // 检查分区键是否只有一个列（二级索引只支持单列索引）
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_ONLY_SINGLE_COLUMN_INDEX_SUPPORTED.buildMessage( // 构建只支持单列索引的错误消息
                scan)); // 使用Scan操作作为上下文
      }

      String name = scan.getPartitionKey().getColumns().get(0).getName(); // 获取分区键第一列的名称
      if (!metadata.getSecondaryIndexNames().contains(name)) { // 检查该列是否是二级索引列
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_NON_INDEXED_COLUMN_SPECIFIED.buildMessage(scan)); // 构建指定了非索引列的错误消息
      }

      if (!new ColumnChecker(metadata, true, false, false, false) // 创建列检查器，检查列值是否非空且为键列
          .check(scan.getPartitionKey().getColumns().get(0))) { // 检查分区键第一列是否符合要求
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_INDEX_KEY_NOT_PROPERLY_SPECIFIED.buildMessage( // 构建索引键未正确指定的错误消息
                scan)); // 使用Scan操作作为上下文
      }

      // The following checks are not needed when we use ScanWithIndex. But we need to keep them for // 以下检查在使用ScanWithIndex时不需要，但为了向后兼容需要保留
      // backward compatibility. We will remove them in release 5.0.0. // 将在5.0.0版本中移除这些检查
      if (scan.getStartClusteringKey().isPresent() || scan.getEndClusteringKey().isPresent()) { // 如果Scan操作指定了起始或结束聚类键
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_CLUSTERING_KEY_SPECIFIED.buildMessage(scan)); // 构建索引查询中指定了聚类键的错误消息
      }

      if (!scan.getOrderings().isEmpty()) { // 如果Scan操作指定了排序
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INDEX_ORDERING_SPECIFIED.buildMessage(scan)); // 构建索引查询中指定了排序的错误消息
      }
      return; // 如果是二级索引查询，直接返回，不再检查主键和聚类键
    }

    checkPartitionKey(scan, metadata); // 检查Scan操作的分区键是否有效

    checkClusteringKeys(scan, metadata); // 检查Scan操作的聚类键边界是否有效

    if (scan.getLimit() < 0) { // 检查Scan操作的limit值是否为负数
      throw new IllegalArgumentException(CoreError.OPERATION_CHECK_ERROR_LIMIT.buildMessage(scan)); // 抛出非法参数异常，构建limit无效的错误消息
    }

    checkOrderings(scan, metadata); // 检查Scan操作的排序是否有效
  }

  private void check(ScanAll scanAll) throws ExecutionException { // 检查ScanAll操作（跨分区扫描）的有效性
    if (!config.isCrossPartitionScanEnabled()) { // 检查是否启用了跨分区扫描功能
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OPERATION_CHECK_ERROR_CROSS_PARTITION_SCAN.buildMessage(scanAll)); // 构建跨分区扫描未启用的错误消息
    }

    TableMetadata metadata = getTableMetadata(scanAll); // 获取ScanAll操作对应表的元数据

    checkProjections(scanAll, metadata); // 检查ScanAll操作中的投影列是否存在于表中

    if (scanAll.getLimit() < 0) { // 检查ScanAll操作的limit值是否为负数
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OPERATION_CHECK_ERROR_LIMIT.buildMessage(scanAll)); // 构建limit无效的错误消息
    }

    if (!config.isCrossPartitionScanOrderingEnabled() && !scanAll.getOrderings().isEmpty()) { // 如果未启用跨分区扫描排序但指定了排序
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OPERATION_CHECK_ERROR_CROSS_PARTITION_SCAN_ORDERING.buildMessage(scanAll)); // 构建跨分区扫描排序未启用的错误消息
    }
    checkOrderingsForScanAll(scanAll, metadata); // 检查ScanAll操作的排序列是否存在

    if (!config.isCrossPartitionScanFilteringEnabled() && !scanAll.getConjunctions().isEmpty()) { // 如果未启用跨分区扫描过滤但指定了条件
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OPERATION_CHECK_ERROR_CROSS_PARTITION_SCAN_FILTERING.buildMessage(scanAll)); // 构建跨分区扫描过滤未启用的错误消息
    }
    checkConjunctions(scanAll, metadata); // 检查ScanAll操作中的条件表达式是否有效
  }

  private void checkProjections(Selection selection, TableMetadata metadata) { // 检查选择操作（Get、Scan、ScanAll）中的投影列是否有效
    for (String projection : selection.getProjections()) { // 遍历所有投影列名
      if (!metadata.getColumnNames().contains(projection)) { // 检查投影列是否存在于表的列定义中
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_PROJECTION.buildMessage(projection, selection)); // 构建投影列不存在的错误消息
      }
    }
  }

  private void checkClusteringKeys(Scan scan, TableMetadata metadata) { // 检查Scan操作的聚类键边界是否有效
    scan.getStartClusteringKey() // 获取起始聚类键
        .ifPresent(startClusteringKey -> checkStartClusteringKey(scan, metadata)); // 如果存在起始聚类键，则检查其有效性

    scan.getEndClusteringKey().ifPresent(endClusteringKey -> checkEndClusteringKey(scan, metadata)); // 如果存在结束聚类键，则检查其有效性

    if (scan.getStartClusteringKey().isPresent() && scan.getEndClusteringKey().isPresent()) { // 如果同时指定了起始和结束聚类键
      Key startClusteringKey = scan.getStartClusteringKey().get(); // 获取起始聚类键对象
      Key endClusteringKey = scan.getEndClusteringKey().get(); // 获取结束聚类键对象
      Supplier<String> message = // 创建错误消息的延迟生成器
          () -> CoreError.OPERATION_CHECK_ERROR_CLUSTERING_KEY_BOUNDARY.buildMessage(scan); // 构建聚类键边界无效的错误消息

      if (startClusteringKey.size() != endClusteringKey.size()) { // 检查起始和结束聚类键的列数是否相同
        throw new IllegalArgumentException(message.get()); // 抛出非法参数异常
      }

      for (int i = 0; i < startClusteringKey.size() - 1; i++) { // 遍历除最后一列外的所有聚类键列
        Column<?> startValue = startClusteringKey.getColumns().get(i); // 获取起始聚类键的第i列
        Column<?> endValue = endClusteringKey.getColumns().get(i); // 获取结束聚类键的第i列
        if (!startValue.equals(endValue)) { // 检查起始和结束聚类键的前n-1列是否相等（只有最后一列可以不同以形成范围）
          throw new IllegalArgumentException(message.get()); // 抛出非法参数异常
        }
      }
    }
  }

  private void checkStartClusteringKey(Scan scan, TableMetadata metadata) { // 检查Scan操作的起始聚类键是否有效
    scan.getStartClusteringKey() // 获取起始聚类键
        .ifPresent( // 如果存在起始聚类键
            ckey -> { // 对聚类键进行检查
              if (!checkKey(ckey, metadata.getClusteringKeyNames(), true, metadata)) { // 检查聚类键是否有效（允许部分键）
                throw new IllegalArgumentException( // 抛出非法参数异常
                    CoreError.OPERATION_CHECK_ERROR_START_CLUSTERING_KEY.buildMessage(scan)); // 构建起始聚类键无效的错误消息
              }
            });
  }

  private void checkEndClusteringKey(Scan scan, TableMetadata metadata) { // 检查Scan操作的结束聚类键是否有效
    scan.getEndClusteringKey() // 获取结束聚类键
        .ifPresent( // 如果存在结束聚类键
            ckey -> { // 对聚类键进行检查
              if (!checkKey(ckey, metadata.getClusteringKeyNames(), true, metadata)) { // 检查聚类键是否有效（允许部分键）
                throw new IllegalArgumentException( // 抛出非法参数异常
                    CoreError.OPERATION_CHECK_ERROR_END_CLUSTERING_KEY.buildMessage(scan)); // 构建结束聚类键无效的错误消息
              }
            });
  }

  private void checkOrderings(Scan scan, TableMetadata metadata) { // 检查Scan操作的排序是否有效
    List<Scan.Ordering> orderings = scan.getOrderings(); // 获取排序规则列表
    if (orderings.isEmpty()) { // 如果没有指定排序
      return; // 直接返回，无需检查
    }

    Supplier<String> message = // 创建错误消息的延迟生成器
        () -> CoreError.OPERATION_CHECK_ERROR_ORDERING_NOT_PROPERLY_SPECIFIED.buildMessage(scan); // 构建排序未正确指定的错误消息

    if (orderings.size() > metadata.getClusteringKeyNames().size()) { // 检查排序列数是否超过聚类键列数
      throw new IllegalArgumentException(message.get()); // 抛出非法参数异常
    }

    Boolean reverse = null; // 用于记录排序方向是否反转（null表示未确定）
    Iterator<String> iterator = metadata.getClusteringKeyNames().iterator(); // 获取聚类键名称的迭代器
    for (Scan.Ordering ordering : orderings) { // 遍历所有排序规则
      String clusteringKeyName = iterator.next(); // 获取下一个聚类键名称
      if (!ordering.getColumnName().equals(clusteringKeyName)) { // 检查排序列名是否与聚类键名称按顺序匹配
        throw new IllegalArgumentException(message.get()); // 抛出非法参数异常
      }

      boolean rightOrder = // 检查排序方向是否与聚类键的默认排序方向相反
          ordering.getOrder() != metadata.getClusteringOrder(ordering.getColumnName()); // 比较排序方向
      if (reverse == null) { // 如果这是第一个排序规则
        reverse = rightOrder; // 记录排序方向
      } else { // 如果不是第一个排序规则
        if (reverse != rightOrder) { // 检查排序方向是否一致
          throw new IllegalArgumentException(message.get()); // 抛出非法参数异常，排序方向必须一致
        }
      }
    }
  }

  protected void checkOrderingsForScanAll(ScanAll scanAll, TableMetadata metadata) { // 检查ScanAll操作的排序列是否存在
    for (Scan.Ordering ordering : scanAll.getOrderings()) { // 遍历所有排序规则
      if (!metadata.getColumnNames().contains(ordering.getColumnName())) { // 检查排序列是否存在于表的列定义中
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_ORDERING_COLUMN_NOT_FOUND.buildMessage( // 构建排序列不存在的错误消息
                ordering, scanAll)); // 使用排序规则和ScanAll操作作为上下文
      }
    }
  }

  protected void checkConjunctions(Selection selection, TableMetadata metadata) { // 检查选择操作中的条件表达式是否有效
    for (Conjunction conjunction : selection.getConjunctions()) { // 遍历所有合取条件（AND连接的条件组）
      for (ConditionalExpression condition : conjunction.getConditions()) { // 遍历合取条件中的每个条件表达式
        boolean isValid; // 用于标记条件是否有效
        if (condition.getOperator() == Operator.IS_NULL // 如果操作符是IS_NULL
            || condition.getOperator() == Operator.IS_NOT_NULL) { // 或操作符是IS_NOT_NULL
          // the value must be null if the operator is 'is null' or `is not null` // 如果操作符是is null或is not null，值必须为null
          isValid = // 检查列是否有效（允许null值）
              new ColumnChecker(metadata, false, true, false, false).check(condition.getColumn()); // 创建允许null的列检查器并检查
        } else { // 对于其他操作符
          // Otherwise, the value must not be null // 否则，值不能为null
          isValid = // 检查列是否有效（不允许null值）
              new ColumnChecker(metadata, true, false, false, false).check(condition.getColumn()); // 创建不允许null的列检查器并检查
        }
        if (!isValid) { // 如果条件无效
          throw new IllegalArgumentException( // 抛出非法参数异常
              CoreError.OPERATION_CHECK_ERROR_CONDITION.buildMessage(selection)); // 构建条件无效的错误消息
        }
      }
    }
  }

  public void check(Put put) throws ExecutionException { // 检查Put操作的有效性
    TableMetadata metadata = getTableMetadata(put); // 获取Put操作对应表的元数据
    checkPrimaryKey(put, metadata); // 检查Put操作的主键是否有效
    checkColumnsInPut(put, metadata); // 检查Put操作中的列是否有效
    checkCondition(put, metadata); // 检查Put操作的条件是否有效
  }

  public void check(Delete delete) throws ExecutionException { // 检查Delete操作的有效性
    TableMetadata metadata = getTableMetadata(delete); // 获取Delete操作对应表的元数据
    checkPrimaryKey(delete, metadata); // 检查Delete操作的主键是否有效
    checkCondition(delete, metadata); // 检查Delete操作的条件是否有效
  }

  protected TableMetadata getTableMetadata(Operation operation) throws ExecutionException { // 获取操作对应表的元数据
    TableMetadata metadata = tableMetadataManager.getTableMetadata(operation); // 从表元数据管理器获取元数据
    if (metadata == null) { // 如果元数据为null（表不存在）
      assert operation.forFullTableName().isPresent(); // 断言操作包含完整的表名
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.TABLE_NOT_FOUND.buildMessage(operation.forFullTableName().get())); // 构建表不存在的错误消息
    }
    return metadata; // 返回表元数据
  }

  private void checkColumnsInPut(Put put, TableMetadata metadata) { // 检查Put操作中的列是否有效
    for (Column<?> column : put.getColumns().values()) { // 遍历Put操作中的所有列
      if (!new ColumnChecker(metadata, false, false, false, true).check(column)) { // 检查列是否有效（允许null，可以为非键列）
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_INVALID_COLUMN.buildMessage(column, put)); // 构建列无效的错误消息
      }
    }
  }

  private void checkCondition(Mutation mutation, TableMetadata metadata) { // 检查变更操作（Put、Delete）的条件是否有效
    boolean isPut = mutation instanceof Put; // 判断是否为Put操作
    mutation // 对变更操作的条件进行检查
        .getCondition() // 获取条件
        .ifPresent( // 如果存在条件
            c -> { // 对条件进行检查
              if (!new ConditionChecker(metadata).check(mutation.getCondition().get(), isPut)) { // 使用条件检查器检查条件是否有效
                throw new IllegalArgumentException( // 抛出非法参数异常
                    CoreError.OPERATION_CHECK_ERROR_CONDITION.buildMessage(mutation)); // 构建条件无效的错误消息
              }
            });
  }

  public void check(List<? extends Mutation> mutations) throws ExecutionException { // 检查批量变更操作的有效性，验证原子性单元约束
    if (mutations.isEmpty()) { // 检查变更列表是否为空
      throw new IllegalArgumentException(CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 抛出非法参数异常，构建空变更列表的错误消息
    }

    Mutation first = mutations.get(0); // 获取第一个变更操作
    assert first.forNamespace().isPresent(); // 断言第一个变更操作包含命名空间
    StorageInfo storageInfoForFirst = // 获取第一个变更操作对应命名空间的存储信息
        storageInfoProvider.getStorageInfo(first.forNamespace().get()); // 从存储信息提供者获取存储信息

    for (Mutation mutation : mutations) { // 遍历所有变更操作
      // Check if each mutation is Put or Delete // 检查每个变更操作是否为Put或Delete
      checkMutationType(mutation); // 验证变更操作类型

      // Check if the mutations are within the atomicity unit of the storage // 检查变更操作是否在存储的原子性单元范围内
      if (isOutOfAtomicityUnit(first, storageInfoForFirst, mutation)) { // 如果超出了原子性单元范围
        throw new IllegalArgumentException( // 抛出非法参数异常
            getErrorMessageForOutOfAtomicityUnit(storageInfoForFirst, mutations)); // 构建超出原子性单元的错误消息
      }
    }

    for (Mutation mutation : mutations) { // 再次遍历所有变更操作，进行详细检查
      if (mutation instanceof Put) { // 如果是Put操作
        check((Put) mutation); // 调用Put操作的检查方法
      } else { // 否则
        assert mutation instanceof Delete; // 断言是Delete操作
        check((Delete) mutation); // 调用Delete操作的检查方法
      }
    }
  }

  private boolean isOutOfAtomicityUnit( // 检查两个变更操作是否超出原子性单元范围
      Mutation mutation1, StorageInfo storageInfo1, Mutation mutation2) throws ExecutionException { // 参数：第一个变更、第一个存储信息、第二个变更
    assert mutation1.forNamespace().isPresent() // 断言第一个变更包含命名空间
        && mutation1.forTable().isPresent() // 断言第一个变更包含表名
        && mutation2.forNamespace().isPresent() // 断言第二个变更包含命名空间
        && mutation2.forTable().isPresent(); // 断言第二个变更包含表名

    switch (storageInfo1.getMutationAtomicityUnit()) { // 根据第一个变更的原子性单元类型进行判断
      case RECORD: // 如果原子性单元是记录级别
        if (!mutation1.getClusteringKey().equals(mutation2.getClusteringKey())) { // 检查聚类键是否相同
          return true; // 聚类键不同，超出原子性单元范围
        }
        // Fall through // 继续检查分区键（记录级别需要聚类键和分区键都相同）
      case PARTITION: // 如果原子性单元是分区级别
        if (!mutation1.getPartitionKey().equals(mutation2.getPartitionKey())) { // 检查分区键是否相同
          return true; // 分区键不同，超出原子性单元范围
        }
        // Fall through // 继续检查表名（分区级别需要分区键和表名都相同）
      case TABLE: // 如果原子性单元是表级别
        if (!mutation1.forTable().equals(mutation2.forTable())) { // 检查表名是否相同
          return true; // 表名不同，超出原子性单元范围
        }
        // Fall through // 继续检查命名空间（表级别需要表名和命名空间都相同）
      case NAMESPACE: // 如果原子性单元是命名空间级别
        if (!mutation1.forNamespace().equals(mutation2.forNamespace())) { // 检查命名空间是否相同
          return true; // 命名空间不同，超出原子性单元范围
        }
        break; // 命名空间级别检查通过，跳出switch
      case STORAGE: // 如果原子性单元是存储级别
        StorageInfo storageInfo2 = // 获取第二个变更对应命名空间的存储信息
            storageInfoProvider.getStorageInfo(mutation2.forNamespace().get()); // 从存储信息提供者获取
        if (!storageInfo1.getStorageName().equals(storageInfo2.getStorageName())) { // 检查存储名称是否相同
          return true; // 存储名称不同，超出原子性单元范围
        }
        break; // 存储级别检查通过，跳出switch
      default: // 未知的原子性单元类型
        throw new AssertionError( // 抛出断言错误
            "Unknown mutation atomicity unit: " + storageInfo1.getMutationAtomicityUnit()); // 构建未知原子性单元的错误消息
    }

    return false; // 在原子性单元范围内，返回false
  }

  private String getErrorMessageForOutOfAtomicityUnit( // 根据原子性单元类型生成超出范围的错误消息
      StorageInfo storageInfo, List<? extends Mutation> mutations) { // 参数：存储信息、变更列表
    switch (storageInfo.getMutationAtomicityUnit()) { // 根据原子性单元类型生成不同的错误消息
      case RECORD: // 记录级别
        return CoreError.OPERATION_CHECK_ERROR_MULTI_RECORD_MUTATION.buildMessage( // 构建多记录变更的错误消息
            storageInfo.getStorageName(), mutations); // 使用存储名称和变更列表作为上下文
      case PARTITION: // 分区级别
        return CoreError.OPERATION_CHECK_ERROR_MULTI_PARTITION_MUTATION.buildMessage( // 构建多分区变更的错误消息
            storageInfo.getStorageName(), mutations); // 使用存储名称和变更列表作为上下文
      case TABLE: // 表级别
        return CoreError.OPERATION_CHECK_ERROR_MULTI_TABLE_MUTATION.buildMessage( // 构建多表变更的错误消息
            storageInfo.getStorageName(), mutations); // 使用存储名称和变更列表作为上下文
      case NAMESPACE: // 命名空间级别
        return CoreError.OPERATION_CHECK_ERROR_MULTI_NAMESPACE_MUTATION.buildMessage( // 构建多命名空间变更的错误消息
            storageInfo.getStorageName(), mutations); // 使用存储名称和变更列表作为上下文
      case STORAGE: // 存储级别
        return CoreError.OPERATION_CHECK_ERROR_MULTI_STORAGE_MUTATION.buildMessage(mutations); // 构建多存储变更的错误消息
      default: // 未知的原子性单元类型
        throw new AssertionError( // 抛出断言错误
            "Unknown mutation atomicity unit: " + storageInfo.getMutationAtomicityUnit()); // 构建未知原子性单元的错误消息
    }
  }

  private void checkMutationType(Mutation mutation) { // 检查变更操作的类型是否有效
    if (!(mutation instanceof Put) && !(mutation instanceof Delete)) { // 检查是否为Put或Delete操作
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OPERATION_CHECK_ERROR_UNSUPPORTED_MUTATION_TYPE.buildMessage(mutation)); // 构建不支持的变更类型的错误消息
    }
  }

  private void checkPrimaryKey(Operation operation, TableMetadata metadata) { // 检查操作的主键（分区键和聚类键）是否有效
    checkPartitionKey(operation, metadata); // 检查分区键
    checkClusteringKey(operation, metadata); // 检查聚类键
  }

  private void checkPartitionKey(Operation operation, TableMetadata metadata) { // 检查操作的分区键是否有效
    if (!checkKey(operation.getPartitionKey(), metadata.getPartitionKeyNames(), false, metadata)) { // 检查分区键（不允许部分键）
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.OPERATION_CHECK_ERROR_PARTITION_KEY.buildMessage(operation)); // 构建分区键无效的错误消息
    }
  }

  private void checkClusteringKey(Operation operation, TableMetadata metadata) { // 检查操作的聚类键是否有效
    Supplier<String> message = // 创建错误消息的延迟生成器
        () -> CoreError.OPERATION_CHECK_ERROR_CLUSTERING_KEY.buildMessage(operation); // 构建聚类键无效的错误消息

    if (!metadata.getClusteringKeyNames().isEmpty() && !operation.getClusteringKey().isPresent()) { // 如果表有聚类键但操作未指定聚类键
      throw new IllegalArgumentException(message.get()); // 抛出非法参数异常
    }

    operation // 对操作的聚类键进行检查
        .getClusteringKey() // 获取聚类键
        .ifPresent( // 如果存在聚类键
            ckey -> { // 对聚类键进行检查
              if (!checkKey(ckey, metadata.getClusteringKeyNames(), false, metadata)) { // 检查聚类键（不允许部分键）
                throw new IllegalArgumentException(message.get()); // 抛出非法参数异常
              }
            });
  }

  private boolean checkKey( // 检查键（分区键或聚类键）是否有效
      Key key, LinkedHashSet<String> keyNames, boolean allowPartial, TableMetadata metadata) { // 参数：键对象、键名称集合、是否允许部分键、表元数据
    if (!allowPartial) { // 如果不允许部分键
      if (key.size() != keyNames.size()) { // 检查键的列数是否与键名称数量相同
        return false; // 列数不匹配，返回false
      }
    } else { // 如果允许部分键
      if (key.size() > keyNames.size()) { // 检查键的列数是否超过键名称数量
        return false; // 列数超过，返回false
      }
    }

    if (key.size() == 0) { // 检查键是否为空
      return false; // 键为空，返回false
    }

    Iterator<String> iterator = keyNames.iterator(); // 获取键名称的迭代器
    for (Column<?> column : key.getColumns()) { // 遍历键中的所有列
      if (column == null) { // 检查列是否为null
        return false; // 列为null，返回false
      }
      String keyName = iterator.next(); // 获取下一个键名称

      if (!keyName.equals(column.getName())) { // 检查列名是否与键名称匹配
        return false; // 列名不匹配，返回false
      }

      if (!new ColumnChecker(metadata, true, false, true, false).check(column)) { // 使用列检查器检查列是否有效（非空、为键列）
        return false; // 列无效，返回false
      }
    }

    return true; // 所有检查通过，返回true
  }
}
