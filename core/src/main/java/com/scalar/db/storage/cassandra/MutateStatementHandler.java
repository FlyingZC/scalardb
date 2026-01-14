package com.scalar.db.storage.cassandra;

import com.datastax.driver.core.BoundStatement;
import com.datastax.driver.core.ConsistencyLevel;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.WriteType;
import com.datastax.driver.core.exceptions.WriteTimeoutException;
import com.datastax.driver.core.querybuilder.BuiltStatement;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Operation;
import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import java.util.Collections;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

/** An abstraction for handler classes for mutate statements */ // 用于处理变更语句（INSERT、UPDATE、DELETE等）的处理程序类的抽象基类，提供了Cassandra变更操作的通用处理逻辑和异常处理机制
@ThreadSafe // 标注该类是线程安全的，可以在多线程环境下安全使用
public abstract class MutateStatementHandler extends StatementHandler { // 变更语句处理器的抽象类，继承自StatementHandler，专门处理Cassandra的写入操作（INSERT、UPDATE、DELETE），提供了条件写入、一致性级别设置、Paxos协议支持等核心功能
  public MutateStatementHandler(Session session) { // 构造函数，接收Cassandra Session对象用于执行数据库操作
    super(session); // 调用父类StatementHandler的构造函数，初始化session成员变量
  }

  /**
   * Executes the specified {@link Mutation} {@link Operation}
   *
   * @param operation {@link Mutation} operation
   * @return a {@code ResultSet}
   * @throws ReadRepairableExecutionException if the execution partially fails, which can be
   *     repaired by a following read
   * @throws ExecutionException if the execution fails
   */
  @Override
  @Nonnull
  public ResultSet handle(Operation operation) throws ExecutionException { // 处理变更操作的核心方法，执行INSERT/UPDATE/DELETE等操作，支持条件写入（CAS操作），并处理各种超时和异常情况
    try { // 开始try-catch块，用于捕获和处理Cassandra执行过程中的各种异常
      ResultSet results = handleInternal(operation); // 调用内部处理方法执行实际的数据库操作，该方法由子类实现（InsertStatementHandler、UpdateStatementHandler、DeleteStatementHandler等）

      Mutation mutation = (Mutation) operation; // 将Operation类型转换为Mutation类型，因为只有Mutation操作才有条件（Condition）
      if (mutation.getCondition().isPresent() && !results.one().getBool(0)) { // 如果操作带有条件（Conditional Mutation），且条件不满足（结果集第一列的布尔值为false），则抛出NoMutationException异常
        throw new NoMutationException( // 抛出无变更异常，表示条件不满足导致操作未执行
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(mutation)); // 构建异常消息，包含未应用的Mutation对象列表
      }
      return results; // 返回执行结果ResultSet，供调用者使用
    } catch (WriteTimeoutException e) { // 捕获Cassandra写入超时异常，根据不同的写入类型进行精细化处理
      if (e.getWriteType() == WriteType.CAS) { // 如果超时发生在Paxos协议的CAS（Compare And Set）阶段
        throw new ExecutionException( // 抛出执行异常，表示Paxos阶段的写入超时
            CoreError.CASSANDRA_WRITE_TIMEOUT_IN_PAXOS_PHASE_IN_MUTATION.buildMessage(), e); // 构建Paxos阶段超时的错误消息
      } else if (e.getWriteType() == WriteType.SIMPLE) { // 如果超时发生在简单写入阶段（非CAS操作）
        Mutation mutation = (Mutation) operation; // 将Operation转换为Mutation类型
        if (mutation.getCondition().isPresent()) { // 如果操作带有条件（说明是轻量级事务操作）
          // learn phase needs to be repaired (by re-reading) // Paxos协议的learn阶段需要修复，通过重新读取数据来完成
          throw new ReadRepairableExecutionException( // 抛出可读修复的执行异常，表示learn阶段超时但可以通过读操作修复
              CoreError.CASSANDRA_WRITE_TIMEOUT_IN_LEARN_PHASE_IN_MUTATION.buildMessage(), e); // 构建learn阶段超时的错误消息
        } else { // 如果操作不带条件（普通写入操作）
          throw new ExecutionException( // 抛出执行异常，表示简单写入操作失败
              CoreError.CASSANDRA_WRITE_TIMEOUT_SIMPLE_WRITE_OPERATION_FAILED_IN_MUTATION // 构建简单写入失败的错误消息
                  .buildMessage(),
              e); // 传递原始异常
        }
      } else { // 如果是其他类型的写入超时（如BATCH、UNLOGGED_BATCH等）
        throw new ExecutionException( // 抛出执行异常，表示未知类型的写入超时
            CoreError.CASSANDRA_WRITE_TIMEOUT_WITH_OTHER_WRITE_TYPE_IN_MUTATION.buildMessage(), e); // 构建其他写入类型超时的错误消息
      }
    } catch (RuntimeException e) { // 捕获其他运行时异常（如网络错误、认证错误等）
      throw new ExecutionException( // 抛出执行异常，包装原始异常信息
          CoreError.CASSANDRA_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建通用的Cassandra错误消息，包含原始异常的详细信息
    }
  }

  @Override
  protected void overwriteConsistency(BoundStatement bound, Operation operation) { // 重写一致性级别的方法，为条件写入操作设置特殊的Paxos协议所需的一致性级别
    ((Mutation) operation) // 将Operation转换为Mutation类型
        .getCondition() // 获取条件（Optional<Condition>）
        .ifPresent( // 如果条件存在，则执行以下逻辑
            c -> { // 条件存在时的处理逻辑
              bound.setConsistencyLevel(ConsistencyLevel.QUORUM); // 设置一致性级别为QUORUM，用于Paxos协议的learn阶段，确保大多数副本确认
              bound.setSerialConsistencyLevel(ConsistencyLevel.SERIAL); // 设置串行一致性级别为SERIAL，用于Paxos协议的paxos阶段（prepare/propose），确保线性一致性
            });
  }

  protected void setCondition(BuiltStatement statement, Mutation mutation) { // 设置条件（WHERE子句）到构建的语句中，将Mutation的Condition转换为Cassandra的IF条件
    mutation.getCondition().ifPresent(c -> c.accept(new ConditionSetter(statement))); // 如果Mutation有条件，则使用ConditionSetter访问器模式将条件设置到Cassandra语句中
  }

  protected void bindCondition(ValueBinder binder, Mutation mutation) { // 绑定条件的参数值到预编译语句中，将Condition中的表达式值绑定到BoundStatement的参数占位符
    mutation
        .getCondition() // 获取条件（Optional<Condition>）
        .ifPresent( // 如果条件存在，则执行以下逻辑
            c -> c.getExpressions().forEach(e -> e.getColumn().accept(binder))); // 遍历条件中的所有表达式，对每个表达式的列使用ValueBinder访问器模式绑定值到预编译语句
  }
}