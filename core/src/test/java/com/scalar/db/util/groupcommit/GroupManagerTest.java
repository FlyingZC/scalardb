package com.scalar.db.util.groupcommit; // 定义包名，该包包含组提交（Group Commit）相关的工具类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于编写可读性强的断言语句
import static org.junit.jupiter.api.Assertions.assertThrows; // 导入JUnit 5的断言方法，用于验证是否抛出期望的异常

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava工具类，提供不可中断的睡眠和等待方法
import com.scalar.db.util.groupcommit.GroupCommitKeyManipulator.Keys; // 导入组提交键操作器的内部类Keys，用于表示键的集合
import java.util.concurrent.ExecutionException; // 导入并发执行异常，当尝试获取任务结果时任务抛出异常则抛出此异常
import java.util.concurrent.ExecutorService; // 导入执行器服务接口，用于异步执行任务
import java.util.concurrent.Executors; // 导入执行器工厂类，用于创建线程池
import java.util.concurrent.Future; // 导入Future接口，表示异步计算的结果
import java.util.concurrent.TimeUnit; // 导入时间单位枚举，用于表示时间间隔
import org.junit.jupiter.api.AfterEach; // 导入JUnit 5的注解，表示在每个测试方法执行后执行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的注解，表示在每个测试方法执行前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的测试注解，标记测试方法
import org.junit.jupiter.api.extension.ExtendWith; // 导入JUnit 5的扩展注解，用于注册测试扩展
import org.mockito.Mock; // 导入Mockito注解，用于创建模拟对象
import org.mockito.junit.jupiter.MockitoExtension; // 导入Mockito的JUnit 5扩展，集成Mockito到JUnit 5

@ExtendWith(MockitoExtension.class) // 使用Mockito扩展，支持@Mock等注解
class GroupManagerTest { // GroupManager测试类，用于测试GroupManager的分组管理功能，验证组提交机制中组的创建、槽位分配、延迟处理等核心逻辑
  private static final int TIMEOUT_CHECK_INTERVAL_MILLIS = 10; // 定义超时检查间隔为10毫秒，用于测试中的超时控制
  private TestableGroupCommitKeyManipulator keyManipulator; // 声明可测试的组提交键操作器，用于在测试中模拟和验证键的生成和解析
  @Mock private Emittable<String, String, Integer> emittable; // 使用Mockito创建Emittable接口的模拟对象，表示可发射的值，用于模拟组提交的发射操作

  @Mock // 使用Mockito创建GroupSizeFixWorker的模拟对象，用于模拟组大小固定工作线程
  private GroupSizeFixWorker<String, String, String, String, String, Integer> groupSizeFixWorker; // 泛型参数分别表示：父键、子键、槽键、槽值、发射值、等待值类型

  @Mock // 使用Mockito创建GroupCleanupWorker的模拟对象，用于模拟组清理工作线程
  private GroupCleanupWorker<String, String, String, String, String, Integer> groupCleanupWorker; // 泛型参数分别表示：父键、子键、槽键、槽值、发射值、等待值类型

  @BeforeEach // 在每个测试方法执行前执行此方法
  void setUp() { // 测试初始化方法，在每个测试前创建新的测试环境
    keyManipulator = new TestableGroupCommitKeyManipulator(); // 创建可测试的组提交键操作器实例，用于测试中的键操作
  }

  @AfterEach // 在每个测试方法执行后执行此方法
  void tearDown() {} // 测试清理方法，当前为空，可根据需要添加资源释放逻辑

  @Test // 标记为测试方法
  void reserveNewSlot_WhenCurrentGroupDoesNotExist_ShouldCreateNewGroupAndReserveSlotInIt() { // 测试方法：当当前组不存在时，应该创建新组并在其中预留槽位
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例，泛型参数分别表示：父键、子键、槽键、槽值、发射值、等待值
        new GroupManager<>( // 实例化GroupManager，传入配置和键操作器
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 创建组提交配置：组大小2、延迟时间100ms、超时400ms、等待时间60000ms、超时检查间隔10ms
            keyManipulator); // 传入键操作器，用于键的生成和解析
    groupManager.setEmitter(emittable); // 设置发射器，用于实际提交数据
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程，用于处理组大小固定逻辑
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程，用于清理已完成的组

    // Act // 执行阶段：执行要测试的操作

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留新槽位并从完整键解析出键集合，child-key-1是子键
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", OPEN, slots:[Slot("child-key-1")]) // 正常组0000处于打开状态，包含一个槽位child-key-1

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(keys1.parentKey).isEqualTo("0000"); // 验证第一个槽位的父键是"0000"，说明槽位被分配到了新创建的组
  }

