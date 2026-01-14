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
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A visitor class to make a concatenated key string for the partition key. This uses a colon as a
 * key separator, so the text column value should not contain colons.
 *
 * @author Yuji Ito
 */
@NotThreadSafe
public class ConcatenationVisitor implements ColumnVisitor { // 一个访问者类，用于为分区键构建拼接的键字符串，实现了ColumnVisitor接口以支持访问不同类型的列
  private final List<String> columns; // 存储各列的字符串表示，用于最终拼接成完整的分区键

  public ConcatenationVisitor() { // 构造函数，初始化列集合
    columns = new ArrayList<>(); // 创建新的ArrayList实例用于存储列值字符串
  }

  public String build() { // 构建并返回拼接后的分区键字符串
    return String.join(":", columns); // 使用冒号作为分隔符，将所有列值拼接成一个字符串
  }

  /**
   * Sets the specified {@code BooleanColumn} to the key string
   *
   * @param column a {@code BooleanColumn} to be set
   */
  @Override
  public void visit(BooleanColumn column) { // 访问BooleanColumn类型列，将其值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(column.getBooleanValue())); // 将布尔值转换为字符串并添加到集合中
  }

  /**
   * Sets the specified {@code IntColumn} to the key string
   *
   * @param column a {@code IntColumn} to be set
   */
  @Override
  public void visit(IntColumn column) { // 访问IntColumn类型列，将其值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(column.getIntValue())); // 将整数值转换为字符串并添加到集合中
  }

  /**
   * Sets the specified {@code BigIntColumn} to the key string
   *
   * @param column a {@code BigIntColumn} to be set
   */
  @Override
  public void visit(BigIntColumn column) { // 访问BigIntColumn类型列，将其值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(column.getBigIntValue())); // 将长整数值转换为字符串并添加到集合中
  }

  /**
   * Sets the specified {@code FloatColumn} to the key string
   *
   * @param column a {@code FloatColumn} to be set
   */
  @Override
  public void visit(FloatColumn column) { // 访问FloatColumn类型列，将其值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(column.getFloatValue())); // 将浮点数值转换为字符串并添加到集合中
  }

  /**
   * Sets the specified {@code DoubleColumn} to the key string
   *
   * @param column a {@code DoubleColumn} to be set
   */
  @Override
  public void visit(DoubleColumn column) { // 访问DoubleColumn类型列，将其值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(column.getDoubleValue())); // 将双精度浮点数值转换为字符串并添加到集合中
  }

  /**
   * Sets the specified {@code TextColumn} to the key string
   *
   * @param column a {@code TextColumn} to be set
   */
  @Override
  public void visit(TextColumn column) { // 访问TextColumn类型列，将其值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    column.getValue().ifPresent(columns::add); // 如果文本值存在，则直接将其添加到集合中
  }

  /**
   * Sets the specified {@code BlobColumn} to the key string
   *
   * @param column a {@code BlobColumn} to be set
   */
  @Override
  public void visit(BlobColumn column) { // 访问BlobColumn类型列，将其值转换为Base64编码后添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    // Use Base64 encoding
    columns.add( // 将Blob字节数组进行Base64 URL编码（无填充）后添加到集合中
        Base64.getUrlEncoder().withoutPadding().encodeToString(column.getBlobValueAsBytes()));
  }

  @Override
  public void visit(DateColumn column) { // 访问DateColumn类型列，将其编码后的值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用时间相关编码工具对日期列进行编码并转换为字符串
  }

  @Override
  public void visit(TimeColumn column) { // 访问TimeColumn类型列，将其编码后的值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用时间相关编码工具对时间列进行编码并转换为字符串
  }

  @Override
  public void visit(TimestampColumn column) { // 访问TimestampColumn类型列，将其编码后的值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用时间相关编码工具对时间戳列进行编码并转换为字符串
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZColumn类型列，将其编码后的值添加到列集合中
    assert !column.hasNullValue(); // 断言列值不为null，确保数据有效性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用时间相关编码工具对带时区的时间戳列进行编码并转换为字符串
  }
}
