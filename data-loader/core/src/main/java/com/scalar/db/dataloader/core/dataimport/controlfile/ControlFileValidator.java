package com.scalar.db.dataloader.core.dataimport.controlfile;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.util.RuntimeUtil;
import com.scalar.db.dataloader.core.util.TableMetadataUtil;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Class to validate a control file */ // 用于验证控制文件的类，确保控制文件中的数据映射配置正确且完整
public class ControlFileValidator { // 控制文件验证器类，提供静态方法来验证控制文件的各种约束条件

  /**
   * Validate a control file
   *
   * @param controlFile Control file instance
   * @param controlFileValidationMode Defines the strictness of the control file validation
   * @param tableMetadataMap Metadata for one or more ScalarDB tables
   * @throws ControlFileValidationException when the control file is invalid
   */ // 验证控制文件的主方法，根据指定的验证级别检查控制文件的完整性和正确性
  public static void validate( // 验证控制文件的静态方法，执行多层验证逻辑以确保数据导入配置正确
      ControlFile controlFile, // 控制文件实例，包含表映射配置信息
      ControlFileValidationLevel controlFileValidationMode, // 控制文件验证级别，定义验证的严格程度（FULL/KEYS/BASIC）
      Map<String, TableMetadata> tableMetadataMap) // 表元数据映射，键为表查找键，值为对应的ScalarDB表元数据
      throws ControlFileValidationException { // 当控制文件验证失败时抛出控制文件验证异常

    // Method argument null check // 方法参数空值检查，确保所有必要参数都不为null
    RuntimeUtil.checkNotNull(controlFile, controlFileValidationMode, tableMetadataMap); // 运行时工具检查，验证输入参数的有效性

    // Make sure the control file is not empty // 确保控制文件不为空，至少包含一个表映射
    checkEmptyMappings(controlFile); // 检查控制文件是否包含至少一个表的数据映射配置

    // Table metadata existence and target column validation // 表元数据存在性和目标列验证，遍历所有表映射进行详细检查
    Set<String> uniqueTables = new HashSet<>(); // 用于跟踪已处理的表的查找键集合，防止重复映射
    for (ControlFileTable controlFileTable : controlFile.getTables()) { // 遍历控制文件中的所有表映射配置
      String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 获取当前表的唯一查找键（namespace.table格式）

      // Make sure that multiple table mappings for one table do not exist // 确保同一个表不存在多个映射配置
      if (uniqueTables.contains(lookupKey)) { // 检查当前表是否已经被处理过
        throw new ControlFileValidationException( // 如果发现重复映射，抛出控制文件验证异常
            DataLoaderError.DUPLICATE_DATA_MAPPINGS.buildMessage(lookupKey)); // 构建重复数据映射的错误消息
      }
      uniqueTables.add(lookupKey); // 将当前表的查找键添加到已处理集合中

      // Make sure no column is mapped multiple times // 确保没有列被多次映射
      Set<String> mappedTargetColumns = getTargetColumnSet(controlFileTable); // 获取当前表已映射的目标列集合

      // Make sure table metadata is provided for each table mentioned in the data mappings // 确保为数据映射中提到的每个表都提供了表元数据
      checkMultiTableMetadata(tableMetadataMap, controlFileTable); // 检查多表元数据，验证映射的表是否在元数据映射中存在

      TableMetadata tableMetadata = tableMetadataMap.get(lookupKey); // 从元数据映射中获取当前表的元数据对象

      // Make sure the specified target columns in the mappings actually exist // 确保映射中指定的目标列实际存在
      checkIfTargetColumnExist(tableMetadata, controlFileTable); // 检查目标列是否存在，验证映射的列在表元数据中是否定义

      // Make sure all table columns are mapped // 确保所有表列都被映射（仅在FULL验证模式下）
      if (controlFileValidationMode == ControlFileValidationLevel.FULL) { // 如果验证级别为FULL，进行最严格的验证
        checkIfAllColumnsAreMapped(tableMetadata, mappedTargetColumns, controlFileTable); // 检查是否所有列都被映射，确保数据完整性
        continue; // 跳过后续的KEYS级别验证，继续处理下一个表
      }

      // Make sure all keys (partition keys and clustering keys) are mapped // 确保所有键（分区键和聚类键）都被映射
      if (controlFileValidationMode == ControlFileValidationLevel.KEYS) { // 如果验证级别为KEYS，只验证关键列
        checkPartitionKeys(tableMetadata, mappedTargetColumns, controlFileTable); // 检查分区键是否都被映射，确保数据可路由
        checkClusteringKeys(tableMetadata, mappedTargetColumns, controlFileTable); // 检查聚类键是否都被映射，确保数据可排序
      }
    }
  }

