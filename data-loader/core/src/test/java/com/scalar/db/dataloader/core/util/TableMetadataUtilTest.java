package com.scalar.db.dataloader.core.util;

import static com.scalar.db.dataloader.core.Constants.TABLE_LOOKUP_KEY_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTable;
import org.junit.jupiter.api.Test;

/** Unit tests for TableMetadataUtils */
class TableMetadataUtilTest { // TableMetadataUtil工具类的单元测试类，用于验证表元数据相关的工具方法功能

  private static final String NAMESPACE = "ns"; // 测试用例中使用的命名空间常量，模拟数据库命名空间
  private static final String TABLE_NAME = "table"; // 测试用例中使用的表名常量，模拟数据库表名

  @Test
  void getTableLookupKey_ValidStringArgs_ShouldReturnLookupKey() { // 测试方法：验证使用字符串参数获取表查找键的功能是否正常工作
    String actual = TableMetadataUtil.getTableLookupKey(NAMESPACE, TABLE_NAME); // 调用TableMetadataUtil的getTableLookupKey方法，传入命名空间和表名，获取实际的查找键
    String expected = String.format(TABLE_LOOKUP_KEY_FORMAT, NAMESPACE, TABLE_NAME); // 根据预期的格式化字符串模板，生成期望的查找键
    assertThat(actual).isEqualTo(expected); // 使用AssertJ断言验证实际结果与期望结果是否相等
  }

  @Test
  void getTableLookupKey_ValidControlFileArg_ShouldReturnLookupKey() { // 测试方法：验证使用ControlFileTable对象参数获取表查找键的功能是否正常工作
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建ControlFileTable对象，封装命名空间和表名信息
    String actual = TableMetadataUtil.getTableLookupKey(controlFileTable); // 调用TableMetadataUtil的getTableLookupKey方法，传入ControlFileTable对象，获取实际的查找键
    String expected = String.format(TABLE_LOOKUP_KEY_FORMAT, NAMESPACE, TABLE_NAME); // 根据预期的格式化字符串模板，生成期望的查找键
    assertThat(actual).isEqualTo(expected); // 使用AssertJ断言验证实际结果与期望结果是否相等
  }
}
