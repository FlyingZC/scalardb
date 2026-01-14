package com.scalar.db.transaction.consensuscommit; // 共识提交事务包，包含共识提交协议的核心实现

import static com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils.createAfterImageColumnsFromBeforeImage; // 静态导入：从before image创建after image列的工具方法

import com.google.common.annotations.VisibleForTesting; // Google Guava注解：标记测试可见的成员
import com.google.common.util.concurrent.Futures; // Google Guava并发工具：Future操作工具类
import com.google.common.util.concurrent.ThreadFactoryBuilder; // Google Guava并发工具：线程工厂构建器
import com.google.common.util.concurrent.Uninterruptibles; // Google Guava并发工具：不可中断的工具方法
import com.scalar.db.api.Operation; // ScalarDB API：操作基类
import com.scalar.db.api.Selection; // ScalarDB API：选择操作接口
import com.scalar.db.api.TableMetadata; // ScalarDB API：表元数据接口
import com.scalar.db.api.TransactionState; // ScalarDB API：事务状态枚举
import com.scalar.db.common.CoreError; // ScalarDB通用：核心错误定义
import com.scalar.db.common.ResultImpl; // ScalarDB通用：结果实现类
import com.scalar.db.exception.storage.ExecutionException; // ScalarDB异常：存储执行异常
import com.scalar.db.exception.transaction.CrudException; // ScalarDB异常：CRUD操作异常
import com.scalar.db.io.BigIntColumn; // ScalarDB IO：大整数列类型
import com.scalar.db.io.BlobColumn; // ScalarDB IO：二进制大对象列类型
import com.scalar.db.io.BooleanColumn; // ScalarDB IO：布尔列类型
import com.scalar.db.io.Column; // ScalarDB IO：列基类
import com.scalar.db.io.DataType; // ScalarDB IO：数据类型枚举
import com.scalar.db.io.DateColumn; // ScalarDB IO：日期列类型
import com.scalar.db.io.DoubleColumn; // ScalarDB IO：双精度浮点列类型
import com.scalar.db.io.FloatColumn; // ScalarDB IO：单精度浮点列类型
import com.scalar.db.io.IntColumn; // ScalarDB IO：整数列类型
import com.scalar.db.io.Key; // ScalarDB IO：键类型
import com.scalar.db.io.TextColumn; // ScalarDB IO：文本列类型
import com.scalar.db.io.TimeColumn; // ScalarDB IO：时间列类型
import com.scalar.db.io.TimestampColumn; // ScalarDB IO：时间戳列类型
import com.scalar.db.io.TimestampTZColumn; // ScalarDB IO：带时区时间戳列类型
import com.scalar.db.util.ScalarDbUtils; // ScalarDB工具：通用工具类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // FindBugs注解：抑制警告
import java.util.HashMap; // Java集合：哈希映射
import java.util.LinkedHashSet; // Java集合：链式哈希集合
import java.util.Map; // Java集合：映射接口
import java.util.Objects; // Java工具：对象工具类
import java.util.Optional; // Java工具：可选值容器
import java.util.concurrent.ExecutorService; // Java并发：执行服务接口
import java.util.concurrent.Executors; // Java并发：执行器工厂
import java.util.concurrent.Future; // Java并发：异步结果接口

public class RecoveryExecutor implements AutoCloseable { // 恢复执行器：负责处理共识提交协议中的记录恢复逻辑，实现AutoCloseable接口以支持资源自动管理

  private final Coordinator coordinator; // 协调器：管理事务状态的协调组件，用于查询事务的提交/中止状态
  private final RecoveryHandler recovery; // 恢复处理器：执行实际的记录恢复操作，如回滚未提交的事务
  private final TransactionTableMetadataManager tableMetadataManager; // 事务表元数据管理器：管理事务表的元数据信息，包括before image列名等
  private final ExecutorService executorService; // 线程池：异步执行恢复操作，避免阻塞主线程

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许外部引用传入的可变对象
  public RecoveryExecutor( // 构造函数：初始化恢复执行器
      Coordinator coordinator, // 协调器实例，用于查询事务状态
      RecoveryHandler recovery, // 恢复处理器实例，用于执行恢复操作
      TransactionTableMetadataManager tableMetadataManager) { // 事务表元数据管理器实例
    this.coordinator = Objects.requireNonNull(coordinator); // 验证并设置协调器，确保非空
    this.recovery = Objects.requireNonNull(recovery); // 验证并设置恢复处理器，确保非空
    this.tableMetadataManager = Objects.requireNonNull(tableMetadataManager); // 验证并设置元数据管理器，确保非空
    executorService = // 创建缓存线程池，用于异步执行恢复任务
        Executors.newCachedThreadPool( // 使用缓存线程池，根据需要动态创建线程
            new ThreadFactoryBuilder() // 构建线程工厂
                .setNameFormat("recovery-executor-%d") // 设置线程名称格式，便于调试和监控
                .setDaemon(true) // 设置为守护线程，JVM退出时不会阻塞
                .build()); // 构建线程工厂并创建线程池
  }

