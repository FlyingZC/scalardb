package com.scalar.db.dataloader.core.dataimport.controlfile; // 定义包路径，属于控制文件验证模块的测试包

import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ库的断言方法，用于验证异常抛出

import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口，用于定义表结构信息
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误枚举，定义各种错误消息
import com.scalar.db.dataloader.core.util.TableMetadataUtil; // 导入表元数据工具类，用于生成表查找键
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举，定义列的数据类型
import java.util.HashMap; // 导入Java标准库的HashMap类，用于存储表元数据映射
import java.util.Map; // 导入Java标准库的Map接口，定义键值对集合类型
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

class ControlFileValidatorTest { // 定义控制文件验证器的测试类，用于测试ControlFileValidator的各种验证逻辑

  private static final String TABLE_NAME = "table"; // 定义常量表名，用于测试场景中的表名称

  private static final String TABLE_NAME_TWO = "table_two"; // 定义第二个常量表名，用于测试多表场景
  private static final String NAMESPACE = "ns"; // 定义常量命名空间，用于测试场景中的命名空间名称
  private static final String COLUMN_PARTITION_KEY = "pk"; // 定义常量分区键列名，用于测试场景中的主键列
  private static final String COLUMN_CLUSTERING_KEY = "ck"; // 定义常量聚集键列名，用于测试场景中的聚集列
  private static final String COLUMN_ONE = "c1"; // 定义常量普通列名，用于测试场景中的普通数据列

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_nullValuesGiven_shouldThrowNullPointerException() { // 测试方法：验证当传入null值时应抛出NullPointerException
    assertThatThrownBy(() -> ControlFileValidator.validate(null, null, null)) // 使用AssertJ验证调用validate方法传入三个null参数时抛出异常
        .isExactlyInstanceOf(NullPointerException.class) // 断言抛出的异常类型精确为NullPointerException
        .hasMessage(DataLoaderError.ERROR_METHOD_NULL_ARGUMENT.buildMessage()); // 断言异常消息为空参数错误消息
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_noTableMappingsGiven_shouldThrowControlFileValidationException() { // 测试方法：验证当没有提供表映射时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建空的控制文件对象，不包含任何表映射
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建空的表元数据映射
    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.FULL, tableMetadataMap)) // 传入空控制文件、完整验证级别和空元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage(DataLoaderError.CONTROL_FILE_MISSING_DATA_MAPPINGS.buildMessage()); // 断言异常消息为缺少数据映射错误消息
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_duplicateTableMappingsGiven_shouldThrowControlFileValidationException() { // 测试方法：验证当存在重复表映射时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFile.getTables().add(controlFileTable); // 向控制文件的表列表中添加第一个表映射
    controlFile.getTables().add(controlFileTable); // 向控制文件的表列表中添加第二个相同的表映射（重复）

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .build(); // 构建表元数据对象

    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.MAPPED, tableMetadataMap)) // 传入包含重复表映射的控制文件、映射验证级别和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage(DataLoaderError.DUPLICATE_DATA_MAPPINGS.buildMessage(lookupKey)); // 断言异常消息为重复数据映射错误消息，包含查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_duplicateTableColumnMappingsGiven_shouldThrowControlFileValidationException() { // 测试方法：验证当存在重复列映射时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加第一个列映射
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加第二个相同的列映射（重复）
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .build(); // 构建表元数据对象

    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.MAPPED, tableMetadataMap)) // 传入包含重复列映射的控制文件、映射验证级别和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.MULTIPLE_MAPPINGS_FOR_COLUMN_FOUND.buildMessage(COLUMN_ONE, lookupKey)); // 为找到列的多个映射错误消息，包含列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_missingTableMetadataGiven_shouldThrowControlFileValidationException() { // 测试方法：验证当缺少表元数据时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加列映射
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建空的表元数据映射，不包含任何表元数据

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.MAPPED, tableMetadataMap)) // 传入控制文件、映射验证级别和空的表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.MISSING_NAMESPACE_OR_TABLE.buildMessage(
                controlFileTable.getNamespace(), controlFileTable.getTable())); // 为缺少命名空间或表错误消息，包含命名空间和表名
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_nonExistingTargetColumnGiven_shouldThrowControlFileValidationException() { // 测试方法：验证当目标列不存在时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加列映射，映射到不存在的列
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .build(); // 构建表元数据对象（不包含COLUMN_ONE列）
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.MAPPED, tableMetadataMap)) // 传入控制文件、映射验证级别和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.TARGET_COLUMN_NOT_FOUND.buildMessage(
                COLUMN_ONE, COLUMN_ONE, lookupKey)); // 为找不到目标列错误消息，包含源列名、目标列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_fullValidationAndHasMissingMappedColumnsGiven_shouldThrowControlFileValidationException() { // 测试方法：验证完整验证级别下缺少映射列时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加列映射（只映射了c1列）
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .build(); // 构建表元数据对象（包含pk和c1列，但只映射了c1）
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.FULL, tableMetadataMap)) // 传入控制文件、完整验证级别（要求所有列都有映射）和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.MISSING_COLUMN_MAPPING.buildMessage(COLUMN_PARTITION_KEY, lookupKey)); // 为缺少列映射错误消息，包含未映射的分区键列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_keysValidationAndHasMissingMappedPartitionKeysGiven_shouldThrowControlFileValidationException() { // 测试方法：验证键验证级别下缺少映射的分区键时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加列映射（只映射了c1列，未映射pk）
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .build(); // 构建表元数据对象（包含pk和c1列，但只映射了c1）
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.KEYS, tableMetadataMap)) // 传入控制文件、键验证级别（要求所有键列都有映射）和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.MISSING_PARTITION_KEY.buildMessage(COLUMN_PARTITION_KEY, lookupKey)); // 为缺少分区键映射错误消息，包含未映射的分区键列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_keysValidationAndHasMissingMappedClusteringKeysGiven_shouldThrowControlFileValidationException() { // 测试方法：验证键验证级别下缺少映射的聚集键时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向表的映射列表中添加分区键映射
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加普通列映射（未映射ck聚集键）
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象（包含pk、ck和c1列，但只映射了pk和c1）
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.KEYS, tableMetadataMap)) // 传入控制文件、键验证级别（要求所有键列都有映射）和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.MISSING_CLUSTERING_KEY.buildMessage(COLUMN_CLUSTERING_KEY, lookupKey)); // 为缺少聚集键映射错误消息，包含未映射的聚集键列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_mappedValidationAndValidArgumentsGiven_shouldNotThrowException() // 测试方法：验证映射验证级别下参数有效时不应抛出异常
      throws ControlFileValidationException { // 声明可能抛出控制文件验证异常
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加列映射
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    ControlFileValidator.validate(controlFile, ControlFileValidationLevel.MAPPED, tableMetadataMap); // 调用validate方法进行验证，期望不抛出异常
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_keysValidationAndValidArgumentsGiven_shouldNotThrowException() // 测试方法：验证键验证级别下参数有效时不应抛出异常
      throws ControlFileValidationException { // 声明可能抛出控制文件验证异常
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向表的映射列表中添加分区键映射
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向表的映射列表中添加聚集键映射
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    ControlFileValidator.validate(controlFile, ControlFileValidationLevel.MAPPED, tableMetadataMap); // 调用validate方法进行验证，期望不抛出异常
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void validate_fullValidationAndValidArgumentsGiven_shouldNotThrowException() // 测试方法：验证完整验证级别下参数有效时不应抛出异常
      throws ControlFileValidationException { // 声明可能抛出控制文件验证异常
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建控制文件表对象，指定命名空间和表名
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向表的映射列表中添加分区键映射
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向表的映射列表中添加聚集键映射
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向表的映射列表中添加普通列映射
    controlFile.getTables().add(controlFileTable); // 将表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成表的查找键，格式为"命名空间.表名"

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将查找键和表元数据放入映射中

    ControlFileValidator.validate(controlFile, ControlFileValidationLevel.FULL, tableMetadataMap); // 调用validate方法进行验证，期望不抛出异常
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_twoControlFileTablesAndFullValidationAndHasMissingMappedColumnsGiven_shouldThrowControlFileValidationException() { // 测试方法：验证两个控制文件表在完整验证级别下缺少映射列时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建第一个控制文件表对象
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第一个表的映射列表中添加分区键映射
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第一个表的映射列表中添加聚集键映射
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向第一个表的映射列表中添加普通列映射
    controlFile.getTables().add(controlFileTable); // 将第一个表添加到控制文件的表列表中
    ControlFileTable controlFileTable2 = new ControlFileTable(NAMESPACE, TABLE_NAME_TWO); // 创建第二个控制文件表对象
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第二个表的映射列表中添加分区键映射
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第二个表的映射列表中添加聚集键映射（缺少c1列映射）
    controlFile.getTables().add(controlFileTable2); // 将第二个表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成第一个表的查找键
    String lookupKeyTwo = TableMetadataUtil.getTableLookupKey(controlFileTable2); // 生成第二个表的查找键

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将第一个表的查找键和表元数据放入映射中
    tableMetadataMap.put(lookupKeyTwo, tableMetadata); // 将第二个表的查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.FULL, tableMetadataMap)) // 传入包含两个表的控制文件、完整验证级别和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage(DataLoaderError.MISSING_COLUMN_MAPPING.buildMessage(COLUMN_ONE, lookupKeyTwo)); // 断言异常消息为缺少列映射错误消息，包含第二个表的未映射列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_twoControlFileTablesAndKeysValidationAndHasMissingMappedColumnsGiven_shouldThrowControlFileValidationException() { // 测试方法：验证两个控制文件表在键验证级别下缺少映射列时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建第一个控制文件表对象
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第一个表的映射列表中添加分区键映射
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第一个表的映射列表中添加聚集键映射
    controlFile.getTables().add(controlFileTable); // 将第一个表添加到控制文件的表列表中
    ControlFileTable controlFileTable2 = new ControlFileTable(NAMESPACE, TABLE_NAME_TWO); // 创建第二个控制文件表对象
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第二个表的映射列表中添加分区键映射（缺少ck聚集键映射）
    controlFile.getTables().add(controlFileTable2); // 将第二个表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成第一个表的查找键
    String lookupKeyTwo = TableMetadataUtil.getTableLookupKey(controlFileTable2); // 生成第二个表的查找键

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将第一个表的查找键和表元数据放入映射中
    tableMetadataMap.put(lookupKeyTwo, tableMetadata); // 将第二个表的查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.KEYS, tableMetadataMap)) // 传入包含两个表的控制文件、键验证级别和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.MISSING_CLUSTERING_KEY.buildMessage(
                COLUMN_CLUSTERING_KEY, lookupKeyTwo)); // 为缺少聚集键映射错误消息，包含第二个表的未映射聚集键列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_twoControlFileTablesAndMappedValidationAndHasMissingMappedColumnsInOneTableGiven_shouldThrowControlFileValidationException() { // 测试方法：验证两个控制文件表在映射验证级别下其中一个表缺少映射列时应抛出ControlFileValidationException
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建第一个控制文件表对象
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第一个表的映射列表中添加分区键映射
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第一个表的映射列表中添加聚集键映射
    controlFile.getTables().add(controlFileTable); // 将第一个表添加到控制文件的表列表中
    ControlFileTable controlFileTable2 = new ControlFileTable(NAMESPACE, TABLE_NAME_TWO); // 创建第二个控制文件表对象
    controlFile.getTables().add(controlFileTable2); // 将第二个表添加到控制文件的表列表中（没有任何列映射）

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成第一个表的查找键
    String lookupKeyTwo = TableMetadataUtil.getTableLookupKey(controlFileTable2); // 生成第二个表的查找键

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将第一个表的查找键和表元数据放入映射中
    tableMetadataMap.put(lookupKeyTwo, tableMetadata); // 将第二个表的查找键和表元数据放入映射中

    assertThatThrownBy( // 使用AssertJ验证调用validate方法时抛出异常
            () -> // 使用lambda表达式调用validate方法
                ControlFileValidator.validate(
                    controlFile, ControlFileValidationLevel.KEYS, tableMetadataMap)) // 传入包含两个表的控制文件、键验证级别和表元数据映射
        .isExactlyInstanceOf(ControlFileValidationException.class) // 断言抛出的异常类型精确为ControlFileValidationException
        .hasMessage( // 断言异常消息
            DataLoaderError.MISSING_PARTITION_KEY.buildMessage(COLUMN_PARTITION_KEY, lookupKeyTwo)); // 为缺少分区键映射错误消息，包含第二个表的未映射分区键列名和查找键
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_twoControlFileTablesAndFullValidationAndHasValidArgumentsGiven_shouldNotThrowException() // 测试方法：验证两个控制文件表在完整验证级别下参数有效时不应抛出异常
          throws ControlFileValidationException { // 声明可能抛出控制文件验证异常
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建第一个控制文件表对象
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第一个表的映射列表中添加分区键映射
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第一个表的映射列表中添加聚集键映射
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向第一个表的映射列表中添加普通列映射
    controlFile.getTables().add(controlFileTable); // 将第一个表添加到控制文件的表列表中
    ControlFileTable controlFileTable2 = new ControlFileTable(NAMESPACE, TABLE_NAME_TWO); // 创建第二个控制文件表对象
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第二个表的映射列表中添加分区键映射
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第二个表的映射列表中添加聚集键映射
    controlFileTable2.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向第二个表的映射列表中添加普通列映射
    controlFile.getTables().add(controlFileTable2); // 将第二个表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成第一个表的查找键
    String lookupKeyTwo = TableMetadataUtil.getTableLookupKey(controlFileTable2); // 生成第二个表的查找键

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将第一个表的查找键和表元数据放入映射中
    tableMetadataMap.put(lookupKeyTwo, tableMetadata); // 将第二个表的查找键和表元数据放入映射中

    ControlFileValidator.validate(controlFile, ControlFileValidationLevel.FULL, tableMetadataMap); // 调用validate方法进行验证，期望不抛出异常
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_twoControlFileTablesAndKeysValidationAndHasValidArgumentsGiven_shouldNotThrowException() // 测试方法：验证两个控制文件表在键验证级别下参数有效时不应抛出异常
          throws ControlFileValidationException { // 声明可能抛出控制文件验证异常
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建第一个控制文件表对象
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第一个表的映射列表中添加分区键映射
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第一个表的映射列表中添加聚集键映射
    controlFile.getTables().add(controlFileTable); // 将第一个表添加到控制文件的表列表中
    ControlFileTable controlFileTable2 = new ControlFileTable(NAMESPACE, TABLE_NAME_TWO); // 创建第二个控制文件表对象
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第二个表的映射列表中添加分区键映射
    controlFile.getTables().add(controlFileTable2); // 将第二个表添加到控制文件的表列表中
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_CLUSTERING_KEY, COLUMN_CLUSTERING_KEY)); // 向第二个表的映射列表中添加聚集键映射

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成第一个表的查找键
    String lookupKeyTwo = TableMetadataUtil.getTableLookupKey(controlFileTable2); // 生成第二个表的查找键

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将第一个表的查找键和表元数据放入映射中
    tableMetadataMap.put(lookupKeyTwo, tableMetadata); // 将第二个表的查找键和表元数据放入映射中

    ControlFileValidator.validate(controlFile, ControlFileValidationLevel.KEYS, tableMetadataMap); // 调用validate方法进行验证，期望不抛出异常
  }

  @Test // 标记测试方法，JUnit5会自动执行此方法
  void
      validate_twoControlFileTablesAndMappedValidationAndHasValidArgumentsGiven_shouldNotThrowException() // 测试方法：验证两个控制文件表在映射验证级别下参数有效时不应抛出异常
          throws ControlFileValidationException { // 声明可能抛出控制文件验证异常
    ControlFile controlFile = new ControlFile(); // 创建控制文件对象
    ControlFileTable controlFileTable = new ControlFileTable(NAMESPACE, TABLE_NAME); // 创建第一个控制文件表对象
    controlFileTable
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第一个表的映射列表中添加分区键映射
    controlFileTable.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向第一个表的映射列表中添加普通列映射
    controlFile.getTables().add(controlFileTable); // 将第一个表添加到控制文件的表列表中
    ControlFileTable controlFileTable2 = new ControlFileTable(NAMESPACE, TABLE_NAME_TWO); // 创建第二个控制文件表对象
    controlFileTable2
        .getMappings()
        .add(new ControlFileTableFieldMapping(COLUMN_PARTITION_KEY, COLUMN_PARTITION_KEY)); // 向第二个表的映射列表中添加分区键映射
    controlFileTable2.getMappings().add(new ControlFileTableFieldMapping(COLUMN_ONE, COLUMN_ONE)); // 向第二个表的映射列表中添加普通列映射
    controlFile.getTables().add(controlFileTable2); // 将第二个表添加到控制文件的表列表中

    String lookupKey = TableMetadataUtil.getTableLookupKey(controlFileTable); // 生成第一个表的查找键
    String lookupKeyTwo = TableMetadataUtil.getTableLookupKey(controlFileTable2); // 生成第二个表的查找键

    TableMetadata tableMetadata = // 创建表元数据构建器
        TableMetadata.newBuilder()
            .addColumn(COLUMN_PARTITION_KEY, DataType.TEXT) // 添加分区键列，数据类型为TEXT
            .addColumn(COLUMN_CLUSTERING_KEY, DataType.TEXT) // 添加聚集键列，数据类型为TEXT
            .addColumn(COLUMN_ONE, DataType.TEXT) // 添加普通列，数据类型为TEXT
            .addPartitionKey(COLUMN_PARTITION_KEY) // 设置分区键
            .addClusteringKey(COLUMN_CLUSTERING_KEY) // 设置聚集键
            .build(); // 构建表元数据对象
    Map<String, TableMetadata> tableMetadataMap = new HashMap<>(); // 创建表元数据映射
    tableMetadataMap.put(lookupKey, tableMetadata); // 将第一个表的查找键和表元数据放入映射中
    tableMetadataMap.put(lookupKeyTwo, tableMetadata); // 将第二个表的查找键和表元数据放入映射中

    ControlFileValidator.validate(controlFile, ControlFileValidationLevel.MAPPED, tableMetadataMap); // 调用validate方法进行验证，期望不抛出异常
  }
} // 类结束右大括号