package com.scalar.db.transaction.consensuscommit; // 声明包名，位于 ScalarDB 共识提交事务模块中

import static com.scalar.db.transaction.consensuscommit.Attribute.ID; // 导入事务ID属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.STATE; // 导入事务状态属性常量
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.createAfterImageColumnsFromBeforeImage; // 导入从before image创建after image列的工具方法
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.getTransactionTableMetadata; // 导入获取事务表元数据的工具方法

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建条件表达式
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作接口
import com.scalar.db.api.DeleteBuilder; // 导入删除操作构建器
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口，用于执行底层存储操作
import com.scalar.db.api.Get; // 导入读取操作接口
import com.scalar.db.api.GetBuilder; // 导入读取操作构建器
import com.scalar.db.api.Mutation; // 导入变更操作接口（包括Put和Delete）
import com.scalar.db.api.Operation; // 导入操作基类接口
import com.scalar.db.api.Put; // 导入插入/更新操作接口
import com.scalar.db.api.PutBuilder; // 导入插入/更新操作构建器
import com.scalar.db.api.Selection; // 导入选择操作接口（Scan和Get）
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.io.Column; // 导入列接口，表示数据列
import com.scalar.db.io.Key; // 导入键接口，表示主键
import com.scalar.db.util.ScalarDbUtils; // 导入 ScalarDB 工具类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入 FindBugs 警告抑制注解
import java.util.HashMap; // 导入HashMap集合类
import java.util.LinkedHashSet; // 导入LinkedHashSet集合类，保持插入顺序
import java.util.Map; // 导入Map接口
import java.util.Objects; // 导入Objects工具类
import java.util.Optional; // 导入Optional容器类
import javax.annotation.Nullable; // 导入可空注解
import javax.annotation.concurrent.NotThreadSafe; // 导入非线程安全注解

@NotThreadSafe // 标记此类为非线程安全，不能在多线程环境下并发使用
public class RollbackMutationComposer extends AbstractMutationComposer { // 回滚变更组合器类，继承自抽象变更组合器，负责构建回滚操作所需的变更集合

  private final DistributedStorage storage; // 分布式存储实例，用于执行读取操作以获取最新记录状态

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制 FindBugs 关于暴露可变内部状态的警告
  public RollbackMutationComposer( // 构造函数，初始化回滚变更组合器
      String id, DistributedStorage storage, TransactionTableMetadataManager tableMetadataManager) { // 参数：事务ID、分布式存储实例、事务表元数据管理器
    super(id, tableMetadataManager); // 调用父类构造函数，初始化事务ID和元数据管理器
    this.storage = storage; // 保存分布式存储实例引用，用于后续读取操作
  }

  /** Rollback in either prepare phase in commit or lazy recovery phase in read. */ // 方法文档注释：在提交的准备阶段或读取的延迟恢复阶段执行回滚
  @Override // 标记为重写父类方法
  public void add(Operation base, @Nullable TransactionResult result) throws ExecutionException { // 添加回滚操作，参数：基础操作、可选的事务结果（延迟恢复时使用），可能抛出存储执行异常
    TransactionResult latest; // 声明变量，用于存储最新的事务结果
    if (result == null || !Objects.equals(result.getId(), id)) { // 如果传入的结果为空，或者结果的事务ID与当前事务ID不匹配
      // For rollback in prepare phase, we need to check the latest status of the record. // 注释：在准备阶段回滚时，需要检查记录的最新状态
      latest = getLatestResult(base, result).orElse(null); // 获取最新的记录状态，如果不存在则返回null
      if (latest == null) { // 如果最新记录不存在
        // The record was not prepared (yet) by this transaction or has already been rollback // 注释：记录尚未被当前事务准备，或者已经被回滚删除
        // deleted. // 注释续
        return; // 直接返回，无需执行回滚操作
      }
      if (!Objects.equals(latest.getId(), id)) { // 如果最新记录的事务ID与当前事务ID不匹配
        // This is the case for the record that was not prepared (yet) by this transaction or has // 注释：这是记录尚未被当前事务准备，或者
        // already been rolled back. We need to use Objects.equals() here since the transaction ID // 注释续：已经被回滚的情况。需要使用Objects.equals()，因为
        // of the latest record can be NULL (and different from this transaction's ID) when the // 注释续：最新记录的事务ID可能为NULL（与当前事务ID不同），当
        // record has already been rolled back to the deemed committed state by another transaction. // 注释续：记录已被另一个事务回滚到已提交状态时
        return; // 直接返回，无需执行回滚操作
      }
    } else { // 如果传入的结果不为空且事务ID匹配
      // For rollback in lazy recovery, we can use the result directly. // 注释：在延迟恢复阶段回滚时，可以直接使用传入的结果
      latest = result; // 直接使用传入的结果作为最新结果
    }

    if (latest.hasBeforeImage()) { // 如果最新结果包含before image（即记录在事务开始前已存在）
      mutations.add(composePut(base, latest)); // 添加Put操作，将记录恢复到before image的状态
    } else { // 如果最新结果不包含before image（即记录在事务开始前不存在）
      // no record to rollback, so it should be deleted // 注释：没有记录需要回滚，因此应该删除该记录
      mutations.add(composeDelete(base, latest)); // 添加Delete操作，删除该记录
    }
  }

