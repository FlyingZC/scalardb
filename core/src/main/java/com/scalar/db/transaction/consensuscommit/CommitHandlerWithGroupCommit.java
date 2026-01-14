package com.scalar.db.transaction.consensuscommit; // 定义包路径，该类位于共识提交事务处理模块中

import static com.google.common.base.Preconditions.checkNotNull; // 静态导入，用于参数非空检查

import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.exception.transaction.CommitConflictException; // 导入提交冲突异常
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常
import com.scalar.db.transaction.consensuscommit.Coordinator.State; // 导入协调器状态内部类
import com.scalar.db.util.groupcommit.Emittable; // 导入可发射接口，用于组提交
import com.scalar.db.util.groupcommit.GroupCommitConflictException; // 导入组提交冲突异常
import com.scalar.db.util.groupcommit.GroupCommitException; // 导入组提交异常
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制警告
import java.util.List; // 导入List集合接口
import java.util.stream.Collectors; // 导入流收集工具类
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂

@ThreadSafe // 标记该类为线程安全的，允许多线程并发调用
public class CommitHandlerWithGroupCommit extends CommitHandler { // 带组提交功能的提交处理器类，继承自基础提交处理器，用于实现事务状态的批量提交优化
  private static final Logger logger = LoggerFactory.getLogger(CommitHandlerWithGroupCommit.class); // 日志记录器，用于记录该类的运行时信息
  private final CoordinatorGroupCommitter groupCommitter; // 组提交协调器，负责管理事务的批量提交逻辑，将多个事务的状态合并后一次性写入协调器

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露可变内部状态的警告
  public CommitHandlerWithGroupCommit( // 构造函数，初始化带组提交功能的事务提交处理器
      DistributedStorage storage, // 分布式存储实例，用于实际的数据读写操作
      Coordinator coordinator, // 协调器实例，负责管理事务的元数据和状态
      TransactionTableMetadataManager tableMetadataManager, // 事务表元数据管理器，管理表的元数据信息
      ParallelExecutor parallelExecutor, // 并行执行器，用于并发执行多个操作
      MutationsGrouper mutationsGrouper, // 变更分组器，将变更操作按分区或表进行分组
      boolean coordinatorWriteOmissionOnReadOnlyEnabled, // 是否启用只读事务省略协调器写入的标志
      boolean onePhaseCommitEnabled, // 是否启用一阶段提交的标志
      CoordinatorGroupCommitter groupCommitter) { // 组提交协调器实例，用于批量提交事务状态
    super( // 调用父类CommitHandler的构造函数进行初始化
        storage, // 传递分布式存储实例
        coordinator, // 传递协调器实例
        tableMetadataManager, // 传递事务表元数据管理器
        parallelExecutor, // 传递并行执行器
        mutationsGrouper, // 传递变更分组器
        coordinatorWriteOmissionOnReadOnlyEnabled, // 传递只读事务省略标志
        onePhaseCommitEnabled); // 传递一阶段提交启用标志
    checkNotNull(groupCommitter); // 检查组提交协调器参数是否为null，若为null则抛出NPE
    // The methods of this emitter will be called via GroupCommitter.ready().
    groupCommitter.setEmitter(new Emitter(coordinator)); // 创建并设置发射器实例，发射器中的方法会在组提交准备就绪时被回调调用
    this.groupCommitter = groupCommitter; // 保存组提交协调器实例到成员变量
  }

  @Override // 重写父类的commit方法
  public void commit(TransactionContext context) // 提交事务的主入口方法，处理事务的完整提交流程
      throws CommitException, UnknownTransactionStatusException { // 可能抛出提交异常或未知事务状态异常
    if (!context.readOnly // 如果事务不是只读事务
        && !context.snapshot.hasWritesOrDeletes() // 且快照中没有写操作或删除操作
        && coordinatorWriteOmissionOnReadOnlyEnabled) { // 且启用了只读事务省略协调器写入功能
      cancelGroupCommitIfNeeded(context.transactionId); // 取消该事务的组提交，因为该事务实际上没有实际的数据变更，无需提交状态到协调器
    }

    super.commit(context); // 调用父类的commit方法执行标准的提交流程
  }

