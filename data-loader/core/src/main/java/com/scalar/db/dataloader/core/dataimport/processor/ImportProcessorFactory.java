package com.scalar.db.dataloader.core.dataimport.processor;

/**
 * A factory interface for creating {@link ImportProcessor} instances. This factory follows the
 * Factory design pattern to encapsulate the creation of specific import processor implementations.
 */
public interface ImportProcessorFactory { // 导入处理器工厂接口，用于创建ImportProcessor实例，遵循工厂设计模式，封装具体导入处理器实现的创建逻辑，是scalardb数据加载器核心模块中负责数据导入处理器实例化的抽象工厂

  /**
   * Creates a new instance of an {@link ImportProcessor}.
   *
   * @param params The parameters required for configuring the import processor
   * @return A new {@link ImportProcessor} instance configured with the provided parameters
   * @throws IllegalArgumentException if the provided parameters are invalid
   */
  ImportProcessor createImportProcessor(ImportProcessorParams params); // 创建并返回一个新的ImportProcessor实例，根据提供的参数配置导入处理器，参数包含数据库连接信息、表结构定义等核心配置，是scalardb数据导入流程中的关键工厂方法
}
