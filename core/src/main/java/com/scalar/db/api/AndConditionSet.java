package com.scalar.db.api;

import com.google.common.collect.ImmutableSet;
import java.util.Objects;
import java.util.Set;
import javax.annotation.concurrent.Immutable;

/**
 * An and-wise set of {@link ConditionalExpression} used for specifying arbitrary conditions in
 * {@link Selection} operations.
 */
@Immutable
public class AndConditionSet { // 用于表示AND逻辑的条件集合类，包含一组条件表达式，这些条件之间是AND关系，用于Selection操作中指定任意条件
  private final ImmutableSet<ConditionalExpression> conditions; // 存储条件表达式的不可变集合，使用ImmutableSet确保线程安全和不可变性

  AndConditionSet(ImmutableSet<ConditionalExpression> conditions) { // 包级私有的构造函数，接收一个不可变的条件表达式集合作为参数
    this.conditions = conditions; // 将传入的条件表达式集合赋值给成员变量
  }

  /**
   * Returns the set of {@code ConditionalExpression}.
   *
   * @return set of {@code ConditionalExpression}
   */
  public Set<ConditionalExpression> getConditions() { // 获取条件表达式集合的公共方法，返回存储的条件集合
    return conditions; // 返回成员变量conditions，由于是ImmutableSet，返回的是不可变视图
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code AndConditionSet}
   *   <li>both instances have the same set of {@code ConditionalExpression}
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写Object类的equals方法，用于比较两个AndConditionSet对象是否相等
    if (o == this) { // 首先检查是否是同一个对象引用，如果是则直接返回true
      return true; // 同一对象引用必然相等
    }
    if (!(o instanceof AndConditionSet)) { // 检查传入对象是否是AndConditionSet类型的实例
      return false; // 如果不是AndConditionSet类型，则不相等
    }
    AndConditionSet other = (AndConditionSet) o; // 将传入对象强制转换为AndConditionSet类型
    return conditions.equals(other.conditions); // 比较两个对象的conditions集合是否相等
  }

  @Override
  public int hashCode() { // 重写Object类的hashCode方法，用于支持基于HashMap等数据结构的存储
    return Objects.hash(conditions); // 使用Objects.hash方法基于conditions集合生成哈希码
  }

  @Override
  public String toString() { // 重写Object类的toString方法，用于返回对象的字符串表示
    return conditions.toString(); // 直接返回conditions集合的字符串表示形式
  }
}