  private Put composePut(Operation base, TransactionResult result) throws ExecutionException { // 构建Put操作，将记录恢复到before image状态，参数：基础操作、事务结果，可能抛出存储执行异常
    assert result != null // 断言结果不为null
        && (result.getState().equals(TransactionState.PREPARED) // 断言事务状态为PREPARED（已准备）
            || result.getState().equals(TransactionState.DELETED)); // 或事务状态为DELETED（已删除）

    TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据
        getTransactionTableMetadata(tableMetadataManager, base); // 调用工具方法获取事务表元数据
    LinkedHashSet<String> beforeImageColumnNames = // 获取before image列名的集合
        transactionTableMetadata.getBeforeImageColumnNames(); // 从事务表元数据中获取before image列名
    TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata(); // 获取底层表元数据

    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata); // 从结果中提取分区键
    Optional<Key> clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata); // 从结果中提取可选的聚类键

    PutBuilder.Buildable putBuilder = // 创建Put操作构建器
        Put.newBuilder() // 使用Put构建器模式
            .namespace(base.forNamespace().get()) // 设置命名空间
            .table(base.forTable().get()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .condition( // 设置条件，确保只修改属于当前事务的记录
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(id)) // 条件1：事务ID匹配
                    .and(ConditionBuilder.column(STATE).isEqualToInt(result.getState().get())) // 条件2：事务状态匹配
                    .build()) // 构建条件表达式
            .consistency(Consistency.LINEARIZABLE); // 设置一致性级别为线性一致性
    clusteringKey.ifPresent(putBuilder::clusteringKey); // 如果存在聚类键，则设置到构建器中

    Map<String, Column<?>> columns = new HashMap<>(); // 创建列映射，用于存储恢复后的列值
    createAfterImageColumnsFromBeforeImage(columns, result, beforeImageColumnNames); // 从before image创建after image列，实现记录恢复
    columns.values().forEach(putBuilder::value); // 将所有列值添加到Put操作中

    // Set before image columns to null // 注释：将before image列设置为null，表示回滚完成
    setBeforeImageColumnsToNull(putBuilder, beforeImageColumnNames, tableMetadata); // 调用方法将before image列清空

    return putBuilder.build(); // 构建并返回Put操作
  }

  private Delete composeDelete(Operation base, TransactionResult result) throws ExecutionException { // 构建Delete操作，删除记录，参数：基础操作、事务结果，可能抛出存储执行异常
    assert result != null // 断言结果不为null
        && (result.getState().equals(TransactionState.PREPARED) // 断言事务状态为PREPARED（已准备）
            || result.getState().equals(TransactionState.DELETED)); // 或事务状态为DELETED（已删除）

    TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据
        getTransactionTableMetadata(tableMetadataManager, base); // 调用工具方法获取事务表元数据
    TableMetadata tableMetadata = transactionTableMetadata.getTableMetadata(); // 获取底层表元数据
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata); // 从结果中提取分区键
    Optional<Key> clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata); // 从结果中提取可选的聚类键

    DeleteBuilder.Buildable deleteBuilder = // 创建Delete操作构建器
        Delete.newBuilder() // 使用Delete构建器模式
            .namespace(base.forNamespace().get()) // 设置命名空间
            .table(base.forTable().get()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .condition( // 设置条件，确保只删除属于当前事务的记录
                ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(id)) // 条件1：事务ID匹配
                    .and(ConditionBuilder.column(STATE).isEqualToInt(result.getState().get())) // 条件2：事务状态匹配
                    .build()) // 构建条件表达式
            .consistency(Consistency.LINEARIZABLE); // 设置一致性级别为线性一致性
    clusteringKey.ifPresent(deleteBuilder::clusteringKey); // 如果存在聚类键，则设置到构建器中

    return deleteBuilder.build(); // 构建并返回Delete操作
  }

  private Optional<TransactionResult> getLatestResult( // 获取最新的记录状态，返回Optional包装的事务结果
      Operation operation, @Nullable TransactionResult result) throws ExecutionException { // 参数：操作对象、可选的事务结果，可能抛出存储执行异常
    Key partitionKey; // 声明分区键变量
    @Nullable Key clusteringKey; // 声明可空的聚类键变量
    if (operation instanceof Mutation) { // 如果操作是变更操作（Put或Delete）
      // for usual rollback // 注释：用于常规回滚场景
      partitionKey = operation.getPartitionKey(); // 直接从操作中获取分区键
      clusteringKey = operation.getClusteringKey().orElse(null); // 从操作中获取聚类键，如果不存在则返回null
    } else { // 如果操作不是变更操作
      assert operation instanceof Selection; // 断言操作是选择操作（Get或Scan）
      if (result != null) { // 如果传入的结果不为空
        // for rollback in lazy recovery // 注释：用于延迟恢复场景的回滚
        TransactionTableMetadata metadata = // 获取事务表元数据
            tableMetadataManager.getTransactionTableMetadata(operation); // 从元数据管理器获取事务表元数据
        partitionKey = ScalarDbUtils.getPartitionKey(result, metadata.getTableMetadata()); // 从结果中提取分区键
        clusteringKey = // 从结果中提取聚类键
            ScalarDbUtils.getClusteringKey(result, metadata.getTableMetadata()).orElse(null); // 如果不存在则返回null
      } else { // 如果传入的结果为空
        throw new AssertionError( // 抛出断言错误
            "This path should not be reached since the EXTRA_WRITE strategy is deleted"); // 提示此路径不应被执行，因为EXTRA_WRITE策略已被删除
      }
    }

    GetBuilder.BuildableGetWithPartitionKey getBuilder = // 创建Get操作构建器
        Get.newBuilder() // 使用Get构建器模式
            .namespace(operation.forNamespace().get()) // 设置命名空间
            .table(operation.forTable().get()) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .consistency(Consistency.LINEARIZABLE); // 设置一致性级别为线性一致性
    if (clusteringKey != null) { // 如果聚类键不为空
      getBuilder.clusteringKey(clusteringKey); // 设置聚类键到构建器中
    }

    return storage.get(getBuilder.build()).map(TransactionResult::new); // 执行Get操作，并将结果转换为TransactionResult，返回Optional包装的结果
  }
}