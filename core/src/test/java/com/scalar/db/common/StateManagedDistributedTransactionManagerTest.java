package com.scalar.db.common; // 测试类所在的包路径，位于common模块下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言验证
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言方法，用于验证代码执行是否抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证是否抛出特定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意类型参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.doThrow; // 导入Mockito的方法，用于模拟抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的方法，用于创建模拟对象
import static org.mockito.Mockito.only; // 导入Mockito的验证方法，用于验证方法只被调用一次
import static org.mockito.Mockito.verify; // 导入Mockito的验证方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的方法，用于设置模拟对象的行为

import com.scalar.db.api.Delete; // 导入ScalarDB的Delete操作API
import com.scalar.db.api.DistributedTransaction; // 导入ScalarDB的分布式事务接口
import com.scalar.db.api.DistributedTransactionManager; // 导入ScalarDB的分布式事务管理器接口
import com.scalar.db.api.Get; // 导入ScalarDB的Get操作API
import com.scalar.db.api.Insert; // 导入ScalarDB的Insert操作API
import com.scalar.db.api.Isolation; // 导入ScalarDB的事务隔离级别枚举
import com.scalar.db.api.Mutation; // 导入ScalarDB的变更操作基类
import com.scalar.db.api.Operation; // 导入ScalarDB的操作基类
import com.scalar.db.api.Put; // 导入ScalarDB的Put操作API
import com.scalar.db.api.Scan; // 导入ScalarDB的Scan操作API
import com.scalar.db.api.SerializableStrategy; // 导入ScalarDB的可序列化策略枚举
import com.scalar.db.api.Update; // 导入ScalarDB的Update操作API
import com.scalar.db.api.Upsert; // 导入ScalarDB的Upsert操作API
import com.scalar.db.exception.transaction.AbortException; // 导入事务中止异常
import com.scalar.db.exception.transaction.CommitException; // 导入事务提交异常
import com.scalar.db.exception.transaction.RollbackException; // 导入事务回滚异常
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入事务状态未知异常
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制警告
import java.util.List; // 导入Java集合框架的List接口
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Nested; // 导入JUnit5的Nested注解，用于创建嵌套测试类
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化类

public class StateManagedDistributedTransactionManagerTest { // 测试类：用于测试StateManagedDistributedTransactionManager的状态管理功能，验证事务状态转换的正确性

  @Mock private DistributedTransactionManager wrappedTransactionManager; // 使用Mockito创建被包装的分布式事务管理器的模拟对象，用于测试StateManagedDistributedTransactionManager的代理行为

  private StateManagedDistributedTransactionManager transactionManager; // 声明待测试的事务管理器实例，该实例会包装wrappedTransactionManager并添加状态管理功能

