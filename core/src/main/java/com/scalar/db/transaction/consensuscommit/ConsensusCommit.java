package com.scalar.db.transaction.consensuscommit; // 基于共识提交的两阶段提交事务管理器所在的包

import static com.google.common.base.Preconditions.checkArgument; // 导入Google Guava的参数检查工具
import static com.google.common.base.Preconditions.checkNotNull; // 导入Google Guava的非空检查工具

import com.google.common.annotations.VisibleForTesting; // 导入Google Guava的测试可见性注解
import com.scalar.db.api.Delete; // 导入删除操作API
import com.scalar.db.api.Get; // 导入获取操作API
import com.scalar.db.api.Insert; // 导入插入操作API
import com.scalar.db.api.Mutation; // 导入变更操作的基类API
import com.scalar.db.api.Put; // 导入写入操作API
import com.scalar.db.api.Result; // 导入查询结果API
import com.scalar.db.api.Scan; // 导入扫描操作API
import com.scalar.db.api.Update; // 导入更新操作API
import com.scalar.db.api.Upsert; // 导入插入或更新操作API
import com.scalar.db.common.AbstractDistributedTransaction; // 导入分布式事务抽象基类
import com.scalar.db.common.CoreError; // 导入核心错误定义
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常
import com.scalar.db.exception.transaction.CrudConflictException; // 导入增删改查冲突异常
import com.scalar.db.exception.transaction.CrudException; // 导入增删改查异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常
import com.scalar.db.exception.transaction.UnsatisfiedConditionException; // 导入条件不满足异常
import com.scalar.db.util.ScalarDbUtils; // 导入ScalarDB工具类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs的警告抑制注解
import java.util.List; // 导入Java集合List
import java.util.Optional; // 导入Java Optional容器类
import javax.annotation.Nullable; // 导入可空注解
import javax.annotation.concurrent.NotThreadSafe; // 导入非线程安全注解
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂

/**
 * A transaction manager that implements a transaction protocol on the basis of two-phase commit on // 基于底层存储共识实现两阶段提交协议的事务管理器
 * the consensus of an underlying storage. // 在底层存储的共识基础上实现事务协议
 *
 * <p>When SERIALIZABLE is specified in {@link Isolation}, it makes schedule strict serializable or // 当指定SERIALIZABLE隔离级别时，根据底层数据库操作使调度变为严格可序列化或可序列化
 * serializable depending on underlying database operations. If a transaction runs on linearizable // 如果事务运行在线性化操作上，则变为严格可序列化
 * operations, it makes it strict serializable. If a transaction runs on serializable operations, it // 如果事务运行在可序列化操作上，则变为可序列化
 * makes it serializable. // 使其变为可序列化
 *
 * <p>When SNAPSHOT is specified in {@link Isolation}, it makes it a weaker variant of snapshot // 当指定SNAPSHOT隔离级别时，它变为快照隔离（SI）的弱化变体
 * isolation (SI). This snapshot isolation could cause read skew anomalies in addition to write skew // 这种快照隔离可能导致读偏斜异常，以及写偏斜
 * and read-only anomalies, which are known to be usual SI anomalies. // 和只读异常，这些是已知的常见SI异常
 */
@NotThreadSafe // 标记该类不是线程安全的
public class ConsensusCommit extends AbstractDistributedTransaction { // 共识提交事务管理器类，继承自抽象分布式事务基类
  private static final Logger logger = LoggerFactory.getLogger(ConsensusCommit.class); // SLF4J日志记录器，用于记录运行时信息
  private final TransactionContext context; // 事务上下文对象，存储事务ID、状态、读写操作等元数据
  private final CrudHandler crud; // 增删改查操作处理器，负责处理get、scan、put、delete等操作
  private final CommitHandler commit; // 提交处理器，负责执行两阶段提交逻辑
  private final ConsensusCommitOperationChecker operationChecker; // 操作检查器，用于验证操作的有效性
  @Nullable private final CoordinatorGroupCommitter groupCommitter; // 协调器组提交器，可为空，用于批量提交优化

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露可变内部字段的警告
  public ConsensusCommit( // 构造函数，初始化共识提交事务管理器
      TransactionContext context, // 事务上下文参数，包含事务ID和状态信息
      CrudHandler crud, // 增删改查处理器参数
      CommitHandler commit, // 提交处理器参数
      ConsensusCommitOperationChecker operationChecker, // 操作检查器参数
      @Nullable CoordinatorGroupCommitter groupCommitter) { // 组提交器参数，可为空
    this.context = checkNotNull(context); // 初始化事务上下文，使用非空检查确保参数不为null
    this.crud = checkNotNull(crud); // 初始化增删改查处理器，使用非空检查确保参数不为null
    this.commit = checkNotNull(commit); // 初始化提交处理器，使用非空检查确保参数不为null
    this.operationChecker = operationChecker; // 初始化操作检查器
    this.groupCommitter = groupCommitter; // 初始化组提交器，可能为null
  }

