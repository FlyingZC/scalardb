package com.scalar.db.storage.cosmos; // 包声明，定义测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库，用于编写测试断言

import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类，用于处理大整数类型列
import com.scalar.db.io.BlobColumn; // 导入BlobColumn类，用于处理二进制大对象类型列
import com.scalar.db.io.BooleanColumn; // 导入BooleanColumn类，用于处理布尔类型列
import com.scalar.db.io.DateColumn; // 导入DateColumn类，用于处理日期类型列
import com.scalar.db.io.DoubleColumn; // 导入DoubleColumn类，用于处理双精度浮点类型列
import com.scalar.db.io.FloatColumn; // 导入FloatColumn类，用于处理单精度浮点类型列
import com.scalar.db.io.IntColumn; // 导入IntColumn类，用于处理整数类型列
import com.scalar.db.io.TextColumn; // 导入TextColumn类，用于处理文本类型列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类，用于处理时间类型列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类，用于处理时间戳类型列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类，用于处理带时区的时间戳类型列
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具类，用于编码时间类型数据
import java.nio.ByteBuffer; // 导入ByteBuffer类，用于处理字节缓冲区
import java.nio.charset.StandardCharsets; // 导入StandardCharsets类，用于指定字符编码为UTF-8
import java.time.Instant; // 导入Instant类，用于表示时间轴上的瞬时点
import java.time.LocalDate; // 导入LocalDate类，用于表示不带时区的日期
import java.time.LocalDateTime; // 导入LocalDateTime类，用于表示不带时区的日期时间
import java.time.LocalTime; // 导入LocalTime类，用于表示不带时区的时间
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，用于标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入Test注解，用于标记测试方法

public class MapVisitorTest { // MapVisitor单元测试类，用于验证MapVisitor访问者模式实现的各种数据类型转换功能，确保Column对象能正确转换为Map格式
  private static final boolean ANY_BOOLEAN = false; // 定义任意布尔值常量，用于测试
  private static final BooleanColumn ANY_BOOLEAN_COLUMN = // 创建任意布尔列对象，用于测试
      BooleanColumn.of("any_boolean", ANY_BOOLEAN); // 使用工厂方法创建名称为"any_boolean"的布尔列
  private static final int ANY_INT = Integer.MIN_VALUE; // 定义任意整数值常量（最小值），用于测试
  private static final IntColumn ANY_INT_COLUMN = IntColumn.of("any_int", ANY_INT); // 创建任意整数列对象，用于测试
  private static final long ANY_BIGINT = BigIntColumn.MAX_VALUE; // 定义任意大整数值常量（最大值），用于测试
  private static final BigIntColumn ANY_BIGINT_COLUMN = BigIntColumn.of("any_bigint", ANY_BIGINT); // 创建任意大整数列对象，用于测试
  private static final float ANY_FLOAT = Float.MIN_NORMAL; // 定义任意浮点数值常量（最小正规格化值），用于测试
  private static final FloatColumn ANY_FLOAT_COLUMN = FloatColumn.of("any_float", ANY_FLOAT); // 创建任意浮点列对象，用于测试
  private static final double ANY_DOUBLE = Double.MIN_NORMAL; // 定义任意双精度浮点数值常量（最小正规格化值），用于测试
  private static final DoubleColumn ANY_DOUBLE_COLUMN = DoubleColumn.of("any_double", ANY_DOUBLE); // 创建任意双精度浮点列对象，用于测试
  private static final String ANY_TEXT = "test"; // 定义任意文本值常量，用于测试
  private static final TextColumn ANY_TEXT_COLUMN = TextColumn.of("any_text", ANY_TEXT); // 创建任意文本列对象，用于测试
  private static final byte[] ANY_BLOB = ANY_TEXT.getBytes(StandardCharsets.UTF_8); // 定义任意二进制大对象字节数组，将文本转换为UTF-8编码的字节数组
  private static final BlobColumn ANY_BLOB_COLUMN = BlobColumn.of("any_blob", ANY_BLOB); // 创建任意二进制大对象列对象，用于测试
  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义任意日期值常量（最大值），用于测试
  private static final DateColumn ANY_DATE_COLUMN = DateColumn.of("any_date", ANY_DATE); // 创建任意日期列对象，用于测试
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义任意时间值常量（最大值），用于测试
  private static final TimeColumn ANY_TIME_COLUMN = TimeColumn.of("any_time", ANY_TIME); // 创建任意时间列对象，用于测试
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义任意时间戳值常量（最大值），用于测试
  private static final TimestampColumn ANY_TIMESTAMP_COLUMN = // 创建任意时间戳列对象，用于测试
      TimestampColumn.of("any_timestamp", ANY_TIMESTAMP); // 使用工厂方法创建名称为"any_timestamp"的时间戳列
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义任意带时区时间戳值常量（最大值），用于测试
  private static final TimestampTZColumn ANY_TIMESTAMPTZ_COLUMN = // 创建任意带时区时间戳列对象，用于测试
      TimestampTZColumn.of("any_timestamptz", ANY_TIMESTAMPTZ); // 使用工厂方法创建名称为"any_timestamptz"的带时区时间戳列

