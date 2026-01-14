package com.scalar.db.transaction.consensuscommit;

import com.google.common.collect.ImmutableList;
import com.scalar.db.api.Selection;
import com.scalar.db.exception.transaction.CrudConflictException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;

public class UncommittedRecordException extends CrudConflictException { // 未提交记录异常类，用于标识在读取操作中遇到未提交的事务记录，继承自CrudConflictException以表示读写冲突

  private final Selection selection; // 选择操作对象，表示引发异常的查询选择操作，用于追踪是哪个查询操作发现了未提交的记录
  private final List<TransactionResult> results; // 事务结果列表，包含导致异常的具体未提交记录结果，使用不可变列表确保线程安全

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许直接暴露引用参数，因为ImmutableList是不可变的
  public UncommittedRecordException( // 构造函数，用于创建未提交记录异常实例，初始化选择操作和结果列表
      Selection selection, TransactionResult result, String message, String transactionId) { // 参数：选择操作对象、未提交的事务结果、错误消息、事务ID
    super(message, transactionId); // 调用父类CrudConflictException的构造函数，传递错误消息和事务ID
    this.selection = selection; // 将选择操作对象赋值给成员变量，用于后续查询操作追踪
    results = ImmutableList.of(result); // 将单个事务结果封装为不可变列表，确保结果集合不可被修改
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告，允许直接暴露成员变量引用，因为Selection对象通常是不可变的
  public Selection getSelection() { // 获取选择操作对象的getter方法
    return selection; // 返回引发异常的选择操作对象
  }

  public List<TransactionResult> getResults() { // 获取事务结果列表的getter方法
    return results; // 返回包含未提交记录的不可变结果列表
  }
}
