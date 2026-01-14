package com.scalar.db.storage.jdbc;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Put;
import java.util.Map;

/** A utility class to manipulate the operation attributes for JDBC. */
public final class JdbcOperationAttributes { // JDBC操作属性工具类，用于处理JDBC存储相关的操作属性配置，主要管理虚拟表左外连接场景下的Put和Delete操作的特殊行为控制
  private static final String OPERATION_ATTRIBUTE_PREFIX = "jdbc-"; // 操作属性名称的前缀常量，用于区分JDBC特定的属性

  public static final String
      LEFT_OUTER_VIRTUAL_TABLE_PUT_IF_IS_NULL_ON_RIGHT_COLUMNS_CONVERSION_ENABLED = // 属性名常量：控制是否启用左外连接虚拟表中Put操作的条件转换功能（当右表列为null时）
          OPERATION_ATTRIBUTE_PREFIX
              + "left-outer-virtual-table-put-if-is-null-on-right-columns-conversion-enabled"; // 完整的属性名称，用于识别和启用Put操作的条件转换逻辑

  public static final String LEFT_OUTER_VIRTUAL_TABLE_DELETE_IF_IS_NULL_ON_RIGHT_COLUMNS_ALLOWED = // 属性名常量：控制是否允许左外连接虚拟表中Delete操作在右表列为null时执行
      OPERATION_ATTRIBUTE_PREFIX
              + "left-outer-virtual-table-delete-if-is-null-on-right-columns-allowed"; // 完整的属性名称，用于识别和允许Delete操作在右表列为null时的执行逻辑

  private JdbcOperationAttributes() {} // 私有构造函数，防止实例化，确保这是一个纯工具类

  public static boolean isLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled(Put put) { // 静态方法：检查Put操作是否启用了左外连接虚拟表的条件转换功能
    return put.getAttribute( // 从Put操作中获取指定的属性值
            LEFT_OUTER_VIRTUAL_TABLE_PUT_IF_IS_NULL_ON_RIGHT_COLUMNS_CONVERSION_ENABLED) // 使用预定义的属性名常量查询属性
        .map(Boolean::parseBoolean) // 将获取到的字符串属性值解析为布尔类型
        .orElse(true); // 如果属性不存在，默认返回true，即默认启用该转换功能
  }

  public static void setLeftOuterVirtualTablePutIfIsNullOnRightColumnsConversionEnabled( // 静态方法：设置Put操作是否启用左外连接虚拟表的条件转换功能
      Map<String, String> attributes, boolean enabled) { // 参数：属性映射表和是否启用的布尔值
    attributes.put( // 将属性名和属性值存入属性映射表中
        LEFT_OUTER_VIRTUAL_TABLE_PUT_IF_IS_NULL_ON_RIGHT_COLUMNS_CONVERSION_ENABLED, // 使用预定义的属性名常量作为键
        Boolean.toString(enabled)); // 将布尔值转换为字符串作为值存入
  }

  public static boolean isLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed(Delete delete) { // 静态方法：检查Delete操作是否允许在左外连接虚拟表的右表列为null时执行
    return delete // 从Delete操作中获取指定的属性值
        .getAttribute(LEFT_OUTER_VIRTUAL_TABLE_DELETE_IF_IS_NULL_ON_RIGHT_COLUMNS_ALLOWED) // 使用预定义的属性名常量查询属性
        .map(Boolean::parseBoolean) // 将获取到的字符串属性值解析为布尔类型
        .orElse(false); // 如果属性不存在，默认返回false，即默认不允许在右表列为null时执行Delete操作
  }

  public static void setLeftOuterVirtualTableDeleteIfIsNullOnRightColumnsAllowed( // 静态方法：设置Delete操作是否允许在左外连接虚拟表的右表列为null时执行
      Map<String, String> attributes, boolean allowed) { // 参数：属性映射表和是否允许的布尔值
    attributes.put( // 将属性名和属性值存入属性映射表中
        LEFT_OUTER_VIRTUAL_TABLE_DELETE_IF_IS_NULL_ON_RIGHT_COLUMNS_ALLOWED, // 使用预定义的属性名常量作为键
        Boolean.toString(allowed)); // 将布尔值转换为字符串作为值存入
  }
}
