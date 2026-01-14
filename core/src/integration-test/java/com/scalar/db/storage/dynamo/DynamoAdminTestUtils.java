package com.scalar.db.storage.dynamo;

import static com.scalar.db.util.ScalarDbUtils.getFullTableName;

import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.util.AdminTestUtils;
import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.DeleteTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

public class DynamoAdminTestUtils extends AdminTestUtils { // DynamoDB管理工具测试类，继承自AdminTestUtils，为DynamoDB存储提供测试环境管理功能，包括表的创建、删除、清空等操作

  private final DynamoDbClient client; // DynamoDB客户端实例，用于执行所有DynamoDB操作
  private final String metadataNamespace; // 元数据表的命名空间，用于存储表结构等元数据信息，包含命名空间前缀
  private final String namespacePrefix; // 命名空间前缀，用于在DynamoDB中实现多租户隔离，所有表名都会加上此前缀

  public DynamoAdminTestUtils(Properties properties) { // 构造函数，接收配置属性初始化DynamoDB客户端和配置参数
    super(properties); // 调用父类AdminTestUtils的构造函数，初始化基础配置
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(properties)); // 根据属性创建DynamoDB配置对象，解析DynamoDB特定的配置项
    StaticCredentialsProvider credentialsProvider = // 创建静态凭证提供者，用于AWS身份验证
        StaticCredentialsProvider.create(
            AwsBasicCredentials.create(config.getAccessKeyId(), config.getSecretAccessKey())); // 从配置中获取访问密钥ID和秘密访问密钥，创建AWS基本凭证

