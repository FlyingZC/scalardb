package com.scalar.db.common; // 包声明，定义测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入静态断言方法，用于验证测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入静态断言方法，用于验证抛出的异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito参数匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyInt; // 导入Mockito参数匹配器，用于匹配任意整数参数
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito参数匹配器，用于精确匹配参数
import static org.mockito.Mockito.CALLS_REAL_METHODS; // 导入Mockito常量，指定调用真实方法而非模拟方法
import static org.mockito.Mockito.mock; // 导入Mockito静态方法，用于创建模拟对象
import static org.mockito.Mockito.mockStatic; // 导入Mockito静态方法，用于创建静态方法的模拟
import static org.mockito.Mockito.never; // 导入Mockito验证方法，用于验证某个方法从未被调用
import static org.mockito.Mockito.times; // 导入Mockito验证方法，用于验证某个方法被调用的次数
import static org.mockito.Mockito.verify; // 导入Mockito验证方法，用于验证某个方法是否被调用
import static org.mockito.Mockito.when; // 导入Mockito静态方法，用于设置模拟对象的行为

import com.scalar.db.api.CrudOperable; // 导入CRUD操作接口，定义基本的增删改查操作
import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口，定义分布式事务操作
import com.scalar.db.api.DistributedTransactionManager; // 导入分布式事务管理器接口，用于管理分布式事务
import com.scalar.db.exception.transaction.CrudConflictException; // 导入CRUD冲突异常，表示CRUD操作发生冲突
import com.scalar.db.exception.transaction.TransactionException; // 导入事务异常基类，表示事务执行过程中发生的异常
import com.scalar.db.exception.transaction.UnknownTransactionStatusException; // 导入未知事务状态异常，表示事务状态无法确定
import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionManager; // 导入单次CRUD操作事务管理器，用于简单的事务场景
import com.scalar.db.util.ThrowableConsumer; // 导入可抛出异常的消费者函数式接口
import com.scalar.db.util.ThrowableFunction; // 导入可抛出异常的函数式接口
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解，标记测试方法
import org.mockito.MockedStatic; // 导入Mockito静态模拟接口，用于模拟静态方法

