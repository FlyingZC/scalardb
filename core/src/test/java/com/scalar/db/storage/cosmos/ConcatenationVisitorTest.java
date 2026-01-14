package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于编写测试断言

import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类，用于表示大整数列
import com.scalar.db.io.BlobColumn; // 导入BlobColumn类，用于表示二进制大对象列
import com.scalar.db.io.BooleanColumn; // 导入BooleanColumn类，用于表示布尔值列
import com.scalar.db.io.DateColumn; // 导入DateColumn类，用于表示日期列
import com.scalar.db.io.DoubleColumn; // 导入DoubleColumn类，用于表示双精度浮点数列
import com.scalar.db.io.FloatColumn; // 导入FloatColumn类，用于表示单精度浮点数列
import com.scalar.db.io.IntColumn; // 导入IntColumn类，用于表示整数列
import com.scalar.db.io.TextColumn; // 导入TextColumn类，用于表示文本列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类，用于表示时间列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类，用于表示时间戳列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类，用于表示带时区的时间戳列
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具类，用于时间类型的编码转换
import java.nio.charset.StandardCharsets; // 导入标准字符集类，用于字符编码
import java.util.Base64; // 导入Base64工具类，用于二进制数据的编码和解码
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，用于在每个测试方法执行前执行初始化操作
import org.junit.jupiter.api.Test; // 导入Test注解，用于标记测试方法

public class ConcatenationVisitorTest { // ConcatenationVisitor测试类，用于测试ConcatenationVisitor访问者类的各种数据类型处理功能
  private static final boolean ANY_BOOLEAN = false; // 定义一个测试用的布尔值常量，用于测试布尔列的访问
  private static final BooleanColumn ANY_BOOLEAN_COLUMN = // 创建一个测试用的布尔列对象，包含列名和布尔值
      BooleanColumn.of("any_boolean", ANY_BOOLEAN);
  private static final int ANY_INT = Integer.MIN_VALUE; // 定义一个测试用的整数常量，使用最小整数值
  private static final IntColumn ANY_INT_COLUMN = IntColumn.of("any_int", ANY_INT); // 创建一个测试用的整数列对象，包含列名和整数值
  private static final long ANY_BIGINT = BigIntColumn.MAX_VALUE; // 定义一个测试用的大整数常量，使用BigIntColumn的最大值
  private static final BigIntColumn ANY_BIGINT_COLUMN = BigIntColumn.of("any_bigint", ANY_BIGINT); // 创建一个测试用的大整数列对象
  private static final float ANY_FLOAT = Float.MIN_NORMAL; // 定义一个测试用的浮点数常量，使用最小正浮点数
  private static final FloatColumn ANY_FLOAT_COLUMN = FloatColumn.of("any_float", ANY_FLOAT); // 创建一个测试用的浮点数列对象
  private static final double ANY_DOUBLE = Double.MIN_NORMAL; // 定义一个测试用的双精度浮点数常量，使用最小正双精度数
  private static final DoubleColumn ANY_DOUBLE_COLUMN = DoubleColumn.of("any_double", ANY_DOUBLE); // 创建一个测试用的双精度浮点数列对象
  private static final String ANY_TEXT = "test"; // 定义一个测试用的文本常量，用于测试文本列的访问
  private static final TextColumn ANY_TEXT_COLUMN = TextColumn.of("any_text", ANY_TEXT); // 创建一个测试用的文本列对象
  private static final byte[] ANY_BLOB = "scalar".getBytes(StandardCharsets.UTF_8); // 定义一个测试用的二进制数据常量，将字符串转换为字节数组
  private static final BlobColumn ANY_BLOB_COLUMN = BlobColumn.of("any_blob", ANY_BLOB); // 创建一个测试用的二进制大对象列
  private static final DateColumn ANY_DATE_COLUMN = DateColumn.of("any_date", DateColumn.MAX_VALUE); // 创建一个测试用的日期列对象，使用最大日期值
  private static final TimeColumn ANY_TIME_COLUMN = TimeColumn.of("any_time", TimeColumn.MAX_VALUE); // 创建一个测试用的时间列对象，使用最大时间值
  private static final TimestampColumn ANY_TIMESTAMP_COLUMN = // 创建一个测试用的时间戳列对象，使用最大时间戳值
      TimestampColumn.of("any_timestamp", TimestampColumn.MAX_VALUE);
  private static final TimestampTZColumn ANY_TIMESTAMPTZ_COLUMN = // 创建一个测试用的带时区时间戳列对象，使用最大值
      TimestampTZColumn.of("any_timestamp_tz", TimestampTZColumn.MAX_VALUE);
  private ConcatenationVisitor visitor; // 声明ConcatenationVisitor实例，用于访问和连接不同类型的列值

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() { // 初始化方法，在每个测试前创建新的ConcatenationVisitor实例
    visitor = new ConcatenationVisitor(); // 创建ConcatenationVisitor的新实例，确保每个测试都有独立的访问者对象
  }

