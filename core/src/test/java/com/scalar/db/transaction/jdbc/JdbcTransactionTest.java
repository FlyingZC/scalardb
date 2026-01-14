package com.scalar.db.transaction.jdbc; // JDBC事务模块的包声明，包含基于JDBC的事务实现测试

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言，用于验证代码是否抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言，用于验证是否抛出特定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.doThrow; // 导入Mockito的方法，用于配置模拟对象抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的验证方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于配置模拟对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建各种条件表达式
import com.scalar.db.api.CrudOperable; // 导入CRUD操作接口，定义基本的增删改查操作
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.Get; // 导入获取操作类
import com.scalar.db.api.Insert; // 导入插入操作类
import com.scalar.db.api.MutationCondition; // 导入变更条件接口，定义变更操作的条件
import com.scalar.db.api.Put; // 导入放置操作类
import com.scalar.db.api.Result; // 导入结果类，表示查询返回的数据
import com.scalar.db.api.Scan; // 导入扫描操作类
import com.scalar.db.api.Scanner; // 导入扫描器接口，用于迭代扫描结果
import com.scalar.db.api.TransactionCrudOperable; // 导入事务CRUD操作接口，定义事务内的增删改查操作
import com.scalar.db.api.Update; // 导入更新操作类
import com.scalar.db.api.Upsert; // 导入更新或插入操作类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作执行失败
import com.scalar.db.exception.transaction.CrudConflictException; // 导入CRUD冲突异常，表示操作发生冲突
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD异常，表示CRUD操作失败
import com.scalar.db.exception.transaction.UnsatisfiedConditionException; // 导入条件不满足异常，表示条件未被满足
import com.scalar.db.io.Key; // 导入键类，用于表示主键
import com.scalar.db.storage.jdbc.JdbcService; // 导入JDBC服务类，提供底层数据库操作服务
import com.scalar.db.storage.jdbc.RdbEngineStrategy; // 导入关系数据库引擎策略接口，定义不同数据库的特定行为
import java.io.IOException; // 导入IO异常类
import java.sql.Connection; // 导入JDBC连接接口，表示数据库连接
import java.sql.SQLException; // 导入SQL异常类，表示SQL执行错误
import java.util.Arrays; // 导入数组工具类
import java.util.Collections; // 导入集合工具类
import java.util.Iterator; // 导入迭代器接口
import java.util.List; // 导入列表接口
import java.util.Optional; // 导入Optional类，用于可能为空的值
import java.util.stream.Stream; // 导入流接口，用于流式处理
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import org.junit.jupiter.params.ParameterizedTest; // 导入JUnit 5的参数化测试注解
import org.junit.jupiter.params.provider.Arguments; // 导入参数化测试的参数提供者
import org.junit.jupiter.params.provider.MethodSource; // 导入方法源注解，用于指定参数提供方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于标记需要模拟的字段
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类

public class JdbcTransactionTest { // JdbcTransaction类的单元测试类，测试基于JDBC的事务实现的各种功能
  private static final String ANY_NAMESPACE = "namespace"; // 定义任意命名空间常量，用于测试
  private static final String ANY_TABLE_NAME = "table"; // 定义任意表名常量，用于测试
  private static final String ANY_NAME_1 = "name1"; // 定义任意列名常量1，用于测试
  private static final String ANY_NAME_2 = "name2"; // 定义任意列名常量2，用于测试
  private static final String ANY_NAME_3 = "name3"; // 定义任意列名常量3，用于测试
  private static final String ANY_TEXT_1 = "text1"; // 定义任意文本值常量1，用于测试
  private static final String ANY_TEXT_2 = "text2"; // 定义任意文本值常量2，用于测试
  private static final String ANY_TEXT_3 = "text3"; // 定义任意文本值常量3，用于测试
  private static final String ANY_TEXT_4 = "text4"; // 定义任意文本值常量4，用于测试
  private static final String ANY_TX_ID = "any_id"; // 定义任意事务ID常量，用于测试

  private static final Put ANY_PUT = // 定义任意Put操作常量，用于测试
      Put.newBuilder() // 创建Put构建器
          .namespace("ns") // 设置命名空间
          .table("tbl") // 设置表名
          .partitionKey(Key.ofText("c1", "foo")) // 设置分区键
          .condition(ConditionBuilder.putIfExists()) // 设置条件为如果存在
          .build(); // 构建Put对象
  private static final Delete ANY_DELETE = // 定义任意Delete操作常量，用于测试
      Delete.newBuilder() // 创建Delete构建器
          .namespace("ns") // 设置命名空间
          .table("tbl") // 设置表名
          .partitionKey(Key.ofText("c1", "foo")) // 设置分区键
          .condition(ConditionBuilder.deleteIfExists()) // 设置条件为如果存在
          .build(); // 构建Delete对象

