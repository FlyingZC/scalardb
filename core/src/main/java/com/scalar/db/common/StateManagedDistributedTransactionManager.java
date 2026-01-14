package com.scalar.db.common; // 定义包名，该类属于com.scalar.db.common包

import com.google.common.annotations.VisibleForTesting; // 导入Google的VisibleForTesting注解，用于标记测试可见的成员
import com.scalar.db.api.Delete; // 导入Delete操作类，用于删除数据
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口
import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口
import com.scalar.db.api.Get; // 导入Get操作类，用于获取数据
import com.scalar.db.api.Insert; // 导入Insert操作类，用于插入数据
import com.scalar.db.api.Mutation; // 导入Mutation接口，表示数据变更操作
import com.scalar.db.api.Operation; // 导入Operation接口，表示数据库操作
import com.scalar.db.api.Put; // 导入Put操作类，用于插入或更新数据
import com.scalar.db.api.Result; // 导入Result类，表示操作结果
import com.scalar.db.api.Scan; // 导入Scan操作类，用于扫描数据
import com.scalar.db.api.Update; // 导入Update操作类，用于更新数据
import com.scalar.db.api.Upsert; // 导入Upsert操作类，用于插入或更新数据
import com.scalar.db.exception.transaction.AbortException; // 导入事务中止异常
import com.scalar.db.exception.transaction.CommitException; // 导入事务提交异常
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD操作异常
import com.scalar.db.exception.transaction.RollbackException; // 导入事务回滚异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入事务状态未知异常
import java.util.List; // 导入List集合类
import java.util.Optional; // 导入Optional类，用于可能为空的值
import javax.annotation.concurrent.ThreadSafe; // 导入ThreadSafe注解，标记类为线程安全

