package com.scalar.db.storage.cassandra;

import static com.google.common.base.Preconditions.checkNotNull;

import com.datastax.driver.core.BoundStatement;
import com.datastax.driver.core.ConsistencyLevel;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Session;
import com.google.common.base.Joiner;
import com.scalar.db.api.Consistency;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Selection;
import com.scalar.db.exception.storage.ExecutionException;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

/** A handler class for statements */ // 语句处理器的抽象基类，负责在 Cassandra 存储层中处理各种数据库操作语句的执行流程
@ThreadSafe // 标记该类为线程安全的，允许多个线程并发调用该类的方法
public abstract class StatementHandler { // 抽象语句处理器类，定义了 Cassandra 语句执行的通用框架和模板方法
  protected final Session session; // Cassandra 会话对象，用于与 Cassandra 集群进行通信，是线程安全的
  protected final StatementCache cache; // 预编译语句缓存，用于缓存 PreparedStatement 对象以提高性能，避免重复编译相同的 CQL 语句

  /**
   * Constructs a {@code StatementHandler} with the specified {@link Session} and a new {@link
   * StatementCache}
   *
   * @param session {@code Session}
   */
  protected StatementHandler(Session session) { // 构造函数，初始化语句处理器，接收 Cassandra 会话对象
    this.session = checkNotNull(session); // 使用 Guava 的 checkNotNull 确保 session 参数不为 null，否则抛出 NullPointerException
    cache = new StatementCache(); // 创建一个新的预编译语句缓存实例，用于后续缓存 PreparedStatement 对象
  }

  /**
   * Executes the specified {@code Operation}
   *
   * @param operation an {@code Operation} to execute
   * @return a {@code ResultSet}
   * @throws ExecutionException if the execution fails
   */
  @Nonnull // 使用 javax.annotation 注解标记返回值不能为 null
  public abstract ResultSet handle(Operation operation) throws ExecutionException; // 抽象方法，由子类实现具体的操作处理逻辑，执行指定的数据库操作并返回结果集

  /**
   * Executes the specified {@code Operation}
   *
   * @param operation an {@code Operation} to execute
   * @return a {@code ResultSet}
   */
  @Nonnull // 使用 javax.annotation 注解标记返回值不能为 null
  protected ResultSet handleInternal(Operation operation) { // 内部处理方法，定义了语句执行的完整流程模板：准备语句、绑定参数、设置一致性级别、执行语句
    PreparedStatement prepared = prepare(operation); // 调用抽象方法 prepare，根据操作对象生成预编译语句
    BoundStatement bound = bind(prepared, operation); // 调用抽象方法 bind，将操作参数绑定到预编译语句上
    setConsistency(bound, operation); // 设置绑定语句的一致性级别，确保读写操作的一致性要求
    return execute(bound, operation); // 调用抽象方法 execute，执行绑定后的语句并返回结果集
  }

  /**
   * Returns a {@link PreparedStatement} based on the given query string
   *
   * @param queryString a query string
   * @return a {@code PreparedStatement}
   */
  @Nonnull // 使用 javax.annotation 注解标记返回值不能为 null
  protected PreparedStatement prepare(String queryString) { // 根据查询字符串获取或创建预编译语句，使用缓存机制提高性能
    PreparedStatement prepared = cache.get(queryString); // 首先从缓存中尝试获取已预编译的语句
    if (prepared == null) { // 如果缓存中没有找到该查询字符串对应的预编译语句
      prepared = session.prepare(queryString); // 则使用 Cassandra 会话对象准备新的预编译语句，这会向 Cassandra 集群发送查询进行预编译
      cache.put(queryString, prepared); // 将新预编译的语句放入缓存，以便后续相同查询复用
    }
    return prepared; // 返回预编译语句对象
  }

  /**
   * Sets the consistency level for the specified {@link BoundStatement} and {@link Operation}
   *
   * @param bound a {@code BoundStatement}
   * @param operation an {@code Operation}
   */
  protected void setConsistency(BoundStatement bound, Operation operation) { // 设置绑定语句的一致性级别，将 ScalarDB 的一致性模型映射到 Cassandra 的一致性级别
    bound.setConsistencyLevel(StatementHandler.convert(operation, operation.getConsistency())); // 调用静态方法 convert 将 ScalarDB 的一致性级别转换为 Cassandra 的 ConsistencyLevel 并设置到绑定语句中
    // set preferable consistency for the operation // 为操作设置更优的一致性级别，特别是对于条件更新等特殊操作
    overwriteConsistency(bound, operation); // 调用抽象方法 overwriteConsistency，允许子类根据操作类型覆盖或调整一致性级别设置
  }

