package com.scalar.db.storage.cassandra; // 定义测试类所在的包路径，位于Cassandra存储模块的测试包中

import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ库的断言方法，用于验证代码执行不抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ库的断言方法，用于验证代码执行抛出指定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.datastax.driver.core.BatchStatement; // 导入Cassandra驱动程序的批处理语句类
import com.datastax.driver.core.BoundStatement; // 导入Cassandra驱动程序的绑定语句类
import com.datastax.driver.core.PreparedStatement; // 导入Cassandra驱动程序的预编译语句类
import com.datastax.driver.core.ResultSet; // 导入Cassandra驱动程序的查询结果集类
import com.datastax.driver.core.Session; // 导入Cassandra驱动程序的会话类，用于与Cassandra集群通信
import com.datastax.driver.core.Statement; // 导入Cassandra驱动程序的语句基类
import com.datastax.driver.core.WriteType; // 导入Cassandra驱动程序的写入类型枚举，标识写入操作的类型
import com.datastax.driver.core.exceptions.DriverException; // 导入Cassandra驱动程序的基础异常类
import com.datastax.driver.core.exceptions.WriteTimeoutException; // 导入Cassandra驱动程序的写入超时异常类
import com.scalar.db.api.ConditionBuilder; // 导入ScalarDB的条件构建器，用于构建条件表达式
import com.scalar.db.api.Mutation; // 导入ScalarDB的变更操作基类，表示对数据的修改操作
import com.scalar.db.api.Put; // 导入ScalarDB的Put操作类，用于插入或更新数据
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常类
import com.scalar.db.exception.storage.NoMutationException; // 导入ScalarDB的无变更异常类，表示条件操作未执行
import com.scalar.db.io.Key; // 导入ScalarDB的键类，用于表示主键
import java.util.Arrays; // 导入Java工具类，用于数组操作
import java.util.List; // 导入Java集合接口，用于列表操作
import java.util.stream.Collectors; // 导入Java流处理工具类，用于将流转换为集合
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标识在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标识测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.Mockito; // 导入Mockito主类，提供静态方法
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类，用于初始化Mock注解

public class BatchHandlerTest { // BatchHandler测试类，用于测试Cassandra批处理处理器的各种场景
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义测试用的命名空间常量
  private static final String ANY_TABLE_NAME = "table"; // 定义测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 定义测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 定义测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 定义测试用的列名常量3
  private static final String ANY_TEXT_1 = "text1"; // 定义测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 定义测试用的文本值常量2
  private static final String ANY_TEXT_3 = "text3"; // 定义测试用的文本值常量3
  private static final int ANY_INT_1 = 1; // 定义测试用的整数值常量1
  private BatchHandler batch; // 声明被测试的BatchHandler对象实例
  private BatchHandler spy; // 声明BatchHandler的spy对象，用于验证私有方法调用
  private StatementHandlerManager handlers; // 声明语句处理器管理器，用于管理不同类型的语句处理器
  private List<Mutation> mutations; // 声明变更操作列表，用于批处理测试

  @Mock private Session session; // 使用Mock注解创建Cassandra会话的模拟对象
  @Mock private SelectStatementHandler select; // 使用Mock注解创建查询语句处理器的模拟对象
  @Mock private InsertStatementHandler insert; // 使用Mock注解创建插入语句处理器的模拟对象
  @Mock private UpdateStatementHandler update; // 使用Mock注解创建更新语句处理器的模拟对象
  @Mock private DeleteStatementHandler delete; // 使用Mock注解创建删除语句处理器的模拟对象
  @Mock private PreparedStatement prepared; // 使用Mock注解创建预编译语句的模拟对象
  @Mock private BoundStatement bound; // 使用Mock注解创建绑定语句的模拟对象
  @Mock private ResultSet results; // 使用Mock注解创建结果集的模拟对象

  @BeforeEach // JUnit5注解，标识在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试前执行
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的模拟对象

