package com.scalar.db.util.groupcommit; // 声明包名，该类属于groupcommit工具包

import com.google.common.util.concurrent.MoreExecutors; // 导入Google Guava的并发工具类，用于优雅关闭线程池
import com.google.common.util.concurrent.ThreadFactoryBuilder; // 导入线程工厂构建器，用于创建自定义命名的线程
import com.google.common.util.concurrent.Uninterruptibles; // 导入不可中断的睡眠工具类，用于线程休眠
import java.io.Closeable; // 导入Closeable接口，使该类支持资源关闭操作
import java.util.concurrent.BlockingQueue; // 导入阻塞队列接口，用于存储待处理的任务项
import java.util.concurrent.ExecutorService; // 导入执行器服务接口，用于管理后台线程的执行
import java.util.concurrent.Executors; // 导入Executors工具类，用于创建线程池
import java.util.concurrent.TimeUnit; // 导入时间单位枚举，用于指定时间间隔
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，标记该类是线程安全的
import org.slf4j.Logger; // 导入SLF4J日志接口，用于记录日志
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂，用于创建Logger实例

@ThreadSafe // 标记该类为线程安全类，可在多线程环境下安全使用
abstract class BackgroundWorker<T> implements Closeable { // 抽象后台工作器类，使用泛型T表示待处理项类型，实现了Closeable接口以支持资源清理
  private static final Logger logger = LoggerFactory.getLogger(BackgroundWorker.class); // 创建静态日志记录器，用于记录该类的运行日志
  private final BlockingQueue<T> queue; // 阻塞队列，用于存储待处理的任务项，支持线程安全的入队和出队操作
  private final ExecutorService executorService; // 单线程执行器服务，用于在后台线程中持续处理队列中的任务
  private final long timeoutCheckIntervalMillis; // 超时检查间隔时间（毫秒），控制处理失败后的重试等待时间
  private final RetryMode retryMode; // 重试模式枚举，决定处理失败时的重试策略（保留在队列头部或重新入队到尾部）

  enum RetryMode { // 定义重试模式枚举，指定处理失败时的行为
    KEEP_AT_HEAD, // 保持头部模式：处理失败时，任务项保留在队列头部，等待下次重试
    RE_ENQUEUE // 重新入队模式：处理失败时，任务项被移到队列尾部，让其他任务有机会处理
  }

  BackgroundWorker(String threadName, long timeoutCheckIntervalMillis, RetryMode retryMode) { // 构造函数，初始化后台工作器，参数包括线程名称、超时检查间隔和重试模式
    this.executorService = // 初始化执行器服务，创建单线程的守护线程池
        Executors.newSingleThreadExecutor( // 使用Executors创建单线程执行器
            new ThreadFactoryBuilder().setDaemon(true).setNameFormat(threadName + "-%d").build()); // 使用ThreadFactoryBuilder构建线程工厂，设置为守护线程并指定线程名称格式
    this.timeoutCheckIntervalMillis = timeoutCheckIntervalMillis; // 设置超时检查间隔时间，用于控制重试等待时长
    this.retryMode = retryMode; // 设置重试模式，决定处理失败时的重试策略
    this.queue = createQueue(); // 调用抽象方法创建队列实例，由子类实现具体的队列类型
    startExecutorService(); // 启动执行器服务，开始后台处理循环
  }

  abstract BlockingQueue<T> createQueue(); // 抽象方法，由子类实现具体的阻塞队列创建逻辑

  void add(T item) { // 向队列中添加一个待处理项
    queue.add(item); // 将任务项加入到阻塞队列中，如果队列已满则阻塞等待
  }

  int size() { // 获取队列中当前待处理项的数量
    return queue.size(); // 返回队列的大小
  }

