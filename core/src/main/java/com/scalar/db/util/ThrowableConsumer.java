package com.scalar.db.util;

@FunctionalInterface
public interface ThrowableConsumer<A, T extends Throwable> { // 定义一个支持抛出受检异常的函数式接口，泛型A表示输入参数类型，泛型T表示可能抛出的异常类型，在ScalarDB框架中用于需要处理异常的消费者操作场景
  void accept(A arg) throws T; // 接受一个类型为A的参数并执行消费操作，可能抛出类型为T的受检异常，这是函数式接口的唯一抽象方法，支持Lambda表达式和方法引用
}
