package com.scalar.db.transaction.consensuscommit;

import com.google.common.annotations.VisibleForTesting;
import com.google.errorprone.annotations.concurrent.LazyInit;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.TransactionState;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.PreparationConflictException;
import com.scalar.db.exception.transaction.PreparationException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.ValidationConflictException;
import com.scalar.db.exception.transaction.ValidationException;
import com.scalar.db.transaction.consensuscommit.Coordinator.State;
import com.scalar.db.transaction.consensuscommit.ParallelExecutor.ParallelExecutorTask;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.google.common.base.Preconditions.checkNotNull;

@ThreadSafe // 标记此类为线程安全的，允许多个线程并发调用
public class CommitHandler { // 负责处理共识提交协议中事务提交阶段的处理器，协调协调器、存储和并行执行器完成两阶段提交
  private static final Logger logger = LoggerFactory.getLogger(CommitHandler.class); // 日志记录器，用于记录提交过程中的关键信息和异常
  private final DistributedStorage storage; // 底层分布式存储接口，用于执行实际的记录读写操作
  protected final Coordinator coordinator; // 协调器，用于管理事务状态（COMMITTED/ABORTED），是共识提交协议的核心组件
  private final TransactionTableMetadataManager tableMetadataManager; // 事务表元数据管理器，用于获取表的元数据信息（如分区键、列定义等）
  private final ParallelExecutor parallelExecutor; // 并行执行器，用于并发执行多个存储操作以提高性能
  private final MutationsGrouper mutationsGrouper; // 变更分组器，将多个变更操作按规则分组以优化批量执行
  protected final boolean coordinatorWriteOmissionOnReadOnlyEnabled; // 是否启用只读事务的协调器写入省略优化，避免为只读事务写入协调器状态
  private final boolean onePhaseCommitEnabled; // 是否启用一阶段提交优化，当满足条件时跳过准备阶段直接提交

  @LazyInit @Nullable private BeforePreparationHook beforePreparationHook; // 准备前钩子函数，延迟初始化，允许在事务准备前执行自定义逻辑

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，表示有意暴露内部可变引用
  public CommitHandler( // 构造函数，初始化提交处理器所需的所有依赖组件
      DistributedStorage storage, // 分布式存储接口
      Coordinator coordinator, // 协调器实例
      TransactionTableMetadataManager tableMetadataManager, // 表元数据管理器
      ParallelExecutor parallelExecutor, // 并行执行器
      MutationsGrouper mutationsGrouper, // 变更分组器
      boolean coordinatorWriteOmissionOnReadOnlyEnabled, // 是否启用只读优化
      boolean onePhaseCommitEnabled) { // 是否启用一阶段提交
    this.storage = checkNotNull(storage); // 校验并存储分布式存储接口
    this.coordinator = checkNotNull(coordinator); // 校验并存储协调器
    this.tableMetadataManager = checkNotNull(tableMetadataManager); // 校验并存储表元数据管理器
    this.parallelExecutor = checkNotNull(parallelExecutor); // 校验并存储并行执行器
    this.mutationsGrouper = checkNotNull(mutationsGrouper); // 校验并存储变更分组器
    this.coordinatorWriteOmissionOnReadOnlyEnabled = coordinatorWriteOmissionOnReadOnlyEnabled; // 存储只读优化标志
    this.onePhaseCommitEnabled = onePhaseCommitEnabled; // 存储一阶段提交标志
  }

  /**
   * A callback invoked when any exception occurs before committing transactions.
   *
   * @param context the transaction context
   */
  protected void onFailureBeforeCommit(TransactionContext context) {} // 提交前发生异常时的回调方法，子类可重写以实现自定义清理逻辑

