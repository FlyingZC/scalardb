package com.scalar.db.api;

import com.google.common.collect.ImmutableSet;
import java.util.Objects;
import java.util.Set;
import javax.annotation.concurrent.Immutable;

/**
 * An or-wise set of {@link ConditionalExpression} used for specifying arbitrary conditions in
 * {@link Selection} operations.
 */
@Immutable
public class OrConditionSet { // 表示一个逻辑"或"关系的条件表达式集合，用于在Selection操作中指定任意条件，属于scalardb框架的条件表达式构建模块，采用不可变对象设计模式，与ConditionalExpression、Selection等类协作
  private final ImmutableSet<ConditionalExpression> conditions; // 存储条件表达式集合，使用ImmutableSet保证线程安全性和不可变性，类型为ConditionalExpression，生命周期与对象一致，用于维护多个条件表达式之间的"或"关系

  OrConditionSet(ImmutableSet<ConditionalExpression> conditions) { // 包级私有构造方法，用于创建OrConditionSet实例，参数conditions为条件表达式集合，通过ImmutableSet确保传入的集合不可变
    this.conditions = conditions; // 将传入的条件表达式集合赋值给成员变量，完成对象初始化
  }

  /**
   * Returns the set of {@code ConditionalExpression}.
   *
   * @return set of {@code ConditionalExpression}
   */
  public Set<ConditionalExpression> getConditions() { // 获取条件表达式集合的方法，返回类型为Set<ConditionalExpression>，无参数，用于外部访问存储的条件表达式
    return conditions; // 返回成员变量conditions，即存储的条件表达式集合
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code OrConditionSet}
   *   <li>both instances have the same set of {@code ConditionalExpression}
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写Object类的equals方法，用于判断两个OrConditionSet对象是否相等，参数o为待比较的对象，返回boolean类型表示是否相等
    if (o == this) { // 判断传入对象是否为当前对象自身的引用
      return true; // 如果是同一个对象引用，直接返回true
    }
    if (!(o instanceof OrConditionSet)) { // 判断传入对象是否为OrConditionSet类型
      return false; // 如果不是OrConditionSet类型，返回false，类型不匹配
    }
    OrConditionSet other = (OrConditionSet) o; // 将传入对象强制转换为OrConditionSet类型
    return conditions.equals(other.conditions); // 比较两个对象的conditions集合是否相等，返回比较结果
  }

  @Override
  public int hashCode() { // 重写Object类的hashCode方法，用于生成对象的哈希码，返回int类型，与equals方法保持一致性
    return Objects.hash(conditions); // 使用Objects.hash方法基于conditions集合生成哈希码，确保相等的对象具有相同的哈希码
  }

  @Override
  public String toString() { // 重写Object类的toString方法，用于返回对象的字符串表示，返回String类型
    return conditions.toString(); // 返回conditions集合的字符串表示形式
  }
}