  public Result execute( // 执行恢复操作：根据恢复类型处理未提交的记录并返回恢复结果
      Snapshot.Key key, // 快照键：标识需要恢复的记录位置
      Selection selection, // 选择操作：包含查询条件和表信息
      TransactionResult result, // 事务结果：包含记录的事务状态和before/after image
      String transactionId, // 事务ID：当前事务的标识符
      RecoveryType recoveryType) // 恢复类型：指定恢复策略（返回最新结果并恢复、返回已提交结果并恢复、返回已提交结果不恢复）
      throws CrudException { // 可能抛出CRUD异常
    assert !result.isCommitted(); // 断言：确保结果不是已提交状态，否则不应该触发恢复

    Optional<TransactionResult> recoveredResult; // 恢复后的结果：根据恢复类型计算出的最终结果
    Future<Void> future; // 异步恢复任务：用于跟踪恢复操作的完成状态

    switch (recoveryType) { // 根据恢复类型执行不同的恢复逻辑
      case RETURN_LATEST_RESULT_AND_RECOVER: // 情况1：返回最新结果并执行恢复
        Optional<Coordinator.State> state = getCoordinatorState(result.getId()); // 获取事务状态：从协调器查询该事务的最终状态（已提交/已中止/未知）

        throwUncommittedRecordExceptionIfTransactionNotExpired( // 检查事务是否过期：如果事务未过期，抛出未提交记录异常
            state, // 事务状态
            selection, // 选择操作
            result, // 事务结果
            transactionId); // 事务ID

        // Return the latest result
        recoveredResult = createRecoveredResult(state, selection, result, transactionId); // 创建恢复结果：根据事务状态决定返回before image还是after image

        // Recover the record
        future = // 提交异步恢复任务到线程池
            executorService.submit( // 异步执行恢复操作
                () -> { // Lambda表达式：恢复任务的具体逻辑
                  recovery.recover(selection, result, state); // 调用恢复处理器执行实际的恢复操作
                  return null; // 返回null，因为恢复操作的返回值通过recoveredResult传递
                }); // 提交任务

        break; // 跳出switch语句
      case RETURN_COMMITTED_RESULT_AND_RECOVER: // 情况2：返回已提交结果（before image）并执行恢复
        // Return the committed result
        recoveredResult = createRecordFromBeforeImage(selection, result, transactionId); // 创建恢复结果：使用before image构建结果（假设事务已中止）

        // Recover the record
        future = // 提交异步恢复任务到线程池
            executorService.submit( // 异步执行恢复操作
                () -> { // Lambda表达式：恢复任务的具体逻辑
                  Optional<Coordinator.State> s = getCoordinatorState(result.getId()); // 获取事务状态：从协调器查询该事务的最终状态

                  throwUncommittedRecordExceptionIfTransactionNotExpired( // 检查事务是否过期：如果事务未过期，抛出未提交记录异常
                      s, // 事务状态
                      selection, // 选择操作
                      result, // 事务结果
                      transactionId); // 事务ID

                  recovery.recover(selection, result, s); // 调用恢复处理器执行实际的恢复操作
                  return null; // 返回null，因为恢复操作的返回值通过recoveredResult传递
                }); // 提交任务

        break; // 跳出switch语句
      case RETURN_COMMITTED_RESULT_AND_NOT_RECOVER: // 情况3：返回已提交结果（before image）但不执行恢复
        // Return the committed result
        recoveredResult = createRecordFromBeforeImage(selection, result, transactionId); // 创建恢复结果：使用before image构建结果（假设事务已中止）

        // No need to recover the record
        future = Futures.immediateFuture(null); // 创建已完成的Future，表示不需要执行恢复操作

        break; // 跳出switch语句
      default: // 默认情况：未知的恢复类型
        throw new AssertionError("Unknown recovery type: " + recoveryType); // 抛出断言错误：不应该执行到这里
    }

    return new Result(key, recoveredResult, future); // 返回恢复结果对象，包含快照键、恢复结果和异步恢复任务
  }

