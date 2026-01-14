package com.scalar.db.util.groupcommit; // 延迟分组测试包，包含对DelayedGroup类的单元测试

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写流畅的断言语句
import static org.junit.jupiter.api.Assertions.assertThrows; // 导入JUnit5的assertThrows静态方法，用于测试异常抛出
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava的Uninterruptibles工具类，提供不可中断的休眠方法
import com.scalar.db.util.ThrowableRunnable; // 导入ScalarDB的可抛出异常的Runnable接口
import java.util.ArrayList; // 导入Java集合框架的ArrayList类，用于动态数组
import java.util.List; // 导入Java集合框架的List接口
import java.util.concurrent.CountDownLatch; // 导入JUC的CountDownLatch，用于线程同步和等待
import java.util.concurrent.ExecutionException; // 导入JUC的ExecutionException，用于表示任务执行异常
import java.util.concurrent.ExecutorService; // 导入JUC的ExecutorService，用于线程池管理
import java.util.concurrent.Executors; // 导入JUC的Executors，用于创建线程池工厂
import java.util.concurrent.Future; // 导入JUC的Future，用于表示异步计算结果
import java.util.concurrent.TimeUnit; // 导入JUC的TimeUnit，用于时间单位转换
import java.util.concurrent.atomic.AtomicBoolean; // 导入JUC的AtomicBoolean，用于原子布尔操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记每个测试方法前执行的初始化方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入JUnit5的ExtendWith注解，用于扩展测试功能
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.junit.jupiter.MockitoExtension; // 导入Mockito的JUnit5扩展，集成Mockito到JUnit5

@ExtendWith(MockitoExtension.class) // 使用Mockito扩展，支持@Mock注解自动初始化模拟对象
class DelayedGroupTest { // DelayedGroup类的单元测试类，用于测试延迟分组的核心功能
  @Mock private Emittable<String, String, Integer> emitter; // 创建Emittable接口的模拟对象，用于模拟发射操作，泛型参数为父键String、完整键String、值Integer
  private TestableGroupCommitKeyManipulator keyManipulator; // 测试用的分组提交键操作器，用于生成和管理测试键

  @BeforeEach // 标记在每个测试方法执行前运行
  void setUp() { // 测试初始化方法，在每个测试方法执行前被调用
    // This generates parent keys which start with "0000" and increment by one for each subsequent // 英文注释保持不变，说明该操作生成以"0000"开头的父键，后续键依次递增
    // key ("0001", "0002"...). // 英文注释保持不变，说明键的生成规则为"0001"、"0002"等
    keyManipulator = new TestableGroupCommitKeyManipulator(); // 创建测试用的键操作器实例，用于生成递增的父键
  } // 初始化方法结束

  @Test // 标记为测试方法
  void fullKey_GivenFullKeyViaConstructor_ShouldReturnProperly() { // 测试通过构造函数传入完整键时，fullKey方法能否正确返回
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象，设置槽位容量2、组大小固定超时100ms、延迟槽位移动超时1000ms、旧组中止超时60000ms、检查间隔20ms
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例，泛型参数为父键String、子键String、完整键String、发射父键String、发射完整键String、值Integer
        new DelayedGroup<>(config, "0000:full-key", emitter, keyManipulator); // 初始化延迟分组，传入配置对象、完整键"0000:full-key"、发射器模拟对象、键操作器

    // Act // 测试执行阶段（本测试没有显式的Act操作，直接在Assert阶段调用方法）
    // Assert // 测试断言阶段
    assertThat(group.fullKey()).isEqualTo("0000:full-key"); // 验证延迟分组的fullKey方法返回的完整键是否为"0000:full-key"
  } // 测试方法结束

