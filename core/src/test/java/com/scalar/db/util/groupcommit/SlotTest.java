package com.scalar.db.util.groupcommit; // 包声明：定义SlotTest类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 静态导入：使用AssertJ断言库的断言方法
import static org.junit.jupiter.api.Assertions.fail; // 静态导入：使用JUnit的fail方法标记测试失败
import static org.mockito.ArgumentMatchers.eq; // 静态导入：使用Mockito的eq匹配器
import static org.mockito.Mockito.doReturn; // 静态导入：使用Mockito的doReturn方法设置Mock对象行为

import java.util.concurrent.ExecutionException; // 导入：并发执行异常类
import java.util.concurrent.ExecutorService; // 导入：线程池接口
import java.util.concurrent.Executors; // 导入：线程池工厂类
import java.util.concurrent.Future; // 导入：异步任务结果接口
import java.util.concurrent.TimeUnit; // 导入：时间单位枚举
import java.util.concurrent.TimeoutException; // 导入：超时异常类
import java.util.concurrent.atomic.AtomicReference; // 导入：原子引用类，用于线程安全的对象引用
import org.junit.jupiter.api.BeforeEach; // 导入：JUnit5在每个测试方法前执行的注解
import org.junit.jupiter.api.Test; // 导入：JUnit5测试方法注解
import org.junit.jupiter.api.Timeout; // 导入：JUnit5超时测试注解
import org.junit.jupiter.api.extension.ExtendWith; // 导入：JUnit5扩展注解
import org.mockito.Mock; // 导入：Mockito的Mock对象注解
import org.mockito.junit.jupiter.MockitoExtension; // 导入：Mockito的JUnit5扩展

@ExtendWith(MockitoExtension.class) // 类注解：使用Mockito扩展支持Mock对象的创建和管理
class SlotTest { // SlotTest类：Slot类的单元测试类，测试Slot在组提交机制中的各种行为，包括键值管理、状态转换、异步等待等核心功能
  private Slot<String, String, String, String, String, Integer> slot; // 测试对象：Slot实例，使用String和Integer作为泛型参数，模拟实际使用场景
  @Mock private NormalGroup<String, String, String, String, String, Integer> parentGroup; // Mock对象：模拟NormalGroup父组，用于测试Slot与父组的交互
  @Mock private DelayedGroup<String, String, String, String, String, Integer> newParentGroup; // Mock对象：模拟DelayedGroup新父组，用于测试父组切换场景

  @BeforeEach // 方法注解：在每个测试方法执行前运行，用于初始化测试环境
  void setUp() { // 初始化方法：在每次测试前创建新的Slot实例，确保测试之间的隔离性
    slot = new Slot<>("child-key", parentGroup); // 创建Slot实例：使用"child-key"作为子键，parentGroup作为父组
  }

  @Test // 方法注解：标记这是一个测试方法
  void key_WithArbitraryValue_ShouldReturnProperly() { // 测试方法：验证Slot的key方法能够正确返回设置的子键值
    // Arrange // 准备阶段：设置测试所需的数据和对象
    Slot<String, String, String, String, String, Integer> slot = // 创建新的Slot实例用于独立测试
        new Slot<>("child-key", parentGroup); // 使用"child-key"作为子键

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证方法的执行结果
    assertThat(slot.key()).isEqualTo("child-key"); // 断言：验证key方法返回的值等于"child-key"
  }

  @Test // 方法注解：标记这是一个测试方法
  void fullKey_WithArbitraryParentGroup_ShouldReturnProperly() { // 测试方法：验证Slot的fullKey方法能够通过父组正确生成完整键
    // Arrange // 准备阶段：设置Mock父组的fullKey方法行为
    doReturn("full-key").when(parentGroup).fullKey(eq("child-key")); // 设置Mock：当parentGroup的fullKey方法被调用且参数为"child-key"时，返回"full-key"

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证方法的执行结果
    assertThat(slot.fullKey()).isEqualTo("full-key"); // 断言：验证fullKey方法返回的值等于"full-key"
  }

  @Test // 方法注解：标记这是一个测试方法
  void changeParentGroupToDelayedGroup_GivenArbitraryParentGroup_ShouldUseIt() { // 测试方法：验证Slot能够正确地将父组从NormalGroup切换到DelayedGroup
    // Arrange // 准备阶段：设置Mock新父组的fullKey方法行为
    doReturn("new-full-key").when(newParentGroup).fullKey(eq("child-key")); // 设置Mock：当newParentGroup的fullKey方法被调用且参数为"child-key"时，返回"new-full-key"

    // Act // 执行阶段：调用被测试的方法
    slot.changeParentGroupToDelayedGroup(newParentGroup); // 将Slot的父组切换为newParentGroup

    // Assert // 断言阶段：验证方法的执行结果
    assertThat(slot.fullKey()).isEqualTo("new-full-key"); // 断言：验证切换后fullKey方法返回新父组的完整键"new-full-key"
  }

