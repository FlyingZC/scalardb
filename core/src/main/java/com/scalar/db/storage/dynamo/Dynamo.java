package com.scalar.db.storage.dynamo; // Dynamo存储实现的包声明，位于com.scalar.db.storage.dynamo包下

import static com.google.common.base.Preconditions.checkArgument; // 导入Google Guava的参数校验工具类

import com.google.common.annotations.VisibleForTesting; // 导入Google Guava的测试可见性注解
import com.google.inject.Inject; // 导入Google Guice的依赖注入注解
import com.scalar.db.api.Delete; // 导入ScalarDB的Delete操作API
import com.scalar.db.api.DistributedStorage; // 导入ScalarDB的分布式存储接口
import com.scalar.db.api.Get; // 导入ScalarDB的Get操作API
import com.scalar.db.api.Mutation; // 导入ScalarDB的变更操作基类
import com.scalar.db.api.Put; // 导入ScalarDB的Put操作API
import com.scalar.db.api.Result; // 导入ScalarDB的查询结果API
import com.scalar.db.api.Scan; // 导入ScalarDB的Scan操作API
import com.scalar.db.api.Scanner; // 导入ScalarDB的扫描器接口
import com.scalar.db.common.AbstractDistributedStorage; // 导入ScalarDB的分布式存储抽象基类
import com.scalar.db.common.CoreError; // 导入ScalarDB的核心错误定义
import com.scalar.db.common.FilterableScanner; // 导入ScalarDB的可过滤扫描器实现
import com.scalar.db.common.StorageInfoProvider; // 导入ScalarDB的存储信息提供者
import com.scalar.db.common.TableMetadataManager; // 导入ScalarDB的表元数据管理器
import com.scalar.db.common.checker.OperationChecker; // 导入ScalarDB的操作校验器
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常
import com.scalar.db.util.ScalarDbUtils; // 导入ScalarDB的工具类
import java.io.IOException; // 导入Java IO异常类
import java.net.URI; // 导入Java统一资源标识符类
import java.util.List; // 导入Java列表接口
import java.util.Optional; // 导入Java可选值容器类
import javax.annotation.Nonnull; // 导入Java非空注解
import javax.annotation.concurrent.ThreadSafe; // 导入Java线程安全注解
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials; // 导入AWS SDK基础凭证类
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider; // 导入AWS SDK静态凭证提供者
import software.amazon.awssdk.regions.Region; // 导入AWS SDK区域类
import software.amazon.awssdk.services.dynamodb.DynamoDbClient; // 导入AWS DynamoDB客户端
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder; // 导入AWS DynamoDB客户端构建器

/**
 * A storage implementation with DynamoDB for {@link DistributedStorage} // 使用DynamoDB实现的分布式存储，实现了DistributedStorage接口
 *
 * @author Yuji Ito // 作者信息
 */
@ThreadSafe // 标记该类为线程安全类，支持多线程并发访问
public class Dynamo extends AbstractDistributedStorage { // Dynamo类，继承自AbstractDistributedStorage抽象基类，实现了基于DynamoDB的分布式存储功能
  private static final Logger logger = LoggerFactory.getLogger(Dynamo.class); // 日志记录器实例，用于记录Dynamo类的运行日志

  private final DynamoDbClient client; // DynamoDB客户端实例，用于与AWS DynamoDB服务进行交互
  private final SelectStatementHandler selectStatementHandler; // Select查询语句处理器，负责处理Get和Scan操作的查询逻辑
  private final PutStatementHandler putStatementHandler; // Put插入语句处理器，负责处理Put操作的插入逻辑
  private final DeleteStatementHandler deleteStatementHandler; // Delete删除语句处理器，负责处理Delete操作的删除逻辑
  private final BatchHandler batchHandler; // 批量操作处理器，负责处理批量Put和Delete操作
  private final OperationChecker operationChecker; // 操作校验器，用于校验操作的有效性和完整性