  @Test // 标记为测试方法
  void reserveNewSlot_GivenArbitrarySlot_ShouldStoreIt() { // 测试预留任意槽位时，能否正确存储槽位
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象
    NormalGroup<String, String, String, String, String, Integer> oldGroup = // 创建普通分组实例，作为槽位的原始父组
        new NormalGroup<>(config, emitter, keyManipulator); // 初始化普通分组，传入配置对象、发射器模拟对象、键操作器
    Slot<String, String, String, String, String, Integer> slot = // 创建槽位实例，使用spy进行部分模拟以便后续验证
        spy(new Slot<>("child-key", oldGroup)); // 初始化槽位，传入子键"child-key"和普通分组作为父组，使用spy包装以支持方法调用验证
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", emitter, keyManipulator); // 初始化延迟分组，传入配置对象、完整键"0000:full-key"、发射器模拟对象、键操作器

    assertThat(group.size()).isNull(); // 验证延迟分组在预留槽位前的size方法返回null（因为还没有槽位）
    assertThat(group.isSizeFixed()).isFalse(); // 验证延迟分组在预留槽位前的isSizeFixed方法返回false（大小还未固定）

    // Act // 测试执行阶段
    // Assert // 测试断言阶段
    assertThat(group.reserveNewSlot(slot)).isEqualTo("0000:full-key"); // 调用reserveNewSlot方法预留槽位，并验证返回的完整键是否为"0000:full-key"

    assertThat(group.size()).isEqualTo(1); // 验证预留槽位后，延迟分组的size方法返回1（因为延迟分组只能包含一个槽位）
    assertThat(group.isSizeFixed()).isTrue(); // 验证预留槽位后，延迟分组的isSizeFixed方法返回true（大小已固定为1）
    assertThat(group.isReady()).isFalse(); // 验证预留槽位后，延迟分组的isReady方法返回false（槽位还未准备好，需要等待值被设置）
    verify(slot).changeParentGroupToDelayedGroup(group); // 验证槽位的changeParentGroupToDelayedGroup方法是否被调用，参数为当前延迟分组，确保槽位的父组已正确更改为延迟分组
  } // 测试方法结束

  @Test // 标记为测试方法
  void reserveNewSlot_GivenAlreadyReservedSlot_ShouldThrowException() { // 测试预留已预留过的槽位时，是否抛出异常
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象
    NormalGroup<String, String, String, String, String, Integer> oldGroup = // 创建普通分组实例
        new NormalGroup<>(config, emitter, keyManipulator); // 初始化普通分组
    Slot<String, String, String, String, String, Integer> slot = new Slot<>("child-key", oldGroup); // 创建槽位实例，传入子键"child-key"和普通分组作为父组
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", emitter, keyManipulator); // 初始化延迟分组
    group.reserveNewSlot(slot); // 预留槽位到延迟分组，使槽位处于已预留状态

    // Act // 测试执行阶段
    // Assert // 测试断言阶段
    assertThrows(AssertionError.class, () -> group.reserveNewSlot(slot)); // 调用reserveNewSlot方法尝试再次预留同一个槽位，验证是否抛出AssertionError异常
    assertThat(group.isReady()).isFalse(); // 验证延迟分组的isReady方法返回false（槽位仍未准备好）
  } // 测试方法结束

  private Emittable<String, String, Integer> createEmitter(ThrowableRunnable<Exception> task) { // 创建自定义发射器的私有辅助方法，用于在测试中模拟发射操作的行为
    return new Emittable<String, String, Integer>() { // 匿名内部类实现Emittable接口，泛型参数为父键String、完整键String、值Integer
      @Override // 重写接口方法
      public void emitNormalGroup(String parentKey, List<Integer> values) { // 发射普通分组的方法（本测试中不应被调用）
        throw new AssertionError(); // 抛出断言错误，表示该方法不应该被调用（因为延迟分组只使用emitDelayedGroup方法）
      } // 方法结束

      @Override // 重写接口方法
      public void emitDelayedGroup(String fullKey, Integer value) { // 发射延迟分组的方法，接收完整键和值作为参数
        try { // 捕获可能的异常
          task.run(); // 执行传入的任务（ThrowableRunnable），该任务可能在测试中被设置为等待或抛出异常
        } catch (Exception e) { // 捕获任务执行时抛出的异常
          throw new RuntimeException(e); // 将检查型异常包装为运行时异常并抛出
        } // try-catch块结束
      } // 方法结束
    }; // 匿名内部类结束
  } // 方法结束

