package com.scalar.db.dataloader.core.dataexport.producer; // 数据导出生产者任务工厂测试类的包声明

import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口
import com.scalar.db.dataloader.core.FileFormat; // 导入文件格式枚举类
import com.scalar.db.dataloader.core.UnitTestUtils; // 导入单元测试工具类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import java.util.List; // 导入Java集合框架的List接口
import java.util.Map; // 导入Java集合框架的Map接口
import org.junit.jupiter.api.Assertions; // 导入JUnit5断言类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

class ProducerTaskFactoryTest { // 测试类：用于测试生产者任务工厂类的功能，验证不同文件格式下能否正确创建对应的生产者任务

  TableMetadata mockMetadata; // 成员变量：模拟的表元数据对象，用于测试场景
  List<String> projectedColumns; // 成员变量：投影列名列表，用于指定导出的列
  Map<String, DataType> columnData; // 成员变量：列名到数据类型的映射，用于描述各列的数据类型信息

  @BeforeEach // 注解：在每个测试方法执行前运行此初始化方法
  void setup() { // 初始化方法：为每个测试用例准备必要的测试数据和环境
    mockMetadata = UnitTestUtils.createTestTableMetadata(); // 创建测试用的表元数据对象
    projectedColumns = UnitTestUtils.getColumnsListOfMetadata(); // 从元数据中获取列名列表
    columnData = UnitTestUtils.getColumnData(); // 获取列数据类型映射
  }

  @Test // 注解：标记此方法为测试方法
  void createProducerTask_withJsonFileFormat_shouldReturnJsonProducerTask() { // 测试方法：验证当文件格式为JSON时，工厂方法是否正确返回JsonProducerTask实例
    ProducerTaskFactory producerTaskFactory = new ProducerTaskFactory(null, true); // 创建生产者任务工厂实例，传入null分隔符和true的prettyPrint标志
    Assertions.assertEquals( // 断言：验证期望值与实际值是否相等
        JsonProducerTask.class, // 期望的类类型：JsonProducerTask
        producerTaskFactory // 调用工厂方法创建生产者任务
            .createProducerTask(FileFormat.JSON, projectedColumns, mockMetadata, columnData) // 传入JSON格式、投影列、元数据和列数据
            .getClass()); // 获取创建的任务对象的实际类类型
  }

  @Test // 注解：标记此方法为测试方法
  void createProducerTask_withJsonLinesFileFormat_shouldReturnJsonLineProducerTask() { // 测试方法：验证当文件格式为JSONL时，工厂方法是否正确返回JsonLineProducerTask实例
    ProducerTaskFactory producerTaskFactory = new ProducerTaskFactory(null, false); // 创建生产者任务工厂实例，传入null分隔符和false的prettyPrint标志
    Assertions.assertEquals( // 断言：验证期望值与实际值是否相等
        JsonLineProducerTask.class, // 期望的类类型：JsonLineProducerTask
        producerTaskFactory // 调用工厂方法创建生产者任务
            .createProducerTask(FileFormat.JSONL, projectedColumns, mockMetadata, columnData) // 传入JSONL格式、投影列、元数据和列数据
            .getClass()); // 获取创建的任务对象的实际类类型
  }

  @Test // 注解：标记此方法为测试方法
  void createProducerTask_withCsvFileFormat_shouldReturnCsvProducerTask() { // 测试方法：验证当文件格式为CSV时，工厂方法是否正确返回CsvProducerTask实例
    ProducerTaskFactory producerTaskFactory = new ProducerTaskFactory(",", false); // 创建生产者任务工厂实例，传入逗号分隔符和false的prettyPrint标志
    Assertions.assertEquals( // 断言：验证期望值与实际值是否相等
        CsvProducerTask.class, // 期望的类类型：CsvProducerTask
        producerTaskFactory // 调用工厂方法创建生产者任务
            .createProducerTask(FileFormat.CSV, projectedColumns, mockMetadata, columnData) // 传入CSV格式、投影列、元数据和列数据
            .getClass()); // 获取创建的任务对象的实际类类型
  }
}