package com.scalar.db.storage.objectstorage; // 声明包名，该类属于objectstorage存储模块

import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类，用于处理大整数列
import com.scalar.db.io.BlobColumn; // 导入BlobColumn类，用于处理二进制大对象列
import com.scalar.db.io.BooleanColumn; // 导入BooleanColumn类，用于处理布尔值列
import com.scalar.db.io.ColumnVisitor; // 导入ColumnVisitor接口，定义列访问者的行为规范
import com.scalar.db.io.DateColumn; // 导入DateColumn类，用于处理日期列
import com.scalar.db.io.DoubleColumn; // 导入DoubleColumn类，用于处理双精度浮点数列
import com.scalar.db.io.FloatColumn; // 导入FloatColumn类，用于处理单精度浮点数列
import com.scalar.db.io.IntColumn; // 导入IntColumn类，用于处理整数列
import com.scalar.db.io.TextColumn; // 导入TextColumn类，用于处理文本列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类，用于处理时间列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类，用于处理时间戳列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类，用于处理带时区的时间戳列
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具类，用于时间类型的编码转换
import java.util.ArrayList; // 导入ArrayList类，用于动态数组列表
import java.util.Base64; // 导入Base64类，用于Base64编码解码
import java.util.List; // 导入List接口，定义列表集合
import javax.annotation.concurrent.NotThreadSafe; // 导入注解，标记类为非线程安全

/** A visitor class to make a concatenated key string for the partition key. */ // 一个访问者类，用于为分区键构建连接的键字符串
@NotThreadSafe // 标注该类非线程安全，不能在多线程环境下共享实例
public class ConcatenationVisitor implements ColumnVisitor { // 定义ConcatenationVisitor类，实现ColumnVisitor接口，用于访问不同类型的列并构建连接键
  private final List<String> columns; // 定义成员变量，存储所有列的字符串表示，用于最终构建连接键

  public ConcatenationVisitor() { // 构造函数，初始化ConcatenationVisitor实例
    columns = new ArrayList<>(); // 创建新的ArrayList实例，用于存储列的字符串值
  }

  public String build() { // 构建方法，将所有列的字符串值连接成一个完整的键字符串
    return String.join(String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), columns); // 使用ObjectStorageUtils中定义的连接键分隔符将所有列值连接成字符串并返回
  }

  /**
   * Sets the specified {@code BooleanColumn} to the key string
   *
   * @param column a {@code BooleanColumn} to be set
   */ // 将指定的BooleanColumn设置到键字符串中
  @Override
  public void visit(BooleanColumn column) { // 访问BooleanColumn的方法，处理布尔类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(column.getBooleanValue())); // 将布尔值转换为字符串并添加到columns列表中
  }

  /**
   * Sets the specified {@code IntColumn} to the key string
   *
   * @param column a {@code IntColumn} to be set
   */ // 将指定的IntColumn设置到键字符串中
  @Override
  public void visit(IntColumn column) { // 访问IntColumn的方法，处理整数类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(column.getIntValue())); // 将整数值转换为字符串并添加到columns列表中
  }

  /**
   * Sets the specified {@code BigIntColumn} to the key string
   *
   * @param column a {@code BigIntColumn} to be set
   */ // 将指定的BigIntColumn设置到键字符串中
  @Override
  public void visit(BigIntColumn column) { // 访问BigIntColumn的方法，处理大整数类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(column.getBigIntValue())); // 将大整数值转换为字符串并添加到columns列表中
  }

  /**
   * Sets the specified {@code FloatColumn} to the key string
   *
   * @param column a {@code FloatColumn} to be set
   */ // 将指定的FloatColumn设置到键字符串中
  @Override
  public void visit(FloatColumn column) { // 访问FloatColumn的方法，处理单精度浮点数类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(column.getFloatValue())); // 将单精度浮点数值转换为字符串并添加到columns列表中
  }

  /**
   * Sets the specified {@code DoubleColumn} to the key string
   *
   * @param column a {@code DoubleColumn} to be set
   */ // 将指定的DoubleColumn设置到键字符串中
  @Override
  public void visit(DoubleColumn column) { // 访问DoubleColumn的方法，处理双精度浮点数类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(column.getDoubleValue())); // 将双精度浮点数值转换为字符串并添加到columns列表中
  }

  /**
   * Sets the specified {@code TextColumn} to the key string
   *
   * @param column a {@code TextColumn} to be set
   */ // 将指定的TextColumn设置到键字符串中
  @Override
  public void visit(TextColumn column) { // 访问TextColumn的方法，处理文本类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    column.getValue().ifPresent(columns::add); // 如果文本值存在，则将其直接添加到columns列表中
  }

  /**
   * Sets the specified {@code BlobColumn} to the key string
   *
   * @param column a {@code BlobColumn} to be set
   */ // 将指定的BlobColumn设置到键字符串中
  @Override
  public void visit(BlobColumn column) { // 访问BlobColumn的方法，处理二进制大对象类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    // Use Base64 encoding // 使用Base64编码将二进制数据转换为字符串
    columns.add( // 将编码后的字符串添加到columns列表中
        Base64.getUrlEncoder().withoutPadding().encodeToString(column.getBlobValueAsBytes())); // 使用URL安全的Base64编码器（无填充）将字节数组编码为字符串
  }

  @Override
  public void visit(DateColumn column) { // 访问DateColumn的方法，处理日期类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用TimeRelatedColumnEncodingUtils将日期编码为字符串并添加到columns列表中
  }

  @Override
  public void visit(TimeColumn column) { // 访问TimeColumn的方法，处理时间类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用TimeRelatedColumnEncodingUtils将时间编码为字符串并添加到columns列表中
  }

  @Override
  public void visit(TimestampColumn column) { // 访问TimestampColumn的方法，处理时间戳类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用TimeRelatedColumnEncodingUtils将时间戳编码为字符串并添加到columns列表中
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZColumn的方法，处理带时区的时间戳类型列
    assert !column.hasNullValue(); // 断言该列不为空值，确保数据完整性
    columns.add(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))); // 使用TimeRelatedColumnEncodingUtils将带时区的时间戳编码为字符串并添加到columns列表中
  }
} // 类定义结束
