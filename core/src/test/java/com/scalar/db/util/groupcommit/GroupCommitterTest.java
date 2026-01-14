package com.scalar.db.util.groupcommit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import com.google.common.util.concurrent.Uninterruptibles;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class) // 使用Mockito扩展来支持Mock对象的创建和注入
class GroupCommitterTest { // GroupCommitter的单元测试类，用于测试批量提交协调器的各种行为
  private static final int OLD_GROUP_ABORT_TIMEOUT_MILLIS = 10000; // 旧组中止超时时间（毫秒）
  private static final int TIMEOUT_CHECK_INTERVAL_MILLIS = 10; // 超时检查间隔时间（毫秒）

  @Mock private Emittable<String, String, Integer> emitter; // Mock的发射器接口，用于模拟批量提交的发射行为
  @Mock private GroupManager<String, String, String, String, String, Integer> groupManager; // Mock的组管理器，用于管理组的状态和生命周期

  @Mock
  private GroupSizeFixWorker<String, String, String, String, String, Integer> groupSizeFixWorker; // Mock的组大小修复工作器，用于处理组大小固定的逻辑

  @Mock
  private DelayedSlotMoveWorker<String, String, String, String, String, Integer>
      delayedSlotMoveWorker; // Mock的延迟槽移动工作器，用于处理延迟槽的移动逻辑

  @Mock
  private GroupCleanupWorker<String, String, String, String, String, Integer> groupCleanupWorker; // Mock的组清理工作器，用于清理已完成的组

  @Mock private GroupCommitMonitor groupCommitMonitor; // Mock的组提交监控器，用于监控组提交的状态
  @Mock private GroupCommitMetrics groupCommitMetrics; // Mock的组提交指标收集器，用于收集组提交的性能指标

  private final AtomicBoolean testableGroupCommitterGroupManagerCreated = new AtomicBoolean(); // 原子布尔值，标记测试用的GroupManager是否已创建
  private final AtomicBoolean testableGroupCommitterGroupSizeFixWorkerCreated = new AtomicBoolean(); // 原子布尔值，标记测试用的GroupSizeFixWorker是否已创建
  private final AtomicBoolean testableGroupCommitterDelayedSlotMoveWorkerCreated =
      new AtomicBoolean(); // 原子布尔值，标记测试用的DelayedSlotMoveWorker是否已创建
  private final AtomicBoolean testableGroupCommitterGroupCleanupWorkerCreated = new AtomicBoolean(); // 原子布尔值，标记测试用的GroupCleanupWorker是否已创建
  private final AtomicBoolean testableGroupCommitterGroupCommitMonitorCreated = new AtomicBoolean(); // 原子布尔值，标记测试用的GroupCommitMonitor是否已创建