public class TransactionExecutorTest { // 测试类，用于测试TransactionExecutor工具类的各种事务执行场景

  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void
      execute_ThrowableFunctionGiven_WithSingleCrudOperationTransactionManager_ShouldExecuteFunction() // 测试方法名，验证当使用SingleCrudOperationTransactionManager时，execute方法能正确执行传入的ThrowableFunction函数
          throws TransactionException { // 声明方法可能抛出事务异常
    // Arrange // 测试准备阶段注释，标记测试数据准备
    DistributedTransactionManager transactionManager = // 创建分布式事务管理器的模拟对象
        mock(SingleCrudOperationTransactionManager.class); // 使用Mockito创建SingleCrudOperationTransactionManager的模拟实例

    int expected = 10; // 定义期望的返回值

    // Act Assert // 测试执行和断言阶段注释，标记测试执行和结果验证
    Integer result = // 调用TransactionExecutor.execute方法执行事务
        TransactionExecutor.execute( // 执行事务操作
            transactionManager, // 传入事务管理器
            t -> { // 定义要在事务中执行的函数，t为CrudOperable对象
              assertThat(t).isEqualTo(transactionManager); // 断言传入的参数等于事务管理器
              return expected; // 返回期望值
            }); // 结束函数定义

    assertThat(result).isEqualTo(expected); // 断言实际返回值等于期望值
  } // 测试方法结束

  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void
      execute_ThrowableFunctionGiven_WithDistributedTransactionManager_ShouldExecuteFunction() // 测试方法名，验证当使用普通DistributedTransactionManager时，execute方法能正确执行事务流程（begin、执行函数、commit）
          throws TransactionException { // 声明方法可能抛出事务异常
    // Arrange // 测试准备阶段注释，标记测试数据准备
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
    when(transactionManager.begin()).thenReturn(transaction); // 设置模拟行为：当调用begin方法时返回模拟的事务对象

    int expected = 10; // 定义期望的返回值

    // Act Assert // 测试执行和断言阶段注释，标记测试执行和结果验证
    Integer result = // 调用TransactionExecutor.execute方法执行事务
        TransactionExecutor.execute( // 执行事务操作
            transactionManager, // 传入事务管理器
            t -> { // 定义要在事务中执行的函数，t为DistributedTransaction对象
              assertThat(t).isEqualTo(transaction); // 断言传入的参数等于事务对象
              return expected; // 返回期望值
            }); // 结束函数定义

    assertThat(result).isEqualTo(expected); // 断言实际返回值等于期望值

    verify(transactionManager).begin(); // 验证事务管理器的begin方法被调用了一次
    verify(transaction).commit(); // 验证事务对象的commit方法被调用了一次
  } // 测试方法结束

  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void
      execute_ThrowableFunctionGiven_WithDistributedTransactionManager_TransactionExceptionThrown_ShouldThrowTransactionExceptionWithRollBack() // 测试方法名，验证当事务执行过程中抛出TransactionException时，应该回滚事务并重新抛出异常
          throws TransactionException { // 声明方法可能抛出事务异常
    // Arrange // 测试准备阶段注释，标记测试数据准备
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
    when(transactionManager.begin()).thenReturn(transaction); // 设置模拟行为：当调用begin方法时返回模拟的事务对象

    TransactionException exception = mock(TransactionException.class); // 创建事务异常的模拟对象

    // Act Assert // 测试执行和断言阶段注释，标记测试执行和结果验证
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出的异常
            () -> // 定义一个lambda表达式，包含会抛出异常的代码
                TransactionExecutor.execute( // 执行事务操作
                    transactionManager, // 传入事务管理器
                    (ThrowableFunction<CrudOperable<?>, Object, TransactionException>) // 类型转换，将lambda表达式转换为ThrowableFunction类型
                        t -> { // 定义要在事务中执行的函数，t为CrudOperable对象
                          throw exception; // 在函数中抛出事务异常
                        })) // 结束函数定义和lambda表达式
        .isEqualTo(exception); // 断言抛出的异常等于期望的异常对象

