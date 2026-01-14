package com.scalar.db.dataloader.core.dataimport.datachunk;

import java.util.List;
import lombok.Builder;
import lombok.Data;

/** Import data chunk data. */ // 导入数据块数据，用于批量导入场景下的数据分块传输，属于data-loader模块的数据导入核心组件
@SuppressWarnings({"SameNameButDifferent", "MissingSummary"}) // 抑制Lombok生成的同名不同类警告和缺失摘要警告
@Data // 使用Lombok自动生成getter、setter、equals、hashCode、toString等方法
@Builder // 使用Lombok自动生成构建器模式，支持链式调用创建对象实例
public class ImportDataChunk { // 导入数据块类，用于封装从导入文件中读取的一批数据行，作为数据导入流程中的基本传输单元，支持并发处理和批量操作

  int dataChunkId; // 数据块唯一标识符，由原子计数器生成，用于在并发环境下区分不同的数据块，便于日志追踪和状态管理
  List<ImportRow> sourceData; // 源数据列表，包含该数据块中的所有导入行数据，每行数据以ImportRow对象形式存储，携带原始JSON数据和行号信息
}