  protected abstract PreparedStatement prepare(Operation operation); // 抽象方法，由子类实现，根据操作对象生成对应的预编译语句，不同的操作类型需要生成不同的 CQL 语句

  protected abstract BoundStatement bind(PreparedStatement prepared, Operation operation); // 抽象方法，由子类实现，将操作对象的参数绑定到预编译语句中，处理参数的设置和转换

  protected abstract ResultSet execute(BoundStatement bound, Operation operation); // 抽象方法，由子类实现，执行绑定后的语句并返回 Cassandra 的结果集，处理执行结果

  protected abstract void overwriteConsistency(BoundStatement bound, Operation operation); // 抽象方法，由子类实现，根据具体操作需求覆盖一致性级别设置，例如条件更新可能需要 SERIAL 一致性

  /**
   * Returns a {@link ConsistencyLevel} based on the specified {@link Operation} and {@link
   * Consistency}
   *
   * @param operation an {@code Operation}
   * @param consistency a {@code Consistency}
   * @return a {@code ConsistencyLevel}
   */
  public static ConsistencyLevel convert(Operation operation, Consistency consistency) { // 静态方法，将 ScalarDB 的一致性级别转换为 Cassandra 的 ConsistencyLevel，这是两个系统一致性模型的映射
    switch (consistency) { // 根据 ScalarDB 的一致性级别进行分支处理
      case SEQUENTIAL: // 顺序一致性，保证读写操作的顺序性
        return ConsistencyLevel.QUORUM; // 映射到 Cassandra 的 QUORUM 一致性级别，确保大多数副本确认
      case EVENTUAL: // 最终一致性，允许读写操作存在短暂的不一致
        return ConsistencyLevel.ONE; // 映射到 Cassandra 的 ONE 一致性级别，只需要一个副本确认，性能最高
      case LINEARIZABLE: // 线性一致性，提供最强的数据一致性保证
        if (operation instanceof Selection) { // 如果操作是查询操作（Selection）
          // setConsistencyLevel() with SERIAL is only valid when an operation is read. // SERIAL 一致性级别仅在读取操作时有效
          // when an operation is write, it comes with conditional update and consistency level is // 对于写入操作，通常带有条件更新，一致性级别会在 overwriteConsistency() 中自动设置
          // automatically set in overwriteConsistency(). // 因此这里只处理读取操作的情况
          return ConsistencyLevel.SERIAL; // 映射到 Cassandra 的 SERIAL 一致性级别，提供线性化的读取保证
        } else { // 如果操作不是查询操作（即写入操作）
          return ConsistencyLevel.QUORUM; // 写入操作使用 QUORUM 一致性级别，条件更新的一致性会在 overwriteConsistency 中进一步设置
        }
      default: // 默认分支，处理未知的一致性级别
        throw new AssertionError("Unsupported consistency is specified: " + consistency); // 抛出断言错误，表示不支持指定的一致性级别
    }
  }

  @SafeVarargs // 使用 Java 的 @SafeVarargs 注解，表示该方法的可变参数使用是类型安全的
  public static void checkArgument(Operation actual, Class<? extends Operation>... expected) { // 静态方法，检查实际操作对象是否属于预期的操作类型之一，用于参数验证
    for (Class<? extends Operation> e : expected) { // 遍历所有预期的操作类型
      if (e.isInstance(actual)) { // 检查实际操作对象是否是当前预期类型的实例
        return; // 如果匹配到任何预期类型，则直接返回，验证通过
      }
    }
    throw new IllegalArgumentException( // 如果没有匹配到任何预期类型，抛出非法参数异常
        Joiner.on(" ") // 使用 Guava 的 Joiner 工具类拼接错误消息
            .join( // 将多个字符串片段连接成一个完整的错误消息
                new String[] { // 定义错误消息的各个组成部分
                  actual.getClass().toString(), "is passed where something like", // 实际操作类型的类名和错误提示
                  expected[0].toString(), "is expected" // 预期操作类型的类名和期望提示
                }));
  }
}
