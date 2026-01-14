package com.scalar.db.util;

@FunctionalInterface
public interface ThrowableSupplier<R, T extends Throwable> { // 定义一个泛型函数式接口，用于表示可能抛出指定类型异常的供应商操作，在 Scalardb 框架中用于支持函数式编程中需要抛出受检异常的场景
  R get() throws T; // 获取一个结果对象，可能抛出类型为 T 的异常，这是该函数式接口的核心抽象方法
}
