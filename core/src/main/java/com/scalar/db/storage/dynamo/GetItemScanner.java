package com.scalar.db.storage.dynamo;

import com.scalar.db.api.Result;
import com.scalar.db.common.AbstractScanner;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.NotThreadSafe;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;

@NotThreadSafe
public final class GetItemScanner extends AbstractScanner { // 用于扫描 DynamoDB GetItem 操作结果的扫描器，继承自 AbstractScanner 抽象类，用于封装单个 GetItem 操作的返回结果，提供统一的 Result 遍历接口，标记为非线程安全，确保单线程使用
  private final Map<String, AttributeValue> item; // 存储从 DynamoDB GetItem 操作返回的单个数据项，键为列名，值为 DynamoDB 的 AttributeValue 对象，final 保证不可变性，生命周期与扫描器相同
  private final ResultInterpreter resultInterpreter; // 用于将 DynamoDB 的 AttributeValue 对象转换为 ScalarDB 统一的 Result 对象的解释器，负责处理数据类型映射和结果封装，final 保证不可变性

  private boolean hasNext; // 标记是否还有下一个结果可用，用于控制扫描器的迭代状态，初始值为 true 表示有数据，调用 one() 或 all() 后变为 false

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制 FindBugs 警告，允许将内部 Map 对象暴露给外部，因为 ResultInterpreter 需要访问原始数据，且 Map 是 final 不可变的
  public GetItemScanner( // 构造函数，通过 DynamoDB 客户端和 GetItem 请求初始化扫描器，立即执行 GetItem 操作并缓存结果，避免延迟加载带来的网络开销
      DynamoDbClient client, GetItemRequest request, ResultInterpreter resultInterpreter) { // 参数：client 为 DynamoDB 客户端，request 为 GetItem 请求对象，resultInterpreter 为结果解释器用于转换数据
    GetItemResponse response = client.getItem(request); // 同步调用 DynamoDB 的 GetItem API，根据主键获取单个数据项，这是构造函数中的阻塞操作
    if (response.hasItem()) { // 检查响应中是否包含数据项，DynamoDB GetItem 操作可能返回空结果（当主键不存在时）
      item = response.item(); // 从响应中提取数据项的属性映射，Map 的键为列名，值为 AttributeValue 对象，存储到成员变量中供后续使用
      hasNext = true; // 设置 hasNext 标记为 true，表示扫描器有数据可读，可以调用 one() 或 all() 方法获取结果
    } else { // 当响应中没有数据项时执行此分支，表示查询的主键在 DynamoDB 中不存在
      item = null; // 将 item 设置为 null，表示没有数据项，避免空指针异常，后续 one() 和 all() 方法会检查此状态
      hasNext = false; // 设置 hasNext 标记为 false，表示扫描器没有数据可读，后续调用 one() 或 all() 将返回空结果
    }
    this.resultInterpreter = resultInterpreter; // 将传入的结果解释器保存到成员变量中，用于后续将 DynamoDB 原始数据转换为 ScalarDB Result 对象
  }

  @Override
  @Nonnull
  public Optional<Result> one() { // 获取下一个结果，返回 Optional 包装的 Result 对象，如果已无数据则返回 Optional.empty()，方法实现为一次性消费，调用后 hasNext 变为 false
    if (!hasNext) { // 检查是否还有下一个结果，如果 hasNext 为 false 表示数据已被消费或原本就没有数据
      return Optional.empty(); // 返回空的 Optional 对象，表示没有更多结果，符合 Optional 的空值安全语义
    }

    Result result = resultInterpreter.interpret(item); // 使用结果解释器将 DynamoDB 的 AttributeValue Map 转换为 ScalarDB 的 Result 对象，处理数据类型映射和列值封装
    hasNext = false; // 将 hasNext 标记设置为 false，表示结果已被消费，后续调用将返回空结果，确保一次性语义
    return Optional.of(result); // 将转换后的 Result 对象包装为 Optional 返回，保证空值安全，符合 Java 8+ 的函数式编程风格
  }

  @Override
  @Nonnull
  public List<Result> all() { // 获取所有结果，返回包含所有结果的 List，对于 GetItem 操作最多返回一个结果，实现为一次性消费，调用后 hasNext 变为 false
    if (!hasNext) { // 检查是否还有结果，如果 hasNext 为 false 表示数据已被消费或原本就没有数据
      return Collections.emptyList(); // 返回不可变的空列表，使用 Collections.emptyList() 避免创建新对象，提高性能
    }
    Result result = resultInterpreter.interpret(item); // 使用结果解释器将 DynamoDB 的 AttributeValue Map 转换为 ScalarDB 的 Result 对象，处理数据类型映射和列值封装
    hasNext = false; // 将 hasNext 标记设置为 false，表示结果已被消费，确保一次性语义，防止重复读取
    return Collections.singletonList(result); // 返回包含单个结果的不可变列表，使用 Collections.singletonList 避免创建新 ArrayList，提高性能
  }

  @Override
  public void close() {} // 关闭扫描器，释放资源，GetItemScanner 没有需要释放的资源（如数据库连接或文件句柄），因此实现为空方法
}
