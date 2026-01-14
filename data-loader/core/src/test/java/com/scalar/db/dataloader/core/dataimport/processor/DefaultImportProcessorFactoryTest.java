package com.scalar.db.dataloader.core.dataimport.processor; // 指定当前类所在的包路径

import static org.junit.jupiter.api.Assertions.assertInstanceOf; // 导入JUnit 5的断言工具方法，用于验证对象类型

import com.scalar.db.dataloader.core.FileFormat; // 导入文件格式枚举类，定义支持的文件格式类型（JSON、JSONL、CSV等）
import com.scalar.db.dataloader.core.dataimport.ImportOptions; // 导入导入选项类，封装数据导入过程中的配置参数
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法执行前执行初始化操作
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法

/**
 * Unit tests for {@link DefaultImportProcessorFactory} class. Tests the factory's ability to create
 * appropriate import processors based on different file formats.
 */
class DefaultImportProcessorFactoryTest { // 默认导入处理器工厂的单元测试类，验证工厂根据不同文件格式创建对应导入处理器的能力

  private DefaultImportProcessorFactory factory; // 声明私有成员变量，存储待测试的工厂实例

  @BeforeEach // JUnit 5注解，标记该方法在每个测试方法执行前运行
  void setUp() { // 测试初始化方法，用于准备测试环境
    factory = new DefaultImportProcessorFactory(); // 创建默认导入处理器工厂的新实例，为每个测试方法提供独立的测试对象
  }

  /**
   * Tests that the factory creates a {@link JsonLinesImportProcessor} when JSONL format is
   * specified.
   */
  @Test // JUnit 5注解，标记该方法为测试方法
  void createImportProcessor_givenFileFormatIsJsonl_shouldReturnJsonLinesImportProcessor() { // 测试方法：验证当文件格式为JSONL时，工厂能创建JsonLinesImportProcessor实例
    // Arrange
    ImportOptions importOptions = ImportOptions.builder().fileFormat(FileFormat.JSONL).build(); // 准备阶段：构建导入选项对象，设置文件格式为JSONL（JSON Lines格式）
    ImportProcessorParams params = // 准备阶段：构建导入处理器参数对象，封装导入选项
        ImportProcessorParams.builder().importOptions(importOptions).build(); // 使用构建器模式创建参数对象，将导入选项注入其中

    // Act
    ImportProcessor result = factory.createImportProcessor(params); // 执行阶段：调用工厂的createImportProcessor方法，根据参数创建对应的导入处理器实例

    // Assert
    assertInstanceOf(JsonLinesImportProcessor.class, result); // 验证阶段：断言返回的结果是JsonLinesImportProcessor类的实例，确保工厂正确创建了JSONL格式的处理器
  }

  /** Tests that the factory creates a {@link JsonImportProcessor} when JSON format is specified. */
  @Test // JUnit 5注解，标记该方法为测试方法
  void createImportProcessor_givenFileFormatIsJson_shouldReturnJsonImportProcessor() { // 测试方法：验证当文件格式为JSON时，工厂能创建JsonImportProcessor实例
    // Given
    ImportOptions importOptions = ImportOptions.builder().fileFormat(FileFormat.JSON).build(); // 给定条件：构建导入选项对象，设置文件格式为JSON（标准JSON格式）
    ImportProcessorParams params = // 给定条件：构建导入处理器参数对象，封装导入选项
        ImportProcessorParams.builder().importOptions(importOptions).build(); // 使用构建器模式创建参数对象，将导入选项注入其中

    // When
    ImportProcessor result = factory.createImportProcessor(params); // 当调用工厂的createImportProcessor方法时，根据参数创建对应的导入处理器实例

    // Then
    assertInstanceOf(JsonImportProcessor.class, result); // 那么断言返回的结果是JsonImportProcessor类的实例，确保工厂正确创建了JSON格式的处理器
  }

  /** Tests that the factory creates a {@link CsvImportProcessor} when CSV format is specified. */
  @Test // JUnit 5注解，标记该方法为测试方法
  void createImportProcessor_givenFileFormatIsCsv_shouldReturnCsvImportProcessor() { // 测试方法：验证当文件格式为CSV时，工厂能创建CsvImportProcessor实例
    // Given
    ImportOptions importOptions = ImportOptions.builder().fileFormat(FileFormat.CSV).build(); // 给定条件：构建导入选项对象，设置文件格式为CSV（逗号分隔值格式）
    ImportProcessorParams params = // 给定条件：构建导入处理器参数对象，封装导入选项
        ImportProcessorParams.builder().importOptions(importOptions).build(); // 使用构建器模式创建参数对象，将导入选项注入其中

    // When
    ImportProcessor result = factory.createImportProcessor(params); // 当调用工厂的createImportProcessor方法时，根据参数创建对应的导入处理器实例

    // Then
    assertInstanceOf(CsvImportProcessor.class, result); // 那么断言返回的结果是CsvImportProcessor类的实例，确保工厂正确创建了CSV格式的处理器
  }
}
