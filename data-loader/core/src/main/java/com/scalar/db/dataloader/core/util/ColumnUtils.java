package com.scalar.db.dataloader.core.util; // 定义工具类的包路径，属于data-loader核心模块的util包

import com.fasterxml.jackson.databind.JsonNode; // 导入Jackson库的JsonNode类，用于处理JSON数据结构
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示查询结果
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata接口，包含表的元数据信息
import com.scalar.db.dataloader.core.ColumnInfo; // 导入数据加载器的ColumnInfo类，封装列的详细信息
import com.scalar.db.dataloader.core.Constants; // 导入常量类，包含数据加载器使用的常量定义
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器错误枚举，定义各种错误类型
import com.scalar.db.dataloader.core.exception.Base64Exception; // 导入Base64编码解码异常类
import com.scalar.db.dataloader.core.exception.ColumnParsingException; // 导入列解析异常类，处理列值解析错误
import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类，表示长整型列
import com.scalar.db.io.BlobColumn; // 导入BlobColumn类，表示二进制大对象列
import com.scalar.db.io.BooleanColumn; // 导入BooleanColumn类，表示布尔型列
import com.scalar.db.io.Column; // 导入Column基类，所有列类型的父类
import com.scalar.db.io.DataType; // 导入DataType枚举，定义ScalarDB支持的所有数据类型
import com.scalar.db.io.DateColumn; // 导入DateColumn类，表示日期列
import com.scalar.db.io.DoubleColumn; // 导入DoubleColumn类，表示双精度浮点列
import com.scalar.db.io.FloatColumn; // 导入FloatColumn类，表示单精度浮点列
import com.scalar.db.io.IntColumn; // 导入IntColumn类，表示整型列
import com.scalar.db.io.TextColumn; // 导入TextColumn类，表示文本列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类，表示时间列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类，表示时间戳列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类，表示带时区的时间戳列
import com.scalar.db.transaction.consensuscommit.ConsensusCommitUtils; // 导入ConsensusCommitUtils工具类，处理共识提交相关的事务元数据
import java.time.Instant; // 导入Instant类，表示时间线上的瞬时点
import java.time.LocalDate; // 导入LocalDate类，表示日期（年月日）
import java.time.LocalDateTime; // 导入LocalDateTime类，表示本地日期时间
import java.time.LocalTime; // 导入LocalTime类，表示本地时间
import java.time.format.DateTimeParseException; // 导入日期时间解析异常类
import java.util.ArrayList; // 导入ArrayList类，动态数组实现
import java.util.Base64; // 导入Base64类，用于Base64编码和解码
import java.util.HashSet; // 导入HashSet类，哈希集合实现
import java.util.List; // 导入List接口，列表集合
import java.util.Map; // 导入Map接口，键值对集合
import java.util.Set; // 导入Set接口，不重复元素集合
import javax.annotation.Nullable; // 导入Nullable注解，标记参数可以为null

/**
 * Utility class for creating and managing ScalarDB columns. // 创建和管理ScalarDB列的工具类
 *
 * <p>This class provides utility methods for: // 该类提供以下实用方法：
 *
 * <ul>
 *   <li>Creating ScalarDB columns from various data types and values // 从各种数据类型和值创建ScalarDB列
 *   <li>Converting between ScalarDB Result objects and column data // 在ScalarDB Result对象和列数据之间进行转换
 *   <li>Handling special data formats like base64 encoding for BLOB data // 处理特殊数据格式，如BLOB数据的base64编码
 *   <li>Managing transaction-related metadata columns // 管理与事务相关的元数据列
 * </ul>
 *
 * <p>The class supports all ScalarDB data types including: // 该类支持所有ScalarDB数据类型，包括：
 *
 * <ul>
 *   <li>Basic types: BOOLEAN, INT, BIGINT, FLOAT, DOUBLE, TEXT // 基本类型：布尔、整型、长整型、浮点、双精度、文本
 *   <li>Binary data: BLOB (requires base64 encoding) // 二进制数据：BLOB（需要base64编码）
 *   <li>Temporal types: DATE, TIME, TIMESTAMP, TIMESTAMPTZ // 时间类型：日期、时间、时间戳、带时区时间戳
 * </ul>
 */
