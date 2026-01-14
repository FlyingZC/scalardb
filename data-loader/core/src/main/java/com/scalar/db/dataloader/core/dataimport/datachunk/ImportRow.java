package com.scalar.db.dataloader.core.dataimport.datachunk;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Value;

/** Stores data related to a single row on import file. */ // 存储导入文件中单行数据的相关信息，用于数据导入模块的数据分块处理
@SuppressWarnings("SameNameButDifferent") // 抑制同名但不同类的警告，允许在不同包中使用相同的类名
@Value // 使用Lombok的@Value注解，自动生成不可变类的getter、equals、hashCode、toString等方法
public class ImportRow { // 导入行数据类，封装了导入文件中每一行的行号和源数据，是数据导入过程中数据分块的核心数据结构
  int rowNumber; // 行号，标识数据在导入文件中的位置，用于错误定位和数据追踪
  JsonNode sourceData; // 源数据，以JsonNode格式存储该行的原始数据内容，支持灵活的数据结构解析
}
