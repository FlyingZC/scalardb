package com.scalar.db.storage.jdbc; // JDBC存储模块包,包含JDBC数据库相关的实现类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库,用于编写更流畅的断言语句
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法,用于创建部分模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when方法,用于配置模拟对象的行为

import com.scalar.db.api.Result; // 导入ScalarDB的Result接口,表示数据库查询结果
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata类,表示表的元数据信息
import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类,表示大整数类型的列
import com.scalar.db.io.Column; // 导入Column基类,表示数据库列的抽象
import com.scalar.db.io.DataType; // 导入DataType枚举,定义ScalarDB支持的数据类型
import com.scalar.db.io.DateColumn; // 导入DateColumn类,表示日期类型的列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类,表示时间类型的列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类,表示时间戳类型的列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类,表示带时区的时间戳类型的列
import java.nio.ByteBuffer; // 导入ByteBuffer类,用于处理二进制数据
import java.nio.charset.StandardCharsets; // 导入StandardCharsets类,提供标准字符集常量
import java.sql.ResultSet; // 导入JDBC ResultSet接口,表示数据库查询结果集
import java.sql.SQLException; // 导入SQLException类,表示数据库操作异常
import java.time.Instant; // 导入Instant类,表示时间线上的瞬时点
import java.time.LocalDate; // 导入LocalDate类,表示不带时区的日期
import java.time.LocalDateTime; // 导入LocalDateTime类,表示不带时区的日期时间
import java.time.LocalTime; // 导入LocalTime类,表示不带时区的时间
import java.util.Collections; // 导入Collections类,提供集合工具方法
import java.util.List; // 导入List接口,表示有序集合
import java.util.Map; // 导入Map接口,表示键值对映射
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解,表示在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解,标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解,用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类,用于初始化Mock注解

public class ResultInterpreterTest { // ResultInterpreter类的单元测试类,用于测试JDBC结果集解释器的功能

  private static final String ANY_NAME_1 = "name1"; // 定义第一个任意名称常量,用于测试
  private static final String ANY_NAME_2 = "name2"; // 定义第二个任意名称常量,用于测试
  private static final String ANY_TEXT_1 = "text1"; // 定义第一个任意文本常量,用于测试
  private static final String ANY_TEXT_2 = "text2"; // 定义第二个任意文本常量,用于测试
  private static final String ANY_COLUMN_NAME_1 = "col1"; // 定义第一个任意列名常量,对应BOOLEAN类型
  private static final String ANY_COLUMN_NAME_2 = "col2"; // 定义第二个任意列名常量,对应INT类型
  private static final String ANY_COLUMN_NAME_3 = "col3"; // 定义第三个任意列名常量,对应BIGINT类型
  private static final String ANY_COLUMN_NAME_4 = "col4"; // 定义第四个任意列名常量,对应FLOAT类型
  private static final String ANY_COLUMN_NAME_5 = "col5"; // 定义第五个任意列名常量,对应DOUBLE类型
  private static final String ANY_COLUMN_NAME_6 = "col6"; // 定义第六个任意列名常量,对应TEXT类型
  private static final String ANY_COLUMN_NAME_7 = "col7"; // 定义第七个任意列名常量,对应BLOB类型
  private static final String ANY_COLUMN_NAME_8 = "col8"; // 定义第八个任意列名常量,对应DATE类型
  private static final String ANY_COLUMN_NAME_9 = "col9"; // 定义第九个任意列名常量,对应TIME类型
  private static final String ANY_COLUMN_NAME_10 = "col10"; // 定义第十个任意列名常量,对应TIMESTAMP类型
  private static final String ANY_COLUMN_NAME_11 = "col11"; // 定义第十一个任意列名常量,对应TIMESTAMPTZ类型

