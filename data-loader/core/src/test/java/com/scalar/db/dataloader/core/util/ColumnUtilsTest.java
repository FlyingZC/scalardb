package com.scalar.db.dataloader.core.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.ResultImpl;
import com.scalar.db.dataloader.core.ColumnInfo;
import com.scalar.db.dataloader.core.Constants;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.UnitTestUtils;
import com.scalar.db.dataloader.core.exception.Base64Exception;
import com.scalar.db.dataloader.core.exception.ColumnParsingException;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Unit tests for the ColumnUtils class which handles column creation and manipulation. Tests
 * various data type conversions and error handling scenarios.
 */ // ColumnUtils类的单元测试类，用于测试列创建和操作功能，涵盖各种数据类型转换和错误处理场景
class ColumnUtilsTest { // 测试ColumnUtils工具类的单元测试类，验证列创建、类型转换、错误处理等功能

  private static final float FLOAT_VALUE = 2.78f; // 测试用的浮点数值常量，用于验证FLOAT类型列的转换
  private static final TableMetadata mockMetadata = UnitTestUtils.createTestTableMetadata(); // 模拟的表元数据对象，用于创建测试用的Result对象
  private static final ObjectNode sourceRecord = UnitTestUtils.getOutputDataWithMetadata(); // 模拟的源数据记录（JSON格式），包含元数据信息
  private static final Map<String, Column<?>> values = UnitTestUtils.createTestValues(); // 测试用的列值映射，键为列名，值为Column对象
  private static final Result scalarDBResult = new ResultImpl(values, mockMetadata); // ScalarDB的Result对象实例，封装了测试数据和元数据

