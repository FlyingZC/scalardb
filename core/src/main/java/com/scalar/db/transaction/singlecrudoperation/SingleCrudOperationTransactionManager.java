package com.scalar.db.transaction.singlecrudoperation; // 单次CRUD操作事务管理器所在的包

import static com.google.common.base.Preconditions.checkArgument; // 导入Google Guava库的参数校验工具

import com.google.common.annotations.VisibleForTesting; // 导入Google Guava库的测试可见性注解
import com.scalar.db.api.ConditionBuilder; // 导入条件构建器接口
import com.scalar.db.api.ConditionalExpression; // 导入条件表达式接口
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作接口
import com.scalar.db.api.DeleteIf; // 导入带条件的删除操作接口
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口
import com.scalar.db.api.Get; // 导入获取操作接口
import com.scalar.db.api.Insert; // 导入插入操作接口
import com.scalar.db.api.Isolation; // 导入隔离级别枚举
import com.scalar.db.api.Mutation; // 导入变更操作接口
import com.scalar.db.api.MutationCondition; // 导入变更条件接口
import com.scalar.db.api.Operation; // 导入操作接口
import com.scalar.db.api.Put; // 导入放置操作接口
import com.scalar.db.api.PutBuilder; // 导入放置操作构建器接口
import com.scalar.db.api.PutIf; // 导入带条件的放置操作接口
import com.scalar.db.api.Result; // 导入结果接口
import com.scalar.db.api.Scan; // 导入扫描操作接口
import com.scalar.db.api.SerializableStrategy; // 导入可串行化策略枚举
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.api.Update; // 导入更新操作接口
import com.scalar.db.api.UpdateIf; // 导入带条件的更新操作接口
import com.scalar.db.api.UpdateIfExists; // 导入存在时更新操作接口
import com.scalar.db.api.Upsert; // 导入插入或更新操作接口
import com.scalar.db.common.AbstractDistributedTransactionManager; // 导入抽象分布式事务管理器基类
import com.scalar.db.common.AbstractTransactionManagerCrudOperableScanner; // 导入抽象事务管理器CRUD操作扫描器基类
import com.scalar.db.common.BatchResultImpl; // 导入批量操作结果实现类
import com.scalar.db.common.CoreError; // 导入核心错误定义类
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.exception.storage.NoMutationException; // 导入无变更异常类
import com.scalar.db.exception.transaction.CrudConflictException; // 导入CRUD冲突异常类
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD异常类
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常类
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常类
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常类
import com.scalar.db.exception.transaction.UnsatisfiedConditionException; // 导入条件不满足异常类
import com.scalar.db.service.StorageFactory; // 导入存储工厂类
import com.scalar.db.util.ScalarDbUtils; // 导入ScalarDB工具类
import java.io.IOException; // 导入Java IO异常类
import java.util.Collections; // 导入Java集合工具类
import java.util.List; // 导入Java列表接口
import java.util.Optional; // 导入Java可选值类
import java.util.stream.Collectors; // 导入Java流收集器类
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解

@ThreadSafe // 标注该类是线程安全的
public class SingleCrudOperationTransactionManager extends AbstractDistributedTransactionManager { // 单次CRUD操作事务管理器类,继承自抽象分布式事务管理器,用于将每次CRUD操作作为独立事务执行,不使用显式事务管理

  private final DistributedStorage storage; // 底层分布式存储实例,用于执行实际的CRUD操作

  public SingleCrudOperationTransactionManager(DatabaseConfig databaseConfig) { // 构造函数,使用数据库配置初始化事务管理器
    super(databaseConfig); // 调用父类构造函数初始化配置
    StorageFactory storageFactory = StorageFactory.create(databaseConfig.getProperties()); // 根据配置属性创建存储工厂
    storage = storageFactory.getStorage(); // 从存储工厂获取分布式存储实例
  }

  @VisibleForTesting // 标注该方法仅用于测试
  SingleCrudOperationTransactionManager(DatabaseConfig databaseConfig, DistributedStorage storage) { // 测试用构造函数,允许直接注入存储实例
    super(databaseConfig); // 调用父类构造函数初始化配置
    this.storage = storage; // 使用注入的存储实例
  }

