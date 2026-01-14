package com.scalar.db.storage.cassandra;

import static com.datastax.driver.core.Metadata.quoteIfNecessary;
import static com.datastax.driver.core.querybuilder.QueryBuilder.bindMarker;

import com.datastax.driver.core.BoundStatement;
import com.datastax.driver.core.PreparedStatement;
import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Session;
import com.datastax.driver.core.querybuilder.QueryBuilder;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Operation;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

/**
 * A handler class for delete statements
 *
 * @author Hiroyuki Yamada
 */
@ThreadSafe
public class DeleteStatementHandler extends MutateStatementHandler { // 处理Cassandra删除操作的语句处理器，继承自MutateStatementHandler，负责将ScalarDB的Delete操作转换为Cassandra的DELETE语句并执行，使用线程安全设计确保多线程环境下安全使用

  /**
   * Constructs a {@code DeleteStatementHandler} with the specified {@code Session}
   *
   * @param session session to be used with this statement
   */
  public DeleteStatementHandler(Session session) { // 构造函数，接收Cassandra会话对象并传递给父类MutateStatementHandler，用于后续执行删除操作
    super(session); // 调用父类构造函数初始化Cassandra会话
  }

  @Override
  @Nonnull
  protected PreparedStatement prepare(Operation operation) { // 预处理方法，将ScalarDB的Delete操作转换为Cassandra的PreparedStatement，使用模板方法模式，返回预处理语句对象以便后续绑定参数
    checkArgument(operation, Delete.class); // 验证操作类型是否为Delete，确保类型安全

    Delete del = (Delete) operation; // 将Operation类型转换为Delete类型，获取删除操作的详细信息
    com.datastax.driver.core.querybuilder.Delete delete = prepare(del); // 调用私有prepare方法构建Cassandra的DELETE语句对象

    return prepare(delete.getQueryString()); // 将DELETE语句对象转换为字符串形式的预处理语句并返回，用于后续参数绑定
  }

  @Override
  @Nonnull
  protected BoundStatement bind(PreparedStatement prepared, Operation operation) { // 绑定参数方法，将ScalarDB Delete操作中的具体值绑定到预处理语句中，返回已绑定参数的可执行语句
    checkArgument(operation, Delete.class); // 验证操作类型是否为Delete
    BoundStatement bound = prepared.bind(); // 创建绑定语句对象，准备绑定具体参数值
    return bind(bound, (Delete) operation); // 调用私有bind方法将Delete操作中的分区键、聚类键和条件参数绑定到语句中
  }

  @Override
  @Nonnull
  protected ResultSet execute(BoundStatement bound, Operation operation) { // 执行方法，将已绑定参数的删除语句提交到Cassandra执行，返回执行结果集
    return session.execute(bound); // 使用Cassandra会话执行绑定语句，完成实际的删除操作
  }

  private com.datastax.driver.core.querybuilder.Delete prepare(Delete del) { // 私有方法，构建Cassandra DELETE语句的核心逻辑，将ScalarDB Delete操作转换为QueryBuilder的DELETE对象
    com.datastax.driver.core.querybuilder.Delete delete = // 创建DELETE语句构建器，指定要删除的命名空间和表名，使用quoteIfNecessary处理关键字
        QueryBuilder.delete()
            .from(
                quoteIfNecessary(del.forNamespace().get()), quoteIfNecessary(del.forTable().get()));
    com.datastax.driver.core.querybuilder.Delete.Where where = delete.where(); // 获取WHERE子句构建器，用于设置删除条件

    del.getPartitionKey() // 遍历分区键的所有列，为每个列添加等值条件，使用bindMarker作为占位符，后续通过绑定替换实际值
        .getColumns()
        .forEach(v -> where.and(QueryBuilder.eq(quoteIfNecessary(v.getName()), bindMarker())));
    del.getClusteringKey() // 如果存在聚类键，遍历所有聚类键列并添加等值条件，同样使用占位符，确保精确定位要删除的记录
        .ifPresent(
            k ->
                k.getColumns()
                    .forEach(
                        v ->
                            where.and(
                                QueryBuilder.eq(quoteIfNecessary(v.getName()), bindMarker()))));

    setCondition(where, del); // 设置条件删除的条件，将ScalarDB的MutationCondition转换为Cassandra的WHERE条件

    return delete; // 返回构建完成的DELETE语句对象
  }

  private BoundStatement bind(BoundStatement bound, Delete del) { // 私有方法，将Delete操作中的具体值按预处理语句中占位符的顺序绑定到BoundStatement中
    ValueBinder binder = new ValueBinder(bound); // 创建值绑定器，用于将ScalarDB的ColumnValue对象转换为Cassandra可接受的值类型

    // bind in the prepared order
    del.getPartitionKey().getColumns().forEach(c -> c.accept(binder)); // 按预处理语句中分区键占位符的顺序，依次绑定分区键的实际值
    del.getClusteringKey().ifPresent(k -> k.getColumns().forEach(c -> c.accept(binder))); // 如果存在聚类键，按顺序绑定聚类键的实际值

    bindCondition(binder, del); // 绑定条件删除中的条件值，将条件表达式中的占位符替换为实际值

    return bound; // 返回已完成参数绑定的可执行语句
  }
}