  private static final TableMetadata TABLE_METADATA = // 定义测试用的表元数据常量,包含各种类型的列定义
      TableMetadata.newBuilder() // 使用建造者模式创建TableMetadata对象
          .addColumn(ANY_NAME_1, DataType.TEXT) // 添加第一个TEXT类型的列,作为分区键
          .addColumn(ANY_NAME_2, DataType.TEXT) // 添加第二个TEXT类型的列,作为聚类键
          .addColumn(ANY_COLUMN_NAME_1, DataType.BOOLEAN) // 添加BOOLEAN类型的列
          .addColumn(ANY_COLUMN_NAME_2, DataType.INT) // 添加INT类型的列
          .addColumn(ANY_COLUMN_NAME_3, DataType.BIGINT) // 添加BIGINT类型的列
          .addColumn(ANY_COLUMN_NAME_4, DataType.FLOAT) // 添加FLOAT类型的列
          .addColumn(ANY_COLUMN_NAME_5, DataType.DOUBLE) // 添加DOUBLE类型的列
          .addColumn(ANY_COLUMN_NAME_6, DataType.TEXT) // 添加TEXT类型的列
          .addColumn(ANY_COLUMN_NAME_7, DataType.BLOB) // 添加BLOB类型的列
          .addColumn(ANY_COLUMN_NAME_8, DataType.DATE) // 添加DATE类型的列
          .addColumn(ANY_COLUMN_NAME_9, DataType.TIME) // 添加TIME类型的列
          .addColumn(ANY_COLUMN_NAME_10, DataType.TIMESTAMP) // 添加TIMESTAMP类型的列
          .addColumn(ANY_COLUMN_NAME_11, DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型的列
          .addPartitionKey(ANY_NAME_1) // 将第一个列设置为分区键
          .addClusteringKey(ANY_NAME_2) // 将第二个列设置为聚类键
          .build(); // 构建TableMetadata对象

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义任意日期常量,使用DateColumn的最大值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义任意时间常量,使用TimeColumn的最大值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义任意时间戳常量,使用TimestampColumn的最大值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义任意带时区时间戳常量,使用TimestampTZColumn的最大值

  @Mock private ResultSet resultSet; // 使用Mock注解创建JDBC ResultSet的模拟对象
  @Mock private RdbEngineStrategy rdbEngine; // 使用Mock注解创建关系型数据库策略的模拟对象

  @BeforeEach // JUnit5注解,表示在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试设置方法,初始化测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解并自动关闭,为测试准备模拟对象
  }

