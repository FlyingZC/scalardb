package com.scalar.db.storage.objectstorage; // ObjectStorage存储模块下的包声明

import static org.assertj.core.api.Assertions.assertThat; // 引入AssertJ断言库用于测试验证

import com.scalar.db.io.BigIntColumn; // 引入BigIntColumn大整数列类型
import com.scalar.db.io.BlobColumn; // 引入BlobColumn二进制大对象列类型
import com.scalar.db.io.BooleanColumn; // 引入BooleanColumn布尔列类型
import com.scalar.db.io.DateColumn; // 引入DateColumn日期列类型
import com.scalar.db.io.DoubleColumn; // 引入DoubleColumn双精度浮点列类型
import com.scalar.db.io.FloatColumn; // 引入FloatColumn单精度浮点列类型
import com.scalar.db.io.IntColumn; // 引入IntColumn整数列类型
import com.scalar.db.io.TextColumn; // 引入TextColumn文本列类型
import com.scalar.db.io.TimeColumn; // 引入TimeColumn时间列类型
import com.scalar.db.io.TimestampColumn; // 引入TimestampColumn时间戳列类型
import com.scalar.db.io.TimestampTZColumn; // 引入TimestampTZColumn带时区的时间戳列类型
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 引入时间相关列编码工具类
import java.nio.ByteBuffer; // 引入NIO的ByteBuffer用于字节缓冲区操作
import java.nio.charset.StandardCharsets; // 引入标准字符集编码
import java.time.Instant; // 引入Instant类表示时间戳
import java.time.LocalDate; // 引入LocalDate类表示日期
import java.time.LocalDateTime; // 引入LocalDateTime类表示本地日期时间
import java.time.LocalTime; // 引入LocalTime类表示本地时间
import org.junit.jupiter.api.BeforeEach; // 引入JUnit5的BeforeEach注解用于测试前初始化
import org.junit.jupiter.api.Test; // 引入JUnit5的Test注解用于标记测试方法

public class MapVisitorTest { // MapVisitor的单元测试类，用于测试访问者模式将各种数据类型列转换为Map的功能
  private static final boolean ANY_BOOLEAN = false; // 定义测试用的布尔值常量
  private static final BooleanColumn ANY_BOOLEAN_COLUMN = // 定义测试用的布尔列对象，列名为"any_boolean"
      BooleanColumn.of("any_boolean", ANY_BOOLEAN);
  private static final int ANY_INT = Integer.MIN_VALUE; // 定义测试用的整数常量，使用最小值
  private static final IntColumn ANY_INT_COLUMN = IntColumn.of("any_int", ANY_INT); // 定义测试用的整数列对象，列名为"any_int"
  private static final long ANY_BIGINT = BigIntColumn.MAX_VALUE; // 定义测试用的大整数常量，使用最大值
  private static final BigIntColumn ANY_BIGINT_COLUMN = BigIntColumn.of("any_bigint", ANY_BIGINT); // 定义测试用的大整数列对象，列名为"any_bigint"
  private static final float ANY_FLOAT = Float.MIN_NORMAL; // 定义测试用的浮点数常量，使用最小正规格数
  private static final FloatColumn ANY_FLOAT_COLUMN = FloatColumn.of("any_float", ANY_FLOAT); // 定义测试用的浮点列对象，列名为"any_float"
  private static final double ANY_DOUBLE = Double.MIN_NORMAL; // 定义测试用的双精度浮点数常量，使用最小正规格数
  private static final DoubleColumn ANY_DOUBLE_COLUMN = DoubleColumn.of("any_double", ANY_DOUBLE); // 定义测试用的双精度浮点列对象，列名为"any_double"
  private static final String ANY_TEXT = "test"; // 定义测试用的文本字符串常量
  private static final TextColumn ANY_TEXT_COLUMN = TextColumn.of("any_text", ANY_TEXT); // 定义测试用的文本列对象，列名为"any_text"
  private static final byte[] ANY_BLOB = ANY_TEXT.getBytes(StandardCharsets.UTF_8); // 定义测试用的二进制数据，将文本转换为UTF-8编码的字节数组
  private static final BlobColumn ANY_BLOB_COLUMN = BlobColumn.of("any_blob", ANY_BLOB); // 定义测试用的二进制大对象列对象，列名为"any_blob"
  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义测试用的日期常量，使用最大值
  private static final DateColumn ANY_DATE_COLUMN = DateColumn.of("any_date", ANY_DATE); // 定义测试用的日期列对象，列名为"any_date"
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义测试用的时间常量，使用最大值
  private static final TimeColumn ANY_TIME_COLUMN = TimeColumn.of("any_time", ANY_TIME); // 定义测试用的时间列对象，列名为"any_time"
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义测试用的时间戳常量，使用最大值
  private static final TimestampColumn ANY_TIMESTAMP_COLUMN = // 定义测试用的时间戳列对象，列名为"any_timestamp"
      TimestampColumn.of("any_timestamp", ANY_TIMESTAMP);
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义测试用的带时区时间戳常量，使用最大值
  private static final TimestampTZColumn ANY_TIMESTAMPTZ_COLUMN = // 定义测试用的带时区时间戳列对象，列名为"any_timestamptz"
      TimestampTZColumn.of("any_timestamptz", ANY_TIMESTAMPTZ);