  /**
   * Provides test cases for column creation with different data types and values. Each test case
   * includes: - The target DataType - Column name - Input value (as string) - Expected Column
   * object
   *
   * @return Stream of Arguments containing test parameters
   */ // 提供列创建测试用例的数据源，每个用例包含数据类型、列名、输入值和期望的Column对象
  private static Stream<Arguments> provideColumnsForCreateColumnFromValue() { // 静态方法，为参数化测试提供测试参数流
    return Stream.of( // 返回包含各种数据类型测试用例的流
        Arguments.of(DataType.BOOLEAN, "boolColumn", "true", BooleanColumn.of("boolColumn", true)), // 布尔类型测试用例：true值
        Arguments.of(DataType.BOOLEAN, "boolColumn", null, BooleanColumn.ofNull("boolColumn")), // 布尔类型测试用例：null值
        Arguments.of(DataType.INT, "intColumn", "42", IntColumn.of("intColumn", 42)), // 整数类型测试用例：42
        Arguments.of(DataType.INT, "intColumn", null, IntColumn.ofNull("intColumn")), // 整数类型测试用例：null值
        Arguments.of( // 长整型测试用例：123456789012
            DataType.BIGINT, // 数据类型：长整型
            "bigintColumn", // 列名
            "123456789012", // 输入字符串值
            BigIntColumn.of("bigintColumn", 123456789012L)), // 期望的Column对象
        Arguments.of(DataType.BIGINT, "bigintColumn", null, BigIntColumn.ofNull("bigintColumn")), // 长整型测试用例：null值
        Arguments.of( // 浮点类型测试用例：2.78
            DataType.FLOAT, // 数据类型：浮点型
            "floatColumn", // 列名
            Float.toString(FLOAT_VALUE), // 输入字符串值
            FloatColumn.of("floatColumn", FLOAT_VALUE)), // 期望的Column对象
        Arguments.of(DataType.FLOAT, "floatColumn", null, FloatColumn.ofNull("floatColumn")), // 浮点类型测试用例：null值
        Arguments.of( // 双精度浮点类型测试用例：Math.E
            DataType.DOUBLE, // 数据类型：双精度浮点型
            "doubleColumn", // 列名
            Double.toString(Math.E), // 输入字符串值（欧拉数）
            DoubleColumn.of("doubleColumn", Math.E)), // 期望的Column对象
        Arguments.of(DataType.DOUBLE, "doubleColumn", null, DoubleColumn.ofNull("doubleColumn")), // 双精度浮点类型测试用例：null值
        Arguments.of( // 文本类型测试用例："Hello, world!"
            DataType.TEXT, // 数据类型：文本
            "textColumn", // 列名
            "Hello, world!", // 输入字符串值
            TextColumn.of("textColumn", "Hello, world!")), // 期望的Column对象
        Arguments.of(DataType.TEXT, "textColumn", null, TextColumn.ofNull("textColumn")), // 文本类型测试用例：null值
        Arguments.of( // 二进制大对象类型测试用例：Base64编码的"binary"
            DataType.BLOB, // 数据类型：二进制大对象
            "blobColumn", // 列名
            Base64.getEncoder().encodeToString("binary".getBytes(StandardCharsets.UTF_8)), // 输入Base64编码的字符串值
            BlobColumn.of("blobColumn", "binary".getBytes(StandardCharsets.UTF_8))), // 期望的Column对象（解码后的字节数组）
        Arguments.of(DataType.BLOB, "blobColumn", null, BlobColumn.ofNull("blobColumn")), // 二进制大对象类型测试用例：null值
        Arguments.of( // 日期类型测试用例：2000-01-01
            DataType.DATE, // 数据类型：日期
            "dateColumn", // 列名
            LocalDate.of(2000, 1, 1).toString(), // 输入日期字符串值
            DateColumn.of("dateColumn", LocalDate.of(2000, 1, 1))), // 期望的Column对象
        Arguments.of(DataType.DATE, "dateColumn", null, DateColumn.ofNull("dateColumn")), // 日期类型测试用例：null值
        Arguments.of( // 时间类型测试用例：01:01:01
            DataType.TIME, // 数据类型：时间
            "timeColumn", // 列名
            LocalTime.of(1, 1, 1).toString(), // 输入时间字符串值
            TimeColumn.of("timeColumn", LocalTime.of(1, 1, 1))), // 期望的Column对象
        Arguments.of(DataType.TIME, "timeColumn", null, TimeColumn.ofNull("timeColumn")), // 时间类型测试用例：null值
        Arguments.of( // 时间戳类型测试用例：2000-01-01T01:01
            DataType.TIMESTAMP, // 数据类型：时间戳（不带时区）
            "timestampColumn", // 列名
            LocalDateTime.of(2000, 1, 1, 1, 1).toString(), // 输入时间戳字符串值
            TimestampColumn.of("timestampColumn", LocalDateTime.of(2000, 1, 1, 1, 1))), // 期望的Column对象
        Arguments.of( // 时间戳类型测试用例：null值
            DataType.TIMESTAMP, "timestampColumn", null, TimestampColumn.ofNull("timestampColumn")), // 时间戳类型null测试用例
        Arguments.of( // 带时区的时间戳类型测试用例：1940041740毫秒的时间戳
            DataType.TIMESTAMPTZ, // 数据类型：时间戳（带时区）
            "timestampTZColumn", // 列名
            Instant.ofEpochMilli(1940041740).toString(), // 输入带时区时间戳字符串值
            TimestampTZColumn.of("timestampTZColumn", Instant.ofEpochMilli(1940041740))), // 期望的Column对象
        Arguments.of( // 带时区的时间戳类型测试用例：null值
            DataType.TIMESTAMPTZ, // 数据类型：时间戳（带时区）
            "timestampTZColumn", // 列名
            null, // 输入null值
            TimestampTZColumn.ofNull("timestampTZColumn"))); // 期望的null Column对象
  }

