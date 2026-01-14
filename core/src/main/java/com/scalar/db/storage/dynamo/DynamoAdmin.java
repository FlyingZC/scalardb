package com.scalar.db.storage.dynamo;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.util.concurrent.Uninterruptibles;
import com.google.inject.Inject;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.VirtualTableInfo;
import com.scalar.db.api.VirtualTableJoinType;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.StorageInfoImpl;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.util.ScalarDbUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.annotation.concurrent.ThreadSafe;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.applicationautoscaling.ApplicationAutoScalingClient;
import software.amazon.awssdk.services.applicationautoscaling.ApplicationAutoScalingClientBuilder;
import software.amazon.awssdk.services.applicationautoscaling.model.ApplicationAutoScalingException;
import software.amazon.awssdk.services.applicationautoscaling.model.DeleteScalingPolicyRequest;
import software.amazon.awssdk.services.applicationautoscaling.model.DeregisterScalableTargetRequest;
import software.amazon.awssdk.services.applicationautoscaling.model.MetricType;
import software.amazon.awssdk.services.applicationautoscaling.model.ObjectNotFoundException;
import software.amazon.awssdk.services.applicationautoscaling.model.PolicyType;
import software.amazon.awssdk.services.applicationautoscaling.model.PredefinedMetricSpecification;
import software.amazon.awssdk.services.applicationautoscaling.model.PutScalingPolicyRequest;
import software.amazon.awssdk.services.applicationautoscaling.model.RegisterScalableTargetRequest;
import software.amazon.awssdk.services.applicationautoscaling.model.ScalableDimension;
import software.amazon.awssdk.services.applicationautoscaling.model.ServiceNamespace;
import software.amazon.awssdk.services.applicationautoscaling.model.TargetTrackingScalingPolicyConfiguration;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ContinuousBackupsStatus;
import software.amazon.awssdk.services.dynamodb.model.CreateGlobalSecondaryIndexAction;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DeleteGlobalSecondaryIndexAction;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.DeleteTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DescribeContinuousBackupsRequest;
import software.amazon.awssdk.services.dynamodb.model.DescribeContinuousBackupsResponse;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableResponse;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndexDescription;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndexUpdate;
import software.amazon.awssdk.services.dynamodb.model.IndexStatus;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ListTablesRequest;
import software.amazon.awssdk.services.dynamodb.model.ListTablesResponse;
import software.amazon.awssdk.services.dynamodb.model.PointInTimeRecoverySpecification;
import software.amazon.awssdk.services.dynamodb.model.Projection;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ProvisionedThroughput;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import software.amazon.awssdk.services.dynamodb.model.TableStatus;
import software.amazon.awssdk.services.dynamodb.model.UpdateContinuousBackupsRequest;
import software.amazon.awssdk.services.dynamodb.model.UpdateTableRequest;

/**
 * Manages table creating, dropping and truncating in Dynamo DB
 * 管理DynamoDB中表的创建、删除和截断操作，实现DistributedStorageAdmin接口，提供命名空间和表的元数据管理功能
 *
 * @author Pham Ba Thong
 */
