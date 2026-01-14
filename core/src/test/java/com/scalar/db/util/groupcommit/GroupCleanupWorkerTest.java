package com.scalar.db.util.groupcommit; // 定义测试类所在的包路径，属于groupcommit模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写断言语句
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.Mockito.atMost; // 导入Mockito的atMost验证方法，用于验证方法最多被调用指定次数
import static org.mockito.Mockito.doReturn; // 导入Mockito的doReturn方法，用于设置Mock对象的返回值
import static org.mockito.Mockito.never; // 导入Mockito的never验证方法，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分Mock对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证Mock对象的交互行为

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava的Uninterruptibles工具类，用于不可中断的线程睡眠
import java.util.Arrays; // 导入Java的Arrays工具类，用于数组操作
import java.util.concurrent.TimeUnit; // 导入Java的TimeUnit枚举，用于时间单位转换
import org.junit.jupiter.api.AfterEach; // 导入JUnit5的AfterEach注解，用于在每个测试方法后执行清理操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行初始化操作
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入JUnit5的ExtendWith注解，用于扩展JUnit功能
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建Mock对象
import org.mockito.junit.jupiter.MockitoExtension; // 导入Mockito的JUnit5扩展，用于集成Mockito到JUnit5

@ExtendWith(MockitoExtension.class) // 使用Mockito扩展启用Mockito支持
class GroupCleanupWorkerTest { // 测试GroupCleanupWorker类的单元测试类，验证其清理已完成组的功能
  private static final int LONG_WAIT_MILLIS = 500; // 定义长等待时间常量为500毫秒，用于测试需要较长时间的场景
  @Mock private NormalGroup<String, String, String, String, String, Integer> normalGroup1; // 创建第一个NormalGroup的Mock对象，使用6个泛型参数表示键和值的类型
  @Mock private NormalGroup<String, String, String, String, String, Integer> normalGroup2; // 创建第二个NormalGroup的Mock对象，用于测试多个组的场景
  @Mock private DelayedGroup<String, String, String, String, String, Integer> delayedGroup1; // 创建第一个DelayedGroup的Mock对象，用于测试延迟组的清理逻辑
  @Mock private DelayedGroup<String, String, String, String, String, Integer> delayedGroup2; // 创建第二个DelayedGroup的Mock对象，用于测试多个延迟组的场景
  @Mock private GroupManager<String, String, String, String, String, Integer> groupManager; // 创建GroupManager的Mock对象，用于管理组的生命周期和清理操作
  private GroupCleanupWorker<String, String, String, String, String, Integer> worker; // 声明第一个GroupCleanupWorker实例，使用短等待时间
  private GroupCleanupWorker<String, String, String, String, String, Integer> workerWithWait; // 声明第二个GroupCleanupWorker实例，使用长等待时间

  @BeforeEach // 在每个测试方法执行前调用
  void setUp() { // 初始化测试环境，创建测试所需的Worker实例
    worker = new GroupCleanupWorker<>("test", 10, groupManager); // 创建第一个worker，名称为test，等待时间为10毫秒
    workerWithWait = // 创建第二个worker并使用spy包装以便监控其行为
        spy(new GroupCleanupWorker<>("long-wait-test", LONG_WAIT_MILLIS, groupManager)); // worker名称为long-wait-test，等待时间为500毫秒
  }

  @AfterEach // 在每个测试方法执行后调用
  void tearDown() { // 清理测试环境，释放资源
    worker.close(); // 关闭worker，停止其后台线程
  }

  private void doReturnOldGroupAbortTimeoutAtMillis( // 私有辅助方法，用于设置组的旧组中止超时时间
      Group<String, String, String, String, String, Integer> group) { // 接收一个Group对象作为参数
    long oldGroupAbortMillis = System.currentTimeMillis() + 60 * 1000; // 计算旧组中止超时时间，设置为当前时间后60秒
    doReturn(oldGroupAbortMillis).when(group).oldGroupAbortTimeoutAtMillis(); // 使用Mockito设置Mock对象oldGroupAbortTimeoutAtMillis方法的返回值
  }

  @Test // 标记为测试方法
  void add_GivenDoneNormalGroup_ShouldRemoveItFromGroupManager() { // 测试方法：当添加已完成的正常组时，应该从GroupManager中移除该组
    // Arrange // 准备测试数据
    doReturnOldGroupAbortTimeoutAtMillis(normalGroup1); // 设置normalGroup1的旧组中止超时时间
    doReturn(true).when(normalGroup1).isDone(); // Mock normalGroup1的isDone方法返回true，表示组已完成
    doReturn(true).when(groupManager).removeGroupFromMap(normalGroup1); // Mock groupManager的removeGroupFromMap方法返回true，表示移除成功

    // Act // 执行测试操作
    worker.add(normalGroup1); // 将normalGroup1添加到worker的清理队列中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 不可中断地等待200毫秒，让worker有时间处理清理任务

    // Assert // 验证测试结果
    assertThat(worker.size()).isEqualTo(0); // 断言worker的队列大小为0，表示组已被清理
    verify(groupManager).removeGroupFromMap(normalGroup1); // 验证groupManager的removeGroupFromMap方法被调用了一次，传入normalGroup1
  }

