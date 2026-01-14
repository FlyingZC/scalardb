package com.scalar.db.dataloader.core.dataimport.processor;

import com.scalar.db.io.DataType;
import java.util.HashMap;
import java.util.Map;

/**
 * A class that maintains a mapping of column data types for database tables. // 一个维护数据库表列数据类型映射的类
 *
 * <p>This class provides functionality to store and retrieve data type information for table // 该类提供存储和检索表列数据类型信息的功能
 * columns in a database schema. It uses a nested map structure where the outer map keys are table // 它使用嵌套映射结构，外层映射的键是表名
 * names and the inner map keys are column names. // 内层映射的键是列名
 *
 * <p>Example usage: // 使用示例：
 *
 * <pre>{@code
 * TableColumnDataTypes types = new TableColumnDataTypes();
 *
 * // Add column data types for a table // 为表添加列数据类型
 * types.addColumnDataType("users", "id", DataType.INT);
 * types.addColumnDataType("users", "name", DataType.TEXT);
 *
 * // Retrieve data type for a specific column // 获取特定列的数据类型
 * DataType idType = types.getDataType("users", "id"); // Returns DataType.INT
 *
 * // Get all column data types for a table // 获取表的所有列数据类型
 * Map<String, DataType> userColumns = types.getColumnDataTypes("users");
 * }</pre>
 */
public class TableColumnDataTypes { // 数据加载器的列数据类型管理类，用于维护表名->列名->数据类型的嵌套映射结构
  private final Map<String, Map<String, DataType>> dataTypesByColumnsByTable; // 按表组织的列数据类型映射，外层Map的key是表名，内层Map的key是列名，value是DataType数据类型

  /**
   * Constructs a new {@code TableColumnDataTypes} instance with an empty mapping. The internal // 构造一个新的TableColumnDataTypes实例，使用空映射初始化
   * structure is initialized as an empty HashMap that will store table names as keys and // 内部结构初始化为空的HashMap，将存储表名作为键
   * column-to-datatype mappings as values. // 列到数据类型的映射作为值
   */
  public TableColumnDataTypes() { // 构造函数，初始化空的列数据类型映射
    this.dataTypesByColumnsByTable = new HashMap<>(); // 创建新的HashMap实例用于存储表到列数据类型的映射
  }

  /**
   * Adds a data type for a specific column in a given table. // 为给定表的特定列添加数据类型
   *
   * <p>If the table doesn't exist in the mapping, a new entry is created automatically. If the // 如果映射中不存在该表，会自动创建新条目。如果
   * column already exists for the specified table, its data type will be updated with the new // 指定表的列已存在，其数据类型将更新为新值
   * value.
   *
   * @param tableName the name of the table // 表名
   * @param columnName the name of the column // 列名
   * @param dataType the data type associated with the column // 与列关联的数据类型
   * @throws NullPointerException if any of the parameters is null // 如果任何参数为null则抛出空指针异常
   */
  public void addColumnDataType(String tableName, String columnName, DataType dataType) { // 添加或更新指定表中指定列的数据类型
    dataTypesByColumnsByTable // 获取或创建指定表的列数据类型映射
        .computeIfAbsent(tableName, key -> new HashMap<>()) // 如果表不存在则创建新的HashMap，否则返回现有映射
        .put(columnName, dataType); // 将列名和数据类型放入内层Map中
  }

  /**
   * Retrieves the data type of specific column in a given table. // 检索给定表中特定列的数据类型
   *
   * <p>This method performs a lookup in the internal mapping to find the data type associated with // 该方法在内部映射中执行查找，以找到与
   * the specified table and column combination. // 指定表和列组合关联的数据类型
   *
   * @param tableName the name of the table // 表名
   * @param columnName the name of the column // 列名
   * @return the {@link DataType} of the column, or {@code null} if either the table or the column // 列的DataType，如果表或列在映射中不存在则返回null
   *     is not found in the mapping
   * @throws NullPointerException if any of the parameters is null // 如果任何参数为null则抛出空指针异常
   */
  public DataType getDataType(String tableName, String columnName) { // 获取指定表中指定列的数据类型
    Map<String, DataType> columnDataTypes = dataTypesByColumnsByTable.get(tableName); // 从外层Map中获取指定表的列数据类型映射
    if (columnDataTypes != null) { // 如果该表的列数据类型映射存在
      return columnDataTypes.get(columnName); // 从内层Map中获取指定列的数据类型
    } // 结束if语句
    return null; // 如果表不存在或列不存在，返回null
  }

  /**
   * Retrieves all column data types for a given table. // 检索给定表的所有列数据类型
   *
   * <p>Returns a map containing all columns and their corresponding data types for the specified // 返回包含指定表所有列及其对应数据类型的映射
   * table. The returned map is a direct reference to the internal map, so modifications to it will // 返回的映射是内部映射的直接引用，因此对其修改将
   * affect the internal state. // 影响内部状态
   *
   * @param tableName the name of the table // 表名
   * @return a {@link Map} of column names to their respective {@link DataType}s, or {@code null} if // 列名到其DataType的映射，如果表中不存在于映射中则返回null
   *     the table does not exist in the mapping
   * @throws NullPointerException if tableName is null // 如果tableName为null则抛出空指针异常
   */
  public Map<String, DataType> getColumnDataTypes(String tableName) { // 获取指定表的所有列数据类型映射
    return dataTypesByColumnsByTable.get(tableName); // 直接返回外层Map中指定表的列数据类型映射
  }
}
