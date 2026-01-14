package com.scalar.db.util.groupcommit;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.util.groupcommit.GroupCommitKeyManipulator.Keys;
import java.io.Closeable;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A group committer which is responsible for the group and slot managements and emits ready groups.
 * This class receives 4 generic types as keys. But it's likely only one or a few key types are
 * enough. The reason to use the 4 keys is to detect wrong key usages at compile time.
 *
 * @param <PARENT_KEY> A key type to NormalGroup which contains multiple slots and is
 *     group-committed.
 * @param <CHILD_KEY> A key type to slot in NormalGroup which can contain a value ready to commit.
 * @param <FULL_KEY> A key type to DelayedGroup which contains a single slot and is
 *     singly-committed.
 * @param <EMIT_PARENT_KEY> A parent-key type that Emitter can interpret.
 * @param <EMIT_FULL_KEY> A full-key type that Emitter can interpret.
 * @param <V> A value type to be set to a slot.
 */
@ThreadSafe
public class GroupCommitter<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 群组提交器，负责管理群组和槽位，并在群组准备就绪时触发提交，使用6个泛型类型确保编译时类型安全，支持批量提交和延迟提交两种模式
    implements Closeable {
  private static final Logger logger = LoggerFactory.getLogger(GroupCommitter.class); // 日志记录器，用于记录群组提交器的运行状态和调试信息

  // Background workers
  private final GroupSizeFixWorker< // 群组大小固定工作线程，负责监控群组大小并在达到阈值时固定群组大小，防止新槽位加入
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
      groupSizeFixWorker;
  private final DelayedSlotMoveWorker< // 延迟槽位移动工作线程，负责将超时的槽位从正常群组移动到延迟群组，实现单条记录提交
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
      delayedSlotMoveWorker;
  private final GroupCleanupWorker< // 群组清理工作线程，负责清理已完成的群组和槽位，释放资源
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
      groupCleanupWorker;

  // Monitor
  @Nullable private final GroupCommitMonitor groupCommitMonitor; // 群组提交监控器，可选的监控组件，用于记录群组提交的指标信息

  // This contains logics of how to treat keys.
  private final GroupCommitKeyManipulator< // 键操作器，封装了如何处理各种键类型的逻辑，包括键的转换、提取和操作
          PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY>
      keyManipulator;

  private final GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 群组管理器，负责管理所有群组和槽位的创建、分配、状态转换和生命周期
      groupManager;

  private final AtomicBoolean closing = new AtomicBoolean(); // 关闭标志位，原子布尔类型，用于标识群组提交器是否正在关闭，防止新的槽位预留

  /**
   * @param label A label used for thread name.
   * @param config A configuration.
   * @param keyManipulator A key manipulator that contains logics how to treat keys.
   */
  public GroupCommitter( // 构造函数，初始化群组提交器，创建群组管理器和三个后台工作线程，根据配置决定是否启用监控器
      String label,
      GroupCommitConfig config,
      GroupCommitKeyManipulator<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY>
          keyManipulator) {
    logger.info("Starting GroupCommitter. Label: {}, Config: {}", label, config); // 记录启动日志，输出标签和配置信息
    this.keyManipulator = keyManipulator; // 保存键操作器引用
    this.groupManager = createGroupManager(config, keyManipulator); // 创建群组管理器实例
    this.groupCleanupWorker = createGroupCleanupWorker(label, config, groupManager); // 创建群组清理工作线程
    this.delayedSlotMoveWorker = // 创建延迟槽位移动工作线程，依赖于群组管理器和清理工作线程
        createDelayedSlotMoveWorker(label, config, groupManager, groupCleanupWorker);
    this.groupSizeFixWorker = // 创建群组大小固定工作线程，依赖于群组管理器、延迟槽位移动工作线程和清理工作线程
        createGroupSizeFixWorker(
            label, config, groupManager, delayedSlotMoveWorker, groupCleanupWorker);

    if (config.metricsMonitorLogEnabled()) { // 检查配置是否启用指标监控日志
      this.groupCommitMonitor = createGroupCommitMonitor(label); // 如果启用，则创建群组提交监控器
    } else {
      this.groupCommitMonitor = null; // 如果未启用，则设置为null
    }
  }

  GroupCommitMetrics getMetrics() { // 获取群组提交的指标信息，包括各工作线程的队列大小和群组管理器的群组数量
    return new GroupCommitMetrics( // 创建群组提交指标对象，包含所有关键指标
        groupSizeFixWorker.size(), // 群组大小固定工作线程的队列大小
        delayedSlotMoveWorker.size(), // 延迟槽位移动工作线程的队列大小
        groupCleanupWorker.size(), // 群组清理工作线程的队列大小
        groupManager.sizeOfNormalGroupMap(), // 正常群组映射的大小
        groupManager.sizeOfDelayedGroupMap()); // 延迟群组映射的大小
  }

  /**
   * Set an emitter which contains implementation to emit values. Ideally, this should be passed to
   * the constructor, but the instantiation timings of {@link GroupCommitter} and {@link Emittable}
   * can be different. That's why this API exists.
   *
   * @param emitter An emitter.
   */
  public void setEmitter(Emittable<EMIT_PARENT_KEY, EMIT_FULL_KEY, V> emitter) { // 设置发射器，包含实际提交值的实现，由于群组提交器和发射器的实例化时机可能不同，因此提供此方法
    groupManager.setEmitter(emitter); // 将发射器传递给群组管理器，用于实际执行提交操作
  }

  /**
   * Reserves a new slot in the current {@link NormalGroup}. The slot may be moved to a {@link
   * DelayedGroup} later.
   *
   * @param childKey A child key.
   * @return The full key associated with the reserved slot.
   */
  public FULL_KEY reserve(CHILD_KEY childKey) { // 在当前正常群组中预留一个新的槽位，该槽位后续可能会被移动到延迟群组，返回完整键
    if (closing.get()) { // 检查是否正在关闭
      throw new GroupCommitException( // 如果正在关闭，抛出群组提交异常
          String.format(
              "Reserving a new slot isn't allowed since already closed. Child key: %s", childKey));
    }

    while (true) { // 无限循环，直到成功预留槽位
      FULL_KEY fullKey = groupManager.reserveNewSlot(childKey); // 尝试在群组管理器中预留新槽位
      if (fullKey != null) { // 如果预留成功
        return fullKey; // 返回完整键
      }
      logger.debug( // 如果预留失败（群组已固定大小），记录调试日志
          "Failed to reserve a new value slot since the group was already size-fixed. Retrying. Key: {}",
          childKey);
    }
  }

  /**
   * Marks the slot associated with the specified key READY and then, waits until the group which
   * contains the slot is emitted.
   *
   * @param fullKey A full key associated with the slot already reserved with {@link
   *     GroupCommitter#reserve}.
   * @param value A value to be set to the slot. It will be committed with other values contained in
   *     slots of the same group.
   * @throws GroupCommitException when group commit fails
   */
  public void ready(FULL_KEY fullKey, V value) throws GroupCommitException { // 将指定键关联的槽位标记为READY状态，并等待包含该槽位的群组被提交，值将与同一群组中其他槽位的值一起提交
    Keys<PARENT_KEY, CHILD_KEY, FULL_KEY> keys = keyManipulator.keysFromFullKey(fullKey); // 从完整键中提取父键和子键
    boolean failed = false; // 失败标志，用于标记是否已经重试过一次
    while (true) { // 无限循环，直到成功将值放入槽位
      Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> group = // 获取键对应的群组
          groupManager.getGroup(keys);
      if (group.putValueToSlotAndWait(keys.childKey, value)) { // 尝试将值放入槽位并等待群组提交
        return; // 如果成功，直接返回
      }
      // Failing to put a value to the slot can happen only when the slot is moved from the original
      // NormalGroup to a new DelayedGroup. So, only a single retry must be enough.
      // 将值放入槽位失败只可能发生在槽位从原始正常群组移动到新的延迟群组时，因此只需要重试一次
      if (failed) { // 如果已经失败过一次
        throw new GroupCommitConflictException( // 抛出群组提交冲突异常
            String.format(
                "Failed to put a value to the slot. The slot might be already removed before this operation. Group: %s, Full key: %s, Value: %s",
                group, fullKey, value));
      }
      failed = true; // 标记为已失败
      logger.debug( // 记录调试日志，提示群组状态已改变，正在重试
          "The state of the group has been changed. Retrying. Group: {}, Keys: {}", group, keys);
    }
  }

  /**
   * Removes the slot from the group. This method needs to be called if the group commit for the key
   * is canceled and {@link GroupCommitter#ready} won't be called for it.
   *
   * @param fullKey A full key to specify the slot.
   */
  public void remove(FULL_KEY fullKey) { // 从群组中移除槽位，当群组提交被取消且不会调用ready方法时需要调用此方法
    Keys<PARENT_KEY, CHILD_KEY, FULL_KEY> keys = keyManipulator.keysFromFullKey(fullKey); // 从完整键中提取父键和子键
    if (!groupManager.removeSlotFromGroup(keys)) { // 尝试从群组中移除槽位
      logger.debug( // 如果移除失败，记录调试日志，说明已完成的群组中的槽位会自动移除
          "Failed to remove the slot. Slots in a group that is already done can be automatically removed. Full key: {}",
          fullKey);
    }
  }

  /**
   * Closes the resources. The ExecutorServices are created as daemon, so calling this method isn't
   * needed. But for testing, this should be called for resources.
   */
  @Override
  public void close() { // 关闭资源，虽然执行服务是守护线程不需要显式关闭，但测试时应该调用此方法释放资源
    logger.info("Closing GroupCommitter"); // 记录关闭日志
    closing.set(true); // 设置关闭标志为true
    long loggingIntervalMillis = 10000; // 日志记录间隔，10秒
    Instant nextLoggingAt = Instant.now().plusMillis(loggingIntervalMillis); // 下次日志记录时间
    do { // 循环等待所有槽位完成
      Uninterruptibles.sleepUninterruptibly(200, TimeUnit.MILLISECONDS); // 休眠200毫秒
      GroupCommitMetrics groupCommitMetrics = getMetrics(); // 获取当前指标
      if (!groupCommitMetrics.hasRemaining()) { // 如果没有剩余的槽位
        logger.info("No ongoing group remains. Closing all the resources"); // 记录日志，说明没有进行中的群组
        if (groupCommitMonitor != null) { // 如果监控器存在
          groupCommitMonitor.close(); // 关闭监控器
        }
        groupSizeFixWorker.close(); // 关闭群组大小固定工作线程
        delayedSlotMoveWorker.close(); // 关闭延迟槽位移动工作线程
        groupCleanupWorker.close(); // 关闭群组清理工作线程
        break; // 退出循环
      }
      Instant now = Instant.now(); // 获取当前时间
      if (nextLoggingAt.isBefore(now)) { // 如果到达下次日志记录时间
        logger.info("Ongoing slot still remains. Metrics: {}", groupCommitMetrics); // 记录日志，输出当前指标
        nextLoggingAt = Instant.now().plusMillis(loggingIntervalMillis); // 更新下次日志记录时间
      }
    } while (true); // 无限循环，直到所有槽位完成
  }

  @VisibleForTesting
  GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 创建群组管理器的工厂方法，用于测试时可以替换为mock对象
      createGroupManager(
          GroupCommitConfig config,
          GroupCommitKeyManipulator<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY>
              keyManipulator) {
    return new GroupManager<>(config, keyManipulator); // 创建并返回群组管理器实例
  }

  @VisibleForTesting
  GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 创建群组清理工作线程的工厂方法，用于测试时可以替换为mock对象
      createGroupCleanupWorker(
          String label,
          GroupCommitConfig config,
          GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
              groupManager) {
    GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> worker = // 创建群组清理工作线程实例
        new GroupCleanupWorker<>(label, config.timeoutCheckIntervalMillis(), groupManager);
    groupManager.setGroupCleanupWorker(worker); // 将工作线程设置到群组管理器中
    return worker; // 返回工作线程实例
  }

  @VisibleForTesting
  DelayedSlotMoveWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 创建延迟槽位移动工作线程的工厂方法，用于测试时可以替换为mock对象
      createDelayedSlotMoveWorker(
          String label,
          GroupCommitConfig config,
          GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
              groupManager,
          GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
              groupCleanupWorker) {
    return new DelayedSlotMoveWorker<>( // 创建并返回延迟槽位移动工作线程实例
        label, config.timeoutCheckIntervalMillis(), groupManager, groupCleanupWorker);
  }

  @VisibleForTesting
  GroupSizeFixWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 创建群组大小固定工作线程的工厂方法，用于测试时可以替换为mock对象
      createGroupSizeFixWorker(
          String label,
          GroupCommitConfig config,
          GroupManager<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
              groupManager,
          DelayedSlotMoveWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
              delayedSlotMoveWorker,
          GroupCleanupWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
              groupCleanupWorker) {
    GroupSizeFixWorker<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> worker = // 创建群组大小固定工作线程实例
        new GroupSizeFixWorker<>(
            label, config.timeoutCheckIntervalMillis(), delayedSlotMoveWorker, groupCleanupWorker);
    groupManager.setGroupSizeFixWorker(worker); // 将工作线程设置到群组管理器中
    return worker; // 返回工作线程实例
  }

  @VisibleForTesting
  GroupCommitMonitor createGroupCommitMonitor(String label) { // 创建群组提交监控器的工厂方法，用于测试时可以替换为mock对象
    return new GroupCommitMonitor(label, this::getMetrics); // 创建并返回群组提交监控器实例，传入指标获取方法
  }
}