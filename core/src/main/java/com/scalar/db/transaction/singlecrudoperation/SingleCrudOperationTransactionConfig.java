package com.scalar.db.transaction.singlecrudoperation;

import javax.annotation.concurrent.Immutable;

@Immutable
public class SingleCrudOperationTransactionConfig { // 单次CRUD操作事务配置类，用于定义单次CRUD操作事务管理器的配置信息，该类是不可变的，确保线程安全
  public static final String TRANSACTION_MANAGER_NAME = "single-crud-operation"; // 定义单次CRUD操作事务管理器的名称常量，用于标识和配置该特定类型的事务管理器
}
