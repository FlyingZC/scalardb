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
 * An optional parameter of {@link Delete} for conditional delete. {@link Delete} with this
 * condition makes the operation take effect only if a specified condition is met.
 *
 * @author Hiroyuki Yamada
 */
@Immutable
public class DeleteIf implements MutationCondition { // DeleteIf类：表示Delete操作的条件删除参数，实现MutationCondition接口，用于在满足特定条件时才执行删除操作，使用@Immutable注解保证线程安全
  private final List<ConditionalExpression> expressions; // 成员变量：存储条件表达式列表，使用final修饰保证不可变性，每个表达式代表一个需要满足的条件

  /**
   * Constructs a {@code DeleteIf} with the specified conditional expressions.
   *
   * @param expressions a variable length expressions specified with {@code ConditionalExpression}s
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public DeleteIf(ConditionalExpression... expressions) { // 构造函数：使用可变参数接收条件表达式数组，已标记为废弃，建议使用ConditionBuilder替代
    checkNotNull(expressions); // 校验参数不为空，如果为null则抛出NullPointerException
    this.expressions = new ArrayList<>(expressions.length); // 初始化ArrayList，容量为表达式数组的长度，避免扩容开销
    this.expressions.addAll(Arrays.asList(expressions)); // 将可变参数数组转换为List并添加到expressions中
  }

  /**
   * Constructs a {@code DeleteIf} with the specified list of conditional expressions.
   *
   * @param expressions a list of expressions specified with {@code ConditionalExpression}s
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public DeleteIf(List<ConditionalExpression> expressions) { // 构造函数：接收条件表达式列表，已标记为废弃，建议使用ConditionBuilder替代
    checkNotNull(expressions); // 校验参数不为空，如果为null则抛出NullPointerException
    this.expressions = new ArrayList<>(expressions.size()); // 初始化ArrayList，容量为表达式列表的大小，避免扩容开销
    this.expressions.addAll(expressions); // 将传入的表达式列表全部添加到expressions中
  }

  /**
   * Returns the immutable list of conditional expressions.
   *
   * @return an immutable list of conditional expressions
   */
  @Override
  @Nonnull
  public List<ConditionalExpression> getExpressions() { // 获取方法：返回不可修改的条件表达式列表副本，使用@Nonnull注解保证返回值不为空
    return ImmutableList.copyOf(expressions); // 使用Guava的ImmutableList.copyOf创建expressions的不可变副本，防止外部修改内部状态
  }

  @Override
  public void accept(MutationConditionVisitor visitor) { // 访问者模式方法：接受访问者对象，让访问者处理当前DeleteIf对象
    visitor.visit(this); // 调用访问者的visit方法，将当前DeleteIf对象传递给访问者进行处理
  }

  @Override
  public int hashCode() { // 哈希码方法：计算对象的哈希值，用于HashMap等数据结构
    return Objects.hash(expressions); // 使用Objects.hash方法基于expressions列表计算哈希值
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code DeleteIf} and
   *   <li>both instances have the same expressions
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 相等性判断方法：判断两个DeleteIf对象是否相等
    if (o == this) { // 首先判断是否为同一个对象引用
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof DeleteIf)) { // 判断对象是否为DeleteIf类型
      return false; // 如果不是DeleteIf类型，返回false
    }
    DeleteIf other = (DeleteIf) o; // 将对象转换为DeleteIf类型
    return expressions.equals(other.expressions); // 比较两个对象的expressions列表是否相等
  }

  @Override
  public String toString() { // 字符串表示方法：返回对象的字符串描述，用于调试和日志输出
    return MoreObjects.toStringHelper(this).add("expressions", expressions).toString(); // 使用Guava的MoreObjects工具类构建包含expressions信息的字符串表示
  }
}