public final class ColumnUtils { // 定义最终的ColumnUtils工具类，防止被继承

  /** Restrict instantiation via private constructor */ // 通过私有构造函数限制实例化
  private ColumnUtils() {} // 私有构造函数，确保该工具类不会被实例化

  /**
   * Creates a ScalarDB column from the given data type, column information, and value. // 根据给定的数据类型、列信息和值创建ScalarDB列
   *
   * <p>This method handles the creation of columns for all supported ScalarDB data types. For BLOB // 该方法处理所有支持的ScalarDB数据类型的列创建。对于BLOB
   * type columns, the input value must be base64 encoded before being passed to this method. // 类型列，输入值必须在传递给此方法之前进行base64编码
   *
   * <p>If the provided value is {@code null}, a null column of the appropriate type is created. // 如果提供的值为null，则创建适当类型的null列
   *
   * @param dataType the data type of the specified column (e.g., BOOLEAN, INT, TEXT, etc.) // 指定列的数据类型（如BOOLEAN、INT、TEXT等）
   * @param columnInfo the ScalarDB table column information containing column name and metadata // 包含列名和元数据的ScalarDB表列信息
   * @param value the string representation of the value for the ScalarDB column (maybe {@code // ScalarDB列值的字符串表示（可能为null
   *     null})
   * @return the ScalarDB column created from the specified data // 从指定数据创建的ScalarDB列
   * @throws ColumnParsingException if an error occurs while creating the column, such as: // 如果创建列时发生错误，则抛出列解析异常，例如：
   *     <ul>
   *       <li>Invalid number format for numeric types // 数值类型的数字格式无效
   *       <li>Invalid base64 encoding for BLOB type // BLOB类型的base64编码无效
   *       <li>Invalid date/time format for temporal types // 时间类型的日期/时间格式无效
   *     </ul>
   */
  public static Column<?> createColumnFromValue( // 根据数据类型、列信息和值创建ScalarDB列的静态方法
      DataType dataType, ColumnInfo columnInfo, @Nullable String value) // 方法参数：数据类型、列信息、列值（可为null）
      throws ColumnParsingException { // 声明可能抛出列解析异常
    String columnName = columnInfo.getColumnName(); // 从列信息中获取列名
    if (value != null) { // 如果值不为null
      if (dataType.equals(DataType.TEXT)) { // 且数据类型为TEXT类型
        if (Constants.CSV_TEXT_NULL_VALUE.equals(value)) { // 判断值是否等于CSV文本的null常量值
          value = null; // 如果等于，将值设置为null
        }
      } else if (value.equalsIgnoreCase("null")) { // 如果数据类型不是TEXT且值忽略大小写等于"null"字符串
        value = null; // 将值设置为null
      }
    }
    try { // 开始try块，处理可能的异常
      switch (dataType) { // 根据数据类型进行switch判断
        case BOOLEAN: // 布尔类型
          return value != null // 如果值不为null
              ? BooleanColumn.of(columnName, Boolean.parseBoolean(value)) // 创建布尔列，解析字符串为布尔值
              : BooleanColumn.ofNull(columnName); // 否则创建null布尔列
        case INT: // 整型类型
          return value != null // 如果值不为null
              ? IntColumn.of(columnName, Integer.parseInt(value)) // 创建整型列，解析字符串为整数
              : IntColumn.ofNull(columnName); // 否则创建null整型列
        case BIGINT: // 长整型类型
          return value != null // 如果值不为null
              ? BigIntColumn.of(columnName, Long.parseLong(value)) // 创建长整型列，解析字符串为长整数
              : BigIntColumn.ofNull(columnName); // 否则创建null长整型列
        case FLOAT: // 单精度浮点类型
          return value != null // 如果值不为null
              ? FloatColumn.of(columnName, Float.parseFloat(value)) // 创建浮点列，解析字符串为浮点数
              : FloatColumn.ofNull(columnName); // 否则创建null浮点列
        case DOUBLE: // 双精度浮点类型
          return value != null // 如果值不为null
              ? DoubleColumn.of(columnName, Double.parseDouble(value)) // 创建双精度列，解析字符串为双精度数
              : DoubleColumn.ofNull(columnName); // 否则创建null双精度列
        case TEXT: // 文本类型
          return value != null ? TextColumn.of(columnName, value) : TextColumn.ofNull(columnName); // 如果值不为null创建文本列，否则创建null文本列
        case BLOB: // 二进制大对象类型
          // Source blob values need to be base64 encoded // 源blob值需要base64编码
          return value != null // 如果值不为null
              ? BlobColumn.of(columnName, Base64.getDecoder().decode(value)) // 创建BLOB列，解码base64字符串为字节数组
              : BlobColumn.ofNull(columnName); // 否则创建null BLOB列
        case DATE: // 日期类型
          return value != null // 如果值不为null
              ? DateColumn.of(columnName, LocalDate.parse(value)) // 创建日期列，解析字符串为LocalDate
              : DateColumn.ofNull(columnName); // 否则创建null日期列
        case TIME: // 时间类型
          return value != null // 如果值不为null
              ? TimeColumn.of(columnName, LocalTime.parse(value)) // 创建时间列，解析字符串为LocalTime
              : TimeColumn.ofNull(columnName); // 否则创建null时间列
        case TIMESTAMP: // 时间戳类型
          return value != null // 如果值不为null
              ? TimestampColumn.of(columnName, LocalDateTime.parse(value)) // 创建时间戳列，解析字符串为LocalDateTime
              : TimestampColumn.ofNull(columnName); // 否则创建null时间戳列
        case TIMESTAMPTZ: // 带时区的时间戳类型
          return value != null // 如果值不为null
              ? TimestampTZColumn.of(columnName, Instant.parse(value)) // 创建带时区时间戳列，解析字符串为Instant
              : TimestampTZColumn.ofNull(columnName); // 否则创建null带时区时间戳列
        default: // 默认情况（不应该发生）
          throw new AssertionError(); // 抛出断言错误，表示代码逻辑错误
      }
    } catch (NumberFormatException e) { // 捕获数字格式异常
      throw new ColumnParsingException( // 抛出列解析异常
          DataLoaderError.INVALID_NUMBER_FORMAT_FOR_COLUMN_VALUE.buildMessage( // 构建无效数字格式的错误消息
              value, columnName, columnInfo.getTableName(), columnInfo.getNamespace()), // 传入值、列名、表名、命名空间
          e); // 传入原始异常作为原因
    } catch (DateTimeParseException e) { // 捕获日期时间解析异常
      throw new ColumnParsingException( // 抛出列解析异常
          DataLoaderError.INVALID_DATE_TIME_FOR_COLUMN_VALUE.buildMessage( // 构建无效日期时间格式的错误消息
              value, columnName, columnInfo.getTableName(), columnInfo.getNamespace()), // 传入值、列名、表名、命名空间
          e); // 传入原始异常作为原因
    } catch (IllegalArgumentException e) { // 捕获非法参数异常（base64解码失败）
      throw new ColumnParsingException( // 抛出列解析异常
          DataLoaderError.INVALID_BASE64_ENCODING_FOR_COLUMN_VALUE.buildMessage( // 构建无效base64编码的错误消息
              value, columnName, columnInfo.getTableName(), columnInfo.getNamespace()), // 传入值、列名、表名、命名空间
          e); // 传入原始异常作为原因
    }
  }

