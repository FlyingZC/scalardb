package com.scalar.db.util.groupcommit; // 定义测试类所在的包路径，位于 groupcommit 工具包下

import static org.assertj.core.api.Assertions.assertThat; // 导入 AssertJ 断言库，用于编写更流畅的断言语句
import static org.mockito.ArgumentMatchers.any; // 导入 Mockito 的 any 匹配器，用于匹配任意参数
import static org.mockito.Mockito.atMost; // 导入 Mockito 的验证方法，验证方法调用次数最多为指定值
import static org.mockito.Mockito.doReturn; // 导入 Mockito 的 doReturn 方法，用于设置模拟对象的返回值
import static org.mockito.Mockito.never; // 导入 Mockito 的验证方法，验证方法从未被调用
import static org.mockito.Mockito.spy; // 导入 Mockito 的 spy 方法，用于创建部分模拟对象
import static org.mockito.Mockito.verify; // 导入 Mockito 的验证方法，验证方法是否被调用

import com.google.common.util.concurrent.Uninterruptibles; // 导入 Guava 的工具类，提供不可中断的睡眠方法
import java.util.Arrays; // 导入 Java 数组工具类
import java.util.concurrent.TimeUnit; // 导入并发时间单位枚举
import org.junit.jupiter.api.AfterEach; // 导入 JUnit5 的 AfterEach 注解，用于在每个测试方法后执行清理
import org.junit.jupiter.api.BeforeEach; // 导入 JUnit5 的 BeforeEach 注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入 JUnit5 的 Test 注解，标记测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入 JUnit5 的扩展注解，用于集成 Mockito
import org.mockito.Mock; // 导入 Mockito 的 Mock 注解，用于创建模拟对象
import org.mockito.junit.jupiter.MockitoExtension; // 导入 Mockito 的 JUnit5 扩展

@ExtendWith(MockitoExtension.class) // 使用 Mockito 扩展运行测试，支持 @Mock 注解等功能
class GroupSizeFixWorkerTest { // 测试类：GroupSizeFixWorker 的单元测试，验证组大小修复工作线程的各种行为
  private static final int LONG_WAIT_MILLIS = 500; // 定义长等待时间常量（毫秒），用于测试超时场景

  @Mock // 创建模拟对象：延迟槽移动工作线程，用于处理延迟的槽移动操作
  private DelayedSlotMoveWorker<String, String, String, String, String, Integer>
      delayedSlotMoveWorker; // 声明延迟槽移动工作线程的模拟对象，泛型参数表示键、值、完整键、完整值、任意值、槽 ID 的类型

  @Mock // 创建模拟对象：组清理工作线程，用于清理已完成的组
  private GroupCleanupWorker<String, String, String, String, String, Integer> groupCleanupWorker; // 声明组清理工作线程的模拟对象

  @Mock // 创建模拟对象：正常组 1，用于测试组大小修复功能
  private NormalGroup<String, String, String, String, String, Integer> normalGroup1; // 声明第一个正常组的模拟对象
  @Mock // 创建模拟对象：正常组 2，用于测试多个组的场景
  private NormalGroup<String, String, String, String, String, Integer> normalGroup2; // 声明第二个正常组的模拟对象
  @Mock // 创建模拟对象：正常组 3，用于测试多个组的场景
  private NormalGroup<String, String, String, String, String, Integer> normalGroup3; // 声明第三个正常组的模拟对象
  @Mock // 创建模拟对象：正常组 4，用于测试多个组的场景
  private NormalGroup<String, String, String, String, String, Integer> normalGroup4; // 声明第四个正常组的模拟对象
  private GroupSizeFixWorker<String, String, String, String, String, Integer> worker; // 声明组大小修复工作线程实例，用于常规测试
  private GroupSizeFixWorker<String, String, String, String, String, Integer> workerWithWait; // 声明带长等待时间的组大小修复工作线程实例，用于测试超时场景

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  void setUp() { // 设置方法：初始化测试所需的工作线程实例
    worker = new GroupSizeFixWorker<>("test", 10, delayedSlotMoveWorker, groupCleanupWorker); // 创建常规工作线程实例，名称为 "test"，等待时间为 10 毫秒
    workerWithWait = // 创建带长等待时间的工作线程实例
        spy( // 使用 spy 包装工作线程，以便可以监控其方法调用
            new GroupSizeFixWorker<>( // 创建新的组大小修复工作线程实例
                "long-wait-test", LONG_WAIT_MILLIS, delayedSlotMoveWorker, groupCleanupWorker)); // 设置名称为 "long-wait-test"，等待时间为 500 毫秒
  }

