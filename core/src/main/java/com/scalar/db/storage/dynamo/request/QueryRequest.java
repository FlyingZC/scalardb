package com.scalar.db.storage.dynamo.request;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

public class QueryRequest implements PaginatedRequest { // DynamoDB查询请求封装类，实现了分页请求接口，负责封装和执行DynamoDB的Query操作

  private final software.amazon.awssdk.services.dynamodb.model.QueryRequest dynamoRequest; // 封装AWS SDK原生的QueryRequest对象，包含查询的所有配置参数（如表名、键条件、过滤条件等）
  private final DynamoDbClient client; // DynamoDB客户端，用于实际执行查询操作，通过构造函数注入

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许直接返回可变引用，因为AWS SDK的QueryRequest是不可变对象
  public QueryRequest( // 构造函数，创建QueryRequest实例，初始化DynamoDB客户端和查询请求参数
      DynamoDbClient client, // DynamoDB客户端参数，用于执行查询操作
      software.amazon.awssdk.services.dynamodb.model.QueryRequest dynamoRequest) { // AWS SDK原生的QueryRequest对象，包含查询的所有配置
    this.client = client; // 将传入的DynamoDB客户端赋值给成员变量
    this.dynamoRequest = dynamoRequest; // 将传入的QueryRequest对象赋值给成员变量
  }

  @Override // 重写PaginatedRequest接口的execute方法，执行不带任何限制条件的查询
  public PaginatedRequestResponse execute() { // 执行查询操作，返回包含查询结果和分页信息的响应对象
    QueryResponse response = client.query(dynamoRequest); // 调用DynamoDB客户端的query方法执行查询，获取响应结果

    return new PaginatedRequestResponse( // 创建并返回分页请求响应对象，封装查询结果和分页信息
        response.items(), response.hasLastEvaluatedKey(), response.lastEvaluatedKey()); // 传入查询结果项、是否有下一页的标志、下一页的起始键
  }

  @Override // 重写PaginatedRequest接口的execute方法，执行带结果数量限制的查询
  public PaginatedRequestResponse execute(int limit) { // 执行查询操作，限制返回结果的最大数量
    QueryRequest request = // 创建新的QueryRequest实例，使用Builder模式设置limit参数
        new QueryRequest(this.client, this.dynamoRequest.toBuilder().limit(limit).build()); // 通过toBuilder复制原请求，设置limit限制，构建新的QueryRequest
    return request.execute(); // 调用新创建的QueryRequest的execute方法执行查询
  }

  @Override // 重写PaginatedRequest接口的execute方法，执行从指定起始键开始的分页查询
  public PaginatedRequestResponse execute(Map<String, AttributeValue> exclusiveStartKey) { // 执行查询操作，从指定的起始键开始获取下一页数据
    QueryRequest request = // 创建新的QueryRequest实例，使用Builder模式设置exclusiveStartKey参数
        new QueryRequest( // 构造新的QueryRequest对象
            this.client, // 使用相同的DynamoDB客户端
            this.dynamoRequest.toBuilder().exclusiveStartKey(exclusiveStartKey).build()); // 通过toBuilder复制原请求，设置exclusiveStartKey起始键，构建新的QueryRequest
    return request.execute(); // 调用新创建的QueryRequest的execute方法执行查询
  }

  @Override // 重写PaginatedRequest接口的execute方法，执行从指定起始键开始且带结果数量限制的分页查询
  public PaginatedRequestResponse execute( // 执行查询操作，同时指定起始键和结果数量限制
      Map<String, AttributeValue> exclusiveStartKey, int limit) { // 参数：exclusiveStartKey表示分页查询的起始键，limit表示返回结果的最大数量
    QueryRequest request = // 创建新的QueryRequest实例，使用Builder模式同时设置exclusiveStartKey和limit参数
        new QueryRequest( // 构造新的QueryRequest对象
            this.client, // 使用相同的DynamoDB客户端
            this.dynamoRequest // 通过toBuilder复制原请求
                .toBuilder() // 获取Builder对象
                .exclusiveStartKey(exclusiveStartKey) // 设置分页查询的起始键
                .limit(limit) // 设置返回结果的最大数量
                .build()); // 构建新的QueryRequest对象
    return request.execute(); // 调用新创建的QueryRequest的execute方法执行查询
  }
}