  private Optional<Coordinator.State> getCoordinatorState(String transactionId) // 获取协调器状态：从协调器查询指定事务的最终状态
      throws CrudException { // 可能抛出CRUD异常
    try { // 尝试获取事务状态
      return coordinator.getState(transactionId); // 调用协调器获取事务状态
    } catch (CoordinatorException e) { // 捕获协调器异常
      throw new CrudException( // 转换为CRUD异常
          CoreError.CONSENSUS_COMMIT_RECOVERING_RECORDS_FAILED.buildMessage(e.getMessage()), // 构建错误消息：恢复记录失败
          e, // 原始异常
          transactionId); // 事务ID
    }
  }

  private Optional<TransactionResult> createRecoveredResult( // 创建恢复结果：根据事务状态决定返回before image还是after image
      Optional<Coordinator.State> state, // 事务状态：从协调器获取的事务状态
      Selection selection, // 选择操作：包含查询条件和表信息
      TransactionResult result, // 事务结果：包含记录的事务状态和before/after image
      String transactionId) // 事务ID：当前事务的标识符
      throws CrudException { // 可能抛出CRUD异常
    if (!state.isPresent() || state.get().getState() == TransactionState.ABORTED) { // 如果事务状态不存在或已中止
      return createRecordFromBeforeImage(selection, result, transactionId); // 返回before image：事务已中止，应该返回事务前的状态
    } else { // 否则（事务已提交）
      assert state.get().getState() == TransactionState.COMMITTED; // 断言：确保事务状态是已提交
      return createResultFromAfterImage(selection, result, transactionId); // 返回after image：事务已提交，应该返回事务后的状态
    }
  }

  private void throwUncommittedRecordExceptionIfTransactionNotExpired( // 检查事务是否过期：如果事务未过期，抛出未提交记录异常
      Optional<Coordinator.State> state, // 事务状态：从协调器获取的事务状态
      Selection selection, // 选择操作：包含查询条件和表信息
      TransactionResult result, // 事务结果：包含记录的事务状态和before/after image
      String transactionId) // 事务ID：当前事务的标识符
      throws CrudException { // 可能抛出CRUD异常
    assert selection.forFullTableName().isPresent(); // 断言：确保选择操作包含完整的表名

    if (!state.isPresent() && !recovery.isTransactionExpired(result)) { // 如果事务状态未知且事务未过期
      TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据：包含before image列名等信息
          getTransactionTableMetadata(selection, transactionId); // 调用元数据管理器获取表元数据
      throw new UncommittedRecordException( // 抛出未提交记录异常：读取到了未提交的记录且事务未过期
          selection, // 选择操作
          result, // 事务结果
          CoreError.CONSENSUS_COMMIT_READ_UNCOMMITTED_RECORD.buildMessage( // 构建错误消息：读取未提交记录
              selection.forFullTableName().get(), // 完整表名
              ScalarDbUtils.getPartitionKey(result, transactionTableMetadata.getTableMetadata()), // 分区键
              ScalarDbUtils.getClusteringKey(result, transactionTableMetadata.getTableMetadata()), // 聚集键
              result.getId()), // 事务ID
          transactionId); // 事务ID
    }
  }

  private Optional<TransactionResult> createRecordFromBeforeImage( // 从before image创建记录：使用事务前的状态构建结果
      Selection selection, // 选择操作：包含查询条件和表信息
      TransactionResult result, // 事务结果：包含记录的事务状态和before/after image
      String transactionId) // 事务ID：当前事务的标识符
      throws CrudException { // 可能抛出CRUD异常
    if (!result.hasBeforeImage()) { // 如果结果没有before image
      return Optional.empty(); // 返回空结果：无法恢复，记录可能已被删除
    }

    TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据：包含before image列名等信息
        getTransactionTableMetadata(selection, transactionId); // 调用元数据管理器获取表元数据
    LinkedHashSet<String> beforeImageColumnNames = // 获取before image列名：需要包含在结果中的列
        transactionTableMetadata.getBeforeImageColumnNames(); // 从元数据中获取before image列名集合
    TableMetadata tableMetadata = // 获取表元数据：包含列的数据类型等信息
        transactionTableMetadata.getTableMetadata(); // 从事务表元数据中获取表元数据

    Map<String, Column<?>> columns = new HashMap<>(); // 列映射：存储恢复后的列数据

    createAfterImageColumnsFromBeforeImage(columns, result, beforeImageColumnNames); // 从before image创建after image列：将before image中的列复制到结果中

    Key partitionKey = ScalarDbUtils.getPartitionKey(result, tableMetadata); // 获取分区键：从结果中提取分区键
    partitionKey.getColumns().forEach(c -> columns.put(c.getName(), c)); // 添加分区键列：将分区键的所有列添加到结果中

    Optional<Key> clusteringKey = ScalarDbUtils.getClusteringKey(result, tableMetadata); // 获取聚集键：从结果中提取聚集键
    clusteringKey.ifPresent(k -> k.getColumns().forEach(c -> columns.put(c.getName(), c))); // 添加聚集键列：如果存在聚集键，将其所有列添加到结果中

    addNullBeforeImageColumns(columns, beforeImageColumnNames, tableMetadata); // 添加null的before image列：将before image列名中不存在的列设置为null

    return Optional.of(new TransactionResult(new ResultImpl(columns, tableMetadata))); // 返回事务结果：使用恢复后的列和表元数据创建结果
  }

