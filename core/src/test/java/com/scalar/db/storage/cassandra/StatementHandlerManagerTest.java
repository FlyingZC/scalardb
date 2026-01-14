package com.scalar.db.storage.cassandra; // 声明测试类所在的包路径，属于Cassandra存储模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试结果验证
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行验证方法，用于验证代码块是否抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常抛出验证方法，用于验证代码块是否抛出指定异常
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于配置模拟对象的行为

import com.scalar.db.api.Delete; // 导入ScalarDB的Delete操作API，表示删除数据的操作
import com.scalar.db.api.Get; // 导入ScalarDB的Get操作API，表示获取数据的操作
import com.scalar.db.api.Put; // 导入ScalarDB的Put操作API，表示插入或更新数据的操作
import com.scalar.db.api.PutIf; // 导入ScalarDB的PutIf条件操作API，表示在满足条件时执行Put操作
import com.scalar.db.api.PutIfExists; // 导入ScalarDB的PutIfExists条件操作API，表示在记录存在时执行Put操作
import com.scalar.db.api.PutIfNotExists; // 导入ScalarDB的PutIfNotExists条件操作API，表示在记录不存在时执行Put操作
import java.util.Optional; // 导入Java的Optional类，用于包装可能为null的值，避免空指针异常
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mock注解

public class StatementHandlerManagerTest { // 测试类，用于测试StatementHandlerManager的功能，验证其如何根据操作类型返回相应的StatementHandler
  private StatementHandlerManager manager; // 声明StatementHandlerManager实例变量，用于管理不同类型的StatementHandler
  @Mock private SelectStatementHandler select; // 使用Mock注解创建SelectStatementHandler的模拟对象，用于处理查询操作
  @Mock private InsertStatementHandler insert; // 使用Mock注解创建InsertStatementHandler的模拟对象，用于处理插入操作
  @Mock private UpdateStatementHandler update; // 使用Mock注解创建UpdateStatementHandler的模拟对象，用于处理更新操作
  @Mock private DeleteStatementHandler delete; // 使用Mock注解创建DeleteStatementHandler的模拟对象，用于处理删除操作
  @Mock private Get get; // 使用Mock注解创建Get操作的模拟对象，用于测试查询操作的处理
  @Mock private Put put; // 使用Mock注解创建Put操作的模拟对象，用于测试插入/更新操作的处理
  @Mock private Delete del; // 使用Mock注解创建Delete操作的模拟对象，用于测试删除操作的处理
  @Mock private PutIf putIf; // 使用Mock注解创建PutIf条件操作的模拟对象，用于测试条件Put操作的处理
  @Mock private PutIfExists putIfExists; // 使用Mock注解创建PutIfExists条件操作的模拟对象，用于测试存在条件Put操作的处理
  @Mock private PutIfNotExists putIfNotExists; // 使用Mock注解创建PutIfNotExists条件操作的模拟对象，用于测试不存在条件Put操作的处理

