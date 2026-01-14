package com.scalar.db.transaction.consensuscommit;

import java.util.concurrent.Future;

public interface BeforePreparationHook { // 准备前钩子接口，用于在事务准备阶段之前执行自定义逻辑，允许用户在Consensus Commit协议的准备阶段前插入自定义处理逻辑
  Future<Void> handle( // 处理方法，在事务准备阶段之前被调用，返回Future以支持异步处理
      TransactionTableMetadataManager transactionTableMetadataManager, TransactionContext context); // 参数：事务表元数据管理器用于获取表元数据信息，事务上下文包含当前事务的状态和相关信息
}