  @Override // 重写父类的canOnePhaseCommit方法
  boolean canOnePhaseCommit(TransactionContext context) throws CommitException { // 判断是否可以执行一阶段提交，减少协调器交互次数
    try { // 尝试执行父类的一阶段提交判断逻辑
      return super.canOnePhaseCommit(context); // 调用父类方法判断是否可以一阶段提交
    } catch (CommitException e) { // 如果在判断过程中发生提交异常
      cancelGroupCommitIfNeeded(context.transactionId); // 取消该事务的组提交，清理相关资源
      throw e; // 重新抛出异常给调用者处理
    }
  }

  @Override // 重写父类的onePhaseCommitRecords方法
  void onePhaseCommitRecords(TransactionContext context) // 执行一阶段提交，将事务记录直接提交到存储
      throws CommitConflictException, UnknownTransactionStatusException { // 可能抛出提交冲突异常或未知事务状态异常
    cancelGroupCommitIfNeeded(context.transactionId); // 取消组提交，因为一阶段提交不需要通过组提交机制
    super.onePhaseCommitRecords(context); // 调用父类方法执行实际的一阶段提交操作
  }

  @Override // 重写父类的onFailureBeforeCommit方法
  protected void onFailureBeforeCommit(TransactionContext context) // 在提交前发生失败时的回调处理
  {
    cancelGroupCommitIfNeeded(context.transactionId); // 取消该事务的组提交，清理相关资源，防止资源泄漏
  }

  private void commitStateViaGroupCommit(TransactionContext context) // 通过组提交机制提交事务状态到协调器，将多个事务的状态合并后批量写入
      throws CommitConflictException, UnknownTransactionStatusException { // 可能抛出提交冲突异常或未知事务状态异常
    String id = context.transactionId; // 获取事务ID，用于后续的日志记录和异常处理
    try { // 尝试执行组提交操作
      // Group commit the state by internally calling `groupCommitState()` via the emitter.
      groupCommitter.ready(id, context); // 将事务标记为准备就绪，等待组提交协调器批量处理，内部会通过发射器调用实际的提交逻辑
      logger.debug( // 记录调试日志
          "Transaction {} is committed successfully at {}", id, System.currentTimeMillis()); // 输出事务提交成功的时间和事务ID
    } catch (GroupCommitConflictException e) { // 捕获组提交冲突异常，表示与其他事务发生冲突
      cancelGroupCommitIfNeeded(id); // 取消该事务的组提交，清理相关资源
      // Throw a proper exception from this method if needed.
      handleCommitConflict(context, e); // 处理提交冲突，将组提交冲突转换为标准的提交冲突异常
    } catch (GroupCommitException e) { // 捕获组提交异常，表示组提交过程中发生错误
      cancelGroupCommitIfNeeded(id); // 取消该事务的组提交，清理相关资源
      Throwable cause = e.getCause(); // 获取异常的根因
      if (cause instanceof CoordinatorConflictException) { // 如果根因是协调器冲突异常
        // Throw a proper exception from this method if needed.
        handleCommitConflict(context, (CoordinatorConflictException) cause); // 处理协调器冲突，转换为标准的提交冲突异常
      } else { // 如果是其他类型的异常
        // Failed to access the coordinator state. The state is unknown.
        throw new UnknownTransactionStatusException("Coordinator status is unknown", cause, id); // 抛出未知事务状态异常，因为无法确定协调器的实际状态
      }
    } catch (Exception e) { // 捕获其他未预期的异常
      // This is an unexpected exception, but clean up resources just in case.
      cancelGroupCommitIfNeeded(id); // 取消该事务的组提交，清理相关资源，防止资源泄漏
      throw new AssertionError("Group commit unexpectedly failed. TransactionID: " + id, e); // 抛出断言错误，表示发生了不应该出现的异常
    }
  }

