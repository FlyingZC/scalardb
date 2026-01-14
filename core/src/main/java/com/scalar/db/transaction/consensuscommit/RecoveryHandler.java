package com.scalar.db.transaction.consensuscommit;

import static com.google.common.base.Preconditions.checkNotNull;
import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.*;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Selection;
import com.scalar.db.api.TransactionState;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.io.Key;
import com.scalar.db.util.ScalarDbUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Optional;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ThreadSafe // 线程安全注解，表明该类设计为线程安全的，可以在多线程环境下并发使用
public class RecoveryHandler { // 恢复处理器类，负责在Consensus Commit协议中处理事务的恢复逻辑，包括回滚未提交事务和前滚已提交事务，确保分布式事务的一致性和原子性
  @VisibleForTesting static final long TRANSACTION_LIFETIME_MILLIS = 15000; // 事务生命周期阈值（毫秒），用于判断事务是否过期，超过此时间的事务将被视为过期事务，需要进行恢复处理
  private static final Logger logger = LoggerFactory.getLogger(RecoveryHandler.class); // 日志记录器，用于记录恢复处理过程中的关键信息和异常情况，便于问题排查和系统监控
  private final DistributedStorage storage; // 分布式存储接口，用于执行底层的存储操作（如mutate），是恢复处理器与底层存储系统交互的核心组件
  private final Coordinator coordinator; // 协调器组件，负责管理事务的全局状态信息，用于查询和更新事务的提交/回滚状态，是实现分布式事务协调的关键组件
  private final TransactionTableMetadataManager tableMetadataManager; // 事务表元数据管理器，负责获取和管理事务表的元数据信息（如分区键、聚类键定义），在恢复过程中用于正确解析记录的键结构

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许外部直接引用传入的可变对象，此处设计选择是为了性能考虑，调用方需保证对象引用的安全性
  public RecoveryHandler( // 构造函数，初始化恢复处理器所需的三个核心组件：存储接口、协调器和元数据管理器
      DistributedStorage storage, // 分布式存储接口参数，用于执行底层数据操作
      Coordinator coordinator, // 协调器参数，用于管理事务的全局状态
      TransactionTableMetadataManager tableMetadataManager) { // 事务表元数据管理器参数，用于获取表结构信息
    this.storage = checkNotNull(storage); // 校验存储接口参数非空并赋值，使用Preconditions.checkNotNull确保参数有效性，避免空指针异常
    this.coordinator = checkNotNull(coordinator); // 校验协调器参数非空并赋值，确保协调器组件可用
    this.tableMetadataManager = checkNotNull(tableMetadataManager); // 校验元数据管理器参数非空并赋值，确保能够获取表元数据信息
  }

  public void recover( // 恢复方法，根据协调器状态对事务记录进行恢复处理，是恢复处理器的核心入口方法
      Selection selection, // 选择操作对象，包含要恢复的记录所在的表信息和查询条件
      TransactionResult result, // 事务结果对象，包含事务ID、准备时间戳等事务元数据信息
      Optional<Coordinator.State> state) // 协调器状态的可选值，如果存在则表示事务已在协调器中记录了最终状态（COMMITTED或ABORTED）
      throws ExecutionException, CoordinatorException { // 声明可能抛出的异常类型：存储执行异常和协调器异常
    if (state.isPresent()) { // 检查协调器状态是否存在，如果存在则说明事务已进入协调器管理的阶段
      if (state.get().getState().equals(TransactionState.COMMITTED)) { // 判断事务状态是否为已提交（COMMITTED），如果是则需要执行前滚操作
        rollforwardRecord(selection, result); // 调用前滚记录方法，将记录从准备状态转换为提交状态，完成事务的最终提交
      } else { // 如果事务状态不是已提交（可能是ABORTED或其他非提交状态）
        rollbackRecord(selection, result); // 调用回滚记录方法，将记录从准备状态回滚，撤销事务的所有修改
      }
    } else { // 如果协调器状态不存在，说明事务可能还在准备阶段或协调器记录丢失
      abortIfExpired(selection, result); // 调用过期中止方法，检查事务是否已过期，如果过期则执行回滚操作
    }
  }

