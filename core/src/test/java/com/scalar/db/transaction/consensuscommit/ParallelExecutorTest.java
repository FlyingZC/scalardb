package com.scalar.db.transaction.consensuscommit; // 包声明，定义测试类所在的包路径，位于consensuscommit事务模块下

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库的assertThat方法，用于编写断言语句
import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入AssertJ的assertThatCode方法，用于验证代码块是否抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ的assertThatThrownBy方法，用于验证代码块是否抛出特定异常
import static org.assertj.core.api.Assertions.catchException; // 静态导入AssertJ的catchException方法，用于捕获代码块抛出的异常
import static org.mockito.ArgumentMatchers.any; // 静态导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.Mockito.atMost; // 静态导入Mockito的atMost验证方法，用于验证方法最多被调用指定次数
import static org.mockito.Mockito.doThrow; // 静态导入Mockito的doThrow方法，用于模拟方法抛出异常
import static org.mockito.Mockito.mock; // 静态导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 静态导入Mockito的never验证方法，用于验证方法从未被调用
import static org.mockito.Mockito.only; // 静态导入Mockito的only验证方法，用于验证方法仅被调用一次
import static org.mockito.Mockito.spy; // 静态导入Mockito的spy方法，用于创建部分模拟对象
import static org.mockito.Mockito.times; // 静态导入Mockito的times验证方法，用于验证方法被调用指定次数
import static org.mockito.Mockito.verify; // 静态导入Mockito的verify方法，用于验证方法调用情况
import static org.mockito.Mockito.when; // 静态导入Mockito的when方法，用于配置模拟对象的行为

import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常类，用于处理存储层执行错误
import com.scalar.db.exception.transaction.CrudException; // 导入ScalarDB CRUD异常类，用于处理CRUD操作错误
import com.scalar.db.exception.transaction.ValidationConflictException; // 导入ScalarDB验证冲突异常类，用于处理并发验证冲突
import com.scalar.db.transaction.consensuscommit.ParallelExecutor.ParallelExecutorTask; // 导入ParallelExecutorTask接口，定义并行执行任务的抽象
import java.util.Arrays; // 导入Java Arrays工具类，用于数组操作
import java.util.Collections; // 导入Java Collections工具类，用于集合操作
import java.util.List; // 导入Java List接口，用于列表集合
import java.util.concurrent.ExecutorService; // 导入Java并发ExecutorService接口，用于管理线程池
import java.util.concurrent.Executors; // 导入Java并发Executors工具类，用于创建线程池
import java.util.concurrent.TimeUnit; // 导入Java并发TimeUnit枚举，用于时间单位转换
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，标记在每个测试方法之后执行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法之前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock注解

public class ParallelExecutorTest { // 测试类声明，用于测试ParallelExecutor类的并行执行逻辑

  private static final String TX_ID = "id"; // 定义常量事务ID，用于测试中的事务标识

  @Mock private ConsensusCommitConfig config; // 使用Mock注解创建ConsensusCommitConfig配置对象的模拟实例，用于配置并行执行参数
  @Mock private ParallelExecutorTask task; // 使用Mock注解创建ParallelExecutorTask任务对象的模拟实例，用于模拟并行执行任务

  private ExecutorService parallelExecutorService; // 声明线程池执行器服务，用于管理并行任务的线程执行
  private ParallelExecutor parallelExecutor; // 声明ParallelExecutor并行执行器实例，用于测试并行执行逻辑
  private List<ParallelExecutorTask> tasks; // 声明任务列表，用于存储待执行的并行任务集合

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，用于设置测试环境和创建测试对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，自动创建所有@Mock标注的模拟对象