@ThreadSafe // 标注该类为线程安全，允许多线程并发访问
public class StateManagedDistributedTransactionManager // 状态管理的分布式事务管理器类，用于管理事务状态并确保正确的调用序列
    extends DecoratedDistributedTransactionManager { // 继承装饰器分布式事务管理器，采用装饰器模式增强功能

  public StateManagedDistributedTransactionManager( // 构造函数，创建状态管理的分布式事务管理器实例
      DistributedTransactionManager transactionManager) { // 参数：被装饰的底层事务管理器
    super(transactionManager); // 调用父类构造函数，传入底层事务管理器进行装饰
  }

  @Override // 重写父类方法
  protected DistributedTransaction decorateTransactionOnBeginOrStart( // 在事务开始或启动时装饰事务对象
      DistributedTransaction transaction) { // 参数：需要被装饰的原始事务对象
    return new StateManagedTransaction(transaction); // 返回一个新的状态管理事务对象，包装原始事务以添加状态管理功能
  }

  /**
   * This class is to unify the call sequence of the transaction object. It doesn't care about the
   * potential inconsistency between the status field on JVM memory and the underlying persistent
   * layer.
   */
  @VisibleForTesting // 标注该类在测试中可见
  static class StateManagedTransaction extends DecoratedDistributedTransaction { // 状态管理事务内部类，用于统一事务对象的调用序列，不关心JVM内存状态与持久层的潜在不一致性

    private enum Status { // 定义事务状态枚举，表示事务可能的状态
      ACTIVE, // 活跃状态，事务正在进行中
      COMMITTED, // 已提交状态，事务已成功提交
      COMMIT_FAILED, // 提交失败状态，事务提交尝试失败
      ROLLED_BACK // 已回滚状态，事务已回滚
    }

    private Status status; // 事务状态字段，记录当前事务的状态

    @VisibleForTesting // 标注构造函数在测试中可见
    StateManagedTransaction(DistributedTransaction transaction) { // 构造函数，创建状态管理事务实例
      super(transaction); // 调用父类构造函数，传入被装饰的原始事务对象
      status = Status.ACTIVE; // 初始化事务状态为活跃状态
    }

    @Override // 重写父类方法
    public Optional<Result> get(Get get) throws CrudException { // 执行Get操作获取数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      return super.get(get); // 调用父类的get方法执行实际的数据获取操作
    }

    @Override // 重写父类方法
    public List<Result> scan(Scan scan) throws CrudException { // 执行Scan操作扫描数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      return super.scan(scan); // 调用父类的scan方法执行实际的数据扫描操作
    }

    @Override // 重写父类方法
    public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器对象用于流式扫描数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      return super.getScanner(scan); // 调用父类的getScanner方法获取实际的扫描器对象
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
    @Deprecated // 标注该方法已过时，从3.13.0版本开始，将在5.0.0版本移除
    @Override // 重写父类方法
    public void put(Put put) throws CrudException { // 执行Put操作插入或更新单个数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.put(put); // 调用父类的put方法执行实际的插入或更新操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
    @Deprecated // 标注该方法已过时，从3.13.0版本开始，将在5.0.0版本移除
    @Override // 重写父类方法
    public void put(List<Put> puts) throws CrudException { // 执行Put操作批量插入或更新数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.put(puts); // 调用父类的put方法执行实际的批量插入或更新操作
    }

    @Override // 重写父类方法
    public void delete(Delete delete) throws CrudException { // 执行Delete操作删除单个数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.delete(delete); // 调用父类的delete方法执行实际的删除操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
    @Deprecated // 标注该方法已过时，从3.13.0版本开始，将在5.0.0版本移除
    @Override // 重写父类方法
    public void delete(List<Delete> deletes) throws CrudException { // 执行Delete操作批量删除数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.delete(deletes); // 调用父类的delete方法执行实际的批量删除操作
    }

    @Override // 重写父类方法
    public void insert(Insert insert) throws CrudException { // 执行Insert操作插入单个数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.insert(insert); // 调用父类的insert方法执行实际的插入操作
    }

    @Override // 重写父类方法
    public void upsert(Upsert upsert) throws CrudException { // 执行Upsert操作插入或更新单个数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.upsert(upsert); // 调用父类的upsert方法执行实际的插入或更新操作
    }

    @Override // 重写父类方法
    public void update(Update update) throws CrudException { // 执行Update操作更新单个数据
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.update(update); // 调用父类的update方法执行实际的更新操作
    }

    @Override // 重写父类方法
    public void mutate(List<? extends Mutation> mutations) throws CrudException { // 执行批量变更操作
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      super.mutate(mutations); // 调用父类的mutate方法执行实际的批量变更操作
    }

    @Override // 重写父类方法
    public List<BatchResult> batch(List<? extends Operation> operations) throws CrudException { // 执行批量操作
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      return super.batch(operations); // 调用父类的batch方法执行实际的批量操作并返回结果
    }

    @Override // 重写父类方法
    public void commit() throws CommitException, UnknownTransactionStatusException { // 提交事务
      checkIfActive(); // 检查事务是否处于活跃状态，否则抛出异常
      try { // 开始try块，捕获提交过程中的异常
        super.commit(); // 调用父类的commit方法执行实际的提交操作
        status = Status.COMMITTED; // 提交成功，将状态设置为已提交
      } catch (Exception e) { // 捕获提交过程中的异常
        status = Status.COMMIT_FAILED; // 提交失败，将状态设置为提交失败
        throw e; // 重新抛出异常，让调用者处理
      }
    }

    @Override // 重写父类方法
    public void rollback() throws RollbackException { // 回滚事务
      if (status == Status.ROLLED_BACK) { // 检查事务是否已经回滚
        return; // 如果已经回滚，直接返回，避免重复回滚
      }
      if (status == Status.COMMITTED) { // 检查事务是否已经提交
        throw new IllegalStateException( // 抛出非法状态异常，因为已提交的事务不能回滚
            CoreError.TRANSACTION_ALREADY_COMMITTED.buildMessage(status)); // 构建错误消息，说明事务已提交
      }
      try { // 开始try块，确保状态一定会被更新
        super.rollback(); // 调用父类的rollback方法执行实际的回滚操作
      } finally { // finally块确保状态一定会被更新
        status = Status.ROLLED_BACK; // 将状态设置为已回滚
      }
    }

    @Override // 重写父类方法
    public void abort() throws AbortException { // 中止事务
      if (status == Status.ROLLED_BACK) { // 检查事务是否已经回滚
        return; // 如果已经回滚，直接返回，避免重复中止
      }
      if (status == Status.COMMITTED) { // 检查事务是否已经提交
        throw new IllegalStateException( // 抛出非法状态异常，因为已提交的事务不能中止
            CoreError.TRANSACTION_ALREADY_COMMITTED.buildMessage(status)); // 构建错误消息，说明事务已提交
      }
      try { // 开始try块，确保状态一定会被更新
        super.abort(); // 调用父类的abort方法执行实际的中止操作
      } finally { // finally块确保状态一定会被更新
        status = Status.ROLLED_BACK; // 将状态设置为已回滚
      }
    }

    private void checkIfActive() { // 检查事务是否处于活跃状态的私有方法
      if (status != Status.ACTIVE) { // 检查状态是否为活跃状态
        throw new IllegalStateException(CoreError.TRANSACTION_NOT_ACTIVE.buildMessage(status)); // 如果不是活跃状态，抛出非法状态异常，说明事务不活跃
      }
    }
  }
}
