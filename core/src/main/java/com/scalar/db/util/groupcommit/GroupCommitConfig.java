package com.scalar.db.util.groupcommit; // groupcommit工具包，包含组提交功能的实现类

import com.google.common.base.MoreObjects; // 导入Google Guava的MoreObjects工具类，用于生成toString方法
import javax.annotation.concurrent.Immutable; // 导入不可变注解，标记该类为线程安全的不可变对象

/** A configuration for group commit */ // 组提交配置类，用于管理组提交功能的各种超时和容量参数
@Immutable // 标记该类为不可变对象，确保线程安全，所有字段在构造后不可修改
public class GroupCommitConfig { // 组提交配置类，封装了组提交功能所需的所有配置参数
  private final int slotCapacity; // 单个组（NormalGroup）中能容纳的最大槽位数量，控制每个批次的大小
  private final int groupSizeFixTimeoutMillis; // 组大小固定超时时间（毫秒），超时后将关闭组并触发提交
  private final int delayedSlotMoveTimeoutMillis; // 延迟槽位移动超时时间（毫秒），超时后将槽位从NormalGroup移动到DelayedGroup
  private final int oldGroupAbortTimeoutMillis; // 旧组中止超时时间（毫秒），超时后将中止过期的组以释放资源
  private final int timeoutCheckIntervalMillis; // 超时检查间隔时间（毫秒），后台线程定期检查队列的间隔
  private final boolean metricsMonitorLogEnabled; // 是否启用指标监控日志，用于性能监控和调试

  /**
   * A configuration of group commit. // 组提交配置的完整构造函数
   *
   * @param slotCapacity How many slots can be stored in a {@link NormalGroup}. // 可存储在NormalGroup中的槽位数量
   * @param groupSizeFixTimeoutMillis A timeout to close (or size-fix) a {@link NormalGroup}. // 关闭（或固定大小）NormalGroup的超时时间
   * @param delayedSlotMoveTimeoutMillis A timeout to move a delayed slot from {@link NormalGroup} // 将延迟槽位从NormalGroup移动到DelayedGroup的超时时间
   *     to {@link DelayedGroup}. // 移动到DelayedGroup
   * @param oldGroupAbortTimeoutMillis A timeout to abort too old {@link Group}. // 中止过旧组的超时时间
   * @param timeoutCheckIntervalMillis An interval to check the queues. // 检查队列的间隔时间
   * @param metricsMonitorLogEnabled Whether to enable the metrics monitor logging. // 是否启用指标监控日志
   */
  public GroupCommitConfig( // 组提交配置的完整构造函数，接收所有配置参数
      int slotCapacity, // NormalGroup的槽位容量
      int groupSizeFixTimeoutMillis, // 组大小固定超时时间
      int delayedSlotMoveTimeoutMillis, // 延迟槽位移动超时时间
      int oldGroupAbortTimeoutMillis, // 旧组中止超时时间
      int timeoutCheckIntervalMillis, // 超时检查间隔时间
      boolean metricsMonitorLogEnabled) { // 是否启用指标监控日志
    this.slotCapacity = slotCapacity; // 初始化槽位容量
    this.groupSizeFixTimeoutMillis = groupSizeFixTimeoutMillis; // 初始化组大小固定超时时间
    this.delayedSlotMoveTimeoutMillis = delayedSlotMoveTimeoutMillis; // 初始化延迟槽位移动超时时间
    this.oldGroupAbortTimeoutMillis = oldGroupAbortTimeoutMillis; // 初始化旧组中止超时时间
    this.timeoutCheckIntervalMillis = timeoutCheckIntervalMillis; // 初始化超时检查间隔时间
    this.metricsMonitorLogEnabled = metricsMonitorLogEnabled; // 初始化指标监控日志开关
  }