  private void safelyCallOnFailureBeforeCommit(TransactionContext context) { // 安全调用提交前失败回调，捕获并记录异常避免影响主流程
    try { // 尝试执行回调
      onFailureBeforeCommit(context); // 调用子类实现的失败处理逻辑
    } catch (Exception e) { // 捕获回调执行过程中的任何异常
      logger.warn("Failed to call the callback. Transaction ID: {}", context.transactionId, e); // 记录警告日志，包含事务ID和异常信息
    }
  }

  private Optional<Future<Void>> invokeBeforePreparationHook(TransactionContext context) // 调用准备前钩子函数，返回异步任务的Future
      throws UnknownTransactionStatusException, CommitException { // 可能抛出未知状态异常或提交异常
    if (beforePreparationHook == null) { // 如果未设置钩子函数
      return Optional.empty(); // 返回空Optional表示没有异步任务
    }

    try { // 尝试执行钩子函数
      return Optional.of(beforePreparationHook.handle(tableMetadataManager, context)); // 调用钩子处理逻辑并包装为Optional返回
    } catch (Exception e) { // 捕获钩子执行过程中的异常
      safelyCallOnFailureBeforeCommit(context); // 安全调用失败回调
      abortState(context.transactionId); // 中止事务状态
      rollbackRecords(context); // 回滚已修改的记录
      throw new CommitException( // 抛出提交异常
          CoreError.CONSENSUS_COMMIT_HANDLING_BEFORE_PREPARATION_HOOK_FAILED.buildMessage( // 构建错误消息
              e.getMessage()), // 包含原始异常消息
          e, // 原始异常作为原因
          context.transactionId); // 关联事务ID
    }
  }

  private void waitBeforePreparationHookFuture( // 等待准备前钩子的异步任务完成
      TransactionContext context, @Nullable Future<Void> beforePreparationHookFuture) // 事务上下文和异步任务Future
      throws UnknownTransactionStatusException, CommitException { // 可能抛出未知状态异常或提交异常
    if (beforePreparationHookFuture == null) { // 如果没有异步任务
      return; // 直接返回
    }

    try { // 尝试等待异步任务完成
      beforePreparationHookFuture.get(); // 阻塞等待Future完成
    } catch (Exception e) { // 捕获等待过程中的异常
      safelyCallOnFailureBeforeCommit(context); // 安全调用失败回调
      abortState(context.transactionId); // 中止事务状态
      rollbackRecords(context); // 回滚已修改的记录
      throw new CommitException( // 抛出提交异常
          CoreError.CONSENSUS_COMMIT_HANDLING_BEFORE_PREPARATION_HOOK_FAILED.buildMessage( // 构建错误消息
              e.getMessage()), // 包含原始异常消息
          e, // 原始异常作为原因
          context.transactionId); // 关联事务ID
    }
  }

