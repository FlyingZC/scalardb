package com.scalar.db.schemaloader.util.either;// Either工具类的包声明，用于处理可能返回两种不同类型结果的场景

import javax.annotation.Nullable;// 导入可空注解，用于标记可能为null的返回值

public abstract class Either<L, R> {// Either抽象类，泛型L表示Left类型（通常用于错误或异常情况），R表示Right类型（通常用于正常结果），在scalardb的schema-loader中用于统一处理成功和失败两种结果
  public abstract boolean isLeft();// 判断当前Either对象是否持有Left值（即是否为错误或异常情况）

  public abstract boolean isRight();// 判断当前Either对象是否持有Right值（即是否为正常结果）

  @Nullable
  public abstract L getLeft();// 获取Left值，如果当前对象持有Right值则返回null，用于提取错误或异常信息

  @Nullable
  public abstract R getRight();// 获取Right值，如果当前对象持有Left值则返回null，用于提取正常结果
}
