package com.scalar.db.dataloader.core.dataexport;

import java.util.concurrent.atomic.LongAdder;

/**
 * Represents the report of exported data from a table
 *
 * @author Jishnu J
 */
public class ExportReport { // 导出报告类，用于记录从表中导出的数据统计信息，属于data-export模块的核心统计组件

  /**
   * The field is used to get the total number of rows exported from the table and written to the
   * exported file. LongAdder is used because it is thread-safe and optimized for high contention
   * scenarios where multiple threads are incrementing the counter.
   */
  private final LongAdder exportedRowCount = new LongAdder(); // 导出行数计数器，使用LongAdder实现线程安全的累加操作，适用于高并发场景下多个线程同时更新计数器的情况

  /**
   * Returns the total number of rows that have been exported so far.
   *
   * @return the cumulative exported row count
   */
  public long getExportedRowCount() { // 获取当前已导出的总行数，返回累计的导出记录数
    return exportedRowCount.sum(); // 返回LongAdder的当前总和值，即累计导出的行数
  }

  /**
   * Increments the exported row count by the specified value.
   *
   * @param count the number of rows to add to the exported count
   */
  public void updateExportedRowCount(long count) { // 更新导出行数计数器，将指定的行数加到总计数中，用于在导出过程中实时更新统计信息
    this.exportedRowCount.add(count); // 使用LongAdder的add方法原子性地增加计数器的值，确保线程安全
  }
}
