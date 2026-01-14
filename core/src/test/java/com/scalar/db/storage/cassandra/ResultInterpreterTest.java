package com.scalar.db.storage.cassandra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.datastax.driver.core.Row;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampTZColumn;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class ResultInterpreterTest { // 用于测试Cassandra ResultInterpreter类的单元测试类，验证其将Cassandra Row对象正确转换为ScalarDB Result对象的功能

  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个分区键列名常量
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个聚类键列名常量
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个文本值常量
  private static final String ANY_COLUMN_NAME_1 = "col1"; // 测试用的第一列列名常量（Boolean类型）
  private static final String ANY_COLUMN_NAME_2 = "col2"; // 测试用的第二列列名常量（Int类型）
  private static final String ANY_COLUMN_NAME_3 = "col3"; // 测试用的第三列列名常量（BigInt类型）
  private static final String ANY_COLUMN_NAME_4 = "col4"; // 测试用的第四列列名常量（Float类型）
  private static final String ANY_COLUMN_NAME_5 = "col5"; // 测试用的第五列列名常量（Double类型）
  private static final String ANY_COLUMN_NAME_6 = "col6"; // 测试用的第六列列名常量（Text类型）
  private static final String ANY_COLUMN_NAME_7 = "col7"; // 测试用的第七列列名常量（Blob类型）
  private static final String ANY_COLUMN_NAME_8 = "col8"; // 测试用的第八列列名常量（Date类型）
  private static final String ANY_COLUMN_NAME_9 = "col9"; // 测试用的第九列列名常量（Time类型）
  private static final String ANY_COLUMN_NAME_10 = "col10"; // 测试用的第十列列名常量（TimestampTZ类型）

  private static final TableMetadata TABLE_METADATA = // 构建测试用的表元数据，包含所有支持的数据类型列
      TableMetadata.newBuilder()
          .addColumn(ANY_NAME_1, DataType.TEXT)
          .addColumn(ANY_NAME_2, DataType.TEXT)
          .addColumn(ANY_COLUMN_NAME_1, DataType.BOOLEAN)
          .addColumn(ANY_COLUMN_NAME_2, DataType.INT)
          .addColumn(ANY_COLUMN_NAME_3, DataType.BIGINT)
          .addColumn(ANY_COLUMN_NAME_4, DataType.FLOAT)
          .addColumn(ANY_COLUMN_NAME_5, DataType.DOUBLE)
          .addColumn(ANY_COLUMN_NAME_6, DataType.TEXT)
          .addColumn(ANY_COLUMN_NAME_7, DataType.BLOB)
          .addColumn(ANY_COLUMN_NAME_8, DataType.DATE)
          .addColumn(ANY_COLUMN_NAME_9, DataType.TIME)
          .addColumn(ANY_COLUMN_NAME_10, DataType.TIMESTAMPTZ)
          .addPartitionKey(ANY_NAME_1)
          .addClusteringKey(ANY_NAME_2)
          .build();

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 测试用的日期值常量
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 测试用的时间值常量
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 测试用的带时区时间戳值常量

  @Mock private Row row; // 使用Mockito模拟的Cassandra Row对象，用于测试ResultInterpreter的解析逻辑

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的模拟对象
  }

  @Test
  public void interpret_ShouldReturnWhatsSet() { // 测试ResultInterpreter.interpret方法，验证其能正确解析并返回所有已设置的非空值
    // Arrange
    when(row.getString(ANY_NAME_1)).thenReturn(ANY_TEXT_1); // 模拟Row对象返回第一个文本列的值
    when(row.getString(ANY_NAME_2)).thenReturn(ANY_TEXT_2); // 模拟Row对象返回第二个文本列的值
    when(row.getBool(ANY_COLUMN_NAME_1)).thenReturn(true); // 模拟Row对象返回Boolean列的值
    when(row.getInt(ANY_COLUMN_NAME_2)).thenReturn(Integer.MAX_VALUE); // 模拟Row对象返回Int列的最大值
    when(row.getLong(ANY_COLUMN_NAME_3)).thenReturn(BigIntColumn.MAX_VALUE); // 模拟Row对象返回BigInt列的最大值
    when(row.getFloat(ANY_COLUMN_NAME_4)).thenReturn(Float.MAX_VALUE); // 模拟Row对象返回Float列的最大值
    when(row.getDouble(ANY_COLUMN_NAME_5)).thenReturn(Double.MAX_VALUE); // 模拟Row对象返回Double列的最大值
    when(row.getString(ANY_COLUMN_NAME_6)).thenReturn("string"); // 模拟Row对象返回Text列的字符串值
    byte[] bytesValue = "bytes".getBytes(StandardCharsets.UTF_8); // 创建测试用的字节数组
    when(row.getBytes(ANY_COLUMN_NAME_7)) // 模拟Row对象返回Blob列的字节缓冲区值
        .thenReturn((ByteBuffer) ByteBuffer.allocate(bytesValue.length).put(bytesValue).flip());
    when(row.getDate(ANY_COLUMN_NAME_8)) // 模拟Row对象返回Date列的值，将LocalDate转换为Cassandra的LocalDate
        .thenReturn(
            com.datastax.driver.core.LocalDate.fromDaysSinceEpoch((int) ANY_DATE.toEpochDay()));
    when(row.getTime(ANY_COLUMN_NAME_9)).thenReturn(ANY_TIME.toNanoOfDay()); // 模拟Row对象返回Time列的纳秒值
    when(row.getTimestamp(ANY_COLUMN_NAME_10)).thenReturn(java.util.Date.from(ANY_TIMESTAMPTZ)); // 模拟Row对象返回TimestampTZ列的Date值

    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列

    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建ResultInterpreter实例，用于解析Cassandra Row

    // Act
    Result result = interpreter.interpret(row); // 调用interpret方法将Cassandra Row转换为ScalarDB Result

    // Assert
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证Result包含第一列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一列的值不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一列的文本值正确
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证Result包含第二列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二列的值不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二列的文本值正确
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证Result包含Boolean列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isFalse(); // 验证Boolean列的值不为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isTrue(); // 验证Boolean列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证Result包含Int列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isFalse(); // 验证Int列的值不为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证Int列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证Result包含BigInt列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isFalse(); // 验证BigInt列的值不为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证BigInt列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证Result包含Float列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isFalse(); // 验证Float列的值不为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证Float列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证Result包含Double列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isFalse(); // 验证Double列的值不为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证Double列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证Result包含Text列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isFalse(); // 验证Text列的值不为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isEqualTo("string"); // 验证Text列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证Result包含Blob列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isFalse(); // 验证Blob列的值不为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)) // 验证Blob列的ByteBuffer值正确
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8)));
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)) // 验证Blob列的字节数组值正确
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8));
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证Result包含Date列
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isFalse(); // 验证Date列的值不为null
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isEqualTo(ANY_DATE); // 验证Date列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证Result包含Time列
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isFalse(); // 验证Time列的值不为null
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isEqualTo(ANY_TIME); // 验证Time列的值正确
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证Result包含TimestampTZ列
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isFalse(); // 验证TimestampTZ列的值不为null
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_10)).isEqualTo(ANY_TIMESTAMPTZ); // 验证TimestampTZ列的值正确

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result中的所有列
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证列集合包含第一列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证第一列的值不为null
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证第一列的文本值正确
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证列集合包含第二列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证第二列的值不为null
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证第二列的文本值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证列集合包含Boolean列
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isFalse(); // 验证Boolean列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isTrue(); // 验证Boolean列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证列集合包含Int列
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isFalse(); // 验证Int列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证Int列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证列集合包含BigInt列
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isFalse(); // 验证BigInt列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(BigIntColumn.MAX_VALUE); // 验证BigInt列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证列集合包含Float列
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isFalse(); // 验证Float列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证Float列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证列集合包含Double列
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isFalse(); // 验证Double列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证Double列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证列集合包含Text列
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isFalse(); // 验证Text列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isEqualTo("string"); // 验证Text列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证列集合包含Blob列
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isFalse(); // 验证Blob列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()) // 验证Blob列的字节数组值正确
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8));
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()) // 验证Blob列的ByteBuffer值正确
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8)));
    assertThat(columns.containsKey(ANY_COLUMN_NAME_8)).isTrue(); // 验证列集合包含Date列
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isFalse(); // 验证Date列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isEqualTo(ANY_DATE); // 验证Date列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证列集合包含Time列
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isFalse(); // 验证Time列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isEqualTo(ANY_TIME); // 验证Time列的值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证列集合包含TimestampTZ列
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isFalse(); // 验证TimestampTZ列的值不为null
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证TimestampTZ列的值正确
  }

  @Test
  public void interpret_ShouldReturnWhatsSetWithNullValues() { // 测试ResultInterpreter.interpret方法，验证其能正确处理并返回null值
    // Arrange
    when(row.getString(ANY_NAME_1)).thenReturn(ANY_TEXT_1); // 模拟Row对象返回第一个文本列的值
    when(row.getString(ANY_NAME_2)).thenReturn(ANY_TEXT_2); // 模拟Row对象返回第二个文本列的值
    when(row.isNull(ANY_COLUMN_NAME_1)).thenReturn(true); // 模拟Row对象返回Boolean列为null
    when(row.getBool(ANY_COLUMN_NAME_1)).thenReturn(false); // 模拟Row对象返回Boolean列的默认值（null时返回false）
    when(row.isNull(ANY_COLUMN_NAME_2)).thenReturn(true); // 模拟Row对象返回Int列为null
    when(row.getInt(ANY_COLUMN_NAME_2)).thenReturn(0); // 模拟Row对象返回Int列的默认值（null时返回0）
    when(row.isNull(ANY_COLUMN_NAME_3)).thenReturn(true); // 模拟Row对象返回BigInt列为null
    when(row.getLong(ANY_COLUMN_NAME_3)).thenReturn(0L); // 模拟Row对象返回BigInt列的默认值（null时返回0L）
    when(row.isNull(ANY_COLUMN_NAME_4)).thenReturn(true); // 模拟Row对象返回Float列为null
    when(row.getFloat(ANY_COLUMN_NAME_4)).thenReturn(0.0F); // 模拟Row对象返回Float列的默认值（null时返回0.0F）
    when(row.isNull(ANY_COLUMN_NAME_5)).thenReturn(true); // 模拟Row对象返回Double列为null
    when(row.getDouble(ANY_COLUMN_NAME_5)).thenReturn(0.0D); // 模拟Row对象返回Double列的默认值（null时返回0.0D）
    when(row.isNull(ANY_COLUMN_NAME_6)).thenReturn(true); // 模拟Row对象返回Text列为null
    when(row.getString(ANY_COLUMN_NAME_6)).thenReturn(null); // 模拟Row对象返回Text列的null值
    when(row.isNull(ANY_COLUMN_NAME_7)).thenReturn(true); // 模拟Row对象返回Blob列为null
    when(row.getBytes(ANY_COLUMN_NAME_7)).thenReturn(null); // 模拟Row对象返回Blob列的null值
    when(row.isNull(ANY_COLUMN_NAME_8)).thenReturn(true); // 模拟Row对象返回Date列为null
    when(row.getDate(ANY_COLUMN_NAME_8)).thenReturn(null); // 模拟Row对象返回Date列的null值
    when(row.isNull(ANY_COLUMN_NAME_9)).thenReturn(true); // 模拟Row对象返回Time列为null
    when(row.getTime(ANY_COLUMN_NAME_9)).thenReturn(0L); // 模拟Row对象返回Time列的默认值（null时返回0L）
    when(row.isNull(ANY_COLUMN_NAME_10)).thenReturn(true); // 模拟Row对象返回TimestampTZ列为null
    when(row.getTimestamp(ANY_COLUMN_NAME_10)).thenReturn(null); // 模拟Row对象返回TimestampTZ列的null值
    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列

    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建ResultInterpreter实例，用于解析Cassandra Row

    // Act
    Result result = interpreter.interpret(row); // 调用interpret方法将Cassandra Row转换为ScalarDB Result

    // Assert
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证Result包含第一列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一列的值不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一列的文本值正确
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证Result包含第二列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二列的值不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二列的文本值正确
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证Result包含Boolean列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isTrue(); // 验证Boolean列的值为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isFalse(); // 验证Boolean列返回默认值false
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证Result包含Int列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isTrue(); // 验证Int列的值为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(0); // 验证Int列返回默认值0
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证Result包含BigInt列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isTrue(); // 验证BigInt列的值为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(0L); // 验证BigInt列返回默认值0L
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证Result包含Float列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isTrue(); // 验证Float列的值为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(0.0F); // 验证Float列返回默认值0.0F
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证Result包含Double列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isTrue(); // 验证Double列的值为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(0.0D); // 验证Double列返回默认值0.0D
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证Result包含Text列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isTrue(); // 验证Text列的值为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isNull(); // 验证Text列返回null
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证Result包含Blob列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isTrue(); // 验证Blob列的值为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)).isNull(); // 验证Blob列返回null
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证Result包含Date列
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isTrue(); // 验证Date列的值为null
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isNull(); // 验证Date列返回null
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证Result包含Time列
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isTrue(); // 验证Time列的值为null
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isNull(); // 验证Time列返回null
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证Result包含TimestampTZ列
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isTrue(); // 验证TimestampTZ列的值为null
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_10)).isNull(); // 验证TimestampTZ列返回null

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result中的所有列
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证列集合包含第一列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证第一列的值不为null
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证第一列的文本值正确
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证列集合包含第二列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证第二列的值不为null
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证第二列的文本值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证列集合包含Boolean列
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isTrue(); // 验证Boolean列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isFalse(); // 验证Boolean列返回默认值false
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证列集合包含Int列
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isTrue(); // 验证Int列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(0); // 验证Int列返回默认值0
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证列集合包含BigInt列
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isTrue(); // 验证BigInt列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(0L); // 验证BigInt列返回默认值0L
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证列集合包含Float列
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isTrue(); // 验证Float列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(0.0F); // 验证Float列返回默认值0.0F
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证列集合包含Double列
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isTrue(); // 验证Double列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(0.0D); // 验证Double列返回默认值0.0D
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证列集合包含Text列
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isTrue(); // 验证Text列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isNull(); // 验证Text列返回null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证列集合包含Blob列
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isTrue(); // 验证Blob列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()).isNull(); // 验证Blob列的字节数组返回null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()).isNull(); // 验证Blob列的ByteBuffer返回null
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isTrue(); // 验证Date列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isNull(); // 验证Date列返回null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证列集合包含Time列
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isTrue(); // 验证Time列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isNull(); // 验证Time列返回null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证列集合包含TimestampTZ列
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isTrue(); // 验证TimestampTZ列的值为null
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampTZValue()).isNull(); // 验证TimestampTZ列返回null
  }

  @Test
  public void interpret_TimestampType_ShouldThrowUnsupportedOperationException() { // 测试ResultInterpreter.interpret方法，验证其遇到不支持的TIMESTAMP类型时抛出UnsupportedOperationException
    // Arrange
    TableMetadata tableMetadata = // 构建包含不支持的TIMESTAMP类型的表元数据
        TableMetadata.newBuilder()
            .addColumn(ANY_NAME_1, DataType.TEXT)
            .addColumn(ANY_NAME_2, DataType.TEXT)
            .addColumn(ANY_COLUMN_NAME_1, DataType.TIMESTAMP) // 添加不支持的TIMESTAMP类型列
            .addPartitionKey(ANY_NAME_1)
            .addClusteringKey(ANY_NAME_2)
            .build();

    when(row.getString(ANY_NAME_1)).thenReturn(ANY_TEXT_1); // 模拟Row对象返回第一个文本列的值
    when(row.getString(ANY_NAME_2)).thenReturn(ANY_TEXT_2); // 模拟Row对象返回第二个文本列的值
    when(row.getTimestamp(ANY_COLUMN_NAME_1)).thenReturn(Date.from(TimestampTZColumn.MAX_VALUE)); // 模拟Row对象返回TIMESTAMP列的值

    ResultInterpreter interpreter = new ResultInterpreter(Collections.emptyList(), tableMetadata); // 创建ResultInterpreter实例，用于解析Cassandra Row

    // Act
    assertThatThrownBy(() -> interpreter.interpret(row)) // 验证调用interpret方法时抛出UnsupportedOperationException
        .isInstanceOf(UnsupportedOperationException.class);
  }
}