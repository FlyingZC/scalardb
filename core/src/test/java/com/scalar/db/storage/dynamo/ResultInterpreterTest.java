package com.scalar.db.storage.dynamo;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public class ResultInterpreterTest { // ResultInterpreterTest类：用于测试ResultInterpreter类的功能，验证其能否正确将DynamoDB的AttributeValue对象转换为ScalarDB的Result对象

  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个列名常量，用于模拟分区键
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个列名常量，用于模拟聚类键
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个文本值常量
  private static final String ANY_COLUMN_NAME_1 = "col1"; // 测试用的第一个列名，对应BOOLEAN类型
  private static final String ANY_COLUMN_NAME_2 = "col2"; // 测试用的第二个列名，对应INT类型
  private static final String ANY_COLUMN_NAME_3 = "col3"; // 测试用的第三个列名，对应BIGINT类型
  private static final String ANY_COLUMN_NAME_4 = "col4"; // 测试用的第四个列名，对应FLOAT类型
  private static final String ANY_COLUMN_NAME_5 = "col5"; // 测试用的第五个列名，对应DOUBLE类型
  private static final String ANY_COLUMN_NAME_6 = "col6"; // 测试用的第六个列名，对应TEXT类型
  private static final String ANY_COLUMN_NAME_7 = "col7"; // 测试用的第七个列名，对应BLOB类型
  private static final String ANY_COLUMN_NAME_8 = "col8"; // 测试用的第八个列名，对应DATE类型
  private static final String ANY_COLUMN_NAME_9 = "col9"; // 测试用的第九个列名，对应TIME类型
  private static final String ANY_COLUMN_NAME_10 = "col10"; // 测试用的第十个列名，对应TIMESTAMP类型
  private static final String ANY_COLUMN_NAME_11 = "col11"; // 测试用的第十一个列名，对应TIMESTAMPTZ类型

  private static final TableMetadata TABLE_METADATA = // 静态表元数据常量，定义了测试用表的结构，包含各种数据类型的列定义
      TableMetadata.newBuilder()
          .addColumn(ANY_NAME_1, com.scalar.db.io.DataType.TEXT) // 添加TEXT类型的分区键列
          .addColumn(ANY_NAME_2, com.scalar.db.io.DataType.TEXT) // 添加TEXT类型的聚类键列
          .addColumn(ANY_COLUMN_NAME_1, com.scalar.db.io.DataType.BOOLEAN) // 添加BOOLEAN类型列
          .addColumn(ANY_COLUMN_NAME_2, com.scalar.db.io.DataType.INT) // 添加INT类型列
          .addColumn(ANY_COLUMN_NAME_3, com.scalar.db.io.DataType.BIGINT) // 添加BIGINT类型列
          .addColumn(ANY_COLUMN_NAME_4, com.scalar.db.io.DataType.FLOAT) // 添加FLOAT类型列
          .addColumn(ANY_COLUMN_NAME_5, com.scalar.db.io.DataType.DOUBLE) // 添加DOUBLE类型列
          .addColumn(ANY_COLUMN_NAME_6, com.scalar.db.io.DataType.TEXT) // 添加TEXT类型列
          .addColumn(ANY_COLUMN_NAME_7, com.scalar.db.io.DataType.BLOB) // 添加BLOB类型列
          .addColumn(ANY_COLUMN_NAME_8, DataType.DATE) // 添加DATE类型列
          .addColumn(ANY_COLUMN_NAME_9, DataType.TIME) // 添加TIME类型列
          .addColumn(ANY_COLUMN_NAME_10, DataType.TIMESTAMP) // 添加TIMESTAMP类型列
          .addColumn(ANY_COLUMN_NAME_11, DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型列
          .addPartitionKey(ANY_NAME_1) // 设置第一个列为主键的分区键
          .addClusteringKey(ANY_NAME_2) // 设置第二个列为主键的聚类键
          .build();
  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 测试用的日期常量，使用DateColumn的最大值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 测试用的时间常量，使用TimeColumn的最大值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 测试用的时间戳常量，使用TimestampColumn的最大值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 测试用的带时区时间戳常量，使用TimestampTZColumn的最大值

  @Test
  public void interpret_ShouldReturnWhatsSet() { // 测试方法：验证ResultInterpreter能够正确解析DynamoDB的AttributeValue并返回包含所有设置值的Result对象
    // Arrange
    Map<String, AttributeValue> item = new HashMap<>(); // 创建DynamoDB的item映射，用于存储列名到AttributeValue的映射关系
    item.put(DynamoOperation.PARTITION_KEY, AttributeValue.builder().s(ANY_TEXT_1).build()); // 添加分区键，使用字符串类型的AttributeValue
    item.put(ANY_NAME_1, AttributeValue.builder().s(ANY_TEXT_1).build()); // 添加第一个TEXT类型列，值为ANY_TEXT_1
    item.put(ANY_NAME_2, AttributeValue.builder().s(ANY_TEXT_2).build()); // 添加第二个TEXT类型列，值为ANY_TEXT_2
    item.put(ANY_COLUMN_NAME_1, AttributeValue.builder().bool(true).build()); // 添加BOOLEAN类型列，值为true
    item.put(
        ANY_COLUMN_NAME_2, AttributeValue.builder().n(String.valueOf(Integer.MAX_VALUE)).build()); // 添加INT类型列，值为Integer.MAX_VALUE，以字符串形式存储
    item.put(
        ANY_COLUMN_NAME_3,
        AttributeValue.builder().n(String.valueOf(BigIntColumn.MAX_VALUE)).build()); // 添加BIGINT类型列，值为BigIntColumn.MAX_VALUE，以字符串形式存储
    item.put(
        ANY_COLUMN_NAME_4, AttributeValue.builder().n(String.valueOf(Float.MAX_VALUE)).build()); // 添加FLOAT类型列，值为Float.MAX_VALUE，以字符串形式存储
    item.put(
        ANY_COLUMN_NAME_5, AttributeValue.builder().n(String.valueOf(Double.MAX_VALUE)).build()); // 添加DOUBLE类型列，值为Double.MAX_VALUE，以字符串形式存储
    item.put(ANY_COLUMN_NAME_6, AttributeValue.builder().s("string").build()); // 添加TEXT类型列，值为"string"
    item.put(
        ANY_COLUMN_NAME_7,
        AttributeValue.builder()
            .b(SdkBytes.fromByteArray("bytes".getBytes(StandardCharsets.UTF_8))) // 添加BLOB类型列，值为"bytes"字节数组
            .build());
    item.put(
        ANY_COLUMN_NAME_8,
        AttributeValue.builder()
            .n(
                String.valueOf(
                    TimeRelatedColumnEncodingUtils.encode( // 添加DATE类型列，使用编码工具将日期转换为数值
                        DateColumn.of(ANY_COLUMN_NAME_8, ANY_DATE))))
            .build());
    item.put(
        ANY_COLUMN_NAME_9,
        AttributeValue.builder()
            .n(
                String.valueOf(
                    TimeRelatedColumnEncodingUtils.encode( // 添加TIME类型列，使用编码工具将时间转换为数值
                        TimeColumn.of(ANY_COLUMN_NAME_9, ANY_TIME))))
            .build());
    item.put(
        ANY_COLUMN_NAME_10,
        AttributeValue.builder()
            .n(
                String.valueOf(
                    TimeRelatedColumnEncodingUtils.encode( // 添加TIMESTAMP类型列，使用编码工具将时间戳转换为数值
                        TimestampColumn.of(ANY_COLUMN_NAME_10, ANY_TIMESTAMP))))
            .build());
    item.put(
        ANY_COLUMN_NAME_11,
        AttributeValue.builder()
            .n(
                String.valueOf(
                    TimeRelatedColumnEncodingUtils.encode( // 添加TIMESTAMPTZ类型列，使用编码工具将带时区时间戳转换为数值
                        TimestampTZColumn.of(ANY_COLUMN_NAME_11, ANY_TIMESTAMPTZ))))
            .build());

    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列
    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建ResultInterpreter实例，用于解析DynamoDB的item

    // Act
    Result result = interpreter.interpret(item); // 调用interpret方法将DynamoDB的item转换为ScalarDB的Result对象

    // Assert
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证Result对象包含列ANY_NAME_1
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证列ANY_NAME_1的值不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证列ANY_NAME_1的文本值等于ANY_TEXT_1
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证Result对象包含列ANY_NAME_2
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证列ANY_NAME_2的值不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证列ANY_NAME_2的文本值等于ANY_TEXT_2
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_1
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isFalse(); // 验证列ANY_COLUMN_NAME_1的值不为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isTrue(); // 验证列ANY_COLUMN_NAME_1的布尔值为true
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_2
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isFalse(); // 验证列ANY_COLUMN_NAME_2的值不为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证列ANY_COLUMN_NAME_2的整数值等于Integer.MAX_VALUE
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_3
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isFalse(); // 验证列ANY_COLUMN_NAME_3的值不为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证列ANY_COLUMN_NAME_3的长整数值等于BigIntColumn.MAX_VALUE
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_4
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isFalse(); // 验证列ANY_COLUMN_NAME_4的值不为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证列ANY_COLUMN_NAME_4的浮点数值等于Float.MAX_VALUE
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_5
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isFalse(); // 验证列ANY_COLUMN_NAME_5的值不为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证列ANY_COLUMN_NAME_5的双精度浮点数值等于Double.MAX_VALUE
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_6
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isFalse(); // 验证列ANY_COLUMN_NAME_6的值不为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isEqualTo("string"); // 验证列ANY_COLUMN_NAME_6的文本值等于"string"
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_7
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isFalse(); // 验证列ANY_COLUMN_NAME_7的值不为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)) // 验证列ANY_COLUMN_NAME_7的Blob值等于"bytes"字节数组包装的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8)));
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)) // 验证列ANY_COLUMN_NAME_7的Blob字节数组等于"bytes"字节数组
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8));
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_8
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isFalse(); // 验证列ANY_COLUMN_NAME_8的值不为null
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isEqualTo(ANY_DATE); // 验证列ANY_COLUMN_NAME_8的日期值等于ANY_DATE
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_9
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isFalse(); // 验证列ANY_COLUMN_NAME_9的值不为null
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isEqualTo(ANY_TIME); // 验证列ANY_COLUMN_NAME_9的时间值等于ANY_TIME
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_10
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isFalse(); // 验证列ANY_COLUMN_NAME_10的值不为null
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isEqualTo(ANY_TIMESTAMP); // 验证列ANY_COLUMN_NAME_10的时间戳值等于ANY_TIMESTAMP
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_11
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isFalse(); // 验证列ANY_COLUMN_NAME_11的值不为null
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isEqualTo(ANY_TIMESTAMPTZ); // 验证列ANY_COLUMN_NAME_11的带时区时间戳值等于ANY_TIMESTAMPTZ

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result对象中的所有列映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证columns映射包含键ANY_NAME_1
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证列ANY_NAME_1的值不为null
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证列ANY_NAME_1的文本值等于ANY_TEXT_1
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证columns映射包含键ANY_NAME_2
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证列ANY_NAME_2的值不为null
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证列ANY_NAME_2的文本值等于ANY_TEXT_2
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_1
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_1的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isTrue(); // 验证列ANY_COLUMN_NAME_1的布尔值为true
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_2
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_2的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证列ANY_COLUMN_NAME_2的整数值等于Integer.MAX_VALUE
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_3
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_3的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(BigIntColumn.MAX_VALUE); // 验证列ANY_COLUMN_NAME_3的长整数值等于BigIntColumn.MAX_VALUE
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_4
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_4的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证列ANY_COLUMN_NAME_4的浮点数值等于Float.MAX_VALUE
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_5
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_5的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证列ANY_COLUMN_NAME_5的双精度浮点数值等于Double.MAX_VALUE
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_6
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_6的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isEqualTo("string"); // 验证列ANY_COLUMN_NAME_6的文本值等于"string"
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_7
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_7的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()) // 验证列ANY_COLUMN_NAME_7的Blob字节数组等于"bytes"字节数组
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8));
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()) // 验证列ANY_COLUMN_NAME_7的Blob ByteBuffer等于"bytes"字节数组包装的ByteBuffer
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8)));
    assertThat(columns.containsKey(ANY_COLUMN_NAME_8)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_8
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_8的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isEqualTo(ANY_DATE); // 验证列ANY_COLUMN_NAME_8的日期值等于ANY_DATE
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_9
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_9的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isEqualTo(ANY_TIME); // 验证列ANY_COLUMN_NAME_9的时间值等于ANY_TIME
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_10
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_10的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证列ANY_COLUMN_NAME_10的时间戳值等于ANY_TIMESTAMP
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_11
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isFalse(); // 验证列ANY_COLUMN_NAME_11的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证列ANY_COLUMN_NAME_11的带时区时间戳值等于ANY_TIMESTAMPTZ
  }

  @Test
  public void interpret_ShouldReturnWhatsSetWithNullValues() { // 测试方法：验证ResultInterpreter能够正确解析包含null值的DynamoDB的AttributeValue并返回Result对象
    // Arrange
    Map<String, AttributeValue> item = new HashMap<>(); // 创建DynamoDB的item映射，用于存储列名到AttributeValue的映射关系
    item.put(DynamoOperation.PARTITION_KEY, AttributeValue.builder().s(ANY_TEXT_1).build()); // 添加分区键，使用字符串类型的AttributeValue
    item.put(ANY_NAME_1, AttributeValue.builder().s(ANY_TEXT_1).build()); // 添加第一个TEXT类型列，值为ANY_TEXT_1
    item.put(ANY_NAME_2, AttributeValue.builder().s(ANY_TEXT_2).build()); // 添加第二个TEXT类型列，值为ANY_TEXT_2
    item.put(ANY_COLUMN_NAME_1, AttributeValue.builder().nul(true).build()); // 添加BOOLEAN类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_2, AttributeValue.builder().nul(true).build()); // 添加INT类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_3, AttributeValue.builder().nul(true).build()); // 添加BIGINT类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_4, AttributeValue.builder().nul(true).build()); // 添加FLOAT类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_5, AttributeValue.builder().nul(true).build()); // 添加DOUBLE类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_6, AttributeValue.builder().nul(true).build()); // 添加TEXT类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_7, AttributeValue.builder().nul(true).build()); // 添加BLOB类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_8, AttributeValue.builder().nul(true).build()); // 添加DATE类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_9, AttributeValue.builder().nul(true).build()); // 添加TIME类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_10, AttributeValue.builder().nul(true).build()); // 添加TIMESTAMP类型列，值为null（使用nul方法）
    item.put(ANY_COLUMN_NAME_11, AttributeValue.builder().nul(true).build()); // 添加TIMESTAMPTZ类型列，值为null（使用nul方法）

    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列

    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建ResultInterpreter实例，用于解析DynamoDB的item

    // Act
    Result result = interpreter.interpret(item); // 调用interpret方法将DynamoDB的item转换为ScalarDB的Result对象

    // Assert
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证Result对象包含列ANY_NAME_1
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证列ANY_NAME_1的值不为null（因为设置了实际值）
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证列ANY_NAME_1的文本值等于ANY_TEXT_1
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证Result对象包含列ANY_NAME_2
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证列ANY_NAME_2的值不为null（因为设置了实际值）
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证列ANY_NAME_2的文本值等于ANY_TEXT_2
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_1
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isTrue(); // 验证列ANY_COLUMN_NAME_1的值为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isFalse(); // 验证列ANY_COLUMN_NAME_1的布尔值为false（null值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_2
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isTrue(); // 验证列ANY_COLUMN_NAME_2的值为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(0); // 验证列ANY_COLUMN_NAME_2的整数值为0（null值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_3
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isTrue(); // 验证列ANY_COLUMN_NAME_3的值为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(0L); // 验证列ANY_COLUMN_NAME_3的长整数值为0L（null值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_4
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isTrue(); // 验证列ANY_COLUMN_NAME_4的值为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(0.0F); // 验证列ANY_COLUMN_NAME_4的浮点数值为0.0F（null值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_5
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isTrue(); // 验证列ANY_COLUMN_NAME_5的值为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(0D); // 验证列ANY_COLUMN_NAME_5的双精度浮点数值为0D（null值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_6
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isTrue(); // 验证列ANY_COLUMN_NAME_6的值为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isNull(); // 验证列ANY_COLUMN_NAME_6的文本值为null
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_7
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isTrue(); // 验证列ANY_COLUMN_NAME_7的值为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)).isNull(); // 验证列ANY_COLUMN_NAME_7的Blob值为null
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_8
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isTrue(); // 验证列ANY_COLUMN_NAME_8的值为null
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isNull(); // 验证列ANY_COLUMN_NAME_8的日期值为null
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_9
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isTrue(); // 验证列ANY_COLUMN_NAME_9的值为null
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isNull(); // 验证列ANY_COLUMN_NAME_9的时间值为null
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_10
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isTrue(); // 验证列ANY_COLUMN_NAME_10的值为null
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isNull(); // 验证列ANY_COLUMN_NAME_10的时间戳值为null
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 验证Result对象包含列ANY_COLUMN_NAME_11
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isTrue(); // 验证列ANY_COLUMN_NAME_11的值为null
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isNull(); // 验证列ANY_COLUMN_NAME_11的带时区时间戳值为null

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result对象中的所有列映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证columns映射包含键ANY_NAME_1
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证列ANY_NAME_1的值不为null
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证列ANY_NAME_1的文本值等于ANY_TEXT_1
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证columns映射包含键ANY_NAME_2
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证列ANY_NAME_2的值不为null
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证列ANY_NAME_2的文本值等于ANY_TEXT_2
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_1
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_1的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isFalse(); // 验证列ANY_COLUMN_NAME_1的布尔值为false（null值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_2
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_2的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(0); // 验证列ANY_COLUMN_NAME_2的整数值为0（null值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_3
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_3的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(0L); // 验证列ANY_COLUMN_NAME_3的长整数值为0L（null值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_4
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_4的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(0.0F); // 验证列ANY_COLUMN_NAME_4的浮点数值为0.0F（null值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_5
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_5的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(0D); // 验证列ANY_COLUMN_NAME_5的双精度浮点数值为0D（null值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_6
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_6的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isNull(); // 验证列ANY_COLUMN_NAME_6的文本值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_7
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_7的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()).isNull(); // 验证列ANY_COLUMN_NAME_7的Blob字节数组为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()).isNull(); // 验证列ANY_COLUMN_NAME_7的Blob ByteBuffer为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_8的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isNull(); // 验证列ANY_COLUMN_NAME_8的日期值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_9
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_9的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isNull(); // 验证列ANY_COLUMN_NAME_9的时间值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_10
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_10的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isNull(); // 验证列ANY_COLUMN_NAME_10的时间戳值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 验证columns映射包含键ANY_COLUMN_NAME_11
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isTrue(); // 验证列ANY_COLUMN_NAME_11的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isNull(); // 验证列ANY_COLUMN_NAME_11的带时区时间戳值为null
  }
}