  private void cancelGroupCommitIfNeeded(String id) { // 如果需要，取消指定事务的组提交，从组提交协调器中移除该事务
    try { // 尝试执行取消操作
      groupCommitter.remove(id); // 从组提交协调器中移除指定ID的事务
    } catch (Exception e) { // 捕获取消过程中可能发生的异常
      logger.warn( // 记录警告日志
          "Unexpectedly failed to remove the snapshot ID from the group committer. ID: {}", id); // 输出移除操作失败的警告信息和事务ID
    }
  }

  @Override // 重写父类的commitState方法
  public void commitState(TransactionContext context) // 提交事务状态到协调器
      throws CommitConflictException, UnknownTransactionStatusException { // 可能抛出提交冲突异常或未知事务状态异常
    commitStateViaGroupCommit(context); // 通过组提交机制提交事务状态，利用批量提交优化性能
  }

  @Override // 重写父类的abortState方法
  public TransactionState abortState(String id) throws UnknownTransactionStatusException { // 中止事务，将事务状态设置为已中止
    cancelGroupCommitIfNeeded(id); // 取消该事务的组提交，清理相关资源
    return super.abortState(id); // 调用父类方法执行实际的中止操作
  }

  private static class Emitter implements Emittable<String, String, TransactionContext> { // 发射器内部类，实现Emittable接口，用于在组提交准备就绪时执行实际的提交操作
    private final Coordinator coordinator; // 协调器实例，用于实际写入事务状态

    public Emitter(Coordinator coordinator) { // 发射器构造函数
      this.coordinator = coordinator; // 保存协调器实例到成员变量
    }

    @Override // 实现Emittable接口的emitNormalGroup方法
    public void emitNormalGroup(String parentId, List<TransactionContext> contexts) // 发射普通组，将多个事务的状态合并后一次性提交到协调器
        throws CoordinatorException { // 可能抛出协调器异常
      if (contexts.isEmpty()) { // 如果事务上下文列表为空
        // This means all buffered transactions were manually rolled back. Nothing to do.
        return; // 直接返回，无需执行任何操作，因为所有缓冲的事务都已被手动回滚
      }

      // These transactions are contained in a normal group that has multiple transactions.
      // Therefore, the transaction states should be put together in Coordinator.State.
      List<String> transactionIds = // 提取所有事务的ID列表
          contexts.stream().map(c -> c.transactionId).collect(Collectors.toList()); // 使用流式处理从上下文列表中提取事务ID

      coordinator.putStateForGroupCommit( // 调用协调器的批量提交方法
          parentId, transactionIds, TransactionState.COMMITTED, System.currentTimeMillis()); // 将父组ID、事务ID列表、已提交状态和时间戳写入协调器

      logger.debug( // 记录调试日志
          "Transaction {} (parent ID) is committed successfully at {}", // 输出提交成功的日志信息
          parentId, // 父组ID
          System.currentTimeMillis()); // 当前时间戳
    }

    @Override // 实现Emittable接口的emitDelayedGroup方法
    public void emitDelayedGroup(String fullId, TransactionContext context) // 发射延迟组，处理单个事务的提交，当事务无法加入普通组时使用
        throws CoordinatorException { // 可能抛出协调器异常
      // This transaction is contained in a delayed group that has only a single transaction.
      // Therefore, the transaction state can be committed as if it's a normal commit (not a
      // group commit).
      coordinator.putState(new State(fullId, TransactionState.COMMITTED)); // 将事务状态直接写入协调器，就像普通提交一样，不使用批量提交

      logger.debug( // 记录调试日志
          "Transaction {} is committed successfully at {}", fullId, System.currentTimeMillis()); // 输出提交成功的日志信息和时间戳
    }
  }
}