  /**
   * Retrieves columns from a ScalarDB Result object, comparing with source data and handling // 从ScalarDB Result对象中检索列，与源数据比较并处理
   * metadata. // 元数据
   *
   * <p>This method processes the result data while: // 该方法在处理结果数据时：
   *
   * <ul>
   *   <li>Excluding transaction metadata columns // 排除事务元数据列
   *   <li>Excluding partition and clustering key columns // 排除分区键和聚类键列
   *   <li>Handling null values based on the ignoreNullValues parameter // 根据ignoreNullValues参数处理null值
   *   <li>Merging data from both ScalarDB Result and source record // 合并来自ScalarDB Result和源记录的数据
   * </ul>
   *
   * @param scalarDBResult the ScalarDB Result object containing the current data // 包含当前数据的ScalarDB Result对象
   * @param sourceRecord the source data in JSON format to compare against // 用于比较的JSON格式源数据
   * @param ignoreNullValues if true, null values will be excluded from the result // 如果为true，将从结果中排除null值
   * @param tableMetadata metadata about the table structure and column types // 关于表结构和列类型的元数据
   * @param namespace namespace in which the table is present // 表所在的命名空间
   * @param table table name to which data is to be imported // 要导入数据的表名
   * @return a List of Column objects representing the processed data // 表示处理后的数据的Column对象列表
   * @throws Base64Exception if there's an error processing base64 encoded BLOB data // 如果处理base64编码的BLOB数据时出错
   * @throws ColumnParsingException if there's an error parsing column values // 如果解析列值时出错
   */
  public static List<Column<?>> getColumnsFromResult( // 从Result对象中获取列的静态方法
      Result scalarDBResult, // ScalarDB Result对象
      JsonNode sourceRecord, // JSON格式的源记录
      boolean ignoreNullValues, // 是否忽略null值的标志
      TableMetadata tableMetadata, // 表元数据
      String namespace, // 命名空间
      String table) // 表名
      throws Base64Exception, ColumnParsingException { // 声明可能抛出的异常类型

    List<Column<?>> columns = new ArrayList<>(); // 创建列列表，用于存储处理后的列
    Set<String> columnsToIgnore = // 获取需要忽略的列名集合
        getColumnsToIgnore( // 调用getColumnsToIgnore方法
            tableMetadata.getPartitionKeyNames(), tableMetadata.getClusteringKeyNames()); // 传入分区键和聚类键名称
    for (String columnName : tableMetadata.getColumnNames()) { // 遍历表中的所有列名
      if (ConsensusCommitUtils.isTransactionMetaColumn(columnName, tableMetadata) // 如果是事务元数据列
          || columnsToIgnore.contains(columnName)) { // 或者是需要忽略的列
        continue; // 跳过该列，继续下一个
      }

      Column<?> column = // 获取列对象
          getColumn( // 调用getColumn方法
              scalarDBResult, // 传入ScalarDB Result对象
              sourceRecord, // 传入源记录
              columnName, // 传入列名
              ignoreNullValues, // 传入是否忽略null值的标志
              tableMetadata.getColumnDataTypes(), // 传入列数据类型映射
              namespace, // 传入命名空间
              table); // 传入表名

      if (column != null) { // 如果列对象不为null
        columns.add(column); // 将列添加到结果列表中
      }
    }

    return columns; // 返回处理后的列列表
  }