  @Test // 标记为测试方法
  void reserveNewSlot_WhenAvailableSlotsExistInCurrentGroup_ShouldReserveSlotInCurrentGroup() { // 测试方法：当当前组有可用槽位时，应该在当前组中预留槽位
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2，其他参数同上
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    // Act // 执行阶段：执行要测试的操作

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位，应该在同一个组中
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 正常组0000处于大小固定状态，包含两个槽位

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(keys1.parentKey).isEqualTo("0000"); // 验证第一个槽位的父键是"0000"
    assertThat(keys2.parentKey).isEqualTo("0000"); // 验证第二个槽位的父键也是"0000"，说明两个槽位在同一个组中
  }

  @Test // 标记为测试方法
  void reserveNewSlot_WhenCurrentGroupIsSizeFixed_ShouldCreateNewGroupAndReserveSlotInIt() { // 测试方法：当当前组已大小固定时，应该创建新组并在其中预留槽位
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    // Act // 执行阶段：执行要测试的操作

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位，此时组已满
    // Add slot-3. // 添加第三个槽位
    Keys<String, String, String> keys3 = // 获取第三个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-3")); // 预留第三个槽位，应该创建新组
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 第一个组已满
    // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")]) // 第二个组处于打开状态，包含第三个槽位

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(keys1.parentKey).isEqualTo("0000"); // 验证第一个槽位在组"0000"中
    assertThat(keys2.parentKey).isEqualTo("0000"); // 验证第二个槽位也在组"0000"中
    // The slot capacity is 2 and the 3rd slot must be in a new NormalGroup. // 槽位容量为2，第三个槽位必须在新的正常组中
    assertThat(keys3.parentKey).isEqualTo("0001"); // 验证第三个槽位在新的组"0001"中
  }

  @Test // 标记为测试方法
  void getGroup_GivenKeyForNormalGroup_ShouldReturnProperly() { // 测试方法：给定正常组的键时，应该正确返回对应的组
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位
    // Add slot-3. // 添加第三个槽位
    Keys<String, String, String> keys3 = // 获取第三个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-3")); // 预留第三个槽位，创建新组
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 第一个组已满
    // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")]) // 第二个组处于打开状态

    // Act // 执行阶段：通过键获取组
    Group<String, String, String, String, String, Integer> groupForKeys1 = // 获取第一个键对应的组
        groupManager.getGroup(keys1); // 通过keys1获取组
    Group<String, String, String, String, String, Integer> groupForKeys2 = // 获取第二个键对应的组
        groupManager.getGroup(keys2); // 通过keys2获取组
    Group<String, String, String, String, String, Integer> groupForKeys3 = // 获取第三个键对应的组
        groupManager.getGroup(keys3); // 通过keys3获取组

    // Assert // 断言阶段：验证获取的组是否符合预期
    assertThat(groupForKeys1).isInstanceOf(NormalGroup.class); // 验证第一个键对应的组是NormalGroup类型
    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 强制类型转换为NormalGroup
        (NormalGroup<String, String, String, String, String, Integer>) groupForKeys1; // 转换为正常组

    assertThat(groupForKeys3).isInstanceOf(NormalGroup.class); // 验证第三个键对应的组也是NormalGroup类型
    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey3 = // 强制类型转换为NormalGroup
        (NormalGroup<String, String, String, String, String, Integer>) groupForKeys3; // 转换为正常组

    // The first 2 NormalGroups are the same since the capacity is 2. // 前两个槽位在同一个正常组中，因为容量为2
    assertThat(normalGroupForKey1).isEqualTo(groupForKeys2); // 验证第一个键和第二个键对应的组是同一个
    // The 3rd slot must be in a new NormalGroup. // 第三个槽位必须在新的正常组中
    assertThat(normalGroupForKey1).isNotEqualTo(normalGroupForKey3); // 验证第一个键和第三个键对应的组不是同一个

    assertThat(normalGroupForKey1.parentKey()).isEqualTo("0000"); // 验证第一个组的父键是"0000"
    assertThat(normalGroupForKey1.isSizeFixed()).isTrue(); // 验证第一个组已大小固定
    assertThat(normalGroupForKey1.isReady()).isFalse(); // 验证第一个组未准备好（因为还有未完成的槽位）
    assertThat(normalGroupForKey3.parentKey()).isEqualTo("0001"); // 验证第三个组的父键是"0001"
    assertThat(normalGroupForKey3.isSizeFixed()).isFalse(); // 验证第三个组未大小固定（因为还在打开状态）
  }

