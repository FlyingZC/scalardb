package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的实现类

import com.scalar.db.api.Delete; // 导入Delete操作接口，用于删除数据
import com.scalar.db.api.DeleteIf; // 导入DeleteIf条件接口，用于带条件的删除
import com.scalar.db.api.DeleteIfExists; // 导入DeleteIfExists条件接口，用于仅当记录存在时删除
import com.scalar.db.api.Mutation; // 导入Mutation接口，表示数据变更操作的基类
import com.scalar.db.api.MutationConditionVisitor; // 导入条件访问者接口，用于访问不同类型的变更条件
import com.scalar.db.api.Put; // 导入Put操作接口，用于插入或更新数据
import com.scalar.db.api.PutIf; // 导入PutIf条件接口，用于带条件的插入或更新
import com.scalar.db.api.PutIfExists; // 导入PutIfExists条件接口，用于仅当记录存在时更新
import com.scalar.db.api.PutIfNotExists; // 导入PutIfNotExists条件接口，用于仅当记录不存在时插入
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，包含表的分区键、聚类键和列定义等信息
import com.scalar.db.api.UpdateIf; // 导入UpdateIf条件接口，用于带条件的更新操作
import com.scalar.db.api.UpdateIfExists; // 导入UpdateIfExists条件接口，用于仅当记录存在时更新
import com.scalar.db.storage.jdbc.query.DeleteQuery; // 导入删除查询类，封装删除SQL语句和参数绑定
import com.scalar.db.storage.jdbc.query.InsertQuery; // 导入插入查询类，封装插入SQL语句和参数绑定
import com.scalar.db.storage.jdbc.query.Query; // 导入查询基类，表示SQL查询的通用接口
import com.scalar.db.storage.jdbc.query.QueryBuilder; // 导入查询构建器，用于构建各种类型的SQL查询
import com.scalar.db.storage.jdbc.query.UpdateQuery; // 导入更新查询类，封装更新SQL语句和参数绑定
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制特定的静态分析警告
import java.sql.Connection; // 导入JDBC连接接口，表示与数据库的连接
import java.sql.PreparedStatement; // 导入预编译语句接口，用于执行带参数的SQL语句
import java.sql.SQLException; // 导入SQL异常类，表示数据库操作中的错误
import javax.annotation.concurrent.NotThreadSafe; // 导入并发注解，标记该类不是线程安全的

/**
 * A visitor class to execute a conditional mutation. // 访问者类，用于执行带条件的数据变更操作
 *
 * @author Toshihiro Suzuki // 作者信息
 */
@SuppressFBWarnings("OBL_UNSATISFIED_OBLIGATION") // 抑制FindBugs关于未满足义务的警告
@NotThreadSafe // 标记该类不是线程安全的，不能在多线程环境下共享使用
public class ConditionalMutator implements MutationConditionVisitor { // 条件变更执行器类，实现了条件访问者接口，用于根据不同条件类型执行相应的变更操作

  private final Mutation mutation; // 待执行的变更操作对象，包含Put或Delete操作及其条件
  private final TableMetadata tableMetadata; // 表的元数据信息，用于构建SQL查询时的列定义和键信息
  private final Connection connection; // JDBC数据库连接对象，用于执行SQL语句
  private final QueryBuilder queryBuilder; // SQL查询构建器，用于根据变更操作构建相应的SQL语句
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于处理不同数据库的特定行为（如重复键错误判断）

  private boolean isMutated; // 标记是否成功执行了变更操作，true表示至少有一条记录被修改
  private SQLException sqlException; // 存储执行过程中发生的SQL异常，用于在方法调用链中传递错误信息

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露内部表示的警告
  public ConditionalMutator( // 构造函数，初始化条件变更执行器
      Mutation mutation, // 变更操作对象，包含Put或Delete操作及其条件
      TableMetadata tableMetadata, // 表的元数据信息
      Connection connection, // JDBC数据库连接对象
      RdbEngineStrategy rdbEngine, // 关系型数据库引擎策略
      QueryBuilder queryBuilder) { // SQL查询构建器
    assert mutation.getCondition().isPresent(); // 断言变更操作包含条件，确保构造时条件存在
    this.mutation = mutation; // 保存变更操作对象
    this.tableMetadata = tableMetadata; // 保存表元数据
    this.connection = connection; // 保存数据库连接
    this.rdbEngine = rdbEngine; // 保存数据库引擎策略
    this.queryBuilder = queryBuilder; // 保存查询构建器
  }

  public boolean mutate() throws SQLException { // 执行变更操作的主方法，根据条件类型调用相应的visit方法
    mutation.getCondition().ifPresent(condition -> condition.accept(this)); // 如果变更操作有条件，则接受访问者模式，调用相应的visit方法
    throwSQLExceptionIfOccurred(); // 检查是否有SQL异常发生，如果有则抛出
    return isMutated; // 返回是否成功执行了变更操作
  }

  private void throwSQLExceptionIfOccurred() throws SQLException { // 私有方法，检查并抛出SQL异常
    if (sqlException != null) { // 如果存在SQL异常
      throw sqlException; // 则抛出该异常
    }
  }

