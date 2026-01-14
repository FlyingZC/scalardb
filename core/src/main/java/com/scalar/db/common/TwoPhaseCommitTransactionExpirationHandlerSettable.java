package com.scalar.db.common;

import com.scalar.db.api.TwoPhaseCommitTransaction;
import java.util.function.BiConsumer;

@FunctionalInterface
public interface TwoPhaseCommitTransactionExpirationHandlerSettable { // 这是一个函数式接口，定义了设置两阶段提交事务过期处理器的能力，用于在事务超时时执行自定义的清理或处理逻辑
  void setTransactionExpirationHandler(BiConsumer<String, TwoPhaseCommitTransaction> handler); // 设置事务过期处理器，接收一个BiConsumer函数，参数为事务ID和事务对象，用于在事务过期时执行回调处理
}
