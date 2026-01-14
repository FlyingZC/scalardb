package com.scalar.db.schemaloader.util.either;

import javax.annotation.Nullable;

public class Left<L, R> extends Either<L, R> { // Either类型的左值实现类，用于表示包含左侧值的Either实例，属于Either模式的一部分，用于处理可能失败的操作结果
  @Nullable public final L leftValue; // 左侧值，存储Either对象的左侧数据，可能为null，final表示不可变

  public Left(@Nullable L a) { // 构造函数，初始化Left实例，参数a为左侧值，可为null
    leftValue = a; // 将传入的左侧值赋给成员变量leftValue
  }

  @Override
  public boolean isLeft() { // 判断当前Either对象是否为Left类型，重写父类方法
    return true; // 返回true，表示当前对象确实是Left类型
  }

  @Override
  public boolean isRight() { // 判断当前Either对象是否为Right类型，重写父类方法
    return false; // 返回false，表示当前对象不是Right类型
  }

  @Nullable
  @Override
  public L getLeft() { // 获取左侧值，重写父类方法，返回类型为L，可能为null
    return leftValue; // 返回存储的左侧值leftValue
  }

  @Nullable
  @Override
  public R getRight() { // 获取右侧值，重写父类方法，返回类型为R，可能为null
    throw new IllegalStateException("No right"); // 抛出非法状态异常，因为Left对象没有右侧值
  }
}