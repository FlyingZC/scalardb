package com.scalar.db.api;

import java.util.List;
import javax.annotation.Nonnull;

/**
 * An abstraction for mutation condition.
 *
 * @author Hiroyuki Yamada
 */
public interface MutationCondition { // 变异条件抽象接口，定义数据变更操作（如插入、更新、删除）的条件约束，用于实现条件式变更操作

  /**
   * Returns the list of conditions.
   *
   * @return a list of conditions
   */
  @Nonnull
  List<ConditionalExpression> getExpressions(); // 获取条件表达式列表，返回所有需要满足的条件，用于条件式变更操作的条件判断

  /**
   * Visits the specified visitor
   *
   * @param visitor a visitor object to visit
   */
  void accept(MutationConditionVisitor visitor); // 接受访问者对象，使用访问者模式对条件进行遍历和处理，支持不同类型的条件表达式处理
}