  /**
   * Check that all table columns are mapped in the control file. Ran only when the control file
   * validation mode is set to 'FULL'
   *
   * @param tableMetadata Metadata for one ScalarDB table
   * @param mappedTargetColumns All target columns that are mapped in the control file
   * @param controlFileTable Control file entry for one ScalarDB table
   * @throws ControlFileValidationException when there is a column that is not mapped in the control
   *     file
   */ // 检查控制文件中是否映射了所有表列，仅在控制文件验证模式设置为'FULL'时运行
  private static void checkIfAllColumnsAreMapped( // 检查是否所有列都被映射的私有静态方法，用于FULL级别验证
      TableMetadata tableMetadata, // ScalarDB表的元数据，包含表的所有列信息
      Set<String> mappedTargetColumns, // 控制文件中已映射的所有目标列集合
      ControlFileTable controlFileTable) // 控制文件中一个ScalarDB表的条目，包含映射配置
      throws ControlFileValidationException { // 当控制文件中有列未被映射时抛出控制文件验证异常
    LinkedHashSet<String> columnNames = tableMetadata.getColumnNames(); // 获取表的所有列名集合，保持插入顺序
    for (String columnName : columnNames) { // 遍历表中的每一列
      if (!mappedTargetColumns.contains(columnName)) { // 检查当前列是否在已映射的目标列集合中
        throw new ControlFileValidationException( // 如果发现未映射的列，抛出控制文件验证异常
            DataLoaderError.MISSING_COLUMN_MAPPING.buildMessage( // 构建缺少列映射的错误消息
                columnName, TableMetadataUtil.getTableLookupKey(controlFileTable))); // 包含缺少的列名和表查找键
      }
    }
  }

  /**
   * Check that the control file has mappings for at least one table
   *
   * @param controlFile Control file instance
   * @throws ControlFileValidationException when the control file has no mappings for any table
   */ // 检查控制文件是否包含至少一个表的映射
  private static void checkEmptyMappings(ControlFile controlFile) // 检查空映射的私有静态方法，确保控制文件不为空
      throws ControlFileValidationException { // 当控制文件没有任何表的映射时抛出控制文件验证异常
    // Make sure data mapping for at least one table is provided // 确保至少提供了一个表的数据映射
    if (controlFile.getTables().isEmpty()) { // 检查控制文件中的表映射集合是否为空
      throw new ControlFileValidationException( // 如果为空，抛出控制文件验证异常
          DataLoaderError.CONTROL_FILE_MISSING_DATA_MAPPINGS.buildMessage()); // 构建控制文件缺少数据映射的错误消息
    }
  }

  /**
   * Check that metadata is provided for each table that is mapped in the control file. If the table
   * metadata is missing this probably means the namespace and table combination does not exist.
   *
   * @param tableMetadataMap Metadata for one or more ScalarDB tables
   * @param controlFileTable Control file entry for one ScalarDB table
   * @throws ControlFileValidationException when metadata for a mapped table is missing
   */ // 检查是否为控制文件中映射的每个表都提供了元数据，如果表元数据缺失通常意味着命名空间和表的组合不存在
  private static void checkMultiTableMetadata( // 检查多表元数据的私有静态方法，验证映射的表是否存在
      Map<String, TableMetadata> tableMetadataMap, ControlFileTable controlFileTable) // 表元数据映射和控制文件表条目
      throws ControlFileValidationException { // 当映射表的元数据缺失时抛出控制文件验证异常
    // Make sure table metadata is available for each table data mapping // 确保每个表数据映射都有可用的表元数据
    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 获取当前表的唯一查找键
    if (!tableMetadataMap.containsKey(lookupKey)) { // 检查表元数据映射中是否包含当前表的查找键
      throw new ControlFileValidationException( // 如果不包含，抛出控制文件验证异常
          DataLoaderError.MISSING_NAMESPACE_OR_TABLE.buildMessage( // 构建缺少命名空间或表的错误消息
              controlFileTable.getNamespace(), controlFileTable.getTable())); // 包含命名空间名和表名
    }
  }

  /**
   * Check that the mapped target column exists in the provided table metadata.
   *
   * @param tableMetadata Metadata for the table
   * @param controlFileTable Control file entry for one ScalarDB table
   * @throws ControlFileValidationException when the target column does not exist
   */ // 检查映射的目标列是否在提供的表元数据中存在
  private static void checkIfTargetColumnExist( // 检查目标列是否存在的私有静态方法，验证映射的列名是否有效
      TableMetadata tableMetadata, ControlFileTable controlFileTable) // 表元数据和控制文件表条目
      throws ControlFileValidationException { // 当目标列不存在时抛出控制文件验证异常

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 获取表的唯一查找键用于错误消息
    LinkedHashSet<String> columnNames = tableMetadata.getColumnNames(); // 获取表的所有列名集合

    for (ControlFileTableFieldMapping mapping : controlFileTable.getMappings()) { // 遍历控制文件表的所有字段映射
      // Make sure the target fields are found in the table metadata // 确保目标字段在表元数据中找到
      if (!columnNames.contains(mapping.getTargetColumn())) { // 检查映射的目标列是否在表的列名集合中
        throw new ControlFileValidationException( // 如果不存在，抛出控制文件验证异常
            DataLoaderError.TARGET_COLUMN_NOT_FOUND.buildMessage( // 构建目标列未找到的错误消息
                mapping.getTargetColumn(), mapping.getSourceField(), lookupKey)); // 包含目标列名、源字段名和表查找键
      }
    }
  }

