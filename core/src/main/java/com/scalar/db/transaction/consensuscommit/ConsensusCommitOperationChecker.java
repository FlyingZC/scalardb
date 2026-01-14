package com.scalar.db.transaction.consensuscommit;

import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.*;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.DeleteIfExists;
import com.scalar.db.api.Get;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.MutationCondition;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.PutIfExists;
import com.scalar.db.api.PutIfNotExists;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanAll;
import com.scalar.db.api.Selection;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.VirtualTableInfoManager;
import com.scalar.db.common.checker.ConditionChecker;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.util.ScalarDbUtils;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class ConsensusCommitOperationChecker { // 共识提交操作检查器，用于验证基于共识提交协议的事务操作（Get/Scan/Put/Delete）的合法性，确保操作不违反事务元数据约束和隔离级别要求，线程安全设计支持并发操作验证

  private final TransactionTableMetadataManager transactionTableMetadataManager; // 事务表元数据管理器，负责获取和管理包含事务元数据列信息的表元数据，用于验证操作是否涉及事务元数据列
  private final VirtualTableInfoManager virtualTableInfoManager; // 虚拟表信息管理器，用于判断操作目标是否为虚拟表，确保虚拟表操作的一致性读取保证
  private final StorageInfoProvider storageInfoProvider; // 存储信息提供者，用于获取底层存储系统的信息，验证存储是否支持虚拟表的一致性读取
  private final boolean isIncludeMetadataEnabled; // 是否启用包含元数据列的标志，为true时允许操作直接访问事务元数据列，为false时禁止操作涉及事务元数据列

  public ConsensusCommitOperationChecker( // 构造函数，初始化共识提交操作检查器，注入必要的依赖组件和配置参数
      TransactionTableMetadataManager transactionTableMetadataManager, // 事务表元数据管理器，用于获取表的事务元数据信息
      VirtualTableInfoManager virtualTableInfoManager, // 虚拟表信息管理器，用于判断操作目标是否为虚拟表
      StorageInfoProvider storageInfoProvider, // 存储信息提供者，用于获取存储系统信息
      boolean isIncludeMetadataEnabled) { // 是否启用包含元数据列的配置标志
    this.transactionTableMetadataManager = transactionTableMetadataManager; // 保存事务表元数据管理器引用
    this.virtualTableInfoManager = virtualTableInfoManager; // 保存虚拟表信息管理器引用
    this.storageInfoProvider = storageInfoProvider; // 保存存储信息提供者引用
    this.isIncludeMetadataEnabled = isIncludeMetadataEnabled; // 保存是否启用包含元数据列的配置
  }

  /**
   * Checks the get validity
   *
   * @param get a get operation
   * @param context a transaction context
   * @throws ExecutionException when retrieving the table metadata fails
   * @throws IllegalArgumentException when the get is invalid
   */
  public void check(Get get, TransactionContext context) throws ExecutionException { // 检查Get操作的合法性，验证投影列、条件表达式是否涉及事务元数据列，以及在SERIALIZABLE隔离级别下是否使用了不允许的二级索引
    throwIfOperationForVirtualTableButNotConsistentVirtualTableReadStorage(get); // 检查虚拟表操作是否在支持一致性读取的存储上执行

    TransactionTableMetadata metadata = // 获取操作目标表的事务表元数据，包含事务元数据列信息
        getTransactionTableMetadata(transactionTableMetadataManager, get); // 通过事务表元数据管理器获取元数据

    // Skip checks if including metadata columns is enabled
    if (!isIncludeMetadataEnabled) { // 如果未启用包含元数据列，则需要进行严格的元数据列访问检查
      // Check projections
      for (String column : get.getProjections()) { // 遍历Get操作的所有投影列
        if (metadata.getTransactionMetaColumnNames().contains(column)) { // 检查投影列是否为事务元数据列
          throw new IllegalArgumentException( // 抛出非法参数异常，禁止在投影中指定事务元数据列
              CoreError
                  .CONSENSUS_COMMIT_SPECIFYING_TRANSACTION_METADATA_COLUMNS_IN_PROJECTION_NOT_ALLOWED
                  .buildMessage(get.forFullTableName().get(), column)); // 构建错误消息，包含表名和违规列名
        }
      }

      // Check conditions
      for (Selection.Conjunction conjunction : get.getConjunctions()) { // 遍历Get操作的所有条件 conjunction
        for (ConditionalExpression condition : conjunction.getConditions()) { // 遍历每个 conjunction 中的所有条件表达式
          String column = condition.getColumn().getName(); // 获取条件表达式中的列名
          if (metadata.getTransactionMetaColumnNames().contains(column)) { // 检查条件列是否为事务元数据列
            throw new IllegalArgumentException( // 抛出非法参数异常，禁止条件表达式针对事务元数据列
                CoreError
                    .CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_TO_TARGET_TRANSACTION_METADATA_COLUMNS
                    .buildMessage(get.forFullTableName().get(), column)); // 构建错误消息，包含表名和违规列名
          }
        }
      }
    }

    // Additional checks for SERIALIZABLE isolation level
    if (context.isolation == Isolation.SERIALIZABLE) { // 如果事务隔离级别为SERIALIZABLE，需要进行额外的隔离级别检查
      // Don't allow index gets
      TableMetadata tableMetadata = metadata.getTableMetadata(); // 获取基础表元数据
      if (ScalarDbUtils.isSecondaryIndexSpecified(get, tableMetadata)) { // 检查Get操作是否使用了二级索引
        // If the index column is part of the primary key, it's allowed
        String indexKeyColumnName = get.getPartitionKey().getColumns().get(0).getName(); // 获取分区键的第一列作为索引键列名
        if (!tableMetadata.getPartitionKeyNames().contains(indexKeyColumnName) // 如果索引键列不是分区键的一部分
            && !tableMetadata.getClusteringKeyNames().contains(indexKeyColumnName)) { // 且索引键列不是聚类键的一部分
          throw new IllegalArgumentException( // 抛出非法参数异常，禁止在SERIALIZABLE隔离级别下使用非主键二级索引进行Get操作
              CoreError.CONSENSUS_COMMIT_INDEX_GET_NOT_ALLOWED_IN_SERIALIZABLE.buildMessage()); // 构建错误消息
        }
      }
    }
  }

  /**
   * Checks the scan validity
   *
   * @param scan a scan operation
   * @param context a transaction context
   * @throws ExecutionException when retrieving the table metadata fails
   * @throws IllegalArgumentException when the scan is invalid
   */
  public void check(Scan scan, TransactionContext context) throws ExecutionException { // 检查Scan操作的合法性，验证投影列、条件表达式、排序是否涉及事务元数据列，以及在SERIALIZABLE隔离级别下是否使用了不允许的二级索引和跨分区扫描条件
    throwIfOperationForVirtualTableButNotConsistentVirtualTableReadStorage(scan); // 检查虚拟表操作是否在支持一致性读取的存储上执行

    TransactionTableMetadata metadata = // 获取操作目标表的事务表元数据，包含事务元数据列信息
        getTransactionTableMetadata(transactionTableMetadataManager, scan); // 通过事务表元数据管理器获取元数据

    // Skip checks if including metadata columns is enabled
    if (!isIncludeMetadataEnabled) { // 如果未启用包含元数据列，则需要进行严格的元数据列访问检查
      // Check projections
      for (String column : scan.getProjections()) { // 遍历Scan操作的所有投影列
        if (metadata.getTransactionMetaColumnNames().contains(column)) { // 检查投影列是否为事务元数据列
          throw new IllegalArgumentException( // 抛出非法参数异常，禁止在投影中指定事务元数据列
              CoreError
                  .CONSENSUS_COMMIT_SPECIFYING_TRANSACTION_METADATA_COLUMNS_IN_PROJECTION_NOT_ALLOWED
                  .buildMessage(scan.forFullTableName().get(), column)); // 构建错误消息，包含表名和违规列名
        }
      }

      // Check conditions
      for (Selection.Conjunction conjunction : scan.getConjunctions()) { // 遍历Scan操作的所有条件 conjunction
        for (ConditionalExpression condition : conjunction.getConditions()) { // 遍历每个 conjunction 中的所有条件表达式
          String column = condition.getColumn().getName(); // 获取条件表达式中的列名
          if (metadata.getTransactionMetaColumnNames().contains(column)) { // 检查条件列是否为事务元数据列
            throw new IllegalArgumentException( // 抛出非法参数异常，禁止条件表达式针对事务元数据列
                CoreError
                    .CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_TO_TARGET_TRANSACTION_METADATA_COLUMNS
                    .buildMessage(scan.forFullTableName().get(), column)); // 构建错误消息，包含表名和违规列名
          }
        }
      }

      // Check orderings
      for (Scan.Ordering ordering : scan.getOrderings()) { // 遍历Scan操作的所有排序规则
        String column = ordering.getColumnName(); // 获取排序列名
        if (metadata.getTransactionMetaColumnNames().contains(column)) { // 检查排序列是否为事务元数据列
          throw new IllegalArgumentException( // 抛出非法参数异常，禁止在排序中使用事务元数据列
              CoreError
                  .CONSENSUS_COMMIT_SPECIFYING_TRANSACTION_METADATA_COLUMNS_IN_ORDERING_NOT_ALLOWED
                  .buildMessage(scan.forFullTableName().get(), column)); // 构建错误消息，包含表名和违规列名
        }
      }
    }

    // Additional checks for SERIALIZABLE isolation level
    if (context.isolation == Isolation.SERIALIZABLE) { // 如果事务隔离级别为SERIALIZABLE，需要进行额外的隔离级别检查
      // Don't allow index scans
      TableMetadata tableMetadata = metadata.getTableMetadata(); // 获取基础表元数据
      if (ScalarDbUtils.isSecondaryIndexSpecified(scan, tableMetadata)) { // 检查Scan操作是否使用了二级索引
        // If the index column is part of the primary key, it's allowed
        String indexKeyColumnName = scan.getPartitionKey().getColumns().get(0).getName(); // 获取分区键的第一列作为索引键列名
        if (!tableMetadata.getPartitionKeyNames().contains(indexKeyColumnName) // 如果索引键列不是分区键的一部分
            && !tableMetadata.getClusteringKeyNames().contains(indexKeyColumnName)) { // 且索引键列不是聚类键的一部分
          throw new IllegalArgumentException( // 抛出非法参数异常，禁止在SERIALIZABLE隔离级别下使用非主键二级索引进行Scan操作
              CoreError.CONSENSUS_COMMIT_INDEX_SCAN_NOT_ALLOWED_IN_SERIALIZABLE.buildMessage()); // 构建错误消息
        }
      }

      // If the scan is a cross-partition scan (ScanAll), don't allow conditions on indexed columns
      if (scan instanceof ScanAll) { // 如果Scan操作是跨分区扫描（ScanAll类型）
        for (Selection.Conjunction conjunction : scan.getConjunctions()) { // 遍历Scan操作的所有条件 conjunction
          for (ConditionalExpression condition : conjunction.getConditions()) { // 遍历每个 conjunction 中的所有条件表达式
            String column = condition.getColumn().getName(); // 获取条件表达式中的列名
            // If the column is an indexed column but is part of the primary key, it's allowed
            if (metadata.getSecondaryIndexNames().contains(column) // 如果条件列是二级索引列
                && !tableMetadata.getPartitionKeyNames().contains(column) // 且不是分区键
                && !tableMetadata.getClusteringKeyNames().contains(column)) { // 且不是聚类键
              throw new IllegalArgumentException( // 抛出非法参数异常，禁止在SERIALIZABLE隔离级别下的跨分区扫描中使用二级索引列作为条件
                  CoreError
                      .CONSENSUS_COMMIT_CONDITION_ON_INDEXED_COLUMNS_NOT_ALLOWED_IN_CROSS_PARTITION_SCAN_IN_SERIALIZABLE
                      .buildMessage()); // 构建错误消息
            }
          }
        }
      }
    }
  }

  /**
   * Checks the mutation validity
   *
   * @param mutation a mutation operation
   * @throws ExecutionException when retrieving the table metadata fails
   * @throws IllegalArgumentException when the mutation is invalid
   */
  public void check(Mutation mutation) throws ExecutionException { // 检查Mutation操作（Put或Delete）的合法性，验证操作是否修改了事务元数据列，以及条件表达式是否针对事务元数据列
    throwIfOperationForVirtualTableButNotConsistentVirtualTableReadStorage(mutation); // 检查虚拟表操作是否在支持一致性读取的存储上执行

    if (mutation instanceof Put) { // 如果Mutation是Put操作
      check((Put) mutation); // 调用Put操作的专门检查方法
    } else { // 否则
      assert mutation instanceof Delete; // 断言Mutation是Delete操作
      check((Delete) mutation); // 调用Delete操作的专门检查方法
    }
  }

  private void check(Put put) throws ExecutionException { // 检查Put操作的合法性，验证Put操作是否修改了事务元数据列，以及条件表达式是否合法且不针对事务元数据列
    TransactionTableMetadata metadata = // 获取操作目标表的事务表元数据，包含事务元数据列信息
        getTransactionTableMetadata(transactionTableMetadataManager, put); // 通过事务表元数据管理器获取元数据
    for (String column : put.getContainedColumnNames()) { // 遍历Put操作包含的所有列名
      if (metadata.getTransactionMetaColumnNames().contains(column)) { // 检查列是否为事务元数据列
        throw new IllegalArgumentException( // 抛出非法参数异常，禁止修改事务元数据列
            CoreError.CONSENSUS_COMMIT_MUTATING_TRANSACTION_METADATA_COLUMNS_NOT_ALLOWED
                .buildMessage(put.forFullTableName().get(), column)); // 构建错误消息，包含表名和违规列名
      }
    }

    if (!put.getCondition().isPresent()) { // 如果Put操作没有条件
      return; // 直接返回，无需进一步检查
    }
    MutationCondition condition = put.getCondition().get(); // 获取Put操作的条件

    if (!(condition instanceof PutIf // 如果条件不是PutIf类型
        || condition instanceof PutIfNotExists // 且不是PutIfNotExists类型
        || condition instanceof PutIfExists)) { // 且不是PutIfExists类型
      throw new IllegalArgumentException( // 抛出非法参数异常，Put操作只允许使用PutIf、PutIfNotExists或PutIfExists条件
          CoreError.CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_ON_PUT.buildMessage(
              condition.getClass().getSimpleName())); // 构建错误消息，包含实际的条件类型
    }
    checkConditionIsNotTargetingMetadataColumns(put, condition, metadata); // 检查条件表达式是否针对事务元数据列
    ConditionChecker conditionChecker = createConditionChecker(metadata.getTableMetadata()); // 创建条件检查器
    conditionChecker.check(condition, true); // 执行条件检查，true表示是Put操作
  }

  private void check(Delete delete) throws ExecutionException { // 检查Delete操作的合法性，验证Delete操作的条件表达式是否合法且不针对事务元数据列
    if (!delete.getCondition().isPresent()) { // 如果Delete操作没有条件
      return; // 直接返回，无需进一步检查
    }
    MutationCondition condition = delete.getCondition().get(); // 获取Delete操作的条件

    if (!(condition instanceof DeleteIf || condition instanceof DeleteIfExists)) { // 如果条件不是DeleteIf或DeleteIfExists类型
      throw new IllegalArgumentException( // 抛出非法参数异常，Delete操作只允许使用DeleteIf或DeleteIfExists条件
          CoreError.CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_ON_DELETE.buildMessage(
              condition.getClass().getSimpleName())); // 构建错误消息，包含实际的条件类型
    }
    TransactionTableMetadata transactionMetadata = // 获取操作目标表的事务表元数据，包含事务元数据列信息
        getTransactionTableMetadata(transactionTableMetadataManager, delete); // 通过事务表元数据管理器获取元数据
    checkConditionIsNotTargetingMetadataColumns(delete, condition, transactionMetadata); // 检查条件表达式是否针对事务元数据列
    ConditionChecker conditionChecker = // 创建条件检查器
        createConditionChecker(transactionMetadata.getTableMetadata()); // 使用事务表元数据创建条件检查器
    conditionChecker.check(condition, false); // 执行条件检查，false表示是Delete操作
  }

  private void checkConditionIsNotTargetingMetadataColumns( // 检查条件表达式是否针对事务元数据列的辅助方法
      Mutation mutation, MutationCondition mutationCondition, TransactionTableMetadata metadata) { // 接收Mutation对象、条件和事务表元数据
    for (ConditionalExpression expression : mutationCondition.getExpressions()) { // 遍历条件表达式中的所有表达式
      String column = expression.getColumn().getName(); // 获取表达式中的列名
      if (metadata.getTransactionMetaColumnNames().contains(column)) { // 检查列是否为事务元数据列
        throw new IllegalArgumentException( // 抛出非法参数异常，禁止条件表达式针对事务元数据列
            CoreError.CONSENSUS_COMMIT_CONDITION_NOT_ALLOWED_TO_TARGET_TRANSACTION_METADATA_COLUMNS
                .buildMessage(mutation.forFullTableName().get(), column)); // 构建错误消息，包含表名和违规列名
      }
    }
  }

  @VisibleForTesting
  ConditionChecker createConditionChecker(TableMetadata tableMetadata) { // 创建条件检查器的工厂方法，用于单元测试时的依赖注入
    return new ConditionChecker(tableMetadata); // 返回使用指定表元数据初始化的条件检查器实例
  }

  private void throwIfOperationForVirtualTableButNotConsistentVirtualTableReadStorage( // 检查虚拟表操作是否在支持一致性读取的存储上执行
      Operation operation) throws ExecutionException { // 接收操作对象，可能抛出执行异常
    assert operation.forNamespace().isPresent(); // 断言操作具有命名空间

    VirtualTableInfo virtualTableInfo = virtualTableInfoManager.getVirtualTableInfo(operation); // 获取操作的虚拟表信息
    if (virtualTableInfo == null) { // 如果虚拟表信息为空，说明操作不是针对虚拟表
      return; // 直接返回，无需检查
    }

    StorageInfo storageInfo = storageInfoProvider.getStorageInfo(operation.forNamespace().get()); // 获取操作命名空间的存储信息
    if (!storageInfo.isConsistentVirtualTableReadGuaranteed()) { // 如果存储不支持虚拟表的一致性读取保证
      throw new IllegalArgumentException( // 抛出非法参数异常，禁止在不支持一致性读取的存储上执行虚拟表操作
          CoreError.CONSENSUS_COMMIT_TRANSACTION_METADATA_CONSISTENT_READS_NOT_GUARANTEED_STORAGE
              .buildMessage(storageInfo.getStorageName())); // 构建错误消息，包含存储名称
    }
  }
}