  @Test // 标记为测试方法
  void putValueToSlotAndWait_WithSuccessfulEmitTask_ShouldExecuteTaskProperly() // 测试将值放入槽位并等待时，如果发射任务成功执行，能否正确完成任务
      throws InterruptedException, ExecutionException { // 方法可能抛出中断异常和执行异常
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象
    AtomicBoolean emitted = new AtomicBoolean(); // 创建原子布尔变量，用于标记发射任务是否已执行
    CountDownLatch wait = new CountDownLatch(1); // 创建倒计时门闩，初始计数为1，用于控制发射任务的执行时机
    Emittable<String, String, Integer> waitableEmitter = // 创建可等待的发射器，用于测试阻塞行为
        createEmitter( // 调用辅助方法创建自定义发射器
            () -> { // 传入Lambda表达式作为发射任务
              wait.await(); // 等待倒计时门闩归零，阻塞发射任务的执行
              emitted.set(true); // 设置原子布尔变量为true，标记发射任务已执行
            }); // Lambda表达式结束

    NormalGroup<String, String, String, String, String, Integer> oldGroup = // 创建普通分组实例
        new NormalGroup<>(config, waitableEmitter, keyManipulator); // 初始化普通分组，传入可等待的发射器
    Slot<String, String, String, String, String, Integer> slot = new Slot<>("child-key", oldGroup); // 创建槽位实例
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", waitableEmitter, keyManipulator); // 初始化延迟分组，传入可等待的发射器
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于执行异步任务

    group.reserveNewSlot(slot); // 预留槽位到延迟分组

    // Act // 测试执行阶段
    // Assert // 测试断言阶段

    // Put value to the slots. // 英文注释保持不变，说明将值放入槽位
    // Using different threads since calling putValueToSlotAndWait() will block the client thread // 英文注释保持不变，说明使用不同线程是因为调用putValueToSlotAndWait会阻塞客户端线程
    // until emitting. // 英文注释保持不变，说明阻塞会持续到发射完成
    List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表，用于存储异步任务的执行结果
    futures.add( // 向列表添加Future对象
        executorService.submit( // 提交任务到线程池执行
            () -> { // Lambda表达式定义任务内容
              group.putValueToSlotAndWait(slot.key(), 42); // 调用延迟分组的putValueToSlotAndWait方法，传入槽位键"child-key"和值42，该方法会阻塞直到发射完成
              return null; // 返回null，因为Future的泛型类型为Void
            })); // Lambda表达式和submit调用结束
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 使用Guava的Uninterruptibles工具类不可中断地休眠500毫秒，确保异步任务有时间执行到阻塞点

    // The status is READY not DONE. // 英文注释保持不变，说明状态是READY而不是DONE
    assertThat(group.isReady()).isTrue(); // 验证延迟分组的isReady方法返回true（槽位已准备好，因为值已设置）
    assertThat(group.isDone()).isFalse(); // 验证延迟分组的isDone方法返回false（分组未完成，因为发射任务还在等待中）
    assertThat(emitted.get()).isFalse(); // 验证原子布尔变量为false（发射任务还未执行，因为还在等待）

    // Resume the blocked emit task to move forward to DONE. // 英文注释保持不变，说明恢复被阻塞的发射任务以推进到DONE状态
    wait.countDown(); // 倒计时门闩减1（从1变为0），唤醒等待的发射任务线程
    for (Future<Void> future : futures) { // 遍历所有Future对象
      future.get(); // 调用Future的get方法，等待异步任务完成（会阻塞直到任务完成或抛出异常）
    } // for循环结束
    group.updateStatus(); // 调用延迟分组的updateStatus方法，更新分组状态
    assertThat(group.isDone()).isTrue(); // 验证延迟分组的isDone方法返回true（分组已完成，因为发射任务已执行）
    assertThat(emitted.get()).isTrue(); // 验证原子布尔变量为true（发射任务已执行）
  } // 测试方法结束

