package com.scalar.db.storage.objectstorage; // 定义测试类所在的包，属于对象存储模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库，用于验证测试结果

import com.google.common.collect.ImmutableMap; // 导入Google的不可变Map工具类
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示查询结果
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，描述表的结构信息
import com.scalar.db.io.BigIntColumn; // 导入BigInt列类型，用于处理大整数
import com.scalar.db.io.Column; // 导入列基类，表示数据库中的一列
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.DateColumn; // 导入日期列类型，用于处理日期数据
import com.scalar.db.io.TimeColumn; // 导入时间列类型，用于处理时间数据
import com.scalar.db.io.TimestampColumn; // 导入时间戳列类型，用于处理时间戳数据
import com.scalar.db.io.TimestampTZColumn; // 导入带时区的时间戳列类型，用于处理带时区的时间戳
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具类，用于时间类型的编码解码
import java.nio.ByteBuffer; // 导入字节缓冲区类，用于处理二进制数据
import java.nio.charset.StandardCharsets; // 导入标准字符集，用于字符串编码
import java.time.Instant; // 导入时间点类，表示UTC时间戳
import java.time.LocalDate; // 导入本地日期类，表示不带时区的日期
import java.time.LocalDateTime; // 导入本地日期时间类，表示不带时区的日期时间
import java.time.LocalTime; // 导入本地时间类，表示不带时区的时间
import java.util.Base64; // 导入Base64编码工具，用于二进制数据的编码解码
import java.util.Collections; // 导入集合工具类，提供不可变集合的创建方法
import java.util.HashMap; // 导入HashMap类，用于创建可变哈希映射
import java.util.List; // 导入List接口，表示有序集合
import java.util.Map; // 导入Map接口，表示键值对映射
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class ResultInterpreterTest { // ResultInterpreter的单元测试类，用于测试对象存储结果解释器的功能
  private static final String ANY_NAME_1 = "name1"; // 定义第一个名称常量，用于测试数据
  private static final String ANY_NAME_2 = "name2"; // 定义第二个名称常量，用于测试数据
  private static final String ANY_TEXT_1 = "text1"; // 定义第一个文本常量，用于测试数据
  private static final String ANY_TEXT_2 = "text2"; // 定义第二个文本常量，用于测试数据
  private static final String ANY_COLUMN_NAME_1 = "col1"; // 定义第一列名称常量，对应布尔类型
  private static final String ANY_COLUMN_NAME_2 = "col2"; // 定义第二列名称常量，对应整型
  private static final String ANY_COLUMN_NAME_3 = "col3"; // 定义第三列名称常量，对应长整型
  private static final String ANY_COLUMN_NAME_4 = "col4"; // 定义第四列名称常量，对应浮点型
  private static final String ANY_COLUMN_NAME_5 = "col5"; // 定义第五列名称常量，对应双精度浮点型
  private static final String ANY_COLUMN_NAME_6 = "col6"; // 定义第六列名称常量，对应文本类型
  private static final String ANY_COLUMN_NAME_7 = "col7"; // 定义第七列名称常量，对应二进制大对象类型
  private static final String ANY_COLUMN_NAME_8 = "col8"; // 定义第八列名称常量，对应日期类型
  private static final String ANY_COLUMN_NAME_9 = "col9"; // 定义第九列名称常量，对应时间类型
  private static final String ANY_COLUMN_NAME_10 = "col10"; // 定义第十列名称常量，对应时间戳类型
  private static final String ANY_COLUMN_NAME_11 = "col11"; // 定义第十一列名称常量，对应带时区的时间戳类型
  private static final String ANY_ID_1 = "id"; // 定义记录ID常量，用于标识测试记录

  private static final TableMetadata TABLE_METADATA = // 定义测试用的表元数据，包含所有列的定义和分区键、聚类键的配置
      TableMetadata.newBuilder() // 开始构建表元数据
          .addColumn(ANY_NAME_1, DataType.TEXT) // 添加第一个文本类型列，作为分区键
          .addColumn(ANY_NAME_2, DataType.TEXT) // 添加第二个文本类型列，作为聚类键
          .addColumn(ANY_COLUMN_NAME_1, DataType.BOOLEAN) // 添加布尔类型列
          .addColumn(ANY_COLUMN_NAME_2, DataType.INT) // 添加整型列
          .addColumn(ANY_COLUMN_NAME_3, DataType.BIGINT) // 添加长整型列
          .addColumn(ANY_COLUMN_NAME_4, DataType.FLOAT) // 添加浮点型列
          .addColumn(ANY_COLUMN_NAME_5, DataType.DOUBLE) // 添加双精度浮点型列
          .addColumn(ANY_COLUMN_NAME_6, DataType.TEXT) // 添加文本类型列
          .addColumn(ANY_COLUMN_NAME_7, DataType.BLOB) // 添加二进制大对象类型列
          .addColumn(ANY_COLUMN_NAME_8, DataType.DATE) // 添加日期类型列
          .addColumn(ANY_COLUMN_NAME_9, DataType.TIME) // 添加时间类型列
          .addColumn(ANY_COLUMN_NAME_10, DataType.TIMESTAMP) // 添加时间戳类型列
          .addColumn(ANY_COLUMN_NAME_11, DataType.TIMESTAMPTZ) // 添加带时区的时间戳类型列
          .addPartitionKey(ANY_NAME_1) // 设置第一个列为分区键
          .addClusteringKey(ANY_NAME_2) // 设置第二个列为聚类键
          .build(); // 完成表元数据的构建

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义测试用的日期值，使用日期列的最大值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义测试用的时间值，使用时间列的最大值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义测试用的时间戳值，使用时间戳列的最大值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义测试用的带时区时间戳值，使用带时区时间戳列的最大值

  @Test // 标注为JUnit5测试方法
  public void interpret_ShouldReturnWhatsSet() { // 测试ResultInterpreter的interpret方法，验证它能够正确解析并返回所有设置的值
    // Arrange 准备测试数据和环境
    Map<String, Object> values = // 创建包含所有类型测试值的不可变Map
        ImmutableMap.<String, Object>builder() // 开始构建不可变Map
            .put(ANY_COLUMN_NAME_1, true) // 添加布尔类型的测试值
            .put(ANY_COLUMN_NAME_2, Integer.MAX_VALUE) // 添加整型的最大值作为测试数据
            .put(ANY_COLUMN_NAME_3, BigIntColumn.MAX_VALUE) // 添加长整型的最大值作为测试数据
            .put(ANY_COLUMN_NAME_4, Float.MAX_VALUE) // 添加浮点型的最大值作为测试数据
            .put(ANY_COLUMN_NAME_5, Double.MAX_VALUE) // 添加双精度浮点型的最大值作为测试数据
            .put(ANY_COLUMN_NAME_6, "string") // 添加文本类型的测试数据
            .put( // 添加二进制大对象类型的测试数据，先编码为Base64字符串
                ANY_COLUMN_NAME_7, // 列名
                Base64.getEncoder().encodeToString("bytes".getBytes(StandardCharsets.UTF_8))) // 将字节数组编码为Base64字符串
            .put( // 添加日期类型的测试数据，先进行编码
                ANY_COLUMN_NAME_8, // 列名
                TimeRelatedColumnEncodingUtils.encode(DateColumn.of(ANY_COLUMN_NAME_8, ANY_DATE))) // 使用工具类将日期列编码
            .put( // 添加时间类型的测试数据，先进行编码
                ANY_COLUMN_NAME_9, // 列名
                TimeRelatedColumnEncodingUtils.encode(TimeColumn.of(ANY_COLUMN_NAME_9, ANY_TIME))) // 使用工具类将时间列编码
            .put( // 添加时间戳类型的测试数据，先进行编码
                ANY_COLUMN_NAME_10, // 列名
                TimeRelatedColumnEncodingUtils.encode( // 使用工具类进行编码
                    TimestampColumn.of(ANY_COLUMN_NAME_10, ANY_TIMESTAMP))) // 创建时间戳列对象
            .put( // 添加带时区时间戳类型的测试数据，先进行编码
                ANY_COLUMN_NAME_11, // 列名
                TimeRelatedColumnEncodingUtils.encode( // 使用工具类进行编码
                    TimestampTZColumn.of(ANY_COLUMN_NAME_11, ANY_TIMESTAMPTZ))) // 创建带时区的时间戳列对象
            .build(); // 完成不可变Map的构建
    ObjectStorageRecord record = // 创建对象存储记录对象，包含ID、分区键、聚类键和值
        new ObjectStorageRecord( // 实例化对象存储记录
            ANY_ID_1, // 记录ID
            ImmutableMap.of(ANY_NAME_1, ANY_TEXT_1), // 分区键的不可变Map
            ImmutableMap.of(ANY_NAME_2, ANY_TEXT_2), // 聚类键的不可变Map
            values); // 普通列值的Map
    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列
    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建结果解释器实例，传入投影列表和表元数据

    // Act 执行被测试的方法
    Result result = interpreter.interpret(record); // 调用解释器的interpret方法，将对象存储记录解析为Result对象

    // Assert 验证测试结果
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证结果包含第一个名称列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个名称列的值不为空
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值等于预设值
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证结果包含第二个名称列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个名称列的值不为空
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值等于预设值
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证结果包含第一列（布尔类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isFalse(); // 验证第一列的值不为空
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isTrue(); // 验证第一列的布尔值为true
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证结果包含第二列（整型）
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isFalse(); // 验证第二列的值不为空
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 验证第二列的整型值等于最大值
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证结果包含第三列（长整型）
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isFalse(); // 验证第三列的值不为空
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 验证第三列的长整型值等于最大值
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证结果包含第四列（浮点型）
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isFalse(); // 验证第四列的值不为空
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 验证第四列的浮点型值等于最大值
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证结果包含第五列（双精度浮点型）
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isFalse(); // 验证第五列的值不为空
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 验证第五列的双精度浮点型值等于最大值
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证结果包含第六列（文本类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isFalse(); // 验证第六列的值不为空
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isEqualTo("string"); // 验证第六列的文本值等于预设字符串
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证结果包含第七列（二进制大对象类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isFalse(); // 验证第七列的值不为空
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)) // 验证第七列的二进制大对象值
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 等于预设的字节缓冲区
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)) // 验证第七列的字节数组形式
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8)); // 等于预设的字节数组
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证结果包含第八列（日期类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isFalse(); // 验证第八列的值不为空
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isEqualTo(ANY_DATE); // 验证第八列的日期值等于预设日期
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证结果包含第九列（时间类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isFalse(); // 验证第九列的值不为空
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isEqualTo(ANY_TIME); // 验证第九列的时间值等于预设时间
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证结果包含第十列（时间戳类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isFalse(); // 验证第十列的值不为空
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isEqualTo(ANY_TIMESTAMP); // 验证第十列的时间戳值等于预设时间戳
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 验证结果包含第十一列（带时区的时间戳类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isFalse(); // 验证第十一列的值不为空
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isEqualTo(ANY_TIMESTAMPTZ); // 验证第十一列的带时区时间戳值等于预设值

    Map<String, Column<?>> columns = result.getColumns(); // 获取结果中的所有列，返回列名到列对象的映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证列映射包含第一个名称列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证第一个名称列的值不为空
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值等于预设值
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证列映射包含第二个名称列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证第二个名称列的值不为空
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值等于预设值
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证列映射包含第一列（布尔类型）
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isFalse(); // 验证第一列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isTrue(); // 验证第一列的布尔值为true
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证列映射包含第二列（整型）
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isFalse(); // 验证第二列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证第二列的整型值等于最大值
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证列映射包含第三列（长整型）
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isFalse(); // 验证第三列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(BigIntColumn.MAX_VALUE); // 验证第三列的长整型值等于最大值
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证列映射包含第四列（浮点型）
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isFalse(); // 验证第四列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证第四列的浮点型值等于最大值
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证列映射包含第五列（双精度浮点型）
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isFalse(); // 验证第五列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证第五列的双精度浮点型值等于最大值
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证列映射包含第六列（文本类型）
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isFalse(); // 验证第六列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isEqualTo("string"); // 验证第六列的文本值等于预设字符串
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证列映射包含第七列（二进制大对象类型）
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isFalse(); // 验证第七列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()) // 验证第七列的字节数组形式
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8)); // 等于预设的字节数组
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()) // 验证第七列的字节缓冲区形式
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 等于预设的字节缓冲区
    assertThat(columns.containsKey(ANY_COLUMN_NAME_8)).isTrue(); // 验证列映射包含第八列（日期类型）
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isFalse(); // 验证第八列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isEqualTo(ANY_DATE); // 验证第八列的日期值等于预设日期
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证列映射包含第九列（时间类型）
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isFalse(); // 验证第九列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isEqualTo(ANY_TIME); // 验证第九列的时间值等于预设时间
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证列映射包含第十列（时间戳类型）
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isFalse(); // 验证第十列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证第十列的时间戳值等于预设时间戳
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 验证列映射包含第十一列（带时区的时间戳类型）
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isFalse(); // 验证第十一列的值不为空
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证第十一列的带时区时间戳值等于预设值
  }

  @Test // 标注为JUnit5测试方法
  public void interpret_ShouldReturnWhatsSetWithNullValues() { // 测试ResultInterpreter处理空值的能力，验证当值为null时的行为
    // Arrange 准备测试数据和环境，所有列的值都设为null
    Map<String, Object> values = new HashMap<>(); // 创建可变HashMap，用于存储测试值
    values.put(ANY_COLUMN_NAME_1, null); // 将第一列（布尔类型）的值设为null
    values.put(ANY_COLUMN_NAME_2, null); // 将第二列（整型）的值设为null
    values.put(ANY_COLUMN_NAME_3, null); // 将第三列（长整型）的值设为null
    values.put(ANY_COLUMN_NAME_4, null); // 将第四列（浮点型）的值设为null
    values.put(ANY_COLUMN_NAME_5, null); // 将第五列（双精度浮点型）的值设为null
    values.put(ANY_COLUMN_NAME_6, null); // 将第六列（文本类型）的值设为null
    values.put(ANY_COLUMN_NAME_7, null); // 将第七列（二进制大对象类型）的值设为null
    values.put(ANY_COLUMN_NAME_8, null); // 将第八列（日期类型）的值设为null
    values.put(ANY_COLUMN_NAME_9, null); // 将第九列（时间类型）的值设为null
    values.put(ANY_COLUMN_NAME_10, null); // 将第十列（时间戳类型）的值设为null
    values.put(ANY_COLUMN_NAME_11, null); // 将第十一列（带时区的时间戳类型）的值设为null
    ObjectStorageRecord record = // 创建对象存储记录对象，包含ID、分区键、聚类键和全null的值
        new ObjectStorageRecord( // 实例化对象存储记录
            ANY_ID_1, // 记录ID
            ImmutableMap.of(ANY_NAME_1, ANY_TEXT_1), // 分区键的不可变Map
            ImmutableMap.of(ANY_NAME_2, ANY_TEXT_2), // 聚类键的不可变Map
            values); // 普通列值的Map，所有值都为null

    List<String> projections = Collections.emptyList(); // 创建空的投影列表，表示返回所有列

    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA); // 创建结果解释器实例，传入投影列表和表元数据

    // Act 执行被测试的方法
    Result result = interpreter.interpret(record); // 调用解释器的interpret方法，将包含null值的对象存储记录解析为Result对象

    // Assert 验证测试结果，确认空值被正确处理
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证结果包含第一个名称列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个名称列的值不为空（因为它是分区键）
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值等于预设值
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证结果包含第二个名称列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个名称列的值不为空（因为它是聚类键）
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值等于预设值
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 验证结果包含第一列（布尔类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isTrue(); // 验证第一列的值为空
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isFalse(); // 验证第一列的布尔值为false（空值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 验证结果包含第二列（整型）
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isTrue(); // 验证第二列的值为空
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(0); // 验证第二列的整型值为0（空值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 验证结果包含第三列（长整型）
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isTrue(); // 验证第三列的值为空
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(0L); // 验证第三列的长整型值为0L（空值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 验证结果包含第四列（浮点型）
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isTrue(); // 验证第四列的值为空
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(0.0F); // 验证第四列的浮点型值为0.0F（空值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 验证结果包含第五列（双精度浮点型）
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isTrue(); // 验证第五列的值为空
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(0D); // 验证第五列的双精度浮点型值为0D（空值的默认值）
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 验证结果包含第六列（文本类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isTrue(); // 验证第六列的值为空
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isNull(); // 验证第六列的文本值为null
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 验证结果包含第七列（二进制大对象类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isTrue(); // 验证第七列的值为空
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)).isNull(); // 验证第七列的二进制大对象值为null
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 验证结果包含第八列（日期类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isTrue(); // 验证第八列的值为空
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isNull(); // 验证第八列的日期值为null
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 验证结果包含第九列（时间类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isTrue(); // 验证第九列的值为空
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isNull(); // 验证第九列的时间值为null
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 验证结果包含第十列（时间戳类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isTrue(); // 验证第十列的值为空
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isNull(); // 验证第十列的时间戳值为null
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 验证结果包含第十一列（带时区的时间戳类型）
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isTrue(); // 验证第十一列的值为空
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isNull(); // 验证第十一列的带时区时间戳值为null

    Map<String, Column<?>> columns = result.getColumns(); // 获取结果中的所有列，返回列名到列对象的映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 验证列映射包含第一个名称列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 验证第一个名称列的值不为空
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 验证第一个名称列的文本值等于预设值
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 验证列映射包含第二个名称列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 验证第二个名称列的值不为空
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 验证第二个名称列的文本值等于预设值
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 验证列映射包含第一列（布尔类型）
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isTrue(); // 验证第一列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isFalse(); // 验证第一列的布尔值为false（空值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 验证列映射包含第二列（整型）
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isTrue(); // 验证第二列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(0); // 验证第二列的整型值为0（空值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 验证列映射包含第三列（长整型）
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isTrue(); // 验证第三列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(0L); // 验证第三列的长整型值为0L（空值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 验证列映射包含第四列（浮点型）
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isTrue(); // 验证第四列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(0.0F); // 验证第四列的浮点型值为0.0F（空值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 验证列映射包含第五列（双精度浮点型）
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isTrue(); // 验证第五列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(0D); // 验证第五列的双精度浮点型值为0D（空值的默认值）
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 验证列映射包含第六列（文本类型）
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isTrue(); // 验证第六列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isNull(); // 验证第六列的文本值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 验证列映射包含第七列（二进制大对象类型）
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isTrue(); // 验证第七列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()).isNull(); // 验证第七列的字节数组形式为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()).isNull(); // 验证第七列的字节缓冲区形式为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isTrue(); // 验证第八列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isNull(); // 验证第八列的日期值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 验证列映射包含第九列（时间类型）
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isTrue(); // 验证第九列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isNull(); // 验证第九列的时间值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 验证列映射包含第十列（时间戳类型）
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isTrue(); // 验证第十列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isNull(); // 验证第十列的时间戳值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 验证列映射包含第十一列（带时区的时间戳类型）
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isTrue(); // 验证第十一列的值为空
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isNull(); // 验证第十一列的带时区时间戳值为null
  }
}