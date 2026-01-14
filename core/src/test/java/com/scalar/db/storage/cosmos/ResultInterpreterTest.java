package com.scalar.db.storage.cosmos; // 包声明，定义该测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言方法，用于测试验证

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于构建不可变的数据映射
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示查询结果
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口，描述表结构信息
import com.scalar.db.io.BigIntColumn; // 导入BigInt列类型，用于处理大整数数据
import com.scalar.db.io.Column; // 导入Column接口，表示数据库列的通用抽象
import com.scalar.db.io.DataType; // 导入DataType枚举，定义支持的数据类型
import com.scalar.db.io.DateColumn; // 导入Date列类型，用于处理日期数据
import com.scalar.db.io.TimeColumn; // 导入Time列类型，用于处理时间数据
import com.scalar.db.io.TimestampColumn; // 导入Timestamp列类型，用于处理时间戳数据
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZ列类型，用于处理带时区的时间戳数据
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具类，用于时间类型的编码和解码
import java.nio.ByteBuffer; // 导入字节缓冲区类，用于处理二进制数据
import java.nio.charset.StandardCharsets; // 导入标准字符集，用于字符串与字节之间的转换
import java.time.Instant; // 导入Instant类，表示时间线上的瞬时点
import java.time.LocalDate; // 导入LocalDate类，表示不带时区的日期
import java.time.LocalDateTime; // 导入LocalDateTime类，表示不带时区的日期时间
import java.time.LocalTime; // 导入LocalTime类，表示不带时区的时间
import java.util.Base64; // 导入Base64工具类，用于Base64编码和解码
import java.util.Collections; // 导入集合工具类，提供不可修改的集合视图
import java.util.HashMap; // 导入HashMap类，提供哈希表数据结构
import java.util.List; // 导入List接口，表示有序集合
import java.util.Map; // 导入Map接口，表示键值对映射
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法

public class ResultInterpreterTest { // 测试类声明，用于测试ResultInterpreter类的功能，验证Cosmos存储的查询结果解析逻辑

  private static final String ANY_NAME_1 = "name1"; // 定义第一个名称常量，用作分区键
  private static final String ANY_NAME_2 = "name2"; // 定义第二个名称常量，用作聚类键
  private static final String ANY_TEXT_1 = "text1"; // 定义第一个文本值常量，用于测试数据
  private static final String ANY_TEXT_2 = "text2"; // 定义第二个文本值常量，用于测试数据
  private static final String ANY_COLUMN_NAME_1 = "col1"; // 定义第一列名称常量，对应BOOLEAN类型
  private static final String ANY_COLUMN_NAME_2 = "col2"; // 定义第二列名称常量，对应INT类型
  private static final String ANY_COLUMN_NAME_3 = "col3"; // 定义第三列名称常量，对应BIGINT类型
  private static final String ANY_COLUMN_NAME_4 = "col4"; // 定义第四列名称常量，对应FLOAT类型
  private static final String ANY_COLUMN_NAME_5 = "col5"; // 定义第五列名称常量，对应DOUBLE类型
  private static final String ANY_COLUMN_NAME_6 = "col6"; // 定义第六列名称常量，对应TEXT类型
  private static final String ANY_COLUMN_NAME_7 = "col7"; // 定义第七列名称常量，对应BLOB类型
  private static final String ANY_COLUMN_NAME_8 = "col8"; // 定义第八列名称常量，对应DATE类型
  private static final String ANY_COLUMN_NAME_9 = "col9"; // 定义第九列名称常量，对应TIME类型
  private static final String ANY_COLUMN_NAME_10 = "col10"; // 定义第十列名称常量，对应TIMESTAMP类型
  private static final String ANY_COLUMN_NAME_11 = "col11"; // 定义第十一列名称常量，对应TIMESTAMPTZ类型
  private static final String ANY_ID_1 = "id"; // 定义记录ID常量，用于标识Cosmos记录

