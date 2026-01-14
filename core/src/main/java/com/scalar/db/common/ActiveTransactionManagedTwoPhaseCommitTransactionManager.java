package com.scalar.db.common; // 包声明，定义该类所在的包路径

import com.google.common.annotations.VisibleForTesting; // 导入Google的可见性测试注解
import com.scalar.db.api.Delete; // 导入删除操作API
import com.scalar.db.api.Get; // 导入获取操作API
import com.scalar.db.api.Insert; // 导入插入操作API
import com.scalar.db.api.Mutation; // 导入变更操作基类API
import com.scalar.db.api.Operation; // 导入操作基类API
import com.scalar.db.api.Put; // 导入写入操作API
import com.scalar.db.api.Result; // 导入查询结果API
import com.scalar.db.api.Scan; // 导入扫描操作API
import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入两阶段提交事务API
import com.scalar.db.api.TwoPhaseCommitTransactionManager; // 导入两阶段提交事务管理器API
import com.scalar.db.api.Update; // 导入更新操作API
import com.scalar.db.api.Upsert; // 导入插入或更新操作API
import com.scalar.db.exception.transaction.AbortException; // 导入事务中止异常
import com.scalar.db.exception.transaction.CommitException; // 导入事务提交异常
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD操作异常
import com.scalar.db.exception.transaction.PreparationException; // 导入事务准备阶段异常
import com.scalar.db.exception.transaction.RollbackException; // 导入事务回滚异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务通用异常
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入事务状态未知异常
import com.scalar.db.exception.transaction.ValidationException; // 导入事务验证异常
import com.scalar.db.util.ActiveExpiringMap; // 导入带过期功能的活跃Map工具类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs警告抑制注解
import java.util.Iterator; // 导入迭代器接口
import java.util.List; // 导入列表接口
import java.util.Optional; // 导入可选值容器类
import java.util.concurrent.atomic.AtomicReference; // 导入原子引用类，用于线程安全的引用更新
import java.util.function.BiConsumer; // 导入双参数消费者函数式接口
import javax.annotation.Nonnull; // 导入非空注解
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类

