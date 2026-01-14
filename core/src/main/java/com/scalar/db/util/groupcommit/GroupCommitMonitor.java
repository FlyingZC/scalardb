package com.scalar.db.util.groupcommit;

import com.google.common.util.concurrent.MoreExecutors;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.common.util.concurrent.Uninterruptibles;
import java.io.Closeable;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class GroupCommitMonitor implements Closeable { // 组提交监控器类，负责定期输出组提交的指标信息，使用单线程执行器实现定时监控功能，实现了Closeable接口以支持资源清理
  private static final Logger logger = LoggerFactory.getLogger(GroupCommitMonitor.class); // 日志记录器，用于输出组提交指标的监控信息
  private final ExecutorService executorService; // 单线程执行器，用于执行周期性的指标输出任务

  GroupCommitMonitor(String label, Supplier<GroupCommitMetrics> metricsSupplier) { // 构造函数，初始化组提交监控器，label参数用于标识监控器的名称，metricsSupplier用于获取当前的组提交指标
    executorService = // 初始化单线程执行器，用于执行监控任务
        Executors.newSingleThreadExecutor( // 创建单线程执行器
            new ThreadFactoryBuilder() // 使用Guava的线程工厂构建器
                .setDaemon(true) // 设置线程为守护线程，当JVM退出时不会阻止程序终止
                .setNameFormat(label + "-group-commit-monitor-%d") // 设置线程名称格式，包含label标签和线程编号
                .build()); // 构建线程工厂
    startExecutorService(metricsSupplier); // 启动执行器服务，开始执行周期性的指标输出任务
  }

  private void startExecutorService(Supplier<GroupCommitMetrics> metricsSupplier) { // 启动执行器服务方法，metricsSupplier用于获取当前的组提交指标数据
    Runnable print = // 定义打印任务，用于输出当前的组提交指标
        () -> // Lambda表达式，定义无参数的Runnable任务
            logger.info( // 使用info级别日志输出指标信息
                "Timestamp={}, GroupCommitMetrics={}", Instant.now(), metricsSupplier.get()); // 输出当前时间戳和组提交指标数据

    executorService.execute( // 在执行器中提交监控任务
        () -> { // Lambda表达式，定义监控任务的具体逻辑
          while (!executorService.isShutdown()) { // 循环执行，直到执行器被关闭
            print.run(); // 执行打印任务，输出当前指标
            Uninterruptibles.sleepUninterruptibly(1, TimeUnit.SECONDS); // 不可中断地休眠1秒，实现每秒输出一次指标
          } // 循环结束，执行器已关闭
          print.run(); // 执行器关闭后，最后再输出一次指标信息
        }); // 监控任务定义结束
  }

  @Override
  public void close() { // 关闭监控器方法，释放执行器资源，实现Closeable接口的close方法
    MoreExecutors.shutdownAndAwaitTermination(executorService, 10, TimeUnit.SECONDS); // 使用Guava工具优雅地关闭执行器，等待最多10秒让任务完成
  }
}
