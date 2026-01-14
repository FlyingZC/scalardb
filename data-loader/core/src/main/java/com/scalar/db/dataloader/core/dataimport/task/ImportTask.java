package com.scalar.db.dataloader.core.dataimport.task; // 数据导入任务包,包含处理数据导入到ScalarDB表的核心逻辑

import com.fasterxml.jackson.databind.node.ObjectNode; // 导入Jackson的ObjectNode类,用于处理JSON格式的源数据记录
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口,表示数据库查询结果
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata接口,包含表的元数据信息
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误枚举,定义各种错误消息
import com.scalar.db.dataloader.core.dataimport.ImportMode; // 导入导入模式枚举,支持INSERT/UPDATE/UPSERT等模式
import com.scalar.db.dataloader.core.dataimport.ImportOptions; // 导入导入选项类,包含导入操作的所有配置参数
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFile; // 导入控制文件类,用于定义多表导入的映射规则
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTable; // 导入控制文件表配置类,定义单个表的映射规则
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTableFieldMapping; // 导入字段映射类,定义源字段到目标列的映射关系
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException; // 导入ScalarDB DAO异常类,表示数据库访问错误
import com.scalar.db.dataloader.core.dataimport.processor.TableColumnDataTypes; // 导入表列数据类型类,存储各表的列数据类型信息
import com.scalar.db.dataloader.core.dataimport.task.mapping.ImportDataMapping; // 导入数据映射工具类,用于应用字段映射转换
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResult; // 导入导入目标结果类,表示单个表的导入结果
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTargetResultStatus; // 导入导入目标结果状态枚举,定义导入操作的各种状态
import com.scalar.db.dataloader.core.dataimport.task.result.ImportTaskResult; // 导入导入任务结果类,表示整个导入任务的执行结果
import com.scalar.db.dataloader.core.dataimport.task.validation.ImportSourceRecordValidationResult; // 导入源记录验证结果类,包含验证错误信息
import com.scalar.db.dataloader.core.dataimport.task.validation.ImportSourceRecordValidator; // 导入源记录验证器类,负责验证源数据记录的完整性
import com.scalar.db.dataloader.core.exception.Base64Exception; // 导入Base64异常类,表示Base64编码/解码错误
import com.scalar.db.dataloader.core.exception.ColumnParsingException; // 导入列解析异常类,表示列值解析错误
import com.scalar.db.dataloader.core.util.ColumnUtils; // 导入列工具类,提供列操作相关的实用方法
import com.scalar.db.dataloader.core.util.KeyUtils; // 导入键工具类,提供分区键和聚类键的创建方法
import com.scalar.db.dataloader.core.util.TableMetadataUtil; // 导入表元数据工具类,提供表元数据相关的实用方法
import com.scalar.db.io.Column; // 导入ScalarDB的Column类,表示数据库列及其值
import com.scalar.db.io.DataType; // 导入ScalarDB的DataType枚举,定义支持的数据类型
import com.scalar.db.io.Key; // 导入ScalarDB的Key类,表示分区键或聚类键
import java.util.ArrayList; // 导入ArrayList动态数组类,用于存储导入目标结果列表
import java.util.Collections; // 导入Collections工具类,用于创建不可修改的集合
import java.util.LinkedHashSet; // 导入LinkedHashSet类,用于保持插入顺序的键集合
import java.util.List; // 导入List接口,定义列表操作规范
import java.util.Map; // 导入Map接口,定义键值对映射操作规范
import java.util.Optional; // 导入Optional类,用于包装可能为null的值
import javax.annotation.Nullable; // 导入Nullable注解,标记可能为null的参数或返回值
import lombok.RequiredArgsConstructor; // 导入Lombok注解,自动生成包含final字段的构造函数

/**
 * Abstract base class for handling data import tasks into ScalarDB tables. This class provides
 * functionality to import data into single or multiple tables based on the provided import options
 * and control file configurations.
 */
@SuppressWarnings({"SameNameButDifferent"}) // 抑制Lombok警告,允许存在同名但不同的字段
@RequiredArgsConstructor // Lombok注解,自动生成包含所有final字段的构造函数
public abstract class ImportTask { // 抽象基类,处理将数据导入ScalarDB表的任务,支持单表和多表导入

