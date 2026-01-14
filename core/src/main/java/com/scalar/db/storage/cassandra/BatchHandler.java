package com.scalar.db.storage.cassandra;

import static com.google.common.base.Preconditions.checkNotNull;

import com.datastax.driver.core.BatchStatement;
import com.datastax.driver.core.ConsistencyLevel;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.WriteType;
import com.datastax.driver.core.exceptions.WriteTimeoutException;
import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.Mutation;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An executor for a batch statement // 批量语句执行器，负责在Cassandra中批量执行多个Mutation操作
 *
 * @author Hiroyuki Yamada // 作者信息
 */
@ThreadSafe // 标记此类是线程安全的，可以在多线程环境下安全使用
public class BatchHandler { // 批量操作处理器类，负责将多个Mutation操作打包成Cassandra的BatchStatement执行
  static final Logger logger = LoggerFactory.getLogger(BatchHandler.class); // 日志记录器，用于记录批量操作过程中的关键信息和异常
  private final Session session; // Cassandra会话对象，用于执行CQL语句，是连接到Cassandra集群的核心接口
  private final StatementHandlerManager handlers; // 语句处理器管理器，用于为不同类型的Mutation选择合适的StatementHandler

  /**
   * Constructs a {@code BatchHandler} with the specified {@link Session} and {@link
   * StatementHandlerManager} // 使用指定的Session和StatementHandlerManager构造BatchHandler
   *
   * @param session {@code Session} to create a statement with // 用于创建语句的Cassandra会话对象
   * @param handlers {@code StatementHandlerManager} // 语句处理器管理器，管理不同类型Mutation的处理器
   */
  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许暴露可变的外部引用
  public BatchHandler(Session session, StatementHandlerManager handlers) { // 构造函数，初始化BatchHandler实例
    this.session = checkNotNull(session); // 验证session不为null并赋值，确保会话对象有效
    this.handlers = checkNotNull(handlers); // 验证handlers不为null并赋值，确保处理器管理器有效
  }

  /**
   * Execute the specified list of {@link Mutation}s in batch. All the {@link Mutation}s in the list
   * must be for the same partition. // 批量执行指定的Mutation列表，列表中的所有Mutation必须属于同一个分区
   *
   * @param mutations a list of {@code Mutation}s to execute // 要执行的Mutation列表
   * @throws NoMutationException if at least one of conditional {@code Mutation}s fails because it
   *     didn't meet the condition // 如果至少一个条件Mutation因不满足条件而失败，抛出此异常
   * @throws ExecutionException if the execution fails // 如果执行失败，抛出此异常
   */
  public void handle(List<? extends Mutation> mutations) throws ExecutionException { // 处理批量Mutation操作的主方法
    try { // 开始执行批量操作，捕获可能的异常
      ResultSet results = execute(mutations); // 执行批量操作并获取结果集
      // it's for conditional update. non-conditional update always return true // 这是为了条件更新，非条件更新总是返回true
      if (!results.wasApplied()) { // 检查结果是否成功应用，主要用于条件更新场景
        throw new NoMutationException(CoreError.NO_MUTATION_APPLIED.buildMessage(), mutations); // 如果条件未满足导致操作未应用，抛出NoMutationException
      } // 结束条件检查
    } catch (WriteTimeoutException e) { // 捕获Cassandra写入超时异常
      logger.warn("Write timeout happened during batch mutate operation", e); // 记录写入超时警告日志，包含异常堆栈
      WriteType writeType = e.getWriteType(); // 获取写入超时的具体类型，用于判断超时发生在哪个阶段
      if (writeType == WriteType.BATCH_LOG) { // 如果超时发生在批处理日志阶段
        // A timeout occurred while the coordinator was waiting for the batch log replicas to
        // acknowledge the log. Thus, the batch may or may not be applied. // 协调器等待批处理日志副本确认日志时发生超时，因此批处理可能已应用也可能未应用
        throw new ExecutionException(CoreError.CASSANDRA_LOGGING_FAILED_IN_BATCH.buildMessage(), e); // 抛出执行异常，标识批处理日志失败
      } else if (writeType == WriteType.BATCH) { // 如果超时发生在批处理执行阶段
        logger.warn("Logging succeeded, but mutations in the batch partially failed", e); // 记录警告：日志成功但批处理中的部分变更失败
      } else { // 其他类型的写入超时
        throw new ExecutionException( // 抛出执行异常，标识批处理中的操作失败
            CoreError.CASSANDRA_OPERATION_FAILED_IN_BATCH.buildMessage(writeType), e); // 构建包含写入类型的错误消息
      } // 结束超时类型判断
    } catch (RuntimeException e) { // 捕获其他运行时异常
      throw new ExecutionException( // 抛出执行异常，包装原始异常
          CoreError.CASSANDRA_ERROR_OCCURRED_IN_BATCH.buildMessage(e.getMessage()), e); // 构建包含异常消息的错误信息
    } // 结束异常处理
  } // 结束handle方法

  private ResultSet execute(List<? extends Mutation> mutations) { // 执行批量Mutation操作的私有方法，返回结果集
    BatchStatement batch = new BatchStatement(); // 创建Cassandra的BatchStatement对象，用于打包多个语句
    BatchComposer composer = new BatchComposer(batch, handlers); // 创建批处理组合器，负责将Mutation转换为Cassandra语句并添加到BatchStatement中

    boolean conditional = false; // 标记是否存在条件Mutation，用于决定是否设置Paxos相关的一致性级别
    for (Mutation mutation : mutations) { // 遍历所有Mutation
      if (mutation.getCondition().isPresent()) { // 检查当前Mutation是否包含条件
        conditional = true; // 如果存在条件，将标记设为true
      } // 结束条件检查
      // appropriate statement handler is selected here // 在这里选择合适的语句处理器
      mutation.accept(composer); // 使用访问者模式，让Mutation自己调用BatchComposer的相应方法来构建语句
    } // 结束Mutation遍历

    if (conditional) { // 如果存在条件Mutation
      setConsistencyForConditionalMutation(batch); // 设置条件更新所需的一致性级别（包括序列一致性）
    } // 结束条件检查
    return session.execute(batch); // 执行批处理语句并返回结果集
  } // 结束execute方法

  @VisibleForTesting // 标记为测试可见，允许单元测试访问此方法
  void setConsistencyForConditionalMutation(BatchStatement statement) { // 为条件Mutation设置一致性级别的方法
    statement.setConsistencyLevel(ConsistencyLevel.QUORUM); // for learn phase // 设置一致性级别为QUORUM，用于Paxos的学习阶段，确保大多数副本确认
    statement.setSerialConsistencyLevel(ConsistencyLevel.SERIAL); // for paxos phase // 设置序列一致性级别为SERIAL，用于Paxos的投票阶段，确保线性一致性
  } // 结束setConsistencyForConditionalMutation方法
} // 结束BatchHandler类