  @Override // 重写父类方法
  public String getId() { // 获取事务ID的方法
    return context.transactionId; // 返回事务上下文中存储的事务ID
  }

  @Override // 重写父类方法
  public Optional<Result> get(Get get) throws CrudException { // 执行获取操作的方法，可能抛出增删改查异常
    get = copyAndSetTargetToIfNot(get); // 复制Get操作并设置目标表（如果尚未设置）

    try { // 开始异常捕获块
      operationChecker.check(get, context); // 使用操作检查器验证Get操作的有效性
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常包装为增删改查异常并抛出
    }

    return crud.get(get, context); // 调用增删改查处理器执行实际的获取操作，返回可选结果
  }

  @Override // 重写父类方法
  public List<Result> scan(Scan scan) throws CrudException { // 执行扫描操作的方法，可能抛出增删改查异常
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan操作并设置目标表（如果尚未设置）

    try { // 开始异常捕获块
      operationChecker.check(scan, context); // 使用操作检查器验证Scan操作的有效性
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常包装为增删改查异常并抛出
    }

    return crud.scan(scan, context); // 调用增删改查处理器执行实际的扫描操作，返回结果列表
  }

  @Override // 重写父类方法
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器的方法，用于流式扫描，可能抛出增删改查异常
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan操作并设置目标表（如果尚未设置）

    try { // 开始异常捕获块
      operationChecker.check(scan, context); // 使用操作检查器验证Scan操作的有效性
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常包装为增删改查异常并抛出
    }

