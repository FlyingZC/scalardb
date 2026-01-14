package com.scalar.db.dataloader.core.dataexport;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ExportReportTest { // ExportReport的单元测试类，用于验证导出报告统计功能的正确性，包括初始化状态和累加逻辑

  @Test
  void getExportedRowCount_afterInitialisation_ShouldBeZero() { // 测试方法：验证ExportReport初始化后导出行数应为0，测试初始状态
    ExportReport exportReport = new ExportReport(); // 创建ExportReport实例，用于测试初始状态
    Assertions.assertEquals(0, exportReport.getExportedRowCount()); // 断言导出行数为0，验证初始化时计数器正确归零
  }

  @Test
  void getExportedRowCount_afterIncrementingTwice_ShouldBeTwo() { // 测试方法：验证ExportReport在多次更新后能正确累计导出行数，测试累加逻辑
    ExportReport exportReport = new ExportReport(); // 创建ExportReport实例，用于测试累加功能
    exportReport.updateExportedRowCount(10); // 第一次更新导出行数，增加10行
    exportReport.updateExportedRowCount(20); // 第二次更新导出行数，增加20行
    Assertions.assertEquals(30, exportReport.getExportedRowCount()); // 断言导出行数为30（10+20），验证累加逻辑正确性
  }
}
