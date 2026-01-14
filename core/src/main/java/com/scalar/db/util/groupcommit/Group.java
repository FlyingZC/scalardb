package com.scalar.db.util.groupcommit;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// An abstract class that has logics and implementations to manage slots and trigger to emit it.
@ThreadSafe
abstract class Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> { // 组提交中的组抽象类，负责管理多个槽位(slot)并在条件满足时触发提交操作
  private static final Logger logger = LoggerFactory.getLogger(Group.class); // 日志记录器，用于记录组操作相关的调试和错误信息

  protected final Emittable<EMIT_PARENT_KEY, EMIT_FULL_KEY, V> emitter; // 提交器接口，用于执行实际的组提交操作，将所有槽位的数据批量提交
  protected final GroupCommitKeyManipulator<
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY>
      keyManipulator; // 键操作器，用于在组提交过程中对各种键类型进行转换和操作
  private final int capacity; // 组的容量，表示该组最多可以容纳的槽位数量
  private final AtomicReference<Integer> size = new AtomicReference<>(); // 原子引用，存储组的实际大小（已固定的槽位数量），支持并发读写
  protected final Map<
          CHILD_KEY, Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>>
      slots; // 槽位映射表，使用子键作为键，存储该组包含的所有槽位对象
  // Whether to reject a new value slot.
  protected final AtomicReference<Status> status = new AtomicReference<>(Status.OPEN); // 组的状态，使用原子引用保证线程安全，初始状态为OPEN（开放状态）
  private final long oldGroupAbortTimeoutAtMillis; // 旧组中止超时时间戳，用于判断该组是否因超时而需要中止

  // Status of the group.
  enum Status { // 组的状态枚举，定义了组在生命周期中的四种状态
    // Accepting new slot reservation since the number of slots isn't fixed yet.
    //
    // Initial status of groups. No group can move back to OPEN.
    OPEN(false, false, false), // 开放状态：接受新的槽位预留，因为槽位数量尚未固定，这是组的初始状态，任何组都不能回到OPEN状态

    // Not accepting new slot reservations since the number of slots is already fixed.
    // Waiting all the slots are set with values.
    //
    // Groups with OPEN status can move to SIZE_FIXED.
    SIZE_FIXED(true, false, false), // 大小固定状态：不再接受新的槽位预留，因为槽位数量已经固定，等待所有槽位都被设置值

    // All the slots are set with values. Ready to commit.
    //
    // Groups with OPEN or SIZE_FIXED status can move to READY.
    READY(true, true, false), // 就绪状态：所有槽位都已设置值，准备好提交，OPEN或SIZE_FIXED状态的组可以转换到READY状态

    // Group commit is done and all the clients have get the results.
    //
    // Groups with OPEN, SIZE_FIXED or READY status can move to DONE.
    DONE(true, true, true); // 完成状态：组提交已完成，所有客户端都已获取结果，OPEN、SIZE_FIXED或READY状态的组可以转换到DONE状态

    final boolean isSizeFixed; // 布尔标志，表示槽位数量是否已固定
    final boolean isReady; // 布尔标志，表示组是否已就绪（所有槽位都已设置值）
    final boolean isDone; // 布尔标志，表示组提交是否已完成

    Status(boolean isSizeFixed, boolean isReady, boolean isDone) { // 状态枚举构造函数，初始化三个布尔标志
      this.isSizeFixed = isSizeFixed; // 设置槽位数量是否已固定的标志
      this.isReady = isReady; // 设置组是否已就绪的标志
      this.isDone = isDone; // 设置组是否已完成的标志
    }
  }

  Group( // 组构造函数，初始化组的基本配置和状态
      Emittable<EMIT_PARENT_KEY, EMIT_FULL_KEY, V> emitter, // 提交器接口，用于执行实际的组提交操作
      GroupCommitKeyManipulator<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY>
          keyManipulator, // 键操作器，用于在组提交过程中对各种键类型进行转换和操作
      int capacity, // 组的容量，表示该组最多可以容纳的槽位数量
      long oldGroupAbortTimeoutMillis) { // 旧组中止超时时间（毫秒），用于计算该组的超时时间戳
    this.emitter = emitter; // 保存提交器接口引用
    this.keyManipulator = keyManipulator; // 保存键操作器引用
    this.capacity = capacity; // 保存组容量
    this.slots = new HashMap<>(capacity); // 初始化槽位映射表，使用HashMap存储，初始容量为组容量
    this.oldGroupAbortTimeoutAtMillis = System.currentTimeMillis() + oldGroupAbortTimeoutMillis; // 计算并保存旧组中止超时时间戳（当前时间+超时时间）
  }

  private boolean noMoreSlot() { // 判断是否还有剩余槽位
    return slots.size() >= capacity; // 如果当前槽位数量大于等于容量，则没有剩余槽位
  }