  /**
   * Tests column creation from string values for various data types. Verifies that the created
   * column matches the expected column with correct type and value.
   *
   * @param dataType The target ScalarDB data type
   * @param columnName Name of the column
   * @param value String value to convert
   * @param expectedColumn Expected Column object after conversion
   * @throws ColumnParsingException if the value cannot be parsed into the target data type
   */ // 参数化测试方法，验证从字符串值创建列的功能，确保创建的列与期望的列在类型和值上完全匹配
  @ParameterizedTest // 参数化测试注解，使用数据源提供多组测试参数
  @MethodSource("provideColumnsForCreateColumnFromValue") // 指定测试数据源方法
  void createColumnFromValue_validInput_returnsColumn( // 测试方法：验证有效输入能正确创建列
      DataType dataType, String columnName, String value, Column<?> expectedColumn) // 方法参数：数据类型、列名、输入值、期望的列对象
      throws ColumnParsingException { // 方法可能抛出的异常：列解析异常
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象，设置列名
    Column<?> actualColumn = ColumnUtils.createColumnFromValue(dataType, columnInfo, value); // 调用被测方法，从字符串值创建列
    assertEquals(expectedColumn, actualColumn); // 断言：验证实际创建的列与期望的列相等
  }

  /**
   * Tests that attempting to create a numeric column with an invalid number format throws a
   * ColumnParsingException with appropriate error message.
   */ // 测试方法：验证当使用无效的数字格式创建数值列时，会抛出带有适当错误消息的ColumnParsingException
  @Test // 测试方法注解
  void createColumnFromValue_invalidNumberFormat_throwsNumberFormatException() { // 测试方法：无效数字格式应抛出数字格式异常
    String columnName = "intColumn"; // 定义测试列名
    String value = "not_a_number"; // 定义无效的数字格式字符串
    ColumnInfo columnInfo = // 构建列信息对象，包含命名空间、表名和列名
        ColumnInfo.builder().namespace("ns").tableName("table").columnName(columnName).build(); // 设置命名空间为"ns"，表名为"table"
    ColumnParsingException exception = // 断言抛出ColumnParsingException异常
        assertThrows( // 断言会抛出指定异常
            ColumnParsingException.class, // 期望的异常类型
            () -> ColumnUtils.createColumnFromValue(DataType.INT, columnInfo, value)); // 执行会抛出异常的lambda表达式
    assertEquals( // 断言：验证异常消息是否符合预期
        DataLoaderError.INVALID_NUMBER_FORMAT_FOR_COLUMN_VALUE.buildMessage( // 构建预期的错误消息
            value, columnName, "table", "ns"), // 传入值、列名、表名、命名空间构建错误消息
        exception.getMessage()); // 获取实际异常消息进行比对
  }

