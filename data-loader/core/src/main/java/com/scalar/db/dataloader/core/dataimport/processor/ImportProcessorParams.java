package com.scalar.db.dataloader.core.dataimport.processor;

import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.TransactionMode;
import com.scalar.db.dataloader.core.dataimport.ImportOptions;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDao;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * Parameters class for the import processor containing all necessary components for data import
 * operations.
 *
 * <p>This class is immutable and uses the Builder pattern for construction. It encapsulates all
 * required parameters and dependencies for processing data imports in ScalarDB.
 */
@SuppressWarnings("SameNameButDifferent")
@Builder
@Value
public class ImportProcessorParams { // 导入处理器参数类，封装了数据导入操作所需的所有组件和依赖，使用Builder模式构建的不可变类
  /** The transaction mode for data operations. */
  TransactionMode transactionMode; // 事务模式，用于指定数据操作的事务处理方式（如事务模式或非事务模式）

  /** Configuration options for the import operation. */
  ImportOptions importOptions; // 导入操作配置选项，包含导入过程中的各种配置参数

  /** Mapping of table names to their corresponding metadata definitions. */
  Map<String, TableMetadata> tableMetadataByTableName; // 表名到表元数据的映射，用于获取每个表的结构定义信息

  /** Data type information for table columns. */
  TableColumnDataTypes tableColumnDataTypes; // 表列的数据类型信息，用于处理数据类型转换和验证

  /** Data Access Object for ScalarDB operations. */
  ScalarDbDao dao; // ScalarDB数据访问对象，用于执行实际的数据库操作

  /** Transaction manager for handling transactional operations. */
  DistributedTransactionManager distributedTransactionManager; // 分布式事务管理器，用于处理事务性操作（仅在事务模式下使用）
}
