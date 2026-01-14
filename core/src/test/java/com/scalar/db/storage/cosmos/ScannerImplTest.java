package com.scalar.db.storage.cosmos; // 定义测试类所在的包路径，位于Cosmos存储实现的测试模块中

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言
import static org.mockito.Mockito.mock; // 导入Mockito的mock静态方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when静态方法，用于配置模拟对象的行为

import com.azure.cosmos.models.FeedResponse; // 导入Azure Cosmos DB的FeedResponse类，用于表示分页查询响应
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示数据库查询结果
import java.util.ArrayList; // 导入Java标准库的ArrayList类，用于创建动态数组
import java.util.List; // 导入Java标准库的List接口，用于表示列表数据结构
import java.util.Optional; // 导入Java标准库的Optional类，用于包装可能为null的值
import org.assertj.core.util.Lists; // 导入AssertJ的Lists工具类，用于便捷创建列表
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit 5的TestInstance注解，用于配置测试实例的生命周期
import org.mockito.Mock; // 导入Mockito的Mock注解，用于标记需要自动创建模拟对象的字段
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock注解

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS，整个测试类只创建一个实例
public class ScannerImplTest { // 定义ScannerImpl测试类，用于测试Cosmos存储的Scanner实现

  @Mock ResultInterpreter resultInterpreter; // 使用Mock注解创建ResultInterpreter模拟对象，用于将Record转换为Result
  @Mock Record record1; // 使用Mock注解创建第一个Record模拟对象，代表Cosmos DB返回的第一条记录
  @Mock Record record2; // 使用Mock注解创建第二个Record模拟对象，代表Cosmos DB返回的第二条记录
  @Mock Record record3; // 使用Mock注解创建第三个Record模拟对象，代表Cosmos DB返回的第三条记录
  @Mock Record record4; // 使用Mock注解创建第四个Record模拟对象，代表Cosmos DB返回的第四条记录
  @Mock Result result1; // 使用Mock注解创建第一个Result模拟对象，代表转换后的第一个查询结果
  @Mock Result result2; // 使用Mock注解创建第二个Result模拟对象，代表转换后的第二个查询结果
  @Mock Result result3; // 使用Mock注解创建第三个Result模拟对象，代表转换后的第三个查询结果
  @Mock Result result4; // 使用Mock注解创建第四个Result模拟对象，代表转换后的第四个查询结果

  @BeforeEach // 使用BeforeEach注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 定义setUp方法，用于初始化测试环境和配置模拟对象行为
    MockitoAnnotations.openMocks(this).close(); // 打开Mockito注解处理器，自动初始化所有@Mock注解的字段