  private Optional<TransactionResult> createResultFromAfterImage( // 从after image创建结果：使用事务后的状态构建结果
      Selection selection, // 选择操作：包含查询条件和表信息
      TransactionResult result, // 事务结果：包含记录的事务状态和before/after image
      String transactionId) // 事务ID：当前事务的标识符
      throws CrudException { // 可能抛出CRUD异常
    if (result.getState() == TransactionState.DELETED) { // 如果记录状态是已删除
      return Optional.empty(); // 返回空结果：记录已被删除
    }

    assert result.getState() == TransactionState.PREPARED; // 断言：确保记录状态是已准备

    TransactionTableMetadata transactionTableMetadata = // 获取事务表元数据：包含before image列名等信息
        getTransactionTableMetadata(selection, transactionId); // 调用元数据管理器获取表元数据
    TableMetadata tableMetadata = // 获取表元数据：包含列的数据类型等信息
        transactionTableMetadata.getTableMetadata(); // 从事务表元数据中获取表元数据

    Map<String, Column<?>> columns = new HashMap<>(); // 列映射：存储恢复后的列数据
    result // 遍历结果中的所有列
        .getColumns() // 获取列映射
        .forEach( // 对每一列执行处理
            (columnName, column) -> { // 列名和列对象
              if (columnName.equals(Attribute.STATE)) { // 如果列名是状态列
                // Set the state to COMMITTED
                columns.put( // 设置状态为已提交
                    Attribute.STATE, // 状态列名
                    IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get())); // 使用整数类型存储已提交状态
              } else { // 否则（非状态列）
                columns.put(columnName, column); // 直接复制列到结果中
              }
            }); // 结束forEach循环