  /**
   * Creates a set of column names that should be ignored during processing. // 创建在处理过程中应忽略的列名集合
   *
   * <p>This method combines: // 该方法组合了：
   *
   * <ul>
   *   <li>Transaction metadata columns // 事务元数据列
   *   <li>Partition key columns // 分区键列
   *   <li>Clustering key columns // 聚类键列
   * </ul>
   *
   * @param partitionKeyNames set of column names that are partition keys // 作为分区键的列名集合
   * @param clusteringKeyNames set of column names that are clustering keys // 作为聚类键的列名集合
   * @return a Set of column names that should be ignored during processing // 在处理过程中应忽略的列名集合
   */
  private static Set<String> getColumnsToIgnore( // 获取需要忽略的列名集合的私有静态方法
      Set<String> partitionKeyNames, Set<String> clusteringKeyNames) { // 参数：分区键名集合、聚类键名集合
    Set<String> columnsToIgnore = // 创建需要忽略的列名集合
        new HashSet<>(ConsensusCommitUtils.getTransactionMetaColumns().keySet()); // 初始化为事务元数据列的键集合
    columnsToIgnore.addAll(partitionKeyNames); // 将所有分区键列名添加到忽略集合
    columnsToIgnore.addAll(clusteringKeyNames); // 将所有聚类键列名添加到忽略集合
    return columnsToIgnore; // 返回需要忽略的列名集合
  }

