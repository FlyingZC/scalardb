package com.scalar.db.storage.dynamo;

import com.scalar.db.api.Result;
import com.scalar.db.common.AbstractScanner;
import com.scalar.db.storage.dynamo.request.PaginatedRequest;
import com.scalar.db.storage.dynamo.request.PaginatedRequestResponse;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

@NotThreadSafe
public class QueryScanner extends AbstractScanner { // DynamoDB分页查询扫描器，负责处理分页查询结果的迭代，非线程安全，继承自抽象扫描器基类

  private final PaginatedRequest request; // 分页请求对象，封装了DynamoDB的查询请求逻辑，用于执行分页查询
  private final ResultInterpreter resultInterpreter; // 结果解释器，负责将DynamoDB的原始属性映射转换为ScalarDB统一的Result对象

  private Iterator<Map<String, AttributeValue>> itemsIterator; // 当前页面数据项的迭代器，用于逐个访问查询结果中的条目
  private final int fetchSize; // 每次从DynamoDB获取数据的批次大小，控制每次请求返回的最大记录数
  @Nullable private Integer remainingLimit; // 剩余的查询限制数量，用于实现limit功能，null表示无限制
  @Nullable private Map<String, AttributeValue> lastEvaluatedKey; // 最后一个评估的主键，用于分页查询时获取下一页数据，null表示没有更多数据

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public QueryScanner( // 构造函数，初始化分页扫描器，设置请求参数、获取大小、限制条件和结果解释器
      PaginatedRequest request, int fetchSize, int limit, ResultInterpreter resultInterpreter) {
    this.request = request; // 保存分页请求对象引用
    this.fetchSize = fetchSize; // 保存每次获取数据的批次大小

    if (limit > 0) { // 如果设置了有效的limit限制
      remainingLimit = limit; // 初始化剩余限制数量为指定的limit值
      handleResponse(request.execute(Math.min(fetchSize, limit))); // 执行首次查询，获取大小取fetchSize和limit的较小值，并处理响应
    } else { // 如果没有设置limit限制或limit无效
      remainingLimit = null; // 将剩余限制设置为null，表示无限制
      handleResponse(request.execute(fetchSize)); // 执行首次查询，获取fetchSize数量的数据，并处理响应
    }

    this.resultInterpreter = resultInterpreter; // 保存结果解释器引用，用于后续将DynamoDB结果转换为ScalarDB Result对象
  }

  @Override
  @Nonnull
  public Optional<Result> one() { // 获取下一个查询结果，如果存在则返回包含Result的Optional，否则返回空Optional
    if (!hasNext()) { // 检查是否还有下一个结果
      return Optional.empty(); // 如果没有更多结果，返回空Optional
    }

    return Optional.of(resultInterpreter.interpret(itemsIterator.next())); // 使用结果解释器将下一个DynamoDB条目转换为Result对象，并包装在Optional中返回
  }

  private boolean hasNext() { // 检查是否还有下一个结果，内部方法用于判断是否可以继续迭代
    if (itemsIterator.hasNext()) { // 检查当前页面的迭代器是否还有下一个元素
      return true; // 如果当前页面还有数据，返回true
    }
    if (lastEvaluatedKey == null) { // 检查是否有最后一页的评估键
      return false; // 如果没有评估键，说明已经查询完所有数据，返回false
    }

    int nextFetchSize = remainingLimit != null ? Math.min(fetchSize, remainingLimit) : fetchSize; // 计算下一次获取的大小，如果有剩余限制则取fetchSize和remainingLimit的较小值，否则取fetchSize
    handleResponse(request.execute(lastEvaluatedKey, nextFetchSize)); // 使用最后一页的评估键执行下一次分页查询，获取nextFetchSize数量的数据，并处理响应
    return itemsIterator.hasNext(); // 检查新获取的数据页面是否还有元素，返回是否有下一个结果
  }

  private void handleResponse(PaginatedRequestResponse response) { // 处理分页查询响应，更新内部状态以支持迭代
    List<Map<String, AttributeValue>> items = response.items(); // 从响应中获取数据项列表，每个Map代表一条记录的属性映射
    if (remainingLimit != null) { // 如果设置了剩余限制
      remainingLimit -= items.size(); // 减去本次获取的数据项数量，更新剩余限制
    }
    itemsIterator = items.iterator(); // 将数据项列表转换为迭代器，用于逐个访问结果

    boolean shouldContinue = // 判断是否应该继续分页查询
        (remainingLimit == null || remainingLimit > 0) && response.hasLastEvaluatedKey(); // 条件：无限制或还有剩余限制，并且响应中包含最后一页的评估键
    lastEvaluatedKey = shouldContinue ? response.lastEvaluatedKey() : null; // 如果应该继续，保存最后一页的评估键用于下次查询，否则设置为null
  }

  @Override
  @Nonnull
  public List<Result> all() { // 获取所有查询结果，返回包含所有Result对象的列表
    List<Result> results = new ArrayList<>(); // 创建结果列表，用于存储所有查询结果
    Optional<Result> next; // 声明变量用于存储下一个结果
    while ((next = one()).isPresent()) { // 循环调用one()方法获取下一个结果，直到没有更多结果
      results.add(next.get()); // 将获取的Result对象添加到结果列表中
    }
    return results; // 返回包含所有查询结果的列表
  }

  @Override
  public void close() {} // 关闭扫描器，释放资源，当前实现为空，无需特殊清理操作
}
