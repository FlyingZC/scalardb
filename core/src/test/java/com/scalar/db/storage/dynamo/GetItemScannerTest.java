package com.scalar.db.storage.dynamo; // 包声明，定义GetItemScannerTest类所在的包路径，属于DynamoDB存储模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写可读性强的断言语句
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证方法是否抛出预期的异常
import static org.mockito.Mockito.when; // 导入Mockito的when静态方法，用于模拟方法调用并设置返回值

import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示数据库查询结果
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的空集合
import java.util.Iterator; // 导入Java迭代器接口，用于遍历集合元素
import java.util.List; // 导入Java List接口，表示有序集合
import java.util.Map; // 导入Java Map接口，表示键值对集合
import java.util.NoSuchElementException; // 导入Java无此元素异常，当迭代器没有更多元素时抛出
import java.util.Optional; // 导入Java Optional类，用于包装可能为null的值，避免空指针异常
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的初始化方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock注解
import software.amazon.awssdk.services.dynamodb.DynamoDbClient; // 导入AWS SDK的DynamoDB客户端，用于与DynamoDB服务交互
import software.amazon.awssdk.services.dynamodb.model.AttributeValue; // 导入DynamoDB的属性值类，表示DynamoDB中的数据值
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest; // 导入DynamoDB的GetItem请求类，封装获取单个项目的请求参数
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse; // 导入DynamoDB的GetItem响应类，封装获取单个项目的响应结果

public class GetItemScannerTest { // 测试类，用于测试GetItemScanner的功能，GetItemScanner是DynamoDB存储层中用于扫描单个项目的扫描器实现

  @Mock private DynamoDbClient client; // 模拟的DynamoDB客户端对象，用于测试时模拟AWS DynamoDB服务调用
  @Mock private GetItemRequest request; // 模拟的GetItem请求对象，封装了获取项目的请求参数
  @Mock private ResultInterpreter resultInterpreter; // 模拟的结果解释器对象，负责将DynamoDB的原始响应转换为ScalarDB的Result对象

  @Mock private GetItemResponse response; // 模拟的GetItem响应对象，封装了DynamoDB服务返回的响应数据
  @Mock private Result result; // 模拟的Result对象，表示解析后的ScalarDB查询结果

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试方法执行前调用，用于准备测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有带@Mock注解的模拟对象，close()方法用于自动关闭Mockito的Mock管理器

