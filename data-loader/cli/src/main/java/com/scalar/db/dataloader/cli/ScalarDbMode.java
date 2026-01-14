package com.scalar.db.dataloader.cli;

/**
 * The available modes a ScalarDB instance can run in. Determines how ScalarDB interacts with the
 * underlying database.
 *
 * @deprecated As of release 3.17.0. Will be removed in release 4.0.0. This enum is maintained for
 *     CLI backward compatibility only. Internally, values are converted to {@code TransactionMode}
 *     in the core module.
 */
@Deprecated
public enum ScalarDbMode { // 定义ScalarDB实例的运行模式枚举，决定ScalarDB如何与底层数据库交互，已被标记为过时，仅用于CLI向后兼容，内部会被转换为TransactionMode

  /**
   * Storage mode: Operates directly on the underlying storage engine without transactional
   * guarantees. Suitable for raw data access and simple CRUD operations.
   *
   * @deprecated As of release 3.17.0. Will be removed in release 4.0.0.
   */
  @Deprecated
  STORAGE, // 存储模式：直接在底层存储引擎上操作，不提供事务保证，适用于原始数据访问和简单的CRUD操作

  /**
   * Transaction mode: Provides transaction management with ACID guarantees across multiple
   * operations. Suitable for applications that require consistency and atomicity.
   *
   * @deprecated As of release 3.17.0 Will be removed in release 4.0.0.
   */
  @Deprecated
  TRANSACTION // 事务模式：提供跨多个操作的事务管理和ACID保证，适用于需要一致性和原子性的应用程序
}
