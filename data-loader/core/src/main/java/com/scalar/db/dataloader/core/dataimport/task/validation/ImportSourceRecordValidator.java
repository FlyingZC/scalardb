package com.scalar.db.dataloader.core.dataimport.task.validation; // 包声明，定义该类所在的包路径

import com.fasterxml.jackson.databind.JsonNode; // 导入Jackson库的JsonNode类，用于处理JSON数据
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata接口，用于获取表的元数据信息
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误枚举，用于定义各种错误消息格式
import com.scalar.db.dataloader.core.DatabaseKeyType; // 导入数据库键类型枚举，区分分区键和聚类键
import com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils; // 导入共识提交工具类，用于判断事务元数据列
import java.util.Set; // 导入Java集合框架的Set接口，用于存储键和列名的集合
import lombok.AccessLevel; // 导入Lombok的访问级别枚举，用于控制构造函数的访问权限
import lombok.NoArgsConstructor; // 导入Lombok注解，用于自动生成无参构造函数

/** Responsible for validating source data prior to import. */ // 负责在导入前验证源数据的类
@SuppressWarnings("SameNameButDifferent") // 压制编译器警告，允许同名但不同的类或方法存在
@NoArgsConstructor(access = AccessLevel.PRIVATE) // 使用Lombok生成私有访问级别的无参构造函数，防止实例化
public class ImportSourceRecordValidator { // 导入源记录验证器类，提供静态方法验证导入数据的完整性和正确性

  /**
   * Create list for validation error messages. Validate everything and not return when one single
   * error is found. Avoiding trial and error imports where every time a new error appears
   *
   * @param partitionKeyNames List of partition keys in table
   * @param clusteringKeyNames List of clustering keys in table
   * @param columnNames List of all column names in table
   * @param sourceRecord source data
   * @param allColumnsRequired If true treat missing columns as an error
   * @param tableMetadata metadata of the table to which data is to be imported
   * @return Source record validation result
   */
  public static ImportSourceRecordValidationResult validateSourceRecord( // 验证源记录的静态方法，检查分区键、聚类键和列的完整性，返回验证结果对象
      Set<String> partitionKeyNames, // 参数：表中分区键名称的集合，用于验证数据是否包含所有必需的分区键
      Set<String> clusteringKeyNames, // 参数：表中聚类键名称的集合，用于验证数据是否包含所有必需的聚类键
      Set<String> columnNames, // 参数：表中所有列名称的集合，用于验证数据是否包含所有必需的列（当allColumnsRequired为true时）
      JsonNode sourceRecord, // 参数：源数据记录的JSON节点对象，代表待验证的单条导入数据
      boolean allColumnsRequired, // 参数：布尔值，指示是否要求必须包含所有列，true表示缺失列将被视为错误
      TableMetadata tableMetadata) { // 参数：表的元数据对象，用于获取表结构信息和判断事务元数据列
    ImportSourceRecordValidationResult validationResult = new ImportSourceRecordValidationResult(); // 创建验证结果对象，用于收集所有验证错误信息

    // check if partition keys are found
    checkMissingKeys(DatabaseKeyType.PARTITION, partitionKeyNames, sourceRecord, validationResult); // 检查源记录中是否包含所有分区键，如果缺失则将错误信息添加到验证结果中

    // check if clustering keys are found
    checkMissingKeys( // 检查源记录中是否包含所有聚类键，如果缺失则将错误信息添加到验证结果中
        DatabaseKeyType.CLUSTERING, clusteringKeyNames, sourceRecord, validationResult); // 传入聚类键类型、聚类键名称集合、源记录和验证结果对象

    // Check if the record is missing any columns
    if (allColumnsRequired) { // 如果要求必须包含所有列，则执行列完整性检查
      checkMissingColumns( // 检查源记录中是否缺失任何列，将错误信息添加到验证结果中
          sourceRecord, // 传入源记录JSON节点对象
          columnNames, // 传入表中所有列名称的集合
          validationResult, // 传入验证结果对象，用于收集错误信息
          validationResult.getColumnsWithErrors(), // 传入已存在错误的列名集合，这些列在检查时将被忽略
          tableMetadata); // 传入表元数据对象，用于判断事务元数据列
    }

    return validationResult; // 返回包含所有验证错误信息的验证结果对象
  }