  protected final ImportTaskParams params; // 导入任务参数对象,包含源记录、导入选项、表元数据等所有必要信息

  /**
   * Executes the import task by importing data into one or more database tables. If a control file
   * is specified in the import options, performs a multi-table import. Otherwise, performs a single
   * table import.
   *
   * @return ImportTaskResult containing the results of the import operation including
   *     success/failure status and any error messages for each target table
   */
  public ImportTaskResult execute() { // 执行导入任务,根据配置执行单表或多表导入操作

    ObjectNode mutableSourceRecord = params.getSourceRecord().deepCopy(); // 创建源记录的深拷贝,避免修改原始数据
    ImportOptions importOptions = params.getImportOptions(); // 获取导入选项配置

    // Single table import
    if (importOptions.getControlFile() == null) { // 如果没有指定控制文件,则执行单表导入
      String tableLookupKey = // 生成表查找键,用于从元数据映射中获取表信息
          TableMetadataUtil.getTableLookupKey(
              importOptions.getNamespace(), importOptions.getTableName());
      ImportTargetResult singleTargetResult = // 执行单表导入操作
          importIntoSingleTable(
              importOptions.getNamespace(),
              importOptions.getTableName(),
              params.getTableMetadataByTableName().get(tableLookupKey),
              params.getTableColumnDataTypes().getColumnDataTypes(tableLookupKey),
              null,
              mutableSourceRecord);
      // Add the single target result to the list of targets and return the result
      return ImportTaskResult.builder() // 构建导入任务结果对象,包含单个目标结果
          .rawRecord(params.getSourceRecord())
          .rowNumber(params.getRowNumber())
          .targets(new ArrayList<>(Collections.singletonList(singleTargetResult)))
          .build();
    }

    // Multi-table import
    List<ImportTargetResult> multiTargetResults = // 执行多表导入流程
        startMultiTableImportProcess(
            importOptions.getControlFile(),
            params.getTableMetadataByTableName(),
            params.getTableColumnDataTypes(),
            mutableSourceRecord);

    return ImportTaskResult.builder() // 构建导入任务结果对象,包含多个目标结果
        .targets(multiTargetResults)
        .rawRecord(params.getSourceRecord())
        .rowNumber(params.getRowNumber())
        .build();
  }

  /**
   * Processes multi-table import based on the control file configuration. For each table specified
   * in the control file, validates the source data and performs the import operation.
   *
   * @param controlFile control file which maps source data columns to target table columns
   * @param tableMetadataByTableName map of table metadata indexed by table name
   * @param tableColumnDataTypes map of column data types indexed by table name
   * @param mutableSourceRecord source record data that can be modified during import
   * @return List of ImportTargetResult objects containing the results for each table import
   */
  private List<ImportTargetResult> startMultiTableImportProcess( // 处理多表导入流程,根据控制文件配置逐表导入数据
      ControlFile controlFile, // 控制文件,定义源数据到目标表的映射关系
      Map<String, TableMetadata> tableMetadataByTableName, // 表名到表元数据的映射
      TableColumnDataTypes tableColumnDataTypes, // 表名列数据类型的映射
      ObjectNode mutableSourceRecord) { // 可修改的源数据记录

    List<ImportTargetResult> targetResults = new ArrayList<>(); // 初始化目标结果列表

    // Import for every table mapping specified in the control file
    for (ControlFileTable controlFileTable : controlFile.getTables()) { // 遍历控制文件中定义的所有表
      for (ControlFileTableFieldMapping mapping : controlFileTable.getMappings()) { // 遍历每个表的字段映射
        if (!mutableSourceRecord.has(mapping.getSourceField()) // 检查源记录是否缺少源字段
            && !mutableSourceRecord.has(mapping.getTargetColumn())) { // 或目标列
          String errorMessage = // 构建缺少源字段的错误消息
              DataLoaderError.MISSING_SOURCE_FIELD.buildMessage(
                  mapping.getSourceField(), controlFileTable.getTable());

          ImportTargetResult targetResult = // 构建验证失败的目标结果
              ImportTargetResult.builder()
                  .namespace(controlFileTable.getNamespace())
                  .tableName(controlFileTable.getTable())
                  .errors(Collections.singletonList(errorMessage))
                  .status(ImportTargetResultStatus.VALIDATION_FAILED)
                  .build();
          return Collections.singletonList(targetResult); // 返回失败结果,终止导入
        }
      }

      // Import into a single table
      String tableLookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表查找键
      TableMetadata tableMetadata = tableMetadataByTableName.get(tableLookupKey); // 获取表元数据
      Map<String, DataType> dataTypesByColumns = // 获取列数据类型映射
          tableColumnDataTypes.getColumnDataTypes(tableLookupKey);
      // Copied data to an object node data was overwritten by following operations and data check
      // fails when same object is referenced again in logic before
      ObjectNode copyNode = mutableSourceRecord.deepCopy(); // 创建源记录的深拷贝,避免后续操作影响
      ImportTargetResult result = // 执行单表导入操作
          importIntoSingleTable(
              controlFileTable.getNamespace(),
              controlFileTable.getTable(),
              tableMetadata,
              dataTypesByColumns,
              controlFileTable,
              copyNode);
      targetResults.add(result); // 将结果添加到目标结果列表
    }
    // Wrapped in unmodifiable list to fix MixedMutabilityReturnType error-prone warning
    return Collections.unmodifiableList(targetResults); // 返回不可修改的结果列表
  }

