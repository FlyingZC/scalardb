package com.scalar.db.util.groupcommit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.util.ThrowableRunnable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class) // 使用Mockito扩展来支持Mock对象的创建和注入
class NormalGroupTest { // NormalGroup的单元测试类，用于测试NormalGroup在scalardb的group commit机制中的各种行为
  @Mock private Emittable<String, String, Integer> emitter; // Mock的发射器对象，用于模拟group的提交操作，String是父键类型，String是子键类型，Integer是值类型
  private TestableGroupCommitKeyManipulator keyManipulator; // 可测试的group commit键操作器，用于生成和管理父键和子键的映射关系

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  void setUp() { // 测试前置方法，用于初始化测试所需的对象
    // This generates parent keys which start with "0000" and increment by one for each subsequent
    // key ("0001", "0002"...). // 这会生成以"0000"开头的父键，后续键依次递增（"0001"、"0002"等）
    keyManipulator = new TestableGroupCommitKeyManipulator(); // 创建新的键操作器实例，用于生成测试用的父键和子键
  }

  @Test // 标记这是一个测试方法
  void parentKey_WithKeyManipulator_ShouldReturnProperly() { // 测试使用键操作器时，parentKey方法是否正确返回父键
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，参数依次为：group大小阈值2、group大小固定超时100ms、group就绪超时1000ms、旧group终止超时60000ms、延迟slot移动超时20ms
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例，泛型参数依次为：完整键类型、父键类型、子键类型、值类型、延迟父键类型、延迟值类型
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化NormalGroup对象

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(group.parentKey()).isEqualTo("0000"); // 验证group的父键是否为"0000"，这是keyManipulator生成的第一个父键
  }

  @Test // 标记这是一个测试方法
  void fullKey_WithKeyManipulator_ShouldReturnProperly() { // 测试使用键操作器时，fullKey方法是否正确返回完整键
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，参数依次为：group大小阈值2、group大小固定超时100ms、group就绪超时1000ms、旧group终止超时60000ms、延迟slot移动超时20ms
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例，泛型参数依次为：完整键类型、父键类型、子键类型、值类型、延迟父键类型、延迟值类型
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化NormalGroup对象

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(group.fullKey("child-key")).isEqualTo("0000:child-key"); // 验证完整键是否为"0000:child-key"，格式为"父键:子键"
  }

  @Test // 标记这是一个测试方法
  void reserveNewSlot_GivenArbitrarySlot_ShouldStoreIt() { // 测试给定任意slot时，reserveNewSlot方法是否正确存储slot
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为2，表示需要2个slot才能固定group大小
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例，泛型参数依次为：完整键类型、父键类型、子键类型、值类型、延迟父键类型、延迟值类型
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化NormalGroup对象
    Slot<String, String, String, String, String, Integer> slot1 = new Slot<>("child-key-1", group); // 创建第一个slot，子键为"child-key-1"，关联到group
    Slot<String, String, String, String, String, Integer> slot2 = new Slot<>("child-key-2", group); // 创建第二个slot，子键为"child-key-2"，关联到group

    assertThat(group.size()).isNull(); // 验证初始时group的大小为null，因为还没有slot被预留
    assertThat(group.isSizeFixed()).isFalse(); // 验证初始时group的大小未固定

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期
    group.reserveNewSlot(slot1); // 预留第一个slot到group中
    assertThat(group.size()).isNull(); // 验证预留一个slot后，group大小仍为null，因为还未达到阈值
    assertThat(group.isSizeFixed()).isFalse(); // 验证预留一个slot后，group大小仍未固定

    group.reserveNewSlot(slot2); // 预留第二个slot到group中
    assertThat(group.size()).isEqualTo(2); // 验证预留两个slot后，group大小为2，达到阈值
    assertThat(group.isSizeFixed()).isTrue(); // 验证达到阈值后，group大小已固定
    assertThat(group.isReady()).isFalse(); // 验证虽然group大小已固定，但还未就绪，因为slot中还没有值
  }