  /**
   * Tests that attempting to create a BLOB column with invalid Base64 encoding throws a
   * ColumnParsingException with appropriate error message.
   */ // 测试方法：验证当使用无效的Base64编码创建BLOB列时，会抛出带有适当错误消息的ColumnParsingException
  @Test // 测试方法注解
  void createColumnFromValue_invalidBase64_throwsBase64Exception() { // 测试方法：无效Base64编码应抛出Base64异常
    String columnName = "blobColumn"; // 定义测试列名
    String value = "invalid_base64"; // 定义无效的Base64编码字符串
    ColumnInfo columnInfo = // 构建列信息对象，包含命名空间、表名和列名
        ColumnInfo.builder().namespace("ns").tableName("table").columnName(columnName).build(); // 设置命名空间为"ns"，表名为"table"
    ColumnParsingException exception = // 断言抛出ColumnParsingException异常
        assertThrows( // 断言会抛出指定异常
            ColumnParsingException.class, // 期望的异常类型
            () -> ColumnUtils.createColumnFromValue(DataType.BLOB, columnInfo, value)); // 执行会抛出异常的lambda表达式
    assertEquals( // 断言：验证异常消息是否符合预期
        DataLoaderError.INVALID_BASE64_ENCODING_FOR_COLUMN_VALUE.buildMessage( // 构建预期的错误消息
            value, columnName, "table", "ns"), // 传入值、列名、表名、命名空间构建错误消息
        exception.getMessage()); // 获取实际异常消息进行比对
  }
  /**
   * Tests that attempting to create a date time column with an invalid format throws a
   * DateTimeParseException with appropriate error message.
   */ // 测试方法：验证当使用无效的日期时间格式创建时间戳列时，会抛出带有适当错误消息的DateTimeParseException
  @Test // 测试方法注解
  void createColumnFromValue_invalidDateTimeFormat_throwsDateTimeParseException() { // 测试方法：无效日期时间格式应抛出日期时间解析异常
    String columnName = "timestampColumn"; // 定义测试列名
    String value = "not_a_timestamp"; // 定义无效的时间戳格式字符串
    ColumnInfo columnInfo = // 构建列信息对象，包含命名空间、表名和列名
        ColumnInfo.builder().namespace("ns").tableName("table").columnName(columnName).build(); // 设置命名空间为"ns"，表名为"table"
    ColumnParsingException exception = // 断言抛出ColumnParsingException异常
        assertThrows( // 断言会抛出指定异常
            ColumnParsingException.class, // 期望的异常类型
            () -> ColumnUtils.createColumnFromValue(DataType.TIMESTAMP, columnInfo, value)); // 执行会抛出异常的lambda表达式
    assertEquals( // 断言：验证异常消息是否符合预期
        DataLoaderError.INVALID_DATE_TIME_FOR_COLUMN_VALUE.buildMessage( // 构建预期的错误消息
            value, columnName, "table", "ns"), // 传入值、列名、表名、命名空间构建错误消息
        exception.getMessage()); // 获取实际异常消息进行比对
  }

  /**
   * Tests the extraction of columns from a ScalarDB Result object. Verifies that all columns are
   * correctly extracted and converted from the source record.
   *
   * @throws Base64Exception if BLOB data contains invalid Base64 encoding
   * @throws ColumnParsingException if any column value cannot be parsed into its target data type
   */ // 测试方法：验证从ScalarDB Result对象中提取列的功能，确保所有列都能正确提取和转换
  @Test // 测试方法注解
  void getColumnsFromResult_withValidData_shouldReturnColumns() // 测试方法：有效数据应返回正确的列列表
      throws Base64Exception, ColumnParsingException { // 方法可能抛出的异常：Base64异常和列解析异常
    List<Column<?>> columns = // 调用被测方法，从Result对象中提取列
        ColumnUtils.getColumnsFromResult( // 调用ColumnUtils的getColumnsFromResult方法
            scalarDBResult, sourceRecord, false, mockMetadata, "namespace", "table"); // 传入Result对象、源记录、是否忽略空值、元数据、命名空间和表名
    assertEquals(8, columns.size()); // 断言：验证提取的列数量为8
  }

  @Test // 测试方法注解
  void getColumnsFromResult_withResultNull_withValidData_shouldReturnColumns() // 测试方法：Result为null时，有效数据应返回正确的列列表
      throws Base64Exception, ColumnParsingException { // 方法可能抛出的异常：Base64异常和列解析异常
    List<Column<?>> columns = // 调用被测方法，Result对象为null时从源记录中提取列
        ColumnUtils.getColumnsFromResult( // 调用ColumnUtils的getColumnsFromResult方法
            null, sourceRecord, false, mockMetadata, "namespace", "table"); // 传入null作为Result对象，验证方法能处理null情况
    assertEquals(8, columns.size()); // 断言：验证提取的列数量为8
  }

