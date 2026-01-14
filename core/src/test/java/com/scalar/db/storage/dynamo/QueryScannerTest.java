package com.scalar.db.storage.dynamo; // 定义包名，该测试类属于 DynamoDB 存储模块

import static org.assertj.core.api.Assertions.assertThat; // 导入 AssertJ 断言库的 assertThat 方法，用于验证测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入 AssertJ 断言库的 assertThatThrownBy 方法，用于验证异常抛出
import static org.mockito.Mockito.times; // 导入 Mockito 的 times 方法，用于验证方法调用次数
import static org.mockito.Mockito.verify; // 导入 Mockito 的 verify 方法，用于验证 mock 对象的方法调用
import static org.mockito.Mockito.when; // 导入 Mockito 的 when 方法，用于设置 mock 对象的行为

import com.scalar.db.api.Result; // 导入 ScalarDB 的 Result 接口，表示数据库查询结果
import com.scalar.db.storage.dynamo.request.PaginatedRequest; // 导入分页请求接口，用于执行分页查询
import com.scalar.db.storage.dynamo.request.PaginatedRequestResponse; // 导入分页请求响应类，封装查询结果和分页信息
import java.util.Arrays; // 导入 Arrays 工具类，用于创建固定大小的列表
import java.util.Collections; // 导入 Collections 工具类，用于创建空集合
import java.util.Iterator; // 导入 Iterator 接口，用于遍历查询结果
import java.util.List; // 导入 List 接口，用于存储结果列表
import java.util.Map; // 导入 Map 接口，用于存储 DynamoDB 属性映射
import java.util.NoSuchElementException; // 导入 NoSuchElementException 异常类，当迭代器没有更多元素时抛出
import java.util.Optional; // 导入 Optional 类，用于包装可能为空的结果
import org.junit.jupiter.api.BeforeEach; // 导入 JUnit 5 的 BeforeEach 注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入 JUnit 5 的 Test 注解，标记测试方法
import org.mockito.Mock; // 导入 Mockito 的 Mock 注解，用于创建 mock 对象
import org.mockito.MockitoAnnotations; // 导入 Mockito 工具类，用于初始化 mock 对象
import software.amazon.awssdk.services.dynamodb.model.AttributeValue; // 导入 DynamoDB 的 AttributeValue 类，表示属性值

public class QueryScannerTest { // QueryScanner 测试类，用于测试 DynamoDB 分页查询扫描器的各种场景

  private static final int FETCH_SIZE = 2; // 定义常量，表示每次从 DynamoDB 获取的记录数量

  @Mock PaginatedRequest request; // Mock 分页请求对象，用于模拟 DynamoDB 查询请求
  @Mock private ResultInterpreter resultInterpreter; // Mock 结果解释器，用于将 DynamoDB 属性映射转换为 Result 对象
  @Mock private PaginatedRequestResponse response; // Mock 分页响应对象，用于模拟 DynamoDB 查询响应
  @Mock private Result result; // Mock 结果对象，用于模拟 ScalarDB 查询结果