  @Test // JUnit5注解,标记这是一个测试方法
  public void interpret_ShouldReturnWhatsSet() throws SQLException { // 测试ResultInterpreter的interpret方法能够正确解析ResultSet中的所有列值
    // Arrange // 测试准备阶段,设置测试数据和模拟对象的行为
    when(resultSet.getString(ANY_NAME_1)).thenReturn(ANY_TEXT_1); // 模拟ResultSet返回第一个名称列的文本值
    when(resultSet.getString(ANY_NAME_2)).thenReturn(ANY_TEXT_2); // 模拟ResultSet返回第二个名称列的文本值
    when(resultSet.getBoolean(ANY_COLUMN_NAME_1)).thenReturn(true); // 模拟ResultSet返回布尔列的true值
    when(resultSet.getInt(ANY_COLUMN_NAME_2)).thenReturn(Integer.MAX_VALUE); // 模拟ResultSet返回整数列的最大值
    when(resultSet.getLong(ANY_COLUMN_NAME_3)).thenReturn(BigIntColumn.MAX_VALUE); // 模拟ResultSet返回大整数列的最大值
    when(resultSet.getDouble(ANY_COLUMN_NAME_4)).thenReturn((double) Float.MAX_VALUE); // 模拟ResultSet返回浮点数列的最大值(转为double)
    when(resultSet.getDouble(ANY_COLUMN_NAME_5)).thenReturn(Double.MAX_VALUE); // 模拟ResultSet返回双精度浮点数列的最大值
    when(resultSet.getString(ANY_COLUMN_NAME_6)).thenReturn("string"); // 模拟ResultSet返回文本列的字符串值
    when(resultSet.getBytes(ANY_COLUMN_NAME_7)) // 模拟ResultSet返回BLOB列的字节数组
        .thenReturn("bytes".getBytes(StandardCharsets.UTF_8)); // 将字符串转换为UTF-8编码的字节数组
    when(rdbEngine.parseDateColumn(resultSet, ANY_COLUMN_NAME_8)) // 模拟数据库引擎解析日期列
        .thenReturn(DateColumn.of(ANY_COLUMN_NAME_8, ANY_DATE)); // 返回包含最大日期值的DateColumn对象
    when(rdbEngine.parseTimeColumn(resultSet, ANY_COLUMN_NAME_9)) // 模拟数据库引擎解析时间列
        .thenReturn(TimeColumn.of(ANY_COLUMN_NAME_9, ANY_TIME)); // 返回包含最大时间值的TimeColumn对象
    when(rdbEngine.parseTimestampColumn(resultSet, ANY_COLUMN_NAME_10)) // 模拟数据库引擎解析时间戳列
        .thenReturn(TimestampColumn.of(ANY_COLUMN_NAME_10, ANY_TIMESTAMP)); // 返回包含最大时间戳值的TimestampColumn对象
    when(rdbEngine.parseTimestampTZColumn(resultSet, ANY_COLUMN_NAME_11)) // 模拟数据库引擎解析带时区时间戳列
        .thenReturn(TimestampTZColumn.of(ANY_COLUMN_NAME_11, ANY_TIMESTAMPTZ)); // 返回包含最大带时区时间戳值的TimestampTZColumn对象
    when(resultSet.wasNull()).thenReturn(false); // 模拟ResultSet返回wasNull为false,表示上次读取的值不是NULL

    List<String> projections = Collections.emptyList(); // 创建空的投影列表,表示查询所有列

    ResultInterpreter interpreter = new ResultInterpreter(projections, TABLE_METADATA, rdbEngine); // 创建ResultInterpreter实例,用于解释ResultSet

    // Act // 测试执行阶段,调用被测试的方法
    Result result = interpreter.interpret(resultSet); // 调用interpret方法解析ResultSet,返回Result对象

    // Assert // 测试断言阶段,验证结果是否符合预期
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 断言Result对象包含第一个名称列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 断言第一个名称列的值不是NULL
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一个名称列的文本值等于预期值
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 断言Result对象包含第二个名称列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 断言第二个名称列的值不是NULL
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二个名称列的文本值等于预期值
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 断言Result对象包含布尔列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isFalse(); // 断言布尔列的值不是NULL
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isTrue(); // 断言布尔列的值为true
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 断言Result对象包含整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isFalse(); // 断言整数列的值不是NULL
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(Integer.MAX_VALUE); // 断言整数列的值等于最大整数
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 断言Result对象包含大整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isFalse(); // 断言大整数列的值不是NULL
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(BigIntColumn.MAX_VALUE); // 断言大整数列的值等于最大大整数
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 断言Result对象包含浮点数列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isFalse(); // 断言浮点数列的值不是NULL
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(Float.MAX_VALUE); // 断言浮点数列的值等于最大浮点数
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 断言Result对象包含双精度浮点数列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isFalse(); // 断言双精度浮点数列的值不是NULL
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(Double.MAX_VALUE); // 断言双精度浮点数列的值等于最大双精度浮点数
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 断言Result对象包含文本列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isFalse(); // 断言文本列的值不是NULL
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isEqualTo("string"); // 断言文本列的值等于预期字符串
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 断言Result对象包含BLOB列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isFalse(); // 断言BLOB列的值不是NULL
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)) // 断言BLOB列的ByteBuffer值等于预期值
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer进行比较
    assertThat(result.getBlobAsBytes(ANY_COLUMN_NAME_7)) // 断言BLOB列的字节数组值等于预期值
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8)); // 比较字节数组是否相等
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 断言Result对象包含日期列
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isFalse(); // 断言日期列的值不是NULL
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isEqualTo(ANY_DATE); // 断言日期列的值等于预期日期
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 断言Result对象包含时间列
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isFalse(); // 断言时间列的值不是NULL
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isEqualTo(ANY_TIME); // 断言时间列的值等于预期时间
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 断言Result对象包含时间戳列
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isFalse(); // 断言时间戳列的值不是NULL
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isEqualTo(ANY_TIMESTAMP); // 断言时间戳列的值等于预期时间戳
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 断言Result对象包含带时区时间戳列
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isFalse(); // 断言带时区时间戳列的值不是NULL
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isEqualTo(ANY_TIMESTAMPTZ); // 断言带时区时间戳列的值等于预期值

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result对象中所有列的Map映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 断言列Map包含第一个名称列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 断言第一个名称列的Column对象不包含NULL值
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 断言第一个名称列Column对象的文本值等于预期
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 断言列Map包含第二个名称列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 断言第二个名称列的Column对象不包含NULL值
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 断言第二个名称列Column对象的文本值等于预期
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 断言列Map包含布尔列
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isFalse(); // 断言布尔列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isTrue(); // 断言布尔列Column对象的布尔值等于true
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 断言列Map包含整数列
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isFalse(); // 断言整数列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(Integer.MAX_VALUE); // 断言整数列Column对象的整数值等于最大整数
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 断言列Map包含大整数列
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isFalse(); // 断言大整数列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(BigIntColumn.MAX_VALUE); // 断言大整数列Column对象的大整数值等于最大大整数
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 断言列Map包含浮点数列
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isFalse(); // 断言浮点数列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(Float.MAX_VALUE); // 断言浮点数列Column对象的浮点数值等于最大浮点数
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 断言列Map包含双精度浮点数列
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isFalse(); // 断言双精度浮点数列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 断言双精度浮点数列Column对象的双精度值等于最大双精度浮点数
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 断言列Map包含文本列
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isFalse(); // 断言文本列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isEqualTo("string"); // 断言文本列Column对象的文本值等于预期字符串
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 断言列Map包含BLOB列
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isFalse(); // 断言BLOB列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()) // 断言BLOB列Column对象的字节数组值等于预期
        .isEqualTo("bytes".getBytes(StandardCharsets.UTF_8)); // 比较字节数组是否相等
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()) // 断言BLOB列Column对象的ByteBuffer值等于预期
        .isEqualTo(ByteBuffer.wrap("bytes".getBytes(StandardCharsets.UTF_8))); // 比较ByteBuffer是否相等
    assertThat(columns.containsKey(ANY_COLUMN_NAME_8)).isTrue(); // 断言列Map包含日期列
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isFalse(); // 断言日期列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isEqualTo(ANY_DATE); // 断言日期列Column对象的日期值等于预期日期
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 断言列Map包含时间列
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isFalse(); // 断言时间列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isEqualTo(ANY_TIME); // 断言时间列Column对象的时间值等于预期时间
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 断言列Map包含时间戳列
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isFalse(); // 断言时间戳列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 断言时间戳列Column对象的时间戳值等于预期时间戳
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 断言列Map包含带时区时间戳列
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isFalse(); // 断言带时区时间戳列的Column对象不包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 断言带时区时间戳列Column对象的值等于预期
  }

  @Test // JUnit5注解,标记这是一个测试方法
  public void interpret_ShouldReturnWhatsSetWithNullValues() throws SQLException { // 测试ResultInterpreter的interpret方法能够正确处理ResultSet中的NULL值
    // Arrange // 测试准备阶段,设置包含NULL值的测试数据和模拟对象的行为
    when(resultSet.getString(ANY_NAME_1)).thenReturn(ANY_TEXT_1); // 模拟ResultSet返回第一个名称列的文本值(非NULL)
    when(resultSet.getString(ANY_NAME_2)).thenReturn(ANY_TEXT_2); // 模拟ResultSet返回第二个名称列的文本值(非NULL)
    when(resultSet.getBoolean(ANY_COLUMN_NAME_1)).thenReturn(false); // 模拟ResultSet返回布尔列的false值
    when(resultSet.getInt(ANY_COLUMN_NAME_2)).thenReturn(0); // 模拟ResultSet返回整数列的0值
    when(resultSet.getLong(ANY_COLUMN_NAME_3)).thenReturn(0L); // 模拟ResultSet返回大整数列的0L值
    when(resultSet.getDouble(ANY_COLUMN_NAME_4)).thenReturn(0.0D); // 模拟ResultSet返回浮点数列的0.0D值
    when(resultSet.getDouble(ANY_COLUMN_NAME_5)).thenReturn(0.0D); // 模拟ResultSet返回双精度浮点数列的0.0D值
    when(resultSet.getString(ANY_COLUMN_NAME_6)).thenReturn(null); // 模拟ResultSet返回文本列的NULL值
    when(resultSet.getBytes(ANY_COLUMN_NAME_7)).thenReturn(null); // 模拟ResultSet返回BLOB列的NULL值
    when(rdbEngine.parseDateColumn(resultSet, ANY_COLUMN_NAME_8)) // 模拟数据库引擎解析日期列
        .thenReturn(DateColumn.ofNull(ANY_COLUMN_NAME_8)); // 返回包含NULL值的DateColumn对象
    when(rdbEngine.parseTimeColumn(resultSet, ANY_COLUMN_NAME_9)) // 模拟数据库引擎解析时间列
        .thenReturn(TimeColumn.ofNull(ANY_COLUMN_NAME_9)); // 返回包含NULL值的TimeColumn对象
    when(rdbEngine.parseTimestampColumn(resultSet, ANY_COLUMN_NAME_10)) // 模拟数据库引擎解析时间戳列
        .thenReturn(TimestampColumn.ofNull(ANY_COLUMN_NAME_10)); // 返回包含NULL值的TimestampColumn对象
    when(rdbEngine.parseTimestampTZColumn(resultSet, ANY_COLUMN_NAME_11)) // 模拟数据库引擎解析带时区时间戳列
        .thenReturn(TimestampTZColumn.ofNull(ANY_COLUMN_NAME_11)); // 返回包含NULL值的TimestampTZColumn对象
    when(resultSet.wasNull()).thenReturn(false).thenReturn(false).thenReturn(true); // 模拟ResultSet的wasNull方法返回false,false,true,用于测试NULL值检测逻辑

    List<String> projections = Collections.emptyList(); // 创建空的投影列表,表示查询所有列

    ResultInterpreter interpreter = // 创建ResultInterpreter实例,使用spy进行部分模拟
        spy(new ResultInterpreter(projections, TABLE_METADATA, rdbEngine)); // 使用spy包装ResultInterpreter对象,允许部分方法使用真实实现

    // Act // 测试执行阶段,调用被测试的方法
    Result result = interpreter.interpret(resultSet); // 调用interpret方法解析包含NULL值的ResultSet,返回Result对象

    // Assert // 测试断言阶段,验证NULL值的处理是否符合预期
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 断言Result对象包含第一个名称列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 断言第一个名称列的值不是NULL
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一个名称列的文本值等于预期值
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 断言Result对象包含第二个名称列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 断言第二个名称列的值不是NULL
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二个名称列的文本值等于预期值
    assertThat(result.contains(ANY_COLUMN_NAME_1)).isTrue(); // 断言Result对象包含布尔列
    assertThat(result.isNull(ANY_COLUMN_NAME_1)).isTrue(); // 断言布尔列的值是NULL(因为wasNull返回true)
    assertThat(result.getBoolean(ANY_COLUMN_NAME_1)).isFalse(); // 断言布尔列的值为false(默认值)
    assertThat(result.contains(ANY_COLUMN_NAME_2)).isTrue(); // 断言Result对象包含整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_2)).isTrue(); // 断言整数列的值是NULL(因为wasNull返回true)
    assertThat(result.getInt(ANY_COLUMN_NAME_2)).isEqualTo(0); // 断言整数列的值为0(默认值)
    assertThat(result.contains(ANY_COLUMN_NAME_3)).isTrue(); // 断言Result对象包含大整数列
    assertThat(result.isNull(ANY_COLUMN_NAME_3)).isTrue(); // 断言大整数列的值是NULL(因为wasNull返回true)
    assertThat(result.getBigInt(ANY_COLUMN_NAME_3)).isEqualTo(0L); // 断言大整数列的值为0L(默认值)
    assertThat(result.contains(ANY_COLUMN_NAME_4)).isTrue(); // 断言Result对象包含浮点数列
    assertThat(result.isNull(ANY_COLUMN_NAME_4)).isTrue(); // 断言浮点数列的值是NULL(因为wasNull返回true)
    assertThat(result.getFloat(ANY_COLUMN_NAME_4)).isEqualTo(0.0F); // 断言浮点数列的值为0.0F(默认值)
    assertThat(result.contains(ANY_COLUMN_NAME_5)).isTrue(); // 断言Result对象包含双精度浮点数列
    assertThat(result.isNull(ANY_COLUMN_NAME_5)).isTrue(); // 断言双精度浮点数列的值是NULL(因为wasNull返回true)
    assertThat(result.getDouble(ANY_COLUMN_NAME_5)).isEqualTo(0D); // 断言双精度浮点数列的值为0D(默认值)
    assertThat(result.contains(ANY_COLUMN_NAME_6)).isTrue(); // 断言Result对象包含文本列
    assertThat(result.isNull(ANY_COLUMN_NAME_6)).isTrue(); // 断言文本列的值是NULL
    assertThat(result.getText(ANY_COLUMN_NAME_6)).isNull(); // 断言文本列的值为null
    assertThat(result.contains(ANY_COLUMN_NAME_7)).isTrue(); // 断言Result对象包含BLOB列
    assertThat(result.isNull(ANY_COLUMN_NAME_7)).isTrue(); // 断言BLOB列的值是NULL
    assertThat(result.getBlob(ANY_COLUMN_NAME_7)).isNull(); // 断言BLOB列的ByteBuffer值为null
    assertThat(result.contains(ANY_COLUMN_NAME_8)).isTrue(); // 断言Result对象包含日期列
    assertThat(result.isNull(ANY_COLUMN_NAME_8)).isTrue(); // 断言日期列的值是NULL
    assertThat(result.getDate(ANY_COLUMN_NAME_8)).isNull(); // 断言日期列的LocalDate值为null
    assertThat(result.contains(ANY_COLUMN_NAME_9)).isTrue(); // 断言Result对象包含时间列
    assertThat(result.isNull(ANY_COLUMN_NAME_9)).isTrue(); // 断言时间列的值是NULL
    assertThat(result.getTime(ANY_COLUMN_NAME_9)).isNull(); // 断言时间列的LocalTime值为null
    assertThat(result.contains(ANY_COLUMN_NAME_10)).isTrue(); // 断言Result对象包含时间戳列
    assertThat(result.isNull(ANY_COLUMN_NAME_10)).isTrue(); // 断言时间戳列的值是NULL
    assertThat(result.getTimestamp(ANY_COLUMN_NAME_10)).isNull(); // 断言时间戳列的LocalDateTime值为null
    assertThat(result.contains(ANY_COLUMN_NAME_11)).isTrue(); // 断言Result对象包含带时区时间戳列
    assertThat(result.isNull(ANY_COLUMN_NAME_11)).isTrue(); // 断言带时区时间戳列的值是NULL
    assertThat(result.getTimestampTZ(ANY_COLUMN_NAME_11)).isNull(); // 断言带时区时间戳列的Instant值为null

    Map<String, Column<?>> columns = result.getColumns(); // 获取Result对象中所有列的Map映射
    assertThat(columns.containsKey(ANY_NAME_1)).isTrue(); // 断言列Map包含第一个名称列
    assertThat(columns.get(ANY_NAME_1).hasNullValue()).isFalse(); // 断言第一个名称列的Column对象不包含NULL值
    assertThat(columns.get(ANY_NAME_1).getTextValue()).isEqualTo(ANY_TEXT_1); // 断言第一个名称列Column对象的文本值等于预期
    assertThat(columns.containsKey(ANY_NAME_2)).isTrue(); // 断言列Map包含第二个名称列
    assertThat(columns.get(ANY_NAME_2).hasNullValue()).isFalse(); // 断言第二个名称列的Column对象不包含NULL值
    assertThat(columns.get(ANY_NAME_2).getTextValue()).isEqualTo(ANY_TEXT_2); // 断言第二个名称列Column对象的文本值等于预期
    assertThat(columns.containsKey(ANY_COLUMN_NAME_1)).isTrue(); // 断言列Map包含布尔列
    assertThat(columns.get(ANY_COLUMN_NAME_1).hasNullValue()).isTrue(); // 断言布尔列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_1).getBooleanValue()).isFalse(); // 断言布尔列Column对象的布尔值为false(默认值)
    assertThat(columns.containsKey(ANY_COLUMN_NAME_2)).isTrue(); // 断言列Map包含整数列
    assertThat(columns.get(ANY_COLUMN_NAME_2).hasNullValue()).isTrue(); // 断言整数列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_2).getIntValue()).isEqualTo(0); // 断言整数列Column对象的整数值为0(默认值)
    assertThat(columns.containsKey(ANY_COLUMN_NAME_3)).isTrue(); // 断言列Map包含大整数列
    assertThat(columns.get(ANY_COLUMN_NAME_3).hasNullValue()).isTrue(); // 断言大整数列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_3).getBigIntValue()).isEqualTo(0L); // 断言大整数列Column对象的大整数值为0L(默认值)
    assertThat(columns.containsKey(ANY_COLUMN_NAME_4)).isTrue(); // 断言列Map包含浮点数列
    assertThat(columns.get(ANY_COLUMN_NAME_4).hasNullValue()).isTrue(); // 断言浮点数列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_4).getFloatValue()).isEqualTo(0.0F); // 断言浮点数列Column对象的浮点数值为0.0F(默认值)
    assertThat(columns.containsKey(ANY_COLUMN_NAME_5)).isTrue(); // 断言列Map包含双精度浮点数列
    assertThat(columns.get(ANY_COLUMN_NAME_5).hasNullValue()).isTrue(); // 断言双精度浮点数列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_5).getDoubleValue()).isEqualTo(0D); // 断言双精度浮点数列Column对象的双精度值为0D(默认值)
    assertThat(columns.containsKey(ANY_COLUMN_NAME_6)).isTrue(); // 断言列Map包含文本列
    assertThat(columns.get(ANY_COLUMN_NAME_6).hasNullValue()).isTrue(); // 断言文本列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_6).getTextValue()).isNull(); // 断言文本列Column对象的文本值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_7)).isTrue(); // 断言列Map包含BLOB列
    assertThat(columns.get(ANY_COLUMN_NAME_7).hasNullValue()).isTrue(); // 断言BLOB列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsBytes()).isNull(); // 断言BLOB列Column对象的字节数组值为null
    assertThat(columns.get(ANY_COLUMN_NAME_7).getBlobValueAsByteBuffer()).isNull(); // 断言BLOB列Column对象的ByteBuffer值为null
    assertThat(columns.get(ANY_COLUMN_NAME_8).hasNullValue()).isTrue(); // 断言日期列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_8).getDateValue()).isNull(); // 断言日期列Column对象的LocalDate值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_9)).isTrue(); // 断言列Map包含时间列
    assertThat(columns.get(ANY_COLUMN_NAME_9).hasNullValue()).isTrue(); // 断言时间列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_9).getTimeValue()).isNull(); // 断言时间列Column对象的LocalTime值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_10)).isTrue(); // 断言列Map包含时间戳列
    assertThat(columns.get(ANY_COLUMN_NAME_10).hasNullValue()).isTrue(); // 断言时间戳列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_10).getTimestampValue()).isNull(); // 断言时间戳列Column对象的LocalDateTime值为null
    assertThat(columns.containsKey(ANY_COLUMN_NAME_11)).isTrue(); // 断言列Map包含带时区时间戳列
    assertThat(columns.get(ANY_COLUMN_NAME_11).hasNullValue()).isTrue(); // 断言带时区时间戳列的Column对象包含NULL值
    assertThat(columns.get(ANY_COLUMN_NAME_11).getTimestampTZValue()).isNull(); // 断言带时区时间戳列Column对象的Instant值为null
  }
}
