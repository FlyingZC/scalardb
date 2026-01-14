package com.scalar.db.api;

/** @deprecated As of release 3.5.0. Will be removed in release 5.0.0 */
@Deprecated
public enum Isolation { // 定义事务隔离级别的枚举类，已在3.5.0版本废弃，将在5.0.0版本移除，用于指定分布式事务的隔离级别
  SNAPSHOT, // 快照隔离级别，允许事务读取一致的数据快照，提供可重复读保证，防止脏读和不可重复读
  SERIALIZABLE, // 可序列化隔离级别，最高隔离级别，确保事务完全隔离，防止脏读、不可重复读和幻读
}
