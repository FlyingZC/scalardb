package com.scalar.db.schemaloader.util.either;

import javax.annotation.Nullable;

public class Right<L, R> extends Either<L, R> { // Either模式的Right实现类，用于封装和表示右侧值，继承自Either基类，支持泛型参数L（左侧值类型）和R（右侧值类型）
  @Nullable public final R rightValue; // 右侧值的存储字段，使用final修饰确保不可变性，@Nullable注解表示该值可以为null，这是Either模式中实际存储的右侧数据

  public Right(@Nullable R b) { // Right类的构造函数，接收一个可能为null的右侧值参数b，用于初始化Right对象
    rightValue = b; // 将传入的右侧值参数b赋值给rightValue字段，完成对象的初始化
  }

  @Override
  public boolean isLeft() { // 重写父类Either的方法，判断当前对象是否为Left类型（即包含左侧值）
    return false; // 返回false，因为Right对象不包含左侧值，这是Either模式中类型判定的核心逻辑
  }

  @Override
  public boolean isRight() { // 重写父类Either的方法，判断当前对象是否为Right类型（即包含右侧值）
    return true; // 返回true，因为Right对象明确包含右侧值，这是Either模式中类型判定的核心逻辑
  }

  @Nullable
  @Override
  public L getLeft() { // 重写父类Either的方法，尝试获取左侧值，@Nullable注解表示返回值可能为null
    throw new IllegalStateException("No left"); // 抛出非法状态异常，因为Right对象不包含左侧值，调用此方法违反了Either模式的使用约定
  }

  @Nullable
  @Override
  public R getRight() { // 重写父类Either的方法，获取右侧值，@Nullable注解表示返回值可能为null
    return rightValue; // 返回存储的rightValue字段，提供对Either模式中右侧值的访问
  }
}