  /**
   * Check if the required keys are found in the data file.
   *
   * @param keyType Type of key to validate
   * @param keyColumnNames List of required column names
   * @param sourceRecord source data
   * @param validationResult Source record validation result
   */
  public static void checkMissingKeys( // 检查缺失键的静态方法，验证源记录中是否包含所有必需的键（分区键或聚类键）
      DatabaseKeyType keyType, // 参数：键类型，区分是分区键还是聚类键，用于生成相应的错误消息
      Set<String> keyColumnNames, // 参数：必需键的列名集合，用于遍历检查每个键是否存在于源记录中
      JsonNode sourceRecord, // 参数：源记录JSON节点对象，用于检查是否包含指定的键列
      ImportSourceRecordValidationResult validationResult) { // 参数：验证结果对象，用于收集缺失键的错误信息
    for (String columnName : keyColumnNames) { // 遍历所有必需的键列名
      if (!sourceRecord.has(columnName)) { // 如果源记录中不包含当前键列名
        String errorMessageFormat = // 根据键类型构建错误消息格式
            keyType == DatabaseKeyType.PARTITION // 判断是否为分区键类型
                ? DataLoaderError.MISSING_PARTITION_KEY_COLUMN.buildMessage(columnName) // 如果是分区键，构建缺失分区键的错误消息
                : DataLoaderError.MISSING_CLUSTERING_KEY_COLUMN.buildMessage(columnName); // 如果是聚类键，构建缺失聚类键的错误消息
        validationResult.addErrorMessage(columnName, errorMessageFormat); // 将错误消息添加到验证结果对象中，关联到对应的列名
      }
    }
  }

  /**
   * Make sure the json object is not missing any columns. Error added to validation errors lists
   *
   * @param sourceRecord Source json object
   * @param columnNames List of column names for a table
   * @param validationResult Source record validation result
   * @param ignoreColumns Columns that can be ignored in the check
   * @param tableMetadata metadata of the table to which data is to be imported
   */
  public static void checkMissingColumns( // 检查缺失列的静态方法，验证源记录中是否包含所有必需的列
      JsonNode sourceRecord, // 参数：源记录JSON节点对象，用于检查是否包含指定的列
      Set<String> columnNames, // 参数：表中所有列名称的集合，用于遍历检查每个列是否存在于源记录中
      ImportSourceRecordValidationResult validationResult, // 参数：验证结果对象，用于收集缺失列的错误信息
      Set<String> ignoreColumns, // 参数：可以忽略的列名集合，这些列即使缺失也不会被视为错误
      TableMetadata tableMetadata) { // 参数：表元数据对象，用于判断事务元数据列，这些列也会被忽略
    for (String columnName : columnNames) { // 遍历表中所有列名
      // If the field is not a metadata column and is missing and should not be ignored
      if ((ignoreColumns == null || !ignoreColumns.contains(columnName)) // 如果列不在忽略列表中（忽略列表为空或列名不在列表中）
          && !ConsensusCommitUtils.isTransactionMetaColumn(columnName, tableMetadata) // 并且该列不是事务元数据列（如before_image、after_image等）
          && !sourceRecord.has(columnName)) { // 并且源记录中不包含该列
        validationResult.addErrorMessage( // 将缺失列的错误消息添加到验证结果对象中
            columnName, DataLoaderError.MISSING_COLUMN.buildMessage(columnName)); // 使用缺失列的错误消息格式，关联到对应的列名
      }
    }
  }

  /**
   * Make sure the json object is not missing any columns. Error added to validation errors lists
   *
   * @param sourceRecord Source json object
   * @param columnNames List of column names for a table
   * @param validationResult Source record validation result
   * @param tableMetadata metadata of the table to which data is to be imported
   */
  public static void checkMissingColumns( // 检查缺失列的重载静态方法，不指定忽略列列表，将忽略列表设为null
      JsonNode sourceRecord, // 参数：源记录JSON节点对象，用于检查是否包含指定的列
      Set<String> columnNames, // 参数：表中所有列名称的集合，用于遍历检查每个列是否存在于源记录中
      ImportSourceRecordValidationResult validationResult, // 参数：验证结果对象，用于收集缺失列的错误信息
      TableMetadata tableMetadata) { // 参数：表元数据对象，用于判断事务元数据列
    ImportSourceRecordValidator.checkMissingColumns( // 调用完整的checkMissingColumns方法，传入null作为忽略列列表
        sourceRecord, columnNames, validationResult, null, tableMetadata); // 传入源记录、列名集合、验证结果、null忽略列表和表元数据
  }
}
