package com.scalar.db.common; // 定义测试类所在的包路径，位于common模块下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言，用于验证代码块执行是否抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言，用于验证方法调用是否抛出预期异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.CrudOperable.BatchResult; // 导入批量操作结果接口，用于表示批量操作的执行结果
import com.scalar.db.api.Delete; // 导入删除操作接口，用于表示删除数据的操作
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口，表示底层的事务对象
import com.scalar.db.api.Get; // 导入获取操作接口，用于表示获取单条数据的操作
import com.scalar.db.api.Insert; // 导入插入操作接口，用于表示插入数据的操作
import com.scalar.db.api.Mutation; // 导入变更操作接口，是Put、Insert、Update、Delete等变更操作的父接口
import com.scalar.db.api.Operation; // 导入操作接口，是所有数据库操作（Get、Scan、Put等）的父接口
import com.scalar.db.api.Put; // 导入Put操作接口，用于表示插入或更新数据的操作
import com.scalar.db.api.Result; // 导入结果接口，用于表示查询返回的数据记录
import com.scalar.db.api.Scan; // 导入扫描操作接口，用于表示扫描多条数据的操作
import com.scalar.db.api.TransactionCrudOperable.Scanner; // 导入事务扫描器接口，用于流式地读取扫描结果
import com.scalar.db.api.Update; // 导入更新操作接口，用于表示更新数据的操作
import com.scalar.db.api.Upsert; // 导入Upsert操作接口，用于表示插入或更新数据的操作
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD异常类，用于表示CRUD操作执行时发生的异常
import java.util.Arrays; // 导入Java数组工具类，用于创建和操作数组
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的空集合
import java.util.List; // 导入Java列表接口，用于表示有序的元素集合
import java.util.Optional; // 导入Java Optional类，用于包装可能为null的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法执行前执行初始化操作
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mockito注解

public class ReadOnlyDistributedTransactionTest { // 定义只读分布式事务的测试类，用于验证ReadOnlyDistributedTransaction的行为是否符合预期

  private static final String TRANSACTION_ID = "test-tx-id"; // 定义测试用的事务ID常量，用于在测试中标识事务

  @Mock private DistributedTransaction transaction; // 使用Mock注解创建DistributedTransaction的模拟对象，用于模拟底层事务的行为

  private ReadOnlyDistributedTransaction readOnlyTransaction; // 声明被测试的ReadOnlyDistributedTransaction对象，将在setUp方法中初始化

