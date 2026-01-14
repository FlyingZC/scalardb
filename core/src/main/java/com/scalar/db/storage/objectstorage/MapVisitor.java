package com.scalar.db.storage.objectstorage;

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

@NotThreadSafe
public class MapVisitor implements ColumnVisitor { // MapVisitor是一个访问者模式的实现类，用于将ScalarDB的各种列类型转换为Map<String, Object>格式，主要用于ObjectStorage存储引擎中，将数据库记录转换为键值对映射，以便于存储和检索操作
  private final Map<String, Object> values = new HashMap<>(); // 存储列名到列值的映射，使用HashMap实现，键为列名，值为列的实际值或null（当列值为NULL时），在ScalarDB的ObjectStorage中用于表示一条记录的所有字段

  @SuppressFBWarnings("EI_EXPOSE_REP")
  public Map<String, Object> get() { // 获取当前访问者收集到的所有列值映射，返回内部Map的引用，FindBugs警告EI_EXPOSE_REP表示直接暴露内部可变对象，此处使用@SuppressFBWarnings抑制该警告，调用者可以修改返回的Map
    return values; // 返回存储列名到列值映射的Map对象，调用者可以通过这个Map获取所有访问过的列的值
  }

  @Override
  public void visit(BooleanColumn column) { // 访问Boolean类型列的回调方法，将布尔列的值添加到values映射中，如果列值为NULL则存储null，否则存储实际的布尔值
    values.put(column.getName(), column.hasNullValue() ? null : column.getBooleanValue()); // 将列名作为键，列值（或null）作为值存入values映射，使用三元运算符判断是否为NULL值
  }

  @Override
  public void visit(IntColumn column) { // 访问Int类型列的回调方法，将整数列的值添加到values映射中，支持NULL值处理
    values.put(column.getName(), column.hasNullValue() ? null : column.getIntValue()); // 将列名作为键，列值（或null）作为值存入values映射，获取列的实际整数值
  }

  @Override
  public void visit(BigIntColumn column) { // 访问BigInt类型列的回调方法，将长整型列的值添加到values映射中，支持NULL值处理
    values.put(column.getName(), column.hasNullValue() ? null : column.getBigIntValue()); // 将列名作为键，列值（或null）作为值存入values映射，获取列的实际长整数值
  }

  @Override
  public void visit(FloatColumn column) { // 访问Float类型列的回调方法，将浮点列的值添加到values映射中，支持NULL值处理
    values.put(column.getName(), column.hasNullValue() ? null : column.getFloatValue()); // 将列名作为键，列值（或null）作为值存入values映射，获取列的实际浮点数值
  }

  @Override
  public void visit(DoubleColumn column) { // 访问Double类型列的回调方法，将双精度浮点列的值添加到values映射中，支持NULL值处理
    values.put(column.getName(), column.hasNullValue() ? null : column.getDoubleValue()); // 将列名作为键，列值（或null）作为值存入values映射，获取列的实际双精度浮点数值
  }

  @Override
  public void visit(TextColumn column) { // 访问Text类型列的回调方法，将文本列的值添加到values映射中，支持NULL值处理
    values.put(column.getName(), column.hasNullValue() ? null : column.getTextValue()); // 将列名作为键，列值（或null）作为值存入values映射，获取列的实际文本字符串值
  }

  @Override
  public void visit(BlobColumn column) { // 访问Blob类型列的回调方法，将二进制大对象列的值添加到values映射中，支持NULL值处理
    values.put(column.getName(), column.hasNullValue() ? null : column.getBlobValue()); // 将列名作为键，列值（或null）作为值存入values映射，获取列的实际二进制数据字节数组
  }

  @Override
  public void visit(DateColumn column) { // 访问Date类型列的回调方法，将日期列的值添加到values映射中，日期值需要通过TimeRelatedColumnEncodingUtils进行编码处理
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 将列名作为键，经过编码的日期值（或null）作为值存入values映射，使用工具类对日期进行编码以便于存储
  }

  @Override
  public void visit(TimeColumn column) { // 访问Time类型列的回调方法，将时间列的值添加到values映射中，时间值需要通过TimeRelatedColumnEncodingUtils进行编码处理
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 将列名作为键，经过编码的时间值（或null）作为值存入values映射，使用工具类对时间进行编码以便于存储
  }

  @Override
  public void visit(TimestampColumn column) { // 访问Timestamp类型列的回调方法，将时间戳列的值添加到values映射中，时间戳值需要通过TimeRelatedColumnEncodingUtils进行编码处理
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 将列名作为键，经过编码的时间戳值（或null）作为值存入values映射，使用工具类对时间戳进行编码以便于存储
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZ类型列的回调方法，将带时区的时间戳列的值添加到values映射中，带时区的时间戳值需要通过TimeRelatedColumnEncodingUtils进行编码处理
    values.put(
        column.getName(),
        column.hasNullValue() ? null : TimeRelatedColumnEncodingUtils.encode(column)); // 将列名作为键，经过编码的带时区时间戳值（或null）作为值存入values映射，使用工具类对带时区时间戳进行编码以便于存储
  }
}
