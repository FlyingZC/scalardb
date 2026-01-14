package com.scalar.db.storage.cassandra;

import static com.google.common.base.Preconditions.checkArgument;

import com.datastax.driver.core.Session;
import com.google.common.annotations.VisibleForTesting;
import com.google.inject.Inject;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.common.AbstractDistributedStorage;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.FilterableScanner;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.common.checker.OperationChecker;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.util.ScalarDbUtils;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A storage implementation with Cassandra for {@link DistributedStorage}.
 *
 * @author Hiroyuki Yamada
 */
@ThreadSafe
public class Cassandra extends AbstractDistributedStorage { // Cassandra存储实现类，继承自AbstractDistributedStorage抽象类，实现了基于Cassandra数据库的分布式存储功能，支持Get、Put、Delete、Scan等操作，使用@ThreadSafe注解保证线程安全
  private static final Logger logger = LoggerFactory.getLogger(Cassandra.class); // 日志记录器，用于记录Cassandra存储实现类的运行时信息和错误日志
  private final StatementHandlerManager handlers; // 语句处理器管理器，负责管理Select、Insert、Update、Delete等不同类型操作的语句处理器
  private final BatchHandler batch; // 批量操作处理器，用于处理批量Put和Delete操作，通过Cassandra的Batch API实现原子性批量写入
  private final ClusterManager clusterManager; // 集群管理器，负责管理Cassandra集群连接、Session创建和生命周期管理
  private final TableMetadataManager metadataManager; // 表元数据管理器，负责缓存和管理表的元数据信息，包括列定义、分区键、聚类键等
  private final OperationChecker operationChecker; // 操作检查器，负责在执行操作前验证操作的合法性，包括表存在性、列类型匹配、条件表达式验证等

  @Inject // 使用Google Guice依赖注入注解，表示该构造函数由依赖注入容器调用
  public Cassandra(DatabaseConfig config) { // 构造函数，接收数据库配置对象，初始化Cassandra存储实例的所有必要组件
    super(config); // 调用父类AbstractDistributedStorage的构造函数，初始化基础配置

    if (config.isCrossPartitionScanOrderingEnabled()) { // 检查配置中是否启用了跨分区扫描排序功能
      throw new IllegalArgumentException( // 如果启用了跨分区扫描排序，抛出IllegalArgumentException异常
          CoreError.CASSANDRA_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED.buildMessage()); // 使用CoreError构建错误消息，说明Cassandra不支持跨分区扫描排序
    }

    clusterManager = new ClusterManager(config); // 创建集群管理器，根据配置初始化Cassandra集群连接
    Session session = clusterManager.getSession(); // 从集群管理器获取Cassandra Session对象，用于执行CQL语句

    handlers = // 初始化语句处理器管理器，使用Builder模式构建
        StatementHandlerManager.builder() // 创建StatementHandlerManager的Builder实例
            .select(new SelectStatementHandler(session, config.getScanFetchSize())) // 注册Select语句处理器，传入Session和扫描获取大小配置
            .insert(new InsertStatementHandler(session)) // 注册Insert语句处理器，传入Session
            .update(new UpdateStatementHandler(session)) // 注册Update语句处理器，传入Session
            .delete(new DeleteStatementHandler(session)) // 注册Delete语句处理器，传入Session
            .build(); // 构建StatementHandlerManager实例

    batch = new BatchHandler(session, handlers); // 创建批量操作处理器，传入Session和语句处理器管理器
    logger.info("Cassandra object is created properly"); // 记录日志，表示Cassandra对象已成功创建

    CassandraAdmin cassandraAdmin = new CassandraAdmin(clusterManager, config); // 创建CassandraAdmin实例，用于管理表元数据和存储信息
    metadataManager = // 初始化表元数据管理器
        new TableMetadataManager(cassandraAdmin, config.getMetadataCacheExpirationTimeSecs()); // 传入CassandraAdmin和元数据缓存过期时间（秒）
    operationChecker = // 初始化操作检查器
        new OperationChecker(config, metadataManager, new StorageInfoProvider(cassandraAdmin)); // 传入配置、元数据管理器和存储信息提供器
  }

