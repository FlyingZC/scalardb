package com.scalar.db.storage.jdbc;

import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Inject;
import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DeleteBuilder;
import com.scalar.db.api.DeleteIf;
import com.scalar.db.api.DeleteIfExists;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.MutationCondition;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutBuilder;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.PutIfExists;
import com.scalar.db.api.PutIfNotExists;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.common.AbstractDistributedStorage;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.common.VirtualTableInfoManager;
import com.scalar.db.common.checker.OperationChecker;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import com.scalar.db.io.Column;
import com.scalar.db.util.ScalarDbUtils;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import org.apache.commons.dbcp2.BasicDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A storage implementation with JDBC for {@link DistributedStorage}.
 *
 * <p>Note that the consistency in an operation is always LINEARIZABLE in this implementation. Even
 * if consistency is specified in an operation, it will be ignored.
 *
 * @author Toshihiro Suzuki
 */
@ThreadSafe
public class JdbcDatabase extends AbstractDistributedStorage { // JDBC数据库存储实现类，提供基于JDBC的分布式存储功能，线程安全，继承自AbstractDistributedStorage抽象类
  private static final Logger logger = LoggerFactory.getLogger(JdbcDatabase.class); // 日志记录器，用于记录JdbcDatabase类的日志信息

  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略，用于处理不同数据库引擎的差异化逻辑（如MySQL、PostgreSQL等）
  private final BasicDataSource dataSource; // 主数据源，用于执行常规数据库操作（如get、put、delete、scan等），使用Apache Commons DBCP2连接池
  private final BasicDataSource tableMetadataDataSource; // 表元数据数据源，专用于获取和管理表元数据信息，使用独立的连接池
  private final TableMetadataManager tableMetadataManager; // 表元数据管理器，负责缓存和管理表的元数据信息，避免频繁查询数据库
  private final VirtualTableInfoManager virtualTableInfoManager; // 虚拟表信息管理器，负责管理虚拟表的定义和源表映射关系
  private final JdbcService jdbcService; // JDBC服务，封装了具体的数据库操作逻辑，包括SQL执行、结果转换等核心功能