    when(resultInterpreter.interpret(record1)).thenReturn(result1); // 配置resultInterpreter模拟对象，当调用interpret(record1)时返回result1
    when(resultInterpreter.interpret(record2)).thenReturn(result2); // 配置resultInterpreter模拟对象，当调用interpret(record2)时返回result2
    when(resultInterpreter.interpret(record3)).thenReturn(result3); // 配置resultInterpreter模拟对象，当调用interpret(record3)时返回result3
    when(resultInterpreter.interpret(record4)).thenReturn(result4); // 配置resultInterpreter模拟对象，当调用interpret(record4)时返回result4
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void one_WithSingleRecord_ShouldContainOnlyOneResult() { // 测试one方法在只有一条记录时的行为，应该只返回一个结果
    // Arrange // 准备阶段：准备测试数据和对象
    ScannerImpl scanner = buildScanner(Lists.newArrayList(record1)); // 创建包含单条记录的ScannerImpl实例

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actualResult1 = scanner.one(); // 调用one方法获取第一个结果
    Optional<Result> emptyResult = scanner.one(); // 再次调用one方法，应该返回空结果

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(actualResult1).contains(result1); // 断言第一个结果包含result1
    assertThat(emptyResult).isEmpty(); // 断言第二次调用返回空结果
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void all_WithSingleRecord_ShouldContainOnlyOneResult() { // 测试all方法在只有一条记录时的行为，应该只返回一个结果
    // Arrange // 准备阶段：准备测试数据和对象
    ScannerImpl scanner = buildScanner(Lists.newArrayList(record1)); // 创建包含单条记录的ScannerImpl实例

    // Act // 执行阶段：调用被测试的方法
    List<Result> actualResults = scanner.all(); // 调用all方法获取所有结果
    List<Result> emptyResults = scanner.all(); // 再次调用all方法，应该返回空列表

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(actualResults).containsExactly(result1); // 断言第一次调用返回的结果列表只包含result1
    assertThat(emptyResults).isEmpty(); // 断言第二次调用返回空列表
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void all_WithTwoPages_ShouldReturnAllResults() { // 测试all方法在有两页数据时的行为，应该返回所有结果
    // Arrange // 准备阶段：准备测试数据和对象
    ScannerImpl scanner = // 创建包含两页数据的ScannerImpl实例
        buildScanner(Lists.newArrayList(record1, record2), Lists.newArrayList(record3, record4)); // 第一页包含record1和record2，第二页包含record3和record4

    // Act // 执行阶段：调用被测试的方法
    List<Result> actualResults = scanner.all(); // 调用all方法获取所有结果

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(actualResults).containsExactly(result1, result2, result3, result4); // 断言返回的结果列表包含所有四个结果，且顺序正确
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void one_WithTwoPages_ShouldReturnAllResults() { // 测试one方法在有两页数据时的行为，通过多次调用应该返回所有结果
    // Arrange // 准备阶段：准备测试数据和对象
    ScannerImpl scanner = // 创建包含两页数据的ScannerImpl实例
        buildScanner(Lists.newArrayList(record1, record2), Lists.newArrayList(record3, record4)); // 第一页包含record1和record2，第二页包含record3和record4

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actualResult1 = scanner.one(); // 第一次调用one方法，应该返回result1
    Optional<Result> actualResult2 = scanner.one(); // 第二次调用one方法，应该返回result2
    Optional<Result> actualResult3 = scanner.one(); // 第三次调用one方法，应该返回result3
    Optional<Result> actualResult4 = scanner.one(); // 第四次调用one方法，应该返回result4
    Optional<Result> actualResult5 = scanner.one(); // 第五次调用one方法，应该返回空结果

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(actualResult1).contains(result1); // 断言第一次调用返回result1
    assertThat(actualResult2).contains(result2); // 断言第二次调用返回result2
    assertThat(actualResult3).contains(result3); // 断言第三次调用返回result3
    assertThat(actualResult4).contains(result4); // 断言第四次调用返回result4
    assertThat(actualResult5).isEmpty(); // 断言第五次调用返回空结果
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void oneAndAll_WithTwoPages_ShouldReturnAllResults() { // 测试混合使用one和all方法在有两页数据时的行为
    // Arrange // 准备阶段：准备测试数据和对象
    ScannerImpl scanner = // 创建包含两页数据的ScannerImpl实例
        buildScanner(Lists.newArrayList(record1, record2), Lists.newArrayList(record3, record4)); // 第一页包含record1和record2，第二页包含record3和record4

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> oneResult = scanner.one(); // 先调用one方法获取第一个结果
    List<Result> remainingResults = scanner.all(); // 再调用all方法获取剩余的所有结果
    Optional<Result> emptyResultForOne = scanner.one(); // 再次调用one方法，应该返回空结果
    List<Result> emptyResultForAll = scanner.all(); // 再次调用all方法，应该返回空列表

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(oneResult).contains(result1); // 断言one方法返回result1
    assertThat(remainingResults).containsExactly(result2, result3, result4); // 断言all方法返回剩余的三个结果
    assertThat(emptyResultForOne).isEmpty(); // 断言再次调用one方法返回空结果
    assertThat(emptyResultForAll).isEmpty(); // 断言再次调用all方法返回空列表
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void one_WithNoRecord_ShouldReturnEmpty() { // 测试one方法在没有记录时的行为，应该返回空结果
    // Arrange // 准备阶段：准备测试数据和对象
    ScannerImpl scanner = buildScanner(); // 创建不包含任何记录的ScannerImpl实例

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> oneResult = scanner.one(); // 调用one方法获取结果

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(oneResult).isEmpty(); // 断言返回空结果
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void all_WithNoRecord_ShouldReturnEmpty() { // 测试all方法在没有记录时的行为，应该返回空列表
    // Arrange // 准备阶段：准备测试数据和对象
    ScannerImpl scanner = buildScanner(); // 创建不包含任何记录的ScannerImpl实例

    // Act // 执行阶段：调用被测试的方法
    List<Result> allResults = scanner.all(); // 调用all方法获取所有结果

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(allResults).isEmpty(); // 断言返回空列表
  }

  @SafeVarargs // 使用SafeVarargs注解，表示这是一个泛型可变参数方法，使用类型安全
  private final ScannerImpl buildScanner(List<Record>... pages) { // 定义构建Scanner实例的辅助方法，接受可变数量的Record列表作为分页数据
    List<FeedResponse<Record>> pagesFeed = new ArrayList<>(); // 创建FeedResponse列表，用于存储模拟的分页响应
    for (List<Record> page : pages) { // 遍历传入的所有分页数据
      @SuppressWarnings("unchecked") // 压制未检查的类型转换警告
      FeedResponse<Record> pageFeed = (FeedResponse<Record>) mock(FeedResponse.class); // 为每页数据创建模拟的FeedResponse对象
      when(pageFeed.getResults()).thenReturn(page); // 配置模拟对象，当调用getResults方法时返回对应的Record列表
      pagesFeed.add(pageFeed); // 将模拟的FeedResponse对象添加到列表中
    }

    return new ScannerImpl(pagesFeed.iterator(), resultInterpreter); // 创建并返回ScannerImpl实例，传入FeedResponse迭代器和结果解释器
  }
}