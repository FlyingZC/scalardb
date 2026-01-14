package com.scalar.db.common;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.exception.transaction.AbortException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.TransactionNotFoundException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.util.ActiveExpiringMap;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ThreadSafe
public class ActiveTransactionManagedDistributedTransactionManager // 线程安全的分布式事务管理器装饰器，负责管理活跃事务的生命周期，包括事务过期检测和自动回滚
    extends DecoratedDistributedTransactionManager { // 继承自装饰器基类，为分布式事务管理器添加活跃事务管理功能

  private static final long TRANSACTION_EXPIRATION_INTERVAL_MILLIS = 1000; // 事务过期检查的时间间隔，单位毫秒，每1秒检查一次是否有事务过期

  private static final Logger logger = // 使用SLF4J日志记录器，用于记录事务管理过程中的重要事件和错误信息
      LoggerFactory.getLogger(ActiveTransactionManagedDistributedTransactionManager.class); // 获取当前类的日志记录器实例

  private final ActiveExpiringMap<String, ActiveTransaction> activeTransactions; // 活跃事务映射表，使用事务ID作为键，ActiveTransaction对象作为值，支持自动过期清理

  private final AtomicReference<BiConsumer<String, DistributedTransaction>> // 原子引用包装的事务过期处理器，保证线程安全地更新和获取处理器
      transactionExpirationHandler = // 默认的过期处理器：当事务过期时尝试回滚事务
          new AtomicReference<>( // 创建原子引用实例，初始化默认的过期处理逻辑
              (id, t) -> { // BiConsumer函数，接收事务ID和事务对象作为参数
                try { // 尝试执行回滚操作
                  t.rollback(); // 调用事务的回滚方法
                } catch (Exception e) { // 捕获回滚过程中可能出现的异常
                  logger.warn("Rollback failed. Transaction ID: {}", id, e); // 记录回滚失败的警告日志，包含事务ID和异常堆栈
                }
              });

  public ActiveTransactionManagedDistributedTransactionManager( // 构造函数，初始化活跃事务管理器
      DistributedTransactionManager transactionManager, // 被装饰的底层分布式事务管理器，用于实际执行事务操作
      long activeTransactionManagementExpirationTimeMillis) { // 活跃事务的过期时间，单位毫秒，超过此时间未提交的事务将被自动回滚
    super(transactionManager); // 调用父类构造函数，初始化装饰器基类
    activeTransactions = // 初始化活跃事务映射表，设置过期时间和检查间隔
        new ActiveExpiringMap<>( // 创建具有自动过期功能的映射表
            activeTransactionManagementExpirationTimeMillis, // 设置事务过期时间阈值
            TRANSACTION_EXPIRATION_INTERVAL_MILLIS, // 设置过期检查的时间间隔
            (id, t) -> { // 过期回调函数，当事务过期时被调用
              logger.warn("The transaction is expired. Transaction ID: {}", id); // 记录事务过期的警告日志
              transactionExpirationHandler.get().accept(id, t); // 调用当前配置的过期处理器处理过期事务
            });
  }

  @Override
  public void setTransactionExpirationHandler(BiConsumer<String, DistributedTransaction> handler) { // 设置自定义的事务过期处理器，允许用户覆盖默认的回滚行为
    transactionExpirationHandler.set(handler); // 使用原子引用的set方法线程安全地更新处理器
  }

  private void add(ActiveTransaction transaction) throws TransactionException { // 将活跃事务添加到管理器中，使用putIfAbsent保证原子性
    if (activeTransactions.putIfAbsent(transaction.getId(), transaction).isPresent()) { // 如果事务ID已存在，说明有重复的事务ID
      transaction.rollback(); // 回滚当前事务以避免状态不一致
      throw new TransactionException( // 抛出事务异常，提示事务已存在
          CoreError.TRANSACTION_ALREADY_EXISTS.buildMessage(), transaction.getId()); // 使用预定义的错误消息构建异常
    }
  }

  private void remove(String transactionId) { // 从活跃事务映射表中移除指定ID的事务
    activeTransactions.remove(transactionId); // 根据事务ID删除映射条目，释放资源
  }

  @Override
  protected DistributedTransaction decorateTransactionOnBeginOrStart( // 装饰新开始的事务，将其包装为活跃事务
      DistributedTransaction transaction) throws TransactionException { // 接收原始事务对象，返回装饰后的事务对象
    return new ActiveTransaction(transaction); // 创建ActiveTransaction实例包装原始事务，自动添加到活跃事务管理器
  }

  @Override
  public DistributedTransaction join(String txId) throws TransactionNotFoundException { // 加入一个已存在的事务，实际上是resume方法的别名
    return resume(txId); // 直接调用resume方法获取事务对象
  }

  @Override
  public DistributedTransaction resume(String txId) throws TransactionNotFoundException { // 恢复一个已存在的事务，允许继续执行事务操作
    return activeTransactions // 从活跃事务映射表中查找指定ID的事务
        .get(txId) // 获取事务ID对应的Optional包装的ActiveTransaction对象
        .orElseThrow( // 如果事务不存在，抛出TransactionNotFoundException异常
            () -> // 使用lambda表达式创建异常实例
                new TransactionNotFoundException( // 创建事务未找到异常
                    CoreError.TRANSACTION_NOT_FOUND.buildMessage(), txId)); // 使用预定义的错误消息和事务ID构建异常
  }

  /**
   * The methods of this class are synchronized to be thread-safe because the rollback() method may
   * be called from the expiration handler in a different thread while other methods are being
   * executed.
   */
  @VisibleForTesting // 可见的测试类，允许单元测试直接访问此内部类
  class ActiveTransaction extends DecoratedDistributedTransaction { // 活跃事务装饰器，为事务对象添加线程安全和生命周期管理功能

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露内部引用
    private ActiveTransaction(DistributedTransaction transaction) throws TransactionException { // 私有构造函数，只能由外部管理类创建
      super(transaction); // 调用父类构造函数，包装原始事务对象
      add(this); // 将当前活跃事务添加到管理器的映射表中
    }

    @Override
    public synchronized Optional<Result> get(Get get) throws CrudException { // 同步的get方法，执行点查询操作，保证线程安全
      return super.get(get); // 调用父类的get方法执行实际的查询操作
    }

    @Override
    public synchronized List<Result> scan(Scan scan) throws CrudException { // 同步的scan方法，执行范围扫描操作，保证线程安全
      return super.scan(scan); // 调用父类的scan方法执行实际的扫描操作
    }

    @Override
    public synchronized Scanner getScanner(Scan scan) throws CrudException { // 同步的getScanner方法，获取扫描器对象用于流式读取
      Scanner scanner = super.getScanner(scan); // 调用父类方法获取原始扫描器
      return new Scanner() { // 返回一个线程安全的扫描器包装器，所有操作都同步到ActiveTransaction实例
        @Override
        public Optional<Result> one() throws CrudException { // 获取单个结果的方法
          synchronized (ActiveTransaction.this) { // 在ActiveTransaction实例上同步，防止与回滚等操作并发
            return scanner.one(); // 调用原始扫描器的one方法
          }
        }

        @Override
        public List<Result> all() throws CrudException { // 获取所有结果的方法
          synchronized (ActiveTransaction.this) { // 在ActiveTransaction实例上同步
            return scanner.all(); // 调用原始扫描器的all方法
          }
        }

        @Override
        public void close() throws CrudException { // 关闭扫描器的方法
          synchronized (ActiveTransaction.this) { // 在ActiveTransaction实例上同步
            scanner.close(); // 调用原始扫描器的close方法
          }
        }

        @Nonnull
        @Override
        public Iterator<Result> iterator() { // 获取迭代器的方法
          synchronized (ActiveTransaction.this) { // 在ActiveTransaction实例上同步
            return scanner.iterator(); // 调用原始扫描器的iterator方法
          }
        }
      };
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
    @Deprecated
    @Override
    public synchronized void put(Put put) throws CrudException { // 同步的put方法，执行插入操作，已废弃，建议使用mutate方法
      super.put(put); // 调用父类的put方法执行实际的插入操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
    @Deprecated
    @Override
    public synchronized void put(List<Put> puts) throws CrudException { // 同步的批量put方法，执行批量插入操作，已废弃
      super.put(puts); // 调用父类的批量put方法执行实际的批量插入操作
    }

    @Override
    public synchronized void delete(Delete delete) throws CrudException { // 同步的delete方法，执行删除操作，保证线程安全
      super.delete(delete); // 调用父类的delete方法执行实际的删除操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
    @Deprecated
    @Override
    public synchronized void delete(List<Delete> deletes) throws CrudException { // 同步的批量delete方法，执行批量删除操作，已废弃
      super.delete(deletes); // 调用父类的批量delete方法执行实际的批量删除操作
    }

    @Override
    public synchronized void insert(Insert insert) throws CrudException { // 同步的insert方法，执行插入操作，保证线程安全
      super.insert(insert); // 调用父类的insert方法执行实际的插入操作
    }

    @Override
    public synchronized void upsert(Upsert upsert) throws CrudException { // 同步的upsert方法，执行更新或插入操作，保证线程安全
      super.upsert(upsert); // 调用父类的upsert方法执行实际的更新或插入操作
    }

    @Override
    public synchronized void update(Update update) throws CrudException { // 同步的update方法，执行更新操作，保证线程安全
      super.update(update); // 调用父类的update方法执行实际的更新操作
    }

    @Override
    public synchronized void mutate(List<? extends Mutation> mutations) throws CrudException { // 同步的mutate方法，执行批量变更操作，支持多种Mutation类型
      super.mutate(mutations); // 调用父类的mutate方法执行实际的批量变更操作
    }

    @Override
    public synchronized List<BatchResult> batch(List<? extends Operation> operations) // 同步的batch方法，执行批量操作，返回批量结果
        throws CrudException { // 可能抛出CRUD操作异常
      return super.batch(operations); // 调用父类的batch方法执行实际的批量操作
    }

    @Override
    public synchronized void commit() throws CommitException, UnknownTransactionStatusException { // 同步的commit方法，提交事务，保证线程安全
      super.commit(); // 调用父类的commit方法执行实际的提交操作
      remove(getId()); // 从活跃事务映射表中移除当前事务，释放资源
    }

    @Override
    public synchronized void rollback() throws RollbackException { // 同步的rollback方法，回滚事务，保证线程安全
      try { // 使用try-finally确保事务一定会被移除
        super.rollback(); // 调用父类的rollback方法执行实际的回滚操作
      } finally { // 无论回滚成功或失败都会执行
        remove(getId()); // 从活跃事务映射表中移除当前事务，释放资源
      }
    }

    @Override
    public synchronized void abort() throws AbortException { // 同步的abort方法，中止事务，保证线程安全
      try { // 使用try-finally确保事务一定会被移除
        super.abort(); // 调用父类的abort方法执行实际的中止操作
      } finally { // 无论中止成功或失败都会执行
        remove(getId()); // 从活跃事务映射表中移除当前事务，释放资源
      }
    }
  }
}
