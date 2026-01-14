package com.scalar.db.schemaloader; // 声明包名，该类属于Schema Loader模块

import com.google.common.collect.ImmutableMap; // 导入Google Guava库的不可变Map工具类，用于构建不可变的配置映射
import java.util.Arrays; // 导入Java核心工具类，用于数组操作
import java.util.Collections; // 导入Java集合工具类，用于创建不可变集合
import java.util.Map; // 导入Java核心Map接口，用于键值对映射
import org.junit.jupiter.api.Disabled; // 导入JUnit 5的Disabled注解，用于禁用特定测试方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法

public abstract class SchemaLoaderWithMetadataDecouplingIntegrationTestBase // 抽象集成测试基类，专门用于测试Schema Loader在事务元数据解耦模式下的功能，继承自SchemaLoaderIntegrationTestBase基类
    extends SchemaLoaderIntegrationTestBase { // 继承Schema Loader集成测试基类，复用通用的测试逻辑和基础设施

  @Override // 重写父类方法，提供当前测试场景的特定测试名称
  protected String getTestName() { // 获取测试名称的方法，用于标识当前测试场景
    return "schema_loader_decoupling"; // 返回测试名称字符串，标识这是元数据解耦模式的Schema Loader测试
  } // 方法结束，返回测试名称

  @Override // 重写父类方法，提供元数据解耦场景下的Schema配置映射
  protected Map<String, Object> getSchemaJsonMap() { // 获取Schema JSON映射的方法，定义测试所需的表结构和配置
    return ImmutableMap.of( // 使用不可变Map构建Schema配置，确保配置在测试过程中不会被修改
        namespace1 + "." + TABLE_1, // 第一个表的完整标识，由命名空间和表名组成
        ImmutableMap.<String, Object>builder() // 创建不可变Map构建器，用于构建第一个表的详细配置
            .put("transaction", true) // 配置该表为事务表，启用分布式事务支持
            .put("partition-key", Collections.singletonList("pk1")) // 配置分区键为单列pk1，用于数据分片
            .put("clustering-key", Arrays.asList("ck1 DESC", "ck2 ASC")) // 配置聚类键为ck1降序和ck2升序，用于数据排序
            .put( // 配置列定义，包含所有列及其数据类型
                "columns", // 列配置键
                ImmutableMap.<String, Object>builder() // 创建列定义的不可变Map构建器
                    .put("pk1", "INT") // 定义pk1列为整数类型，作为主键
                    .put("ck1", "INT") // 定义ck1列为整数类型，作为聚类键
                    .put("ck2", "TEXT") // 定义ck2列为文本类型，作为聚类键
                    .put("col1", "INT") // 定义col1列为整数类型，普通数据列
                    .put("col2", "BIGINT") // 定义col2列为长整数类型，用于存储大数值
                    .put("col3", "FLOAT") // 定义col3列为浮点类型，用于存储小数
                    .put("col4", "DOUBLE") // 定义col4列为双精度浮点类型，用于存储高精度小数
                    .put("col5", "TEXT") // 定义col5列为文本类型，用于存储字符串
                    .put("col6", "BLOB") // 定义col6列为二进制大对象类型，用于存储二进制数据
                    .put("col7", "BOOLEAN") // 定义col7列为布尔类型，用于存储真/假值
                    .put("col8", "DATE") // 定义col8列为日期类型，用于存储日期
                    .put("col9", "TIME") // 定义col9列为时间类型，用于存储时间
                    .putAll( // 根据数据库支持情况添加时间戳列
                        isTimestampTypeSupported() // 检查当前数据库是否支持时间戳类型
                            ? ImmutableMap.of("col10", "TIMESTAMPTZ", "col11", "TIMESTAMP") // 如果支持，添加带时区时间戳和普通时间戳列
                            : ImmutableMap.of("col10", "TIMESTAMPTZ")) // 如果不支持，只添加带时区时间戳列
                    .build()) // 完成列定义Map的构建
            .put("secondary-index", Arrays.asList("col1", "col5")) // 配置二级索引，在col1和col5列上创建索引以加速查询
            .put("transaction-metadata-decoupling", true) // 启用事务元数据解耦功能，将事务元数据与业务数据分离存储
            .build(), // 完成第一个表配置的构建
        namespace2 + "." + TABLE_2, // 第二个表的完整标识，由命名空间和表名组成
        ImmutableMap.<String, Object>builder() // 创建不可变Map构建器，用于构建第二个表的详细配置
            .put("transaction", false) // 配置该表为非事务表，不启用分布式事务支持
            .put("partition-key", Collections.singletonList("pk1")) // 配置分区键为单列pk1，用于数据分片
            .put("clustering-key", Collections.singletonList("ck1")) // 配置聚类键为单列ck1，用于数据排序
            .put( // 配置列定义，包含所有列及其数据类型
                "columns", // 列配置键
                ImmutableMap.of( // 使用不可变Map定义列
                    "pk1", "INT", "ck1", "INT", "col1", "INT", "col2", "BIGINT", "col3", "FLOAT")) // 定义pk1、ck1为整数类型，col1为整数类型，col2为长整数类型，col3为浮点类型
            .build()); // 完成第二个表配置的构建
  } // 方法结束，返回Schema配置映射

  @Disabled("Repairing Transaction metadata decoupling tables is not supported") // 禁用此测试，因为当前不支持修复事务元数据解耦表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void createTablesThenDropTablesThenRepairAllWithoutCoordinator_ShouldExecuteProperly() {} // 测试方法体为空，因为该功能在元数据解耦模式下不支持

  @Disabled("Repairing Transaction metadata decoupling tables is not supported") // 禁用此测试，因为当前不支持修复事务元数据解耦表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void createTablesThenDropTablesThenRepairAllWithCoordinator_ShouldExecuteProperly() {} // 测试方法体为空，因为该功能在元数据解耦模式下不支持

  @Disabled("Altering Transaction metadata decoupling tables is not supported") // 禁用此测试，因为当前不支持修改事务元数据解耦表
  @Test // 标记为测试方法
  @Override // 重写父类测试方法
  public void createTableThenAlterTables_ShouldExecuteProperly() {} // 测试方法体为空，因为该功能在元数据解耦模式下不支持
} // 类定义结束