  abstract FULL_KEY fullKey(CHILD_KEY childKey); // 抽象方法，由子类实现，根据子键生成完整键

  // If it returns null, the Group is already size-fixed and a retry is needed.
  @Nullable
  protected synchronized FULL_KEY reserveNewSlot( // 预留新槽位，返回完整键，如果组已大小固定则返回null表示需要重试
      Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot) { // 要预留的槽位对象
    if (isSizeFixed()) { // 检查组是否已大小固定
      return null; // 如果已固定，返回null表示预留失败，需要重试
    }
    reserveSlot(slot); // 调用reserveSlot方法实际预留槽位
    if (noMoreSlot()) { // 检查是否已没有剩余槽位
      fixSize(); // 如果没有剩余槽位，则调用fixSize方法固定组的大小
    }
    return slot.fullKey(); // 返回槽位的完整键
  }

  private void reserveSlot( // 实际预留槽位的方法，将槽位添加到槽位映射表中
      Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot) { // 要预留的槽位对象
    Slot<?, ?, ?, ?, ?, ?> oldSlot = slots.put(slot.key(), slot); // 将槽位添加到映射表中，使用子键作为键，并检查是否已存在旧槽位
    if (oldSlot != null) { // 如果发现已存在旧槽位
      throw new AssertionError( // 抛出断言错误，表示不应该存在旧槽位
          String.format("An old slot exist unexpectedly. Slot: %s, Old slot: %s", slot, oldSlot)); // 格式化错误消息，包含新槽位和旧槽位信息
    }
    updateStatus(); // 更新组的状态
  }

  // This sync is for moving timed-out value slot from a normal buf to a new delayed buf.
  // Returns null if the state of the group is changed (e.g., the slot is moved to another group).
  @Nullable
  private synchronized Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 将值放入槽位，返回槽位对象，如果组状态已改变（如槽位已移动到其他组）则返回null
      putValueToSlot(CHILD_KEY childKey, V value) { // 子键和要设置的值
    if (isReady()) { // 检查组是否已就绪
      logger.debug( // 记录调试日志
          "This group is already ready, but trying to put a value to the slot. Probably the slot is moved to a DelayedGroup. Retrying... Group: {}, Child key: {}", // 日志消息，说明组已就绪但仍在尝试设置值，可能是槽位已移动到延迟组
          this, // 当前组对象
          childKey); // 子键
      return null; // 返回null表示需要重试
    }

    Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot = // 从槽位映射表中获取指定子键对应的槽位
        slots.get(childKey); // 使用子键从映射表中查找槽位
    if (slot == null) { // 如果找不到槽位
      return null; // 返回null表示槽位不存在，需要重试
    }
    slot.setValue(value); // 设置槽位的值
    return slot; // 返回槽位对象
  }

  boolean putValueToSlotAndWait(CHILD_KEY childKey, V value) throws GroupCommitException { // 将值放入槽位并等待提交完成，返回true表示成功，false表示需要重试
    Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot; // 声明槽位对象变量
    synchronized (this) { // 同步当前对象，保证线程安全
      slot = putValueToSlot(childKey, value); // 调用putValueToSlot方法将值放入槽位
      if (slot == null) { // 如果槽位为null
        // Needs a retry since the state of the group is changed.
        return false; // 返回false表示组状态已改变，需要重试
      }
      updateStatus(); // 更新组的状态

      delegateEmitTaskToWaiterIfReady(); // 如果组已就绪，则委托提交任务给等待者
    }
    slot.waitUntilEmit(); // 等待槽位提交完成
    return true; // 返回true表示操作成功
  }

  private synchronized void updateSlotsSize() { // 更新槽位大小，将当前槽位数量保存到原子引用中
    size.set(slots.size()); // 将槽位映射表的大小设置到原子引用中
  }

  synchronized void fixSize() { // 固定组的大小，不再接受新的槽位预留
    updateSlotsSize(); // 更新槽位大小
    updateStatus(); // 更新组的状态
    delegateEmitTaskToWaiterIfReady(); // 如果组已就绪，则委托提交任务给等待者
  }

  @Nullable
  protected Integer size() { // 获取组的大小，可能返回null表示大小尚未固定
    return size.get(); // 从原子引用中获取大小值
  }

  boolean isSizeFixed() { // 判断组的大小是否已固定
    return status.get().isSizeFixed; // 从当前状态中获取isSizeFixed标志
  }

  boolean isReady() { // 判断组是否已就绪
    return status.get().isReady; // 从当前状态中获取isReady标志
  }

  boolean isDone() { // 判断组是否已完成
    return status.get().isDone; // 从当前状态中获取isDone标志
  }

