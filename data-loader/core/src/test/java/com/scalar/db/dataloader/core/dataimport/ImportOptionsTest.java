package com.scalar.db.dataloader.core.dataimport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Unit tests for ImportOptions builder and default values. */ // ImportOptions构建器和默认值的单元测试类，用于验证ImportOptions对象的构建逻辑和默认值设置是否正确
public class ImportOptionsTest { // 测试类，专门用于测试ImportOptions的构建器模式、默认值处理以及参数配置的正确性

  @Test
  void importOptions_withoutMaxThreads_shouldUseDefaultAvailableProcessors() { // 测试方法：验证当未显式设置maxThreads参数时，ImportOptions是否会自动使用系统可用的处理器核心数作为默认值
    // Create ImportOptions without explicitly setting maxThreads // 创建ImportOptions对象时不显式设置maxThreads参数，测试默认值行为
    ImportOptions importOptions = // 声明ImportOptions类型的变量，用于存储构建的导入选项对象
        ImportOptions.builder() // 使用构建器模式创建ImportOptions对象的起点，返回Builder实例
            .namespace("test_namespace") // 设置命名空间参数为测试用的命名空间名称
            .tableName("test_table") // 设置表名参数为测试用的表名
            .dataChunkSize(100) // 设置数据块大小为100，表示每个数据块包含100条记录
            .transactionBatchSize(10) // 设置事务批次大小为10，表示每个批次处理10个事务
            .dataChunkQueueSize(64) // 设置数据块队列大小为64，用于控制并发处理的数据块数量
            .build(); // 调用build方法完成ImportOptions对象的构建

    // Verify the default was applied // 验证默认值是否被正确应用
    assertEquals(Runtime.getRuntime().availableProcessors(), importOptions.getMaxThreads()); // 断言检查：验证ImportOptions的maxThreads值是否等于系统可用的处理器核心数，确保默认值逻辑正确
  }

  @Test
  void importOptions_withExplicitMaxThreads_shouldUseProvidedValue() { // 测试方法：验证当显式设置maxThreads参数时，ImportOptions是否会使用用户提供的具体值而不是默认值
    // Create ImportOptions with explicit maxThreads // 创建ImportOptions对象时显式设置maxThreads参数，测试显式值的优先级
    ImportOptions importOptions = // 声明ImportOptions类型的变量，用于存储构建的导入选项对象
        ImportOptions.builder() // 使用构建器模式创建ImportOptions对象的起点，返回Builder实例
            .namespace("test_namespace") // 设置命名空间参数为测试用的命名空间名称
            .tableName("test_table") // 设置表名参数为测试用的表名
            .dataChunkSize(100) // 设置数据块大小为100，表示每个数据块包含100条记录
            .transactionBatchSize(10) // 设置事务批次大小为10，表示每个批次处理10个事务
            .maxThreads(8) // 显式设置最大线程数为8，测试用户自定义值的优先级
            .dataChunkQueueSize(64) // 设置数据块队列大小为64，用于控制并发处理的数据块数量
            .build(); // 调用build方法完成ImportOptions对象的构建

    // Verify the explicit value was used // 验证显式设置的值是否被正确使用
    assertEquals(8, importOptions.getMaxThreads()); // 断言检查：验证ImportOptions的maxThreads值是否等于用户显式设置的8，确保显式值优先于默认值
  }
}