  /**
   * Imports data into a single table with validation and error handling. The method performs the
   * following steps: 1. Validates table metadata and source record 2. Creates partition and
   * clustering keys 3. Determines whether to insert or update based on existing data 4. Applies the
   * import operation according to specified import mode
   *
   * @param namespace database namespace name
   * @param table target table name
   * @param tableMetadata metadata describing the table structure
   * @param dataTypeByColumnName map of column names to their data types
   * @param controlFileTable optional control file table configuration for column mapping
   * @param mutableSourceRecord source record to be imported
   * @return ImportTargetResult containing the result of the import operation
   */
  private ImportTargetResult importIntoSingleTable( // 执行单表导入,包含完整的验证和错误处理流程
      String namespace, // 数据库命名空间
      String table, // 目标表名
      TableMetadata tableMetadata, // 表元数据,描述表结构
      Map<String, DataType> dataTypeByColumnName, // 列名到数据类型的映射
      ControlFileTable controlFileTable, // 可选的控制文件表配置,用于字段映射
      ObjectNode mutableSourceRecord) { // 待导入的源数据记录

    ImportOptions importOptions = params.getImportOptions(); // 获取导入选项配置

    if (dataTypeByColumnName == null || tableMetadata == null) { // 检查表元数据是否缺失
      return ImportTargetResult.builder() // 返回验证失败结果
          .namespace(namespace)
          .tableName(table)
          .status(ImportTargetResultStatus.VALIDATION_FAILED)
          .errors(Collections.singletonList(DataLoaderError.TABLE_METADATA_MISSING.buildMessage()))
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .build();
    }

    LinkedHashSet<String> partitionKeyNames = tableMetadata.getPartitionKeyNames(); // 获取分区键列名集合
    LinkedHashSet<String> clusteringKeyNames = tableMetadata.getClusteringKeyNames(); // 获取聚类键列名集合
    LinkedHashSet<String> columnNames = tableMetadata.getColumnNames(); // 获取所有列名集合

    applyDataMapping(controlFileTable, mutableSourceRecord); // 应用字段映射转换

    boolean checkForMissingColumns = shouldCheckForMissingColumns(importOptions); // 判断是否需要检查缺失列

    ImportSourceRecordValidationResult validationResult = // 验证源记录
        validateSourceRecord(
            partitionKeyNames,
            clusteringKeyNames,
            columnNames,
            mutableSourceRecord,
            checkForMissingColumns,
            tableMetadata);

    if (!validationResult.isValid()) { // 如果验证失败
      return ImportTargetResult.builder() // 返回验证失败结果
          .namespace(namespace)
          .tableName(table)
          .status(ImportTargetResultStatus.VALIDATION_FAILED)
          .errors(validationResult.getErrorMessages())
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .build();
    }

    Optional<Key> optionalPartitionKey = // 从源记录创建分区键
        KeyUtils.createPartitionKeyFromSource(
            partitionKeyNames, dataTypeByColumnName, mutableSourceRecord);
    if (!optionalPartitionKey.isPresent()) { // 如果分区键创建失败
      return ImportTargetResult.builder() // 返回验证失败结果
          .namespace(namespace)
          .tableName(table)
          .status(ImportTargetResultStatus.VALIDATION_FAILED)
          .errors(
              Collections.singletonList(
                  DataLoaderError.COULD_NOT_FIND_PARTITION_KEY.buildMessage()))
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .build();
    }
    Optional<Key> optionalClusteringKey = Optional.empty(); // 初始化聚类键为空
    if (!clusteringKeyNames.isEmpty()) { // 如果存在聚类键
      optionalClusteringKey = // 从源记录创建聚类键
          KeyUtils.createClusteringKeyFromSource(
              clusteringKeyNames, dataTypeByColumnName, mutableSourceRecord);
      if (!optionalClusteringKey.isPresent()) { // 如果聚类键创建失败
        return ImportTargetResult.builder() // 返回验证失败结果
            .namespace(namespace)
            .tableName(table)
            .status(ImportTargetResultStatus.VALIDATION_FAILED)
            .errors(
                Collections.singletonList(
                    DataLoaderError.COULD_NOT_FIND_CLUSTERING_KEY.buildMessage()))
            .importedRecord(getRecordForLogging(mutableSourceRecord))
            .build();
      }
    }

    Optional<Result> optionalScalarDBResult; // 声明数据库查询结果变量

    try {
      optionalScalarDBResult = // 从数据库查询现有记录
          getDataRecord(
              namespace, table, optionalPartitionKey.get(), optionalClusteringKey.orElse(null));
    } catch (ScalarDbDaoException e) { // 捕获数据库访问异常
      return ImportTargetResult.builder() // 返回检索失败结果
          .namespace(namespace)
          .tableName(table)
          .status(ImportTargetResultStatus.RETRIEVAL_FAILED)
          .errors(Collections.singletonList(e.getMessage()))
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .build();
    }
    ImportTaskAction importAction = // 根据记录是否存在决定执行插入还是更新
        optionalScalarDBResult.isPresent() ? ImportTaskAction.UPDATE : ImportTaskAction.INSERT;

    if (importAction == ImportTaskAction.INSERT // 如果是插入操作且需要重新验证缺失列
        && shouldRevalidateMissingColumns(importOptions, checkForMissingColumns)) {
      ImportSourceRecordValidationResult validationResultForMissingColumns = // 创建新的验证结果对象
          new ImportSourceRecordValidationResult();
      ImportSourceRecordValidator.checkMissingColumns( // 检查缺失列
          mutableSourceRecord, columnNames, validationResultForMissingColumns, tableMetadata);
      if (!validationResultForMissingColumns.isValid()) { // 如果存在缺失列
        return ImportTargetResult.builder() // 返回缺失列错误结果
            .namespace(namespace)
            .tableName(table)
            .status(ImportTargetResultStatus.MISSING_COLUMNS)
            .errors(
                Collections.singletonList(
                    DataLoaderError.UPSERT_INSERT_MISSING_COLUMNS.buildMessage()))
            .importedRecord(getRecordForLogging(mutableSourceRecord))
            .build();
      }
    }

    if (shouldFailForExistingData(importAction, importOptions)) { // 如果数据已存在且应该失败
      return ImportTargetResult.builder() // 返回数据已存在错误结果
          .namespace(namespace)
          .tableName(table)
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .importAction(importAction)
          .status(ImportTargetResultStatus.DATA_ALREADY_EXISTS)
          .errors(Collections.singletonList(DataLoaderError.DATA_ALREADY_EXISTS.buildMessage()))
          .build();
    }

    if (shouldFailForMissingData(importAction, importOptions)) { // 如果数据不存在且应该失败
      return ImportTargetResult.builder() // 返回数据未找到错误结果
          .namespace(namespace)
          .tableName(table)
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .importAction(importAction)
          .status(ImportTargetResultStatus.DATA_NOT_FOUND)
          .errors(Collections.singletonList(DataLoaderError.DATA_NOT_FOUND.buildMessage()))
          .build();
    }

    List<Column<?>> columns; // 声明列列表变量

    try {
      columns = // 从源记录和现有结果构建列列表
          ColumnUtils.getColumnsFromResult(
              optionalScalarDBResult.orElse(null),
              mutableSourceRecord,
              importOptions.isIgnoreNullValues(),
              tableMetadata,
              namespace,
              table);
    } catch (Base64Exception | ColumnParsingException e) { // 捕获列解析异常
      return ImportTargetResult.builder() // 返回验证失败结果
          .namespace(namespace)
          .tableName(table)
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .status(ImportTargetResultStatus.VALIDATION_FAILED)
          .errors(Collections.singletonList(e.getMessage()))
          .build();
    }

    // Save the record
    try {
      saveRecord( // 保存记录到数据库
          namespace,
          table,
          optionalPartitionKey.get(),
          optionalClusteringKey.orElse(null),
          columns);

      return ImportTargetResult.builder() // 返回保存成功结果
          .namespace(namespace)
          .tableName(table)
          .importAction(importAction)
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .status(ImportTargetResultStatus.SAVED)
          .build();

    } catch (ScalarDbDaoException e) { // 捕获保存异常
      return ImportTargetResult.builder() // 返回保存失败结果
          .namespace(namespace)
          .importedRecord(getRecordForLogging(mutableSourceRecord))
          .tableName(table)
          .importAction(importAction)
          .status(ImportTargetResultStatus.SAVE_FAILED)
          .errors(Collections.singletonList(e.getMessage()))
          .build();
    }
  }