  public void commit(TransactionContext context) // 提交事务的核心方法，实现两阶段提交协议
      throws CommitException, UnknownTransactionStatusException { // 可能抛出提交异常或未知状态异常
    boolean hasWritesOrDeletesInSnapshot = // 检查快照中是否有写入或删除操作
        !context.readOnly && context.snapshot.hasWritesOrDeletes(); // 非只读且快照包含变更

    Optional<Future<Void>> beforePreparationHookFuture = invokeBeforePreparationHook(context); // 调用准备前钩子

    if (canOnePhaseCommit(context)) { // 判断是否可以执行一阶段提交优化
      try { // 尝试一阶段提交
        onePhaseCommitRecords(context); // 执行一阶段提交
        return; // 提交成功直接返回
      } catch (Exception e) { // 捕获一阶段提交过程中的异常
        safelyCallOnFailureBeforeCommit(context); // 安全调用失败回调
        throw e; // 重新抛出异常
      }
    }

    if (hasWritesOrDeletesInSnapshot) { // 如果有写入或删除操作
      try { // 尝试准备阶段
        prepareRecords(context); // 准备记录，将预提交状态写入存储
      } catch (PreparationException e) { // 捕获准备阶段异常
        safelyCallOnFailureBeforeCommit(context); // 安全调用失败回调
        abortState(context.transactionId); // 中止事务状态
        rollbackRecords(context); // 回滚已准备的记录
        if (e instanceof PreparationConflictException) { // 如果是冲突异常
          throw new CommitConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为提交冲突异常
        }
        throw new CommitException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为提交异常
      } catch (Exception e) { // 捕获其他异常
        safelyCallOnFailureBeforeCommit(context); // 安全调用失败回调
        throw e; // 重新抛出异常
      }
    }

    if (context.snapshot.hasReads()) { // 如果有读取操作
      try { // 尝试验证阶段
        validateRecords(context); // 验证读取的数据未被其他事务修改
      } catch (ValidationException e) { // 捕获验证异常
        safelyCallOnFailureBeforeCommit(context); // 安全调用失败回调

        // If the transaction has no writes and deletes, we don't need to abort-state and
        // rollback-records since there are no changes to be made.
        if (hasWritesOrDeletesInSnapshot || !coordinatorWriteOmissionOnReadOnlyEnabled) { // 如果有变更或未启用只读优化
          abortState(context.transactionId); // 中止事务状态
        }
        if (hasWritesOrDeletesInSnapshot) { // 如果有变更
          rollbackRecords(context); // 回滚已准备的记录
        }

        if (e instanceof ValidationConflictException) { // 如果是验证冲突异常
          throw new CommitConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为提交冲突异常
        }
        throw new CommitException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为提交异常
      } catch (Exception e) { // 捕获其他异常
        safelyCallOnFailureBeforeCommit(context); // 安全调用失败回调
        throw e; // 重新抛出异常
      }
    }

    waitBeforePreparationHookFuture(context, beforePreparationHookFuture.orElse(null)); // 等待准备前钩子完成

    if (hasWritesOrDeletesInSnapshot || !coordinatorWriteOmissionOnReadOnlyEnabled) { // 如果有变更或未启用只读优化
      commitState(context); // 提交事务状态到协调器
    }
    if (hasWritesOrDeletesInSnapshot) { // 如果有变更
      commitRecords(context); // 提交记录，移除预提交标记
    }
  }

  @VisibleForTesting // 标记为测试可见
  boolean canOnePhaseCommit(TransactionContext context) throws CommitException { // 判断是否可以执行一阶段提交优化
    if (!onePhaseCommitEnabled) { // 如果未启用一阶段提交
      return false; // 返回false
    }

    // If validation is required (in SERIALIZABLE isolation), we cannot one-phase commit the
    // transaction
    if (context.isValidationRequired()) { // 如果需要验证（SERIALIZABLE隔离级别）
      return false; // 返回false，必须执行两阶段提交
    }

    // If the snapshot has no write and deletes, we do not one-phase commit the transaction
    if (!context.snapshot.hasWritesOrDeletes()) { // 如果快照中没有写入或删除
      return false; // 返回false，只读事务不需要一阶段提交
    }

    Collection<Map.Entry<Snapshot.Key, Delete>> deleteSetEntries = context.snapshot.getDeleteSet(); // 获取删除集合

    // If a record corresponding to a delete in the delete set does not exist in the storage,　we
    // cannot one-phase commit the transaction. This is because the storage does not support
    // delete-if-not-exists semantics, so we cannot detect conflicts with other transactions.
    for (Map.Entry<Snapshot.Key, Delete> entry : deleteSetEntries) { // 遍历删除集合
      Delete delete = entry.getValue(); // 获取删除操作
      Optional<TransactionResult> result = // 从读取集合中获取对应的读取结果
          context.snapshot.getFromReadSet(new Snapshot.Key(delete));

      // For deletes, we always perform implicit pre-reads if the result does not exit in the read
      // set. So the result should always exist in the read set.
      assert result != null; // 断言结果不为null

      if (!result.isPresent()) { // 如果记录不存在
        return false; // 返回false，无法检测冲突
      }
    }

    try { // 尝试判断变更是否可以分组
      // If the mutations can be grouped altogether, the mutations can be done in a single mutate
      // API call, so we can one-phase commit the transaction
      return mutationsGrouper.canBeGroupedAltogether( // 检查所有变更是否可以分组到一起
          Stream.concat( // 合并写入和删除操作流
                  context.snapshot.getWriteSet().stream().map(Map.Entry::getValue), // 写入操作
                  deleteSetEntries.stream().map(Map.Entry::getValue)) // 删除操作
              .collect(Collectors.toList())); // 收集为列表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CommitException( // 抛出提交异常
          CoreError.CONSENSUS_COMMIT_COMMITTING_RECORDS_FAILED.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    }
  }