  @Test // 标记为测试方法
  void getGroup_GivenKeyForDelayedGroup_ShouldReturnProperly() // 测试方法：给定延迟组的键时，应该正确返回对应的组
      throws ExecutionException, InterruptedException { // 声明可能抛出的异常：执行异常和中断异常
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池，用于异步执行任务

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 正常组已满

    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 获取第一个键对应的正常组
        (NormalGroup<String, String, String, String, String, Integer>) groupManager.getGroup(keys1); // 强制类型转换

    // Put a value to the slot to mark it as ready. // 向槽位放入值以标记为准备好
    Future<Boolean> future = // 创建Future对象，表示异步计算结果
        executorService.submit(() -> normalGroupForKey1.putValueToSlotAndWait("child-key-1", 42)); // 在线程池中提交任务，向第一个槽位放入值42并等待
    executorService.shutdown(); // 关闭线程池，不再接受新任务
    // Wait until the thread waits on the slot. // 等待线程在槽位上等待
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒

    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot(READY, "child-key-1"), Slot("child-key-2")]) // 第一个槽位已准备好

    assertThat(groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1)).isTrue(); // 将延迟槽位移动到延迟组，返回true表示成功
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", READY, slots:[Slot(READY, "child-key-1")]) // 正常组已准备好
    // - DelayedGroup("0000:child-key-2", SIZE-FIXED, slots:[Slot("child-key-2")]) // 延迟组包含第二个槽位

    // Act // 执行阶段：无显式操作，主要在断言阶段验证

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(future.get()).isTrue(); // 验证Future的结果为true，表示槽位操作成功

    assertThat(normalGroupForKey1.slots.size()).isEqualTo(1); // 验证正常组现在只有1个槽位（第二个槽位已移到延迟组）
    assertThat(normalGroupForKey1.isDone()).isTrue(); // 验证正常组已完成

    DelayedGroup<String, String, String, String, String, Integer> delayedGroupForKey2 = // 获取第二个键对应的延迟组
        (DelayedGroup<String, String, String, String, String, Integer>) // 强制类型转换为DelayedGroup
            groupManager.getGroup(keys2); // 通过keys2获取组
    assertThat(delayedGroupForKey2.isSizeFixed()).isTrue(); // 验证延迟组已大小固定
    assertThat(delayedGroupForKey2.isReady()).isFalse(); // 验证延迟组未准备好（因为槽位还未有值）
  }

  @Test // 标记为测试方法
  void removeGroupFromMap_GivenKeyForNormalGroup_ShouldRemoveThemProperly() { // 测试方法：给定正常组的键时，应该正确地从映射中移除组
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    groupManager.reserveNewSlot("child-key-2"); // 预留第二个槽位，不获取键
    // Add slot-3. // 添加第三个槽位
    Keys<String, String, String> keys3 = // 获取第三个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-3")); // 预留第三个槽位，创建新组
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 第一个组已满
    // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")]) // 第二个组处于打开状态

    // Act // 执行阶段：移除组并验证
    // Assert // 断言阶段：验证移除操作是否符合预期
    assertThat(groupManager.removeGroupFromMap(groupManager.getGroup(keys1))).isTrue(); // 验证从映射中移除第一个组成功
    assertThrows(GroupCommitConflictException.class, () -> groupManager.getGroup(keys1)); // 验证再次获取第一个组时抛出冲突异常
    assertThat(groupManager.removeGroupFromMap(groupManager.getGroup(keys3))).isTrue(); // 验证从映射中移除第三个组成功
    assertThrows(GroupCommitConflictException.class, () -> groupManager.getGroup(keys3)); // 验证再次获取第三个组时抛出冲突异常
  }

  @Test // 标记为测试方法
  void removeGroupFromMap_GivenKeyForDelayedGroup_ShouldRemoveThemProperly() // 测试方法：给定延迟组的键时，应该正确地从映射中移除组
      throws ExecutionException, InterruptedException { // 声明可能抛出的异常
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 正常组已满

    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 获取第一个键对应的正常组
        (NormalGroup<String, String, String, String, String, Integer>) groupManager.getGroup(keys1); // 强制类型转换

    // Put a value to the slot to mark the slot as ready. // 向槽位放入值以标记为准备好
    Future<Boolean> future = // 创建Future对象
        executorService.submit(() -> normalGroupForKey1.putValueToSlotAndWait("child-key-1", 42)); // 在线程池中提交任务，向第一个槽位放入值42并等待
    executorService.shutdown(); // 关闭线程池
    // Wait until the thread waits on the slot. // 等待线程在槽位上等待
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot(READY, "child-key-1"), Slot("child-key-2")]) // 第一个槽位已准备好

    assertThat(groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1)).isTrue(); // 将延迟槽位移动到延迟组
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", READY, slots:[Slot(READY, "child-key-1")]) // 正常组已准备好
    // - DelayedGroup("0000:child-key-2", SIZE-FIXED, slots:[Slot("child-key-2")]) // 延迟组包含第二个槽位

    Group<String, String, String, String, String, Integer> groupForKey2 = // 获取第二个键对应的组
        groupManager.getGroup(keys2); // 通过keys2获取组
    assertThat(groupForKey2).isInstanceOf(DelayedGroup.class); // 验证组是DelayedGroup类型
    assertThat(groupForKey2.isSizeFixed()).isTrue(); // 验证延迟组已大小固定
    assertThat(groupForKey2.isReady()).isFalse(); // 验证延迟组未准备好
    assertThat(groupForKey2.slots.size()).isEqualTo(1); // 验证延迟组有1个槽位
    assertThat(groupForKey2.slots.get("child-key-2")).isNotNull(); // 验证延迟组中存在child-key-2槽位

    // Act // 执行阶段：移除组
    // Assert // 断言阶段：验证移除操作是否符合预期
    assertThat(groupManager.removeGroupFromMap(groupForKey2)).isTrue(); // 验证从映射中移除延迟组成功
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", READY, slots:[Slot(READY, "child-key-1")]) // 只有正常组还存在

    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒
    // No groups are supposed to exist at this moment. // 此时应该没有组存在

    assertThat(future.get()).isTrue(); // 验证Future的结果为true
    assertThat(normalGroupForKey1.slots.size()).isEqualTo(1); // 验证正常组有1个槽位
    assertThat(normalGroupForKey1.isDone()).isTrue(); // 验证正常组已完成
  }

  @Test // 标记为测试方法
  void removeSlotFromGroup_GivenKeyForSlotInNormalGroup_ShouldRemoveSlotFromThemProperly() { // 测试方法：给定正常组中槽位的键时，应该正确地从组中移除槽位
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位
    // Add slot-3. // 添加第三个槽位
    Keys<String, String, String> keys3 = // 获取第三个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-3")); // 预留第三个槽位，创建新组
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 第一个组已满
    // - NormalGroup("0001", OPEN, slots:[Slot("child-key-3")]) // 第二个组处于打开状态

    Group<String, String, String, String, String, Integer> groupForKeys1 = // 获取第一个键对应的组
        groupManager.getGroup(keys1); // 通过keys1获取组
    Group<String, String, String, String, String, Integer> groupForKeys3 = // 获取第三个键对应的组
        groupManager.getGroup(keys3); // 通过keys3获取组

    // Act // 执行阶段：移除槽位
    // Assert // 断言阶段：验证移除操作是否符合预期
    assertThat(groupManager.removeSlotFromGroup(keys1)).isTrue(); // 验证从组中移除第一个槽位成功
    assertThat(groupForKeys1.isSizeFixed()).isTrue(); // 验证组仍然大小固定
    assertThat(groupForKeys1.isReady()).isFalse(); // 验证组未准备好
    assertThat(groupForKeys1.size()).isEqualTo(1); // 验证组现在有1个槽位
    assertThat(groupManager.removeSlotFromGroup(keys1)).isFalse(); // 验证再次移除第一个槽位失败（已移除）

    assertThat(groupManager.removeSlotFromGroup(keys2)).isTrue(); // 验证从组中移除第二个槽位成功
    assertThat(groupForKeys1.isDone()).isTrue(); // 验证组已完成（所有槽位已移除）
    assertThat(groupForKeys1.size()).isEqualTo(0); // 验证组现在有0个槽位
    assertThat(groupManager.removeSlotFromGroup(keys2)).isFalse(); // 验证再次移除第二个槽位失败（已移除）

    assertThat(groupManager.removeSlotFromGroup(keys3)).isTrue(); // 验证从组中移除第三个槽位成功
    assertThat(groupForKeys3.isDone()).isTrue(); // 验证组已完成
    assertThat(groupForKeys3.size()).isEqualTo(0); // 验证组现在有0个槽位
    assertThat(groupManager.removeSlotFromGroup(keys3)).isFalse(); // 验证再次移除第三个槽位失败（已移除）
  }

  @Test // 标记为测试方法
  void removeSlotFromGroup_GivenKeyForSlotInDelayedGroup_ShouldRemoveSlotFromThemProperly() // 测试方法：给定延迟组中槽位的键时，应该正确地从组中移除槽位
      throws ExecutionException, InterruptedException { // 声明可能抛出的异常
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位
    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 获取第一个键对应的正常组
        (NormalGroup<String, String, String, String, String, Integer>) groupManager.getGroup(keys1); // 强制类型转换
    Future<Boolean> future = // 创建Future对象
        executorService.submit(() -> normalGroupForKey1.putValueToSlotAndWait("child-key-1", 42)); // 在线程池中提交任务，向第一个槽位放入值42并等待
    executorService.shutdown(); // 关闭线程池
    // Wait until the thread waits on the slot. // 等待线程在槽位上等待
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot(READY, "child-key-1"), Slot("child-key-2")]) // 第一个槽位已准备好

    assertThat(groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1)).isTrue(); // 将延迟槽位移动到延迟组
    assertThat(normalGroupForKey1.slots.size()).isEqualTo(1); // 验证正常组现在有1个槽位
    assertThat(normalGroupForKey1.slots.get("child-key-1")).isNotNull(); // 验证正常组中存在child-key-1槽位
    assertThat(normalGroupForKey1.slots.get("child-key-2")).isNull(); // 验证正常组中不存在child-key-2槽位（已移到延迟组）
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", READY, slots:[Slot(READY, "child-key-1")]) // 正常组已准备好
    // - DelayedGroup("0000:child-key-2", SIZE-FIXED, slots:[Slot("child-key-2")]) // 延迟组包含第二个槽位
    Group<String, String, String, String, String, Integer> groupForKey2 = // 获取第二个键对应的组
        groupManager.getGroup(keys2); // 通过keys2获取组
    assertThat(groupForKey2).isInstanceOf(DelayedGroup.class); // 验证组是DelayedGroup类型
    assertThat(groupForKey2.isSizeFixed()).isTrue(); // 验证延迟组已大小固定
    assertThat(groupForKey2.isReady()).isFalse(); // 验证延迟组未准备好
    assertThat(groupForKey2.slots.size()).isEqualTo(1); // 验证延迟组有1个槽位
    assertThat(groupForKey2.slots.get("child-key-2")).isNotNull(); // 验证延迟组中存在child-key-2槽位

    // Act // 执行阶段：移除槽位
    // Assert // 断言阶段：验证移除操作是否符合预期
    assertThat(groupManager.removeSlotFromGroup(keys2)).isTrue(); // 验证从延迟组中移除第二个槽位成功
    assertThat(groupForKey2.isDone()).isTrue(); // 验证延迟组已完成
    assertThat(groupForKey2.slots.size()).isEqualTo(0); // 验证延迟组现在有0个槽位
    assertThat(groupForKey2.slots.get("child-key-2")).isNull(); // 验证延迟组中不存在child-key-2槽位（已移除）
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", READY, slots:[Slot(READY, "child-key-1")]) // 正常组已准备好
    // - DelayedGroup("0000:child-key-2", DONE, slots:[]) // 延迟组已完成，没有槽位

    assertThat(future.get()).isTrue(); // 验证Future的结果为true
    assertThat(normalGroupForKey1.isDone()).isTrue(); // 验证正常组已完成
  }

  @Test // 标记为测试方法
  void moveDelayedSlotToDelayedGroup_GivenKeyForOpenGroup_ShouldKeepThem() { // 测试方法：给定打开状态的组时，应该保持原样不移动
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", OPEN, slots:[Slot("child-key-1")]) // 正常组处于打开状态

    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 获取第一个键对应的正常组
        (NormalGroup<String, String, String, String, String, Integer>) groupManager.getGroup(keys1); // 强制类型转换

    // Act // 执行阶段：尝试移动延迟槽位
    boolean moved = groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1); // 尝试将延迟槽位移动到延迟组

    // Assert // 断言阶段：验证未移动
    assertThat(moved).isFalse(); // 验证移动失败（因为组处于打开状态）
    assertThat(normalGroupForKey1.slots.size()).isEqualTo(1); // 验证组仍然有1个槽位
    assertThat(normalGroupForKey1.isSizeFixed()).isFalse(); // 验证组仍然未大小固定
  }

  @Test // 标记为测试方法
  void moveDelayedSlotToDelayedGroup_GivenKeyForOpenGroupWithReadySlot_ShouldKeepThem() // 测试方法：给定打开状态的组且包含准备好槽位时，应该保持原样不移动
      throws ExecutionException, InterruptedException { // 声明可能抛出的异常
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(3, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为3
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    groupManager.reserveNewSlot("child-key-2"); // 预留第二个槽位，不获取键
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", OPEN, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 正常组处于打开状态

    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 获取第一个键对应的正常组
        (NormalGroup<String, String, String, String, String, Integer>) groupManager.getGroup(keys1); // 强制类型转换
    Future<Boolean> future = // 创建Future对象
        executorService.submit(() -> normalGroupForKey1.putValueToSlotAndWait("child-key-1", 42)); // 在线程池中提交任务，向第一个槽位放入值42并等待
    executorService.shutdown(); // 关闭线程池
    // Wait until the thread waits on the slot. // 等待线程在槽位上等待
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", OPEN, slots:[Slot(READY, "child-key-1"), Slot("child-key-2")]) // 第一个槽位已准备好

    // Act // 执行阶段：尝试移动延迟槽位
    // Assert // 断言阶段：验证未移动

    boolean moved = groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1); // 尝试将延迟槽位移动到延迟组
    assertThat(moved).isFalse(); // 验证移动失败（因为组处于打开状态）
    assertThat(normalGroupForKey1.slots.size()).isEqualTo(2); // 验证组仍然有2个槽位
    assertThat(normalGroupForKey1.isSizeFixed()).isFalse(); // 验证组仍然未大小固定

    // Size-fix the first group. // 固定第一个组的大小
    normalGroupForKey1.fixSize(); // 调用fixSize方法固定组大小
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot(READY, "child-key-1"), Slot("child-key-2")]) // 正常组已大小固定
    assertThat(normalGroupForKey1.isSizeFixed()).isTrue(); // 验证组已大小固定

    moved = groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1); // 再次尝试将延迟槽位移动到延迟组
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", READY, slots:[Slot(READY, "child-key-1")]) // 正常组已准备好
    // - DelayedGroup("0000:child-key-2", SIZE-FIXED, slots:[Slot("child-key-2")]) // 延迟组包含第二个槽位
    assertThat(moved).isTrue(); // 验证移动成功
    assertThat(normalGroupForKey1.slots.size()).isEqualTo(1); // 验证正常组现在有1个槽位
    assertThat(normalGroupForKey1.isReady()).isTrue(); // 验证正常组已准备好
    assertThat(future.get()).isTrue(); // 验证Future的结果为true
  }

  @Test // 标记为测试方法
  void // 测试方法开始
      moveDelayedSlotToDelayedGroup_GivenKeyForSizeFixedGroupWithAllNotReadySlots_ShouldKeepThem() { // 测试方法：给定大小固定的组且所有槽位都未准备好时，应该保持原样不移动
    // Arrange // 准备阶段：设置测试所需的初始条件
    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    groupManager.reserveNewSlot("child-key-2"); // 预留第二个槽位，不获取键
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot("child-key-1"), Slot("child-key-2")]) // 正常组已大小固定

    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 获取第一个键对应的正常组
        (NormalGroup<String, String, String, String, String, Integer>) groupManager.getGroup(keys1); // 强制类型转换

    // Act // 执行阶段：尝试移动延迟槽位
    boolean moved = groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1); // 尝试将延迟槽位移动到延迟组

    // Assert // 断言阶段：验证未移动
    assertThat(moved).isFalse(); // 验证移动失败（因为没有准备好的槽位）
    assertThat(normalGroupForKey1.slots.size()).isEqualTo(2); // 验证组仍然有2个槽位
    assertThat(normalGroupForKey1.isSizeFixed()).isTrue(); // 验证组仍然大小固定
  }

  @Test // 标记为测试方法
  void // 测试方法开始
      moveDelayedSlotToDelayedGroup_GivenKeyForSizeFixedGroupWithReadySlot_ShouldRemoveNotReadySlot() // 测试方法：给定大小固定的组且包含准备好槽位时，应该移除未准备好的槽位
          throws InterruptedException, ExecutionException { // 声明可能抛出的异常
    // Arrange // 准备阶段：设置测试所需的初始条件

    GroupManager<String, String, String, String, String, Integer> groupManager = // 创建GroupManager实例
        new GroupManager<>( // 实例化GroupManager
            new GroupCommitConfig(2, 100, 400, 60000, TIMEOUT_CHECK_INTERVAL_MILLIS), // 配置组大小为2
            keyManipulator); // 传入键操作器
    groupManager.setEmitter(emittable); // 设置发射器
    groupManager.setGroupSizeFixWorker(groupSizeFixWorker); // 设置组大小固定工作线程
    groupManager.setGroupCleanupWorker(groupCleanupWorker); // 设置组清理工作线程

    ExecutorService executorService = Executors.newCachedThreadPool(); // 创建缓存线程池

    // Add slot-1. // 添加第一个槽位
    Keys<String, String, String> keys1 = // 获取第一个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-1")); // 预留第一个槽位
    // Add slot-2. // 添加第二个槽位
    Keys<String, String, String> keys2 = // 获取第二个槽位的键集合
        keyManipulator.keysFromFullKey(groupManager.reserveNewSlot("child-key-2")); // 预留第二个槽位
    NormalGroup<String, String, String, String, String, Integer> normalGroupForKey1 = // 获取第一个键对应的正常组
        (NormalGroup<String, String, String, String, String, Integer>) groupManager.getGroup(keys1); // 强制类型转换
    Future<Boolean> future = // 创建Future对象
        executorService.submit(() -> normalGroupForKey1.putValueToSlotAndWait("child-key-1", 42)); // 在线程池中提交任务，向第一个槽位放入值42并等待
    executorService.shutdown(); // 关闭线程池
    // Wait until the thread waits on the slot. // 等待线程在槽位上等待
    Uninterruptibles.sleepUninterruptibly(500, TimeUnit.MILLISECONDS); // 不可中断地睡眠500毫秒
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot(READY, "child-key-1"), Slot("child-key-2")]) // 第一个槽位已准备好

    // Act // 执行阶段：移动延迟槽位
    boolean moved = groupManager.moveDelayedSlotToDelayedGroup(normalGroupForKey1); // 将延迟槽位移动到延迟组
    // These groups are supposed to exist at this moment. // 此时应该存在的组
    // - NormalGroup("0000", SIZE-FIXED, slots:[Slot(READY, "child-key-1")]) // 正常组包含准备好的槽位
    // - DelayedGroup("0000:child-key-2", slots:[Slot("child-key-2")]) // 延迟组包含未准备好的槽位

    // Assert // 断言阶段：验证移动操作是否符合预期
    assertThat(future.get()).isTrue(); // 验证Future的结果为true

    assertThat(moved).isTrue(); // 验证移动成功
    assertThat(normalGroupForKey1.slots.size()).isEqualTo(1); // 验证正常组现在有1个槽位
    assertThat(normalGroupForKey1.isDone()).isTrue(); // 验证正常组已完成

    DelayedGroup<String, String, String, String, String, Integer> delayedGroupForKey2 = // 获取第二个键对应的延迟组
        (DelayedGroup<String, String, String, String, String, Integer>) // 强制类型转换为DelayedGroup
            groupManager.getGroup(keys2); // 通过keys2获取组
    assertThat(delayedGroupForKey2.isSizeFixed()).isTrue(); // 验证延迟组已大小固定
    assertThat(delayedGroupForKey2.isReady()).isFalse(); // 验证延迟组未准备好
  }
}