package com.scalar.db.common.checker;

import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.ColumnVisitor;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import javax.annotation.concurrent.NotThreadSafe;

/** A checker for the columns of a table for the storage abstraction. */ // 用于检查存储抽象层中表列的验证器
@NotThreadSafe // 标注该类不是线程安全的，需要在单线程环境下使用
public class ColumnChecker implements ColumnVisitor { // 列检查器类，实现ColumnVisitor接口以访问不同类型的列对象，用于验证列是否符合表元数据的约束条件
  private final TableMetadata tableMetadata; // 表元数据对象，包含表的列定义、数据类型、主键等信息，用于验证列的合法性
  private final boolean requireNotNull; // 是否要求列值不能为空的标志位，true表示列必须有非空值
  private final boolean requireNull; // 是否要求列值必须为空的标志位，true表示列必须为null
  private final boolean requireNotEmpty; // 是否要求列值不能为空的标志位，主要用于TextColumn和BlobColumn类型，true表示字符串或字节数组不能为空
  private final boolean requireNotPrimaryKey; // 是否要求列不能是主键的标志位，true表示该列不能是分区键或聚簇键
  private boolean isValid; // 验证结果标志位，记录当前列是否通过所有检查条件

  public ColumnChecker( // 构造函数，初始化列检查器
      TableMetadata tableMetadata, // 表元数据对象，用于获取表的列定义和约束信息
      boolean requireNotNull, // 是否要求列值不能为空
      boolean requireNull, // 是否要求列值必须为空
      boolean requireNotEmpty, // 是否要求列值不能为空字符串或空字节数组
      boolean requireNotPrimaryKey) { // 是否要求列不能是主键
    this.tableMetadata = tableMetadata; // 保存表元数据对象到成员变量
    this.requireNotNull = requireNotNull; // 保存非空要求标志
    this.requireNull = requireNull; // 保存必须为空要求标志
    this.requireNotEmpty = requireNotEmpty; // 保存非空内容要求标志
    this.requireNotPrimaryKey = requireNotPrimaryKey; // 保存非主键要求标志
  }

  public boolean check(Column<?> column) { // 检查列是否符合所有约束条件的公共方法，返回验证结果
    // Check if the column exists // 检查列是否存在于表元数据中
    if (!tableMetadata.getColumnNames().contains(column.getName())) { // 如果列名不在表的列名集合中
      return false; // 返回false，表示列不存在，验证失败
    }

    if (requireNotPrimaryKey) { // 如果要求列不能是主键
      // Check if the column is primary key or not // 检查列是否是主键
      if (tableMetadata.getPartitionKeyNames().contains(column.getName()) // 如果列名在分区键集合中
          || tableMetadata.getClusteringKeyNames().contains(column.getName())) { // 或列名在聚簇键集合中
        return false; // 返回false，表示列是主键，验证失败
      }
    }

    // Check if the column data type is correct and the column value is null or empty // 检查列数据类型是否正确以及列值是否为空或空内容
    column.accept(this); // 使用访问者模式，根据列的具体类型调用对应的visit方法进行类型和值验证
    return isValid; // 返回验证结果
  }

  @Override
  public void visit(BooleanColumn column) { // 访问BooleanColumn类型列的方法，验证布尔类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.BOOLEAN; // 验证列的数据类型是否为布尔类型
  }

  @Override
  public void visit(IntColumn column) { // 访问IntColumn类型列的方法，验证整数类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.INT; // 验证列的数据类型是否为整数类型
  }

  @Override
  public void visit(BigIntColumn column) { // 访问BigIntColumn类型列的方法，验证长整数类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.BIGINT; // 验证列的数据类型是否为长整数类型
  }

  @Override
  public void visit(FloatColumn column) { // 访问FloatColumn类型列的方法，验证浮点数类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.FLOAT; // 验证列的数据类型是否为浮点数类型
  }

  @Override
  public void visit(DoubleColumn column) { // 访问DoubleColumn类型列的方法，验证双精度浮点数类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.DOUBLE; // 验证列的数据类型是否为双精度浮点数类型
  }

  @Override
  public void visit(TextColumn column) { // 访问TextColumn类型列的方法，验证文本字符串类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNotEmpty) { // 如果要求文本内容不能为空
      String textValue = column.getTextValue(); // 获取文本列的字符串值
      if (textValue != null && textValue.isEmpty()) { // 如果字符串值不为null但为空字符串
        isValid = false; // 设置验证结果为false
        return; // 提前返回，不再继续验证
      }
    }
    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.TEXT; // 验证列的数据类型是否为文本类型
  }

  @Override
  public void visit(BlobColumn column) { // 访问BlobColumn类型列的方法，验证二进制大对象类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNotEmpty) { // 如果要求二进制内容不能为空
      byte[] blobValue = column.getBlobValueAsBytes(); // 获取Blob列的字节数组值
      if (blobValue != null && blobValue.length == 0) { // 如果字节数组不为null但长度为0
        isValid = false; // 设置验证结果为false
        return; // 提前返回，不再继续验证
      }
    }
    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.BLOB; // 验证列的数据类型是否为二进制大对象类型
  }

  @Override
  public void visit(DateColumn column) { // 访问DateColumn类型列的方法，验证日期类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }

    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.DATE; // 验证列的数据类型是否为日期类型
  }

  @Override
  public void visit(TimeColumn column) { // 访问TimeColumn类型列的方法，验证时间类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }

    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.TIME; // 验证列的数据类型是否为时间类型
  }

  @Override
  public void visit(TimestampColumn column) { // 访问TimestampColumn类型列的方法，验证时间戳类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }

    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.TIMESTAMP; // 验证列的数据类型是否为时间戳类型
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZColumn类型列的方法，验证带时区的时间戳类型的列
    if (requireNotNull && column.hasNullValue()) { // 如果要求非空且列值为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }
    if (requireNull && !column.hasNullValue()) { // 如果要求必须为空且列值不为null
      isValid = false; // 设置验证结果为false
      return; // 提前返回，不再继续验证
    }

    isValid = tableMetadata.getColumnDataType(column.getName()) == DataType.TIMESTAMPTZ; // 验证列的数据类型是否为带时区的时间戳类型
  }
}