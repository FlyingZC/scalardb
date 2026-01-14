package com.scalar.db.util.groupcommit;

import com.google.common.base.MoreObjects;
import com.google.common.base.Objects;
import com.scalar.db.util.ThrowableRunnable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// A group for multiple slots that will be group-committed at once. // 这是一个用于批量提交的普通组，包含多个槽位，将一次性进行组提交操作
@ThreadSafe
class NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
    extends Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> { // 普通组类，继承自Group基类，管理多个槽位的批量提交，使用泛型参数支持不同的键类型和值类型
  private static final Logger logger = LoggerFactory.getLogger(NormalGroup.class); // 日志记录器，用于记录组提交过程中的关键事件和调试信息

  private final PARENT_KEY parentKey; // 父键，用于标识该组，所有槽位共享同一个父键，是组提交的核心标识
  private final int delayedSlotMoveTimeoutMillis; // 延迟槽位移动超时时间（毫秒），当槽位未准备好时，允许延迟移动到延迟组的超时阈值
  private final long groupSizeFixTimeoutAtMillis; // 组大小固定超时时间戳（毫秒），超过此时间后组大小将被固定，不再接受新槽位
  private final AtomicLong delayedSlotMoveTimeoutAtMillis = new AtomicLong(); // 延迟槽位移动超时时间戳（原子长整型），记录当前延迟移动的截止时间，支持并发访问

  NormalGroup(
      GroupCommitConfig config,
      Emittable<EMIT_PARENT_KEY, EMIT_FULL_KEY, V> emitter,
      GroupCommitKeyManipulator<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY>
          keyManipulator) { // 构造函数，初始化普通组，接收组提交配置、发射器接口和键操作器
    super(emitter, keyManipulator, config.slotCapacity(), config.oldGroupAbortTimeoutMillis()); // 调用父类构造函数，传入发射器、键操作器、槽位容量和旧组中止超时时间
    this.delayedSlotMoveTimeoutMillis = config.delayedSlotMoveTimeoutMillis(); // 从配置中获取延迟槽位移动超时时间
    this.groupSizeFixTimeoutAtMillis =
        System.currentTimeMillis() + config.groupSizeFixTimeoutMillis(); // 计算组大小固定的超时时间戳（当前时间+配置的超时时长）
    updateDelayedSlotMoveTimeoutAt(); // 更新延迟槽位移动的超时时间戳
    this.parentKey = keyManipulator.generateParentKey(); // 使用键操作器生成唯一的父键，标识该组
  }

  PARENT_KEY parentKey() { // 获取该组的父键
    return parentKey; // 返回父键，用于标识该组
  }

  @Override
  FULL_KEY fullKey(CHILD_KEY childKey) { // 根据子键生成完整键，重写父类方法
    return keyManipulator.fullKey(parentKey, childKey); // 使用键操作器将父键和子键组合成完整键
  }

  // If it returns null, the Group is already size-fixed and a retry is needed. // 如果返回null，说明组大小已固定，需要重试
  @Nullable
  FULL_KEY reserveNewSlot(CHILD_KEY childKey) { // 预留新槽位，如果组已固定则返回null
    return reserveNewSlot(new Slot<>(childKey, this)); // 创建新槽位并尝试预留，传入子键和当前组引用
  }

  @Nullable
  synchronized List<Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>>
      removeNotReadySlots() { // 移除未准备好的槽位，将这些槽位移动到延迟组中，返回被移除的槽位列表
    if (!isSizeFixed()) { // 检查组大小是否已固定
      logger.info(
          "No need to remove any slot since the size isn't fixed yet. Too early. Group: {}", this); // 如果组大小未固定，记录日志说明时机未到
      return null; // 返回null，不需要移除槽位
    }

    // Lazy instantiation might be better, but it's likely there is a not-ready value slot since
    // it's already timed-out. // 懒加载可能更好，但既然已经超时，很可能存在未准备的槽位
    List<Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>> removed =
        new ArrayList<>(); // 创建列表存储被移除的槽位
    for (Entry<CHILD_KEY, Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>>
        entry : slots.entrySet()) { // 遍历所有槽位
      Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot =
          entry.getValue(); // 获取槽位对象
      if (!slot.isReady()) { // 检查槽位是否准备好
        removed.add(slot); // 如果未准备好，添加到待移除列表
      }
    }

    // The size must be already fixed since the group is already size-fixed. // 组大小必须已经固定，因为组已固定大小
    Integer size = size(); // 获取组大小
    assert size != null; // 断言大小不为null
    if (removed.size() >= size) { // 检查未准备好的槽位数量是否大于等于总槽位数
      logger.debug("No need to remove any slot since all the slots are not ready. Group: {}", this); // 如果所有槽位都未准备好，记录调试日志
      return null; // 返回null，不需要移除
    }

    for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot : removed) { // 遍历待移除的槽位
      removeSlot(slot.key()); // 从组中移除该槽位
      logger.debug(
          "Removed a value slot from group to move it to delayed group. Group: {}, Slot: {}",
          this,
          slot); // 记录调试日志，说明槽位已被移除到延迟组
    }
    return removed; // 返回被移除的槽位列表
  }

  @Override
  public synchronized void delegateEmitTaskToWaiter() { // 将发射任务委托给等待者，选择第一个槽位执行组提交，其他槽位等待结果
    final AtomicReference<Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>>
        emitterSlot = new AtomicReference<>(); // 原子引用，用于存储执行发射任务的槽位

    boolean isFirst = true; // 标记是否是第一个槽位
    List<V> values = new ArrayList<>(slots.size()); // 创建值列表，用于收集所有槽位的值
    for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot :
        slots.values()) { // 遍历所有槽位
      // Use the first slot as an emitter. // 使用第一个槽位作为发射器
      if (isFirst) { // 如果是第一个槽位
        isFirst = false; // 设置标记为false
        emitterSlot.set(slot); // 将第一个槽位设置为发射槽位
      }
      values.add(slot.value()); // 将槽位的值添加到列表中
    }

    // This task is passed to only the first slot, so the slot will be resumed.
    // Other slots will be blocked until `markAsXxxx()` is called. // 此任务只传递给第一个槽位，该槽位将被恢复执行，其他槽位将被阻塞直到调用markAsXxxx()
    ThrowableRunnable<Exception> taskForEmitterSlot =
        () -> { // 定义发射槽位的任务
          try { // 尝试执行发射操作
            if (isDone()) { // 检查组是否已完成
              logger.info("This group is already done, but trying to emit. Group: {}", this); // 如果已完成，记录信息日志
              return; // 直接返回
            }
            emitter.emitNormalGroup(keyManipulator.emitParentKeyFromParentKey(parentKey), values); // 调用发射器执行组提交，传入发射父键和值列表

            synchronized (this) { // 同步当前对象
              // Wake up the other waiting threads.
              // Pass null since the value is already emitted by the thread of `firstSlot`. // 唤醒其他等待线程，传递null因为值已由firstSlot线程发射
              for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot :
                  slots.values()) { // 遍历所有槽位
                if (slot != emitterSlot.get()) { // 如果不是发射槽位
                  slot.markAsSuccess(); // 标记为成功，唤醒等待线程
                }
              }
            }
          } catch (Exception e) { // 捕获异常
            GroupCommitException exception =
                new GroupCommitException(String.format("Group commit failed. Group: %s", this), e); // 创建组提交异常

            // Let other threads know the exception. // 让其他线程知道异常
            synchronized (this) { // 同步当前对象
              for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot :
                  slots.values()) { // 遍历所有槽位
                if (slot != emitterSlot.get()) { // 如果不是发射槽位
                  slot.markAsFailed(exception); // 标记为失败，唤醒等待线程并传递异常
                }
              }
            }

            // Throw the exception for the thread which executed the group commit. // 为执行组提交的线程抛出异常
            throw exception; // 抛出异常
          }
        };

    emitterSlot.get().delegateTaskToWaiter(taskForEmitterSlot); // 将任务委托给发射槽位的等待者
  }

  void updateDelayedSlotMoveTimeoutAt() { // 更新延迟槽位移动的超时时间戳
    delayedSlotMoveTimeoutAtMillis.set(System.currentTimeMillis() + delayedSlotMoveTimeoutMillis); // 设置新的超时时间戳为当前时间加上配置的超时时长
  }

  long groupSizeFixTimeoutAtMillis() { // 获取组大小固定的超时时间戳
    return groupSizeFixTimeoutAtMillis; // 返回组大小固定的时间戳
  }

  long delayedSlotMoveTimeoutAtMillis() { // 获取延迟槽位移动的超时时间戳
    return delayedSlotMoveTimeoutAtMillis.get(); // 返回原子引用中的超时时间戳
  }

  @Override
  public boolean equals(Object o) { // 重写equals方法，比较两个NormalGroup对象是否相等
    if (this == o) return true; // 如果是同一个对象引用，返回true
    if (!(o instanceof NormalGroup)) return false; // 如果不是NormalGroup类型，返回false
    NormalGroup<?, ?, ?, ?, ?, ?> that = (NormalGroup<?, ?, ?, ?, ?, ?>) o; // 强制类型转换
    return Objects.equal(parentKey, that.parentKey); // 比较父键是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，基于父键生成哈希码
    return Objects.hashCode(parentKey); // 使用父键生成哈希码
  }

  @Override
  public String toString() { // 重写toString方法，返回组的字符串表示
    return MoreObjects.toStringHelper(this)
        .add("parentKey", parentKey) // 添加父键
        .add("status", status) // 添加状态
        .add("valueSlots.size", slots.size()) // 添加槽位数量
        .toString(); // 生成字符串
  }
}
