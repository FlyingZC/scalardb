package com.scalar.db.dataloader.core.dataimport.controlfile;

/** Control file validation level. */
public enum ControlFileValidationLevel { // 控制文件验证级别的枚举类，定义了数据导入时控制文件验证的三种严格程度，用于确保导入数据的完整性和一致性
  /** All columns need to be mapped. */
  FULL, // 完整验证模式：要求控制文件中的所有列都必须映射到目标表的所有列，确保数据导入的完整性，适用于对数据质量要求极高的场景

  /** All partition key and clustering key columns need to be mapped. */
  KEYS, // 键验证模式：仅要求控制文件中的分区键和聚簇键列必须映射到目标表，确保数据能够正确路由和存储，适用于关注数据分布和查询性能的场景

  /** Only validate the columns that are mapped. */
  MAPPED // 映射验证模式：仅验证控制文件中实际映射的列，对未映射的列不进行验证，提供最大的灵活性，适用于部分数据导入或选择性列导入的场景
}
