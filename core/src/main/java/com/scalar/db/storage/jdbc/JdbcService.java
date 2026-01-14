package com.scalar.db.storage.jdbc; // JDBC存储实现包，包含JDBC数据库相关的核心服务类

import static com.google.common.base.Preconditions.checkArgument; // 导入Google Guava前置条件检查工具

import com.google.common.annotations.VisibleForTesting; // 导入测试可见性注解
import com.scalar.db.api.Delete; // 导入删除操作API接口
import com.scalar.db.api.Get; // 导入获取操作API接口
import com.scalar.db.api.Mutation; // 导入变更操作API接口（Put和Delete的父类）
import com.scalar.db.api.Put; // 导入插入或更新操作API接口
import com.scalar.db.api.Result; // 导入查询结果API接口
import com.scalar.db.api.Scan; // 导入扫描查询API接口
import com.scalar.db.api.ScanAll; // 导入全表扫描API接口
import com.scalar.db.api.Scanner; // 导入扫描器API接口，用于流式读取结果
import com.scalar.db.api.TableMetadata; // 导入表元数据API接口
import com.scalar.db.common.CoreError; // 导入核心错误定义类
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器，用于获取和管理表结构信息
import com.scalar.db.common.checker.OperationChecker; // 导入操作检查器，用于验证操作的有效性
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.storage.jdbc.query.DeleteQuery; // 导入删除查询构建类
import com.scalar.db.storage.jdbc.query.QueryBuilder; // 导入SQL查询构建器，负责生成各种SQL语句
import com.scalar.db.storage.jdbc.query.SelectQuery; // 导入选择查询构建类
import com.scalar.db.storage.jdbc.query.UpsertQuery; // 导入插入或更新查询构建类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs警告抑制注解
import java.sql.Connection; // 导入JDBC连接接口
import java.sql.PreparedStatement; // 导入预编译语句接口
import java.sql.ResultSet; // 导入结果集接口
import java.sql.SQLException; // 导入SQL异常类
import java.util.ArrayList; // 导入动态数组列表类
import java.util.List; // 导入列表接口
import java.util.Objects; // 导入对象工具类
import java.util.Optional; // 导入可选值容器类，用于可能为空的返回值
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，标记该类是线程安全的

/**
 * A service class to perform get/scan/put/delete/mutate operations. // JDBC服务类，负责执行get/scan/put/delete/mutate等数据库操作
 *
 * @author Toshihiro Suzuki // 作者信息
 */
@SuppressFBWarnings("OBL_UNSATISFIED_OBLIGATION") // 抑制FindBugs关于资源释放的警告
@ThreadSafe // 标记该类为线程安全类，支持并发访问
public class JdbcService { // JDBC服务类，封装了所有基于JDBC的数据库操作逻辑

  private final TableMetadataManager tableMetadataManager; // 表元数据管理器，用于获取表结构信息，确保操作与表定义一致
  private final OperationChecker operationChecker; // 操作检查器，用于在执行前验证操作参数的有效性
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于处理不同数据库的方言差异
  private final QueryBuilder queryBuilder; // SQL查询构建器，负责根据操作类型生成对应的SQL语句
  private final int scanFetchSize; // 扫描操作的获取大小，用于控制每次从数据库获取的记录数，优化内存使用

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露可变内部状态的警告
  public JdbcService( // 构造函数，初始化JDBC服务实例
      TableMetadataManager tableMetadataManager, // 表元数据管理器参数
      OperationChecker operationChecker, // 操作检查器参数
      RdbEngineStrategy rdbEngine, // 关系型数据库引擎策略参数
      int scanFetchSize) { // 扫描获取大小参数
    this( // 委托调用全参数构造函数
        tableMetadataManager, // 传递表元数据管理器
        operationChecker, // 传递操作检查器
        rdbEngine, // 传递数据库引擎策略
        new QueryBuilder(rdbEngine), // 创建新的查询构建器实例
        scanFetchSize); // 传递扫描获取大小
  }

