package com.scalar.db.common;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.CrudOperable;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionUtils;
import com.scalar.db.util.ThrowableConsumer;
import com.scalar.db.util.ThrowableFunction;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TransactionExecutor { // 事务执行器，提供事务执行和重试机制的静态工具类，用于简化分布式事务的执行流程，包括事务的开始、执行、提交和回滚，以及冲突异常的自动重试

  private static final Logger logger = LoggerFactory.getLogger(TransactionExecutor.class); // 日志记录器，用于记录事务执行过程中的警告和错误信息

  private static final int DEFAULT_RETRY_INITIAL_INTERVAL_MILLIS = 100; // 默认重试初始间隔时间（毫秒），用于在事务冲突时设置第一次重试前的等待时间
  private static final int DEFAULT_RETRY_MAX_INTERVAL_MILLIS = 1000; // 默认重试最大间隔时间（毫秒），用于限制重试间隔的上限，避免重试间隔过长
  private static final int DEFAULT_RETRY_MULTIPLIER = 2; // 默认重试间隔乘数，用于计算每次重试后的间隔时间，实现指数退避策略
  private static final int DEFAULT_RETRY_MAX_RETRIES = 5; // 默认最大重试次数，用于限制事务冲突时的重试次数上限

  private TransactionExecutor() {} // 私有构造函数，防止实例化，该类为纯静态工具类

  public static <T> T execute( // 执行事务的核心方法，接收事务管理器和业务逻辑函数，返回业务逻辑的执行结果，处理事务的生命周期管理（开始、执行、提交、回滚）
      DistributedTransactionManager transactionManager, // 分布式事务管理器，用于创建和管理分布式事务
      ThrowableFunction<CrudOperable<?>, T, TransactionException> throwableFunction) // 业务逻辑函数，接收可执行CRUD操作的事务对象，执行具体的业务操作
      throws TransactionException { // 声明可能抛出事务异常，包括提交冲突、CRUD冲突、未知状态等异常
    if (SingleCrudOperationTransactionUtils.isSingleCrudOperationTransactionManager( // 判断是否为单CRUD操作事务管理器，单CRUD操作不需要事务管理，直接执行即可
        transactionManager)) {
      return throwableFunction.apply(transactionManager); // 如果是单CRUD操作事务管理器，直接应用业务逻辑函数到事务管理器并返回结果
    }

    DistributedTransaction transaction = null; // 初始化分布式事务对象为null，用于后续的事务生命周期管理
    try {
      transaction = transactionManager.begin(); // 开始一个新的事务，获取事务对象用于执行业务操作
      T result = throwableFunction.apply(transaction); // 执行业务逻辑函数，传入事务对象，获取业务执行结果
      transaction.commit(); // 提交事务，将业务操作持久化到存储中
      return result; // 返回业务逻辑的执行结果
    } catch (UnknownTransactionStatusException e) { // 捕获未知事务状态异常，表示事务状态无法确定
      // We don't need to rollback the transaction for UnknownTransactionStatusException // 对于未知事务状态异常，不需要回滚事务，因为状态未知可能已经提交成功
      throw e; // 重新抛出未知事务状态异常，由调用者处理
    } catch (Exception e) { // 捕获其他所有异常，包括CRUD冲突、提交冲突等
      if (transaction != null) { // 检查事务对象是否已创建，避免空指针异常
        rollback(transaction); // 如果事务已创建，执行回滚操作，撤销所有未提交的业务操作
      }

      throw e; // 重新抛出捕获的异常，由调用者处理
    }
  }

  public static void execute( // 执行事务的无返回值方法重载，接收事务管理器和业务逻辑消费者，用于不需要返回值的业务场景
      DistributedTransactionManager transactionManager, // 分布式事务管理器，用于创建和管理分布式事务
      ThrowableConsumer<CrudOperable<?>, TransactionException> throwableConsumer) // 业务逻辑消费者，接收可执行CRUD操作的事务对象，执行具体的业务操作
      throws TransactionException { // 声明可能抛出事务异常
    execute( // 调用有返回值的execute方法，将消费者转换为函数
        transactionManager,
        t -> {
          throwableConsumer.accept(t); // 接受事务对象，执行业务逻辑消费者
          return null; // 返回null，因为原始方法不需要返回值
        });
  }

  private static void rollback(DistributedTransaction transaction) { // 私有方法，执行事务回滚操作，用于在异常发生时撤销未提交的事务
    try {
      transaction.rollback(); // 调用事务对象的rollback方法，执行回滚操作
    } catch (RollbackException e) { // 捕获回滚异常，表示回滚操作本身失败
      logger.warn("Failed to rollback a transaction", e); // 记录警告日志，输出回滚失败的异常信息，但不中断流程
    }
  }

  public static <T> T executeWithRetries( // 执行带重试机制的事务方法，使用默认重试参数，在事务冲突时自动重试，提高事务成功率
      DistributedTransactionManager transactionManager, // 分布式事务管理器，用于创建和管理分布式事务
      ThrowableFunction<CrudOperable<?>, T, TransactionException> throwableFunction) // 业务逻辑函数，接收可执行CRUD操作的事务对象，执行具体的业务操作
      throws TransactionException { // 声明可能抛出事务异常
    return executeWithRetries( // 调用带完整重试参数的executeWithRetries方法，传入默认的重试配置
        transactionManager,
        throwableFunction,
        DEFAULT_RETRY_INITIAL_INTERVAL_MILLIS, // 使用默认的初始重试间隔100毫秒
        DEFAULT_RETRY_MAX_INTERVAL_MILLIS, // 使用默认的最大重试间隔1000毫秒
        DEFAULT_RETRY_MULTIPLIER, // 使用默认的重试间隔乘数2
        DEFAULT_RETRY_MAX_RETRIES); // 使用默认的最大重试次数5次
  }

  public static <T> T executeWithRetries( // 执行带重试机制的事务方法，使用自定义重试参数，在事务冲突时自动重试，提高事务成功率
      DistributedTransactionManager transactionManager, // 分布式事务管理器，用于创建和管理分布式事务
      ThrowableFunction<CrudOperable<?>, T, TransactionException> throwableFunction, // 业务逻辑函数，接收可执行CRUD操作的事务对象，执行具体的业务操作
      int retryInitialIntervalMillis, // 自定义重试初始间隔时间（毫秒），用于设置第一次重试前的等待时间
      int retryMaxIntervalMillis, // 自定义重试最大间隔时间（毫秒），用于限制重试间隔的上限
      int retryMultiplier, // 自定义重试间隔乘数，用于计算每次重试后的间隔时间
      int retryMaxRetries) // 自定义最大重试次数，用于限制事务冲突时的重试次数上限
      throws TransactionException { // 声明可能抛出事务异常
    TransactionException lastException; // 记录最后一次捕获的事务异常，用于在重试失败后抛出
    int interval = retryInitialIntervalMillis; // 初始化重试间隔时间为初始间隔，用于指数退避策略
    int attempt = 0; // 初始化尝试次数为0，用于跟踪当前重试次数
    while (true) { // 无限循环，直到事务执行成功或达到最大重试次数
      try {
        return execute(transactionManager, throwableFunction); // 尝试执行事务，如果成功则直接返回结果
      } catch (CrudConflictException | CommitConflictException e) { // 捕获CRUD冲突异常或提交冲突异常，表示事务执行过程中发生了并发冲突
        // Retry the transaction for the conflict exceptions // 对于冲突异常，执行重试逻辑
        lastException = e; // 记录当前异常，以便在重试失败后抛出
      }

      if (attempt++ >= retryMaxRetries) { // 检查尝试次数是否已达到最大重试次数，后置递增attempt
        break; // 如果达到最大重试次数，退出循环
      }

      logger.warn( // 记录警告日志，输出重试信息和当前异常
          "The transaction failed. Retrying after {} milliseconds... The current attempt count: {}.", // 日志消息模板
          interval, // 当前重试间隔时间
          attempt, // 当前尝试次数
          lastException); // 上一次捕获的异常

      Uninterruptibles.sleepUninterruptibly(interval, TimeUnit.MILLISECONDS); // 不可中断地休眠指定的毫秒数，实现重试间隔等待

      interval *= retryMultiplier; // 将间隔时间乘以乘数，实现指数退避策略
      if (interval > retryMaxIntervalMillis) { // 检查间隔时间是否超过最大间隔
        interval = retryMaxIntervalMillis; // 如果超过，将间隔时间限制为最大间隔
      }
    }

    logger.error("The transaction failed after {} retries.", retryMaxRetries, lastException); // 记录错误日志，输出重试失败信息和最后一次异常
    throw lastException; // 抛出最后一次捕获的异常，表示事务执行失败
  }

  public static void executeWithRetries( // 执行带重试机制的事务无返回值方法重载，使用默认重试参数，在事务冲突时自动重试
      DistributedTransactionManager transactionManager, // 分布式事务管理器，用于创建和管理分布式事务
      ThrowableConsumer<CrudOperable<?>, TransactionException> throwableConsumer) // 业务逻辑消费者，接收可执行CRUD操作的事务对象，执行具体的业务操作
      throws TransactionException { // 声明可能抛出事务异常
    executeWithRetries( // 调用带完整重试参数的executeWithRetries方法，传入默认的重试配置
        transactionManager,
        throwableConsumer,
        DEFAULT_RETRY_INITIAL_INTERVAL_MILLIS, // 使用默认的初始重试间隔100毫秒
        DEFAULT_RETRY_MAX_INTERVAL_MILLIS, // 使用默认的最大重试间隔1000毫秒
        DEFAULT_RETRY_MULTIPLIER, // 使用默认的重试间隔乘数2
        DEFAULT_RETRY_MAX_RETRIES); // 使用默认的最大重试次数5次
  }

  public static void executeWithRetries( // 执行带重试机制的事务无返回值方法重载，使用自定义重试参数，在事务冲突时自动重试
      DistributedTransactionManager transactionManager, // 分布式事务管理器，用于创建和管理分布式事务
      ThrowableConsumer<CrudOperable<?>, TransactionException> throwableConsumer, // 业务逻辑消费者，接收可执行CRUD操作的事务对象，执行具体的业务操作
      int retryInitialIntervalMillis, // 自定义重试初始间隔时间（毫秒），用于设置第一次重试前的等待时间
      int retryMaxIntervalMillis, // 自定义重试最大间隔时间（毫秒），用于限制重试间隔的上限
      int retryMultiplier, // 自定义重试间隔乘数，用于计算每次重试后的间隔时间
      int retryMaxRetries) // 自定义最大重试次数，用于限制事务冲突时的重试次数上限
      throws TransactionException { // 声明可能抛出事务异常
    executeWithRetries( // 调用有返回值的executeWithRetries方法，将消费者转换为函数
        transactionManager,
        t -> {
          throwableConsumer.accept(t); // 接受事务对象，执行业务逻辑消费者
          return null; // 返回null，因为原始方法不需要返回值
        },
        retryInitialIntervalMillis, // 传入自定义的初始重试间隔
        retryMaxIntervalMillis, // 传入自定义的最大重试间隔
        retryMultiplier, // 传入自定义的重试间隔乘数
        retryMaxRetries); // 传入自定义的最大重试次数
  }
}