    verify(transactionManager).begin(); // 验证事务管理器的begin方法被调用了一次
    verify(transaction).rollback(); // 验证事务对象的rollback方法被调用了一次
  } // 测试方法结束

  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void
      execute_ThrowableFunctionGiven_WithDistributedTransactionManager_UnknownTransactionStatusExceptionThrown_ShouldThrowTransactionExceptionWithoutRollBack() // 测试方法名，验证当事务执行过程中抛出UnknownTransactionStatusException时，应该重新抛出异常但不回滚事务（因为事务状态未知）
          throws TransactionException { // 声明方法可能抛出事务异常
    // Arrange // 测试准备阶段注释，标记测试数据准备
    DistributedTransaction transaction = mock(DistributedTransaction.class); // 创建分布式事务的模拟对象

    DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
    when(transactionManager.begin()).thenReturn(transaction); // 设置模拟行为：当调用begin方法时返回模拟的事务对象

    UnknownTransactionStatusException exception = mock(UnknownTransactionStatusException.class); // 创建未知事务状态异常的模拟对象

    // Act Assert // 测试执行和断言阶段注释，标记测试执行和结果验证
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出的异常
            () -> // 定义一个lambda表达式，包含会抛出异常的代码
                TransactionExecutor.execute( // 执行事务操作
                    transactionManager, // 传入事务管理器
                    (ThrowableFunction<CrudOperable<?>, Object, TransactionException>) // 类型转换，将lambda表达式转换为ThrowableFunction类型
                        t -> { // 定义要在事务中执行的函数，t为CrudOperable对象
                          throw exception; // 在函数中抛出未知事务状态异常
                        })) // 结束函数定义和lambda表达式
        .isEqualTo(exception); // 断言抛出的异常等于期望的异常对象

    verify(transactionManager).begin(); // 验证事务管理器的begin方法被调用了一次
    verify(transaction, never()).rollback(); // 验证事务对象的rollback方法从未被调用（因为状态未知，不应该回滚）
  } // 测试方法结束

  @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告，因为Mockito的泛型类型擦除
  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void execute_ThrowableConsumerGiven_ShouldCallExecuteWithFunction() // 测试方法名，验证当传入ThrowableConsumer时，execute方法应该内部调用execute方法并传入对应的ThrowableFunction
      throws TransactionException { // 声明方法可能抛出事务异常
    try (MockedStatic<TransactionExecutor> mocked = // 使用try-with-resources创建静态方法的模拟对象，确保测试结束后自动关闭
        mockStatic(TransactionExecutor.class, CALLS_REAL_METHODS)) { // 创建TransactionExecutor类的静态模拟，但调用真实方法
      // Arrange // 测试准备阶段注释，标记测试数据准备
      DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
      ThrowableConsumer<CrudOperable<?>, TransactionException> throwableConsumer = // 创建可抛出异常的消费者对象
          mock(ThrowableConsumer.class); // 使用Mockito创建ThrowableConsumer的模拟实例

      mocked // 设置静态模拟对象的行为
          .when( // 当调用以下方法时
              () -> // 定义方法调用的lambda表达式
                  TransactionExecutor.execute(eq(transactionManager), any(ThrowableFunction.class))) // 匹配execute方法，第一个参数精确匹配transactionManager，第二个参数任意ThrowableFunction
          .thenReturn(null); // 设置返回值为null

      // Act // 测试执行阶段注释，标记测试执行
      TransactionExecutor.execute(transactionManager, throwableConsumer); // 调用execute方法，传入ThrowableConsumer

      // Assert // 测试断言阶段注释，标记结果验证
      mocked.verify( // 验证静态方法是否被调用
          () -> TransactionExecutor.execute(eq(transactionManager), any(ThrowableFunction.class))); // 验证execute方法被调用，参数匹配transactionManager和任意ThrowableFunction
    } // try-with-resources结束，自动关闭MockedStatic对象
  } // 测试方法结束

  @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告，因为Mockito的泛型类型擦除
  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void executeWithRetries_ThrowableFunctionGiven_ShouldReturnResult() // 测试方法名，验证executeWithRetries方法在没有异常时应该直接返回结果
      throws TransactionException { // 声明方法可能抛出事务异常
    try (MockedStatic<TransactionExecutor> mocked = // 使用try-with-resources创建静态方法的模拟对象，确保测试结束后自动关闭
        mockStatic(TransactionExecutor.class, CALLS_REAL_METHODS)) { // 创建TransactionExecutor类的静态模拟，但调用真实方法
      // Arrange // 测试准备阶段注释，标记测试数据准备
      DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
      ThrowableFunction<CrudOperable<?>, Object, TransactionException> throwableFunction = // 创建可抛出异常的函数对象
          mock(ThrowableFunction.class); // 使用Mockito创建ThrowableFunction的模拟实例

      Object expected = new Object(); // 创建期望的返回对象

      mocked // 设置静态模拟对象的行为
          .when(() -> TransactionExecutor.execute(transactionManager, throwableFunction)) // 当调用execute方法时
          .thenReturn(expected); // 设置返回值为期望的对象

      // Act // 测试执行阶段注释，标记测试执行
      Object actual = TransactionExecutor.executeWithRetries(transactionManager, throwableFunction); // 调用executeWithRetries方法，获取实际返回值

      // Assert // 测试断言阶段注释，标记结果验证
      mocked.verify(() -> TransactionExecutor.execute(transactionManager, throwableFunction)); // 验证execute方法被调用了一次

      assertThat(actual).isEqualTo(expected); // 断言实际返回值等于期望值
    } // try-with-resources结束，自动关闭MockedStatic对象
  } // 测试方法结束

  @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告，因为Mockito的泛型类型擦除
  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void
      executeWithRetries_ThrowableFunctionGiven_CrudConflictExceptionThrownTwoTimesThenReturnResult_ShouldRetryAndReturnResult() // 测试方法名，验证executeWithRetries方法在连续抛出两次CrudConflictException后成功返回结果时，应该重试3次并返回结果
          throws TransactionException { // 声明方法可能抛出事务异常
    try (MockedStatic<TransactionExecutor> mocked = // 使用try-with-resources创建静态方法的模拟对象，确保测试结束后自动关闭
        mockStatic(TransactionExecutor.class, CALLS_REAL_METHODS)) { // 创建TransactionExecutor类的静态模拟，但调用真实方法
      // Arrange // 测试准备阶段注释，标记测试数据准备
      DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
      ThrowableFunction<CrudOperable<?>, Object, TransactionException> throwableFunction = // 创建可抛出异常的函数对象
          mock(ThrowableFunction.class); // 使用Mockito创建ThrowableFunction的模拟实例

      CrudConflictException exception = mock(CrudConflictException.class); // 创建CRUD冲突异常的模拟对象
      when(exception.getMessage()).thenReturn("message"); // 设置异常的消息为"message"

      Object expected = new Object(); // 创建期望的返回对象

      mocked // 设置静态模拟对象的行为
          .when(() -> TransactionExecutor.execute(transactionManager, throwableFunction)) // 当调用execute方法时
          .thenThrow(exception) // 第一次调用抛出异常
          .thenThrow(exception) // 第二次调用抛出异常
          .thenReturn(expected); // 第三次调用返回期望值

      // Act Assert // 测试执行和断言阶段注释，标记测试执行和结果验证
      Object actual = TransactionExecutor.executeWithRetries(transactionManager, throwableFunction); // 调用executeWithRetries方法，获取实际返回值

      mocked.verify( // 验证静态方法被调用的次数
          () -> TransactionExecutor.execute(transactionManager, throwableFunction), times(3)); // 验证execute方法被调用了3次（前两次失败，第三次成功）

      assertThat(actual).isEqualTo(expected); // 断言实际返回值等于期望值
    } // try-with-resources结束，自动关闭MockedStatic对象
  } // 测试方法结束

  @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告，因为Mockito的泛型类型擦除
  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void
      executeWithRetries_ThrowableFunctionGiven_CommitConflictExceptionThrownTwoTimesThenReturnResult_ShouldRetryAndReturnResult() // 测试方法名，验证executeWithRetries方法在连续抛出两次CommitConflictException后成功返回结果时，应该重试3次并返回结果（注意：测试方法名写的是CommitConflictException但实际使用的是CrudConflictException，这是测试代码的问题）
          throws TransactionException { // 声明方法可能抛出事务异常
    try (MockedStatic<TransactionExecutor> mocked = // 使用try-with-resources创建静态方法的模拟对象，确保测试结束后自动关闭
        mockStatic(TransactionExecutor.class, CALLS_REAL_METHODS)) { // 创建TransactionExecutor类的静态模拟，但调用真实方法
      // Arrange // 测试准备阶段注释，标记测试数据准备
      DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
      ThrowableFunction<CrudOperable<?>, Object, TransactionException> throwableFunction = // 创建可抛出异常的函数对象
          mock(ThrowableFunction.class); // 使用Mockito创建ThrowableFunction的模拟实例

      CrudConflictException exception = mock(CrudConflictException.class); // 创建CRUD冲突异常的模拟对象（注意：方法名提到CommitConflictException但实际使用CrudConflictException）
      when(exception.getMessage()).thenReturn("message"); // 设置异常的消息为"message"

      Object expected = new Object(); // 创建期望的返回对象

      mocked // 设置静态模拟对象的行为
          .when(() -> TransactionExecutor.execute(transactionManager, throwableFunction)) // 当调用execute方法时
          .thenThrow(exception) // 第一次调用抛出异常
          .thenThrow(exception) // 第二次调用抛出异常
          .thenReturn(expected); // 第三次调用返回期望值

      // Act Assert // 测试执行和断言阶段注释，标记测试执行和结果验证
      Object actual = TransactionExecutor.executeWithRetries(transactionManager, throwableFunction); // 调用executeWithRetries方法，获取实际返回值

      mocked.verify( // 验证静态方法被调用的次数
          () -> TransactionExecutor.execute(transactionManager, throwableFunction), times(3)); // 验证execute方法被调用了3次（前两次失败，第三次成功）

      assertThat(actual).isEqualTo(expected); // 断言实际返回值等于期望值
    } // try-with-resources结束，自动关闭MockedStatic对象
  } // 测试方法结束

  @SuppressWarnings("unchecked") // 抑制未检查的类型转换警告，因为Mockito的泛型类型擦除
  @Test // JUnit5测试注解，标记以下方法为测试方法
  public void
      executeWithRetries_ThrowableConsumerGiven_CommitConflictExceptionThrownTwoTimesThenReturnResult_ShouldRetryAndReturnResult() // 测试方法名，验证当传入ThrowableConsumer时，executeWithRetries方法应该内部调用带重试参数的executeWithRetries方法
          throws TransactionException { // 声明方法可能抛出事务异常
    try (MockedStatic<TransactionExecutor> mocked = // 使用try-with-resources创建静态方法的模拟对象，确保测试结束后自动关闭
        mockStatic(TransactionExecutor.class, CALLS_REAL_METHODS)) { // 创建TransactionExecutor类的静态模拟，但调用真实方法
      // Arrange // 测试准备阶段注释，标记测试数据准备
      DistributedTransactionManager transactionManager = mock(DistributedTransactionManager.class); // 创建分布式事务管理器的模拟对象
      ThrowableConsumer<CrudOperable<?>, TransactionException> throwableConsumer = // 创建可抛出异常的消费者对象
          mock(ThrowableConsumer.class); // 使用Mockito创建ThrowableConsumer的模拟实例

      mocked // 设置静态模拟对象的行为
          .when( // 当调用以下方法时
              () -> // 定义方法调用的lambda表达式
                  TransactionExecutor.executeWithRetries( // 匹配executeWithRetries方法
                      eq(transactionManager), // 第一个参数精确匹配transactionManager
                      any(ThrowableFunction.class), // 第二个参数任意ThrowableFunction
                      anyInt(), // 第三个参数任意整数（重试次数）
                      anyInt(), // 第四个参数任意整数（初始延迟）
                      anyInt(), // 第五个参数任意整数（最大延迟）
                      anyInt())) // 第六个参数任意整数（延迟递增因子）
          .thenReturn(null); // 设置返回值为null

      // Act Assert // 测试执行和断言阶段注释，标记测试执行和结果验证
      TransactionExecutor.executeWithRetries(transactionManager, throwableConsumer); // 调用executeWithRetries方法，传入ThrowableConsumer

      mocked.verify( // 验证静态方法是否被调用
          () -> // 定义方法调用的lambda表达式
              TransactionExecutor.executeWithRetries( // 验证executeWithRetries方法被调用
                  eq(transactionManager), // 第一个参数精确匹配transactionManager
                  any(ThrowableFunction.class), // 第二个参数任意ThrowableFunction
                  anyInt(), // 第三个参数任意整数（重试次数）
                  anyInt(), // 第四个参数任意整数（初始延迟）
                  anyInt(), // 第五个参数任意整数（最大延迟）
                  anyInt())); // 第六个参数任意整数（延迟递增因子）
    } // try-with-resources结束，自动关闭MockedStatic对象
  } // 测试方法结束
} // 测试类结束