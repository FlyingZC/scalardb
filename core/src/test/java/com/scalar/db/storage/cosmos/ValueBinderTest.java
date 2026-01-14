package com.scalar.db.storage.cosmos;

import static org.mockito.Mockito.verify;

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
import java.util.Base64;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class ValueBinderTest { // ValueBinder测试类，用于验证ValueBinder访问者模式能否正确处理各种ScalarDB Column类型并将其转换为Cosmos DB兼容的对象

  private static final String ANY_NAME = "name"; // 测试用的列名常量，用于创建Column对象
  private static final boolean ANY_BOOL = true; // 测试用的布尔值常量
  private static final int ANY_INT = 1; // 测试用的整数值常量
  private static final long ANY_LONG = 1L; // 测试用的长整数值常量
  private static final float ANY_FLOAT = 1.0f; // 测试用的浮点数值常量
  private static final double ANY_DOUBLE = 1.0; // 测试用的双精度浮点数值常量
  private static final String ANY_STRING = "1"; // 测试用的字符串常量
  private static final LocalDate ANY_DATE = LocalDate.ofEpochDay(1); // 测试用的日期常量，使用纪元日1
  private static final LocalTime ANY_TIME = LocalTime.ofSecondOfDay(1); // 测试用的时间常量，使用秒数1
  private static final LocalDateTime ANY_TIMESTAMP = // 测试用的时间戳常量，组合日期和时间
      LocalDateTime.of(LocalDate.ofEpochDay(1), LocalTime.ofSecondOfDay(1));
  private static final Instant ANY_TIMESTAMPTZ = Instant.ofEpochSecond(1); // 测试用的带时区时间戳常量，使用纪元秒1

  @Mock private Consumer<Object> consumer; // Mock的Consumer对象，用于接收ValueBinder转换后的值并验证其正确性

  private ValueBinder binder; // 被测试的ValueBinder实例，负责将ScalarDB Column转换为Cosmos DB对象

  @BeforeEach // 在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 初始化测试环境，创建Mock对象和ValueBinder实例
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建@Mock标注的字段实例
    binder = new ValueBinder(); // 创建ValueBinder实例
    binder.set(consumer); // 设置ValueBinder的Consumer回调，用于接收转换后的值
  }

  @Test // 标注为JUnit测试方法
  public void visit_BooleanColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理BooleanColumn类型
    // Arrange
    BooleanColumn column = BooleanColumn.of(ANY_NAME, ANY_BOOL); // 创建一个包含布尔值的BooleanColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个BooleanColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(ANY_BOOL); // 验证Consumer是否接收到了正确的布尔值
  }

  @Test // 标注为JUnit测试方法
  public void visit_IntColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理IntColumn类型
    // Arrange
    IntColumn column = IntColumn.of(ANY_NAME, ANY_INT); // 创建一个包含整数值的IntColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个IntColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(ANY_INT); // 验证Consumer是否接收到了正确的整数值
  }

  @Test // 标注为JUnit测试方法
  public void visit_BigIntColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理BigIntColumn类型
    // Arrange
    BigIntColumn column = BigIntColumn.of(ANY_NAME, ANY_LONG); // 创建一个包含长整数值的BigIntColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个BigIntColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(ANY_LONG); // 验证Consumer是否接收到了正确的长整数值
  }

  @Test // 标注为JUnit测试方法
  public void visit_FloatColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理FloatColumn类型
    // Arrange
    FloatColumn column = FloatColumn.of(ANY_NAME, ANY_FLOAT); // 创建一个包含浮点数值的FloatColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个FloatColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(ANY_FLOAT); // 验证Consumer是否接收到了正确的浮点数值
  }

  @Test // 标注为JUnit测试方法
  public void visit_DoubleColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理DoubleColumn类型
    // Arrange
    DoubleColumn column = DoubleColumn.of(ANY_NAME, ANY_DOUBLE); // 创建一个包含双精度浮点数值的DoubleColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个DoubleColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(ANY_DOUBLE); // 验证Consumer是否接收到了正确的双精度浮点数值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TextColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理TextColumn类型
    // Arrange
    TextColumn column = TextColumn.of(ANY_NAME, ANY_STRING); // 创建一个包含字符串值的TextColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TextColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(ANY_STRING); // 验证Consumer是否接收到了正确的字符串值
  }

  @Test // 标注为JUnit测试方法
  public void visit_BlobColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理BlobColumn类型
    // Arrange
    BlobColumn column = BlobColumn.of(ANY_NAME, ANY_STRING.getBytes(StandardCharsets.UTF_8)); // 创建一个包含二进制数据的BlobColumn对象，将字符串转换为字节数组

    // Act
    column.accept(binder); // 让ValueBinder访问这个BlobColumn，触发值转换逻辑

    // Assert
    verify(consumer) // 验证Consumer是否接收到了正确处理后的值
        .accept(Base64.getEncoder().encodeToString(ANY_STRING.getBytes(StandardCharsets.UTF_8))); // 验证BlobColumn的字节数组是否被正确编码为Base64字符串
  }

  @Test // 标注为JUnit测试方法
  public void visit_DateColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理DateColumn类型
    // Arrange
    DateColumn column = DateColumn.of(ANY_NAME, ANY_DATE); // 创建一个包含日期值的DateColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个DateColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(TimeRelatedColumnEncodingUtils.encode(column)); // 验证Consumer是否接收到了经过TimeRelatedColumnEncodingUtils编码后的日期值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TimeColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理TimeColumn类型
    // Arrange
    TimeColumn column = TimeColumn.of(ANY_NAME, ANY_TIME); // 创建一个包含时间值的TimeColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TimeColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(TimeRelatedColumnEncodingUtils.encode(column)); // 验证Consumer是否接收到了经过TimeRelatedColumnEncodingUtils编码后的时间值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TimestampColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理TimestampColumn类型
    // Arrange
    TimestampColumn column = TimestampColumn.of(ANY_NAME, ANY_TIMESTAMP); // 创建一个包含时间戳值的TimestampColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TimestampColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(TimeRelatedColumnEncodingUtils.encode(column)); // 验证Consumer是否接收到了经过TimeRelatedColumnEncodingUtils编码后的时间戳值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TimestampTZColumn_ShouldCallAccept() { // 测试ValueBinder能否正确处理TimestampTZColumn类型
    // Arrange
    TimestampTZColumn column = TimestampTZColumn.of(ANY_NAME, ANY_TIMESTAMPTZ); // 创建一个包含带时区时间戳值的TimestampTZColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TimestampTZColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(TimeRelatedColumnEncodingUtils.encode(column)); // 验证Consumer是否接收到了经过TimeRelatedColumnEncodingUtils编码后的带时区时间戳值
  }

  @Test // 标注为JUnit测试方法
  public void visit_BooleanColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的BooleanColumn
    // Arrange
    BooleanColumn column = BooleanColumn.ofNull(ANY_NAME); // 创建一个值为null的BooleanColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个BooleanColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_IntColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的IntColumn
    // Arrange
    IntColumn column = IntColumn.ofNull(ANY_NAME); // 创建一个值为null的IntColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个IntColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_BigIntColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的BigIntColumn
    // Arrange
    BigIntColumn column = BigIntColumn.ofNull(ANY_NAME); // 创建一个值为null的BigIntColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个BigIntColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_FloatColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的FloatColumn
    // Arrange
    FloatColumn column = FloatColumn.ofNull(ANY_NAME); // 创建一个值为null的FloatColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个FloatColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_DoubleColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的DoubleColumn
    // Arrange
    DoubleColumn column = DoubleColumn.ofNull(ANY_NAME); // 创建一个值为null的DoubleColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个DoubleColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TextColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的TextColumn
    // Arrange
    TextColumn column = TextColumn.ofNull(ANY_NAME); // 创建一个值为null的TextColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TextColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_BlobColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的BlobColumn
    // Arrange
    BlobColumn column = BlobColumn.ofNull(ANY_NAME); // 创建一个值为null的BlobColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个BlobColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_DateColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的DateColumn
    // Arrange
    DateColumn column = DateColumn.ofNull(ANY_NAME); // 创建一个值为null的DateColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个DateColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TimeColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的TimeColumn
    // Arrange
    TimeColumn column = TimeColumn.ofNull(ANY_NAME); // 创建一个值为null的TimeColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TimeColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TimestampColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的TimestampColumn
    // Arrange
    TimestampColumn column = TimestampColumn.ofNull(ANY_NAME); // 创建一个值为null的TimestampColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TimestampColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }

  @Test // 标注为JUnit测试方法
  public void visit_TimestampTZColumnWithNullValue_ShouldCallAcceptWithNull() { // 测试ValueBinder能否正确处理值为null的TimestampTZColumn
    // Arrange
    TimestampTZColumn column = TimestampTZColumn.ofNull(ANY_NAME); // 创建一个值为null的TimestampTZColumn对象

    // Act
    column.accept(binder); // 让ValueBinder访问这个TimestampTZColumn，触发值转换逻辑

    // Assert
    verify(consumer).accept(null); // 验证Consumer是否接收到了null值
  }
}