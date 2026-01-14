package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * An optional parameter of {@link Put} for conditional put. {@link Put} with this condition makes
 * the operation take effect only if a specified condition is met. // 一个用于条件Put的可选参数，Put操作只有在满足指定条件时才会生效
 */
@Immutable
public class PutIf implements MutationCondition { // 定义PutIf类，实现MutationCondition接口，表示Put操作的执行条件
  private final List<ConditionalExpression> expressions; // 存储条件表达式的列表，每个表达式定义了Put操作必须满足的条件

  /**
   * Constructs a {@code PutIf} with the specified conditional expressions. // 使用指定的条件表达式构造PutIf实例
   *
   * @param expressions a variable length expressions specified with {@code ConditionalExpression}s // 可变长度的条件表达式参数
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead // 自3.6.0版本起已弃用，将在5.0.0版本移除，建议使用ConditionBuilder来构建条件
   */
  @Deprecated
  public PutIf(ConditionalExpression... expressions) { // 使用可变参数构造PutIf对象
    checkNotNull(expressions); // 检查表达式参数是否为null，防止空指针异常
    this.expressions = new ArrayList<>(expressions.length); // 初始化表达式列表，预设容量为传入表达式的数量
    this.expressions.addAll(Arrays.asList(expressions)); // 将所有条件表达式添加到列表中
  }

  /**
   * Constructs a {@code PutIf} with the specified list of conditional expressions. // 使用条件表达式列表构造PutIf实例
   *
   * @param expressions a list of expressions specified with {@code ConditionalExpression}s // 条件表达式列表参数
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead // 自3.6.0版本起已弃用，将在5.0.0版本移除，建议使用ConditionBuilder来构建条件
   */
  @Deprecated
  public PutIf(List<ConditionalExpression> expressions) { // 使用列表参数构造PutIf对象
    checkNotNull(expressions); // 检查表达式列表参数是否为null，防止空指针异常
    this.expressions = new ArrayList<>(expressions.size()); // 初始化表达式列表，预设容量为传入列表的大小
    this.expressions.addAll(expressions); // 将所有条件表达式添加到列表中
  }

  /**
   * Returns the immutable list of conditional expressions. // 返回不可变的条件表达式列表
   *
   * @return an immutable list of conditional expressions // 不可变的条件表达式列表
   */
  @Override
  @Nonnull
  public List<ConditionalExpression> getExpressions() { // 获取条件表达式列表的方法
    return ImmutableList.copyOf(expressions); // 返回表达式列表的不可变副本，防止外部修改
  }

  @Override
  public void accept(MutationConditionVisitor visitor) { // 接受访问者模式的方法，允许外部访问者处理此条件对象
    visitor.visit(this); // 调用访问者的visit方法，将当前PutIf对象传递给访问者进行处理
  }

  @Override
  public int hashCode() { // 重写hashCode方法，用于支持HashMap等基于哈希的集合
    return Objects.hash(expressions); // 基于表达式列表计算哈希值
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if: // 判断其他对象是否与此对象相等，当满足以下条件时认为相等：
   *
   * <ul>
   *   <li>it is also an {@code PutIf} and // 对象也是PutIf类型
   *   <li>both instances have the same expressions // 两个实例具有相同的条件表达式
   * </ul>
   *
   * @param o an object to be tested for equality // 待测试相等性的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果相等返回true，否则返回false
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个PutIf对象是否相等
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof PutIf)) { // 检查对象是否是PutIf类型
      return false; // 如果不是PutIf类型，返回false
    }
    PutIf other = (PutIf) o; // 将对象转换为PutIf类型
    return expressions.equals(other.expressions); // 比较两个对象的表达式列表是否相等
  }

  @Override
  public String toString() { // 重写toString方法，用于生成对象的字符串表示
    return MoreObjects.toStringHelper(this).add("expressions", expressions).toString(); // 使用MoreObjects工具类生成包含表达式信息的字符串
  }
}