  @VisibleForTesting // 可见性注解，标记该方法在测试中可见，便于单元测试直接调用和验证
  void rollbackRecord(Selection selection, TransactionResult result) throws ExecutionException { // 回滚记录方法，将指定的事务记录从准备状态回滚，撤销该事务对记录的所有修改
    assert selection.forFullTableName().isPresent(); // 断言选择操作包含完整的表名，确保能够正确标识记录所属的表

    TransactionTableMetadata tableMetadata = // 获取事务表元数据对象，包含表的分区键、聚类键等结构信息
        getTransactionTableMetadata(tableMetadataManager, selection); // 通过元数据管理器获取选择操作对应表的事务元数据
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata()); // 从结果对象中提取分区键，使用ScalarDbUtils工具类根据表元数据正确解析键值
    Optional<Key> clusteringKey = // 可选的聚类键，用于标识记录在分区内的位置
        ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata()); // 从结果对象中提取聚类键，如果表没有聚类键则返回Optional.empty()

    logger.info( // 记录回滚操作的详细信息，包括表名、分区键、聚类键和事务ID，便于追踪恢复过程
        "Rolling back for a record. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}", // 日志消息模板，包含四个占位符用于输出关键信息
        selection.forFullTableName().get(), // 填充表名占位符
        partitionKey, // 填充分区键占位符
        clusteringKey, // 填充聚类键占位符
        result.getId()); // 填充事务ID占位符

    RollbackMutationComposer composer = createRollbackMutationComposer(selection, result); // 创建回滚变更组合器，根据选择操作和事务结果生成需要执行的回滚变更操作

    try { // 开始执行变更操作的异常处理块
      mutate(composer.get()); // 调用变更方法，执行回滚变更组合器生成的所有变更操作，将记录回滚到事务开始前的状态
    } catch (NoMutationException e) { // 捕获无变更异常，当没有需要执行的变更操作时抛出
      logger.info( // 记录回滚失败的信息，可能是记录已被其他事务回滚
          "Rolling back for a record failed. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}", // 日志消息模板
          selection.forFullTableName().get(), // 填充表名
          partitionKey, // 填充分区键
          clusteringKey, // 填充聚类键
          result.getId(), // 填充事务ID
          e); // 填充异常对象，输出异常堆栈信息

      // This can happen when the record has already been rolled back by another transaction. In
      // this case, we just ignore it. // 注释说明：当记录已被其他事务回滚时会抛出此异常，此时可以直接忽略，因为回滚已经完成
    }
  }

  @VisibleForTesting // 可见性注解，标记该方法在测试中可见
  RollbackMutationComposer createRollbackMutationComposer( // 创建回滚变更组合器的方法，工厂方法模式，用于生成回滚操作所需的变更组合器对象
      Selection selection, TransactionResult result) throws ExecutionException { // 参数：选择操作对象和事务结果对象，可能抛出执行异常
    RollbackMutationComposer composer = // 声明回滚变更组合器对象
        new RollbackMutationComposer(result.getId(), storage, tableMetadataManager); // 创建回滚变更组合器实例，传入事务ID、存储接口和元数据管理器
    composer.add(selection, result); // 将选择操作和事务结果添加到组合器中，组合器会根据这些信息生成相应的回滚变更操作
    return composer; // 返回配置好的回滚变更组合器对象
  }

  @VisibleForTesting // 可见性注解，标记该方法在测试中可见
  void rollforwardRecord(Selection selection, TransactionResult result) throws ExecutionException { // 前滚记录方法，将指定的事务记录从准备状态前滚到提交状态，完成事务的最终提交
    assert selection.forFullTableName().isPresent(); // 断言选择操作包含完整的表名，确保能够正确标识记录所属的表

    TransactionTableMetadata tableMetadata = // 获取事务表元数据对象，包含表的分区键、聚类键等结构信息
        getTransactionTableMetadata(tableMetadataManager, selection); // 通过元数据管理器获取选择操作对应表的事务元数据
    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata()); // 从结果对象中提取分区键，使用ScalarDbUtils工具类根据表元数据正确解析键值
    Optional<Key> clusteringKey = // 可选的聚类键，用于标识记录在分区内的位置
        ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata()); // 从结果对象中提取聚类键，如果表没有聚类键则返回Optional.empty()

    logger.info( // 记录前滚操作的详细信息，包括表名、分区键、聚类键和事务ID，便于追踪恢复过程
        "Rolling forward for a record. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}", // 日志消息模板，包含四个占位符用于输出关键信息
        selection.forFullTableName().get(), // 填充表名占位符
        partitionKey, // 填充分区键占位符
        clusteringKey, // 填充聚类键占位符
        result.getId()); // 填充事务ID占位符

    CommitMutationComposer composer = createCommitMutationComposer(selection, result); // 创建提交变更组合器，根据选择操作和事务结果生成需要执行的提交变更操作

    try { // 开始执行变更操作的异常处理块
      mutate(composer.get()); // 调用变更方法，执行提交变更组合器生成的所有变更操作，将记录从前置状态转换为提交状态
    } catch (NoMutationException e) { // 捕获无变更异常，当没有需要执行的变更操作时抛出
      logger.info( // 记录前滚失败的信息，可能是记录已被其他事务提交
          "Rolling forward for a record failed. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that wrote the record: {}", // 日志消息模板
          selection.forFullTableName().get(), // 填充表名
          partitionKey, // 填充分区键
          clusteringKey, // 填充聚类键
          result.getId(), // 填充事务ID
          e); // 填充异常对象，输出异常堆栈信息

      // This can happen when the record has already been committed by another transaction. In
      // this case, we just ignore it. // 注释说明：当记录已被其他事务提交时会抛出此异常，此时可以直接忽略，因为提交已经完成
    }
  }

  @VisibleForTesting // 可见性注解，标记该方法在测试中可见
  CommitMutationComposer createCommitMutationComposer(Selection selection, TransactionResult result) // 创建提交变更组合器的方法，工厂方法模式，用于生成提交操作所需的变更组合器对象
      throws ExecutionException { // 声明可能抛出的执行异常
    CommitMutationComposer composer = // 声明提交变更组合器对象
        new CommitMutationComposer(result.getId(), tableMetadataManager); // 创建提交变更组合器实例，传入事务ID和元数据管理器
    composer.add(selection, result); // 将选择操作和事务结果添加到组合器中，组合器会根据这些信息生成相应的提交变更操作
    return composer; // 返回配置好的提交变更组合器对象
  }

  private void abortIfExpired(Selection selection, TransactionResult result) // 如果事务已过期则中止的方法，用于处理没有协调器状态记录的事务
      throws CoordinatorException, ExecutionException { // 声明可能抛出的异常类型：协调器异常和执行异常
    assert selection.forFullTableName().isPresent(); // 断言选择操作包含完整的表名，确保能够正确标识记录所属的表

    if (!isTransactionExpired(result)) { // 检查事务是否未过期，如果未过期则不需要处理
      return; // 直接返回，不执行任何操作
    }

    try { // 开始尝试在协调器中记录回滚状态的异常处理块
      coordinator.putStateForLazyRecoveryRollback(result.getId()); // 在协调器中为该事务ID设置懒恢复回滚状态，标记该事务需要回滚
    } catch (CoordinatorConflictException e) { // 捕获协调器冲突异常，当协调器状态已被其他事务修改时抛出
      TransactionTableMetadata tableMetadata = // 获取事务表元数据对象，用于后续日志记录
          getTransactionTableMetadata(tableMetadataManager, selection); // 通过元数据管理器获取选择操作对应表的事务元数据
      Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata.getTableMetadata()); // 从结果对象中提取分区键，用于日志记录
      Optional<Key> clusteringKey = // 可选的聚类键，用于日志记录
          ScalarDbUtils.getClusteringKey(result, tableMetadata.getTableMetadata()); // 从结果对象中提取聚类键

      logger.info( // 记录协调器状态设置失败的信息
          "Putting state in coordinator for a record failed. Table: {}; Partition Key: {}; Clustering Key: {}; Transaction ID that written the record: {}", // 日志消息模板
          selection.forFullTableName().get(), // 填充表名
          partitionKey, // 填充分区键
          clusteringKey, // 填充聚类键
          result.getId(), // 填充事务ID
          e); // 填充异常对象，输出异常堆栈信息

      // This can happen when the record has already been rolled back by another transaction. In
      // this case, we just ignore it. // 注释说明：当记录已被其他事务回滚时会抛出此异常，此时可以直接忽略，因为回滚已经完成
      return; // 直接返回，不执行后续的回滚操作
    }

    rollbackRecord(selection, result); // 调用回滚记录方法，执行实际的回滚操作，将记录从准备状态回滚
  }

  private void mutate(List<Mutation> mutations) throws ExecutionException { // 变更执行方法，将变更操作列表批量提交到底层存储系统
    if (mutations.isEmpty()) { // 检查变更列表是否为空
      return; // 如果为空则直接返回，不执行任何操作
    }
    storage.mutate(mutations); // 调用存储接口的mutate方法，批量执行所有变更操作，确保变更的原子性
  }

  public boolean isTransactionExpired(TransactionResult result) { // 判断事务是否过期的方法，用于决定是否需要对事务进行恢复处理
    long current = System.currentTimeMillis(); // 获取当前系统时间（毫秒级时间戳）
    return current > result.getPreparedAt() + TRANSACTION_LIFETIME_MILLIS; // 比较当前时间与事务准备时间加上生命周期的和，如果当前时间更大则表示事务已过期
  }
}