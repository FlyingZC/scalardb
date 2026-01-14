package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * An optional parameter of {@link Update} for conditional update. {@link Update} with this
 * condition makes the operation take effect only if a specified entry exists.
 *
 * @author Hiroyuki Yamada
 */
@Immutable
public class UpdateIfExists implements MutationCondition { // 实现条件更新接口，表示仅在指定记录存在时才执行更新操作，是 Update 操作的可选条件参数

  /** Constructs a {@code UpdateIfExists}. */
  UpdateIfExists() {} // 私有构造函数，创建 UpdateIfExists 条件对象实例

  /**
   * Returns an empty list of {@link ConditionalExpression}s since any conditions are not given to
   * this object.
   *
   * @return an empty list of {@code ConditionalExpression}s
   */
  @Override
  @Nonnull
  public List<ConditionalExpression> getExpressions() { // 返回空的条件表达式列表，因为 UpdateIfExists 本身就是一个完整的条件，不需要额外的条件表达式
    return Collections.emptyList(); // 返回不可变的空列表，表示该条件对象不包含任何具体的条件表达式
  }

  @Override
  public void accept(MutationConditionVisitor visitor) { // 接受访问者模式，让访问者处理这个条件对象，用于遍历或处理条件树结构
    visitor.visit(this); // 调用访问者的 visit 方法，将当前 UpdateIfExists 对象传递给访问者进行处理
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code UpdateIfExists}
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写 equals 方法，用于比较两个 UpdateIfExists 对象是否相等
    if (o == this) { // 如果是同一个对象引用，直接返回 true
      return true;
    }
    return o instanceof UpdateIfExists; // 否则判断对象是否为 UpdateIfExists 实例，所有 UpdateIfExists 实例都相等
  }

  @Override
  public int hashCode() { // 重写 hashCode 方法，确保与 equals 方法保持一致，用于哈希集合中的对象比较
    return UpdateIfExists.class.hashCode(); // 返回 UpdateIfExists 类的哈希码，所有实例具有相同的哈希码
  }

  @Override
  public String toString() { // 重写 toString 方法，返回对象的字符串表示形式，用于调试和日志输出
    return MoreObjects.toStringHelper(this).toString(); // 使用 Google Guava 的 MoreObjects 工具类生成对象的字符串表示
  }
}
