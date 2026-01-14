package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * An optional parameter of {@link Put} for conditional put. {@link Put} with this condition makes // 这是一个Put操作的可选条件参数，表示只有当指定条目存在时Put操作才生效
 * the operation take effect only if a specified entry exists. // 使得Put操作仅在指定条目存在时才会执行
 *
 * @author Hiroyuki Yamada
 */
@Immutable
public class PutIfExists implements MutationCondition { // 实现MutationCondition接口，表示Put操作的条件：仅当记录存在时才执行Put

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder} // 从3.6.0版本开始废弃，将在5.0.0版本移除，建议使用ConditionBuilder来构建条件
   *     to build a condition instead // 使用ConditionBuilder来替代构建条件
   */
  @Deprecated
  public PutIfExists() {} // 默认构造函数，创建一个PutIfExists条件实例

  /**
   * Returns an empty list of {@link ConditionalExpression}s since any conditions are not given to // 返回一个空的ConditionalExpression列表，因为该对象不包含任何具体的条件表达式
   * this object. // 该对象本身不需要额外的条件表达式
   *
   * @return an empty list of {@code ConditionalExpression}s // 返回空的ConditionalExpression列表
   */
  @Override
  @Nonnull
  public List<ConditionalExpression> getExpressions() { // 获取条件表达式列表，PutIfExists不需要额外的表达式，返回空列表
    return Collections.emptyList(); // 返回不可变的空列表
  }

  @Override
  public void accept(MutationConditionVisitor visitor) { // 接受访问者模式的访问，让访问者处理PutIfExists条件
    visitor.visit(this); // 调用访问者的visit方法，传入PutIfExists实例进行处理
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与此对象相等，当满足以下条件时认为相等
   * equal if: // 相等条件如下
   *
   * <ul>
   *   <li>it is also an {@code PutIfExists} // 另一个对象也是PutIfExists类型
   * </ul>
   *
   * @param o an object to be tested for equality // 需要测试相等性的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果相等返回true，否则返回false
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，判断对象相等性
    if (o == this) { // 如果是同一个对象引用，直接返回true
      return true; // 同一对象必然相等
    }
    return o instanceof PutIfExists; // 否则判断o是否为PutIfExists类型
  }

  @Override
  public int hashCode() { // 重写hashCode方法，确保与equals方法一致
    return PutIfExists.class.hashCode(); // 返回PutIfExists类的hashCode值
  }

  @Override
  public String toString() { // 重写toString方法，返回对象的字符串表示
    return MoreObjects.toStringHelper(this).toString(); // 使用MoreObjects工具类生成字符串表示
  }
}