  private static final TableMetadata TABLE_METADATA = // 定义表元数据常量，描述测试表的结构，包含所有列的类型和键信息
      TableMetadata.newBuilder() // 使用构建器模式创建表元数据
          .addColumn(ANY_NAME_1, com.scalar.db.io.DataType.TEXT) // 添加第一个TEXT类型列作为分区键
          .addColumn(ANY_NAME_2, com.scalar.db.io.DataType.TEXT) // 添加第二个TEXT类型列作为聚类键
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
          .addPartitionKey(ANY_NAME_1) // 设置第一个TEXT列为主分区键
          .addClusteringKey(ANY_NAME_2) // 设置第二个TEXT列为聚类键
          .build(); // 构建表元数据对象

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义日期测试常量，使用DateColumn的最大值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义时间测试常量，使用TimeColumn的最大值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义时间戳测试常量，使用TimestampColumn的最大值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义带时区时间戳测试常量，使用TimestampTZColumn的最大值

  @Test
  public void interpret_ShouldReturnWhatsSet() { // 测试方法：验证ResultInterpreter能够正确解析并返回所有设置的字段值
    // Arrange
    Map<String, Object> recordValues = // 构建记录值映射，包含所有数据类型的测试值
        ImmutableMap.<String, Object>builder() // 使用不可变Map构建器
            .put(ANY_COLUMN_NAME_1, true) // 添加BOOLEAN类型的最大值
            .put(ANY_COLUMN_NAME_2, Integer.MAX_VALUE) // 添加INT类型的最大值
            .put(ANY_COLUMN_NAME_3, BigIntColumn.MAX_VALUE) // 添加BIGINT类型的最大值
            .put(ANY_COLUMN_NAME_4, Float.MAX_VALUE) // 添加FLOAT类型的最大值
            .put(ANY_COLUMN_NAME_5, Double.MAX_VALUE) // 添加DOUBLE类型的最大值
            .put(ANY_COLUMN_NAME_6, "string") // 添加TEXT类型的字符串值
            .put( // 添加BLOB类型，先将字节数组Base64编码
                ANY_COLUMN_NAME_7,
                Base64.getEncoder().encodeToString("bytes".getBytes(StandardCharsets.UTF_8)))
            .put( // 添加DATE类型，使用编码工具将日期列编码为字符串
                ANY_COLUMN_NAME_8,
                TimeRelatedColumnEncodingUtils.encode(DateColumn.of(ANY_COLUMN_NAME_8, ANY_DATE)))
            .put( // 添加TIME类型，使用编码工具将时间列编码为字符串
                ANY_COLUMN_NAME_9,
                TimeRelatedColumnEncodingUtils.encode(TimeColumn.of(ANY_COLUMN_NAME_9, ANY_TIME)))
            .put( // 添加TIMESTAMP类型，使用编码工具将时间戳列编码为字符串
                ANY_COLUMN_NAME_10,
                TimeRelatedColumnEncodingUtils.encode(
                    TimestampColumn.of(ANY_COLUMN_NAME_10, ANY_TIMESTAMP)))
            .put( // 添加TIMESTAMPTZ类型，使用编码工具将带时区时间戳列编码为字符串
                ANY_COLUMN_NAME_11,
                TimeRelatedColumnEncodingUtils.encode(
                    TimestampTZColumn.of(ANY_COLUMN_NAME_11, ANY_TIMESTAMPTZ)))
            .build(); // 构建不可变Map
    Record record = // 创建Cosmos记录对象，包含ID、分区键、聚类键和列值
        new Record(
            ANY_ID_1, // 记录ID
            ANY_TEXT_1, // 分区键值
            ImmutableMap.of(ANY_NAME_1, ANY_TEXT_1), // 分区键映射
            ImmutableMap.of(ANY_NAME_2, ANY_TEXT_2), // 聚类键映射
            recordValues); // 列值映射
    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列
    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建ResultInterpreter实例，用于解析Cosmos记录

    // Act
    Result result = interpreter.interpret(record); // 调用interpret方法将Cosmos记录转换为ScalarDB的Result对象

    // Assert
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证Result包含第一个名称列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个名称列不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值正确
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证Result包含第二个名称列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个名称列不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值正确
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证Result包含第一列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isFalse(); // 验证第一列不为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isTrue(); // 验证第一列的布尔值正确
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证Result包含第二列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isFalse(); // 验证第二列不为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证第二列的整数值正确
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证Result包含第三列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isFalse(); // 验证第三列不为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证第三列的大整数值正确
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证Result包含第四列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isFalse(); // 验证第四列不为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证第四列的浮点数值正确
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证Result包含第五列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isFalse(); // 验证第五列不为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证第五列的双精度浮点数值正确
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证Result包含第六列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isFalse(); // 验证第六列不为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isEqualTo("string"); // 验证第六列的文本值正确
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证Result包含第七列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isFalse(); // 验证第七列不为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)) // 验证第七列的二进制大对象值正确（返回ByteBuffer）
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8)));
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)) // 验证第七列的二进制大对象值正确（返回字节数组）
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8));
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证Result包含第八列
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isFalse(); // 验证第八列不为null
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isEqualTo(ANY_DATE); // 验证第八列的日期值正确
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证Result包含第九列
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isFalse(); // 验证第九列不为null
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isEqualTo(ANY_TIME); // 验证第九列的时间值正确
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证Result包含第十列
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isFalse(); // 验证第十列不为null
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isEqualTo(ANY_TIMESTAMP); // 验证第十列的时间戳值正确
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 验证Result包含第十一列
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isFalse(); // 验证第十一列不为null
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isEqualTo(ANY_TIMESTAMPTZ); // 验证第十一列的带时区时间戳值正确

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result中的所有列映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证列映射包含第一个名称列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证第一个名称列不为null
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值正确
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证列映射包含第二个名称列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证第二个名称列不为null
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证列映射包含第一列
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isFalse(); // 验证第一列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isTrue(); // 验证第一列的布尔值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证列映射包含第二列
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isFalse(); // 验证第二列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证第二列的整数值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证列映射包含第三列
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isFalse(); // 验证第三列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(BigIntColumn.MAX_VALUE); // 验证第三列的大整数值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证列映射包含第四列
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isFalse(); // 验证第四列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证第四列的浮点数值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证列映射包含第五列
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isFalse(); // 验证第五列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证第五列的双精度浮点数值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证列映射包含第六列
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isFalse(); // 验证第六列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isEqualTo("string"); // 验证第六列的文本值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证列映射包含第七列
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isFalse(); // 验证第七列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()) // 验证第七列的二进制大对象值正确（返回字节数组）
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8));
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()) // 验证第七列的二进制大对象值正确（返回ByteBuffer）
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8)));
    assertThat(columns.containsKey(ANY_COLUMN_NAME_8)).isTrue(); // 验证列映射包含第八列
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isFalse(); // 验证第八列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isEqualTo(ANY_DATE); // 验证第八列的日期值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证列映射包含第九列
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isFalse(); // 验证第九列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isEqualTo(ANY_TIME); // 验证第九列的时间值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证列映射包含第十列
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isFalse(); // 验证第十列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证第十列的时间戳值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 验证列映射包含第十一列
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isFalse(); // 验证第十一列不为null
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证第十一列的带时区时间戳值正确
  }

  @Test
  public void interpret_ShouldReturnWhatsSetWithNullValues() { // 测试方法：验证ResultInterpreter能够正确处理null值，并为各类型返回适当的默认值或null
    // Arrange
    Map<String, Object> recordValues = new HashMap<>(); // 创建可变的HashMap用于存储记录值
    recordValues.put(ANY_COLUMN_NAME_1, null); // 设置第一列为null
    recordValues.put(ANY_COLUMN_NAME_2, null); // 设置第二列为null
    recordValues.put(ANY_COLUMN_NAME_3, null); // 设置第三列为null
    recordValues.put(ANY_COLUMN_NAME_4, null); // 设置第四列为null
    recordValues.put(ANY_COLUMN_NAME_5, null); // 设置第五列为null
    recordValues.put(ANY_COLUMN_NAME_6, null); // 设置第六列为null
    recordValues.put(ANY_COLUMN_NAME_7, null); // 设置第七列为null
    recordValues.put(ANY_COLUMN_NAME_8, null); // 设置第八列为null
    recordValues.put(ANY_COLUMN_NAME_9, null); // 设置第九列为null
    recordValues.put(ANY_COLUMN_NAME_10, null); // 设置第十列为null
    recordValues.put(ANY_COLUMN_NAME_11, null); // 设置第十一列为null
    Record record = // 创建Cosmos记录对象，包含ID、分区键、聚类键和null列值
        new Record(
            ANY_ID_1, // 记录ID
            ANY_TEXT_1, // 分区键值
            ImmutableMap.of(ANY_NAME_1, ANY_TEXT_1), // 分区键映射
            ImmutableMap.of(ANY_NAME_2, ANY_TEXT_2), // 聚类键映射
            recordValues); // 列值映射（所有列值为null）

    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列

    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建ResultInterpreter实例，用于解析Cosmos记录

    // Act
    Result result = interpreter.interpret(record); // 调用interpret方法将Cosmos记录转换为ScalarDB的Result对象

    // Assert
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证Result包含第一个名称列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个名称列不为null（来自分区键）
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值正确
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证Result包含第二个名称列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个名称列不为null（来自聚类键）
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值正确
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证Result包含第一列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isTrue(); // 验证第一列为null
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isFalse(); // 验证第一列的布尔值为默认值false
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证Result包含第二列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isTrue(); // 验证第二列为null
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(0); // 验证第二列的整数值为默认值0
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证Result包含第三列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isTrue(); // 验证第三列为null
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(0L); // 验证第三列的大整数值为默认值0L
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证Result包含第四列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isTrue(); // 验证第四列为null
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(0.0F); // 验证第四列的浮点数值为默认值0.0F
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证Result包含第五列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isTrue(); // 验证第五列为null
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(0D); // 验证第五列的双精度浮点数值为默认值0D
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证Result包含第六列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isTrue(); // 验证第六列为null
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isNull(); // 验证第六列的文本值为null
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证Result包含第七列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isTrue(); // 验证第七列为null
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)).isNull(); // 验证第七列的二进制大对象值为null
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证Result包含第八列
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isTrue(); // 验证第八列为null
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isNull(); // 验证第八列的日期值为null
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证Result包含第九列
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isTrue(); // 验证第九列为null
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isNull(); // 验证第九列的时间值为null
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证Result包含第十列
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isTrue(); // 验证第十列为null
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isNull(); // 验证第十列的时间戳值为null
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 验证Result包含第十一列
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isTrue(); // 验证第十一列为null
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isNull(); // 验证第十一列的带时区时间戳值为null

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result中的所有列映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证列映射包含第一个名称列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证第一个名称列不为null
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值正确
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证列映射包含第二个名称列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证第二个名称列不为null
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值正确
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证列映射包含第一列
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isTrue(); // 验证第一列为null
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isFalse(); // 验证第一列的布尔值为默认值false
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证列映射包含第二列
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isTrue(); // 验证第二列为null
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(0); // 验证第二列的整数值为默认值0
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证列映射包含第三列
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isTrue(); // 验证第三列为null
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(0L); // 验证第三列的大整数值为默认值0L
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证列映射包含第四列
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isTrue(); // 验证第四列为null
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(0.0F); // 验证第四列的浮点数值为默认值0.0F
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证列映射包含第五列
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isTrue(); // 验证第五列为null
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(0D); // 验证第五列的双精度浮点数值为默认值0D
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证列映射包含第六列
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isTrue(); // 验证第六列为null
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isNull(); // 验证第六列的文本值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证列映射包含第七列
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isTrue(); // 验证第七列为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()).isNull(); // 验证第七列的二进制大对象值为null（返回字节数组）
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()).isNull(); // 验证第七列的二进制大对象值为null（返回ByteBuffer）
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isTrue(); // 验证第八列为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isNull(); // 验证第八列的日期值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证列映射包含第九列
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isTrue(); // 验证第九列为null
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isNull(); // 验证第九列的时间值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证列映射包含第十列
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isTrue(); // 验证第十列为null
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isNull(); // 验证第十列的时间戳值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 验证列映射包含第十一列
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isTrue(); // 验证第十一列为null
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isNull(); // 验证第十一列的带时区时间戳值为null
  }
}