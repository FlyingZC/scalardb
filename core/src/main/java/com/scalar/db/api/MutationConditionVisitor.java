package com.scalar.db.api;

/**
 * A visitor class for {@code MutationCondition}
 *
 * @author Hiroyuki Yamada
 */
public interface MutationConditionVisitor { // 访问者模式接口，用于遍历和处理不同类型的 MutationCondition 条件对象，在 ScalarDB 框架中用于条件变异操作的类型安全分发

  void visit(PutIf condition); // 访问 PutIf 条件对象，处理带有条件表达式的 Put 操作，通常用于满足特定条件时才执行插入或更新

  void visit(PutIfExists condition); // 访问 PutIfExists 条件对象，处理仅当记录已存在时才执行的 Put 操作，用于确保数据存在性验证

  void visit(PutIfNotExists condition); // 访问 PutIfNotExists 条件对象，处理仅当记录不存在时才执行的 Put 操作，用于实现幂等性插入防止重复

  void visit(DeleteIf condition); // 访问 DeleteIf 条件对象，处理带有条件表达式的 Delete 操作，仅在满足指定条件时删除记录

  void visit(DeleteIfExists condition); // 访问 DeleteIfExists 条件对象，处理仅当记录存在时才执行的 Delete 操作，避免删除不存在的记录

  void visit(UpdateIf condition); // 访问 UpdateIf 条件对象，处理带有条件表达式的 Update 操作，仅在满足特定条件时更新记录

  void visit(UpdateIfExists condition); // 访问 UpdateIfExists 条件对象，处理仅当记录存在时才执行的 Update 操作，确保更新操作的目标记录存在
}
