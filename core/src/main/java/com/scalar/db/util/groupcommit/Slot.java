package com.scalar.db.util.groupcommit;

import com.google.common.base.MoreObjects;
import com.scalar.db.util.ThrowableRunnable;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;

// A container of value which is stored in a group. // 存储在组中的值的容器
@ThreadSafe
class Slot<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> { // Slot类：用于存储组提交中单个操作的槽位，支持泛型参数：父键、子键、完整键、发射父键、发射完整键和值类型，线程安全设计确保并发访问安全
  private final AtomicReference<
          Group<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>>
      parentGroup = new AtomicReference<>(); // 父组引用：使用原子引用确保线程安全，指向该Slot所属的Group对象，支持从NormalGroup动态切换到DelayedGroup
  private final CHILD_KEY key; // 子键：唯一标识该Slot的键值，用于在组内区分不同的操作请求
  // If a result value is null, the value is already emitted.
  // Otherwise, the result lambda must be emitted by the receiver's thread.
  private final CompletableFuture<ThrowableRunnable<Exception>> completableFuture =
      new CompletableFuture<>(); // 异步结果Future：用于在提交完成时通知等待的客户端，存储可抛出异常的发射任务，null表示已发射，非null表示需要客户端线程执行发射
  // This value can be changed from null -> non-null, not vice versa.
  private final AtomicReference<V> value = new AtomicReference<>(); // 值引用：使用原子引用存储实际的值，只能从null变为非null，不可逆，确保值一旦设置就不会被修改
  // The status of Slot becomes done once the client obtains the result not when a value is set.
  // In NormalGroup, any client could potentially be delayed to obtain the result. The state of a
  // group should not move to State.DONE until all the clients get the result on their slots.
  //
  // This value changes only from false to true.
  private final AtomicBoolean isDone = new AtomicBoolean(); // 完成状态标志：原子布尔值表示客户端是否已获取结果，只能从false变为true不可逆，确保组状态只有在所有客户端都获取结果后才转为DONE

  Slot(
      CHILD_KEY key,
      NormalGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V> parentGroup) { // 构造函数：创建Slot实例，初始化子键和父组引用，父组初始为NormalGroup类型
    this.key = key; // 设置子键
    this.parentGroup.set(parentGroup); // 设置父组引用为传入的NormalGroup
  }

  // This is called only once when being moved from NormalGroup to DelayedGroup.
  void changeParentGroupToDelayedGroup(
      DelayedGroup<PARENT_KEY, CHILD_KEY, FULL_KEY, EMIT_PARENT_KEY, EMIT_FULL_KEY, V>
          parentGroup) { // 更改父组为延迟组：仅在Slot从NormalGroup移动到DelayedGroup时调用一次，用于处理超时未提交的情况
    this.parentGroup.set(parentGroup); // 原子更新父组引用为DelayedGroup
  }

  FULL_KEY fullKey() { // 获取完整键：通过父组生成该Slot的完整键，用于唯一标识提交操作
    return parentGroup.get().fullKey(key); // 调用父组的fullKey方法，结合子键生成完整键
  }

  void setValue(V value) { // 设置值：为Slot设置实际的值，必须在提交前调用
    this.value.set(Objects.requireNonNull(value)); // 原子设置值，要求值不能为null，确保值的有效性
  }

  void waitUntilEmit() throws GroupCommitException { // 等待直到发射完成：客户端调用此方法阻塞等待组提交完成，执行发射任务并处理异常
    try { // 开始异常捕获块
      // If a result value is null, the value is already emitted.
      // Otherwise, the result lambda must be emitted by the waiter's thread.
      ThrowableRunnable<Exception> taskToEmit = completableFuture.get(); // 获取发射任务：阻塞等待Future完成，返回null表示已发射，返回非null表示需要客户端执行发射
      if (taskToEmit != null) { // 检查是否需要执行发射任务
        taskToEmit.run(); // 执行发射任务：由客户端线程执行实际的提交操作
      }
    } catch (InterruptedException e) { // 捕获中断异常
      Thread.currentThread().interrupt(); // 恢复中断状态
      throw new GroupCommitException(
          String.format("Group commit was interrupted, Group: %s", parentGroup.get()), e); // 抛出组提交异常，包含组信息和中断原因
    } catch (ExecutionException e) { // 捕获执行异常
      Throwable cause = e.getCause(); // 获取异常根本原因
      if (cause instanceof GroupCommitException) { // 检查是否为组提交异常
        throw (GroupCommitException) cause; // 直接抛出组提交异常
      }
      throw new GroupCommitException(
          String.format("Group commit failed. Group: %s", parentGroup.get()), cause); // 抛出组提交异常，包含组信息和失败原因
    } catch (Exception e) { // 捕获其他异常
      if (e instanceof GroupCommitException) { // 检查是否为组提交异常
        throw (GroupCommitException) e; // 直接抛出组提交异常
      }
      throw new GroupCommitException(
          String.format("Group commit failed. Group: %s", parentGroup.get()), e); // 抛出组提交异常，包含组信息和异常详情
    } finally { // finally块确保资源清理
      // Slot gets done once the client obtains the result.
      isDone.set(true); // 标记Slot为已完成：客户端已获取结果
      parentGroup.get().updateStatus(); // 更新父组状态：通知父组检查是否所有Slot都已完成
    }
  }

  @Override
  public String toString() { // 转换为字符串：返回Slot的状态信息，用于调试和日志记录
    return MoreObjects.toStringHelper(this)
        .add("key", key)
        .add("isReady", isReady())
        .add("isDone", isDone())
        .toString(); // 使用MoreObjects构建包含键、就绪状态和完成状态的字符串表示
  }

  CHILD_KEY key() { // 获取子键：返回该Slot的子键标识
    return key; // 返回子键
  }

  @Nullable
  V value() { // 获取值：返回Slot中存储的值，可能为null
    return value.get(); // 原子获取当前值
  }

  // Marks this slot as a success.
  void markAsSuccess() { // 标记为成功：表示Slot的值已成功发射，通知等待的客户端
    completableFuture.complete(null); // 完成Future并传入null，表示值已被发射，客户端无需执行发射任务
  }

  // Marks this slot as a failure.
  void markAsFailed(Exception e) { // 标记为失败：表示Slot的值发射失败，通知等待的客户端异常信息
    completableFuture.completeExceptionally(e); // 异常完成Future，将异常传递给等待的客户端
  }

  // Delegates the emit task to the client. The client receiving this task needs to handle the emit
  // task.
  void delegateTaskToWaiter(ThrowableRunnable<Exception> task) { // 委托任务给等待者：将发射任务委托给客户端线程执行
    completableFuture.complete(task); // 完成Future并传入发射任务，客户端接收后需要执行该任务
  }

  boolean isReady() { // 检查是否就绪：判断Slot的值是否已设置
    return value.get() != null; // 返回值是否不为null
  }

  boolean isDone() { // 检查是否完成：判断客户端是否已获取结果
    return isDone.get(); // 返回完成状态标志
  }
}
