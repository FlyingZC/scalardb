package com.scalar.db.util;

@FunctionalInterface
public interface ThrowableRunnable<T extends Throwable> { // 定义一个函数式接口，用于声明可能抛出指定类型异常的Runnable，泛型T指定了可能抛出的异常类型，在scalardb框架中用于处理需要异常传播的任务执行场景
  void run() throws T; // 定义run方法，该方法可能抛出类型为T的异常，类似于java.lang.Runnable但支持受检异常，在scalardb中用于那些需要异常处理机制的任务操作
}