  protected void handleCommitConflict(TransactionContext context, Exception cause) // 处理提交冲突，检查协调器状态并决定抛出冲突异常还是未知状态异常
      throws CommitConflictException, UnknownTransactionStatusException { // 可能抛出冲突异常或未知状态异常
    try { // 尝试获取协调器状态
      Optional<State> s = coordinator.getState(context.transactionId); // 从协调器获取事务状态
      if (s.isPresent()) { // 如果状态存在
        TransactionState state = s.get().getState(); // 获取事务状态值
        if (state.equals(TransactionState.ABORTED)) { // 如果状态为已中止
          rollbackRecords(context); // 回滚记录
          throw new CommitConflictException( // 抛出提交冲突异常
              CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_COMMITTING_STATE.buildMessage( // 构建错误消息
                  cause.getMessage()), // 包含原始原因消息
              cause, // 原始异常
              context.transactionId); // 关联事务ID
        }
      } else { // 如果状态不存在
        throw new UnknownTransactionStatusException( // 抛出未知状态异常
            CoreError
                .CONSENSUS_COMMIT_COMMITTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST // 构建错误消息
                .buildMessage(cause.getMessage()), // 包含原始原因消息
            cause, // 原始异常
            context.transactionId); // 关联事务ID
      }
    } catch (CoordinatorException ex) { // 捕获协调器异常
      throw new UnknownTransactionStatusException( // 抛出未知状态异常
          CoreError.CONSENSUS_COMMIT_CANNOT_GET_COORDINATOR_STATUS.buildMessage(ex.getMessage()), // 构建错误消息
          ex, // 协调器异常
          context.transactionId); // 关联事务ID
    }
  }