  @Test // 方法注解：标记这是一个测试方法
  void setValue_GivenArbitraryValue_ShouldUseIt() { // 测试方法：验证Slot的setValue方法能够正确设置值
    // Arrange // 准备阶段：无需额外准备

    // Act // 执行阶段：调用被测试的方法
    slot.setValue(42); // 设置Slot的值为42

    // Assert // 断言阶段：验证方法的执行结果
    assertThat(slot.value()).isEqualTo(42); // 断言：验证value方法返回的值等于42
  }

  @Test // 方法注解：标记这是一个测试方法
  void isReady_WithNoValue_ShouldReturnFalse() { // 测试方法：验证Slot的isReady方法在未设置值时返回false
    // Arrange // 准备阶段：无需额外准备，Slot默认没有值

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证方法的执行结果
    assertThat(slot.isReady()).isFalse(); // 断言：验证isReady方法返回false，表示Slot未就绪
  }

  @Test // 方法注解：标记这是一个测试方法
  void isReady_WithAnyValue_ShouldReturnTrue() { // 测试方法：验证Slot的isReady方法在设置值后返回true
    // Arrange // 准备阶段：设置Slot的值
    slot.setValue(42); // 设置Slot的值为42

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证方法的执行结果
    assertThat(slot.isReady()).isTrue(); // 断言：验证isReady方法返回true，表示Slot已就绪
  }

  @Test // 方法注解：标记这是一个测试方法
  void waitUntilEmit_WhenEmitTaskIsSuspended_ShouldWait() { // 测试方法：验证Slot的waitUntilEmit方法在发射任务挂起时会阻塞等待
    // Arrange // 准备阶段：创建线程池和异常引用
    ExecutorService executorService = Executors.newSingleThreadExecutor(); // 创建单线程执行器，用于异步执行waitUntilEmit方法
    AtomicReference<Exception> exception = new AtomicReference<>(); // 创建原子引用，用于捕获可能发生的异常

    // Act // 执行阶段：异步调用waitUntilEmit方法
    Future<?> future = // 获取Future对象，表示异步任务的结果
        executorService.submit( // 提交任务到线程池
            () -> { // 定义任务逻辑
              try { // 开始异常捕获
                slot.waitUntilEmit(); // 调用waitUntilEmit方法，该方法会阻塞直到Slot被标记为完成
              } catch (GroupCommitException e) { // 捕获组提交异常
                exception.set(e); // 将异常存入原子引用
              }
            });
    executorService.shutdown(); // 关闭线程池，不再接受新任务

    // Assert // 断言阶段：验证方法在超时前未完成
    try { // 开始异常捕获
      future.get(1, TimeUnit.SECONDS); // 等待1秒，如果任务完成则返回结果
      fail(); // 如果任务在1秒内完成，则测试失败，因为预期应该超时
    } catch (InterruptedException | ExecutionException e) { // 捕获中断异常或执行异常
      throw new RuntimeException(e); // 抛出运行时异常
    } catch (TimeoutException e) { // 捕获超时异常
      // Expected // 预期行为：任务应该在1秒内超时
      assertThat(exception.get()).isNull(); // 断言：验证没有异常发生
      assertThat(slot.isDone()).isFalse(); // 断言：验证Slot未完成
    } finally { // finally块确保资源清理
      slot.markAsSuccess(); // 标记Slot为成功，避免阻塞其他测试
    }
  }

  @Timeout(1) // 方法注解：设置测试超时时间为1秒
  @Test // 方法注解：标记这是一个测试方法
  void waitUntilEmit_WhenEmitTaskIsMarkedAsSuccess_ShouldFinish() // 测试方法：验证Slot的waitUntilEmit方法在Slot被标记为成功时能够正常完成
      throws ExecutionException, InterruptedException { // 方法声明：可能抛出执行异常或中断异常
    // Arrange // 准备阶段：创建线程池和异常引用
    ExecutorService executorService = Executors.newSingleThreadExecutor(); // 创建单线程执行器，用于异步执行waitUntilEmit方法
    AtomicReference<Exception> exception = new AtomicReference<>(); // 创建原子引用，用于捕获可能发生的异常

    // Act // 执行阶段：异步调用waitUntilEmit方法并标记Slot为成功
    Future<?> future = // 获取Future对象，表示异步任务的结果
        executorService.submit( // 提交任务到线程池
            () -> { // 定义任务逻辑
              try { // 开始异常捕获
                slot.waitUntilEmit(); // 调用waitUntilEmit方法，该方法会阻塞直到Slot被标记为完成
              } catch (GroupCommitException e) { // 捕获组提交异常
                exception.set(e); // 将异常存入原子引用
              }
            });
    executorService.shutdown(); // 关闭线程池，不再接受新任务

    slot.markAsSuccess(); // 标记Slot为成功，这会解除waitUntilEmit方法的阻塞

    // Assert // 断言阶段：验证方法正常完成且无异常
    future.get(); // 等待任务完成，如果任务失败则抛出异常
    assertThat(exception.get()).isNull(); // 断言：验证没有异常发生
    assertThat(slot.isDone()).isTrue(); // 断言：验证Slot已完成
  }

