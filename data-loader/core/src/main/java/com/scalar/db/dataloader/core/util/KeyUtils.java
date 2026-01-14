package com.scalar.db.dataloader.core.util; // 包声明，定义该类所属的包路径

import com.fasterxml.jackson.databind.JsonNode; // 导入Jackson库的JsonNode类，用于处理JSON节点
import com.fasterxml.jackson.databind.node.ObjectNode; // 导入Jackson库的ObjectNode类，用于处理JSON对象节点
import com.scalar.db.api.TableMetadata; // 导入ScalarDB API的TableMetadata类，用于获取表元数据信息
import com.scalar.db.dataloader.core.ColumnInfo; // 导入数据加载器的ColumnInfo类，用于封装列信息
import com.scalar.db.dataloader.core.ColumnKeyValue; // 导入数据加载器的ColumnKeyValue类，用于封装列名和值
import com.scalar.db.dataloader.core.DataLoaderError; // 导入数据加载器的DataLoaderError类，用于定义错误类型
import com.scalar.db.dataloader.core.exception.Base64Exception; // 导入Base64异常类，用于处理Base64编码/解码错误
import com.scalar.db.dataloader.core.exception.ColumnParsingException; // 导入列解析异常类，用于处理列值解析错误
import com.scalar.db.dataloader.core.exception.KeyParsingException; // 导入键解析异常类，用于处理键值解析错误
import com.scalar.db.io.Column; // 导入ScalarDB IO的Column类，用于表示数据库列
import com.scalar.db.io.DataType; // 导入ScalarDB IO的DataType类，用于定义数据类型
import com.scalar.db.io.Key; // 导入ScalarDB IO的Key类，用于表示数据库键（分区键或聚簇键）
import java.util.ArrayList; // 导入Java集合框架的ArrayList类，用于动态数组
import java.util.List; // 导入Java集合框架的List接口，用于列表操作
import java.util.Map; // 导入Java集合框架的Map接口，用于键值对映射
import java.util.Optional; // 导入Java的Optional类，用于可能为空的容器对象
import java.util.Set; // 导入Java集合框架的Set接口，用于集合操作
import javax.annotation.Nullable; // 导入Nullable注解，用于标记可能为null的参数或返回值

/**
 * Utility class for creating and managing ScalarDB keys. // 工具类，用于创建和管理ScalarDB键
 *
 * <p>This class provides utility methods for: // 该类提供以下实用方法：
 *
 * <ul>
 *   <li>Creating partition and clustering keys from source records // 从源记录创建分区键和聚簇键
 *   <li>Parsing key-value pairs into ScalarDB Key instances // 将键值对解析为ScalarDB Key实例
 *   <li>Creating composite keys from multiple columns // 从多个列创建复合键
 * </ul>
 *
 * <p>The class handles proper type conversion and validation of keys according to the table
 * metadata and column data types. It also provides comprehensive error handling for various
 * key-related operations. // 该类根据表元数据和列数据类型处理键的正确类型转换和验证，并为各种键相关操作提供全面的错误处理
 */
public final class KeyUtils { // 定义一个最终的公共工具类，用于处理ScalarDB键的创建和管理，包含分区键、聚簇键和复合键的构建逻辑

  /** Restrict instantiation via private constructor */ // 通过私有构造函数限制实例化，防止外部创建该类的实例
  private KeyUtils() {} // 私有构造函数，确保该类不能被实例化，所有方法都是静态的

  /**
   * Creates an {@link Optional} clustering key from the given source record. // 从给定的源记录创建一个Optional聚簇键
   *
   * <p>This method constructs a clustering key by extracting values from the source record for each
   * clustering key column. If any required clustering key column is missing from the source record
   * or if there's an error in data conversion, an empty Optional is returned. // 该方法通过从源记录中提取每个聚簇键列的值来构造聚簇键，如果任何必需的聚簇键列在源记录中缺失或数据转换出错，则返回空的Optional
   *
   * @param clusteringKeyNames A set of column names that make up the clustering key // 组成聚簇键的列名集合
   * @param dataTypeByColumnName A map defining the data type for each column name // 定义每个列名对应数据类型的映射
   * @param sourceRecord The source record containing the column values // 包含列值的源记录（JSON对象）
   * @return An {@link Optional} containing the clustering key if all required columns exist and are
   *     valid, otherwise {@link Optional#empty()} // 如果所有必需列都存在且有效，则返回包含聚簇键的Optional，否则返回空的Optional
   */
  public static Optional<Key> createClusteringKeyFromSource( // 公共静态方法，从源记录创建聚簇键，返回Optional包装的Key对象
      Set<String> clusteringKeyNames, // 参数：聚簇键列名集合，用于标识哪些列组成聚簇键
      Map<String, DataType> dataTypeByColumnName, // 参数：列名到数据类型的映射，用于类型转换
      ObjectNode sourceRecord) { // 参数：源记录（JSON对象），包含实际的列值
    return clusteringKeyNames.isEmpty() // 检查聚簇键列名集合是否为空
        ? Optional.empty() // 如果为空，返回空的Optional，表示没有聚簇键
        : createKeyFromSource(clusteringKeyNames, dataTypeByColumnName, sourceRecord); // 如果不为空，调用内部方法创建键
  }

