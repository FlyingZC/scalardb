package com.scalar.db.util.groupcommit;

import java.util.Comparator;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;
import javax.annotation.concurrent.ThreadSafe;

// A worker manages NormalGroup instances to move delayed slots to a new DelayedGroup. // 一个工作线程管理NormalGroup实例，将延迟的槽位移动到新的DelayedGroup中
// Ready NormalGroup is passed to GroupCleanupWorker. // 准备就绪的NormalGroup会被传递给GroupCleanupWorker
@ThreadSafe
class DelayedSlotMoveWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 延迟槽位移动工作线程，负责将NormalGroup中的延迟槽位移动到DelayedGroup，使NormalGroup能够准备就绪，支持泛型参数以适配不同的键类型和值类型
    extends BackgroundWorker<
        NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> { // 继承自BackgroundWorker，处理NormalGroup类型的队列项
  private final GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 组管理器，负责管理所有组的生命周期、槽位移动和组状态转换
      groupManager; // 组管理器实例，提供组的创建、查找、移除以及槽位在组间移动的核心功能
  private final GroupCleanupWorker< // 组清理工作线程，负责处理已经准备就绪的组
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 支持与DelayedSlotMoveWorker相同的泛型参数
      groupCleanupWorker; // 组清理工作线程实例，接收已经准备就绪的NormalGroup并进行最终处理

  DelayedSlotMoveWorker( // 构造函数，初始化延迟槽位移动工作线程
      String label, // 工作线程的标签，用于标识和日志记录
      long queueCheckIntervalInMillis, // 队列检查间隔时间（毫秒），控制工作线程检查队列的频率
      GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> groupManager, // 组管理器实例，用于执行组的操作
      GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 组清理工作线程实例，用于传递准备就绪的组
          groupCleanupWorker) { // 构造函数参数定义完成
    super( // 调用父类BackgroundWorker的构造函数
        label + "-group-commit-delayed-slot-move", // 生成工作线程的完整名称，包含标签和功能描述
        queueCheckIntervalInMillis, // 传递队列检查间隔时间
        // Enqueued items of this worker can be out of order since `delayedSlotMoveTimeoutAt` would // 该工作线程的队列项可能会乱序，因为delayedSlotMoveTimeoutAt可能会被更新
        // be updated. // 延迟槽位移动超时时间可能被动态更新，导致队列项的优先级发生变化
        RetryMode.RE_ENQUEUE); // 使用重新入队模式，允许处理未完成的项重新进入队列等待下次处理
    this.groupManager = groupManager; // 保存组管理器引用，用于后续的组操作
    this.groupCleanupWorker = groupCleanupWorker; // 保存组清理工作线程引用，用于传递准备就绪的组
  } // 构造函数结束

  @Override // 重写父类方法，创建优先级阻塞队列
  BlockingQueue<NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> // 返回一个阻塞队列，用于存储待处理的NormalGroup
      createQueue() { // 创建队列方法，定义工作线程使用的队列类型和排序规则
    // Use a priority queue to prioritize groups based on their timeout values, processing groups // 使用优先级队列根据超时值对组进行排序，优先处理超时值较小的组
    // with smaller timeout values first. // 确保最接近超时的组能够优先被处理，提高响应速度
    return new PriorityBlockingQueue<>( // 返回一个优先级阻塞队列实例
        64, // 初始容量为64，可根据需要自动扩容
        Comparator.comparingLong(NormalGroup::delayedSlotMoveTimeoutAtMillis)); // 比较器基于延迟槽位移动超时时间进行排序，超时时间越小的优先级越高
  } // 创建队列方法结束

  @Override // 重写父类方法，处理单个NormalGroup项
  boolean processItem( // 处理队列中的单个NormalGroup项，返回是否应该从队列中移除该项
      NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> normalGroup) { // 待处理的NormalGroup实例
    if (normalGroup.isReady()) { // 检查NormalGroup是否已经准备就绪
      groupCleanupWorker.add(normalGroup); // 如果准备就绪，将组添加到组清理工作线程的队列中
      // Already ready. Should remove the item. // 已经准备就绪，应该从队列中移除该项
      return true; // 返回true表示该项已完成处理，应该从队列中移除
    } // if语句结束

    long currentTimeMillis = System.currentTimeMillis(); // 获取当前系统时间（毫秒），用于超时判断

    if (normalGroup.oldGroupAbortTimeoutAtMillis() < currentTimeMillis) { // 检查旧组中止超时时间是否已到
      // This garbage collection is needed considering the following case: // 这种垃圾回收机制是必要的，考虑以下场景：
      // - There are two slots S-1 and S-2 in Group-A // Group-A中有两个槽位S-1和S-2
      // - The both clients of the slots failed to remove the slots after failures // 两个槽位的客户端在失败后都未能移除槽位
      // - The garbage slots will remain forever // 垃圾槽位将永远存在，造成内存泄漏
      // // 场景描述结束
      // The garbage collection is only needed in this worker since: // 垃圾回收机制只在这个工作线程中是必要的，因为：
      // - GroupSizeFixWorker manages only OPEN groups which will be eventually passed to // GroupSizeFixWorker只管理OPEN状态的组，这些组最终会被传递给
      //   DelayedSlotMoveWorker // DelayedSlotMoveWorker进行处理
      // - GroupCleanupWorker manages only READY groups whose client threads are already waiting // GroupCleanupWorker只管理READY状态的组，这些组的客户端线程已经在等待
      //   until the group is emitted // 直到组被发出
      groupManager.removeGroupFromMap(normalGroup); // 从组管理器的映射中移除该组，释放资源
      normalGroup.abort(); // 中止该组的所有操作，清理资源
      // Should remove the item. // 应该从队列中移除该项
      return true; // 返回true表示该项已完成处理，应该从队列中移除
    } // if语句结束

    if (normalGroup.delayedSlotMoveTimeoutAtMillis() < currentTimeMillis) { // 检查延迟槽位移动超时时间是否已到
      // Move delayed slots to a DelayedGroup so that the NormalGroup can be ready. // 将延迟的槽位移动到DelayedGroup中，使NormalGroup能够准备就绪
      boolean movedDelayedSlots = groupManager.moveDelayedSlotToDelayedGroup(normalGroup); // 调用组管理器将延迟槽位移动到DelayedGroup，返回是否成功移动了延迟槽位
      // The status of the group may have changed // 组的状态可能已经发生变化
      if (normalGroup.isReady()) { // 再次检查NormalGroup是否已经准备就绪
        groupCleanupWorker.add(normalGroup); // 如果准备就绪，将组添加到组清理工作线程的队列中
        // Already ready. Should remove the item. // 已经准备就绪，应该从队列中移除该项
        return true; // 返回true表示该项已完成处理，应该从队列中移除
      } // if语句结束

      // If this is true, it means all delayed slots are moved and the normal group must be ready. // 如果这个断言为true，意味着所有延迟槽位都被移动了，normal组必须已经准备就绪
      assert !movedDelayedSlots; // 断言没有移动延迟槽位，如果移动了延迟槽位但组仍未准备就绪，说明存在逻辑错误
    } // if语句结束

    // Should not remove the item. // 不应该从队列中移除该项，因为组还未准备就绪且未超时
    return false; // 返回false表示该项未完成处理，应该保留在队列中等待下次处理
  } // 处理项方法结束
} // 类定义结束