  @Timeout(1) // 方法注解：设置测试超时时间为1秒
  @Test // 方法注解：标记这是一个测试方法
  void waitUntilEmit_WhenEmitTaskIsMarkedAsFailed_ShouldFinishAndThrowException() // 测试方法：验证Slot的waitUntilEmit方法在Slot被标记为失败时会抛出异常
      throws ExecutionException, InterruptedException { // 方法声明：可能抛出执行异常或中断异常
    // Arrange // 准备阶段：创建线程池和异常引用
    ExecutorService executorService = Executors.newSingleThreadExecutor(); // 创建单线程执行器，用于异步执行waitUntilEmit方法
    AtomicReference<Exception> exception = new AtomicReference<>(); // 创建原子引用，用于捕获可能发生的异常

    // Act // 执行阶段：异步调用waitUntilEmit方法并标记Slot为失败
    Future<?> future = // 获取Future对象，表示异步任务的结果
        executorService.submit( // 提交任务到线程池
            () -> { // 定义任务逻辑
              try { // 开始异常捕获
                slot.waitUntilEmit(); // 调用waitUntilEmit方法，该方法会阻塞直到Slot被标记为完成
              } catch (GroupCommitException e) { // 捕获组提交异常
                exception.set(e); // 将异常存入原子引用
              }
            });
    executorService.shutdown(); // 关闭线程池，不再接受新任务

    slot.markAsFailed(new RuntimeException("Hello, world!")); // 标记Slot为失败，传入一个运行时异常

    // Assert // 断言阶段：验证方法抛出正确的异常
    future.get(); // 等待任务完成，如果任务失败则抛出异常
    assertThat(exception.get()).isInstanceOf(GroupCommitException.class); // 断言：验证捕获的异常是GroupCommitException类型
    assertThat(exception.get().getCause()) // 断言：验证异常的根本原因
        .isInstanceOf(RuntimeException.class) // 是RuntimeException类型
        .hasMessage("Hello, world!"); // 且消息为"Hello, world!"
    assertThat(slot.isDone()).isTrue(); // 断言：验证Slot已完成
  }

  @Timeout(1) // 方法注解：设置测试超时时间为1秒
  @Test // 方法注解：标记这是一个测试方法
  void waitUntilEmit_WhenEmitTaskIsDelegatedToWaiter_ShouldTakeOverTask() // 测试方法：验证Slot的waitUntilEmit方法在发射任务被委托给等待者时能够正确执行委托的任务
      throws ExecutionException, InterruptedException { // 方法声明：可能抛出执行异常或中断异常
    // Arrange // 准备阶段：创建线程池、异常引用和结果引用
    ExecutorService executorService = Executors.newSingleThreadExecutor(); // 创建单线程执行器，用于异步执行waitUntilEmit方法
    AtomicReference<Exception> exception = new AtomicReference<>(); // 创建原子引用，用于捕获可能发生的异常
    AtomicReference<Integer> result = new AtomicReference<>(); // 创建原子引用，用于存储委托任务的执行结果

    // Act // 执行阶段：异步调用waitUntilEmit方法并委托任务给等待者
    Future<?> future = // 获取Future对象，表示异步任务的结果
        executorService.submit( // 提交任务到线程池
            () -> { // 定义任务逻辑
              try { // 开始异常捕获
                slot.waitUntilEmit(); // 调用waitUntilEmit方法，该方法会阻塞直到Slot被标记为完成
              } catch (GroupCommitException e) { // 捕获组提交异常
                exception.set(e); // 将异常存入原子引用
              }
            });
    executorService.shutdown(); // 关闭线程池，不再接受新任务

    slot.delegateTaskToWaiter(() -> result.set(42)); // 委托任务给等待者：将设置result为42的任务委托给客户端线程执行

    // Assert // 断言阶段：验证委托任务被正确执行
    future.get(); // 等待任务完成，如果任务失败则抛出异常
    assertThat(exception.get()).isNull(); // 断言：验证没有异常发生
    assertThat(result.get()).isEqualTo(42); // 断言：验证委托任务的执行结果为42
    assertThat(slot.isDone()).isTrue(); // 断言：验证Slot已完成
  }
}