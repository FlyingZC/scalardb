package com.scalar.db.util.groupcommit; // 延迟分组包，用于处理延迟的分组提交逻辑

import com.google.common.base.MoreObjects; // 导入Google Guava的MoreObjects工具类，用于辅助toString方法
import com.google.common.base.Objects; // 导入Google Guava的Objects工具类，用于equals和hashCode方法
import javax.annotation.Nullable; // 导入可空注解，标记可能为null的返回值
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，标记该类是线程安全的

// A group for a delayed slot. This group contains only a single slot. // 延迟分组的英文注释，保持不变
@ThreadSafe // 标记该类为线程安全的，允许多线程并发访问
class DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> // 延迟分组类，继承自Group基类，用于管理延迟槽位的分组，泛型参数包括父键、子键、完整键、发射父键、发射完整键和值类型
    extends Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> { // 继承Group基类，实现分组提交的核心功能
  private final FULL_KEY fullKey; // 完整键，用于唯一标识该延迟分组，一旦创建就不可变

  DelayedGroup( // 延迟分组构造函数，初始化延迟分组实例
      GroupCommitConfig config, // 分组提交配置对象，包含超时时间等配置参数
      FULL_KEY fullKey, // 完整键，用于标识该延迟分组
      Emittable<EMIT_PARENT_KEY, EMIT_FULL_KEY, V> emitter, // 可发射接口，负责实际的发射操作
      GroupCommitKeyManipulator<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY> // 分组提交键操作器，用于键的转换和操作
          keyManipulator) { // 键操作器参数
    super(emitter, keyManipulator, 1, config.oldGroupAbortTimeoutMillis()); // 调用父类构造函数，设置发射器、键操作器、槽位大小固定为1、旧分组中止超时时间
    this.fullKey = fullKey; // 保存完整键到成员变量
  } // 构造函数结束

  FULL_KEY fullKey() { // 获取完整键的方法
    return fullKey; // 返回该延迟分组的完整键
  } // 方法结束

  @Override // 重写父类方法
  FULL_KEY fullKey(CHILD_KEY childKey) { // 根据子键获取完整键的方法
    return fullKey; // 延迟分组只有一个槽位，直接返回固定的完整键
  } // 方法结束

  @Override // 重写父类方法
  // Probably, this `synchronized` keyword could be removed since this class contains only a single // 英文注释保持不变，说明synchronized关键字可能可以移除，因为该类只包含单个槽位
  // slot. But just in case. // 英文注释保持不变，说明为了安全起见保留synchronized
  protected synchronized void delegateEmitTaskToWaiter() { // 将发射任务委托给等待者执行的方法，使用synchronized保证线程安全
    assert slots.size() == 1; // 断言槽位数量必须为1，延迟分组只包含单个槽位
    for (Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot : // 遍历所有槽位
        slots.values()) { // 获取槽位集合的值
      // Pass `emitter` to ask the receiver's thread to emit the value // 英文注释保持不变，说明传递emitter给接收者线程以发射值
      slot.delegateTaskToWaiter( // 将任务委托给槽位的等待者执行
          () -> // 使用Lambda表达式创建任务
              emitter.emitDelayedGroup( // 调用发射器发射延迟分组
                  keyManipulator.emitFullKeyFromFullKey(fullKey), // 使用键操作器将完整键转换为可发射的完整键
                  slot.value())); // 获取槽位的值
      // Return since the number of the slots is only 1. // 英文注释保持不变，说明因为只有一个槽位所以直接返回
      return; // 立即返回，因为只有一个槽位
    } // for循环结束
  } // 方法结束

  @Nullable // 标注返回值可能为null
  @Override // 重写父类方法
  protected synchronized FULL_KEY reserveNewSlot( // 预留新槽位的方法，使用synchronized保证线程安全
      Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> slot) { // 要预留的槽位对象
    slot.changeParentGroupToDelayedGroup(this); // 将槽位的父组更改为当前延迟分组
    FULL_KEY fullKey = super.reserveNewSlot(slot); // 调用父类方法预留新槽位并获取完整键
    if (fullKey == null) { // 如果返回的完整键为null，说明预留失败
      throw new AssertionError( // 抛出断言错误，因为延迟分组应该总是能预留成功
          String.format("This Group is unexpectedly size-fixed. Group:%s, Slot:%s", this, slot)); // 格式化错误信息，包含分组和槽位信息
    } // if判断结束
    return fullKey; // 返回预留的完整键
  } // 方法结束

  @Override // 重写Object类的equals方法
  public boolean equals(Object o) { // 判断对象是否相等的方法
    if (this == o) return true; // 如果是同一个对象引用，直接返回true
    if (!(o instanceof DelayedGroup)) return false; // 如果不是DelayedGroup类型，返回false
    DelayedGroup<?, ?, ?, ?, ?, ?> that = (DelayedGroup<?, ?, ?, ?, ?, ?>) o; // 将对象强制转换为DelayedGroup类型
    return Objects.equal(fullKey, that.fullKey); // 使用Guava的Objects工具类比较完整键是否相等
  } // 方法结束

  @Override // 重写Object类的hashCode方法
  public int hashCode() { // 计算对象哈希值的方法
    return Objects.hashCode(fullKey); // 使用Guava的Objects工具类基于完整键计算哈希值
  } // 方法结束

  @Override // 重写Object类的toString方法
  public String toString() { // 将对象转换为字符串表示的方法
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects工具类创建toString辅助器
        .add("fullKey", fullKey) // 添加完整键字段
        .add("status", status) // 添加状态字段
        .add("valueSlots.size", slots.size()) // 添加值槽位大小字段
        .toString(); // 生成最终的字符串表示
  } // 方法结束
} // 类定义结束
