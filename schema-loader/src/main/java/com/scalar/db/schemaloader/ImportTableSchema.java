package com.scalar.db.schemaloader;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.scalar.db.io.DataType;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import javax.annotation.concurrent.Immutable;

@Immutable
public class ImportTableSchema { // 用于表示从JSON文件导入的表结构定义，包含表的命名空间、名称、事务标识、配置选项和列类型覆盖信息
  private static final String OVERRIDE_COLUMNS_TYPE = "override-columns-type"; // JSON配置中用于指定列类型覆盖的键名常量
  private final String namespace; // 表所在的命名空间，用于逻辑隔离和分组
  private final String tableName; // 表的名称，在命名空间内唯一标识该表
  private final boolean isTransactionTable; // 标识该表是否为事务表，决定是否使用ScalarDB的事务功能
  private final ImmutableMap<String, String> options; // 表的配置选项集合，包含全局和表级别的配置，键值对形式存储
  private final ImmutableMap<String, DataType> overrideColumnsType; // 列类型覆盖映射，用于指定特定列的数据类型，键为列名，值为数据类型

  public ImportTableSchema( // 构造函数，根据表全名、表定义JSON对象和全局选项创建ImportTableSchema实例
      String tableFullName, JsonObject tableDefinition, Map<String, String> options) { // 参数：tableFullName为表的全限定名（namespace.table），tableDefinition为包含表定义的JSON对象，options为全局配置选项
    String[] fullName = tableFullName.split("\\.", -1); // 使用点号分割表全名，-1表示保留空字符串以确保分割结果长度正确
    if (fullName.length != 2) { // 检查分割后的数组长度是否为2，确保表名格式正确
      throw new IllegalArgumentException( // 如果表名格式不正确，抛出非法参数异常
          SchemaLoaderError.PARSE_ERROR_TABLE_NAME_MUST_CONTAIN_NAMESPACE_AND_TABLE.buildMessage( // 构建错误消息，提示表名必须包含命名空间和表名
              tableFullName)); // 将表全名作为错误消息的参数
    }
    namespace = fullName[0]; // 从分割结果的第一部分获取命名空间名称
    tableName = fullName[1]; // 从分割结果的第二部分获取表名称
    if (tableDefinition.keySet().contains(TableSchema.TRANSACTION)) { // 检查表定义JSON中是否包含事务配置键
      isTransactionTable = tableDefinition.get(TableSchema.TRANSACTION).getAsBoolean(); // 如果包含，从JSON中读取事务配置的布尔值
    } else { // 如果不包含事务配置键
      isTransactionTable = true; // 默认设置为事务表，兼容旧版本配置
    }
    this.overrideColumnsType = parseOverrideColumnsType(tableFullName, tableDefinition); // 解析并构建列类型覆盖映射
    this.options = buildOptions(tableDefinition, options); // 合并全局选项和表定义选项，构建最终的选项映射
  }

  private ImmutableMap<String, DataType> parseOverrideColumnsType( // 解析表定义中的列类型覆盖配置，返回列名到数据类型的不可变映射
      String tableFullName, JsonObject tableDefinition) { // 参数：tableFullName用于错误消息，tableDefinition为包含表定义的JSON对象
    if (!tableDefinition.has(OVERRIDE_COLUMNS_TYPE)) { // 检查表定义中是否包含列类型覆盖配置
      return ImmutableMap.of(); // 如果没有包含，返回空的不可变映射
    }
    JsonObject columns = tableDefinition.getAsJsonObject(OVERRIDE_COLUMNS_TYPE); // 获取列类型覆盖配置的JSON对象
    ImmutableMap.Builder<String, DataType> columnsBuilder = ImmutableMap.builder(); // 创建不可变映射的构建器
    for (Entry<String, JsonElement> column : columns.entrySet()) { // 遍历列类型覆盖配置中的每个条目
      String columnName = column.getKey(); // 获取列名
      String columnDataType = column.getValue().getAsString().trim(); // 获取列的数据类型字符串并去除前后空格
      DataType dataType = TableSchema.DATA_MAP_TYPE.get(columnDataType.toUpperCase()); // 根据数据类型字符串（转大写）从预定义映射中获取对应的DataType枚举值
      if (dataType == null) { // 检查是否成功获取到有效的数据类型
        throw new IllegalArgumentException( // 如果数据类型无效，抛出非法参数异常
            SchemaLoaderError.PARSE_ERROR_INVALID_COLUMN_TYPE.buildMessage( // 构建错误消息，提示列类型无效
                tableFullName, columnName, column.getValue().getAsString())); // 将表全名、列名和原始数据类型作为错误消息参数
      }
      columnsBuilder.put(columnName, dataType); // 将列名和对应的数据类型添加到构建器中
    }
    return columnsBuilder.buildKeepingLast(); // 构建不可变映射，当有重复键时保留最后一个值
  }

  // For the SpotBugs warning CT_CONSTRUCTOR_THROW
  @Override
  protected final void finalize() {} // 空的finalize方法，用于消除SpotBugs的CT_CONSTRUCTOR_THROW警告，该类为不可变对象无需finalize逻辑

  private ImmutableMap<String, String> buildOptions( // 构建表的配置选项映射，合并全局选项和表定义中的选项
      JsonObject tableDefinition, Map<String, String> globalOptions) { // 参数：tableDefinition为包含表定义的JSON对象，globalOptions为全局配置选项
    ImmutableMap.Builder<String, String> optionsBuilder = ImmutableMap.builder(); // 创建不可变映射的构建器
    optionsBuilder.putAll(globalOptions); // 首先将所有全局选项添加到构建器中
    Set<String> keysToIgnore = // 定义需要忽略的键集合，这些键不是配置选项而是表结构定义的一部分
        ImmutableSet.of( // 创建不可变集合
            TableSchema.PARTITION_KEY, // 分区键配置键
            TableSchema.CLUSTERING_KEY, // 聚簇键配置键
            TableSchema.TRANSACTION, // 事务配置键
            TableSchema.COLUMNS, // 列定义配置键
            TableSchema.SECONDARY_INDEX, // 二级索引配置键
            OVERRIDE_COLUMNS_TYPE); // 列类型覆盖配置键
    tableDefinition.entrySet().stream() // 获取表定义的所有条目并转换为流
        .filter(entry -> !keysToIgnore.contains(entry.getKey())) // 过滤掉需要忽略的键
        .forEach(entry -> optionsBuilder.put(entry.getKey(), entry.getValue().getAsString())); // 将剩余的条目添加到选项构建器中
    // If an option is defined globally and in the JSON file, the JSON file value is used
    return optionsBuilder.buildKeepingLast(); // 构建不可变映射，当全局选项和表定义选项有冲突时，使用表定义的值
  }

  public String getNamespace() { // 获取表所在的命名空间名称
    return namespace; // 返回命名空间名称
  }

  public String getTable() { // 获取表的名称
    return tableName; // 返回表名称
  }

  public boolean isTransactionTable() { // 判断该表是否为事务表
    return isTransactionTable; // 返回事务标识
  }

  public Map<String, String> getOptions() { // 获取表的配置选项映射
    return options; // 返回不可变的选项映射
  }

  public Map<String, DataType> getOverrideColumnsType() { // 获取列类型覆盖映射
    return overrideColumnsType; // 返回不可变的列类型覆盖映射
  }
}