  @VisibleForTesting // 使用Google Guice注解，表示该构造函数仅用于测试目的
  Cassandra( // 测试专用构造函数，允许注入所有依赖组件，便于单元测试
      DatabaseConfig config, // 数据库配置对象
      ClusterManager clusterManager, // 集群管理器（测试时注入）
      StatementHandlerManager handlers, // 语句处理器管理器（测试时注入）
      BatchHandler batch, // 批量操作处理器（测试时注入）
      TableMetadataManager metadataManager, // 表元数据管理器（测试时注入）
      OperationChecker operationChecker) { // 操作检查器（测试时注入）
    super(config); // 调用父类构造函数初始化基础配置
    this.clusterManager = clusterManager; // 设置集群管理器
    this.handlers = handlers; // 设置语句处理器管理器
    this.batch = batch; // 设置批量操作处理器
    this.metadataManager = metadataManager; // 设置表元数据管理器
    this.operationChecker = operationChecker; // 设置操作检查器
  }

  @Override // 覆盖父类AbstractDistributedStorage的get方法
  @Nonnull // 使用JSR-305注解，表示返回值不会为null
  public Optional<Result> get(Get get) throws ExecutionException { // 执行Get操作，根据主键查询单条记录，返回Optional包装的Result对象
    get = copyAndSetTargetToIfNot(get); // 复制Get操作对象，如果未设置targetTo则设置默认值
    operationChecker.check(get); // 使用操作检查器验证Get操作的合法性

    Scanner scanner = null; // 声明扫描器变量，用于执行查询并获取结果
    try { // 开始try块，用于异常处理和资源清理
      if (get.getConjunctions().isEmpty()) { // 检查Get操作是否包含动态过滤条件（conjunctions）
        scanner = getInternal(get); // 如果没有动态过滤条件，直接执行内部Get操作
      } else { // 如果存在动态过滤条件
        scanner = // 创建可过滤扫描器，用于在内存中过滤结果
            new FilterableScanner( // 创建FilterableScanner实例
                get, // 原始Get操作对象
                getInternal(ScalarDbUtils.copyAndPrepareForDynamicFiltering(get))); // 执行内部Get操作，传入为动态过滤准备的Get副本
      }
      Optional<Result> ret = scanner.one(); // 从扫描器获取第一条结果
      if (scanner.one().isPresent()) { // 检查是否还有第二条结果（Get操作应该只返回一条记录）
        throw new IllegalArgumentException( // 如果存在多条记录，抛出IllegalArgumentException异常
            CoreError.GET_OPERATION_USED_FOR_NON_EXACT_MATCH_SELECTION.buildMessage(get)); // 使用CoreError构建错误消息，说明Get操作用于非精确匹配选择
      }
      return ret; // 返回查询结果
    } finally { // finally块确保资源清理
      if (scanner != null) { // 如果扫描器不为null
        try { // 尝试关闭扫描器
          scanner.close(); // 关闭扫描器，释放底层资源
        } catch (IOException e) { // 捕获IO异常
          logger.warn("Failed to close the scanner", e); // 记录警告日志，说明扫描器关闭失败
        }
      }
    }
  }

  private Scanner getInternal(Get get) throws ExecutionException { // 内部Get操作方法，执行实际的Cassandra查询
    return new ScannerImpl( // 创建ScannerImpl实例，封装Cassandra查询结果
        handlers.select().handle(get), // 使用Select语句处理器处理Get操作，返回Cassandra ResultSet
        new ResultInterpreter(get.getProjections(), metadataManager.getTableMetadata(get))); // 创建结果解释器，传入投影列和表元数据
  }

