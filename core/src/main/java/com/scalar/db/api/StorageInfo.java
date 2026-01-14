package com.scalar.db.api;

public interface StorageInfo { // 存储信息接口，定义了获取底层存储系统元数据的方法，包括存储名称、原子性单元、最大原子操作数量等关键信息
  /**
   * Returns the storage name.
   *
   * @return the storage name
   */
  String getStorageName(); // 返回存储系统的名称，用于标识当前使用的存储后端（如 Cassandra、DynamoDB、JDBC 等）

  /**
   * Returns the mutation atomicity unit of the storage.
   *
   * @return the mutation atomicity unit of the storage
   */
  MutationAtomicityUnit getMutationAtomicityUnit(); // 返回存储系统的变异原子性单元，定义了原子性操作的作用范围（记录级、分区级、表级等）

  /**
   * Returns the maximum number of mutations that can be performed atomically in the storage.
   *
   * @return the maximum number of mutations that can be performed atomically in the storage
   */
  int getMaxAtomicMutationsCount(); // 返回存储系统中可原子性执行的最大变异操作数量，用于限制单次事务中的操作规模

  /**
   * Returns whether the storage guarantees consistent reads for virtual tables.
   *
   * @return true if the storage guarantees consistent reads for virtual tables, false otherwise
   */
  boolean isConsistentVirtualTableReadGuaranteed(); // 返回存储系统是否保证虚拟表的一致性读取，虚拟表是 ScalarDB 在物理表之上构建的逻辑表

  /**
   * The mutation atomicity unit of the storage.
   *
   * <p>This enum defines the atomicity unit for mutations in the storage. It determines the scope
   * of atomicity for mutations such as put and delete.
   */
  enum MutationAtomicityUnit { // 变异原子性单元枚举，定义了存储系统中原子性操作的作用域范围，决定了 put、delete 等操作的原子性级别
    /**
     * The atomicity unit is at the record level, meaning that mutations are performed atomically
     * for each record.
     */
    RECORD, // 记录级原子性，表示每次变异操作对单个记录是原子性的，适用于单行记录的操作保证

    /**
     * The atomicity unit is at the partition level, meaning that mutations are performed atomically
     * for each partition.
     */
    PARTITION, // 分区级原子性，表示变异操作对整个分区是原子性的，适用于同一分区内的多行记录操作保证

    /**
     * The atomicity unit is at the table level, meaning that mutations are performed atomically for
     * each table.
     */
    TABLE, // 表级原子性，表示变异操作对整个表是原子性的，适用于跨分区的表级操作保证

    /**
     * The atomicity unit is at the namespace level, meaning that mutations are performed atomically
     * for each namespace.
     */
    NAMESPACE, // 命名空间级原子性，表示变异操作对整个命名空间是原子性的，适用于跨表的命名空间级操作保证

    /**
     * The atomicity unit is at the storage level, meaning that mutations are performed atomically for
     * the entire storage.
     */
    STORAGE // 存储级原子性，表示变异操作对整个存储系统是原子性的，适用于跨命名空间的存储级操作保证
  }
}