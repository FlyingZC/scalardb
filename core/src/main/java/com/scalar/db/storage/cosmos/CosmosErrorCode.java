package com.scalar.db.storage.cosmos;

/**
 * Error code of {@code CosmosException}. Refer to ErrorCodes in
 * https://azure.github.io/azure-cosmosdb-js-server/Collection.html // CosmosException的错误代码，参考Azure Cosmos DB服务端文档中的错误码定义
 */
enum CosmosErrorCode { // 定义Cosmos DB存储引擎的错误代码枚举，用于封装和映射Azure Cosmos DB返回的各种HTTP状态码
  BAD_REQUEST(400), // 400错误：请求格式错误或包含无效参数，表示客户端发送的请求有问题
  FORBIDDEN(403), // 403错误：禁止访问，表示请求被拒绝，通常由于权限不足或配额限制
  NOT_FOUND(404), // 404错误：资源未找到，表示请求的资源（如数据库、集合、文档）不存在
  CONFLICT(409), // 409错误：冲突，表示请求与服务器上的资源状态冲突，常见于唯一键约束违反或并发修改冲突
  PRECONDITION_FAILED(412), // 412错误：前置条件失败，表示请求中指定的预条件（如ETag匹配）未满足，通常用于乐观并发控制
  REQUEST_ENTITY_TOO_LARGE(413), // 413错误：请求实体过大，表示请求的数据大小超过了Cosmos DB的限制
  RETRY_WITH(449), // 449错误：需要重试，表示服务器暂时无法处理请求，客户端应该在指定时间后重试
  INTERNAL_SERVER_ERROR(500); // 500错误：服务器内部错误，表示Cosmos DB服务端发生了意外错误

  private final int code; // 存储HTTP状态码的整数值，用于与Cosmos DB返回的实际错误码进行匹配

  CosmosErrorCode(int code) { // 枚举构造函数，初始化每个枚举常量对应的HTTP状态码
    this.code = code; // 将传入的HTTP状态码赋值给成员变量code
  }

  public int get() { // 获取当前枚举常量对应的HTTP状态码数值
    return this.code; // 返回存储的HTTP状态码
  }
}