  /**
   * Tests that the string "null" (lowercase) is correctly treated as null for numeric, boolean, and
   * date/time types.
   */ // 测试方法：验证字符串"null"（小写）对于数值、布尔和日期时间类型能正确被识别为null值
  @Test // 测试方法注解
  void createColumnFromValue_valueIsLowercaseNull_shouldReturnNullColumn() // 测试方法：值为小写"null"时应返回null列
      throws ColumnParsingException { // 方法可能抛出的异常：列解析异常
    String columnName = "testColumn"; // 定义测试列名
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象，设置列名

    // Integer type // 测试整数类型
    Column<?> intColumn = ColumnUtils.createColumnFromValue(DataType.INT, columnInfo, "null"); // 创建整数列，输入字符串为"null"
    assertEquals(IntColumn.ofNull(columnName), intColumn); // 断言：验证返回的是null列
    intColumn = ColumnUtils.createColumnFromValue(DataType.INT, columnInfo, "Null"); // 创建整数列，输入字符串为"Null"（首字母大写）
    assertEquals(IntColumn.ofNull(columnName), intColumn); // 断言：验证返回的是null列

    // Double type // 测试双精度浮点类型
    Column<?> doubleColumn = ColumnUtils.createColumnFromValue(DataType.DOUBLE, columnInfo, "null"); // 创建双精度浮点列，输入字符串为"null"
    assertEquals(DoubleColumn.ofNull(columnName), doubleColumn); // 断言：验证返回的是null列
    doubleColumn = ColumnUtils.createColumnFromValue(DataType.DOUBLE, columnInfo, "NULL"); // 创建双精度浮点列，输入字符串为"NULL"（全大写）
    assertEquals(DoubleColumn.ofNull(columnName), doubleColumn); // 断言：验证返回的是null列

    // Boolean type // 测试布尔类型
    Column<?> boolColumn = ColumnUtils.createColumnFromValue(DataType.BOOLEAN, columnInfo, "null"); // 创建布尔列，输入字符串为"null"
    assertEquals(BooleanColumn.ofNull(columnName), boolColumn); // 断言：验证返回的是null列

    boolColumn = ColumnUtils.createColumnFromValue(DataType.BOOLEAN, columnInfo, "nuLL"); // 创建布尔列，输入字符串为"nuLL"（混合大小写）
    assertEquals(BooleanColumn.ofNull(columnName), boolColumn); // 断言：验证返回的是null列

    // Date type // 测试日期类型
    Column<?> dateColumn = ColumnUtils.createColumnFromValue(DataType.DATE, columnInfo, "null"); // 创建日期列，输入字符串为"null"
    assertEquals(DateColumn.ofNull(columnName), dateColumn); // 断言：验证返回的是null列
    dateColumn = ColumnUtils.createColumnFromValue(DataType.DATE, columnInfo, "NULL"); // 创建日期列，输入字符串为"NULL"（全大写）
    assertEquals(DateColumn.ofNull(columnName), dateColumn); // 断言：验证返回的是null列

    // Time type // 测试时间类型
    Column<?> timeColumn = ColumnUtils.createColumnFromValue(DataType.TIME, columnInfo, "null"); // 创建时间列，输入字符串为"null"
    assertEquals(TimeColumn.ofNull(columnName), timeColumn); // 断言：验证返回的是null列

    timeColumn = ColumnUtils.createColumnFromValue(DataType.TIME, columnInfo, "nuLL"); // 创建时间列，输入字符串为"nuLL"（混合大小写）
    assertEquals(TimeColumn.ofNull(columnName), timeColumn); // 断言：验证返回的是null列

    // Timestamp type // 测试时间戳类型（不带时区）
    Column<?> timestampColumn = // 创建时间戳列，输入字符串为"null"
        ColumnUtils.createColumnFromValue(DataType.TIMESTAMP, columnInfo, "null"); // 调用createColumnFromValue方法
    assertEquals(TimestampColumn.ofNull(columnName), timestampColumn); // 断言：验证返回的是null列
    timestampColumn = ColumnUtils.createColumnFromValue(DataType.TIMESTAMP, columnInfo, "NULL"); // 创建时间戳列，输入字符串为"NULL"（全大写）
    assertEquals(TimestampColumn.ofNull(columnName), timestampColumn); // 断言：验证返回的是null列

    // Timestamp type // 测试时间戳类型（带时区）
    Column<?> timestamprtzColumn = // 创建带时区的时间戳列，输入字符串为"null"
        ColumnUtils.createColumnFromValue(DataType.TIMESTAMPTZ, columnInfo, "null"); // 调用createColumnFromValue方法
    assertEquals(TimestampTZColumn.ofNull(columnName), timestamprtzColumn); // 断言：验证返回的是null列
    timestamprtzColumn = // 创建带时区的时间戳列，输入字符串为"Null"（首字母大写）
        ColumnUtils.createColumnFromValue(DataType.TIMESTAMPTZ, columnInfo, "Null"); // 调用createColumnFromValue方法
    assertEquals(TimestampTZColumn.ofNull(columnName), timestamprtzColumn); // 断言：验证返回的是null列
  }