  @Override
  public void visit(PutIf condition) { // 访问PutIf条件，执行带条件的插入或更新操作
    Put put = (Put) mutation; // 将变更操作转换为Put类型
    UpdateQuery updateQuery = // 构建更新查询对象
        queryBuilder // 使用查询构建器
            .update(put.forNamespace().get(), put.forTable().get(), tableMetadata) // 指定命名空间、表名和表元数据
            .set(put.getColumns()) // 设置要更新的列和值
            .where(put.getPartitionKey(), put.getClusteringKey(), condition.getExpressions()) // 设置WHERE条件，包含分区键、聚类键和条件表达式
            .build(); // 构建更新查询对象
    executeMutate(updateQuery); // 执行更新操作
  }

  @Override
  public void visit(PutIfExists condition) { // 访问PutIfExists条件，执行仅当记录存在时的更新操作
    Put put = (Put) mutation; // 将变更操作转换为Put类型
    UpdateQuery updateQuery = // 构建更新查询对象
        queryBuilder // 使用查询构建器
            .update(put.forNamespace().get(), put.forTable().get(), tableMetadata) // 指定命名空间、表名和表元数据
            .set(put.getColumns()) // 设置要更新的列和值
            .where(put.getPartitionKey(), put.getClusteringKey()) // 设置WHERE条件，仅包含分区键和聚类键（确保只更新已存在的记录）
            .build(); // 构建更新查询对象
    executeMutate(updateQuery); // 执行更新操作
  }

  @Override
  public void visit(PutIfNotExists condition) { // 访问PutIfNotExists条件，执行仅当记录不存在时的插入操作
    Put put = (Put) mutation; // 将变更操作转换为Put类型
    InsertQuery insertQuery = // 构建插入查询对象
        queryBuilder // 使用查询构建器
            .insertInto(put.forNamespace().get(), put.forTable().get(), tableMetadata) // 指定命名空间、表名和表元数据
            .values(put.getPartitionKey(), put.getClusteringKey(), put.getColumns()) // 设置要插入的值，包括分区键、聚类键和列值
            .build(); // 构建插入查询对象
    try (PreparedStatement preparedStatement = connection.prepareStatement(insertQuery.sql())) { // 使用try-with-resources创建预编译语句，确保自动关闭
      insertQuery.bind(preparedStatement); // 绑定参数到预编译语句
      preparedStatement.executeUpdate(); // 执行插入操作
      isMutated = true; // 标记为成功执行了变更操作
    } catch (SQLException e) { // 捕获SQL异常
      // ignore the duplicate key error // 忽略重复键错误（表示记录已存在，符合PutIfNotExists的语义）
      if (!rdbEngine.isDuplicateKeyError(e)) { // 如果不是重复键错误
        sqlException = e; // 则保存异常信息，后续抛出
      }
    }
  }

  @Override
  public void visit(DeleteIf condition) { // 访问DeleteIf条件，执行带条件的删除操作
    Delete delete = (Delete) mutation; // 将变更操作转换为Delete类型
    DeleteQuery deleteQuery = // 构建删除查询对象
        queryBuilder // 使用查询构建器
            .deleteFrom(delete.forNamespace().get(), delete.forTable().get(), tableMetadata) // 指定命名空间、表名和表元数据
            .where(delete.getPartitionKey(), delete.getClusteringKey(), condition.getExpressions()) // 设置WHERE条件，包含分区键、聚类键和条件表达式
            .build(); // 构建删除查询对象
    executeMutate(deleteQuery); // 执行删除操作
  }

  @Override
  public void visit(DeleteIfExists condition) { // 访问DeleteIfExists条件，执行仅当记录存在时的删除操作
    Delete delete = (Delete) mutation; // 将变更操作转换为Delete类型
    DeleteQuery deleteQuery = // 构建删除查询对象
        queryBuilder // 使用查询构建器
            .deleteFrom(delete.forNamespace().get(), delete.forTable().get(), tableMetadata) // 指定命名空间、表名和表元数据
            .where(delete.getPartitionKey(), delete.getClusteringKey()) // 设置WHERE条件，仅包含分区键和聚类键（确保只删除已存在的记录）
            .build(); // 构建删除查询对象
    executeMutate(deleteQuery); // 执行删除操作
  }

  private void executeMutate(Query query) { // 私有方法，执行变更操作（更新或删除）
    try (PreparedStatement preparedStatement = connection.prepareStatement(query.sql())) { // 使用try-with-resources创建预编译语句，确保自动关闭
      query.bind(preparedStatement); // 绑定参数到预编译语句
      int res = preparedStatement.executeUpdate(); // 执行变更操作并获取受影响的行数
      if (res > 0) { // 如果受影响的行数大于0
        isMutated = true; // 则标记为成功执行了变更操作
      }
    } catch (SQLException e) { // 捕获SQL异常
      sqlException = e; // 保存异常信息，后续抛出
    }
  }

  @Override
  public void visit(UpdateIf condition) { // 访问UpdateIf条件，该条件在JDBC存储中不支持
    throw new AssertionError("UpdateIf is not supported"); // 抛出断言错误，表示不支持UpdateIf条件
  }

  @Override
  public void visit(UpdateIfExists condition) { // 访问UpdateIfExists条件，该条件在JDBC存储中不支持
    throw new AssertionError("UpdateIfExists is not supported"); // 抛出断言错误，表示不支持UpdateIfExists条件
  }
}