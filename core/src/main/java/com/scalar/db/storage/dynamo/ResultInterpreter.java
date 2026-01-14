package com.scalar.db.storage.dynamo;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class ResultInterpreter { // 结果解释器类，负责将DynamoDB的返回结果转换为ScalarDB的Result对象，是数据存储层和API层之间的适配器

  private final List<String> projections; // 投影列表，存储需要从DynamoDB结果中提取的列名，用于控制返回哪些字段
  private final TableMetadata metadata; // 表元数据，包含表的列定义、数据类型等schema信息，用于正确解析返回的数据

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许外部修改传入的可变List对象，因为这是设计意图
  public ResultInterpreter(List<String> projections, TableMetadata metadata) { // 构造函数，初始化结果解释器，接收投影列表和表元数据
    this.projections = Objects.requireNonNull(projections); // 验证投影列表不为null，否则抛出NullPointerException
    this.metadata = Objects.requireNonNull(metadata); // 验证表元数据不为null，否则抛出NullPointerException
  }

  public Result interpret(Map<String, AttributeValue> item) { // 解释方法，将DynamoDB的属性值映射转换为ScalarDB的Result对象
    Map<String, Column<?>> ret = new HashMap<>(); // 创建列名到列对象的映射，用于存储转换后的列数据
    if (projections.isEmpty()) { // 如果投影列表为空，表示需要返回所有列
      metadata.getColumnNames().forEach(name -> add(ret, name, item.get(name))); // 遍历表元数据中的所有列名，将每列数据添加到结果映射中
    } else { // 如果投影列表不为空，表示只需要返回指定的列
      projections.forEach(name -> add(ret, name, item.get(name))); // 遍历投影列表中的列名，将指定列的数据添加到结果映射中
    }
    return new ResultImpl(ret, metadata); // 创建并返回ResultImpl对象，封装转换后的列数据和表元数据
  }

  private void add(Map<String, Column<?>> columns, String name, AttributeValue itemValue) { // 添加列数据到映射中，将DynamoDB的属性值转换为ScalarDB的列对象
    columns.put(name, convert(itemValue, name, metadata.getColumnDataType(name))); // 调用convert方法进行类型转换，并将结果存入列映射中
  }

  private Column<?> convert(@Nullable AttributeValue itemValue, String name, DataType dataType) { // 类型转换方法，根据数据类型将DynamoDB的AttributeValue转换为对应的ScalarDB列对象
    boolean isNull = itemValue == null || (itemValue.nul() != null && itemValue.nul()); // 判断值是否为null，检查AttributeValue对象本身是否为null或其nul()方法返回true
    switch (dataType) { // 根据数据类型进行分发处理
      case BOOLEAN: // 布尔类型处理
        return isNull ? BooleanColumn.ofNull(name) : BooleanColumn.of(name, itemValue.bool()); // 如果为null返回空布尔列，否则从AttributeValue中提取布尔值创建布尔列
      case INT: // 整数类型处理
        return isNull // 判断是否为null
            ? IntColumn.ofNull(name) // 如果为null返回空整数列
            : IntColumn.of(name, Integer.parseInt(itemValue.n())); // 否则将字符串形式的数字解析为整数并创建整数列
      case BIGINT: // 长整数类型处理
        return isNull // 判断是否为null
            ? BigIntColumn.ofNull(name) // 如果为null返回空长整数列
            : BigIntColumn.of(name, Long.parseLong(itemValue.n())); // 否则将字符串形式的数字解析为长整数并创建长整数列
      case FLOAT: // 浮点数类型处理
        return isNull // 判断是否为null
            ? FloatColumn.ofNull(name) // 如果为null返回空浮点数列
            : FloatColumn.of(name, Float.parseFloat(itemValue.n())); // 否则将字符串形式的数字解析为浮点数并创建浮点数列
      case DOUBLE: // 双精度浮点数类型处理
        return isNull // 判断是否为null
            ? DoubleColumn.ofNull(name) // 如果为null返回空双精度浮点数列
            : DoubleColumn.of(name, Double.parseDouble(itemValue.n())); // 否则将字符串形式的数字解析为双精度浮点数并创建双精度浮点数列
      case TEXT: // 文本类型处理
        return isNull ? TextColumn.ofNull(name) : TextColumn.of(name, itemValue.s()); // 如果为null返回空文本列，否则从AttributeValue中提取字符串值创建文本列
      case BLOB: // 二进制大对象类型处理
        return isNull ? BlobColumn.ofNull(name) : BlobColumn.of(name, itemValue.b().asByteArray()); // 如果为null返回空二进制列，否则从AttributeValue中提取字节数组并创建二进制列
      case DATE: // 日期类型处理
        return isNull // 判断是否为null
            ? DateColumn.ofNull(name) // 如果为null返回空日期列
            : DateColumn.of( // 否则创建日期列
                name, TimeRelatedColumnEncodingUtils.decodeDate(Integer.parseInt(itemValue.n()))); // 将编码的整数解码为日期对象
      case TIME: // 时间类型处理
        return isNull // 判断是否为null
            ? TimeColumn.ofNull(name) // 如果为null返回空时间列
            : TimeColumn.of( // 否则创建时间列
                name, TimeRelatedColumnEncodingUtils.decodeTime(Long.parseLong(itemValue.n()))); // 将编码的长整数解码为时间对象
      case TIMESTAMP: // 时间戳类型处理
        return isNull // 判断是否为null
            ? TimestampColumn.ofNull(name) // 如果为null返回空时间戳列
            : TimestampColumn.of( // 否则创建时间戳列
                name,
                TimeRelatedColumnEncodingUtils.decodeTimestamp(Long.parseLong(itemValue.n()))); // 将编码的长整数解码为时间戳对象
      case TIMESTAMPTZ: // 带时区的时间戳类型处理
        return isNull // 判断是否为null
            ? TimestampTZColumn.ofNull(name) // 如果为null返回空带时区时间戳列
            : TimestampTZColumn.of( // 否则创建带时区时间戳列
                name,
                TimeRelatedColumnEncodingUtils.decodeTimestampTZ(Long.parseLong(itemValue.n()))); // 将编码的长整数解码为带时区的时间戳对象
      default: // 默认情况处理
        throw new AssertionError(); // 抛出断言错误，表示遇到了未知的或未实现的数据类型
    }
  }
}