  @Test // 标记为测试方法
  void putValueToSlotAndWait_WithFailingEmitTask_ShouldFail() { // 测试将值放入槽位并等待时，如果发射任务失败，是否正确失败
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象
    CountDownLatch wait = new CountDownLatch(1); // 创建倒计时门闩，初始计数为1，用于控制发射任务的执行时机
    Emittable<String, String, Integer> failingEmitter = // 创建会失败的发射器，用于测试异常处理
        createEmitter( // 调用辅助方法创建自定义发射器
            () -> { // 传入Lambda表达式作为发射任务
              wait.await(); // 等待倒计时门闩归零，阻塞发射任务的执行
              throw new RuntimeException("Something is wrong"); // 抛出运行时异常，模拟发射任务失败
            }); // Lambda表达式结束
    NormalGroup<String, String, String, String, String, Integer> oldGroup = // 创建普通分组实例
        new NormalGroup<>(config, failingEmitter, keyManipulator); // 初始化普通分组，传入会失败的发射器
    Slot<String, String, String, String, String, Integer> slot = new Slot<>("child-key", oldGroup); // 创建槽位实例
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", failingEmitter, keyManipulator); // 初始化延迟分组，传入会失败的发射器
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于执行异步任务

    group.reserveNewSlot(slot); // 预留槽位到延迟分组

    // Act // 测试执行阶段
    // Assert // 测试断言阶段

    // Put value to the slots. // 英文注释保持不变，说明将值放入槽位
    // Using different threads since calling putValueToSlotAndWait() will block the client thread // 英文注释保持不变，说明使用不同线程是因为调用putValueToSlotAndWait会阻塞客户端线程
    // until emitting. // 英文注释保持不变，说明阻塞会持续到发射完成
    List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表，用于存储异步任务的执行结果
    futures.add( // 向列表添加Future对象
        executorService.submit( // 提交任务到线程池执行
            () -> { // Lambda表达式定义任务内容
              group.putValueToSlotAndWait(slot.key(), 42); // 调用延迟分组的putValueToSlotAndWait方法，传入槽位键"child-key"和值42
              return null; // 返回null，因为Future的泛型类型为Void
            })); // Lambda表达式和submit调用结束
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地休眠500毫秒，确保异步任务有时间执行到阻塞点
    // The status is READY not DONE. // 英文注释保持不变，说明状态是READY而不是DONE
    assertThat(group.isReady()).isTrue(); // 验证延迟分组的isReady方法返回true（槽位已准备好）
    assertThat(group.isDone()).isFalse(); // 验证延迟分组的isDone方法返回false（分组未完成，因为发射任务还在等待中）

    // Resume the blocked emit task to move forward to DONE. // 英文注释保持不变，说明恢复被阻塞的发射任务以推进到DONE状态
    wait.countDown(); // 倒计时门闩减1（从1变为0），唤醒等待的发射任务线程
    for (Future<Void> future : futures) { // 遍历所有Future对象
      Throwable cause = assertThrows(ExecutionException.class, future::get).getCause(); // 调用Future的get方法，验证是否抛出ExecutionException，并获取其根本原因
      assertThat(cause).isInstanceOf(GroupCommitException.class); // 验证根本原因是否为GroupCommitException类型（分组提交异常）
    } // for循环结束
    group.updateStatus(); // 调用延迟分组的updateStatus方法，更新分组状态
    assertThat(group.isDone()).isTrue(); // 验证延迟分组的isDone方法返回true（分组已完成，即使发射任务失败）
  } // 测试方法结束