  /**
   * Tests that when the string value "null" is provided for TEXT columns, it is treated as a
   * literal string and not converted to null.
   */ // 测试方法：验证当为TEXT列提供字符串值"null"时，它被视为字面字符串而不是转换为null
  @Test // 测试方法注解
  void createColumnFromValue_valueIsNullString_shouldRemainLiteralForTextType() // 测试方法：值为"null"字符串时，TEXT类型应保持为字面字符串
      throws ColumnParsingException { // 方法可能抛出的异常：列解析异常
    String columnName = "textColumn"; // 定义测试列名
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象，设置列名

    Column<?> textCol = ColumnUtils.createColumnFromValue(DataType.TEXT, columnInfo, "null"); // 创建文本列，输入字符串为"null"
    assertEquals(TextColumn.of(columnName, "null"), textCol); // 断言：验证返回的是包含"null"字符串的列，不是null列

    textCol = ColumnUtils.createColumnFromValue(DataType.TEXT, columnInfo, "NULL"); // 创建文本列，输入字符串为"NULL"（全大写）
    assertEquals(TextColumn.of(columnName, "NULL"), textCol); // 断言：验证返回的是包含"NULL"字符串的列，不是null列

    textCol = ColumnUtils.createColumnFromValue(DataType.TEXT, columnInfo, "Null"); // 创建文本列，输入字符串为"Null"（首字母大写）
    assertEquals(TextColumn.of(columnName, "Null"), textCol); // 断言：验证返回的是包含"Null"字符串的列，不是null列

    textCol = ColumnUtils.createColumnFromValue(DataType.TEXT, columnInfo, "nuLL"); // 创建文本列，输入字符串为"nuLL"（混合大小写）
    assertEquals(TextColumn.of(columnName, "nuLL"), textCol); // 断言：验证返回的是包含"nuLL"字符串的列，不是null列
  }

  /**
   * Tests that when the string value has custom null value is provided for TEXT columns, it is
   * treated as an actual null value
   */ // 测试方法：验证当为TEXT列提供自定义null值时，它被视为实际的null值
  @Test // 测试方法注解
  void createColumnFromValue_customNullValueForText_shouldBeConvertedToNull() // 测试方法：自定义null值应转换为null
      throws ColumnParsingException { // 方法可能抛出的异常：列解析异常
    String columnName = "textColumn"; // 定义测试列名
    ColumnInfo columnInfo = ColumnInfo.builder().columnName(columnName).build(); // 构建列信息对象，设置列名

    Column<?> textCol = // 创建文本列，输入字符串为CSV文本null值常量
        ColumnUtils.createColumnFromValue(DataType.TEXT, columnInfo, Constants.CSV_TEXT_NULL_VALUE); // 使用Constants中定义的CSV文本null值
    assertEquals(TextColumn.ofNull(columnName), textCol); // 断言：验证返回的是null列
  }
} // 类结束
