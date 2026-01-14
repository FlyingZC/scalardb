package com.scalar.db.common; // 定义测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言静态方法，用于验证异常抛出
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.TwoPhaseCommitTransaction; // 导入两阶段提交事务接口
import com.scalar.db.api.TwoPhaseCommitTransactionManager; // 导入两阶段提交事务管理器接口
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟字段
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mock注解

public class ActiveTransactionManagedTwoPhaseCommitTransactionManagerTest { // 测试类：用于测试ActiveTransactionManagedTwoPhaseCommitTransactionManager类的功能，该类负责管理活跃的两阶段提交事务

  @Mock private TwoPhaseCommitTransactionManager wrappedTransactionManager; // 使用Mock注解创建被包装的事务管理器模拟对象，用于模拟底层事务管理器的行为

  private ActiveTransactionManagedTwoPhaseCommitTransactionManager transactionManager; // 声明待测试的事务管理器实例，该类具有活跃事务管理功能

  @BeforeEach // JUnit5注解，表示在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试初始化方法，用于设置测试环境和初始化模拟对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的字段，创建模拟对象

    // Arrange // 测试准备阶段注释，用于组织测试代码结构（AAA模式：Arrange-Act-Assert）
    transactionManager = // 创建待测试的事务管理器实例，传入模拟的包装事务管理器和过期时间-1（表示永不过期）
        new ActiveTransactionManagedTwoPhaseCommitTransactionManager(wrappedTransactionManager, -1);
  } // setUp方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void begin_ShouldReturnActiveTransaction() throws TransactionException { // 测试方法：验证begin方法应该返回活跃事务对象
    // Arrange // 测试准备阶段
    TwoPhaseCommitTransaction wrappedTransaction = mock(TwoPhaseCommitTransaction.class); // 创建模拟的两阶段提交事务对象
    when(wrappedTransaction.getId()).thenReturn("txId1").thenReturn("txId2"); // 设置模拟事务的getId方法，第一次调用返回"txId1"，第二次调用返回"txId2"

    when(wrappedTransactionManager.begin()).thenReturn(wrappedTransaction); // 设置包装事务管理器的begin方法，返回模拟事务对象
    when(wrappedTransactionManager.begin(anyString())).thenReturn(wrappedTransaction); // 设置包装事务管理器的带参数begin方法，接受任意字符串参数并返回模拟事务对象

    // Act // 测试执行阶段
    TwoPhaseCommitTransaction transaction1 = transactionManager.begin(); // 调用待测试事务管理器的begin方法，创建第一个事务
    TwoPhaseCommitTransaction transaction2 = transactionManager.begin("txId2"); // 调用待测试事务管理器的begin方法，使用指定ID创建第二个事务

    // Assert // 测试断言阶段
    assertThat(transaction1) // 断言第一个事务对象
        .isInstanceOf( // 验证其类型是否为
            ActiveTransactionManagedTwoPhaseCommitTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedTwoPhaseCommitTransactionManager的内部类ActiveTransaction，表示这是一个被管理的事务
    assertThat(transaction2) // 断言第二个事务对象
        .isInstanceOf( // 验证其类型是否为
            ActiveTransactionManagedTwoPhaseCommitTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedTwoPhaseCommitTransactionManager的内部类ActiveTransaction
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void start_ShouldReturnActiveTransaction() throws TransactionException { // 测试方法：验证start方法应该返回活跃事务对象
    // Arrange // 测试准备阶段
    TwoPhaseCommitTransaction wrappedTransaction = mock(TwoPhaseCommitTransaction.class); // 创建模拟的两阶段提交事务对象
    when(wrappedTransaction.getId()).thenReturn("txId1").thenReturn("txId2"); // 设置模拟事务的getId方法，第一次调用返回"txId1"，第二次调用返回"txId2"

    when(wrappedTransactionManager.start()).thenReturn(wrappedTransaction); // 设置包装事务管理器的start方法，返回模拟事务对象
    when(wrappedTransactionManager.start(anyString())).thenReturn(wrappedTransaction); // 设置包装事务管理器的带参数start方法，接受任意字符串参数并返回模拟事务对象

    // Act // 测试执行阶段
    TwoPhaseCommitTransaction transaction1 = transactionManager.start(); // 调用待测试事务管理器的start方法，创建第一个事务
    TwoPhaseCommitTransaction transaction2 = transactionManager.start("txId2"); // 调用待测试事务管理器的start方法，使用指定ID创建第二个事务

    // Assert // 测试断言阶段
    assertThat(transaction1) // 断言第一个事务对象
        .isInstanceOf( // 验证其类型是否为
            ActiveTransactionManagedTwoPhaseCommitTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedTwoPhaseCommitTransactionManager的内部类ActiveTransaction
    assertThat(transaction2) // 断言第二个事务对象
        .isInstanceOf( // 验证其类型是否为
            ActiveTransactionManagedTwoPhaseCommitTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedTwoPhaseCommitTransactionManager的内部类ActiveTransaction
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void join_ActiveTransactionExists_ShouldReturnBegunActiveTransaction() // 测试方法：验证当活跃事务已存在时，join方法应该返回已开始的活跃事务
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 测试准备阶段
    String txId = "txId1"; // 定义事务ID字符串常量

    TwoPhaseCommitTransaction wrappedTransaction = mock(TwoPhaseCommitTransaction.class); // 创建模拟的两阶段提交事务对象
    when(wrappedTransaction.getId()).thenReturn(txId); // 设置模拟事务的getId方法，返回指定的事务ID

    when(wrappedTransactionManager.begin(txId)).thenReturn(wrappedTransaction); // 设置包装事务管理器的begin方法，当传入指定事务ID时返回模拟事务对象

    TwoPhaseCommitTransaction expected = transactionManager.begin(txId); // 调用待测试事务管理器的begin方法，创建预期的事务对象

    // Act // 测试执行阶段
    TwoPhaseCommitTransaction actual = transactionManager.join(txId); // 调用待测试事务管理器的join方法，尝试加入已存在的事务

    // Assert // 测试断言阶段
    assertThat(actual) // 断言实际返回的事务对象
        .isInstanceOf( // 验证其类型是否为
            ActiveTransactionManagedTwoPhaseCommitTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedTwoPhaseCommitTransactionManager的内部类ActiveTransaction

    assertThat(((DecoratedTwoPhaseCommitTransaction) actual).getOriginalTransaction()) // 断言实际事务的原始事务对象（通过类型转换访问）
        .isEqualTo( // 验证其是否等于
            ((DecoratedTwoPhaseCommitTransaction) expected).getOriginalTransaction()); // 预期事务的原始事务对象，确保join返回的是同一个事务实例
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void join_ActiveTransactionNotExists_ShouldReturnActiveTransaction() // 测试方法：验证当活跃事务不存在时，join方法应该返回新的活跃事务
      throws TransactionException { // 声明可能抛出事务异常
    // Arrange // 测试准备阶段
    String txId = "txId1"; // 定义事务ID字符串常量

    TwoPhaseCommitTransaction wrappedTransaction = mock(TwoPhaseCommitTransaction.class); // 创建模拟的两阶段提交事务对象
    when(wrappedTransaction.getId()).thenReturn(txId); // 设置模拟事务的getId方法，返回指定的事务ID

    when(wrappedTransactionManager.join(txId)).thenReturn(wrappedTransaction); // 设置包装事务管理器的join方法，当传入指定事务ID时返回模拟事务对象

    // Act // 测试执行阶段
    TwoPhaseCommitTransaction actual = transactionManager.join(txId); // 调用待测试事务管理器的join方法，加入一个不存在的事务

    // Assert // 测试断言阶段
    assertThat(actual) // 断言实际返回的事务对象
        .isInstanceOf( // 验证其类型是否为
            ActiveTransactionManagedTwoPhaseCommitTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedTwoPhaseCommitTransactionManager的内部类ActiveTransaction
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void resume_ShouldReturnBegunActiveTransaction() throws TransactionException { // 测试方法：验证resume方法应该返回已开始的活跃事务
    // Arrange // 测试准备阶段
    String txId = "txId1"; // 定义事务ID字符串常量

    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建模拟的两阶段提交事务对象
    when(transaction.getId()).thenReturn(txId); // 设置模拟事务的getId方法，返回指定的事务ID

    when(wrappedTransactionManager.begin(txId)).thenReturn(transaction); // 设置包装事务管理器的begin方法，当传入指定事务ID时返回模拟事务对象

    TwoPhaseCommitTransaction expected = transactionManager.begin(txId); // 调用待测试事务管理器的begin方法，创建预期的事务对象

    // Act // 测试执行阶段
    TwoPhaseCommitTransaction actual = transactionManager.resume(txId); // 调用待测试事务管理器的resume方法，恢复已存在的事务

    // Assert // 测试断言阶段
    assertThat(actual) // 断言实际返回的事务对象
        .isInstanceOf( // 验证其类型是否为
            ActiveTransactionManagedTwoPhaseCommitTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedTwoPhaseCommitTransactionManager的内部类ActiveTransaction

    assertThat(((DecoratedTwoPhaseCommitTransaction) actual).getOriginalTransaction()) // 断言实际事务的原始事务对象（通过类型转换访问）
        .isEqualTo( // 验证其是否等于
            ((DecoratedTwoPhaseCommitTransaction) expected).getOriginalTransaction()); // 预期事务的原始事务对象，确保resume返回的是同一个事务实例
  } // 测试方法结束

  @Test // JUnit5注解，标记这是一个测试方法
  public void resume_ActiveTransactionAlreadyRolledBack_ShouldThrowTransactionNotFoundException() // 测试方法：验证当活跃事务已经回滚时，resume方法应该抛出TransactionNotFoundException异常
      throws TransactionException { // 声明可能抛出事务异常
    String txId = "txId1"; // 定义事务ID字符串常量

    TwoPhaseCommitTransaction transaction = mock(TwoPhaseCommitTransaction.class); // 创建模拟的两阶段提交事务对象
    when(transaction.getId()).thenReturn(txId); // 设置模拟事务的getId方法，返回指定的事务ID

    when(wrappedTransactionManager.begin(txId)).thenReturn(transaction); // 设置包装事务管理器的begin方法，当传入指定事务ID时返回模拟事务对象

    TwoPhaseCommitTransaction activeTransaction = transactionManager.begin(txId); // 调用待测试事务管理器的begin方法，创建活跃事务
    activeTransaction.rollback(); // 调用活跃事务的rollback方法，执行回滚操作

    // Act Assert // 测试执行和断言阶段合并
    assertThatThrownBy(() -> transactionManager.resume(txId)) // 使用AssertJ断言验证调用resume方法时会抛出异常
        .isInstanceOf(TransactionNotFoundException.class); // 验证抛出的异常类型为TransactionNotFoundException，表示事务未找到
  } // 测试方法结束
} // 测试类结束