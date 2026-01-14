package com.scalar.db.storage.dynamo.request;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public class PaginatedRequestResponse { // 分页请求响应的封装类，用于存储DynamoDB分页查询的结果集和分页状态信息，支持通过lastEvaluatedKey实现分页迭代

  private final List<Map<String, AttributeValue>> items; // 当前页返回的数据项列表，每个Map表示一条记录，key为列名，value为AttributeValue类型的列值
  private final boolean hasLastEvaluatedKey; // 标识是否还有更多数据可供分页查询，true表示当前结果集后还有数据，false表示已到达最后一页
  private final Map<String, AttributeValue> lastEvaluatedKey; // 分页键，包含下一页查询的起始位置信息，用于在后续查询中继续获取剩余数据

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告EI_EXPOSE_REP2，表示允许直接暴露内部可变对象的引用，此处items和lastEvaluatedKey作为不可变字段直接返回
  public PaginatedRequestResponse( // 构造函数，初始化分页响应对象，设置数据项列表、分页状态标识和分页键
      List<Map<String, AttributeValue>> items, // 参数：当前页的数据项列表，包含查询返回的所有记录
      boolean hasLastEvaluatedKey, // 参数：分页状态标识，指示是否还有更多数据需要分页查询
      Map<String, AttributeValue> lastEvaluatedKey) { // 参数：分页键，用于下一页查询的起始位置
    this.items = items; // 将传入的数据项列表赋值给成员变量items
    this.hasLastEvaluatedKey = hasLastEvaluatedKey; // 将传入的分页状态标识赋值给成员变量hasLastEvaluatedKey
    this.lastEvaluatedKey = lastEvaluatedKey; // 将传入的分页键赋值给成员变量lastEvaluatedKey
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告EI_EXPOSE_REP，表示允许直接暴露内部可变对象的引用，此处直接返回items引用以提高性能
  public List<Map<String, AttributeValue>> items() { // 获取当前页的数据项列表，返回包含查询结果的所有记录
    return items; // 返回成员变量items，即当前页的数据项列表
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告EI_EXPOSE_REP，表示允许直接暴露内部可变对象的引用，此处直接返回lastEvaluatedKey引用以提高性能
  public Map<String, AttributeValue> lastEvaluatedKey() { // 获取分页键，用于构建下一页查询请求的起始位置
    return lastEvaluatedKey; // 返回成员变量lastEvaluatedKey，即下一页查询的起始位置信息
  }

  public boolean hasLastEvaluatedKey() { // 判断是否还有更多数据可供分页查询，用于控制分页循环的终止条件
    return hasLastEvaluatedKey; // 返回成员变量hasLastEvaluatedKey，true表示还有数据未查询完，false表示已查询完所有数据
  }
}