  Emittable<String, String, Integer> createEmitter(ThrowableRunnable<Exception> task) { // 创建一个自定义的发射器，用于在测试中控制发射行为，参数是一个可抛出异常的任务
    return new Emittable<String, String, Integer>() { // 返回一个匿名内部类实现的发射器，泛型参数为：父键类型String、子键类型String、值类型Integer
      @Override // 重写接口方法
      public void emitNormalGroup(String s, List<Integer> values) { // 重写正常group的发射方法，参数s是父键，values是值列表
        try { // 尝试执行任务
          task.run(); // 执行传入的任务，通常是用于测试的阻塞或延迟操作
        } catch (Exception e) { // 捕获任务执行过程中可能抛出的异常
          throw new RuntimeException(e); // 将检查型异常转换为运行时异常抛出
        }
      }

      @Override // 重写接口方法
      public void emitDelayedGroup(String s, Integer value) { // 重写延迟group的发射方法，参数s是父键，value是值
        throw new AssertionError(); // 抛出断言错误，因为正常group不应该调用延迟发射方法
      }
    };
  }

  @Test // 标记这是一个测试方法
  void putValueToSlotAndWait_WithSuccessfulEmitTaskWithSingleSlot_ShouldExecuteTaskProperly() // 测试在单个slot的情况下，putValueToSlotAndWait方法是否能正确执行发射任务
      throws InterruptedException, ExecutionException { // 声明可能抛出的中断异常和执行异常
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为2
    AtomicBoolean emitted = new AtomicBoolean(); // 创建原子布尔变量，用于标记是否已发射
    CountDownLatch wait = new CountDownLatch(1); // 创建倒计数门闩，初始计数为1，用于阻塞发射任务
    Emittable<String, String, Integer> waitableEmitter = // 创建可等待的发射器
        createEmitter( // 调用createEmitter方法创建自定义发射器
            () -> { // 传入一个Lambda表达式作为任务
              wait.await(); // 在发射前等待，直到countDown被调用
              emitted.set(true); // 设置发射标志为true
            });
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例，使用可等待的发射器
        new NormalGroup<>(config, waitableEmitter, keyManipulator); // 使用配置、可等待发射器和键操作器初始化
    Slot<String, String, String, String, String, Integer> slot1 = new Slot<>("child-key-1", group); // 创建单个slot，子键为"child-key-1"
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于并发执行任务

    group.reserveNewSlot(slot1); // 预留slot到group中
    group.fixSize(); // 手动固定group大小，因为只有一个slot，不会自动达到阈值

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期

    // Put value to the slots. // 向slot中放入值
    // Using different threads since calling putValueToSlotAndWait() will block the client thread // 使用不同的线程，因为调用putValueToSlotAndWait会阻塞客户端线程
    // until emitting. // 直到发射完成
    List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表，用于存储异步任务的结果
    futures.add( // 添加异步任务到列表
        executorService.submit( // 提交任务到线程池
            () -> { // Lambda表达式定义任务
              group.putValueToSlotAndWait(slot1.key(), 42); // 调用putValueToSlotAndWait方法，将值42放入slot并等待发射
              return null; // 返回null表示任务完成
            }));
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒，等待异步任务执行
    // The status is READY not DONE. // 状态是READY而不是DONE
    assertThat(group.isReady()).isTrue(); // 验证group已就绪
    assertThat(group.isDone()).isFalse(); // 验证group未完成
    assertThat(emitted.get()).isFalse(); // 验证发射任务未执行，因为被wait.await阻塞

    // Resume the blocked emit task to move forward to DONE. // 恢复被阻塞的发射任务，推进到DONE状态
    wait.countDown(); // 倒计数减1，释放wait.await的阻塞
    for (Future<Void> future : futures) { // 遍历所有Future对象
      future.get(); // 获取任务结果，会阻塞直到任务完成
    }
    group.updateStatus(); // 更新group状态
    assertThat(group.isDone()).isTrue(); // 验证group已完成
    assertThat(emitted.get()).isTrue(); // 验证发射任务已执行
  }

