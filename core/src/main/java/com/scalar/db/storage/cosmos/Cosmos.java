package com.scalar.db.storage.cosmos;

import static com.google.common.base.Preconditions.checkArgument;

import com.azure.cosmos.CosmosClient;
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
 * A storage implementation with Cosmos DB for {@link DistributedStorage}
 *
 * @author Yuji Ito
 */
@ThreadSafe
public class Cosmos extends AbstractDistributedStorage { // Cosmos存储实现类，基于Azure Cosmos DB实现DistributedStorage接口，提供分布式存储功能，线程安全
  private static final Logger logger = LoggerFactory.getLogger(Cosmos.class); // 日志记录器，用于记录Cosmos类的运行时信息

  private final CosmosClient client; // Azure Cosmos DB客户端，用于与Cosmos DB服务进行通信
  private final SelectStatementHandler selectStatementHandler; // SELECT语句处理器，负责处理查询操作
  private final PutStatementHandler putStatementHandler; // PUT语句处理器，负责处理插入/更新操作
  private final DeleteStatementHandler deleteStatementHandler; // DELETE语句处理器，负责处理删除操作
  private final BatchHandler batchHandler; // 批量操作处理器，负责处理批量写入操作
  private final OperationChecker operationChecker; // 操作检查器，用于验证操作的有效性