  @Test // 标记为测试方法
  void removeSlot_GivenNoReadySlot_ShouldRemoveSlotAndGetDone() { // 测试移除未准备好的槽位时，能否正确移除槽位并使分组完成
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象
    NormalGroup<String, String, String, String, String, Integer> oldGroup = // 创建普通分组实例
        new NormalGroup<>(config, emitter, keyManipulator); // 初始化普通分组
    Slot<String, String, String, String, String, Integer> slot = new Slot<>("child-key", oldGroup); // 创建槽位实例
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", emitter, keyManipulator); // 初始化延迟分组

    group.reserveNewSlot(slot); // 预留槽位到延迟分组
    assertThat(group.isSizeFixed()).isTrue(); // 验证延迟分组的isSizeFixed方法返回true（大小已固定）
    assertThat(group.isReady()).isFalse(); // 验证延迟分组的isReady方法返回false（槽位未准备好，因为还没有值）

    // Act // 测试执行阶段
    // Assert // 测试断言阶段

    assertThat(group.removeSlot("child-key")).isTrue(); // 调用延迟分组的removeSlot方法，传入槽位键"child-key"，验证是否成功移除槽位
    assertThat(group.isSizeFixed()).isTrue(); // 验证延迟分组的isSizeFixed方法返回true（大小仍然固定）
    assertThat(group.isReady()).isTrue(); // 验证延迟分组的isReady方法返回true（分组已准备好，因为槽位已移除）
    assertThat(group.isDone()).isTrue(); // 验证延迟分组的isDone方法返回true（分组已完成，因为槽位已移除）
    assertThat(group.removeSlot("child-key")).isFalse(); // 再次调用removeSlot方法尝试移除同一个槽位，验证是否返回false（因为槽位已被移除）
  } // 测试方法结束

  @Test // 标记为测试方法
  void removeSlot_GivenReadySlot_ShouldDoNothing() throws InterruptedException, ExecutionException { // 测试移除已准备好的槽位时，是否不做任何操作
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象
    AtomicBoolean emitted = new AtomicBoolean(); // 创建原子布尔变量，用于标记发射任务是否已执行
    CountDownLatch wait = new CountDownLatch(1); // 创建倒计时门闩，初始计数为1，用于控制发射任务的执行时机
    Emittable<String, String, Integer> waitableEmitter = // 创建可等待的发射器，用于测试阻塞行为
        createEmitter( // 调用辅助方法创建自定义发射器
            () -> { // 传入Lambda表达式作为发射任务
              wait.await(); // 等待倒计时门闩归零，阻塞发射任务的执行
              emitted.set(true); // 设置原子布尔变量为true，标记发射任务已执行
            }); // Lambda表达式结束
    NormalGroup<String, String, String, String, String, Integer> oldGroup = // 创建普通分组实例
        new NormalGroup<>(config, waitableEmitter, keyManipulator); // 初始化普通分组，传入可等待的发射器
    Slot<String, String, String, String, String, Integer> slot = new Slot<>("child-key", oldGroup); // 创建槽位实例
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", waitableEmitter, keyManipulator); // 初始化延迟分组，传入可等待的发射器
    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于执行异步任务

    group.reserveNewSlot(slot); // 预留槽位到延迟分组
    assertThat(group.isSizeFixed()).isTrue(); // 验证延迟分组的isSizeFixed方法返回true（大小已固定）
    assertThat(group.isReady()).isFalse(); // 验证延迟分组的isReady方法返回false（槽位未准备好）

    List<Future<Void>> futures = new ArrayList<>(); // 创建Future列表，用于存储异步任务的执行结果
    futures.add( // 向列表添加Future对象
        executorService.submit( // 提交任务到线程池执行
            () -> { // Lambda表达式定义任务内容
              group.putValueToSlotAndWait(slot.key(), 42); // 调用延迟分组的putValueToSlotAndWait方法，传入槽位键"child-key"和值42
              return null; // 返回null，因为Future的泛型类型为Void
            })); // Lambda表达式和submit调用结束
    executorService.shutdown(); // 关闭线程池，不再接受新任务

    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地休眠500毫秒，确保异步任务有时间执行到阻塞点

    // At the moment, // 英文注释保持不变，说明当前时刻的状态
    // - slot is ready, but not done since it's blocked // 英文注释保持不变，说明槽位已准备好，但因为被阻塞而未完成

    // Act // 测试执行阶段
    // Assert // 测试断言阶段

    assertThat(group.removeSlot("child-key")).isFalse(); // 调用延迟分组的removeSlot方法，传入槽位键"child-key"，验证是否返回false（因为槽位已准备好，不能被移除）
    assertThat(group.isReady()).isTrue(); // 验证延迟分组的isReady方法返回true（槽位仍处于准备好状态）

    // This wait is needed to prevent the DelayedGroup from immediately getting done. // 英文注释保持不变，说明需要等待以防止延迟分组立即完成
    wait.countDown(); // 倒计时门闩减1（从1变为0），唤醒等待的发射任务线程

    assertThat(futures.size()).isEqualTo(1); // 验证Future列表的大小是否为1（只有一个异步任务）
    futures.get(0).get(); // 调用第一个Future的get方法，等待异步任务完成
    assertThat(group.isDone()).isTrue(); // 验证延迟分组的isDone方法返回true（分组已完成，因为发射任务已执行）
    assertThat(emitted.get()).isTrue(); // 验证原子布尔变量为true（发射任务已执行）
  } // 测试方法结束