  // Use only a single instance at most in a test case.
  private class TestableGroupCommitter // 可测试的GroupCommitter子类，用于在测试中验证各个组件的创建
      extends GroupCommitter<String, String, String, String, String, Integer> { // 继承GroupCommitter，使用String作为键类型，Integer作为值类型

    TestableGroupCommitter( // TestableGroupCommitter的构造函数
        GroupCommitConfig config, // 组提交配置对象
        GroupCommitKeyManipulator<String, String, String, String, String> keyManipulator) { // 组提交键操作器
      super("test", config, keyManipulator); // 调用父类构造函数，设置标签为"test"
    }

    @Override
    GroupManager<String, String, String, String, String, Integer> createGroupManager( // 重写创建组管理器的方法
        GroupCommitConfig config, // 组提交配置对象
        GroupCommitKeyManipulator<String, String, String, String, String> keyManipulator) { // 组提交键操作器
      testableGroupCommitterGroupManagerCreated.set(true); // 设置GroupManager已创建的标志为true
      return groupManager; // 返回Mock的GroupManager对象
    }

    @Override
    GroupSizeFixWorker<String, String, String, String, String, Integer> createGroupSizeFixWorker( // 重写创建组大小修复工作器的方法
        String label, // 组标签
        GroupCommitConfig config, // 组提交配置对象
        GroupManager<String, String, String, String, String, Integer> groupManager, // 组管理器
        DelayedSlotMoveWorker<String, String, String, String, String, Integer>
            delayedSlotMoveWorker, // 延迟槽移动工作器
        GroupCleanupWorker<String, String, String, String, String, Integer> groupCleanupWorker) { // 组清理工作器
      testableGroupCommitterGroupSizeFixWorkerCreated.set(true); // 设置GroupSizeFixWorker已创建的标志为true
      return groupSizeFixWorker; // 返回Mock的GroupSizeFixWorker对象
    }

    @Override
    DelayedSlotMoveWorker<String, String, String, String, String, Integer>
        createDelayedSlotMoveWorker( // 重写创建延迟槽移动工作器的方法
            String label, // 组标签
            GroupCommitConfig config, // 组提交配置对象
            GroupManager<String, String, String, String, String, Integer> groupManager, // 组管理器
            GroupCleanupWorker<String, String, String, String, String, Integer>
                groupCleanupWorker) { // 组清理工作器
      testableGroupCommitterDelayedSlotMoveWorkerCreated.set(true); // 设置DelayedSlotMoveWorker已创建的标志为true
      return delayedSlotMoveWorker; // 返回Mock的DelayedSlotMoveWorker对象
    }

    @Override
    GroupCleanupWorker<String, String, String, String, String, Integer> createGroupCleanupWorker( // 重写创建组清理工作器的方法
        String label, // 组标签
        GroupCommitConfig config, // 组提交配置对象
        GroupManager<String, String, String, String, String, Integer> groupManager) { // 组管理器
      testableGroupCommitterGroupCleanupWorkerCreated.set(true); // 设置GroupCleanupWorker已创建的标志为true
      return groupCleanupWorker; // 返回Mock的GroupCleanupWorker对象
    }

    @Override
    GroupCommitMonitor createGroupCommitMonitor(String label) { // 重写创建组提交监控器的方法
      testableGroupCommitterGroupCommitMonitorCreated.set(true); // 设置GroupCommitMonitor已创建的标志为true
      return groupCommitMonitor; // 返回Mock的GroupCommitMonitor对象
    }

    @Override
    GroupCommitMetrics getMetrics() { // 重写获取指标的方法
      return groupCommitMetrics; // 返回Mock的GroupCommitMetrics对象
    }
  }

  @BeforeEach
  void setUp() { // 每个测试方法执行前的初始化方法
    testableGroupCommitterGroupManagerCreated.set(false); // 重置GroupManager创建标志为false
    testableGroupCommitterGroupSizeFixWorkerCreated.set(false); // 重置GroupSizeFixWorker创建标志为false
    testableGroupCommitterDelayedSlotMoveWorkerCreated.set(false); // 重置DelayedSlotMoveWorker创建标志为false
    testableGroupCommitterGroupCleanupWorkerCreated.set(false); // 重置GroupCleanupWorker创建标志为false
    testableGroupCommitterGroupCommitMonitorCreated.set(false); // 重置GroupCommitMonitor创建标志为false
  }

  private GroupCommitter<String, String, String, String, String, Integer> createGroupCommitter( // 创建GroupCommitter实例的辅助方法
      int slotCapacity, // 槽容量，即一个组最多包含的槽位数量
      int groupSizeFixTimeoutMillis, // 组大小固定超时时间（毫秒）
      int delayedSlotMoveTimeoutMillis) { // 延迟槽移动超时时间（毫秒）
    return new GroupCommitter<>( // 创建并返回新的GroupCommitter实例
        "test", // 设置标签为"test"
        new GroupCommitConfig( // 创建组提交配置对象
            slotCapacity, // 槽容量
            groupSizeFixTimeoutMillis, // 组大小固定超时时间
            delayedSlotMoveTimeoutMillis, // 延迟槽移动超时时间
            OLD_GROUP_ABORT_TIMEOUT_MILLIS, // 旧组中止超时时间
            TIMEOUT_CHECK_INTERVAL_MILLIS), // 超时检查间隔时间
        new TestableGroupCommitKeyManipulator()); // 创建测试用的键操作器
  }

