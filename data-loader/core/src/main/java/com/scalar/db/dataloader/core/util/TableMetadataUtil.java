package com.scalar.db.dataloader.core.util;

import com.scalar.db.dataloader.core.Constants;
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTable;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Utility class for handling ScalarDB table metadata operations. */ // 工具类，用于处理 ScalarDB 表元数据操作，提供生成表查找键的静态方法
@SuppressWarnings("SameNameButDifferent")
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class TableMetadataUtil { // 表元数据工具类，提供静态方法用于生成表的唯一查找键，在 data-loader 模块中用于标识和定位表

  /**
   * Generates a unique lookup key for a table within a namespace.
   *
   * @param namespace The namespace of the table.
   * @param tableName The name of the table.
   * @return A formatted string representing the table lookup key.
   */
  public static String getTableLookupKey(String namespace, String tableName) { // 根据命名空间和表名生成唯一的表查找键，用于在数据导入过程中唯一标识一个表
    return String.format(Constants.TABLE_LOOKUP_KEY_FORMAT, namespace, tableName); // 使用常量定义的格式字符串，将命名空间和表名格式化为查找键，通常格式为 "namespace:tableName"
  }

  /**
   * Generates a unique lookup key for a table using control file table data.
   *
   * @param controlFileTable The control file table object containing namespace and table name.
   * @return A formatted string representing the table lookup key.
   */
  public static String getTableLookupKey(ControlFileTable controlFileTable) { // 重载方法，从控制文件表对象中提取命名空间和表名，生成唯一的表查找键，用于处理控制文件中定义的表
    return String.format( // 使用常量定义的格式字符串，将控制文件表对象中的命名空间和表名格式化为查找键
        Constants.TABLE_LOOKUP_KEY_FORMAT,
        controlFileTable.getNamespace(), // 从控制文件表对象中获取命名空间
        controlFileTable.getTable()); // 从控制文件表对象中获取表名
  }
}
