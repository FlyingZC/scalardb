package com.scalar.db.transaction.jdbc;

import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.MutationCondition;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutBuilder;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Update;
import com.scalar.db.api.UpdateIf;
import com.scalar.db.api.UpdateIfExists;
import com.scalar.db.api.Upsert;
import com.scalar.db.common.AbstractDistributedTransaction;
import com.scalar.db.common.AbstractTransactionCrudOperableScanner;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.exception.transaction.UnsatisfiedConditionException;
import com.scalar.db.storage.jdbc.JdbcService;
import com.scalar.db.storage.jdbc.RdbEngineStrategy;
import com.scalar.db.util.ScalarDbUtils;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.annotation.concurrent.NotThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * This indicates a transaction session of JDBC.
 *
 * @author Toshihiro Suzuki
 */
@NotThreadSafe
public class JdbcTransaction extends AbstractDistributedTransaction { // 基于JDBC的分布式事务实现类，通过JDBC连接管理事务，继承自抽象分布式事务基类，提供对关系型数据库的事务操作支持
  private static final Logger logger = LoggerFactory.getLogger(JdbcTransaction.class); // 日志记录器，用于记录事务执行过程中的关键信息和异常

  private final String txId; // 事务唯一标识符，用于追踪和标识当前事务实例
  private final JdbcService jdbcService; // JDBC服务实例，负责执行实际的数据库操作（增删改查）
  private final Connection connection; // JDBC数据库连接对象，用于在事务中执行SQL语句并管理事务边界
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于处理不同数据库引擎的特定行为和错误判断

  JdbcTransaction(
      String txId, JdbcService jdbcService, Connection connection, RdbEngineStrategy rdbEngine) { // 构造函数，初始化JDBC事务实例，接收事务ID、JDBC服务、数据库连接和数据库引擎策略
    this.txId = txId; // 设置事务唯一标识符
    this.jdbcService = jdbcService; // 设置JDBC服务实例
    this.connection = connection; // 设置数据库连接对象
    this.rdbEngine = rdbEngine; // 设置数据库引擎策略
  }

  @Override
  public String getId() { // 获取当前事务的唯一标识符
    return txId; // 返回事务ID
  }

  @Override
  public Optional<Result> get(Get get) throws CrudException { // 执行Get操作，根据主键查询单条记录，返回可选的结果对象
    get = copyAndSetTargetToIfNot(get); // 复制Get操作对象并设置目标表（如果未设置）
    try {
      return jdbcService.get(get, connection); // 通过JDBC服务执行查询操作，使用当前事务的连接
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_GET_OPERATION_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }
  }

  @Override
  public List<Result> scan(Scan scan) throws CrudException { // 执行Scan操作，查询多条记录，返回结果列表
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan操作对象并设置目标表（如果未设置）
    try {
      return jdbcService.scan(scan, connection); // 通过JDBC服务执行扫描操作，使用当前事务的连接
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_SCAN_OPERATION_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }
  }