  /**
   * Creates an {@link Optional} partition key from the given source record. // 从给定的源记录创建一个Optional分区键
   *
   * <p>This method constructs a partition key by extracting values from the source record for each
   * partition key column. If any required partition key column is missing from the source record or
   * if there's an error in data conversion, an empty Optional is returned. // 该方法通过从源记录中提取每个分区键列的值来构造分区键，如果任何必需的分区键列在源记录中缺失或数据转换出错，则返回空的Optional
   *
   * @param partitionKeyNames A set of column names that make up the partition key // 组成分区键的列名集合
   * @param dataTypeByColumnName A map defining the data type for each column name // 定义每个列名对应数据类型的映射
   * @param sourceRecord The source record containing the column values // 包含列值的源记录（JSON对象）
   * @return An {@link Optional} containing the partition key if all required columns exist and are
   *     valid, otherwise {@link Optional#empty()} // 如果所有必需列都存在且有效，则返回包含分区键的Optional，否则返回空的Optional
   */
  public static Optional<Key> createPartitionKeyFromSource( // 公共静态方法，从源记录创建分区键，返回Optional包装的Key对象
      Set<String> partitionKeyNames, // 参数：分区键列名集合，用于标识哪些列组成分区键
      Map<String, DataType> dataTypeByColumnName, // 参数：列名到数据类型的映射，用于类型转换
      ObjectNode sourceRecord) { // 参数：源记录（JSON对象），包含实际的列值
    return createKeyFromSource(partitionKeyNames, dataTypeByColumnName, sourceRecord); // 直接调用内部方法创建键，分区键和聚簇键的创建逻辑相同
  }

  /**
   * Converts a key-value pair into a ScalarDB Key instance for a specific ScalarDB table. // 将键值对转换为特定ScalarDB表的Key实例
   *
   * <p>This method performs the following steps: // 该方法执行以下步骤：
   *
   * <ol>
   *   <li>Validates that the column exists in the table metadata // 验证列是否存在于表元数据中
   *   <li>Determines the correct data type for the column // 确定列的正确数据类型
   *   <li>Converts the value to the appropriate type // 将值转换为适当的类型
   *   <li>Creates and returns a new ScalarDB Key instance // 创建并返回新的ScalarDB Key实例
   * </ol>
   *
   * @param columnKeyValue A key-value pair containing the column name and value // 包含列名和值的键值对对象
   * @param namespace The name of the ScalarDB namespace // ScalarDB命名空间的名称
   * @param tableName The name of the ScalarDB table // ScalarDB表的名称
   * @param tableMetadata Metadata for the ScalarDB table // ScalarDB表的元数据信息
   * @return A new ScalarDB Key instance formatted according to the data type, or null if
   *     columnKeyValue is null // 根据数据类型格式化的新ScalarDB Key实例，如果columnKeyValue为null则返回null
   * @throws KeyParsingException If the column doesn't exist in the table or if there's an error
   *     parsing the value // 如果列不存在于表中或解析值时出错，则抛出KeyParsingException
   */
  @Nullable // 注解：表示返回值可能为null
  public static Key parseKeyValue( // 公共静态方法，将键值对解析为ScalarDB Key对象
      @Nullable ColumnKeyValue columnKeyValue, // 参数：可能为null的键值对对象，包含列名和值
      String namespace, // 参数：命名空间名称，用于标识表所在的命名空间
      String tableName, // 参数：表名称，用于标识具体的表
      TableMetadata tableMetadata) // 参数：表元数据，用于获取列的数据类型信息
      throws KeyParsingException { // 声明可能抛出键解析异常
    if (columnKeyValue == null) { // 检查键值对参数是否为null
      return null; // 如果为null，直接返回null
    } // 结束if语句
    String columnName = columnKeyValue.getColumnName(); // 从键值对对象中获取列名
    DataType columnDataType = tableMetadata.getColumnDataType(columnName); // 从表元数据中获取该列的数据类型
    if (columnDataType == null) { // 检查列的数据类型是否为null（表示列不存在）
      throw new KeyParsingException( // 抛出键解析异常，因为列不存在
          DataLoaderError.INVALID_COLUMN_NON_EXISTENT.buildMessage( // 构建错误消息，指示列不存在
              columnName, tableName, namespace)); // 传入列名、表名和命名空间以生成详细的错误消息
    } // 结束if语句
    ColumnInfo columnInfo = // 创建列信息对象，用于后续的列值转换
        ColumnInfo.builder() // 使用建造者模式开始构建ColumnInfo对象
            .namespace(namespace) // 设置命名空间
            .tableName(tableName) // 设置表名
            .columnName(columnName) // 设置列名
            .build(); // 完成ColumnInfo对象的构建
    return createKey(columnDataType, columnInfo, columnKeyValue.getColumnValue()); // 调用createKey方法创建Key对象并返回
  }