  @AfterEach // 在每个测试方法执行后运行，用于清理测试环境
  void tearDown() { // 清理方法：关闭工作线程，释放资源
    worker.close(); // 关闭常规工作线程
    workerWithWait.close(); // 关闭带长等待时间的工作线程
  }

  @Test // 标记测试方法：验证当添加大小已固定的组时，应将其传递给延迟槽移动工作线程
  void add_GivenSizeFixedGroup_ShouldPassItToDelayedSlotMoveWorker() { // 测试方法：给定大小固定的组，应将其传递给延迟槽移动工作线程
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    doReturn(true).when(normalGroup1).isSizeFixed(); // 模拟 normalGroup1 的 isSizeFixed 方法返回 true，表示组大小已固定
    doReturn(false).when(normalGroup1).isReady(); // 模拟 normalGroup1 的 isReady 方法返回 false，表示组尚未准备好

    // Act // 执行阶段：调用被测试的方法
    worker.add(normalGroup1); // 将 normalGroup1 添加到工作线程中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 睡眠 200 毫秒，等待工作线程处理完成

    // Assert // 断言阶段：验证结果是否符合预期
    verify(normalGroup1, never()).fixSize(); // 验证 normalGroup1 的 fixSize 方法从未被调用，因为组大小已经固定
    assertThat(worker.size()).isEqualTo(0); // 断言工作线程的队列为空，因为组已被处理并传递
    verify(delayedSlotMoveWorker).add(normalGroup1); // 验证延迟槽移动工作线程的 add 方法被调用，接收了 normalGroup1
    verify(groupCleanupWorker, never()).add(normalGroup1); // 验证组清理工作线程的 add 方法从未被调用，因为组尚未准备好
  }

  @Test // 标记测试方法：验证当添加已准备好的组时，应将其传递给组清理工作线程
  void add_GivenReadyGroup_ShouldPassItToGroupCleanupWorker() { // 测试方法：给定已准备好的组，应将其传递给组清理工作线程
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    doReturn(true).when(normalGroup1).isSizeFixed(); // 模拟 normalGroup1 的 isSizeFixed 方法返回 true，表示组大小已固定
    doReturn(true).when(normalGroup1).isReady(); // 模拟 normalGroup1 的 isReady 方法返回 true，表示组已准备好

    // Act // 执行阶段：调用被测试的方法
    worker.add(normalGroup1); // 将 normalGroup1 添加到工作线程中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 睡眠 200 毫秒，等待工作线程处理完成

    // Assert // 断言阶段：验证结果是否符合预期
    verify(normalGroup1, never()).fixSize(); // 验证 normalGroup1 的 fixSize 方法从未被调用，因为组大小已经固定
    assertThat(worker.size()).isEqualTo(0); // 断言工作线程的队列为空，因为组已被处理并传递
    verify(delayedSlotMoveWorker, never()).add(normalGroup1); // 验证延迟槽移动工作线程的 add 方法从未被调用，因为组已准备好不需要延迟移动
    verify(groupCleanupWorker).add(normalGroup1); // 验证组清理工作线程的 add 方法被调用，接收了 normalGroup1
  }

