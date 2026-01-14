package com.scalar.db.common; // 测试类所在的包路径，位于common模块

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证抛出的异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意类型参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口，表示分布式事务对象
import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口，用于管理事务生命周期
import com.scalar.db.api.Isolation; // 导入隔离级别枚举，定义事务的隔离级别
import com.scalar.db.api.SerializableStrategy; // 导入可串行化策略枚举，定义可串行化的实现策略
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类，表示事务操作中的异常
import com.scalar.db.exception.transaction.TransactionNotFoundException; // 导入事务未找到异常，表示尝试访问不存在的事务
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象字段
import org.mockito.MockitoAnnotations; // 导入Mockito注解工具类，用于初始化Mock注解

public class ActiveTransactionManagedDistributedTransactionManagerTest { // 测试类：用于测试ActiveTransactionManagedDistributedTransactionManager类的功能，该类负责管理活跃事务的生命周期

  @Mock private DistributedTransactionManager wrappedTransactionManager; // 创建被包装的分布式事务管理器的模拟对象，用于模拟底层事务管理器的行为

  private ActiveTransactionManagedDistributedTransactionManager transactionManager; // 被测试的事务管理器实例，具有活跃事务管理功能

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化Mock对象和被测试的事务管理器
    MockitoAnnotations.openMocks(this).close(); // 初始化所有带有@Mock注解的字段，创建模拟对象