  @Test // 标记为测试方法，测试ConcatenationVisitor处理所有数据类型的能力
  public void build_AllTypesGiven_ShouldBuildString() { // 测试方法：当给定所有类型时，应该正确构建包含所有值的字符串
    // Act // 执行操作部分：访问所有类型的列并构建连接字符串
    visitor.visit(ANY_BOOLEAN_COLUMN); // 访问布尔列，将其值添加到构建器中
    visitor.visit(ANY_INT_COLUMN); // 访问整数列，将其值添加到构建器中
    visitor.visit(ANY_BIGINT_COLUMN); // 访问大整数列，将其值添加到构建器中
    visitor.visit(ANY_FLOAT_COLUMN); // 访问浮点数列，将其值添加到构建器中
    visitor.visit(ANY_DOUBLE_COLUMN); // 访问双精度浮点数列，将其值添加到构建器中
    visitor.visit(ANY_TEXT_COLUMN); // 访问文本列，将其值添加到构建器中
    visitor.visit(ANY_BLOB_COLUMN); // 访问二进制大对象列，将其值编码后添加到构建器中
    visitor.visit(ANY_DATE_COLUMN); // 访问日期列，将其编码后的值添加到构建器中
    visitor.visit(ANY_TIME_COLUMN); // 访问时间列，将其编码后的值添加到构建器中
    visitor.visit(ANY_TIMESTAMP_COLUMN); // 访问时间戳列，将其编码后的值添加到构建器中
    visitor.visit(ANY_TIMESTAMPTZ_COLUMN); // 访问带时区时间戳列，将其编码后的值添加到构建器中
    String actual = visitor.build(); // 调用build方法生成最终的连接字符串

    // Assert // 断言部分：验证构建的字符串是否符合预期
    String[] values = actual.split(":", -1); // 使用冒号作为分隔符分割字符串，得到所有值的数组
    assertThat(values.length).isEqualTo(11); // 断言分割后的数组长度为11，确保所有11个列都被正确处理
    assertThat(values[0]).isEqualTo(String.valueOf(ANY_BOOLEAN)); // 断言第一个值（布尔值）正确
    assertThat(values[1]).isEqualTo(String.valueOf(ANY_INT)); // 断言第二个值（整数）正确
    assertThat(values[2]).isEqualTo(String.valueOf(ANY_BIGINT)); // 断言第三个值（大整数）正确
    assertThat(values[3]).isEqualTo(String.valueOf(ANY_FLOAT)); // 断言第四个值（浮点数）正确
    assertThat(values[4]).isEqualTo(String.valueOf(ANY_DOUBLE)); // 断言第五个值（双精度浮点数）正确
    assertThat(values[5]).isEqualTo(ANY_TEXT); // 断言第六个值（文本）正确
    assertThat(values[6]) // 断言第七个值（二进制数据）经过Base64 URL编码后正确
        .isEqualTo(Base64.getUrlEncoder().withoutPadding().encodeToString(ANY_BLOB));
    assertThat(values[7]) // 断言第八个值（日期）经过编码工具编码后正确
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_DATE_COLUMN)));
    assertThat(values[8]) // 断言第九个值（时间）经过编码工具编码后正确
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIME_COLUMN)));
    assertThat(values[9]) // 断言第十个值（时间戳）经过编码工具编码后正确
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMP_COLUMN)));
    assertThat(values[10]) // 断言第十一个值（带时区时间戳）经过编码工具编码后正确
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMPTZ_COLUMN)));
  }

  @Test // 标记为测试方法，测试布尔列的访问功能
  public void visit_BooleanColumnAcceptCalled_ShouldBuildBooleanAsString() { // 测试方法：当布尔列的accept方法被调用时，应该将布尔值转换为字符串
    // Act // 执行操作部分：调用布尔列的accept方法，让访问者处理该列
    ANY_BOOLEAN_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理布尔列

    // Assert // 断言部分：验证构建的字符串是否为布尔值的字符串表示
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_BOOLEAN)); // 断言构建的字符串等于布尔值的字符串表示
  }

  @Test // 标记为测试方法，测试整数列的访问功能
  public void visit_IntColumnAcceptCalled_ShouldBuildIntAsString() { // 测试方法：当整数列的accept方法被调用时，应该将整数值转换为字符串
    // Act // 执行操作部分：调用整数列的accept方法，让访问者处理该列
    ANY_INT_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理整数列

    // Assert // 断言部分：验证构建的字符串是否为整数值的字符串表示
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_INT)); // 断言构建的字符串等于整数值的字符串表示
  }

  @Test // 标记为测试方法，测试大整数列的访问功能
  public void visit_BigIntColumnAcceptCalled_ShouldBuildBigIntAsString() { // 测试方法：当大整数列的accept方法被调用时，应该将大整数值转换为字符串
    // Act // 执行操作部分：调用大整数列的accept方法，让访问者处理该列
    ANY_BIGINT_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理大整数列

    // Assert // 断言部分：验证构建的字符串是否为大整数值的字符串表示
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_BIGINT)); // 断言构建的字符串等于大整数值的字符串表示
  }

  @Test // 标记为测试方法，测试浮点数列的访问功能
  public void visit_FloatColumnAcceptCalled_ShouldBuildFloatAsString() { // 测试方法：当浮点数列的accept方法被调用时，应该将浮点数值转换为字符串
    // Act // 执行操作部分：调用浮点数列的accept方法，让访问者处理该列
    ANY_FLOAT_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理浮点数列

    // Assert // 断言部分：验证构建的字符串是否为浮点数值的字符串表示
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_FLOAT)); // 断言构建的字符串等于浮点数值的字符串表示
  }

  @Test // 标记为测试方法，测试双精度浮点数列的访问功能
  public void visit_DoubleColumnAcceptCalled_ShouldBuildDoubleAsString() { // 测试方法：当双精度浮点数列的accept方法被调用时，应该将双精度浮点数值转换为字符串
    // Act // 执行操作部分：调用双精度浮点数列的accept方法，让访问者处理该列
    ANY_DOUBLE_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理双精度浮点数列

    // Assert // 断言部分：验证构建的字符串是否为双精度浮点数值的字符串表示
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_DOUBLE)); // 断言构建的字符串等于双精度浮点数值的字符串表示
  }

  @Test // 标记为测试方法，测试文本列的访问功能
  public void visit_TextColumnAcceptCalled_ShouldBuildText() { // 测试方法：当文本列的accept方法被调用时，应该直接使用文本值
    // Act // 执行操作部分：调用文本列的accept方法，让访问者处理该列
    ANY_TEXT_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理文本列

    // Assert // 断言部分：验证构建的字符串是否为原始文本值
    assertThat(visitor.build()).isEqualTo(ANY_TEXT); // 断言构建的字符串等于原始文本值
  }

  @Test // 标记为测试方法，测试二进制大对象列的访问功能
  public void visit_BlobColumnAcceptCalled_ShouldBuildBlobAsString() { // 测试方法：当二进制大对象列的accept方法被调用时，应该将二进制数据编码为Base64字符串
    // Act // 执行操作部分：调用二进制大对象列的accept方法，让访问者处理该列
    ANY_BLOB_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理二进制大对象列

    // Assert // 断言部分：验证构建的字符串是否为二进制数据的Base64 URL编码表示
    assertThat(visitor.build()) // 断言构建的字符串等于二进制数据经过Base64 URL编码后的字符串（无填充）
        .isEqualTo(Base64.getUrlEncoder().withoutPadding().encodeToString(ANY_BLOB));
  }

  @Test // 标记为测试方法，测试日期列的访问功能
  public void visit_DateColumnAcceptCalled_ShouldBuildDateAsString() { // 测试方法：当日期列的accept方法被调用时，应该将日期值编码为字符串
    // Act // 执行操作部分：调用日期列的accept方法，让访问者处理该列
    ANY_DATE_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理日期列

    // Assert // 断言部分：验证构建的字符串是否为日期值经过编码工具编码后的字符串表示
    assertThat(visitor.build()) // 断言构建的字符串等于日期值经过编码工具编码后的字符串
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_DATE_COLUMN)));
  }

  @Test // 标记为测试方法，测试时间列的访问功能
  public void visit_TimeColumnAcceptCalled_ShouldBuildTimeAsString() { // 测试方法：当时间列的accept方法被调用时，应该将时间值编码为字符串
    // Act // 执行操作部分：调用时间列的accept方法，让访问者处理该列
    ANY_TIME_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理时间列

    // Assert // 断言部分：验证构建的字符串是否为时间值经过编码工具编码后的字符串表示
    assertThat(visitor.build()) // 断言构建的字符串等于时间值经过编码工具编码后的字符串
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIME_COLUMN)));
  }

  @Test // 标记为测试方法，测试时间戳列的访问功能
  public void visit_TimestampColumnAcceptCalled_ShouldBuildTimestampAsString() { // 测试方法：当时间戳列的accept方法被调用时，应该将时间戳值编码为字符串
    // Act // 执行操作部分：调用时间戳列的accept方法，让访问者处理该列
    ANY_TIMESTAMP_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理时间戳列

    // Assert // 断言部分：验证构建的字符串是否为时间戳值经过编码工具编码后的字符串表示
    assertThat(visitor.build()) // 断言构建的字符串等于时间戳值经过编码工具编码后的字符串
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMP_COLUMN)));
  }

  @Test // 标记为测试方法，测试带时区时间戳列的访问功能
  public void visit_TimestampTZColumnAcceptCalled_ShouldBuildTimestampTZAsString() { // 测试方法：当带时区时间戳列的accept方法被调用时，应该将带时区时间戳值编码为字符串
    // Act // 执行操作部分：调用带时区时间戳列的accept方法，让访问者处理该列
    ANY_TIMESTAMPTZ_COLUMN.accept(visitor); // 通过accept方法调用访问者的visit方法，处理带时区时间戳列

    // Assert // 断言部分：验证构建的字符串是否为带时区时间戳值经过编码工具编码后的字符串表示
    assertThat(visitor.build()) // 断言构建的字符串等于带时区时间戳值经过编码工具编码后的字符串
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMPTZ_COLUMN)));
  }
}