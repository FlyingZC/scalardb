package com.scalar.db.api;

/**
 * Consistency level set in an {@link Operation}.
 *
 * @author Hiroyuki Yamada
 */
public enum Consistency { // 定义一致性级别枚举，用于在ScalarDB操作中指定数据一致性保证级别，是分布式事务和读写操作的核心配置参数
  /**
   * Sequential consistency. With this consistency, it assumes that the underlying storage
   * implementation makes all operations appear to take effect in some sequential order, and the
   * operations of each individual process appear in this sequence.
   */
  SEQUENTIAL, // 顺序一致性级别，保证所有操作在全局范围内按照某种顺序执行，且每个进程的操作在该序列中保持原有顺序，适用于需要强一致性但可接受一定延迟的场景
  /**
   * Eventual consistency. With this consistency, it assumes that the underlying storage
   * implementation makes all operations take effect eventually.
   */
  EVENTUAL, // 最终一致性级别，保证数据更新最终会在所有副本上达到一致状态，但允许在达到最终一致前存在短暂的数据不一致，适用于高吞吐量且能容忍短暂不一致的场景
  /**
   * Linearizable consistency. With this consistency, it assumes that the underlying storage
   * implementation makes each operation appears to take effect atomically at some point between its
   * invocation and completion.
   */
  LINEARIZABLE, // 线性一致性级别，提供最强的数据一致性保证，确保每个操作在调用和完成之间的某个时间点原子生效，且所有进程看到相同的操作顺序，适用于对数据一致性要求极高的关键业务场景
}
