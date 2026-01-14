package com.scalar.db.util.groupcommit; // 分组提交工具包，用于管理批量提交的组和槽位

import static com.google.common.base.Preconditions.checkNotNull; // 静态导入Preconditions.checkNotNull方法用于参数校验

import com.google.common.annotations.VisibleForTesting; // Google注解，标记测试可见的方法或字段
import com.google.errorprone.annotations.ThreadSafe; // Error Prone注解，标记线程安全的类
import com.google.errorprone.annotations.concurrent.LazyInit; // Error Prone注解，标记延迟初始化的字段
import com.scalar.db.util.groupcommit.GroupCommitKeyManipulator.Keys; // 导入键操作器的Keys内部类
import java.util.HashMap; // 导入HashMap用于存储组和槽位的映射关系
import java.util.List; // 导入List接口用于处理槽位列表
import java.util.Map; // 导入Map接口用于存储键值对
import java.util.concurrent.locks.StampedLock; // 导入StampedLock用于高性能读写锁
import javax.annotation.Nullable; // 导入Nullable注解标记可为空的字段
import org.slf4j.Logger; // 导入SLF4J Logger接口用于日志记录
import org.slf4j.LoggerFactory; // 导入LoggerFactory用于创建Logger实例

@ThreadSafe // 标记此类为线程安全的，支持多线程并发访问
class GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> { // 组管理器，负责管理NormalGroup和DelayedGroup两种类型的组，使用泛型支持多种键类型和值类型
  private static final Logger logger = LoggerFactory.getLogger(GroupManager.class); // 创建日志记录器用于记录组管理器的运行状态

  // Groups
  @Nullable // 当前组可能为空，使用Nullable注解标记
  private NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 当前活跃的普通组，用于接收新的槽位预留请求
      currentGroup; // 当前组的引用，当组达到大小限制时会创建新的当前组
  // Note: Using ConcurrentHashMap results in less performance.
  @VisibleForTesting // 标记为测试可见，方便单元测试访问
  protected final Map< // 普通组映射表，使用父键作为索引存储所有活跃的普通组
          PARENT_KEY, // 父键类型，用于标识组
          NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> // 普通组类型，包含多个槽位
      normalGroupMap = new HashMap<>(); // 使用HashMap而非ConcurrentHashMap以获得更好的性能，配合StampedLock实现线程安全

  @VisibleForTesting // 标记为测试可见，方便单元测试访问
  protected final Map< // 延迟组映射表，使用完整键作为索引存储所有延迟组
          FULL_KEY, // 完整键类型，包含父键和子键
          DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> // 延迟组类型，用于处理未就绪的槽位
      delayedGroupMap = new HashMap<>(); // 使用HashMap存储延迟组，配合StampedLock实现线程安全

  // Only this class uses this type of lock since the class can be heavy hotspot and StampedLock has
  // basically better performance than `synchronized` keyword.
  private final StampedLock lock = new StampedLock(); // 使用StampedLock实现高性能的读写锁，比synchronized关键字性能更好

  // Background workers
  @LazyInit // 延迟初始化注解，只有在需要时才创建工作线程
  private GroupSizeFixWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 组大小固定工作线程，负责监控和固定组的大小
      groupSizeFixWorker; // 后台工作线程，用于将普通组标记为大小固定状态

  @LazyInit // 延迟初始化注解，只有在需要时才创建工作线程
  private GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 组清理工作线程，负责清理已完成的组和槽位
      groupCleanupWorker; // 后台工作线程，用于清理已完成的延迟组和槽位

  // Custom operations injected by the client
  private final GroupCommitKeyManipulator< // 键操作器，由客户端注入，用于处理键的生成和转换
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY> // 泛型参数定义了各种键的类型
      keyManipulator; // 键操作器实例，提供键的生成、转换和比较功能
  @LazyInit private Emittable<EMIT_PARENT_KEY, EMIT_FULL_KEY, V> emitter; // 延迟初始化的发射器，用于实际执行批量提交操作

  private final GroupCommitConfig config; // 组提交配置，包含组大小、超时时间等配置参数

  GroupManager( // 构造函数，创建组管理器实例
      GroupCommitConfig config, // 组提交配置对象
      GroupCommitKeyManipulator<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY> // 键操作器对象
          keyManipulator) { // 构造函数参数结束
    this.keyManipulator = keyManipulator; // 保存键操作器引用
    this.config = config; // 保存配置对象引用
  }