  /**
   * Creates a ScalarDB key based on the provided data type, column information, and value. // 根据提供的数据类型、列信息和值创建ScalarDB键
   *
   * <p>This method handles the conversion of string values to their appropriate ScalarDB data types
   * and constructs a single-column key. The method ensures type safety and proper formatting of the
   * key value according to the specified data type. // 该方法处理字符串值到适当ScalarDB数据类型的转换，并构造单列键，方法确保类型安全并根据指定的数据类型正确格式化键值
   *
   * @param dataType The data type of the specified column // 指定列的数据类型
   * @param columnInfo The ScalarDB table column information // ScalarDB表列信息
   * @param value The string value to be converted and used as the key // 要转换并用作键的字符串值
   * @return A ScalarDB Key instance containing the converted value // 包含转换后值的ScalarDB Key实例
   * @throws KeyParsingException If there's an error converting the value to the specified data type
   *     or creating the key // 如果将值转换为指定数据类型或创建键时出错，则抛出KeyParsingException
   */
  public static Key createKey(DataType dataType, ColumnInfo columnInfo, String value) // 公共静态方法，根据数据类型、列信息和值创建Key对象
      throws KeyParsingException { // 声明可能抛出键解析异常
    try { // 开始try块，用于捕获可能的异常
      Column<?> keyValue = ColumnUtils.createColumnFromValue(dataType, columnInfo, value); // 调用ColumnUtils工具类将字符串值转换为ScalarDB Column对象
      return Key.newBuilder().add(keyValue).build(); // 使用Key的建造者模式创建Key对象，添加列值并构建
    } catch (ColumnParsingException e) { // 捕获列解析异常
      throw new KeyParsingException(e.getMessage(), e); // 将列解析异常转换为键解析异常并抛出
    } // 结束catch块
  }

