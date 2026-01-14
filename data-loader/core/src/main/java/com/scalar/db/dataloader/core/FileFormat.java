package com.scalar.db.dataloader.core;

/** The available input and output formats for the data loader import and export commands // 数据加载器导入和导出命令支持的可用输入和输出格式 */
public enum FileFormat { // 定义文件格式的枚举类型，用于指定数据导入导出时使用的文件格式
  /**
   * JSON (JavaScript Object Notation) format. Typically, represents the entire dataset as a single
   * JSON array or object. // JSON（JavaScript对象表示法）格式，通常将整个数据集表示为单个JSON数组或对象
   */
  JSON, // JSON格式常量，表示使用标准JSON格式存储数据

  /**
   * JSON Lines (JSONL) format. Each line is a separate JSON object, making it suitable for
   * streaming large datasets. // JSON Lines（JSONL）格式，每行是一个独立的JSON对象，适合流式处理大型数据集
   */
  JSONL, // JSONL格式常量，表示使用每行一个JSON对象的格式，便于流式读取

  /**
   * CSV (Comma-Separated Values) format. A plain text format where each line represents a row and
   * columns are separated by commas. // CSV（逗号分隔值）格式，纯文本格式，每行代表一行数据，列之间用逗号分隔
   */
  CSV // CSV格式常量，表示使用逗号分隔的文本格式存储数据
}