    return crud.getScanner(scan, context); // 调用增删改查处理器获取扫描器对象，支持流式读取
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已废弃，从3.13.0版本开始，将在5.0.0版本移除
  @Deprecated // 标记为已废弃的方法
  @Override // 重写父类方法
  public void put(Put put) throws CrudException { // 执行写入操作的方法，可能抛出增删改查异常
    put = copyAndSetTargetToIfNot(put); // 复制Put操作并设置目标表（如果尚未设置）
    checkMutation(put); // 检查变更操作的有效性
    crud.put(put, context); // 调用增删改查处理器执行实际的写入操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已废弃，从3.13.0版本开始，将在5.0.0版本移除
  @Deprecated // 标记为已废弃的方法
  @Override // 重写父类方法
  public void put(List<Put> puts) throws CrudException { // 批量执行写入操作的方法，可能抛出增删改查异常
    checkArgument(!puts.isEmpty()); // 检查参数，确保Put列表不为空
    for (Put p : puts) { // 遍历Put列表
      put(p); // 对每个Put操作调用单个put方法
    }
  }

  @Override // 重写父类方法
  public void delete(Delete delete) throws CrudException { // 执行删除操作的方法，可能抛出增删改查异常
    delete = copyAndSetTargetToIfNot(delete); // 复制Delete操作并设置目标表（如果尚未设置）
    checkMutation(delete); // 检查变更操作的有效性
    crud.delete(delete, context); // 调用增删改查处理器执行实际的删除操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已废弃，从3.13.0版本开始，将在5.0.0版本移除
  @Deprecated // 标记为已废弃的方法
  @Override // 重写父类方法
  public void delete(List<Delete> deletes) throws CrudException { // 批量执行删除操作的方法，可能抛出增删改查异常
    checkArgument(!deletes.isEmpty()); // 检查参数，确保Delete列表不为空
    for (Delete d : deletes) { // 遍历Delete列表
      delete(d); // 对每个Delete操作调用单个delete方法
    }
  }

  @Override // 重写父类方法
  public void insert(Insert insert) throws CrudException { // 执行插入操作的方法，可能抛出增删改查异常
    insert = copyAndSetTargetToIfNot(insert); // 复制Insert操作并设置目标表（如果尚未设置）
    Put put = ConsensusCommitUtils.createPutForInsert(insert); // 将Insert操作转换为Put操作
    checkMutation(put); // 检查变更操作的有效性
    crud.put(put, context); // 调用增删改查处理器执行实际的写入操作
  }

  @Override // 重写父类方法
  public void upsert(Upsert upsert) throws CrudException { // 执行插入或更新操作的方法，可能抛出增删改查异常
    upsert = copyAndSetTargetToIfNot(upsert); // 复制Upsert操作并设置目标表（如果尚未设置）
    Put put = ConsensusCommitUtils.createPutForUpsert(upsert); // 将Upsert操作转换为Put操作
    checkMutation(put); // 检查变更操作的有效性
    crud.put(put, context); // 调用增删改查处理器执行实际的写入操作
  }

  @Override // 重写父类方法
  public void update(Update update) throws CrudException { // 执行更新操作的方法，可能抛出增删改查异常
    update = copyAndSetTargetToIfNot(update); // 复制Update操作并设置目标表（如果尚未设置）
    ScalarDbUtils.checkUpdate(update); // 使用工具类检查Update操作的有效性
    Put put = ConsensusCommitUtils.createPutForUpdate(update); // 将Update操作转换为Put操作
    checkMutation(put); // 检查变更操作的有效性
    try { // 开始异常捕获块
      crud.put(put, context); // 调用增删改查处理器执行实际的写入操作
    } catch (UnsatisfiedConditionException e) { // 捕获条件不满足异常
      if (update.getCondition().isPresent()) { // 如果Update操作指定了条件
        throw new UnsatisfiedConditionException( // 抛出条件不满足异常
            ConsensusCommitUtils.convertUnsatisfiedConditionExceptionMessageForUpdate( // 转换异常消息格式
                e, update.getCondition().get()), // 传入原始异常和条件
            getId()); // 传入事务ID
      }

      // If the condition is not specified, it means that the record does not exist. In this case, // 如果未指定条件，意味着记录不存在。在这种情况下，
      // we do nothing // 我们什么都不做
    }
  }

  @Override // 重写父类方法
  public void commit() throws CommitException, UnknownTransactionStatusException { // 提交事务的方法，可能抛出提交异常或未知事务状态异常
    if (!context.areAllScannersClosed()) { // 检查是否所有扫描器都已关闭
      throw new IllegalStateException(CoreError.CONSENSUS_COMMIT_SCANNER_NOT_CLOSED.buildMessage()); // 如果扫描器未关闭，抛出非法状态异常
    }

    // Execute implicit pre-read // 执行隐式预读
    try { // 开始异常捕获块
      crud.readIfImplicitPreReadEnabled(context); // 如果启用了隐式预读，则执行预读操作
    } catch (CrudConflictException e) { // 捕获增删改查冲突异常
      throw new CommitConflictException( // 抛出提交冲突异常
          CoreError.CONSENSUS_COMMIT_CONFLICT_OCCURRED_WHILE_IMPLICIT_PRE_READ.buildMessage( // 构建冲突消息
              e.getMessage()), // 传入原始异常消息
          e, // 传入原始异常
          getId()); // 传入事务ID
    } catch (CrudException e) { // 捕获增删改查异常
      throw new CommitException( // 抛出提交异常
          CoreError.CONSENSUS_COMMIT_EXECUTING_IMPLICIT_PRE_READ_FAILED.buildMessage( // 构建失败消息
              e.getMessage()), // 传入原始异常消息
          e, // 传入原始异常
          getId()); // 传入事务ID
    }

    try { // 开始异常捕获块
      crud.waitForRecoveryCompletionIfNecessary(context); // 如果需要，等待恢复操作完成
    } catch (CrudConflictException e) { // 捕获增删改查冲突异常
      throw new CommitConflictException(e.getMessage(), e, getId()); // 抛出提交冲突异常
    } catch (CrudException e) { // 捕获增删改查异常
      throw new CommitException(e.getMessage(), e, getId()); // 抛出提交异常
    }

    commit.commit(context); // 调用提交处理器执行两阶段提交
  }

  @Override // 重写父类方法
  public void rollback() { // 回滚事务的方法
    try { // 开始异常捕获块
      context.closeScanners(); // 关闭所有扫描器
    } catch (CrudException e) { // 捕获增删改查异常
      logger.warn("Failed to close the scanner. Transaction ID: {}", getId(), e); // 记录警告日志，包含事务ID和异常信息
    }

    if (groupCommitter != null && !context.readOnly) { // 如果组提交器不为null且事务不是只读的
      groupCommitter.remove(getId()); // 从组提交器中移除当前事务
    }
  }

  @VisibleForTesting // 标记为测试可见的方法
  TransactionContext getTransactionContext() { // 获取事务上下文的测试方法
    return context; // 返回事务上下文对象
  }

  @VisibleForTesting // 标记为测试可见的方法
  CrudHandler getCrudHandler() { // 获取增删改查处理器的测试方法
    return crud; // 返回增删改查处理器对象
  }

  @VisibleForTesting // 标记为测试可见的方法
  CommitHandler getCommitHandler() { // 获取提交处理器的测试方法
    return commit; // 返回提交处理器对象
  }

  @VisibleForTesting // 标记为测试可见的方法
  void waitForRecoveryCompletion() throws CrudException { // 等待恢复完成的测试方法，可能抛出增删改查异常
    crud.waitForRecoveryCompletion(context); // 调用增删改查处理器等待恢复完成
  }

  private void checkMutation(Mutation mutation) throws CrudException { // 检查变更操作有效性的私有方法，可能抛出增删改查异常
    try { // 开始异常捕获块
      operationChecker.check(mutation); // 使用操作检查器验证变更操作
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, getId()); // 将执行异常包装为增删改查异常并抛出
    }
  }
} // 类结束