    // Arrange // 测试准备阶段注释，标记测试数据的准备
    when(client.getItem(request)).thenReturn(response); // 使用Mockito模拟client.getItem(request)方法调用，使其返回预设的response对象
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void one_WhenItemReturned_ShouldReturnResult() { // 测试方法，验证当DynamoDB返回项目时，GetItemScanner的one()方法能正确返回结果
    // Arrange // 测试准备阶段，准备测试数据和模拟对象的行为
    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建一个空的属性值映射，模拟DynamoDB返回的项目数据

    when(response.hasItem()).thenReturn(true); // 模拟response.hasItem()方法返回true，表示响应中包含项目数据
    when(response.item()).thenReturn(item); // 模拟response.item()方法返回预设的item对象
    when(resultInterpreter.interpret(item)).thenReturn(result); // 模拟resultInterpreter.interpret(item)方法将item转换为result对象并返回

    GetItemScanner getItemScanner = new GetItemScanner(client, request, resultInterpreter); // 创建GetItemScanner实例，传入模拟的客户端、请求和结果解释器

    // Act // 测试执行阶段，执行被测试的方法
    Optional<Result> actual1 = getItemScanner.one(); // 第一次调用one()方法，获取Optional包装的Result对象
    Optional<Result> actual2 = getItemScanner.one(); // 第二次调用one()方法，验证扫描器是否只返回一次结果

    // Assert // 测试断言阶段，验证方法的执行结果是否符合预期
    assertThat(actual1).isPresent(); // 断言第一次调用返回的Optional对象包含值，即成功获取到结果
    assertThat(actual1.get()).isEqualTo(result); // 断言第一次调用返回的Result对象等于预期的result对象

    assertThat(actual2).isNotPresent(); // 断言第二次调用返回的Optional对象为空，验证扫描器只返回一次结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void one_WhenNoItemReturned_ShouldReturnEmpty() { // 测试方法，验证当DynamoDB未返回项目时，GetItemScanner的one()方法返回空的Optional
    // Arrange // 测试准备阶段，准备测试数据和模拟对象的行为
    when(response.hasItem()).thenReturn(false); // 模拟response.hasItem()方法返回false，表示响应中不包含项目数据

    GetItemScanner getItemScanner = new GetItemScanner(client, request, resultInterpreter); // 创建GetItemScanner实例，传入模拟的客户端、请求和结果解释器

    // Act // 测试执行阶段，执行被测试的方法
    Optional<Result> actual = getItemScanner.one(); // 调用one()方法，获取Optional包装的Result对象

    // Assert // 测试断言阶段，验证方法的执行结果是否符合预期
    assertThat(actual).isNotPresent(); // 断言返回的Optional对象为空，即没有获取到结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void all_WhenItemReturned_ShouldReturnResult() { // 测试方法，验证当DynamoDB返回项目时，GetItemScanner的all()方法能正确返回包含结果的列表
    // Arrange // 测试准备阶段，准备测试数据和模拟对象的行为
    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建一个空的属性值映射，模拟DynamoDB返回的项目数据

    when(response.hasItem()).thenReturn(true); // 模拟response.hasItem()方法返回true，表示响应中包含项目数据
    when(response.item()).thenReturn(item); // 模拟response.item()方法返回预设的item对象
    when(resultInterpreter.interpret(item)).thenReturn(result); // 模拟resultInterpreter.interpret(item)方法将item转换为result对象并返回

    GetItemScanner getItemScanner = new GetItemScanner(client, request, resultInterpreter); // 创建GetItemScanner实例，传入模拟的客户端、请求和结果解释器

    // Act // 测试执行阶段，执行被测试的方法
    List<Result> results1 = getItemScanner.all(); // 第一次调用all()方法，获取包含所有结果的列表
    List<Result> results2 = getItemScanner.all(); // 第二次调用all()方法，验证扫描器是否只返回一次结果

    // Assert // 测试断言阶段，验证方法的执行结果是否符合预期
    assertThat(results1.size()).isEqualTo(1); // 断言第一次调用返回的列表大小为1，表示包含一个结果
    assertThat(results1.get(0)).isEqualTo(result); // 断言列表中的第一个元素等于预期的result对象

    assertThat(results2).isEmpty(); // 断言第二次调用返回的列表为空，验证扫描器只返回一次结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void all_WhenNoItemReturned_ShouldReturnEmpty() { // 测试方法，验证当DynamoDB未返回项目时，GetItemScanner的all()方法返回空列表
    // Arrange // 测试准备阶段，准备测试数据和模拟对象的行为
    when(response.hasItem()).thenReturn(false); // 模拟response.hasItem()方法返回false，表示响应中不包含项目数据

    GetItemScanner getItemScanner = new GetItemScanner(client, request, resultInterpreter); // 创建GetItemScanner实例，传入模拟的客户端、请求和结果解释器

    // Act // 测试执行阶段，执行被测试的方法
    List<Result> results = getItemScanner.all(); // 调用all()方法，获取包含所有结果的列表

    // Assert // 测试断言阶段，验证方法的执行结果是否符合预期
    assertThat(results).isEmpty(); // 断言返回的列表为空，即没有获取到结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void iterator_WhenItemReturned_ShouldReturnResult() { // 测试方法，验证当DynamoDB返回项目时，GetItemScanner的iterator()方法能正确返回包含结果的迭代器
    // Arrange // 测试准备阶段，准备测试数据和模拟对象的行为
    Map<String, AttributeValue> item = Collections.emptyMap(); // 创建一个空的属性值映射，模拟DynamoDB返回的项目数据

    when(response.hasItem()).thenReturn(true); // 模拟response.hasItem()方法返回true，表示响应中包含项目数据
    when(response.item()).thenReturn(item); // 模拟response.item()方法返回预设的item对象
    when(resultInterpreter.interpret(item)).thenReturn(result); // 模拟resultInterpreter.interpret(item)方法将item转换为result对象并返回

    GetItemScanner getItemScanner = new GetItemScanner(client, request, resultInterpreter); // 创建GetItemScanner实例，传入模拟的客户端、请求和结果解释器

    // Act // 测试执行阶段，执行被测试的方法
    Iterator<Result> iterator = getItemScanner.iterator(); // 调用iterator()方法，获取结果迭代器

    // Assert // 测试断言阶段，验证方法的执行结果是否符合预期
    assertThat(iterator.hasNext()).isTrue(); // 断言迭代器还有下一个元素
    Result actual1 = iterator.next(); // 调用迭代器的next()方法获取第一个结果
    assertThat(actual1).isEqualTo(result); // 断言获取的结果等于预期的result对象
    assertThat(iterator.hasNext()).isFalse(); // 断言迭代器没有下一个元素，验证只返回一个结果
    assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class); // 断言再次调用next()方法会抛出NoSuchElementException异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void iterator_WhenNoItemReturned_ShouldReturnEmpty() { // 测试方法，验证当DynamoDB未返回项目时，GetItemScanner的iterator()方法返回空迭代器
    // Arrange // 测试准备阶段，准备测试数据和模拟对象的行为
    when(response.hasItem()).thenReturn(false); // 模拟response.hasItem()方法返回false，表示响应中不包含项目数据

    GetItemScanner getItemScanner = new GetItemScanner(client, request, resultInterpreter); // 创建GetItemScanner实例，传入模拟的客户端、请求和结果解释器

    // Act // 测试执行阶段，执行被测试的方法
    Iterator<Result> iterator = getItemScanner.iterator(); // 调用iterator()方法，获取结果迭代器

    // Assert // 测试断言阶段，验证方法的执行结果是否符合预期
    assertThat(iterator.hasNext()).isFalse(); // 断言迭代器没有下一个元素
    assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class); // 断言调用next()方法会抛出NoSuchElementException异常
  }
} // 类结束标记，GetItemScannerTest测试类定义结束
