package com.scalar.db.util.groupcommit; // 定义包名，属于scalardb框架中的groupcommit工具包，用于处理分组提交相关的延迟槽移动功能测试

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库，用于测试结果验证
import static org.mockito.ArgumentMatchers.any; // 导入Mockito参数匹配器，用于模拟方法调用的参数
import static org.mockito.Mockito.atMost; // 导入Mockito验证器，用于验证方法调用次数最多为指定值
import static org.mockito.Mockito.doReturn; // 导入Mockito工具方法，用于设置模拟对象的返回值
import static org.mockito.Mockito.inOrder; // 导入Mockito验证器，用于验证方法调用顺序
import static org.mockito.Mockito.never; // 导入Mockito验证器，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 导入Mockito工具方法，用于创建部分模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito验证器，用于验证方法是否被调用

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava工具类，提供不可中断的睡眠方法
import java.util.Arrays; // 导入Java数组工具类，用于数组操作
import java.util.concurrent.TimeUnit; // 导入Java并发时间单位类，用于时间单位转换
import org.junit.jupiter.api.AfterEach; // 导入JUnit5注解，用于在每个测试方法之后执行的清理操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5注解，用于在每个测试方法之前执行的初始化操作
import org.junit.jupiter.api.Test; // 导入JUnit5测试注解，标记测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入JUnit5扩展注解，用于集成Mockito扩展
import org.mockito.InOrder; // 导入Mockito验证器接口，用于验证方法调用顺序
import org.mockito.Mock; // 导入Mockito注解，用于创建模拟对象
import org.mockito.junit.jupiter.MockitoExtension; // 导入Mockito的JUnit5扩展，集成Mockito到JUnit5测试框架

@ExtendWith(MockitoExtension.class) // 启用Mockito扩展，支持@Mock等注解的自动初始化
class DelayedSlotMoveWorkerTest { // 测试类：用于测试DelayedSlotMoveWorker类的功能，该类负责管理延迟槽的移动操作，是scalardb分组提交机制中的关键组件
  private static final int LONG_WAIT_MILLIS = 500; // 定义长等待时间常量500毫秒，用于测试需要较长时间等待的场景

  @Mock // 创建GroupCleanupWorker的模拟对象，用于清理已完成或超时的组
  private GroupCleanupWorker<String, String, String, String, String, Integer> groupCleanupWorker; // 模拟对象：负责清理组的工作器，在scalardb中用于清理已提交或超时的分组

  @Mock // 创建NormalGroup的模拟对象1，用于测试单个组的延迟槽移动行为
  private NormalGroup<String, String, String, String, String, Integer> normalGroup1; // 模拟对象：代表一个普通的分组，包含6个泛型参数，分别对应不同的键和值类型
  @Mock // 创建NormalGroup的模拟对象2，用于测试多个组的场景
  private NormalGroup<String, String, String, String, String, Integer> normalGroup2; // 模拟对象：第二个普通分组，用于测试多组并发处理
  @Mock // 创建NormalGroup的模拟对象3，用于测试多个组的场景
  private NormalGroup<String, String, String, String, String, Integer> normalGroup3; // 模拟对象：第三个普通分组，用于测试多组并发处理
  @Mock // 创建NormalGroup的模拟对象4，用于测试多个组的场景
  private NormalGroup<String, String, String, String, String, Integer> normalGroup4; // 模拟对象：第四个普通分组，用于测试多组并发处理
  @Mock // 创建GroupManager的模拟对象，用于管理所有组的生命周期和状态
  private GroupManager<String, String, String, String, String, Integer> groupManager; // 模拟对象：组管理器，负责创建、管理和协调所有分组，是scalardb分组提交机制的核心管理组件
  private DelayedSlotMoveWorker<String, String, String, String, String, Integer> worker; // 测试对象：延迟槽移动工作器，使用较短的等待时间（10毫秒）进行快速测试
  private DelayedSlotMoveWorker<String, String, String, String, String, Integer> workerWithWait; // 测试对象：延迟槽移动工作器，使用较长的等待时间（500毫秒）进行慢速测试

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  void setUp() { // 初始化方法：设置测试所需的模拟对象和被测对象
    worker = new DelayedSlotMoveWorker<>("test", 10, groupManager, groupCleanupWorker); // 创建工作器实例，名称为"test"，等待时间10毫秒，传入组管理器和清理工作器
    workerWithWait = // 创建带有长等待时间的工作器实例，使用spy进行部分模拟以便观察内部行为
        spy( // 使用spy包装对象，可以部分模拟并保留真实行为
            new DelayedSlotMoveWorker<>( // 创建延迟槽移动工作器实例
                "long-wait-test", LONG_WAIT_MILLIS, groupManager, groupCleanupWorker)); // 设置名称为"long-wait-test"，等待时间500毫秒
  }

  @AfterEach // 在每个测试方法执行后运行，用于清理测试环境
  void tearDown() { // 清理方法：释放测试资源
    worker.close(); // 关闭工作器，释放线程资源
  }