  @Test // 标记测试方法：验证当添加未超时的开放组时，应将其保留在工作线程中等待
  void add_GivenOpenGroupNotTimedOut_ShouldKeepItWithWait() { // 测试方法：给定未超时的开放组，应将其保留在工作线程中等待
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    doReturn(false).when(normalGroup1).isSizeFixed(); // 模拟 normalGroup1 的 isSizeFixed 方法返回 false，表示组大小未固定
    doReturn(System.currentTimeMillis() + LONG_WAIT_MILLIS * 10) // 模拟组大小修复超时时间为当前时间加 5000 毫秒（5 秒后超时）
        .when(normalGroup1) // 设置 normalGroup1 的模拟行为
        .groupSizeFixTimeoutAtMillis(); // 模拟 groupSizeFixTimeoutAtMillis 方法返回未来的超时时间

    // Act // 执行阶段：调用被测试的方法
    workerWithWait.add(normalGroup1); // 将 normalGroup1 添加到带长等待时间的工作线程中
    Uninterruptibles.sleepUninterruptibly(LONG_WAIT_MILLIS * 2, TimeUnit.MILLISECONDS); // 睡眠 1000 毫秒，等待工作线程处理

    // Assert // 断言阶段：验证结果是否符合预期
    verify(workerWithWait, atMost(2)).processItem(any()); // 验证工作线程的 processItem 方法最多被调用 2 次（因为等待时间较短）
    verify(normalGroup1, never()).fixSize(); // 验证 normalGroup1 的 fixSize 方法从未被调用，因为组尚未超时
    assertThat(workerWithWait.size()).isEqualTo(1); // 断言工作线程的队列大小为 1，因为组仍在等待中
    verify(delayedSlotMoveWorker, never()).add(normalGroup1); // 验证延迟槽移动工作线程的 add 方法从未被调用，因为组未超时
    verify(groupCleanupWorker, never()).add(normalGroup1); // 验证组清理工作线程的 add 方法从未被调用，因为组未超时
  }

  @Test // 标记测试方法：验证当添加已超时的开放组时，应修复其大小并将其传递给延迟槽移动工作线程
  void add_GivenOpenGroupTimedOut_ShouldSizeFixItAndPassItToDelayedSlotMoveWorker() { // 测试方法：给定已超时的开放组，应修复其大小并将其传递给延迟槽移动工作线程
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    doReturn(false).when(normalGroup1).isSizeFixed(); // 模拟 normalGroup1 的 isSizeFixed 方法返回 false，表示组大小未固定
    doReturn(false).when(normalGroup1).isReady(); // 模拟 normalGroup1 的 isReady 方法返回 false，表示组尚未准备好
    doReturn(System.currentTimeMillis() - 5).when(normalGroup1).groupSizeFixTimeoutAtMillis(); // 模拟组大小修复超时时间为当前时间减 5 毫秒（已超时）

    // Act // 执行阶段：调用被测试的方法
    worker.add(normalGroup1); // 将 normalGroup1 添加到工作线程中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 睡眠 200 毫秒，等待工作线程处理完成

    // Assert // 断言阶段：验证结果是否符合预期
    verify(normalGroup1).fixSize(); // 验证 normalGroup1 的 fixSize 方法被调用，因为组已超时需要修复大小
    assertThat(worker.size()).isEqualTo(0); // 断言工作线程的队列为空，因为组已被处理并传递
    verify(delayedSlotMoveWorker).add(normalGroup1); // 验证延迟槽移动工作线程的 add 方法被调用，接收了 normalGroup1
    verify(groupCleanupWorker, never()).add(normalGroup1); // 验证组清理工作线程的 add 方法从未被调用，因为组修复后未准备好
  }

