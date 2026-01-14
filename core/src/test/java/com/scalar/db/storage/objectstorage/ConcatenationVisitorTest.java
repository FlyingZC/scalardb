package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;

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
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ConcatenationVisitorTest { // ConcatenationVisitor的单元测试类，用于验证将不同类型的列值拼接成字符串的功能
  private static final boolean ANY_BOOLEAN = false; // 测试用的布尔值常量，设置为false
  private static final BooleanColumn ANY_BOOLEAN_COLUMN = // 测试用的布尔列对象，列名为"any_boolean"
      BooleanColumn.of("any_boolean", ANY_BOOLEAN);
  private static final int ANY_INT = Integer.MIN_VALUE; // 测试用的整型常量，使用最小值
  private static final IntColumn ANY_INT_COLUMN = IntColumn.of("any_int", ANY_INT); // 测试用的整型列对象，列名为"any_int"
  private static final long ANY_BIGINT = BigIntColumn.MAX_VALUE; // 测试用的长整型常量，使用最大值
  private static final BigIntColumn ANY_BIGINT_COLUMN = BigIntColumn.of("any_bigint", ANY_BIGINT); // 测试用的长整型列对象，列名为"any_bigint"
  private static final float ANY_FLOAT = Float.MIN_NORMAL; // 测试用的浮点型常量，使用最小正数
  private static final FloatColumn ANY_FLOAT_COLUMN = FloatColumn.of("any_float", ANY_FLOAT); // 测试用的浮点型列对象，列名为"any_float"
  private static final double ANY_DOUBLE = Double.MIN_NORMAL; // 测试用的双精度浮点常量，使用最小正数
  private static final DoubleColumn ANY_DOUBLE_COLUMN = DoubleColumn.of("any_double", ANY_DOUBLE); // 测试用的双精度浮点列对象，列名为"any_double"
  private static final String ANY_TEXT = "test"; // 测试用的文本常量
  private static final TextColumn ANY_TEXT_COLUMN = TextColumn.of("any_text", ANY_TEXT); // 测试用的文本列对象，列名为"any_text"
  private static final byte[] ANY_BLOB = "scalar".getBytes(StandardCharsets.UTF_8); // 测试用的二进制大对象字节数组
  private static final BlobColumn ANY_BLOB_COLUMN = BlobColumn.of("any_blob", ANY_BLOB); // 测试用的二进制大对象列，列名为"any_blob"
  private static final DateColumn ANY_DATE_COLUMN = DateColumn.of("any_date", DateColumn.MAX_VALUE); // 测试用的日期列，使用最大日期值
  private static final TimeColumn ANY_TIME_COLUMN = TimeColumn.of("any_time", TimeColumn.MAX_VALUE); // 测试用的时间列，使用最大时间值
  private static final TimestampColumn ANY_TIMESTAMP_COLUMN = // 测试用的时间戳列，使用最大时间戳值
      TimestampColumn.of("any_timestamp", TimestampColumn.MAX_VALUE);
  private static final TimestampTZColumn ANY_TIMESTAMPTZ_COLUMN = // 测试用的带时区时间戳列，使用最大值
      TimestampTZColumn.of("any_timestamp_tz", TimestampTZColumn.MAX_VALUE);
  private ConcatenationVisitor visitor; // ConcatenationVisitor实例，用于访问和拼接列值

  @BeforeEach
  public void setUp() { // 每个测试方法执行前的初始化方法
    visitor = new ConcatenationVisitor(); // 创建新的ConcatenationVisitor实例
  }

  @Test
  public void build_AllTypesGiven_ShouldBuildString() { // 测试方法：验证当给定所有类型列时，能够正确构建拼接字符串
    // Act
    visitor.visit(ANY_BOOLEAN_COLUMN); // 访问布尔列，将其值添加到拼接字符串中
    visitor.visit(ANY_INT_COLUMN); // 访问整型列，将其值添加到拼接字符串中
    visitor.visit(ANY_BIGINT_COLUMN); // 访问长整型列，将其值添加到拼接字符串中
    visitor.visit(ANY_FLOAT_COLUMN); // 访问浮点型列，将其值添加到拼接字符串中
    visitor.visit(ANY_DOUBLE_COLUMN); // 访问双精度浮点列，将其值添加到拼接字符串中
    visitor.visit(ANY_TEXT_COLUMN); // 访问文本列，将其值添加到拼接字符串中
    visitor.visit(ANY_BLOB_COLUMN); // 访问二进制大对象列，将其值添加到拼接字符串中
    visitor.visit(ANY_DATE_COLUMN); // 访问日期列，将其值添加到拼接字符串中
    visitor.visit(ANY_TIME_COLUMN); // 访问时间列，将其值添加到拼接字符串中
    visitor.visit(ANY_TIMESTAMP_COLUMN); // 访问时间戳列，将其值添加到拼接字符串中
    visitor.visit(ANY_TIMESTAMPTZ_COLUMN); // 访问带时区时间戳列，将其值添加到拼接字符串中
    String actual = visitor.build(); // 构建最终的拼接字符串

    // Assert
    String[] values = // 使用分隔符将拼接字符串拆分成数组，-1表示保留空字符串
        actual.split(String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), -1);
    assertThat(values.length).isEqualTo(11); // 验证拆分后的数组长度为11，对应11个列
    assertThat(values[0]).isEqualTo(String.valueOf(ANY_BOOLEAN)); // 验证第一个值为布尔值的字符串表示
    assertThat(values[1]).isEqualTo(String.valueOf(ANY_INT)); // 验证第二个值为整型的字符串表示
    assertThat(values[2]).isEqualTo(String.valueOf(ANY_BIGINT)); // 验证第三个值为长整型的字符串表示
    assertThat(values[3]).isEqualTo(String.valueOf(ANY_FLOAT)); // 验证第四个值为浮点型的字符串表示
    assertThat(values[4]).isEqualTo(String.valueOf(ANY_DOUBLE)); // 验证第五个值为双精度浮点的字符串表示
    assertThat(values[5]).isEqualTo(ANY_TEXT); // 验证第六个值为文本本身
    assertThat(values[6]) // 验证第七个值为二进制数据的Base64 URL编码（无填充）
        .isEqualTo(Base64.getUrlEncoder().withoutPadding().encodeToString(ANY_BLOB));
    assertThat(values[7]) // 验证第八个值为日期列的编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_DATE_COLUMN)));
    assertThat(values[8]) // 验证第九个值为时间列的编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIME_COLUMN)));
    assertThat(values[9]) // 验证第十个值为时间戳列的编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMP_COLUMN)));
    assertThat(values[10]) // 验证第十一个值为带时区时间戳列的编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMPTZ_COLUMN)));
  }

  @Test
  public void visit_BooleanColumnAcceptCalled_ShouldBuildBooleanAsString() { // 测试方法：验证访问布尔列时能正确构建布尔字符串
    // Act
    ANY_BOOLEAN_COLUMN.accept(visitor); // 调用布尔列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_BOOLEAN)); // 验证构建的字符串等于布尔值的字符串表示
  }

  @Test
  public void visit_IntColumnAcceptCalled_ShouldBuildIntAsString() { // 测试方法：验证访问整型列时能正确构建整型字符串
    // Act
    ANY_INT_COLUMN.accept(visitor); // 调用整型列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_INT)); // 验证构建的字符串等于整型的字符串表示
  }

  @Test
  public void visit_BigIntColumnAcceptCalled_ShouldBuildBigIntAsString() { // 测试方法：验证访问长整型列时能正确构建长整型字符串
    // Act
    ANY_BIGINT_COLUMN.accept(visitor); // 调用长整型列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_BIGINT)); // 验证构建的字符串等于长整型的字符串表示
  }

  @Test
  public void visit_FloatColumnAcceptCalled_ShouldBuildFloatAsString() { // 测试方法：验证访问浮点型列时能正确构建浮点型字符串
    // Act
    ANY_FLOAT_COLUMN.accept(visitor); // 调用浮点型列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_FLOAT)); // 验证构建的字符串等于浮点型的字符串表示
  }

  @Test
  public void visit_DoubleColumnAcceptCalled_ShouldBuildDoubleAsString() { // 测试方法：验证访问双精度浮点列时能正确构建双精度浮点字符串
    // Act
    ANY_DOUBLE_COLUMN.accept(visitor); // 调用双精度浮点列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()).isEqualTo(String.valueOf(ANY_DOUBLE)); // 验证构建的字符串等于双精度浮点的字符串表示
  }

  @Test
  public void visit_TextColumnAcceptCalled_ShouldBuildText() { // 测试方法：验证访问文本列时能正确构建文本字符串
    // Act
    ANY_TEXT_COLUMN.accept(visitor); // 调用文本列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()).isEqualTo(ANY_TEXT); // 验证构建的字符串等于文本值本身
  }

  @Test
  public void visit_BlobColumnAcceptCalled_ShouldBuildBlobAsString() { // 测试方法：验证访问二进制大对象列时能正确构建Base64编码字符串
    // Act
    ANY_BLOB_COLUMN.accept(visitor); // 调用二进制大对象列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()) // 验证构建的字符串等于二进制数据的Base64 URL编码（无填充）
        .isEqualTo(Base64.getUrlEncoder().withoutPadding().encodeToString(ANY_BLOB));
  }

  @Test
  public void visit_DateColumnAcceptCalled_ShouldBuildDateAsString() { // 测试方法：验证访问日期列时能正确构建日期编码字符串
    // Act
    ANY_DATE_COLUMN.accept(visitor); // 调用日期列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()) // 验证构建的字符串等于日期列编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_DATE_COLUMN)));
  }

  @Test
  public void visit_TimeColumnAcceptCalled_ShouldBuildTimeAsString() { // 测试方法：验证访问时间列时能正确构建时间编码字符串
    // Act
    ANY_TIME_COLUMN.accept(visitor); // 调用时间列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()) // 验证构建的字符串等于时间列编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIME_COLUMN)));
  }

  @Test
  public void visit_TimestampColumnAcceptCalled_ShouldBuildTimestampAsString() { // 测试方法：验证访问时间戳列时能正确构建时间戳编码字符串
    // Act
    ANY_TIMESTAMP_COLUMN.accept(visitor); // 调用时间戳列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()) // 验证构建的字符串等于时间戳列编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMP_COLUMN)));
  }

  @Test
  public void visit_TimestampTZColumnAcceptCalled_ShouldBuildTimestampTZAsString() { // 测试方法：验证访问带时区时间戳列时能正确构建带时区时间戳编码字符串
    // Act
    ANY_TIMESTAMPTZ_COLUMN.accept(visitor); // 调用带时区时间戳列的accept方法，让visitor访问该列

    // Assert
    assertThat(visitor.build()) // 验证构建的字符串等于带时区时间戳列编码后的字符串表示
        .isEqualTo(String.valueOf(TimeRelatedColumnEncodingUtils.encode(ANY_TIMESTAMPTZ_COLUMN)));
  }
}
