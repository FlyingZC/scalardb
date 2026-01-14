package com.scalar.db.schemaloader.alteration; // 表元数据变更处理器的包声明，属于schema-loader模块的alteration子包

import com.scalar.db.api.TableMetadata; // 导入TableMetadata接口，用于表示表的元数据结构
import com.scalar.db.io.DataType; // 导入DataType枚举，用于定义列的数据类型
import com.scalar.db.schemaloader.SchemaLoaderError; // 导入SchemaLoaderError，用于定义schema加载过程中的错误信息
import java.util.HashMap; // 导入HashMap，用于存储键值对映射
import java.util.HashSet; // 导入HashSet，用于存储不重复的集合
import java.util.LinkedHashSet; // 导入LinkedHashSet，用于保持插入顺序的不重复集合

public class TableMetadataAlterationProcessor { // 表元数据变更处理器类，负责计算和处理表结构的变更操作

  /**
   * Compute the alteration between old and new table metadata // 计算新旧表元数据之间的变更差异
   *
   * @param namespace the namespace name of the table // 表的命名空间名称
   * @param table the table name // 表名
   * @param oldMetadata the current table metadata // 当前的表元数据
   * @param newMetadata the new table metadata // 新的表元数据
   * @return the table alteration // 返回表变更对象，包含所有变更信息
   */
  public TableMetadataAlteration computeAlteration( // 计算表元数据变更的公开方法，返回包含变更详情的TableMetadataAlteration对象
      String namespace, String table, TableMetadata oldMetadata, TableMetadata newMetadata) { // 方法参数：命名空间、表名、旧元数据、新元数据
    checkUnsupportedAlteration(namespace, table, oldMetadata, newMetadata); // 首先检查是否存在不支持的变更操作，如修改分区键等

    LinkedHashSet<String> addedColumnNames = new LinkedHashSet<>(newMetadata.getColumnNames()); // 创建新增列名的集合，初始化为新元数据中的所有列名，使用LinkedHashSet保持顺序
    addedColumnNames.removeAll(oldMetadata.getColumnNames()); // 从新增列名集合中移除旧元数据中已存在的列名，得到真正新增的列名

    HashMap<String, DataType> addedColumnDataTypes = new HashMap<>(); // 创建新增列数据类型的映射，用于存储新增列名及其对应的数据类型
    for (String addedColumn : addedColumnNames) { // 遍历所有新增的列名
      addedColumnDataTypes.put(addedColumn, newMetadata.getColumnDataType(addedColumn)); // 将新增列名及其数据类型存入映射中
    } // 遍历结束，已完成新增列数据类型的收集

    HashSet<String> addedSecondaryIndexNames = new HashSet<>(newMetadata.getSecondaryIndexNames()); // 创建新增二级索引名称的集合，初始化为新元数据中的所有二级索引名
    addedSecondaryIndexNames.removeAll(oldMetadata.getSecondaryIndexNames()); // 从新增二级索引名称集合中移除旧元数据中已存在的索引名，得到真正新增的二级索引

    HashSet<String> deletedSecondaryIndexNames = // 创建删除的二级索引名称集合
        new HashSet<>(oldMetadata.getSecondaryIndexNames()); // 初始化为旧元数据中的所有二级索引名
    deletedSecondaryIndexNames.removeAll(newMetadata.getSecondaryIndexNames()); // 从集合中移除新元数据中仍存在的索引名，得到被删除的二级索引

    return new TableMetadataAlteration( // 返回表变更对象，封装所有变更信息
        addedColumnNames, // 新增的列名集合
        addedColumnDataTypes, // 新增列的数据类型映射
        addedSecondaryIndexNames, // 新增的二级索引名称集合
        deletedSecondaryIndexNames); // 删除的二级索引名称集合
  } // computeAlteration方法结束

  private void checkUnsupportedAlteration( // 检查不支持的表结构变更操作的私有方法，如果发现不支持的变更会抛出异常
      String namespace, String table, TableMetadata oldMetadata, TableMetadata newMetadata) { // 方法参数：命名空间、表名、旧元数据、新元数据
    if (!newMetadata.getPartitionKeyNames().equals(oldMetadata.getPartitionKeyNames())) { // 检查分区键是否发生变更
      throw new UnsupportedOperationException( // 如果分区键发生变化，抛出不支持操作异常
          SchemaLoaderError.ALTERING_PARTITION_KEYS_NOT_SUPPORTED.buildMessage(namespace, table)); // 使用SchemaLoaderError构建错误消息，指出不支持修改分区键
    } // 分区键检查结束
    if (!newMetadata.getClusteringKeyNames().equals(oldMetadata.getClusteringKeyNames())) { // 检查聚类键是否发生变更
      throw new UnsupportedOperationException( // 如果聚类键发生变化，抛出不支持操作异常
          SchemaLoaderError.ALTERING_CLUSTERING_KEYS_NOT_SUPPORTED.buildMessage(namespace, table)); // 使用SchemaLoaderError构建错误消息，指出不支持修改聚类键
    } // 聚类键检查结束
    if (!newMetadata.getClusteringOrders().equals(oldMetadata.getClusteringOrders())) { // 检查聚类顺序是否发生变更
      throw new UnsupportedOperationException( // 如果聚类顺序发生变化，抛出不支持操作异常
          SchemaLoaderError.ALTERING_CLUSTERING_ORDER_NOT_SUPPORTED.buildMessage(namespace, table)); // 使用SchemaLoaderError构建错误消息，指出不支持修改聚类顺序
    } // 聚类顺序检查结束
    for (String oldColumn : oldMetadata.getColumnNames()) { // 遍历旧元数据中的所有列名
      if (!newMetadata.getColumnNames().contains(oldColumn)) { // 检查新元数据中是否不包含该列
        throw new UnsupportedOperationException( // 如果列被删除，抛出不支持操作异常
            SchemaLoaderError.DELETING_COLUMN_NOT_SUPPORTED.buildMessage( // 使用SchemaLoaderError构建错误消息
                oldColumn, namespace, table)); // 指出不支持删除列，并传递列名、命名空间和表名
      } // 列删除检查结束
    } // 列删除检查循环结束
    for (String column : oldMetadata.getColumnNames()) { // 遍历旧元数据中的所有列名，用于检查数据类型变更
      if (!oldMetadata.getColumnDataType(column).equals(newMetadata.getColumnDataType(column))) { // 比较旧元数据和新元数据中同一列的数据类型是否相同
        throw new UnsupportedOperationException( // 如果数据类型发生变化，抛出不支持操作异常
            SchemaLoaderError.ALTERING_COLUMN_DATA_TYPE_NOT_SUPPORTED.buildMessage( // 使用SchemaLoaderError构建错误消息
                column, namespace, table)); // 指出不支持修改列数据类型，并传递列名、命名空间和表名
      } // 数据类型变更检查结束
    } // 数据类型变更检查循环结束
  } // checkUnsupportedAlteration方法结束
} // TableMetadataAlterationProcessor类结束