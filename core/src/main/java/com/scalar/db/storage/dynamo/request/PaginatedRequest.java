package com.scalar.db.storage.dynamo.request;

import java.util.Map;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

/** This interface abstracts DynamoDB requests that are paginated */ // 此接口抽象了支持分页的DynamoDB请求，用于处理需要分页查询的场景，是scalardb与DynamoDB交互的核心抽象之一
public interface PaginatedRequest { // 分页请求接口，定义了执行DynamoDB分页查询的标准方法，支持无参数、带limit、带起始键以及同时带limit和起始键的四种执行方式
  /**
   * Execute the request
   *
   * @return the response
   */
  PaginatedRequestResponse execute(); // 执行请求，返回分页响应结果，用于基础查询场景

  /**
   * Execute the request with limit
   *
   * @param limit the maximum number of items to evaluate (not necessarily the number of matching
   *     items)
   * @return the response
   */
  PaginatedRequestResponse execute(int limit); // 执行带限制的请求，limit指定要评估的最大项数而非匹配项数，用于控制查询范围和性能优化

  /**
   * Execute the request that will be evaluated starting from the given start key
   *
   * @param exclusiveStartKey the primary key of the first item that this operation will evaluate.
   * @return the response
   */
  PaginatedRequestResponse execute(Map<String, AttributeValue> exclusiveStartKey); // 从指定起始键开始执行请求，exclusiveStartKey是第一个评估项的主键，用于实现分页查询的翻页功能

  /**
   * Execute the request that will be evaluated starting from the given start key with limit
   *
   * @param exclusiveStartKey the primary key of the first item that this operation will evaluate.
   * @param limit the maximum number of items to evaluate (not necessarily the number of matching
   *     items)
   * @return the response
   */
  PaginatedRequestResponse execute(Map<String, AttributeValue> exclusiveStartKey, int limit); // 从指定起始键开始并带限制执行请求，结合了分页和性能控制，exclusiveStartKey指定起始位置，limit控制评估项数上限
}
