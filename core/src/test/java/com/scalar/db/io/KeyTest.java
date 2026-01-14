package com.scalar.db.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

public class KeyTest { // Key类的单元测试类，测试Key类的各种构造方法和工厂方法的功能
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量
  private static final String ANY_NAME_4 = "name4"; // 测试用的列名常量
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量
  private static final String ANY_TEXT_4 = "text4"; // 测试用的文本值常量
  private static final int ANY_INT_1 = 10; // 测试用的整数值常量
  private static final int ANY_INT_2 = 20; // 测试用的整数值常量
  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 测试用的日期常量，设置为DateColumn的最大值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 测试用的时间常量，设置为TimeColumn的最大值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 测试用的时间戳常量，设置为TimestampColumn的最大值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 测试用的时区时间戳常量，设置为TimestampTZColumn的最大值

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleBooleanValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    boolean value = true; // 代码行
    Key key = new Key(name, value); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsBoolean()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBooleanValue(0)).isEqualTo(value); // 验证指定索引的布尔值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleIntegerValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    int value = 100; // 代码行
    Key key = new Key(name, value); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsInt()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getIntValue(0)).isEqualTo(value); // 验证指定索引的整数值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleLongValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    long value = 1000L; // 代码行
    Key key = new Key(name, value); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsLong()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBigIntValue(0)).isEqualTo(value); // 验证指定索引的长整数值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleFloatValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    float value = 1.0f; // 代码行
    Key key = new Key(name, value); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsFloat()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getFloatValue(0)).isEqualTo(value); // 验证指定索引的浮点值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleDoubleValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    double value = 1.01d; // 代码行
    Key key = new Key(name, value); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsDouble()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getDoubleValue(0)).isEqualTo(value); // 验证指定索引的双精度浮点值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleStringValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    String value = "value"; // 代码行
    Key key = new Key(name, value); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsString().get()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getTextValue(0)).isEqualTo(value); // 验证指定索引的文本值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleByteArrayValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    byte[] value = "value".getBytes(StandardCharsets.UTF_8); // 定义字节数组变量
    Key key = new Key(name, value); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(Arrays.equals(values.get(0).getAsBytes().get(), value)).isTrue(); // 比较两个字节数组是否相等

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBlobValue(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值是否符合预期
    assertThat(key.getBlobValueAsByteBuffer(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值（ByteBuffer形式）是否符合预期
    assertThat(key.getBlobValueAsBytes(0)).isEqualTo(value); // 验证指定索引的二进制大对象值（字节数组形式）是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithSingleByteBufferValue_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    byte[] value = "value".getBytes(StandardCharsets.UTF_8); // 定义字节数组变量
    Key key = new Key(name, ByteBuffer.wrap(value)); // 使用构造方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(Arrays.equals(values.get(0).getAsBytes().get(), value)).isTrue(); // 比较两个字节数组是否相等

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBlobValue(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值是否符合预期
    assertThat(key.getBlobValueAsByteBuffer(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值（ByteBuffer形式）是否符合预期
    assertThat(key.getBlobValueAsBytes(0)).isEqualTo(value); // 验证指定索引的二进制大对象值（字节数组形式）是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_WithMultipleNamesAndValues_ShouldReturnWhatsSet() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Arrange // 准备测试数据和环境
    Key key1 = new Key("key1", true, "key2", 5678); // 代码行
    Key key2 = new Key("key3", 1234L, "key4", 4.56f, "key5", 1.23); // 代码行
    Key key3 = // 代码行
        new Key( // 代码行
            "key6", // 代码行
            "string_key", // 代码行
            "key7", // 代码行
            "blob_key".getBytes(StandardCharsets.UTF_8), // 代码行
            "key8", // 代码行
            ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8)), // 将字节数组包装为ByteBuffer
            "key9", // 代码行
            2468); // 代码行
    Key key4 = new Key("key1", true, "key2", 5678, "key3", 1234L, "key4", 4.56f, "key5", 1.23); // 代码行
    Key key5 = // 代码行
        new Key( // 代码行
            "key1", // 代码行
            ANY_DATE, // 代码行
            "key2", // 代码行
            ANY_TIME, // 代码行
            "key3", // 代码行
            ANY_TIMESTAMP, // 代码行
            "key4", // 代码行
            ANY_TIMESTAMPTZ, // 代码行
            "key5", // 代码行
            1.23); // 代码行

    // Act Assert // 执行被测试的操作
    List<Value<?>> values1 = key1.get(); // 获取Optional对象中的值
    assertThat(values1.size()).isEqualTo(2); // 代码行
    assertThat(values1.get(0)).isEqualTo(new BooleanValue("key1", true)); // 创建BooleanValue对象
    assertThat(values1.get(1)).isEqualTo(new IntValue("key2", 5678)); // 创建IntValue对象

    assertThat(key1.size()).isEqualTo(2); // 代码行
    assertThat(key1.getColumnName(0)).isEqualTo("key1"); // 代码行
    assertThat(key1.getBooleanValue(0)).isEqualTo(true); // 代码行
    assertThat(key1.getColumnName(1)).isEqualTo("key2"); // 代码行
    assertThat(key1.getIntValue(1)).isEqualTo(5678); // 代码行

    List<Value<?>> values2 = key2.get(); // 获取Optional对象中的值
    assertThat(values2.size()).isEqualTo(3); // 代码行
    assertThat(values2.get(0)).isEqualTo(new BigIntValue("key3", 1234L)); // 创建BigIntValue对象
    assertThat(values2.get(1)).isEqualTo(new FloatValue("key4", 4.56f)); // 创建FloatValue对象
    assertThat(values2.get(2)).isEqualTo(new DoubleValue("key5", 1.23)); // 创建DoubleValue对象

    assertThat(key2.size()).isEqualTo(3); // 代码行
    assertThat(key2.getColumnName(0)).isEqualTo("key3"); // 代码行
    assertThat(key2.getBigIntValue(0)).isEqualTo(1234L); // 代码行
    assertThat(key2.getColumnName(1)).isEqualTo("key4"); // 代码行
    assertThat(key2.getFloatValue(1)).isEqualTo(4.56f); // 代码行
    assertThat(key2.getColumnName(2)).isEqualTo("key5"); // 代码行
    assertThat(key2.getDoubleValue(2)).isEqualTo(1.23); // 代码行

    List<Value<?>> values3 = key3.get(); // 获取Optional对象中的值
    assertThat(values3.size()).isEqualTo(4); // 代码行
    assertThat(values3.get(0)).isEqualTo(new TextValue("key6", "string_key")); // 创建TextValue对象
    assertThat(values3.get(1)) // 代码行
        .isEqualTo(new BlobValue("key7", "blob_key".getBytes(StandardCharsets.UTF_8))); // 创建BlobValue对象
    assertThat(values3.get(2)) // 代码行
        .isEqualTo( // 代码行
            new BlobValue("key8", ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8)))); // 将字节数组包装为ByteBuffer
    assertThat(values3.get(3)).isEqualTo(new IntValue("key9", 2468)); // 创建IntValue对象

    assertThat(key3.size()).isEqualTo(4); // 代码行
    assertThat(key3.getColumnName(0)).isEqualTo("key6"); // 代码行
    assertThat(key3.getTextValue(0)).isEqualTo("string_key"); // 代码行
    assertThat(key3.getColumnName(1)).isEqualTo("key7"); // 代码行
    assertThat(key3.getBlobValue(1)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsByteBuffer(1)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsBytes(1)).isEqualTo("blob_key".getBytes(StandardCharsets.UTF_8)); // 代码行
    assertThat(key3.getColumnName(2)).isEqualTo("key8"); // 代码行
    assertThat(key3.getBlobValue(2)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsByteBuffer(2)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsBytes(2)).isEqualTo("blob_key2".getBytes(StandardCharsets.UTF_8)); // 代码行
    assertThat(key3.getColumnName(3)).isEqualTo("key9"); // 代码行
    assertThat(key3.getIntValue(3)).isEqualTo(2468); // 代码行

    List<Value<?>> values4 = key4.get(); // 获取Optional对象中的值
    assertThat(values4.size()).isEqualTo(5); // 代码行
    assertThat(values4.get(0)).isEqualTo(new BooleanValue("key1", true)); // 创建BooleanValue对象
    assertThat(values4.get(1)).isEqualTo(new IntValue("key2", 5678)); // 创建IntValue对象
    assertThat(values4.get(2)).isEqualTo(new BigIntValue("key3", 1234L)); // 创建BigIntValue对象
    assertThat(values4.get(3)).isEqualTo(new FloatValue("key4", 4.56f)); // 创建FloatValue对象
    assertThat(values4.get(4)).isEqualTo(new DoubleValue("key5", 1.23)); // 创建DoubleValue对象

    assertThat(key4.size()).isEqualTo(5); // 代码行
    assertThat(key4.getColumnName(0)).isEqualTo("key1"); // 代码行
    assertThat(key4.getBooleanValue(0)).isEqualTo(true); // 代码行
    assertThat(key4.getColumnName(1)).isEqualTo("key2"); // 代码行
    assertThat(key4.getIntValue(1)).isEqualTo(5678); // 代码行
    assertThat(key4.getColumnName(2)).isEqualTo("key3"); // 代码行
    assertThat(key4.getBigIntValue(2)).isEqualTo(1234L); // 代码行
    assertThat(key4.getColumnName(3)).isEqualTo("key4"); // 代码行
    assertThat(key4.getFloatValue(3)).isEqualTo(4.56f); // 代码行
    assertThat(key4.getColumnName(4)).isEqualTo("key5"); // 代码行
    assertThat(key4.getDoubleValue(4)).isEqualTo(1.23); // 代码行

    List<Column<?>> columns5 = key5.getColumns(); // 代码行
    assertThat(columns5.size()).isEqualTo(5); // 代码行
    assertThat(columns5.get(0)).isEqualTo(DateColumn.of("key1", ANY_DATE)); // 创建DateColumn对象
    assertThat(columns5.get(1)).isEqualTo(TimeColumn.of("key2", ANY_TIME)); // 创建TimeColumn对象
    assertThat(columns5.get(2)).isEqualTo(TimestampColumn.of("key3", ANY_TIMESTAMP)); // 创建TimestampColumn对象
    assertThat(columns5.get(3)).isEqualTo(TimestampTZColumn.of("key4", ANY_TIMESTAMPTZ)); // 创建TimestampTZColumn对象
    assertThat(columns5.get(4)).isEqualTo(DoubleColumn.of("key5", 1.23)); // 创建DoubleColumn对象

    assertThat(key5.size()).isEqualTo(5); // 代码行
    assertThat(key5.getColumnName(0)).isEqualTo("key1"); // 代码行
    assertThat(key5.getDateValue(0)).isEqualTo(ANY_DATE); // 代码行
    assertThat(key5.getColumnName(1)).isEqualTo("key2"); // 代码行
    assertThat(key5.getTimeValue(1)).isEqualTo(ANY_TIME); // 代码行
    assertThat(key5.getColumnName(2)).isEqualTo("key3"); // 代码行
    assertThat(key5.getTimestampValue(2)).isEqualTo(ANY_TIMESTAMP); // 代码行
    assertThat(key5.getColumnName(3)).isEqualTo("key4"); // 代码行
    assertThat(key5.getTimestampTZValue(3)).isEqualTo(ANY_TIMESTAMPTZ); // 代码行
    assertThat(key5.getColumnName(4)).isEqualTo("key5"); // 代码行
    assertThat(key5.getDoubleValue(4)).isEqualTo(1.23); // 代码行
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofBoolean_ShouldReturnWhatsSet() { // 测试ofBoolean工厂方法，验证能正确创建包含布尔值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    boolean value = true; // 代码行
    Key key = Key.ofBoolean(name, value); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsBoolean()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBooleanValue(0)).isEqualTo(value); // 验证指定索引的布尔值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofInt_ShouldReturnWhatsSet() { // 测试ofInt工厂方法，验证能正确创建包含整数值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    int value = 100; // 代码行
    Key key = Key.ofInt(name, value); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsInt()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getIntValue(0)).isEqualTo(value); // 验证指定索引的整数值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofBigInt_ShouldReturnWhatsSet() { // 测试ofBigInt工厂方法，验证能正确创建包含长整数值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    long value = 1000L; // 代码行
    Key key = Key.ofBigInt(name, value); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsLong()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBigIntValue(0)).isEqualTo(value); // 验证指定索引的长整数值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofFloat_ShouldReturnWhatsSet() { // 测试ofFloat工厂方法，验证能正确创建包含浮点值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    float value = 1.0f; // 代码行
    Key key = Key.ofFloat(name, value); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsFloat()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getFloatValue(0)).isEqualTo(value); // 验证指定索引的浮点值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofDouble_ShouldReturnWhatsSet() { // 测试ofDouble工厂方法，验证能正确创建包含双精度浮点值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    double value = 1.01d; // 代码行
    Key key = Key.ofDouble(name, value); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsDouble()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getDoubleValue(0)).isEqualTo(value); // 验证指定索引的双精度浮点值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofText_ShouldReturnWhatsSet() { // 测试ofText工厂方法，验证能正确创建包含文本值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    String value = "value"; // 代码行
    Key key = Key.ofText(name, value); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsString().isPresent()).isTrue(); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsString().get()).isEqualTo(value); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getTextValue(0)).isEqualTo(value); // 验证指定索引的文本值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofBlob_ByteArrayValueGiven_ShouldReturnWhatsSet() { // 测试ofBlob工厂方法，验证能正确创建包含二进制大对象值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    byte[] value = "value".getBytes(StandardCharsets.UTF_8); // 定义字节数组变量
    Key key = Key.ofBlob(name, value); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsBytes().isPresent()).isTrue(); // 验证指定索引的值是否符合预期
    assertThat(Arrays.equals(values.get(0).getAsBytes().get(), value)).isTrue(); // 比较两个字节数组是否相等

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBlobValue(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值是否符合预期
    assertThat(key.getBlobValueAsByteBuffer(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值（ByteBuffer形式）是否符合预期
    assertThat(key.getBlobValueAsBytes(0)).isEqualTo(value); // 验证指定索引的二进制大对象值（字节数组形式）是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofBlob_ByteBufferValueGiven_ShouldReturnWhatsSet() { // 测试ofBlob工厂方法，验证能正确创建包含二进制大对象值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    byte[] value = "value".getBytes(StandardCharsets.UTF_8); // 定义字节数组变量
    Key key = Key.ofBlob(name, ByteBuffer.wrap(value)); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(1); // 验证值列表的大小是否符合预期
    assertThat(values.get(0).getName()).isEqualTo(name); // 验证指定索引的值是否符合预期
    assertThat(values.get(0).getAsBytes().isPresent()).isTrue(); // 验证指定索引的值是否符合预期
    assertThat(Arrays.equals(values.get(0).getAsBytes().get(), value)).isTrue(); // 比较两个字节数组是否相等

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getBlobValue(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值是否符合预期
    assertThat(key.getBlobValueAsByteBuffer(0)).isEqualTo(ByteBuffer.wrap(value)); // 验证指定索引的二进制大对象值（ByteBuffer形式）是否符合预期
    assertThat(key.getBlobValueAsBytes(0)).isEqualTo(value); // 验证指定索引的二进制大对象值（字节数组形式）是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofDate_ShouldReturnWhatsSet() { // 测试ofDate工厂方法，验证能正确创建包含日期值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    Key key = Key.ofDate(name, ANY_DATE); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Column<?>> columns = key.getColumns(); // 获取Key对象中的列列表
    assertThat(columns.size()).isEqualTo(1); // 验证列列表的大小是否符合预期
    assertThat(columns.get(0).getName()).isEqualTo(name); // 验证指定索引的列是否符合预期
    assertThat(columns.get(0).getDateValue()).isEqualTo(ANY_DATE); // 验证指定索引的列是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getDateValue(0)).isEqualTo(ANY_DATE); // 验证指定索引的日期值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofTime_ShouldReturnWhatsSet() { // 测试ofTime工厂方法，验证能正确创建包含时间值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    Key key = Key.ofTime(name, ANY_TIME); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Column<?>> columns = key.getColumns(); // 获取Key对象中的列列表
    assertThat(columns.size()).isEqualTo(1); // 验证列列表的大小是否符合预期
    assertThat(columns.get(0).getName()).isEqualTo(name); // 验证指定索引的列是否符合预期
    assertThat(columns.get(0).getTimeValue()).isEqualTo(ANY_TIME); // 验证指定索引的列是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getTimeValue(0)).isEqualTo(ANY_TIME); // 验证指定索引的时间值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofTimestamp_ShouldReturnWhatsSet() { // 测试ofTime工厂方法，验证能正确创建包含时间值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    Key key = Key.ofTimestamp(name, ANY_TIMESTAMP); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Column<?>> columns = key.getColumns(); // 获取Key对象中的列列表
    assertThat(columns.size()).isEqualTo(1); // 验证列列表的大小是否符合预期
    assertThat(columns.get(0).getName()).isEqualTo(name); // 验证指定索引的列是否符合预期
    assertThat(columns.get(0).getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证指定索引的列是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getTimestampValue(0)).isEqualTo(ANY_TIMESTAMP); // 验证指定索引的时间戳值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void ofTimestampTZ_ShouldReturnWhatsSet() { // 测试ofTime工厂方法，验证能正确创建包含时间值的Key对象
    // Arrange // 准备测试数据和环境
    String name = ANY_NAME_1; // 定义列名变量
    Key key = Key.ofTimestampTZ(name, ANY_TIMESTAMPTZ); // 使用工厂方法创建Key对象

    // Act Assert // 执行被测试的操作
    List<Column<?>> columns = key.getColumns(); // 获取Key对象中的列列表
    assertThat(columns.size()).isEqualTo(1); // 验证列列表的大小是否符合预期
    assertThat(columns.get(0).getName()).isEqualTo(name); // 验证指定索引的列是否符合预期
    assertThat(columns.get(0).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证指定索引的列是否符合预期

    assertThat(key.size()).isEqualTo(1); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo(name); // 验证指定索引的列名是否符合预期
    assertThat(key.getTimestampTZValue(0)).isEqualTo(ANY_TIMESTAMPTZ); // 验证指定索引的时区时间戳值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void of_ShouldReturnWhatsSet() { // 测试工厂方法，验证能正确返回设置的值
    // Arrange // 准备测试数据和环境
    Key key1 = Key.of("key1", true, "key2", 5678); // 代码行
    Key key2 = Key.of("key3", 1234L, "key4", 4.56f, "key5", 1.23); // 代码行
    Key key3 = // 代码行
        Key.of( // 代码行
            "key6", // 代码行
            "string_key", // 代码行
            "key7", // 代码行
            "blob_key".getBytes(StandardCharsets.UTF_8), // 代码行
            "key8", // 代码行
            ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8)), // 将字节数组包装为ByteBuffer
            "key9", // 代码行
            2468); // 代码行
    Key key4 = Key.of("key1", true, "key2", 5678, "key3", 1234L, "key4", 4.56f, "key5", 1.23); // 代码行
    Key key5 = // 代码行
        Key.of( // 代码行
            "key1", // 代码行
            ANY_DATE, // 代码行
            "key2", // 代码行
            ANY_TIME, // 代码行
            "key3", // 代码行
            ANY_TIMESTAMP, // 代码行
            "key4", // 代码行
            ANY_TIMESTAMPTZ, // 代码行
            "key5", // 代码行
            1.23); // 代码行

    // Act Assert // 执行被测试的操作
    List<Value<?>> values1 = key1.get(); // 获取Optional对象中的值
    assertThat(values1.size()).isEqualTo(2); // 代码行
    assertThat(values1.get(0)).isEqualTo(new BooleanValue("key1", true)); // 创建BooleanValue对象
    assertThat(values1.get(1)).isEqualTo(new IntValue("key2", 5678)); // 创建IntValue对象

    assertThat(key1.size()).isEqualTo(2); // 代码行
    assertThat(key1.getColumnName(0)).isEqualTo("key1"); // 代码行
    assertThat(key1.getBooleanValue(0)).isEqualTo(true); // 代码行
    assertThat(key1.getColumnName(1)).isEqualTo("key2"); // 代码行
    assertThat(key1.getIntValue(1)).isEqualTo(5678); // 代码行

    List<Value<?>> values2 = key2.get(); // 获取Optional对象中的值
    assertThat(values2.size()).isEqualTo(3); // 代码行
    assertThat(values2.get(0)).isEqualTo(new BigIntValue("key3", 1234L)); // 创建BigIntValue对象
    assertThat(values2.get(1)).isEqualTo(new FloatValue("key4", 4.56f)); // 创建FloatValue对象
    assertThat(values2.get(2)).isEqualTo(new DoubleValue("key5", 1.23)); // 创建DoubleValue对象

    assertThat(key2.size()).isEqualTo(3); // 代码行
    assertThat(key2.getColumnName(0)).isEqualTo("key3"); // 代码行
    assertThat(key2.getBigIntValue(0)).isEqualTo(1234L); // 代码行
    assertThat(key2.getColumnName(1)).isEqualTo("key4"); // 代码行
    assertThat(key2.getFloatValue(1)).isEqualTo(4.56f); // 代码行
    assertThat(key2.getColumnName(2)).isEqualTo("key5"); // 代码行
    assertThat(key2.getDoubleValue(2)).isEqualTo(1.23); // 代码行

    List<Value<?>> values3 = key3.get(); // 获取Optional对象中的值
    assertThat(values3.size()).isEqualTo(4); // 代码行
    assertThat(values3.get(0)).isEqualTo(new TextValue("key6", "string_key")); // 创建TextValue对象
    assertThat(values3.get(1)) // 代码行
        .isEqualTo(new BlobValue("key7", "blob_key".getBytes(StandardCharsets.UTF_8))); // 创建BlobValue对象
    assertThat(values3.get(2)) // 代码行
        .isEqualTo( // 代码行
            new BlobValue("key8", ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8)))); // 将字节数组包装为ByteBuffer
    assertThat(values3.get(3)).isEqualTo(new IntValue("key9", 2468)); // 创建IntValue对象

    assertThat(key3.size()).isEqualTo(4); // 代码行
    assertThat(key3.getColumnName(0)).isEqualTo("key6"); // 代码行
    assertThat(key3.getTextValue(0)).isEqualTo("string_key"); // 代码行
    assertThat(key3.getColumnName(1)).isEqualTo("key7"); // 代码行
    assertThat(key3.getBlobValue(1)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsByteBuffer(1)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsBytes(1)).isEqualTo("blob_key".getBytes(StandardCharsets.UTF_8)); // 代码行
    assertThat(key3.getColumnName(2)).isEqualTo("key8"); // 代码行
    assertThat(key3.getBlobValue(2)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsByteBuffer(2)) // 代码行
        .isEqualTo(ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key3.getBlobValueAsBytes(2)).isEqualTo("blob_key2".getBytes(StandardCharsets.UTF_8)); // 代码行
    assertThat(key3.getColumnName(3)).isEqualTo("key9"); // 代码行
    assertThat(key3.getIntValue(3)).isEqualTo(2468); // 代码行

    List<Value<?>> values4 = key4.get(); // 获取Optional对象中的值
    assertThat(values4.size()).isEqualTo(5); // 代码行
    assertThat(values4.get(0)).isEqualTo(new BooleanValue("key1", true)); // 创建BooleanValue对象
    assertThat(values4.get(1)).isEqualTo(new IntValue("key2", 5678)); // 创建IntValue对象
    assertThat(values4.get(2)).isEqualTo(new BigIntValue("key3", 1234L)); // 创建BigIntValue对象
    assertThat(values4.get(3)).isEqualTo(new FloatValue("key4", 4.56f)); // 创建FloatValue对象
    assertThat(values4.get(4)).isEqualTo(new DoubleValue("key5", 1.23)); // 创建DoubleValue对象

    assertThat(key4.size()).isEqualTo(5); // 代码行
    assertThat(key1.getColumnName(0)).isEqualTo("key1"); // 代码行
    assertThat(key1.getBooleanValue(0)).isEqualTo(true); // 代码行
    assertThat(key1.getColumnName(1)).isEqualTo("key2"); // 代码行
    assertThat(key1.getIntValue(1)).isEqualTo(5678); // 代码行
    assertThat(key4.getColumnName(2)).isEqualTo("key3"); // 代码行
    assertThat(key4.getBigIntValue(2)).isEqualTo(1234L); // 代码行
    assertThat(key4.getColumnName(3)).isEqualTo("key4"); // 代码行
    assertThat(key4.getFloatValue(3)).isEqualTo(4.56f); // 代码行
    assertThat(key4.getColumnName(4)).isEqualTo("key5"); // 代码行
    assertThat(key4.getDoubleValue(4)).isEqualTo(1.23); // 代码行

    List<Column<?>> columns5 = key5.getColumns(); // 代码行
    assertThat(columns5.size()).isEqualTo(5); // 代码行
    assertThat(columns5.get(0)).isEqualTo(DateColumn.of("key1", ANY_DATE)); // 创建DateColumn对象
    assertThat(columns5.get(1)).isEqualTo(TimeColumn.of("key2", ANY_TIME)); // 创建TimeColumn对象
    assertThat(columns5.get(2)).isEqualTo(TimestampColumn.of("key3", ANY_TIMESTAMP)); // 创建TimestampColumn对象
    assertThat(columns5.get(3)).isEqualTo(TimestampTZColumn.of("key4", ANY_TIMESTAMPTZ)); // 创建TimestampTZColumn对象
    assertThat(columns5.get(4)).isEqualTo(DoubleColumn.of("key5", 1.23)); // 创建DoubleColumn对象

    assertThat(key5.size()).isEqualTo(5); // 代码行
    assertThat(key5.getColumnName(0)).isEqualTo("key1"); // 代码行
    assertThat(key5.getDateValue(0)).isEqualTo(ANY_DATE); // 代码行
    assertThat(key5.getColumnName(1)).isEqualTo("key2"); // 代码行
    assertThat(key5.getTimeValue(1)).isEqualTo(ANY_TIME); // 代码行
    assertThat(key5.getColumnName(2)).isEqualTo("key3"); // 代码行
    assertThat(key5.getTimestampValue(2)).isEqualTo(ANY_TIMESTAMP); // 代码行
    assertThat(key5.getColumnName(3)).isEqualTo("key4"); // 代码行
    assertThat(key5.getTimestampTZValue(3)).isEqualTo(ANY_TIMESTAMPTZ); // 代码行
    assertThat(key5.getColumnName(4)).isEqualTo("key5"); // 代码行
    assertThat(key5.getDoubleValue(4)).isEqualTo(1.23); // 代码行
  }

  @Test // 标记该方法为JUnit测试方法
  public void get_ProperKeysGivenInFactoryMethod_ShouldReturnWhatsSet() { // 测试工厂方法，验证能正确返回设置的值
    // Arrange // 准备测试数据和环境
    Key key = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 使用工厂方法创建Key对象

    // Act // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表

    // Assert // 验证测试结果是否符合预期
    assertThat(values) // 代码行
        .isEqualTo( // 代码行
            Arrays.asList( // 创建包含多个Value对象的列表
                new TextValue(ANY_NAME_1, ANY_TEXT_1), new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 创建TextValue对象
  }

  @Test // 标记该方法为JUnit测试方法
  public void get_ProperKeysGivenInBuilder_ShouldReturnWhatsSet() { // 测试工厂方法，验证能正确返回设置的值
    // Arrange // 准备测试数据和环境
    Key key = // 代码行
        Key.newBuilder() // 创建Key.Builder对象
            .addBoolean("key1", true) // 向Builder添加布尔值
            .addInt("key2", 5678) // 向Builder添加整数值
            .addBigInt("key3", 1234L) // 向Builder添加长整数值
            .addFloat("key4", 4.56f) // 向Builder添加浮点值
            .addDouble("key5", 1.23) // 向Builder添加双精度浮点值
            .addText("key6", "string_key") // 向Builder添加文本值
            .addBlob("key7", "blob_key".getBytes(StandardCharsets.UTF_8)) // 向Builder添加二进制大对象值
            .addBlob("key8", ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8))) // 向Builder添加二进制大对象值
            .add(new IntValue("key9", 1357)) // 向Builder添加Value对象
            .addAll(Arrays.asList(new IntValue("key10", 2468), new BigIntValue("key11", 1111L))) // 向Builder添加Value对象列表
            .build(); // 构建Key对象

    // Act Assert // 执行被测试的操作
    List<Value<?>> values = key.get(); // 获取Key对象中的值列表
    assertThat(values.size()).isEqualTo(11); // 验证值列表的大小是否符合预期
    assertThat(values.get(0)).isEqualTo(new BooleanValue("key1", true)); // 验证指定索引的值是否符合预期
    assertThat(values.get(1)).isEqualTo(new IntValue("key2", 5678)); // 验证指定索引的值是否符合预期
    assertThat(values.get(2)).isEqualTo(new BigIntValue("key3", 1234L)); // 验证指定索引的值是否符合预期
    assertThat(values.get(3)).isEqualTo(new FloatValue("key4", 4.56f)); // 验证指定索引的值是否符合预期
    assertThat(values.get(4)).isEqualTo(new DoubleValue("key5", 1.23)); // 验证指定索引的值是否符合预期
    assertThat(values.get(5)).isEqualTo(new TextValue("key6", "string_key")); // 验证指定索引的值是否符合预期
    assertThat(values.get(6)) // 验证指定索引的值是否符合预期
        .isEqualTo(new BlobValue("key7", "blob_key".getBytes(StandardCharsets.UTF_8))); // 创建BlobValue对象
    assertThat(values.get(7)) // 验证指定索引的值是否符合预期
        .isEqualTo( // 代码行
            new BlobValue("key8", ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8)))); // 将字节数组包装为ByteBuffer
    assertThat(values.get(8)).isEqualTo(new IntValue("key9", 1357)); // 验证指定索引的值是否符合预期
    assertThat(values.get(9)).isEqualTo(new IntValue("key10", 2468)); // 验证指定索引的值是否符合预期
    assertThat(values.get(10)).isEqualTo(new BigIntValue("key11", 1111L)); // 验证指定索引的值是否符合预期

    assertThat(key.size()).isEqualTo(11); // 验证Key的大小是否符合预期
    assertThat(key.getColumnName(0)).isEqualTo("key1"); // 验证指定索引的列名是否符合预期
    assertThat(key.getBooleanValue(0)).isEqualTo(true); // 验证指定索引的布尔值是否符合预期
    assertThat(key.getColumnName(1)).isEqualTo("key2"); // 验证指定索引的列名是否符合预期
    assertThat(key.getIntValue(1)).isEqualTo(5678); // 验证指定索引的整数值是否符合预期
    assertThat(key.getColumnName(2)).isEqualTo("key3"); // 验证指定索引的列名是否符合预期
    assertThat(key.getBigIntValue(2)).isEqualTo(1234L); // 验证指定索引的长整数值是否符合预期
    assertThat(key.getColumnName(3)).isEqualTo("key4"); // 验证指定索引的列名是否符合预期
    assertThat(key.getFloatValue(3)).isEqualTo(4.56f); // 验证指定索引的浮点值是否符合预期
    assertThat(key.getColumnName(4)).isEqualTo("key5"); // 验证指定索引的列名是否符合预期
    assertThat(key.getDoubleValue(4)).isEqualTo(1.23); // 验证指定索引的双精度浮点值是否符合预期
    assertThat(key.getColumnName(5)).isEqualTo("key6"); // 验证指定索引的列名是否符合预期
    assertThat(key.getTextValue(5)).isEqualTo("string_key"); // 验证指定索引的文本值是否符合预期
    assertThat(key.getColumnName(6)).isEqualTo("key7"); // 验证指定索引的列名是否符合预期
    assertThat(key.getBlobValue(6)) // 验证指定索引的二进制大对象值是否符合预期
        .isEqualTo(ByteBuffer.wrap("blob_key".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key.getBlobValueAsByteBuffer(6)) // 验证指定索引的二进制大对象值（ByteBuffer形式）是否符合预期
        .isEqualTo(ByteBuffer.wrap("blob_key".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key.getBlobValueAsBytes(6)).isEqualTo("blob_key".getBytes(StandardCharsets.UTF_8)); // 验证指定索引的二进制大对象值（字节数组形式）是否符合预期
    assertThat(key.getColumnName(7)).isEqualTo("key8"); // 验证指定索引的列名是否符合预期
    assertThat(key.getBlobValue(7)) // 验证指定索引的二进制大对象值是否符合预期
        .isEqualTo(ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key.getBlobValueAsByteBuffer(7)) // 验证指定索引的二进制大对象值（ByteBuffer形式）是否符合预期
        .isEqualTo(ByteBuffer.wrap("blob_key2".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(key.getBlobValueAsBytes(7)).isEqualTo("blob_key2".getBytes(StandardCharsets.UTF_8)); // 验证指定索引的二进制大对象值（字节数组形式）是否符合预期
    assertThat(key.getColumnName(8)).isEqualTo("key9"); // 验证指定索引的列名是否符合预期
    assertThat(key.getIntValue(8)).isEqualTo(1357); // 验证指定索引的整数值是否符合预期
    assertThat(key.getColumnName(9)).isEqualTo("key10"); // 验证指定索引的列名是否符合预期
    assertThat(key.getIntValue(9)).isEqualTo(2468); // 验证指定索引的整数值是否符合预期
    assertThat(key.getColumnName(10)).isEqualTo("key11"); // 验证指定索引的列名是否符合预期
    assertThat(key.getBigIntValue(10)).isEqualTo(1111L); // 验证指定索引的长整数值是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void getColumns_ProperKeysGivenInBuilder_ShouldReturnWhatsSet() { // 测试工厂方法，验证能正确返回设置的值
    // Arrange // 准备测试数据和环境
    Key key = // 代码行
        Key.newBuilder() // 创建Key.Builder对象
            .add(BooleanColumn.of("key1", true)) // 向Builder添加Value对象
            .add(IntColumn.of("key2", 5678)) // 向Builder添加Value对象
            .add(BigIntColumn.of("key3", 1234L)) // 向Builder添加Value对象
            .add(FloatColumn.of("key4", 4.56f)) // 向Builder添加Value对象
            .add(DoubleColumn.of("key5", 1.23)) // 向Builder添加Value对象
            .add(TextColumn.of("key6", "string_key")) // 向Builder添加Value对象
            .add(BlobColumn.of("key7", "blob_key".getBytes(StandardCharsets.UTF_8))) // 向Builder添加Value对象
            .addTimestampTZ("key8", ANY_TIMESTAMPTZ) // 向Builder添加时区时间戳值
            .addTime("key9", ANY_TIME) // 向Builder添加时间值
            .addDate("key10", ANY_DATE) // 向Builder添加日期值
            .addTimestamp("key11", ANY_TIMESTAMP) // 向Builder添加时间戳值
            .build(); // 构建Key对象

    // Act // 执行被测试的操作
    List<Column<?>> columns = key.getColumns(); // 获取Key对象中的列列表

    // Assert // 验证测试结果是否符合预期
    assertThat(columns.size()).isEqualTo(11); // 验证列列表的大小是否符合预期
    assertThat(columns.get(0).getName()).isEqualTo("key1"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(0).getBooleanValue()).isEqualTo(true); // 验证指定索引的列是否符合预期
    assertThat(columns.get(1).getName()).isEqualTo("key2"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(1).getIntValue()).isEqualTo(5678); // 验证指定索引的列是否符合预期
    assertThat(columns.get(2).getName()).isEqualTo("key3"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(2).getBigIntValue()).isEqualTo(1234L); // 验证指定索引的列是否符合预期
    assertThat(columns.get(3).getName()).isEqualTo("key4"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(3).getFloatValue()).isEqualTo(4.56f); // 验证指定索引的列是否符合预期
    assertThat(columns.get(4).getName()).isEqualTo("key5"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(4).getDoubleValue()).isEqualTo(1.23); // 验证指定索引的列是否符合预期
    assertThat(columns.get(5).getName()).isEqualTo("key6"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(5).getTextValue()).isEqualTo("string_key"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(6).getName()).isEqualTo("key7"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(6).getBlobValue()) // 验证指定索引的列是否符合预期
        .isEqualTo(ByteBuffer.wrap("blob_key".getBytes(StandardCharsets.UTF_8))); // 将字节数组包装为ByteBuffer
    assertThat(columns.get(7).getName()).isEqualTo("key8"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(7).getTimestampTZValue()).isEqualTo(ANY_TIMESTAMPTZ); // 验证指定索引的列是否符合预期
    assertThat(columns.get(8).getName()).isEqualTo("key9"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(8).getTimeValue()).isEqualTo(ANY_TIME); // 验证指定索引的列是否符合预期
    assertThat(columns.get(9).getName()).isEqualTo("key10"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(9).getDateValue()).isEqualTo(ANY_DATE); // 验证指定索引的列是否符合预期
    assertThat(columns.get(10).getName()).isEqualTo("key11"); // 验证指定索引的列是否符合预期
    assertThat(columns.get(10).getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证指定索引的列是否符合预期
  }

  @Test // 标记该方法为JUnit测试方法
  public void equals_DifferentObjectsSameValuesGiven_ShouldReturnTrue() { // 测试equals方法，验证不同对象但值相同时应返回true
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 代码行
    Key anotherKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 代码行

    // Act // 执行被测试的操作
    boolean result = oneKey.equals(anotherKey); // 调用equals方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(result).isTrue(); // 验证比较结果为true
  }

  @Test // 标记该方法为JUnit测试方法
  public void equals_SameObjectsGiven_ShouldReturnTrue() { // 测试equals方法，验证同一对象比较应返回true
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 代码行

    // Act // 执行被测试的操作
    @SuppressWarnings("SelfEquals") // 代码行
    boolean result = oneKey.equals(oneKey); // 代码行

    // Assert // 验证测试结果是否符合预期
    assertThat(result).isTrue(); // 验证比较结果为true
  }

  @Test // 标记该方法为JUnit测试方法
  public void equals_DifferentObjectsDifferentValuesGiven_ShouldReturnFalse() { // 测试equals方法，验证不同对象且值不同时应返回false
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 代码行
    Key anotherKey = Key.of(ANY_NAME_3, ANY_TEXT_3, ANY_NAME_4, ANY_TEXT_4); // 代码行

    // Act // 执行被测试的操作
    boolean result = oneKey.equals(anotherKey); // 调用equals方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(result).isFalse(); // 验证比较结果为false
  }

  @Test // 标记该方法为JUnit测试方法
  public void equals_DifferentTypesSameValuesGiven_ShouldReturnFalse() { // 测试equals方法，验证不同类型但值相同时应返回false
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 代码行
    Key anotherKey = // 代码行
        Key.of( // 代码行
            ANY_NAME_1, // 代码行
            ANY_TEXT_1.getBytes(StandardCharsets.UTF_8), // 代码行
            ANY_NAME_2, // 代码行
            ANY_TEXT_2.getBytes(StandardCharsets.UTF_8)); // 代码行

    // Act // 执行被测试的操作
    boolean result = oneKey.equals(anotherKey); // 调用equals方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(result).isFalse(); // 验证比较结果为false
  }

  @Test // 标记该方法为JUnit测试方法
  public void compareTo_ThisTextBiggerThanGiven_ShouldReturnPositive() { // 测试compareTo方法，验证当前文本值大于给定值时应返回正数
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_3, ANY_TEXT_3, ANY_NAME_4, ANY_TEXT_4); // 代码行
    Key anotherKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 代码行

    // Act // 执行被测试的操作
    int actual = oneKey.compareTo(anotherKey); // 调用compareTo方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(actual > 0).isTrue(); // 验证比较结果为正数
  }

  @Test // 标记该方法为JUnit测试方法
  public void compareTo_ThisNumberBiggerThanGiven_ShouldReturnPositive() { // 测试compareTo方法，验证当前数值大于给定值时应返回正数
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_INT_1, ANY_NAME_2, ANY_INT_2); // 代码行
    Key anotherKey = Key.of(ANY_NAME_1, ANY_INT_1, ANY_NAME_2, ANY_INT_1); // 代码行

    // Act // 执行被测试的操作
    int actual = oneKey.compareTo(anotherKey); // 调用compareTo方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(actual > 0).isTrue(); // 验证比较结果为正数
  }

  @Test // 标记该方法为JUnit测试方法
  public void compareTo_ThisEqualsToGiven_ShouldReturnZero() { // 测试compareTo方法，验证当前值等于给定值时应返回0
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_INT_2); // 代码行
    Key anotherKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_INT_2); // 代码行

    // Act // 执行被测试的操作
    int actual = oneKey.compareTo(anotherKey); // 调用compareTo方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(actual == 0).isTrue(); // 验证比较结果为0
  }

  @Test // 标记该方法为JUnit测试方法
  public void compareTo_ThisTextSmallerThanGiven_ShouldReturnNegative() { // 测试compareTo方法，验证当前文本值小于给定值时应返回负数
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 代码行
    Key anotherKey = Key.of(ANY_NAME_3, ANY_TEXT_3, ANY_NAME_4, ANY_TEXT_4); // 代码行

    // Act // 执行被测试的操作
    int actual = oneKey.compareTo(anotherKey); // 调用compareTo方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(actual < 0).isTrue(); // 验证比较结果为负数
  }

  @Test // 标记该方法为JUnit测试方法
  public void compareTo_ThisNumberSmallerThanGiven_ShouldReturnNegative() { // 测试compareTo方法，验证当前数值小于给定值时应返回负数
    // Arrange // 准备测试数据和环境
    Key oneKey = Key.of(ANY_NAME_1, ANY_INT_1, ANY_NAME_2, ANY_INT_1); // 代码行
    Key anotherKey = Key.of(ANY_NAME_1, ANY_INT_1, ANY_NAME_2, ANY_INT_2); // 代码行

    // Act // 执行被测试的操作
    int actual = oneKey.compareTo(anotherKey); // 调用compareTo方法比较两个Key对象

    // Assert // 验证测试结果是否符合预期
    assertThat(actual < 0).isTrue(); // 验证比较结果为负数
  }

  @Test // 标记该方法为JUnit测试方法
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试构造方法，验证构造方法能正确创建Key对象并返回设置的值
    // Act Assert // 执行被测试的操作
    assertThatThrownBy(() -> new Key((List<Value<?>>) null)) // 验证执行代码时抛出预期的异常
        .isInstanceOf(NullPointerException.class); // 验证抛出的异常类型为NullPointerException
  }
}
