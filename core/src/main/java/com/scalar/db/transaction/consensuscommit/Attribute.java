package com.scalar.db.transaction.consensuscommit;

public final class Attribute { // 定义共识提交事务中使用的所有属性常量，用于标识事务元数据中的各个字段
  public static final String ID = "tx_id"; // 事务唯一标识符字段名，用于存储事务的全局唯一ID
  public static final String CHILD_IDS = "tx_child_ids"; // 子事务ID列表字段名，用于存储嵌套事务中的子事务ID集合
  public static final String STATE = "tx_state"; // 事务状态字段名，用于标识事务当前所处的状态（如ACTIVE、PREPARED、COMMITTED、ABORTED等）
  public static final String VERSION = "tx_version"; // 事务版本号字段名，用于乐观并发控制，防止并发修改冲突
  public static final String PREPARED_AT = "tx_prepared_at"; // 事务准备时间戳字段名，记录事务进入PREPARED状态的时间
  public static final String COMMITTED_AT = "tx_committed_at"; // 事务提交时间戳字段名，记录事务成功提交的时间
  public static final String CREATED_AT = "tx_created_at"; // 事务创建时间戳字段名，记录事务最初创建的时间
  public static final String BEFORE_PREFIX = "before_"; // before值前缀，用于标识事务执行前的原始数据快照
  public static final String BEFORE_ID = BEFORE_PREFIX + ID; // 执行前的原始事务ID字段名，用于记录事务开始时的ID
  public static final String BEFORE_STATE = BEFORE_PREFIX + STATE; // 执行前的原始事务状态字段名，用于记录事务开始时的状态
  public static final String BEFORE_VERSION = BEFORE_PREFIX + VERSION; // 执行前的原始版本号字段名，用于记录事务开始时的版本
  public static final String BEFORE_PREPARED_AT = BEFORE_PREFIX + PREPARED_AT; // 执行前的原始准备时间戳字段名，用于记录事务开始时的准备时间
  public static final String BEFORE_COMMITTED_AT = BEFORE_PREFIX + COMMITTED_AT; // 执行前的原始提交时间戳字段名，用于记录事务开始时的提交时间
}