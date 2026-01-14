package com.scalar.db.storage.cassandra;

import static com.google.common.base.Preconditions.checkNotNull;

import com.datastax.driver.core.BatchStatement;
import com.datastax.driver.core.BoundStatement;
import com.datastax.driver.core.PreparedStatement;
import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Operation;
import com.scalar.db.api.OperationVisitor;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A batch statement composer
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe // 标记该类不是线程安全的，不能在多线程环境下共享实例
public class BatchComposer implements OperationVisitor { // 批量语句组合器，实现了操作访问者接口，用于将多个ScalarDB操作组合成Cassandra的批量语句
  private final BatchStatement batch; // Cassandra批量语句对象，用于存储多个待执行的语句
  private final StatementHandlerManager handlers; // 语句处理器管理器，负责为不同类型的操作提供相应的处理器

  /**
   * Constructs a {@code BatchComposer} with the specified {@link BatchStatement} and {@link
   * StatementHandlerManager}
   *
   * @param batch {@code BatchStatement} for multiple statements
   * @param handlers {@code StatementHandlerManager}
   */
  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许暴露可变的外部引用
  public BatchComposer(BatchStatement batch, StatementHandlerManager handlers) { // 构造函数，初始化批量语句组合器
    this.batch = checkNotNull(batch); // 检查batch参数不为null并赋值给成员变量
    this.handlers = checkNotNull(handlers); // 检查handlers参数不为null并赋值给成员变量
  }

  /**
   * Adds a select statement to the batch
   *
   * @param get {@code Get} command to add
   */
  @Override // 重写接口方法
  public void visit(Get get) { // 访问Get操作，将其转换为select语句添加到批量语句中
    composeWith(handlers.select(), get); // 使用select处理器来准备并绑定Get操作，然后添加到批量语句
  }

  /**
   * Adds a select statement to the batch
   *
   * @param scan {@code Scan} command to add
   */
  @Override // 重写接口方法
  public void visit(Scan scan) { // 访问Scan操作，将其转换为select语句添加到批量语句中
    composeWith(handlers.select(), scan); // 使用select处理器来准备并绑定Scan操作，然后添加到批量语句
  }

  /**
   * Adds an insert/update statement to the batch
   *
   * @param put {@code Put} command to add
   */
  @Override // 重写接口方法
  public void visit(Put put) { // 访问Put操作，根据操作类型决定使用insert还是update语句
    // detect insert() or update() internally
    composeWith(handlers.get(put), put); // 根据Put操作的具体内容，动态获取对应的处理器（insert或update），然后添加到批量语句
  }

  /**
   * Adds a delete statement to the batch
   *
   * @param delete {@code Delete} command to add
   */
  @Override // 重写接口方法
  public void visit(Delete delete) { // 访问Delete操作，将其转换为delete语句添加到批量语句中
    composeWith(handlers.delete(), delete); // 使用delete处理器来准备并绑定Delete操作，然后添加到批量语句
  }

  @Override // 重写接口方法
  public void visit(Insert insert) { // 访问Insert操作
    throw new AssertionError( // 抛出断言错误，因为Insert操作不支持批量执行
        "The Insert operation is not supported since it is a transaction operation"); // 说明Insert是事务操作，不支持批量处理
  }

  @Override // 重写接口方法
  public void visit(Upsert upsert) { // 访问Upsert操作
    throw new AssertionError( // 抛出断言错误，因为Upsert操作不支持批量执行
        "The Upsert operation is not supported since it is a transaction operation"); // 说明Upsert是事务操作，不支持批量处理
  }

  @Override // 重写接口方法
  public void visit(Update update) { // 访问Update操作
    throw new AssertionError( // 抛出断言错误，因为Update操作不支持批量执行
        "The Update operation is not supported since it is a transaction operation"); // 说明Update是事务操作，不支持批量处理
  }

  @VisibleForTesting // 标记该方法仅用于测试
  void composeWith(StatementHandler handler, Operation operation) { // 使用指定的语句处理器将操作组合到批量语句中
    PreparedStatement prepared = handler.prepare(operation); // 使用处理器预处理操作，生成预编译语句
    BoundStatement bound = handler.bind(prepared, operation); // 将预编译语句与操作参数绑定，生成可执行的绑定语句
    batch.add(bound); // 将绑定语句添加到批量语句中
  }
}