  @Test // 标记测试方法：验证当添加已超时且修复后会准备好的开放组时，应修复其大小并将其传递给组清理工作线程
  void
      add_GivenOpenGroupTimedOut_WhichWillBeReadyAfterSizeFixed_ShouldSizeFixItAndPassItToGroupCleanupWorker() { // 测试方法：给定已超时且修复后会准备好的开放组，应修复其大小并将其传递给组清理工作线程
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    doReturn(false).when(normalGroup1).isSizeFixed(); // 模拟 normalGroup1 的 isSizeFixed 方法返回 false，表示组大小未固定
    doReturn(true).when(normalGroup1).isReady(); // 模拟 normalGroup1 的 isReady 方法返回 true，表示组已准备好
    doReturn(System.currentTimeMillis() - 5).when(normalGroup1).groupSizeFixTimeoutAtMillis(); // 模拟组大小修复超时时间为当前时间减 5 毫秒（已超时）

    // Act // 执行阶段：调用被测试的方法
    worker.add(normalGroup1); // 将 normalGroup1 添加到工作线程中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 睡眠 200 毫秒，等待工作线程处理完成

    // Assert // 断言阶段：验证结果是否符合预期
    verify(normalGroup1).fixSize(); // 验证 normalGroup1 的 fixSize 方法被调用，因为组已超时需要修复大小
    assertThat(worker.size()).isEqualTo(0); // 断言工作线程的队列为空，因为组已被处理并传递
    verify(delayedSlotMoveWorker, never()).add(normalGroup1); // 验证延迟槽移动工作线程的 add 方法从未被调用，因为组修复后已准备好
    verify(groupCleanupWorker).add(normalGroup1); // 验证组清理工作线程的 add 方法被调用，接收了 normalGroup1
  }

  @Test // 标记测试方法：验证当添加多个已超时的开放组时，应批量修复它们的大小并将其传递给延迟槽移动工作线程，无需等待
  void
      add_GivenMultipleOpenGroupsTimedOut_ShouldSizeFixThemAndPassThemToDelayedSlotMoveWorkerWithoutWait() { // 测试方法：给定多个已超时的开放组，应批量修复它们的大小并将其传递给延迟槽移动工作线程，无需等待
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    Arrays.asList(normalGroup1, normalGroup2, normalGroup3, normalGroup4) // 创建包含四个正常组的列表
        .forEach( // 遍历每个组
            g -> { // 对每个组设置模拟行为
              doReturn(false).when(g).isSizeFixed(); // 模拟组的 isSizeFixed 方法返回 false，表示组大小未固定
              doReturn(false).when(g).isReady(); // 模拟组的 isReady 方法返回 false，表示组尚未准备好
              doReturn(System.currentTimeMillis() - 5).when(g).groupSizeFixTimeoutAtMillis(); // 模拟组的 groupSizeFixTimeoutAtMillis 方法返回已超时的时间
            }); // 结束 forEach 循环

    // Act // 执行阶段：调用被测试的方法
    Arrays.asList(normalGroup1, normalGroup2, normalGroup3, normalGroup4) // 创建包含四个正常组的列表
        .forEach(g -> workerWithWait.add(g)); // 将每个组添加到带长等待时间的工作线程中
    Uninterruptibles.sleepUninterruptibly(LONG_WAIT_MILLIS * 2, TimeUnit.MILLISECONDS); // 睡眠 1000 毫秒，等待工作线程处理完成

    // Assert // 断言阶段：验证结果是否符合预期
    Arrays.asList(normalGroup1, normalGroup2, normalGroup3, normalGroup4) // 创建包含四个正常组的列表
        .forEach( // 遍历每个组
            g -> { // 对每个组进行验证
              verify(g).fixSize(); // 验证组的 fixSize 方法被调用，因为组已超时需要修复大小
              verify(delayedSlotMoveWorker).add(g); // 验证延迟槽移动工作线程的 add 方法被调用，接收了该组
            }); // 结束 forEach 循环
    assertThat(workerWithWait.size()).isEqualTo(0); // 断言工作线程的队列为空，因为所有组都已被处理并传递
    verify(groupCleanupWorker, never()).add(any()); // 验证组清理工作线程的 add 方法从未被调用，因为所有组修复后都未准备好
  }
}