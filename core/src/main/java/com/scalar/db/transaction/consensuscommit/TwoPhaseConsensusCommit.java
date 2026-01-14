package com.scalar.db.transaction.consensuscommit;

import static com.google.common.base.Preconditions.checkArgument;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TransactionState;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.common.AbstractTwoPhaseCommitTransaction;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.PreparationConflictException;
import com.scalar.db.exception.transaction.PreparationException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.UnsatisfiedConditionException;
import com.scalar.db.exception.transaction.ValidationException;
import com.scalar.db.util.ScalarDbUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Optional;
import javax.annotation.concurrent.NotThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NotThreadSafe // 标记该类不是线程安全的，不支持多线程并发访问
public class TwoPhaseConsensusCommit extends AbstractTwoPhaseCommitTransaction { // 实现两阶段提交协议的共识提交事务类，继承自抽象两阶段提交事务基类
  private static final Logger logger = LoggerFactory.getLogger(TwoPhaseConsensusCommit.class); // 日志记录器，用于记录事务执行过程中的重要信息和错误
  private final TransactionContext context; // 事务上下文对象，存储事务ID、状态、读写集合等事务运行时信息
  private final CrudHandler crud; // CRUD操作处理器，负责执行事务中的增删改查操作
  private final CommitHandler commit; // 提交处理器，负责执行事务的prepare、validate、commit、rollback等两阶段提交相关操作
  private final ConsensusCommitOperationChecker operationChecker; // 操作检查器，用于验证事务操作是否符合共识提交协议的约束条件
  private boolean validated; // 标记事务是否已经通过验证阶段，用于在commit时检查是否需要先执行validate
  private boolean needRollback; // 标记事务是否需要回滚，用于在异常情况下确定是否执行回滚操作

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许直接暴露内部可变对象引用
  public TwoPhaseConsensusCommit( // 构造函数，初始化两阶段共识提交事务实例
      TransactionContext context, // 事务上下文对象，包含事务的运行时状态信息
      CrudHandler crud, // CRUD操作处理器，用于执行具体的读写操作
      CommitHandler commit, // 提交处理器，用于处理事务的提交和回滚逻辑
      ConsensusCommitOperationChecker operationChecker) { // 操作检查器，用于验证操作的有效性
    this.context = context; // 保存事务上下文引用
    this.crud = crud; // 保存CRUD处理器引用
    this.commit = commit; // 保存提交处理器引用
    this.operationChecker = operationChecker; // 保存操作检查器引用
  }

  @Override
  public String getId() { // 获取事务ID的方法
    return context.transactionId; // 从事务上下文中返回事务的唯一标识符
  }

  @Override
  public Optional<Result> get(Get get) throws CrudException { // 执行GET查询操作，返回可选的结果对象
    get = copyAndSetTargetToIfNot(get); // 复制GET操作对象并设置目标表（如果尚未设置）

    try { // 尝试执行操作检查
      operationChecker.check(get, context); // 使用操作检查器验证GET操作是否符合事务约束
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常转换为CRUD异常并重新抛出
    }

    return crud.get(get, context); // 调用CRUD处理器执行实际的GET操作并返回结果
  }

  @Override
  public List<Result> scan(Scan scan) throws CrudException { // 执行SCAN扫描操作，返回结果列表
    scan = copyAndSetTargetToIfNot(scan); // 复制SCAN操作对象并设置目标表（如果尚未设置）

    try { // 尝试执行操作检查
      operationChecker.check(scan, context); // 使用操作检查器验证SCAN操作是否符合事务约束
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常转换为CRUD异常并重新抛出
    }

    return crud.scan(scan, context); // 调用CRUD处理器执行实际的SCAN操作并返回结果列表
  }

  @Override
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器对象，用于流式读取扫描结果
    scan = copyAndSetTargetToIfNot(scan); // 复制SCAN操作对象并设置目标表（如果尚未设置）

    try { // 尝试执行操作检查
      operationChecker.check(scan, context); // 使用操作检查器验证SCAN操作是否符合事务约束
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常转换为CRUD异常并重新抛出
    }