  /**
   * A configuration of group commit. // 组提交配置的简化构造函数，不包含metricsMonitorLogEnabled参数
   *
   * @param slotCapacity How many slots can be stored in a {@link NormalGroup}. // 可存储在NormalGroup中的槽位数量
   * @param groupSizeFixTimeoutMillis A timeout to close (or size-fix) a {@link NormalGroup}. // 关闭（或固定大小）NormalGroup的超时时间
   * @param delayedSlotMoveTimeoutMillis A timeout to move a delayed slot from {@link NormalGroup} // 将延迟槽位从NormalGroup移动到DelayedGroup的超时时间
   *     to {@link DelayedGroup}. // 移动到DelayedGroup
   * @param oldGroupAbortTimeoutMillis A timeout to abort too old {@link Group}. // 中止过旧组的超时时间
   * @param timeoutCheckIntervalMillis An interval to check the queues. // 检查队列的间隔时间
   */
  public GroupCommitConfig( // 组提交配置的简化构造函数，默认不启用指标监控日志
      int slotCapacity, // NormalGroup的槽位容量
      int groupSizeFixTimeoutMillis, // 组大小固定超时时间
      int delayedSlotMoveTimeoutMillis, // 延迟槽位移动超时时间
      int oldGroupAbortTimeoutMillis, // 旧组中止超时时间
      int timeoutCheckIntervalMillis) { // 超时检查间隔时间
    this( // 调用完整构造函数，将metricsMonitorLogEnabled默认设置为false
        slotCapacity, // 传递槽位容量
        groupSizeFixTimeoutMillis, // 传递组大小固定超时时间
        delayedSlotMoveTimeoutMillis, // 传递延迟槽位移动超时时间
        oldGroupAbortTimeoutMillis, // 传递旧组中止超时时间
        timeoutCheckIntervalMillis, // 传递超时检查间隔时间
        false); // 默认不启用指标监控日志
  }

  public int slotCapacity() { // 获取槽位容量
    return slotCapacity; // 返回单个组能容纳的最大槽位数量
  }

  public int groupSizeFixTimeoutMillis() { // 获取组大小固定超时时间
    return groupSizeFixTimeoutMillis; // 返回关闭NormalGroup的超时时间（毫秒）
  }

  public int delayedSlotMoveTimeoutMillis() { // 获取延迟槽位移动超时时间
    return delayedSlotMoveTimeoutMillis; // 返回将槽位从NormalGroup移动到DelayedGroup的超时时间（毫秒）
  }

  public int oldGroupAbortTimeoutMillis() { // 获取旧组中止超时时间
    return oldGroupAbortTimeoutMillis; // 返回中止过期组的超时时间（毫秒）
  }

  public int timeoutCheckIntervalMillis() { // 获取超时检查间隔时间
    return timeoutCheckIntervalMillis; // 返回后台线程检查队列的间隔时间（毫秒）
  }

  public boolean metricsMonitorLogEnabled() { // 获取指标监控日志开关状态
    return metricsMonitorLogEnabled; // 返回是否启用指标监控日志
  }

  @Override // 重写Object类的toString方法
  public String toString() { // 生成配置对象的字符串表示，便于日志输出和调试
    return MoreObjects.toStringHelper(this) // 使用MoreObjects工具类构建toString字符串
        .add("slotCapacity", slotCapacity) // 添加槽位容量字段
        .add("groupSizeFixTimeoutMillis", groupSizeFixTimeoutMillis) // 添加组大小固定超时时间字段
        .add("delayedSlotMoveTimeoutMillis", delayedSlotMoveTimeoutMillis) // 添加延迟槽位移动超时时间字段
        .add("oldGroupAbortTimeoutMillis", oldGroupAbortTimeoutMillis) // 添加旧组中止超时时间字段
        .add("timeoutCheckIntervalMillis", timeoutCheckIntervalMillis) // 添加超时检查间隔时间字段
        .add("metricsMonitorLogEnabled", metricsMonitorLogEnabled) // 添加指标监控日志开关字段
        .toString(); // 生成最终的字符串表示
  }
}