  synchronized void updateStatus() { // 更新组的状态，根据当前槽位情况决定状态转换
    if (slots.isEmpty()) { // 如果槽位映射表为空
      updateSlotsSize(); // 更新槽位大小
      status.set(Status.DONE); // 将状态设置为DONE（完成）
      return; // 直接返回
    }

    Status newStatus = status.get(); // 获取当前状态作为新状态的初始值

    if (newStatus == Status.OPEN) { // 如果当前状态是OPEN
      if (size.get() != null) { // 如果大小已设置
        newStatus = Status.SIZE_FIXED; // 将状态转换为SIZE_FIXED（大小固定）
      }
    }

    if (newStatus == Status.SIZE_FIXED) { // 如果当前状态是SIZE_FIXED
      int readySlotCount = 0; // 初始化就绪槽位计数器
      for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot : // 遍历所有槽位
          slots.values()) { // 获取槽位映射表的所有值
        if (slot.isReady()) { // 如果槽位已就绪
          readySlotCount++; // 增加就绪槽位计数
        }
      }
      if (readySlotCount >= size.get()) { // 如果就绪槽位数量大于等于组大小
        newStatus = Status.READY; // 将状态转换为READY（就绪）
      }
    }

    if (newStatus == Status.READY) { // 如果当前状态是READY
      int doneSlotCount = 0; // 初始化完成槽位计数器
      for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot : // 遍历所有槽位
          slots.values()) { // 获取槽位映射表的所有值
        if (slot.isDone()) { // 如果槽位已完成
          doneSlotCount++; // 增加完成槽位计数
        }
      }
      if (doneSlotCount >= size.get()) { // 如果完成槽位数量大于等于组大小
        newStatus = Status.DONE; // 将状态转换为DONE（完成）
      }
    }
    status.set(newStatus); // 设置新状态
  }

  synchronized boolean removeSlot(CHILD_KEY childKey) { // 从组中移除槽位，返回true表示成功移除，false表示移除失败
    Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot = // 从槽位映射表中获取指定子键对应的槽位
        slots.get(childKey); // 使用子键从映射表中查找槽位
    if (slot == null) { // 如果找不到槽位
      // Probably, the slot is already removed by the client or moved from NormalGroup to
      // DelayedGroup.
      return false; // 返回false表示槽位不存在，可能已被客户端移除或已从NormalGroup移动到DelayedGroup
    }

    if (slot.isReady()) { // 如果槽位已就绪
      // Technically, it's possible to remove the ready slot from the group since the client thread
      // is waiting on the slot already. But removing it might cause more complicated state,
      // so leave it as-is.
      logger.debug( // 记录调试日志
          "Attempted to remove this slot, but it will not be removed because it is already ready. Group: {}, Slot: {}", // 日志消息，说明尝试移除槽位但不会移除，因为槽位已就绪
          this, // 当前组对象
          slot); // 槽位对象
      return false; // 返回false表示不移除
    }

    Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> removed = // 从槽位映射表中移除指定子键对应的槽位
        slots.remove(childKey); // 使用子键从映射表中移除槽位
    assert removed != null; // 断言移除的槽位不为null

    if (size.get() != null && size.get() > 0) { // 如果大小已设置且大于0
      size.set(size.get() - 1); // 将大小减1
    }
    updateStatus(); // 更新组的状态
    delegateEmitTaskToWaiterIfReady(); // 如果组已就绪，则委托提交任务给等待者

    return true; // 返回true表示成功移除
  }

  synchronized void abort() { // 中止组，将所有槽位标记为失败
    for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot : // 遍历所有槽位
        slots.values()) { // 获取槽位映射表的所有值
      // Tell the clients that the slots are aborted.
      slot.markAsFailed( // 将槽位标记为失败
          new GroupCommitException( // 创建组提交异常
              String.format( // 格式化异常消息
                  "The slot in the old group is timed out and aborted. Group:%s, Slot:%s", // 异常消息，说明旧组中的槽位因超时而中止
                  this, slot))); // 当前组对象和槽位对象
    }
  }

  protected abstract void delegateEmitTaskToWaiter(); // 抽象方法，由子类实现，将提交任务委托给等待者

  synchronized void delegateEmitTaskToWaiterIfReady() { // 如果组已就绪，则委托提交任务给等待者
    if (isDone()) { // 如果组已完成
      return; // 直接返回，无需委托
    }

    if (isReady()) { // 如果组已就绪
      try { // 尝试执行
        delegateEmitTaskToWaiter(); // 调用抽象方法委托提交任务
      } finally { // 无论是否成功都执行
        updateStatus(); // 更新组的状态
      }
    }
  }

  public long oldGroupAbortTimeoutAtMillis() { // 获取旧组中止超时时间戳
    return oldGroupAbortTimeoutAtMillis; // 返回旧组中止超时时间戳
  }
}