  @Test
  void initialize_GivenMetricsMonitorLogEnabled_ShouldStartAllWorkers() { // 测试方法：当启用指标监控日志时，应该启动所有工作器
    // Arrange
    // Act
    try (TestableGroupCommitter ignored = // 使用try-with-resources创建TestableGroupCommitter实例
        new TestableGroupCommitter( // 创建TestableGroupCommitter实例
            new GroupCommitConfig(20, 100, 400, 60, 10, true), // 创建配置，启用指标监控日志
            new TestableGroupCommitKeyManipulator())) { // 创建测试用的键操作器
      // Assert
      assertThat(testableGroupCommitterGroupManagerCreated.get()).isTrue(); // 验证GroupManager已创建
      assertThat(testableGroupCommitterGroupSizeFixWorkerCreated.get()).isTrue(); // 验证GroupSizeFixWorker已创建
      assertThat(testableGroupCommitterDelayedSlotMoveWorkerCreated.get()).isTrue(); // 验证DelayedSlotMoveWorker已创建
      assertThat(testableGroupCommitterGroupCleanupWorkerCreated.get()).isTrue(); // 验证GroupCleanupWorker已创建
      assertThat(testableGroupCommitterGroupCommitMonitorCreated.get()).isTrue(); // 验证GroupCommitMonitor已创建
    }
  }

  @Test
  void initialize_GivenMetricsMonitorLogDisalbled_ShouldStartAllWorkersExceptForMonitor() { // 测试方法：当禁用指标监控日志时，应该启动除监控器外的所有工作器
    // Arrange
    // Act
    try (TestableGroupCommitter ignored = // 使用try-with-resources创建TestableGroupCommitter实例
        new TestableGroupCommitter( // 创建TestableGroupCommitter实例
            new GroupCommitConfig(20, 100, 400, 60, 10, false), // 创建配置，禁用指标监控日志
            new TestableGroupCommitKeyManipulator())) { // 创建测试用的键操作器
      // Assert
      assertThat(testableGroupCommitterGroupManagerCreated.get()).isTrue(); // 验证GroupManager已创建
      assertThat(testableGroupCommitterGroupSizeFixWorkerCreated.get()).isTrue(); // 验证GroupSizeFixWorker已创建
      assertThat(testableGroupCommitterDelayedSlotMoveWorkerCreated.get()).isTrue(); // 验证DelayedSlotMoveWorker已创建
      assertThat(testableGroupCommitterGroupCleanupWorkerCreated.get()).isTrue(); // 验证GroupCleanupWorker已创建
      assertThat(testableGroupCommitterGroupCommitMonitorCreated.get()).isFalse(); // 验证GroupCommitMonitor未创建
    }
  }

