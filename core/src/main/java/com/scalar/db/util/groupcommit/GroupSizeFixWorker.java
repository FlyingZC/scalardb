package com.scalar.db.util.groupcommit; // 声明包名，该类位于groupcommit工具包中

import java.util.concurrent.BlockingQueue; // 导入阻塞队列接口，用于线程安全的队列操作
import java.util.concurrent.LinkedBlockingQueue; // 导入链式阻塞队列实现类，提供线程安全的FIFO队列
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，用于标记类为线程安全的

// A worker manages NormalGroup instances to size-fix timed-out groups and pass them to
// DelayedSlotMoveWorker. // 工作线程负责管理NormalGroup实例，对超时的组执行大小固定操作，并将它们传递给DelayedSlotMoveWorker
// Ready NormalGroup is passed to GroupCleanupWorker. // 就绪的NormalGroup会被传递给GroupCleanupWorker进行清理
@ThreadSafe // 标记该类为线程安全的类
class GroupSizeFixWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 泛型类定义，用于处理分组提交的键值类型，管理NormalGroup的大小固定工作
    extends BackgroundWorker< // 继承自BackgroundWorker后台工作线程基类
        NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> { // 指定处理的类型为NormalGroup，包含多种键值类型和值类型
  private final DelayedSlotMoveWorker< // 延迟槽移动工作线程，负责处理延迟的槽位移动操作
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 泛型参数，定义了父键、子键、完整键、发射父键、发射完整键和值的类型
      delayedSlotMoveWorker; // 成员变量，持有延迟槽移动工作线程的引用，用于后续协作
  private final GroupCleanupWorker< // 组清理工作线程，负责清理已经完成或超时的分组
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 泛型参数，与DelayedSlotMoveWorker保持一致的类型定义
      groupCleanupWorker; // 成员变量，持有组清理工作线程的引用，用于后续协作

  GroupSizeFixWorker( // 构造方法，初始化GroupSizeFixWorker工作线程
      String label, // 参数：工作线程的标签，用于标识和日志记录
      long queueCheckIntervalInMillis, // 参数：队列检查间隔时间（毫秒），定义工作线程检查队列的频率
      DelayedSlotMoveWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 参数：延迟槽移动工作线程实例
          delayedSlotMoveWorker, // 参数名：延迟槽移动工作线程
      GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 参数：组清理工作线程实例
          groupCleanupWorker) { // 参数名：组清理工作线程
    super( // 调用父类BackgroundWorker的构造方法
        label + "-group-commit-normal-group-size-fix", // 生成完整的工作线程标签，用于标识该工作线程
        queueCheckIntervalInMillis, // 传递队列检查间隔时间
        RetryMode.KEEP_AT_HEAD); // 设置重试模式为保持在队列头部，失败时重试
    this.delayedSlotMoveWorker = delayedSlotMoveWorker; // 保存延迟槽移动工作线程的引用到成员变量
    this.groupCleanupWorker = groupCleanupWorker; // 保存组清理工作线程的引用到成员变量
  }

  private void enqueueItemToNextQueue( // 私有方法，将NormalGroup项添加到下一个队列中
      NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> normalGroup) { // 参数：要处理的NormalGroup实例
    if (normalGroup.isReady()) { // 检查NormalGroup是否已经就绪（可以立即提交）
      groupCleanupWorker.add(normalGroup); // 如果就绪，添加到组清理工作线程的队列中进行清理
    } else { // 如果未就绪
      delayedSlotMoveWorker.add(normalGroup); // 添加到延迟槽移动工作线程的队列中，进行延迟处理
    }
  }

  @Override // 重写父类方法
  BlockingQueue<NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> // 返回类型：阻塞队列，存储NormalGroup实例
      createQueue() { // 方法：创建工作线程使用的队列
    // Use a normal queue because: // 使用普通队列的原因：
    // - Queued groups are removed once processed, without being re-enqueued // - 队列中的组一旦被处理就会被移除，不会重新入队
    // - No need for a priority queue since the order of queued groups is basically consistent with // - 不需要优先队列，因为队列中组的顺序基本与超时顺序一致
    //   the timeout order //   （超时顺序）
    return new LinkedBlockingQueue<>(); // 返回一个新的链式阻塞队列实例
  }

  @Override // 重写父类方法
  boolean processItem( // 方法：处理队列中的单个NormalGroup项
      NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> normalGroup) { // 参数：要处理的NormalGroup实例
    // Size-fix the group if needed. // 如果需要，对组执行大小固定操作
    if (normalGroup.isSizeFixed()) { // 检查NormalGroup的大小是否已经固定
      enqueueItemToNextQueue(normalGroup); // 如果已固定，将其传递到下一个队列
      // It's already size-fixed. Should remove the item. // 大小已经固定，应该从队列中移除该项
      return true; // 返回true表示该项应该被移除
    }

    long now = System.currentTimeMillis(); // 获取当前时间戳（毫秒）
    if (normalGroup.groupSizeFixTimeoutAtMillis() < now) { // 检查NormalGroup的大小固定超时时间是否已过
      // Expired. Fix the size. // 已超时，执行大小固定操作
      normalGroup.fixSize(); // 调用NormalGroup的fixSize方法固定组的大小

      enqueueItemToNextQueue(normalGroup); // 将处理后的NormalGroup传递到下一个队列

      // Should remove the item. // 应该从队列中移除该项
      return true; // 返回true表示该项应该被移除
    }

    // Should not remove the item. // 不应该从队列中移除该项
    return false; // 返回false表示该项应该保留在队列中继续等待
  }
} // 类定义结束