    return crud.getScanner(scan, context); // 调用CRUD处理器获取扫描器对象并返回
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记为已弃用，建议使用insert方法替代
  @Deprecated // Java弃用注解，表示该方法已过时
  @Override
  public void put(Put put) throws CrudException { // 执行PUT操作（已弃用）
    putInternal(put); // 调用内部PUT方法执行实际操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记为已弃用，建议使用insert方法替代
  @Deprecated // Java弃用注解，表示该方法已过时
  @Override
  public void put(List<Put> puts) throws CrudException { // 执行批量PUT操作（已弃用）
    checkArgument(!puts.isEmpty()); // 检查PUT列表是否为空，如果为空则抛出异常
    for (Put p : puts) { // 遍历PUT列表中的每个PUT操作
      putInternal(p); // 逐个调用内部PUT方法执行操作
    }
  }

  private void putInternal(Put put) throws CrudException { // 内部PUT方法，执行实际的PUT操作
    put = copyAndSetTargetToIfNot(put); // 复制PUT操作对象并设置目标表（如果尚未设置）
    checkMutation(put); // 检查PUT操作是否符合事务约束条件
    crud.put(put, context); // 调用CRUD处理器执行实际的PUT操作
  }

  @Override
  public void delete(Delete delete) throws CrudException { // 执行DELETE删除操作
    deleteInternal(delete); // 调用内部DELETE方法执行实际操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标记为已弃用
  @Deprecated // Java弃用注解，表示该方法已过时
  @Override
  public void delete(List<Delete> deletes) throws CrudException { // 执行批量DELETE操作（已弃用）
    checkArgument(!deletes.isEmpty()); // 检查DELETE列表是否为空，如果为空则抛出异常
    for (Delete d : deletes) { // 遍历DELETE列表中的每个DELETE操作
      deleteInternal(d); // 逐个调用内部DELETE方法执行操作
    }
  }

  private void deleteInternal(Delete delete) throws CrudException { // 内部DELETE方法，执行实际的DELETE操作
    delete = copyAndSetTargetToIfNot(delete); // 复制DELETE操作对象并设置目标表（如果尚未设置）
    checkMutation(delete); // 检查DELETE操作是否符合事务约束条件
    crud.delete(delete, context); // 调用CRUD处理器执行实际的DELETE操作
  }

  @Override
  public void insert(Insert insert) throws CrudException { // 执行INSERT插入操作
    insert = copyAndSetTargetToIfNot(insert); // 复制INSERT操作对象并设置目标表（如果尚未设置）
    Put put = ConsensusCommitUtils.createPutForInsert(insert); // 将INSERT操作转换为PUT操作，添加事务元数据
    checkMutation(put); // 检查转换后的PUT操作是否符合事务约束条件
    crud.put(put, context); // 调用CRUD处理器执行实际的PUT操作
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException { // 执行UPSERT插入或更新操作
    upsert = copyAndSetTargetToIfNot(upsert); // 复制UPSERT操作对象并设置目标表（如果尚未设置）
    Put put = ConsensusCommitUtils.createPutForUpsert(upsert); // 将UPSERT操作转换为PUT操作，添加事务元数据
    checkMutation(put); // 检查转换后的PUT操作是否符合事务约束条件
    crud.put(put, context); // 调用CRUD处理器执行实际的PUT操作
  }

  @Override
  public void update(Update update) throws CrudException { // 执行UPDATE更新操作
    update = copyAndSetTargetToIfNot(update); // 复制UPDATE操作对象并设置目标表（如果尚未设置）
    ScalarDbUtils.checkUpdate(update); // 验证UPDATE操作的合法性
    Put put = ConsensusCommitUtils.createPutForUpdate(update); // 将UPDATE操作转换为PUT操作，添加事务元数据和条件
    checkMutation(put); // 检查转换后的PUT操作是否符合事务约束条件
    try { // 尝试执行PUT操作
      crud.put(put, context); // 调用CRUD处理器执行实际的PUT操作
    } catch (UnsatisfiedConditionException e) { // 捕获条件不满足异常
      if (update.getCondition().isPresent()) { // 如果UPDATE操作指定了条件
        throw new UnsatisfiedConditionException( // 抛出条件不满足异常
            ConsensusCommitUtils.convertUnsatisfiedConditionExceptionMessageForUpdate( // 转换异常消息为UPDATE相关的描述
                e, update.getCondition().get()), // 传入原始异常和条件对象
            getId()); // 传入事务ID
      }

      // If the condition is not specified, it means that the record does not exist. In this case,
      // we do nothing // 如果未指定条件，表示记录不存在，在这种情况下不做任何操作
    }
  }

  @Override
  public void prepare() throws PreparationException { // 执行两阶段提交的准备阶段
    if (!context.areAllScannersClosed()) { // 检查是否所有扫描器都已关闭
      throw new IllegalStateException( // 如果扫描器未关闭，抛出非法状态异常
          CoreError.TWO_PHASE_CONSENSUS_COMMIT_SCANNER_NOT_CLOSED.buildMessage()); // 构建错误消息
    }

    // Execute implicit pre-read // 执行隐式预读操作
    try { // 尝试执行隐式预读
      crud.readIfImplicitPreReadEnabled(context); // 如果启用了隐式预读，则执行预读操作
    } catch (CrudConflictException e) { // 捕获CRUD冲突异常
      throw new PreparationConflictException( // 抛出准备阶段冲突异常
          CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHILE_IMPLICIT_PRE_READ.buildMessage( // 构建错误消息
              e.getMessage()), // 传入原始异常消息
          e, // 传入原始异常
          getId()); // 传入事务ID
    } catch (CrudException e) { // 捕获CRUD异常
      throw new PreparationException( // 抛出准备阶段异常
          CoreError.CONSENSUS_COMMIT_EXECUTING_IMPLICIT_PRE_READ_FAILED.buildMessage( // 构建错误消息
              e.getMessage()), // 传入原始异常消息
          e, // 传入原始异常
          getId()); // 传入事务ID
    }

    try { // 尝试等待恢复完成
      crud.waitForRecoveryCompletionIfNecessary(context); // 如果需要，等待恢复操作完成
    } catch (CrudConflictException e) { // 捕获CRUD冲突异常
      throw new PreparationConflictException(e.getMessage(), e, getId()); // 抛出准备阶段冲突异常
    } catch (CrudException e) { // 捕获CRUD异常
      throw new PreparationException(e.getMessage(), e, getId()); // 抛出准备阶段异常
    }

    try { // 尝试准备记录
      commit.prepareRecords(context); // 调用提交处理器准备所有事务记录
    } finally { // 无论成功或失败都执行
      needRollback = true; // 设置需要回滚标志，表示事务已进入准备阶段，失败时需要回滚
    }
  }

  @Override
  public void validate() throws ValidationException { // 执行事务验证阶段
    commit.validateRecords(context); // 调用提交处理器验证事务记录，检查是否有冲突
    validated = true; // 设置已验证标志，表示事务已通过验证
  }

  @Override
  public void commit() throws CommitConflictException, UnknownTransactionStatusException { // 执行事务提交阶段
    if (context.isValidationRequired() && !validated) { // 如果需要验证但尚未验证
      throw new IllegalStateException( // 抛出非法状态异常
          CoreError.CONSENSUS_COMMIT_TRANSACTION_NOT_VALIDATED_IN_SERIALIZABLE.buildMessage()); // 构建错误消息
    }

    try { // 尝试提交事务状态
      commit.commitState(context); // 调用提交处理器提交事务状态
    } catch (CommitConflictException | UnknownTransactionStatusException e) { // 捕获提交冲突或未知状态异常
      // no need to rollback because the transaction has already been rolled back // 无需回滚，因为事务已经被回滚
      needRollback = false; // 设置不需要回滚标志

      throw e; // 重新抛出异常
    }

    commit.commitRecords(context); // 调用提交处理器提交所有事务记录
  }

  @Override
  public void rollback() throws RollbackException { // 执行事务回滚操作
    try { // 尝试关闭扫描器
      context.closeScanners(); // 关闭事务上下文中的所有扫描器
    } catch (CrudException e) { // 捕获CRUD异常
      logger.warn("Failed to close the scanner. Transaction ID: {}", getId(), e); // 记录警告日志
    }

    if (!needRollback) { // 如果不需要回滚
      return; // 直接返回
    }

    try { // 尝试中止事务状态
      TransactionState state = commit.abortState(getId()); // 调用提交处理器中止事务状态并获取当前状态
      if (state == TransactionState.COMMITTED) { // 如果事务已经提交
        throw new RollbackException( // 抛出回滚异常
            CoreError.CONSENSUS_COMMIT_ROLLBACK_FAILED_BECAUSE_TRANSACTION_ALREADY_COMMITTED // 构建错误消息
                .buildMessage(),
            getId()); // 传入事务ID
      }
    } catch (UnknownTransactionStatusException e) { // 捕获未知事务状态异常
      throw new RollbackException( // 抛出回滚异常
          CoreError.CONSENSUS_COMMIT_ROLLBACK_FAILED.buildMessage(), e, getId()); // 构建错误消息并传入异常和事务ID
    }

    commit.rollbackRecords(context); // 调用提交处理器回滚所有事务记录
  }

  @VisibleForTesting // 标记为仅测试可见
  TransactionContext getTransactionContext() { // 获取事务上下文（测试方法）
    return context; // 返回事务上下文对象
  }

  @VisibleForTesting // 标记为仅测试可见
  CrudHandler getCrudHandler() { // 获取CRUD处理器（测试方法）
    return crud; // 返回CRUD处理器对象
  }

  @VisibleForTesting // 标记为仅测试可见
  CommitHandler getCommitHandler() { // 获取提交处理器（测试方法）
    return commit; // 返回提交处理器对象
  }

  @VisibleForTesting // 标记为仅测试可见
  void waitForRecoveryCompletion() throws CrudException { // 等待恢复完成（测试方法）
    crud.waitForRecoveryCompletion(context); // 调用CRUD处理器等待恢复完成
  }

  private void checkMutation(Mutation mutation) throws CrudException { // 检查变更操作的有效性
    try { // 尝试执行操作检查
      operationChecker.check(mutation); // 使用操作检查器验证变更操作
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常转换为CRUD异常并重新抛出
    }
  }
}