  @VisibleForTesting // 标记该构造函数为测试可见，用于单元测试中注入Mock对象
  JdbcService( // 测试用构造函数，允许注入自定义的查询构建器
      TableMetadataManager tableMetadataManager, // 表元数据管理器参数
      OperationChecker operationChecker, // 操作检查器参数
      RdbEngineStrategy rdbEngine, // 关系型数据库引擎策略参数
      QueryBuilder queryBuilder, // 查询构建器参数（测试时可注入Mock对象）
      int scanFetchSize) { // 扫描获取大小参数
    this.tableMetadataManager = Objects.requireNonNull(tableMetadataManager); // 初始化表元数据管理器，确保非空
    this.operationChecker = Objects.requireNonNull(operationChecker); // 初始化操作检查器，确保非空
    this.rdbEngine = Objects.requireNonNull(rdbEngine); // 初始化数据库引擎策略，确保非空
    this.queryBuilder = Objects.requireNonNull(queryBuilder); // 初始化查询构建器，确保非空
    this.scanFetchSize = scanFetchSize; // 初始化扫描获取大小
  }

  public Optional<Result> get(Get get, Connection connection) // 执行获取操作，根据主键查询单条记录，返回可选的结果对象
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    operationChecker.check(get); // 使用操作检查器验证Get操作的有效性
    TableMetadata tableMetadata = tableMetadataManager.getTableMetadata(get); // 从元数据管理器获取目标表的元数据信息

    SelectQuery selectQuery = // 构建选择查询对象
        queryBuilder // 使用查询构建器
            .select(get.getProjections()) // 设置要查询的列（投影）
            .from(get.forNamespace().get(), get.forTable().get(), tableMetadata) // 设置查询的命名空间、表名和表元数据
            .where(get.getPartitionKey(), get.getClusteringKey(), get.getConjunctions()) // 设置WHERE条件，包括分区键、聚簇键和连接条件
            .build(); // 构建完整的SelectQuery对象