  @VisibleForTesting // 标记为测试可见
  void onePhaseCommitRecords(TransactionContext context) // 执行一阶段提交，将所有变更一次性写入存储
      throws CommitConflictException, UnknownTransactionStatusException { // 可能抛出冲突异常或未知状态异常
    try { // 尝试一阶段提交
      OnePhaseCommitMutationComposer composer = // 创建一阶段提交变更组合器
          new OnePhaseCommitMutationComposer(context.transactionId, tableMetadataManager); // 使用事务ID和元数据管理器
      context.snapshot.to(composer); // 将快照中的变更转换为提交格式

      // One-phase commit does not require grouping mutations and using the parallel executor since
      // it is always executed in a single mutate API call.
      storage.mutate(composer.get()); // 一次性执行所有变更
    } catch (NoMutationException e) { // 捕获无变更异常（表示记录已存在）
      throw new CommitConflictException( // 抛出提交冲突异常
          CoreError.CONSENSUS_COMMIT_PREPARING_RECORD_EXISTS.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    } catch (RetriableExecutionException e) { // 捕获可重试执行异常（表示冲突）
      throw new CommitConflictException( // 抛出提交冲突异常
          CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_COMMITTING_RECORDS.buildMessage( // 构建错误消息
              e.getMessage()), // 包含原始异常消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    } catch (ExecutionException e) { // 捕获执行异常
      throw new UnknownTransactionStatusException( // 抛出未知状态异常
          CoreError.CONSENSUS_COMMIT_ONE_PHASE_COMMITTING_RECORDS_FAILED.buildMessage( // 构建错误消息
              e.getMessage()), // 包含原始异常消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    }
  }

  public void prepareRecords(TransactionContext context) throws PreparationException { // 准备阶段，将预提交状态的记录写入存储
    try { // 尝试准备记录
      PrepareMutationComposer composer = // 创建准备阶段变更组合器
          new PrepareMutationComposer(context.transactionId, tableMetadataManager); // 使用事务ID和元数据管理器
      context.snapshot.to(composer); // 将快照中的变更转换为准备格式
      List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get()); // 对变更进行分组

      List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size()); // 创建并行任务列表
      for (List<Mutation> mutations : groupedMutations) { // 遍历分组后的变更
        tasks.add(() -> storage.mutate(mutations)); // 为每组变更创建存储任务
      }
      parallelExecutor.prepareRecords(tasks, context.transactionId); // 并行执行准备任务
    } catch (NoMutationException e) { // 捕获无变更异常（表示记录已存在）
      throw new PreparationConflictException( // 抛出准备冲突异常
          CoreError.CONSENSUS_COMMIT_PREPARING_RECORD_EXISTS.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    } catch (RetriableExecutionException e) { // 捕获可重试执行异常（表示冲突）
      throw new PreparationConflictException( // 抛出准备冲突异常
          CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHEN_PREPARING_RECORDS.buildMessage( // 构建错误消息
              e.getMessage()), // 包含原始异常消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    } catch (ExecutionException e) { // 捕获执行异常
      throw new PreparationException( // 抛出准备异常
          CoreError.CONSENSUS_COMMIT_PREPARING_RECORDS_FAILED.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    }
  }

  public void validateRecords(TransactionContext context) throws ValidationException { // 验证阶段，检查读取的数据是否被其他事务修改
    try { // 尝试验证记录
      // validation is executed when SERIALIZABLE is chosen.
      context.snapshot.toSerializable(storage); // 执行可序列化验证
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ValidationException( // 抛出验证异常
          CoreError.CONSENSUS_COMMIT_VALIDATION_FAILED.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          context.transactionId); // 关联事务ID
    }
  }

  public void commitState(TransactionContext context) // 提交阶段，将事务状态写入协调器
      throws CommitConflictException, UnknownTransactionStatusException { // 可能抛出冲突异常或未知状态异常
    String id = context.transactionId; // 获取事务ID
    try { // 尝试提交状态
      Coordinator.State state = new Coordinator.State(id, TransactionState.COMMITTED); // 创建已提交状态
      coordinator.putState(state); // 将状态写入协调器
      logger.debug( // 记录调试日志
          "Transaction {} is committed successfully at {}", id, System.currentTimeMillis()); // 包含事务ID和时间戳
    } catch (CoordinatorConflictException e) { // 捕获协调器冲突异常
      handleCommitConflict(context, e); // 处理提交冲突
    } catch (CoordinatorException e) { // 捕获协调器异常
      throw new UnknownTransactionStatusException( // 抛出未知状态异常
          CoreError.CONSENSUS_COMMIT_UNKNOWN_COORDINATOR_STATUS.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          id); // 关联事务ID
    }
  }

  public void commitRecords(TransactionContext context) { // 提交记录，移除预提交标记并完成实际变更
    try { // 尝试提交记录
      CommitMutationComposer composer = // 创建提交阶段变更组合器
          new CommitMutationComposer(context.transactionId, tableMetadataManager); // 使用事务ID和元数据管理器
      context.snapshot.to(composer); // 将快照中的变更转换为提交格式
      List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get()); // 对变更进行分组

      List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size()); // 创建并行任务列表
      for (List<Mutation> mutations : groupedMutations) { // 遍历分组后的变更
        tasks.add(() -> storage.mutate(mutations)); // 为每组变更创建存储任务
      }
      parallelExecutor.commitRecords(tasks, context.transactionId); // 并行执行提交任务
    } catch (Exception e) { // 捕获异常
      logger.info("Committing records failed. Transaction ID: {}", context.transactionId, e); // 记录信息日志
      // ignore since records are recovered lazily
    }
  }

  public TransactionState abortState(String id) throws UnknownTransactionStatusException { // 中止事务状态，将事务状态写入协调器
    try { // 尝试中止状态
      Coordinator.State state = new Coordinator.State(id, TransactionState.ABORTED); // 创建已中止状态
      coordinator.putState(state); // 将状态写入协调器
      return TransactionState.ABORTED; // 返回已中止状态
    } catch (CoordinatorConflictException e) { // 捕获协调器冲突异常
      try { // 尝试获取当前状态
        Optional<Coordinator.State> state = coordinator.getState(id); // 从协调器获取状态
        if (state.isPresent()) { // 如果状态存在
          // successfully COMMITTED or ABORTED
          return state.get().getState(); // 返回当前状态
        }
        throw new UnknownTransactionStatusException( // 抛出未知状态异常
            CoreError
                .CONSENSUS_COMMIT_ABORTING_STATE_FAILED_WITH_NO_MUTATION_EXCEPTION_BUT_COORDINATOR_STATUS_DOES_NOT_EXIST // 构建错误消息
                .buildMessage(e.getMessage()), // 包含原始异常消息
            e, // 原始异常
            id); // 关联事务ID
      } catch (CoordinatorException e1) { // 捕获协调器异常
        throw new UnknownTransactionStatusException( // 抛出未知状态异常
            CoreError.CONSENSUS_COMMIT_CANNOT_GET_COORDINATOR_STATUS.buildMessage(e1.getMessage()), // 构建错误消息
            e1, // 协调器异常
            id); // 关联事务ID
      }
    } catch (CoordinatorException e) { // 捕获协调器异常
      throw new UnknownTransactionStatusException( // 抛出未知状态异常
          CoreError.CONSENSUS_COMMIT_UNKNOWN_COORDINATOR_STATUS.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          id); // 关联事务ID
    }
  }

  public void rollbackRecords(TransactionContext context) { // 回滚记录，清理预提交状态的记录
    logger.debug("Rollback from snapshot for {}", context.transactionId); // 记录调试日志
    try { // 尝试回滚记录
      RollbackMutationComposer composer = // 创建回滚变更组合器
          new RollbackMutationComposer(context.transactionId, storage, tableMetadataManager); // 使用事务ID、存储和元数据管理器
      context.snapshot.to(composer); // 将快照中的变更转换为回滚格式
      List<List<Mutation>> groupedMutations = mutationsGrouper.groupMutations(composer.get()); // 对变更进行分组

      List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size()); // 创建并行任务列表
      for (List<Mutation> mutations : groupedMutations) { // 遍历分组后的变更
        tasks.add(() -> storage.mutate(mutations)); // 为每组变更创建存储任务
      }
      parallelExecutor.rollbackRecords(tasks, context.transactionId); // 并行执行回滚任务
    } catch (Exception e) { // 捕获异常
      logger.info("Rolling back records failed. Transaction ID: {}", context.transactionId, e); // 记录信息日志
      // ignore since records are recovered lazily
    }
  }

  /**
   * Sets the {@link BeforePreparationHook}. This method must be called immediately after the
   * constructor is invoked.
   *
   * @param beforePreparationHook The before-preparation hook to set.
   * @throws NullPointerException If the argument is null.
   */
  public void setBeforePreparationHook(BeforePreparationHook beforePreparationHook) { // 设置准备前钩子函数，必须在构造函数调用后立即执行
    this.beforePreparationHook = checkNotNull(beforePreparationHook); // 校验并存储钩子函数
  }
}