    long committedAt = getCommittedAt(); // 获取提交时间戳：使用当前时间作为提交时间
    columns.put(Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, committedAt)); // 添加提交时间列：使用大整数类型存储提交时间戳

    addNullBeforeImageColumns( // 添加null的before image列：将before image列名中不存在的列设置为null
        columns, // 列映射
        transactionTableMetadata.getBeforeImageColumnNames(), // before image列名集合
        tableMetadata); // 表元数据

    return Optional.of(new TransactionResult(new ResultImpl(columns, tableMetadata))); // 返回事务结果：使用恢复后的列和表元数据创建结果
  }

  @VisibleForTesting // 测试可见：标记为测试可见的方法
  long getCommittedAt() { // 获取提交时间戳：返回当前时间作为提交时间
    // Use the current time as the committedAt timestamp. Note that this is not the actual
    // committedAt timestamp of the record
    return System.currentTimeMillis(); // 使用当前时间戳：注意这不是记录的实际提交时间戳，而是恢复时的时间戳
  }

  private void addNullBeforeImageColumns( // 添加null的before image列：将before image列名中不存在的列设置为null
      Map<String, Column<?>> columns, // 列映射：存储恢复后的列数据
      LinkedHashSet<String> beforeImageColumnNames, // before image列名集合：需要设置为null的列名
      TableMetadata tableMetadata) { // 表元数据：包含列的数据类型等信息
    for (String beforeImageColumnName : beforeImageColumnNames) { // 遍历before image列名集合
      DataType columnDataType = tableMetadata.getColumnDataType(beforeImageColumnName); // 获取列的数据类型
      switch (columnDataType) { // 根据数据类型创建对应的null列
        case BOOLEAN: // 布尔类型
          columns.put(beforeImageColumnName, BooleanColumn.ofNull(beforeImageColumnName)); // 添加null布尔列
          break; // 跳出switch
        case INT: // 整数类型
          columns.put(beforeImageColumnName, IntColumn.ofNull(beforeImageColumnName)); // 添加null整数列
          break; // 跳出switch
        case BIGINT: // 大整数类型
          columns.put(beforeImageColumnName, BigIntColumn.ofNull(beforeImageColumnName)); // 添加null大整数列
          break; // 跳出switch
        case FLOAT: // 单精度浮点类型
          columns.put(beforeImageColumnName, FloatColumn.ofNull(beforeImageColumnName)); // 添加null浮点列
          break; // 跳出switch
        case DOUBLE: // 双精度浮点类型
          columns.put(beforeImageColumnName, DoubleColumn.ofNull(beforeImageColumnName)); // 添加null双精度浮点列
          break; // 跳出switch
        case TEXT: // 文本类型
          columns.put(beforeImageColumnName, TextColumn.ofNull(beforeImageColumnName)); // 添加null文本列
          break; // 跳出switch
        case BLOB: // 二进制大对象类型
          columns.put(beforeImageColumnName, BlobColumn.ofNull(beforeImageColumnName)); // 添加null二进制大对象列
          break; // 跳出switch
        case DATE: // 日期类型
          columns.put(beforeImageColumnName, DateColumn.ofNull(beforeImageColumnName)); // 添加null日期列
          break; // 跳出switch
        case TIME: // 时间类型
          columns.put(beforeImageColumnName, TimeColumn.ofNull(beforeImageColumnName)); // 添加null时间列
          break; // 跳出switch
        case TIMESTAMP: // 时间戳类型
          columns.put(beforeImageColumnName, TimestampColumn.ofNull(beforeImageColumnName)); // 添加null时间戳列
          break; // 跳出switch
        case TIMESTAMPTZ: // 带时区时间戳类型
          columns.put(beforeImageColumnName, TimestampTZColumn.ofNull(beforeImageColumnName)); // 添加null带时区时间戳列
          break; // 跳出switch
        default: // 默认情况：未知的数据类型
          throw new AssertionError("Unknown data type: " + columnDataType); // 抛出断言错误：不应该执行到这里
      }
    }
  }

  private TransactionTableMetadata getTransactionTableMetadata( // 获取事务表元数据：从元数据管理器获取指定表的事务元数据
      Operation operation, // 操作：包含表名等信息
      String transactionId) // 事务ID：当前事务的标识符
      throws CrudException { // 可能抛出CRUD异常
    assert operation.forFullTableName().isPresent(); // 断言：确保操作包含完整的表名

    try { // 尝试获取事务表元数据
      return ConsensusCommitUtils.getTransactionTableMetadata(tableMetadataManager, operation); // 调用工具方法获取事务表元数据
    } catch (ExecutionException e) { // 捕获执行异常
      throw new CrudException( // 转换为CRUD异常
          CoreError.GETTING_TABLE_METADATA_FAILED.buildMessage(operation.forFullTableName().get()), // 构建错误消息：获取表元数据失败
          e, // 原始异常
          transactionId); // 事务ID
    }
  }

  @Override // 重写接口方法
  public void close() { // 关闭资源：关闭线程池并等待所有任务完成
    executorService.shutdown(); // 关闭线程池：不再接受新任务
    Uninterruptibles.awaitTerminationUninterruptibly(executorService); // 等待线程池终止：不可中断地等待所有任务完成
  }

  public static class Result { // 结果类：封装恢复操作的结果，包括快照键、恢复结果和异步恢复任务
    public final Snapshot.Key key; // 快照键：标识需要恢复的记录位置

    // The recovered result
    public final Optional<TransactionResult> recoveredResult; // 恢复结果：恢复后的记录，可能为空

    // The future that completes when the recovery is done
    public final Future<Void> recoveryFuture; // 恢复任务Future：异步恢复任务的完成状态

    public Result( // 构造函数：初始化结果对象
        Snapshot.Key key, // 快照键：标识需要恢复的记录位置
        Optional<TransactionResult> recoveredResult, // 恢复结果：恢复后的记录，可能为空
        Future<Void> recoveryFuture) { // 恢复任务Future：异步恢复任务的完成状态
      this.key = key; // 设置快照键
      this.recoveredResult = recoveredResult; // 设置恢复结果
      this.recoveryFuture = recoveryFuture; // 设置恢复任务Future
    }
  }

  public enum RecoveryType { // 恢复类型枚举：定义不同的恢复策略
    RETURN_LATEST_RESULT_AND_RECOVER, // 返回最新结果并恢复：根据事务状态返回before/after image，并异步执行恢复
    RETURN_COMMITTED_RESULT_AND_RECOVER, // 返回已提交结果并恢复：返回before image，并异步执行恢复
    RETURN_COMMITTED_RESULT_AND_NOT_RECOVER // 返回已提交结果不恢复：返回before image，但不执行恢复
  }
}