    handlers = // 创建语句处理器管理器实例
        StatementHandlerManager.builder() // 使用构建器模式创建管理器
            .select(select) // 设置查询语句处理器
            .insert(insert) // 设置插入语句处理器
            .update(update) // 设置更新语句处理器
            .delete(delete) // 设置删除语句处理器
            .build(); // 构建管理器实例
    batch = new BatchHandler(session, handlers); // 创建被测试的BatchHandler实例，传入模拟的会话和处理器管理器
  }

  private void configureBehavior() { // 配置模拟对象行为的私有辅助方法
    when(insert.prepare(any(Mutation.class))).thenReturn(prepared); // 设置插入处理器的prepare方法返回预编译语句
    when(insert.bind(any(PreparedStatement.class), any(Mutation.class))).thenReturn(bound); // 设置插入处理器的bind方法返回绑定语句
    when(update.prepare(any(Mutation.class))).thenReturn(prepared); // 设置更新处理器的prepare方法返回预编译语句
    when(update.bind(any(PreparedStatement.class), any(Mutation.class))).thenReturn(bound); // 设置更新处理器的bind方法返回绑定语句
    when(delete.prepare(any(Mutation.class))).thenReturn(prepared); // 设置删除处理器的prepare方法返回预编译语句
    when(delete.bind(any(PreparedStatement.class), any(Mutation.class))).thenReturn(bound); // 设置删除处理器的bind方法返回绑定语句
  }

  private List<Mutation> prepareNonConditionalPuts() { // 准备非条件Put操作的私有辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用文本类型
    Key clusteringKey1 = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建第一个聚类键
    Put put1 = // 创建第一个Put操作
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_1) // 设置整数值列
            .build(); // 构建Put对象
    Key clusteringKey2 = Key.ofText(ANY_NAME_2, ANY_TEXT_3); // 创建第二个聚类键
    Put put2 = // 创建第二个Put操作
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键（与put1相同）
            .clusteringKey(clusteringKey2) // 设置聚类键（与put1不同）
            .intValue(ANY_NAME_3, ANY_INT_1) // 设置整数值列
            .build(); // 构建Put对象
    return Arrays.asList(put1, put2); // 返回包含两个Put操作的列表
  }

  private List<Mutation> prepareConditionalPuts() { // 准备条件Put操作的私有辅助方法
    return prepareNonConditionalPuts().stream() // 获取非条件Put操作的流
        .map( // 对每个Put操作进行转换
            m -> {
              if (m instanceof Put) { // 检查是否为Put操作
                return Put.newBuilder((Put) m).condition(ConditionBuilder.putIfNotExists()).build(); // 添加"不存在则插入"条件
              }
              return m; // 如果不是Put操作，原样返回
            })
        .collect(Collectors.toList()); // 将流转换为列表
  }

  private BatchHandler prepareSpiedBatchHandler() { // 准备spy版本BatchHandler的私有辅助方法
    return Mockito.spy(new BatchHandler(session, handlers)); // 创建BatchHandler的spy对象，用于验证方法调用
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_CorrectHandlerAndConditionalOperationsGiven_ShouldExecuteProperly() { // 测试方法：验证给定正确的处理器和条件操作时能正确执行
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    when(session.execute(any(Statement.class))).thenReturn(results); // 设置会话执行语句返回模拟结果集
    when(results.wasApplied()).thenReturn(true); // 设置结果集的wasApplied方法返回true，表示条件操作成功应用

    // Act Assert
    assertThatCode(() -> batch.handle(mutations)).doesNotThrowAnyException(); // 验证执行批处理操作不抛出任何异常

    // Assert
    verify(insert).prepare(mutations.get(0)); // 验证调用插入处理器的prepare方法处理第一个变更操作
    verify(insert).bind(prepared, mutations.get(0)); // 验证调用插入处理器的bind方法绑定第一个变更操作
    verify(insert).prepare(mutations.get(1)); // 验证调用插入处理器的prepare方法处理第二个变更操作
    verify(insert).bind(prepared, mutations.get(1)); // 验证调用插入处理器的bind方法绑定第二个变更操作
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_CorrectHandlerAndNonConditionalOperationsGiven_ShouldExecuteProperly() { // 测试方法：验证给定正确的处理器和非条件操作时能正确执行
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareNonConditionalPuts(); // 准备非条件Put操作列表
    when(session.execute(any(Statement.class))).thenReturn(results); // 设置会话执行语句返回模拟结果集
    when(results.wasApplied()).thenReturn(true); // 设置结果集的wasApplied方法返回true

    // Act Assert
    assertThatCode(() -> batch.handle(mutations)).doesNotThrowAnyException(); // 验证执行批处理操作不抛出任何异常

    // Assert
    verify(insert).prepare(mutations.get(0)); // 验证调用插入处理器的prepare方法处理第一个变更操作
    verify(insert).bind(prepared, mutations.get(0)); // 验证调用插入处理器的bind方法绑定第一个变更操作
    verify(insert).prepare(mutations.get(1)); // 验证调用插入处理器的prepare方法处理第二个变更操作
    verify(insert).bind(prepared, mutations.get(1)); // 验证调用插入处理器的bind方法绑定第二个变更操作
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_CorrectHandlerAndConditionalPutAndUpdateGiven_ShouldExecuteProperly() { // 测试方法：验证给定正确的处理器和条件Put及Update操作时能正确执行
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    mutations.set( // 修改第二个变更操作
        1, // 设置索引为1的操作
        Put.newBuilder((Put) mutations.get(1)).condition(ConditionBuilder.putIfExists()).build()); // 将条件改为"存在则更新"
    when(session.execute(any(Statement.class))).thenReturn(results); // 设置会话执行语句返回模拟结果集
    when(results.wasApplied()).thenReturn(true); // 设置结果集的wasApplied方法返回true

    // Act Assert
    assertThatCode(() -> batch.handle(mutations)).doesNotThrowAnyException(); // 验证执行批处理操作不抛出任何异常

    // Assert
    verify(insert).prepare(mutations.get(0)); // 验证调用插入处理器的prepare方法处理第一个变更操作
    verify(insert).bind(prepared, mutations.get(0)); // 验证调用插入处理器的bind方法绑定第一个变更操作
    verify(update).prepare(mutations.get(1)); // 验证调用更新处理器的prepare方法处理第二个变更操作
    verify(update).bind(prepared, mutations.get(1)); // 验证调用更新处理器的bind方法绑定第二个变更操作
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_CorrectHandlerAndAtLeastOneConditionalPutGiven_ShouldSetConsistencyProperly() { // 测试方法：验证给定正确的处理器和至少一个条件Put时能正确设置一致性级别
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareNonConditionalPuts(); // 准备非条件Put操作列表
    mutations.set( // 修改第二个变更操作
        1, // 设置索引为1的操作
        Put.newBuilder((Put) mutations.get(1)) // 基于第二个Put操作构建新的Put
            .condition(ConditionBuilder.putIfNotExists()) // 添加"不存在则插入"条件
            .build()); // 构建新的Put对象
    when(session.execute(any(Statement.class))).thenReturn(results); // 设置会话执行语句返回模拟结果集
    when(results.wasApplied()).thenReturn(true); // 设置结果集的wasApplied方法返回true
    spy = prepareSpiedBatchHandler(); // 准备spy版本的BatchHandler

    // Act Assert
    assertThatCode(() -> spy.handle(mutations)).doesNotThrowAnyException(); // 验证执行批处理操作不抛出任何异常

    // Assert
    verify(spy).setConsistencyForConditionalMutation(any(BatchStatement.class)); // 验证调用了设置条件变更一致性级别的方法
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_WTEThrownInLoggingInBatchExecution_ShouldThrowExecutionException() { // 测试方法：验证批处理执行日志阶段抛出写入超时异常时应抛出执行异常
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    WriteTimeoutException e = mock(WriteTimeoutException.class); // 创建写入超时异常的模拟对象
    when(e.getWriteType()).thenReturn(WriteType.BATCH_LOG); // 设置异常的写入类型为BATCH_LOG（批处理日志阶段）
    when(session.execute(any(Statement.class))).thenThrow(e); // 设置会话执行语句时抛出写入超时异常

    // Act Assert
    assertThatThrownBy(() -> batch.handle(mutations)) // 验证执行批处理操作时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型为ExecutionException
        .hasCause(e); // 验证异常的原因为写入超时异常
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_WTEThrownInMutationInBatchExecution_ShouldExecuteProperly() { // 测试方法：验证批处理执行变更阶段抛出写入超常时应正常执行
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    WriteTimeoutException e = mock(WriteTimeoutException.class); // 创建写入超时异常的模拟对象
    when(e.getWriteType()).thenReturn(WriteType.BATCH); // 设置异常的写入类型为BATCH（批处理变更阶段）
    when(session.execute(any(Statement.class))).thenThrow(e); // 设置会话执行语句时抛出写入超时异常

    // Act Assert
    assertThatCode(() -> batch.handle(mutations)).doesNotThrowAnyException(); // 验证执行批处理操作不抛出任何异常
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_WTEThrownInCasInBatchExecution_ShouldThrowExecutionException() { // 测试方法：验证批处理执行CAS（比较并设置）阶段抛出写入超时异常时应抛出执行异常
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    WriteTimeoutException e = mock(WriteTimeoutException.class); // 创建写入超时异常的模拟对象
    when(e.getWriteType()).thenReturn(WriteType.CAS); // 设置异常的写入类型为CAS（比较并设置阶段）
    when(session.execute(any(Statement.class))).thenThrow(e); // 设置会话执行语句时抛出写入超时异常

    // Act Assert
    assertThatThrownBy(() -> batch.handle(mutations)) // 验证执行批处理操作时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型为ExecutionException
        .hasCause(e); // 验证异常的原因为写入超时异常
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_WTEThrownInSimpleWriteInBatchExecution_ShouldThrowExecutionException() { // 测试方法：验证批处理执行简单写入阶段抛出写入超时异常时应抛出执行异常
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    WriteTimeoutException e = mock(WriteTimeoutException.class); // 创建写入超时异常的模拟对象
    when(e.getWriteType()).thenReturn(WriteType.SIMPLE); // 设置异常的写入类型为SIMPLE（简单写入阶段）
    when(session.execute(any(Statement.class))).thenThrow(e); // 设置会话执行语句时抛出写入超时异常

    // Act Assert
    assertThatThrownBy(() -> batch.handle(mutations)) // 验证执行批处理操作时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型为ExecutionException
        .hasCause(e); // 验证异常的原因为写入超时异常
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_DriverExceptionThrownInExecution_ShouldThrowExecutionException() { // 测试方法：验证执行时抛出驱动程序异常时应抛出执行异常
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    DriverException e = mock(DriverException.class); // 创建驱动程序异常的模拟对象
    when(session.execute(any(Statement.class))).thenThrow(e); // 设置会话执行语句时抛出驱动程序异常

    // Act Assert
    assertThatThrownBy(() -> batch.handle(mutations)) // 验证执行批处理操作时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型为ExecutionException
        .hasCause(e); // 验证异常的原因为驱动程序异常
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void handle_WasAppliedReturnedFalse_ShouldThrowRetriableExecutionException() { // 测试方法：验证wasApplied返回false时应抛出无变更异常
    // Arrange
    configureBehavior(); // 配置模拟对象的行为
    mutations = prepareConditionalPuts(); // 准备条件Put操作列表
    when(session.execute(any(Statement.class))).thenReturn(results); // 设置会话执行语句返回模拟结果集
    when(results.wasApplied()).thenReturn(false); // 设置结果集的wasApplied方法返回false，表示条件操作未应用

    // Act Assert
    assertThatThrownBy(() -> batch.handle(mutations)).isInstanceOf(NoMutationException.class); // 验证执行批处理操作时抛出NoMutationException异常
  }

  @Test // JUnit5注解，标识这是一个测试方法
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证传入null参数构造时应抛出空指针异常
    // Act Assert
    assertThatThrownBy(() -> new BatchHandler(null, null)).isInstanceOf(NullPointerException.class); // 验证使用null参数构造BatchHandler时抛出NullPointerException
  }
}