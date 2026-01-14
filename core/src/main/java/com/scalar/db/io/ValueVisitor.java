package com.scalar.db.io;

/**
 * A visitor interface to traverse multiple {@code Value}s // 一个访问者接口，用于遍历多个Value对象，采用访问者设计模式以支持对不同类型的Value进行统一处理
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
 */
@Deprecated
public interface ValueVisitor { // 定义值访问者接口，用于在ScalarDB框架中访问和处理不同类型的值对象

  void visit(BooleanValue value); // 访问布尔类型值的方法，用于处理BooleanValue对象的遍历逻辑

  void visit(IntValue value); // 访问整数类型值的方法，用于处理IntValue对象的遍历逻辑

  void visit(BigIntValue value); // 访问长整数类型值的方法，用于处理BigIntValue对象的遍历逻辑

  void visit(FloatValue value); // 访问浮点数类型值的方法，用于处理FloatValue对象的遍历逻辑

  void visit(DoubleValue value); // 访问双精度浮点数类型值的方法，用于处理DoubleValue对象的遍历逻辑

  void visit(TextValue value); // 访问文本类型值的方法，用于处理TextValue对象的遍历逻辑

  void visit(BlobValue value); // 访问二进制大对象类型值的方法，用于处理BlobValue对象的遍历逻辑
}