  private MapVisitor visitor; // 被测试的MapVisitor实例，用于访问各种列类型并转换为Map

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行
  public void setUp() { // 测试前置方法，用于初始化测试环境
    visitor = new MapVisitor(); // 创建新的MapVisitor实例，确保每个测试都有干净的初始状态
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BooleanColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问布尔列后能正确获取Map值
    // Act // 执行动作部分
    ANY_BOOLEAN_COLUMN.accept(visitor); // 让布尔列对象接受visitor访问，触发访问者模式中的visit方法

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_BOOLEAN_COLUMN.getName())).isEqualTo(ANY_BOOLEAN); // 验证visitor返回的Map中，以列名为键的值等于原始布尔值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BooleanColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值布尔列后能正确处理null
    // Act // 执行动作部分
    BooleanColumn.ofNull("any_boolean").accept(visitor); // 创建一个值为null的布尔列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_boolean")).isTrue(); // 验证Map中包含键"any_boolean"
    assertThat(visitor.get().get("any_boolean")).isNull(); // 验证Map中"any_boolean"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_IntColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问整数列后能正确获取Map值
    // Act // 执行动作部分
    ANY_INT_COLUMN.accept(visitor); // 让整数列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_INT_COLUMN.getName())).isEqualTo(ANY_INT); // 验证visitor返回的Map中，以列名为键的值等于原始整数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_IntColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值整数列后能正确处理null
    // Act // 执行动作部分
    IntColumn.ofNull("any_int").accept(visitor); // 创建一个值为null的整数列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_int")).isTrue(); // 验证Map中包含键"any_int"
    assertThat(visitor.get().get("any_int")).isNull(); // 验证Map中"any_int"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BigIntColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问大整数列后能正确获取Map值
    // Act // 执行动作部分
    ANY_BIGINT_COLUMN.accept(visitor); // 让大整数列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_BIGINT_COLUMN.getName())).isEqualTo(ANY_BIGINT); // 验证visitor返回的Map中，以列名为键的值等于原始大整数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BigIntColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值大整数列后能正确处理null
    // Act // 执行动作部分
    BigIntColumn.ofNull("any_bigint").accept(visitor); // 创建一个值为null的大整数列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_bigint")).isTrue(); // 验证Map中包含键"any_bigint"
    assertThat(visitor.get().get("any_bigint")).isNull(); // 验证Map中"any_bigint"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_FloatColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问浮点数列后能正确获取Map值
    // Act // 执行动作部分
    ANY_FLOAT_COLUMN.accept(visitor); // 让浮点数列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_FLOAT_COLUMN.getName())).isEqualTo(ANY_FLOAT); // 验证visitor返回的Map中，以列名为键的值等于原始浮点数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_FloatColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值浮点数列后能正确处理null
    // Act // 执行动作部分
    FloatColumn.ofNull("any_float").accept(visitor); // 创建一个值为null的浮点数列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_float")).isTrue(); // 验证Map中包含键"any_float"
    assertThat(visitor.get().get("any_float")).isNull(); // 验证Map中"any_float"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DoubleColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问双精度浮点数列后能正确获取Map值
    // Act // 执行动作部分
    ANY_DOUBLE_COLUMN.accept(visitor); // 让双精度浮点数列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_DOUBLE_COLUMN.getName())).isEqualTo(ANY_DOUBLE); // 验证visitor返回的Map中，以列名为键的值等于原始双精度浮点数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DoubleColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值双精度浮点数列后能正确处理null
    // Act // 执行动作部分
    FloatColumn.ofNull("any_double").accept(visitor); // 创建一个值为null的双精度浮点数列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_double")).isTrue(); // 验证Map中包含键"any_double"
    assertThat(visitor.get().get("any_double")).isNull(); // 验证Map中"any_double"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TextColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问文本列后能正确获取Map值
    // Act // 执行动作部分
    ANY_TEXT_COLUMN.accept(visitor); // 让文本列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_TEXT_COLUMN.getName())).isEqualTo(ANY_TEXT); // 验证visitor返回的Map中，以列名为键的值等于原始文本字符串
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TextColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值文本列后能正确处理null
    // Act // 执行动作部分
    TextColumn.ofNull("any_text").accept(visitor); // 创建一个值为null的文本列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_text")).isTrue(); // 验证Map中包含键"any_text"
    assertThat(visitor.get().get("any_text")).isNull(); // 验证Map中"any_text"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BlobColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问二进制大对象列后能正确获取Map值
    // Act // 执行动作部分
    ANY_BLOB_COLUMN.accept(visitor); // 让二进制大对象列对象接受visitor访问

    // Assert // 断言验证部分
    ByteBuffer expected = // 创建预期的ByteBuffer对象用于验证
        (ByteBuffer) // 强制类型转换为ByteBuffer
            ByteBuffer.allocate(ANY_TEXT.length()) // 分配与文本长度相等的字节缓冲区
                .put(ANY_TEXT.getBytes(StandardCharsets.UTF_8)) // 将文本的UTF-8编码字节数组写入缓冲区
                .flip(); // 翻转缓冲区，将limit设置为position，position设置为0，准备读取
    assertThat(visitor.get().get(ANY_BLOB_COLUMN.getName())).isEqualTo(expected); // 验证visitor返回的Map中，以列名为键的ByteBuffer值等于预期值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BlobColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值二进制大对象列后能正确处理null
    // Act // 执行动作部分
    BlobColumn.ofNull("any_blob").accept(visitor); // 创建一个值为null的二进制大对象列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_blob")).isTrue(); // 验证Map中包含键"any_blob"
    assertThat(visitor.get().get("any_blob")).isNull(); // 验证Map中"any_blob"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DateColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问日期列后能正确获取Map值
    // Act // 执行动作部分
    ANY_DATE_COLUMN.accept(visitor); // 让日期列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_DATE_COLUMN.getName())) // 验证visitor返回的Map中，以列名为键的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_DATE_COLUMN)); // 等于使用编码工具类对日期列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DateColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值日期列后能正确处理null
    // Act // 执行动作部分
    DateColumn.ofNull("any_date").accept(visitor); // 创建一个值为null的日期列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_date")).isTrue(); // 验证Map中包含键"any_date"
    assertThat(visitor.get().get("any_date")).isNull(); // 验证Map中"any_date"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimeColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问时间列后能正确获取Map值
    // Act // 执行动作部分
    ANY_TIME_COLUMN.accept(visitor); // 让时间列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_TIME_COLUMN.getName())) // 验证visitor返回的Map中，以列名为键的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_TIME_COLUMN)); // 等于使用编码工具类对时间列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimeColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值时间列后能正确处理null
    // Act // 执行动作部分
    TimeColumn.ofNull("any_time").accept(visitor); // 创建一个值为null的时间列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_time")).isTrue(); // 验证Map中包含键"any_time"
    assertThat(visitor.get().get("any_time")).isNull(); // 验证Map中"any_time"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问时间戳列后能正确获取Map值
    // Act // 执行动作部分
    ANY_TIMESTAMP_COLUMN.accept(visitor); // 让时间戳列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_TIMESTAMP_COLUMN.getName())) // 验证visitor返回的Map中，以列名为键的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMP_COLUMN)); // 等于使用编码工具类对时间戳列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值时间戳列后能正确处理null
    // Act // 执行动作部分
    TimestampColumn.ofNull("any_timestamp").accept(visitor); // 创建一个值为null的时间戳列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_timestamp")).isTrue(); // 验证Map中包含键"any_timestamp"
    assertThat(visitor.get().get("any_timestamp")).isNull(); // 验证Map中"any_timestamp"键对应的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampTZColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证访问带时区时间戳列后能正确获取Map值
    // Act // 执行动作部分
    ANY_TIMESTAMPTZ_COLUMN.accept(visitor); // 让带时区时间戳列对象接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().get(ANY_TIMESTAMPTZ_COLUMN.getName())) // 验证visitor返回的Map中，以列名为键的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMPTZ_COLUMN)); // 等于使用编码工具类对带时区时间戳列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampTZColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证访问空值带时区时间戳列后能正确处理null
    // Act // 执行动作部分
    TimestampTZColumn.ofNull("any_timestamptz").accept(visitor); // 创建一个值为null的带时区时间戳列并接受visitor访问

    // Assert // 断言验证部分
    assertThat(visitor.get().containsKey("any_timestamptz")).isTrue(); // 验证Map中包含键"any_timestamptz"
    assertThat(visitor.get().get("any_timestamptz")).isNull(); // 验证Map中"any_timestamptz"键对应的值为null
  }
} // 类定义结束