  @Inject // 使用Guice依赖注入框架进行构造函数注入
  public Dynamo(DatabaseConfig databaseConfig) { // Dynamo构造函数，接收数据库配置参数，初始化DynamoDB存储实例
    super(databaseConfig); // 调用父类AbstractDistributedStorage的构造函数，传入数据库配置

    if (databaseConfig.isCrossPartitionScanOrderingEnabled()) { // 检查是否启用了跨分区扫描排序功能
      throw new IllegalArgumentException( // 如果启用了跨分区扫描排序，抛出非法参数异常
          CoreError.DYNAMO_CROSS_PARTITION_SCAN_WITH_ORDERING_NOT_SUPPORTED.buildMessage()); // DynamoDB不支持跨分区扫描排序的错误消息
    }

    DynamoConfig config = new DynamoConfig(databaseConfig); // 创建DynamoDB配置对象，封装DynamoDB特定的配置参数

    DynamoDbClientBuilder builder = DynamoDbClient.builder(); // 创建DynamoDB客户端构建器
    config.getEndpointOverride().ifPresent(e -> builder.endpointOverride(URI.create(e))); // 如果配置了自定义端点，则设置端点覆盖
    client = // 构建DynamoDB客户端实例
        builder
            .credentialsProvider( // 设置凭证提供者
                StaticCredentialsProvider.create( // 创建静态凭证提供者
                    AwsBasicCredentials.create( // 创建AWS基础凭证
                        config.getAccessKeyId(), config.getSecretAccessKey()))) // 使用访问密钥ID和秘密访问密钥创建凭证
            .region(Region.of(config.getRegion())) // 设置AWS区域
            .build(); // 构建DynamoDB客户端

    DynamoAdmin dynamoAdmin = new DynamoAdmin(client, config); // 创建DynamoDB管理对象，用于执行管理操作
    TableMetadataManager metadataManager = // 创建表元数据管理器，用于缓存和管理表元数据
        new TableMetadataManager(dynamoAdmin, databaseConfig.getMetadataCacheExpirationTimeSecs()); // 传入DynamoDB管理对象和元数据缓存过期时间
    operationChecker = // 创建操作校验器，用于校验操作的有效性
        new DynamoOperationChecker( // 创建DynamoDB特定的操作校验器
            databaseConfig, metadataManager, new StorageInfoProvider(dynamoAdmin)); // 传入数据库配置、元数据管理器和存储信息提供者

    selectStatementHandler = // 创建Select查询语句处理器
        new SelectStatementHandler( // 实例化Select语句处理器
            client, // 传入DynamoDB客户端
            metadataManager, // 传入元数据管理器
            config.getNamespacePrefix(), // 传入命名空间前缀
            databaseConfig.getScanFetchSize()); // 传入扫描获取大小
    putStatementHandler = // 创建Put插入语句处理器
        new PutStatementHandler(client, metadataManager, config.getNamespacePrefix()); // 传入DynamoDB客户端、元数据管理器和命名空间前缀
    deleteStatementHandler = // 创建Delete删除语句处理器
        new DeleteStatementHandler(client, metadataManager, config.getNamespacePrefix()); // 传入DynamoDB客户端、元数据管理器和命名空间前缀
    batchHandler = new BatchHandler(client, metadataManager, config.getNamespacePrefix()); // 创建批量操作处理器，传入DynamoDB客户端、元数据管理器和命名空间前缀

    logger.info("DynamoDB object is created properly"); // 记录日志，表示DynamoDB对象已成功创建
  }

  @VisibleForTesting // 标记该构造函数仅用于测试可见性
  Dynamo( // Dynamo测试构造函数，用于单元测试时注入依赖对象
      DatabaseConfig databaseConfig, // 数据库配置参数
      DynamoDbClient client, // DynamoDB客户端实例
      SelectStatementHandler select, // Select查询语句处理器
      PutStatementHandler put, // Put插入语句处理器
      DeleteStatementHandler delete, // Delete删除语句处理器
      BatchHandler batch, // 批量操作处理器
      OperationChecker operationChecker) { // 操作校验器
    super(databaseConfig); // 调用父类AbstractDistributedStorage的构造函数，传入数据库配置
    this.client = client; // 设置DynamoDB客户端实例
    this.selectStatementHandler = select; // 设置Select查询语句处理器
    this.putStatementHandler = put; // 设置Put插入语句处理器
    this.deleteStatementHandler = delete; // 设置Delete删除语句处理器
    this.batchHandler = batch; // 设置批量操作处理器
    this.operationChecker = operationChecker; // 设置操作校验器
  }

  @Override // 重写父类AbstractDistributedStorage的get方法
  @Nonnull // 标注返回值不为空
  public Optional<Result> get(Get get) throws ExecutionException { // 执行Get操作，根据主键查询单条记录，返回Optional包装的Result结果
    get = copyAndSetTargetToIfNot(get); // 复制Get操作对象并设置目标表（如果未设置）
    operationChecker.check(get); // 使用操作校验器校验Get操作的有效性

    Scanner scanner = null; // 初始化扫描器为null
    try { // 开始try块，用于处理可能出现的异常
      if (get.getConjunctions().isEmpty()) { // 检查Get操作是否包含过滤条件
        scanner = selectStatementHandler.handle(get); // 如果没有过滤条件，直接使用Select语句处理器处理Get操作
      } else { // 如果有过滤条件
        scanner = // 创建可过滤扫描器，用于在客户端进行动态过滤
            new FilterableScanner( // 实例化FilterableScanner
                get, // 传入原始Get操作
                selectStatementHandler.handle( // 使用Select语句处理器处理
                    ScalarDbUtils.copyAndPrepareForDynamicFiltering(get))); // 复制并准备用于动态过滤的Get操作
      }
      Optional<Result> ret = scanner.one(); // 从扫描器中获取第一条结果
      if (scanner.one().isPresent()) { // 再次检查是否还有第二条结果（Get操作应该只返回一条记录）
        throw new IllegalArgumentException( // 如果存在第二条结果，抛出非法参数异常
            CoreError.GET_OPERATION_USED_FOR_NON_EXACT_MATCH_SELECTION.buildMessage(get)); // Get操作用于非精确匹配选择的错误消息
      }
      return ret; // 返回查询结果
    } finally { // finally块，确保资源被正确释放
      if (scanner != null) { // 如果扫描器不为null
        try { // 尝试关闭扫描器
          scanner.close(); // 关闭扫描器，释放资源
        } catch (IOException e) { // 捕获IO异常
          logger.warn("Failed to close the scanner", e); // 记录警告日志，表示关闭扫描器失败
        }
      }
    }
  }

