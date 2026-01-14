package com.scalar.db.util;

@FunctionalInterface
public interface ThrowableFunction<A, R, T extends Throwable> { // 定义一个函数式接口，表示可能抛出受检异常的函数，参数类型为A，返回值类型为R，可能抛出的异常类型为T（继承自Throwable），在scalardb框架中用于处理可能抛出异常的函数式操作
  R apply(A arg) throws T; // 应用函数的核心方法，接收类型为A的参数arg，返回类型为R的结果，声明可能抛出类型为T的异常，支持在函数式编程中处理异常场景
}
