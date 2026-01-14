package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * An optional parameter of {@link Delete} for conditional delete. {@link Delete} with this
 * condition makes the operation take effect only if a specified entry exists.
 *
 * @author Hiroyuki Yamada
 */
@Immutable
public class DeleteIfExists implements MutationCondition { // 表示Delete操作的"仅当记录存在时删除"条件类，属于MutationCondition接口的实现，用于条件删除场景，确保删除操作仅在目标记录存在时才生效

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link ConditionBuilder}
   *     to build a condition instead
   */
  @Deprecated
  public DeleteIfExists() {} // 无参构造函数，从3.6.0版本开始已废弃，建议使用ConditionBuilder来构建条件，将在5.0.0版本中移除

  /**
   * Returns an empty list of {@link ConditionalExpression}s since any conditions are not given to
   * this object.
   *
   * @return an empty list of {@code ConditionalExpression}s
   */
  @Override
  @Nonnull
  public List<ConditionalExpression> getExpressions() { // 返回条件表达式列表，由于DeleteIfExists不需要额外的条件表达式，因此返回空列表
    return Collections.emptyList(); // 返回不可变的空列表，表示该条件对象不包含任何具体的条件表达式
  }

  @Override
  public void accept(MutationConditionVisitor visitor) { // 访问者模式方法，接受MutationConditionVisitor访问者对象，让访问者处理当前条件对象
    visitor.visit(this); // 调用访问者的visit方法，将当前DeleteIfExists对象传递给访问者进行处理
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>it is also an {@code DeleteIfExists}
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 判断两个对象是否相等，DeleteIfExists对象相等只需要判断类型是否相同
    if (o == this) { // 如果是同一个对象引用，直接返回true
      return true;
    }
    return o instanceof DeleteIfExists; // 判断对象o是否是DeleteIfExists类型，是则返回true，否则返回false
  }

  @Override
  public int hashCode() { // 计算对象的哈希码，用于HashMap等数据结构，使用DeleteIfExists类的hashCode
    return DeleteIfExists.class.hashCode(); // 返回DeleteIfExists类的哈希码，确保所有DeleteIfExists实例具有相同的哈希码
  }

  @Override
  public String toString() { // 将对象转换为字符串表示，用于调试和日志输出
    return MoreObjects.toStringHelper(this).toString(); // 使用Google Guava的MoreObjects工具类生成字符串表示
  }
}
