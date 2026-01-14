package com.scalar.db.transaction.consensuscommit;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Strings;
import com.google.inject.Inject;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Selection;
import com.scalar.db.api.TransactionCrudOperable;
import com.scalar.db.api.TransactionState;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.common.AbstractDistributedTransactionManager;
import com.scalar.db.common.AbstractTransactionManagerCrudOperableScanner;
import com.scalar.db.common.ReadOnlyDistributedTransaction;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.VirtualTableInfoManager;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.transaction.consensuscommit.Coordinator.State;
import com.scalar.db.util.ThrowableFunction;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ThreadSafe
public class ConsensusCommitManager extends AbstractDistributedTransactionManager { // 共识提交管理器，负责管理基于共识提交协议的分布式事务，是ScalarDB框架中实现分布式事务协调的核心类，通过Coordinator协调多个分区的事务提交，支持隔离级别控制和故障恢复
  private static final Logger logger = LoggerFactory.getLogger(ConsensusCommitManager.class); // 日志记录器，用于记录事务执行过程中的关键信息和异常
  private final DistributedStorage storage; // 底层分布式存储接口，用于执行实际的读写操作
  private final DistributedStorageAdmin admin; // 底层分布式存储管理接口，用于表结构管理和元数据查询
  private final TransactionTableMetadataManager tableMetadataManager; // 事务表元数据管理器，负责缓存和管理表的元数据信息（如分区键、聚类键等）
  private final Coordinator coordinator; // 事务协调器，负责协调分布式事务的两阶段提交，维护事务状态和元数据
  private final ParallelExecutor parallelExecutor; // 并行执行器，用于并行执行多个操作以提高性能
  private final RecoveryExecutor recoveryExecutor; // 恢复执行器，负责处理故障恢复和事务状态检查
  private final CrudHandler crud; // CRUD操作处理器，负责处理事务内的增删改查操作
  protected final CommitHandler commit; // 提交处理器，负责处理事务的提交逻辑，包括两阶段提交和组提交
  private final Isolation isolation; // 隔离级别，定义事务之间的隔离程度（如SERIALIZABLE、SNAPSHOT等）
  private final ConsensusCommitOperationChecker operationChecker; // 操作验证器，用于验证操作是否符合表结构和约束
  @Nullable private final CoordinatorGroupCommitter groupCommitter; // 组提交器，可选组件，用于将多个事务合并提交以提高吞吐量

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  @Inject
  public ConsensusCommitManager(
      DistributedStorage storage, DistributedStorageAdmin admin, DatabaseConfig databaseConfig) { // 主构造函数，通过依赖注入的方式创建ConsensusCommitManager实例，初始化所有必要的组件
    super(databaseConfig); // 调用父类构造函数，传入数据库配置
    this.storage = storage; // 保存分布式存储接口引用
    this.admin = admin; // 保存分布式存储管理接口引用
    ConsensusCommitConfig config = new ConsensusCommitConfig(databaseConfig); // 从数据库配置中提取共识提交相关配置
    coordinator = new Coordinator(storage, config); // 创建事务协调器，用于协调分布式事务的提交
    parallelExecutor = new ParallelExecutor(config); // 创建并行执行器，用于并行执行操作
    tableMetadataManager =
        new TransactionTableMetadataManager(
            admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建表元数据管理器，使用配置的缓存过期时间
    RecoveryHandler recovery = new RecoveryHandler(storage, coordinator, tableMetadataManager); // 创建恢复处理器，用于处理事务恢复
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 创建恢复执行器，封装恢复逻辑
    groupCommitter = CoordinatorGroupCommitter.from(config).orElse(null); // 根据配置创建组提交器，如果未启用则返回null
    crud =
        new CrudHandler(
            storage,
            recoveryExecutor,
            tableMetadataManager,
            config.isIncludeMetadataEnabled(),
            parallelExecutor); // 创建CRUD操作处理器，整合存储、恢复和元数据管理
    StorageInfoProvider storageInfoProvider = new StorageInfoProvider(admin); // 创建存储信息提供器，用于获取存储相关信息
    commit = createCommitHandler(config, storageInfoProvider); // 创建提交处理器，根据配置选择是否启用组提交
    isolation = config.getIsolation(); // 保存隔离级别配置
    VirtualTableInfoManager virtualTableInfoManager =
        new VirtualTableInfoManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建虚拟表信息管理器
    operationChecker =
        new ConsensusCommitOperationChecker(
            tableMetadataManager,
            virtualTableInfoManager,
            storageInfoProvider,
            config.isIncludeMetadataEnabled()); // 创建操作验证器，用于验证操作的有效性
  }

  protected ConsensusCommitManager(DatabaseConfig databaseConfig) { // 受保护的构造函数，仅通过数据库配置创建实例，内部会自动创建StorageFactory
    super(databaseConfig); // 调用父类构造函数
    StorageFactory storageFactory = StorageFactory.create(databaseConfig.getProperties()); // 根据配置属性创建存储工厂
    storage = storageFactory.getStorage(); // 从工厂获取分布式存储实例
    admin = storageFactory.getStorageAdmin(); // 从工厂获取分布式存储管理实例

    ConsensusCommitConfig config = new ConsensusCommitConfig(databaseConfig); // 创建共识提交配置
    coordinator = new Coordinator(storage, config); // 创建事务协调器
    parallelExecutor = new ParallelExecutor(config); // 创建并行执行器
    tableMetadataManager =
        new TransactionTableMetadataManager(
            admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建表元数据管理器
    RecoveryHandler recovery = new RecoveryHandler(storage, coordinator, tableMetadataManager); // 创建恢复处理器
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 创建恢复执行器
    groupCommitter = CoordinatorGroupCommitter.from(config).orElse(null); // 创建组提交器
    crud =
        new CrudHandler(
            storage,
            recoveryExecutor,
            tableMetadataManager,
            config.isIncludeMetadataEnabled(),
            parallelExecutor); // 创建CRUD操作处理器
    StorageInfoProvider storageInfoProvider = new StorageInfoProvider(admin); // 创建存储信息提供器
    commit = createCommitHandler(config, storageInfoProvider); // 创建提交处理器
    isolation = config.getIsolation(); // 保存隔离级别
    VirtualTableInfoManager virtualTableInfoManager =
        new VirtualTableInfoManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建虚拟表信息管理器
    operationChecker =
        new ConsensusCommitOperationChecker(
            tableMetadataManager,
            virtualTableInfoManager,
            storageInfoProvider,
            config.isIncludeMetadataEnabled()); // 创建操作验证器
  }

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  @VisibleForTesting
  ConsensusCommitManager(
      DistributedStorage storage,
      DistributedStorageAdmin admin,
      ConsensusCommitConfig config,
      DatabaseConfig databaseConfig,
      Coordinator coordinator,
      ParallelExecutor parallelExecutor,
      RecoveryExecutor recoveryExecutor,
      CrudHandler crud,
      CommitHandler commit,
      Isolation isolation,
      @Nullable CoordinatorGroupCommitter groupCommitter) { // 测试用构造函数，允许注入所有依赖组件，便于单元测试
    super(databaseConfig); // 调用父类构造函数
    this.storage = storage; // 保存分布式存储引用
    this.admin = admin; // 保存分布式存储管理引用
    tableMetadataManager =
        new TransactionTableMetadataManager(
            admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建表元数据管理器
    this.coordinator = coordinator; // 保存事务协调器引用
    this.parallelExecutor = parallelExecutor; // 保存并行执行器引用
    this.recoveryExecutor = recoveryExecutor; // 保存恢复执行器引用
    this.crud = crud; // 保存CRUD处理器引用
    this.commit = commit; // 保存提交处理器引用
    this.groupCommitter = groupCommitter; // 保存组提交器引用
    this.isolation = isolation; // 保存隔离级别
    VirtualTableInfoManager virtualTableInfoManager =
        new VirtualTableInfoManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建虚拟表信息管理器
    StorageInfoProvider storageInfoProvider = new StorageInfoProvider(admin); // 创建存储信息提供器
    this.operationChecker =
        new ConsensusCommitOperationChecker(
            tableMetadataManager,
            virtualTableInfoManager,
            storageInfoProvider,
            config.isIncludeMetadataEnabled()); // 创建操作验证器
  }

  // `groupCommitter` must be set before calling this method. // 调用此方法前必须先设置groupCommitter
  private CommitHandler createCommitHandler(
      ConsensusCommitConfig config, StorageInfoProvider storageInfoProvider) { // 根据配置创建提交处理器，根据是否启用组提交返回不同的实现
    MutationsGrouper mutationsGrouper = new MutationsGrouper(storageInfoProvider); // 创建变更分组器，用于将变更按分区分组
    if (isGroupCommitEnabled()) { // 如果启用了组提交功能
      return new CommitHandlerWithGroupCommit( // 返回支持组提交的提交处理器
          storage,
          coordinator,
          tableMetadataManager,
          parallelExecutor,
          mutationsGrouper,
          config.isCoordinatorWriteOmissionOnReadOnlyEnabled(),
          config.isOnePhaseCommitEnabled(),
          groupCommitter); // 传入组提交器
    } else { // 如果未启用组提交
      return new CommitHandler( // 返回普通的提交处理器
          storage,
          coordinator,
          tableMetadataManager,
          parallelExecutor,
          mutationsGrouper,
          config.isCoordinatorWriteOmissionOnReadOnlyEnabled(),
          config.isOnePhaseCommitEnabled()); // 不传入组提交器
    }
  }

  @Override
  public DistributedTransaction begin() { // 开始一个新的分布式事务，自动生成事务ID
    String txId = UUID.randomUUID().toString(); // 使用UUID生成唯一的事务ID
    return begin(txId); // 调用begin方法并传入生成的事务ID
  }

  @Override
  public DistributedTransaction begin(String txId) { // 使用指定的事务ID开始一个新的分布式事务
    return begin(txId, isolation, false, false); // 调用内部begin方法，使用默认隔离级别，非只读，非单操作
  }

  @Override
  public DistributedTransaction beginReadOnly() { // 开始一个新的只读分布式事务，自动生成事务ID
    String txId = UUID.randomUUID().toString(); // 使用UUID生成唯一的事务ID
    return beginReadOnly(txId); // 调用beginReadOnly方法并传入生成的事务ID
  }

  @Override
  public DistributedTransaction beginReadOnly(String txId) { // 使用指定的事务ID开始一个新的只读分布式事务
    return begin(txId, isolation, true, false); // 调用内部begin方法，使用默认隔离级别，只读模式，非单操作
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(com.scalar.db.api.Isolation isolation) { // 已废弃：使用指定隔离级别开始事务
    String txId = UUID.randomUUID().toString(); // 生成事务ID
    return begin(txId, Isolation.valueOf(isolation.name()), false, false); // 转换隔离级别并调用begin方法
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(String txId, com.scalar.db.api.Isolation isolation) { // 已废弃：使用指定事务ID和隔离级别开始事务
    return begin(txId, Isolation.valueOf(isolation.name()), false, false); // 转换隔离级别并调用begin方法
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(
      com.scalar.db.api.Isolation isolation, com.scalar.db.api.SerializableStrategy strategy) { // 已废弃：使用指定隔离级别和序列化策略开始事务
    String txId = UUID.randomUUID().toString(); // 生成事务ID
    return begin(txId, Isolation.valueOf(isolation.name()), false, false); // 转换隔离级别并调用begin方法
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(com.scalar.db.api.SerializableStrategy strategy) { // 已废弃：使用指定序列化策略开始事务
    String txId = UUID.randomUUID().toString(); // 生成事务ID
    return begin(txId, Isolation.SERIALIZABLE, false, false); // 使用SERIALIZABLE隔离级别
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(
      String txId, com.scalar.db.api.SerializableStrategy strategy) { // 已废弃：使用指定事务ID和序列化策略开始事务
    return begin(txId, Isolation.SERIALIZABLE, false, false); // 使用SERIALIZABLE隔离级别
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */
  @Deprecated
  @Override
  public DistributedTransaction start(
      String txId,
      com.scalar.db.api.Isolation isolation,
      com.scalar.db.api.SerializableStrategy strategy) { // 已废弃：使用指定事务ID、隔离级别和序列化策略开始事务
    return begin(txId, Isolation.valueOf(isolation.name()), false, false); // 转换隔离级别并调用begin方法
  }

  @VisibleForTesting
  DistributedTransaction begin(
      String txId, Isolation isolation, boolean readOnly, boolean oneOperation) { // 内部begin方法，用于创建并返回一个分布式事务实例
    checkArgument(!Strings.isNullOrEmpty(txId)); // 验证事务ID不为空
    checkNotNull(isolation); // 验证隔离级别不为null
    if (!readOnly && isGroupCommitEnabled()) { // 如果不是只读事务且启用了组提交
      assert groupCommitter != null; // 断言组提交器不为null
      txId = groupCommitter.reserve(txId); // 通过组提交器预留事务ID，用于组提交
    }
    if (!this.isolation.equals(isolation)) { // 如果指定的隔离级别与配置的不一致
      logger.warn( // 记录警告日志
          "Setting different isolation level from the one in DatabaseConfig might cause unexpected "
              + "anomalies"); // 提示可能导致异常行为
    }
    Snapshot snapshot = new Snapshot(txId, isolation, tableMetadataManager, parallelExecutor); // 创建快照，用于读取一致性
    TransactionContext context =
        new TransactionContext(txId, snapshot, isolation, readOnly, oneOperation); // 创建事务上下文，包含事务的所有状态信息
    DistributedTransaction transaction =
        new ConsensusCommit(context, crud, commit, operationChecker, groupCommitter); // 创建ConsensusCommit事务实例
    if (readOnly) { // 如果是只读事务
      transaction = new ReadOnlyDistributedTransaction(transaction); // 包装为只读事务代理
    }
    getNamespace().ifPresent(transaction::withNamespace); // 如果设置了默认命名空间，应用到事务
    getTable().ifPresent(transaction::withTable); // 如果设置了默认表，应用到事务
    return transaction; // 返回创建的事务实例
  }

  private DistributedTransaction beginOneOperation(boolean readOnly) { // 开始一个单操作事务，用于单操作API（如get、scan等）
    String txId = UUID.randomUUID().toString(); // 生成唯一事务ID
    return begin(txId, isolation, readOnly, true); // 调用begin方法，标记为单操作模式
  }

  @Override
  public Optional<Result> get(Get get) throws CrudException, UnknownTransactionStatusException { // 执行get操作，在事务中获取单条记录
    return executeTransaction(t -> t.get(copyAndSetTargetToIfNot(get)), true); // 执行事务，调用事务的get方法，标记为只读操作
  }

  @Override
  public List<Result> scan(Scan scan) throws CrudException, UnknownTransactionStatusException { // 执行scan操作，在事务中扫描多条记录
    return executeTransaction(t -> t.scan(copyAndSetTargetToIfNot(scan)), true); // 执行事务，调用事务的scan方法，标记为只读操作
  }

  @Override
  public Scanner getScanner(Scan scan) throws CrudException { // 执行scan操作，返回一个可以流式读取结果的Scanner
    DistributedTransaction transaction = beginOneOperation(true); // 开始一个只读的单操作事务

    TransactionCrudOperable.Scanner scanner; // 声明扫描器变量
    try { // 尝试获取扫描器
      scanner = transaction.getScanner(copyAndSetTargetToIfNot(scan)); // 调用事务的getScanner方法
    } catch (CrudException e) { // 如果获取失败
      rollbackTransaction(transaction); // 回滚事务
      throw e; // 重新抛出异常
    }

    return new AbstractTransactionManagerCrudOperableScanner() { // 返回一个抽象扫描器实现，管理事务生命周期

      private final AtomicBoolean closed = new AtomicBoolean(); // 使用原子布尔值标记扫描器是否已关闭

      @Override
      public Optional<Result> one() throws CrudException { // 读取下一条记录
        try { // 尝试读取
          return scanner.one(); // 调用底层扫描器的one方法
        } catch (CrudException e) { // 如果读取失败
          closed.set(true); // 标记为已关闭

          try { // 尝试关闭底层扫描器
            scanner.close();
          } catch (CrudException ex) { // 如果关闭失败
            e.addSuppressed(ex); // 将关闭异常添加到原始异常中
          }

          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }
      }

      @Override
      public List<Result> all() throws CrudException { // 读取所有记录
        try { // 尝试读取
          return scanner.all(); // 调用底层扫描器的all方法
        } catch (CrudException e) { // 如果读取失败
          closed.set(true); // 标记为已关闭

          try { // 尝试关闭底层扫描器
            scanner.close();
          } catch (CrudException ex) { // 如果关闭失败
            e.addSuppressed(ex); // 将关闭异常添加到原始异常中
          }

          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }
      }

      @Override
      public void close() throws CrudException, UnknownTransactionStatusException { // 关闭扫描器并提交事务
        if (closed.get()) { // 如果已经关闭
          return; // 直接返回
        }
        closed.set(true); // 标记为已关闭

        try { // 尝试关闭底层扫描器
          scanner.close();
        } catch (CrudException e) { // 如果关闭失败
          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }

        try { // 尝试提交事务
          transaction.commit();
        } catch (CommitConflictException e) { // 如果提交冲突
          rollbackTransaction(transaction); // 回滚事务
          throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CrudConflictException
        } catch (UnknownTransactionStatusException e) { // 如果事务状态未知
          throw e; // 直接抛出
        } catch (TransactionException e) { // 其他事务异常
          rollbackTransaction(transaction); // 回滚事务
          throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CrudException
        }
      }
    };
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(Put put) throws CrudException, UnknownTransactionStatusException { // 已废弃：执行put操作，插入或更新记录
    executeTransaction( // 执行事务
        t -> {
          t.put(copyAndSetTargetToIfNot(put)); // 调用事务的put方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(List<Put> puts) throws CrudException, UnknownTransactionStatusException { // 已废弃：批量执行put操作
    executeTransaction( // 执行事务
        t -> {
          t.put(copyAndSetTargetToIfNot(puts)); // 调用事务的批量put方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  @Override
  public void insert(Insert insert) throws CrudException, UnknownTransactionStatusException { // 执行insert操作，插入新记录
    executeTransaction( // 执行事务
        t -> {
          t.insert(copyAndSetTargetToIfNot(insert)); // 调用事务的insert方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException, UnknownTransactionStatusException { // 执行upsert操作，插入或更新记录（如果存在则更新，不存在则插入）
    executeTransaction( // 执行事务
        t -> {
          t.upsert(copyAndSetTargetToIfNot(upsert)); // 调用事务的upsert方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  @Override
  public void update(Update update) throws CrudException, UnknownTransactionStatusException { // 执行update操作，更新已存在的记录
    executeTransaction( // 执行事务
        t -> {
          t.update(copyAndSetTargetToIfNot(update)); // 调用事务的update方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  @Override
  public void delete(Delete delete) throws CrudException, UnknownTransactionStatusException { // 执行delete操作，删除记录
    executeTransaction( // 执行事务
        t -> {
          t.delete(copyAndSetTargetToIfNot(delete)); // 调用事务的delete方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void delete(List<Delete> deletes) throws CrudException, UnknownTransactionStatusException { // 已废弃：批量执行delete操作
    executeTransaction( // 执行事务
        t -> {
          t.delete(copyAndSetTargetToIfNot(deletes)); // 调用事务的批量delete方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  @Override
  public void mutate(List<? extends Mutation> mutations)
      throws CrudException, UnknownTransactionStatusException { // 执行mutate操作，批量执行多种变更操作
    executeTransaction( // 执行事务
        t -> {
          t.mutate(copyAndSetTargetToIfNot(mutations)); // 调用事务的mutate方法
          return null; // 返回null
        },
        false); // 标记为非只读操作
  }

  @Override
  public List<BatchResult> batch(List<? extends Operation> operations)
      throws CrudException, UnknownTransactionStatusException { // 执行batch操作，批量执行多个操作
    boolean readOnly = operations.stream().allMatch(o -> o instanceof Selection); // 判断是否所有操作都是只读的（Get或Scan）
    return executeTransaction(t -> t.batch(operations), readOnly); // 执行事务，调用batch方法，传入是否只读标志
  }

  private <R> R executeTransaction(
      ThrowableFunction<DistributedTransaction, R, TransactionException> throwableFunction,
      boolean readOnly)
      throws CrudException, UnknownTransactionStatusException { // 执行事务的通用方法，处理事务的开始、执行、提交和异常处理
    DistributedTransaction transaction = beginOneOperation(readOnly); // 开始一个单操作事务

    try { // 尝试执行事务
      R result = throwableFunction.apply(transaction); // 应用传入的函数到事务上，执行具体操作
      transaction.commit(); // 提交事务
      return result; // 返回操作结果
    } catch (CrudException e) { // 如果发生CRUD异常
      rollbackTransaction(transaction); // 回滚事务
      throw e; // 重新抛出异常
    } catch (CommitConflictException e) { // 如果发生提交冲突
      rollbackTransaction(transaction); // 回滚事务
      throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CrudConflictException
    } catch (UnknownTransactionStatusException e) { // 如果事务状态未知
      throw e; // 直接抛出，不回滚
    } catch (TransactionException e) { // 其他事务异常
      rollbackTransaction(transaction); // 回滚事务
      throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CrudException
    }
  }

  private void rollbackTransaction(DistributedTransaction transaction) { // 回滚事务的工具方法
    try { // 尝试回滚
      transaction.rollback(); // 调用事务的rollback方法
    } catch (RollbackException e) { // 如果回滚失败
      logger.warn( // 记录警告日志
          "Rolling back the transaction failed. Transaction ID: {}", transaction.getId(), e); // 输出事务ID和异常信息
    }
  }

  @Override
  public TransactionState getState(String txId) { // 获取指定事务ID的状态
    checkArgument(!Strings.isNullOrEmpty(txId)); // 验证事务ID不为空
    try { // 尝试获取状态
      Optional<State> state = coordinator.getState(txId); // 从协调器获取事务状态
      if (state.isPresent()) { // 如果状态存在
        return state.get().getState(); // 返回状态
      }
    } catch (CoordinatorException ignored) { // 如果发生协调器异常
      // ignored // 忽略异常
    }
    // Either no state exists or the exception is thrown // 状态不存在或发生异常
    return TransactionState.UNKNOWN; // 返回未知状态
  }

  @Override
  public TransactionState rollback(String txId) { // 回滚指定的事务
    checkArgument(!Strings.isNullOrEmpty(txId)); // 验证事务ID不为空
    try { // 尝试回滚
      return commit.abortState(txId); // 调用提交处理器的abortState方法
    } catch (UnknownTransactionStatusException ignored) { // 如果事务状态未知
      return TransactionState.UNKNOWN; // 返回未知状态
    }
  }

  @VisibleForTesting
  boolean isGroupCommitEnabled() { // 检查是否启用了组提交功能
    return groupCommitter != null; // 组提交器不为null表示已启用
  }

  @Override
  public void close() { // 关闭管理器，释放所有资源
    storage.close(); // 关闭存储
    admin.close(); // 关闭存储管理
    parallelExecutor.close(); // 关闭并行执行器
    recoveryExecutor.close(); // 关闭恢复执行器
    if (isGroupCommitEnabled()) { // 如果启用了组提交
      assert groupCommitter != null; // 断言组提交器不为null
      groupCommitter.close(); // 关闭组提交器
    }
  }
}
