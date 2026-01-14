package com.scalar.db.storage.dynamo.request;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

public class ScanRequest implements PaginatedRequest { // 实现分页请求接口的DynamoDB扫描请求封装类，用于执行DynamoDB的Scan操作并支持分页获取结果

  private final software.amazon.awssdk.services.dynamodb.model.ScanRequest dynamoRequest; // AWS SDK DynamoDB的原生扫描请求对象，包含扫描操作的所有配置参数（如表名、过滤条件、投影表达式等）
  private final DynamoDbClient client; // DynamoDB客户端实例，用于实际执行扫描操作，该客户端封装了与AWS DynamoDB服务的网络连接和通信逻辑

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露内部表示的警告，因为这里需要直接返回和操作DynamoDB的原生请求对象
  public ScanRequest( // 构造函数，创建一个新的扫描请求实例，初始化DynamoDB客户端和扫描请求对象
      DynamoDbClient client, // DynamoDB客户端参数，用于执行实际的扫描操作
      software.amazon.awssdk.services.dynamodb.model.ScanRequest dynamoRequest) { // DynamoDB原生扫描请求对象参数，包含扫描的所有配置信息
    this.client = client; // 将传入的DynamoDB客户端实例赋值给成员变量，用于后续执行扫描操作
    this.dynamoRequest = dynamoRequest; // 将传入的DynamoDB扫描请求对象赋值给成员变量，保存扫描配置
  }

  @Override
  public PaginatedRequestResponse execute() { // 执行扫描操作的方法，返回分页响应结果，包含扫描到的项目列表和分页状态信息
    ScanResponse response = client.scan(dynamoRequest); // 调用DynamoDB客户端的scan方法执行扫描操作，获取原始响应结果

    return new PaginatedRequestResponse( // 构造并返回分页请求响应对象，封装扫描结果和分页信息
        response.items(), response.hasLastEvaluatedKey(), response.lastEvaluatedKey()); // 从响应中提取扫描到的项目列表、是否存在最后一页评估键的标志、以及最后一页的评估键（用于分页）
  }

  @Override
  public PaginatedRequestResponse execute(int limit) { // 执行带限制条数的扫描操作，用于控制返回结果的数量
    ScanRequest request = // 创建新的扫描请求实例，应用限制条数参数
        new ScanRequest(this.client, this.dynamoRequest.toBuilder().limit(limit).build()); // 使用构建器模式在原请求基础上设置limit参数，限制返回的项目数量
    return request.execute(); // 执行新创建的扫描请求并返回结果
  }

  @Override
  public PaginatedRequestResponse execute(Map<String, AttributeValue> exclusiveStartKey) { // 执行从指定起始键开始的扫描操作，用于分页查询
    ScanRequest request = // 创建新的扫描请求实例，应用起始键参数
        new ScanRequest( // 构造新的扫描请求对象
            this.client, // 复用当前的DynamoDB客户端实例
            this.dynamoRequest.toBuilder().exclusiveStartKey(exclusiveStartKey).build()); // 使用构建器模式在原请求基础上设置exclusiveStartKey参数，指定扫描的起始位置
    return request.execute(); // 执行新创建的扫描请求并返回结果
  }

  @Override
  public PaginatedRequestResponse execute( // 执行带起始键和限制条数的扫描操作，结合两个参数实现精确的分页控制
      Map<String, AttributeValue> exclusiveStartKey, int limit) { // 参数：exclusiveStartKey指定扫描的起始位置，limit限制返回的项目数量
    ScanRequest request = // 创建新的扫描请求实例，同时应用起始键和限制条数参数
        new ScanRequest( // 构造新的扫描请求对象
            this.client, // 复用当前的DynamoDB客户端实例
            this.dynamoRequest // 获取原请求的构建器
                .toBuilder() // 转换为构建器模式，支持链式调用设置多个参数
                .exclusiveStartKey(exclusiveStartKey) // 设置扫描的起始键，用于分页查询
                .limit(limit) // 设置返回项目的最大数量限制
                .build()); // 构建新的DynamoDB扫描请求对象
    return request.execute(); // 执行新创建的扫描请求并返回结果
  }
}