    try (PreparedStatement preparedStatement = connection.prepareStatement(selectQuery.sql())) { // 使用try-with-resources创建预编译语句，自动管理资源
      selectQuery.bind(preparedStatement); // 将查询参数绑定到预编译语句中
      try (ResultSet resultSet = preparedStatement.executeQuery()) { // 执行查询并获取结果集，使用try-with-resources自动关闭
        if (resultSet.next()) { // 如果结果集有下一行，说明找到了匹配的记录
          Optional<Result> ret = // 创建可选结果对象
              Optional.of( // 使用Optional包装结果
                  new ResultInterpreter(get.getProjections(), tableMetadata, rdbEngine) // 创建结果解释器，用于将ResultSet转换为Result对象
                      .interpret(resultSet)); // 解释当前结果集行，转换为Result对象
          if (resultSet.next()) { // 检查是否还有更多结果
            throw new IllegalArgumentException( // 如果还有结果，说明查询条件不精确，抛出异常
                CoreError.GET_OPERATION_USED_FOR_NON_EXACT_MATCH_SELECTION.buildMessage(get)); // 构建并抛出非精确匹配选择错误消息
          }
          return ret; // 返回包含结果的可选对象
        }
        return Optional.empty(); // 如果没有找到记录，返回空的可选对象
      }
    }
  }

  public Scanner getScanner(Scan scan, Connection connection) // 获取扫描器，用于流式读取扫描结果，适合处理大量数据
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    return getScanner(scan, connection, true); // 调用重载方法，默认在扫描器关闭时提交并关闭连接
  }

  @SuppressFBWarnings("OBL_UNSATISFIED_OBLIGATION_EXCEPTION_EDGE") // 抑制FindBugs关于异常边缘情况下资源释放的警告
  public Scanner getScanner( // 获取扫描器的完整实现方法
      Scan scan, Connection connection, boolean commitAndCloseConnectionOnScannerClose) // 扫描操作、数据库连接、是否在扫描器关闭时提交并关闭连接的标志
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    operationChecker.check(scan); // 使用操作检查器验证Scan操作的有效性

    TableMetadata tableMetadata = tableMetadataManager.getTableMetadata(scan); // 从元数据管理器获取目标表的元数据信息

    SelectQuery selectQuery = buildSelectQuery(scan, tableMetadata); // 构建选择查询SQL
    PreparedStatement preparedStatement = connection.prepareStatement(selectQuery.sql()); // 创建预编译语句
    selectQuery.bind(preparedStatement); // 将查询参数绑定到预编译语句中
    preparedStatement.setFetchSize(scanFetchSize); // 设置获取大小，控制每次从数据库获取的记录数
    ResultSet resultSet = preparedStatement.executeQuery(); // 执行查询并获取结果集
    return new ScannerImpl( // 创建并返回扫描器实现对象
        new ResultInterpreter(scan.getProjections(), tableMetadata, rdbEngine), // 创建结果解释器，用于将ResultSet转换为Result对象
        connection, // 传递数据库连接，由扫描器管理其生命周期
        preparedStatement, // 传递预编译语句，由扫描器管理其生命周期
        resultSet, // 传递结果集，由扫描器管理其生命周期
        commitAndCloseConnectionOnScannerClose); // 传递是否在扫描器关闭时提交并关闭连接的标志
  }

  public List<Result> scan(Scan scan, Connection connection) // 执行扫描操作，返回所有匹配的记录列表，适合处理少量数据
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    operationChecker.check(scan); // 使用操作检查器验证Scan操作的有效性

    TableMetadata tableMetadata = tableMetadataManager.getTableMetadata(scan); // 从元数据管理器获取目标表的元数据信息

    SelectQuery selectQuery = buildSelectQuery(scan, tableMetadata); // 构建选择查询SQL
    try (PreparedStatement preparedStatement = connection.prepareStatement(selectQuery.sql())) { // 使用try-with-resources创建预编译语句
      selectQuery.bind(preparedStatement); // 将查询参数绑定到预编译语句中
      try (ResultSet resultSet = preparedStatement.executeQuery()) { // 执行查询并获取结果集
        List<Result> ret = new ArrayList<>(); // 创建结果列表，用于存储所有查询结果
        ResultInterpreter resultInterpreter = // 创建结果解释器
            new ResultInterpreter(scan.getProjections(), tableMetadata, rdbEngine); // 初始化结果解释器，用于将ResultSet转换为Result对象
        while (resultSet.next()) { // 遍历结果集的每一行
          ret.add(resultInterpreter.interpret(resultSet)); // 将当前行解释为Result对象并添加到结果列表
        }
        return ret; // 返回包含所有结果的结果列表
      }
    }
  }

  private SelectQuery buildSelectQuery(Scan scan, TableMetadata tableMetadata) { // 构建选择查询的私有方法，根据Scan操作类型选择不同的构建策略
    if (scan instanceof ScanAll) { // 如果是全表扫描操作
      return buildSelectQuery((ScanAll) scan, tableMetadata); // 调用ScanAll专用的查询构建方法
    }

    return queryBuilder // 普通扫描操作的查询构建
        .select(scan.getProjections()) // 设置要查询的列（投影）
        .from(scan.forNamespace().get(), scan.forTable().get(), tableMetadata) // 设置查询的命名空间、表名和表元数据
        .where( // 设置WHERE条件
            scan.getPartitionKey(), // 包含分区键
            scan.getStartClusteringKey(), // 包含起始聚簇键
            scan.getStartInclusive(), // 包含起始是否包含标志
            scan.getEndClusteringKey(), // 包含结束聚簇键
            scan.getEndInclusive(), // 包含结束是否包含标志
            scan.getConjunctions()) // 包含连接条件
        .orderBy(scan.getOrderings()) // 设置排序条件
        .limit(scan.getLimit()) // 设置结果数量限制
        .build(); // 构建完整的SelectQuery对象
  }

  private SelectQuery buildSelectQuery(ScanAll scan, TableMetadata tableMetadata) { // 构建全表扫描查询的私有方法
    return queryBuilder // 全表扫描操作的查询构建
        .select(scan.getProjections()) // 设置要查询的列（投影）
        .from(scan.forNamespace().get(), scan.forTable().get(), tableMetadata) // 设置查询的命名空间、表名和表元数据
        .where(scan.getConjunctions()) // 设置WHERE条件，只包含连接条件（无分区键和聚簇键范围）
        .orderBy(scan.getOrderings()) // 设置排序条件
        .limit(scan.getLimit()) // 设置结果数量限制
        .build(); // 构建完整的SelectQuery对象
  }

  public boolean put(Put put, Connection connection) throws SQLException, ExecutionException { // 执行插入或更新操作，返回操作是否成功
    operationChecker.check(put); // 使用操作检查器验证Put操作的有效性
    return putInternal(put, connection); // 调用内部Put实现方法
  }

  private boolean putInternal(Put put, Connection connection) // Put操作的内部实现方法
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    TableMetadata tableMetadata = tableMetadataManager.getTableMetadata(put); // 从元数据管理器获取目标表的元数据信息

    if (!put.getCondition().isPresent()) { // 如果Put操作没有条件（无条件插入或更新）
      UpsertQuery upsertQuery = // 构建插入或更新查询
          queryBuilder // 使用查询构建器
              .upsertInto(put.forNamespace().get(), put.forTable().get(), tableMetadata) // 设置目标表
              .values(put.getPartitionKey(), put.getClusteringKey(), put.getColumns()) // 设置要插入或更新的值
              .build(); // 构建完整的UpsertQuery对象
      try (PreparedStatement preparedStatement = connection.prepareStatement(upsertQuery.sql())) { // 使用try-with-resources创建预编译语句
        upsertQuery.bind(preparedStatement); // 将查询参数绑定到预编译语句中
        preparedStatement.executeUpdate(); // 执行插入或更新操作
        return true; // 返回操作成功
      }
    } else { // 如果Put操作有条件（条件插入或更新）
      return new ConditionalMutator(put, tableMetadata, connection, rdbEngine, queryBuilder) // 创建条件变更器
          .mutate(); // 执行条件变更操作并返回结果
    }
  }

  public boolean delete(Delete delete, Connection connection) // 执行删除操作，返回操作是否成功
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    operationChecker.check(delete); // 使用操作检查器验证Delete操作的有效性
    return deleteInternal(delete, connection); // 调用内部Delete实现方法
  }

  private boolean deleteInternal(Delete delete, Connection connection) // Delete操作的内部实现方法
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    TableMetadata tableMetadata = tableMetadataManager.getTableMetadata(delete); // 从元数据管理器获取目标表的元数据信息

    if (!delete.getCondition().isPresent()) { // 如果Delete操作没有条件（无条件删除）
      DeleteQuery deleteQuery = // 构建删除查询
          queryBuilder // 使用查询构建器
              .deleteFrom(delete.forNamespace().get(), delete.forTable().get(), tableMetadata) // 设置目标表
              .where(delete.getPartitionKey(), delete.getClusteringKey()) // 设置WHERE条件，使用分区键和聚簇键定位记录
              .build(); // 构建完整的DeleteQuery对象
      try (PreparedStatement preparedStatement = connection.prepareStatement(deleteQuery.sql())) { // 使用try-with-resources创建预编译语句
        deleteQuery.bind(preparedStatement); // 将查询参数绑定到预编译语句中
        preparedStatement.executeUpdate(); // 执行删除操作
        return true; // 返回操作成功
      }
    } else { // 如果Delete操作有条件（条件删除）
      return new ConditionalMutator(delete, tableMetadata, connection, rdbEngine, queryBuilder) // 创建条件变更器
          .mutate(); // 执行条件变更操作并返回结果
    }
  }

  public boolean mutate(List<? extends Mutation> mutations, Connection connection) // 执行批量变更操作，支持多个Put和Delete操作
      throws SQLException, ExecutionException { // 声明可能抛出SQL异常和执行异常
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 检查变更列表不为空，否则抛出异常
    operationChecker.check(mutations); // 使用操作检查器验证所有变更操作的有效性

    for (Mutation mutation : mutations) { // 遍历所有变更操作
      if (mutation instanceof Put) { // 如果是Put操作
        if (!putInternal((Put) mutation, connection)) { // 执行Put操作，如果失败
          return false; // 返回操作失败
        }
      } else { // 如果不是Put操作（必须是Delete操作）
        assert mutation instanceof Delete; // 断言是Delete操作
        if (!deleteInternal((Delete) mutation, connection)) { // 执行Delete操作，如果失败
          return false; // 返回操作失败
        }
      }
    }
    return true; // 所有变更操作都成功，返回成功
  }
}