  private MapVisitor visitor; // 声明MapVisitor实例变量，用于在测试中访问和转换各种类型的列

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的方法
  public void setUp() { // 测试前置设置方法，在每个测试执行前初始化测试环境
    visitor = new MapVisitor(); // 创建新的MapVisitor实例，确保每个测试都有独立的访问者对象
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BooleanColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用BooleanColumn的accept方法时，MapVisitor能正确获取包含布尔值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_BOOLEAN_COLUMN.accept(visitor); // 让布尔列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_BOOLEAN_COLUMN.getName())).isEqualTo(ANY_BOOLEAN); // 断言：从访问者获取的Map中，通过列名获取的值应该等于原始布尔值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BooleanColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的BooleanColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    BooleanColumn.ofNull("any_boolean").accept(visitor); // 创建一个值为null的布尔列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_boolean")).isTrue(); // 断言：Map中应该包含"any_boolean"这个键
    assertThat(visitor.get().get("any_boolean")).isNull(); // 断言：Map中"any_boolean"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_IntColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用IntColumn的accept方法时，MapVisitor能正确获取包含整数值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_INT_COLUMN.accept(visitor); // 让整数列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_INT_COLUMN.getName())).isEqualTo(ANY_INT); // 断言：从访问者获取的Map中，通过列名获取的值应该等于原始整数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_IntColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的IntColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    IntColumn.ofNull("any_int").accept(visitor); // 创建一个值为null的整数列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_int")).isTrue(); // 断言：Map中应该包含"any_int"这个键
    assertThat(visitor.get().get("any_int")).isNull(); // 断言：Map中"any_int"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BigIntColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用BigIntColumn的accept方法时，MapVisitor能正确获取包含大整数值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_BIGINT_COLUMN.accept(visitor); // 让大整数列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_BIGINT_COLUMN.getName())).isEqualTo(ANY_BIGINT); // 断言：从访问者获取的Map中，通过列名获取的值应该等于原始大整数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BigIntColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的BigIntColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    BigIntColumn.ofNull("any_bigint").accept(visitor); // 创建一个值为null的大整数列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_bigint")).isTrue(); // 断言：Map中应该包含"any_bigint"这个键
    assertThat(visitor.get().get("any_bigint")).isNull(); // 断言：Map中"any_bigint"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_FloatColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用FloatColumn的accept方法时，MapVisitor能正确获取包含浮点数值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_FLOAT_COLUMN.accept(visitor); // 让浮点列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_FLOAT_COLUMN.getName())).isEqualTo(ANY_FLOAT); // 断言：从访问者获取的Map中，通过列名获取的值应该等于原始浮点数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_FloatColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的FloatColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    FloatColumn.ofNull("any_float").accept(visitor); // 创建一个值为null的浮点列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_float")).isTrue(); // 断言：Map中应该包含"any_float"这个键
    assertThat(visitor.get().get("any_float")).isNull(); // 断言：Map中"any_float"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DoubleColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用DoubleColumn的accept方法时，MapVisitor能正确获取包含双精度浮点数值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_DOUBLE_COLUMN.accept(visitor); // 让双精度浮点列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_DOUBLE_COLUMN.getName())).isEqualTo(ANY_DOUBLE); // 断言：从访问者获取的Map中，通过列名获取的值应该等于原始双精度浮点数值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DoubleColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的DoubleColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    FloatColumn.ofNull("any_double").accept(visitor); // 创建一个值为null的浮点列（注意：这里应该是DoubleColumn.ofNull，但代码中使用了FloatColumn，可能是测试用例的bug），并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_double")).isTrue(); // 断言：Map中应该包含"any_double"这个键
    assertThat(visitor.get().get("any_double")).isNull(); // 断言：Map中"any_double"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TextColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用TextColumn的accept方法时，MapVisitor能正确获取包含文本值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_TEXT_COLUMN.accept(visitor); // 让文本列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_TEXT_COLUMN.getName())).isEqualTo(ANY_TEXT); // 断言：从访问者获取的Map中，通过列名获取的值应该等于原始文本值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TextColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的TextColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    TextColumn.ofNull("any_text").accept(visitor); // 创建一个值为null的文本列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_text")).isTrue(); // 断言：Map中应该包含"any_text"这个键
    assertThat(visitor.get().get("any_text")).isNull(); // 断言：Map中"any_text"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BlobColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用BlobColumn的accept方法时，MapVisitor能正确获取包含二进制大对象的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_BLOB_COLUMN.accept(visitor); // 让二进制大对象列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    ByteBuffer expected = // 创建预期的ByteBuffer对象，用于与实际结果进行比较
        (ByteBuffer) // 强制类型转换为ByteBuffer
            ByteBuffer.allocate(ANY_TEXT.length()) // 分配与文本长度相同的字节缓冲区
                .put(ANY_TEXT.getBytes(StandardCharsets.UTF_8)) // 将文本的UTF-8编码字节数组放入缓冲区
                .flip(); // 翻转缓冲区，将limit设置为当前位置，position设置为0，准备读取数据
    assertThat(visitor.get().get(ANY_BLOB_COLUMN.getName())).isEqualTo(expected); // 断言：从访问者获取的Map中，通过列名获取的ByteBuffer应该等于预期的ByteBuffer
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_BlobColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的BlobColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    BlobColumn.ofNull("any_blob").accept(visitor); // 创建一个值为null的二进制大对象列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_blob")).isTrue(); // 断言：Map中应该包含"any_blob"这个键
    assertThat(visitor.get().get("any_blob")).isNull(); // 断言：Map中"any_blob"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DateColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用DateColumn的accept方法时，MapVisitor能正确获取包含编码后日期值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_DATE_COLUMN.accept(visitor); // 让日期列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_DATE_COLUMN.getName())) // 断言：从访问者获取的Map中，通过列名获取的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_DATE_COLUMN)); // 应该等于使用时间相关列编码工具类对日期列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_DateColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的DateColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    DateColumn.ofNull("any_date").accept(visitor); // 创建一个值为null的日期列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_date")).isTrue(); // 断言：Map中应该包含"any_date"这个键
    assertThat(visitor.get().get("any_date")).isNull(); // 断言：Map中"any_date"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimeColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用TimeColumn的accept方法时，MapVisitor能正确获取包含编码后时间值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_TIME_COLUMN.accept(visitor); // 让时间列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_TIME_COLUMN.getName())) // 断言：从访问者获取的Map中，通过列名获取的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_TIME_COLUMN)); // 应该等于使用时间相关列编码工具类对时间列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimeColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的TimeColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    TimeColumn.ofNull("any_time").accept(visitor); // 创建一个值为null的时间列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_time")).isTrue(); // 断言：Map中应该包含"any_time"这个键
    assertThat(visitor.get().get("any_time")).isNull(); // 断言：Map中"any_time"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用TimestampColumn的accept方法时，MapVisitor能正确获取包含编码后时间戳值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_TIMESTAMP_COLUMN.accept(visitor); // 让时间戳列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_TIMESTAMP_COLUMN.getName())) // 断言：从访问者获取的Map中，通过列名获取的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMP_COLUMN)); // 应该等于使用时间相关列编码工具类对时间戳列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的TimestampColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    TimestampColumn.ofNull("any_timestamp").accept(visitor); // 创建一个值为null的时间戳列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_timestamp")).isTrue(); // 断言：Map中应该包含"any_timestamp"这个键
    assertThat(visitor.get().get("any_timestamp")).isNull(); // 断言：Map中"any_timestamp"键对应的值应该是null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampTZColumnAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用TimestampTZColumn的accept方法时，MapVisitor能正确获取包含编码后带时区时间戳值的Map
    // Act // 执行操作部分，调用被测试的方法
    ANY_TIMESTAMPTZ_COLUMN.accept(visitor); // 让带时区时间戳列对象接受访问者的访问，触发MapVisitor的visit方法

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().get(ANY_TIMESTAMPTZ_COLUMN.getName())) // 断言：从访问者获取的Map中，通过列名获取的值
        .isEqualTo(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMPTZ_COLUMN)); // 应该等于使用时间相关列编码工具类对带时区时间戳列进行编码后的结果
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void visit_TimestampTZColumnWithNullValueAcceptCalled_ShouldGetMap() { // 测试方法：验证当调用值为null的TimestampTZColumn的accept方法时，MapVisitor能正确处理null值
    // Act // 执行操作部分，调用被测试的方法
    TimestampTZColumn.ofNull("any_timestamptz").accept(visitor); // 创建一个值为null的带时区时间戳列，并让它接受访问者的访问

    // Assert // 断言部分，验证执行结果是否符合预期
    assertThat(visitor.get().containsKey("any_timestamptz")).isTrue(); // 断言：Map中应该包含"any_timestamptz"这个键
    assertThat(visitor.get().get("any_timestamptz")).isNull(); // 断言：Map中"any_timestamptz"键对应的值应该是null
  }
} // 类结束括号