  /**
   * Applies data mapping to the given source record based on the specified control file table.
   *
   * @param controlFileTable the control file table containing column mappings
   * @param mutableSourceRecord the source record to be modified based on the mappings
   */
  private void applyDataMapping(ControlFileTable controlFileTable, ObjectNode mutableSourceRecord) { // 根据控制文件表配置应用数据映射转换
    if (controlFileTable != null) { // 如果存在控制文件表配置
      ImportDataMapping.apply(mutableSourceRecord, controlFileTable); // 应用字段映射规则
    }
  }

  /**
   * Determines whether missing columns should be checked based on import options.
   *
   * @param importOptions the import options to evaluate
   * @return {@code true} if missing columns should be checked, otherwise {@code false}
   */
  private boolean shouldCheckForMissingColumns(ImportOptions importOptions) { // 判断是否需要检查缺失列
    return importOptions.getImportMode() == ImportMode.INSERT // 如果是INSERT模式
        || importOptions.isRequireAllColumns(); // 或者要求所有列必须存在
  }

  /**
   * Validates a source record against the given table metadata and constraints.
   *
   * @param partitionKeyNames the set of partition key names
   * @param clusteringKeyNames the set of clustering key names
   * @param columnNames the set of expected column names
   * @param mutableSourceRecord the source record to be validated
   * @param checkForMissingColumns whether to check for missing columns
   * @param tableMetadata the table metadata containing schema details
   * @return the validation result containing any validation errors or success status
   */
  private ImportSourceRecordValidationResult validateSourceRecord( // 验证源记录是否符合表结构要求
      LinkedHashSet<String> partitionKeyNames, // 分区键列名集合
      LinkedHashSet<String> clusteringKeyNames, // 聚类键列名集合
      LinkedHashSet<String> columnNames, // 所有列名集合
      ObjectNode mutableSourceRecord, // 待验证的源记录
      boolean checkForMissingColumns, // 是否检查缺失列
      TableMetadata tableMetadata) { // 表元数据
    return ImportSourceRecordValidator.validateSourceRecord( // 调用验证器执行验证
        partitionKeyNames,
        clusteringKeyNames,
        columnNames,
        mutableSourceRecord,
        checkForMissingColumns,
        tableMetadata);
  }

