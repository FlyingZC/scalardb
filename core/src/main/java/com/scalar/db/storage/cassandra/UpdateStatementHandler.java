package com.scalar.db.storage.cassandra;

import static com.datastax.driver.core.Metadata.quoteIfNecessary;
import static com.datastax.driver.core.querybuilder.QueryBuilder.bindMarker;
import static com.datastax.driver.core.querybuilder.QueryBuilder.set;

import com.datastax.driver.core.BoundStatement;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.querybuilder.QueryBuilder;
import com.datastax.driver.core.querybuilder.Update;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

/**
 * A handler class for update statement // Cassandra UPDATE 语句处理器，负责构建和执行 Cassandra 的 UPDATE 操作，继承自 MutateStatementHandler 基类，专门处理 Put 操作对应的 UPDATE 语句
 *
 * @author Hiroyuki Yamada
 */
@ThreadSafe
public class UpdateStatementHandler extends MutateStatementHandler { // UPDATE 语句处理器类，线程安全，用于处理 Cassandra 的 UPDATE 操作

  /**
   * Constructs an {@code UpdateStatementHandler} with the specified {@code Session} // 构造函数，使用指定的 Cassandra Session 初始化处理器
   *
   * @param session session to be used with this statement // Cassandra 会话对象，用于执行数据库操作
   */
  public UpdateStatementHandler(Session session) { // 构造函数，接收 Cassandra Session 对象
    super(session); // 调用父类 MutateStatementHandler 的构造函数，初始化 session
  }

  @Override
  @Nonnull
  protected PreparedStatement prepare(Operation operation) { // 准备预处理语句，将 Operation 转换为 Cassandra 的 PreparedStatement
    checkArgument(operation, Put.class); // 检查操作类型是否为 Put，如果不是则抛出异常

    Put put = (Put) operation; // 将 Operation 强制转换为 Put 类型
    Update update = prepare(put); // 调用私有 prepare 方法，构建 Update 对象
    String query = update.getQueryString(); // 获取 Update 对象对应的 CQL 查询字符串

    return prepare(query); // 使用 session 准备查询语句，返回 PreparedStatement 对象
  }

  @Override
  @Nonnull
  protected BoundStatement bind(PreparedStatement prepared, Operation operation) { // 绑定参数到预处理语句，将 Operation 中的值绑定到 PreparedStatement
    checkArgument(operation, Put.class); // 检查操作类型是否为 Put，如果不是则抛出异常

    BoundStatement bound = prepared.bind(); // 创建绑定语句对象
    return bind(bound, (Put) operation); // 调用私有 bind 方法，将 Put 操作中的值绑定到 BoundStatement
  }

  @Override
  @Nonnull
  protected ResultSet execute(BoundStatement bound, Operation operation) { // 执行绑定好的语句，返回执行结果
    return session.execute(bound); // 使用 session 执行 BoundStatement，返回 ResultSet 结果集
  }

  private Update prepare(Put put) { // 私有方法，构建 Cassandra Update 对象，生成 UPDATE CQL 语句
    Update update =
        QueryBuilder.update(
            quoteIfNecessary(put.forNamespace().get()), quoteIfNecessary(put.forTable().get())); // 创建 Update 对象，指定命名空间和表名，如果需要则添加引号

    Update.Assignments assignments = update.with(); // 获取 Update 对象的赋值部分，用于设置要更新的列
    put.getColumns().keySet().forEach(n -> assignments.and(set(quoteIfNecessary(n), bindMarker()))); // 遍历 Put 操作中的所有列名，为每个列创建 SET 子句，使用 bindMarker 作为占位符
    Update.Where where = update.where(); // 获取 Update 对象的 WHERE 条件部分
    put.getPartitionKey()
        .getColumns()
        .forEach(v -> where.and(QueryBuilder.eq(quoteIfNecessary(v.getName()), bindMarker()))); // 遍历分区键列，为每个分区键创建 WHERE 条件，使用 bindMarker 作为占位符
    put.getClusteringKey()
        .ifPresent(
            k ->
                k.getColumns()
                    .forEach(
                        v ->
                            where.and(
                                QueryBuilder.eq(quoteIfNecessary(v.getName()), bindMarker())))); // 如果存在聚类键，遍历聚类键列，为每个聚类键创建 WHERE 条件，使用 bindMarker 作为占位符

    setCondition(where, put); // 设置条件更新条件（如果 Put 操作有条件）

    return update; // 返回构建好的 Update 对象
  }

  private BoundStatement bind(BoundStatement bound, Put put) { // 私有方法，将 Put 操作中的值绑定到 BoundStatement
    ValueBinder binder = new ValueBinder(bound); // 创建 ValueBinder 对象，用于绑定值到 BoundStatement

    // bind from the front in the statement // 按照语句中占位符的顺序从前向后绑定值
    put.getColumns().values().forEach(c -> c.accept(binder)); // 绑定所有列的值到对应的占位符
    put.getPartitionKey().getColumns().forEach(c -> c.accept(binder)); // 绑定所有分区键的值到对应的占位符
    put.getClusteringKey().ifPresent(k -> k.getColumns().forEach(c -> c.accept(binder))); // 如果存在聚类键，绑定所有聚类键的值到对应的占位符

    bindCondition(binder, put); // 绑定条件更新条件中的值（如果存在）

    return bound; // 返回绑定好的 BoundStatement 对象
  }
}
