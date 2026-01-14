package com.scalar.db.common; // 包声明，定义该类所属的包

import com.google.common.annotations.VisibleForTesting; // 导入Google的可见性测试注解
import com.scalar.db.api.Delete; // 导入删除操作API
import com.scalar.db.api.Get; // 导入获取操作API
import com.scalar.db.api.Insert; // 导入插入操作API
import com.scalar.db.api.Mutation; // 导入变更操作基类API
import com.scalar.db.api.Operation; // 导入操作基类API
import com.scalar.db.api.Put; // 导入放置操作API
import com.scalar.db.api.Result; // 导入结果API
import com.scalar.db.api.Scan; // 导入扫描操作API
import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入两阶段提交事务API
import com.scalar.db.api.TwoPhaseCommitTransactionManager; // 导入两阶段提交事务管理器API
import com.scalar.db.api.Update; // 导入更新操作API
import com.scalar.db.api.Upsert; // 导入更新或插入操作API
import com.scalar.db.exception.transaction.AbortException; // 导入中止异常
import com.scalar.db.exception.transaction.CommitException; // 导入提交异常
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD操作异常
import com.scalar.db.exception.transaction.PreparationException; // 导入准备阶段异常
import com.scalar.db.exception.transaction.RollbackException; // 导入回滚异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常
import com.scalar.db.exception.transaction.ValidationException; // 导入验证异常
import java.util.List; // 导入Java集合列表接口
import java.util.Optional; // 导入Java可选值容器
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解

