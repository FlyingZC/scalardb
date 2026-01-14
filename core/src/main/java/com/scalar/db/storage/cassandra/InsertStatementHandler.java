package com.scalar.db.storage.cassandra; // 定义包名，该类属于Cassandra存储模块的statement处理器包

import static com.datastax.driver.core.Metadata.quoteIfNecessary; // 静态导入：如果需要则对标识符进行引号引用，用于处理Cassandra中的保留字或特殊字符
import static com.datastax.driver.core.querybuilder.QueryBuilder.bindMarker; // 静态导入：创建绑定标记，用于预编译语句中的参数占位符
import static com.datastax.driver.core.querybuilder.QueryBuilder.insertInto; // 静态导入：创建INSERT语句的构建器

import com.datastax.driver.core.BoundStatement; // 导入BoundStatement类，表示已绑定参数的预编译语句
import com.datastax.driver.core.PreparedStatement; // 导入PreparedStatement类，表示预编译的CQL语句
import com.datastax.driver.core.ResultSet; // 导入ResultSet类，表示CQL查询执行的结果集
import com.datastax.driver.core.Session; // 导入Session类，表示与Cassandra集群的会话连接
import com.datastax.driver.core.querybuilder.Insert; // 导入Insert类，用于构建INSERT语句
import com.scalar.db.api.Operation; // 导入Operation接口，表示ScalarDB中的数据库操作抽象
import com.scalar.db.api.Put; // 导入Put类，表示插入或更新数据的操作
import javax.annotation.Nonnull; // 导入Nonnull注解，表示参数或返回值不能为null
import javax.annotation.concurrent.ThreadSafe; // 导入ThreadSafe注解，表示该类是线程安全的

/**
 * A handler class for insert statements // 处理INSERT语句的处理器类，负责将ScalarDB的Put操作转换为Cassandra的INSERT语句并执行
 *
 * @author Hiroyuki Yamada // 作者信息
 */
@ThreadSafe // 标注该类为线程安全，可以在多线程环境下安全使用
public class InsertStatementHandler extends MutateStatementHandler { // INSERT语句处理器类，继承自MutateStatementHandler基类，专门处理插入操作

  /**
   * Constructs an {@code InsertStatementHandler} with the specified {@code Session} // 构造函数：使用指定的Cassandra会话创建InsertStatementHandler实例
   *
   * @param session session to be used with this statement // 参数：用于执行语句的Cassandra会话对象
   */
  public InsertStatementHandler(Session session) { // 构造函数，初始化INSERT语句处理器
    super(session); // 调用父类MutateStatementHandler的构造函数，传入session参数
  }

  @Override // 覆盖父类方法
  @Nonnull // 标注返回值不为null
  protected PreparedStatement prepare(Operation operation) { // 准备预编译语句，将ScalarDB的Put操作转换为Cassandra的PreparedStatement
    checkArgument(operation, Put.class); // 检查操作类型是否为Put，如果不是则抛出异常

    Put put = (Put) operation; // 将Operation强制转换为Put类型
    Insert insert = prepare(put); // 调用私有prepare方法，构建INSERT语句对象
    String query = insert.getQueryString(); // 获取INSERT语句的CQL字符串

    return prepare(query); // 使用session预编译CQL语句，返回PreparedStatement对象
  }

  @Override // 覆盖父类方法
  @Nonnull // 标注返回值不为null
  protected BoundStatement bind(PreparedStatement prepared, Operation operation) { // 绑定参数到预编译语句，将Put操作中的数据值绑定到PreparedStatement
    checkArgument(operation, Put.class); // 检查操作类型是否为Put，如果不是则抛出异常

    BoundStatement bound = prepared.bind(); // 创建BoundStatement对象，准备绑定参数
    return bind(bound, (Put) operation); // 调用私有bind方法，将Put操作的数据绑定到BoundStatement
  }

  @Override // 覆盖父类方法
  @Nonnull // 标注返回值不为null
  protected ResultSet execute(BoundStatement bound, Operation operation) { // 执行绑定了参数的语句，向Cassandra发送INSERT请求
    return session.execute(bound); // 使用session执行BoundStatement，返回执行结果ResultSet
  }

  private Insert prepare(Put put) { // 私有方法：构建INSERT语句，将Put操作转换为Cassandra的Insert对象
    Insert insert = // 创建Insert语句构建器，指定要插入的命名空间和表名
        insertInto(
            quoteIfNecessary(put.forNamespace().get()), quoteIfNecessary(put.forTable().get())); // 使用quoteIfNecessary处理可能的保留字

    put.getPartitionKey() // 获取分区键
        .getColumns() // 获取分区键的所有列
        .forEach(v -> insert.value(quoteIfNecessary(v.getName()), bindMarker())); // 遍历分区键列，为每列添加值占位符（使用bindMarker）

    put.getClusteringKey() // 获取聚类键（可选）
        .ifPresent( // 如果存在聚类键
            k ->
                k.getColumns() // 获取聚类键的所有列
                    .forEach(v -> insert.value(quoteIfNecessary(v.getName()), bindMarker()))); // 遍历聚类键列，为每列添加值占位符

    put.getColumns().keySet().forEach(n -> insert.value(quoteIfNecessary(n), bindMarker())); // 获取所有非键列，为每列添加值占位符

    setCondition(insert, put); // 设置条件语句（如IF NOT EXISTS），用于条件插入

    return insert; // 返回构建好的Insert对象
  }

  private BoundStatement bind(BoundStatement bound, Put put) { // 私有方法：绑定实际值到BoundStatement，按照prepare阶段添加占位符的顺序绑定
    ValueBinder binder = new ValueBinder(bound); // 创建ValueBinder对象，用于将ScalarDB的值绑定到Cassandra的BoundStatement

    // bind in the prepared order // 按照预编译语句中添加占位符的顺序绑定值
    put.getPartitionKey().getColumns().forEach(c -> c.accept(binder)); // 绑定分区键的值，让每个列接受binder访问以绑定值
    put.getClusteringKey().ifPresent(k -> k.getColumns().forEach(c -> c.accept(binder))); // 如果存在聚类键，绑定聚类键的值
    put.getColumns().values().forEach(c -> c.accept(binder)); // 绑定所有非键列的值

    // it calls for consistency, but actually nothing to bind here // 调用此方法是为了保持一致性，但实际上这里不需要绑定任何值
    bindCondition(binder, put); // 绑定条件相关的参数（如PutIf中的条件值）

    return bound; // 返回已绑定所有参数的BoundStatement
  }
} // 类定义结束