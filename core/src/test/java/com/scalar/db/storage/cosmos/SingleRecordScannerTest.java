package com.scalar.db.storage.cosmos; // 定义测试类所在的包路径，属于Cosmos存储模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写更流畅的断言语句
import static org.mockito.Mockito.when; // 导入Mockito的静态方法，用于配置Mock对象的行为

import com.scalar.db.api.Result; // 导入ScalarDB核心API中的Result接口，表示数据库查询结果
import java.util.List; // 导入Java集合框架的List接口，用于存储结果列表
import java.util.Optional; // 导入Java的Optional类，用于包装可能为null的值，避免空指针异常
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的初始化方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit5的TestInstance注解，用于配置测试实例的生命周期
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mock注解

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例的生命周期为每个测试类只创建一个实例，而非每个测试方法创建一个实例
public class SingleRecordScannerTest { // 测试类：用于测试SingleRecordScanner类的功能，验证单记录扫描器的行为是否符合预期
  @Mock ResultInterpreter resultInterpreter; // 创建ResultInterpreter的Mock对象，用于模拟结果解释器，将Record对象转换为Result对象
  @Mock Record record1; // 创建Record的Mock对象，用于模拟Cosmos数据库中的记录对象

  @Mock Result result1; // 创建Result的Mock对象，用于模拟ScalarDB的查询结果对象

  @BeforeEach // 标注在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法：设置测试前置条件，初始化Mock对象的行为
    MockitoAnnotations.openMocks(this).close(); // 初始化当前类中所有@Mock注解的字段，创建Mock对象实例

    when(resultInterpreter.interpret(record1)).thenReturn(result1); // 配置resultInterpreter的Mock行为：当调用interpret方法传入record1时，返回result1
  }

  @Test // 标注测试方法：测试one()方法的行为
  public void one_ShouldContainOnlyOneResult() { // 测试方法：验证调用one()方法后，只返回一个结果，且后续调用返回空结果
    // Arrange // 准备阶段：设置测试所需的输入数据和对象
    SingleRecordScanner scanner = buildScanner(record1); // 构建SingleRecordScanner实例，传入record1作为扫描的记录

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actualResult = scanner.one(); // 第一次调用one()方法，应该返回包含result1的Optional
    Optional<Result> emptyResultForOne = scanner.one(); // 第二次调用one()方法，应该返回空的Optional（记录已被消费）
    List<Result> emptyResultForAll = scanner.all(); // 调用all()方法，应该返回空列表（记录已被消费）

    // Assert // 断言阶段：验证方法的返回值是否符合预期
    assertThat(actualResult).contains(result1); // 断言第一次调用one()返回的Optional包含result1
    assertThat(emptyResultForOne).isEmpty(); // 断言第二次调用one()返回的Optional为空
    assertThat(emptyResultForAll).isEmpty(); // 断言调用all()返回的列表为空
  }

  @Test // 标注测试方法：测试all()方法的行为
  public void all_ShouldContainOnlyOneResult() { // 测试方法：验证调用all()方法后，只返回一个结果，且后续调用返回空结果
    // Arrange // 准备阶段：设置测试所需的输入数据和对象
    SingleRecordScanner scanner = buildScanner(record1); // 构建SingleRecordScanner实例，传入record1作为扫描的记录

    // Act // 执行阶段：调用被测试的方法
    List<Result> actualResult = scanner.all(); // 第一次调用all()方法，应该返回包含result1的列表
    Optional<Result> emptyResultForOne = scanner.one(); // 调用one()方法，应该返回空的Optional（记录已被消费）
    List<Result> emptyResultForAll = scanner.all(); // 第二次调用all()方法，应该返回空列表（记录已被消费）

    // Assert // 断言阶段：验证方法的返回值是否符合预期
    assertThat(actualResult).containsExactly(result1); // 断言第一次调用all()返回的列表只包含result1，且顺序一致
    assertThat(emptyResultForOne).isEmpty(); // 断言调用one()返回的Optional为空
    assertThat(emptyResultForAll).isEmpty(); // 断言第二次调用all()返回的列表为空
  }

  private SingleRecordScanner buildScanner(Record record) { // 私有辅助方法：构建SingleRecordScanner实例的工厂方法，用于简化测试代码
    return new SingleRecordScanner(record, resultInterpreter); // 创建并返回一个新的SingleRecordScanner实例，传入记录对象和结果解释器
  }
}