  /**
   * Retrieves a column value by comparing ScalarDB Result data with source record data. // 通过比较ScalarDB Result数据和源记录数据来检索列值
   *
   * <p>This method determines which data source to use for the column value: // 该方法确定使用哪个数据源作为列值：
   *
   * <ul>
   *   <li>If the column exists in ScalarDB Result but not in source record, uses Result data // 如果列存在于ScalarDB Result中但不存在于源记录中，则使用Result数据
   *   <li>Otherwise, uses the source record data // 否则使用源记录数据
   * </ul>
   *
   * @param scalarDBResult the ScalarDB Result object containing current data // 包含当前数据的ScalarDB Result对象
   * @param sourceRecord the source data in JSON format // JSON格式的源数据
   * @param columnName the name of the column to retrieve // 要检索的列名
   * @param ignoreNullValues whether to ignore null values in the result // 是否忽略结果中的null值
   * @param dataTypesByColumns mapping of column names to their data types // 列名到其数据类型的映射
   * @param namespace namespace in which the table is present // 表所在的命名空间
   * @param table table name to which data is to be imported // 要导入数据的表名
   * @return the Column object containing the value, or null if ignored // 包含值的Column对象，如果被忽略则返回null
   * @throws ColumnParsingException if there's an error parsing the column value // 如果解析列值时出错
   */
  private static Column<?> getColumn( // 获取列的私有静态方法
      @Nullable Result scalarDBResult, // ScalarDB Result对象（可为null）
      JsonNode sourceRecord, // JSON格式的源记录
      String columnName, // 列名
      boolean ignoreNullValues, // 是否忽略null值的标志
      Map<String, DataType> dataTypesByColumns, // 列名到数据类型的映射
      String namespace, // 命名空间
      String table) // 表名
      throws ColumnParsingException { // 声明可能抛出列解析异常
    if (scalarDBResult != null && !sourceRecord.has(columnName)) { // 如果Result不为null且源记录中没有该列
      return getColumnFromResult(scalarDBResult, columnName); // 从Result中获取列值
    } else { // 否则
      return getColumnFromSourceRecord( // 从源记录中获取列值
          sourceRecord, columnName, ignoreNullValues, dataTypesByColumns, namespace, table); // 传入所有必要参数
    }
  }

  /**
   * Get column from result // 从结果中获取列
   *
   * @param scalarDBResult result record // 结果记录
   * @param columnName column name // 列名
   * @return column data // 列数据
   */
  private static Column<?> getColumnFromResult(Result scalarDBResult, String columnName) { // 从Result对象中获取列的私有静态方法
    Map<String, Column<?>> columnValues = scalarDBResult.getColumns(); // 从Result对象中获取所有列的映射
    return columnValues.get(columnName); // 根据列名从映射中获取对应的列对象
  }

  /**
   * Get column from result // 从结果中获取列
   *
   * @param sourceRecord source data // 源数据
   * @param columnName column name // 列名
   * @param ignoreNullValues ignore null values or not // 是否忽略null值
   * @param dataTypesByColumns data types of columns // 列的数据类型
   * @param namespace namespace in which the table is present // 表所在的命名空间
   * @param table table name to which data is to be imported // 要导入数据的表名
   * @return column data // 列数据
   * @throws ColumnParsingException if an error occurs while parsing the column // 如果解析列时发生错误
   */
  private static Column<?> getColumnFromSourceRecord( // 从源记录中获取列的私有静态方法
      JsonNode sourceRecord, // JSON格式的源记录
      String columnName, // 列名
      boolean ignoreNullValues, // 是否忽略null值的标志
      Map<String, DataType> dataTypesByColumns, // 列名到数据类型的映射
      String namespace, // 命名空间
      String table) // 表名
      throws ColumnParsingException { // 声明可能抛出列解析异常
    DataType dataType = dataTypesByColumns.get(columnName); // 从映射中获取该列的数据类型
    String columnValue = // 获取列值
        sourceRecord.has(columnName) && !sourceRecord.get(columnName).isNull() // 如果源记录中有该列且值不为null
            ? sourceRecord.get(columnName).asText() // 则获取该列的文本值
            : null; // 否则设置为null
    if (!ignoreNullValues || columnValue != null) { // 如果不忽略null值或者列值不为null
      ColumnInfo columnInfo = // 构建列信息对象
          ColumnInfo.builder().columnName(columnName).tableName(table).namespace(namespace).build(); // 使用构建器设置列名、表名、命名空间
      return createColumnFromValue(dataType, columnInfo, columnValue); // 调用createColumnFromValue方法创建列对象
    }
    return null; // 如果需要忽略null值且列值为null，则返回null
  }
} // 类结束大括号