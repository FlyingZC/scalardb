package com.scalar.db.api; // 声明包名，表示该类属于com.scalar.db.api包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言工具类，用于测试验证

import com.scalar.db.api.ConditionalExpression.Operator; // 导入条件表达式操作符枚举类
import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn列类型，用于表示大整数列
import com.scalar.db.io.BigIntValue; // 导入BigIntValue值类型，用于表示大整数值
import com.scalar.db.io.BlobColumn; // 导入BlobColumn列类型，用于表示二进制大对象列
import com.scalar.db.io.BlobValue; // 导入BlobValue值类型，用于表示二进制大对象值
import com.scalar.db.io.BooleanColumn; // 导入BooleanColumn列类型，用于表示布尔值列
import com.scalar.db.io.BooleanValue; // 导入BooleanValue值类型，用于表示布尔值
import com.scalar.db.io.DateColumn; // 导入DateColumn列类型，用于表示日期列
import com.scalar.db.io.DoubleColumn; // 导入DoubleColumn列类型，用于表示双精度浮点数列
import com.scalar.db.io.DoubleValue; // 导入DoubleValue值类型，用于表示双精度浮点数值
import com.scalar.db.io.FloatColumn; // 导入FloatColumn列类型，用于表示单精度浮点数列
import com.scalar.db.io.FloatValue; // 导入FloatValue值类型，用于表示单精度浮点数值
import com.scalar.db.io.IntColumn; // 导入IntColumn列类型，用于表示整数列
import com.scalar.db.io.IntValue; // 导入IntValue值类型，用于表示整数值
import com.scalar.db.io.TextColumn; // 导入TextColumn列类型，用于表示文本列
import com.scalar.db.io.TextValue; // 导入TextValue值类型，用于表示文本值
import com.scalar.db.io.TimeColumn; // 导入TimeColumn列类型，用于表示时间列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn列类型，用于表示时间戳列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn列类型，用于表示带时区的时间戳列
import java.nio.ByteBuffer; // 导入ByteBuffer类，用于处理字节缓冲区
import java.nio.charset.StandardCharsets; // 导入字符集常量类，用于字符编码转换
import java.time.Instant; // 导入Instant类，用于表示时间线上的瞬时点
import java.time.LocalDate; // 导入LocalDate类，用于表示日期（年月日）
import java.time.LocalDateTime; // 导入LocalDateTime类，用于表示本地日期时间
import java.time.LocalTime; // 导入LocalTime类，用于表示时间（时分秒）
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

public class ConditionalExpressionTest { // 条件表达式测试类，用于测试ConditionalExpression类的各种构造方式和功能