  @Override
  public Scanner getScanner(Scan scan) throws CrudException { // 获取扫描器对象，用于流式读取大量数据，避免一次性加载所有结果到内存
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan操作对象并设置目标表（如果未设置）

    com.scalar.db.api.Scanner scanner; // 声明JDBC服务返回的扫描器对象
    try {
      scanner = jdbcService.getScanner(scan, connection, false); // 通过JDBC服务获取扫描器，使用当前事务连接，false表示不使用事务隔离
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_GETTING_SCANNER_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }

    return new AbstractTransactionCrudOperableScanner() { // 返回抽象事务CRUD可操作扫描器的匿名子类实现
      @Override
      public Optional<Result> one() throws CrudException { // 获取扫描器中的下一条结果记录
        try {
          return scanner.one(); // 调用底层扫描器的one方法获取单条记录
        } catch (ExecutionException e) { // 捕获执行异常
          throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
        }
      }

      @Override
      public List<Result> all() throws CrudException { // 获取扫描器中的所有结果记录
        try {
          return scanner.all(); // 调用底层扫描器的all方法获取所有记录
        } catch (ExecutionException e) { // 捕获执行异常
          throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
        }
      }

      @Override
      public void close() throws CrudException { // 关闭扫描器，释放数据库资源
        try {
          scanner.close(); // 调用底层扫描器的close方法关闭资源
        } catch (IOException e) { // 捕获IO异常
          throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
        }
      }
    };
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @Deprecated
  @Override
  public void put(Put put) throws CrudException { // 执行Put操作，插入或更新记录（已废弃，建议使用mutate方法）
    put = copyAndSetTargetToIfNot(put); // 复制Put操作对象并设置目标表（如果未设置）

    try {
      if (!jdbcService.put(put, connection)) { // 通过JDBC服务执行put操作，返回false表示条件不满足
        throwUnsatisfiedConditionException(put); // 抛出条件不满足异常
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_PUT_OPERATION_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  @Override
  public void put(List<Put> puts) throws CrudException { // 批量执行Put操作（已废弃，建议使用mutate方法）
    mutate(puts); // 委托给mutate方法处理批量put操作
  }

  @Override
  public void delete(Delete delete) throws CrudException { // 执行Delete操作，根据条件删除记录
    delete = copyAndSetTargetToIfNot(delete); // 复制Delete操作对象并设置目标表（如果未设置）

    try {
      if (!jdbcService.delete(delete, connection)) { // 通过JDBC服务执行delete操作，返回false表示条件不满足
        throwUnsatisfiedConditionException(delete); // 抛出条件不满足异常
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_DELETE_OPERATION_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }
  }

  /** @deprecated As of release 3.13.0. Will be removed in release 5.0.0. */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  @Override
  public void delete(List<Delete> deletes) throws CrudException { // 批量执行Delete操作（已废弃，建议使用mutate方法）
    mutate(deletes); // 委托给mutate方法处理批量delete操作
  }

  @Override
  public void insert(Insert insert) throws CrudException { // 执行Insert操作，插入新记录，如果记录已存在则抛出冲突异常
    insert = copyAndSetTargetToIfNot(insert); // 复制Insert操作对象并设置目标表（如果未设置）

    PutBuilder.Buildable buildable = // 创建Put构建器，将Insert转换为Put操作
        Put.newBuilder()
            .namespace(insert.forNamespace().orElse(null)) // 设置命名空间
            .table(insert.forTable().orElse(null)) // 设置表名
            .partitionKey(insert.getPartitionKey()); // 设置分区键
    insert.getClusteringKey().ifPresent(buildable::clusteringKey); // 如果存在聚类键，则设置聚类键
    insert.getColumns().values().forEach(buildable::value); // 设置所有列的值
    buildable.condition(ConditionBuilder.putIfNotExists()); // 设置条件为记录不存在才插入
    Put put = buildable.build(); // 构建Put操作对象

    try {
      if (!jdbcService.put(put, connection)) { // 通过JDBC服务执行put操作，返回false表示记录已存在
        throw new CrudConflictException( // 抛出CRUD冲突异常
            CoreError.JDBC_TRANSACTION_CONFLICT_OCCURRED_IN_INSERT.buildMessage(), txId); // 使用核心错误信息构建消息
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_INSERT_OPERATION_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }
  }

  @Override
  public void upsert(Upsert upsert) throws CrudException { // 执行Upsert操作，插入新记录或更新已存在的记录
    upsert = copyAndSetTargetToIfNot(upsert); // 复制Upsert操作对象并设置目标表（如果未设置）

    PutBuilder.Buildable buildable = // 创建Put构建器，将Upsert转换为Put操作
        Put.newBuilder()
            .namespace(upsert.forNamespace().orElse(null)) // 设置命名空间
            .table(upsert.forTable().orElse(null)) // 设置表名
            .partitionKey(upsert.getPartitionKey()); // 设置分区键
    upsert.getClusteringKey().ifPresent(buildable::clusteringKey); // 如果存在聚类键，则设置聚类键
    upsert.getColumns().values().forEach(buildable::value); // 设置所有列的值
    Put put = buildable.build(); // 构建Put操作对象

    try {
      jdbcService.put(put, connection); // 通过JDBC服务执行put操作，无条件插入或更新
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_UPSERT_OPERATION_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }
  }

  @Override
  public void update(Update update) throws CrudException { // 执行Update操作，更新已存在的记录，如果记录不存在则忽略
    update = copyAndSetTargetToIfNot(update); // 复制Update操作对象并设置目标表（如果未设置）
    ScalarDbUtils.checkUpdate(update); // 检查Update操作的有效性

    PutBuilder.Buildable buildable = // 创建Put构建器，将Update转换为Put操作
        Put.newBuilder()
            .namespace(update.forNamespace().orElse(null)) // 设置命名空间
            .table(update.forTable().orElse(null)) // 设置表名
            .partitionKey(update.getPartitionKey()); // 设置分区键
    update.getClusteringKey().ifPresent(buildable::clusteringKey); // 如果存在聚类键，则设置聚类键
    update.getColumns().values().forEach(buildable::value); // 设置所有要更新的列的值
    if (update.getCondition().isPresent()) { // 如果Update操作指定了条件
      if (update.getCondition().get() instanceof UpdateIf) { // 如果条件是UpdateIf类型
        buildable.condition(ConditionBuilder.putIf(update.getCondition().get().getExpressions())); // 设置PutIf条件
      } else { // 否则条件是UpdateIfExists类型
        assert update.getCondition().get() instanceof UpdateIfExists; // 断言条件类型
        buildable.condition(ConditionBuilder.putIfExists()); // 设置PutIfExists条件
      }
    } else { // 如果Update操作没有指定条件
      buildable.condition(ConditionBuilder.putIfExists()); // 默认使用PutIfExists条件
    }
    Put put = buildable.build(); // 构建Put操作对象

    try {
      if (!jdbcService.put(put, connection)) { // 通过JDBC服务执行put操作，返回false表示条件不满足
        if (update.getCondition().isPresent()) { // 如果Update操作指定了条件
          throwUnsatisfiedConditionException(update); // 抛出条件不满足异常
        }

        // If the condition is not specified, it means that the record does not exist. In this case,
        // we do nothing // 如果没有指定条件，表示记录不存在，这种情况下什么都不做
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw createCrudException( // 创建并抛出CRUD异常
          e, CoreError.JDBC_TRANSACTION_UPDATE_OPERATION_FAILED.buildMessage(e.getMessage())); // 使用核心错误信息构建消息
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException(e.getMessage(), e, txId); // 抛出CRUD异常，包含原始异常和事务ID
    }
  }

  @Override
  public void commit() throws CommitException, UnknownTransactionStatusException { // 提交事务，将所有操作持久化到数据库
    try {
      connection.commit(); // 提交当前事务的所有操作
    } catch (SQLException e) { // 捕获提交失败的SQL异常
      try {
        connection.rollback(); // 尝试回滚事务以保持数据一致性
      } catch (SQLException sqlException) { // 捕获回滚失败的SQL异常
        throw new UnknownTransactionStatusException( // 抛出未知事务状态异常，因为无法确定事务是否成功提交
            CoreError.JDBC_TRANSACTION_UNKNOWN_TRANSACTION_STATUS.buildMessage( // 使用核心错误信息构建消息
                sqlException.getMessage()), // 包含回滚失败的错误信息
            sqlException, // 原始异常
            txId); // 事务ID
      }
      throw createCommitException(e); // 抛出提交异常
    } finally { // 无论提交成功还是失败，都执行finally块
      try {
        connection.close(); // 关闭数据库连接，释放资源
      } catch (SQLException e) { // 捕获关闭连接失败的SQL异常
        logger.warn("Failed to close the connection", e); // 记录警告日志，但不影响事务提交结果
      }
    }
  }

  private void throwUnsatisfiedConditionException(Mutation mutation) // 抛出条件不满足异常的私有辅助方法
      throws UnsatisfiedConditionException {
    assert mutation instanceof Put || mutation instanceof Delete || mutation instanceof Update; // 断言mutation类型必须是Put、Delete或Update之一
    assert mutation.getCondition().isPresent(); // 断言mutation必须包含条件

    // Build the exception message // 构建异常消息
    MutationCondition condition = mutation.getCondition().get(); // 获取mutation的条件
    String conditionColumns = null; // 初始化条件列名字符串为null
    // For PutIf, DeleteIf, and UpdateIf, aggregate the condition columns to the message // 对于PutIf、DeleteIf和UpdateIf，聚合条件列名到消息中
    if (condition instanceof PutIf // 如果条件是PutIf类型
        || condition instanceof DeleteIf // 或者条件是DeleteIf类型
        || condition instanceof UpdateIf) { // 或者条件是UpdateIf类型
      List<ConditionalExpression> expressions = condition.getExpressions(); // 获取条件表达式列表
      conditionColumns = // 将条件列名聚合为逗号分隔的字符串
          expressions.stream()
              .map(expr -> expr.getColumn().getName()) // 提取每个表达式的列名
              .collect(Collectors.joining(", ")); // 用逗号和空格连接所有列名
    }

    throw new UnsatisfiedConditionException( // 抛出条件不满足异常
        CoreError.JDBC_TRANSACTION_CONDITION_NOT_SATISFIED.buildMessage( // 使用核心错误信息构建消息
            condition.getClass().getSimpleName(), // 条件类型的简单名称
            mutation.getClass().getSimpleName(), // mutation类型的简单名称
            conditionColumns == null ? "null" : "[" + conditionColumns + "]"), // 条件列名列表，如果为null则显示"null"
        txId); // 事务ID
  }

  @Override
  public void rollback() throws RollbackException { // 回滚事务，撤销所有未提交的操作
    try {
      if (connection.isClosed()) { // 检查连接是否已关闭
        // If the connection is already closed, do nothing here // 如果连接已经关闭，则什么都不做
        return; // 直接返回
      }

      connection.rollback(); // 执行回滚操作
    } catch (SQLException e) { // 捕获回滚失败的SQL异常
      throw new RollbackException( // 抛出回滚异常
          CoreError.JDBC_TRANSACTION_ROLLING_BACK_TRANSACTION_FAILED.buildMessage(e.getMessage()), // 使用核心错误信息构建消息
          e, // 原始异常
          txId); // 事务ID
    } finally { // 无论回滚成功还是失败，都执行finally块
      try {
        connection.close(); // 关闭数据库连接，释放资源
      } catch (SQLException e) { // 捕获关闭连接失败的SQL异常
        logger.warn("Failed to close the connection", e); // 记录警告日志，但不影响回滚结果
      }
    }
  }

  private CrudException createCrudException(SQLException e, String message) { // 根据SQL异常创建CRUD异常的私有辅助方法
    if (rdbEngine.isConflict(e)) { // 使用数据库引擎策略判断是否为冲突异常
      return new CrudConflictException( // 返回CRUD冲突异常
          CoreError.JDBC_TRANSACTION_CONFLICT_OCCURRED.buildMessage(e.getMessage()), e, txId); // 使用核心错误信息构建消息
    }
    return new CrudException(message, e, txId); // 返回普通的CRUD异常
  }

  private CommitException createCommitException(SQLException e) { // 根据SQL异常创建提交异常的私有辅助方法
    if (rdbEngine.isConflict(e)) { // 使用数据库引擎策略判断是否为冲突异常
      return new CommitConflictException( // 返回提交冲突异常
          CoreError.JDBC_TRANSACTION_CONFLICT_OCCURRED.buildMessage(e.getMessage()), e, txId); // 使用核心错误信息构建消息
    }
    return new CommitException( // 返回普通的提交异常
        CoreError.JDBC_TRANSACTION_COMMITTING_TRANSACTION_FAILED.buildMessage(e.getMessage()), // 使用核心错误信息构建消息
        e, // 原始异常
        txId); // 事务ID
  }
}