  @Test // 标记这是一个测试方法
  void putValueToSlotAndWait_WithSuccessfulEmitTask_ShouldExecuteTaskProperly() // 测试在多个slot的情况下，putValueToSlotAndWait方法是否能正确执行发射任务
      throws InterruptedException, ExecutionException { // 声明可能抛出的中断异常和执行异常
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为2
    AtomicBoolean emitted = new AtomicBoolean(); // 创建原子布尔变量，用于标记是否已发射
    CountDownLatch wait = new CountDownLatch(1); // 创建倒计数门闩，初始计数为1，用于阻塞发射任务
    Emittable<String, String, Integer> waitableEmitter = // 创建可等待的发射器
        createEmitter( // 调用createEmitter方法创建自定义发射器
            () -> { // 传入一个Lambda表达式作为任务
              wait.await(); // 在发射前等待，直到countDown被调用
              emitted.set(true); // 设置发射标志为true
            });
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例，使用可等待的发射器
        new NormalGroup<>(config, waitableEmitter, keyManipulator); // 使用配置、可等待发射器和键操作器初始化
    Slot<String, String, String, String, String, Integer> slot1 = new Slot<>("child-key-1", group); // 创建第一个slot，子键为"child-key-1"
    Slot<String, String, String, String, String, Integer> slot2 = new Slot<>("child-key-2", group); // 创建第二个slot，子键为"child-key-2"
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于并发执行任务

    group.reserveNewSlot(slot1); // 预留第一个slot到group中
    group.reserveNewSlot(slot2); // 预留第二个slot到group中，此时group大小达到阈值2，自动固定

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期

    // Put value to the slots. // 向slot中放入值
    // Using different threads since calling putValueToSlotAndWait() will block the client thread // 使用不同的线程，因为调用putValueToSlotAndWait会阻塞客户端线程
    // until emitting. // 直到发射完成
    List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表，用于存储异步任务的结果
    futures.add( // 添加第一个异步任务到列表
        executorService.submit( // 提交任务到线程池
            () -> { // Lambda表达式定义任务
              group.putValueToSlotAndWait(slot1.key(), 42); // 调用putValueToSlotAndWait方法，将值42放入slot1并等待发射
              return null; // 返回null表示任务完成
            }));
    futures.add( // 添加第二个异步任务到列表
        executorService.submit( // 提交任务到线程池
            () -> { // Lambda表达式定义任务
              group.putValueToSlotAndWait(slot2.key(), 43); // 调用putValueToSlotAndWait方法，将值43放入slot2并等待发射
              return null; // 返回null表示任务完成
            }));
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒，等待异步任务执行
    // The status is READY not DONE. // 状态是READY而不是DONE
    assertThat(group.isReady()).isTrue(); // 验证group已就绪
    assertThat(group.isDone()).isFalse(); // 验证group未完成
    assertThat(emitted.get()).isFalse(); // 验证发射任务未执行，因为被wait.await阻塞

    // Resume the blocked emit task to move forward to DONE. // 恢复被阻塞的发射任务，推进到DONE状态
    wait.countDown(); // 倒计数减1，释放wait.await的阻塞
    for (Future<Void> future : futures) { // 遍历所有Future对象
      future.get(); // 获取任务结果，会阻塞直到任务完成
    }
    group.updateStatus(); // 更新group状态
    assertThat(group.isDone()).isTrue(); // 验证group已完成
    assertThat(emitted.get()).isTrue(); // 验证发射任务已执行
  }

