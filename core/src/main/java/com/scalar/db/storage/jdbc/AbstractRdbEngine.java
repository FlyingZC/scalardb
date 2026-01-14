package com.scalar.db.storage.jdbc;

import com.scalar.db.common.CoreError;
import com.scalar.db.io.DataType;
import java.sql.JDBCType;
import javax.annotation.Nullable;

public abstract class AbstractRdbEngine implements RdbEngineStrategy { // 抽象RDB引擎基类，实现了RdbEngineStrategy接口，定义了关系型数据库引擎的核心行为规范，为不同数据库（如MySQL、PostgreSQL等）提供统一的类型映射和操作策略

  @Override
  public final DataType getDataTypeForScalarDb( // 根据JDBC类型信息获取ScalarDB对应的数据类型，final方法确保子类无法重写此核心逻辑
      JDBCType type, // JDBC标准类型枚举，表示数据库列的JDBC类型标识
      String typeName, // 数据库特定的类型名称（如VARCHAR、INTEGER等），用于识别具体的数据库类型
      int columnSize, // 列的大小或长度限制，如VARCHAR的最大长度
      int digits, // 小数位数或精度，适用于DECIMAL等数值类型
      String columnDescription, // 列的描述信息，用于错误消息和调试
      @Nullable DataType overrideDataType) { // 可选的覆盖数据类型，用于强制指定ScalarDB数据类型，如果与推断类型不一致则抛出异常
    DataType dataType = // 声明ScalarDB数据类型变量，用于存储从JDBC类型转换后的结果
        getDataTypeForScalarDbInternal( // 调用内部抽象方法，由子类实现具体的JDBC类型到ScalarDB类型的映射逻辑
            type, typeName, columnSize, digits, columnDescription, overrideDataType); // 传递所有JDBC类型信息和可选的覆盖类型

    if (overrideDataType != null && overrideDataType != dataType) { // 检查是否提供了覆盖类型且与推断类型不一致，确保类型覆盖的正确性
      throw new IllegalArgumentException( // 抛出非法参数异常，因为不支持数据类型覆盖
          CoreError.JDBC_IMPORT_DATA_TYPE_OVERRIDE_NOT_SUPPORTED.buildMessage( // 构建错误消息，说明不支持数据类型覆盖
              typeName, overrideDataType, columnDescription)); // 传递类型名称、覆盖类型和列描述以生成详细的错误信息
    }

    return dataType; // 返回最终确定的ScalarDB数据类型
  }

  abstract DataType getDataTypeForScalarDbInternal( // 抽象方法，要求子类实现具体的JDBC类型到ScalarDB类型的映射逻辑，不同数据库引擎可能有不同的类型映射规则
      JDBCType type, // JDBC标准类型枚举，需要映射到ScalarDB类型
      String typeName, // 数据库特定的类型名称，用于精确识别数据库类型
      int columnSize, // 列的大小或长度限制，影响类型映射决策
      int digits, // 小数位数或精度，用于数值类型的精确映射
      String columnDescription, // 列的描述信息，可用于类型映射决策和错误处理
      @Nullable DataType overrideDataType); // 可选的覆盖数据类型，子类可据此实现额外的类型覆盖逻辑
}
