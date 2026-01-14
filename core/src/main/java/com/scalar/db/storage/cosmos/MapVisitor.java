package com.scalar.db.storage.cosmos;

import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.ColumnVisitor;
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
import java.util.Map;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A visitor to make a map to be used to create {@link Record}
 *
 * @author Yuji Ito
 */
@NotThreadSafe
public class MapVisitor implements ColumnVisitor { // 访问者模式实现类，用于将各种类型的Column对象转换为Map<String, Object>格式，以便创建Cosmos DB的Record对象，该类不是线程安全的
  private final Map<String, Object> values = new HashMap<>(); // 存储列名到列值的映射，用于构建Cosmos DB记录的键值对结构

  @SuppressFBWarnings("EI_EXPOSE_REP")
  public Map<String, Object> get() { // 获取构建完成的Map对象，该Map包含所有已访问列的键值对，直接返回内部引用以便外部使用
    return values;
  }

  @Override
  public void visit(BooleanColumn column) { // 访问BooleanColumn类型列，将列名和对应的布尔值（如果非空）存入Map
    values.put(column.getName(), column.hasNullValue() ? null : column.getBooleanValue()); // 获取列名作为键，如果列值为null则存入null，否则存入布尔值
  }

  @Override
  public void visit(IntColumn column) { // 访问IntColumn类型列，将列名和对应的整数值（如果非空）存入Map
    values.put(column.getName(), column.hasNullValue() ? null : column.getIntValue()); // 获取列名作为键，如果列值为null则存入null，否则存入整数值
  }

  @Override
  public void visit(BigIntColumn column) { // 访问BigIntColumn类型列，将列名和对应的长整数值（如果非空）存入Map
    values.put(column.getName(), column.hasNullValue() ? null : column.getBigIntValue()); // 获取列名作为键，如果列值为null则存入null，否则存入长整数值
  }

  @Override
  public void visit(FloatColumn column) { // 访问FloatColumn类型列，将列名和对应的浮点数值（如果非空）存入Map
    values.put(column.getName(), column.hasNullValue() ? null : column.getFloatValue()); // 获取列名作为键，如果列值为null则存入null，否则存入浮点数值
  }

  @Override
  public void visit(DoubleColumn column) { // 访问DoubleColumn类型列，将列名和对应的双精度浮点数值（如果非空）存入Map
    values.put(column.getName(), column.hasNullValue() ? null : column.getDoubleValue()); // 获取列名作为键，如果列值为null则存入null，否则存入双精度浮点数值
  }

  @Override
  public void visit(TextColumn column) { // 访问TextColumn类型列，将列名和对应的文本值（如果非空）存入Map
    values.put(column.getName(), column.hasNullValue() ? null : column.getTextValue()); // 获取列名作为键，如果列值为null则存入null，否则存入文本字符串值
  }

  @Override
  public void visit(BlobColumn column) { // 访问BlobColumn类型列，将列名和对应的二进制数据（如果非空）存入Map
    values.put(column.getName(), column.hasNullValue() ? null : column.getBlobValue()); // 获取列名作为键，如果列值为null则存入null，否则存入二进制字节数组
  }

  @Override
  public void visit(DateColumn column) { // 访问DateColumn类型列，将列名和对应的日期值（如果非空）编码后存入Map
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 获取列名作为键，如果列值为null则存入null，否则使用时间相关编码工具将日期编码为字符串存入
  }

  @Override
  public void visit(TimeColumn column) { // 访问TimeColumn类型列，将列名和对应的时间值（如果非空）编码后存入Map
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 获取列名作为键，如果列值为null则存入null，否则使用时间相关编码工具将时间编码为字符串存入
  }

  @Override
  public void visit(TimestampColumn column) { // 访问TimestampColumn类型列，将列名和对应的时间戳值（如果非空）编码后存入Map
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 获取列名作为键，如果列值为null则存入null，否则使用时间相关编码工具将时间戳编码为字符串存入
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZColumn类型列，将列名和对应的带时区时间戳值（如果非空）编码后存入Map
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 获取列名作为键，如果列值为null则存入null，否则使用时间相关编码工具将带时区时间戳编码为字符串存入
  }
}