  @BeforeEach // 使用BeforeEach注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，用于在每次测试前准备测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的模拟对象，创建并注入Mock对象到测试类实例中
  }

  private StatementHandlerManager prepareManager() { // 辅助方法，用于创建并返回一个配置好的StatementHandlerManager实例
    return StatementHandlerManager.builder() // 使用构建器模式创建StatementHandlerManager实例
        .select(select) // 配置SelectStatementHandler，用于处理查询操作
        .insert(insert) // 配置InsertStatementHandler，用于处理插入操作
        .update(update) // 配置UpdateStatementHandler，用于处理更新操作
        .delete(delete) // 配置DeleteStatementHandler，用于处理删除操作
        .build(); // 构建并返回StatementHandlerManager实例
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void build_AllHandlersGiven_ShouldInstantiate() { // 测试方法：验证当提供所有Handler时，能够成功创建StatementHandlerManager实例
    // Arrange // 准备阶段：本测试不需要额外的准备步骤

    // Act Assert // 执行和断言阶段：验证构建过程是否正常
    assertThatCode( // 使用AssertJ验证代码块执行是否抛出异常
            () -> // 使用Lambda表达式定义要执行的代码块
                StatementHandlerManager.builder() // 创建StatementHandlerManager的构建器
                    .select(select) // 设置SelectStatementHandler
                    .insert(insert) // 设置InsertStatementHandler
                    .update(update) // 设置UpdateStatementHandler
                    .delete(delete) // 设置DeleteStatementHandler
                    .build()) // 构建StatementHandlerManager实例
        .doesNotThrowAnyException(); // 断言代码块执行时没有抛出任何异常
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void build_SomeHandlerNotGiven_ShouldNotInstantiate() { // 测试方法：验证当缺少某些Handler时，应该抛出异常而无法创建实例
    // Arrange // 准备阶段：本测试不需要额外的准备步骤

    // Act Assert // 执行和断言阶段：验证构建过程是否抛出异常
    assertThatThrownBy( // 使用AssertJ验证代码块执行是否抛出指定异常
            () -> // 使用Lambda表达式定义要执行的代码块
                StatementHandlerManager.builder() // 创建StatementHandlerManager的构建器
                    .select(select) // 设置SelectStatementHandler
                    .insert(insert) // 设置InsertStatementHandler
                    .update(update) // 设置UpdateStatementHandler（故意不设置delete）
                    .build()) // 尝试构建StatementHandlerManager实例
        .isInstanceOf(IllegalStateException.class); // 断言抛出的是IllegalStateException异常
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void get_PutWithPutIfNotExistsGiven_ShouldReturnInsertHandler() { // 测试方法：验证当Put操作带有PutIfNotExists条件时，应该返回InsertHandler
    // Arrange // 准备阶段：配置Put操作的条件
    when(put.getCondition()).thenReturn(Optional.of(putIfNotExists)); // 配置put模拟对象的getCondition方法，使其返回包含putIfNotExists的Optional对象
    manager = prepareManager(); // 准备并初始化StatementHandlerManager实例

    // Act // 执行阶段：调用manager的get方法获取Handler
    StatementHandler handler = manager.get(put); // 根据put操作获取对应的StatementHandler

    // Assert // 断言阶段：验证返回的Handler是否为insert
    assertThat(handler).isEqualTo(insert); // 断言返回的handler等于insert模拟对象
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void get_PutWithPutIfExistsGiven_ShouldReturnUpdateHandler() { // 测试方法：验证当Put操作带有PutIfExists条件时，应该返回UpdateHandler
    // Arrange // 准备阶段：配置Put操作的条件
    when(put.getCondition()).thenReturn(Optional.of(putIfExists)); // 配置put模拟对象的getCondition方法，使其返回包含putIfExists的Optional对象
    manager = prepareManager(); // 准备并初始化StatementHandlerManager实例

    // Act // 执行阶段：调用manager的get方法获取Handler
    StatementHandler handler = manager.get(put); // 根据put操作获取对应的StatementHandler

    // Assert // 断言阶段：验证返回的Handler是否为update
    assertThat(handler).isEqualTo(update); // 断言返回的handler等于update模拟对象
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void get_PutWithPutIfGiven_ShouldReturnUpdateHandler() { // 测试方法：验证当Put操作带有PutIf条件时，应该返回UpdateHandler
    // Arrange // 准备阶段：配置Put操作的条件
    when(put.getCondition()).thenReturn(Optional.of(putIf)); // 配置put模拟对象的getCondition方法，使其返回包含putIf的Optional对象
    manager = prepareManager(); // 准备并初始化StatementHandlerManager实例

    // Act // 执行阶段：调用manager的get方法获取Handler
    StatementHandler handler = manager.get(put); // 根据put操作获取对应的StatementHandler

    // Assert // 断言阶段：验证返回的Handler是否为update
    assertThat(handler).isEqualTo(update); // 断言返回的handler等于update模拟对象
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void get_GetGiven_ShouldReturnSelectHandler() { // 测试方法：验证当传入Get操作时，应该返回SelectHandler
    // Arrange // 准备阶段：初始化manager
    manager = prepareManager(); // 准备并初始化StatementHandlerManager实例

    // Act // 执行阶段：调用manager的get方法获取Handler
    StatementHandler handler = manager.get(get); // 根据get操作获取对应的StatementHandler

    // Assert // 断言阶段：验证返回的Handler是否为select
    assertThat(handler).isEqualTo(select); // 断言返回的handler等于select模拟对象
  }

  @Test // 使用Test注解，标记这是一个测试方法
  public void get_DeleteGiven_ShouldReturnDeleteHandler() { // 测试方法：验证当传入Delete操作时，应该返回DeleteHandler
    // Arrange // 准备阶段：初始化manager
    manager = prepareManager(); // 准备并初始化StatementHandlerManager实例

    // Act // 执行阶段：调用manager的get方法获取Handler
    StatementHandler handler = manager.get(del); // 根据del操作获取对应的StatementHandler

    // Assert // 断言阶段：验证返回的Handler是否为delete
    assertThat(handler).isEqualTo(delete); // 断言返回的handler等于delete模拟对象
  }
}