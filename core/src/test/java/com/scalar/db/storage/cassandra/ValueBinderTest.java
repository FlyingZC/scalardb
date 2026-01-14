package com.scalar.db.storage.cassandra;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

import com.datastax.driver.core.BoundStatement;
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
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class ValueBinderTest { // ValueBinder类的单元测试类，用于测试将ScalarDB的各种Column类型绑定到Cassandra的BoundStatement中的功能
  private static final String ANY_NAME = "name"; // 任意列名常量，用于测试中创建Column对象
  private static final boolean ANY_BOOL = true; // 任意布尔值常量，用于测试BooleanColumn
  private static final int ANY_INT = 1; // 任意整数值常量，用于测试IntColumn
  private static final long ANY_LONG = 1; // 任意长整数值常量，用于测试BigIntColumn
  private static final float ANY_FLOAT = 1.0f; // 任意浮点数值常量，用于测试FloatColumn
  private static final double ANY_DOUBLE = 1.0; // 任意双精度浮点数值常量，用于测试DoubleColumn
  private static final String ANY_STRING = "1"; // 任意字符串常量，用于测试TextColumn和BlobColumn
  private static final LocalDate ANY_DATE = LocalDate.ofEpochDay(1); // 任意日期常量，用于测试DateColumn
  private static final LocalTime ANY_TIME = LocalTime.ofSecondOfDay(1); // 任意时间常量，用于测试TimeColumn
  private static final LocalDateTime ANY_TIMESTAMP = // 任意时间戳常量，用于测试TimestampColumn
      LocalDateTime.of(LocalDate.ofEpochDay(1), LocalTime.ofSecondOfDay(1));
  private static final Instant ANY_TIMESTAMPTZ = Instant.ofEpochSecond(1); // 任意带时区时间戳常量，用于测试TimestampTZColumn

  @Mock private BoundStatement bound; // 使用Mockito模拟的Cassandra BoundStatement对象，用于验证绑定操作

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 打开Mockito注解处理器并自动关闭，初始化所有@Mock注解的字段
  }

  @Test
  public void visit_BooleanColumnAcceptCalled_ShouldCallSetBool() { // 测试方法：验证当访问BooleanColumn时，ValueBinder正确调用BoundStatement的setBool方法
    // Arrange
    BooleanColumn column = BooleanColumn.of(ANY_NAME, ANY_BOOL); // 准备阶段：创建一个BooleanColumn对象，包含任意名称和布尔值
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象，传入模拟的BoundStatement

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问，触发绑定操作

    // Assert
    verify(bound).setBool(0, ANY_BOOL); // 验证阶段：验证BoundStatement的setBool方法被调用，参数索引为0，值为ANY_BOOL
  }

  @Test
  public void visit_BooleanColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的BooleanColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    BooleanColumn column = BooleanColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的BooleanColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_IntColumnAcceptCalled_ShouldCallSetInt() { // 测试方法：验证当访问IntColumn时，ValueBinder正确调用BoundStatement的setInt方法
    // Arrange
    IntColumn column = IntColumn.of(ANY_NAME, ANY_INT); // 准备阶段：创建一个IntColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setInt(0, ANY_INT); // 验证阶段：验证BoundStatement的setInt方法被调用，参数索引为0，值为ANY_INT
  }

  @Test
  public void visit_IntColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的IntColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    IntColumn column = IntColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的IntColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_BigIntColumnAcceptCalled_ShouldCallSetLong() { // 测试方法：验证当访问BigIntColumn时，ValueBinder正确调用BoundStatement的setLong方法
    // Arrange
    BigIntColumn column = BigIntColumn.of(ANY_NAME, ANY_LONG); // 准备阶段：创建一个BigIntColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setLong(0, ANY_LONG); // 验证阶段：验证BoundStatement的setLong方法被调用，参数索引为0，值为ANY_LONG
  }

  @Test
  public void visit_BigIntColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的BigIntColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    BigIntColumn column = BigIntColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的BigIntColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_FloatColumnAcceptCalled_ShouldCallSetFloat() { // 测试方法：验证当访问FloatColumn时，ValueBinder正确调用BoundStatement的setFloat方法
    // Arrange
    FloatColumn column = FloatColumn.of(ANY_NAME, ANY_FLOAT); // 准备阶段：创建一个FloatColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setFloat(0, ANY_FLOAT); // 验证阶段：验证BoundStatement的setFloat方法被调用，参数索引为0，值为ANY_FLOAT
  }

  @Test
  public void visit_FloatColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的FloatColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    FloatColumn column = FloatColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的FloatColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_DoubleColumnAcceptCalled_ShouldCallSetDouble() { // 测试方法：验证当访问DoubleColumn时，ValueBinder正确调用BoundStatement的setDouble方法
    // Arrange
    DoubleColumn column = DoubleColumn.of(ANY_NAME, ANY_DOUBLE); // 准备阶段：创建一个DoubleColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setDouble(0, ANY_DOUBLE); // 验证阶段：验证BoundStatement的setDouble方法被调用，参数索引为0，值为ANY_DOUBLE
  }

  @Test
  public void visit_DoubleColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的DoubleColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    DoubleColumn column = DoubleColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的DoubleColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_TextColumnAcceptCalled_ShouldCallSetString() { // 测试方法：验证当访问TextColumn时，ValueBinder正确调用BoundStatement的setString方法
    // Arrange
    TextColumn column = TextColumn.of(ANY_NAME, ANY_STRING); // 准备阶段：创建一个TextColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setString(0, ANY_STRING); // 验证阶段：验证BoundStatement的setString方法被调用，参数索引为0，值为ANY_STRING
  }

  @Test
  public void visit_TextColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的TextColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    TextColumn column = TextColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的TextColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_BlobColumnAcceptCalled_ShouldCallSetString() { // 测试方法：验证当访问BlobColumn时，ValueBinder正确调用BoundStatement的setBytes方法
    // Arrange
    BlobColumn column = BlobColumn.of(ANY_NAME, ANY_STRING.getBytes(StandardCharsets.UTF_8)); // 准备阶段：创建一个BlobColumn对象，包含字符串的UTF-8字节数组
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound) // 验证阶段：验证BoundStatement的setBytes方法被调用，参数索引为0，值为ByteBuffer包装的字节数组
        .setBytes(
            0,
            (ByteBuffer)
                ByteBuffer.allocate(ANY_STRING.length()) // 分配指定长度的ByteBuffer
                    .put(ANY_STRING.getBytes(StandardCharsets.UTF_8)) // 将字节数组放入ByteBuffer
                    .flip()); // 翻转ByteBuffer，准备读取
  }

  @Test
  public void visit_BlobColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的BlobColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    BlobColumn column = BlobColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的BlobColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_DateColumnAcceptCalled_ShouldCallSetString() { // 测试方法：验证当访问DateColumn时，ValueBinder正确调用BoundStatement的setDate方法
    // Arrange
    DateColumn column = DateColumn.of(ANY_NAME, ANY_DATE); // 准备阶段：创建一个DateColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound) // 验证阶段：验证BoundStatement的setDate方法被调用，参数索引为0，值为Cassandra的LocalDate对象
        .setDate(
            0,
            com.datastax.driver.core.LocalDate.fromYearMonthDay( // 使用年月日创建Cassandra的LocalDate对象
                ANY_DATE.getYear(), ANY_DATE.getMonthValue(), ANY_DATE.getDayOfMonth()));
  }

  @Test
  public void visit_DateColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的DateColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    DateColumn column = DateColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的DateColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_TimeColumnAcceptCalled_ShouldCallSetString() { // 测试方法：验证当访问TimeColumn时，ValueBinder正确调用BoundStatement的setTime方法
    // Arrange
    TimeColumn column = TimeColumn.of(ANY_NAME, ANY_TIME); // 准备阶段：创建一个TimeColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setTime(0, ANY_TIME.toNanoOfDay()); // 验证阶段：验证BoundStatement的setTime方法被调用，参数索引为0，值为从午夜开始的纳秒数
  }

  @Test
  public void visit_TimeColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的TimeColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    TimeColumn column = TimeColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的TimeColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_TimestampColumnAcceptCalled_ShouldThrowUnsupportOperationException() { // 测试方法：验证当访问TimestampColumn时，ValueBinder抛出UnsupportedOperationException，因为Cassandra不支持LocalDateTime类型
    // Arrange
    TimestampColumn column = TimestampColumn.of(ANY_NAME, ANY_TIMESTAMP); // 准备阶段：创建一个TimestampColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act Assert
    assertThatThrownBy(() -> column.accept(binder)) // 执行并验证阶段：验证接受访问时抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void visit_TimestampColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的TimestampColumn时，ValueBinder也抛出UnsupportedOperationException
    // Arrange
    TimestampColumn column = TimestampColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的TimestampColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act Assert
    assertThatThrownBy(() -> column.accept(binder)) // 执行并验证阶段：验证接受访问时抛出UnsupportedOperationException异常
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  public void visit_TimestampTZAcceptCalled_ShouldCallSetString() { // 测试方法：验证当访问TimestampTZColumn时，ValueBinder正确调用BoundStatement的setTimestamp方法
    // Arrange
    TimestampTZColumn column = TimestampTZColumn.of(ANY_NAME, ANY_TIMESTAMPTZ); // 准备阶段：创建一个TimestampTZColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setTimestamp(0, Date.from(ANY_TIMESTAMPTZ)); // 验证阶段：验证BoundStatement的setTimestamp方法被调用，参数索引为0，值为Instant转换的Date对象
  }

  @Test
  public void visit_TimestampTZColumnWithNullValueAcceptCalled_ShouldCallSetToNull() { // 测试方法：验证当访问值为null的TimestampTZColumn时，ValueBinder正确调用BoundStatement的setToNull方法
    // Arrange
    TimestampTZColumn column = TimestampTZColumn.ofNull(ANY_NAME); // 准备阶段：创建一个值为null的TimestampTZColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column.accept(binder); // 执行阶段：让Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setToNull(0); // 验证阶段：验证BoundStatement的setToNull方法被调用，参数索引为0
  }

  @Test
  public void visit_AcceptCalledMultipleTimes_ShouldCallSetWithIncremented() { // 测试方法：验证当多次调用accept方法时，ValueBinder正确递增参数索引
    // Arrange
    TextColumn column1 = TextColumn.of(ANY_NAME, ANY_STRING); // 准备阶段：创建第一个TextColumn对象
    IntColumn column2 = IntColumn.of(ANY_NAME, ANY_INT); // 准备阶段：创建第二个IntColumn对象
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column1.accept(binder); // 执行阶段：让第一个Column对象接受ValueBinder的访问
    column2.accept(binder); // 执行阶段：让第二个Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setString(0, ANY_STRING); // 验证阶段：验证第一个参数索引为0，调用setString方法
    verify(bound).setInt(1, ANY_INT); // 验证阶段：验证第二个参数索引为1，调用setInt方法，索引已递增
  }

  @Test
  public void visit_AcceptCalledMultipleTimesWithNullValue_ShouldSetProperly() { // 测试方法：验证当多次调用accept方法包含null值时，ValueBinder正确处理所有参数
    // Arrange
    IntColumn column1 = IntColumn.of(ANY_NAME, ANY_INT); // 准备阶段：创建第一个IntColumn对象，有值
    BlobColumn column2 = BlobColumn.ofNull(ANY_NAME); // 准备阶段：创建第二个BlobColumn对象，值为null
    TextColumn column3 = TextColumn.ofNull(ANY_NAME); // 准备阶段：创建第三个TextColumn对象，值为null
    IntColumn column4 = IntColumn.of(ANY_NAME, ANY_INT); // 准备阶段：创建第四个IntColumn对象，有值
    ValueBinder binder = new ValueBinder(bound); // 准备阶段：创建ValueBinder对象

    // Act
    column1.accept(binder); // 执行阶段：让第一个Column对象接受ValueBinder的访问
    column2.accept(binder); // 执行阶段：让第二个Column对象接受ValueBinder的访问
    column3.accept(binder); // 执行阶段：让第三个Column对象接受ValueBinder的访问
    column4.accept(binder); // 执行阶段：让第四个Column对象接受ValueBinder的访问

    // Assert
    verify(bound).setInt(0, ANY_INT); // 验证阶段：验证第一个参数索引为0，调用setInt方法
    verify(bound).setToNull(1); // 验证阶段：验证第二个参数索引为1，调用setToNull方法
    verify(bound).setToNull(2); // 验证阶段：验证第三个参数索引为2，调用setToNull方法
    verify(bound).setInt(3, ANY_INT); // 验证阶段：验证第四个参数索引为3，调用setInt方法
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证当构造ValueBinder时传入null参数，应该抛出NullPointerException
    // Act Assert
    assertThatThrownBy(() -> new ValueBinder(null)) // 执行并验证阶段：验证创建ValueBinder时传入null会抛出NullPointerException异常
        .isInstanceOf(NullPointerException.class);
  }
}