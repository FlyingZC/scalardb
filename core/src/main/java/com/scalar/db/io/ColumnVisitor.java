package com.scalar.db.io;

/** A visitor interface to traverse multiple {@code Column}s */
public interface ColumnVisitor { // 访问者接口，用于遍历和处理多种类型的 Column 对象，采用访问者设计模式，实现对不同类型列的统一操作
  void visit(BooleanColumn column); // 访问布尔类型列，处理 BooleanColumn 对象的逻辑

  void visit(IntColumn column); // 访问整数类型列，处理 IntColumn 对象的逻辑

  void visit(BigIntColumn column); // 访问长整型列，处理 BigIntColumn 对象的逻辑

  void visit(FloatColumn column); // 访问浮点类型列，处理 FloatColumn 对象的逻辑

  void visit(DoubleColumn column); // 访问双精度浮点类型列，处理 DoubleColumn 对象的逻辑

  void visit(TextColumn column); // 访问文本类型列，处理 TextColumn 对象的逻辑

  void visit(BlobColumn column); // 访问二进制大对象类型列，处理 BlobColumn 对象的逻辑

  void visit(DateColumn column); // 访问日期类型列，处理 DateColumn 对象的逻辑

  void visit(TimeColumn column); // 访问时间类型列，处理 TimeColumn 对象的逻辑

  void visit(TimestampColumn column); // 访问时间戳类型列，处理 TimestampColumn 对象的逻辑

  void visit(TimestampTZColumn column); // 访问带时区的时间戳类型列，处理 TimestampTZColumn 对象的逻辑
}