    // Arrange // 测试准备阶段注释，标记测试数据准备代码
    tasks = Arrays.asList(task, task, task); // 创建包含3个相同模拟任务的列表，用于测试并行执行
    parallelExecutorService = spy(Executors.newFixedThreadPool(tasks.size())); // 创建固定大小为任务数量的线程池，并使用spy包装以便验证其方法调用
    parallelExecutor = new ParallelExecutor(config, parallelExecutorService); // 创建ParallelExecutor实例，传入配置和线程池服务
  }

  @AfterEach // JUnit5注解，标记在每个测试方法执行后运行的清理方法
  protected void afterEach() throws Exception { // 测试清理方法，用于释放资源和清理测试环境
    parallelExecutorService.shutdown(); // 优雅关闭线程池，停止接受新任务
    if (!parallelExecutorService.awaitTermination(10, TimeUnit.SECONDS)) { // 等待10秒让线程池完成所有任务
      parallelExecutorService.shutdownNow(); // 如果超时仍未完成，强制关闭线程池，中断正在执行的任务
    }
  }

  @Test // JUnit5注解，标记测试方法
  public void prepareRecords_ParallelPreparationNotEnabled_ShouldExecuteTasksSerially() // 测试方法：验证当并行准备未启用时，任务应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelPreparationEnabled()).thenReturn(false); // 配置模拟对象，设置并行准备功能未启用

    // Act // 测试执行阶段注释
    parallelExecutor.prepareRecords(tasks, TX_ID); // 调用并行执行器的prepareRecords方法，准备记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认串行执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行准备未启用且任务抛出执行异常时，应停止运行后续任务
      prepareRecords_ParallelPreparationNotEnabled_ExecutionExceptionThrownByTask_ShouldStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelPreparationEnabled()).thenReturn(false); // 配置模拟对象，设置并行准备功能未启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.prepareRecords(tasks, TX_ID)) // 验证调用prepareRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, only()).run(); // 验证任务只被执行一次，确认后续任务被停止
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void prepareRecords_ParallelPreparationEnabled_ShouldExecuteTasksInParallel() // 测试方法：验证当并行准备启用时，任务应并行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelPreparationEnabled()).thenReturn(true); // 配置模拟对象，设置并行准备功能已启用

    // Act // 测试执行阶段注释
    parallelExecutor.prepareRecords(tasks, TX_ID); // 调用并行执行器的prepareRecords方法，并行准备记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void prepareRecords_ParallelPreparationEnabled_SingleTaskGiven_ShouldExecuteTasksSerially() // 测试方法：验证当并行准备启用但只有一个任务时，应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelPreparationEnabled()).thenReturn(true); // 配置模拟对象，设置并行准备功能已启用

    // A single task // 单任务注释
    tasks = Collections.singletonList(task); // 创建只包含一个任务的列表

    // Act // 测试执行阶段注释
    parallelExecutor.prepareRecords(tasks, TX_ID); // 调用并行执行器的prepareRecords方法，准备记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证任务被执行1次，确认任务被执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认单任务不使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行准备启用且任务抛出执行异常时，不应停止运行其他任务
      prepareRecords_ParallelPreparationEnabled_ExecutionExceptionThrownByTask_ShouldNotStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelPreparationEnabled()).thenReturn(true); // 配置模拟对象，设置并行准备功能已启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.prepareRecords(tasks, TX_ID)) // 验证调用prepareRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void validateRecords_ParallelValidationNotEnabled_ShouldExecuteTasksSerially() // 测试方法：验证当并行验证未启用时，任务应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelValidationEnabled()).thenReturn(false); // 配置模拟对象，设置并行验证功能未启用

    // Act // 测试执行阶段注释
    parallelExecutor.validateRecords(tasks, TX_ID); // 调用并行执行器的validateRecords方法，验证记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认串行执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行验证未启用且任务抛出执行异常时，应停止运行后续任务
      validateRecords_ParallelValidationNotEnabled_ExecutionExceptionThrownByTask_ShouldStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelValidationEnabled()).thenReturn(false); // 配置模拟对象，设置并行验证功能未启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.validateRecords(tasks, TX_ID)) // 验证调用validateRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, only()).run(); // 验证任务只被执行一次，确认后续任务被停止
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行验证未启用且任务抛出验证冲突异常时，应停止运行后续任务
      validateRecords_ParallelValidationNotEnabled_ValidationConflictExceptionThrownByTask_ShouldStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelValidationEnabled()).thenReturn(false); // 配置模拟对象，设置并行验证功能未启用
    doThrow(ValidationConflictException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ValidationConflictException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.validateRecords(tasks, TX_ID)) // 验证调用validateRecords方法时抛出异常
        .isInstanceOf(ValidationConflictException.class); // 断言抛出的异常是ValidationConflictException类型

    verify(task, only()).run(); // 验证任务只被执行一次，确认后续任务被停止
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void validateRecords_ParallelValidationEnabled_ShouldExecuteTasksInParallel() // 测试方法：验证当并行验证启用时，任务应并行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelValidationEnabled()).thenReturn(true); // 配置模拟对象，设置并行验证功能已启用

    // Act // 测试执行阶段注释
    parallelExecutor.validateRecords(tasks, TX_ID); // 调用并行执行器的validateRecords方法，并行验证记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void validateRecords_ParallelValidationEnabled_SingleTaskGiven_ShouldExecuteTasksSerially() // 测试方法：验证当并行验证启用但只有一个任务时，应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelValidationEnabled()).thenReturn(true); // 配置模拟对象，设置并行验证功能已启用

    // A single task // 单任务注释
    tasks = Collections.singletonList(task); // 创建只包含一个任务的列表

    // Act // 测试执行阶段注释
    parallelExecutor.validateRecords(tasks, TX_ID); // 调用并行执行器的validateRecords方法，验证记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证任务被执行1次，确认任务被执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认单任务不使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行验证启用且任务抛出执行异常时，应停止运行后续任务
      validateRecords_ParallelValidationEnabled_ExecutionExceptionThrownByTask_ShouldStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelValidationEnabled()).thenReturn(true); // 配置模拟对象，设置并行验证功能已启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.validateRecords(tasks, TX_ID)) // 验证调用validateRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行3次，确认可能提前停止
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行验证启用且任务抛出验证冲突异常时，应停止运行后续任务
      validateRecords_ParallelValidationEnabled_ValidationConflictExceptionThrownByTask_ShouldStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelValidationEnabled()).thenReturn(true); // 配置模拟对象，设置并行验证功能已启用
    doThrow(ValidationConflictException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ValidationConflictException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.validateRecords(tasks, TX_ID)) // 验证调用validateRecords方法时抛出异常
        .isInstanceOf(ValidationConflictException.class); // 断言抛出的异常是ValidationConflictException类型

    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行3次，确认可能提前停止
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void commitRecords_ParallelCommitNotEnabled_ShouldExecuteTasksSerially() // 测试方法：验证当并行提交未启用时，任务应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(false); // 配置模拟对象，设置并行提交功能未启用

    // Act // 测试执行阶段注释
    parallelExecutor.commitRecords(tasks, TX_ID); // 调用并行执行器的commitRecords方法，提交记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认串行执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行提交未启用且任务抛出执行异常时，不应停止运行后续任务
      commitRecords_ParallelCommitNotEnabled_ExecutionExceptionThrownByTask_ShouldNotStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(false); // 配置模拟对象，设置并行提交功能未启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.commitRecords(tasks, TX_ID)) // 验证调用commitRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行提交启用且异步提交未启用时，任务应并行执行
      commitRecords_ParallelCommitEnabledAndAsyncCommitNotEnabled_ShouldExecuteTasksInParallel()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(true); // 配置模拟对象，设置并行提交功能已启用
    when(config.isAsyncCommitEnabled()).thenReturn(false); // 配置模拟对象，设置异步提交功能未启用

    // Act // 测试执行阶段注释
    parallelExecutor.commitRecords(tasks, TX_ID); // 调用并行执行器的commitRecords方法，并行提交记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行提交启用且异步提交未启用但只有一个任务时，应串行执行
      commitRecords_ParallelCommitEnabledAndAsyncCommitNotEnabled_SingleTaskGiven_ShouldExecuteTasksSerially()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(true); // 配置模拟对象，设置并行提交功能已启用
    when(config.isAsyncCommitEnabled()).thenReturn(false); // 配置模拟对象，设置异步提交功能未启用

    // A single task // 单任务注释
    tasks = Collections.singletonList(task); // 创建只包含一个任务的列表

    // Act // 测试执行阶段注释
    parallelExecutor.commitRecords(tasks, TX_ID); // 调用并行执行器的commitRecords方法，提交记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证任务被执行1次，确认任务被执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认单任务不使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行提交启用且异步提交未启用且任务抛出执行异常时，不应停止运行后续任务
      commitRecords_ParallelCommitEnabledAndAsyncCommitNotEnabled_ExecutionExceptionThrownByTask_ShouldNotStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(true); // 配置模拟对象，设置并行提交功能已启用
    when(config.isAsyncCommitEnabled()).thenReturn(false); // 配置模拟对象，设置异步提交功能未启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.commitRecords(tasks, TX_ID)) // 验证调用commitRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行提交启用且异步提交启用时，任务应并行异步执行
      commitRecords_ParallelCommitEnabledAndAsyncCommitEnabled_ShouldExecuteTasksInParallelAndAsynchronously()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(true); // 配置模拟对象，设置并行提交功能已启用
    when(config.isAsyncCommitEnabled()).thenReturn(true); // 配置模拟对象，设置异步提交功能已启用

    // Act // 测试执行阶段注释
    parallelExecutor.commitRecords(tasks, TX_ID); // 调用并行执行器的commitRecords方法，并行异步提交记录

    // Assert // 测试断言阶段注释
    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行3次，确认异步执行可能未完成
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行提交启用且异步提交启用但只有一个任务时，应并行异步执行
      commitRecords_ParallelCommitEnabledAndAsyncCommitEnabled_SingleTaskGiven_ShouldExecuteTasksInParallelAndAsynchronously()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(true); // 配置模拟对象，设置并行提交功能已启用
    when(config.isAsyncCommitEnabled()).thenReturn(true); // 配置模拟对象，设置异步提交功能已启用

    // A single task // 单任务注释
    tasks = Collections.singletonList(task); // 创建只包含一个任务的列表

    // Act // 测试执行阶段注释
    parallelExecutor.commitRecords(tasks, TX_ID); // 调用并行执行器的commitRecords方法，并行异步提交记录

    // Assert // 测试断言阶段注释
    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行1次，确认异步执行可能未完成
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用1次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行提交启用且异步提交启用且任务抛出执行异常时，不应停止运行后续任务且不抛出异常
      commitRecords_ParallelCommitEnabledAndAsyncCommitEnabled_ExecutionExceptionThrownByTask_ShouldNotStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelCommitEnabled()).thenReturn(true); // 配置模拟对象，设置并行提交功能已启用
    when(config.isAsyncCommitEnabled()).thenReturn(true); // 配置模拟对象，设置异步提交功能已启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatCode(() -> parallelExecutor.commitRecords(tasks, TX_ID)).doesNotThrowAnyException(); // 验证调用commitRecords方法时不抛出任何异常

    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行3次，确认异步执行可能未完成
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void rollbackRecords_ParallelRollbackNotEnabled_ShouldExecuteTasksSerially() // 测试方法：验证当并行回滚未启用时，任务应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(false); // 配置模拟对象，设置并行回滚功能未启用

    // Act // 测试执行阶段注释
    parallelExecutor.rollbackRecords(tasks, TX_ID); // 调用并行执行器的rollbackRecords方法，回滚记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认串行执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行回滚未启用且任务抛出执行异常时，不应停止运行后续任务
      rollbackRecords_ParallelRollbackNotEnabled_ExecutionExceptionThrownByTask_ShouldNotStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(false); // 配置模拟对象，设置并行回滚功能未启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.rollbackRecords(tasks, TX_ID)) // 验证调用rollbackRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行回滚启用且异步回滚未启用时，任务应并行执行
      rollbackRecords_ParallelRollbackEnabledAndAsyncRollbackNotEnabled_ShouldExecuteTasksInParallel()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置并行回滚功能已启用
    when(config.isAsyncRollbackEnabled()).thenReturn(false); // 配置模拟对象，设置异步回滚功能未启用

    // Act // 测试执行阶段注释
    parallelExecutor.rollbackRecords(tasks, TX_ID); // 调用并行执行器的rollbackRecords方法，并行回滚记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行回滚启用且异步回滚未启用但只有一个任务时，应串行执行
      rollbackRecords_ParallelRollbackEnabledAndAsyncRollbackNotEnabled_SingleTaskGiven_ShouldExecuteTasksSerially()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置并行回滚功能已启用
    when(config.isAsyncRollbackEnabled()).thenReturn(false); // 配置模拟对象，设置异步回滚功能未启用

    // A single task // 单任务注释
    tasks = Collections.singletonList(task); // 创建只包含一个任务的列表

    // Act // 测试执行阶段注释
    parallelExecutor.rollbackRecords(tasks, TX_ID); // 调用并行执行器的rollbackRecords方法，回滚记录

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证任务被执行1次，确认任务被执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认单任务不使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行回滚启用且异步回滚未启用且任务抛出执行异常时，不应停止运行后续任务
      rollbackRecords_ParallelRollbackEnabledAndAsyncRollbackNotEnabled_ExecutionExceptionThrownByTask_ShouldNotStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置并行回滚功能已启用
    when(config.isAsyncRollbackEnabled()).thenReturn(false); // 配置模拟对象，设置异步回滚功能未启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.rollbackRecords(tasks, TX_ID)) // 验证调用rollbackRecords方法时抛出异常
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行回滚启用且异步回滚启用时，任务应并行异步执行
      rollbackRecords_ParallelRollbackEnabledAndAsyncRollbackEnabled_ShouldExecuteTasksInParallelAndAsynchronously()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置并行回滚功能已启用
    when(config.isAsyncRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置异步回滚功能已启用

    // Act // 测试执行阶段注释
    parallelExecutor.rollbackRecords(tasks, TX_ID); // 调用并行执行器的rollbackRecords方法，并行异步回滚记录

    // Assert // 测试断言阶段注释
    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行3次，确认异步执行可能未完成
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行回滚启用且异步回滚启用但只有一个任务时，应并行异步执行
      rollbackRecords_ParallelRollbackEnabledAndAsyncRollbackEnabled_SingleTaskGiven_ShouldExecuteTasksInParallelAndAsynchronously()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置并行回滚功能已启用
    when(config.isAsyncRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置异步回滚功能已启用

    // A single task // 单任务注释
    tasks = Collections.singletonList(task); // 创建只包含一个任务的列表

    // Act // 测试执行阶段注释
    parallelExecutor.rollbackRecords(tasks, TX_ID); // 调用并行执行器的rollbackRecords方法，并行异步回滚记录

    // Assert // 测试断言阶段注释
    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行1次，确认异步执行可能未完成
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用1次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行回滚启用且异步回滚启用且任务抛出执行异常时，不应停止运行后续任务且不抛出异常
      rollbackRecords_ParallelRollbackEnabledAndAsyncRollbackEnabled_ExecutionExceptionThrownByTask_ShouldNotStopRunningTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置并行回滚功能已启用
    when(config.isAsyncRollbackEnabled()).thenReturn(true); // 配置模拟对象，设置异步回滚功能已启用
    doThrow(ExecutionException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatCode(() -> parallelExecutor.rollbackRecords(tasks, TX_ID)).doesNotThrowAnyException(); // 验证调用rollbackRecords方法时不抛出任何异常

    verify(task, atMost(tasks.size())).run(); // 验证任务最多被执行3次，确认异步执行可能未完成
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void executeImplicitPreRead_ParallelImplicitPreReadNotEnabled_ShouldExecuteTasksSerially() // 测试方法：验证当并行隐式预读未启用时，任务应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelImplicitPreReadEnabled()).thenReturn(false); // 配置模拟对象，设置并行隐式预读功能未启用

    // Act // 测试执行阶段注释
    parallelExecutor.executeImplicitPreRead(tasks, TX_ID); // 调用并行执行器的executeImplicitPreRead方法，执行隐式预读

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认串行执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行隐式预读未启用且任务抛出CRUD异常时，应抛出CRUD异常
      executeImplicitPreRead_ParallelImplicitPreReadNotEnabled_CrudExceptionThrownByTask_ShouldThrowCrudException()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelImplicitPreReadEnabled()).thenReturn(false); // 配置模拟对象，设置并行隐式预读功能未启用
    doThrow(CrudException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出CrudException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.executeImplicitPreRead(tasks, TX_ID)) // 验证调用executeImplicitPreRead方法时抛出异常
        .isInstanceOf(CrudException.class); // 断言抛出的异常是CrudException类型
  }

  @Test // JUnit5注解，标记测试方法
  public void executeImplicitPreRead_ParallelImplicitPreReadEnabled_ShouldExecuteTasksInParallel() // 测试方法：验证当并行隐式预读启用时，任务应并行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelImplicitPreReadEnabled()).thenReturn(true); // 配置模拟对象，设置并行隐式预读功能已启用

    // Act // 测试执行阶段注释
    parallelExecutor.executeImplicitPreRead(tasks, TX_ID); // 调用并行执行器的executeImplicitPreRead方法，并行执行隐式预读

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认所有任务都执行
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当并行隐式预读启用且任务抛出CRUD异常时，应抛出CRUD异常
      executeImplicitPreRead_ParallelImplicitPreReadEnabled_CrudExceptionThrownByTask_ShouldThrowCrudException()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelImplicitPreReadEnabled()).thenReturn(true); // 配置模拟对象，设置并行隐式预读功能已启用
    doThrow(CrudException.class).when(task).run(); // 配置模拟任务，当执行run方法时抛出CrudException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy(() -> parallelExecutor.executeImplicitPreRead(tasks, TX_ID)) // 验证调用executeImplicitPreRead方法时抛出异常
        .isInstanceOf(CrudException.class); // 断言抛出的异常是CrudException类型
  }

  @Test // JUnit5注解，标记测试方法
  public void executeTasks_SingleTaskAndNoWaitFalse_ShouldExecuteDirectly() // 测试方法：验证当只有一个任务且noWait为false时，应直接执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    List<ParallelExecutorTask> tasks = Collections.singletonList(task); // 创建只包含一个任务的列表
    boolean parallel = true; // Should be ignored // 并行标志应为true但会被忽略
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = true; // 遇到错误停止标志设置为true

    // Act // 测试执行阶段注释
    parallelExecutor.executeTasks(tasks, parallel, noWait, stopOnError, "test", TX_ID); // 调用executeTasks方法执行任务

    // Assert // 测试断言阶段注释
    verify(task).run(); // 验证任务被执行一次
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认直接执行
  }

  @Test // JUnit5注解，标记测试方法
  public void executeTasks_SingleTaskAndNoWaitTrue_ShouldUseParallelExecution() // 测试方法：验证当只有一个任务且noWait为true时，应使用并行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    when(config.isParallelPreparationEnabled()).thenReturn(true); // 配置模拟对象，设置并行准备功能已启用

    List<ParallelExecutorTask> tasks = Collections.singletonList(task); // 创建只包含一个任务的列表
    boolean parallel = true; // 并行标志设置为true
    boolean noWait = true; // 不等待标志设置为true
    boolean stopOnError = false; // 遇到错误停止标志设置为false

    // Act // 测试执行阶段注释
    parallelExecutor.executeTasks(tasks, parallel, noWait, stopOnError, "test", TX_ID); // 调用executeTasks方法执行任务

    // Assert // 测试断言阶段注释
    verify(parallelExecutorService).execute(any()); // 验证线程池的execute方法被调用，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void executeTasks_ParallelTrue_ShouldExecuteTasksInParallel() // 测试方法：验证当parallel为true时，任务应并行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    boolean parallel = true; // 并行标志设置为true
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = false; // 遇到错误停止标志设置为false

    // Act // 测试执行阶段注释
    parallelExecutor.executeTasks(tasks, parallel, noWait, stopOnError, "test", TX_ID); // 调用executeTasks方法执行任务

    // Assert // 测试断言阶段注释
    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void executeTasks_ParallelFalse_ShouldExecuteTasksSerially() // 测试方法：验证当parallel为false时，任务应串行执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    boolean parallel = false; // 并行标志设置为false
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = false; // 遇到错误停止标志设置为false

    // Act // 测试执行阶段注释
    parallelExecutor.executeTasks(tasks, parallel, noWait, stopOnError, "test", TX_ID); // 调用executeTasks方法执行任务

    // Assert // 测试断言阶段注释
    verify(task, times(tasks.size())).run(); // 验证每个任务都被执行了（3次），确认串行执行
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void executeTasks_ParallelTrueAndStopOnErrorTrue_ExceptionThrown_ShouldStopExecution() // 测试方法：验证当parallel为true且stopOnError为true时抛出异常，应停止执行
      throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    boolean parallel = true; // 并行标志设置为true
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = true; // 遇到错误停止标志设置为true

    doThrow(new ExecutionException("Test exception")).when(task).run(); // 配置模拟任务，当执行run方法时抛出ExecutionException

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy( // 验证调用executeTasks方法时抛出异常
            () ->
                parallelExecutor.executeTasks(tasks, parallel, noWait, stopOnError, "test", TX_ID))
        .isInstanceOf(ExecutionException.class) // 断言抛出的异常是ExecutionException类型
        .hasMessage("Test exception"); // 断言异常消息为"Test exception"

    verify(parallelExecutorService, times(tasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当parallel为true且stopOnError为false时抛出异常，应继续执行其他任务
      executeTasks_ParallelTrueAndStopOnErrorFalse_ExceptionThrown_ShouldContinueOtherTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    boolean parallel = true; // 并行标志设置为true
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = false; // 遇到错误停止标志设置为false

    ParallelExecutorTask failingTask = mock(ParallelExecutorTask.class); // 创建一个会失败的模拟任务
    doThrow(new ExecutionException("Test exception")).when(failingTask).run(); // 配置失败任务，当执行run方法时抛出ExecutionException

    List<ParallelExecutorTask> mixedTasks = Arrays.asList(failingTask, task); // 创建包含失败任务和正常任务的列表

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy( // 验证调用executeTasks方法时抛出异常
            () ->
                parallelExecutor.executeTasks(
                    mixedTasks, parallel, noWait, stopOnError, "test", TX_ID))
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(parallelExecutorService, times(mixedTasks.size())).execute(any()); // 验证线程池的execute方法被调用2次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当parallel为true且stopOnError为false时多个任务抛出异常，应继续执行其他任务
      executeTasks_ParallelTrueAndStopOnErrorFalse_ExceptionThrownByMultipleTasks_ShouldContinueOtherTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    boolean parallel = true; // 并行标志设置为true
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = false; // 遇到错误停止标志设置为false

    ExecutionException executionException1 = new ExecutionException("Test exception1"); // 创建第一个执行异常
    ParallelExecutorTask failingTask1 = mock(ParallelExecutorTask.class); // 创建第一个会失败的模拟任务
    doThrow(executionException1).when(failingTask1).run(); // 配置第一个失败任务，当执行run方法时抛出executionException1

    ExecutionException executionException2 = new ExecutionException("Test exception2"); // 创建第二个执行异常
    ParallelExecutorTask failingTask2 = mock(ParallelExecutorTask.class); // 创建第二个会失败的模拟任务
    doThrow(executionException2).when(failingTask2).run(); // 配置第二个失败任务，当执行run方法时抛出executionException2

    List<ParallelExecutorTask> mixedTasks = Arrays.asList(failingTask1, failingTask2, task); // 创建包含两个失败任务和一个正常任务的列表

    // Act // 测试执行阶段注释
    Exception exception = // 捕获异常
        catchException( // 使用catchException捕获异常
            () ->
                parallelExecutor.executeTasks(
                    mixedTasks, parallel, noWait, stopOnError, "test", TX_ID)); // 调用executeTasks方法执行任务

    // Assert // 测试断言阶段注释
    assertThat(exception) // 断言捕获的异常
        .satisfiesAnyOf( // 满足以下任一条件
            e ->
                assertThat(e) // 断言异常
                    .isEqualTo(executionException1) // 等于第一个执行异常
                    .hasSuppressedException(executionException2), // 且包含被抑制的第二个执行异常
            e ->
                assertThat(e) // 断言异常
                    .isEqualTo(executionException2) // 等于第二个执行异常
                    .hasSuppressedException(executionException1)); // 且包含被抑制的第一个执行异常

    verify(parallelExecutorService, times(mixedTasks.size())).execute(any()); // 验证线程池的execute方法被调用3次，确认使用了并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当parallel为false且stopOnError为false时抛出异常，应继续执行其他任务
      executeTasks_ParallelFalseAndStopOnErrorFalse_ExceptionThrown_ShouldContinueOtherTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    boolean parallel = false; // 并行标志设置为false
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = false; // 遇到错误停止标志设置为false

    ParallelExecutorTask failingTask = mock(ParallelExecutorTask.class); // 创建一个会失败的模拟任务
    doThrow(new ExecutionException("Test exception")).when(failingTask).run(); // 配置失败任务，当执行run方法时抛出ExecutionException

    List<ParallelExecutorTask> mixedTasks = Arrays.asList(failingTask, task); // 创建包含失败任务和正常任务的列表

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy( // 验证调用executeTasks方法时抛出异常
            () ->
                parallelExecutor.executeTasks(
                    mixedTasks, parallel, noWait, stopOnError, "test", TX_ID))
        .isInstanceOf(ExecutionException.class); // 断言抛出的异常是ExecutionException类型

    verify(failingTask, only()).run(); // 验证失败任务只被执行一次
    verify(task, only()).run(); // 验证正常任务只被执行一次
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }

  @Test // JUnit5注解，标记测试方法
  public void // 测试方法：验证当parallel为false且stopOnError为false时多个任务抛出异常，应继续执行其他任务
      executeTasks_ParallelFalseAndStopOnErrorFalse_ExceptionThrownByMultipleTasks_ShouldContinueOtherTasks()
          throws ExecutionException, ValidationConflictException, CrudException { // 方法声明可能抛出存储执行异常、验证冲突异常和CRUD异常
    // Arrange // 测试准备阶段注释
    boolean parallel = false; // 并行标志设置为false
    boolean noWait = false; // 不等待标志设置为false
    boolean stopOnError = false; // 遇到错误停止标志设置为false

    ExecutionException executionException1 = new ExecutionException("Test exception1"); // 创建第一个执行异常
    ParallelExecutorTask failingTask1 = mock(ParallelExecutorTask.class); // 创建第一个会失败的模拟任务
    doThrow(executionException1).when(failingTask1).run(); // 配置第一个失败任务，当执行run方法时抛出executionException1

    ExecutionException executionException2 = new ExecutionException("Test exception2"); // 创建第二个执行异常
    ParallelExecutorTask failingTask2 = mock(ParallelExecutorTask.class); // 创建第二个会失败的模拟任务
    doThrow(executionException2).when(failingTask2).run(); // 配置第二个失败任务，当执行run方法时抛出executionException2

    List<ParallelExecutorTask> mixedTasks = Arrays.asList(failingTask1, failingTask2, task); // 创建包含两个失败任务和一个正常任务的列表

    // Act Assert // 测试执行和断言合并注释
    assertThatThrownBy( // 验证调用executeTasks方法时抛出异常
            () ->
                parallelExecutor.executeTasks(
                    mixedTasks, parallel, noWait, stopOnError, "test", TX_ID))
        .isEqualTo(executionException1) // 断言抛出的异常等于第一个执行异常
        .hasSuppressedException(executionException2); // 断言异常包含被抑制的第二个执行异常

    verify(failingTask1, only()).run(); // 验证第一个失败任务只被执行一次
    verify(failingTask2, only()).run(); // 验证第二个失败任务只被执行一次
    verify(task, only()).run(); // 验证正常任务只被执行一次
    verify(parallelExecutorService, never()).execute(any()); // 验证线程池的execute方法从未被调用，确认未使用并行执行
  }
}