  @Override // 覆盖父类AbstractDistributedStorage的scan方法
  @Nonnull // 使用JSR-305注解，表示返回值不会为null
  public Scanner scan(Scan scan) throws ExecutionException { // 执行Scan操作，根据分区键和聚类键范围查询多条记录，返回Scanner对象
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan操作对象，如果未设置targetTo则设置默认值
    operationChecker.check(scan); // 使用操作检查器验证Scan操作的合法性

    if (scan.getConjunctions().isEmpty()) { // 检查Scan操作是否包含动态过滤条件（conjunctions）
      return scanInternal(scan); // 如果没有动态过滤条件，直接执行内部Scan操作
    } else { // 如果存在动态过滤条件
      return new FilterableScanner( // 创建可过滤扫描器，用于在内存中过滤结果
          scan, // 原始Scan操作对象
          scanInternal(ScalarDbUtils.copyAndPrepareForDynamicFiltering(scan))); // 执行内部Scan操作，传入为动态过滤准备的Scan副本
    }
  }

  private Scanner scanInternal(Scan scan) throws ExecutionException { // 内部Scan操作方法，执行实际的Cassandra查询
    return new ScannerImpl( // 创建ScannerImpl实例，封装Cassandra查询结果
        handlers.select().handle(scan), // 使用Select语句处理器处理Scan操作，返回Cassandra ResultSet
        new ResultInterpreter(scan.getProjections(), metadataManager.getTableMetadata(scan))); // 创建结果解释器，传入投影列和表元数据
  }

  @Override // 覆盖父类AbstractDistributedStorage的put方法
  public void put(Put put) throws ExecutionException { // 执行Put操作，插入或更新单条记录
    put = copyAndSetTargetToIfNot(put); // 复制Put操作对象，如果未设置targetTo则设置默认值
    operationChecker.check(put); // 使用操作检查器验证Put操作的合法性
    handlers.get(put).handle(put); // 根据Put操作的类型获取对应的语句处理器并处理（Insert或Update）
  }

  @Override // 覆盖父类AbstractDistributedStorage的put方法（批量版本）
  public void put(List<Put> puts) throws ExecutionException { // 执行批量Put操作，插入或更新多条记录
    mutate(puts); // 调用mutate方法处理批量Put操作
  }

  @Override // 覆盖父类AbstractDistributedStorage的delete方法
  public void delete(Delete delete) throws ExecutionException { // 执行Delete操作，删除单条记录
    delete = copyAndSetTargetToIfNot(delete); // 复制Delete操作对象，如果未设置targetTo则设置默认值
    operationChecker.check(delete); // 使用操作检查器验证Delete操作的合法性
    handlers.delete().handle(delete); // 使用Delete语句处理器处理Delete操作
  }

  @Override // 覆盖父类AbstractDistributedStorage的delete方法（批量版本）
  public void delete(List<Delete> deletes) throws ExecutionException { // 执行批量Delete操作，删除多条记录
    mutate(deletes); // 调用mutate方法处理批量Delete操作
  }

  @Override // 覆盖父类AbstractDistributedStorage的mutate方法
  public void mutate(List<? extends Mutation> mutations) throws ExecutionException { // 执行批量变异操作，支持混合Put和Delete操作
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 检查变异操作列表是否为空，如果为空则抛出IllegalArgumentException
    if (mutations.size() == 1) { // 如果变异操作列表只包含一个操作
      Mutation mutation = mutations.get(0); // 获取第一个变异操作
      if (mutation instanceof Put) { // 如果操作类型是Put
        put((Put) mutation); // 调用put方法处理单个Put操作
        return; // 返回，结束方法执行
      } else if (mutation instanceof Delete) { // 如果操作类型是Delete
        delete((Delete) mutation); // 调用delete方法处理单个Delete操作
        return; // 返回，结束方法执行
      }
    }

    mutations = copyAndSetTargetToIfNot(mutations); // 复制变异操作列表，如果未设置targetTo则设置默认值
    operationChecker.check(mutations); // 使用操作检查器验证批量变异操作的合法性
    batch.handle(mutations); // 使用批量处理器处理批量变异操作，通过Cassandra Batch API保证原子性
  }

  @Override // 覆盖父类AbstractDistributedStorage的close方法
  public void close() { // 关闭Cassandra存储实例，释放所有资源
    clusterManager.close(); // 关闭集群管理器，关闭Cassandra Session和Cluster连接
  }
}