  @Test // 标记这是一个测试方法
  void removeNotReadySlots_WhenBothReadyAndNonReadySlotsExist_ShouldExecuteEmitTaskProperly() // 测试当同时存在就绪和未就绪的slot时，removeNotReadySlots方法是否能正确执行发射任务
      throws InterruptedException, ExecutionException { // 声明可能抛出的中断异常和执行异常
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2 + 1, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为3（2+1），允许一个slot延迟
    AtomicBoolean emitted = new AtomicBoolean(); // 创建原子布尔变量，用于标记是否已发射
    CountDownLatch wait = new CountDownLatch(1); // 创建倒计数门闩，初始计数为1，用于阻塞发射任务
    Emittable<String, String, Integer> waitableEmitter = // 创建可等待的发射器
        createEmitter( // 调用createEmitter方法创建自定义发射器
            () -> { // 传入一个Lambda表达式作为任务
              wait.await(); // 在发射前等待，直到countDown被调用
              emitted.set(true); // 设置发射标志为true
            });
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例，使用可等待的发射器
        new NormalGroup<>(config, waitableEmitter, keyManipulator); // 使用配置、可等待发射器和键操作器初始化
    Slot<String, String, String, String, String, Integer> slot1 = new Slot<>("child-key-1", group); // 创建第一个slot，子键为"child-key-1"
    Slot<String, String, String, String, String, Integer> slot2 = new Slot<>("child-key-2", group); // 创建第二个slot，子键为"child-key-2"
    Slot<String, String, String, String, String, Integer> slot3 = new Slot<>("child-key-3", group); // 创建第三个slot，子键为"child-key-3"
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于并发执行任务

    group.reserveNewSlot(slot1); // 预留第一个slot到group中
    group.reserveNewSlot(slot2); // 预留第二个slot到group中
    group.reserveNewSlot(slot3); // 预留第三个slot到group中，此时group大小达到阈值3，自动固定

    // Put value to the first 2 slots to treat the last slot is delayed. // 向前两个slot放入值，将最后一个slot视为延迟slot
    // Using different threads since calling putValueToSlotAndWait() will block the client thread // 使用不同的线程，因为调用putValueToSlotAndWait会阻塞客户端线程
    // until emitting. // 直到发射完成
    List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表，用于存储异步任务的结果
    futures.add( // 添加第一个异步任务到列表
        executorService.submit( // 提交任务到线程池
            () -> { // Lambda表达式定义任务
              group.putValueToSlotAndWait(slot1.key(), 42); // 调用putValueToSlotAndWait方法，将值42放入slot1并等待发射
              return null; // 返回null表示任务完成
            }));
    futures.add( // 添加第二个异步任务到列表
        executorService.submit( // 提交任务到线程池
            () -> { // Lambda表达式定义任务
              group.putValueToSlotAndWait(slot2.key(), 43); // 调用putValueToSlotAndWait方法，将值43放入slot2并等待发射
              return null; // 返回null表示任务完成
            }));
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒，等待异步任务执行
    // The status isn't READY yet since slot3 isn't ready. // 状态还未就绪，因为slot3未就绪
    assertThat(group.isReady()).isFalse(); // 验证group未就绪

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期

    // Remove the not-ready slot (slot3). // 移除未就绪的slot（slot3）
    List<Slot<String, String, String, String, String, Integer>> notReadySlots = // 调用removeNotReadySlots方法，获取未就绪的slot列表
        group.removeNotReadySlots(); // 从group中移除未就绪的slot
    assertThat(notReadySlots).isNotNull().size().isEqualTo(1); // 验证未就绪slot列表不为null且大小为1
    assertThat(notReadySlots.get(0).isReady()).isFalse(); // 验证第一个未就绪slot未就绪
    assertThat(notReadySlots.get(0).isDone()).isFalse(); // 验证第一个未就绪slot未完成
    assertThat(notReadySlots.get(0)).isEqualTo(slot3); // 验证第一个未就绪slot就是slot3

    // All the slots in the group is now ready and the group status should be READY. // group中的所有slot现在都已就绪，group状态应该是READY
    assertThat(group.isReady()).isTrue(); // 验证group已就绪
    assertThat(group.isDone()).isFalse(); // 验证group未完成

    // Resume the blocked emit task to move forward to DONE. // 恢复被阻塞的发射任务，推进到DONE状态
    wait.countDown(); // 倒计数减1，释放wait.await的阻塞
    for (Future<Void> future : futures) { // 遍历所有Future对象
      future.get(); // 获取任务结果，会阻塞直到任务完成
    }
    group.updateStatus(); // 更新group状态
    assertThat(group.isDone()).isTrue(); // 验证group已完成
    assertThat(emitted.get()).isTrue(); // 验证发射任务已执行
  }

  @Test // 标记这是一个测试方法
  void removeNotReadySlots_WhenAllSlotsAreNotReady_ShouldRetainSlots() { // 测试当所有slot都未就绪时，removeNotReadySlots方法应该保留slot
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为2
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化
    Slot<String, String, String, String, String, Integer> slot1 = new Slot<>("child-key-1", group); // 创建第一个slot，子键为"child-key-1"
    Slot<String, String, String, String, String, Integer> slot2 = new Slot<>("child-key-2", group); // 创建第二个slot，子键为"child-key-2"

    group.reserveNewSlot(slot1); // 预留第一个slot到group中
    group.reserveNewSlot(slot2); // 预留第二个slot到group中，此时group大小达到阈值2，自动固定

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期

    // The method returns null since all the slots are not ready. // 方法返回null，因为所有slot都未就绪
    assertThat(group.removeNotReadySlots()).isNull(); // 验证removeNotReadySlots返回null，表示没有slot被移除
  }

