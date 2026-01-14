package com.scalar.db.dataloader.core.dataimport.processor;

import com.scalar.db.dataloader.core.DataLoaderError;

/**
 * A factory class that creates appropriate ImportProcessor instances based on the input file
 * format. This factory implements the ImportProcessorFactory interface and provides a default
 * implementation for creating processors that handle different file formats (JSON, JSONL, CSV).
 */
public class DefaultImportProcessorFactory implements ImportProcessorFactory { // 默认导入处理器工厂类，负责根据输入文件格式创建相应的ImportProcessor实例，实现了ImportProcessorFactory接口，是scalardb数据加载器中处理不同文件格式（JSON、JSONL、CSV）的核心工厂类

  /**
   * Creates an appropriate ImportProcessor instance based on the file format specified in the
   * import parameters.
   *
   * @param params ImportProcessorParams containing configuration and import options, including the
   *     file format
   * @return An ImportProcessor instance configured for the specified file format
   * @throws IllegalArgumentException if the specified file format is not supported
   *     <p>Supported file formats:
   *     <ul>
   *       <li>JSONL - Creates a JsonLinesImportProcessor for JSON Lines format
   *       <li>JSON - Creates a JsonImportProcessor for JSON format
   *       <li>CSV - Creates a CsvImportProcessor for CSV format
   *     </ul>
   */
  @Override
  public ImportProcessor createImportProcessor(ImportProcessorParams params) { // 根据导入参数中的文件格式创建相应的ImportProcessor实例，这是工厂方法的核心实现，支持JSONL、JSON、CSV三种格式
    ImportProcessor importProcessor; // 声明导入处理器变量，用于存储根据文件格式创建的具体处理器实例
    switch (params.getImportOptions().getFileFormat()) { // 根据导入参数中的文件格式进行条件判断，scalardb使用switch语句实现多分支选择，确保根据不同格式创建对应的处理器
      case JSONL: // 如果文件格式是JSONL（JSON Lines格式，每行一个JSON对象）
        importProcessor = new JsonLinesImportProcessor(params); // 创建JsonLinesImportProcessor实例，专门处理JSON Lines格式文件，这是scalardb中处理流式JSON数据的处理器
        break; // 跳出switch语句，完成JSONL格式的处理器创建
      case JSON: // 如果文件格式是JSON（标准JSON格式，可能包含数组或对象）
        importProcessor = new JsonImportProcessor(params); // 创建JsonImportProcessor实例，专门处理标准JSON格式文件，这是scalardb中处理完整JSON文档的处理器
        break; // 跳出switch语句，完成JSON格式的处理器创建
      case CSV: // 如果文件格式是CSV（逗号分隔值格式）
        importProcessor = new CsvImportProcessor(params); // 创建CsvImportProcessor实例，专门处理CSV格式文件，这是scalardb中处理结构化表格数据的处理器
        break; // 跳出switch语句，完成CSV格式的处理器创建
      default: // 如果文件格式不是上述支持的任何一种格式
        throw new IllegalArgumentException( // 抛出非法参数异常，scalardb通过异常机制明确告知用户不支持的文件格式
            DataLoaderError.FILE_FORMAT_NOT_SUPPORTED.buildMessage( // 构建文件格式不支持错误信息，使用DataLoaderError统一管理错误消息格式
                params.getImportOptions().getFileFormat().toString())); // 将不支持的文件格式转换为字符串并嵌入错误消息中，帮助用户快速定位问题
    }
    return importProcessor; // 返回创建的ImportProcessor实例，该实例已根据文件格式完成初始化，可以立即用于数据导入操作
  }
}