  @BeforeEach // 在每个测试方法执行前初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化 mock 对象
    MockitoAnnotations.openMocks(this).close(); // 打开并关闭 Mockito 注解处理器，初始化所有 @Mock 标注的字段
  }

  @Test // 标记为测试方法
  public void one_ShouldReturnResult() { // 测试 one() 方法在单次查询场景下返回结果的正确性
    // Arrange // 准备阶段：设置测试数据和 mock 对象行为
    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建空的 DynamoDB 属性映射，模拟查询返回的记录
    Map<String, AttributeValue> lastEvaluatedKey = Collections.emptyMap(); // 创建空的最后评估键，模拟没有更多分页数据
    when(request.execute(FETCH_SIZE)).thenReturn(response); // 设置 mock：当请求执行时返回 mock 响应
    when(response.items()).thenReturn(Arrays.asList(item, item)); // 设置 mock：响应包含两条记录
    when(response.hasLastEvaluatedKey()).thenReturn(false); // 设置 mock：响应没有最后评估键，表示没有更多数据
    when(response.lastEvaluatedKey()).thenReturn(lastEvaluatedKey); // 设置 mock：返回最后评估键
    when(resultInterpreter.interpret(item)).thenReturn(result); // 设置 mock：解释器将属性映射转换为 Result 对象

    QueryScanner queryScanner = new QueryScanner(request, FETCH_SIZE, 0, resultInterpreter); // 创建 QueryScanner 实例，传入请求、获取大小、限制（0表示无限制）和结果解释器

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actual1 = queryScanner.one(); // 第一次调用 one() 方法，获取第一个结果
    Optional<Result> actual2 = queryScanner.one(); // 第二次调用 one() 方法，获取第二个结果
    Optional<Result> actual3 = queryScanner.one(); // 第三次调用 one() 方法，应返回空结果

    // Assert // 断言阶段：验证测试结果
    assertThat(actual1).isPresent(); // 验证第一个结果存在
    assertThat(actual1.get()).isEqualTo(result); // 验证第一个结果等于预期的 result 对象
    assertThat(actual2).isPresent(); // 验证第二个结果存在
    assertThat(actual2.get()).isEqualTo(result); // 验证第二个结果等于预期的 result 对象
    assertThat(actual3).isNotPresent(); // 验证第三个结果不存在（已遍历完所有数据）

    verify(resultInterpreter, times(2)).interpret(item); // 验证解释器的 interpret 方法被调用了两次
    verify(request).execute(FETCH_SIZE); // 验证请求的 execute 方法被调用了一次，参数为 FETCH_SIZE
  }

  @Test // 标记为测试方法
  public void all_ShouldReturnResults() { // 测试 all() 方法返回所有结果的正确性
    // Arrange // 准备阶段：设置测试数据和 mock 对象行为
    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建空的 DynamoDB 属性映射，模拟查询返回的记录
    Map<String, AttributeValue> lastEvaluatedKey = Collections.emptyMap(); // 创建空的最后评估键，模拟没有更多分页数据
    when(request.execute(FETCH_SIZE)).thenReturn(response); // 设置 mock：当请求执行时返回 mock 响应
    when(response.items()).thenReturn(Arrays.asList(item, item)); // 设置 mock：响应包含两条记录
    when(response.hasLastEvaluatedKey()).thenReturn(false); // 设置 mock：响应没有最后评估键，表示没有更多数据
    when(response.lastEvaluatedKey()).thenReturn(lastEvaluatedKey); // 设置 mock：返回最后评估键
    when(resultInterpreter.interpret(item)).thenReturn(result); // 设置 mock：解释器将属性映射转换为 Result 对象
    QueryScanner queryScanner = new QueryScanner(request, FETCH_SIZE, 0, resultInterpreter); // 创建 QueryScanner 实例

    // Act // 执行阶段：调用被测试的方法
    List<Result> results1 = queryScanner.all(); // 第一次调用 all() 方法，获取所有结果
    List<Result> results2 = queryScanner.all(); // 第二次调用 all() 方法，应返回空列表

    // Assert // 断言阶段：验证测试结果
    assertThat(results1.size()).isEqualTo(2); // 验证第一次调用返回的结果列表大小为 2
    assertThat(results1.get(0)).isEqualTo(result); // 验证第一个结果等于预期的 result 对象
    assertThat(results1.get(1)).isEqualTo(result); // 验证第二个结果等于预期的 result 对象
    assertThat(results2).isEmpty(); // 验证第二次调用返回空列表（已被消费）

    verify(resultInterpreter, times(2)).interpret(item); // 验证解释器的 interpret 方法被调用了两次
    verify(request).execute(FETCH_SIZE); // 验证请求的 execute 方法被调用了一次
  }

  @Test // 标记为测试方法
  public void iterator_ShouldReturnResults() { // 测试 iterator() 方法通过迭代器返回结果的正确性
    // Arrange // 准备阶段：设置测试数据和 mock 对象行为
    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建空的 DynamoDB 属性映射，模拟查询返回的记录
    Map<String, AttributeValue> lastEvaluatedKey = Collections.emptyMap(); // 创建空的最后评估键，模拟没有更多分页数据
    when(request.execute(FETCH_SIZE)).thenReturn(response); // 设置 mock：当请求执行时返回 mock 响应
    when(response.items()).thenReturn(Arrays.asList(item, item)); // 设置 mock：响应包含两条记录
    when(response.hasLastEvaluatedKey()).thenReturn(false); // 设置 mock：响应没有最后评估键，表示没有更多数据
    when(response.lastEvaluatedKey()).thenReturn(lastEvaluatedKey); // 设置 mock：返回最后评估键
    when(resultInterpreter.interpret(item)).thenReturn(result); // 设置 mock：解释器将属性映射转换为 Result 对象

    QueryScanner queryScanner = new QueryScanner(request, FETCH_SIZE, 0, resultInterpreter); // 创建 QueryScanner 实例

    // Act // 执行阶段：调用被测试的方法
    Iterator<Result> iterator = queryScanner.iterator(); // 获取结果迭代器

    // Assert // 断言阶段：验证测试结果
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器有下一个元素
    assertThat(iterator.next()).isEqualTo(result); // 验证第一个元素等于预期的 result 对象
    assertThat(iterator.hasNext()).isTrue(); // 验证迭代器仍有下一个元素
    assertThat(iterator.next()).isEqualTo(result); // 验证第二个元素等于预期的 result 对象
    assertThat(iterator.hasNext()).isFalse(); // 验证迭代器没有更多元素
    assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class); // 验证继续调用 next() 抛出 NoSuchElementException

    verify(resultInterpreter, times(2)).interpret(item); // 验证解释器的 interpret 方法被调用了两次
    verify(request).execute(FETCH_SIZE); // 验证请求的 execute 方法被调用了一次
  }

  @Test // 标记为测试方法
  public void one_ResponseWithLastEvaluatedKey_ShouldReturnResults() { // 测试 one() 方法在响应包含最后评估键（需要分页）时的正确性
    // Arrange // 准备阶段：设置测试数据和 mock 对象行为
    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建空的 DynamoDB 属性映射，模拟查询返回的记录
    Map<String, AttributeValue> lastEvaluatedKey = Collections.emptyMap(); // 创建空的最后评估键，用于分页查询
    when(request.execute(FETCH_SIZE)).thenReturn(response); // 设置 mock：首次请求执行时返回 mock 响应
    when(request.execute(lastEvaluatedKey, FETCH_SIZE)).thenReturn(response); // 设置 mock：使用最后评估键的后续请求也返回 mock 响应
    when(response.items()) // 设置 mock：响应的 items 方法链式调用
        .thenReturn(Arrays.asList(item, item)) // 第一次调用返回两条记录
        .thenReturn(Collections.singletonList(item)); // 第二次调用返回一条记录
    when(response.hasLastEvaluatedKey()).thenReturn(true).thenReturn(false); // 设置 mock：第一次响应有最后评估键，第二次响应没有
    when(response.lastEvaluatedKey()).thenReturn(lastEvaluatedKey); // 设置 mock：返回最后评估键
    when(resultInterpreter.interpret(item)).thenReturn(result); // 设置 mock：解释器将属性映射转换为 Result 对象

    QueryScanner queryScanner = new QueryScanner(request, FETCH_SIZE, 0, resultInterpreter); // 创建 QueryScanner 实例

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actual1 = queryScanner.one(); // 第一次调用 one() 方法，获取第一个结果
    Optional<Result> actual2 = queryScanner.one(); // 第二次调用 one() 方法，获取第二个结果
    Optional<Result> actual3 = queryScanner.one(); // 第三次调用 one() 方法，触发分页查询获取第三个结果
    Optional<Result> actual4 = queryScanner.one(); // 第四次调用 one() 方法，应返回空结果

    // Assert // 断言阶段：验证测试结果
    assertThat(actual1).isPresent(); // 验证第一个结果存在
    assertThat(actual1.get()).isEqualTo(result); // 验证第一个结果等于预期的 result 对象
    assertThat(actual2).isPresent(); // 验证第二个结果存在
    assertThat(actual2.get()).isEqualTo(result); // 验证第二个结果等于预期的 result 对象
    assertThat(actual3).isPresent(); // 验证第三个结果存在（来自分页查询）
    assertThat(actual3.get()).isEqualTo(result); // 验证第三个结果等于预期的 result 对象
    assertThat(actual4).isNotPresent(); // 验证第四个结果不存在（已遍历完所有数据）

    verify(resultInterpreter, times(3)).interpret(item); // 验证解释器的 interpret 方法被调用了三次
    verify(request).execute(FETCH_SIZE); // 验证首次请求的 execute 方法被调用了一次
    verify(request).execute(lastEvaluatedKey, FETCH_SIZE); // 验证使用最后评估键的分页请求被调用了一次
  }

  @Test // 标记为测试方法
  public void one_RequestWithLimitAndResponseWithLastEvaluatedKey_ShouldReturnResults() { // 测试 one() 方法在有限制且需要分页时的正确性
    // Arrange // 准备阶段：设置测试数据和 mock 对象行为
    int limit = 3; // 定义查询限制为 3 条记录

    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建空的 DynamoDB 属性映射，模拟查询返回的记录
    List<Map<String, AttributeValue>> items1 = Arrays.asList(item, item); // 第一批返回 2 条记录
    List<Map<String, AttributeValue>> items2 = Collections.singletonList(item); // 第二批返回 1 条记录
    Map<String, AttributeValue> lastEvaluatedKey = Collections.emptyMap(); // 创建空的最后评估键，用于分页查询

    when(response.items()).thenReturn(items1).thenReturn(items2); // 设置 mock：响应的 items 方法第一次返回 items1，第二次返回 items2
    when(response.hasLastEvaluatedKey()).thenReturn(true).thenReturn(false); // 设置 mock：第一次响应有最后评估键，第二次响应没有
    when(response.lastEvaluatedKey()).thenReturn(lastEvaluatedKey); // 设置 mock：返回最后评估键
    when(request.execute(FETCH_SIZE)).thenReturn(response); // 设置 mock：首次请求执行时返回 mock 响应
    when(request.execute(lastEvaluatedKey, limit - items1.size())).thenReturn(response); // 设置 mock：分页请求时计算剩余需要的记录数
    when(resultInterpreter.interpret(item)).thenReturn(result); // 设置 mock：解释器将属性映射转换为 Result 对象

    QueryScanner queryScanner = new QueryScanner(request, FETCH_SIZE, limit, resultInterpreter); // 创建 QueryScanner 实例，传入限制参数

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actual1 = queryScanner.one(); // 第一次调用 one() 方法，获取第一个结果
    Optional<Result> actual2 = queryScanner.one(); // 第二次调用 one() 方法，获取第二个结果
    Optional<Result> actual3 = queryScanner.one(); // 第三次调用 one() 方法，触发分页查询获取第三个结果
    Optional<Result> actual4 = queryScanner.one(); // 第四次调用 one() 方法，应返回空结果（已达到限制）

    // Assert // 断言阶段：验证测试结果
    assertThat(actual1).isPresent(); // 验证第一个结果存在
    assertThat(actual1.get()).isEqualTo(result); // 验证第一个结果等于预期的 result 对象
    assertThat(actual2).isPresent(); // 验证第二个结果存在
    assertThat(actual2.get()).isEqualTo(result); // 验证第二个结果等于预期的 result 对象
    assertThat(actual3).isPresent(); // 验证第三个结果存在（来自分页查询）
    assertThat(actual3.get()).isEqualTo(result); // 验证第三个结果等于预期的 result 对象
    assertThat(actual4).isNotPresent(); // 验证第四个结果不存在（已达到限制 limit=3）

    verify(resultInterpreter, times(limit)).interpret(item); // 验证解释器的 interpret 方法被调用了 limit 次（3次）
    verify(request).execute(FETCH_SIZE); // 验证首次请求的 execute 方法被调用了一次
    verify(request).execute(lastEvaluatedKey, limit - items1.size()); // 验证分页请求时使用了正确的剩余数量（3-2=1）
  }
}