  @Test // 标记这是一个测试方法
  void removeSlot_GivenNotReadySlot_ShouldRemoveSlotAndGetDone() { // 测试给定未就绪的slot时，removeSlot方法应该移除slot并使group完成
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为2
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化
    Slot<String, String, String, String, String, Integer> slot1 = new Slot<>("child-key-1", group); // 创建第一个slot，子键为"child-key-1"
    Slot<String, String, String, String, String, Integer> slot2 = new Slot<>("child-key-2", group); // 创建第二个slot，子键为"child-key-2"

    group.reserveNewSlot(slot1); // 预留第一个slot到group中
    group.reserveNewSlot(slot2); // 预留第二个slot到group中，此时group大小达到阈值2，自动固定
    assertThat(group.isSizeFixed()).isTrue(); // 验证group大小已固定
    assertThat(group.isReady()).isFalse(); // 验证group未就绪

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期

    assertThat(group.removeSlot("child-key-1")).isTrue(); // 验证移除slot1成功
    assertThat(group.isSizeFixed()).isTrue(); // 验证group大小仍固定
    assertThat(group.isReady()).isFalse(); // 验证group仍未就绪
    assertThat(group.removeSlot("child-key-1")).isFalse(); // 验证再次移除slot1失败，因为slot1已被移除
    assertThat(group.removeSlot("child-key-2")).isTrue(); // 验证移除slot2成功
    assertThat(group.isDone()).isTrue(); // 验证group已完成，因为所有slot都被移除
  }

  @Test // 标记这是一个测试方法
  void removeSlot_GivenReadySlot_ShouldDoNothing() throws ExecutionException, InterruptedException { // 测试给定已就绪的slot时，removeSlot方法不应该移除该slot
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为2
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化
    Slot<String, String, String, String, String, Integer> slot1 = new Slot<>("child-key-1", group); // 创建第一个slot，子键为"child-key-1"
    Slot<String, String, String, String, String, Integer> slot2 = new Slot<>("child-key-2", group); // 创建第二个slot，子键为"child-key-2"
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于并发执行任务

    group.reserveNewSlot(slot1); // 预留第一个slot到group中
    group.reserveNewSlot(slot2); // 预留第二个slot到group中，此时group大小达到阈值2，自动固定
    assertThat(group.isSizeFixed()).isTrue(); // 验证group大小已固定
    assertThat(group.isReady()).isFalse(); // 验证group未就绪

    List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表，用于存储异步任务的结果
    futures.add( // 添加异步任务到列表
        executorService.submit( // 提交任务到线程池
            () -> { // Lambda表达式定义任务
              group.putValueToSlotAndWait(slot1.key(), 42); // 调用putValueToSlotAndWait方法，将值42放入slot1并等待发射
              return null; // 返回null表示任务完成
            }));
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒，等待异步任务执行
    // At the moment, // 此时
    // - slot1 is ready // slot1已就绪
    // - slot2 is not ready // slot2未就绪

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期

    assertThat(group.removeSlot("child-key-1")).isFalse(); // 验证移除已就绪的slot1失败
    assertThat(group.isSizeFixed()).isTrue(); // 验证group大小仍固定
    assertThat(group.isReady()).isFalse(); // 验证group仍未就绪
    assertThat(group.removeSlot("child-key-2")).isTrue(); // 验证移除未就绪的slot2成功
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒，等待异步任务完成
    assertThat(group.isDone()).isTrue(); // 验证group已完成
    assertThat(group.size()).isEqualTo(1); // 验证group大小为1，只剩下slot1

    assertThat(futures.size()).isEqualTo(1); // 验证Future列表大小为1
    futures.get(0).get(); // 获取第一个任务的结果，确保任务完成
  }

  @Test // 标记这是一个测试方法
  void abort_ShouldAbortSlot() { // 测试abort方法应该终止所有slot
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小阈值为2
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化
    Slot<String, String, String, String, String, Integer> slot1 = // 创建第一个slot的spy对象，用于验证方法调用
        spy(new Slot<>("child-key-1", group)); // 创建slot1并使用spy包装，子键为"child-key-1"
    Slot<String, String, String, String, String, Integer> slot2 = // 创建第二个slot的spy对象，用于验证方法调用
        spy(new Slot<>("child-key-2", group)); // 创建slot2并使用spy包装，子键为"child-key-2"
    group.reserveNewSlot(slot1); // 预留第一个slot到group中
    group.reserveNewSlot(slot2); // 预留第二个slot到group中

    // Act // 执行阶段：调用被测试的方法
    group.abort(); // 调用abort方法终止group

    // Assert // 断言阶段：验证结果是否符合预期
    verify(slot1).markAsFailed(any(GroupCommitException.class)); // 验证slot1的markAsFailed方法被调用，参数为任意GroupCommitException
    verify(slot2).markAsFailed(any(GroupCommitException.class)); // 验证slot2的markAsFailed方法被调用，参数为任意GroupCommitException
  }