  /**
   * Check that the required partition keys are mapped in the control file. Ran only for control
   * file validation mode KEYS and FULL.
   *
   * @param tableMetadata Metadata for one ScalarDB table
   * @param mappedTargetColumns Set of target columns that are mapped in the control file
   * @param controlFileTable Control file entry for one ScalarDB table
   * @throws ControlFileValidationException when a partition key is not mapped
   */ // 检查控制文件中是否映射了所需的分区键，仅在控制文件验证模式为KEYS和FULL时运行
  private static void checkPartitionKeys( // 检查分区键的私有静态方法，确保数据能够正确路由到分区
      TableMetadata tableMetadata, // ScalarDB表的元数据，包含分区键信息
      Set<String> mappedTargetColumns, // 控制文件中已映射的目标列集合
      ControlFileTable controlFileTable) // 控制文件中一个ScalarDB表的条目
      throws ControlFileValidationException { // 当分区键未被映射时抛出控制文件验证异常
    LinkedHashSet<String> partitionKeyNames = tableMetadata.getPartitionKeyNames(); // 获取表的所有分区键名集合
    for (String partitionKeyName : partitionKeyNames) { // 遍历每个分区键
      if (!mappedTargetColumns.contains(partitionKeyName)) { // 检查当前分区键是否在已映射的目标列集合中
        throw new ControlFileValidationException( // 如果未映射，抛出控制文件验证异常
            DataLoaderError.MISSING_PARTITION_KEY.buildMessage( // 构建缺少分区键的错误消息
                partitionKeyName, TableMetadataUtil.getTableLookupKey(controlFileTable))); // 包含缺少的分区键名和表查找键
      }
    }
  }

  /**
   * Check that the required clustering keys are mapped in the control file. Ran only for control
   * file validation mode KEYS and FULL.
   *
   * @param tableMetadata Metadata for one ScalarDB table
   * @param mappedTargetColumns Set of target columns that are mapped in the control file
   * @param controlFileTable Control file entry for one ScalarDB table
   * @throws ControlFileValidationException when a clustering key is not mapped
   */ // 检查控制文件中是否映射了所需的聚类键，仅在控制文件验证模式为KEYS和FULL时运行
  private static void checkClusteringKeys( // 检查聚类键的私有静态方法，确保数据能够正确排序和查询
      TableMetadata tableMetadata, // ScalarDB表的元数据，包含聚类键信息
      Set<String> mappedTargetColumns, // 控制文件中已映射的目标列集合
      ControlFileTable controlFileTable) // 控制文件中一个ScalarDB表的条目
      throws ControlFileValidationException { // 当聚类键未被映射时抛出控制文件验证异常
    LinkedHashSet<String> clusteringKeyNames = tableMetadata.getClusteringKeyNames(); // 获取表的所有聚类键名集合
    for (String clusteringKeyName : clusteringKeyNames) { // 遍历每个聚类键
      if (!mappedTargetColumns.contains(clusteringKeyName)) { // 检查当前聚类键是否在已映射的目标列集合中
        throw new ControlFileValidationException( // 如果未映射，抛出控制文件验证异常
            DataLoaderError.MISSING_CLUSTERING_KEY.buildMessage( // 构建缺少聚类键的错误消息
                clusteringKeyName, TableMetadataUtil.getTableLookupKey(controlFileTable))); // 包含缺少的聚类键名和表查找键
      }
    }
  }

  /**
   * Check that a control file table mapping does not contain duplicate mappings for the same target
   * column and creates a set of unique mappings
   *
   * @param controlFileTable Control file entry for one ScalarDB table
   * @return Set of uniquely mapped target columns
   * @throws ControlFileValidationException when a duplicate mapping is found
   */ // 检查控制文件表映射是否不包含对同一目标列的重复映射，并创建唯一映射集合
  private static Set<String> getTargetColumnSet(ControlFileTable controlFileTable) // 获取目标列集合的私有静态方法，同时检测重复映射
      throws ControlFileValidationException { // 当发现重复映射时抛出控制文件验证异常
    Set<String> mappedTargetColumns = new HashSet<>(); // 创建已映射目标列的集合，用于检测重复
    for (ControlFileTableFieldMapping mapping : controlFileTable.getMappings()) { // 遍历控制文件表的所有字段映射
      if (!mappedTargetColumns.add(mapping.getTargetColumn())) { // 尝试将目标列添加到集合，如果返回false则表示已存在
        throw new ControlFileValidationException( // 如果发现重复，抛出控制文件验证异常
            DataLoaderError.MULTIPLE_MAPPINGS_FOR_COLUMN_FOUND.buildMessage( // 构建发现列的多个映射的错误消息
                mapping.getTargetColumn(), TableMetadataUtil.getTableLookupKey(controlFileTable))); // 包含重复的目标列名和表查找键
      }
    }
    return mappedTargetColumns; // 返回唯一映射的目标列集合，供后续验证使用
  }
}