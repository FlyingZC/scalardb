package com.scalar.db.dataloader.core.dataimport.processor;

import com.scalar.db.io.DataType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the TableColumnDataTypes class which manages data type mappings for table columns. // TableColumnDataTypes类的单元测试，用于验证表列数据类型管理功能
 */
class TableColumnDataTypesTest { // TableColumnDataTypes测试类，用于测试 TableColumnDataTypes 类的数据类型管理功能，包括添加列数据类型、获取数据类型等核心方法

  TableColumnDataTypes tableColumnDataTypes; // 表列数据类型管理对象，用于在测试方法中存储和操作列的数据类型映射关系

  /**
   * Tests that column data types can be successfully added and retrieved for a table. Verifies that
   * the correct data type is returned for a specific column after adding multiple column
   * definitions. // 测试能够成功添加并为表检索列数据类型，验证在添加多个列定义后能够为特定列返回正确的数据类型
   */
  @Test // JUnit5测试注解，标记这是一个测试方法
  void addColumnDataType_withValidData_shouldAddColumnDataType() { // 测试使用有效数据添加列数据类型的功能，验证addColumnDataType方法能够正确添加列数据类型
    tableColumnDataTypes = new TableColumnDataTypes(); // 创建TableColumnDataTypes实例，初始化数据类型映射管理器
    tableColumnDataTypes.addColumnDataType("table", "id", DataType.BIGINT); // 为表"table"的列"id"添加BIGINT数据类型，模拟添加主键列
    tableColumnDataTypes.addColumnDataType("table", "name", DataType.TEXT); // 为表"table"的列"name"添加TEXT数据类型，模拟添加文本列
    Assertions.assertEquals( // 断言验证返回的数据类型与预期值相等，确保列数据类型被正确存储和检索
        DataType.BIGINT, tableColumnDataTypes.getColumnDataTypes("table").get("id")); // 获取表"table"的列数据类型映射，并验证"id"列的数据类型为BIGINT
  }

  /**
   * Tests the retrieval of a data type for a specific table and column combination. Verifies that
   * the correct data type is returned when the table and column exist in the mapping. // 测试检索特定表和列组合的数据类型，验证当表和列存在于映射中时返回正确的数据类型
   */
  @Test // JUnit5测试注解，标记这是一个测试方法
  void getDataType_withValidTableAndColumnName_shouldReturnCorrectDataType() { // 测试使用有效的表名和列名获取数据类型的功能，验证getDataType方法能够正确返回指定列的数据类型
    tableColumnDataTypes = new TableColumnDataTypes(); // 创建TableColumnDataTypes实例，初始化数据类型映射管理器
    tableColumnDataTypes.addColumnDataType("table", "id", DataType.BIGINT); // 为表"table"的列"id"添加BIGINT数据类型，准备测试数据
    tableColumnDataTypes.addColumnDataType("table", "name", DataType.TEXT); // 为表"table"的列"name"添加TEXT数据类型，准备测试数据
    Assertions.assertEquals(DataType.TEXT, tableColumnDataTypes.getDataType("table", "name")); // 断言验证返回的数据类型为TEXT，确保getDataType方法能够正确检索表"table"中"name"列的数据类型
  }

  /**
   * Tests the behavior when attempting to retrieve a data type for a non-existent table and column
   * combination. Verifies that null is returned when the requested mapping doesn't exist. // 测试尝试检索不存在的表和列组合时的数据类型行为，验证当请求的映射不存在时返回null
   */
  @Test // JUnit5测试注解，标记这是一个测试方法
  void getDataType_withInvalidTableAndColumnName_shouldReturnCorrectDataType() { // 测试使用无效的表名和列名获取数据类型的功能，验证getDataType方法在映射不存在时返回null
    tableColumnDataTypes = new TableColumnDataTypes(); // 创建TableColumnDataTypes实例，初始化空的映射管理器
    Assertions.assertNull(tableColumnDataTypes.getDataType("table", "name")); // 断言验证返回值为null，确保在表"table"和列"name"不存在于映射中时正确返回null
  }
}
