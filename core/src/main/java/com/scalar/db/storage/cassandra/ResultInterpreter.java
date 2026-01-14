package com.scalar.db.storage.cassandra;

import com.datastax.driver.core.Row;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.ResultImpl;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampTZColumn;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标记该类是线程安全的，可在多线程环境下安全使用
public class ResultInterpreter { // Cassandra 结果解释器，负责将 Cassandra 的 Row 对象转换为 ScalarDB 的 Result 对象，处理不同数据类型的映射转换

  private final List<String> projections; // 投影列名列表，用于指定需要从查询结果中提取哪些列，如果为空则表示提取所有列
  private final TableMetadata metadata; // 表元数据，包含表的列定义、数据类型等信息，用于指导类型转换和结果构建

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制 FindBugs 警告：允许直接暴露外部可变引用（此处为 projections 参数）
  public ResultInterpreter(List<String> projections, TableMetadata metadata) { // 构造函数，初始化结果解释器，接收投影列列表和表元数据
    this.projections = Objects.requireNonNull(projections); // 校验投影列列表非空，确保参数有效性
    this.metadata = Objects.requireNonNull(metadata); // 校验表元数据非空，确保参数有效性
  }

  public Result interpret(Row row) { // 解释 Cassandra 的 Row 对象，将其转换为 ScalarDB 的 Result 对象，是结果转换的核心入口方法
    Map<String, Column<?>> ret = new HashMap<>(); // 创建结果映射表，用于存储列名到列对象的映射
    if (projections.isEmpty()) { // 如果投影列为空，表示需要提取所有列
      metadata
          .getColumnNames() // 获取表元数据中的所有列名
          .forEach(name -> ret.put(name, convert(row, name, metadata.getColumnDataType(name)))); // 遍历所有列名，将每列数据从 Cassandra Row 转换为 ScalarDB Column 对象并存入结果映射表
    } else { // 如果投影列不为空，则只提取指定的列
      projections.forEach(
          name -> ret.put(name, convert(row, name, metadata.getColumnDataType(name)))); // 遍历投影列名列表，将每列数据从 Cassandra Row 转换为 ScalarDB Column 对象并存入结果映射表
    }
    return new ResultImpl(ret, metadata); // 使用转换后的列映射表和表元数据创建并返回 ScalarDB 的 ResultImpl 对象
  }

  private Column<?> convert(Row row, String name, DataType type) { // 将 Cassandra Row 中的单个列数据转换为 ScalarDB 的 Column 对象，根据不同的数据类型进行相应的类型转换处理
    switch (type) { // 根据数据类型进行分支处理
      case BOOLEAN: // 布尔类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? BooleanColumn.ofNull(name) // 如果为空，返回空的布尔列对象
            : BooleanColumn.of(name, row.getBool(name)); // 如果不为空，返回包含实际布尔值的列对象
      case INT: // 整数类型处理
        return row.isNull(name) ? IntColumn.ofNull(name) : IntColumn.of(name, row.getInt(name)); // 如果为空返回空整数列，否则返回包含实际整数值的列对象
      case BIGINT: // 长整数类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? BigIntColumn.ofNull(name) // 如果为空，返回空的长整数列对象
            : BigIntColumn.of(name, row.getLong(name)); // 如果不为空，返回包含实际长整数值的列对象
      case FLOAT: // 浮点数类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? FloatColumn.ofNull(name) // 如果为空，返回空的浮点数列对象
            : FloatColumn.of(name, row.getFloat(name)); // 如果不为空，返回包含实际浮点数值的列对象
      case DOUBLE: // 双精度浮点数类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? DoubleColumn.ofNull(name) // 如果为空，返回空的双精度浮点数列对象
            : DoubleColumn.of(name, row.getDouble(name)); // 如果不为空，返回包含实际双精度浮点数值的列对象
      case TEXT: // 文本类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? TextColumn.ofNull(name) // 如果为空，返回空的文本列对象
            : TextColumn.of(name, row.getString(name)); // 如果不为空，返回包含实际文本值的列对象
      case BLOB: // 二进制大对象类型处理
        return row.isNull(name) ? BlobColumn.ofNull(name) : BlobColumn.of(name, row.getBytes(name)); // 如果为空返回空的二进制列，否则返回包含实际二进制数据的列对象
      case DATE: // 日期类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? DateColumn.ofNull(name) // 如果为空，返回空的日期列对象
            : DateColumn.of(name, LocalDate.ofEpochDay(row.getDate(name).getDaysSinceEpoch())); // 如果不为空，将 Cassandra 的日期对象转换为 Java LocalDate 对象并返回包含该值的列对象
      case TIME: // 时间类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? TimeColumn.ofNull(name) // 如果为空，返回空的时间列对象
            : TimeColumn.of(name, LocalTime.ofNanoOfDay(row.getTime(name))); // 如果不为空，将 Cassandra 的时间纳秒值转换为 Java LocalTime 对象并返回包含该值的列对象
      case TIMESTAMP: // 时间戳类型处理（不带时区）
        throw new UnsupportedOperationException( // 抛出不支持操作异常
            CoreError.CASSANDRA_TIMESTAMP_TYPE_NOT_SUPPORTED.buildMessage(name)); // Cassandra 不支持 TIMESTAMP 类型（不带时区），构建错误消息并抛出异常
      case TIMESTAMPTZ: // 带时区的时间戳类型处理
        return row.isNull(name) // 检查该列值是否为空
            ? TimestampTZColumn.ofNull(name) // 如果为空，返回空的带时区时间戳列对象
            : TimestampTZColumn.of(name, row.getTimestamp(name).toInstant()); // 如果不为空，将 Cassandra 的时间戳对象转换为 Java Instant 对象并返回包含该值的列对象
      default: // 默认分支，处理未知类型
        throw new AssertionError(); // 抛出断言错误，表示遇到了未预期的数据类型
    }
  }
}
