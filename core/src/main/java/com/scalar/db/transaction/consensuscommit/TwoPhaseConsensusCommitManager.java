package com.scalar.db.transaction.consensuscommit;

import static com.google.common.base.Preconditions.checkArgument;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Strings;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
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
import com.scalar.db.api.TwoPhaseCommitTransaction;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.common.AbstractTransactionManagerCrudOperableScanner;
import com.scalar.db.common.AbstractTwoPhaseCommitTransactionManager;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.VirtualTableInfoManager;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.PreparationConflictException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.ValidationConflictException;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.transaction.consensuscommit.Coordinator.State;
import com.scalar.db.util.ThrowableFunction;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.concurrent.ThreadSafe;
import javax.inject.Inject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ThreadSafe
public class TwoPhaseConsensusCommitManager extends AbstractTwoPhaseCommitTransactionManager { // 两阶段提交共识算法事务管理器，负责管理基于两阶段提交协议的分布式事务，提供事务的创建、执行、提交、回滚等核心功能

  private static final Logger logger =
      LoggerFactory.getLogger(TwoPhaseConsensusCommitManager.class); // 日志记录器，用于记录事务管理过程中的关键信息和异常

  private final DistributedStorage storage; // 底层分布式存储接口，用于实际的数据读写操作
  private final DistributedStorageAdmin admin; // 分布式存储管理接口，用于表结构管理和元数据操作
  private final ConsensusCommitConfig config; // 共识提交配置对象，包含事务相关的所有配置参数
  private final TransactionTableMetadataManager tableMetadataManager; // 事务表元数据管理器，负责管理事务表的元数据信息
  private final Coordinator coordinator; // 协调器，负责协调分布式事务的两阶段提交过程
  private final ParallelExecutor parallelExecutor; // 并行执行器，用于并行执行多个操作以提高性能
  private final RecoveryExecutor recoveryExecutor; // 恢复执行器，负责事务的恢复和清理工作
  private final CrudHandler crud; // CRUD操作处理器，负责处理增删改查等基本操作
  private final CommitHandler commit; // 提交处理器，负责处理事务的提交逻辑
  private final ConsensusCommitOperationChecker operationChecker; // 操作检查器，负责验证操作是否符合共识提交协议的要求

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  @Inject
  public TwoPhaseConsensusCommitManager(
      DistributedStorage storage, DistributedStorageAdmin admin, DatabaseConfig databaseConfig) { // 依赖注入构造函数，接收存储接口和管理接口，初始化两阶段提交事务管理器的所有组件
    super(databaseConfig); // 调用父类构造函数，初始化基础配置
    this.storage = storage; // 保存分布式存储接口引用
    this.admin = admin; // 保存存储管理接口引用
    config = new ConsensusCommitConfig(databaseConfig); // 创建共识提交配置对象，解析数据库配置
    tableMetadataManager =
        new TransactionTableMetadataManager(
            admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建事务表元数据管理器，用于管理表元数据和缓存
    coordinator = new Coordinator(storage, config); // 创建协调器，负责协调事务的两阶段提交
    parallelExecutor = new ParallelExecutor(config); // 创建并行执行器，用于并行执行操作
    RecoveryHandler recovery = new RecoveryHandler(storage, coordinator, tableMetadataManager); // 创建恢复处理器，用于事务恢复
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 创建恢复执行器，封装恢复逻辑
    crud =
        new CrudHandler(
            storage,
            recoveryExecutor,
            tableMetadataManager,
            config.isIncludeMetadataEnabled(),
            parallelExecutor); // 创建CRUD操作处理器，处理基本的数据操作
    StorageInfoProvider storageInfoProvider = new StorageInfoProvider(admin); // 创建存储信息提供器，用于获取存储相关信息
    commit =
        new CommitHandler(
            storage,
            coordinator,
            tableMetadataManager,
            parallelExecutor,
            new MutationsGrouper(storageInfoProvider),
            config.isCoordinatorWriteOmissionOnReadOnlyEnabled(),
            config.isOnePhaseCommitEnabled()); // 创建提交处理器，处理事务提交逻辑
    VirtualTableInfoManager virtualTableInfoManager =
        new VirtualTableInfoManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建虚拟表信息管理器，用于管理虚拟表元数据
    operationChecker =
        new ConsensusCommitOperationChecker(
            tableMetadataManager,
            virtualTableInfoManager,
            storageInfoProvider,
            config.isIncludeMetadataEnabled()); // 创建操作检查器，用于验证操作的合法性
  }

  public TwoPhaseConsensusCommitManager(DatabaseConfig databaseConfig) { // 配置对象构造函数，根据数据库配置自动创建存储接口和管理接口
    super(databaseConfig); // 调用父类构造函数，初始化基础配置
    StorageFactory storageFactory = StorageFactory.create(databaseConfig.getProperties()); // 创建存储工厂，用于生成存储接口实例
    storage = storageFactory.getStorage(); // 从工厂获取分布式存储接口
    admin = storageFactory.getStorageAdmin(); // 从工厂获取存储管理接口
    config = new ConsensusCommitConfig(databaseConfig); // 创建共识提交配置对象
    tableMetadataManager =
        new TransactionTableMetadataManager(
            admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建事务表元数据管理器
    coordinator = new Coordinator(storage, config); // 创建协调器
    parallelExecutor = new ParallelExecutor(config); // 创建并行执行器
    RecoveryHandler recovery = new RecoveryHandler(storage, coordinator, tableMetadataManager); // 创建恢复处理器
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 创建恢复执行器
    crud =
        new CrudHandler(
            storage,
            recoveryExecutor,
            tableMetadataManager,
            config.isIncludeMetadataEnabled(),
            parallelExecutor); // 创建CRUD操作处理器
    StorageInfoProvider storageInfoProvider = new StorageInfoProvider(admin); // 创建存储信息提供器
    commit =
        new CommitHandler(
            storage,
            coordinator,
            tableMetadataManager,
            parallelExecutor,
            new MutationsGrouper(storageInfoProvider),
            config.isCoordinatorWriteOmissionOnReadOnlyEnabled(),
            config.isOnePhaseCommitEnabled()); // 创建提交处理器
    VirtualTableInfoManager virtualTableInfoManager =
        new VirtualTableInfoManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建虚拟表信息管理器
    operationChecker =
        new ConsensusCommitOperationChecker(
            tableMetadataManager,
            virtualTableInfoManager,
            storageInfoProvider,
            config.isIncludeMetadataEnabled()); // 创建操作检查器
  }

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  @VisibleForTesting
  TwoPhaseConsensusCommitManager(
      DistributedStorage storage,
      DistributedStorageAdmin admin,
      ConsensusCommitConfig config,
      DatabaseConfig databaseConfig,
      Coordinator coordinator,
      ParallelExecutor parallelExecutor,
      RecoveryExecutor recoveryExecutor,
      CrudHandler crud,
      CommitHandler commit) { // 测试用构造函数，允许注入所有依赖组件以便进行单元测试
    super(databaseConfig); // 调用父类构造函数
    this.storage = storage; // 保存存储接口引用
    this.admin = admin; // 保存管理接口引用
    this.config = config; // 保存配置对象引用
    tableMetadataManager =
        new TransactionTableMetadataManager(
            admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建事务表元数据管理器
    this.coordinator = coordinator; // 保存协调器引用
    this.parallelExecutor = parallelExecutor; // 保存并行执行器引用
    this.recoveryExecutor = recoveryExecutor; // 保存恢复执行器引用
    this.crud = crud; // 保存CRUD处理器引用
    this.commit = commit; // 保存提交处理器引用
    StorageInfoProvider storageInfoProvider = new StorageInfoProvider(admin); // 创建存储信息提供器
    VirtualTableInfoManager virtualTableInfoManager =
        new VirtualTableInfoManager(admin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建虚拟表信息管理器
    operationChecker =
        new ConsensusCommitOperationChecker(
            tableMetadataManager,
            virtualTableInfoManager,
            storageInfoProvider,
            config.isIncludeMetadataEnabled()); // 创建操作检查器
  }

  private void throwIfGroupCommitIsEnabled() { // 检查是否启用了组提交功能，如果启用则抛出异常，因为两阶段提交接口不支持组提交
    if (CoordinatorGroupCommitter.isEnabled(config)) { // 检查配置中是否启用了组提交
      throw new IllegalArgumentException(
          CoreError.CONSENSUS_COMMIT_GROUP_COMMIT_WITH_TWO_PHASE_COMMIT_INTERFACE_NOT_ALLOWED
              .buildMessage()); // 抛出非法参数异常，提示两阶段提交接口不允许使用组提交
    }
  }

  @Override
  public TwoPhaseCommitTransaction begin() { // 开始一个新的两阶段提交事务，自动生成事务ID
    String txId = UUID.randomUUID().toString(); // 生成唯一的事务ID
    return begin(txId, config.getIsolation()); // 调用带事务ID的begin方法，使用配置的隔离级别
  }

  @Override
  public TwoPhaseCommitTransaction begin(String txId) { // 使用指定的事务ID开始一个新的两阶段提交事务
    checkArgument(!Strings.isNullOrEmpty(txId)); // 验证事务ID不为空
    return begin(txId, config.getIsolation()); // 调用带事务ID和隔离级别的begin方法
  }

  @VisibleForTesting
  TwoPhaseCommitTransaction begin(Isolation isolation) { // 测试方法：使用指定的隔离级别开始新事务
    String txId = UUID.randomUUID().toString(); // 生成唯一的事务ID
    return begin(txId, isolation); // 调用带事务ID和隔离级别的begin方法
  }

  private TwoPhaseCommitTransaction begin(String txId, Isolation isolation) { // 私有方法：使用指定的事务ID和隔离级别开始事务
    throwIfGroupCommitIsEnabled(); // 检查是否启用了组提交，如果启用则抛出异常
    return begin(txId, isolation, false, false); // 调用完整的begin方法，非只读且非单操作事务
  }

  @Override
  public TwoPhaseCommitTransaction join(String txId) { // 加入一个已存在的事务，允许其他线程参与同一个事务
    checkArgument(!Strings.isNullOrEmpty(txId)); // 验证事务ID不为空
    return join(txId, config.getIsolation()); // 调用带事务ID的join方法
  }

  @VisibleForTesting
  TwoPhaseCommitTransaction join(String txId, Isolation isolation) { // 测试方法：使用指定的隔离级别加入事务
    throwIfGroupCommitIsEnabled(); // 检查是否启用了组提交
    return begin(txId, isolation, false, false); // 调用begin方法创建新的事务上下文
  }

  @VisibleForTesting
  TwoPhaseCommitTransaction begin(
      String txId, Isolation isolation, boolean readOnly, boolean oneOperation) { // 完整的begin方法，创建两阶段提交事务对象
    Snapshot snapshot = new Snapshot(txId, isolation, tableMetadataManager, parallelExecutor); // 创建事务快照，用于管理事务期间的数据读取
    TransactionContext context =
        new TransactionContext(txId, snapshot, isolation, readOnly, oneOperation); // 创建事务上下文，包含事务的所有状态信息
    TwoPhaseConsensusCommit transaction =
        new TwoPhaseConsensusCommit(context, crud, commit, operationChecker); // 创建两阶段提交事务对象，注入必要的处理器
    getNamespace().ifPresent(transaction::withNamespace); // 如果设置了命名空间，则应用到事务对象
    getTable().ifPresent(transaction::withTable); // 如果设置了表名，则应用到事务对象
    return transaction; // 返回创建的事务对象
  }

  private TwoPhaseCommitTransaction beginOneOperation(boolean readOnly) { // 开始一个单操作事务，用于执行单个操作后立即提交
    String txId = UUID.randomUUID().toString(); // 生成唯一的事务ID
    return begin(txId, config.getIsolation(), readOnly, true); // 调用begin方法，标记为单操作事务
  }

  @Override
  public Optional<Result> get(Get get) throws CrudException, UnknownTransactionStatusException { // 执行get操作，在事务中读取数据
    return executeTransaction(t -> t.get(copyAndSetTargetToIfNot(get)), true); // 在只读事务中执行get操作
  }

  @Override
  public List<Result> scan(Scan scan) throws CrudException, UnknownTransactionStatusException { // 执行scan操作，在事务中扫描数据
    return executeTransaction(t -> t.scan(copyAndSetTargetToIfNot(scan)), true); // 在只读事务中执行scan操作
  }

  @Override
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器，用于流式读取大量数据
    TwoPhaseCommitTransaction transaction = beginOneOperation(true); // 开始一个只读的单操作事务

    TransactionCrudOperable.Scanner scanner; // 声明扫描器变量
    try {
      scanner = transaction.getScanner(copyAndSetTargetToIfNot(scan)); // 尝试获取扫描器
    } catch (CrudException e) { // 如果获取失败
      rollbackTransaction(transaction); // 回滚事务
      throw e; // 重新抛出异常
    }

    return new AbstractTransactionManagerCrudOperableScanner() { // 返回一个抽象的事务管理器扫描器

      private final AtomicBoolean closed = new AtomicBoolean(); // 原子布尔值，用于标记扫描器是否已关闭

      @Override
      public Optional<Result> one() throws CrudException { // 获取单个结果
        try {
          return scanner.one(); // 尝试获取一个结果
        } catch (CrudException e) { // 如果获取失败
          closed.set(true); // 标记扫描器为已关闭

          try {
            scanner.close(); // 尝试关闭扫描器
          } catch (CrudException ex) { // 如果关闭失败
            e.addSuppressed(ex); // 将关闭异常作为抑制异常添加
          }

          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }
      }

      @Override
      public List<Result> all() throws CrudException { // 获取所有结果
        try {
          return scanner.all(); // 尝试获取所有结果
        } catch (CrudException e) { // 如果获取失败
          closed.set(true); // 标记扫描器为已关闭

          try {
            scanner.close(); // 尝试关闭扫描器
          } catch (CrudException ex) { // 如果关闭失败
            e.addSuppressed(ex); // 将关闭异常作为抑制异常添加
          }

          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }
      }

      @Override
      public void close() throws CrudException, UnknownTransactionStatusException { // 关闭扫描器并提交事务
        if (closed.get()) { // 如果扫描器已关闭
          return; // 直接返回
        }
        closed.set(true); // 标记扫描器为已关闭

        try {
          scanner.close(); // 尝试关闭扫描器
        } catch (CrudException e) { // 如果关闭失败
          rollbackTransaction(transaction); // 回滚事务
          throw e; // 重新抛出异常
        }

        try {
          transaction.prepare(); // 准备阶段，预提交所有操作
          transaction.validate(); // 验证阶段，检查是否有冲突
          transaction.commit(); // 提交阶段，正式提交事务
        } catch (PreparationConflictException
            | ValidationConflictException
            | CommitConflictException e) { // 如果遇到冲突异常
          rollbackTransaction(transaction); // 回滚事务
          throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD冲突异常并抛出
        } catch (UnknownTransactionStatusException e) { // 如果状态未知
          throw e; // 直接抛出
        } catch (TransactionException e) { // 其他事务异常
          rollbackTransaction(transaction); // 回滚事务
          throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD异常并抛出
        }
      }
    };
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(Put put) throws CrudException, UnknownTransactionStatusException { // 已废弃：执行put操作，插入或更新数据
    executeTransaction(
        t -> {
          t.put(copyAndSetTargetToIfNot(put)); // 在事务中执行put操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(List<Put> puts) throws CrudException, UnknownTransactionStatusException { // 已废弃：批量执行put操作
    executeTransaction(
        t -> {
          t.put(copyAndSetTargetToIfNot(puts)); // 在事务中批量执行put操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  @Override
  public void insert(Insert insert) throws CrudException, UnknownTransactionStatusException { // 执行insert操作，插入新数据
    executeTransaction(
        t -> {
          t.insert(copyAndSetTargetToIfNot(insert)); // 在事务中执行insert操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException, UnknownTransactionStatusException { // 执行upsert操作，插入或更新数据
    executeTransaction(
        t -> {
          t.upsert(copyAndSetTargetToIfNot(upsert)); // 在事务中执行upsert操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  @Override
  public void update(Update update) throws CrudException, UnknownTransactionStatusException { // 执行update操作，更新已存在的数据
    executeTransaction(
        t -> {
          t.update(copyAndSetTargetToIfNot(update)); // 在事务中执行update操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  @Override
  public void delete(Delete delete) throws CrudException, UnknownTransactionStatusException { // 执行delete操作，删除数据
    executeTransaction(
        t -> {
          t.delete(copyAndSetTargetToIfNot(delete)); // 在事务中执行delete操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void delete(List<Delete> deletes) throws CrudException, UnknownTransactionStatusException { // 已废弃：批量执行delete操作
    executeTransaction(
        t -> {
          t.delete(copyAndSetTargetToIfNot(deletes)); // 在事务中批量执行delete操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  @Override
  public void mutate(List<? extends Mutation> mutations)
      throws CrudException, UnknownTransactionStatusException { // 执行mutate操作，批量执行多种变更操作
    executeTransaction(
        t -> {
          t.mutate(copyAndSetTargetToIfNot(mutations)); // 在事务中执行mutate操作
          return null; // 返回null表示无返回值
        },
        false); // 非只读事务
  }

  @Override
  public List<BatchResult> batch(List<? extends Operation> operations)
      throws CrudException, UnknownTransactionStatusException { // 执行批量操作，可以包含多种类型的操作
    boolean readOnly = operations.stream().allMatch(o -> o instanceof Selection); // 判断是否所有操作都是读操作
    return executeTransaction(t -> t.batch(operations), readOnly); // 在事务中执行批量操作
  }

  private <R> R executeTransaction(
      ThrowableFunction<TwoPhaseCommitTransaction, R, TransactionException> throwableFunction,
      boolean readOnly)
      throws CrudException, UnknownTransactionStatusException { // 执行事务的核心方法，处理事务的完整生命周期
    TwoPhaseCommitTransaction transaction = beginOneOperation(readOnly); // 开始一个单操作事务
    try {
      R result = throwableFunction.apply(transaction); // 执行传入的事务操作函数
      transaction.prepare(); // 准备阶段，预提交所有操作
      transaction.validate(); // 验证阶段，检查是否有冲突
      transaction.commit(); // 提交阶段，正式提交事务
      return result; // 返回操作结果
    } catch (CrudException e) { // 捕获CRUD异常
      rollbackTransaction(transaction); // 回滚事务
      throw e; // 重新抛出异常
    } catch (PreparationConflictException
        | ValidationConflictException
        | CommitConflictException e) { // 捕获冲突异常
      rollbackTransaction(transaction); // 回滚事务
      throw new CrudConflictException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD冲突异常并抛出
    } catch (UnknownTransactionStatusException e) { // 捕获状态未知异常
      throw e; // 直接抛出
    } catch (TransactionException e) { // 捕获其他事务异常
      rollbackTransaction(transaction); // 回滚事务
      throw new CrudException(e.getMessage(), e, e.getTransactionId().orElse(null)); // 转换为CRUD异常并抛出
    }
  }

  private void rollbackTransaction(TwoPhaseCommitTransaction transaction) { // 回滚事务的私有方法
    try {
      transaction.rollback(); // 尝试回滚事务
    } catch (RollbackException e) { // 如果回滚失败
      logger.warn(
          "Rolling back the transaction failed. Transaction ID: {}", transaction.getId(), e); // 记录警告日志
    }
  }

  @Override
  public TransactionState getState(String txId) { // 获取指定事务的当前状态
    checkArgument(!Strings.isNullOrEmpty(txId)); // 验证事务ID不为空
    try {
      Optional<State> state = coordinator.getState(txId); // 从协调器获取事务状态
      if (state.isPresent()) { // 如果状态存在
        return state.get().getState(); // 返回事务状态
      }
    } catch (CoordinatorException ignored) { // 如果获取状态时抛出异常
      // ignored 忽略异常
    }
    // Either no state exists or the exception is thrown 如果状态不存在或抛出异常
    return TransactionState.UNKNOWN; // 返回未知状态
  }

  @Override
  public TransactionState rollback(String txId) { // 回滚指定的事务
    checkArgument(!Strings.isNullOrEmpty(txId)); // 验证事务ID不为空
    try {
      return commit.abortState(txId); // 尝试中止事务状态
    } catch (UnknownTransactionStatusException ignored) { // 如果事务状态未知
      return TransactionState.UNKNOWN; // 返回未知状态
    }
  }

  @Override
  public void close() { // 关闭事务管理器，释放所有资源
    storage.close(); // 关闭存储接口
    admin.close(); // 关闭管理接口
    parallelExecutor.close(); // 关闭并行执行器
    recoveryExecutor.close(); // 关闭恢复执行器
  }
}
