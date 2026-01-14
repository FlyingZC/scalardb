package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * An optional parameter of {@link Update} for conditional update. {@link Update} with this
 * condition makes the operation take effect only if a specified condition is met.
 */
@Immutable
public class UpdateIf implements MutationCondition { // UpdateIf类：实现了MutationCondition接口，用于Update操作的更新条件，表示只有当满足指定条件时更新操作才生效，属于ScalarDB条件更新机制的核心条件类，使用不可变设计模式确保线程安全
  private final List<ConditionalExpression> expressions; // 成员变量：存储条件表达式的不可变列表，每个ConditionalExpression代表一个具体的条件判断逻辑，如列值比较、范围判断等，在ScalarDB中用于构建复杂的更新条件判断

  /**
   * Constructs a {@code UpdateIf} with the specified list of conditional expressions.
   *
   * @param expressions a list of expressions specified with {@code ConditionalExpression}s
   */
  UpdateIf(List<ConditionalExpression> expressions) { // 构造方法：使用指定的条件表达式列表创建UpdateIf实例，通过包级私有访问权限控制对象的创建，通常通过UpdateBuilder等构建器实例化
    checkNotNull(expressions); // 校验参数：使用Guava的Preconditions.checkNotNull验证条件表达式列表不能为null，确保后续操作的空指针安全
    this.expressions = ImmutableList.copyOf(expressions); // 创建不可变副本：使用Guava的ImmutableList.copyOf将输入列表转换为不可变列表，防止外部修改影响内部状态，保证UpdateIf对象的线程安全性和不可变性
  }

  /**
   * Returns the immutable list of conditional expressions.
   *
   * @return an immutable list of conditional expressions
   */
  @Override
  @Nonnull
  public List<ConditionalExpression> getExpressions() { // 方法：获取存储的条件表达式不可变列表，返回的列表类型为ConditionalExpression，用于后续的条件验证和SQL条件生成，@Nonnull注解确保返回值不为null
    return expressions; // 返回成员变量：直接返回不可变的条件表达式列表，由于使用ImmutableList，外部无法修改列表内容，保证了数据的安全性
  }

  @Override
  public void accept(MutationConditionVisitor visitor) { // 方法：接受访问者模式中的访问者对象，实现MutationCondition接口的accept方法，用于支持对条件表达式的遍历和处理，是访问者设计模式的核心方法
    visitor.visit(this); // 调用访问者的visit方法：将当前UpdateIf对象传递给访问者，由访问者决定如何处理UpdateIf条件，实现了条件处理逻辑与条件对象定义的解耦
  }

  @Override
  public int hashCode() { // 方法：计算对象的哈希码，基于条件表达式列表生成，用于支持HashMap、HashSet等基于哈希的集合操作
    return Objects.hash(expressions); // 使用Objects.hash方法：基于expressions列表计算哈希值，确保相等的UpdateIf对象具有相同的哈希码，满足Java对象equals和hashCode契约
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code UpdateIf} and
   *   <li>both instances have the same expressions
   *   </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 方法：判断当前对象与另一个对象是否相等，用于条件比较和集合去重，遵循Java对象相等性判断规范
    if (o == this) { // 快速路径：判断是否为同一个对象引用，如果是则直接返回true，避免不必要的后续比较
      return true; // 返回true：对象引用相同，判定为相等
    }
    if (!(o instanceof UpdateIf)) { // 类型检查：判断目标对象是否为UpdateIf类型，如果不是则直接返回false，确保类型安全
      return false; // 返回false：类型不匹配，判定为不相等
    }
    UpdateIf other = (UpdateIf) o; // 类型转换：将目标对象强制转换为UpdateIf类型，以便访问其expressions成员变量进行深度比较
    return expressions.equals(other.expressions); // 深度比较：比较两个UpdateIf对象的expressions列表是否相等，使用List的equals方法进行元素级比较
  }

  @Override
  public String toString() { // 方法：生成对象的字符串表示，用于调试、日志输出和异常信息展示，提供人类可读的对象状态描述
    return MoreObjects.toStringHelper(this).add("expressions", expressions).toString(); // 使用MoreObjects工具：通过Guava的MoreObjects.toStringHelper构建格式化的字符串，包含类名和expressions列表内容，便于调试和日志记录
  }
}