  @Test // JUnit5测试注解，标记这是一个测试方法
  public void constructor_ProperArgsGiven_ShouldConstructProperly() { // 测试方法：验证使用正确的参数构造ConditionalExpression时能否正确创建对象
    // Arrange // 测试准备阶段，用于初始化测试数据（本例中无准备代码）

    // Act // 测试执行阶段，执行要测试的操作
    ConditionalExpression expression1 = // 创建第一个条件表达式，使用TextValue值和EQ操作符
        new ConditionalExpression("col1", new TextValue("aaa"), Operator.EQ); // 构造条件表达式：列名col1，值为文本"aaa"，操作符为等于
    ConditionalExpression expression2 = new ConditionalExpression("col2", true, Operator.EQ); // 创建第二个条件表达式，使用布尔值true和EQ操作符
    ConditionalExpression expression3 = new ConditionalExpression("col3", 123, Operator.NE); // 创建第三个条件表达式，使用整数123和NE（不等于）操作符
    ConditionalExpression expression4 = new ConditionalExpression("col4", 456L, Operator.GT); // 创建第四个条件表达式，使用长整数456L和GT（大于）操作符
    ConditionalExpression expression5 = new ConditionalExpression("col5", 1.23F, Operator.GTE); // 创建第五个条件表达式，使用浮点数1.23F和GTE（大于等于）操作符
    ConditionalExpression expression6 = new ConditionalExpression("col6", 4.56D, Operator.LT); // 创建第六个条件表达式，使用双精度浮点数4.56D和LT（小于）操作符
    ConditionalExpression expression7 = new ConditionalExpression("col7", "text", Operator.LTE); // 创建第七个条件表达式，使用字符串"text"和LTE（小于等于）操作符
    ConditionalExpression expression8 = // 创建第八个条件表达式，使用字节数组形式的blob数据和EQ操作符
        new ConditionalExpression("col8", "blob".getBytes(StandardCharsets.UTF_8), Operator.EQ); // 构造条件表达式：列名col8，值为字节数组"blob"，操作符为等于
    ConditionalExpression expression9 = // 创建第九个条件表达式，使用ByteBuffer包装的blob数据和NE操作符
        new ConditionalExpression( // 构造条件表达式：列名col9，值为ByteBuffer包装的字节数组"blob2"，操作符为不等于
            "col9", ByteBuffer.wrap("blob2".getBytes(StandardCharsets.UTF_8)), Operator.NE); // 使用ByteBuffer.wrap包装字节数组作为条件值

    // Assert // 测试断言阶段，验证执行结果是否符合预期
    assertThat(expression1.getName()).isEqualTo("col1"); // 验证expression1的列名是否为"col1"
    assertThat(expression1.getValue()).isEqualTo(new TextValue("aaa")); // 验证expression1的值是否为TextValue("aaa")
    assertThat(expression1.getTextValue()).isEqualTo("aaa"); // 验证expression1的文本值是否为"aaa"
    assertThat(expression1.getValueAsObject()).isEqualTo("aaa"); // 验证expression1作为对象返回的值是否为"aaa"
    assertThat(expression1.getOperator()).isEqualTo(Operator.EQ); // 验证expression1的操作符是否为EQ

    assertThat(expression2.getName()).isEqualTo("col2"); // 验证expression2的列名是否为"col2"
    assertThat(expression2.getValue()).isEqualTo(new BooleanValue(true)); // 验证expression2的值是否为BooleanValue(true)
    assertThat(expression2.getBooleanValue()).isTrue(); // 验证expression2的布尔值是否为true
    assertThat(expression2.getValueAsObject()).isEqualTo(true); // 验证expression2作为对象返回的值是否为true
    assertThat(expression2.getOperator()).isEqualTo(Operator.EQ); // 验证expression2的操作符是否为EQ

    assertThat(expression3.getName()).isEqualTo("col3"); // 验证expression3的列名是否为"col3"
    assertThat(expression3.getValue()).isEqualTo(new IntValue(123)); // 验证expression3的值是否为IntValue(123)
    assertThat(expression3.getIntValue()).isEqualTo(123); // 验证expression3的整数值是否为123
    assertThat(expression3.getValueAsObject()).isEqualTo(123); // 验证expression3作为对象返回的值是否为123
    assertThat(expression3.getOperator()).isEqualTo(Operator.NE); // 验证expression3的操作符是否为NE

    assertThat(expression4.getName()).isEqualTo("col4"); // 验证expression4的列名是否为"col4"
    assertThat(expression4.getValue()).isEqualTo(new BigIntValue(456L)); // 验证expression4的值是否为BigIntValue(456L)
    assertThat(expression4.getBigIntValue()).isEqualTo(456L); // 验证expression4的大整数值是否为456L
    assertThat(expression4.getValueAsObject()).isEqualTo(456L); // 验证expression4作为对象返回的值是否为456L
    assertThat(expression4.getOperator()).isEqualTo(Operator.GT); // 验证expression4的操作符是否为GT

    assertThat(expression5.getName()).isEqualTo("col5"); // 验证expression5的列名是否为"col5"
    assertThat(expression5.getValue()).isEqualTo(new FloatValue(1.23F)); // 验证expression5的值是否为FloatValue(1.23F)
    assertThat(expression5.getFloatValue()).isEqualTo(1.23F); // 验证expression5的浮点数值是否为1.23F
    assertThat(expression5.getValueAsObject()).isEqualTo(1.23F); // 验证expression5作为对象返回的值是否为1.23F
    assertThat(expression5.getOperator()).isEqualTo(Operator.GTE); // 验证expression5的操作符是否为GTE

    assertThat(expression6.getName()).isEqualTo("col6"); // 验证expression6的列名是否为"col6"
    assertThat(expression6.getValue()).isEqualTo(new DoubleValue(4.56D)); // 验证expression6的值是否为DoubleValue(4.56D)
    assertThat(expression6.getDoubleValue()).isEqualTo(4.56D); // 验证expression6的双精度浮点数值是否为4.56D
    assertThat(expression6.getValueAsObject()).isEqualTo(4.56D); // 验证expression6作为对象返回的值是否为4.56D
    assertThat(expression6.getOperator()).isEqualTo(Operator.LT); // 验证expression6的操作符是否为LT

    assertThat(expression7.getName()).isEqualTo("col7"); // 验证expression7的列名是否为"col7"
    assertThat(expression7.getValue()).isEqualTo(new TextValue("text")); // 验证expression7的值是否为TextValue("text")
    assertThat(expression7.getTextValue()).isEqualTo("text"); // 验证expression7的文本值是否为"text"
    assertThat(expression7.getValueAsObject()).isEqualTo("text"); // 验证expression7作为对象返回的值是否为"text"
    assertThat(expression7.getOperator()).isEqualTo(Operator.LTE); // 验证expression7的操作符是否为LTE

    assertThat(expression8.getName()).isEqualTo("col8"); // 验证expression8的列名是否为"col8"
    assertThat(expression8.getValue()) // 验证expression8的值是否为BlobValue("blob".getBytes(...))
        .isEqualTo(new BlobValue("blob".getBytes(StandardCharsets.UTF_8))); // 断言expression8的值等于使用UTF-8编码的"blob"字节数组创建的BlobValue
    assertThat(expression8.getBlobValue()) // 验证expression8的blob值是否为ByteBuffer包装的字节数组
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8))); // 断言getBlobValue()返回的ByteBuffer等于包装"blob"字节数组的ByteBuffer
    assertThat(expression8.getBlobValueAsByteBuffer()) // 验证expression8作为ByteBuffer返回的blob值
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8))); // 断言getBlobValueAsByteBuffer()返回的ByteBuffer等于包装"blob"字节数组的ByteBuffer
    assertThat(expression8.getBlobValueAsBytes()) // 验证expression8作为字节数组返回的blob值
        .isEqualTo("blob".getBytes(StandardCharsets.UTF_8)); // 断言getBlobValueAsBytes()返回的字节数组等于"blob"的UTF-8编码字节数组
    assertThat(expression8.getValueAsObject()) // 验证expression8作为对象返回的值
        .isEqualTo(ByteBuffer.wrap("blob".getBytes(StandardCharsets.UTF_8))); // 断言getValueAsObject()返回的ByteBuffer等于包装"blob"字节数组的ByteBuffer
    assertThat(expression8.getOperator()).isEqualTo(Operator.EQ); // 验证expression8的操作符是否为EQ

    assertThat(expression9.getName()).isEqualTo("col9"); // 验证expression9的列名是否为"col9"
    assertThat(expression9.getValue()) // 验证expression9的值是否为BlobValue("blob2".getBytes(...))
        .isEqualTo(new BlobValue("blob2".getBytes(StandardCharsets.UTF_8))); // 断言expression9的值等于使用UTF-8编码的"blob2"字节数组创建的BlobValue
    assertThat(expression9.getBlobValue()) // 验证expression9的blob值是否为ByteBuffer包装的字节数组
        .isEqualTo(ByteBuffer.wrap("blob2".getBytes(StandardCharsets.UTF_8))); // 断言getBlobValue()返回的ByteBuffer等于包装"blob2"字节数组的ByteBuffer
    assertThat(expression9.getBlobValueAsByteBuffer()) // 验证expression9作为ByteBuffer返回的blob值
        .isEqualTo(ByteBuffer.wrap("blob2".getBytes(StandardCharsets.UTF_8))); // 断言getBlobValueAsByteBuffer()返回的ByteBuffer等于包装"blob2"字节数组的ByteBuffer
    assertThat(expression9.getBlobValueAsBytes()) // 验证expression9作为字节数组返回的blob值
        .isEqualTo("blob2".getBytes(StandardCharsets.UTF_8)); // 断言getBlobValueAsBytes()返回的字节数组等于"blob2"的UTF-8编码字节数组
    assertThat(expression9.getValueAsObject()) // 验证expression9作为对象返回的值
        .isEqualTo(ByteBuffer.wrap("blob2".getBytes(StandardCharsets.UTF_8))); // 断言getValueAsObject()返回的ByteBuffer等于包装"blob2"字节数组的ByteBuffer
    assertThat(expression9.getOperator()).isEqualTo(Operator.NE); // 验证expression9的操作符是否为NE
  }

  @Test // JUnit5测试注解，标记这是一个测试方法
  public void constructor_ColumnAndOperatorGiven_ShouldConstructProperly() { // 测试方法：验证使用Column对象和操作符构造ConditionalExpression时能否正确创建对象
    // Arrange // 测试准备阶段，用于初始化测试数据（本例中无准备代码）

    // Act // 测试执行阶段，执行要测试的操作
    ConditionalExpression expression1 = // 创建第一个条件表达式，使用BooleanColumn和EQ操作符
        new ConditionalExpression(BooleanColumn.of("col1", true), Operator.EQ); // 构造条件表达式：列对象为BooleanColumn("col1", true)，操作符为等于
    ConditionalExpression expression2 = // 创建第二个条件表达式，使用IntColumn和NE操作符
        new ConditionalExpression(IntColumn.of("col2", 123), Operator.NE); // 构造条件表达式：列对象为IntColumn("col2", 123)，操作符为不等于
    ConditionalExpression expression3 = // 创建第三个条件表达式，使用BigIntColumn和GT操作符
        new ConditionalExpression(BigIntColumn.of("col3", 456L), Operator.GT); // 构造条件表达式：列对象为BigIntColumn("col3", 456L)，操作符为大于
    ConditionalExpression expression4 = // 创建第四个条件表达式，使用FloatColumn和GTE操作符
        new ConditionalExpression(FloatColumn.of("col4", 1.23F), Operator.GTE); // 构造条件表达式：列对象为FloatColumn("col4", 1.23F)，操作符为大于等于
    ConditionalExpression expression5 = // 创建第五个条件表达式，使用DoubleColumn和LT操作符
        new ConditionalExpression(DoubleColumn.of("col5", 4.56D), Operator.LT); // 构造条件表达式：列对象为DoubleColumn("col5", 4.56D)，操作符为小于
    ConditionalExpression expression6 = // 创建第六个条件表达式，使用TextColumn和LTE操作符
        new ConditionalExpression(TextColumn.of("col6", "text"), Operator.LTE); // 构造条件表达式：列对象为TextColumn("col6", "text")，操作符为小于等于
    ConditionalExpression expression7 = // 创建第七个条件表达式，使用BlobColumn和EQ操作符
        new ConditionalExpression( // 构造条件表达式：列对象为BlobColumn("col7", "blob"字节数组)，操作符为等于
            BlobColumn.of("col7", "blob".getBytes(StandardCharsets.UTF_8)), Operator.EQ); // 使用UTF-8编码的"blob"字节数组创建BlobColumn
    ConditionalExpression expression8 = // 创建第八个条件表达式，使用DateColumn和NE操作符
        new ConditionalExpression(DateColumn.of("col8", LocalDate.ofEpochDay(123)), Operator.NE); // 构造条件表达式：列对象为DateColumn("col8", 从纪元第123天的日期)，操作符为不等于
    ConditionalExpression expression9 = // 创建第九个条件表达式，使用TimeColumn和GT操作符
        new ConditionalExpression(TimeColumn.of("col9", LocalTime.ofSecondOfDay(456)), Operator.GT); // 构造条件表达式：列对象为TimeColumn("col9", 一天中第456秒的时间)，操作符为大于
    ConditionalExpression expression10 = // 创建第十个条件表达式，使用TimestampColumn和LT操作符
        new ConditionalExpression( // 构造条件表达式：列对象为TimestampColumn("col10", 组合日期和时间)，操作符为小于
            TimestampColumn.of( // 创建TimestampColumn，列名为"col10"，值为LocalDateTime对象
                "col10", LocalDateTime.of(LocalDate.ofEpochDay(123), LocalTime.ofSecondOfDay(456))), // LocalDateTime由纪元第123天的日期和一天中第456秒的时间组合而成
            Operator.LT); // 操作符为小于
    ConditionalExpression expression11 = // 创建第十一个条件表达式，使用TimestampTZColumn和GTE操作符
        new ConditionalExpression( // 构造条件表达式：列对象为TimestampTZColumn("col10", 瞬时时间点)，操作符为大于等于
            TimestampTZColumn.of("col10", Instant.ofEpochMilli(12345)), Operator.GTE); // 使用从纪元开始的12345毫秒创建Instant对象作为TimestampTZColumn的值

    // Assert // 测试断言阶段，验证执行结果是否符合预期
    assertThat(expression1.getColumn()).isEqualTo(BooleanColumn.of("col1", true)); // 验证expression1的列对象是否等于BooleanColumn("col1", true)
    assertThat(expression1.getOperator()).isEqualTo(Operator.EQ); // 验证expression1的操作符是否为EQ

    assertThat(expression2.getColumn()).isEqualTo(IntColumn.of("col2", 123)); // 验证expression2的列对象是否等于IntColumn("col2", 123)
    assertThat(expression2.getOperator()).isEqualTo(Operator.NE); // 验证expression2的操作符是否为NE

    assertThat(expression3.getColumn()).isEqualTo(BigIntColumn.of("col3", 456L)); // 验证expression3的列对象是否等于BigIntColumn("col3", 456L)
    assertThat(expression3.getOperator()).isEqualTo(Operator.GT); // 验证expression3的操作符是否为GT

    assertThat(expression4.getColumn()).isEqualTo(FloatColumn.of("col4", 1.23F)); // 验证expression4的列对象是否等于FloatColumn("col4", 1.23F)
    assertThat(expression4.getOperator()).isEqualTo(Operator.GTE); // 验证expression4的操作符是否为GTE

    assertThat(expression5.getColumn()).isEqualTo(DoubleColumn.of("col5", 4.56D)); // 验证expression5的列对象是否等于DoubleColumn("col5", 4.56D)
    assertThat(expression5.getOperator()).isEqualTo(Operator.LT); // 验证expression5的操作符是否为LT

    assertThat(expression6.getColumn()).isEqualTo(TextColumn.of("col6", "text")); // 验证expression6的列对象是否等于TextColumn("col6", "text")
    assertThat(expression6.getOperator()).isEqualTo(Operator.LTE); // 验证expression6的操作符是否为LTE

    assertThat(expression7.getColumn()) // 验证expression7的列对象是否等于BlobColumn("col7", "blob"字节数组)
        .isEqualTo(BlobColumn.of("col7", "blob".getBytes(StandardCharsets.UTF_8))); // 断言getColumn()返回的列对象等于使用UTF-8编码的"blob"字节数组创建的BlobColumn
    assertThat(expression7.getOperator()).isEqualTo(Operator.EQ); // 验证expression7的操作符是否为EQ
    assertThat(expression8.getColumn()).isEqualTo(DateColumn.of("col8", LocalDate.ofEpochDay(123))); // 验证expression8的列对象是否等于DateColumn("col8", 从纪元第123天的日期)
    assertThat(expression8.getOperator()).isEqualTo(Operator.NE); // 验证expression8的操作符是否为NE
    assertThat(expression9.getColumn()) // 验证expression9的列对象是否等于TimeColumn("col9", 一天中第456秒的时间)
        .isEqualTo(TimeColumn.of("col9", LocalTime.ofSecondOfDay(456))); // 断言getColumn()返回的列对象等于使用一天中第456秒创建的TimeColumn
    assertThat(expression9.getOperator()).isEqualTo(Operator.GT); // 验证expression9的操作符是否为GT
    assertThat(expression10.getColumn()) // 验证expression10的列对象是否等于TimestampColumn("col10", 组合日期和时间)
        .isEqualTo( // 断言getColumn()返回的列对象等于
            TimestampColumn.of( // 创建TimestampColumn对象
                "col10", // 列名为"col10"
                LocalDateTime.of(LocalDate.ofEpochDay(123), LocalTime.ofSecondOfDay(456)))); // LocalDateTime由纪元第123天的日期和一天中第456秒的时间组合而成
    assertThat(expression10.getOperator()).isEqualTo(Operator.LT); // 验证expression10的操作符是否为LT
    assertThat(expression11.getColumn()) // 验证expression11的列对象是否等于TimestampTZColumn("col10", 瞬时时间点)
        .isEqualTo(TimestampTZColumn.of("col10", Instant.ofEpochMilli(12345))); // 断言getColumn()返回的列对象等于使用从纪元开始的12345毫秒创建的Instant对象的TimestampTZColumn
    assertThat(expression11.getOperator()).isEqualTo(Operator.GTE); // 验证expression11的操作符是否为GTE
  }
}