  @BeforeEach // 使用BeforeEach注解标记此方法，在每个测试方法执行前都会调用
  public void setUp() throws Exception { // 定义测试前的初始化方法，用于准备测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动创建所有@Mock标注的模拟对象

    when(transaction.getId()).thenReturn(TRANSACTION_ID); // 设置模拟事务对象的行为，当调用getId()方法时返回预定义的事务ID
    readOnlyTransaction = new ReadOnlyDistributedTransaction(transaction); // 创建被测试的ReadOnlyDistributedTransaction对象，传入模拟的事务对象
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void get_ShouldDelegateToUnderlyingTransaction() throws CrudException { // 测试get方法应该委托给底层事务执行
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Get get = mock(Get.class); // 创建Get操作的模拟对象
    Optional<Result> expected = Optional.of(mock(Result.class)); // 创建预期的返回结果，包含一个模拟的Result对象
    when(transaction.get(get)).thenReturn(expected); // 设置模拟事务的行为，当调用get方法时返回预期的结果

    // Act // 执行阶段：调用被测试的方法
    Optional<Result> actual = readOnlyTransaction.get(get); // 调用只读事务的get方法，传入模拟的Get操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言实际返回的结果与预期结果相等
    verify(transaction).get(get); // 验证底层事务的get方法被调用了一次，且传入了正确的参数
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void scan_ShouldDelegateToUnderlyingTransaction() throws CrudException { // 测试scan方法应该委托给底层事务执行
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Scan scan = mock(Scan.class); // 创建Scan操作的模拟对象
    List<Result> expected = Arrays.asList(mock(Result.class), mock(Result.class)); // 创建预期的返回结果列表，包含两个模拟的Result对象
    when(transaction.scan(scan)).thenReturn(expected); // 设置模拟事务的行为，当调用scan方法时返回预期的结果列表

    // Act // 执行阶段：调用被测试的方法
    List<Result> actual = readOnlyTransaction.scan(scan); // 调用只读事务的scan方法，传入模拟的Scan操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言实际返回的结果列表与预期结果列表相等
    verify(transaction).scan(scan); // 验证底层事务的scan方法被调用了一次，且传入了正确的参数
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void getScanner_ShouldDelegateToUnderlyingTransaction() throws CrudException { // 测试getScanner方法应该委托给底层事务执行
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Scan scan = mock(Scan.class); // 创建Scan操作的模拟对象
    Scanner expected = mock(Scanner.class); // 创建预期的Scanner模拟对象
    when(transaction.getScanner(scan)).thenReturn(expected); // 设置模拟事务的行为，当调用getScanner方法时返回预期的Scanner对象

    // Act // 执行阶段：调用被测试的方法
    Scanner actual = readOnlyTransaction.getScanner(scan); // 调用只读事务的getScanner方法，传入模拟的Scan操作

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言实际返回的Scanner对象与预期对象相等
    verify(transaction).getScanner(scan); // 验证底层事务的getScanner方法被调用了一次，且传入了正确的参数
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void put_ShouldThrowIllegalStateException() { // 测试put方法应该抛出IllegalStateException异常，因为只读事务不允许修改操作
    // Arrange // 准备阶段：设置测试数据
    Put put = mock(Put.class); // 创建Put操作的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.put(put)) // 使用AssertJ验证调用put方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void put_WithList_ShouldThrowIllegalStateException() { // 测试批量put方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    @SuppressWarnings("unchecked") // 抑制类型转换的警告，因为mock返回的是原始类型
    List<Put> puts = (List<Put>) mock(List.class); // 创建Put列表的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.put(puts)) // 使用AssertJ验证调用批量put方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void insert_ShouldThrowIllegalStateException() { // 测试insert方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Insert insert = mock(Insert.class); // 创建Insert操作的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.insert(insert)) // 使用AssertJ验证调用insert方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void upsert_ShouldThrowIllegalStateException() { // 测试upsert方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Upsert upsert = mock(Upsert.class); // 创建Upsert操作的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.upsert(upsert)) // 使用AssertJ验证调用upsert方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void update_ShouldThrowIllegalStateException() { // 测试update方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Update update = mock(Update.class); // 创建Update操作的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.update(update)) // 使用AssertJ验证调用update方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void delete_ShouldThrowIllegalStateException() { // 测试delete方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Delete delete = mock(Delete.class); // 创建Delete操作的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.delete(delete)) // 使用AssertJ验证调用delete方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void delete_WithList_ShouldThrowIllegalStateException() { // 测试批量delete方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    @SuppressWarnings("unchecked") // 抑制类型转换的警告，因为mock返回的是原始类型
    List<Delete> deletes = (List<Delete>) mock(List.class); // 创建Delete列表的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.delete(deletes)) // 使用AssertJ验证调用批量delete方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void mutate_ShouldThrowIllegalStateException() { // 测试mutate方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    @SuppressWarnings("unchecked") // 抑制类型转换的警告，因为mock返回的是原始类型
    List<Mutation> mutations = (List<Mutation>) mock(List.class); // 创建Mutation列表的模拟对象

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.mutate(mutations)) // 使用AssertJ验证调用mutate方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithPut_ShouldThrowIllegalStateException() { // 测试包含Put操作的batch方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Put put = mock(Put.class); // 创建Put操作的模拟对象
    List<Operation> operations = Collections.singletonList(put); // 创建只包含Put操作的列表

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.batch(operations)) // 使用AssertJ验证调用batch方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithInsert_ShouldThrowIllegalStateException() { // 测试包含Insert操作的batch方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Insert insert = mock(Insert.class); // 创建Insert操作的模拟对象
    List<Operation> operations = Collections.singletonList(insert); // 创建只包含Insert操作的列表

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.batch(operations)) // 使用AssertJ验证调用batch方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithUpsert_ShouldThrowIllegalStateException() { // 测试包含Upsert操作的batch方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Upsert upsert = mock(Upsert.class); // 创建Upsert操作的模拟对象
    List<Operation> operations = Collections.singletonList(upsert); // 创建只包含Upsert操作的列表

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.batch(operations)) // 使用AssertJ验证调用batch方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithUpdate_ShouldThrowIllegalStateException() { // 测试包含Update操作的batch方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Update update = mock(Update.class); // 创建Update操作的模拟对象
    List<Operation> operations = Collections.singletonList(update); // 创建只包含Update操作的列表

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.batch(operations)) // 使用AssertJ验证调用batch方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithDelete_ShouldThrowIllegalStateException() { // 测试包含Delete操作的batch方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Delete delete = mock(Delete.class); // 创建Delete操作的模拟对象
    List<Operation> operations = Collections.singletonList(delete); // 创建只包含Delete操作的列表

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.batch(operations)) // 使用AssertJ验证调用batch方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithMixedOperationsIncludingMutation_ShouldThrowIllegalStateException() { // 测试包含混合操作（包括变更操作）的batch方法应该抛出IllegalStateException异常
    // Arrange // 准备阶段：设置测试数据
    Get get = mock(Get.class); // 创建Get操作的模拟对象，这是只读操作
    Put put = mock(Put.class); // 创建Put操作的模拟对象，这是变更操作
    List<Operation> operations = Arrays.asList(get, put); // 创建包含Get和Put操作的混合列表

    // Act Assert // 执行和断言阶段：验证方法调用是否抛出预期的异常
    assertThatThrownBy(() -> readOnlyTransaction.batch(operations)) // 使用AssertJ验证调用batch方法时抛出异常
        .isInstanceOf(IllegalStateException.class) // 断言抛出的异常类型是IllegalStateException
        .hasMessageContaining("Mutations are not allowed in read-only transactions") // 断言异常消息包含"只读事务中不允许变更操作"的提示
        .hasMessageContaining(TRANSACTION_ID); // 断言异常消息包含事务ID，便于问题定位
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithOnlyReadOperations_ShouldDelegateToUnderlyingTransaction() // 测试只包含只读操作的batch方法应该委托给底层事务执行
      throws CrudException { // 声明方法可能抛出CrudException异常
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    Get get = mock(Get.class); // 创建Get操作的模拟对象
    Scan scan = mock(Scan.class); // 创建Scan操作的模拟对象
    List<Operation> operations = Arrays.asList(get, scan); // 创建只包含只读操作的列表
    @SuppressWarnings("unchecked") // 抑制类型转换的警告，因为mock返回的是原始类型
    List<BatchResult> expected = (List<BatchResult>) mock(List.class); // 创建预期的批量结果模拟对象
    when(transaction.batch(any())).thenReturn(expected); // 设置模拟事务的行为，当调用batch方法时返回预期的结果

    // Act // 执行阶段：调用被测试的方法
    List<BatchResult> actual = readOnlyTransaction.batch(operations); // 调用只读事务的batch方法，传入只读操作列表

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言实际返回的结果列表与预期结果列表相等
    verify(transaction).batch(operations); // 验证底层事务的batch方法被调用了一次，且传入了正确的参数
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void batch_WithEmptyOperations_ShouldDelegateToUnderlyingTransaction() // 测试空操作列表的batch方法应该委托给底层事务执行
      throws CrudException { // 声明方法可能抛出CrudException异常
    // Arrange // 准备阶段：设置测试数据和模拟对象的行为
    List<Operation> operations = Collections.emptyList(); // 创建空的操作列表
    @SuppressWarnings("unchecked") // 抑制类型转换的警告，因为mock返回的是原始类型
    List<BatchResult> expected = (List<BatchResult>) mock(List.class); // 创建预期的批量结果模拟对象
    when(transaction.batch(any())).thenReturn(expected); // 设置模拟事务的行为，当调用batch方法时返回预期的结果

    // Act // 执行阶段：调用被测试的方法
    List<BatchResult> actual = readOnlyTransaction.batch(operations); // 调用只读事务的batch方法，传入空操作列表

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言实际返回的结果列表与预期结果列表相等
    verify(transaction).batch(operations); // 验证底层事务的batch方法被调用了一次，且传入了正确的参数
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void commit_ShouldDelegateToUnderlyingTransaction() { // 测试commit方法应该委托给底层事务执行
    // Act Assert // 执行和断言阶段：验证方法调用是否正常执行且委托给了底层事务
    assertThatCode(() -> readOnlyTransaction.commit()).doesNotThrowAnyException(); // 验证调用commit方法不会抛出任何异常
    assertThatCode(() -> verify(transaction).commit()).doesNotThrowAnyException(); // 验证底层事务的commit方法被调用了一次
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void rollback_ShouldDelegateToUnderlyingTransaction() { // 测试rollback方法应该委托给底层事务执行
    // Act Assert // 执行和断言阶段：验证方法调用是否正常执行且委托给了底层事务
    assertThatCode(() -> readOnlyTransaction.rollback()).doesNotThrowAnyException(); // 验证调用rollback方法不会抛出任何异常
    assertThatCode(() -> verify(transaction).rollback()).doesNotThrowAnyException(); // 验证底层事务的rollback方法被调用了一次
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void abort_ShouldDelegateToUnderlyingTransaction() { // 测试abort方法应该委托给底层事务执行
    // Act Assert // 执行和断言阶段：验证方法调用是否正常执行且委托给了底层事务
    assertThatCode(() -> readOnlyTransaction.abort()).doesNotThrowAnyException(); // 验证调用abort方法不会抛出任何异常
    assertThatCode(() -> verify(transaction).abort()).doesNotThrowAnyException(); // 验证底层事务的abort方法被调用了一次
  }

  @Test // 使用Test注解标记此方法为测试方法
  public void getId_ShouldReturnTransactionId() { // 测试getId方法应该返回正确的事务ID
    // Act // 执行阶段：调用被测试的方法
    String actual = readOnlyTransaction.getId(); // 调用只读事务的getId方法获取事务ID

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual).isEqualTo(TRANSACTION_ID); // 断言返回的事务ID与预期的事务ID相等
  }
} // 类定义结束