  private JdbcTransaction transaction; // 被测试的JdbcTransaction实例
  @Mock private JdbcService jdbcService; // 模拟的JDBC服务对象，用于模拟数据库操作
  @Mock private Connection connection; // 模拟的数据库连接对象
  @Mock private RdbEngineStrategy rdbEngineStrategy; // 模拟的关系数据库引擎策略对象

  @BeforeEach // 在每个测试方法前执行
  public void setUp() throws Exception { // 测试设置方法，初始化测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建所有标记@Mock的字段
    transaction = new JdbcTransaction(ANY_TX_ID, jdbcService, connection, rdbEngineStrategy); // 创建JdbcTransaction实例，传入事务ID、JDBC服务、连接和策略对象
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerOne_ShouldReturnScannerAndShouldReturnProperResult() // 测试获取扫描器并逐个获取结果的功能
      throws SQLException, ExecutionException, CrudException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    Result result1 = mock(Result.class); // 模拟第一个结果对象
    Result result2 = mock(Result.class); // 模拟第二个结果对象
    Result result3 = mock(Result.class); // 模拟第三个结果对象

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.one()) // 配置扫描器的one()方法行为
        .thenReturn(Optional.of(result1)) // 第一次调用返回result1
        .thenReturn(Optional.of(result2)) // 第二次调用返回result2
        .thenReturn(Optional.of(result3)) // 第三次调用返回result3
        .thenReturn(Optional.empty()); // 第四次调用返回空，表示没有更多结果

    when(jdbcService.getScanner(scan, connection, false)).thenReturn(scanner); // 配置JDBC服务返回模拟的扫描器

    // Act Assert // 执行和断言阶段
    TransactionCrudOperable.Scanner actual = transaction.getScanner(scan); // 调用事务的getScanner方法获取扫描器
    assertThat(actual.one()).hasValue(result1); // 断言第一个结果为result1
    assertThat(actual.one()).hasValue(result2); // 断言第二个结果为result2
    assertThat(actual.one()).hasValue(result3); // 断言第三个结果为result3
    assertThat(actual.one()).isEmpty(); // 断言第四次调用返回空
    actual.close(); // 关闭扫描器

