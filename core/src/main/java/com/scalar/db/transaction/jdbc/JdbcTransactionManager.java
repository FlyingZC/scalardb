package com.scalar.db.transaction.jdbc;

import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Inject;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Isolation;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Selection;
import com.scalar.db.api.SerializableStrategy;
import com.scalar.db.api.TransactionCrudOperable;
import com.scalar.db.api.TransactionState;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.common.AbstractDistributedTransactionManager;
import com.scalar.db.common.AbstractTransactionManagerCrudOperableScanner;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.ReadOnlyDistributedTransaction;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.common.checker.OperationChecker;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.TransactionNotFoundException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.storage.jdbc.JdbcAdmin;
import com.scalar.db.storage.jdbc.JdbcConfig;
import com.scalar.db.storage.jdbc.JdbcService;
import com.scalar.db.storage.jdbc.JdbcUtils;
import com.scalar.db.storage.jdbc.RdbEngineFactory;
import com.scalar.db.storage.jdbc.RdbEngineStrategy;
import com.scalar.db.util.ThrowableFunction;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.concurrent.ThreadSafe;
import org.apache.commons.dbcp2.BasicDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ThreadSafe // 标记此类为线程安全的，允许多线程并发访问
public class JdbcTransactionManager extends AbstractDistributedTransactionManager { // 基于JDBC的分布式事务管理器实现，通过数据库连接管理事务生命周期，继承自抽象事务管理器基类
  private static final Logger logger = LoggerFactory.getLogger(JdbcTransactionManager.class); // 日志记录器，用于输出事务管理相关的日志信息

  private final BasicDataSource dataSource; // 主数据源，用于执行常规数据库操作的事务连接池
  private final BasicDataSource tableMetadataDataSource; // 表元数据数据源，专门用于访问表元数据信息的连接池，与主数据源分离以提高管理效率
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，封装了不同数据库（MySQL、PostgreSQL等）的特定行为和SQL方言差异
  private final JdbcService jdbcService; // JDBC服务层，提供表元数据管理、操作检查和数据库操作的统一接口

  @Inject // 依赖注入注解，标记构造函数由Guice等DI框架自动调用并注入依赖
  public JdbcTransactionManager(DatabaseConfig databaseConfig) { // 构造函数，根据数据库配置初始化JDBC事务管理器，设置数据源、数据库引擎和服务组件
    super(databaseConfig); // 调用父类构造函数，初始化基础配置和属性
    JdbcConfig config = new JdbcConfig(databaseConfig); // 将通用数据库配置转换为JDBC专用配置

    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建数据库引擎策略，用于处理特定数据库的SQL方言和行为
    dataSource = JdbcUtils.initDataSource(config, rdbEngine, true); // 初始化主数据源，启用连接池管理数据库连接

    tableMetadataDataSource = JdbcUtils.initDataSourceForTableMetadata(config, rdbEngine); // 初始化表元数据专用数据源，与主数据源分离以优化元数据访问
    JdbcAdmin jdbcAdmin = new JdbcAdmin(tableMetadataDataSource, config); // 创建JDBC管理器，用于数据库schema和元数据操作
    TableMetadataManager tableMetadataManager = // 创建表元数据管理器，缓存表结构信息以提高性能
        new TableMetadataManager(jdbcAdmin, databaseConfig.getMetadataCacheExpirationTimeSecs());
    OperationChecker operationChecker = // 创建操作检查器，验证操作的有效性和完整性
        new OperationChecker(
            databaseConfig, tableMetadataManager, new StorageInfoProvider(jdbcAdmin));

    jdbcService = // 创建JDBC服务实例，整合元数据管理、操作检查和数据库引擎
        new JdbcService(
            tableMetadataManager, operationChecker, rdbEngine, databaseConfig.getScanFetchSize());
  }

  @VisibleForTesting // 标记为仅测试可见，用于单元测试中注入模拟对象
  JdbcTransactionManager( // 测试构造函数，允许直接注入所有依赖组件，便于单元测试和模拟
      DatabaseConfig databaseConfig, // 数据库配置对象
      BasicDataSource dataSource, // 主数据源
      BasicDataSource tableMetadataDataSource, // 表元数据数据源
      RdbEngineStrategy rdbEngine, // 数据库引擎策略
      JdbcService jdbcService) { // JDBC服务实例
    super(databaseConfig); // 调用父类构造函数
    this.dataSource = dataSource; // 设置主数据源
    this.tableMetadataDataSource = tableMetadataDataSource; // 设置表元数据数据源
    this.rdbEngine = rdbEngine; // 设置数据库引擎策略
    this.jdbcService = jdbcService; // 设置JDBC服务
  }