  @Inject
  public Cosmos(DatabaseConfig databaseConfig) { // 构造函数，使用依赖注入方式创建Cosmos实例，接收数据库配置参数
    super(databaseConfig); // 调用父类AbstractDistributedStorage的构造函数，初始化基础配置

    if (databaseConfig.isCrossPartitionScanOrderingEnabled()) { // 检查是否启用了跨分区扫描排序功能
      throw new IllegalArgumentException( // 抛出非法参数异常，因为Cosmos DB不支持跨分区扫描排序
          CoreError.COSMOS_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED.buildMessage()); // 构建错误消息
    }

    CosmosConfig config = new CosmosConfig(databaseConfig); // 创建Cosmos配置对象，封装数据库配置

    client = CosmosUtils.buildCosmosClient(config); // 使用配置构建Cosmos DB客户端实例

    CosmosAdmin cosmosAdmin = new CosmosAdmin(client, config); // 创建Cosmos管理对象，用于管理数据库和表
    TableMetadataManager metadataManager = // 创建表元数据管理器，用于缓存和管理表结构信息
        new TableMetadataManager(cosmosAdmin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 传入管理对象和缓存过期时间
    operationChecker = // 创建Cosmos操作检查器，用于验证操作的正确性
        new CosmosOperationChecker( // 传入数据库配置、元数据管理器和存储信息提供者
            databaseConfig, metadataManager, new StorageInfoProvider(cosmosAdmin)); // 创建存储信息提供者

    selectStatementHandler = // 创建SELECT语句处理器，用于处理查询操作
        new SelectStatementHandler(client, metadataManager, databaseConfig.getScanFetchSize()); // 传入客户端、元数据管理器和扫描获取大小
    putStatementHandler = new PutStatementHandler(client, metadataManager); // 创建PUT语句处理器，用于处理插入/更新操作
    deleteStatementHandler = new DeleteStatementHandler(client, metadataManager); // 创建DELETE语句处理器，用于处理删除操作
    batchHandler = new BatchHandler(client, metadataManager); // 创建批量操作处理器，用于处理批量写入操作

    logger.info("Cosmos DB object is created properly"); // 记录信息日志，表示Cosmos DB对象已成功创建
  }

  @VisibleForTesting
  Cosmos( // 测试用构造函数，允许注入依赖项以便进行单元测试
      DatabaseConfig databaseConfig, // 数据库配置对象
      CosmosClient client, // Cosmos DB客户端
      SelectStatementHandler select, // SELECT语句处理器
      PutStatementHandler put, // PUT语句处理器
      DeleteStatementHandler delete, // DELETE语句处理器
      BatchHandler batch, // 批量操作处理器
      OperationChecker operationChecker) { // 操作检查器
    super(databaseConfig); // 调用父类构造函数
    this.client = client; // 保存Cosmos DB客户端引用
    this.selectStatementHandler = select; // 保存SELECT语句处理器引用
    this.putStatementHandler = put; // 保存PUT语句处理器引用
    this.deleteStatementHandler = delete; // 保存DELETE语句处理器引用
    this.batchHandler = batch; // 保存批量操作处理器引用
    this.operationChecker = operationChecker; // 保存操作检查器引用
  }

  @Override
  @Nonnull
  public Optional<Result> get(Get get) throws ExecutionException { // 执行GET操作，从数据库中获取单条记录，返回Optional包装的Result对象
    get = copyAndSetTargetToIfNot(get); // 复制Get对象并设置目标表名（如果未设置）
    operationChecker.check(get); // 检查Get操作的有效性，包括表是否存在、列是否有效等

    Scanner scanner = null; // 声明扫描器对象，用于执行查询
    try { // 开始try块，用于确保扫描器资源被正确释放
      if (get.getConjunctions().isEmpty()) { // 检查Get操作是否包含过滤条件
        scanner = selectStatementHandler.handle(get); // 如果没有过滤条件，直接使用SELECT语句处理器处理查询
      } else { // 如果有过滤条件
        scanner = // 创建可过滤扫描器，用于动态过滤结果
            new FilterableScanner( // 传入原始Get对象
                get, // 和经过预处理用于动态过滤的查询结果
                selectStatementHandler.handle( // 使用SELECT语句处理器处理预处理后的查询
                    ScalarDbUtils.copyAndPrepareForDynamicFiltering(get))); // 复制并准备用于动态过滤的Get对象
      }
      Optional<Result> ret = scanner.one(); // 从扫描器中获取第一条结果
      if (scanner.one().isPresent()) { // 再次尝试获取结果，检查是否有多条记录
        throw new IllegalArgumentException( // 如果有多条记录，抛出异常，因为GET操作应该只返回一条记录
            CoreError.GET_OPERATION_USED_FOR_NON_EXACT_MATCH_SELECTION.buildMessage(get)); // 构建错误消息
      }
      return ret; // 返回查询结果
    } finally { // finally块确保资源被释放
      if (scanner != null) { // 检查扫描器是否已创建
        try { // 尝试关闭扫描器
          scanner.close(); // 关闭扫描器，释放资源
        } catch (IOException e) { // 捕获IO异常
          logger.warn("Failed to close the scanner", e); // 记录警告日志，表示关闭扫描器失败
        }
      }
    }
  }

  @Override
  public Scanner scan(Scan scan) throws ExecutionException { // 执行SCAN操作，扫描数据库中的多条记录，返回Scanner对象
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan对象并设置目标表名（如果未设置）
    operationChecker.check(scan); // 检查Scan操作的有效性

    if (scan.getConjunctions().isEmpty()) { // 检查Scan操作是否包含过滤条件
      return selectStatementHandler.handle(scan); // 如果没有过滤条件，直接返回SELECT语句处理器处理的扫描器
    } else { // 如果有过滤条件
      return new FilterableScanner( // 返回可过滤扫描器，用于动态过滤结果
          scan, // 传入原始Scan对象
          selectStatementHandler.handle(ScalarDbUtils.copyAndPrepareForDynamicFiltering(scan))); // 和经过预处理用于动态过滤的查询结果
    }
  }

  @Override
  public void put(Put put) throws ExecutionException { // 执行PUT操作，插入或更新单条记录
    put = copyAndSetTargetToIfNot(put); // 复制Put对象并设置目标表名（如果未设置）
    operationChecker.check(put); // 检查Put操作的有效性

    putStatementHandler.handle(put); // 使用PUT语句处理器处理插入/更新操作
  }

  @Override
  public void put(List<Put> puts) throws ExecutionException { // 执行批量PUT操作，插入或更新多条记录
    mutate(puts); // 委托给mutate方法处理批量操作
  }

  @Override
  public void delete(Delete delete) throws ExecutionException { // 执行DELETE操作，删除单条记录
    delete = copyAndSetTargetToIfNot(delete); // 复制Delete对象并设置目标表名（如果未设置）
    operationChecker.check(delete); // 检查Delete操作的有效性

    deleteStatementHandler.handle(delete); // 使用DELETE语句处理器处理删除操作
  }

  @Override
  public void delete(List<Delete> deletes) throws ExecutionException { // 执行批量DELETE操作，删除多条记录
    mutate(deletes); // 委托给mutate方法处理批量操作
  }

  @Override
  public void mutate(List<? extends Mutation> mutations) throws ExecutionException { // 执行批量变更操作，支持PUT和DELETE的混合批量操作
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED); // 检查变更列表是否为空，如果为空则抛出异常
    if (mutations.size() == 1) { // 如果只有一个变更操作
      Mutation mutation = mutations.get(0); // 获取该变更操作
      if (mutation instanceof Put) { // 如果是PUT操作
        put((Put) mutation); // 调用单个PUT方法处理
        return; // 直接返回
      } else if (mutation instanceof Delete) { // 如果是DELETE操作
        delete((Delete) mutation); // 调用单个DELETE方法处理
        return; // 直接返回
      }
    }

    mutations = copyAndSetTargetToIfNot(mutations); // 复制变更列表并设置目标表名（如果未设置）
    operationChecker.check(mutations); // 检查批量操作的有效性
    batchHandler.handle(mutations); // 使用批量操作处理器处理批量变更
  }

  @Override
  public void close() { // 关闭Cosmos存储实例，释放资源
    client.close(); // 关闭Cosmos DB客户端，释放连接资源
  }
}