    DynamoDbClientBuilder builder = DynamoDbClient.builder(); // 创建DynamoDB客户端构建器
    config.getEndpointOverride().ifPresent(e -> builder.endpointOverride(URI.create(e))); // 如果配置中指定了端点覆盖（如本地DynamoDB），则设置自定义端点URL
    client = // 构建并初始化DynamoDB客户端实例
        builder
            .credentialsProvider(credentialsProvider) // 设置凭证提供者
            .region(Region.of(config.getRegion())) // 设置AWS区域
            .build(); // 完成客户端构建
    metadataNamespace = config.getNamespacePrefix().orElse("") + config.getMetadataNamespace(); // 构建元数据命名空间，将命名空间前缀与元数据命名空间拼接
    namespacePrefix = config.getNamespacePrefix().orElse(""); // 获取命名空间前缀，如果没有配置则为空字符串
  }

  @Override
  public void dropNamespacesTable() { // 删除命名空间表，用于清理测试环境中的命名空间元数据
    client.deleteTable( // 调用DynamoDB客户端删除表
        DeleteTableRequest.builder() // 创建删除表请求构建器
            .tableName(getFullTableName(metadataNamespace, DynamoAdmin.NAMESPACES_TABLE)) // 设置要删除的表名，使用元数据命名空间和命名空间表名
            .build()); // 构建删除表请求
    if (!waitForTableDeletion(metadataNamespace, DynamoAdmin.NAMESPACES_TABLE)) { // 等待表删除完成，如果超时则抛出异常
      throw new RuntimeException("Deleting the namespaces table timed out"); // 抛出运行时异常，提示删除命名空间表超时
    }
  }

  @Override
  public void dropMetadataTable() { // 删除元数据表，用于清理测试环境中的表结构元数据
    client.deleteTable( // 调用DynamoDB客户端删除表
        DeleteTableRequest.builder() // 创建删除表请求构建器
            .tableName(getFullTableName(metadataNamespace, DynamoAdmin.METADATA_TABLE)) // 设置要删除的表名，使用元数据命名空间和元数据表名
            .build()); // 构建删除表请求
    if (!waitForTableDeletion(metadataNamespace, DynamoAdmin.METADATA_TABLE)) { // 等待表删除完成，如果超时则抛出异常
      throw new RuntimeException("Deleting the metadata table timed out"); // 抛出运行时异常，提示删除元数据表超时
    }
  }

  private boolean waitForTableDeletion(String namespace, String table) { // 等待表删除完成的私有方法，轮询检查表是否已被删除
    Duration timeout = Duration.ofSeconds(15); // 设置超时时间为15秒
    long startTime = System.currentTimeMillis(); // 记录开始时间，用于计算已等待时长

    while ((System.currentTimeMillis() - startTime) < timeout.toMillis()) { // 循环检查，直到超时为止
      if (!tableExists(namespace, table)) { // 检查表是否已不存在
        return true; // 表已删除，返回成功
      }
      Uninterruptibles.sleepUninterruptibly(3, TimeUnit.SECONDS); // 表仍存在，休眠3秒后继续检查
    }
    return false; // 超时仍未删除，返回失败
  }

  @Override
  public boolean tableExists(String nonPrefixedNamespace, String table) { // 检查指定的表是否存在，接收不带前缀的命名空间和表名
    try {
      client.describeTable( // 尝试描述表，如果表存在则成功
          DescribeTableRequest.builder() // 创建描述表请求构建器
              .tableName( // 设置要描述的表名
                  getFullTableName( // 获取完整的表名，包含命名空间前缀
                      Namespace.of(namespacePrefix, nonPrefixedNamespace).prefixed(), table)) // 构建带前缀的命名空间并获取表名
              .build()); // 构建描述表请求
      return true; // 描述表成功，说明表存在
    } catch (ResourceNotFoundException e) { // 捕获资源未找到异常
      return false; // 表不存在，返回false
    }
  }

  @Override
  public void truncateNamespacesTable() { // 清空命名空间表中的所有数据，但保留表结构
    Map<String, AttributeValue> lastKeyEvaluated = null; // 初始化最后评估的键为null，用于分页扫描
    do {
      ScanResponse scanResponse = // 执行扫描操作获取表中的数据
          client.scan(
              ScanRequest.builder() // 创建扫描请求构建器
                  .tableName(getFullTableName(metadataNamespace, DynamoAdmin.NAMESPACES_TABLE)) // 设置要扫描的表名
                  .exclusiveStartKey(lastKeyEvaluated) // 设置从哪个键开始扫描，用于分页
                  .build()); // 构建扫描请求

      for (Map<String, AttributeValue> item : scanResponse.items()) { // 遍历扫描到的每一项数据
        Map<String, AttributeValue> keyToDelete = new HashMap<>(); // 创建要删除的键映射
        keyToDelete.put("namespace_name", item.get("namespace_name")); // 添加namespace_name作为删除键

        client.deleteItem( // 删除该项数据
            DeleteItemRequest.builder() // 创建删除项请求构建器
                .tableName(getFullTableName(metadataNamespace, DynamoAdmin.NAMESPACES_TABLE)) // 设置表名
                .key(keyToDelete) // 设置要删除的键
                .build()); // 构建删除项请求
      }
      lastKeyEvaluated = scanResponse.lastEvaluatedKey(); // 获取最后评估的键，用于下一次分页扫描
    } while (!lastKeyEvaluated.isEmpty()); // 当还有更多数据时继续循环
  }

  @Override
  public void truncateMetadataTable() { // 清空元数据表中的所有数据，但保留表结构
    Map<String, AttributeValue> lastKeyEvaluated = null; // 初始化最后评估的键为null，用于分页扫描
    do {
      ScanResponse scanResponse = // 执行扫描操作获取表中的数据
          client.scan(
              ScanRequest.builder() // 创建扫描请求构建器
                  .tableName(getFullTableName(metadataNamespace, DynamoAdmin.METADATA_TABLE)) // 设置要扫描的表名
                  .exclusiveStartKey(lastKeyEvaluated) // 设置从哪个键开始扫描，用于分页
                  .build()); // 构建扫描请求

      for (Map<String, AttributeValue> item : scanResponse.items()) { // 遍历扫描到的每一项数据
        Map<String, AttributeValue> keyToDelete = new HashMap<>(); // 创建要删除的键映射
        keyToDelete.put("table", item.get("table")); // 添加table作为删除键

        client.deleteItem( // 删除该项数据
            DeleteItemRequest.builder() // 创建删除项请求构建器
                .tableName(getFullTableName(metadataNamespace, DynamoAdmin.METADATA_TABLE)) // 设置表名
                .key(keyToDelete) // 设置要删除的键
                .build()); // 构建删除项请求
      }
      lastKeyEvaluated = scanResponse.lastEvaluatedKey(); // 获取最后评估的键，用于下一次分页扫描
    } while (!lastKeyEvaluated.isEmpty()); // 当还有更多数据时继续循环
  }

  @Override
  public void corruptMetadata(String namespace, String table) { // 损坏指定表的元数据，用于测试错误恢复机制
    Map<String, AttributeValue> itemValues = new HashMap<>(); // 创建要插入的项值映射
    itemValues.put( // 添加table属性
        "table",
        AttributeValue.builder()
            .s(getFullTableName(Namespace.of(namespacePrefix, namespace).prefixed(), table)) // 设置表名为完整的表名
            .build());
    itemValues.put( // 添加partitionKey属性，设置为损坏的值
        "partitionKey",
        AttributeValue.builder()
            .l(ImmutableList.of(AttributeValue.builder().s("corrupted").build())) // 创建包含"corrupted"字符串的列表
            .build());

    client.putItem( // 插入损坏的元数据项
        PutItemRequest.builder() // 创建插入项请求构建器
            .tableName(getFullTableName(metadataNamespace, DynamoAdmin.METADATA_TABLE)) // 设置元数据表名
            .item(itemValues) // 设置要插入的项值
            .build()); // 构建插入项请求
  }

  @Override
  public void deleteMetadata(String namespace, String table) { // 删除指定表的元数据
    String fullTableName = // 获取完整的表名
        getFullTableName(Namespace.of(namespacePrefix, namespace).prefixed(), table);
    Map<String, AttributeValue> keyToDelete = new HashMap<>(); // 创建要删除的键映射
    keyToDelete.put("table", AttributeValue.builder().s(fullTableName).build()); // 添加table作为删除键，值为完整表名

    client.deleteItem( // 删除元数据项
        DeleteItemRequest.builder() // 创建删除项请求构建器
            .tableName(getFullTableName(metadataNamespace, DynamoAdmin.METADATA_TABLE)) // 设置元数据表名
            .key(keyToDelete) // 设置要删除的键
            .build()); // 构建删除项请求
  }

  @Override
  public void dropTable(String nonPrefixedNamespace, String table) { // 删除指定的表，接收不带前缀的命名空间和表名
    String namespace = Namespace.of(namespacePrefix, nonPrefixedNamespace).prefixed(); // 构建带前缀的命名空间
    client.deleteTable( // 调用DynamoDB客户端删除表
        DeleteTableRequest.builder().tableName(getFullTableName(namespace, table)).build()); // 创建并执行删除表请求
    if (!waitForTableDeletion(namespace, table)) { // 等待表删除完成，如果超时则抛出异常
      throw new RuntimeException( // 抛出运行时异常
          String.format("Deleting the %s table timed out", getFullTableName(namespace, table))); // 格式化错误消息，包含表名
    }
  }

  @Override
  public void dropNamespace(String namespace) throws Exception { // 删除命名空间，DynamoDB不支持命名空间概念，因此为空实现
    // Do nothing
    // Dynamo has no concept of namespace
  }

  @Override
  public boolean namespaceExists(String namespace) throws Exception { // 检查命名空间是否存在，DynamoDB不支持命名空间概念，因此始终返回true
    // Dynamo has no concept of namespace
    return true;
  }

  @Override
  public void close() { // 关闭DynamoDB客户端，释放资源
    client.close(); // 调用DynamoDB客户端的close方法关闭连接
  }
}
