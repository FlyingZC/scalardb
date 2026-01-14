package com.scalar.db.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BigIntValue;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BlobValue;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.BooleanValue;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.DoubleValue;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.FloatValue;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.IntValue;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TextValue;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ResultImplTest { // ResultImpl的单元测试类，用于测试ResultImpl实现类的各种功能，包括值获取、空值处理、键获取等

  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个列名常量，用于分区键
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个列名常量，用于聚类键
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个文本值常量
  private static final String ANY_COLUMN_NAME_1 = "col1"; // 测试用的第一个列名常量，布尔类型
  private static final String ANY_COLUMN_NAME_2 = "col2"; // 测试用的第二个列名常量，整数类型
  private static final String ANY_COLUMN_NAME_3 = "col3"; // 测试用的第三个列名常量，长整数类型
  private static final String ANY_COLUMN_NAME_4 = "col4"; // 测试用的第四个列名常量，浮点类型
  private static final String ANY_COLUMN_NAME_5 = "col5"; // 测试用的第五个列名常量，双精度浮点类型
  private static final String ANY_COLUMN_NAME_6 = "col6"; // 测试用的第六个列名常量，文本类型
  private static final String ANY_COLUMN_NAME_7 = "col7"; // 测试用的第七个列名常量，二进制大对象类型
  private static final String ANY_COLUMN_NAME_8 = "col8"; // 测试用的第八个列名常量，日期类型
  private static final String ANY_COLUMN_NAME_9 = "col9"; // 测试用的第九个列名常量，时间类型
  private static final String ANY_COLUMN_NAME_10 = "col10"; // 测试用的第十个列名常量，时间戳类型
  private static final String ANY_COLUMN_NAME_11 = "col11"; // 测试用的第十一个列名常量，带时区时间戳类型
  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 测试用的日期常量，使用最大日期值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 测试用的时间常量，使用最大时间值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 测试用的时间戳常量，使用最大时间戳值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 测试用的带时区时间戳常量，使用最大值
  private static final TableMetadata TABLE_METADATA = // 构建测试用的表元数据对象，包含所有测试列的定义和键配置
      TableMetadata.newBuilder() // 使用构建器模式创建表元数据
          .addColumn(ANY_NAME_1, DataType.TEXT) // 添加第一个文本类型列作为分区键
          .addColumn(ANY_NAME_2, DataType.TEXT) // 添加第二个文本类型列作为聚类键
          .addColumn(ANY_COLUMN_NAME_1, DataType.BOOLEAN) // 添加布尔类型列
          .addColumn(ANY_COLUMN_NAME_2, DataType.INT) // 添加整数类型列
          .addColumn(ANY_COLUMN_NAME_3, DataType.BIGINT) // 添加长整数类型列
          .addColumn(ANY_COLUMN_NAME_4, DataType.FLOAT) // 添加浮点类型列
          .addColumn(ANY_COLUMN_NAME_5, DataType.DOUBLE) // 添加双精度浮点类型列
          .addColumn(ANY_COLUMN_NAME_6, DataType.TEXT) // 添加文本类型列
          .addColumn(ANY_COLUMN_NAME_7, DataType.BLOB) // 添加二进制大对象类型列
          .addColumn(ANY_COLUMN_NAME_8, DataType.DATE) // 添加日期类型列
          .addColumn(ANY_COLUMN_NAME_9, DataType.TIME) // 添加时间类型列
          .addColumn(ANY_COLUMN_NAME_10, DataType.TIMESTAMP) // 添加时间戳类型列
          .addColumn(ANY_COLUMN_NAME_11, DataType.TIMESTAMPTZ) // 添加带时区时间戳类型列
          .addPartitionKey(ANY_NAME_1) // 将第一个列设置为分区键
          .addClusteringKey(ANY_NAME_2) // 将第二个列设置为聚类键
          .build(); // 构建表元数据对象

  private Map<String, Column<?>> columns; // 存储测试用的列数据映射，键为列名，值为Column对象

  @BeforeEach
  public void setUp() { // 每个测试方法执行前的初始化方法，准备测试数据
    columns = // 使用不可变Map构建器创建列数据映射
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map的构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个文本列及其值
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个文本列及其值
            .put(ANY_COLUMN_NAME_1, BooleanColumn.of(ANY_COLUMN_NAME_1, true)) // 添加布尔类型列，值为true
            .put(ANY_COLUMN_NAME_2, IntColumn.of(ANY_COLUMN_NAME_2, Integer.MAX_VALUE)) // 添加整数类型列，值为最大值
            .put(ANY_COLUMN_NAME_3, BigIntColumn.of(ANY_COLUMN_NAME_3, BigIntColumn.MAX_VALUE)) // 添加长整数类型列，值为最大值
            .put(ANY_COLUMN_NAME_4, FloatColumn.of(ANY_COLUMN_NAME_4, Float.MAX_VALUE)) // 添加浮点类型列，值为最大值
            .put(ANY_COLUMN_NAME_5, DoubleColumn.of(ANY_COLUMN_NAME_5, Double.MAX_VALUE)) // 添加双精度浮点类型列，值为最大值
            .put(ANY_COLUMN_NAME_6, TextColumn.of(ANY_COLUMN_NAME_6, "string")) // 添加文本类型列，值为"string"
            .put( // 添加二进制大对象类型列
                ANY_COLUMN_NAME_7, // 列名
                BlobColumn.of(ANY_COLUMN_NAME_7, "bytes".getBytes(StandardCharsets.UTF_8))) // 列值为"bytes"字符串的字节数组
            .put(ANY_COLUMN_NAME_8, DateColumn.of(ANY_COLUMN_NAME_8, ANY_DATE)) // 添加日期类型列，值为最大日期
            .put(ANY_COLUMN_NAME_9, TimeColumn.of(ANY_COLUMN_NAME_9, ANY_TIME)) // 添加时间类型列，值为最大时间
            .put(ANY_COLUMN_NAME_10, TimestampColumn.of(ANY_COLUMN_NAME_10, ANY_TIMESTAMP)) // 添加时间戳类型列，值为最大时间戳
            .put(ANY_COLUMN_NAME_11, TimestampTZColumn.of(ANY_COLUMN_NAME_11, ANY_TIMESTAMPTZ)) // 添加带时区时间戳类型列，值为最大值
            .build(); // 构建不可变Map
  }

  @Test
  public void getValue_ProperValuesGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证构造函数中传入正确值后，getValue等方法能返回正确的值
    // Arrange
    ResultImpl result = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建ResultImpl实例，传入列数据和表元数据

    // Act Assert
    assertThat(result.getValue(ANY_NAME_1)) // 验证获取第一个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_1, ANY_TEXT_1))); // 期望返回包含对应TextValue的Optional
    assertThat(result.getValue(ANY_NAME_2)) // 验证获取第二个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 期望返回包含对应TextValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_1)) // 验证获取布尔列的值
        .isEqualTo(Optional.of(new BooleanValue(ANY_COLUMN_NAME_1, true))); // 期望返回包含true的BooleanValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_2)) // 验证获取整数列的值
        .isEqualTo(Optional.of(new IntValue(ANY_COLUMN_NAME_2, Integer.MAX_VALUE))); // 期望返回包含最大整数的IntValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_3)) // 验证获取长整数列的值
        .isEqualTo(Optional.of(new BigIntValue(ANY_COLUMN_NAME_3, BigIntValue.MAX_VALUE))); // 期望返回包含最大长整数的BigIntValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_4)) // 验证获取浮点列的值
        .isEqualTo(Optional.of(new FloatValue(ANY_COLUMN_NAME_4, Float.MAX_VALUE))); // 期望返回包含最大浮点数的FloatValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_5)) // 验证获取双精度浮点列的值
        .isEqualTo(Optional.of(new DoubleValue(ANY_COLUMN_NAME_5, Double.MAX_VALUE))); // 期望返回包含最大双精度浮点数的DoubleValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_6)) // 验证获取文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_COLUMN_NAME_6, "string"))); // 期望返回包含"string"的TextValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_7)) // 验证获取二进制大对象列的值
        .isEqualTo( // 期望返回包含字节数组的BlobValue的Optional
            Optional.of( // 创建Optional包装
                new BlobValue(ANY_COLUMN_NAME_7, "bytes".getBytes(StandardCharsets.UTF_8)))); // 创建包含"bytes"字节数组的BlobValue

    assertThat(result.getContainedColumnNames()) // 验证获取包含的所有列名
        .isEqualTo( // 期望返回包含所有列名的HashSet
            new HashSet<>( // 创建新的HashSet
                Arrays.asList( // 将所有列名转换为列表
                    ANY_NAME_1, // 第一个列名
                    ANY_NAME_2, // 第二个列名
                    ANY_COLUMN_NAME_1, // 第三个列名
                    ANY_COLUMN_NAME_2, // 第四个列名
                    ANY_COLUMN_NAME_3, // 第五个列名
                    ANY_COLUMN_NAME_4, // 第六个列名
                    ANY_COLUMN_NAME_5, // 第七个列名
                    ANY_COLUMN_NAME_6, // 第八个列名
                    ANY_COLUMN_NAME_7, // 第九个列名
                    ANY_COLUMN_NAME_8, // 第十个列名
                    ANY_COLUMN_NAME_9, // 第十一个列名
                    ANY_COLUMN_NAME_10, // 第十二个列名
                    ANY_COLUMN_NAME_11))); // 第十三个列名

    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证结果包含第一个列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个列的值不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证获取第一个列的文本值
    assertThat(result.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证获取第一个列的Object形式值

    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证结果包含第二个列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个列的值不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证获取第二个列的文本值
    assertThat(result.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证获取第二个列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证结果包含布尔列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isFalse(); // 验证布尔列的值不为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isEqualTo(true); // 验证获取布尔列的布尔值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_1)).isEqualTo(true); // 验证获取布尔列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证结果包含整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isFalse(); // 验证整数列的值不为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证获取整数列的整数值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证获取整数列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证结果包含长整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isFalse(); // 验证长整数列的值不为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证获取长整数列的长整数值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证获取长整数列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证结果包含浮点列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isFalse(); // 验证浮点列的值不为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证获取浮点列的浮点值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证获取浮点列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证结果包含双精度浮点列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isFalse(); // 验证双精度浮点列的值不为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证获取双精度浮点列的双精度值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证获取双精度浮点列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证结果包含文本列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isFalse(); // 验证文本列的值不为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isEqualTo("string"); // 验证获取文本列的文本值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_6)).isEqualTo("string"); // 验证获取文本列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证结果包含二进制大对象列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isFalse(); // 验证二进制大对象列的值不为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)) // 验证获取二进制大对象列的字节缓冲
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 期望返回"bytes"字节数组的ByteBuffer包装
    assertThat(result.getBlobAsByteBuffer(ANY_COLUMN_NAME_7)) // 验证获取二进制大对象列的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 期望返回"bytes"字节数组的ByteBuffer包装
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)) // 验证获取二进制大对象列的字节数组
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8)); // 期望返回"bytes"字节数组
    assertThat(result.getAsObject(ANY_COLUMN_NAME_7)) // 验证获取二进制大对象列的Object形式值
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 期望返回"bytes"字节数组的ByteBuffer包装

    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证结果包含日期列
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isFalse(); // 验证日期列的值不为null
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isEqualTo(ANY_DATE); // 验证获取日期列的日期值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_8)).isEqualTo(ANY_DATE); // 验证获取日期列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证结果包含时间列
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isFalse(); // 验证时间列的值不为null
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isEqualTo(ANY_TIME); // 验证获取时间列的时间值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_9)).isEqualTo(ANY_TIME); // 验证获取时间列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证结果包含时间戳列
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isFalse(); // 验证时间戳列的值不为null
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isEqualTo(ANY_TIMESTAMP); // 验证获取时间戳列的时间戳值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_10)).isEqualTo(ANY_TIMESTAMP); // 验证获取时间戳列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 验证结果包含带时区时间戳列
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isFalse(); // 验证带时区时间戳列的值不为null
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isEqualTo(ANY_TIMESTAMPTZ); // 验证获取带时区时间戳列的值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_11)).isEqualTo(ANY_TIMESTAMPTZ); // 验证获取带时区时间戳列的Object形式值
  }

  @Test
  public void getValue_ProperNullValuesGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证构造函数中传入空值时，getValue等方法能正确返回空值或默认值
    // Arrange
    ResultImpl result = // 准备测试数据：创建ResultImpl实例，传入包含空值的列数据和表元数据
        new ResultImpl( // 创建ResultImpl对象
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个非空文本列
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个非空文本列
                .put(ANY_COLUMN_NAME_1, BooleanColumn.ofNull(ANY_COLUMN_NAME_1)) // 添加空值的布尔列
                .put(ANY_COLUMN_NAME_2, IntColumn.ofNull(ANY_COLUMN_NAME_2)) // 添加空值的整数列
                .put(ANY_COLUMN_NAME_3, BigIntColumn.ofNull(ANY_COLUMN_NAME_3)) // 添加空值的长整数列
                .put(ANY_COLUMN_NAME_4, FloatColumn.ofNull(ANY_COLUMN_NAME_4)) // 添加空值的浮点列
                .put(ANY_COLUMN_NAME_5, DoubleColumn.ofNull(ANY_COLUMN_NAME_5)) // 添加空值的双精度浮点列
                .put(ANY_COLUMN_NAME_6, TextColumn.ofNull(ANY_COLUMN_NAME_6)) // 添加空值的文本列
                .put(ANY_COLUMN_NAME_7, BlobColumn.ofNull(ANY_COLUMN_NAME_7)) // 添加空值的二进制大对象列
                .build(), // 构建不可变Map
            TABLE_METADATA); // 传入表元数据

    // Act Assert
    assertThat(result.getValue(ANY_NAME_1)) // 验证获取第一个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_1, ANY_TEXT_1))); // 期望返回包含非空TextValue的Optional
    assertThat(result.getValue(ANY_NAME_2)) // 验证获取第二个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 期望返回包含非空TextValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_1)) // 验证获取空值布尔列的值
        .isEqualTo(Optional.of(new BooleanValue(ANY_COLUMN_NAME_1, false))); // 期望返回包含默认值false的BooleanValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_2)) // 验证获取空值整数列的值
        .isEqualTo(Optional.of(new IntValue(ANY_COLUMN_NAME_2, 0))); // 期望返回包含默认值0的IntValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_3)) // 验证获取空值长整数列的值
        .isEqualTo(Optional.of(new BigIntValue(ANY_COLUMN_NAME_3, 0L))); // 期望返回包含默认值0L的BigIntValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_4)) // 验证获取空值浮点列的值
        .isEqualTo(Optional.of(new FloatValue(ANY_COLUMN_NAME_4, 0.0F))); // 期望返回包含默认值0.0F的FloatValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_5)) // 验证获取空值双精度浮点列的值
        .isEqualTo(Optional.of(new DoubleValue(ANY_COLUMN_NAME_5, 0.0D))); // 期望返回包含默认值0.0D的DoubleValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_6)) // 验证获取空值文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_COLUMN_NAME_6, (String) null))); // 期望返回包含null的TextValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_7)) // 验证获取空值二进制大对象列的值
        .isEqualTo(Optional.of(new BlobValue(ANY_COLUMN_NAME_7, (byte[]) null))); // 期望返回包含null字节数组的BlobValue的Optional

    assertThat(result.getContainedColumnNames()) // 验证获取包含的所有列名
        .isEqualTo( // 期望返回包含所有列名的HashSet
            new HashSet<>( // 创建新的HashSet
                Arrays.asList( // 将所有列名转换为列表
                    ANY_NAME_1, // 第一个列名
                    ANY_NAME_2, // 第二个列名
                    ANY_COLUMN_NAME_1, // 第三个列名
                    ANY_COLUMN_NAME_2, // 第四个列名
                    ANY_COLUMN_NAME_3, // 第五个列名
                    ANY_COLUMN_NAME_4, // 第六个列名
                    ANY_COLUMN_NAME_5, // 第七个列名
                    ANY_COLUMN_NAME_6, // 第八个列名
                    ANY_COLUMN_NAME_7))); // 第九个列名

    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证结果包含第一个列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个列的值不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证获取第一个列的文本值
    assertThat(result.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证获取第一个列的Object形式值

    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证结果包含第二个列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个列的值不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证获取第二个列的文本值
    assertThat(result.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证获取第二个列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证结果包含布尔列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isTrue(); // 验证布尔列的值为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isEqualTo(false); // 验证获取布尔列的默认值false
    assertThat(result.getAsObject(ANY_COLUMN_NAME_1)).isNull(); // 验证获取布尔列的Object形式值为null

    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证结果包含整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isTrue(); // 验证整数列的值为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(0); // 验证获取整数列的默认值0
    assertThat(result.getAsObject(ANY_COLUMN_NAME_2)).isNull(); // 验证获取整数列的Object形式值为null

    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证结果包含长整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isTrue(); // 验证长整数列的值为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(0L); // 验证获取长整数列的默认值0L
    assertThat(result.getAsObject(ANY_COLUMN_NAME_3)).isNull(); // 验证获取长整数列的Object形式值为null

    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证结果包含浮点列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isTrue(); // 验证浮点列的值为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(0.0F); // 验证获取浮点列的默认值0.0F
    assertThat(result.getAsObject(ANY_COLUMN_NAME_4)).isNull(); // 验证获取浮点列的Object形式值为null

    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证结果包含双精度浮点列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isTrue(); // 验证双精度浮点列的值为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(0.0D); // 验证获取双精度浮点列的默认值0.0D
    assertThat(result.getAsObject(ANY_COLUMN_NAME_5)).isNull(); // 验证获取双精度浮点列的Object形式值为null

    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证结果包含文本列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isTrue(); // 验证文本列的值为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isNull(); // 验证获取文本列的值为null
    assertThat(result.getAsObject(ANY_COLUMN_NAME_6)).isNull(); // 验证获取文本列的Object形式值为null

    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证结果包含二进制大对象列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isTrue(); // 验证二进制大对象列的值为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的ByteBuffer为null
    assertThat(result.getBlobAsByteBuffer(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的ByteBuffer为null
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的字节数组为null
    assertThat(result.getAsObject(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的Object形式值为null
  }

  @Test
  public void
      getValue_ProperValuesWithNullTextValueAndNullBlobValueGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证构造函数中传入包含null的文本和二进制值时，能正确处理
    // Arrange
    ResultImpl result = // 准备测试数据：创建ResultImpl实例，传入包含null文本和二进制值的列数据
        new ResultImpl( // 创建ResultImpl对象
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个非空文本列
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个非空文本列
                .put(ANY_COLUMN_NAME_1, BooleanColumn.of(ANY_COLUMN_NAME_1, true)) // 添加非空布尔列
                .put(ANY_COLUMN_NAME_2, IntColumn.of(ANY_COLUMN_NAME_2, Integer.MAX_VALUE)) // 添加非空整数列
                .put(ANY_COLUMN_NAME_3, BigIntColumn.of(ANY_COLUMN_NAME_3, BigIntColumn.MAX_VALUE)) // 添加非空长整数列
                .put(ANY_COLUMN_NAME_4, FloatColumn.of(ANY_COLUMN_NAME_4, Float.MAX_VALUE)) // 添加非空浮点列
                .put(ANY_COLUMN_NAME_5, DoubleColumn.of(ANY_COLUMN_NAME_5, Double.MAX_VALUE)) // 添加非空双精度浮点列
                .put(ANY_COLUMN_NAME_6, TextColumn.of(ANY_COLUMN_NAME_6, null)) // 添加值为null的文本列
                .put(ANY_COLUMN_NAME_7, BlobColumn.of(ANY_COLUMN_NAME_7, (byte[]) null)) // 添加值为null字节数组的二进制大对象列
                .build(), // 构建不可变Map
            TABLE_METADATA); // 传入表元数据

    // Act Assert
    assertThat(result.getValue(ANY_NAME_1)) // 验证获取第一个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_1, ANY_TEXT_1))); // 期望返回包含非空TextValue的Optional
    assertThat(result.getValue(ANY_NAME_2)) // 验证获取第二个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 期望返回包含非空TextValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_1)) // 验证获取布尔列的值
        .isEqualTo(Optional.of(new BooleanValue(ANY_COLUMN_NAME_1, true))); // 期望返回包含true的BooleanValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_2)) // 验证获取整数列的值
        .isEqualTo(Optional.of(new IntValue(ANY_COLUMN_NAME_2, Integer.MAX_VALUE))); // 期望返回包含最大整数的IntValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_3)) // 验证获取长整数列的值
        .isEqualTo(Optional.of(new BigIntValue(ANY_COLUMN_NAME_3, BigIntValue.MAX_VALUE))); // 期望返回包含最大长整数的BigIntValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_4)) // 验证获取浮点列的值
        .isEqualTo(Optional.of(new FloatValue(ANY_COLUMN_NAME_4, Float.MAX_VALUE))); // 期望返回包含最大浮点数的FloatValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_5)) // 验证获取双精度浮点列的值
        .isEqualTo(Optional.of(new DoubleValue(ANY_COLUMN_NAME_5, Double.MAX_VALUE))); // 期望返回包含最大双精度浮点数的DoubleValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_6)) // 验证获取null文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_COLUMN_NAME_6, (String) null))); // 期望返回包含null的TextValue的Optional
    assertThat(result.getValue(ANY_COLUMN_NAME_7)) // 验证获取null二进制大对象列的值
        .isEqualTo(Optional.of(new BlobValue(ANY_COLUMN_NAME_7, (byte[]) null))); // 期望返回包含null字节数组的BlobValue的Optional

    assertThat(result.getContainedColumnNames()) // 验证获取包含的所有列名
        .isEqualTo( // 期望返回包含所有列名的HashSet
            new HashSet<>( // 创建新的HashSet
                Arrays.asList( // 将所有列名转换为列表
                    ANY_NAME_1, // 第一个列名
                    ANY_NAME_2, // 第二个列名
                    ANY_COLUMN_NAME_1, // 第三个列名
                    ANY_COLUMN_NAME_2, // 第四个列名
                    ANY_COLUMN_NAME_3, // 第五个列名
                    ANY_COLUMN_NAME_4, // 第六个列名
                    ANY_COLUMN_NAME_5, // 第七个列名
                    ANY_COLUMN_NAME_6, // 第八个列名
                    ANY_COLUMN_NAME_7))); // 第九个列名

    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证结果包含第一个列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个列的值不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证获取第一个列的文本值
    assertThat(result.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证获取第一个列的Object形式值

    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证结果包含第二个列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个列的值不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证获取第二个列的文本值
    assertThat(result.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证获取第二个列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证结果包含布尔列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isFalse(); // 验证布尔列的值不为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isEqualTo(true); // 验证获取布尔列的布尔值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_1)).isEqualTo(true); // 验证获取布尔列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证结果包含整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isFalse(); // 验证整数列的值不为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证获取整数列的整数值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证获取整数列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证结果包含长整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isFalse(); // 验证长整数列的值不为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证获取长整数列的长整数值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证获取长整数列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证结果包含浮点列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isFalse(); // 验证浮点列的值不为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证获取浮点列的浮点值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证获取浮点列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证结果包含双精度浮点列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isFalse(); // 验证双精度浮点列的值不为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证获取双精度浮点列的双精度值
    assertThat(result.getAsObject(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证获取双精度浮点列的Object形式值

    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证结果包含文本列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isTrue(); // 验证文本列的值为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isNull(); // 验证获取文本列的值为null
    assertThat(result.getAsObject(ANY_COLUMN_NAME_6)).isNull(); // 验证获取文本列的Object形式值为null

    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证结果包含二进制大对象列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isTrue(); // 验证二进制大对象列的值为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的ByteBuffer为null
    assertThat(result.getBlobAsByteBuffer(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的ByteBuffer为null
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的字节数组为null
    assertThat(result.getAsObject(ANY_COLUMN_NAME_7)).isNull(); // 验证获取二进制大对象列的Object形式值为null
  }

  @Test
  public void getValues_ProperValuesGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证getColumns方法能正确返回构造函数中设置的值
    // Arrange
    ResultImpl result = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建ResultImpl实例

    // Act
    Map<String, Column<?>> actual = result.getColumns(); // 执行测试：获取列数据映射

    // Assert
    assertThat(actual.get(ANY_NAME_1)).isEqualTo(TextColumn.of(ANY_NAME_1, ANY_TEXT_1)); // 验证第一个文本列的值正确
    assertThat(actual.get(ANY_NAME_2)).isEqualTo(TextColumn.of(ANY_NAME_2, ANY_TEXT_2)); // 验证第二个文本列的值正确
    assertThat(actual.get(ANY_COLUMN_NAME_1)).isEqualTo(BooleanColumn.of(ANY_COLUMN_NAME_1, true)); // 验证布尔列的值正确
    assertThat(actual.get(ANY_COLUMN_NAME_7)) // 验证二进制大对象列的值正确
        .isEqualTo(BlobColumn.of(ANY_COLUMN_NAME_7, "bytes".getBytes(StandardCharsets.UTF_8))); // 期望返回"bytes"字节数组的BlobColumn
  }

  @Test
  public void getValues_NoValuesGivenInConstructor_ShouldReturnEmptyValues() { // 测试方法：验证构造函数中不传值时，getColumns方法返回空映射
    // Arrange
    Map<String, Column<?>> emptyValues = Collections.emptyMap(); // 准备测试数据：创建空的列数据映射
    ResultImpl result = new ResultImpl(emptyValues, TABLE_METADATA); // 创建ResultImpl实例，传入空映射

    // Act
    Map<String, Column<?>> actual = result.getColumns(); // 执行测试：获取列数据映射

    // Assert
    assertThat(actual.isEmpty()).isTrue(); // 验证返回的映射为空
  }

  @Test
  public void getValues_TryToModifyReturned_ShouldThrowException() { // 测试方法：验证尝试修改getColumns返回的映射时会抛出异常
    // Arrange
    ResultImpl result = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建ResultImpl实例
    Map<String, Column<?>> values = result.getColumns(); // 获取列数据映射

    // Act Assert
    assertThatThrownBy(() -> values.put("new", TextColumn.of(ANY_NAME_1, ANY_TEXT_1))) // 验证尝试put操作会抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 期望抛出UnsupportedOperationException
  }

  @Test
  public void getColumns_ProperValuesGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证getColumns方法能正确返回所有列及其值
    // Arrange
    ResultImpl result = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建ResultImpl实例

    // Act
    Map<String, Column<?>> columns = result.getColumns(); // 执行测试：获取列数据映射

    // Assert
    assertThat(columns.size()).isEqualTo(13); // 验证返回的列数量为13
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证第一个文本列没有空值
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证第一个文本列的值正确
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证第二个文本列没有空值
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证第二个文本列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isFalse(); // 验证布尔列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isEqualTo(true); // 验证布尔列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isFalse(); // 验证整数列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证整数列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isFalse(); // 验证长整数列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(BigIntColumn.MAX_VALUE); // 验证长整数列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isFalse(); // 验证浮点列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证浮点列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isFalse(); // 验证双精度浮点列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证双精度浮点列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isFalse(); // 验证文本列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isEqualTo("string"); // 验证文本列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isFalse(); // 验证二进制大对象列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValue()) // 验证二进制大对象列的值正确
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 期望返回"bytes"字节数组的ByteBuffer
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isFalse(); // 验证日期列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isEqualTo(ANY_DATE); // 验证日期列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isFalse(); // 验证时间列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isEqualTo(ANY_TIME); // 验证时间列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isFalse(); // 验证时间戳列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证时间戳列的值正确
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isFalse(); // 验证带时区时间戳列没有空值
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证带时区时间戳列的值正确
  }

  @Test
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试方法：验证两个ResultImpl对象包含相同值时equals方法返回true
    // Arrange
    ResultImpl r1 = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建第一个ResultImpl实例
    ResultImpl r2 = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建第二个ResultImpl实例，使用相同的列数据和表元数据

    // Act Assert
    assertThat(r1.equals(r2)).isTrue(); // 验证两个对象相等
  }

  @Test
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证两个ResultImpl对象包含不同值时equals方法返回false
    // Arrange
    ResultImpl r1 = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建第一个ResultImpl实例
    Map<String, Column<?>> emptyValues = Collections.emptyMap(); // 准备测试数据：创建空的列数据映射
    ResultImpl r2 = new ResultImpl(emptyValues, TABLE_METADATA); // 创建第二个ResultImpl实例，使用空映射

    // Act Assert
    assertThat(r1.equals(r2)).isFalse(); // 验证两个对象不相等
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证构造函数传入null时会抛出NullPointerException
    // Act Assert
    assertThatThrownBy(() -> new ResultImpl(null, null)) // 验证创建ResultImpl实例时传入null会抛出异常
        .isInstanceOf(NullPointerException.class); // 期望抛出NullPointerException
  }

  @Test
  public void getPartitionKey_RequiredValuesGiven_ShouldReturnPartitionKey() { // 测试方法：验证getPartitionKey方法在提供必需值时能正确返回分区键
    // Arrange
    ResultImpl result = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建ResultImpl实例，包含分区键值

    // Act
    Optional<Key> key = result.getPartitionKey(); // 执行测试：获取分区键

    // Assert
    assertThat(key.isPresent()).isTrue(); // 验证分区键存在
    assertThat(key.get().size()).isEqualTo(1); // 验证分区键包含1个列
    assertThat(key.get().getColumns().get(0)).isEqualTo(TextColumn.of(ANY_NAME_1, ANY_TEXT_1)); // 验证分区键的第一个列正确
  }

  @Test
  public void getPartitionKey_NotRequiredValuesGiven_ShouldThrowIllegalStateException() { // 测试方法：验证getPartitionKey方法在缺少必需值时抛出IllegalStateException
    // Arrange
    ResultImpl result = // 准备测试数据：创建ResultImpl实例，不包含分区键值
        new ResultImpl( // 创建ResultImpl对象
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 只添加聚类键列，不添加分区键列
                .build(), // 构建不可变Map
            TABLE_METADATA); // 传入表元数据

    // Act
    Throwable thrown = catchThrowable(result::getPartitionKey); // 执行测试：尝试获取分区键并捕获异常

    // Assert
    assertThat(thrown).isInstanceOf(IllegalStateException.class); // 验证抛出IllegalStateException
  }

  @Test
  public void getClusteringKey_RequiredValuesGiven_ShouldReturnClusteringKey() { // 测试方法：验证getClusteringKey方法在提供必需值时能正确返回聚类键
    // Arrange
    ResultImpl result = new ResultImpl(columns, TABLE_METADATA); // 准备测试数据：创建ResultImpl实例，包含聚类键值

    // Act
    Optional<Key> key = result.getClusteringKey(); // 执行测试：获取聚类键

    // Assert
    assertThat(key.isPresent()).isTrue(); // 验证聚类键存在
    assertThat(key.get().size()).isEqualTo(1); // 验证聚类键包含1个列
    assertThat(key.get().getColumns().get(0)).isEqualTo(TextColumn.of(ANY_NAME_2, ANY_TEXT_2)); // 验证聚类键的第一个列正确
  }

  @Test
  public void getClusteringKey_NotRequiredValuesGiven_ShouldThrowIllegalStateException() { // 测试方法：验证getClusteringKey方法在缺少必需值时抛出IllegalStateException
    // Arrange
    ResultImpl result = // 准备测试数据：创建ResultImpl实例，不包含聚类键值
        new ResultImpl( // 创建ResultImpl对象
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 只添加分区键列，不添加聚类键列
                .build(), // 构建不可变Map
            TABLE_METADATA); // 传入表元数据

    // Act
    Throwable thrown = catchThrowable(result::getClusteringKey); // 执行测试：尝试获取聚类键并捕获异常

    // Assert
    assertThat(thrown).isInstanceOf(IllegalStateException.class); // 验证抛出IllegalStateException
  }
}
