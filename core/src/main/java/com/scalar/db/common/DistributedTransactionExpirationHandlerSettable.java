package com.scalar.db.common;

import com.scalar.db.api.DistributedTransaction;
import java.util.function.BiConsumer;

@FunctionalInterface
public interface DistributedTransactionExpirationHandlerSettable { // 定义一个函数式接口，用于设置分布式事务的过期处理器，该接口允许为事务管理器配置一个自定义的过期处理逻辑
  void setTransactionExpirationHandler(BiConsumer<String, DistributedTransaction> handler); // 设置事务过期处理器方法，接收一个双参数的BiConsumer函数，第一个参数为事务ID字符串，第二个参数为分布式事务对象，当事务过期时将调用此处理器执行相应的清理或处理逻辑
}