  @Inject
  public JdbcDatabase(DatabaseConfig databaseConfig) { // 构造函数，通过依赖注入创建JdbcDatabase实例，初始化所有必要的组件
    super(databaseConfig); // 调用父类构造函数，传入数据库配置
    JdbcConfig config = new JdbcConfig(databaseConfig); // 创建JDBC配置对象，封装数据库连接相关配置

    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建关系型数据库引擎策略对象
    dataSource = JdbcUtils.initDataSource(config, rdbEngine); // 初始化主数据源，配置连接池参数

    tableMetadataDataSource = JdbcUtils.initDataSourceForTableMetadata(config, rdbEngine); // 初始化表元数据数据源
    JdbcAdmin jdbcAdmin = new JdbcAdmin(tableMetadataDataSource, config); // 创建JDBC管理器，用于管理表和命名空间
    tableMetadataManager =
        new TableMetadataManager(jdbcAdmin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建表元数据管理器，配置缓存过期时间
    OperationChecker operationChecker =
        new JdbcOperationChecker(
            databaseConfig, tableMetadataManager, new StorageInfoProvider(jdbcAdmin), rdbEngine); // 创建操作检查器，用于验证操作的有效性

    jdbcService =
        new JdbcService(
            tableMetadataManager, operationChecker, rdbEngine, databaseConfig.getScanFetchSize()); // 创建JDBC服务，封装核心数据库操作逻辑

    virtualTableInfoManager =
        new VirtualTableInfoManager(jdbcAdmin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 创建虚拟表信息管理器，配置缓存过期时间
  }

  @VisibleForTesting
  JdbcDatabase(
      DatabaseConfig databaseConfig,
      RdbEngineStrategy rdbEngine,
      BasicDataSource dataSource,
      BasicDataSource tableMetadataDataSource,
      TableMetadataManager tableMetadataManager,
      VirtualTableInfoManager virtualTableInfoManager,
      JdbcService jdbcService) { // 测试用构造函数，允许注入所有依赖组件，便于单元测试
    super(databaseConfig); // 调用父类构造函数
    this.dataSource = dataSource; // 设置主数据源
    this.tableMetadataDataSource = tableMetadataDataSource; // 设置表元数据数据源
    this.jdbcService = jdbcService; // 设置JDBC服务
    this.rdbEngine = rdbEngine; // 设置关系型数据库引擎策略
    this.tableMetadataManager = tableMetadataManager; // 设置表元数据管理器
    this.virtualTableInfoManager = virtualTableInfoManager; // 设置虚拟表信息管理器
  }

  @Override
  public Optional<Result> get(Get get) throws ExecutionException { // 执行get操作，根据主键查询单条记录，返回包含结果的Optional对象
    get = copyAndSetTargetToIfNot(get); // 复制操作对象并设置目标命名空间和表名（如果尚未设置）
    Connection connection = null; // 声明数据库连接变量
    try {
      connection = dataSource.getConnection(); // 从连接池获取数据库连接
      rdbEngine.setConnectionToReadOnly(connection, true); // 将连接设置为只读模式，提高查询性能
      return jdbcService.get(get, connection); // 通过JDBC服务执行get操作并返回结果
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException(
          CoreError.JDBC_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 抛出执行异常，包含错误信息
    } finally { // 无论是否发生异常都执行
      close(connection); // 关闭数据库连接，释放资源
    }
  }

  @Override
  public Scanner scan(Scan scan) throws ExecutionException { // 执行scan操作，扫描满足条件的记录集合，返回Scanner对象用于迭代结果
    scan = copyAndSetTargetToIfNot(scan); // 复制操作对象并设置目标命名空间和表名（如果尚未设置）
    Connection connection = null; // 声明数据库连接变量
    try {
      connection = dataSource.getConnection(); // 从连接池获取数据库连接
      connection.setAutoCommit(false); // 关闭自动提交，启用事务模式
      rdbEngine.setConnectionToReadOnly(connection, true); // 将连接设置为只读模式
      return jdbcService.getScanner(scan, connection); // 通过JDBC服务创建并返回Scanner对象
    } catch (SQLException e) { // 捕获SQL异常
      try {
        if (connection != null) { // 如果连接不为空
          connection.rollback(); // 回滚事务
        }
      } catch (SQLException ex) { // 捕获回滚时的异常
        e.addSuppressed(ex); // 将回滚异常添加到原始异常中
      }

      close(connection); // 关闭数据库连接
      throw new ExecutionException(
          CoreError.JDBC_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 抛出执行异常
    } catch (Exception e) { // 捕获其他异常
      try {
        if (connection != null) { // 如果连接不为空
          connection.rollback(); // 回滚事务
        }
      } catch (SQLException ex) { // 捕获回滚时的异常
        e.addSuppressed(ex); // 将回滚异常添加到原始异常中
      }

      close(connection); // 关闭数据库连接
      throw e; // 重新抛出原始异常
    }
  }

  @Override
  public void put(Put put) throws ExecutionException { // 执行put操作，插入或更新单条记录
    put = copyAndSetTargetToIfNot(put); // 复制操作对象并设置目标命名空间和表名（如果尚未设置）

    VirtualTableInfo virtualTableInfo = getVirtualTableInfo(put); // 获取操作的虚拟表信息（如果是虚拟表）
    if (virtualTableInfo != null) { // 如果是虚拟表操作
      // For a virtual table
      List<Put> dividedPuts = dividePutForSourceTables(put, virtualTableInfo); // 将put操作分解为对源表的操作列表
      mutateInternal(dividedPuts); // 执行分解后的put操作
      return; // 直接返回
    }

    // For a regular table
    Connection connection = null; // 声明数据库连接变量
    try {
      connection = dataSource.getConnection(); // 从连接池获取数据库连接
      if (!jdbcService.put(put, connection)) { // 通过JDBC服务执行put操作，如果未应用任何变更
        throw new NoMutationException(
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(put)); // 抛出无变更异常
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException(
          CoreError.JDBC_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 抛出执行异常
    } finally { // 无论是否发生异常都执行
      close(connection); // 关闭数据库连接，释放资源
    }
  }

  @Override
  public void put(List<Put> puts) throws ExecutionException { // 批量执行put操作，插入或更新多条记录
    mutate(puts); // 调用mutate方法处理批量操作
  }

  @Override
  public void delete(Delete delete) throws ExecutionException { // 执行delete操作，删除单条记录
    delete = copyAndSetTargetToIfNot(delete); // 复制操作对象并设置目标命名空间和表名（如果尚未设置）

    VirtualTableInfo virtualTableInfo = getVirtualTableInfo(delete); // 获取操作的虚拟表信息（如果是虚拟表）
    if (virtualTableInfo != null) { // 如果是虚拟表操作
      // For a virtual table
      List<Delete> dividedDeletes = divideDeleteForSourceTables(delete, virtualTableInfo); // 将delete操作分解为对源表的操作列表
      mutateInternal(dividedDeletes); // 执行分解后的delete操作
      return; // 直接返回
    }

    Connection connection = null; // 声明数据库连接变量
    try {
      connection = dataSource.getConnection(); // 从连接池获取数据库连接
      if (!jdbcService.delete(delete, connection)) { // 通过JDBC服务执行delete操作，如果未应用任何变更
        throw new NoMutationException(
            CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(delete)); // 抛出无变更异常
      }
    } catch (SQLException e) { // 捕获SQL异常
      throw new ExecutionException(
          CoreError.JDBC_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 抛出执行异常
    } finally { // 无论是否发生异常都执行
      close(connection); // 关闭数据库连接，释放资源
    }
  }

  @Override
  public void delete(List<Delete> deletes) throws ExecutionException { // 批量执行delete操作，删除多条记录
    mutate(deletes); // 调用mutate方法处理批量操作
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) throws ExecutionException { // 批量执行变异操作（put或delete的混合操作），支持事务
    if (mutations.size() == 1) { // 如果只有一个操作
      Mutation mutation = mutations.get(0); // 获取该操作
      if (mutation instanceof Put) { // 如果是put操作
        put((Put) mutation); // 直接调用put方法
        return; // 直接返回
      } else if (mutation instanceof Delete) { // 如果是delete操作
        delete((Delete) mutation); // 直接调用delete方法
        return; // 直接返回
      }
    }

    mutations = copyAndSetTargetToIfNot(mutations); // 复制操作列表并设置目标命名空间和表名（如果尚未设置）

    List<Mutation> convertedMutations = new ArrayList<>(); // 创建转换后的操作列表
    for (Mutation mutation : mutations) { // 遍历每个操作
      VirtualTableInfo virtualTableInfo = getVirtualTableInfo(mutation); // 获取操作的虚拟表信息
      if (virtualTableInfo != null) { // 如果是虚拟表操作
        // For a virtual table
        if (mutation instanceof Put) { // 如果是put操作
          Put put = (Put) mutation; // 强制转换为Put类型
          List<Put> dividedPuts = dividePutForSourceTables(put, virtualTableInfo); // 将put操作分解为对源表的操作列表
          convertedMutations.addAll(dividedPuts); // 添加到转换后的操作列表
        } else { // 否则是delete操作
          assert mutation instanceof Delete; // 断言操作类型为Delete
          Delete delete = (Delete) mutation; // 强制转换为Delete类型
          List<Delete> dividedDeletes = divideDeleteForSourceTables(delete, virtualTableInfo); // 将delete操作分解为对源表的操作列表
          convertedMutations.addAll(dividedDeletes); // 添加到转换后的操作列表
        }
      } else { // 如果是普通表操作
        // For a regular table
        convertedMutations.add(mutation); // 直接添加到转换后的操作列表
      }
    }

    mutateInternal(convertedMutations); // 执行转换后的操作列表
  }

  private void mutateInternal(List<? extends Mutation> mutations) throws ExecutionException { // 内部方法，在事务中执行批量变异操作
    Connection connection = null; // 声明数据库连接变量
    try {
      connection = dataSource.getConnection(); // 从连接池获取数据库连接
      connection.setAutoCommit(false); // 关闭自动提交，启用事务模式
    } catch (SQLException e) { // 捕获SQL异常
      close(connection); // 关闭数据库连接
      throw new ExecutionException(
          CoreError.JDBC_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 抛出执行异常
    } catch (Exception e) { // 捕获其他异常
      close(connection); // 关闭数据库连接
      throw e; // 重新抛出原始异常
    }

    try {
      if (!jdbcService.mutate(mutations, connection)) { // 通过JDBC服务执行批量操作，如果未应用任何变更
        try {
          connection.rollback(); // 回滚事务
        } catch (SQLException e) { // 捕获回滚时的异常
          throw new ExecutionException(
              CoreError.JDBC_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 抛出执行异常
        }
        throw new NoMutationException(CoreError.NO_MUTATION_APPLIED.buildMessage(), mutations); // 抛出无变更异常
      } else { // 如果成功应用变更
        connection.commit(); // 提交事务
      }
    } catch (SQLException e) { // 捕获SQL异常
      try {
        connection.rollback(); // 回滚事务
      } catch (SQLException sqlException) { // 捕获回滚时的异常
        throw new ExecutionException(
            CoreError.JDBC_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 抛出执行异常
      }
      if (rdbEngine.isConflict(e)) { // 检查是否为冲突异常
        // Since a mutate operation executes multiple put/delete operations in a transaction,
        // conflicts can occur. Throw RetriableExecutionException in that case.
        throw new RetriableExecutionException(
            CoreError.JDBC_TRANSACTION_CONFLICT_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()),
            e); // 抛出可重试的执行异常
      }
      throw new ExecutionException(
          CoreError.JDBC_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 抛出执行异常
    } finally { // 无论是否发生异常都执行
      close(connection); // 关闭数据库连接，释放资源
    }
  }

  @Nullable
  private VirtualTableInfo getVirtualTableInfo(Operation operation) throws ExecutionException { // 获取操作对应的虚拟表信息，如果不是虚拟表则返回null
    assert operation.forNamespace().isPresent() && operation.forTable().isPresent(); // 断言命名空间和表名已设置
    return virtualTableInfoManager.getVirtualTableInfo(
        operation.forNamespace().get(), operation.forTable().get()); // 从虚拟表信息管理器获取虚拟表信息
  }

  private List<Put> dividePutForSourceTables(Put put, VirtualTableInfo virtualTableInfo)
      throws ExecutionException { // 将针对虚拟表的put操作分解为对左右两个源表的put操作列表
    TableMetadata leftSourceTableMetadata =
        tableMetadataManager.getTableMetadata(
            virtualTableInfo.getLeftSourceNamespaceName(),
            virtualTableInfo.getLeftSourceTableName()); // 获取左源表的元数据
    TableMetadata rightSourceTableMetadata =
        tableMetadataManager.getTableMetadata(
            virtualTableInfo.getRightSourceNamespaceName(),
            virtualTableInfo.getRightSourceTableName()); // 获取右源表的元数据
    assert leftSourceTableMetadata != null && rightSourceTableMetadata != null; // 断言两个源表的元数据都不为空

    Map<String, Column<?>> columns = put.getColumns(); // 获取put操作的所有列

    // Build Put for the left source table
    PutBuilder.BuildableFromExisting putBuilderForLeftSourceTable =
        Put.newBuilder(put) // 创建基于原put操作的构建器
            .namespace(virtualTableInfo.getLeftSourceNamespaceName()) // 设置左源表的命名空间
            .table(virtualTableInfo.getLeftSourceTableName()) // 设置左源表的表名
            .clearValues() // 清除所有值
            .clearCondition(); // 清除所有条件

    // Add columns that belong to the left source table
    for (String columnName : leftSourceTableMetadata.getColumnNames()) { // 遍历左源表的所有列名
      if (columns.containsKey(columnName)) { // 如果put操作包含该列
        putBuilderForLeftSourceTable.value(columns.get(columnName)); // 添加该列的值
      }
    }

    // Build Put for the right source table
    PutBuilder.BuildableFromExisting putBuilderForRightSourceTable =
        Put.newBuilder(put) // 创建基于原put操作的构建器
            .namespace(virtualTableInfo.getRightSourceNamespaceName()) // 设置右源表的命名空间
            .table(virtualTableInfo.getRightSourceTableName()) // 设置右源表的表名
            .clearValues() // 清除所有值
            .clearCondition(); // 清除所有条件

    // Add columns that belong to the right source table
    for (String columnName : rightSourceTableMetadata.getColumnNames()) { // 遍历右源表的所有列名
      if (columns.containsKey(columnName)) { // 如果put操作包含该列
        putBuilderForRightSourceTable.value(columns.get(columnName)); // 添加该列的值
      }
    }

    // Handle conditions
    if (put.getCondition().isPresent()) { // 如果put操作有条件
      MutationCondition condition = put.getCondition().get(); // 获取条件
      if (condition instanceof PutIfExists || condition instanceof PutIfNotExists) { // 如果是存在性条件
        // For PutIfExists/PutIfNotExists, apply based on the join type
        if (virtualTableInfo.getJoinType() == VirtualTableJoinType.INNER) { // 如果是内连接
          // For INNER join, apply the condition to both source tables
          putBuilderForLeftSourceTable.condition(condition); // 对左源表应用条件
          putBuilderForRightSourceTable.condition(condition); // 对右源表应用条件
        } else { // 否则是左外连接
          // For LEFT_OUTER join, apply the condition only to the left source table
          putBuilderForLeftSourceTable.condition(condition); // 仅对左源表应用条件
        }
      } else if (condition instanceof PutIf) { // 如果是PutIf条件
        // For PutIf, divide the conditional expressions based on which table the columns belong to
        PutIf putIf = (PutIf) condition; // 强制转换为PutIf类型
        List<ConditionalExpression> leftExpressions = new ArrayList<>(); // 创建左源表的条件表达式列表
        List<ConditionalExpression> rightExpressions = new ArrayList<>(); // 创建右源表的条件表达式列表

        for (ConditionalExpression expression : putIf.getExpressions()) { // 遍历所有条件表达式
          String columnName = expression.getColumn().getName(); // 获取条件表达式涉及的列名
          if (leftSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列属于左源表
            leftExpressions.add(expression); // 添加到左源表的条件表达式列表
          } else if (rightSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列属于右源表
            rightExpressions.add(expression); // 添加到右源表的条件表达式列表
          }
        }

        if (!leftExpressions.isEmpty()) { // 如果左源表有条件表达式
          putBuilderForLeftSourceTable.condition(ConditionBuilder.putIf(leftExpressions)); // 为左源表构建PutIf条件
        }
        if (!rightExpressions.isEmpty()) { // 如果右源表有条件表达式
          if (isAllIsNullOnRightColumnsInLeftOuterJoin(virtualTableInfo, rightExpressions) // 检查是否为左外连接且所有右源表条件都是IS_NULL
              && JdbcOperationAttributes
                  .isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(put)) { // 检查是否启用转换
            // In a LEFT_OUTER join, when all conditions on the right source table columns are
            // IS_NULL, we cannot distinguish whether we should check for the existence of a
            // right-side record with NULL values or for the case where the right-side record does
            // not exist at all. Therefore, this behavior is controlled by the operation attribute.
            // By default, we convert the condition to PutIfNotExists, assuming that the more common
            // use case is to check that the right-side record does not exist.
            putBuilderForRightSourceTable.condition(ConditionBuilder.putIfNotExists()); // 转换为PutIfNotExists条件
          } else { // 否则保持原条件
            putBuilderForRightSourceTable.condition(ConditionBuilder.putIf(rightExpressions)); // 为右源表构建PutIf条件
          }
        }
      }
    }

    Put putForLeftSourceTable = putBuilderForLeftSourceTable.build(); // 构建左源表的Put操作
    Put putForRightSourceTable = putBuilderForRightSourceTable.build(); // 构建右源表的Put操作
    return Arrays.asList(putForLeftSourceTable, putForRightSourceTable); // 返回包含两个Put操作的列表
  }

  private List<Delete> divideDeleteForSourceTables(Delete delete, VirtualTableInfo virtualTableInfo)
      throws ExecutionException { // 将针对虚拟表的delete操作分解为对左右两个源表的delete操作列表
    TableMetadata leftSourceTableMetadata =
        tableMetadataManager.getTableMetadata(
            virtualTableInfo.getLeftSourceNamespaceName(),
            virtualTableInfo.getLeftSourceTableName()); // 获取左源表的元数据
    TableMetadata rightSourceTableMetadata =
        tableMetadataManager.getTableMetadata(
            virtualTableInfo.getRightSourceNamespaceName(),
            virtualTableInfo.getRightSourceTableName()); // 获取右源表的元数据
    assert leftSourceTableMetadata != null && rightSourceTableMetadata != null; // 断言两个源表的元数据都不为空

    // Build Delete for the left source table
    DeleteBuilder.BuildableFromExisting deleteBuilderForLeftSourceTable =
        Delete.newBuilder(delete) // 创建基于原delete操作的构建器
            .namespace(virtualTableInfo.getLeftSourceNamespaceName()) // 设置左源表的命名空间
            .table(virtualTableInfo.getLeftSourceTableName()) // 设置左源表的表名
            .clearCondition(); // 清除所有条件

    // Build Delete for the right source table
    DeleteBuilder.BuildableFromExisting deleteBuilderForRightSourceTable =
        Delete.newBuilder(delete) // 创建基于原delete操作的构建器
            .namespace(virtualTableInfo.getRightSourceNamespaceName()) // 设置右源表的命名空间
            .table(virtualTableInfo.getRightSourceTableName()) // 设置右源表的表名
            .clearCondition(); // 清除所有条件

    // Handle conditions
    if (delete.getCondition().isPresent()) { // 如果delete操作有条件
      MutationCondition condition = delete.getCondition().get(); // 获取条件
      if (condition instanceof DeleteIfExists) { // 如果是DeleteIfExists条件
        // For DeleteIfExists, apply based on the join type
        if (virtualTableInfo.getJoinType() == VirtualTableJoinType.INNER) { // 如果是内连接
          // For INNER join, apply the condition to both source tables
          deleteBuilderForLeftSourceTable.condition(condition); // 对左源表应用条件
          deleteBuilderForRightSourceTable.condition(condition); // 对右源表应用条件
        } else { // 否则是左外连接
          // For LEFT_OUTER join, apply the condition only to the left source table
          deleteBuilderForLeftSourceTable.condition(condition); // 仅对左源表应用条件
        }
      } else if (condition instanceof DeleteIf) { // 如果是DeleteIf条件
        // For DeleteIf, divide the conditional expressions based on which table the columns belong
        // to
        DeleteIf deleteIf = (DeleteIf) condition; // 强制转换为DeleteIf类型
        List<ConditionalExpression> leftExpressions = new ArrayList<>(); // 创建左源表的条件表达式列表
        List<ConditionalExpression> rightExpressions = new ArrayList<>(); // 创建右源表的条件表达式列表

        for (ConditionalExpression expression : deleteIf.getExpressions()) { // 遍历所有条件表达式
          String columnName = expression.getColumn().getName(); // 获取条件表达式涉及的列名
          if (leftSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列属于左源表
            leftExpressions.add(expression); // 添加到左源表的条件表达式列表
          } else if (rightSourceTableMetadata.getColumnNames().contains(columnName)) { // 如果列属于右源表
            rightExpressions.add(expression); // 添加到右源表的条件表达式列表
          }
        }

        if (!leftExpressions.isEmpty()) { // 如果左源表有条件表达式
          deleteBuilderForLeftSourceTable.condition(ConditionBuilder.deleteIf(leftExpressions)); // 为左源表构建DeleteIf条件
        }
        if (!rightExpressions.isEmpty()) { // 如果右源表有条件表达式
          if (isAllIsNullOnRightColumnsInLeftOuterJoin(virtualTableInfo, rightExpressions) // 检查是否为左外连接且所有右源表条件都是IS_NULL
              && !JdbcOperationAttributes
                  .isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(delete)) { // 检查是否允许该操作
            // In a LEFT_OUTER join, when all conditions on the right source table columns are
            // IS_NULL, we cannot distinguish whether we should check for the existence of a
            // right-side record with NULL values or for the case where the right-side record does
            // not exist at all. This makes the delete operation semantically ambiguous. Therefore,
            // this behavior is controlled by the operation attribute. By default, we disallow this
            // operation to prevent unintended behavior.
            assert delete.forNamespace().isPresent() && delete.forTable().isPresent(); // 断言命名空间和表名已设置
            throw new IllegalArgumentException(
                CoreError
                    .DELETE_IF_IS_NULL_FOR_RIGHT_SOURCE_TABLE_NOT_ALLOWED_FOR_LEFT_OUTER_VIRTUAL_TABLES
                    .buildMessage(
                        ScalarDbUtils.getFullTableName(
                            delete.forNamespace().get(), delete.forTable().get()))); // 抛出非法参数异常
          } else { // 否则允许该操作
            deleteBuilderForRightSourceTable.condition(ConditionBuilder.deleteIf(rightExpressions)); // 为右源表构建DeleteIf条件
          }
        }
      }
    }

    Delete deleteForLeftSourceTable = deleteBuilderForLeftSourceTable.build(); // 构建左源表的Delete操作
    Delete deleteForRightSourceTable = deleteBuilderForRightSourceTable.build(); // 构建右源表的Delete操作
    return Arrays.asList(deleteForLeftSourceTable, deleteForRightSourceTable); // 返回包含两个Delete操作的列表
  }

  private boolean isAllIsNullOnRightColumnsInLeftOuterJoin(
      VirtualTableInfo virtualTableInfo, List<ConditionalExpression> rightExpressions) { // 检查是否为左外连接且所有右源表的条件表达式都是IS_NULL操作符
    return virtualTableInfo.getJoinType() == VirtualTableJoinType.LEFT_OUTER // 检查连接类型是否为左外连接
        && rightExpressions.stream() // 流式处理右源表的条件表达式
            .allMatch(e -> e.getOperator() == ConditionalExpression.Operator.IS_NULL); // 检查所有表达式的操作符是否都是IS_NULL
  }

  private void close(Connection connection) { // 关闭数据库连接的辅助方法，处理关闭时的异常
    try {
      if (connection != null) { // 如果连接不为空
        connection.close(); // 关闭连接
      }
    } catch (SQLException e) { // 捕获关闭时的异常
      logger.warn("Failed to close the connection", e); // 记录警告日志
    }
  }

  @Override
  public void close() { // 关闭JdbcDatabase实例，释放所有资源
    try {
      dataSource.close(); // 关闭主数据源
    } catch (SQLException e) { // 捕获关闭时的异常
      logger.warn("Failed to close the dataSource", e); // 记录警告日志
    }
    try {
      tableMetadataDataSource.close(); // 关闭表元数据数据源
    } catch (SQLException e) { // 捕获关闭时的异常
      logger.warn("Failed to close the table metadata dataSource", e); // 记录警告日志
    }
  }
}