  @Test // 标记为测试方法
  void oldGroupAbortTimeoutAtMillis_GivenArbitraryTimeoutValue_ShouldReturnProperly() { // 测试旧组中止超时时间方法，给定任意超时值时，能否正确返回
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象，设置旧组中止超时时间为60000毫秒
    long minOfCurrentTimeMillis = System.currentTimeMillis(); // 获取当前时间戳作为最小值
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", emitter, keyManipulator); // 初始化延迟分组
    long maxOfCurrentTimeMillis = System.currentTimeMillis(); // 再次获取当前时间戳作为最大值

    // Act // 测试执行阶段（本测试没有显式的Act操作，直接在Assert阶段调用方法）
    // Assert // 测试断言阶段
    assertThat(group.oldGroupAbortTimeoutAtMillis()) // 验证延迟分组的oldGroupAbortTimeoutAtMillis方法返回的值
        .isGreaterThanOrEqualTo(minOfCurrentTimeMillis + 60000) // 是否大于等于最小时间戳加上60000毫秒（考虑创建分组的时间误差）
        .isLessThanOrEqualTo(maxOfCurrentTimeMillis + 60000); // 是否小于等于最大时间戳加上60000毫秒（考虑创建分组的时间误差）
  } // 测试方法结束

  @Test // 标记为测试方法
  void abort_ShouldAbortSlot() { // 测试中止方法，是否能正确中止槽位
    // Arrange // 测试准备阶段
    GroupCommitConfig config = new GroupCommitConfig(2, 100, 1000, 60000, 20); // 创建分组提交配置对象
    NormalGroup<String, String, String, String, String, Integer> oldGroup = // 创建普通分组实例
        new NormalGroup<>(config, emitter, keyManipulator); // 初始化普通分组
    Slot<String, String, String, String, String, Integer> slot = // 创建槽位实例，使用spy进行部分模拟以便后续验证
        spy(new Slot<>("child-key", oldGroup)); // 初始化槽位，传入子键"child-key"和普通分组作为父组，使用spy包装以支持方法调用验证
    DelayedGroup<String, String, String, String, String, Integer> group = // 创建延迟分组实例
        new DelayedGroup<>(config, "0000:full-key", emitter, keyManipulator); // 初始化延迟分组
    group.reserveNewSlot(slot); // 预留槽位到延迟分组

    // Act // 测试执行阶段
    group.abort(); // 调用延迟分组的abort方法，中止分组及其槽位

    // Assert // 测试断言阶段
    verify(slot).markAsFailed(any(GroupCommitException.class)); // 验证槽位的markAsFailed方法是否被调用，参数为任意GroupCommitException对象，确保槽位已被标记为失败
  } // 测试方法结束
} // 测试类结束