  @Override // 重写父类AbstractDistributedStorage的scan方法
  public Scanner scan(Scan scan) throws ExecutionException { // 执行Scan操作，根据条件扫描多条记录，返回Scanner扫描器
    scan = copyAndSetTargetToIfNot(scan); // 复制Scan操作对象并设置目标表（如果未设置）
    operationChecker.check(scan); // 使用操作校验器校验Scan操作的有效性

    if (scan.getConjunctions().isEmpty()) { // 检查Scan操作是否包含过滤条件
      return selectStatementHandler.handle(scan); // 如果没有过滤条件，直接使用Select语句处理器处理Scan操作
    } else { // 如果有过滤条件
      return new FilterableScanner( // 创建可过滤扫描器，用于在客户端进行动态过滤
          scan, // 传入原始Scan操作
          selectStatementHandler.handle(ScalarDbUtils.copyAndPrepareForDynamicFiltering(scan))); // 使用Select语句处理器处理复制并准备用于动态过滤的Scan操作
    }
  }

  @Override // 重写父类AbstractDistributedStorage的put方法
  public void put(Put put) throws ExecutionException { // 执行Put操作，插入或更新单条记录
    put = copyAndSetTargetToIfNot(put); // 复制Put操作对象并设置目标表（如果未设置）
    operationChecker.check(put); // 使用操作校验器校验Put操作的有效性

    putStatementHandler.handle(put); // 使用Put语句处理器处理Put操作
  }

  @Override // 重写父类AbstractDistributedStorage的批量put方法
  public void put(List<Put> puts) throws ExecutionException { // 执行批量Put操作，插入或更新多条记录
    mutate(puts); // 调用mutate方法处理批量Put操作
  }

  @Override // 重写父类AbstractDistributedStorage的delete方法
  public void delete(Delete delete) throws ExecutionException { // 执行Delete操作，删除单条记录
    delete = copyAndSetTargetToIfNot(delete); // 复制Delete操作对象并设置目标表（如果未设置）
    operationChecker.check(delete); // 使用操作校验器校验Delete操作的有效性

    deleteStatementHandler.handle(delete); // 使用Delete语句处理器处理Delete操作
  }

  @Override // 重写父类AbstractDistributedStorage的批量delete方法
  public void delete(List<Delete> deletes) throws ExecutionException { // 执行批量Delete操作，删除多条记录
    mutate(deletes); // 调用mutate方法处理批量Delete操作
  }

  @Override // 重写父类AbstractDistributedStorage的mutate方法
  public void mutate(List<? extends Mutation> mutations) throws ExecutionException { // 执行批量变更操作，处理Put和Delete的混合批量操作
    checkArgument(!mutations.isEmpty(), CoreError.EMPTY_MUTATIONS_SPECIFIED.buildMessage()); // 检查变更列表是否为空，如果为空则抛出异常
    if (mutations.size() == 1) { // 如果变更列表只包含一个操作
      Mutation mutation = mutations.get(0); // 获取第一个变更操作
      if (mutation instanceof Put) { // 如果是Put操作
        put((Put) mutation); // 调用单个put方法处理
        return; // 直接返回
      } else if (mutation instanceof Delete) { // 如果是Delete操作
        delete((Delete) mutation); // 调用单个delete方法处理
        return; // 直接返回
      }
    }

    mutations = copyAndSetTargetToIfNot(mutations); // 复制变更操作列表并设置目标表（如果未设置）
    operationChecker.check(mutations); // 使用操作校验器校验批量变更操作的有效性
    batchHandler.handle(mutations); // 使用批量操作处理器处理批量变更操作
  }

  @Override // 重写父类AbstractDistributedStorage的close方法
  public void close() { // 关闭DynamoDB存储实例，释放资源
    client.close(); // 关闭DynamoDB客户端，释放连接资源
  }
}