  /**
   * Determines whether missing columns should be revalidated when performing an upsert operation.
   *
   * @param importOptions the import options to evaluate
   * @param checkForMissingColumns whether missing columns were initially checked
   * @return {@code true} if missing columns should be revalidated, otherwise {@code false}
   */
  private boolean shouldRevalidateMissingColumns( // 判断UPSERT插入时是否需要重新验证缺失列
      ImportOptions importOptions, // 导入选项
      boolean checkForMissingColumns) { // 初始是否检查了缺失列
    return !checkForMissingColumns && importOptions.getImportMode() == ImportMode.UPSERT; // 如果初始未检查且是UPSERT模式
  }

  /**
   * Determines whether the operation should fail if data already exists.
   *
   * @param importAction the action being performed (e.g., INSERT, UPDATE)
   * @param importOptions the import options specifying behavior
   * @return {@code true} if the operation should fail for existing data, otherwise {@code false}
   */
  private boolean shouldFailForExistingData( // 判断数据已存在时是否应该失败
      ImportTaskAction importAction, // 导入操作类型
      ImportOptions importOptions) { // 导入选项
    return importAction == ImportTaskAction.UPDATE // 如果是更新操作
        && importOptions.getImportMode() == ImportMode.INSERT; // 但导入模式是INSERT
  }