  @Test
  void reserve_GivenArbitraryChildKey_ShouldReturnFullKeyProperly() throws Exception { // 测试方法：给定任意子键时，应该正确返回完整键
    // Arrange
    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400)) { // 创建槽容量为2的GroupCommitter
      groupCommitter.setEmitter(emitter); // 设置发射器

      // Act
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位，获取完整键
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位，获取完整键
      String fullKey3 = groupCommitter.reserve("child-key-3"); // 预留第三个槽位，获取完整键（将创建新组）

      // Assert
      assertThat(fullKey1).isEqualTo("0000:child-key-1"); // 验证第一个完整键格式正确
      assertThat(fullKey2).isEqualTo("0000:child-key-2"); // 验证第二个完整键格式正确
      assertThat(fullKey3).isEqualTo("0001:child-key-3"); // 验证第三个完整键格式正确（新组）

      verify(emitter, never()).emitNormalGroup(any(), any()); // 验证未调用正常组的发射方法
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法

      groupCommitter.remove(fullKey1); // 移除第一个槽位
      groupCommitter.remove(fullKey2); // 移除第二个槽位
      groupCommitter.remove(fullKey3); // 移除第三个槽位
    }
  }

  @Test
  void reserve_WhenAlreadyClosed_ShouldThrowException() { // 测试方法：当已关闭时预留槽位应该抛出异常
    // Arrange
    GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400); // 创建槽容量为2的GroupCommitter
    groupCommitter.setEmitter(emitter); // 设置发射器
    groupCommitter.close(); // 关闭GroupCommitter

    // Act
    // Assert
    assertThrows(GroupCommitException.class, () -> groupCommitter.reserve("child-key")); // 验证预留操作抛出GroupCommitException异常
  }

  @Test
  void ready_WhenTwoSlotsAreReadyInNormalGroup_WithSuccessfulEmitTask_ShouldEmitThem() // 测试方法：当正常组中有两个槽位就绪且发射任务成功时，应该发射它们
      throws Exception {
    // Arrange
    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400)) { // 创建槽容量为2的GroupCommitter
      groupCommitter.setEmitter(emitter); // 设置发射器
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建线程池

      // Reserve 3 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      String fullKey3 = groupCommitter.reserve("child-key-3"); // 预留第三个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")])
      // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")])

      // Act

      List<Future<?>> futures = new ArrayList<>(); // 创建Future列表用于跟踪异步任务
      // Mark the 2 slots in the first group as ready by putting values.
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey1, 11))); // 在线程中标记第一个槽位就绪，值为11
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey2, 22))); // 在线程中标记第二个槽位就绪，值为22
      executorService.shutdown(); // 关闭线程池，不再接受新任务
      // Wait until they're done.
      for (Future<?> future : futures) { // 遍历所有Future
        future.get(); // 等待任务完成
      }
      // There should be the following groups at this moment.
      // - NormalGroup("0000", DONE, slots:[Slot("child-key-1"), Slot("child-key-2")])
      // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")])

      // Assert
      verify(emitter).emitNormalGroup("0000", Arrays.asList(11, 22)); // 验证调用了正常组的发射方法，包含值11和22
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法

      groupCommitter.remove(fullKey3); // 移除第三个槽位
    }
  }

  @Test
  void ready_WhenTwoSlotsAreReadyInNormalGroup_WithFailingEmitTask_ShouldFail() throws Exception { // 测试方法：当正常组中有两个槽位就绪但发射任务失败时，应该失败
    // Arrange
    Emittable<String, String, Integer> failingEmitter = // 创建会失败的发射器
        spy( // 使用spy包装发射器以便验证方法调用
            new Emittable<String, String, Integer>() { // 创建匿名内部类实现Emittable接口
              @Override
              public void emitNormalGroup(String parentKey, List<Integer> values) { // 重写发射正常组的方法
                throw new RuntimeException("Something is wrong"); // 抛出运行时异常
              }

              @Override
              public void emitDelayedGroup(String fullKey, Integer value) throws Exception { // 重写发射延迟组的方法
                throw new RuntimeException("Something is wrong"); // 抛出运行时异常
              }
            });

    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400)) { // 创建槽容量为2的GroupCommitter
      groupCommitter.setEmitter(failingEmitter); // 设置会失败的发射器
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建线程池

      // Reserve 3 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      String fullKey3 = groupCommitter.reserve("child-key-3"); // 预留第三个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")])
      // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")])

      // Act

      List<Future<?>> futures = new ArrayList<>(); // 创建Future列表用于跟踪异步任务
      // Mark the 2 slots in the first group as ready by putting values.
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey1, 11))); // 在线程中标记第一个槽位就绪，值为11
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey2, 22))); // 在线程中标记第二个槽位就绪，值为22
      executorService.shutdown(); // 关闭线程池，不再接受新任务
      // Wait until they're done.
      for (Future<?> future : futures) { // 遍历所有Future
        // All `ready()` method calls must throw an exception.
        Throwable cause = assertThrows(ExecutionException.class, future::get).getCause(); // 捕获ExecutionException并获取其根本原因
        assertThat(cause).isInstanceOf(GroupCommitException.class); // 验证根本原因是GroupCommitException
      }
      // There should be the following groups at this moment.
      // - NormalGroup("0000", DONE, slots:[Slot("child-key-1"), Slot("child-key-2")])
      // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")])

      // Assert
      verify(failingEmitter).emitNormalGroup("0000", Arrays.asList(11, 22)); // 验证调用了正常组的发射方法
      verify(failingEmitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法

      groupCommitter.remove(fullKey3); // 移除第三个槽位
    }
  }

  @Test
  void ready_WhenOnlyOneOfTwoSlotsIsReadyInNormalGroup_ShouldJustWait() throws Exception { // 测试方法：当正常组中只有一个槽位就绪时，应该等待
    // Arrange

    // `delayedSlotMoveTimeoutMillis` is enough long to wait `ready()`.
    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 2000)) { // 创建延迟槽移动超时时间为2000毫秒的GroupCommitter
      groupCommitter.setEmitter(emitter); // 设置发射器
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建线程池

      // Reserve 3 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      String fullKey3 = groupCommitter.reserve("child-key-3"); // 预留第三个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")])
      // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")])

      // Act

      // Mark the first slot as ready by putting a value.
      Future<?> future = executorService.submit(() -> groupCommitter.ready(fullKey1, 11)); // 在线程中标记第一个槽位就绪，值为11
      executorService.shutdown(); // 关闭线程池，不再接受新任务
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot(READY, "child-key-1"), Slot("child-key-2")])
      // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")])

      // Assert

      // The other slot is not ready and DelayedSlotMoveWorker hasn't moved it to a DelayedGroup
      // yet.
      // So, this timeout must happen.
      assertThrows(TimeoutException.class, () -> future.get(1000, TimeUnit.MILLISECONDS)); // 验证在1000毫秒内超时
      verify(emitter, never()).emitNormalGroup(any(), any()); // 验证未调用正常组的发射方法
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法

      groupCommitter.remove(fullKey1); // 移除第一个槽位
      groupCommitter.remove(fullKey2); // 移除第二个槽位
      groupCommitter.remove(fullKey3); // 移除第三个槽位
    }
  }

  @Test
  void ready_WhenSlotIsReadyInDelayedGroup_WithSuccessfulEmitTask_ShouldEmitThem() // 测试方法：当延迟组中的槽位就绪且发射任务成功时，应该发射它们
      throws Exception {
    // Arrange
    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400)) { // 创建槽容量为2的GroupCommitter
      groupCommitter.setEmitter(emitter); // 设置发射器
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建线程池

      // Reserve 2 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")])

      // Prepare a DelayedGroup.
      List<Future<?>> futures = new ArrayList<>(); // 创建Future列表用于跟踪异步任务
      // Mark the first slot in the first group as ready by putting a value.
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey1, 11))); // 在线程中标记第一个槽位就绪，值为11
      // Wait for the move of the delayed second slot to a DelayedGroup.
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 等待1000毫秒，让延迟槽移动工作器将第二个槽位移动到延迟组
      // There should be the following groups at this moment.
      // - NormalGroup("0000", DONE, slots:[Slot(READY, "child-key-1")])
      // - DelayedGroup("0000:child-key-2", SIZE-FIXED, slots:[Slot("child-key-2")])
      verify(emitter).emitNormalGroup("0000", Collections.singletonList(11)); // 验证调用了正常组的发射方法，包含值11
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法

      // Act

      // Mark the second slot in the second group as ready by putting values.
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey2, 22))); // 在线程中标记第二个槽位就绪，值为22
      executorService.shutdown(); // 关闭线程池，不再接受新任务
      // Wait until they're done.
      for (Future<?> future : futures) { // 遍历所有Future
        future.get(); // 等待任务完成
      }
      // There should be the following groups at this moment.
      // - NormalGroup("0000", DONE, slots:[Slot(READY, "child-key-1")])
      // - DelayedGroup("0000:child-key-2", DONE, slots:[Slot("child-key-2")])

      // Assert
      verify(emitter).emitDelayedGroup("0000:child-key-2", 22); // 验证调用了延迟组的发射方法，值为22
    }
  }

  @Test
  void ready_WhenSlotIsReadyInDelayedGroup_WithFailingEmitTask_ShouldFail() throws Exception { // 测试方法：当延迟组中的槽位就绪但发射任务失败时，应该失败
    // Arrange
    Emittable<String, String, Integer> failingEmitter = // 创建会失败的发射器
        spy( // 使用spy包装发射器以便验证方法调用
            new Emittable<String, String, Integer>() { // 创建匿名内部类实现Emittable接口
              @Override
              public void emitNormalGroup(String parentKey, List<Integer> values) { // 重写发射正常组的方法
                throw new RuntimeException("Something is wrong"); // 抛出运行时异常
              }

              @Override
              public void emitDelayedGroup(String fullKey, Integer value) throws Exception { // 重写发射延迟组的方法
                throw new RuntimeException("Something is wrong"); // 抛出运行时异常
              }
            });

    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400)) { // 创建槽容量为2的GroupCommitter
      groupCommitter.setEmitter(failingEmitter); // 设置会失败的发射器
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建线程池

      // Reserve 3 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")])

      // Prepare a DelayedGroup.
      List<Future<?>> futures = new ArrayList<>(); // 创建Future列表用于跟踪异步任务
      // Mark the first slot in the first group as ready by putting a value.
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey1, 11))); // 在线程中标记第一个槽位就绪，值为11
      // Wait for the move of the delayed second slot to a DelayedGroup.
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 等待1000毫秒，让延迟槽移动工作器将第二个槽位移动到延迟组
      // There should be the following groups at this moment.
      // - NormalGroup("0000", DONE, slots:[Slot(READY, "child-key-1")])
      // - DelayedGroup("0000:child-key-2", SIZE-FIXED, slots:[Slot("child-key-2")])
      verify(failingEmitter).emitNormalGroup("0000", Collections.singletonList(11)); // 验证调用了正常组的发射方法，包含值11
      verify(failingEmitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法

      // Act

      // Mark the second slot in the second group as ready by putting values.
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey2, 22))); // 在线程中标记第二个槽位就绪，值为22
      executorService.shutdown(); // 关闭线程池，不再接受新任务
      // Wait until they're done.
      for (Future<?> future : futures) { // 遍历所有Future
        // All `ready()` method calls must throw an exception.
        Throwable cause = assertThrows(ExecutionException.class, future::get).getCause(); // 捕获ExecutionException并获取其根本原因
        assertThat(cause).isInstanceOf(GroupCommitException.class); // 验证根本原因是GroupCommitException
      }
      // There should be the following groups at this moment.
      // - NormalGroup("0000", DONE, slots:[Slot(READY, "child-key-1")])
      // - DelayedGroup("0000:child-key-2", DONE, slots:[Slot("child-key-2")])

      // Assert
      verify(failingEmitter).emitDelayedGroup("0000:child-key-2", 22); // 验证调用了延迟组的发射方法，值为22
    }
  }

  @Test
  void remove_GivenKeyForOpenGroup_ShouldRemoveIt() throws Exception { // 测试方法：给定开放组的键时，应该移除它
    // Arrange
    // `slotCapacity` is 3 to prevent the group from being size-fixed.
    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(3, 100, 400)) { // 创建槽容量为3的GroupCommitter，防止组大小固定
      groupCommitter.setEmitter(emitter); // 设置发射器

      // Reserve 2 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", OPEN, slots:[Slot("child-key-1"), Slot("child-key-2")])

      // Act
      // Assert

      // Remove the 2 slots from the open group.
      groupCommitter.remove(fullKey1); // 移除第一个槽位
      groupCommitter.remove(fullKey2); // 移除第二个槽位
      // There should be no group at this moment.

      // The slots are already removed and these operations must fail.
      assertThrows(GroupCommitConflictException.class, () -> groupCommitter.ready(fullKey1, 42)); // 验证对已移除槽位的ready操作抛出异常
      assertThrows(GroupCommitConflictException.class, () -> groupCommitter.ready(fullKey2, 42)); // 验证对已移除槽位的ready操作抛出异常
      verify(emitter, never()).emitNormalGroup(any(), any()); // 验证未调用正常组的发射方法
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法
    }
  }

  @Test
  void remove_GivenKeyForSizeFixedGroup_ShouldRemoveIt() throws Exception { // 测试方法：给定大小固定组的键时，应该移除它
    // Arrange
    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400)) { // 创建槽容量为2的GroupCommitter
      groupCommitter.setEmitter(emitter); // 设置发射器

      // Reserve 2 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")])

      // Act
      // Assert

      // Remove the 2 slots from the size-fixed group.
      groupCommitter.remove(fullKey1); // 移除第一个槽位
      groupCommitter.remove(fullKey2); // 移除第二个槽位
      // There should be no group at this moment.

      // The slots are already removed and these operations must fail.
      assertThrows(GroupCommitConflictException.class, () -> groupCommitter.ready(fullKey1, 42)); // 验证对已移除槽位的ready操作抛出异常
      assertThrows(GroupCommitConflictException.class, () -> groupCommitter.ready(fullKey2, 42)); // 验证对已移除槽位的ready操作抛出异常
      verify(emitter, never()).emitNormalGroup(any(), any()); // 验证未调用正常组的发射方法
      verify(emitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法
    }
  }

  @Test
  void remove_GivenKeyForReadyGroup_ShouldFail() throws Exception { // 测试方法：给定就绪组的键时，移除操作应该失败
    // Arrange
    CountDownLatch countDownLatch = new CountDownLatch(1); // 创建倒计时门闩，用于同步线程
    Emittable<String, String, Integer> testableEmitter = // 创建可测试的发射器
        spy( // 使用spy包装发射器以便验证方法调用
            new Emittable<String, String, Integer>() { // 创建匿名内部类实现Emittable接口
              @Override
              public void emitNormalGroup(String parentKey, List<Integer> values) throws Exception { // 重写发射正常组的方法
                countDownLatch.await(); // 等待倒计时门闩释放
              }

              @Override
              public void emitDelayedGroup(String fullKey, Integer value) { // 重写发射延迟组的方法
                throw new AssertionError(); // 抛出断言错误，不应该调用此方法
              }
            });

    try (GroupCommitter<String, String, String, String, String, Integer> groupCommitter = // 创建GroupCommitter实例
        createGroupCommitter(2, 100, 400)) { // 创建槽容量为2的GroupCommitter
      groupCommitter.setEmitter(testableEmitter); // 设置可测试的发射器
      ExecutorService executorService = Executors.newCachedThreadPool(); // 创建线程池

      // Reserve 2 slots.
      String fullKey1 = groupCommitter.reserve("child-key-1"); // 预留第一个槽位
      String fullKey2 = groupCommitter.reserve("child-key-2"); // 预留第二个槽位
      // There should be the following groups at this moment.
      // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")])

      // Mark the group as ready.
      List<Future<?>> futures = new ArrayList<>(); // 创建Future列表用于跟踪异步任务
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey1, 11))); // 在线程中标记第一个槽位就绪，值为11
      futures.add(executorService.submit(() -> groupCommitter.ready(fullKey2, 22))); // 在线程中标记第二个槽位就绪，值为22
      executorService.shutdown(); // 关闭线程池，不再接受新任务
      // Wait for a while so that the threads can wait on the latch.
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 等待1000毫秒，让线程等待在门闩上
      // There should be the following groups at this moment.
      // - NormalGroup("0000", READY, slots:[Slot("child-key-1"), Slot("child-key-2")])

      // Act
      // Assert

      // Remove the 2 slots, but it's too late, and they must not be removed.
      groupCommitter.remove(fullKey1); // 尝试移除第一个槽位，但应该失败
      groupCommitter.remove(fullKey2); // 尝试移除第二个槽位，但应该失败
      // There should be the following groups at this moment.
      // - NormalGroup("0000", READY, slots:[Slot("child-key-1"), Slot("child-key-2")])

      // Resume the emitter to get done.
      countDownLatch.countDown(); // 释放倒计时门闩，让发射器继续执行
      for (Future<?> future : futures) { // 遍历所有Future
        future.get(); // 等待任务完成
      }
      // There should be the following groups at this moment.
      // - NormalGroup("0000", DONE, slots:[Slot("child-key-1"), Slot("child-key-2")])
      verify(testableEmitter).emitNormalGroup("0000", Arrays.asList(11, 22)); // 验证调用了正常组的发射方法，包含值11和22
      verify(testableEmitter, never()).emitDelayedGroup(any(), any()); // 验证未调用延迟组的发射方法
    }
  }

  @Test
  void close_WithMetricsMonitorLogEnabled_ShouldCloseAllResources() throws InterruptedException { // 测试方法：启用指标监控日志时关闭，应该关闭所有资源
    // Arrange
    doReturn(false).when(groupCommitMetrics).hasRemaining(); // Mock指标收集器的hasRemaining方法返回false
    TestableGroupCommitter groupCommitter = // 创建TestableGroupCommitter实例
        new TestableGroupCommitter( // 创建TestableGroupCommitter实例
            new GroupCommitConfig(20, 100, 400, 60, 10, true), // 创建配置，启用指标监控日志
            new TestableGroupCommitKeyManipulator()); // 创建测试用的键操作器
    // Act
    groupCommitter.close(); // 关闭GroupCommitter
    TimeUnit.SECONDS.sleep(4); // 等待4秒，确保所有资源都已关闭

    // Assert
    verify(groupSizeFixWorker).close(); // 验证调用了GroupSizeFixWorker的close方法
    verify(delayedSlotMoveWorker).close(); // 验证调用了DelayedSlotMoveWorker的close方法
    verify(groupCleanupWorker).close(); // 验证调用了GroupCleanupWorker的close方法
    verify(groupCommitMonitor).close(); // 验证调用了GroupCommitMonitor的close方法
  }

  @Test
  void close_WithMetricsMonitorLogDisabled_ShouldCloseAllResourcesExceptForMonitor() // 测试方法：禁用指标监控日志时关闭，应该关闭除监控器外的所有资源
      throws InterruptedException {
    // Arrange
    doReturn(false).when(groupCommitMetrics).hasRemaining(); // Mock指标收集器的hasRemaining方法返回false
    TestableGroupCommitter groupCommitter = // 创建TestableGroupCommitter实例
        new TestableGroupCommitter( // 创建TestableGroupCommitter实例
            new GroupCommitConfig(20, 100, 400, 60, 10, false), // 创建配置，禁用指标监控日志
            new TestableGroupCommitKeyManipulator()); // 创建测试用的键操作器
    // Act
    groupCommitter.close(); // 关闭GroupCommitter
    TimeUnit.SECONDS.sleep(4); // 等待4秒，确保所有资源都已关闭

    // Assert
    verify(groupSizeFixWorker).close(); // 验证调用了GroupSizeFixWorker的close方法
    verify(delayedSlotMoveWorker).close(); // 验证调用了DelayedSlotMoveWorker的close方法
    verify(groupCleanupWorker).close(); // 验证调用了GroupCleanupWorker的close方法
    verify(groupCommitMonitor, never()).close(); // 验证未调用GroupCommitMonitor的close方法
  }

  @Test
  void close_WhenNoOngoingGroup_ShouldCloseAllResources() // 测试方法：当没有进行中的组时关闭，应该关闭所有资源
      throws InterruptedException, ExecutionException, TimeoutException {
    // Arrange
    doReturn(true).when(groupCommitMetrics).hasRemaining(); // Mock指标收集器的hasRemaining方法返回true
    TestableGroupCommitter groupCommitter = // 创建TestableGroupCommitter实例
        new TestableGroupCommitter( // 创建TestableGroupCommitter实例
            new GroupCommitConfig(20, 100, 400, 60000, 10), // 创建配置，旧组中止超时时间为60000毫秒
            new TestableGroupCommitKeyManipulator()); // 创建测试用的键操作器
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建线程池

    // Act
    // Assert
    Future<?> future = executorService.submit(groupCommitter::close); // 在线程中提交关闭任务
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    TimeUnit.SECONDS.sleep(2); // 等待2秒

    verify(groupSizeFixWorker, never()).close(); // 验证未调用GroupSizeFixWorker的close方法（因为还有剩余）
    verify(delayedSlotMoveWorker, never()).close(); // 验证未调用DelayedSlotMoveWorker的close方法
    verify(groupCleanupWorker, never()).close(); // 验证未调用GroupCleanupWorker的close方法
    verify(groupCommitMonitor, never()).close(); // 验证未调用GroupCommitMonitor的close方法
    doReturn(false).when(groupCommitMetrics).hasRemaining(); // 修改Mock，让hasRemaining返回false

    future.get(10, TimeUnit.SECONDS); // 等待关闭任务完成，超时时间为10秒

    verify(groupSizeFixWorker).close(); // 验证调用了GroupSizeFixWorker的close方法
    verify(delayedSlotMoveWorker).close(); // 验证调用了DelayedSlotMoveWorker的close方法
    verify(groupCleanupWorker).close(); // 验证调用了GroupCleanupWorker的close方法
    verify(groupCommitMonitor, never()).close(); // 验证未调用GroupCommitMonitor的close方法
  }
}