@ThreadSafe // 标识该类是线程安全的，支持多线程并发访问
public class ActiveTransactionManagedTwoPhaseCommitTransactionManager // 活跃事务管理的两阶段提交事务管理器，负责管理和追踪活跃事务的生命周期及过期处理
    extends DecoratedTwoPhaseCommitTransactionManager { // 继承装饰器模式的两阶段提交事务管理器，增强其功能

  private static final long TRANSACTION_EXPIRATION_INTERVAL_MILLIS = 1000; // 事务过期检查间隔时间（毫秒），每秒检查一次事务是否过期

  private static final Logger logger = // 定义日志记录器实例，用于记录该类的运行时日志信息
      LoggerFactory.getLogger(ActiveTransactionManagedTwoPhaseCommitTransactionManager.class); // 使用工厂方法创建当前类的日志记录器

  private final ActiveExpiringMap<String, ActiveTransaction> activeTransactions; // 存储活跃事务的Map，键为事务ID，值为活跃事务对象，支持自动过期清理

  private final AtomicReference<BiConsumer<String, TwoPhaseCommitTransaction>> // 原子引用包装的事务过期处理器，确保线程安全的处理器更新
      transactionExpirationHandler = // 定义事务过期处理器的原子引用变量
          new AtomicReference<>( // 创建原子引用实例并初始化默认处理器
              (id, t) -> { // 默认的过期处理逻辑：接收事务ID和事务对象
                try { // 尝试执行事务回滚操作
                  t.rollback(); // 调用事务的回滚方法，撤销所有未提交的变更
                } catch (Exception e) { // 捕获回滚过程中可能出现的异常
                  logger.warn("Rollback failed. Transaction ID: {}", id, e); // 记录回滚失败的警告日志，包含事务ID和异常信息
                }
              });

  public ActiveTransactionManagedTwoPhaseCommitTransactionManager( // 构造函数，初始化活跃事务管理器
      TwoPhaseCommitTransactionManager transactionManager, // 底层实际的两阶段提交事务管理器实例
      long activeTransactionManagementExpirationTimeMillis) { // 活跃事务管理的过期时间（毫秒）
    super(transactionManager); // 调用父类构造函数，传入底层事务管理器
    activeTransactions = // 初始化活跃事务Map
        new ActiveExpiringMap<>( // 创建带过期功能的Map实例
            activeTransactionManagementExpirationTimeMillis, // 设置事务的过期时间长度
            TRANSACTION_EXPIRATION_INTERVAL_MILLIS, // 设置过期检查的时间间隔
            (id, t) -> { // 定义事务过期时的回调处理逻辑
              logger.warn("The transaction is expired. Transaction ID: {}", id); // 记录事务过期的警告日志
              transactionExpirationHandler.get().accept(id, t); // 调用当前设置的过期处理器处理过期事务
            });
  }

  @Override // 重写父类方法，提供自定义的事务过期处理器设置功能
  public void setTransactionExpirationHandler( // 设置事务过期处理器的公共方法
      BiConsumer<String, TwoPhaseCommitTransaction> handler) { // 接收一个双参数消费者作为处理器
    transactionExpirationHandler.set(handler); // 原子地更新事务过期处理器引用
  }

  private void add(ActiveTransaction transaction) throws TransactionException { // 将活跃事务添加到管理器中的私有方法
    if (activeTransactions.putIfAbsent(transaction.getId(), transaction).isPresent()) { // 原子性地尝试插入事务，如果已存在则返回旧值
      transaction.rollback(); // 如果事务ID已存在，回滚当前事务以避免冲突
      throw new TransactionException( // 抛出事务异常，表明事务已存在
          CoreError.TRANSACTION_ALREADY_EXISTS.buildMessage(), transaction.getId()); // 构建并传递错误消息和事务ID
    }
  }

  private void remove(String transactionId) { // 从管理器中移除指定事务的私有方法
    activeTransactions.remove(transactionId); // 根据事务ID从活跃事务Map中移除对应的事务
  }

  @Override // 重写父类方法，在事务开始或启动时进行装饰
  protected TwoPhaseCommitTransaction decorateTransactionOnBeginOrStart( // 装饰事务对象的保护方法
      TwoPhaseCommitTransaction transaction) throws TransactionException { // 接收原始事务对象
    return new ActiveTransaction(transaction); // 返回包装后的活跃事务对象，增加生命周期管理功能
  }

  @Override // 重写父类方法，加入已存在的事务
  public TwoPhaseCommitTransaction join(String txId) throws TransactionException { // 加入指定ID的事务
    if (activeTransactions.containsKey(txId)) { // 检查活跃事务Map中是否已存在该事务ID
      return resume(txId); // 如果存在，则恢复并返回该活跃事务
    }
    return new ActiveTransaction(super.join(txId)); // 如果不存在，则调用父类加入事务并包装为活跃事务返回
  }

  @Override // 重写父类方法，恢复指定事务
  public TwoPhaseCommitTransaction resume(String txId) throws TransactionNotFoundException { // 恢复指定ID的事务
    return activeTransactions // 从活跃事务Map中查找并返回事务
        .get(txId) // 根据事务ID获取事务对象
        .orElseThrow( // 如果不存在则抛出异常
            () -> // 使用lambda表达式创建异常实例
                new TransactionNotFoundException( // 抛出事务未找到异常
                    CoreError.TRANSACTION_NOT_FOUND.buildMessage(), txId)); // 构建并传递错误消息和事务ID
  }

  /**
   * The methods of this class are synchronized to be thread-safe because the rollback() method may
   * be called from the expiration handler in a different thread while other methods are being
   * executed. // 该类的方法使用同步机制保证线程安全，因为rollback()方法可能在其他线程执行过期处理器时被调用
   */
  @VisibleForTesting // 标注该类为测试可见，允许测试类直接访问
  class ActiveTransaction extends DecoratedTwoPhaseCommitTransaction { // 活跃事务内部类，包装原始事务并添加同步控制

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露内部表示的警告
    private ActiveTransaction(TwoPhaseCommitTransaction transaction) throws TransactionException { // 活跃事务的私有构造函数
      super(transaction); // 调用父类构造函数，传入原始事务对象
      add(this); // 将当前活跃事务添加到管理器的活跃事务Map中
    }

    @Override // 重写父类方法，执行获取操作
    public synchronized Optional<Result> get(Get get) throws CrudException { // 同步方法，执行Get操作并返回可选结果
      return super.get(get); // 调用父类的get方法执行实际的获取操作
    }

    @Override // 重写父类方法，执行扫描操作
    public synchronized List<Result> scan(Scan scan) throws CrudException { // 同步方法，执行Scan操作并返回结果列表
      return super.scan(scan); // 调用父类的scan方法执行实际的扫描操作
    }

    @Override // 重写父类方法，获取扫描器对象
    public synchronized Scanner getScanner(Scan scan) throws CrudException { // 同步方法，获取扫描器用于流式读取数据
      Scanner scanner = super.getScanner(scan); // 调用父类方法获取原始扫描器对象
      return new Scanner() { // 返回匿名内部类实现的扫描器，确保每次操作都同步
        @Override // 重写Scanner接口方法，获取单个结果
        public Optional<Result> one() throws CrudException { // 获取扫描结果中的第一个元素
          synchronized (ActiveTransaction.this) { // 在活跃事务对象上同步，确保线程安全
            return scanner.one(); // 调用原始扫描器的one方法获取单个结果
          }
        }

        @Override // 重写Scanner接口方法，获取所有结果
        public List<Result> all() throws CrudException { // 获取扫描结果中的所有元素
          synchronized (ActiveTransaction.this) { // 在活跃事务对象上同步，确保线程安全
            return scanner.all(); // 调用原始扫描器的all方法获取所有结果
          }
        }

        @Override // 重写Scanner接口方法，关闭扫描器
        public void close() throws CrudException { // 关闭扫描器并释放相关资源
          synchronized (ActiveTransaction.this) { // 在活跃事务对象上同步，确保线程安全
            scanner.close(); // 调用原始扫描器的close方法关闭扫描器
          }
        }

        @Nonnull // 标注返回值不能为null
        @Override // 重写Scanner接口方法，获取结果迭代器
        public Iterator<Result> iterator() { // 获取用于遍历结果的迭代器
          synchronized (ActiveTransaction.this) { // 在活跃事务对象上同步，确保线程安全
            return scanner.iterator(); // 调用原始扫描器的iterator方法获取迭代器
          }
        }
      };
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标注该方法已过时，将在5.0.0版本移除
    @Deprecated // 标注该方法为已弃用
    @Override // 重写父类方法，执行单个Put操作
    public synchronized void put(Put put) throws CrudException { // 同步方法，执行单个Put写入操作
      super.put(put); // 调用父类的put方法执行实际的写入操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标注该方法已过时，将在5.0.0版本移除
    @Deprecated // 标注该方法为已弃用
    @Override // 重写父类方法，执行批量Put操作
    public synchronized void put(List<Put> puts) throws CrudException { // 同步方法，执行批量Put写入操作
      super.put(puts); // 调用父类的put方法执行实际的批量写入操作
    }

    @Override // 重写父类方法，执行Delete操作
    public synchronized void delete(Delete delete) throws CrudException { // 同步方法，执行Delete删除操作
      super.delete(delete); // 调用父类的delete方法执行实际的删除操作
    }

    /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 标注该方法已过时，将在5.0.0版本移除
    @Deprecated // 标注该方法为已弃用
    @Override // 重写父类方法，执行批量Delete操作
    public synchronized void delete(List<Delete> deletes) throws CrudException { // 同步方法，执行批量Delete删除操作
      super.delete(deletes); // 调用父类的delete方法执行实际的批量删除操作
    }

    @Override // 重写父类方法，执行Insert操作
    public synchronized void insert(Insert insert) throws CrudException { // 同步方法，执行Insert插入操作
      super.insert(insert); // 调用父类的insert方法执行实际的插入操作
    }

    @Override // 重写父类方法，执行Upsert操作
    public synchronized void upsert(Upsert upsert) throws CrudException { // 同步方法，执行Upsert插入或更新操作
      super.upsert(upsert); // 调用父类的upsert方法执行实际的插入或更新操作
    }

    @Override // 重写父类方法，执行Update操作
    public synchronized void update(Update update) throws CrudException { // 同步方法，执行Update更新操作
      super.update(update); // 调用父类的update方法执行实际的更新操作
    }

    @Override // 重写父类方法，执行批量Mutation操作
    public synchronized void mutate(List<? extends Mutation> mutations) throws CrudException { // 同步方法，执行批量变更操作
      super.mutate(mutations); // 调用父类的mutate方法执行实际的批量变更操作
    }

    @Override // 重写父类方法，执行批量Operation操作
    public synchronized List<BatchResult> batch(List<? extends Operation> operations) // 同步方法，执行批量混合操作
        throws CrudException { // 可能抛出CRUD异常
      return super.batch(operations); // 调用父类的batch方法执行实际的批量操作并返回批量结果
    }

    @Override // 重写父类方法，执行事务准备阶段
    public synchronized void prepare() throws PreparationException { // 同步方法，执行两阶段提交的准备阶段
      super.prepare(); // 调用父类的prepare方法执行实际的准备操作
    }

    @Override // 重写父类方法，执行事务验证
    public synchronized void validate() throws ValidationException { // 同步方法，验证事务的一致性
      super.validate(); // 调用父类的validate方法执行实际的验证操作
    }

    @Override // 重写父类方法，提交事务
    public synchronized void commit() throws CommitException, UnknownTransactionStatusException { // 同步方法，提交事务完成
      super.commit(); // 调用父类的commit方法执行实际的提交操作
      remove(getId()); // 从活跃事务Map中移除当前已完成的事务
    }

    @Override // 重写父类方法，回滚事务
    public synchronized void rollback() throws RollbackException { // 同步方法，回滚事务撤销所有变更
      try { // 使用try-finally确保事务一定被移除
        super.rollback(); // 调用父类的rollback方法执行实际的回滚操作
      } finally { // 无论回滚成功或失败都执行finally块
        remove(getId()); // 从活跃事务Map中移除当前已回滚的事务
      }
    }

    @Override // 重写父类方法，中止事务
    public synchronized void abort() throws AbortException { // 同步方法，强制中止事务
      try { // 使用try-finally确保事务一定被移除
        super.abort(); // 调用父类的abort方法执行实际的中止操作
      } finally { // 无论中止成功或失败都执行finally块
        remove(getId()); // 从活跃事务Map中移除当前已中止的事务
      }
    }
  }
}