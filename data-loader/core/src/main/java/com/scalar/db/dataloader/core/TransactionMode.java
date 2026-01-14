package com.scalar.db.dataloader.core; // 数据加载器核心包，包含数据加载操作的核心类和枚举定义

/**
 * Defines the transaction mode for data loader operations. This determines how data operations are
 * executed within ScalarDB.
 */
public enum TransactionMode { // 定义数据加载器操作的事务模式枚举，决定数据操作在ScalarDB中的执行方式

  /**
   * Single CRUD mode: Executes each operation independently without transactional context. Each
   * operation is atomic but there are no guarantees across multiple operations.
   */
  SINGLE_CRUD, // 单个CRUD模式：独立执行每个操作，无事务上下文，每个操作原子但跨操作无保证

  /**
   * Consensus commit mode: Groups multiple operations into distributed transactions with ACID
   * guarantees. Ensures atomicity and consistency across multiple operations through consensus
   * commit protocol.
   */
  CONSENSUS_COMMIT // 共识提交模式：将多个操作分组为具有ACID保证的分布式事务，通过共识提交协议确保跨操作的原子性和一致性
}