  @BeforeEach // JUnit5注解，表示在每个测试方法执行前运行此方法，用于初始化测试环境
  public void setUp() throws Exception { // 测试初始化方法，设置测试所需的对象和状态
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动创建所有@Mock标注的模拟对象

    // Arrange // 测试准备阶段的注释，准备测试数据和环境
    transactionManager = new StateManagedDistributedTransactionManager(wrappedTransactionManager); // 创建StateManagedDistributedTransactionManager实例，包装模拟的事务管理器，用于测试状态管理功能
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void begin_ShouldReturnStateManagedTransaction() throws TransactionException { // 测试方法：验证begin()方法应该返回StateManagedTransaction类型的事务对象
    // Arrange // 准备测试数据
    when(wrappedTransactionManager.begin()).thenReturn(mock(DistributedTransaction.class)); // 设置模拟对象行为：当调用begin()时返回一个模拟的DistributedTransaction对象
    when(wrappedTransactionManager.begin(anyString())) // 设置模拟对象行为：当调用begin(String)时返回一个模拟的DistributedTransaction对象
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值

    // Act // 执行被测试的操作
    DistributedTransaction transaction1 = transactionManager.begin(); // 调用无参数的begin()方法，获取第一个事务对象
    DistributedTransaction transaction2 = transactionManager.begin("txId"); // 调用带事务ID的begin(String)方法，获取第二个事务对象

    // Assert // 验证测试结果是否符合预期
    assertThat(transaction1) // 验证第一个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言transaction1是StateManagedTransaction类的实例
    assertThat(transaction2) // 验证第二个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言transaction2是StateManagedTransaction类的实例
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void start_ShouldReturnStateManagedTransaction() throws TransactionException { // 测试方法：验证start()方法的各种重载形式都应该返回StateManagedTransaction类型的事务对象
    // Arrange // 准备测试数据，设置所有start()方法重载的模拟行为
    when(wrappedTransactionManager.start()).thenReturn(mock(DistributedTransaction.class)); // 设置无参数的start()方法返回模拟事务
    when(wrappedTransactionManager.start(anyString())) // 设置带事务ID的start()方法返回模拟事务
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值

    when(wrappedTransactionManager.start(any(Isolation.class))) // 设置带隔离级别的start()方法返回模拟事务
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值
    when(wrappedTransactionManager.start(anyString(), any(Isolation.class))) // 设置带事务ID和隔离级别的start()方法返回模拟事务
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值
    when(wrappedTransactionManager.start(any(Isolation.class), any(SerializableStrategy.class))) // 设置带隔离级别和序列化策略的start()方法返回模拟事务
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值
    when(wrappedTransactionManager.start(any(SerializableStrategy.class))) // 设置带序列化策略的start()方法返回模拟事务
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值
    when(wrappedTransactionManager.start(anyString(), any(SerializableStrategy.class))) // 设置带事务ID和序列化策略的start()方法返回模拟事务
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值
    when(wrappedTransactionManager.start( // 设置带事务ID、隔离级别和序列化策略的start()方法返回模拟事务
            anyString(), any(Isolation.class), any(SerializableStrategy.class))) // 参数匹配器
        .thenReturn(mock(DistributedTransaction.class)); // 继续设置返回值

    // Act // 执行被测试的操作，调用所有start()方法的重载形式
    DistributedTransaction transaction1 = transactionManager.start(); // 调用无参数的start()方法
    DistributedTransaction transaction2 = transactionManager.start("txId"); // 调用带事务ID的start()方法
    DistributedTransaction transaction3 = transactionManager.start(Isolation.SERIALIZABLE); // 调用带隔离级别的start()方法
    DistributedTransaction transaction4 = transactionManager.start("txId", Isolation.SERIALIZABLE); // 调用带事务ID和隔离级别的start()方法
    DistributedTransaction transaction5 = // 调用带隔离级别和序列化策略的start()方法
        transactionManager.start( // 开始创建事务
            Isolation.SERIALIZABLE, // 指定隔离级别为SERIALIZABLE
            com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 指定序列化策略为EXTRA_READ
    DistributedTransaction transaction6 = // 调用带序列化策略的start()方法
        transactionManager.start( // 开始创建事务
            com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 指定序列化策略为EXTRA_READ
    DistributedTransaction transaction7 = // 调用带事务ID和序列化策略的start()方法
        transactionManager.start( // 开始创建事务
            "txId", com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 指定事务ID和序列化策略
    DistributedTransaction transaction8 = // 调用带事务ID、隔离级别和序列化策略的start()方法
        transactionManager.start( // 开始创建事务
            "txId", // 指定事务ID
            Isolation.SERIALIZABLE, // 指定隔离级别为SERIALIZABLE
            com.scalar.db.transaction.consensuscommit.SerializableStrategy.EXTRA_READ); // 指定序列化策略为EXTRA_READ

    // Assert // 验证测试结果是否符合预期
    assertThat(transaction1) // 验证第一个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
    assertThat(transaction2) // 验证第二个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
    assertThat(transaction3) // 验证第三个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
    assertThat(transaction4) // 验证第四个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
    assertThat(transaction5) // 验证第五个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
    assertThat(transaction6) // 验证第六个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
    assertThat(transaction7) // 验证第七个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
    assertThat(transaction8) // 验证第八个事务对象
        .isInstanceOf(StateManagedDistributedTransactionManager.StateManagedTransaction.class); // 断言是StateManagedTransaction实例
  }

  @SuppressFBWarnings({"SIC_INNER_SHOULD_BE_STATIC", "EI_EXPOSE_REP2"}) // FindBugs注解，抑制关于内部类应该是静态的和暴露内部表示的警告
  @SuppressWarnings("ClassCanBeStatic") // 抑制类可以是静态的警告
  @Nested // JUnit5注解，表示这是一个嵌套测试类，用于组织相关的测试方法
  public class StateManagedTransactionTest { // 嵌套测试类：用于测试StateManagedTransaction类的状态管理功能，验证事务操作的状态转换

    @Mock private DistributedTransaction wrappedTransaction; // 使用Mockito创建被包装的分布式事务的模拟对象，用于测试StateManagedTransaction的代理行为

    private StateManagedDistributedTransactionManager.StateManagedTransaction transaction; // 声明待测试的事务实例，该实例会包装wrappedTransaction并添加状态管理功能

    @BeforeEach // JUnit5注解，表示在每个测试方法执行前运行此方法
    public void setUp() throws Exception { // 测试初始化方法，设置测试所需的对象和状态
      MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动创建所有@Mock标注的模拟对象

      // Arrange // 准备测试数据
      transaction = // 创建StateManagedTransaction实例
          new StateManagedDistributedTransactionManager.StateManagedTransaction(wrappedTransaction); // 包装模拟的事务对象，用于测试状态管理功能
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void crud_ShouldNotThrowAnyException() { // 测试方法：验证所有CRUD操作在正常情况下不应该抛出任何异常
      // Arrange // 准备测试数据，创建所有CRUD操作的模拟对象
      Get get = mock(Get.class); // 创建Get操作的模拟对象
      Scan scan = mock(Scan.class); // 创建Scan操作的模拟对象
      Put put = mock(Put.class); // 创建Put操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Put> puts = (List<Put>) mock(List.class); // 创建Put列表的模拟对象
      Delete delete = mock(Delete.class); // 创建Delete操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Delete> deletes = (List<Delete>) mock(List.class); // 创建Delete列表的模拟对象
      Insert insert = mock(Insert.class); // 创建Insert操作的模拟对象
      Upsert upsert = mock(Upsert.class); // 创建Upsert操作的模拟对象
      Update update = mock(Update.class); // 创建Update操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Mutation> mutations = (List<Mutation>) mock(List.class); // 创建Mutation列表的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Operation> operations = (List<Operation>) mock(List.class); // 创建Operation列表的模拟对象

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.get(get)).doesNotThrowAnyException(); // 验证get操作不抛出异常
      assertThatCode(() -> transaction.scan(scan)).doesNotThrowAnyException(); // 验证scan操作不抛出异常
      assertThatCode(() -> transaction.getScanner(scan)).doesNotThrowAnyException(); // 验证getScanner操作不抛出异常
      assertThatCode(() -> transaction.put(put)).doesNotThrowAnyException(); // 验证put操作不抛出异常
      assertThatCode(() -> transaction.put(puts)).doesNotThrowAnyException(); // 验证批量put操作不抛出异常
      assertThatCode(() -> transaction.delete(delete)).doesNotThrowAnyException(); // 验证delete操作不抛出异常
      assertThatCode(() -> transaction.delete(deletes)).doesNotThrowAnyException(); // 验证批量delete操作不抛出异常
      assertThatCode(() -> transaction.insert(insert)).doesNotThrowAnyException(); // 验证insert操作不抛出异常
      assertThatCode(() -> transaction.upsert(upsert)).doesNotThrowAnyException(); // 验证upsert操作不抛出异常
      assertThatCode(() -> transaction.update(update)).doesNotThrowAnyException(); // 验证update操作不抛出异常
      assertThatCode(() -> transaction.mutate(mutations)).doesNotThrowAnyException(); // 验证mutate操作不抛出异常
      assertThatCode(() -> transaction.batch(operations)).doesNotThrowAnyException(); // 验证batch操作不抛出异常
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void crud_AfterCommit_ShouldThrowIllegalStateException() // 测试方法：验证在事务提交后执行CRUD操作应该抛出IllegalStateException
        throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
      // Arrange // 准备测试数据，创建所有CRUD操作的模拟对象
      Get get = mock(Get.class); // 创建Get操作的模拟对象
      Scan scan = mock(Scan.class); // 创建Scan操作的模拟对象
      Put put = mock(Put.class); // 创建Put操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Put> puts = (List<Put>) mock(List.class); // 创建Put列表的模拟对象
      Delete delete = mock(Delete.class); // 创建Delete操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Delete> deletes = (List<Delete>) mock(List.class); // 创建Delete列表的模拟对象
      Insert insert = mock(Insert.class); // 创建Insert操作的模拟对象
      Upsert upsert = mock(Upsert.class); // 创建Upsert操作的模拟对象
      Update update = mock(Update.class); // 创建Update操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Mutation> mutations = (List<Mutation>) mock(List.class); // 创建Mutation列表的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Operation> operations = (List<Operation>) mock(List.class); // 创建Operation列表的模拟对象

      transaction.commit(); // 先提交事务，将事务状态改为已提交

      // Act Assert // 执行操作并验证结果
      assertThatThrownBy(() -> transaction.get(get)).isInstanceOf(IllegalStateException.class); // 验证get操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.scan(scan)).isInstanceOf(IllegalStateException.class); // 验证scan操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.getScanner(scan)) // 验证getScanner操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.put(put)).isInstanceOf(IllegalStateException.class); // 验证put操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.put(puts)).isInstanceOf(IllegalStateException.class); // 验证批量put操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.delete(delete)) // 验证delete操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.delete(deletes)) // 验证批量delete操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.insert(insert)) // 验证insert操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.upsert(upsert)) // 验证upsert操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.update(update)) // 验证update操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.mutate(mutations)) // 验证mutate操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.batch(operations)) // 验证batch操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void crud_AfterRollback_ShouldThrowIllegalStateException() throws RollbackException { // 测试方法：验证在事务回滚后执行CRUD操作应该抛出IllegalStateException
      // Arrange // 准备测试数据，创建所有CRUD操作的模拟对象
      Get get = mock(Get.class); // 创建Get操作的模拟对象
      Scan scan = mock(Scan.class); // 创建Scan操作的模拟对象
      Put put = mock(Put.class); // 创建Put操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Put> puts = (List<Put>) mock(List.class); // 创建Put列表的模拟对象
      Delete delete = mock(Delete.class); // 创建Delete操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Delete> deletes = (List<Delete>) mock(List.class); // 创建Delete列表的模拟对象
      Insert insert = mock(Insert.class); // 创建Insert操作的模拟对象
      Upsert upsert = mock(Upsert.class); // 创建Upsert操作的模拟对象
      Update update = mock(Update.class); // 创建Update操作的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Mutation> mutations = (List<Mutation>) mock(List.class); // 创建Mutation列表的模拟对象
      @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告
      List<Operation> operations = (List<Operation>) mock(List.class); // 创建Operation列表的模拟对象

      transaction.rollback(); // 先回滚事务，将事务状态改为已回滚

      // Act Assert // 执行操作并验证结果
      assertThatThrownBy(() -> transaction.get(get)).isInstanceOf(IllegalStateException.class); // 验证get操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.scan(scan)).isInstanceOf(IllegalStateException.class); // 验证scan操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.getScanner(scan)) // 验证getScanner操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.put(put)).isInstanceOf(IllegalStateException.class); // 验证put操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.put(puts)).isInstanceOf(IllegalStateException.class); // 验证批量put操作抛出IllegalStateException
      assertThatThrownBy(() -> transaction.delete(delete)) // 验证delete操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.delete(deletes)) // 验证批量delete操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.insert(insert)) // 验证insert操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.upsert(upsert)) // 验证upsert操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.update(update)) // 验证update操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.mutate(mutations)) // 验证mutate操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
      assertThatThrownBy(() -> transaction.batch(operations)) // 验证batch操作抛出IllegalStateException
          .isInstanceOf(IllegalStateException.class); // 继续断言
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void commit_ShouldNotThrowAnyException() { // 测试方法：验证commit操作在正常情况下不应该抛出任何异常
      // Arrange // 准备测试数据（此处无需准备）

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.commit()).doesNotThrowAnyException(); // 验证commit操作不抛出异常
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void commit_Twice_ShouldThrowIllegalStateException() // 测试方法：验证重复调用commit操作应该抛出IllegalStateException
        throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
      // Arrange // 准备测试数据
      transaction.commit(); // 先提交一次事务，将事务状态改为已提交

      // Act Assert // 执行操作并验证结果
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(IllegalStateException.class); // 验证第二次commit操作抛出IllegalStateException
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void commit_AfterRollback_ShouldThrowIllegalStateException() throws RollbackException { // 测试方法：验证在事务回滚后调用commit应该抛出IllegalStateException
      // Arrange // 准备测试数据
      transaction.rollback(); // 先回滚事务，将事务状态改为已回滚

      // Act Assert // 执行操作并验证结果
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(IllegalStateException.class); // 验证commit操作抛出IllegalStateException
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void rollback_ShouldNotThrowAnyException() { // 测试方法：验证rollback操作在正常情况下不应该抛出任何异常
      // Arrange // 准备测试数据（此处无需准备）

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证rollback操作不抛出异常
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void rollback_AfterCommitFailed_ShouldNotThrowAnyException() // 测试方法：验证在commit失败后调用rollback不应该抛出异常
        throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
      // Arrange // 准备测试数据
      doThrow(CommitException.class).when(wrappedTransaction).commit(); // 设置模拟对象行为：当调用commit()时抛出CommitException
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(CommitException.class); // 验证commit操作确实抛出了CommitException

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证rollback操作不抛出异常，即使commit失败了
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void rollback_AfterCommit_ShouldThrowIllegalStateException() // 测试方法：验证在事务提交后调用rollback应该抛出IllegalStateException
        throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
      // Arrange // 准备测试数据
      transaction.commit(); // 先提交事务，将事务状态改为已提交

      // Act Assert // 执行操作并验证结果
      assertThatThrownBy(() -> transaction.rollback()).isInstanceOf(IllegalStateException.class); // 验证rollback操作抛出IllegalStateException
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void rollback_Twice_ShouldNotThrowAnyExceptionAndCallWrappedTransactionRollbackOnlyOnce() // 测试方法：验证重复调用rollback不应该抛出异常，并且只调用一次底层事务的rollback方法
        throws RollbackException { // 可能抛出的异常类型
      // Arrange // 准备测试数据
      transaction.rollback(); // 先回滚一次事务

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.rollback()).doesNotThrowAnyException(); // 验证第二次rollback操作不抛出异常

      verify(wrappedTransaction, only()).rollback(); // 验证底层事务的rollback方法只被调用了一次
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void abort_ShouldNotThrowAnyException() { // 测试方法：验证abort操作在正常情况下不应该抛出任何异常
      // Arrange // 准备测试数据（此处无需准备）

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证abort操作不抛出异常
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void abort_AfterCommitFailed_ShouldNotThrowAnyException() // 测试方法：验证在commit失败后调用abort不应该抛出异常
        throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
      // Arrange // 准备测试数据
      doThrow(CommitException.class).when(wrappedTransaction).commit(); // 设置模拟对象行为：当调用commit()时抛出CommitException
      assertThatThrownBy(() -> transaction.commit()).isInstanceOf(CommitException.class); // 验证commit操作确实抛出了CommitException

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证abort操作不抛出异常，即使commit失败了
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void abort_AfterCommit_ShouldThrowIllegalStateException() // 测试方法：验证在事务提交后调用abort应该抛出IllegalStateException
        throws CommitException, UnknownTransactionStatusException { // 可能抛出的异常类型
      // Arrange // 准备测试数据
      transaction.commit(); // 先提交事务，将事务状态改为已提交

      // Act Assert // 执行操作并验证结果
      assertThatThrownBy(() -> transaction.abort()).isInstanceOf(IllegalStateException.class); // 验证abort操作抛出IllegalStateException
    }

    @Test // JUnit5注解，标记这是一个测试方法
    public void abort_Twice_ShouldNotThrowAnyExceptionAndCallWrappedTransactionAbortOnlyOnce() // 测试方法：验证重复调用abort不应该抛出异常，并且只调用一次底层事务的abort方法
        throws AbortException { // 可能抛出的异常类型
      // Arrange // 准备测试数据
      transaction.abort(); // 先中止一次事务

      // Act Assert // 执行操作并验证结果
      assertThatCode(() -> transaction.abort()).doesNotThrowAnyException(); // 验证第二次abort操作不抛出异常

      verify(wrappedTransaction, only()).abort(); // 验证底层事务的abort方法只被调用了一次
    }
  }
}