    verify(jdbcService).getScanner(scan, connection, false); // 验证JDBC服务的getScanner方法被正确调用
    verify(scanner).close(); // 验证扫描器的close方法被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerAll_ShouldReturnScannerAndShouldReturnProperResults() // 测试获取扫描器并一次性获取所有结果的功能
      throws SQLException, ExecutionException, CrudException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    Result result1 = mock(Result.class); // 模拟第一个结果对象
    Result result2 = mock(Result.class); // 模拟第二个结果对象
    Result result3 = mock(Result.class); // 模拟第三个结果对象

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.all()).thenReturn(Arrays.asList(result1, result2, result3)); // 配置扫描器的all()方法返回所有结果

    when(jdbcService.getScanner(scan, connection, false)).thenReturn(scanner); // 配置JDBC服务返回模拟的扫描器

    // Act Assert // 执行和断言阶段
    TransactionCrudOperable.Scanner actual = transaction.getScanner(scan); // 调用事务的getScanner方法获取扫描器
    assertThat(actual.all()).containsExactly(result1, result2, result3); // 断言所有结果包含result1、result2、result3且顺序一致
    actual.close(); // 关闭扫描器

    verify(jdbcService).getScanner(scan, connection, false); // 验证JDBC服务的getScanner方法被正确调用
    verify(scanner).close(); // 验证扫描器的close方法被调用
  }

  @Test // 标记为测试方法
  public void getScannerAndScannerIterator_ShouldReturnScannerAndShouldReturnProperResults() // 测试获取扫描器并使用迭代器遍历结果的功能
      throws SQLException, ExecutionException, CrudException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    Result result1 = mock(Result.class); // 模拟第一个结果对象
    Result result2 = mock(Result.class); // 模拟第二个结果对象
    Result result3 = mock(Result.class); // 模拟第三个结果对象

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象
    when(scanner.one()) // 配置扫描器的one()方法行为
        .thenReturn(Optional.of(result1)) // 第一次调用返回result1
        .thenReturn(Optional.of(result2)) // 第二次调用返回result2
        .thenReturn(Optional.of(result3)) // 第三次调用返回result3
        .thenReturn(Optional.empty()); // 第四次调用返回空，表示没有更多结果

    when(jdbcService.getScanner(scan, connection, false)).thenReturn(scanner); // 配置JDBC服务返回模拟的扫描器

    // Act Assert // 执行和断言阶段
    TransactionCrudOperable.Scanner actual = transaction.getScanner(scan); // 调用事务的getScanner方法获取扫描器

    Iterator<Result> iterator = actual.iterator(); // 获取结果的迭代器
    assertThat(iterator.hasNext()).isTrue(); // 断言还有下一个元素
    assertThat(iterator.next()).isEqualTo(result1); // 断言第一个元素为result1
    assertThat(iterator.hasNext()).isTrue(); // 断言还有下一个元素
    assertThat(iterator.next()).isEqualTo(result2); // 断言第二个元素为result2
    assertThat(iterator.hasNext()).isTrue(); // 断言还有下一个元素
    assertThat(iterator.next()).isEqualTo(result3); // 断言第三个元素为result3
    assertThat(iterator.hasNext()).isFalse(); // 断言没有更多元素
    actual.close(); // 关闭扫描器

    verify(jdbcService).getScanner(scan, connection, false); // 验证JDBC服务的getScanner方法被正确调用
    verify(scanner).close(); // 验证扫描器的close方法被调用
  }

  @Test // 标记为测试方法
  public void getScanner_WhenSQLExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出SQLException时，getScanner方法应抛出CrudException
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    when(jdbcService.getScanner(scan, connection, false)).thenThrow(SQLException.class); // 配置JDBC服务抛出SQLException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.getScanner(scan)).isInstanceOf(CrudException.class); // 断言调用getScanner方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void getScanner_WhenExecutionExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出ExecutionException时，getScanner方法应抛出CrudException
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 配置异常消息
    when(jdbcService.getScanner(scan, connection, false)).thenThrow(executionException); // 配置JDBC服务抛出ExecutionException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.getScanner(scan)).isInstanceOf(CrudException.class); // 断言调用getScanner方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void
      getScannerAndScannerOne_WhenExecutionExceptionThrownByScannerOne_ShouldThrowCrudException() // 测试当扫描器的one()方法抛出ExecutionException时，应抛出CrudException
          throws SQLException, ExecutionException, CrudException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 配置异常消息
    when(scanner.one()).thenThrow(executionException); // 配置扫描器的one()方法抛出ExecutionException

    when(jdbcService.getScanner(scan, connection, false)).thenReturn(scanner); // 配置JDBC服务返回模拟的扫描器

    // Act Assert // 执行和断言阶段
    TransactionCrudOperable.Scanner actual = transaction.getScanner(scan); // 调用事务的getScanner方法获取扫描器
    assertThatThrownBy(actual::one).isInstanceOf(CrudException.class); // 断言调用扫描器的one()方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void
      getScannerAndScannerAll_WhenExecutionExceptionThrownByScannerAll_ShouldThrowCrudException() // 测试当扫描器的all()方法抛出ExecutionException时，应抛出CrudException
          throws SQLException, ExecutionException, CrudException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 配置异常消息
    when(scanner.all()).thenThrow(executionException); // 配置扫描器的all()方法抛出ExecutionException

    when(jdbcService.getScanner(scan, connection, false)).thenReturn(scanner); // 配置JDBC服务返回模拟的扫描器

    // Act Assert // 执行和断言阶段
    TransactionCrudOperable.Scanner actual = transaction.getScanner(scan); // 调用事务的getScanner方法获取扫描器
    assertThatThrownBy(actual::all).isInstanceOf(CrudException.class); // 断言调用扫描器的all()方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void
      getScannerAndScannerClose_WhenIOExceptionThrownByScannerClose_ShouldThrowCrudException() // 测试当扫描器的close()方法抛出IOException时，应抛出CrudException
          throws SQLException, ExecutionException, CrudException, IOException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Scan scan = // 创建扫描操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText("p1", "val")) // 设置分区键
            .build(); // 构建Scan对象

    Scanner scanner = mock(Scanner.class); // 模拟扫描器对象

    IOException ioException = mock(IOException.class); // 模拟IO异常对象
    when(ioException.getMessage()).thenReturn("error"); // 配置异常消息
    doThrow(ioException).when(scanner).close(); // 配置扫描器的close()方法抛出IOException

    when(jdbcService.getScanner(scan, connection, false)).thenReturn(scanner); // 配置JDBC服务返回模拟的扫描器

    // Act Assert // 执行和断言阶段
    TransactionCrudOperable.Scanner actual = transaction.getScanner(scan); // 调用事务的getScanner方法获取扫描器
    assertThatThrownBy(actual::close).isInstanceOf(CrudException.class); // 断言调用扫描器的close()方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void put_putDoesNotSucceed_shouldThrowUnsatisfiedConditionException() // 测试当Put操作不成功时，应抛出UnsatisfiedConditionException
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    when(jdbcService.put(any(), any())).thenReturn(false); // 配置JDBC服务的put方法返回false，表示操作失败

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.put(ANY_PUT)) // 断言调用put方法抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class); // 断言抛出的异常类型为UnsatisfiedConditionException
    verify(jdbcService).put(ANY_PUT, connection); // 验证JDBC服务的put方法被正确调用
  }

  @Test // 标记为测试方法
  public void put_putSucceed_shouldThrowUnsatisfiedConditionException() // 测试当Put操作成功时，不应抛出异常（注意：方法名可能有误，应为shouldNotThrow）
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    when(jdbcService.put(any(), any())).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> transaction.put(ANY_PUT)).doesNotThrowAnyException(); // 断言调用put方法不抛出任何异常
    verify(jdbcService).put(ANY_PUT, connection); // 验证JDBC服务的put方法被正确调用
  }

  @Test // 标记为测试方法
  public void delete_deleteDoesNotSucceed_shouldThrowUnsatisfiedConditionException() // 测试当Delete操作不成功时，应抛出UnsatisfiedConditionException
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    when(jdbcService.delete(any(), any())).thenReturn(false); // 配置JDBC服务的delete方法返回false，表示操作失败

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.delete(ANY_DELETE)) // 断言调用delete方法抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class); // 断言抛出的异常类型为UnsatisfiedConditionException
    verify(jdbcService).delete(ANY_DELETE, connection); // 验证JDBC服务的delete方法被正确调用
  }

  @Test // 标记为测试方法
  public void delete_deleteSucceed_shouldThrowUnsatisfiedConditionException() // 测试当Delete操作成功时，不应抛出异常（注意：方法名可能有误，应为shouldNotThrow）
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    when(jdbcService.delete(any(), any())).thenReturn(true); // 配置JDBC服务的delete方法返回true，表示操作成功

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> transaction.delete(ANY_DELETE)).doesNotThrowAnyException(); // 断言调用delete方法不抛出任何异常
    verify(jdbcService).delete(ANY_DELETE, connection); // 验证JDBC服务的delete方法被正确调用
  }

  @ParameterizedTest // 标记为参数化测试
  @MethodSource("provideConditionalPuts") // 指定参数提供方法
  public void put_unsatisfiedConditionExceptionThrown_shouldContainsAppropriateMessage( // 测试当Put操作抛出UnsatisfiedConditionException时，异常消息应包含适当信息
      MutationCondition condition, String exceptionMessage) // 参数：条件和预期的异常消息
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    when(jdbcService.put(any(), any())).thenReturn(false); // 配置JDBC服务的put方法返回false，表示操作失败
    Put put1 = Put.newBuilder(ANY_PUT).condition(condition).build(); // 基于ANY_PUT创建新的Put对象，并设置条件

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.put(put1)) // 断言调用put方法抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class) // 断言异常类型为UnsatisfiedConditionException
        .hasMessageContaining(ANY_TX_ID) // 断言异常消息包含事务ID
        .hasMessageContaining(exceptionMessage); // 断言异常消息包含预期的异常消息
    verify(jdbcService).put(put1, connection); // 验证JDBC服务的put方法被正确调用
  }

  private static Stream<Arguments> provideConditionalPuts() { // 提供条件Put操作的测试参数
    return Stream.of( // 返回参数流
        Arguments.of( // 第一个参数集
            ConditionBuilder.putIf(ConditionBuilder.column("c1").isNullText()).build(), // PutIf条件：c1列为空
            "The PutIf condition of the Put operation is not satisfied. Targeting column(s): [c1]"), // 预期异常消息
        Arguments.of( // 第二个参数集
            ConditionBuilder.putIf(ConditionBuilder.column("c1").isNullText()) // PutIf条件：c1列为空且c2列等于'a'
                .and(ConditionBuilder.column("c2").isEqualToText("a"))
                .build(),
            "The PutIf condition of the Put operation is not satisfied. Targeting column(s): [c1, c2]"), // 预期异常消息
        Arguments.of( // 第三个参数集
            ConditionBuilder.putIfExists(), // PutIfExists条件
            "The PutIfExists condition of the Put operation is not satisfied. Targeting column(s): null"), // 预期异常消息
        Arguments.of( // 第四个参数集
            ConditionBuilder.putIfNotExists(), // PutIfNotExists条件
            "The PutIfNotExists condition of the Put operation is not satisfied. Targeting column(s): null")); // 预期异常消息
  }

  @ParameterizedTest // 标记为参数化测试
  @MethodSource("provideConditionalDeletes") // 指定参数提供方法
  public void delete_whenUnsatisfiedConditionExceptionThrown_shouldContainsAppropriateMessage( // 测试当Delete操作抛出UnsatisfiedConditionException时，异常消息应包含适当信息
      MutationCondition condition, String exceptionMessage) // 参数：条件和预期的异常消息
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    when(jdbcService.delete(any(), any())).thenReturn(false); // 配置JDBC服务的delete方法返回false，表示操作失败
    Delete delete1 = Delete.newBuilder(ANY_DELETE).condition(condition).build(); // 基于ANY_DELETE创建新的Delete对象，并设置条件

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.delete(delete1)) // 断言调用delete方法抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class) // 断言异常类型为UnsatisfiedConditionException
        .hasMessageContaining(ANY_TX_ID) // 断言异常消息包含事务ID
        .hasMessageContaining(exceptionMessage); // 断言异常消息包含预期的异常消息
    verify(jdbcService).delete(delete1, connection); // 验证JDBC服务的delete方法被正确调用
  }

  private static Stream<Arguments> provideConditionalDeletes() { // 提供条件Delete操作的测试参数
    return Stream.of( // 返回参数流
        Arguments.of( // 第一个参数集
            ConditionBuilder.deleteIf(ConditionBuilder.column("c1").isNullText()).build(), // DeleteIf条件：c1列为空
            "The DeleteIf condition of the Delete operation is not satisfied. Targeting column(s): [c1]"), // 预期异常消息
        Arguments.of( // 第二个参数集
            ConditionBuilder.deleteIf(ConditionBuilder.column("c1").isNullText()) // DeleteIf条件：c1列为空且c2列等于'a'
                .and(ConditionBuilder.column("c2").isEqualToText("a"))
                .build(),
            "The DeleteIf condition of the Delete operation is not satisfied. Targeting column(s): [c1, c2]"), // 预期异常消息
        Arguments.of( // 第三个参数集
            ConditionBuilder.deleteIfExists(), // DeleteIfExists条件
            "The DeleteIfExists condition of the Delete operation is not satisfied. Targeting column(s): null")); // 预期异常消息
  }

  @Test // 标记为测试方法
  public void insert_InsertGiven_WhenRecordDoesNotExist_ShouldCallJdbcServiceProperly() // 测试当记录不存在时，Insert操作应正确调用JDBC服务
      throws CrudException, ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Insert insert = // 创建插入操作
        Insert.newBuilder() // 创建Insert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Put expectedPut = // 创建预期的Put对象（Insert内部会转换为带putIfNotExists条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为putIfNotExists
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功

    // Act // 执行阶段
    transaction.insert(insert); // 调用事务的insert方法

    // Assert // 断言阶段
    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用，参数为预期的Put对象
  }

  @Test // 标记为测试方法
  public void insert_InsertGiven_WhenRecordExists_ShouldThrowCrudConflictException() // 测试当记录已存在时，Insert操作应抛出CrudConflictException
      throws ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Insert insert = // 创建插入操作
        Insert.newBuilder() // 创建Insert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Put expectedPut = // 创建预期的Put对象（Insert内部会转换为带putIfNotExists条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为putIfNotExists
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(false); // 配置JDBC服务的put方法返回false，表示条件不满足

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.insert(insert)).isInstanceOf(CrudConflictException.class); // 断言调用insert方法抛出CrudConflictException

    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用
  }

  @Test // 标记为测试方法
  public void insert_InsertGiven_WhenSQLExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出SQLException时，Insert操作应抛出CrudException
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Insert insert = // 创建插入操作
        Insert.newBuilder() // 创建Insert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Put put = // 创建Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为putIfNotExists
            .build(); // 构建Put对象

    when(jdbcService.put(put, connection)).thenThrow(SQLException.class); // 配置JDBC服务的put方法抛出SQLException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.insert(insert)).isInstanceOf(CrudException.class); // 断言调用insert方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void
      insert_InsertGiven_WhenExecutionExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出ExecutionException时，Insert操作应抛出CrudException
          throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Insert insert = // 创建插入操作
        Insert.newBuilder() // 创建Insert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Put put = // 创建Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为putIfNotExists
            .build(); // 构建Put对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 配置异常消息
    when(jdbcService.put(put, connection)).thenThrow(executionException); // 配置JDBC服务的put方法抛出ExecutionException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.insert(insert)).isInstanceOf(CrudException.class); // 断言调用insert方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void upsert_UpsertGiven_ShouldCallJdbcServiceProperly() // 测试Upsert操作应正确调用JDBC服务
      throws CrudException, ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Upsert upsert = // 创建更新或插入操作
        Upsert.newBuilder() // 创建Upsert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象
    Put expectedPut = // 创建预期的Put对象（Upsert内部会转换为不带条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功

    // Act // 执行阶段
    transaction.upsert(upsert); // 调用事务的upsert方法

    // Assert // 断言阶段
    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用，参数为预期的Put对象
  }

  @Test // 标记为测试方法
  public void upsert_UpsertGiven_WhenSQLExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出SQLException时，Upsert操作应抛出CrudException
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Upsert upsert = // 创建更新或插入操作
        Upsert.newBuilder() // 创建Upsert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象
    Put put = // 创建Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象

    when(jdbcService.put(put, connection)).thenThrow(SQLException.class); // 配置JDBC服务的put方法抛出SQLException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.upsert(upsert)).isInstanceOf(CrudException.class); // 断言调用upsert方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void
      upsert_UpsertGiven_WhenExecutionExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出ExecutionException时，Upsert操作应抛出CrudException
          throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Upsert upsert = // 创建更新或插入操作
        Upsert.newBuilder() // 创建Upsert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象
    Put put = // 创建Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 配置异常消息
    when(jdbcService.put(put, connection)).thenThrow(executionException); // 配置JDBC服务的put方法抛出ExecutionException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.upsert(upsert)).isInstanceOf(CrudException.class); // 断言调用upsert方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void update_UpdateWithoutConditionGiven_WhenRecordExists_ShouldCallJdbcServiceProperly() // 测试当记录存在时，不带条件的Update操作应正确调用JDBC服务
      throws CrudException, ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Put expectedPut = // 创建预期的Put对象（无条件的Update内部会转换为带putIfExists条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功

    // Act // 执行阶段
    transaction.update(update); // 调用事务的update方法

    // Assert // 断言阶段
    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用，参数为预期的Put对象
  }

  @Test // 标记为测试方法
  public void update_UpdateWithoutConditionGiven_WhenRecordDoesNotExist_ShouldDoNothing() // 测试当记录不存在时，不带条件的Update操作应该什么都不做
      throws ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Put expectedPut = // 创建预期的Put对象（无条件的Update内部会转换为带putIfExists条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(false); // 配置JDBC服务的put方法返回false，表示记录不存在

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> transaction.update(update)).doesNotThrowAnyException(); // 断言调用update方法不抛出任何异常

    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用
  }

  @Test // 标记为测试方法
  public void
      update_UpdateWithUpdateIfConditionGiven_WhenConditionSatisfied_ShouldCallJdbcServiceProperly() // 测试当UpdateIf条件满足时，带条件的Update操作应正确调用JDBC服务
          throws CrudException, ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition( // 设置条件
                ConditionBuilder.updateIf( // 使用updateIf条件
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 条件：c3列等于text3（更新前的值）
                    .build())
            .build(); // 构建Update对象
    Put expectedPut = // 创建预期的Put对象（带UpdateIf条件的Update内部会转换为带putIf条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 条件：c3列等于text3（更新前的值）
                    .build())
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功

    // Act // 执行阶段
    transaction.update(update); // 调用事务的update方法

    // Assert // 断言阶段
    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用，参数为预期的Put对象
  }

  @Test // 标记为测试方法
  public void
      update_UpdateWithUpdateIfExistsConditionGiven_WhenConditionSatisfied_ShouldCallJdbcServiceProperly() // 测试当UpdateIfExists条件满足时，带条件的Update操作应正确调用JDBC服务
          throws CrudException, ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition(ConditionBuilder.updateIfExists()) // 设置条件为updateIfExists
            .build(); // 构建Update对象
    Put expectedPut = // 创建预期的Put对象（带UpdateIfExists条件的Update内部会转换为带putIfExists条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功

    // Act // 执行阶段
    transaction.update(update); // 调用事务的update方法

    // Assert // 断言阶段
    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用，参数为预期的Put对象
  }

  @Test // 标记为测试方法
  public void
      update_UpdateWithUpdateIfConditionGiven_WhenConditionNotSatisfied_ShouldThrowUnsatisfiedConditionException() // 测试当UpdateIf条件不满足时，带条件的Update操作应抛出UnsatisfiedConditionException
          throws ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition( // 设置条件
                ConditionBuilder.updateIf( // 使用updateIf条件
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 条件：c3列等于text3（更新前的值）
                    .build())
            .build(); // 构建Update对象
    Put expectedPut = // 创建预期的Put对象（带UpdateIf条件的Update内部会转换为带putIf条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition( // 设置条件
                ConditionBuilder.putIf( // 使用putIf条件
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 条件：c3列等于text3（更新前的值）
                    .build())
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(false); // 配置JDBC服务的put方法返回false，表示条件不满足

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.update(update)) // 断言调用update方法抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class); // 断言抛出的异常类型为UnsatisfiedConditionException

    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用
  }

  @Test // 标记为测试方法
  public void
      update_UpdateWithUpdateIfExistsConditionGiven_WhenConditionNotSatisfied_ShouldThrowUnsatisfiedConditionException() // 测试当UpdateIfExists条件不满足时，带条件的Update操作应抛出UnsatisfiedConditionException
          throws ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition(ConditionBuilder.updateIfExists()) // 设置条件为updateIfExists
            .build(); // 构建Update对象
    Put expectedPut = // 创建预期的Put对象（带UpdateIfExists条件的Update内部会转换为带putIfExists条件的Put）
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置文本值为text4（更新后的值）
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    when(jdbcService.put(expectedPut, connection)).thenReturn(false); // 配置JDBC服务的put方法返回false，表示条件不满足

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.update(update)) // 断言调用update方法抛出异常
        .isInstanceOf(UnsatisfiedConditionException.class); // 断言抛出的异常类型为UnsatisfiedConditionException

    verify(jdbcService).put(expectedPut, connection); // 验证JDBC服务的put方法被正确调用
  }

  @Test // 标记为测试方法
  public void update_UpdateGiven_WhenSQLExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出SQLException时，Update操作应抛出CrudException
      throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Put put = // 创建Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    when(jdbcService.put(put, connection)).thenThrow(SQLException.class); // 配置JDBC服务的put方法抛出SQLException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.update(update)).isInstanceOf(CrudException.class); // 断言调用update方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void
      update_UpdateGiven_WhenExecutionExceptionThrownByJdbcService_ShouldThrowCrudException() // 测试当JDBC服务抛出ExecutionException时，Update操作应抛出CrudException
          throws SQLException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Update update = // 创建更新操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Put put = // 创建Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    ExecutionException executionException = mock(ExecutionException.class); // 模拟执行异常对象
    when(executionException.getMessage()).thenReturn("error"); // 配置异常消息
    when(jdbcService.put(put, connection)).thenThrow(executionException); // 配置JDBC服务的put方法抛出ExecutionException

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.update(update)).isInstanceOf(CrudException.class); // 断言调用update方法抛出CrudException
  }

  @Test // 标记为测试方法
  public void mutate_MutationsGiven_ShouldCallJdbcServiceProperly() // 测试mutate操作应正确调用JDBC服务
      throws CrudException, ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Put put = // 创建Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象
    Insert insert = // 创建Insert操作
        Insert.newBuilder() // 创建Insert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Upsert upsert = // 创建Upsert操作
        Upsert.newBuilder() // 创建Upsert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象
    Update update = // 创建Update操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Delete delete = // 创建Delete操作
        Delete.newBuilder() // 创建Delete构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .build(); // 构建Delete对象

    Put expectedPutFromInsert = // 创建从Insert转换的预期Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为putIfNotExists
            .build(); // 构建Put对象
    Put expectedPutFromUpsert = // 创建从Upsert转换的预期Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象
    Put expectedPutFromUpdate = // 创建从Update转换的预期Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    when(jdbcService.put(put, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.put(expectedPutFromInsert, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.put(expectedPutFromUpsert, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.put(expectedPutFromUpdate, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.delete(delete, connection)).thenReturn(true); // 配置JDBC服务的delete方法返回true，表示操作成功

    // Act // 执行阶段
    transaction.mutate(Arrays.asList(put, insert, upsert, update, delete)); // 调用事务的mutate方法，传入多个操作

    // Assert // 断言阶段
    verify(jdbcService).put(put, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).put(expectedPutFromInsert, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).put(expectedPutFromUpsert, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).put(expectedPutFromUpdate, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).delete(delete, connection); // 验证JDBC服务的delete方法被正确调用
  }

  @Test // 标记为测试方法
  public void mutate_EmptyMutationsGiven_ShouldThrowIllegalArgumentException() // 测试当传入空的变更列表时，mutate操作应抛出IllegalArgumentException
      throws Exception { // 声明可能抛出的异常
    // Arrange // 准备阶段
    // 无需准备，直接测试空列表情况

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.mutate(Collections.emptyList())) // 断言调用mutate方法传入空列表抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  @Test // 标记为测试方法
  public void batch_OperationsGiven_ShouldCallJdbcServiceProperly() // 测试batch操作应正确调用JDBC服务
      throws CrudException, ExecutionException, SQLException { // 声明可能抛出的异常
    // Arrange // 准备阶段
    Get get = // 创建Get操作
        Get.newBuilder() // 创建Get构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .build(); // 构建Get对象
    Scan scan = // 创建Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .build(); // 构建Scan对象
    Put put = // 创建Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象
    Insert insert = // 创建Insert操作
        Insert.newBuilder() // 创建Insert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Insert对象
    Upsert upsert = // 创建Upsert操作
        Upsert.newBuilder() // 创建Upsert构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Upsert对象
    Update update = // 创建Update操作
        Update.newBuilder() // 创建Update构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Update对象
    Delete delete = // 创建Delete操作
        Delete.newBuilder() // 创建Delete构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .build(); // 构建Delete对象

    Result result1 = mock(Result.class); // 模拟第一个结果对象
    Result result2 = mock(Result.class); // 模拟第二个结果对象
    Result result3 = mock(Result.class); // 模拟第三个结果对象

    Put expectedPutFromInsert = // 创建从Insert转换的预期Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为putIfNotExists
            .build(); // 构建Put对象
    Put expectedPutFromUpsert = // 创建从Upsert转换的预期Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_3)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .build(); // 构建Put对象
    Put expectedPutFromUpdate = // 创建从Update转换的预期Put对象
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_4)) // 设置分区键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置文本值
            .condition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .build(); // 构建Put对象

    when(jdbcService.get(get, connection)).thenReturn(Optional.of(result1)); // 配置JDBC服务的get方法返回result1
    when(jdbcService.scan(scan, connection)).thenReturn(Arrays.asList(result2, result3)); // 配置JDBC服务的scan方法返回result2和result3
    when(jdbcService.put(put, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.put(expectedPutFromInsert, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.put(expectedPutFromUpsert, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.put(expectedPutFromUpdate, connection)).thenReturn(true); // 配置JDBC服务的put方法返回true，表示操作成功
    when(jdbcService.delete(delete, connection)).thenReturn(true); // 配置JDBC服务的delete方法返回true，表示操作成功

    // Act // 执行阶段
    List<CrudOperable.BatchResult> results = // 调用事务的batch方法，传入多个操作
        transaction.batch(Arrays.asList(get, scan, put, insert, upsert, update, delete)); // 获取批量操作的结果列表

    // Assert // 断言阶段
    verify(jdbcService).get(get, connection); // 验证JDBC服务的get方法被正确调用
    verify(jdbcService).scan(scan, connection); // 验证JDBC服务的scan方法被正确调用
    verify(jdbcService).put(put, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).put(expectedPutFromInsert, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).put(expectedPutFromUpsert, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).put(expectedPutFromUpdate, connection); // 验证JDBC服务的put方法被正确调用
    verify(jdbcService).delete(delete, connection); // 验证JDBC服务的delete方法被正确调用
    assertThat(results).hasSize(7); // 断言结果列表包含7个结果
    assertThat(results.get(0).getType()).isEqualTo(CrudOperable.BatchResult.Type.GET); // 断言第一个结果的类型为GET
    assertThat(results.get(0).getGetResult()).hasValue(result1); // 断言第一个结果的Get结果为result1
    assertThat(results.get(1).getType()).isEqualTo(CrudOperable.BatchResult.Type.SCAN); // 断言第二个结果的类型为SCAN
    assertThat(results.get(1).getScanResult()).containsExactly(result2, result3); // 断言第二个结果的Scan结果包含result2和result3
    assertThat(results.get(2).getType()).isEqualTo(CrudOperable.BatchResult.Type.PUT); // 断言第三个结果的类型为PUT
    assertThat(results.get(3).getType()).isEqualTo(CrudOperable.BatchResult.Type.INSERT); // 断言第四个结果的类型为INSERT
    assertThat(results.get(4).getType()).isEqualTo(CrudOperable.BatchResult.Type.UPSERT); // 断言第五个结果的类型为UPSERT
    assertThat(results.get(5).getType()).isEqualTo(CrudOperable.BatchResult.Type.UPDATE); // 断言第六个结果的类型为UPDATE
    assertThat(results.get(6).getType()).isEqualTo(CrudOperable.BatchResult.Type.DELETE); // 断言第七个结果的类型为DELETE
  }

  @Test // 标记为测试方法
  public void batch_EmptyOperationsGiven_ShouldThrowIllegalArgumentException() // 测试当传入空的操作列表时，batch操作应抛出IllegalArgumentException
      throws Exception { // 声明可能抛出的异常
    // Arrange // 准备阶段
    // 无需准备，直接测试空列表情况

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> transaction.batch(Collections.emptyList())) // 断言调用batch方法传入空列表抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }
} // 类结束括号