  @Override // 重写父类方法
  public DistributedTransaction begin() throws TransactionException { // 开始事务方法,抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public DistributedTransaction begin(String txId) throws TransactionException { // 使用指定事务ID开始事务方法,抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public DistributedTransaction beginReadOnly() throws TransactionException { // 开始只读事务方法,抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public DistributedTransaction beginReadOnly(String txId) throws TransactionException { // 使用指定事务ID开始只读事务方法,抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */ // 已弃用注解,将在4.0.0版本移除
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public DistributedTransaction start(Isolation isolation) throws TransactionException { // 使用指定隔离级别开始事务方法(已弃用),抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */ // 已弃用注解,将在4.0.0版本移除
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public DistributedTransaction start(String txId, Isolation isolation) // 使用指定事务ID和隔离级别开始事务方法(已弃用),抛出不支持的操作异常
      throws TransactionException { // 声明可能抛出事务异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */ // 已弃用注解,将在4.0.0版本移除
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public DistributedTransaction start(Isolation isolation, SerializableStrategy strategy) // 使用指定隔离级别和可串行化策略开始事务方法(已弃用),抛出不支持的操作异常
      throws TransactionException { // 声明可能抛出事务异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */ // 已弃用注解,将在4.0.0版本移除
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public DistributedTransaction start(SerializableStrategy strategy) throws TransactionException { // 使用指定可串行化策略开始事务方法(已弃用),抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */ // 已弃用注解,将在4.0.0版本移除
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public DistributedTransaction start(String txId, SerializableStrategy strategy) // 使用指定事务ID和可串行化策略开始事务方法(已弃用),抛出不支持的操作异常
      throws TransactionException { // 声明可能抛出事务异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  /** @deprecated As of release 2.4.0. Will be removed in release 4.0.0. */ // 已弃用注解,将在4.0.0版本移除
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public DistributedTransaction start( // 使用指定事务ID、隔离级别和可串行化策略开始事务方法(已弃用),抛出不支持的操作异常
      String txId, Isolation isolation, SerializableStrategy strategy) throws TransactionException { // 声明可能抛出事务异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_BEGINNING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public DistributedTransaction resume(String txId) throws TransactionNotFoundException { // 恢复指定事务ID的事务方法,抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_RESUMING_TRANSACTION_NOT_ALLOWED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public Optional<Result> get(Get get) throws CrudException { // 执行获取操作方法,返回可选的结果对象
    get = copyAndSetTargetToIfNot(get); // 复制操作对象并设置目标表(如果尚未设置)

    try { // 尝试执行获取操作
      return storage.get(Get.newBuilder(get).consistency(Consistency.LINEARIZABLE).build()); // 使用线性一致性级别执行获取操作
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
    }
  }

  @Override // 重写父类方法
  public List<Result> scan(Scan scan) throws CrudException { // 执行扫描操作方法,返回结果列表
    scan = copyAndSetTargetToIfNot(scan); // 复制操作对象并设置目标表(如果尚未设置)

    try (com.scalar.db.api.Scanner scanner = // 使用try-with-resources创建扫描器
        storage.scan(Scan.newBuilder(scan).consistency(Consistency.LINEARIZABLE).build())) { // 使用线性一致性级别执行扫描操作
      return scanner.all(); // 获取所有扫描结果
    } catch (ExecutionException | IOException e) { // 捕获存储执行异常或IO异常
      throw new CrudException(e.getMessage(), e, null); // 将异常转换为CRUD异常
    }
  }

  @Override // 重写父类方法
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器方法,返回事务管理器的扫描器实现
    scan = copyAndSetTargetToIfNot(scan); // 复制操作对象并设置目标表(如果尚未设置)

    com.scalar.db.api.Scanner scanner; // 声明底层存储的扫描器变量
    try { // 尝试创建扫描器
      scanner = storage.scan(scan); // 调用底层存储的扫描方法
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
    }

    return new AbstractTransactionManagerCrudOperableScanner() { // 返回抽象事务管理器CRUD操作扫描器的匿名实现
      @Override // 重写父类方法
      public Optional<Result> one() throws CrudException { // 获取单个结果方法
        try { // 尝试获取单个结果
          return scanner.one(); // 调用底层扫描器的one方法
        } catch (ExecutionException e) { // 捕获存储执行异常
          throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
        }
      }

      @Override // 重写父类方法
      public List<Result> all() throws CrudException { // 获取所有结果方法
        try { // 尝试获取所有结果
          return scanner.all(); // 调用底层扫描器的all方法
        } catch (ExecutionException e) { // 捕获存储执行异常
          throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
        }
      }

      @Override // 重写父类方法
      public void close() throws CrudException { // 关闭扫描器方法
        try { // 尝试关闭扫描器
          scanner.close(); // 调用底层扫描器的close方法
        } catch (IOException e) { // 捕获IO异常
          throw new CrudException(e.getMessage(), e, null); // 将IO异常转换为CRUD异常
        }
      }
    };
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已弃用注解,将在5.0.0版本移除
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public void put(Put put) throws CrudException { // 执行放置操作方法(已弃用),将数据写入存储
    put = copyAndSetTargetToIfNot(put); // 复制操作对象并设置目标表(如果尚未设置)

    try { // 尝试执行放置操作
      storage.put(Put.newBuilder(put).consistency(Consistency.LINEARIZABLE).build()); // 使用线性一致性级别执行放置操作
    } catch (NoMutationException e) { // 捕获无变更异常,表示条件未满足
      throwUnsatisfiedConditionException(put); // 抛出条件不满足异常
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
    }
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已弃用注解,将在5.0.0版本移除
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public void put(List<Put> puts) throws CrudException { // 执行批量放置操作方法(已弃用),委托给mutate方法
    mutate(puts); // 调用mutate方法处理批量放置操作
  }

  @Override // 重写父类方法
  public void insert(Insert insert) throws CrudException { // 执行插入操作方法,仅在记录不存在时插入
    insert = copyAndSetTargetToIfNot(insert); // 复制操作对象并设置目标表(如果尚未设置)

    PutBuilder.Buildable buildable = // 创建放置操作构建器
        Put.newBuilder() // 使用Put构建器开始构建
            .namespace(insert.forNamespace().orElse(null)) // 设置命名空间
            .table(insert.forTable().orElse(null)) // 设置表名
            .partitionKey(insert.getPartitionKey()); // 设置分区键
    insert.getClusteringKey().ifPresent(buildable::clusteringKey); // 如果存在聚类键,则设置聚类键
    insert.getColumns().values().forEach(buildable::value); // 将所有列值添加到构建器
    buildable.condition(ConditionBuilder.putIfNotExists()); // 设置条件为记录不存在
    Put put = buildable.consistency(Consistency.LINEARIZABLE).build(); // 使用线性一致性级别构建Put操作

    try { // 尝试执行插入操作
      storage.put(put); // 调用底层存储的put方法
    } catch (NoMutationException e) { // 捕获无变更异常,表示记录已存在
      throw new CrudConflictException( // 抛出CRUD冲突异常
          CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_CONFLICT_OCCURRED_IN_INSERT.buildMessage(), // 使用核心错误信息
          e, // 传递原始异常
          null); // 无事务ID
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
    }
  }

  @Override // 重写父类方法
  public void upsert(Upsert upsert) throws CrudException { // 执行插入或更新操作方法,记录不存在时插入,存在时更新
    upsert = copyAndSetTargetToIfNot(upsert); // 复制操作对象并设置目标表(如果尚未设置)

    PutBuilder.Buildable buildable = // 创建放置操作构建器
        Put.newBuilder() // 使用Put构建器开始构建
            .namespace(upsert.forNamespace().orElse(null)) // 设置命名空间
            .table(upsert.forTable().orElse(null)) // 设置表名
            .partitionKey(upsert.getPartitionKey()); // 设置分区键
    upsert.getClusteringKey().ifPresent(buildable::clusteringKey); // 如果存在聚类键,则设置聚类键
    upsert.getColumns().values().forEach(buildable::value); // 将所有列值添加到构建器
    Put put = buildable.consistency(Consistency.LINEARIZABLE).build(); // 使用线性一致性级别构建Put操作

    try { // 尝试执行插入或更新操作
      storage.put(put); // 调用底层存储的put方法
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
    }
  }

  @Override // 重写父类方法
  public void update(Update update) throws CrudException { // 执行更新操作方法,更新已存在的记录
    update = copyAndSetTargetToIfNot(update); // 复制操作对象并设置目标表(如果尚未设置)

    ScalarDbUtils.checkUpdate(update); // 检查更新操作的有效性
    PutBuilder.Buildable buildable = // 创建放置操作构建器
        Put.newBuilder() // 使用Put构建器开始构建
            .namespace(update.forNamespace().orElse(null)) // 设置命名空间
            .table(update.forTable().orElse(null)) // 设置表名
            .partitionKey(update.getPartitionKey()); // 设置分区键
    update.getClusteringKey().ifPresent(buildable::clusteringKey); // 如果存在聚类键,则设置聚类键
    update.getColumns().values().forEach(buildable::value); // 将所有列值添加到构建器
    if (update.getCondition().isPresent()) { // 如果更新操作有条件
      if (update.getCondition().get() instanceof UpdateIf) { // 如果条件是UpdateIf类型
        buildable.condition(ConditionBuilder.putIf(update.getCondition().get().getExpressions())); // 设置条件为指定的条件表达式
      } else { // 否则条件是UpdateIfExists类型
        assert update.getCondition().get() instanceof UpdateIfExists; // 断言条件是UpdateIfExists类型
        buildable.condition(ConditionBuilder.putIfExists()); // 设置条件为记录存在
      }
    } else { // 如果更新操作没有条件
      buildable.condition(ConditionBuilder.putIfExists()); // 默认设置条件为记录存在
    }
    Put put = buildable.consistency(Consistency.LINEARIZABLE).build(); // 使用线性一致性级别构建Put操作

    try { // 尝试执行更新操作
      storage.put(put); // 调用底层存储的put方法
    } catch (NoMutationException e) { // 捕获无变更异常
      if (update.getCondition().isPresent()) { // 如果更新操作有条件
        throwUnsatisfiedConditionException(update); // 抛出条件不满足异常
      }

      // If the condition is not specified, it means that the record does not exist. In this case,
      // we do nothing // 如果未指定条件,表示记录不存在,在这种情况下不执行任何操作
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
    }
  }

  @Override // 重写父类方法
  public void delete(Delete delete) throws CrudException { // 执行删除操作方法,从存储中删除记录
    delete = copyAndSetTargetToIfNot(delete); // 复制操作对象并设置目标表(如果尚未设置)

    try { // 尝试执行删除操作
      storage.delete(Delete.newBuilder(delete).consistency(Consistency.LINEARIZABLE).build()); // 使用线性一致性级别执行删除操作
    } catch (NoMutationException e) { // 捕获无变更异常,表示条件未满足
      throwUnsatisfiedConditionException(delete); // 抛出条件不满足异常
    } catch (ExecutionException e) { // 捕获存储执行异常
      throw new CrudException(e.getMessage(), e, null); // 将存储执行异常转换为CRUD异常
    }
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */ // 已弃用注解,将在5.0.0版本移除
  @SuppressWarnings("InlineMeSuggester") // 抑制内联建议警告
  @Deprecated // 标注该方法已弃用
  @Override // 重写父类方法
  public void delete(List<Delete> deletes) throws CrudException { // 执行批量删除操作方法(已弃用),委托给mutate方法
    mutate(deletes); // 调用mutate方法处理批量删除操作
  }

  @Override // 重写父类方法
  public void mutate(List<? extends Mutation> mutations) throws CrudException { // 执行批量变更操作方法,处理多种类型的变更操作
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 检查变更列表不为空
    if (mutations.size() > 1) { // 如果变更列表包含多个操作
      throw new UnsupportedOperationException( // 抛出不支持操作异常
          CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_MULTIPLE_MUTATIONS_NOT_SUPPORTED // 使用核心错误信息
              .buildMessage()); // 构建错误消息
    }

    Mutation mutation = mutations.get(0); // 获取第一个变更操作
    if (mutation instanceof Put) { // 如果是Put操作
      put((Put) mutation); // 调用put方法处理
    } else if (mutation instanceof Delete) { // 如果是Delete操作
      delete((Delete) mutation); // 调用delete方法处理
    } else if (mutation instanceof Insert) { // 如果是Insert操作
      insert((Insert) mutation); // 调用insert方法处理
    } else if (mutation instanceof Upsert) { // 如果是Upsert操作
      upsert((Upsert) mutation); // 调用upsert方法处理
    } else { // 否则是Update操作
      assert mutation instanceof Update; // 断言是Update操作
      update((Update) mutation); // 调用update方法处理
    }
  }

  @Override // 重写父类方法
  public List<BatchResult> batch(List<? extends Operation> operations) // 执行批量操作方法,处理多种类型的操作
      throws CrudException, UnknownTransactionStatusException { // 声明可能抛出CRUD异常或未知事务状态异常
    checkArgument(!operations.isEmpty(), CoreError.EMPTY_OPERATIONS_SPECIFIED.buildMessage()); // 检查操作列表不为空
    if (operations.size() > 1) { // 如果操作列表包含多个操作
      throw new UnsupportedOperationException( // 抛出不支持操作异常
          CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_MULTIPLE_OPERATIONS_NOT_SUPPORTED // 使用核心错误信息
              .buildMessage()); // 构建错误消息
    }

    Operation operation = operations.get(0); // 获取第一个操作
    if (operation instanceof Get) { // 如果是Get操作
      Optional<Result> result = get((Get) operation); // 执行获取操作
      return Collections.singletonList(new BatchResultImpl(result)); // 返回包含获取结果的批量结果列表
    } else if (operation instanceof Scan) { // 如果是Scan操作
      List<Result> results = scan((Scan) operation); // 执行扫描操作
      return Collections.singletonList(new BatchResultImpl(results)); // 返回包含扫描结果的批量结果列表
    } else if (operation instanceof Put) { // 如果是Put操作
      put((Put) operation); // 执行放置操作
      return Collections.singletonList(BatchResultImpl.PUT_BATCH_RESULT); // 返回放置操作的批量结果
    } else if (operation instanceof Insert) { // 如果是Insert操作
      insert((Insert) operation); // 执行插入操作
      return Collections.singletonList(BatchResultImpl.INSERT_BATCH_RESULT); // 返回插入操作的批量结果
    } else if (operation instanceof Upsert) { // 如果是Upsert操作
      upsert((Upsert) operation); // 执行插入或更新操作
      return Collections.singletonList(BatchResultImpl.UPSERT_BATCH_RESULT); // 返回插入或更新操作的批量结果
    } else if (operation instanceof Update) { // 如果是Update操作
      update((Update) operation); // 执行更新操作
      return Collections.singletonList(BatchResultImpl.UPDATE_BATCH_RESULT); // 返回更新操作的批量结果
    } else if (operation instanceof Delete) { // 如果是Delete操作
      delete((Delete) operation); // 执行删除操作
      return Collections.singletonList(BatchResultImpl.DELETE_BATCH_RESULT); // 返回删除操作的批量结果
    } else { // 未知操作类型
      throw new AssertionError("Unknown operation: " + operation); // 抛出断言错误
    }
  }

  private void throwUnsatisfiedConditionException(Mutation mutation) // 抛出条件不满足异常的私有方法
      throws UnsatisfiedConditionException { // 声明可能抛出条件不满足异常
    assert mutation instanceof Put || mutation instanceof Delete || mutation instanceof Update; // 断言变更操作是Put、Delete或Update类型
    assert mutation.getCondition().isPresent(); // 断言变更操作有条件

    // Build the exception message // 构建异常消息
    MutationCondition condition = mutation.getCondition().get(); // 获取变更条件
    String conditionColumns = null; // 初始化条件列名字符串为null
    // For PutIf, DeleteIf, and UpdateIf, aggregate the condition columns to the message // 对于PutIf、DeleteIf和UpdateIf,将条件列聚合到消息中
    if (condition instanceof PutIf // 如果条件是PutIf类型
        || condition instanceof DeleteIf // 或条件是DeleteIf类型
        || condition instanceof UpdateIf) { // 或条件是UpdateIf类型
      List<ConditionalExpression> expressions = condition.getExpressions(); // 获取条件表达式列表
      conditionColumns = // 构建条件列名字符串
          expressions.stream() // 将表达式列表转换为流
              .map(expr -> expr.getColumn().getName()) // 提取每个表达式的列名
              .collect(Collectors.joining(", ")); // 用逗号连接所有列名
    }

    throw new UnsatisfiedConditionException( // 抛出条件不满足异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_CONDITION_NOT_SATISFIED.buildMessage( // 使用核心错误信息构建消息
            condition.getClass().getSimpleName(), // 条件类的简单名称
            mutation.getClass().getSimpleName(), // 变更操作类的简单名称
            conditionColumns == null ? "null" : "[" + conditionColumns + "]"), // 条件列名字符串或null
        null); // 无事务ID
  }

  @Override // 重写父类方法
  public TransactionState getState(String txId) { // 获取事务状态方法,抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_GETTING_TRANSACTION_STATE_NOT_SUPPORTED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public TransactionState rollback(String txId) { // 回滚事务方法,抛出不支持的操作异常
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.SINGLE_CRUD_OPERATION_TRANSACTION_ROLLING_BACK_TRANSACTION_NOT_SUPPORTED // 使用核心错误信息
            .buildMessage()); // 构建错误消息
  }

  @Override // 重写父类方法
  public void close() { // 关闭事务管理器方法,释放资源
    storage.close(); // 关闭底层分布式存储
  }
}