  @Test // 标记这是一个测试方法
  void oldGroupAbortTimeoutAtMillis_GivenArbitraryTimeoutValue_ShouldReturnProperly() { // 测试给定任意超时值时，oldGroupAbortTimeoutAtMillis方法是否正确返回旧group终止超时时间
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，旧group终止超时为60000ms
    long minOfCurrentTimeMillis = System.currentTimeMillis(); // 获取创建group前的最小当前时间戳
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化
    long maxOfCurrentTimeMillis = System.currentTimeMillis(); // 获取创建group后的最大当前时间戳

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(group.oldGroupAbortTimeoutAtMillis()) // 验证旧group终止超时时间
        .isGreaterThanOrEqualTo(minOfCurrentTimeMillis + 60000) // 应该大于等于最小当前时间戳加上60000ms
        .isLessThanOrEqualTo(maxOfCurrentTimeMillis + 60000); // 应该小于等于最大当前时间戳加上60000ms
  }

  @Test // 标记这是一个测试方法
  void groupSizeFixTimeoutAtMillis_GivenArbitraryTimeoutValue_ShouldReturnProperly() { // 测试给定任意超时值时，groupSizeFixTimeoutAtMillis方法是否正确返回group大小固定超时时间
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，group大小固定超时为100ms
    long minOfCurrentTimeMillis = System.currentTimeMillis(); // 获取创建group前的最小当前时间戳
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化
    long maxOfCurrentTimeMillis = System.currentTimeMillis(); // 获取创建group后的最大当前时间戳

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(group.groupSizeFixTimeoutAtMillis()) // 验证group大小固定超时时间
        .isGreaterThanOrEqualTo(minOfCurrentTimeMillis + 100) // 应该大于等于最小当前时间戳加上100ms
        .isLessThanOrEqualTo(maxOfCurrentTimeMillis + 100); // 应该小于等于最大当前时间戳加上100ms
  }

  @Test // 标记这是一个测试方法
  void delayedSlotMoveTimeoutAtMillis_GivenArbitraryTimeoutValue_ShouldReturnProperly() { // 测试给定任意超时值时，delayedSlotMoveTimeoutAtMillis方法是否正确返回延迟slot移动超时时间
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，延迟slot移动超时为1000ms
    long minOfCurrentTimeMillis = System.currentTimeMillis(); // 获取创建group前的最小当前时间戳
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化
    long maxOfCurrentTimeMillis = System.currentTimeMillis(); // 获取创建group后的最大当前时间戳

    // Act // 执行阶段：调用被测试的方法
    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(group.delayedSlotMoveTimeoutAtMillis()) // 验证延迟slot移动超时时间
        .isGreaterThanOrEqualTo(minOfCurrentTimeMillis + 1000) // 应该大于等于最小当前时间戳加上1000ms
        .isLessThanOrEqualTo(maxOfCurrentTimeMillis + 1000); // 应该小于等于最大当前时间戳加上1000ms
  }

  @Test // 标记这是一个测试方法
  void updateDelayedSlotMoveTimeoutAtMillis_GivenArbitraryTimeoutValue_ShouldUpdateProperly() { // 测试给定任意超时值时，updateDelayedSlotMoveTimeoutAt方法是否正确更新延迟slot移动超时时间
    // Arrange // 准备阶段：设置测试所需的对象和参数
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建group commit配置对象，延迟slot移动超时为1000ms
    NormalGroup<String, String, String, String, String, Integer> group = // 创建NormalGroup实例
        new NormalGroup<>(config, emitter, keyManipulator); // 使用配置、发射器和键操作器初始化

    // Act // 执行阶段：调用被测试的方法
    long minOfCurrentTimeMillis = System.currentTimeMillis(); // 获取更新前的最小当前时间戳
    group.updateDelayedSlotMoveTimeoutAt(); // 调用updateDelayedSlotMoveTimeoutAt方法更新延迟slot移动超时时间
    long maxOfCurrentTimeMillis = System.currentTimeMillis(); // 获取更新后的最大当前时间戳

    // Assert // 断言阶段：验证结果是否符合预期
    assertThat(group.delayedSlotMoveTimeoutAtMillis()) // 验证更新后的延迟slot移动超时时间
        .isGreaterThanOrEqualTo(minOfCurrentTimeMillis + 1000) // 应该大于等于最小当前时间戳加上1000ms
        .isLessThanOrEqualTo(maxOfCurrentTimeMillis + 1000); // 应该小于等于最大当前时间戳加上1000ms
  }
}
