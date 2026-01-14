package com.scalar.db.api;

/**
 * A visitor class for {@link Operation}s
 *
 * @author Hiroyuki Yamada
 */
public interface OperationVisitor { // 操作访问者接口，用于实现对不同类型操作的访问模式处理，在scalardb框架中支持对Get、Scan、Put等操作进行统一处理和分发

  void visit(Get get); // 访问Get操作，用于处理数据读取请求，get参数表示要访问的Get操作对象

  void visit(Scan scan); // 访问Scan操作，用于处理数据扫描请求，scan参数表示要访问的Scan操作对象

  void visit(Put put); // 访问Put操作，用于处理数据插入或更新请求，put参数表示要访问的Put操作对象

  void visit(Delete delete); // 访问Delete操作，用于处理数据删除请求，delete参数表示要访问的Delete操作对象

  void visit(Insert insert); // 访问Insert操作，用于处理数据插入请求，insert参数表示要访问的Insert操作对象

  void visit(Upsert upsert); // 访问Upsert操作，用于处理数据插入或更新（如果存在）请求，upsert参数表示要访问的Upsert操作对象

  void visit(Update update); // 访问Update操作，用于处理数据更新请求，update参数表示要访问的Update操作对象
}
