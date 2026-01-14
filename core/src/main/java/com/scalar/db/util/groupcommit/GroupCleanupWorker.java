package com.scalar.db.util.groupcommit;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// A worker manages Group instances to removes completed ones.
@ThreadSafe // 标记该类为线程安全的,允许多个线程同时访问该类的实例
class GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 组清理工作器类,负责管理Group实例并移除已完成的组,继承自BackgroundWorker后台工作器基类,使用泛型参数支持不同的键类型和值类型
    extends BackgroundWorker<
        Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> { // 继承后台工作器基类,处理Group类型的任务队列
  private static final Logger logger = LoggerFactory.getLogger(GroupCleanupWorker.class); // 日志记录器,用于记录组清理过程中的警告和错误信息
  private final GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 组管理器引用,用于执行组的移除和状态更新操作
      groupManager; // 组管理器实例,维护所有活跃的Group对象,提供组的注册、移除和查询功能

  GroupCleanupWorker( // 构造函数,初始化组清理工作器,设置工作器标签、队列检查间隔和组管理器
      String label, // 工作器标签,用于标识该工作器实例,便于日志追踪和调试
      long queueCheckIntervalInMillis, // 队列检查间隔(毫秒),指定后台线程检查任务队列的频率
      GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 组管理器实例,用于管理所有组的生命周期
          groupManager) { // 组管理器参数,将在构造过程中赋值给成员变量
    super( // 调用父类BackgroundWorker的构造函数,初始化后台工作器的基本配置
        label + "-group-commit-group-cleanup", // 构造工作器名称,在标签后添加"-group-commit-group-cleanup"后缀以标识其功能
        queueCheckIntervalInMillis, // 传递队列检查间隔给父类,控制后台线程的轮询频率
        // It's likely an item at the head stays not-done for a long time.
        RetryMode.RE_ENQUEUE); // 设置重试模式为RE_ENQUEUE,表示未完成的项目会被重新加入队列末尾,避免阻塞队列头部
    this.groupManager = groupManager; // 将传入的组管理器引用保存到成员变量中,供后续处理使用
  }

  @Override // 重写父类方法,创建任务队列
  BlockingQueue<Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> // 返回阻塞队列类型,用于存储待处理的Group对象
      createQueue() { // 创建任务队列方法,实例化用于存放待清理组的队列
    // Use a normal queue because:
    // - The timeout of the queued groups is large since it's for "just in case"
    // - In most cases a queued group gets DONE before it's timed-out
    // - Therefore, scanning all the queued groups repeatedly without considering the timeout order
    //   is necessary
    return new LinkedBlockingQueue<>(); // 返回链表实现的阻塞队列,选择普通队列而非优先级队列的原因:1)组超时时间较长(仅作为兜底机制);2)大多数组会在超时前完成;3)需要反复扫描所有队列中的组,不考虑超时顺序
  }

  @Override // 重写父类方法,处理单个组项
  boolean processItem( // 处理单个组项的方法,返回布尔值表示是否应该从队列中移除该项目
      Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> group) { // 待处理的Group对象,包含该组的所有状态和元数据
    if (group.oldGroupAbortTimeoutAtMillis() < System.currentTimeMillis()) { // 检查组的旧组中止超时时间是否已过期,如果当前时间超过超时时间,说明该组已长时间未完成
      groupManager.removeGroupFromMap(group); // 从组管理器的映射中移除该组,释放资源并停止对该组的跟踪
      group.abort(); // 中止该组的处理,取消所有相关的异步操作和资源占用
      // Should remove the item.
      return true; // 返回true表示该组已处理完成,应该从队列中移除
    }

    // Groups don't have chance to update the status from READY to DONE since the condition is
    // satisfied after all the clients get the result lazily. Therefore, update the status here.
    group.updateStatus(); // 更新组的当前状态,因为组可能没有机会从READY状态更新到DONE状态(条件在所有客户端延迟获取结果后才满足),所以需要在此处主动更新状态
    if (group.isDone()) { // 检查组是否已完成处理,包括所有子任务都已成功执行或中止
      if (!groupManager.removeGroupFromMap(group)) { // 尝试从组管理器的映射中移除该组,如果移除失败(可能已被其他线程移除)则记录警告
        logger.warn("Failed to remove the group from the group map. Group:{}", group); // 记录警告日志,提示组映射移除失败,包含组对象信息用于调试
      }
      // The group is removed from the group map. Should remove it.
      return true; // 返回true表示该组已完成并已从组映射中移除,应该从队列中移除
    }
    // Should not remove the item.
    return false; // 返回false表示该组尚未完成,应该保留在队列中等待下次处理
  }
}
