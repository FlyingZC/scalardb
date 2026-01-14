package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * An optional parameter of {@link Put} for conditional put. {@link Put} with this condition makes // Put操作的可选条件参数，使Put操作仅在指定条目不存在时才生效
 * the operation take effect only if a specified entry does not exist.
 *
 * @author Hiroyuki Yamada
 */
@Immutable
public class PutIfNotExists implements MutationCondition { // 表示Put操作的条件类，实现MutationCondition接口，用于实现"仅当不存在时才插入"的语义

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder} // 自3.6.0版本起已弃用，将在5.0.0版本移除，建议使用ConditionBuilder构建条件
   *     to build a condition instead
   */
  @Deprecated
  public PutIfNotExists() {} // 无参构造函数，创建PutIfNotExists条件对象实例

  /**
   * Returns an empty list of {@link ConditionalExpression}s since any conditions are not given to // 返回空的条件表达式列表，因为PutIfNotExists本身就是一个完整的条件，不需要额外的表达式
   * this object.
   *
   * @return an empty list of {@code ConditionalExpression}s
   */
  @Override
  @Nonnull
  public List<ConditionalExpression> getExpressions() {
    return Collections.emptyList(); // 返回不可变的空列表，表示没有额外的条件表达式
  }

  @Override
  public void accept(MutationConditionVisitor visitor) {
    visitor.visit(this); // 使用访问者模式，让访问者处理PutIfNotExists条件对象
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与当前对象相等，当且仅当另一个对象也是PutIfNotExists类型时才认为相等
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code PutIfNotExists}
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) {
    if (o == this) { // 如果是同一个对象引用，直接返回true
      return true;
    }
    return o instanceof PutIfNotExists; // 判断对象是否为PutIfNotExists类型
  }

  @Override
  public int hashCode() {
    return PutIfNotExists.class.hashCode(); // 返回PutIfNotExists类的hashCode，所有PutIfNotExists实例具有相同的哈希值
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(this).toString(); // 使用Google Guava的MoreObjects工具类生成对象的字符串表示
  }
}