@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class DynamoAdmin implements DistributedStorageAdmin { // DynamoDB存储管理类，负责DynamoDB数据库的表和命名空间管理
  public static final String NO_SCALING = "no-scaling"; // 配置选项：禁用自动扩展
  public static final String NO_BACKUP = "no-backup"; // 配置选项：禁用连续备份
  public static final String REQUEST_UNIT = "ru"; // 配置选项：请求单位（读写容量单位）
  public static final String DEFAULT_NO_SCALING = "false"; // 默认值：启用自动扩展
  public static final String DEFAULT_NO_BACKUP = "false"; // 默认值：启用连续备份
  public static final String DEFAULT_REQUEST_UNIT = "10"; // 默认值：请求单位为10
  private static final int DEFAULT_WAITING_DURATION_SECS = 3; // 默认等待时长：3秒
  @VisibleForTesting static final int MAX_RETRY_COUNT = 10; // 最大重试次数：10次（用于测试可见）

  @VisibleForTesting static final String PARTITION_KEY = "concatenatedPartitionKey"; // DynamoDB表的分区键属性名（用于测试可见）
  @VisibleForTesting static final String CLUSTERING_KEY = "concatenatedClusteringKey"; // DynamoDB表的聚类键属性名（用于测试可见）
  private static final String GLOBAL_INDEX_NAME_PREFIX = "global_index"; // 全局二级索引名称前缀
  private static final int COOL_DOWN_DURATION_SECS = 60; // 自动扩展冷却时间：60秒
  private static final double TARGET_USAGE_RATE = 70.0; // 自动扩展目标使用率：70%
  private static final int DELETE_BATCH_SIZE = 100; // 批量删除的批次大小：100条
  private static final String SCALING_TYPE_READ = "read"; // 扩展类型：读扩展
  private static final String SCALING_TYPE_WRITE = "write"; // 扩展类型：写扩展
  private static final String SCALING_TYPE_INDEX_READ = "index-read"; // 扩展类型：索引读扩展
  private static final String SCALING_TYPE_INDEX_WRITE = "index-write"; // 扩展类型：索引写扩展

  public static final String METADATA_TABLE = "metadata"; // 元数据表名
  @VisibleForTesting static final String METADATA_ATTR_PARTITION_KEY = "partitionKey"; // 元数据表中的分区键属性名（用于测试可见）
  @VisibleForTesting static final String METADATA_ATTR_CLUSTERING_KEY = "clusteringKey"; // 元数据表中的聚类键属性名（用于测试可见）
  @VisibleForTesting static final String METADATA_ATTR_CLUSTERING_ORDERS = "clusteringOrders"; // 元数据表中的聚类顺序属性名（用于测试可见）
  @VisibleForTesting static final String METADATA_ATTR_SECONDARY_INDEX = "secondaryIndex"; // 元数据表中的二级索引属性名（用于测试可见）
  @VisibleForTesting static final String METADATA_ATTR_COLUMNS = "columns"; // 元数据表中的列属性名（用于测试可见）
  @VisibleForTesting static final String METADATA_ATTR_TABLE = "table"; // 元数据表中的表名属性名（用于测试可见）
  @VisibleForTesting static final long METADATA_TABLES_REQUEST_UNIT = 1; // 元数据表的请求单位：1（用于测试可见）
  public static final String NAMESPACES_TABLE = "namespaces"; // 命名空间表名

  @VisibleForTesting static final String NAMESPACES_ATTR_NAME = "namespace_name"; // 命名空间表中的命名空间名称属性（用于测试可见）

  private static final ImmutableMap<DataType, ScalarAttributeType> SECONDARY_INDEX_DATATYPE_MAP = // 二级索引数据类型映射：将ScalarDB数据类型映射到DynamoDB标量属性类型
      ImmutableMap.<DataType, ScalarAttributeType>builder()
          .put(DataType.INT, ScalarAttributeType.N) // INT类型映射到数字类型
          .put(DataType.BIGINT, ScalarAttributeType.N) // BIGINT类型映射到数字类型
          .put(DataType.FLOAT, ScalarAttributeType.N) // FLOAT类型映射到数字类型
          .put(DataType.DOUBLE, ScalarAttributeType.N) // DOUBLE类型映射到数字类型
          .put(DataType.TEXT, ScalarAttributeType.S) // TEXT类型映射到字符串类型
          .put(DataType.BLOB, ScalarAttributeType.B) // BLOB类型映射到二进制类型
          .put(DataType.DATE, ScalarAttributeType.N) // DATE类型映射到数字类型
          .put(DataType.TIME, ScalarAttributeType.N) // TIME类型映射到数字类型
          .put(DataType.TIMESTAMP, ScalarAttributeType.N) // TIMESTAMP类型映射到数字类型
          .put(DataType.TIMESTAMPTZ, ScalarAttributeType.N) // TIMESTAMPTZ类型映射到数字类型
          .build();
  private static final ImmutableSet<String> TABLE_SCALING_TYPE_SET = // 表扩展类型集合：包含读和写扩展
      ImmutableSet.<String>builder().add(SCALING_TYPE_READ).add(SCALING_TYPE_WRITE).build();
  private static final ImmutableSet<String> SECONDARY_INDEX_SCALING_TYPE_SET = // 二级索引扩展类型集合：包含索引读和索引写扩展
      ImmutableSet.<String>builder()
          .add(SCALING_TYPE_INDEX_READ)
          .add(SCALING_TYPE_INDEX_WRITE)
          .build();
  private static final ImmutableMap<String, ScalableDimension> SCALABLE_DIMENSION_MAP = // 可扩展维度映射：将扩展类型映射到DynamoDB可扩展维度
      ImmutableMap.<String, ScalableDimension>builder()
          .put(SCALING_TYPE_READ, ScalableDimension.DYNAMODB_TABLE_READ_CAPACITY_UNITS) // 读扩展映射到表读容量单位
          .put(SCALING_TYPE_WRITE, ScalableDimension.DYNAMODB_TABLE_WRITE_CAPACITY_UNITS) // 写扩展映射到表写容量单位
          .put(SCALING_TYPE_INDEX_READ, ScalableDimension.DYNAMODB_INDEX_READ_CAPACITY_UNITS) // 索引读扩展映射到索引读容量单位
          .put(SCALING_TYPE_INDEX_WRITE, ScalableDimension.DYNAMODB_INDEX_WRITE_CAPACITY_UNITS) // 索引写扩展映射到索引写容量单位
          .build();
  private static final ImmutableMap<String, MetricType> SCALING_POLICY_METRIC_TYPE_MAP = // 扩展策略指标类型映射：将扩展类型映射到DynamoDB指标类型
      ImmutableMap.<String, MetricType>builder()
          .put(SCALING_TYPE_READ, MetricType.DYNAMO_DB_READ_CAPACITY_UTILIZATION) // 读扩展映射到读容量利用率指标
          .put(SCALING_TYPE_WRITE, MetricType.DYNAMO_DB_WRITE_CAPACITY_UTILIZATION) // 写扩展映射到写容量利用率指标
          .put(SCALING_TYPE_INDEX_READ, MetricType.DYNAMO_DB_READ_CAPACITY_UTILIZATION) // 索引读扩展映射到读容量利用率指标
          .put(SCALING_TYPE_INDEX_WRITE, MetricType.DYNAMO_DB_WRITE_CAPACITY_UTILIZATION) // 索引写扩展映射到写容量利用率指标
          .build();
  private static final StorageInfo STORAGE_INFO = // 存储信息：DynamoDB存储的静态信息
      new StorageInfoImpl(
          "dynamo", // 存储名称：dynamo
          StorageInfo.MutationAtomicityUnit.STORAGE, // 变更原子性单位：存储级别
          // DynamoDB has a limit of 100 items per transactional batch write operation
          100, // 批量写入操作的最大项目数：100
          false); // 是否支持事务：false

  private final DynamoDbClient client; // DynamoDB客户端：用于执行DynamoDB操作
  private final ApplicationAutoScalingClient applicationAutoScalingClient; // 应用自动扩展客户端：用于管理自动扩展
  private final String metadataNamespace; // 元数据命名空间：存储元数据表的命名空间
  private final String namespacePrefix; // 命名空间前缀：所有表名的前缀
  private final int waitingDurationSecs; // 等待时长：轮询等待的时间间隔

  @Inject // 使用Guice依赖注入
  public DynamoAdmin(DatabaseConfig databaseConfig) { // 构造函数：通过数据库配置初始化DynamoAdmin
    DynamoConfig config = new DynamoConfig(databaseConfig); // 创建DynamoDB配置对象
    AwsCredentialsProvider credentialsProvider = createCredentialsProvider(config); // 创建AWS凭证提供者

    DynamoDbClientBuilder builder = DynamoDbClient.builder(); // 创建DynamoDB客户端构建器
    config.getEndpointOverride().ifPresent(e -> builder.endpointOverride(URI.create(e))); // 如果配置了端点覆盖，则设置端点
    client = // 构建DynamoDB客户端
        builder
            .credentialsProvider(credentialsProvider) // 设置凭证提供者
            .region(Region.of(config.getRegion())) // 设置AWS区域
            .build(); // 构建客户端

    applicationAutoScalingClient = createApplicationAutoScalingClient(config); // 创建应用自动扩展客户端
    metadataNamespace = config.getNamespacePrefix().orElse("") + config.getMetadataNamespace(); // 构建元数据命名空间：前缀+元数据命名空间
    namespacePrefix = config.getNamespacePrefix().orElse(""); // 获取命名空间前缀
    waitingDurationSecs = DEFAULT_WAITING_DURATION_SECS; // 设置默认等待时长
  }

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：暴露内部表示
  DynamoAdmin(DynamoDbClient client, DynamoConfig config) { // 测试构造函数：直接使用DynamoDB客户端和配置
    this.client = client; // 设置DynamoDB客户端
    applicationAutoScalingClient = createApplicationAutoScalingClient(config); // 创建应用自动扩展客户端
    metadataNamespace = config.getNamespacePrefix().orElse("") + config.getMetadataNamespace(); // 构建元数据命名空间
    namespacePrefix = config.getNamespacePrefix().orElse(""); // 获取命名空间前缀
    waitingDurationSecs = DEFAULT_WAITING_DURATION_SECS; // 设置默认等待时长
  }

  @VisibleForTesting // 标记为测试可见
  DynamoAdmin(
      DynamoDbClient client, // DynamoDB客户端
      ApplicationAutoScalingClient applicationAutoScalingClient, // 应用自动扩展客户端
      DynamoConfig config) { // DynamoDB配置
    this.client = client; // 设置DynamoDB客户端
    this.applicationAutoScalingClient = applicationAutoScalingClient; // 设置应用自动扩展客户端
    metadataNamespace = config.getNamespacePrefix().orElse("") + config.getMetadataNamespace(); // 构建元数据命名空间
    namespacePrefix = config.getNamespacePrefix().orElse(""); // 获取命名空间前缀
    waitingDurationSecs = 0; // 设置等待时长为0（用于测试）
  }

  private AwsCredentialsProvider createCredentialsProvider(DynamoConfig config) { // 创建AWS凭证提供者
    return StaticCredentialsProvider.create( // 创建静态凭证提供者
        AwsBasicCredentials.create(config.getAccessKeyId(), config.getSecretAccessKey())); // 使用访问密钥和密钥创建基本凭证
  }

  private ApplicationAutoScalingClient createApplicationAutoScalingClient(DynamoConfig config) { // 创建应用自动扩展客户端
    ApplicationAutoScalingClientBuilder builder = ApplicationAutoScalingClient.builder(); // 创建自动扩展客户端构建器
    config.getEndpointOverride().ifPresent(e -> builder.endpointOverride(URI.create(e))); // 如果配置了端点覆盖，则设置端点
    return builder // 构建并返回自动扩展客户端
        .credentialsProvider(createCredentialsProvider(config)) // 设置凭证提供者
        .region(Region.of(config.getRegion())) // 设置AWS区域
        .build(); // 构建客户端
  }

  @Override // 重写接口方法
  public void createNamespace(String nonPrefixedNamespace, Map<String, String> options) // 创建命名空间：在DynamoDB中创建一个新的命名空间
      throws ExecutionException {
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    try { // 开始异常处理
      boolean noBackup = Boolean.parseBoolean(options.getOrDefault(NO_BACKUP, DEFAULT_NO_BACKUP)); // 解析是否禁用备份选项
      createNamespacesTableIfNotExists(noBackup); // 如果命名空间表不存在则创建
      upsertIntoNamespacesTable(namespace); // 将命名空间信息插入或更新到命名空间表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException("Creating the " + namespace + " namespace failed", e); // 抛出创建命名空间失败的异常
    }
  }

  private void upsertIntoNamespacesTable(Namespace namespace) throws ExecutionException { // 将命名空间信息插入或更新到命名空间表
    Map<String, AttributeValue> itemValues = new HashMap<>(); // 创建属性值映射
    itemValues.put(NAMESPACES_ATTR_NAME, AttributeValue.builder().s(namespace.prefixed()).build()); // 添加命名空间名称属性
    int retryCount = 0; // 初始化重试计数器
    while (true) { // 开始重试循环
      try { // 尝试执行操作
        client.putItem( // 执行PutItem操作
            PutItemRequest.builder() // 构建PutItem请求
                .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, NAMESPACES_TABLE)) // 设置表名
                .item(itemValues) // 设置项目值
                .build()); // 构建请求
        return; // 成功则返回
      } catch (ResourceNotFoundException e) { // 捕获资源未找到异常
        if (retryCount >= MAX_RETRY_COUNT) { // 如果超过最大重试次数
          throw new ExecutionException( // 抛出执行异常
              "Inserting the " + namespace + " namespace into the namespaces table failed", e); // 插入命名空间失败
        }
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
        retryCount++; // 增加重试计数
      } catch (Exception e) { // 捕获其他异常
        throw new ExecutionException( // 抛出执行异常
            "Inserting the " + namespace + " namespace into the namespaces table failed", e); // 插入命名空间失败
      }
    }
  }

  @Override // 重写接口方法
  public void createTable(
      String nonPrefixedNamespace, // 非前缀命名空间
      String table, // 表名
      TableMetadata metadata, // 表元数据
      Map<String, String> options) // 配置选项
      throws ExecutionException {
    try { // 开始异常处理
      boolean noBackup = Boolean.parseBoolean(options.getOrDefault(NO_BACKUP, DEFAULT_NO_BACKUP)); // 解析是否禁用备份选项
      createNamespacesTableIfNotExists(noBackup); // 如果命名空间表不存在则创建
      createTableInternal(nonPrefixedNamespace, table, metadata, false, options); // 内部创建表方法
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Creating the %s table failed", // 创建表失败
              getFullTableName(Namespace.of(namespacePrefix, nonPrefixedNamespace), table)), // 获取完整表名
          e); // 传递原始异常
    }
  }

  private void createTableInternal(
      String nonPrefixedNamespace, // 非前缀命名空间
      String table, // 表名
      TableMetadata metadata, // 表元数据
      boolean ifNotExists, // 是否仅在表不存在时创建
      Map<String, String> options) // 配置选项
      throws ExecutionException {
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    checkMetadata(metadata); // 检查元数据的有效性

    long ru = Long.parseLong(options.getOrDefault(REQUEST_UNIT, DEFAULT_REQUEST_UNIT)); // 解析请求单位配置

    CreateTableRequest.Builder requestBuilder = CreateTableRequest.builder(); // 创建CreateTable请求构建器
    buildAttributeDefinitions(requestBuilder, metadata); // 构建属性定义
    buildPrimaryKey(requestBuilder, metadata); // 构建主键
    buildSecondaryIndexes(namespace, table, requestBuilder, metadata, ru); // 构建二级索引
    requestBuilder.provisionedThroughput( // 设置预配置吞吐量
        ProvisionedThroughput.builder().readCapacityUnits(ru).writeCapacityUnits(ru).build()); // 设置读写容量单位
    requestBuilder.tableName(getFullTableName(namespace, table)); // 设置表名

    try { // 开始异常处理
      if (!(ifNotExists && internalTableExists(namespace, table))) { // 如果表不存在或不需要检查存在性
        client.createTable(requestBuilder.build()); // 创建表
        waitForTableCreation(namespace, table); // 等待表创建完成
      }
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Creating the " + getFullTableName(namespace, table) + " table failed", e); // 创建表失败
    }

    boolean noScaling = Boolean.parseBoolean(options.getOrDefault(NO_SCALING, DEFAULT_NO_SCALING)); // 解析是否禁用自动扩展
    if (!noScaling) { // 如果启用自动扩展
      enableAutoScaling(namespace, table, metadata.getSecondaryIndexNames(), ru); // 启用自动扩展
    }

    boolean noBackup = Boolean.parseBoolean(options.getOrDefault(NO_BACKUP, DEFAULT_NO_BACKUP)); // 解析是否禁用备份
    if (!noBackup) { // 如果启用备份
      enableContinuousBackup(namespace, table); // 启用连续备份
    }

    createMetadataTableIfNotExists(noBackup); // 如果元数据表不存在则创建
    upsertTableMetadata(namespace, table, metadata); // 将表元数据插入或更新到元数据表
  }

  private void checkMetadata(TableMetadata metadata) { // 检查元数据的有效性
    Iterator<String> partitionKeyNameIterator = metadata.getPartitionKeyNames().iterator(); // 获取分区键名称迭代器
    while (partitionKeyNameIterator.hasNext()) { // 遍历分区键
      String partitionKeyName = partitionKeyNameIterator.next(); // 获取当前分区键名称
      if (!partitionKeyNameIterator.hasNext()) { // 如果是最后一个分区键
        break; // 跳出循环
      }
      if (metadata.getColumnDataType(partitionKeyName) == DataType.BLOB) { // 如果分区键数据类型是BLOB
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.DYNAMO_PARTITION_KEY_BLOB_TYPE_NOT_SUPPORTED.buildMessage(partitionKeyName)); // 不支持BLOB类型的分区键
      }
    }

    for (String clusteringKeyName : metadata.getClusteringKeyNames()) { // 遍历聚类键
      if (metadata.getColumnDataType(clusteringKeyName) == DataType.BLOB) { // 如果聚类键数据类型是BLOB
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.DYNAMO_CLUSTERING_KEY_BLOB_TYPE_NOT_SUPPORTED.buildMessage( // 不支持BLOB类型的聚类键
                clusteringKeyName));
      }
    }

    for (String secondaryIndexName : metadata.getSecondaryIndexNames()) { // 遍历二级索引
      if (metadata.getColumnDataType(secondaryIndexName) == DataType.BOOLEAN) { // 如果二级索引数据类型是BOOLEAN
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.DYNAMO_INDEX_COLUMN_BOOLEAN_TYPE_NOT_SUPPORTED.buildMessage( // 不支持BOOLEAN类型的索引列
                secondaryIndexName));
      }
    }
  }

  private void buildAttributeDefinitions(
      CreateTableRequest.Builder requestBuilder, // CreateTable请求构建器
      TableMetadata metadata) { // 表元数据
    List<AttributeDefinition> columnsToAttributeDefinitions = new ArrayList<>(); // 创建属性定义列表
    // for partition key
    columnsToAttributeDefinitions.add( // 添加分区键属性定义
        AttributeDefinition.builder()
            .attributeName(PARTITION_KEY) // 属性名：concatenatedPartitionKey
            .attributeType(ScalarAttributeType.B) // 属性类型：二进制
            .build());
    // for clustering key
    if (!metadata.getClusteringKeyNames().isEmpty()) { // 如果存在聚类键
      columnsToAttributeDefinitions.add( // 添加聚类键属性定义
          AttributeDefinition.builder()
              .attributeName(CLUSTERING_KEY) // 属性名：concatenatedClusteringKey
              .attributeType(ScalarAttributeType.B) // 属性类型：二进制
              .build());
    }
    // for secondary indexes
    if (!metadata.getSecondaryIndexNames().isEmpty()) { // 如果存在二级索引
      for (String secondaryIndex : metadata.getSecondaryIndexNames()) { // 遍历二级索引
        columnsToAttributeDefinitions.add( // 添加二级索引属性定义
            AttributeDefinition.builder()
                .attributeName(secondaryIndex) // 属性名：二级索引列名
                .attributeType( // 属性类型：从映射表中获取
                    SECONDARY_INDEX_DATATYPE_MAP.get(metadata.getColumnDataType(secondaryIndex)))
                .build());
      }
    }
    requestBuilder.attributeDefinitions(columnsToAttributeDefinitions); // 将属性定义列表添加到请求构建器
  }

  private void buildPrimaryKey(CreateTableRequest.Builder requestBuilder, TableMetadata metadata) { // 构建主键
    List<KeySchemaElement> keySchemaElementList = new ArrayList<>(); // 创建键模式元素列表
    keySchemaElementList.add( // 添加分区键元素
        KeySchemaElement.builder().attributeName(PARTITION_KEY).keyType(KeyType.HASH).build()); // 设置为HASH类型
    if (!metadata.getClusteringKeyNames().isEmpty()) { // 如果存在聚类键
      keySchemaElementList.add( // 添加聚类键元素
          KeySchemaElement.builder().attributeName(CLUSTERING_KEY).keyType(KeyType.RANGE).build()); // 设置为RANGE类型
    }
    requestBuilder.keySchema(keySchemaElementList); // 将键模式添加到请求构建器
  }

  private void buildSecondaryIndexes(
      Namespace namespace, // 命名空间
      String table, // 表名
      CreateTableRequest.Builder requestBuilder, // CreateTable请求构建器
      TableMetadata metadata, // 表元数据
      long ru) { // 请求单位
    if (!metadata.getSecondaryIndexNames().isEmpty()) { // 如果存在二级索引
      List<GlobalSecondaryIndex> globalSecondaryIndexList = new ArrayList<>(); // 创建全局二级索引列表
      for (String secondaryIndex : metadata.getSecondaryIndexNames()) { // 遍历二级索引
        globalSecondaryIndexList.add( // 添加全局二级索引
            GlobalSecondaryIndex.builder()
                .indexName(getGlobalIndexName(namespace, table, secondaryIndex)) // 索引名称
                .keySchema( // 键模式
                    KeySchemaElement.builder()
                        .attributeName(secondaryIndex) // 属性名：二级索引列名
                        .keyType(KeyType.HASH) // 键类型：HASH
                        .build())
                .projection(Projection.builder().projectionType(ProjectionType.ALL).build()) // 投影类型：全部
                .provisionedThroughput( // 预配置吞吐量
                    ProvisionedThroughput.builder()
                        .readCapacityUnits(ru) // 读容量单位
                        .writeCapacityUnits(ru) // 写容量单位
                        .build())
                .build());
      }
      requestBuilder.globalSecondaryIndexes(globalSecondaryIndexList); // 将全局二级索引列表添加到请求构建器
    }
  }

  private String getGlobalIndexName(Namespace namespace, String tableName, String keyName) { // 获取全局索引名称
    return getFullTableName(namespace, tableName) + "." + GLOBAL_INDEX_NAME_PREFIX + "." + keyName; // 返回格式：完整表名.global_index.键名
  }

  private void upsertTableMetadata(Namespace namespace, String table, TableMetadata metadata) // 将表元数据插入或更新到元数据表
      throws ExecutionException {
    // Add metadata
    Map<String, AttributeValue> itemValues = new HashMap<>(); // 创建属性值映射
    itemValues.put( // 添加表名属性
        METADATA_ATTR_TABLE,
        AttributeValue.builder().s(getFullTableName(namespace, table)).build());
    Map<String, AttributeValue> columns = new HashMap<>(); // 创建列映射
    for (String columnName : metadata.getColumnNames()) { // 遍历列名
      columns.put( // 添加列信息
          columnName,
          AttributeValue.builder()
              .s(metadata.getColumnDataType(columnName).name().toLowerCase()) // 数据类型转换为小写字符串
              .build());
    }
    itemValues.put(METADATA_ATTR_COLUMNS, AttributeValue.builder().m(columns).build()); // 添加列映射
    itemValues.put( // 添加分区键列表
        METADATA_ATTR_PARTITION_KEY,
        AttributeValue.builder()
            .l(
                metadata.getPartitionKeyNames().stream() // 获取分区键名称流
                    .map(pKey -> AttributeValue.builder().s(pKey).build()) // 转换为字符串属性值
                    .collect(Collectors.toList())) // 收集为列表
            .build());
    if (!metadata.getClusteringKeyNames().isEmpty()) { // 如果存在聚类键
      itemValues.put( // 添加聚类键列表
          METADATA_ATTR_CLUSTERING_KEY,
          AttributeValue.builder()
              .l(
                  metadata.getClusteringKeyNames().stream() // 获取聚类键名称流
                      .map(pKey -> AttributeValue.builder().s(pKey).build()) // 转换为字符串属性值
                      .collect(Collectors.toList())) // 收集为列表
              .build());

      Map<String, AttributeValue> clusteringOrders = new HashMap<>(); // 创建聚类顺序映射
      for (String clusteringKeyName : metadata.getClusteringKeyNames()) { // 遍历聚类键
        clusteringOrders.put( // 添加聚类顺序
            clusteringKeyName,
            AttributeValue.builder()
                .s(metadata.getClusteringOrder(clusteringKeyName).name()) // 获取聚类顺序名称
                .build());
      }
      itemValues.put( // 添加聚类顺序映射
          METADATA_ATTR_CLUSTERING_ORDERS, AttributeValue.builder().m(clusteringOrders).build());
    }
    if (!metadata.getSecondaryIndexNames().isEmpty()) { // 如果存在二级索引
      itemValues.put( // 添加二级索引名称集合
          METADATA_ATTR_SECONDARY_INDEX,
          AttributeValue.builder().ss(metadata.getSecondaryIndexNames()).build());
    }
    int retryCount = 0; // 初始化重试计数器
    while (true) { // 开始重试循环
      try { // 尝试执行操作
        client.putItem( // 执行PutItem操作
            PutItemRequest.builder() // 构建PutItem请求
                .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, METADATA_TABLE)) // 设置表名
                .item(itemValues) // 设置项目值
                .build()); // 构建请求
        return; // 成功则返回
      } catch (ResourceNotFoundException e) { // 捕获资源未找到异常
        if (retryCount >= MAX_RETRY_COUNT) { // 如果超过最大重试次数
          throw new ExecutionException( // 抛出执行异常
              "Adding the metadata for the " + getFullTableName(namespace, table) + " table failed", // 添加元数据失败
              e); // 传递原始异常
        }
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
        retryCount++; // 增加重试计数
      } catch (Exception e) { // 捕获其他异常
        throw new ExecutionException( // 抛出执行异常
            "Adding the metadata for the " + getFullTableName(namespace, table) + " table failed", // 添加元数据失败
            e); // 传递原始异常
      }
    }
  }

  private void createMetadataTableIfNotExists(boolean noBackup) throws ExecutionException { // 如果元数据表不存在则创建
    try { // 开始异常处理
      if (!metadataTableExists()) { // 如果元数据表不存在
        List<AttributeDefinition> columnsToAttributeDefinitions = new ArrayList<>(); // 创建属性定义列表
        columnsToAttributeDefinitions.add( // 添加表名属性定义
            AttributeDefinition.builder()
                .attributeName(METADATA_ATTR_TABLE) // 属性名：table
                .attributeType(ScalarAttributeType.S) // 属性类型：字符串
                .build());
        client.createTable( // 创建表
            CreateTableRequest.builder()
                .attributeDefinitions(columnsToAttributeDefinitions) // 设置属性定义
                .keySchema( // 设置键模式
                    KeySchemaElement.builder()
                        .attributeName(METADATA_ATTR_TABLE) // 属性名：table
                        .keyType(KeyType.HASH) // 键类型：HASH
                        .build())
                .provisionedThroughput( // 设置预配置吞吐量
                    ProvisionedThroughput.builder()
                        .readCapacityUnits(METADATA_TABLES_REQUEST_UNIT) // 读容量单位：1
                        .writeCapacityUnits(METADATA_TABLES_REQUEST_UNIT) // 写容量单位：1
                        .build())
                .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, METADATA_TABLE)) // 设置表名
                .build());
        waitForTableCreation(Namespace.of(metadataNamespace), METADATA_TABLE); // 等待表创建完成
      }
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException("Creating the metadata table failed", e); // 抛出创建元数据表失败的异常
    }

    if (!noBackup) { // 如果启用备份
      enableContinuousBackup(Namespace.of(metadataNamespace), METADATA_TABLE); // 启用连续备份
    }
  }

  private boolean metadataTableExists() throws ExecutionException { // 检查元数据表是否存在
    return internalTableExists(Namespace.of(metadataNamespace), METADATA_TABLE); // 调用内部表存在检查方法
  }

  private boolean namespacesTableExists() throws ExecutionException { // 检查命名空间表是否存在
    return internalTableExists(Namespace.of(metadataNamespace), NAMESPACES_TABLE); // 调用内部表存在检查方法
  }

  private boolean internalTableExists(Namespace namespace, String table) throws ExecutionException { // 内部表存在检查方法
    try { // 开始异常处理
      client.describeTable( // 描述表
          DescribeTableRequest.builder().tableName(getFullTableName(namespace, table)).build()); // 构建描述表请求
      return true; // 表存在返回true
    } catch (ResourceNotFoundException e) { // 捕获资源未找到异常
      return false; // 表不存在返回false
    } catch (Exception e) { // 捕获其他异常
      throw new ExecutionException( // 抛出执行异常
          "Checking the " + getFullTableName(namespace, table) + " table existence failed", e); // 检查表存在失败
    }
  }

  private void waitForTableCreation(Namespace namespace, String table) throws ExecutionException { // 等待表创建完成
    try { // 开始异常处理
      while (true) { // 开始轮询循环
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
        DescribeTableResponse describeTableResponse = // 描述表响应
            client.describeTable( // 描述表
                DescribeTableRequest.builder()
                    .tableName(getFullTableName(namespace, table)) // 设置表名
                    .build());
        if (describeTableResponse.table().tableStatus() == TableStatus.ACTIVE) { // 如果表状态为ACTIVE
          break; // 跳出循环
        }
      }
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Waiting for the " + getFullTableName(namespace, table) + " table creation failed", e); // 等待表创建失败
    }
  }

  private void enableAutoScaling(
      Namespace namespace, // 命名空间
      String table, // 表名
      Set<String> secondaryIndexes, // 二级索引名称集合
      long ru) // 请求单位
      throws ExecutionException {
    List<RegisterScalableTargetRequest> registerScalableTargetRequestList = new ArrayList<>(); // 创建注册可扩展目标请求列表
    List<PutScalingPolicyRequest> putScalingPolicyRequestList = new ArrayList<>(); // 创建放置扩展策略请求列表

    // write, read scaling of table
    for (String scalingType : TABLE_SCALING_TYPE_SET) { // 遍历表扩展类型
      registerScalableTargetRequestList.add( // 添加注册可扩展目标请求
          buildRegisterScalableTargetRequest(
              getTableResourceID(namespace, table), scalingType, (int) ru)); // 构建请求
      putScalingPolicyRequestList.add( // 添加放置扩展策略请求
          buildPutScalingPolicyRequest(getTableResourceID(namespace, table), scalingType)); // 构建请求
    }

    // write, read scaling of global indexes (secondary indexes)
    for (String secondaryIndex : secondaryIndexes) { // 遍历二级索引
      for (String scalingType : SECONDARY_INDEX_SCALING_TYPE_SET) { // 遍历索引扩展类型
        registerScalableTargetRequestList.add( // 添加注册可扩展目标请求
            buildRegisterScalableTargetRequest(
                getGlobalIndexResourceID(namespace, table, secondaryIndex), scalingType, (int) ru)); // 构建请求
        putScalingPolicyRequestList.add( // 添加放置扩展策略请求
            buildPutScalingPolicyRequest(
                getGlobalIndexResourceID(namespace, table, secondaryIndex), scalingType)); // 构建请求
      }
    }

    registerScalableTarget(registerScalableTargetRequestList); // 注册可扩展目标
    putScalingPolicy(putScalingPolicyRequestList); // 放置扩展策略
  }

  private RegisterScalableTargetRequest buildRegisterScalableTargetRequest( // 构建注册可扩展目标请求
      String resourceID, // 资源ID
      String type, // 扩展类型
      int ruValue) { // 请求单位值
    return RegisterScalableTargetRequest.builder()
        .serviceNamespace(ServiceNamespace.DYNAMODB) // 服务命名空间：DynamoDB
        .resourceId(resourceID) // 资源ID
        .scalableDimension(SCALABLE_DIMENSION_MAP.get(type)) // 可扩展维度
        .minCapacity(ruValue > 10 ? ruValue / 10 : ruValue) // 最小容量：如果ruValue大于10则为ruValue/10，否则为ruValue
        .maxCapacity(ruValue) // 最大容量：ruValue
        .build();
  }

  private PutScalingPolicyRequest buildPutScalingPolicyRequest(String resourceID, String type) { // 构建放置扩展策略请求
    return PutScalingPolicyRequest.builder()
        .serviceNamespace(ServiceNamespace.DYNAMODB) // 服务命名空间：DynamoDB
        .resourceId(resourceID) // 资源ID
        .scalableDimension(SCALABLE_DIMENSION_MAP.get(type)) // 可扩展维度
        .policyName(getPolicyName(resourceID, type)) // 策略名称
        .policyType(PolicyType.TARGET_TRACKING_SCALING) // 策略类型：目标跟踪扩展
        .targetTrackingScalingPolicyConfiguration(getScalingPolicyConfiguration(type)) // 目标跟踪扩展策略配置
        .build();
  }

  private String getTableResourceID(Namespace namespace, String table) { // 获取表资源ID
    return "table/" + getFullTableName(namespace, table); // 返回格式：table/完整表名
  }

  private String getGlobalIndexResourceID(Namespace namespace, String table, String globalIndex) { // 获取全局索引资源ID
    return "table/" // 返回格式：table/完整表名/index/全局索引名
        + getFullTableName(namespace, table)
        + "/index/"
        + getGlobalIndexName(namespace, table, globalIndex);
  }

  private String getPolicyName(String resourceID, String type) { // 获取策略名称
    return resourceID + "-" + type; // 返回格式：资源ID-扩展类型
  }

  private TargetTrackingScalingPolicyConfiguration getScalingPolicyConfiguration(String type) { // 获取扩展策略配置
    return TargetTrackingScalingPolicyConfiguration.builder()
        .predefinedMetricSpecification( // 预定义指标规范
            PredefinedMetricSpecification.builder()
                .predefinedMetricType(SCALING_POLICY_METRIC_TYPE_MAP.get(type)) // 预定义指标类型
                .build())
        .scaleInCooldown(COOL_DOWN_DURATION_SECS) // 扩展冷却时间：60秒
        .scaleOutCooldown(COOL_DOWN_DURATION_SECS) // 缩减冷却时间：60秒
        .targetValue(TARGET_USAGE_RATE) // 目标值：70%
        .build();
  }

  private void enableContinuousBackup(Namespace namespace, String table) throws ExecutionException { // 启用连续备份
    waitForTableBackupEnabledAtCreation(namespace, table); // 等待表备份在创建时启用

    try { // 开始异常处理
      client.updateContinuousBackups(buildUpdateContinuousBackupsRequest(namespace, table)); // 更新连续备份
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Unable to enable continuous backup for " + getFullTableName(namespace, table), e); // 启用连续备份失败
    }
  }

  private void waitForTableBackupEnabledAtCreation(Namespace namespace, String table) // 等待表备份在创建时启用
      throws ExecutionException {
    try { // 开始异常处理
      while (true) { // 开始轮询循环
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
        DescribeContinuousBackupsResponse describeContinuousBackupsResponse = // 描述连续备份响应
            client.describeContinuousBackups( // 描述连续备份
                DescribeContinuousBackupsRequest.builder()
                    .tableName(getFullTableName(namespace, table)) // 设置表名
                    .build());
        if (describeContinuousBackupsResponse // 如果连续备份状态为ENABLED
                .continuousBackupsDescription()
                .continuousBackupsStatus()
            == ContinuousBackupsStatus.ENABLED) {
          break; // 跳出循环
        }
      }
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Waiting for enabling the " // 等待启用表备份失败
              + getFullTableName(namespace, table)
              + " table backup at creation failed",
          e);
    }
  }

  private PointInTimeRecoverySpecification buildPointInTimeRecoverySpecification() { // 构建时间点恢复规范
    return PointInTimeRecoverySpecification.builder().pointInTimeRecoveryEnabled(true).build(); // 启用时间点恢复
  }

  private UpdateContinuousBackupsRequest buildUpdateContinuousBackupsRequest( // 构建更新连续备份请求
      Namespace namespace, // 命名空间
      String table) { // 表名
    return UpdateContinuousBackupsRequest.builder()
        .tableName(getFullTableName(namespace, table)) // 设置表名
        .pointInTimeRecoverySpecification(buildPointInTimeRecoverySpecification()) // 设置时间点恢复规范
        .build();
  }

  @Override // 重写接口方法
  public void dropTable(String nonPrefixedNamespace, String table) throws ExecutionException { // 删除表
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    disableAutoScaling(namespace, table); // 禁用自动扩展

    String fullTableName = getFullTableName(namespace, table); // 获取完整表名
    try { // 开始异常处理
      client.deleteTable(DeleteTableRequest.builder().tableName(fullTableName).build()); // 删除表
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException("Deleting the " + fullTableName + " table failed", e); // 抛出删除表失败的异常
    }
    waitForTableDeletion(namespace, table); // 等待表删除完成
    deleteTableMetadata(namespace, table); // 删除表元数据
    dropNamespacesTableIfEmpty(); // 如果命名空间表为空则删除
  }

  private void disableAutoScaling(Namespace namespace, String table) throws ExecutionException { // 禁用自动扩展
    TableMetadata tableMetadata = getTableMetadata(namespace.nonPrefixed(), table); // 获取表元数据
    if (tableMetadata == null) { // 如果表元数据为空
      return; // 直接返回
    }

    List<DeleteScalingPolicyRequest> deleteScalingPolicyRequestList = new ArrayList<>(); // 创建删除扩展策略请求列表
    List<DeregisterScalableTargetRequest> deregisterScalableTargetRequestList = new ArrayList<>(); // 创建注销可扩展目标请求列表

    // write, read scaling of table
    for (String scalingType : TABLE_SCALING_TYPE_SET) { // 遍历表扩展类型
      deleteScalingPolicyRequestList.add( // 添加删除扩展策略请求
          buildDeleteScalingPolicyRequest(getTableResourceID(namespace, table), scalingType)); // 构建请求
      deregisterScalableTargetRequestList.add( // 添加注销可扩展目标请求
          buildDeregisterScalableTargetRequest(getTableResourceID(namespace, table), scalingType)); // 构建请求
    }

    // write, read scaling of global indexes (secondary indexes)
    Set<String> secondaryIndexes = tableMetadata.getSecondaryIndexNames(); // 获取二级索引名称集合
    for (String secondaryIndex : secondaryIndexes) { // 遍历二级索引
      for (String scalingType : SECONDARY_INDEX_SCALING_TYPE_SET) { // 遍历索引扩展类型
        deleteScalingPolicyRequestList.add( // 添加删除扩展策略请求
            buildDeleteScalingPolicyRequest(
                getGlobalIndexResourceID(namespace, table, secondaryIndex), scalingType)); // 构建请求
        deregisterScalableTargetRequestList.add( // 添加注销可扩展目标请求
            buildDeregisterScalableTargetRequest(
                getGlobalIndexResourceID(namespace, table, secondaryIndex), scalingType)); // 构建请求
      }
    }

    deleteScalingPolicy(deleteScalingPolicyRequestList); // 删除扩展策略
    deregisterScalableTarget(deregisterScalableTargetRequestList); // 注销可扩展目标
  }

  private DeregisterScalableTargetRequest buildDeregisterScalableTargetRequest( // 构建注销可扩展目标请求
      String resourceID, // 资源ID
      String type) { // 扩展类型
    return DeregisterScalableTargetRequest.builder()
        .serviceNamespace(ServiceNamespace.DYNAMODB) // 服务命名空间：DynamoDB
        .resourceId(resourceID) // 资源ID
        .scalableDimension(SCALABLE_DIMENSION_MAP.get(type)) // 可扩展维度
        .build();
  }

  private DeleteScalingPolicyRequest buildDeleteScalingPolicyRequest( // 构建删除扩展策略请求
      String resourceID, // 资源ID
      String type) { // 扩展类型
    return DeleteScalingPolicyRequest.builder()
        .serviceNamespace(ServiceNamespace.DYNAMODB) // 服务命名空间：DynamoDB
        .resourceId(resourceID) // 资源ID
        .scalableDimension(SCALABLE_DIMENSION_MAP.get(type)) // 可扩展维度
        .policyName(getPolicyName(resourceID, type)) // 策略名称
        .build();
  }

  private void deleteTableMetadata(Namespace namespace, String table) throws ExecutionException { // 删除表元数据
    String metadataTable = ScalarDbUtils.getFullTableName(metadataNamespace, METADATA_TABLE); // 获取元数据表完整名称

    Map<String, AttributeValue> keyToDelete = new HashMap<>(); // 创建要删除的键映射
    keyToDelete.put( // 添加表名键
        METADATA_ATTR_TABLE,
        AttributeValue.builder().s(getFullTableName(namespace, table)).build());
    try { // 开始异常处理
      client.deleteItem( // 删除项目
          DeleteItemRequest.builder().tableName(metadataTable).key(keyToDelete).build()); // 构建删除项目请求
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Deleting the metadata for the " + getFullTableName(namespace, table) + " table failed", // 删除元数据失败
          e); // 传递原始异常
    }

    ScanResponse scanResponse; // 扫描响应
    try { // 开始异常处理
      scanResponse = client.scan(ScanRequest.builder().tableName(metadataTable).limit(1).build()); // 扫描元数据表，限制1条
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException("Scanning the metadata table failed", e); // 抛出扫描元数据表失败的异常
    }

    if (scanResponse.count() == 0) { // 如果元数据表为空
      try { // 开始异常处理
        client.deleteTable(DeleteTableRequest.builder().tableName(metadataTable).build()); // 删除元数据表
      } catch (Exception e) { // 捕获异常
        throw new ExecutionException("Deleting the empty metadata table failed", e); // 抛出删除空元数据表失败的异常
      }
      waitForTableDeletion(Namespace.of(metadataNamespace), METADATA_TABLE); // 等待元数据表删除完成
    }
  }

  private void waitForTableDeletion(Namespace namespace, String tableName) // 等待表删除完成
      throws ExecutionException {
    try { // 开始异常处理
      while (true) { // 开始轮询循环
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
        Set<String> tableSet = getNamespaceTableNames(namespace.nonPrefixed()); // 获取命名空间中的表名集合
        if (!tableSet.contains(tableName)) { // 如果表名集合中不包含目标表名
          break; // 跳出循环
        }
      }
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Waiting for the " + getFullTableName(namespace, tableName) + " table deletion failed", // 等待表删除失败
          e); // 传递原始异常
    }
  }

  @Override // 重写接口方法
  public void dropNamespace(String nonPrefixedNamespace) throws ExecutionException { // 删除命名空间
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    try { // 开始异常处理
      deleteFromNamespacesTable(namespace); // 从命名空间表中删除
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException("Dropping the " + namespace + " namespace failed", e); // 抛出删除命名空间失败的异常
    }
    dropNamespacesTableIfEmpty(); // 如果命名空间表为空则删除
  }

  private void dropNamespacesTableIfEmpty() throws ExecutionException { // 如果命名空间表为空则删除
    String namespaceTableFullName = // 获取命名空间表完整名称
        ScalarDbUtils.getFullTableName(metadataNamespace, NAMESPACES_TABLE);

    ScanResponse scanResponse; // 扫描响应
    try { // 开始异常处理
      scanResponse = // 扫描命名空间表，限制2条
          client.scan(ScanRequest.builder().tableName(namespaceTableFullName).limit(2).build());
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException("Scanning the namespaces table failed", e); // 抛出扫描命名空间表失败的异常
    }

    Set<String> namespaceNames = new HashSet<>(); // 创建命名空间名称集合
    for (Map<String, AttributeValue> namespace : scanResponse.items()) { // 遍历扫描结果
      String namespaceName = namespace.get(NAMESPACES_ATTR_NAME).s(); // 获取命名空间名称
      namespaceNames.add(namespaceName); // 添加到集合
    }

    boolean onlyMetadataNamespaceLeft = // 判断是否只剩下元数据命名空间
        namespaceNames.size() == 1 && namespaceNames.contains(metadataNamespace);
    if (!onlyMetadataNamespaceLeft) { // 如果不是只剩下元数据命名空间
      return; // 直接返回
    }

    // Delete the namespaces table if there is only the namespaces table left
    Set<String> tables = new HashSet<>(); // 创建表名集合
    try { // 开始异常处理
      String lastEvaluatedTableName = null; // 最后评估的表名
      do { // 开始分页循环
        ListTablesRequest listTablesRequest = // 构建列表表请求
            ListTablesRequest.builder().exclusiveStartTableName(lastEvaluatedTableName).build();
        ListTablesResponse listTablesResponse = client.listTables(listTablesRequest); // 列出表
        lastEvaluatedTableName = listTablesResponse.lastEvaluatedTableName(); // 获取最后评估的表名
        List<String> tableNames = listTablesResponse.tableNames(); // 获取表名列表
        String prefix = metadataNamespace + "."; // 构建前缀：元数据命名空间.
        for (String tableName : tableNames) { // 遍历表名
          if (tableName.startsWith(prefix)) { // 如果表名以前缀开头
            tables.add(tableName.substring(prefix.length())); // 添加去除前缀后的表名
          }
        }
      } while (lastEvaluatedTableName != null); // 继续直到没有更多表
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException("Listing tables failed", e); // 抛出列表表失败的异常
    }

    if (tables.size() == 1 && tables.contains(NAMESPACES_TABLE)) { // 如果只有命名空间表
      client.deleteTable(DeleteTableRequest.builder().tableName(namespaceTableFullName).build()); // 删除命名空间表
      waitForTableDeletion(Namespace.of(metadataNamespace), NAMESPACES_TABLE); // 等待命名空间表删除完成
    }
  }

  private void deleteFromNamespacesTable(Namespace namespace) throws ExecutionException { // 从命名空间表中删除
    Map<String, AttributeValue> keyToDelete = new HashMap<>(); // 创建要删除的键映射
    keyToDelete.put(NAMESPACES_ATTR_NAME, AttributeValue.builder().s(namespace.prefixed()).build()); // 添加命名空间名称键
    String namespacesTableFullName = // 获取命名空间表完整名称
        ScalarDbUtils.getFullTableName(metadataNamespace, NAMESPACES_TABLE);
    try { // 开始异常处理
      client.deleteItem( // 删除项目
          DeleteItemRequest.builder().tableName(namespacesTableFullName).key(keyToDelete).build()); // 构建删除项目请求
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Deleting the " + namespace + " namespace from the namespaces table failed", // 从命名空间表中删除失败
          e); // 传递原始异常
    }
  }

  @Override // 重写接口方法
  public void truncateTable(String nonPrefixedNamespace, String table) throws ExecutionException { // 截断表（删除所有数据）
    String fullTableName = // 获取完整表名
        getFullTableName(Namespace.of(namespacePrefix, nonPrefixedNamespace), table);
    Map<String, AttributeValue> lastKeyEvaluated = null; // 最后评估的键
    do { // 开始分页循环
      ScanResponse scanResponse; // 扫描响应
      try { // 开始异常处理
        scanResponse = // 扫描表，限制批次大小
            client.scan(
                ScanRequest.builder()
                    .tableName(fullTableName) // 设置表名
                    .limit(DELETE_BATCH_SIZE) // 设置批次大小：100
                    .exclusiveStartKey(lastKeyEvaluated) // 设置起始键
                    .build());
      } catch (Exception e) { // 捕获异常
        throw new ExecutionException( // 抛出执行异常
            "Scanning items from the " + fullTableName + " table failed", // 扫描项目失败
            e); // 传递原始异常
      }

      for (Map<String, AttributeValue> item : scanResponse.items()) { // 遍历扫描结果
        Map<String, AttributeValue> keyToDelete = new HashMap<>(); // 创建要删除的键映射
        keyToDelete.put(PARTITION_KEY, item.get(PARTITION_KEY)); // 添加分区键
        if (item.containsKey(CLUSTERING_KEY)) { // 如果包含聚类键
          keyToDelete.put(CLUSTERING_KEY, item.get(CLUSTERING_KEY)); // 添加聚类键
        }
        try { // 开始异常处理
          client.deleteItem( // 删除项目
              DeleteItemRequest.builder().tableName(fullTableName).key(keyToDelete).build()); // 构建删除项目请求
        } catch (Exception e) { // 捕获异常
          throw new ExecutionException( // 抛出执行异常
              "Deleting item from the " + fullTableName + " table failed", // 删除项目失败
              e); // 传递原始异常
        }
      }
      lastKeyEvaluated = scanResponse.lastEvaluatedKey(); // 获取最后评估的键
    } while (!lastKeyEvaluated.isEmpty()); // 继续直到没有更多键
  }

  @Override // 重写接口方法
  public void createIndex(
      String nonPrefixedNamespace, // 非前缀命名空间
      String table, // 表名
      String columnName, // 列名
      Map<String, String> options) // 配置选项
      throws ExecutionException {
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    TableMetadata metadata = getTableMetadata(nonPrefixedNamespace, table); // 获取表元数据
    assert metadata != null; // 断言元数据不为空

    if (metadata.getColumnDataType(columnName) == DataType.BOOLEAN) { // 如果列数据类型是BOOLEAN
      throw new IllegalArgumentException( // 抛出非法参数异常
          CoreError.DYNAMO_INDEX_COLUMN_BOOLEAN_TYPE_NOT_SUPPORTED.buildMessage(columnName)); // 不支持BOOLEAN类型的索引列
    }

    long ru = Long.parseLong(options.getOrDefault(REQUEST_UNIT, DEFAULT_REQUEST_UNIT)); // 解析请求单位配置

    try { // 开始异常处理
      client.updateTable( // 更新表
          UpdateTableRequest.builder()
              .tableName(getFullTableName(namespace, table)) // 设置表名
              .attributeDefinitions( // 设置属性定义
                  AttributeDefinition.builder()
                      .attributeName(columnName) // 属性名：列名
                      .attributeType( // 属性类型：从映射表中获取
                          SECONDARY_INDEX_DATATYPE_MAP.get(metadata.getColumnDataType(columnName)))
                      .build())
              .globalSecondaryIndexUpdates( // 设置全局二级索引更新
                  GlobalSecondaryIndexUpdate.builder()
                      .create( // 创建索引
                          CreateGlobalSecondaryIndexAction.builder()
                              .indexName(getGlobalIndexName(namespace, table, columnName)) // 索引名称
                              .keySchema( // 键模式
                                  KeySchemaElement.builder()
                                      .attributeName(columnName) // 属性名：列名
                                      .keyType(KeyType.HASH) // 键类型：HASH
                                      .build())
                              .projection( // 投影
                                  Projection.builder().projectionType(ProjectionType.ALL).build()) // 投影类型：全部
                              .provisionedThroughput( // 预配置吞吐量
                                  ProvisionedThroughput.builder()
                                      .readCapacityUnits(ru) // 读容量单位
                                      .writeCapacityUnits(ru) // 写容量单位
                                      .build())
                              .build())
                      .build())
              .build());
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Creating the secondary index for the %s column of the %s table failed", // 创建二级索引失败
              columnName, getFullTableName(namespace, table)),
          e); // 传递原始异常
    }

    waitForIndexCreation(namespace, table, columnName); // 等待索引创建完成

    // enable auto scaling
    boolean noScaling = Boolean.parseBoolean(options.getOrDefault(NO_SCALING, DEFAULT_NO_SCALING)); // 解析是否禁用自动扩展
    if (!noScaling) { // 如果启用自动扩展
      List<RegisterScalableTargetRequest> registerScalableTargetRequestList = new ArrayList<>(); // 创建注册可扩展目标请求列表
      List<PutScalingPolicyRequest> putScalingPolicyRequestList = new ArrayList<>(); // 创建放置扩展策略请求列表

      // write, read scaling of global indexes (secondary indexes)
      for (String scalingType : SECONDARY_INDEX_SCALING_TYPE_SET) { // 遍历索引扩展类型
        registerScalableTargetRequestList.add( // 添加注册可扩展目标请求
            buildRegisterScalableTargetRequest(
                getGlobalIndexResourceID(namespace, table, columnName), scalingType, (int) ru)); // 构建请求
        putScalingPolicyRequestList.add( // 添加放置扩展策略请求
            buildPutScalingPolicyRequest(
                getGlobalIndexResourceID(namespace, table, columnName), scalingType)); // 构建请求
      }

      registerScalableTarget(registerScalableTargetRequestList); // 注册可扩展目标
      putScalingPolicy(putScalingPolicyRequestList); // 放置扩展策略
    }

    // update metadata
    TableMetadata tableMetadata = getTableMetadata(nonPrefixedNamespace, table); // 获取表元数据
    upsertTableMetadata( // 更新表元数据
        namespace,
        table,
        TableMetadata.newBuilder(tableMetadata).addSecondaryIndex(columnName).build()); // 添加二级索引
  }

  private boolean rawIndexExists(String nonPrefixedNamespace, String table, String indexName) // 检查原始索引是否存在
      throws ExecutionException {
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    String globalIndexName = // 构建全局索引名称
        String.join(
            ".",
            getFullTableName(namespace, table),
            DynamoAdmin.GLOBAL_INDEX_NAME_PREFIX,
            indexName);
    int retryCount = 0; // 初始化重试计数器
    try { // 开始异常处理
      while (true) { // 开始重试循环
        DescribeTableResponse response = // 描述表响应
            client.describeTable( // 描述表
                DescribeTableRequest.builder()
                    .tableName(getFullTableName(namespace, table)) // 设置表名
                    .build());
        GlobalSecondaryIndexDescription description = // 全局二级索引描述
            response.table().globalSecondaryIndexes().stream() // 获取全局二级索引流
                .filter(d -> d.indexName().equals(globalIndexName)) // 过滤出匹配的索引
                .findFirst() // 获取第一个匹配项
                .orElse(null); // 如果没有则返回null
        if (description == null) { // 如果描述为空
          return false; // 返回false
        }
        if (description.indexStatus() == IndexStatus.ACTIVE) { // 如果索引状态为ACTIVE
          return true; // 返回true
        }
        if (retryCount++ >= MAX_RETRY_COUNT) { // 如果超过最大重试次数
          throw new ExecutionException( // 抛出执行异常
              String.format( // 格式化错误消息
                  "Waiting for the secondary index %s on the %s table to be active failed", // 等待索引激活失败
                  indexName, getFullTableName(namespace, table)));
        }
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
      }
    } catch (ResourceNotFoundException e) { // 捕获资源未找到异常
      return false; // 返回false
    }
  }

  private void waitForIndexCreation(Namespace namespace, String table, String columnName) // 等待索引创建完成
      throws ExecutionException {
    try { // 开始异常处理
      String indexName = getGlobalIndexName(namespace, table, columnName); // 获取全局索引名称
      while (true) { // 开始轮询循环
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
        DescribeTableResponse response = // 描述表响应
            client.describeTable( // 描述表
                DescribeTableRequest.builder()
                    .tableName(getFullTableName(namespace, table)) // 设置表名
                    .build());
        for (GlobalSecondaryIndexDescription globalSecondaryIndex : // 遍历全局二级索引
            response.table().globalSecondaryIndexes()) {
          if (globalSecondaryIndex.indexName().equals(indexName)) { // 如果找到匹配的索引
            if (globalSecondaryIndex.indexStatus() == IndexStatus.ACTIVE) { // 如果索引状态为ACTIVE
              return; // 返回
            }
          }
        }
      }
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Waiting for the secondary index creation on the %s column of the %s table failed", // 等待索引创建失败
              columnName, getFullTableName(namespace, table)),
          e); // 传递原始异常
    }
  }

  private void registerScalableTarget( // 注册可扩展目标
      List<RegisterScalableTargetRequest> registerScalableTargetRequestList) // 注册可扩展目标请求列表
      throws ExecutionException {
    for (RegisterScalableTargetRequest registerScalableTargetRequest : // 遍历请求列表
        registerScalableTargetRequestList) {
      try { // 开始异常处理
        applicationAutoScalingClient.registerScalableTarget(registerScalableTargetRequest); // 注册可扩展目标
      } catch (Exception e) { // 捕获异常
        throw new ExecutionException( // 抛出执行异常
            "Unable to register scalable target for " + registerScalableTargetRequest.resourceId(), // 注册可扩展目标失败
            e); // 传递原始异常
      }
    }
  }

  private void putScalingPolicy(List<PutScalingPolicyRequest> putScalingPolicyRequestList) // 放置扩展策略
      throws ExecutionException {
    for (PutScalingPolicyRequest putScalingPolicyRequest : // 遍历请求列表
        putScalingPolicyRequestList) {
      try { // 开始异常处理
        applicationAutoScalingClient.putScalingPolicy(putScalingPolicyRequest); // 放置扩展策略
      } catch (Exception e) { // 捕获异常
        throw new ExecutionException( // 抛出执行异常
            "Unable to put scaling policy request for " + putScalingPolicyRequest.resourceId(), // 放置扩展策略失败
            e); // 传递原始异常
      }
    }
  }

  @Override // 重写接口方法
  public void dropIndex(String nonPrefixedNamespace, String table, String columnName) // 删除索引
      throws ExecutionException {
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    try { // 开始异常处理
      client.updateTable( // 更新表
          UpdateTableRequest.builder()
              .tableName(getFullTableName(namespace, table)) // 设置表名
              .globalSecondaryIndexUpdates( // 设置全局二级索引更新
                  GlobalSecondaryIndexUpdate.builder()
                      .delete( // 删除索引
                          DeleteGlobalSecondaryIndexAction.builder()
                              .indexName(getGlobalIndexName(namespace, table, columnName)) // 索引名称
                              .build())
                      .build())
              .build());
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Dropping the secondary index on the %s column of the %s table failed", // 删除二级索引失败
              columnName, getFullTableName(namespace, table)),
          e); // 传递原始异常
    }

    waitForIndexDeletion(namespace, table, columnName); // 等待索引删除完成

    // disable auto scaling
    List<DeleteScalingPolicyRequest> deleteScalingPolicyRequestList = new ArrayList<>(); // 创建删除扩展策略请求列表
    List<DeregisterScalableTargetRequest> deregisterScalableTargetRequestList = new ArrayList<>(); // 创建注销可扩展目标请求列表

    for (String scalingType : SECONDARY_INDEX_SCALING_TYPE_SET) { // 遍历索引扩展类型
      deleteScalingPolicyRequestList.add( // 添加删除扩展策略请求
          buildDeleteScalingPolicyRequest(
              getGlobalIndexResourceID(namespace, table, columnName), scalingType)); // 构建请求
      deregisterScalableTargetRequestList.add( // 添加注销可扩展目标请求
          buildDeregisterScalableTargetRequest(
              getGlobalIndexResourceID(namespace, table, columnName), scalingType)); // 构建请求
    }

    deleteScalingPolicy(deleteScalingPolicyRequestList); // 删除扩展策略
    deregisterScalableTarget(deregisterScalableTargetRequestList); // 注销可扩展目标

    // update metadata
    TableMetadata tableMetadata = getTableMetadata(nonPrefixedNamespace, table); // 获取表元数据
    upsertTableMetadata( // 更新表元数据
        namespace,
        table,
        TableMetadata.newBuilder(tableMetadata).removeSecondaryIndex(columnName).build()); // 移除二级索引
  }

  private void waitForIndexDeletion(Namespace namespace, String table, String columnName) // 等待索引删除完成
      throws ExecutionException {
    try { // 开始异常处理
      String indexName = getGlobalIndexName(namespace, table, columnName); // 获取全局索引名称
      while (true) { // 开始轮询循环
        Uninterruptibles.sleepUninterruptibly(waitingDurationSecs, TimeUnit.SECONDS); // 等待指定时间
        DescribeTableResponse response = // 描述表响应
            client.describeTable( // 描述表
                DescribeTableRequest.builder()
                    .tableName(getFullTableName(namespace, table)) // 设置表名
                    .build());
        boolean deleted = true; // 初始化删除标志为true
        for (GlobalSecondaryIndexDescription globalSecondaryIndex : // 遍历全局二级索引
            response.table().globalSecondaryIndexes()) {
          if (globalSecondaryIndex.indexName().equals(indexName)) { // 如果找到匹配的索引
            deleted = false; // 设置删除标志为false
            break; // 跳出循环
          }
        }
        if (deleted) { // 如果已删除
          break; // 跳出循环
        }
      }
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Waiting for the secondary index deletion on the %s column for the %s table failed", // 等待索引删除失败
              columnName, getFullTableName(namespace, table)),
          e); // 传递原始异常
    }
  }

  private void deleteScalingPolicy( // 删除扩展策略
      List<DeleteScalingPolicyRequest> deleteScalingPolicyRequestList) { // 删除扩展策略请求列表
    for (DeleteScalingPolicyRequest deleteScalingPolicyRequest : // 遍历请求列表
        deleteScalingPolicyRequestList) {
      try { // 开始异常处理
        applicationAutoScalingClient.deleteScalingPolicy(deleteScalingPolicyRequest); // 删除扩展策略
        // Suppress exceptions when the scaling policy does not exist
      } catch (ObjectNotFoundException ignored) { // 捕获对象未找到异常
        // ObjectNotFoundException is thrown when using a regular Dynamo DB instance
      } catch (ApplicationAutoScalingException e) { // 捕获应用自动扩展异常
        // The auto-scaling service is not supported with Dynamo DB local. Any API call to the
        // 'applicationAutoScalingClient' will raise an ApplicationAutoScalingException
        if (!(e.awsErrorDetails().errorCode().equals("InvalidAction") && e.statusCode() == 400)) { // 如果不是InvalidAction错误
          throw e; // 重新抛出异常
        }
      }
    }
  }

  private void deregisterScalableTarget( // 注销可扩展目标
      List<DeregisterScalableTargetRequest> deregisterScalableTargetRequestList) { // 注销可扩展目标请求列表
    for (DeregisterScalableTargetRequest deregisterScalableTargetRequest : // 遍历请求列表
        deregisterScalableTargetRequestList) {
      try { // 开始异常处理
        applicationAutoScalingClient.deregisterScalableTarget(deregisterScalableTargetRequest); // 注销可扩展目标
        // Suppress exceptions when the scalable target does not exist
      } catch (ObjectNotFoundException ignored) { // 捕获对象未找到异常
        // ObjectNotFoundException is thrown when using a regular Dynamo DB instance
      } catch (ApplicationAutoScalingException e) { // 捕获应用自动扩展异常
        // The auto-scaling service is not supported with Dynamo DB local. Any API call to the
        // 'applicationAutoScalingClient' will raise an ApplicationAutoScalingException
        if (!(e.awsErrorDetails().errorCode().equals("InvalidAction") && e.statusCode() == 400)) { // 如果不是InvalidAction错误
          throw e; // 重新抛出异常
        }
      }
    }
  }

  @Override // 重写接口方法
  public TableMetadata getTableMetadata(String nonPrefixedNamespace, String table) // 获取表元数据
      throws ExecutionException {
    String fullName = // 获取完整表名
        getFullTableName(Namespace.of(namespacePrefix, nonPrefixedNamespace), table);
    try { // 开始异常处理
      return readMetadata(fullName); // 读取元数据
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          "Getting a table metadata for the " + fullName + " table failed", e); // 获取表元数据失败
    }
  }

  private TableMetadata readMetadata(String fullName) throws ExecutionException { // 读取元数据
    Map<String, AttributeValue> key = new HashMap<>(); // 创建键映射
    key.put(METADATA_ATTR_TABLE, AttributeValue.builder().s(fullName).build()); // 添加表名键

    try { // 开始异常处理
      Map<String, AttributeValue> metadata = // 获取元数据
          client
              .getItem( // 获取项目
                  GetItemRequest.builder()
                      .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, METADATA_TABLE)) // 设置表名
                      .key(key) // 设置键
                      .consistentRead(true) // 强一致性读取
                      .build())
              .item();
      if (metadata.isEmpty()) { // 如果元数据为空
        // The specified table is not found
        return null; // 返回null
      }
      return createTableMetadata(metadata); // 创建表元数据
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Failed to read the table metadata for the " + fullName + " table", e); // 读取表元数据失败
    }
  }

  private TableMetadata createTableMetadata(Map<String, AttributeValue> metadata) // 创建表元数据
      throws ExecutionException {
    TableMetadata.Builder builder = TableMetadata.newBuilder(); // 创建表元数据构建器
    for (Entry<String, AttributeValue> entry : // 遍历列元数据
        metadata.get(METADATA_ATTR_COLUMNS).m().entrySet()) {
      builder.addColumn(entry.getKey(), convertDataType(entry.getValue().s())); // 添加列
    }
    metadata.get(METADATA_ATTR_PARTITION_KEY).l().stream() // 获取分区键列表流
        .map(AttributeValue::s) // 映射为字符串
        .forEach(builder::addPartitionKey); // 添加分区键
    if (metadata.containsKey(METADATA_ATTR_CLUSTERING_KEY)) { // 如果包含聚类键
      Map<String, AttributeValue> clusteringOrders = // 获取聚类顺序映射
          metadata.get(METADATA_ATTR_CLUSTERING_ORDERS).m();
      metadata.get(METADATA_ATTR_CLUSTERING_KEY).l().stream() // 获取聚类键列表流
          .map(AttributeValue::s) // 映射为字符串
          .forEach(n -> builder.addClusteringKey(n, Order.valueOf(clusteringOrders.get(n).s()))); // 添加聚类键
    }
    if (metadata.containsKey(METADATA_ATTR_SECONDARY_INDEX)) { // 如果包含二级索引
      metadata.get(METADATA_ATTR_SECONDARY_INDEX).ss().forEach(builder::addSecondaryIndex); // 添加二级索引
    }
    return builder.build(); // 构建并返回表元数据
  }

  private DataType convertDataType(String columnType) throws ExecutionException { // 转换数据类型
    switch (columnType) { // 根据列类型字符串
      case "int": // int类型
        return DataType.INT; // 返回INT
      case "bigint": // bigint类型
        return DataType.BIGINT; // 返回BIGINT
      case "float": // float类型
        return DataType.FLOAT; // 返回FLOAT
      case "double": // double类型
        return DataType.DOUBLE; // 返回DOUBLE
      case "text": // text类型
        return DataType.TEXT; // 返回TEXT
      case "boolean": // boolean类型
        return DataType.BOOLEAN; // 返回BOOLEAN
      case "blob": // blob类型
        return DataType.BLOB; // 返回BLOB
      case "date": // date类型
        return DataType.DATE; // 返回DATE
      case "time": // time类型
        return DataType.TIME; // 返回TIME
      case "timestamp": // timestamp类型
        return DataType.TIMESTAMP; // 返回TIMESTAMP
      case "timestamptz": // timestamptz类型
        return DataType.TIMESTAMPTZ; // 返回TIMESTAMPTZ
      default: // 默认情况
        throw new ExecutionException("Unknown column type: " + columnType); // 抛出未知列类型异常
    }
  }

  @Override // 重写接口方法
  public Set<String> getNamespaceTableNames(String nonPrefixedNamespace) throws ExecutionException { // 获取命名空间中的表名集合
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    try { // 开始异常处理
      Set<String> tableSet = new HashSet<>(); // 创建表名集合
      String lastEvaluatedTableName = null; // 最后评估的表名
      do { // 开始分页循环
        ListTablesRequest listTablesRequest = // 构建列表表请求
            ListTablesRequest.builder().exclusiveStartTableName(lastEvaluatedTableName).build();
        ListTablesResponse listTablesResponse = client.listTables(listTablesRequest); // 列出表
        lastEvaluatedTableName = listTablesResponse.lastEvaluatedTableName(); // 获取最后评估的表名
        List<String> tableNames = listTablesResponse.tableNames(); // 获取表名列表
        String prefix = namespace.prefixed() + "."; // 构建前缀：前缀命名空间.
        for (String tableName : tableNames) { // 遍历表名
          if (tableName.startsWith(prefix)) { // 如果表名以前缀开头
            tableSet.add(tableName.substring(prefix.length())); // 添加去除前缀后的表名
          }
        }
      } while (lastEvaluatedTableName != null); // 继续直到没有更多表

      return tableSet; // 返回表名集合
    } catch (Exception e) { // 捕获异常
      throw new ExecutionException( // 抛出执行异常
          "Getting the list of tables of the " + namespace + " namespace failed", e); // 获取表列表失败
    }
  }

  @Override // 重写接口方法
  public boolean namespaceExists(String nonPrefixedNamespace) throws ExecutionException { // 检查命名空间是否存在
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    try { // 开始异常处理
      Map<String, AttributeValue> key = // 创建键映射
          ImmutableMap.of(
              NAMESPACES_ATTR_NAME, AttributeValue.builder().s(namespace.prefixed()).build());
      GetItemResponse response = // 获取项目响应
          client.getItem( // 获取项目
              GetItemRequest.builder()
                  .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, NAMESPACES_TABLE)) // 设置表名
                  .key(key) // 设置键
                  .build());

      return response.hasItem(); // 返回是否包含项目
    } catch (ResourceNotFoundException e) { // 捕获资源未找到异常
      return false; // 返回false
    } catch (Exception e) { // 捕获其他异常
      throw new ExecutionException("Checking the " + namespace + " namespace existence failed", e); // 检查命名空间存在失败
    }
  }

  @Override // 重写接口方法
  public void repairNamespace(String nonPrefixedNamespace, Map<String, String> options) // 修复命名空间
      throws ExecutionException {
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    try { // 开始异常处理
      boolean noBackup = Boolean.parseBoolean(options.getOrDefault(NO_BACKUP, DEFAULT_NO_BACKUP)); // 解析是否禁用备份选项
      createNamespacesTableIfNotExists(noBackup); // 如果命名空间表不存在则创建

      upsertIntoNamespacesTable(namespace); // 将命名空间信息插入或更新到命名空间表
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException("Repairing the " + namespace + " namespace failed", e); // 抛出修复命名空间失败的异常
    }
  }

  @Override // 重写接口方法
  public void repairTable(
      String nonPrefixedNamespace, // 非前缀命名空间
      String table, // 表名
      TableMetadata metadata, // 表元数据
      Map<String, String> options) // 配置选项
      throws ExecutionException {
    try { // 开始异常处理
      createTableInternal(nonPrefixedNamespace, table, metadata, true, options); // 内部创建表方法（如果不存在）
      for (String indexColumnName : metadata.getSecondaryIndexNames()) { // 遍历二级索引
        if (!rawIndexExists(nonPrefixedNamespace, table, indexColumnName)) { // 如果索引不存在
          createIndex(nonPrefixedNamespace, table, indexColumnName, options); // 创建索引
        }
      }
    } catch (RuntimeException e) { // 捕获运行时异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Repairing the %s table failed", // 修复表失败
              getFullTableName(Namespace.of(namespacePrefix, nonPrefixedNamespace), table)),
          e); // 传递原始异常
    }
  }

  @Override // 重写接口方法
  public void addNewColumnToTable(
      String nonPrefixedNamespace, // 非前缀命名空间
      String table, // 表名
      String columnName, // 列名
      DataType columnType) // 列数据类型
      throws ExecutionException {
    Namespace namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace); // 构建命名空间对象
    try { // 开始异常处理
      TableMetadata currentTableMetadata = getTableMetadata(nonPrefixedNamespace, table); // 获取当前表元数据
      TableMetadata updatedTableMetadata = // 构建更新后的表元数据
          TableMetadata.newBuilder(currentTableMetadata).addColumn(columnName, columnType).build(); // 添加新列

      upsertTableMetadata(namespace, table, updatedTableMetadata); // 更新表元数据
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException( // 抛出执行异常
          String.format( // 格式化错误消息
              "Adding the new %s column to the %s table failed", // 添加新列失败
              columnName, getFullTableName(namespace, table)),
          e); // 传递原始异常
    }
  }

  @Override // 重写接口方法
  public void dropColumnFromTable(String nonPrefixedNamespace, String table, String columnName) // 从表中删除列
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.DYNAMO_DROP_COLUMN_NOT_SUPPORTED.buildMessage()); // DynamoDB不支持删除列
  }

  @Override // 重写接口方法
  public void renameColumn(
      String namespace, // 命名空间
      String table, // 表名
      String oldColumnName, // 旧列名
      String newColumnName) // 新列名
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.DYNAMO_RENAME_COLUMN_NOT_SUPPORTED.buildMessage()); // DynamoDB不支持重命名列
  }

  @Override // 重写接口方法
  public void alterColumnType(
      String namespace, // 命名空间
      String table, // 表名
      String columnName, // 列名
      DataType newColumnType) // 新列数据类型
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.DYNAMO_ALTER_COLUMN_TYPE_NOT_SUPPORTED.buildMessage()); // DynamoDB不支持修改列类型
  }

  @Override // 重写接口方法
  public void renameTable(String namespace, String oldTableName, String newTableName) // 重命名表
      throws ExecutionException {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.DYNAMO_RENAME_TABLE_NOT_SUPPORTED.buildMessage()); // DynamoDB不支持重命名表
  }

  @Override // 重写接口方法
  public void importTable(
      String namespace, // 命名空间
      String table, // 表名
      Map<String, String> options, // 配置选项
      Map<String, DataType> overrideColumnsType) // 覆盖列类型映射
      {
    throw new UnsupportedOperationException(CoreError.DYNAMO_IMPORT_NOT_SUPPORTED.buildMessage()); // DynamoDB不支持导入表
  }

  @Override // 重写接口方法
  public Set<String> getNamespaceNames() throws ExecutionException { // 获取命名空间名称集合
    try { // 开始异常处理
      Set<String> namespaceNames = new HashSet<>(); // 创建命名空间名称集合
      Map<String, AttributeValue> lastEvaluatedKey = null; // 最后评估的键
      do { // 开始分页循环
        ScanResponse scanResponse = // 扫描响应
            client.scan( // 扫描
                ScanRequest.builder()
                    .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, NAMESPACES_TABLE)) // 设置表名
                    .exclusiveStartKey(lastEvaluatedKey) // 设置起始键
                    .build());
        lastEvaluatedKey = scanResponse.lastEvaluatedKey(); // 获取最后评估的键

        for (Map<String, AttributeValue> namespace : scanResponse.items()) { // 遍历扫描结果
          String prefixedNamespaceName = namespace.get(NAMESPACES_ATTR_NAME).s(); // 获取带前缀的命名空间名称
          String nonPrefixedNamespaceName = // 获取非前缀命名空间名称
              prefixedNamespaceName.substring(namespacePrefix.length());
          namespaceNames.add(nonPrefixedNamespaceName); // 添加到集合
        }
      } while (!lastEvaluatedKey.isEmpty()); // 继续直到没有更多键

      return namespaceNames; // 返回命名空间名称集合
    } catch (ResourceNotFoundException e) { // 捕获资源未找到异常
      return Collections.emptySet(); // 返回空集合
    } catch (Exception e) { // 捕获其他异常
      throw new ExecutionException("Retrieving the existing namespace names failed", e); // 检索命名空间名称失败
    }
  }

  @Override // 重写接口方法
  public void upgrade(Map<String, String> options) throws ExecutionException { // 升级ScalarDB环境
    if (!metadataTableExists()) { // 如果元数据表不存在
      return; // 直接返回
    }
    boolean noBackup = Boolean.parseBoolean(options.getOrDefault(NO_BACKUP, DEFAULT_NO_BACKUP)); // 解析是否禁用备份选项
    createNamespacesTableIfNotExists(noBackup); // 如果命名空间表不存在则创建
    try { // 开始异常处理
      for (Namespace namespace : getNamespacesOfExistingTables()) { // 遍历现有表的命名空间
        upsertIntoNamespacesTable(namespace); // 将命名空间信息插入或更新到命名空间表
      }
    } catch (ExecutionException e) { // 捕获执行异常
      throw new ExecutionException("Upgrading the ScalarDB environment failed", e); // 升级ScalarDB环境失败
    }
  }

  private Set<Namespace> getNamespacesOfExistingTables() throws ExecutionException { // 获取现有表的命名空间集合
    Set<Namespace> namespaceNames = new HashSet<>(); // 创建命名空间名称集合
    Map<String, AttributeValue> lastEvaluatedKey = null; // 最后评估的键
    do { // 开始分页循环
      ScanResponse scanResponse; // 扫描响应
      try { // 开始异常处理
        scanResponse = // 扫描元数据表
            client.scan(
                ScanRequest.builder()
                    .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, METADATA_TABLE)) // 设置表名
                    .exclusiveStartKey(lastEvaluatedKey) // 设置起始键
                    .build());
      } catch (RuntimeException e) { // 捕获运行时异常
        throw new ExecutionException( // 抛出执行异常
            "Failed to retrieve the namespaces names of existing tables", e); // 检索现有表的命名空间名称失败
      }
      lastEvaluatedKey = scanResponse.lastEvaluatedKey(); // 获取最后评估的键

      for (Map<String, AttributeValue> tableMetadata : scanResponse.items()) { // 遍历扫描结果
        String fullTableName = tableMetadata.get(METADATA_ATTR_TABLE).s(); // 获取完整表名
        String namespaceName = fullTableName.substring(0, fullTableName.indexOf('.')); // 提取命名空间名称
        namespaceNames.add(Namespace.of(namespaceName)); // 添加到集合
      }
    } while (!lastEvaluatedKey.isEmpty()); // 继续直到没有更多键

    return namespaceNames; // 返回命名空间名称集合
  }

  private void createNamespacesTableIfNotExists(boolean noBackup) throws ExecutionException { // 如果命名空间表不存在则创建
    if (!namespacesTableExists()) { // 如果命名空间表不存在
      try { // 开始异常处理
        List<AttributeDefinition> columnsToAttributeDefinitions = new ArrayList<>(); // 创建属性定义列表
        columnsToAttributeDefinitions.add( // 添加命名空间名称属性定义
            AttributeDefinition.builder()
                .attributeName(NAMESPACES_ATTR_NAME) // 属性名：namespace_name
                .attributeType(ScalarAttributeType.S) // 属性类型：字符串
                .build());
        client.createTable( // 创建表
            CreateTableRequest.builder()
                .attributeDefinitions(columnsToAttributeDefinitions) // 设置属性定义
                .keySchema( // 设置键模式
                    KeySchemaElement.builder()
                        .attributeName(NAMESPACES_ATTR_NAME) // 属性名：namespace_name
                        .keyType(KeyType.HASH) // 键类型：HASH
                        .build())
                .provisionedThroughput( // 设置预配置吞吐量
                    ProvisionedThroughput.builder()
                        .readCapacityUnits(METADATA_TABLES_REQUEST_UNIT) // 读容量单位：1
                        .writeCapacityUnits(METADATA_TABLES_REQUEST_UNIT) // 写容量单位：1
                        .build())
                .tableName(ScalarDbUtils.getFullTableName(metadataNamespace, NAMESPACES_TABLE)) // 设置表名
                .build());
      } catch (Exception e) { // 捕获异常
        throw new ExecutionException("Creating the namespaces table failed", e); // 抛出创建命名空间表失败的异常
      }

      waitForTableCreation(Namespace.of(metadataNamespace), NAMESPACES_TABLE); // 等待表创建完成

      if (!noBackup) { // 如果启用备份
        enableContinuousBackup(Namespace.of(metadataNamespace), NAMESPACES_TABLE); // 启用连续备份
      }

      // Insert the system namespace to the namespaces table
      upsertIntoNamespacesTable(Namespace.of(metadataNamespace)); // 将系统命名空间插入到命名空间表
    }
  }

  private String getFullTableName(Namespace namespace, String table) { // 获取完整表名
    return ScalarDbUtils.getFullTableName(namespace.prefixed(), table); // 返回格式：前缀命名空间.表名
  }

  @Override // 重写接口方法
  public StorageInfo getStorageInfo(String namespace) { // 获取存储信息
    return STORAGE_INFO; // 返回DynamoDB存储信息
  }

  @Override // 重写接口方法
  public void createVirtualTable(
      String namespace, // 命名空间
      String table, // 表名
      String leftSourceNamespace, // 左源命名空间
      String leftSourceTable, // 左源表
      String rightSourceNamespace, // 右源命名空间
      String rightSourceTable, // 右源表
      VirtualTableJoinType joinType, // 连接类型
      Map<String, String> options) // 配置选项
      {
    throw new UnsupportedOperationException( // 抛出不支持操作异常
        CoreError.DYNAMO_VIRTUAL_TABLE_NOT_SUPPORTED.buildMessage()); // DynamoDB不支持虚拟表
  }

  @Override // 重写接口方法
  public Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) { // 获取虚拟表信息
    // Virtual tables are not supported.
    return Optional.empty(); // 返回空Optional
  }

  @Override // 重写接口方法
  public void close() { // 关闭资源
    client.close(); // 关闭DynamoDB客户端
    applicationAutoScalingClient.close(); // 关闭应用自动扩展客户端
  }
}