  @Test // 标记为测试方法
  void add_GivenNotDoneNormalGroup_ShouldKeepItWithWait() { // 测试方法：当添加未完成的正常组时，应该保留该组并等待
    // Arrange // 准备测试数据
    doReturnOldGroupAbortTimeoutAtMillis(normalGroup1); // 设置normalGroup1的旧组中止超时时间
    doReturn(false).when(normalGroup1).isDone(); // Mock normalGroup1的isDone方法返回false，表示组未完成

    // Act // 执行测试操作
    workerWithWait.add(normalGroup1); // 将normalGroup1添加到workerWithWait的清理队列中
    Uninterruptibles.sleepUninterruptibly(LONG_WAIT_MILLIS * 2, TimeUnit.MILLISECONDS); // 不可中断地等待1000毫秒，让worker有足够时间处理

    // Assert // 验证测试结果
    verify(workerWithWait, atMost(2)).processItem(any()); // 验证workerWithWait的processItem方法最多被调用2次
    assertThat(workerWithWait.size()).isEqualTo(1); // 断言workerWithWait的队列大小为1，表示组仍在队列中
    verify(groupManager, never()).removeGroupFromMap(normalGroup1); // 验证groupManager的removeGroupFromMap方法从未被调用
  }

  @Test // 标记为测试方法
  void add_GivenDoneDelayedGroup_ShouldRemoveItFromGroupManager() { // 测试方法：当添加已完成的延迟组时，应该从GroupManager中移除该组
    // Arrange // 准备测试数据
    doReturnOldGroupAbortTimeoutAtMillis(delayedGroup1); // 设置delayedGroup1的旧组中止超时时间
    doReturn(true).when(delayedGroup1).isDone(); // Mock delayedGroup1的isDone方法返回true，表示组已完成
    doReturn(true).when(groupManager).removeGroupFromMap(delayedGroup1); // Mock groupManager的removeGroupFromMap方法返回true，表示移除成功

    // Act // 执行测试操作
    worker.add(delayedGroup1); // 将delayedGroup1添加到worker的清理队列中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 不可中断地等待200毫秒，让worker有时间处理清理任务

    // Assert // 验证测试结果
    assertThat(worker.size()).isEqualTo(0); // 断言worker的队列大小为0，表示组已被清理
    verify(groupManager).removeGroupFromMap(delayedGroup1); // 验证groupManager的removeGroupFromMap方法被调用了一次，传入delayedGroup1
  }

  @Test // 标记为测试方法
  void add_GivenNotDoneDelayedGroup_ShouldKeepItWithWait() { // 测试方法：当添加未完成的延迟组时，应该保留该组并等待
    // Arrange // 准备测试数据
    doReturnOldGroupAbortTimeoutAtMillis(delayedGroup1); // 设置delayedGroup1的旧组中止超时时间
    doReturn(false).when(delayedGroup1).isDone(); // Mock delayedGroup1的isDone方法返回false，表示组未完成

    // Act // 执行测试操作
    workerWithWait.add(delayedGroup1); // 将delayedGroup1添加到workerWithWait的清理队列中
    Uninterruptibles.sleepUninterruptibly(LONG_WAIT_MILLIS, TimeUnit.MILLISECONDS); // 不可中断地等待500毫秒，让worker有时间处理

    // Assert // 验证测试结果
    verify(workerWithWait, atMost(2)).processItem(any()); // 验证workerWithWait的processItem方法最多被调用2次
    boolean success = false; // 初始化成功标志为false
    for (int i = 0; i < 10; i++) { // 循环10次，尝试验证队列大小
      try { // 尝试执行断言
        assertThat(workerWithWait.size()).isEqualTo(1); // 断言workerWithWait的队列大小为1，表示组仍在队列中
        success = true; // 设置成功标志为true
        break; // 跳出循环
      } catch (AssertionError e) { // 捕获断言错误
        System.err.println("This could happen when re-enqueuing. Retrying"); // 打印错误信息，表示可能因为重新入队导致断言失败，继续重试
      }
    }
    assertThat(success).isTrue(); // 断言成功标志为true，表示至少有一次断言成功
    verify(groupManager, never()).removeGroupFromMap(delayedGroup1); // 验证groupManager的removeGroupFromMap方法从未被调用
  }

  @Test // 标记为测试方法
  void add_GivenMultipleDoneGroups_ShouldRemoveThemFromGroupManager() { // 测试方法：当添加多个已完成的组时，应该从GroupManager中移除所有这些组
    // Arrange // 准备测试数据
    Arrays.asList(normalGroup1, normalGroup2, delayedGroup1, delayedGroup2) // 创建包含4个组的列表
        .forEach( // 遍历列表中的每个组
            g -> { // 对每个组执行以下操作
              doReturnOldGroupAbortTimeoutAtMillis(g); // 设置组的旧组中止超时时间
              doReturn(true).when(g).isDone(); // Mock组的isDone方法返回true，表示组已完成
              doReturn(true).when(groupManager).removeGroupFromMap(g); // Mock groupManager的removeGroupFromMap方法返回true，表示移除成功
            });

    // Act // 执行测试操作
    Arrays.asList(normalGroup1, normalGroup2, delayedGroup1, delayedGroup2) // 创建包含4个组的列表
        .forEach(g -> workerWithWait.add(g)); // 将每个组添加到workerWithWait的清理队列中
    Uninterruptibles.sleepUninterruptibly(LONG_WAIT_MILLIS * 2, TimeUnit.MILLISECONDS); // 不可中断地等待1000毫秒，让worker有足够时间处理所有组

    // Assert // 验证测试结果
    Arrays.asList(normalGroup1, normalGroup2, delayedGroup1, delayedGroup2) // 创建包含4个组的列表
        .forEach(g -> verify(groupManager).removeGroupFromMap(g)); // 验证groupManager的removeGroupFromMap方法对每个组都被调用了一次
    assertThat(workerWithWait.size()).isEqualTo(0); // 断言workerWithWait的队列大小为0，表示所有组都已被清理
  }
}