  private void doReturnOldGroupAbortTimeoutAtMillis( // 私有辅助方法：设置组的旧组终止超时时间为当前时间后的60秒
      NormalGroup<String, String, String, String, String, Integer> normalGroup) { // 参数：需要设置超时时间的普通分组对象
    long oldGroupAbortMillis = System.currentTimeMillis() + 60 * 1000; // 计算旧组终止超时时间戳，设置为当前时间后的60秒
    doReturn(oldGroupAbortMillis).when(normalGroup).oldGroupAbortTimeoutAtMillis(); // 设置模拟对象返回计算好的超时时间戳
  }

  @Test // 标记为测试方法：测试当组已准备好时，应该将其传递给分组清理工作器
  void add_GivenReadyGroup_ShouldPassItToGroupCleanupWorker() { // 测试方法：验证当组处于就绪状态时的处理逻辑

    // Arrange // 准备阶段：设置测试前置条件

    // This won't be called. // 注释说明：此行代码不会被调用
    // doReturnOldGroupAbortTimeoutAtMillis(normalGroup1); // 注释掉的代码：不会设置旧组终止超时时间
    doReturn(true).when(normalGroup1).isReady(); // 设置模拟对象返回true，表示组已准备好

    // Act // 执行阶段：执行被测操作
    worker.add(normalGroup1); // 将组添加到工作器中，触发延迟槽移动逻辑
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 不可中断地睡眠200毫秒，等待异步处理完成

    // Assert // 断言阶段：验证测试结果
    assertThat(worker.size()).isEqualTo(0); // 验证工作器的大小为0，表示组已被处理
    verify(groupManager, never()).moveDelayedSlotToDelayedGroup(normalGroup1); // 验证组管理器从未调用移动延迟槽到延迟组的方法
    verify(groupCleanupWorker).add(normalGroup1); // 验证分组清理工作器被调用添加了该组
  }

  @Test // 标记为测试方法：测试当组未准备好且未超时时，应该保持等待状态
  void add_GivenNotReadyGroupNotTimedOut_ShouldKeepItWithWait() { // 测试方法：验证未就绪且未超时的组应该被保留在工作器中等待

    // Arrange // 准备阶段：设置测试前置条件
    doReturnOldGroupAbortTimeoutAtMillis(normalGroup1); // 设置组的旧组终止超时时间为60秒后
    doReturn(false).when(normalGroup1).isReady(); // 设置模拟对象返回false，表示组未准备好
    doReturn(System.currentTimeMillis() + LONG_WAIT_MILLIS * 10) // 设置延迟槽移动超时时间为当前时间后的5秒（500*10）
        .when(normalGroup1) // 配置模拟对象
        .delayedSlotMoveTimeoutAtMillis(); // 设置延迟槽移动超时时间戳

    // Act // 执行阶段：执行被测操作
    workerWithWait.add(normalGroup1); // 将组添加到带长等待时间的工作器中
    Uninterruptibles.sleepUninterruptibly(LONG_WAIT_MILLIS * 2, TimeUnit.MILLISECONDS); // 不可中断地睡眠1秒（500*2），等待异步处理

    // Assert // 断言阶段：验证测试结果
    verify(workerWithWait, atMost(2)).processItem(any()); // 验证工作器最多处理了2次项目
    assertThat(workerWithWait.size()).isEqualTo(1); // 验证工作器的大小为1，表示组仍被保留
    verify(groupManager, never()).moveDelayedSlotToDelayedGroup(normalGroup1); // 验证组管理器从未调用移动延迟槽到延迟组的方法
    verify(groupCleanupWorker, never()).add(normalGroup1); // 验证分组清理工作器从未被调用添加该组
  }

  @Test // 标记为测试方法：测试当组未准备好但已超时时，应该将延迟槽移动到延迟组
  void add_GivenNotReadyGroupTimedOut_ShouldMoveDelayedSlotsToDelayedGroup() { // 测试方法：验证未就绪但已超时的组应该移动延迟槽到延迟组

    // Arrange // 准备阶段：设置测试前置条件
    doReturnOldGroupAbortTimeoutAtMillis(normalGroup1); // 设置组的旧组终止超时时间为60秒后

    // The group is supposed to be ready after removing delayed slots. // 注释说明：组在移除延迟槽后应该变为就绪状态
    doReturn(false, true).when(normalGroup1).isReady(); // 设置模拟对象依次返回false和true，模拟移除延迟槽后组变为就绪
    doReturn(System.currentTimeMillis() - 5).when(normalGroup1).delayedSlotMoveTimeoutAtMillis(); // 设置延迟槽移动超时时间为5毫秒前，表示已超时
    doReturn(true).when(groupManager).moveDelayedSlotToDelayedGroup(normalGroup1); // 设置模拟对象返回true，表示成功移动延迟槽

    // Act // 执行阶段：执行被测操作
    worker.add(normalGroup1); // 将组添加到工作器中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 不可中断地睡眠200毫秒，等待异步处理完成

    // Assert // 断言阶段：验证测试结果
    assertThat(worker.size()).isEqualTo(0); // 验证工作器的大小为0，表示组已被处理
    verify(groupManager).moveDelayedSlotToDelayedGroup(normalGroup1); // 验证组管理器被调用了移动延迟槽到延迟组的方法
    verify(groupCleanupWorker).add(normalGroup1); // 验证分组清理工作器被调用添加了该组
  }

