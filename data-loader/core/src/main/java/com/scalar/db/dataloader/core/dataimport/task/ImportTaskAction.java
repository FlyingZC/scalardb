package com.scalar.db.dataloader.core.dataimport.task;

/** Represents the type of action to perform for an import task. */ // 表示导入任务要执行的操作类型
public enum ImportTaskAction { // 导入任务操作枚举类，定义了数据导入时可执行的操作类型
  /**
   * Insert action: Adds a new record to the database. Fails if the record with the same primary key
   * already exists.
   */ // 插入操作：向数据库添加新记录，如果具有相同主键的记录已存在则失败
  INSERT, // 插入操作枚举值，用于标识执行数据插入操作

  /**
   * Update action: Modifies an existing record in the database. Fails if the record does not
   * already exist.
   */ // 更新操作：修改数据库中的现有记录，如果记录不存在则失败
  UPDATE // 更新操作枚举值，用于标识执行数据更新操作
}
