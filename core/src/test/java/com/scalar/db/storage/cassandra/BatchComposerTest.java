package com.scalar.db.storage.cassandra; // BatchComposer测试类的包声明，位于cassandra存储模块下

import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ断言库，用于验证代码执行不抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ断言库，用于验证代码执行抛出特定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.doNothing; // 导入Mockito方法，用于设置void方法不执行任何操作
import static org.mockito.Mockito.verify; // 导入Mockito验证方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito方法，用于设置方法返回值

import com.datastax.driver.core.BatchStatement; // 导入Cassandra驱动的BatchStatement类，表示批量语句
import com.scalar.db.api.Delete; // 导入ScalarDB的Delete操作接口
import com.scalar.db.api.Get; // 导入ScalarDB的Get操作接口
import com.scalar.db.api.Operation; // 导入ScalarDB的Operation基础接口
import com.scalar.db.api.Put; // 导入ScalarDB的Put操作接口
import com.scalar.db.api.Scan; // 导入ScalarDB的Scan操作接口
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit5注解，标记测试方法
import org.mockito.Mock; // 导入Mockito注解，用于创建模拟对象
import org.mockito.Mockito; // 导入Mockito核心类，用于创建spy对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类，用于初始化@Mock注解

public class BatchComposerTest { // BatchComposer的单元测试类，用于测试批量语句组合器的各种操作行为
  private BatchComposer spy; // 被测试的BatchComposer对象的spy实例，允许部分方法被mock
  @Mock private BatchStatement batch; // 模拟的Cassandra批量语句对象，作为BatchComposer的构造参数
  @Mock private StatementHandlerManager handlers; // 模拟的语句处理器管理器，用于获取不同类型的语句处理器
  @Mock private SelectStatementHandler select; // 模拟的选择语句处理器，用于处理Get和Scan操作
  @Mock private InsertStatementHandler insert; // 模拟的插入语句处理器，用于处理Put操作
  @Mock private UpdateStatementHandler update; // 模拟的更新语句处理器，用于处理Put的更新操作
  @Mock private DeleteStatementHandler delete; // 模拟的删除语句处理器，用于处理Delete操作
  @Mock private Get get; // 模拟的Get操作对象，用于测试Get操作的处理
  @Mock private Scan scan; // 模拟的Scan操作对象，用于测试Scan操作的处理
  @Mock private Put put; // 模拟的Put操作对象，用于测试Put操作的处理
  @Mock private Delete del; // 模拟的Delete操作对象，用于测试Delete操作的处理

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试方法执行前被调用，用于准备测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的模拟对象，并自动关闭mocks

    spy = Mockito.spy(new BatchComposer(batch, handlers)); // 创建BatchComposer的spy对象，允许监控和部分mock其方法
    doNothing().when(spy).composeWith(any(StatementHandler.class), any(Operation.class)); // 设置spy对象的composeWith方法不执行任何操作，避免实际调用
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_GetGiven_ShouldComposeWithSelectHandler() { // 测试方法：验证当访问Get操作时，应使用Select语句处理器进行组合
    // Arrange // 测试准备阶段注释，用于组织测试代码
    when(handlers.select()).thenReturn(select); // 设置handlers的select方法返回模拟的select处理器

    // Act Assert // 测试执行和断言阶段注释，用于组织测试代码
    assertThatCode(() -> spy.visit(get)).doesNotThrowAnyException(); // 验证调用spy的visit方法处理get操作时不抛出任何异常

    // Assert // 测试断言阶段注释，用于组织测试代码
    verify(handlers).select(); // 验证handlers的select方法被调用了一次
    verify(spy).composeWith(select, get); // 验证spy的composeWith方法被调用，且传入了select处理器和get操作
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_ScanGiven_ShouldComposeWithSelectHandler() { // 测试方法：验证当访问Scan操作时，应使用Select语句处理器进行组合
    // Arrange // 测试准备阶段注释，用于组织测试代码
    when(handlers.select()).thenReturn(select); // 设置handlers的select方法返回模拟的select处理器

    // Act Assert // 测试执行和断言阶段注释，用于组织测试代码
    assertThatCode(() -> spy.visit(scan)).doesNotThrowAnyException(); // 验证调用spy的visit方法处理scan操作时不抛出任何异常

    // Assert // 测试断言阶段注释，用于组织测试代码
    verify(handlers).select(); // 验证handlers的select方法被调用了一次
    verify(spy).composeWith(select, scan); // 验证spy的composeWith方法被调用，且传入了select处理器和scan操作
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_PutGiven_ShouldComposeWithInsertHandler() { // 测试方法：验证当访问Put操作时，应使用Insert语句处理器进行组合
    // Arrange // 测试准备阶段注释，用于组织测试代码
    when(handlers.get(any(Operation.class))).thenReturn(insert); // 设置handlers的get方法对于任意Operation参数返回模拟的insert处理器

    // Act Assert // 测试执行和断言阶段注释，用于组织测试代码
    assertThatCode(() -> spy.visit(put)).doesNotThrowAnyException(); // 验证调用spy的visit方法处理put操作时不抛出任何异常

    // Assert // 测试断言阶段注释，用于组织测试代码
    verify(spy).composeWith(insert, put); // 验证spy的composeWith方法被调用，且传入了insert处理器和put操作
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_PutForUpdateGiven_ShouldComposeWithUpdateHandler() { // 测试方法：验证当访问Put的更新操作时，应使用Update语句处理器进行组合
    // Arrange // 测试准备阶段注释，用于组织测试代码
    when(handlers.get(any(Operation.class))).thenReturn(update); // 设置handlers的get方法对于任意Operation参数返回模拟的update处理器

    // Act Assert // 测试执行和断言阶段注释，用于组织测试代码
    assertThatCode(() -> spy.visit(put)).doesNotThrowAnyException(); // 验证调用spy的visit方法处理put操作时不抛出任何异常

    // Assert // 测试断言阶段注释，用于组织测试代码
    verify(spy).composeWith(update, put); // 验证spy的composeWith方法被调用，且传入了update处理器和put操作
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DeleteGiven_ShouldComposeWithDeleteHandler() { // 测试方法：验证当访问Delete操作时，应使用Delete语句处理器进行组合
    // Arrange // 测试准备阶段注释，用于组织测试代码
    when(handlers.delete()).thenReturn(delete); // 设置handlers的delete方法返回模拟的delete处理器

    // Act Assert // 测试执行和断言阶段注释，用于组织测试代码
    assertThatCode(() -> spy.visit(del)).doesNotThrowAnyException(); // 验证调用spy的visit方法处理del操作时不抛出任何异常

    // Assert // 测试断言阶段注释，用于组织测试代码
    verify(spy).composeWith(delete, del); // 验证spy的composeWith方法被调用，且传入了delete处理器和del操作
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证当构造函数传入null参数时，应抛出NullPointerException异常
    // Act Assert // 测试执行和断言阶段注释，用于组织测试代码
    assertThatThrownBy(() -> new BatchComposer(null, null)) // 验证调用BatchComposer构造函数传入两个null参数时抛出异常
        .isInstanceOf(NullPointerException.class); // 验证抛出的异常类型为NullPointerException
  }
}