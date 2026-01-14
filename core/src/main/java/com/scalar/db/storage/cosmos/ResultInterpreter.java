package com.scalar.db.storage.cosmos;

import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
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
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标记该类为线程安全的，意味着可以在多线程环境下安全使用
public class ResultInterpreter { // 结果解释器类，负责将Cosmos DB返回的Record对象转换为ScalarDB标准的Result对象

  private final List<String> projections; // 投影列列表，指定需要返回的列名，如果为空则返回所有列
  private final TableMetadata metadata; // 表元数据，包含表的列定义、数据类型等信息，用于类型转换

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许直接暴露外部传入的可变对象引用
  public ResultInterpreter(List<String> projections, TableMetadata metadata) { // 构造函数，初始化结果解释器
    this.projections = Objects.requireNonNull(projections); // 设置投影列列表，使用Objects.requireNonNull确保非空
    this.metadata = Objects.requireNonNull(metadata); // 设置表元数据，使用Objects.requireNonNull确保非空
  }

  public Result interpret(Record record) { // 解释方法，将Cosmos DB的Record对象转换为ScalarDB的Result对象
    Map<String, Column<?>> ret = new HashMap<>(); // 创建列名到列对象的映射，用于存储转换后的列数据

    if (projections.isEmpty()) { // 如果投影列为空，表示需要返回所有列
      metadata.getColumnNames().forEach(name -> add(ret, name, record, metadata)); // 遍历表元数据中的所有列名，逐个添加到结果中
    } else { // 如果投影列不为空，只返回指定的列
      projections.forEach(name -> add(ret, name, record, metadata)); // 遍历投影列列表，逐个添加到结果中
    }

    return new ResultImpl(ret, metadata); // 使用转换后的列映射和表元数据创建ResultImpl对象并返回
  }

  private void add( // 私有辅助方法，将指定列的数据从Record中提取并转换后添加到结果映射中
      Map<String, Column<?>> columns, String name, Record record, TableMetadata metadata) { // 参数：结果映射、列名、Record对象、表元数据
    Object value; // 声明变量用于存储从Record中提取的原始值
    if (record.getPartitionKey().containsKey(name)) { // 首先检查该列是否在分区键中
      value = record.getPartitionKey().get(name); // 如果是分区键，从分区键映射中获取值
    } else if (record.getClusteringKey().containsKey(name)) { // 如果不是分区键，检查是否在聚类键中
      value = record.getClusteringKey().get(name); // 如果是聚类键，从聚类键映射中获取值
    } else { // 如果既不是分区键也不是聚类键
      value = record.getValues().get(name); // 则从普通值映射中获取该列的值
    }

    columns.put(name, convert(value, name, metadata.getColumnDataType(name))); // 将原始值转换为ScalarDB的Column对象并存入结果映射
  }

  private Column<?> convert(@Nullable Object recordValue, String name, DataType dataType) { // 私有转换方法，将Cosmos DB的原始值转换为ScalarDB的Column对象
    switch (dataType) { // 根据数据类型进行不同的转换处理
      case BOOLEAN: // 处理布尔类型
        return recordValue == null // 如果值为null
            ? BooleanColumn.ofNull(name) // 返回表示null的BooleanColumn
            : BooleanColumn.of(name, (boolean) recordValue); // 否则返回包含布尔值的BooleanColumn
      case INT: // 处理整数类型
        return recordValue == null // 如果值为null
            ? IntColumn.ofNull(name) // 返回表示null的IntColumn
            : IntColumn.of(name, ((Number) recordValue).intValue()); // 否则将Number转换为int并返回IntColumn
      case BIGINT: // 处理长整数类型
        return recordValue == null // 如果值为null
            ? BigIntColumn.ofNull(name) // 返回表示null的BigIntColumn
            : BigIntColumn.of(name, ((Number) recordValue).longValue()); // 否则将Number转换为long并返回BigIntColumn
      case FLOAT: // 处理浮点数类型
        return recordValue == null // 如果值为null
            ? FloatColumn.ofNull(name) // 返回表示null的FloatColumn
            : FloatColumn.of(name, ((Number) recordValue).floatValue()); // 否则将Number转换为float并返回FloatColumn
      case DOUBLE: // 处理双精度浮点数类型
        return recordValue == null // 如果值为null
            ? DoubleColumn.ofNull(name) // 返回表示null的DoubleColumn
            : DoubleColumn.of(name, ((Number) recordValue).doubleValue()); // 否则将Number转换为double并返回DoubleColumn
      case TEXT: // 处理文本类型
        return recordValue == null // 如果值为null
            ? TextColumn.ofNull(name) // 返回表示null的TextColumn
            : TextColumn.of(name, (String) recordValue); // 否则直接转换为TextColumn
      case BLOB: // 处理二进制大对象类型
        return recordValue == null // 如果值为null
            ? BlobColumn.ofNull(name) // 返回表示null的BlobColumn
            : BlobColumn.of(name, Base64.getDecoder().decode((String) recordValue)); // 否则将Base64编码的字符串解码为字节数组并返回BlobColumn
      case DATE: // 处理日期类型
        return recordValue == null // 如果值为null
            ? DateColumn.ofNull(name) // 返回表示null的DateColumn
            : DateColumn.of( // 否则将整数编码的日期值解码
                name, TimeRelatedColumnEncodingUtils.decodeDate(((Number) recordValue).intValue())); // 使用时间相关列编码工具解码日期值
      case TIME: // 处理时间类型
        return recordValue == null // 如果值为null
            ? TimeColumn.ofNull(name) // 返回表示null的TimeColumn
            : TimeColumn.of( // 否则将长整数编码的时间值解码
                name,
                TimeRelatedColumnEncodingUtils.decodeTime(((Number) recordValue).longValue())); // 使用时间相关列编码工具解码时间值
      case TIMESTAMP: // 处理时间戳类型
        return recordValue == null // 如果值为null
            ? TimestampColumn.ofNull(name) // 返回表示null的TimestampColumn
            : TimestampColumn.of( // 否则将长整数编码的时间戳值解码
                name,
                TimeRelatedColumnEncodingUtils.decodeTimestamp(((Number) recordValue).longValue())); // 使用时间相关列编码工具解码时间戳值
      case TIMESTAMPTZ: // 处理带时区的时间戳类型
        return recordValue == null // 如果值为null
            ? TimestampTZColumn.ofNull(name) // 返回表示null的TimestampTZColumn
            : TimestampTZColumn.of( // 否则将长整数编码的带时区时间戳值解码
                name,
                TimeRelatedColumnEncodingUtils.decodeTimestampTZ( // 使用时间相关列编码工具解码带时区的时间戳值
                    ((Number) recordValue).longValue()));
      default: // 如果遇到未知的数据类型
        throw new AssertionError(); // 抛出断言错误，表示不应该到达这里
    }
  }
}