  private void startExecutorService() { // 启动执行器服务的方法，在后台线程中运行主处理循环
    executorService.execute( // 提交一个任务到执行器服务，在单线程中执行
        () -> { // 使用Lambda表达式定义任务逻辑
          while (!executorService.isShutdown()) { // 持续循环，直到执行器服务被关闭
            try { // 捕获处理过程中可能出现的异常
              process(); // 调用process方法处理队列中的任务项
            } catch (Exception e) { // 捕获所有异常类型
              if (Thread.currentThread().isInterrupted()) { // 检查当前线程是否被中断
                logger.warn("Interrupted"); // 记录中断警告日志
                return; // 线程被中断，退出循环
              }

              logger.warn("Unexpected exception occurred. Retrying...", e); // 记录异常警告日志，表示将重试
              Uninterruptibles.sleepUninterruptibly( // 使用不可中断的睡眠方法休眠指定时间
                  timeoutCheckIntervalMillis, TimeUnit.MILLISECONDS); // 休眠超时检查间隔时间，避免频繁重试
            }
          }
        });
  }

  abstract boolean processItem(T item); // 抽象方法，由子类实现具体的任务项处理逻辑，返回true表示处理完成可移除，false表示需要保留

  private void process() { // 处理队列中任务项的核心方法
    T item = queue.peek(); // 查看队列头部的任务项，但不移除，返回null表示队列为空

    if (item != null) { // 如果队列中有任务项
      boolean shouldRemove = processItem(item); // 调用抽象方法处理任务项，获取是否应该移除的标志
      if (shouldRemove) { // 如果处理成功，应该移除该任务项
        // Remove the handled item.
        T removed = queue.poll(); // 从队列中移除并返回头部的任务项
        // Check if the removed group is expected just in case.
        if (removed == null || !removed.equals(item)) { // 检查移除的任务项是否与之前查看的一致
          logger.error( // 记录错误日志，表示移除的任务项与预期不符，可能存在并发问题
              "This removed item is unexpectedly different from the item checked before. This might be a bug. Retrying. Expected: {}, Actual: {}",
              item,
              removed); // 记录预期和实际的任务项
          // Keep the unexpected fetched item by re-enqueuing it.
          if (removed != null) { // 如果移除的任务项不为null
            queue.add(removed); // 将意外获取的任务项重新加入队列
          }
        }
        // No wait is needed.
        return; // 处理完成，直接返回，不需要等待
      }

      // Keep the dequeued item.

      if (retryMode == RetryMode.RE_ENQUEUE) { // 如果重试模式是重新入队
        // Move the item to the tail if configured.
        T removed = queue.poll(); // 从队列中移除头部的任务项
        // Check if the removed slot is expected just in case.
        if (removed == null || !removed.equals(item)) { // 检查移除的任务项是否与之前查看的一致
          logger.error( // 记录错误日志，表示获取的任务项与预期不符
              "The fetched item isn't same as the item checked before. Expected: {}, Actual: {}",
              item,
              removed); // 记录预期和实际的任务项
        }
        // Re-enqueue the fetched.
        if (removed != null) { // 如果移除的任务项不为null
          queue.add(removed); // 将任务项重新加入队列尾部
        }
      }
    }

    // TODO: Current behavior to wait for a while if the first item isn't ready works well if
    //       `retryMode` is KEEP_AT_HEAD. But in case of MOVE_TO_TAIL, it's likely the second item
    //       and/or subsequent items are ready, and waiting when the first item isn't ready leads in
    //       slowdown to scan all items. Some performance improvement is needed.
    Uninterruptibles.sleepUninterruptibly(timeoutCheckIntervalMillis, TimeUnit.MILLISECONDS); // 休眠指定的超时检查间隔时间，避免CPU空转
  }

  @Override
  public void close() { // 实现Closeable接口的close方法，用于优雅关闭后台工作器
    MoreExecutors.shutdownAndAwaitTermination(executorService, 10, TimeUnit.SECONDS); // 使用Guava工具优雅关闭线程池，等待最多10秒让任务完成
  }
}
