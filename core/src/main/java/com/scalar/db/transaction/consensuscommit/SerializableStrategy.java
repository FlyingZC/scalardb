package com.scalar.db.transaction.consensuscommit;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/**
 * A Serializable strategy used in Consensus Commit algorithm. Both strategies basically make
 * transactions avoid an anti-dependency that is the root cause of the anomalies in Snapshot
 * Isolation.
 *
 * @deprecated As of release 3.16.0. Will be removed in release 5.0.0
 */
@SuppressFBWarnings("NM_SAME_SIMPLE_NAME_AS_INTERFACE") // 抑制FindBugs警告，允许枚举类名与接口名称相同
@Deprecated // 标记为已弃用，自3.16.0版本起，将在5.0.0版本中移除
public enum SerializableStrategy implements com.scalar.db.api.SerializableStrategy { // 定义可序列化策略枚举，用于Consensus Commit算法中实现可串行化隔离级别，实现com.scalar.db.api.SerializableStrategy接口
  /**
   * Extra-write strategy converts all read set into write set when preparing records to remove
   * anti-dependencies. As a limitation, it does not support including Scan and Put in a transaction
   * because it has to convert records that were read but didn't exist at the time of scan, which is
   * not possible only with the current implementation.
   */
  EXTRA_WRITE, // 额外写入策略：在准备记录时将所有读集转换为写集，以消除反依赖关系；限制条件是不支持在同一事务中包含Scan和Put操作，因为需要转换在扫描时读取但不存在的记录，这在当前实现中是不可能的
  /**
   * Extra-read strategy checks all read set after preparing records and before committing a state
   * to actually find out if there is an anti-dependency.
   */
  EXTRA_READ, // 额外读取策略：在准备记录之后、提交状态之前检查所有读集，以实际确定是否存在反依赖关系
}