  /**
   * Returns the given source record only if raw record logging is enabled in the import options.
   *
   * <p>This helper method centralizes the logic for conditionally including the raw source record
   * in {@code ImportTargetResult}. If {@code logRawRecord} is disabled, {@code null} is returned to
   * avoid storing or displaying the raw record.
   *
   * @param record the source record to include conditionally
   * @return the provided record if raw record logging is enabled; otherwise {@code null}
   */
  @Nullable
  private ObjectNode getRecordForLogging(ObjectNode record) { // 根据日志配置决定是否返回源记录
    return params.getImportOptions().isLogRawRecord() ? record : null; // 如果启用原始记录日志则返回记录,否则返回null
  }

  /**
   * Determines whether the operation should fail if the expected data is missing.
   *
   * @param importAction the action being performed (e.g., INSERT, UPDATE)
   * @param importOptions the import options specifying behavior
   * @return {@code true} if the operation should fail for missing data, otherwise {@code false}
   */
  private boolean shouldFailForMissingData( // 判断数据不存在时是否应该失败
      ImportTaskAction importAction, // 导入操作类型
      ImportOptions importOptions) { // 导入选项
    return importAction == ImportTaskAction.INSERT // 如果是插入操作
        && importOptions.getImportMode() == ImportMode.UPDATE; // 但导入模式是UPDATE
  }

  /**
   * Retrieves an existing record from the database if it exists.
   *
   * @param namespace the database namespace
   * @param tableName the target table name
   * @param partitionKey the partition key for the record
   * @param clusteringKey the clustering key for the record (can be null)
   * @return Optional containing the Result if found, empty if not found
   * @throws ScalarDbDaoException if there is an error accessing the database
   */
  protected abstract Optional<Result> getDataRecord( // 抽象方法,从数据库获取现有记录,由子类实现
      String namespace, String tableName, Key partitionKey, Key clusteringKey) // 命名空间、表名、分区键、聚类键
      throws ScalarDbDaoException; // 可能抛出数据库访问异常

  /**
   * Saves a record to the database, either as an insert or update operation.
   *
   * @param namespace the database namespace
   * @param tableName the target table name
   * @param partitionKey the partition key for the record
   * @param clusteringKey the clustering key for the record (can be null)
   * @param columns the columns and their values to be saved
   * @throws ScalarDbDaoException if there is an error saving to the database
   */
  protected abstract void saveRecord( // 抽象方法,保存记录到数据库,由子类实现
      String namespace,
      String tableName,
      Key partitionKey,
      Key clusteringKey,
      List<Column<?>> columns)
      throws ScalarDbDaoException;
}