  @Test // 标记为测试方法：测试当多个未就绪组超时时，应该按照超时时间顺序移动延迟槽到延迟组
  void add_GivenMultipleNotReadyGroupsTimedOut_ShouldMoveDelayedSlotsToDelayedGroupWithoutWait() { // 测试方法：验证多个超时组的处理顺序应该按照超时时间排序

    // Arrange // 准备阶段：设置测试前置条件
    Arrays.asList(normalGroup1, normalGroup2, normalGroup3, normalGroup4) // 遍历所有测试组
        .forEach( // 对每个组执行配置
            g -> { // Lambda表达式：配置每个组的模拟行为
              doReturnOldGroupAbortTimeoutAtMillis(g); // 设置组的旧组终止超时时间为60秒后
              doReturn(false, true).when(g).isReady(); // 设置模拟对象依次返回false和true，模拟移除延迟槽后组变为就绪
              doReturn(true).when(groupManager).moveDelayedSlotToDelayedGroup(g); // 设置模拟对象返回true，表示成功移动延迟槽
            });
    doReturn(System.currentTimeMillis()).when(normalGroup1).delayedSlotMoveTimeoutAtMillis(); // 设置组1的超时时间为当前时间
    doReturn(System.currentTimeMillis() - 300).when(normalGroup2).delayedSlotMoveTimeoutAtMillis(); // 设置组2的超时时间为300毫秒前
    doReturn(System.currentTimeMillis() - 100).when(normalGroup3).delayedSlotMoveTimeoutAtMillis(); // 设置组3的超时时间为100毫秒前
    doReturn(System.currentTimeMillis() - 200).when(normalGroup4).delayedSlotMoveTimeoutAtMillis(); // 设置组4的超时时间为200毫秒前

    // Act // 执行阶段：执行被测操作
    Arrays.asList(normalGroup1, normalGroup2, normalGroup3, normalGroup4) // 遍历所有测试组
        .forEach(g -> workerWithWait.add(g)); // 将每个组添加到带长等待时间的工作器中
    Uninterruptibles.sleepUninterruptibly(LONG_WAIT_MILLIS * 2, TimeUnit.MILLISECONDS); // 不可中断地睡眠1秒（500*2），等待异步处理完成

    // Assert // 断言阶段：验证测试结果
    InOrder inOrder = inOrder(groupManager, groupCleanupWorker); // 创建顺序验证器，用于验证方法调用顺序
    // Enqueued groups should be handled in the order of the timeout. // 注释说明：入队的组应该按照超时时间顺序处理
    Arrays.asList(normalGroup2, normalGroup4, normalGroup3, normalGroup1) // 按照超时时间从早到晚的顺序验证
        .forEach( // 遍历排序后的组列表
            g -> { // Lambda表达式：验证每个组的处理顺序
              inOrder.verify(groupManager).moveDelayedSlotToDelayedGroup(g); // 验证组管理器按顺序调用了移动延迟槽的方法
              inOrder.verify(groupCleanupWorker).add(g); // 验证分组清理工作器按顺序调用了添加组的方法
            });
    assertThat(workerWithWait.size()).isEqualTo(0); // 验证工作器的大小为0，表示所有组都已被处理
  }

  @Test // 标记为测试方法：测试当组过旧时，应该终止并移除该组
  void add_GivenTooOldGroup_ShouldAbortAndRemoveIt() { // 测试方法：验证过旧的组应该被终止并从管理器中移除

    // Arrange // 准备阶段：设置测试前置条件
    doReturn(System.currentTimeMillis() - 10).when(normalGroup1).oldGroupAbortTimeoutAtMillis(); // 设置组的旧组终止超时时间为10毫秒前，表示组已过旧
    doReturn(false).when(normalGroup1).isReady(); // 设置模拟对象返回false，表示组未准备好

    // Act // 执行阶段：执行被测操作
    worker.add(normalGroup1); // 将组添加到工作器中
    Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 不可中断地睡眠200毫秒，等待异步处理完成

    // Assert // 断言阶段：验证测试结果
    assertThat(worker.size()).isEqualTo(0); // 验证工作器的大小为0，表示组已被处理
    verify(normalGroup1).abort(); // 验证组被调用了终止方法
    verify(groupManager, never()).moveDelayedSlotToDelayedGroup(normalGroup1); // 验证组管理器从未调用移动延迟槽到延迟组的方法
    verify(groupManager).removeGroupFromMap(normalGroup1); // 验证组管理器被调用了从映射中移除组的方法
    verify(groupCleanupWorker, never()).add(normalGroup1); // 验证分组清理工作器从未被调用添加该组
  }
} // 类结束标记