    // Arrange // 准备阶段：设置测试所需的数据和环境
    transactionManager =
        new ActiveTransactionManagedDistributedTransactionManager(wrappedTransactionManager, -1); // 创建被测试的事务管理器实例，传入模拟的包装事务管理器和-1作为超时时间（表示无超时）
  }

  @Test // 标记为测试方法，测试begin方法的功能
  public void begin_ShouldReturnActiveTransaction() throws TransactionException { // 测试方法：验证begin方法应该返回活跃事务包装器
    // Arrange // 准备阶段：设置模拟对象的行为和预期返回值
    DistributedTransaction wrappedTransaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象，用于模拟底层事务
    when(wrappedTransaction.getId()).thenReturn("txId1").thenReturn("txId2"); // 设置模拟事务的getId方法，依次返回"txId1"和"txId2"

    when(wrappedTransactionManager.begin()).thenReturn(wrappedTransaction); // 设置包装事务管理器的begin方法返回模拟事务
    when(wrappedTransactionManager.begin(anyString())).thenReturn(wrappedTransaction); // 设置包装事务管理器的带参数begin方法返回模拟事务

    // Act // 执行阶段：调用被测试的方法
    DistributedTransaction transaction1 = transactionManager.begin(); // 调用begin方法创建第一个事务
    DistributedTransaction transaction2 = transactionManager.begin("txId2"); // 调用带参数的begin方法创建第二个事务

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(transaction1) // 断言第一个事务对象
        .isInstanceOf( // 验证其类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedDistributedTransactionManager的内部类ActiveTransaction
    assertThat(transaction2) // 断言第二个事务对象
        .isInstanceOf( // 验证其类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransactionManagedDistributedTransactionManager的内部类ActiveTransaction
  }

  @Test // 标记为测试方法，测试start方法的各种重载形式
  public void start_ShouldReturnActiveTransaction() throws TransactionException { // 测试方法：验证start方法的所有重载形式都应该返回活跃事务包装器
    // Arrange // 准备阶段：设置模拟对象的行为和预期返回值
    DistributedTransaction wrappedTransaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象
    when(wrappedTransaction.getId()) // 设置模拟事务的getId方法，依次返回8个不同的交易ID
        .thenReturn("txId1") // 第一次调用返回"txId1"
        .thenReturn("txId2") // 第二次调用返回"txId2"
        .thenReturn("txId3") // 第三次调用返回"txId3"
        .thenReturn("txId4") // 第四次调用返回"txId4"
        .thenReturn("txId5") // 第五次调用返回"txId5"
        .thenReturn("txId6") // 第六次调用返回"txId6"
        .thenReturn("txId7") // 第七次调用返回"txId7"
        .thenReturn("txId8"); // 第八次调用返回"txId8"

    when(wrappedTransactionManager.start()).thenReturn(wrappedTransaction); // 设置无参start方法返回模拟事务
    when(wrappedTransactionManager.start(anyString())).thenReturn(wrappedTransaction); // 设置带交易ID参数的start方法返回模拟事务
    when(wrappedTransactionManager.start(any(Isolation.class))).thenReturn(wrappedTransaction); // 设置带隔离级别参数的start方法返回模拟事务
    when(wrappedTransactionManager.start(anyString(), any(Isolation.class))) // 设置带交易ID和隔离级别参数的start方法返回模拟事务
        .thenReturn(wrappedTransaction);
    when(wrappedTransactionManager.start(any(Isolation.class), any(SerializableStrategy.class))) // 设置带隔离级别和可串行化策略参数的start方法返回模拟事务
        .thenReturn(wrappedTransaction);
    when(wrappedTransactionManager.start(any(SerializableStrategy.class))) // 设置带可串行化策略参数的start方法返回模拟事务
        .thenReturn(wrappedTransaction);
    when(wrappedTransactionManager.start(anyString(), any(SerializableStrategy.class))) // 设置带交易ID和可串行化策略参数的start方法返回模拟事务
        .thenReturn(wrappedTransaction);
    when(wrappedTransactionManager.start( // 设置带交易ID、隔离级别和可串行化策略三个参数的start方法返回模拟事务
            anyString(), any(Isolation.class), any(SerializableStrategy.class)))
        .thenReturn(wrappedTransaction);

    // Act // 执行阶段：调用start方法的所有重载形式
    DistributedTransaction transaction1 = transactionManager.start(); // 调用无参start方法
    DistributedTransaction transaction2 = transactionManager.start("txId2"); // 调用带交易ID参数的start方法
    DistributedTransaction transaction3 = transactionManager.start(Isolation.SERIALIZABLE); // 调用带隔离级别参数的start方法
    DistributedTransaction transaction4 = transactionManager.start("txId4", Isolation.SERIALIZABLE); // 调用带交易ID和隔离级别参数的start方法
    DistributedTransaction transaction5 = // 调用带隔离级别和可串行化策略参数的start方法
        transactionManager.start(
            Isolation.SERIALIZABLE,
            com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 使用EXTRA_READ可串行化策略
    DistributedTransaction transaction6 = // 调用带可串行化策略参数的start方法
        transactionManager.start(
            com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 使用EXTRA_READ可串行化策略
    DistributedTransaction transaction7 = // 调用带交易ID和可串行化策略参数的start方法
        transactionManager.start(
            "txId7", com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 使用EXTRA_READ可串行化策略
    DistributedTransaction transaction8 = // 调用带交易ID、隔离级别和可串行化策略三个参数的start方法
        transactionManager.start(
            "txId8",
            Isolation.SERIALIZABLE,
            com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 使用EXTRA_READ可串行化策略

    // Assert // 断言阶段：验证所有返回的事务对象都是活跃事务包装器
    assertThat(transaction1) // 断言第一个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
    assertThat(transaction2) // 断言第二个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
    assertThat(transaction3) // 断言第三个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
    assertThat(transaction4) // 断言第四个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
    assertThat(transaction5) // 断言第五个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
    assertThat(transaction6) // 断言第六个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
    assertThat(transaction7) // 断言第七个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
    assertThat(transaction8) // 断言第八个事务
        .isInstanceOf( // 验证类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类
  }

  @Test // 标记为测试方法，测试join方法的功能
  public void join_ShouldReturnBegunActiveTransaction() throws TransactionException { // 测试方法：验证join方法应该返回已开始的活跃事务
    // Arrange // 准备阶段：设置测试数据
    String txId = "txId1"; // 定义交易ID

    DistributedTransaction wrappedTransaction = mock(DistributedTransaction.class); // 创建模拟事务对象
    when(wrappedTransaction.getId()).thenReturn(txId); // 设置模拟事务的ID为"txId1"

    when(wrappedTransactionManager.begin(txId)).thenReturn(wrappedTransaction); // 设置包装事务管理器的begin方法返回模拟事务

    DistributedTransaction expected = transactionManager.begin(txId); // 通过begin方法创建预期的事务对象

    // Act // 执行阶段：调用join方法加入已存在的事务
    DistributedTransaction actual = transactionManager.join(txId); // 调用join方法加入交易ID为"txId1"的事务

    // Assert // 断言阶段：验证join返回的事务与预期一致
    assertThat(actual) // 断言join返回的事务
        .isInstanceOf( // 验证其类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类

    assertThat(((DecoratedDistributedTransaction) actual).getOriginalTransaction()) // 断言join返回的事务的原始事务
        .isEqualTo(((DecoratedDistributedTransaction) expected).getOriginalTransaction()); // 与begin方法返回的事务的原始事务相同
  }

  @Test // 标记为测试方法，测试join方法在事务已提交时的行为
  public void join_ActiveTransactionAlreadyCommitted_ShouldThrowTransactionNotFoundException() // 测试方法：验证当活跃事务已提交时，join方法应该抛出TransactionNotFoundException
      throws TransactionException { // 可能抛出事务异常
    String txId = "txId1"; // 定义交易ID

    DistributedTransaction wrappedTransaction = mock(DistributedTransaction.class); // 创建模拟事务对象
    when(wrappedTransaction.getId()).thenReturn(txId); // 设置模拟事务的ID

    when(wrappedTransactionManager.begin(txId)).thenReturn(wrappedTransaction); // 设置包装事务管理器的begin方法返回模拟事务

    DistributedTransaction transaction = transactionManager.begin(txId); // 通过begin方法创建事务
    transaction.commit(); // 提交事务

    // Act Assert // 执行并断言阶段：验证join方法抛出异常
    assertThatThrownBy(() -> transactionManager.join(txId)) // 断言调用join方法会抛出异常
        .isInstanceOf(TransactionNotFoundException.class); // 验证抛出的异常类型为TransactionNotFoundException
  }

  @Test // 标记为测试方法，测试resume方法的功能
  public void resume_ShouldReturnBegunActiveTransaction() throws TransactionException { // 测试方法：验证resume方法应该返回已开始的活跃事务
    // Arrange // 准备阶段：设置测试数据
    String txId = "txId1"; // 定义交易ID

    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建模拟事务对象
    when(transaction.getId()).thenReturn(txId); // 设置模拟事务的ID

    when(wrappedTransactionManager.begin(txId)).thenReturn(transaction); // 设置包装事务管理器的begin方法返回模拟事务

    DistributedTransaction expected = transactionManager.begin(txId); // 通过begin方法创建预期的事务对象

    // Act // 执行阶段：调用resume方法恢复已存在的事务
    DistributedTransaction actual = transactionManager.resume(txId); // 调用resume方法恢复交易ID为"txId1"的事务

    // Assert // 断言阶段：验证resume返回的事务与预期一致
    assertThat(actual) // 断言resume返回的事务
        .isInstanceOf( // 验证其类型为
            ActiveTransactionManagedDistributedTransactionManager.ActiveTransaction.class); // ActiveTransaction内部类

    assertThat(((DecoratedDistributedTransaction) actual).getOriginalTransaction()) // 断言resume返回的事务的原始事务
        .isEqualTo(((DecoratedDistributedTransaction) expected).getOriginalTransaction()); // 与begin方法返回的事务的原始事务相同
  }

  @Test // 标记为测试方法，测试resume方法在事务已回滚时的行为
  public void resume_ActiveTransactionAlreadyRolledBack_ShouldThrowTransactionNotFoundException() // 测试方法：验证当活跃事务已回滚时，resume方法应该抛出TransactionNotFoundException
      throws TransactionException { // 可能抛出事务异常
    String txId = "txId1"; // 定义交易ID

    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建模拟事务对象
    when(transaction.getId()).thenReturn(txId); // 设置模拟事务的ID

    when(wrappedTransactionManager.begin(txId)).thenReturn(transaction); // 设置包装事务管理器的begin方法返回模拟事务

    DistributedTransaction activeTransaction = transactionManager.begin(txId); // 通过begin方法创建活跃事务
    activeTransaction.rollback(); // 回滚事务

    // Act Assert // 执行并断言阶段：验证resume方法抛出异常
    assertThatThrownBy(() -> transactionManager.resume(txId)) // 断言调用resume方法会抛出异常
        .isInstanceOf(TransactionNotFoundException.class); // 验证抛出的异常类型为TransactionNotFoundException
  }
}