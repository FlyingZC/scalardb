package com.scalar.db.dataloader.core.dataimport.task.result;

/**
 * Import target result status. Represents the outcome of processing a single import target (e.g., a
 * data row or record).
 */
public enum ImportTargetResultStatus { // 导入目标结果状态枚举类，表示处理单个导入目标（如数据行或记录）后的结果状态，在scalardb数据加载器框架中用于跟踪和反馈每个导入任务的执行结果
  /**
   * The import failed due to validation errors (e.g., missing required fields, invalid formats).
   */
  VALIDATION_FAILED, // 验证失败状态，表示导入因验证错误而失败，例如缺少必填字段、数据格式无效等，通常发生在数据预处理阶段

  /**
   * The import failed because the existing data could not be retrieved (e.g., due to I/O or
   * database issues).
   */
  RETRIEVAL_FAILED, // 检索失败状态，表示因无法检索现有数据而导致导入失败，例如由于I/O错误或数据库连接问题，通常发生在需要读取现有数据进行比较或更新的场景

  /** The import failed due to missing required columns in the input data. */
  MISSING_COLUMNS, // 缺少列状态，表示因输入数据中缺少必需的列而导致导入失败，通常发生在数据映射和字段校验阶段

  /**
   * The import was skipped because the data already exists and cannot be overwritten (in INSERT
   * mode).
   */
  DATA_ALREADY_EXISTS, // 数据已存在状态，表示因数据已存在且不能被覆盖而跳过导入，通常发生在INSERT模式下，用于避免重复数据插入

  /** The import failed because the required existing data was not found (e.g., in UPDATE mode). */
  DATA_NOT_FOUND, // 数据未找到状态，表示因未找到所需的现有数据而导致导入失败，通常发生在UPDATE模式下，当尝试更新不存在的记录时

  /** The import failed during the save operation (e.g., due to database write errors). */
  SAVE_FAILED, // 保存失败状态，表示在保存操作期间导入失败，例如由于数据库写入错误、约束冲突或权限问题，发生在数据最终写入阶段

  /** The import target was successfully saved to the database. */
  SAVED, // 已保存状态，表示导入目标已成功保存到数据库中，这是导入流程的正常成功结束状态

  /**
   * The import process was aborted before completion (e.g., due to a batch failure or external
   * cancellation).
   */
  ABORTED // 中止状态，表示导入过程在完成前被中止，例如由于批量失败或外部取消操作，通常用于异常中断场景的处理
}
