package com.scalar.db.util.groupcommit;

import com.google.common.base.MoreObjects;
import javax.annotation.concurrent.Immutable;

@Immutable // 不可变类注解，表示该类实例创建后不能被修改，确保线程安全
class GroupCommitMetrics { // 组提交指标类，用于记录和追踪组提交机制中各个组件的运行状态和性能指标，包括工作队列长度和组映射大小等关键数据
  private final int queueLengthOfGroupCloseWorker; // 组关闭工作器的队列长度，记录等待处理的组关闭任务数量
  private final int queueLengthOfDelayedSlotMoveWorker; // 延迟槽移动工作器的队列长度，记录等待处理的延迟槽移动任务数量
  private final int queueLengthOfGroupCleanupWorker; // 组清理工作器的队列长度，记录等待处理的组清理任务数量
  private final int sizeOfNormalGroupMap; // 正常组映射的大小，记录当前活跃的正常组数量
  private final int sizeOfDelayedGroupMap; // 延迟组映射的大小，记录当前活跃的延迟组数量

  GroupCommitMetrics( // 构造函数，初始化组提交指标对象，设置所有关键指标的初始值
      int queueLengthOfGroupCloseWorker, // 组关闭工作器的队列长度参数
      int queueLengthOfDelayedSlotMoveWorker, // 延迟槽移动工作器的队列长度参数
      int queueLengthOfGroupCleanupWorker, // 组清理工作器的队列长度参数
      int sizeOfNormalGroupMap, // 正常组映射的大小参数
      int sizeOfDelayedGroupMap) { // 延迟组映射的大小参数
    this.queueLengthOfGroupCloseWorker = queueLengthOfGroupCloseWorker; // 初始化组关闭工作器的队列长度
    this.queueLengthOfDelayedSlotMoveWorker = queueLengthOfDelayedSlotMoveWorker; // 初始化延迟槽移动工作器的队列长度
    this.queueLengthOfGroupCleanupWorker = queueLengthOfGroupCleanupWorker; // 初始化组清理工作器的队列长度
    this.sizeOfNormalGroupMap = sizeOfNormalGroupMap; // 初始化正常组映射的大小
    this.sizeOfDelayedGroupMap = sizeOfDelayedGroupMap; // 初始化延迟组映射的大小
  }

  @Override // 重写Object类的toString方法，提供对象的字符串表示
  public String toString() { // 返回包含所有指标信息的格式化字符串，用于调试和日志记录
    return MoreObjects.toStringHelper(this) // 使用Google Guava的MoreObjects工具类构建字符串表示
        .add("queueLengthOfGroupCloseWorker", queueLengthOfGroupCloseWorker) // 添加组关闭工作器队列长度到字符串
        .add("queueLengthOfDelayedSlotMoveWorker", queueLengthOfDelayedSlotMoveWorker) // 添加延迟槽移动工作器队列长度到字符串
        .add("queueLengthOfGroupCleanupWorker", queueLengthOfGroupCleanupWorker) // 添加组清理工作器队列长度到字符串
        .add("sizeOfNormalGroupMap", sizeOfNormalGroupMap) // 添加正常组映射大小到字符串
        .add("sizeOfDelayedGroupMap", sizeOfDelayedGroupMap) // 添加延迟组映射大小到字符串
        .toString(); // 生成最终的字符串表示
  }

  public boolean hasRemaining() { // 判断是否还有未处理的组提交任务，检查所有工作队列和组映射是否都为空
    return queueLengthOfGroupCloseWorker > 0 // 如果组关闭工作器队列长度大于0，说明还有待处理的组关闭任务
        || queueLengthOfDelayedSlotMoveWorker > 0 // 如果延迟槽移动工作器队列长度大于0，说明还有待处理的延迟槽移动任务
        || queueLengthOfGroupCleanupWorker > 0 // 如果组清理工作器队列长度大于0，说明还有待处理的组清理任务
        || sizeOfNormalGroupMap > 0 // 如果正常组映射大小大于0，说明还有活跃的正常组
        || sizeOfDelayedGroupMap > 0; // 如果延迟组映射大小大于0，说明还有活跃的延迟组
  }

  // Add getters if necessary // 如需要可添加getter方法，用于获取各个指标的值
}