  @Override // 重写父类方法
  public DistributedTransaction begin() throws TransactionException { // 开始一个新的分布式事务，自动生成事务ID
    String txId = UUID.randomUUID().toString(); // 使用UUID生成唯一的事务ID
    return begin(txId, false); // 调用内部begin方法，传入事务ID和只读标志false
  }

  @Override // 重写父类方法
  public DistributedTransaction begin(String txId) throws TransactionException { // 使用指定ID开始一个可写的分布式事务
    return begin(txId, false); // 调用内部begin方法，传入指定的事务ID和只读标志false
  }

  @Override // 重写父类方法
  public DistributedTransaction beginReadOnly() throws TransactionException { // 开始一个新的只读分布式事务，自动生成事务ID
    String txId = UUID.randomUUID().toString(); // 使用UUID生成唯一的事务ID
    return begin(txId, true); // 调用内部begin方法，传入事务ID和只读标志true
  }

  @Override // 重写父类方法
  public DistributedTransaction beginReadOnly(String txId) throws TransactionException { // 使用指定ID开始一个只读分布式事务
    return begin(txId, true); // 调用内部begin方法，传入指定的事务ID和只读标志true
  }

  private DistributedTransaction begin(String txId, boolean readOnly) throws TransactionException { // 内部begin方法，根据事务ID和只读标志创建事务
    try { // 尝试开始事务
      Connection connection = dataSource.getConnection(); // 从数据源获取数据库连接

      DistributedTransaction transaction; // 声明分布式事务对象
      if (readOnly) { // 如果是只读事务
        rdbEngine.setConnectionToReadOnly(connection, true); // 设置连接为只读模式
        transaction = // 创建只读事务包装器
            new ReadOnlyDistributedTransaction(
                new JdbcTransaction(txId, jdbcService, connection, rdbEngine)); // 创建JDBC事务实例并包装为只读事务
      } else { // 如果是可写事务
        transaction = new JdbcTransaction(txId, jdbcService, connection, rdbEngine); // 创建标准的JDBC事务实例
      }

      getNamespace().ifPresent(transaction::withNamespace); // 如果配置了默认命名空间，设置到事务中
      getTable().ifPresent(transaction::withTable); // 如果配置了默认表名，设置到事务中
      return transaction; // 返回创建的事务对象
    } catch (SQLException e) { // 捕获SQL异常
      throw new TransactionException( // 抛出事务异常
          CoreError.JDBC_TRANSACTION_BEGINNING_TRANSACTION_FAILED.buildMessage(e.getMessage()), // 构建错误消息
          e, // 原始异常
          null); // 事务ID为null（因为事务未成功创建）
    }
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public DistributedTransaction start(Isolation isolation) throws TransactionException { // 已废弃：使用指定隔离级别开始事务（JDBC使用数据库默认隔离级别）
    return begin(); // 直接调用begin方法，忽略隔离级别参数
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public DistributedTransaction start(String txId, Isolation isolation) // 已废弃：使用指定ID和隔离级别开始事务
      throws TransactionException {
    return begin(txId); // 直接调用begin方法，忽略隔离级别参数
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public DistributedTransaction start(Isolation isolation, SerializableStrategy strategy) // 已废弃：使用指定隔离级别和序列化策略开始事务
      throws TransactionException {
    return begin(); // 直接调用begin方法，忽略隔离级别和序列化策略参数
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public DistributedTransaction start(SerializableStrategy strategy) throws TransactionException { // 已废弃：使用指定序列化策略开始事务
    return begin(); // 直接调用begin方法，忽略序列化策略参数
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public DistributedTransaction start(String txId, SerializableStrategy strategy) // 已废弃：使用指定ID和序列化策略开始事务
      throws TransactionException {
    return begin(txId); // 直接调用begin方法，忽略序列化策略参数
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public DistributedTransaction start( // 已废弃：使用指定ID、隔离级别和序列化策略开始事务
      String txId, Isolation isolation, SerializableStrategy strategy) throws TransactionException {
    return begin(txId); // 直接调用begin方法，忽略隔离级别和序列化策略参数
  }

  @Override // 重写父类方法
  public Optional<Result> get(Get get) throws CrudException, UnknownTransactionStatusException { // 执行get操作，在自动事务中查询单条记录
    return executeTransaction(t -> t.get(copyAndSetTargetToIfNot(get)), true); // 执行只读事务，调用事务的get方法
  }

  @Override // 重写父类方法
  public List<Result> scan(Scan scan) throws CrudException, UnknownTransactionStatusException { // 执行scan操作，在自动事务中查询多条记录
    return executeTransaction(t -> t.scan(copyAndSetTargetToIfNot(scan)), true); // 执行只读事务，调用事务的scan方法
  }

  @Override // 重写父类方法
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器，用于流式读取大量数据
    DistributedTransaction transaction; // 声明事务对象
    try { // 尝试开始只读事务
      transaction = beginReadOnly(); // 开始只读事务
    } catch (TransactionNotFoundException e) { // 捕获事务未找到异常
      throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD冲突异常
    } catch (TransactionException e) { // 捕获事务异常
      throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD异常
    }

    TransactionCrudOperable.Scanner scanner; // 声明扫描器对象
    try { // 尝试创建扫描器
      scanner = transaction.getScanner(copyAndSetTargetToIfNot(scan)); // 调用事务的getScanner方法创建扫描器
    } catch (CrudException e) { // 捕获CRUD异常
      rollbackTransaction(transaction); // 回滚事务
      throw e; // 重新抛出异常
    }

    return new AbstractTransactionManagerCrudOperableScanner() { // 返回抽象事务管理器CRUD操作扫描器的匿名实现

      private final AtomicBoolean closed = new AtomicBoolean(); // 原子布尔值，用于标记扫描器是否已关闭，保证线程安全

      @Override // 重写父类方法
      public Optional<Result> one() throws CrudException { // 获取下一条记录
        try { // 尝试读取
          return scanner.one(); // 调用底层扫描器的one方法
        } catch (CrudException e) { // 捕获CRUD异常
          closed.set(true); // 标记扫描器为已关闭

          try { // 尝试关闭底层扫描器
            scanner.close(); // 关闭底层扫描器
          } catch (CrudException ex) { // 捕获关闭异常
            e.addSuppressed(ex); // 将关闭异常作为抑制异常添加到主异常中
          }

          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }
      }

      @Override // 重写父类方法
      public List<Result> all() throws CrudException { // 获取所有剩余记录
        try { // 尝试读取
          return scanner.all(); // 调用底层扫描器的all方法
        } catch (CrudException e) { // 捕获CRUD异常
          closed.set(true); // 标记扫描器为已关闭

          try { // 尝试关闭底层扫描器
            scanner.close(); // 关闭底层扫描器
          } catch (CrudException ex) { // 捕获关闭异常
            e.addSuppressed(ex); // 将关闭异常作为抑制异常添加到主异常中
          }

          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }
      }

      @Override // 重写父类方法
      public void close() throws CrudException, UnknownTransactionStatusException { // 关闭扫描器并提交事务
        if (closed.get()) { // 如果扫描器已关闭
          return; // 直接返回，避免重复关闭
        }
        closed.set(true); // 标记扫描器为已关闭

        try { // 尝试关闭底层扫描器
          scanner.close(); // 关闭底层扫描器
        } catch (CrudException e) { // 捕获CRUD异常
          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }

        try { // 尝试提交事务
          transaction.commit(); // 提交事务
        } catch (CommitConflictException e) { // 捕获提交冲突异常
          rollbackTransaction(transaction); // 回滚事务
          throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD冲突异常
        } catch (UnknownTransactionStatusException e) { // 捕获未知事务状态异常
          throw e; // 重新抛出异常
        } catch (TransactionException e) { // 捕获事务异常
          rollbackTransaction(transaction); // 回滚事务
          throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD异常
        }
      }
    };
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public void put(Put put) throws CrudException, UnknownTransactionStatusException { // 已废弃：执行put操作，在自动事务中插入或更新记录
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.put(copyAndSetTargetToIfNot(put)); // 调用事务的put方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public void put(List<Put> puts) throws CrudException, UnknownTransactionStatusException { // 已废弃：批量执行put操作，在自动事务中插入或更新多条记录
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.put(copyAndSetTargetToIfNot(puts)); // 调用事务的批量put方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  @Override // 重写父类方法
  public void insert(Insert insert) throws CrudException, UnknownTransactionStatusException { // 执行insert操作，在自动事务中插入新记录
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.insert(copyAndSetTargetToIfNot(insert)); // 调用事务的insert方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  @Override // 重写父类方法
  public void upsert(Upsert upsert) throws CrudException, UnknownTransactionStatusException { // 执行upsert操作，在自动事务中插入或更新记录（存在则更新，不存在则插入）
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.upsert(copyAndSetTargetToIfNot(upsert)); // 调用事务的upsert方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  @Override // 重写父类方法
  public void update(Update update) throws CrudException, UnknownTransactionStatusException { // 执行update操作，在自动事务中更新现有记录
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.update(copyAndSetTargetToIfNot(update)); // 调用事务的update方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  @Override // 重写父类方法
  public void delete(Delete delete) throws CrudException, UnknownTransactionStatusException { // 执行delete操作，在自动事务中删除记录
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.delete(copyAndSetTargetToIfNot(delete)); // 调用事务的delete方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated // 标记为已废弃
  @Override // 重写父类方法
  public void delete(List<Delete> deletes) throws CrudException, UnknownTransactionStatusException { // 已废弃：批量执行delete操作，在自动事务中删除多条记录
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.delete(copyAndSetTargetToIfNot(deletes)); // 调用事务的批量delete方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  @Override // 重写父类方法
  public void mutate(List<? extends Mutation> mutations) // 执行mutate操作，在自动事务中执行混合变异操作（insert、update、delete等）
      throws CrudException, UnknownTransactionStatusException {
    executeTransaction( // 执行事务
        t -> { // 事务函数
          t.mutate(copyAndSetTargetToIfNot(mutations)); // 调用事务的mutate方法
          return null; // 返回null
        },
        false); // 标记为非只读事务
  }

  @Override // 重写父类方法
  public List<BatchResult> batch(List<? extends Operation> operations) // 执行batch操作，在自动事务中批量执行多个操作
      throws CrudException, UnknownTransactionStatusException {
    boolean readOnly = operations.stream().allMatch(o -> o instanceof Selection); // 判断是否所有操作都是查询操作
    return executeTransaction(t -> t.batch(operations), readOnly); // 执行事务，根据操作类型决定是否为只读事务
  }

  private <R> R executeTransaction( // 内部方法：执行事务的通用逻辑，处理事务的开始、执行、提交和异常处理
      ThrowableFunction<DistributedTransaction, R, TransactionException> throwableFunction, // 事务执行函数
      boolean readOnly) // 是否为只读事务
      throws CrudException, UnknownTransactionStatusException {
    DistributedTransaction transaction; // 声明事务对象
    try { // 尝试开始事务
      if (readOnly) { // 如果是只读事务
        transaction = beginReadOnly(); // 开始只读事务
      } else { // 如果是可写事务
        transaction = begin(); // 开始可写事务
      }
    } catch (TransactionNotFoundException e) { // 捕获事务未找到异常
      throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD冲突异常
    } catch (TransactionException e) { // 捕获事务异常
      throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD异常
    }

    try { // 尝试执行事务
      R result = throwableFunction.apply(transaction); // 执行事务函数，获取结果
      transaction.commit(); // 提交事务
      return result; // 返回结果
    } catch (CrudException e) { // 捕获CRUD异常
      rollbackTransaction(transaction); // 回滚事务
      throw e; // 重新抛出异常
    } catch (CommitConflictException e) { // 捕获提交冲突异常
      rollbackTransaction(transaction); // 回滚事务
      throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD冲突异常
    } catch (UnknownTransactionStatusException e) { // 捕获未知事务状态异常
      throw e; // 重新抛出异常
    } catch (TransactionException e) { // 捕获事务异常
      rollbackTransaction(transaction); // 回滚事务
      throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD异常
    }
  }

  private void rollbackTransaction(DistributedTransaction transaction) { // 内部方法：回滚事务，处理回滚失败的情况
    try { // 尝试回滚
      transaction.rollback(); // 调用事务的rollback方法
    } catch (RollbackException e) { // 捕获回滚异常
      logger.warn("Rolling back the transaction failed", e); // 记录警告日志，不重新抛出异常以保证程序继续执行
    }
  }

  @Override // 重写父类方法
  public TransactionState getState(String txId) { // 获取事务状态（JDBC不支持此操作）
    throw new UnsupportedOperationException( // 抛出不支持的操作异常
        CoreError.JDBC_TRANSACTION_GETTING_TRANSACTION_STATE_NOT_SUPPORTED.buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public TransactionState rollback(String txId) { // 回滚指定ID的事务（JDBC不支持此操作）
    throw new UnsupportedOperationException( // 抛出不支持的操作异常
        CoreError.JDBC_TRANSACTION_ROLLING_BACK_TRANSACTION_NOT_SUPPORTED.buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public void close() { // 关闭事务管理器，释放所有资源
    try { // 尝试关闭主数据源
      dataSource.close(); // 关闭主数据源，释放所有数据库连接
    } catch (SQLException e) { // 捕获SQL异常
      logger.warn("Failed to close the dataSource", e); // 记录警告日志
    }
    try { // 尝试关闭表元数据数据源
      tableMetadataDataSource.close(); // 关闭表元数据数据源，释放所有连接
    } catch (SQLException e) { // 捕获SQL异常
      logger.warn("Failed to close the table metadata dataSource", e); // 记录警告日志
    }
  }
}