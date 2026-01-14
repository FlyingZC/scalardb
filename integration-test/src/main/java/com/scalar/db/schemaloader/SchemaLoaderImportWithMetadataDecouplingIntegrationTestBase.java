package com.scalar.db.schemaloader;

import com.google.common.collect.ImmutableMap;
import java.util.Map;

public abstract class SchemaLoaderImportWithMetadataDecouplingIntegrationTestBase extends SchemaLoaderImportIntegrationTestBase { // 抽象基类，用于测试SchemaLoader在启用元数据解耦（metadata decoupling）模式下的导入功能，继承自SchemaLoaderImportIntegrationTestBase

  @Override
  protected String getTestName() { // 重写父类方法，返回当前测试的名称标识，用于区分不同测试场景
    return "schema_loader_import_decoupling"; // 返回测试名称字符串，标识这是元数据解耦模式的导入测试
  }

  @Override
  protected Map<String, Object> getImportSchemaJsonMap() { // 重写父类方法，构建并返回导入schema所需的JSON映射配置，包含表及其属性设置
    return ImmutableMap.of( // 使用ImmutableMap创建不可变映射，键为完整表名（命名空间.表名），值为表属性配置
        namespace1 + "." + TABLE_1, // 第一个表的完整名称，由命名空间1和表名1拼接而成
        ImmutableMap.<String, Object>builder() // 创建一个不可变Map的构建器，用于配置表1的属性
            .put("transaction", true) // 设置表1支持事务功能
            .put("override-columns-type", getImportableTableOverrideColumnsType()) // 设置表1的列类型覆盖配置，调用方法获取具体的列类型映射
            .put("transaction-metadata-decoupling", true) // 启用事务元数据解耦功能，将事务元数据与业务数据分离存储
            .build(), // 构建表1的配置Map
        namespace2 + "." + TABLE_2, // 第二个表的完整名称，由命名空间2和表名2拼接而成
        ImmutableMap.<String, Object>builder().put("transaction", false).build()); // 构建表2的配置Map，设置为非事务表
  }

  @Override
  protected String getImportedTableName1() { // 重写父类方法，返回导入后的第一个表的名称，用于验证导入结果
    return super.getImportedTableName1() + "_scalardb"; // 在父类返回的表名后追加"_scalardb"后缀，标识这是由ScalarDB管理的表
  }
}