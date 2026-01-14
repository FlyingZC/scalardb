package com.scalar.db.storage.dynamo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockitoAnnotations;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public class ValueBinderTest { // 测试类：用于验证 ValueBinder 类的功能，ValueBinder 是 DynamoDB 存储实现中将 ScalarDB 的 Column 值绑定到 DynamoDB AttributeValue 的关键组件
  private static final String ANY_NAME = "name"; // 测试用的列名常量
  private static final boolean ANY_BOOL = true; // 测试用的布尔值常量
  private static final int ANY_INT = 1; // 测试用的整数值常量
  private static final long ANY_LONG = 1L; // 测试用的长整数值常量
  private static final float ANY_FLOAT = 1.0f; // 测试用的浮点数值常量
  private static final double ANY_DOUBLE = 1.0; // 测试用的双精度浮点数值常量
  private static final String ANY_STRING = "1"; // 测试用的字符串常量
  private static final LocalDate ANY_DATE = LocalDate.ofEpochDay(1); // 测试用的日期值常量
  private static final LocalTime ANY_TIME = LocalTime.ofSecondOfDay(1); // 测试用的时间值常量
  private static final LocalDateTime ANY_TIMESTAMP =
      LocalDateTime.of(LocalDate.ofEpochDay(1), LocalTime.ofSecondOfDay(1)); // 测试用的时间戳值常量
  private static final Instant ANY_TIMESTAMPTZ = Instant.ofEpochSecond(1); // 测试用的带时区时间戳值常量

  private ValueBinder binder; // 被测试的 ValueBinder 实例，用于将 Column 值绑定到 DynamoDB AttributeValue

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法
    MockitoAnnotations.openMocks(this).close(); // 初始化 Mockito 注解
    binder = new ValueBinder(":foo"); // 创建 ValueBinder 实例，使用 ":foo" 作为参数名前缀
  }

  @Test
  public void visit_BooleanColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 BooleanColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    BooleanColumn column = BooleanColumn.of(ANY_NAME, ANY_BOOL); // 准备测试数据：创建一个 BooleanColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 BooleanColumn
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果，获取参数名到 AttributeValue 的映射

    // Assert

    assertThat(values)
        .containsOnly(entry(":foo0", AttributeValue.builder().bool(ANY_BOOL).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为布尔类型的 AttributeValue
  }

  @Test
  public void visit_BooleanColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 BooleanColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    BooleanColumn column = BooleanColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 BooleanColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 BooleanColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_IntColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 IntColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    IntColumn column = IntColumn.of(ANY_NAME, ANY_INT); // 准备测试数据：创建一个 IntColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 IntColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(entry(":foo0", AttributeValue.builder().n(String.valueOf(ANY_INT)).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为字符串形式的数字 AttributeValue
  }

  @Test
  public void visit_IntColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 IntColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    IntColumn column = IntColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 IntColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 IntColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_BigIntColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 BigIntColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    BigIntColumn column = BigIntColumn.of(ANY_NAME, ANY_LONG); // 准备测试数据：创建一个 BigIntColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 BigIntColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(entry(":foo0", AttributeValue.builder().n(String.valueOf(ANY_LONG)).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为字符串形式的数字 AttributeValue
  }

  @Test
  public void visit_BigIntColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 BigIntColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    BigIntColumn column = BigIntColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 BigIntColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 BigIntColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_FloatColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 FloatColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    FloatColumn column = FloatColumn.of(ANY_NAME, ANY_FLOAT); // 准备测试数据：创建一个 FloatColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 FloatColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(":foo0", AttributeValue.builder().n(String.valueOf(ANY_FLOAT)).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为字符串形式的浮点数 AttributeValue
  }

  @Test
  public void visit_FloatColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 FloatColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    FloatColumn column = FloatColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 FloatColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 FloatColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_DoubleColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 DoubleColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    DoubleColumn column = DoubleColumn.of(ANY_NAME, ANY_DOUBLE); // 准备测试数据：创建一个 DoubleColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 DoubleColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(":foo0", AttributeValue.builder().n(String.valueOf(ANY_DOUBLE)).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为字符串形式的双精度浮点数 AttributeValue
  }

  @Test
  public void visit_DoubleColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 DoubleColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    DoubleColumn column = DoubleColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 DoubleColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 DoubleColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_TextColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 TextColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    TextColumn column = TextColumn.of(ANY_NAME, ANY_STRING); // 准备测试数据：创建一个 TextColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TextColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().s(ANY_STRING).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为字符串类型的 AttributeValue
  }

  @Test
  public void visit_TextColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 TextColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    TextColumn column = TextColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 TextColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TextColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_BlobColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 BlobColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    BlobColumn column = BlobColumn.of(ANY_NAME, ANY_STRING.getBytes(StandardCharsets.UTF_8)); // 准备测试数据：创建一个 BlobColumn 对象，包含字节数组

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 BlobColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(
                ":foo0",
                AttributeValue.builder()
                    .b(SdkBytes.fromByteArray(ANY_STRING.getBytes(StandardCharsets.UTF_8))) // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为二进制类型的 AttributeValue
                    .build()));
  }

  @Test
  public void visit_BlobColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 BlobColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    BlobColumn column = BlobColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 BlobColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 BlobColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_DateColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 DateColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    DateColumn column = DateColumn.of(ANY_NAME, ANY_DATE); // 准备测试数据：创建一个 DateColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 DateColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(
                ":foo0",
                AttributeValue.builder()
                    .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为编码后的日期字符串 AttributeValue
                    .build()));
  }

  @Test
  public void visit_DateColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 DateColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    DateColumn column = DateColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 DateColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 DateColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_TimeColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 TimeColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    TimeColumn column = TimeColumn.of(ANY_NAME, ANY_TIME); // 准备测试数据：创建一个 TimeColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TimeColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(
                ":foo0",
                AttributeValue.builder()
                    .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为编码后的时间字符串 AttributeValue
                    .build()));
  }

  @Test
  public void visit_TimeColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 TimeColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    TimeColumn column = TimeColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 TimeColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TimeColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_TimestampColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 TimestampColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    TimestampColumn column = TimestampColumn.of(ANY_NAME, ANY_TIMESTAMP); // 准备测试数据：创建一个 TimestampColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TimestampColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(
                ":foo0",
                AttributeValue.builder()
                    .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为编码后的时间戳字符串 AttributeValue
                    .build()));
  }

  @Test
  public void visit_TimestampColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 TimestampColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    TimestampColumn column = TimestampColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 TimestampColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TimestampColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_TimestampTZColumn_ShouldBindAttributeValue() { // 测试方法：验证访问 TimestampTZColumn 时能正确绑定到 DynamoDB AttributeValue
    // Arrange
    TimestampTZColumn column = TimestampTZColumn.of(ANY_NAME, ANY_TIMESTAMPTZ); // 准备测试数据：创建一个 TimestampTZColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TimestampTZColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(
                ":foo0",
                AttributeValue.builder()
                    .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为编码后的带时区时间戳字符串 AttributeValue
                    .build()));
  }

  @Test
  public void visit_TimestampTZColumnWithNullValue_ShouldBindNullAttributeValue() { // 测试方法：验证访问值为 null 的 TimestampTZColumn 时能正确绑定到 DynamoDB NULL AttributeValue
    // Arrange
    TimestampTZColumn column = TimestampTZColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 TimestampTZColumn 对象

    // Act
    column.accept(binder); // 执行测试：让 ValueBinder 访问这个 TimestampTZColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values).containsOnly(entry(":foo0", AttributeValue.builder().nul(true).build())); // 断言：验证绑定结果只包含一个条目，键为 ":foo0"，值为 NULL 类型的 AttributeValue
  }

  @Test
  public void visit_SeveralColumns_ShouldBindAllColumnsCorrectly() { // 测试方法：验证访问多个不同类型的 Column 时能正确绑定所有列到 DynamoDB AttributeValue
    // Arrange
    TimestampTZColumn timestampTZColumn = TimestampTZColumn.of(ANY_NAME, ANY_TIMESTAMPTZ); // 准备测试数据：创建多个不同类型的 Column 对象
    BooleanColumn booleanColumn = BooleanColumn.of(ANY_NAME, ANY_BOOL); // 准备测试数据：创建一个 BooleanColumn 对象
    FloatColumn floatColumn = FloatColumn.ofNull(ANY_NAME); // 准备测试数据：创建一个值为 null 的 FloatColumn 对象
    BigIntColumn bigIntColumn = BigIntColumn.of(ANY_NAME, ANY_LONG); // 准备测试数据：创建一个 BigIntColumn 对象

    // Act
    timestampTZColumn.accept(binder); // 执行测试：让 ValueBinder 访问 TimestampTZColumn
    booleanColumn.accept(binder); // 执行测试：让 ValueBinder 访问 BooleanColumn
    floatColumn.accept(binder); // 执行测试：让 ValueBinder 访问 FloatColumn
    bigIntColumn.accept(binder); // 执行测试：让 ValueBinder 访问 BigIntColumn

    // Assert
    Map<String, AttributeValue> values = binder.build(); // 构建绑定结果
    assertThat(values)
        .containsOnly(
            entry(
                ":foo0",
                AttributeValue.builder()
                    .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(timestampTZColumn))) // 断言：验证绑定结果包含所有四个条目，每个条目对应一个 Column，参数名依次递增
                    .build()),
            entry(":foo1", AttributeValue.builder().bool(ANY_BOOL).build()), // 断言：验证第二个条目是布尔值
            entry(":foo2", AttributeValue.builder().nul(true).build()), // 断言：验证第三个条目是 NULL 值
            entry(":foo3", AttributeValue.builder().n(String.valueOf(ANY_LONG)).build())); // 断言：验证第四个条目是长整数值
  }
}