@ThreadSafe // 声明该类是线程安全的
public class StateManagedTwoPhaseCommitTransactionManager // 状态管理的两阶段提交事务管理器，用于统一事务对象的调用序列，通过装饰器模式管理事务状态
    extends DecoratedTwoPhaseCommitTransactionManager { // 继承装饰型两阶段提交事务管理器

  public StateManagedTwoPhaseCommitTransactionManager( // 构造函数，创建状态管理的两阶段提交事务管理器实例
      TwoPhaseCommitTransactionManager transactionManager) { // 参数：底层两阶段提交事务管理器
    super(transactionManager); // 调用父类构造函数，传入底层事务管理器
  }

  @Override // 重写父类方法
  protected TwoPhaseCommitTransaction decorateTransactionOnBeginOrStart( // 装饰事务对象，在事务开始或启动时调用
      TwoPhaseCommitTransaction transaction) { // 参数：原始两阶段提交事务对象
    return new StateManagedTransaction(transaction); // 返回：创建并返回状态管理的事务对象包装器
  }

  /**
   * This class is to unify the call sequence of the transaction object. It doesn't care about the // 该类用于统一事务对象的调用序列，不关心JVM内存中的状态字段与底层持久化层之间的潜在不一致性
   * potential inconsistency between the status field on JVM memory and the underlying persistent // 潜在的不一致性
   * layer. // 底层持久化层
   */
  @VisibleForTesting // 标记为测试可见
  static class StateManagedTransaction extends DecoratedTwoPhaseCommitTransaction { // 状态管理的事务类，继承装饰型两阶段提交事务，用于管理事务生命周期状态

    private enum Status { // 私有枚举，定义事务的所有可能状态
      ACTIVE, // 活跃状态，事务已创建但未准备
      PREPARED, // 已准备状态，事务已执行prepare操作
      PREPARE_FAILED, // 准备失败状态，prepare操作执行失败
      VALIDATED, // 已验证状态，事务已执行validate操作
      VALIDATION_FAILED, // 验证失败状态，validate操作执行失败
      COMMITTED, // 已提交状态，事务已成功提交
      COMMIT_FAILED, // 提交失败状态，commit操作执行失败
      ROLLED_BACK // 已回滚状态，事务已回滚
    }

    private Status status; // 私有成员变量，存储当前事务状态

    @VisibleForTesting // 标记为测试可见
    StateManagedTransaction(TwoPhaseCommitTransaction transaction) { // 构造函数，创建状态管理的事务实例
      super(transaction); // 调用父类构造函数，传入底层事务对象
      status = Status.ACTIVE; // 初始化事务状态为活跃状态
    }

    @Override // 重写父类方法
    public Optional<Result> get(Get get) throws CrudException { // 执行获取操作，返回可选的结果对象
      checkIfActive(); // 检查事务是否处于活跃状态
      return super.get(get); // 调用父类方法执行实际的获取操作
    }

    @Override // 重写父类方法
    public List<Result> scan(Scan scan) throws CrudException { // 执行扫描操作，返回结果列表
      checkIfActive(); // 检查事务是否处于活跃状态
      return super.scan(scan); // 调用父类方法执行实际的扫描操作
    }

    @Override // 重写父类方法
    public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器对象，用于流式读取结果
      checkIfActive(); // 检查事务是否处于活跃状态
      return super.getScanner(scan); // 调用父类方法获取实际的扫描器对象
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已弃用，自3.13.0版本起，将在5.0.0版本中移除
    @Deprecated // 标记为已弃用的方法
    @Override // 重写父类方法
    public void put(Put put) throws CrudException { // 执行放置操作，已弃用
      checkIfActive(); // 检查事务是否处于活跃状态
      super.put(put); // 调用父类方法执行实际的放置操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已弃用，自3.13.0版本起，将在5.0.0版本中移除
    @Deprecated // 标记为已弃用的方法
    @Override // 重写父类方法
    public void put(List<Put> puts) throws CrudException { // 执行批量放置操作，已弃用
      checkIfActive(); // 检查事务是否处于活跃状态
      super.put(puts); // 调用父类方法执行实际的批量放置操作
    }

    @Override // 重写父类方法
    public void delete(Delete delete) throws CrudException { // 执行删除操作
      checkIfActive(); // 检查事务是否处于活跃状态
      super.delete(delete); // 调用父类方法执行实际的删除操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已弃用，自3.13.0版本起，将在5.0.0版本中移除
    @Deprecated // 标记为已弃用的方法
    @Override // 重写父类方法
    public void delete(List<Delete> deletes) throws CrudException { // 执行批量删除操作，已弃用
      checkIfActive(); // 检查事务是否处于活跃状态
      super.delete(deletes); // 调用父类方法执行实际的批量删除操作
    }

    @Override // 重写父类方法
    public void insert(Insert insert) throws CrudException { // 执行插入操作
      checkIfActive(); // 检查事务是否处于活跃状态
      super.insert(insert); // 调用父类方法执行实际的插入操作
    }

    @Override // 重写父类方法
    public void upsert(Upsert upsert) throws CrudException { // 执行更新或插入操作
      checkIfActive(); // 检查事务是否处于活跃状态
      super.upsert(upsert); // 调用父类方法执行实际的更新或插入操作
    }

    @Override // 重写父类方法
    public void update(Update update) throws CrudException { // 执行更新操作
      checkIfActive(); // 检查事务是否处于活跃状态
      super.update(update); // 调用父类方法执行实际的更新操作
    }

    @Override // 重写父类方法
    public void mutate(List<? extends Mutation> mutations) throws CrudException { // 执行批量变更操作
      checkIfActive(); // 检查事务是否处于活跃状态
      super.mutate(mutations); // 调用父类方法执行实际的批量变更操作
    }

    @Override // 重写父类方法
    public List<BatchResult> batch(List<? extends Operation> operations) throws CrudException { // 执行批量操作，返回批量结果列表
      checkIfActive(); // 检查事务是否处于活跃状态
      return super.batch(operations); // 调用父类方法执行实际的批量操作
    }

    @Override // 重写父类方法
    public void prepare() throws PreparationException { // 执行准备阶段操作，两阶段提交的第一阶段
      checkIfActive(); // 检查事务是否处于活跃状态
      try { // 尝试执行准备操作
        super.prepare(); // 调用父类方法执行实际的准备操作
        status = Status.PREPARED; // 准备成功，更新状态为已准备
      } catch (Exception e) { // 捕获准备过程中发生的异常
        status = Status.PREPARE_FAILED; // 准备失败，更新状态为准备失败
        throw e; // 重新抛出异常
      }
    }

    @Override // 重写父类方法
    public void validate() throws ValidationException { // 执行验证操作，验证事务的一致性
      if (status != Status.PREPARED) { // 检查事务状态是否为已准备
        throw new IllegalStateException(CoreError.TRANSACTION_NOT_PREPARED.buildMessage(status)); // 如果不是已准备状态，抛出非法状态异常
      }

      try { // 尝试执行验证操作
        super.validate(); // 调用父类方法执行实际的验证操作
        status = Status.VALIDATED; // 验证成功，更新状态为已验证
      } catch (Exception e) { // 捕获验证过程中发生的异常
        status = Status.VALIDATION_FAILED; // 验证失败，更新状态为验证失败
        throw e; // 重新抛出异常
      }
    }

    @Override // 重写父类方法
    public void commit() throws CommitException, UnknownTransactionStatusException { // 执行提交操作，两阶段提交的第二阶段
      if (status != Status.PREPARED && status != Status.VALIDATED) { // 检查事务状态是否为已准备或已验证
        throw new IllegalStateException( // 如果不是已准备或已验证状态，抛出非法状态异常
            CoreError.TRANSACTION_NOT_PREPARED_OR_VALIDATED.buildMessage(status)); // 构建错误消息
      }

      try { // 尝试执行提交操作
        super.commit(); // 调用父类方法执行实际的提交操作
        status = Status.COMMITTED; // 提交成功，更新状态为已提交
      } catch (Exception e) { // 捕获提交过程中发生的异常
        status = Status.COMMIT_FAILED; // 提交失败，更新状态为提交失败
        throw e; // 重新抛出异常
      }
    }

    @Override // 重写父类方法
    public void rollback() throws RollbackException { // 执行回滚操作，撤销事务的所有修改
      if (status == Status.ROLLED_BACK) { // 检查事务状态是否为已回滚
        return; // 如果已回滚，直接返回，避免重复回滚
      }
      if (status == Status.COMMITTED) { // 检查事务状态是否为已提交
        throw new IllegalStateException( // 如果已提交，抛出非法状态异常，因为已提交的事务不能回滚
            CoreError.TRANSACTION_ALREADY_COMMITTED.buildMessage(status)); // 构建错误消息
      }
      try { // 尝试执行回滚操作
        super.rollback(); // 调用父类方法执行实际的回滚操作
      } finally { // 无论是否发生异常都执行
        status = Status.ROLLED_BACK; // 更新状态为已回滚
      }
    }

    @Override // 重写父类方法
    public void abort() throws AbortException { // 执行中止操作，强制终止事务
      if (status == Status.ROLLED_BACK) { // 检查事务状态是否为已回滚
        return; // 如果已回滚，直接返回，避免重复中止
      }
      if (status == Status.COMMITTED) { // 检查事务状态是否为已提交
        throw new IllegalStateException( // 如果已提交，抛出非法状态异常，因为已提交的事务不能中止
            CoreError.TRANSACTION_ALREADY_COMMITTED.buildMessage(status)); // 构建错误消息
      }
      try { // 尝试执行中止操作
        super.abort(); // 调用父类方法执行实际的中止操作
      } finally { // 无论是否发生异常都执行
        status = Status.ROLLED_BACK; // 更新状态为已回滚
      }
    }

    private void checkIfActive() { // 私有方法，检查事务是否处于活跃状态
      if (status != Status.ACTIVE) { // 检查当前状态是否为活跃状态
        throw new IllegalStateException(CoreError.TRANSACTION_NOT_ACTIVE.buildMessage(status)); // 如果不是活跃状态，抛出非法状态异常
      }
    }
  }
}