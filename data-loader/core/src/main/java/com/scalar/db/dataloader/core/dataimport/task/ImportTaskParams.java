package com.scalar.db.dataloader.core.dataimport.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.dataimport.ImportOptions;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
import com.scalar.db.dataloader.core.dataimport.processor.TableColumnDataTypes;
import java.util.Map;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/**
 * Parameters required for executing an import task in the data loader. This class encapsulates all
 * necessary information needed to process and import a single record into ScalarDB.
 */
@SuppressWarnings("SameNameButDifferent") // 抑制警告：允许存在同名但不同的类，用于避免编译器警告
@Builder // Lombok注解：自动生成Builder模式的构建器类，支持链式调用创建对象
@Value // Lombok注解：自动生成不可变类，包含所有字段的getter、equals、hashCode、toString等方法
public class ImportTaskParams { // 数据导入任务的参数封装类，用于传递执行导入任务所需的所有信息，采用不可变设计确保线程安全

  /** The source record to be imported, represented as a JSON node */ // 待导入的源数据记录，以JSON节点形式表示，包含需要导入到ScalarDB的原始数据
  @NonNull JsonNode sourceRecord; // 源数据记录JSON节点，使用@NonNull注解确保不为null，存储待导入的原始数据结构

  /** Identifier for the current chunk of data being processed */ // 当前正在处理的数据块的唯一标识符，用于批量导入时的分片管理
  int dataChunkId; // 数据块ID，标识当前记录所属的数据分块，用于并行处理和进度跟踪

  /** The row number of the current record in the source data */ // 当前记录在源数据文件中的行号，用于定位和错误报告
  int rowNumber; // 行号，记录当前数据在源文件中的位置，便于错误定位和日志追踪

  /** Configuration options for the import process */ // 导入过程的配置选项，包含各种导入行为的控制参数
  @NonNull ImportOptions importOptions; // 导入配置选项对象，使用@NonNull注解确保不为null，封装了导入过程中的各种配置参数

  /** Mapping of table names to their corresponding metadata */ // 表名到表元数据的映射关系，用于验证和转换数据
  @NonNull Map<String, TableMetadata> tableMetadataByTableName; // 表名到表元数据的映射，使用@NonNull注解确保不为null，提供表结构信息用于数据验证

  /** Data type information for table columns */ // 表列的数据类型信息，用于数据类型转换和验证
  @NonNull TableColumnDataTypes tableColumnDataTypes; // 表列数据类型信息对象，使用@NonNull注解确保不为null，存储各表列的数据类型定义

  /** Data Access Object for interacting with ScalarDB */ // 与ScalarDB交互的数据访问对象，负责实际的数据库操作
  @NonNull ScalarDbDao dao; // ScalarDB数据访问对象，使用@NonNull注解确保不为null，提供对ScalarDB的增删改查操作接口
}
