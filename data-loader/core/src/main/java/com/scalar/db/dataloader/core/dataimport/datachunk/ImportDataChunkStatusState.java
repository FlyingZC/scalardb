package com.scalar.db.dataloader.core.dataimport.datachunk;

/** Status of the import data chunk during the import process. */ // 导入数据块在导入过程中的状态枚举，用于跟踪数据块的生命周期状态
public enum ImportDataChunkStatusState { // 定义导入数据块的状态枚举类，包含三种状态：已开始、进行中、已完成
  /** Indicates that the import of the data chunk has started but has not yet progressed. */ // 表示数据块导入已启动但尚未开始实际处理
  START, // 初始状态，数据块已创建但尚未开始导入处理

  /** Indicates that the import of the data chunk is currently in progress. */ // 表示数据块导入正在进行中，正在处理数据
  IN_PROGRESS, // 处理状态，数据块正在被导入到数据库中

  /** Indicates that the import of the data chunk has been successfully completed. */ // 表示数据块导入已成功完成
  COMPLETE // 完成状态，数据块的所有数据已成功导入到数据库
}