  void setGroupSizeFixWorker( // 设置组大小固定工作线程
      GroupSizeFixWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 工作线程类型
          groupSizeFixWorker) { // 工作线程参数
    this.groupSizeFixWorker = groupSizeFixWorker; // 保存工作线程引用
  }

  void setGroupCleanupWorker( // 设置组清理工作线程
      GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 工作线程类型
          groupCleanupWorker) { // 工作线程参数
    this.groupCleanupWorker = groupCleanupWorker; // 保存工作线程引用
  }

  // Reserves a new slot in the current NormalGroup. A new NormalGroup will be created and
  // registered to `normalGroupMap` if the current NormalGroup is already size-fixed.
  //
  // If it returns null, the Group is already size-fixed and a retry is needed.
  @Nullable // 返回值可能为空
  FULL_KEY reserveNewSlot(CHILD_KEY childKey) { // 在当前普通组中预留新槽位，如果当前组已固定大小则创建新组
    long stamp = lock.writeLock(); // 获取写锁，确保线程安全
    try { // 尝试执行组创建逻辑
      if (currentGroup == null || currentGroup.isSizeFixed()) { // 检查当前组是否为空或已固定大小
        currentGroup = new NormalGroup<>(config, emitter, keyManipulator); // 创建新的普通组
        groupSizeFixWorker.add(currentGroup); // 将新组添加到大小固定工作线程的监控队列
        normalGroupMap.put(currentGroup.parentKey(), currentGroup); // 将新组注册到普通组映射表
      }
    } finally { // 无论是否成功都要释放锁
      lock.unlockWrite(stamp); // 释放写锁
    }
    return currentGroup.reserveNewSlot(childKey); // 在当前组中预留新槽位并返回完整键
  }

  // Gets the corresponding group associated with the given key.
  Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> getGroup( // 根据键获取对应的组
      Keys<PARENT_KEY, CHILD_KEY, FULL_KEY> keys) throws GroupCommitException { // 键对象，包含父键、子键和完整键
    long stamp = lock.writeLock(); // 获取写锁，确保线程安全
    try { // 尝试查找组
      // This order of checking `delayedGroupMap` and `normalGroupMap` is important since looking up
      // with the parent key in `normalGroupMap` would return the NormalGroup even if the target
      // slot is already moved from the NormalGroup to the DelayedGroup. So, checking
      // `delayedGroupMap` first is necessary.
      DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 先检查延迟组映射表，因为目标槽位可能已经从普通组移动到延迟组
          delayedGroup = delayedGroupMap.get(keys.fullKey); // 使用完整键查找延迟组
      if (delayedGroup != null) { // 如果找到延迟组
        return delayedGroup; // 返回延迟组
      }

      NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> normalGroup = // 如果延迟组中未找到，再检查普通组映射表
          normalGroupMap.get(keys.parentKey); // 使用父键查找普通组
      if (normalGroup != null) { // 如果找到普通组
        return normalGroup; // 返回普通组
      }
    } finally { // 无论是否找到都要释放锁
      lock.unlockWrite(stamp); // 释放写锁
    }

    throw new GroupCommitConflictException( // 如果两个映射表中都未找到组，抛出组提交冲突异常
        "The group for the reserved value slot has already been removed. Keys:" + keys); // 异常消息，说明组已被移除
  }

  // Remove the specified group from group map.
  boolean removeGroupFromMap( // 从组映射表中移除指定的组
      Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> group) { // 要移除的组对象
    long stamp = lock.writeLock(); // 获取写锁，确保线程安全
    try { // 尝试移除组
      if (group instanceof NormalGroup) { // 判断组类型是否为普通组
        NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 强制转换为普通组类型
            normalGroup = // 转换后的普通组对象
                (NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>) // 类型转换
                    group; // 原始组对象
        return normalGroupMap.remove(normalGroup.parentKey()) != null; // 从普通组映射表中移除组并返回是否成功
      } else { // 如果不是普通组
        assert group instanceof DelayedGroup; // 断言组类型为延迟组
        DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 强制转换为延迟组类型
            delayedGroup = // 转换后的延迟组对象
                (DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>) // 类型转换
                    group; // 原始组对象
        return delayedGroupMap.remove(delayedGroup.fullKey()) != null; // 从延迟组映射表中移除组并返回是否成功
      }
    } finally { // 无论是否成功都要释放锁
      lock.unlockWrite(stamp); // 释放写锁
    }
  }