  /**
   * Creates a new composite ScalarDB key from multiple columns. // 从多个列创建新的复合ScalarDB键
   *
   * <p>This method creates a composite key by combining multiple columns, each with its own data
   * type and value. The method requires that all input lists (dataTypes, columnNames, and values)
   * have the same length. If the lists are not of equal length, an empty Optional is returned. // 该方法通过组合多个列来创建复合键，每个列都有自己的数据类型和值，方法要求所有输入列表（dataTypes、columnNames和values）具有相同的长度，如果列表长度不相等，则返回空的Optional
   *
   * <p>The method performs the following for each column: // 该方法对每个列执行以下操作：
   *
   * <ol>
   *   <li>Creates a ColumnInfo instance // 创建ColumnInfo实例
   *   <li>Converts the string value to the appropriate data type // 将字符串值转换为适当的数据类型
   *   <li>Adds the converted value to the composite key // 将转换后的值添加到复合键中
   * </ol>
   *
   * @param dataTypes List of data types for each column in the composite key // 复合键中每个列的数据类型列表
   * @param columnNames List of column names corresponding to each data type // 与每个数据类型对应的列名列表
   * @param values List of string values to be converted and used in the key // 要转换并在键中使用的字符串值列表
   * @return An Optional containing the composite ScalarDB Key if successful, or empty if the input
   *     lists have different lengths // 如果成功，返回包含复合ScalarDB Key的Optional，如果输入列表长度不同则返回空
   * @throws Base64Exception If there's an error processing Base64-encoded values // 如果处理Base64编码值时出错，则抛出Base64Exception
   * @throws ColumnParsingException If there's an error converting any value to its specified data
   *     type // 如果将任何值转换为其指定的数据类型时出错，则抛出ColumnParsingException
   */
  public static Optional<Key> createCompositeKey( // 公共静态方法，创建复合键，返回Optional包装的Key对象
      List<DataType> dataTypes, List<String> columnNames, List<String> values) // 参数：数据类型列表、列名列表和值列表，三个列表必须长度相同
      throws Base64Exception, ColumnParsingException { // 声明可能抛出Base64Exception和ColumnParsingException
    if (!CollectionUtil.areSameLength(dataTypes, columnNames, values)) { // 检查三个列表长度是否相同
      return Optional.empty(); // 如果长度不同，返回空的Optional
    } // 结束if语句
    Key.Builder builder = Key.newBuilder(); // 创建Key的建造者对象，用于构建复合键
    for (int i = 0; i < dataTypes.size(); i++) { // 遍历数据类型列表，处理每个列
      ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnNames.get(i)).build(); // 为当前列创建ColumnInfo对象
      Column<?> keyValue = // 将字符串值转换为ScalarDB Column对象
          ColumnUtils.createColumnFromValue(dataTypes.get(i), columnInfo, values.get(i)); // 使用对应的数据类型、列信息和值
      builder.add(keyValue); // 将转换后的列值添加到键建造者中
    } // 结束for循环
    return Optional.of(builder.build()); // 构建Key对象并用Optional包装后返回
  }

  private static Optional<Key> createKeyFromSource( // 私有静态方法，从源记录创建键（内部辅助方法）
      Set<String> keyNames, Map<String, DataType> columnDataTypes, JsonNode sourceRecord) { // 参数：键名集合、列数据类型映射和源记录JSON节点
    List<DataType> dataTypes = new ArrayList<>(); // 创建数据类型列表，用于存储每个键列的数据类型
    List<String> columnNames = new ArrayList<>(); // 创建列名列表，用于存储每个键列的名称
    List<String> values = new ArrayList<>(); // 创建值列表，用于存储每个键列的值

    for (String keyName : keyNames) { // 遍历所有键名
      if (!columnDataTypes.containsKey(keyName) || !sourceRecord.has(keyName)) { // 检查列数据类型映射中是否包含该键名，且源记录中是否有该字段
        return Optional.empty(); // 如果任一条件不满足，返回空的Optional
      } // 结束if语句
      dataTypes.add(columnDataTypes.get(keyName)); // 将该键的数据类型添加到数据类型列表
      columnNames.add(keyName); // 将键名添加到列名列表
      values.add(sourceRecord.get(keyName).asText()); // 从源记录中获取该键的值并转换为文本，添加到值列表
    } // 结束for循环

    try { // 开始try块，用于捕获可能的异常
      return createCompositeKey(dataTypes, columnNames, values); // 调用createCompositeKey方法创建复合键并返回
    } catch (Base64Exception | ColumnParsingException e) { // 捕获Base64Exception或ColumnParsingException
      return Optional.empty(); // 如果发生异常，返回空的Optional
    } // 结束catch块
  }

  /**
   * Convert a list of ColumnKeyValue objects to a ScalarDB Key instance. // 将ColumnKeyValue对象列表转换为ScalarDB Key实例
   *
   * @param keyValues A list of ColumnKeyValue objects, where each object contains a column name and
   *     its corresponding value // ColumnKeyValue对象列表，每个对象包含列名及其对应的值
   * @param tableMetadata Metadata for one ScalarDB table // 一个ScalarDB表的元数据
   * @return A new ScalarDB Key instance formatted by data type // 按数据类型格式化的新ScalarDB Key实例
   * @throws ColumnParsingException if there is an error parsing the column // 如果解析列时出错，则抛出ColumnParsingException
   */
  public static Key parseMultipleKeyValues( // 公共静态方法，将多个键值对解析为Key对象
      List<ColumnKeyValue> keyValues, TableMetadata tableMetadata) throws ColumnParsingException { // 参数：键值对列表和表元数据，声明可能抛出列解析异常
    Key.Builder builder = Key.newBuilder(); // 创建Key的建造者对象，用于构建复合键
    for (ColumnKeyValue keyValue : keyValues) { // 遍历所有键值对
      String columnName = keyValue.getColumnName(); // 从键值对对象中获取列名
      String value = keyValue.getColumnValue(); // 从键值对对象中获取列值
      DataType columnDataType = tableMetadata.getColumnDataType(columnName); // 从表元数据中获取该列的数据类型
      ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 创建列信息对象
      Column<?> keyValueCol = ColumnUtils.createColumnFromValue(columnDataType, columnInfo, value); // 将字符串值转换为ScalarDB Column对象
      builder.add(keyValueCol); // 将转换后的列值添加到键建造者中
    } // 结束for循环
    return builder.build(); // 构建并返回Key对象
  } // 结束方法
} // 结束类定义