  // Remove the specified slot from the associated group.
  boolean removeSlotFromGroup(Keys<PARENT_KEY, CHILD_KEY, FULL_KEY> keys) { // 从关联的组中移除指定的槽位
    long stamp = lock.writeLock(); // 获取写锁，确保线程安全
    try { // 尝试移除槽位
      boolean removed = false; // 标记是否成功移除槽位

      DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 先从延迟组映射表中查找组
          delayedGroup = delayedGroupMap.get(keys.fullKey); // 使用完整键查找延迟组
      if (delayedGroup != null) { // 如果找到延迟组
        removed = delayedGroup.removeSlot(keys.childKey); // 从延迟组中移除槽位
      }

      NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> normalGroup = // 再从普通组映射表中查找组
          normalGroupMap.get(keys.parentKey); // 使用父键查找普通组
      if (normalGroup != null) { // 如果找到普通组
        removed = normalGroup.removeSlot(keys.childKey) || removed; // 从普通组中移除槽位并更新移除状态
      }

      return removed; // 返回是否成功移除槽位
    } finally { // 无论是否成功都要释放锁
      lock.unlockWrite(stamp); // 释放写锁
    }
  }

  // Moves delayed slots from the NormalGroup to a new DelayedGroup so that the NormalGroup can be
  // ready. The new one is also
  // registered to the group map and the cleanup queue.
  //
  // Returns true if any delayed slot is moved, false otherwise.
  boolean moveDelayedSlotToDelayedGroup( // 将延迟槽位从普通组移动到新的延迟组，使普通组可以就绪
      NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> normalGroup) { // 普通组对象
    long stamp = lock.writeLock(); // 获取写锁，确保线程安全
    try { // 尝试移动延迟槽位
      // TODO: NormalGroup.removeNotReadySlots() calls updateStatus() potentially resulting in
      //       delegateEmitTaskToWaiter(). Maybe it should be called outside the lock.

      // Remove delayed tasks from the NormalGroup so that it can be ready.
      List<Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> notReadySlots = // 从普通组中移除未就绪的槽位
          normalGroup.removeNotReadySlots(); // 调用普通组的移除方法
      if (notReadySlots == null) { // 如果没有未就绪的槽位
        normalGroup.updateDelayedSlotMoveTimeoutAt(); // 更新延迟槽位移动超时时间
        logger.debug( // 记录调试日志
            "This group isn't needed to remove slots. Updated the timeout. Group: {}", normalGroup); // 日志消息
        return false; // 返回false表示没有移动任何槽位
      }
      for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> notReadySlot : // 遍历所有未就绪的槽位
          notReadySlots) { // 槽位列表
        // Create a new DelayedGroup
        FULL_KEY fullKey = notReadySlot.fullKey(); // 获取槽位的完整键
        DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 创建新的延迟组
            delayedGroup = new DelayedGroup<>(config, fullKey, emitter, keyManipulator); // 使用配置、完整键、发射器和键操作器创建延迟组

        // Set the slot stored in the NormalGroup into the new DelayedGroup.
        // Internally delegate the emit-task to the client thread.
        checkNotNull(delayedGroup.reserveNewSlot(notReadySlot)); // 将槽位预留到延迟组中，内部会将发射任务委托给客户端线程

        // Register the new DelayedGroup to the map and cleanup queue.
        DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> old = // 将延迟组注册到延迟组映射表
            delayedGroupMap.put(fullKey, delayedGroup); // 使用完整键作为索引
        if (old != null) { // 如果映射表中已存在相同键的组
          throw new AssertionError( // 抛出断言错误
              String.format( // 格式化错误消息
                  "The slow group value map already has the same key group. Old group: %s, Group: %s", // 错误消息模板
                  old, normalGroup)); // 旧组和新组信息
        }

        // This must be after reserving a slot since GroupCleanupWorker might call `updateState()`
        // on the newly created DelayedGroup and let it size-fixed.
        groupCleanupWorker.add(delayedGroup); // 将延迟组添加到清理工作线程的队列
      }
    } finally { // 无论是否成功都要释放锁
      lock.unlockWrite(stamp); // 释放写锁
    }

    return true; // 返回true表示成功移动了延迟槽位
  }

  void setEmitter(Emittable<EMIT_PARENT_KEY, EMIT_FULL_KEY, V> emitter) { // 设置发射器，用于实际执行批量提交操作
    this.emitter = emitter; // 保存发射器引用
  }

  int sizeOfNormalGroupMap() { // 获取普通组映射表的大小
    return normalGroupMap.size(); // 返回普通组映射表中组的数量
  }

  int sizeOfDelayedGroupMap() { // 获取延迟组映射表的大小
    return delayedGroupMap.size(); // 返回延迟组映射表中组的数量
  }
}
