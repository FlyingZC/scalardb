package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BigIntValue;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BlobValue;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.BooleanValue;
import com.scalar.db.io.Column;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.DoubleValue;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.FloatValue;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.IntValue;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TextValue;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.io.Value;
import com.scalar.db.util.ScalarDbUtils;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class PutTest { // Put操作测试类，用于验证ScalarDB中Put操作的各种功能，包括键值设置、条件判断、一致性配置等核心功能
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1，用于标识第一个列
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2，用于标识第二个列
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3，用于标识第三个列
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1，用于填充第一个列
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2，用于填充第二个列
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量3，用于填充第三个列
  private static final String ANY_TEXT_4 = "text4"; // 测试用的文本值常量4，用于填充第四个列

  private Put preparePut() { // 辅助方法：创建一个包含分区键和聚簇键的Put对象，用于测试准备
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名1和文本值1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚簇键，使用列名2和文本值2
    return new Put(partitionKey, clusteringKey); // 返回新创建的Put对象
  }

  @Test
  public void getPartitionKey_ProperKeyGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证构造函数中设置的分区键能否正确返回
    // Arrange
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 准备预期的分区键对象
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 准备聚簇键对象
    Put put = new Put(expected, clusteringKey); // 创建Put对象，传入预期的分区键和聚簇键

    // Act
    Key actual = put.getPartitionKey(); // 获取Put对象中的实际分区键

    // Assert
    Assertions.<Key>assertThat(expected).isEqualTo(actual); // 验证实际分区键与预期分区键相等
  }

  @Test
  public void getClusteringKey_ProperKeyGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证构造函数中设置的聚簇键能否正确返回
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 准备分区键对象
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_2); // 准备预期的聚簇键对象
    Put put = new Put(partitionKey, expected); // 创建Put对象，传入分区键和预期的聚簇键

    // Act
    Optional<Key> actual = put.getClusteringKey(); // 获取Put对象中的实际聚簇键，返回Optional包装

    // Assert
    assertThat(actual).isEqualTo(Optional.of(expected)); // 验证实际聚簇键与预期聚簇键相等
  }

  @Test
  public void getClusteringKey_ClusteringKeyNotGivenInConstructor_ShouldReturnNull() { // 测试方法：验证构造函数中未设置聚簇键时返回空Optional
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 准备分区键对象
    Put put = new Put(partitionKey); // 创建Put对象，仅传入分区键，不传入聚簇键

    // Act
    Optional<Key> actual = put.getClusteringKey(); // 获取Put对象中的实际聚簇键

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证返回的Optional为空，表示没有设置聚簇键
  }

  @Test
  public void withValue_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证使用withValue方法添加列值能否正确设置
    // Arrange
    Put put = preparePut(); // 准备Put对象
    TextColumn column2 = TextColumn.of(ANY_NAME_2, ANY_TEXT_2); // 创建第二个文本列对象
    TextColumn column1 = TextColumn.of(ANY_NAME_1, ANY_TEXT_1); // 创建第一个文本列对象

    // Act
    put.withValue(column1).withValue(column2); // 使用链式调用向Put对象添加两个列值

    // Assert
    assertThat(put.getValues()) // 验证Put对象的values集合包含正确的值映射
        .isEqualTo(
            ImmutableMap.of(
                column1.getName(),
                ScalarDbUtils.toValue(column1),
                column2.getName(),
                ScalarDbUtils.toValue(column2)));

    assertThat(put.getColumns()) // 验证Put对象的columns集合包含正确的列映射
        .isEqualTo(ImmutableMap.of(column1.getName(), column1, column2.getName(), column2));

    assertThat(put.getContainedColumnNames()).isEqualTo(ImmutableSet.of(ANY_NAME_1, ANY_NAME_2)); // 验证包含的列名集合正确

    assertThat(put.containsColumn(ANY_NAME_1)).isTrue(); // 验证Put对象包含列名1
    assertThat(put.isNullValue(ANY_NAME_1)).isFalse(); // 验证列名1的值不为null
    assertThat(put.getTextValue(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证列名1的文本值正确
    assertThat(put.getValueAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证列名1的对象值正确

    assertThat(put.containsColumn(ANY_NAME_2)).isTrue(); // 验证Put对象包含列名2
    assertThat(put.isNullValue(ANY_NAME_2)).isFalse(); // 验证列名2的值不为null
    assertThat(put.getTextValue(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证列名2的文本值正确
    assertThat(put.getValueAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证列名2的对象值正确
  }

  @Test
  public void withValue_ProperValuesGiven_ShouldReturnWhatsSet() { // 测试方法：验证使用withValue方法添加多种类型值能否正确设置
    // Arrange
    Put put = preparePut(); // 准备Put对象

    // Act
    put.withValue("val1", true) // 添加布尔值
        .withValue("val2", 5678) // 添加整数值
        .withValue("val3", 1234L) // 添加长整型值
        .withValue("val4", 4.56f) // 添加浮点数值
        .withValue("val5", 1.23) // 添加双精度浮点数值
        .withValue("val6", "string_value") // 添加字符串值
        .withValue("val7", "blob_value".getBytes(StandardCharsets.UTF_8)) // 添加字节数组类型的blob值
        .withValue("val8", ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8))); // 添加ByteBuffer类型的blob值

    // Assert
    Map<String, Value<?>> values = put.getValues(); // 获取Put对象的所有值
    assertThat(values.size()).isEqualTo(8); // 验证值的数量为8个
    assertThat(values.get("val1")).isEqualTo(new BooleanValue("val1", true)); // 验证val1为布尔值true
    assertThat(values.get("val2")).isEqualTo(new IntValue("val2", 5678)); // 验证val2为整型值5678
    assertThat(values.get("val3")).isEqualTo(new BigIntValue("val3", 1234L)); // 验证val3为长整型值1234L
    assertThat(values.get("val4")).isEqualTo(new FloatValue("val4", 4.56f)); // 验证val4为浮点值4.56f
    assertThat(values.get("val5")).isEqualTo(new DoubleValue("val5", 1.23)); // 验证val5为双精度值1.23
    assertThat(values.get("val6")).isEqualTo(new TextValue("val6", "string_value")); // 验证val6为文本值"string_value"
    assertThat(values.get("val7")) // 验证val7为blob值
        .isEqualTo(new BlobValue("val7", "blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(values.get("val8")) // 验证val8为blob值
        .isEqualTo(new BlobValue("val8", "blob_value2".getBytes(StandardCharsets.UTF_8)));

    Map<String, Column<?>> columns = put.getColumns(); // 获取Put对象的所有列
    assertThat(columns.size()).isEqualTo(8); // 验证列的数量为8个
    assertThat(columns.get("val1")).isEqualTo(BooleanColumn.of("val1", true)); // 验证val1列为布尔列
    assertThat(columns.get("val2")).isEqualTo(IntColumn.of("val2", 5678)); // 验证val2列为整型列
    assertThat(columns.get("val3")).isEqualTo(BigIntColumn.of("val3", 1234L)); // 验证val3列为长整型列
    assertThat(columns.get("val4")).isEqualTo(FloatColumn.of("val4", 4.56f)); // 验证val4列为浮点列
    assertThat(columns.get("val5")).isEqualTo(DoubleColumn.of("val5", 1.23)); // 验证val5列为双精度列
    assertThat(columns.get("val6")).isEqualTo(TextColumn.of("val6", "string_value")); // 验证val6列为文本列
    assertThat(columns.get("val7")) // 验证val7列为blob列
        .isEqualTo(BlobColumn.of("val7", "blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(columns.get("val8")) // 验证val8列为blob列
        .isEqualTo(BlobColumn.of("val8", "blob_value2".getBytes(StandardCharsets.UTF_8)));

    assertThat(put.getContainedColumnNames()) // 验证包含的列名集合
        .isEqualTo(ImmutableSet.of("val1", "val2", "val3", "val4", "val5", "val6", "val7", "val8"));

    assertThat(put.containsColumn("val1")).isTrue(); // 验证包含列val1
    assertThat(put.isNullValue("val1")).isFalse(); // 验证val1的值不为null
    assertThat(put.getBooleanValue("val1")).isTrue(); // 验证val1的布尔值为true
    assertThat(put.getValueAsObject("val1")).isEqualTo(true); // 验证val1的对象值为true

    assertThat(put.containsColumn("val2")).isTrue(); // 验证包含列val2
    assertThat(put.isNullValue("val2")).isFalse(); // 验证val2的值不为null
    assertThat(put.getIntValue("val2")).isEqualTo(5678); // 验证val2的整型值为5678
    assertThat(put.getValueAsObject("val2")).isEqualTo(5678); // 验证val2的对象值为5678

    assertThat(put.containsColumn("val3")).isTrue(); // 验证包含列val3
    assertThat(put.isNullValue("val3")).isFalse(); // 验证val3的值不为null
    assertThat(put.getBigIntValue("val3")).isEqualTo(1234L); // 验证val3的长整型值为1234L
    assertThat(put.getValueAsObject("val3")).isEqualTo(1234L); // 验证val3的对象值为1234L

    assertThat(put.containsColumn("val4")).isTrue(); // 验证包含列val4
    assertThat(put.isNullValue("val4")).isFalse(); // 验证val4的值不为null
    assertThat(put.getFloatValue("val4")).isEqualTo(4.56f); // 验证val4的浮点值为4.56f
    assertThat(put.getValueAsObject("val4")).isEqualTo(4.56f); // 验证val4的对象值为4.56f

    assertThat(put.containsColumn("val5")).isTrue(); // 验证包含列val5
    assertThat(put.isNullValue("val5")).isFalse(); // 验证val5的值不为null
    assertThat(put.getDoubleValue("val5")).isEqualTo(1.23); // 验证val5的双精度值为1.23
    assertThat(put.getValueAsObject("val5")).isEqualTo(1.23); // 验证val5的对象值为1.23

    assertThat(put.containsColumn("val6")).isTrue(); // 验证包含列val6
    assertThat(put.isNullValue("val6")).isFalse(); // 验证val6的值不为null
    assertThat(put.getTextValue("val6")).isEqualTo("string_value"); // 验证val6的文本值为"string_value"
    assertThat(put.getValueAsObject("val6")).isEqualTo("string_value"); // 验证val6的对象值为"string_value"

    assertThat(put.containsColumn("val7")).isTrue(); // 验证包含列val7
    assertThat(put.isNullValue("val7")).isFalse(); // 验证val7的值不为null
    assertThat(put.getBlobValue("val7")) // 验证val7的blob值
        .isEqualTo(ByteBuffer.wrap("blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsByteBuffer("val7")) // 验证val7的blob值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsBytes("val7")) // 验证val7的blob值为字节数组类型
        .isEqualTo("blob_value".getBytes(StandardCharsets.UTF_8));
    assertThat(put.getValueAsObject("val7")) // 验证val7的对象值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value".getBytes(StandardCharsets.UTF_8)));

    assertThat(put.containsColumn("val8")).isTrue(); // 验证包含列val8
    assertThat(put.isNullValue("val8")).isFalse(); // 验证val8的值不为null
    assertThat(put.getBlobValue("val8")) // 验证val8的blob值
        .isEqualTo(ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsByteBuffer("val8")) // 验证val8的blob值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsBytes("val8")) // 验证val8的blob值为字节数组类型
        .isEqualTo("blob_value2".getBytes(StandardCharsets.UTF_8));
    assertThat(put.getValueAsObject("val8")) // 验证val8的对象值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  public void withXXXValue_ProperValuesGiven_ShouldReturnWhatsSet() { // 测试方法：验证使用特定类型的with方法添加各种类型值包括null值能否正确设置
    // Arrange
    Put put = preparePut(); // 准备Put对象

    // Act
    put.withBooleanValue("val1", true) // 使用withBooleanValue方法添加布尔值
        .withIntValue("val2", 5678) // 使用withIntValue方法添加整型值
        .withBigIntValue("val3", 1234L) // 使用withBigIntValue方法添加长整型值
        .withFloatValue("val4", 4.56f) // 使用withFloatValue方法添加浮点值
        .withDoubleValue("val5", 1.23) // 使用withDoubleValue方法添加双精度值
        .withTextValue("val6", "string_value") // 使用withTextValue方法添加文本值
        .withBlobValue("val7", "blob_value".getBytes(StandardCharsets.UTF_8)) // 使用withBlobValue方法添加字节数组blob值
        .withBlobValue("val8", ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8))) // 使用withBlobValue方法添加ByteBuffer blob值
        .withBooleanValue("val9", null) // 使用withBooleanValue方法添加null布尔值
        .withIntValue("val10", null) // 使用withIntValue方法添加null整型值
        .withBigIntValue("val11", null) // 使用withBigIntValue方法添加null长整型值
        .withFloatValue("val12", null) // 使用withFloatValue方法添加null浮点值
        .withDoubleValue("val13", null) // 使用withDoubleValue方法添加null双精度值
        .withTextValue("val14", null) // 使用withTextValue方法添加null文本值
        .withBlobValue("val15", (ByteBuffer) null) // 使用withBlobValue方法添加null ByteBuffer值
        .withBlobValue("val16", (byte[]) null); // 使用withBlobValue方法添加null字节数组值

    // Assert
    Map<String, Value<?>> values = put.getValues(); // 获取Put对象的所有值
    assertThat(values.size()).isEqualTo(16); // 验证值的数量为16个
    assertThat(values.get("val1")).isEqualTo(new BooleanValue("val1", true)); // 验证val1为布尔值true
    assertThat(values.get("val2")).isEqualTo(new IntValue("val2", 5678)); // 验证val2为整型值5678
    assertThat(values.get("val3")).isEqualTo(new BigIntValue("val3", 1234L)); // 验证val3为长整型值1234L
    assertThat(values.get("val4")).isEqualTo(new FloatValue("val4", 4.56f)); // 验证val4为浮点值4.56f
    assertThat(values.get("val5")).isEqualTo(new DoubleValue("val5", 1.23)); // 验证val5为双精度值1.23
    assertThat(values.get("val6")).isEqualTo(new TextValue("val6", "string_value")); // 验证val6为文本值"string_value"
    assertThat(values.get("val7")) // 验证val7为blob值
        .isEqualTo(new BlobValue("val7", "blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(values.get("val8")) // 验证val8为blob值
        .isEqualTo(new BlobValue("val8", "blob_value2".getBytes(StandardCharsets.UTF_8)));
    assertThat(values).containsKey("val9"); // 验证包含键val9
    assertThat(values.get("val9")).isNull(); // 验证val9的值为null
    assertThat(values).containsKey("val10"); // 验证包含键val10
    assertThat(values.get("val10")).isNull(); // 验证val10的值为null
    assertThat(values).containsKey("val11"); // 验证包含键val11
    assertThat(values.get("val11")).isNull(); // 验证val11的值为null
    assertThat(values).containsKey("val12"); // 验证包含键val12
    assertThat(values.get("val12")).isNull(); // 验证val12的值为null
    assertThat(values).containsKey("val13"); // 验证包含键val13
    assertThat(values.get("val13")).isNull(); // 验证val13的值为null
    assertThat(values).containsKey("val14"); // 验证包含键val14
    assertThat(values.get("val14")).isEqualTo(new TextValue("val14", (String) null)); // 验证val14为null文本值
    assertThat(values).containsKey("val15"); // 验证包含键val15
    assertThat(values.get("val15")).isEqualTo(new BlobValue("val15", (ByteBuffer) null)); // 验证val15为null ByteBuffer值
    assertThat(values).containsKey("val16"); // 验证包含键val16
    assertThat(values.get("val16")).isEqualTo(new BlobValue("val16", (byte[]) null)); // 验证val16为null字节数组值

    Map<String, Column<?>> columns = put.getColumns(); // 获取Put对象的所有列
    assertThat(columns.size()).isEqualTo(16); // 验证列的数量为16个
    assertThat(columns.get("val1")).isEqualTo(BooleanColumn.of("val1", true)); // 验证val1列为布尔列
    assertThat(columns.get("val2")).isEqualTo(IntColumn.of("val2", 5678)); // 验证val2列为整型列
    assertThat(columns.get("val3")).isEqualTo(BigIntColumn.of("val3", 1234L)); // 验证val3列为长整型列
    assertThat(columns.get("val4")).isEqualTo(FloatColumn.of("val4", 4.56f)); // 验证val4列为浮点列
    assertThat(columns.get("val5")).isEqualTo(DoubleColumn.of("val5", 1.23)); // 验证val5列为双精度列
    assertThat(columns.get("val6")).isEqualTo(TextColumn.of("val6", "string_value")); // 验证val6列为文本列
    assertThat(columns.get("val7")) // 验证val7列为blob列
        .isEqualTo(BlobColumn.of("val7", "blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(columns.get("val8")) // 验证val8列为blob列
        .isEqualTo(BlobColumn.of("val8", "blob_value2".getBytes(StandardCharsets.UTF_8)));
    assertThat(columns.get("val9")).isEqualTo(BooleanColumn.ofNull("val9")); // 验证val9列为null布尔列
    assertThat(columns.get("val10")).isEqualTo(IntColumn.ofNull("val10")); // 验证val10列为null整型列
    assertThat(columns.get("val11")).isEqualTo(BigIntColumn.ofNull("val11")); // 验证val11列为null长整型列
    assertThat(columns.get("val12")).isEqualTo(FloatColumn.ofNull("val12")); // 验证val12列为null浮点列
    assertThat(columns.get("val13")).isEqualTo(DoubleColumn.ofNull("val13")); // 验证val13列为null双精度列
    assertThat(columns.get("val14")).isEqualTo(TextColumn.ofNull("val14")); // 验证val14列为null文本列
    assertThat(columns.get("val15")).isEqualTo(BlobColumn.ofNull("val15")); // 验证val15列为null blob列
    assertThat(columns.get("val16")).isEqualTo(BlobColumn.ofNull("val16")); // 验证val16列为null blob列

    assertThat(put.getContainedColumnNames()) // 验证包含的列名集合
        .isEqualTo(
            ImmutableSet.of(
                "val1", "val2", "val3", "val4", "val5", "val6", "val7", "val8", "val9", "val10",
                "val11", "val12", "val13", "val14", "val15", "val16"));

    assertThat(put.containsColumn("val1")).isTrue(); // 验证包含列val1
    assertThat(put.isNullValue("val1")).isFalse(); // 验证val1的值不为null
    assertThat(put.getBooleanValue("val1")).isTrue(); // 验证val1的布尔值为true
    assertThat(put.getValueAsObject("val1")).isEqualTo(true); // 验证val1的对象值为true

    assertThat(put.containsColumn("val2")).isTrue(); // 验证包含列val2
    assertThat(put.isNullValue("val2")).isFalse(); // 验证val2的值不为null
    assertThat(put.getIntValue("val2")).isEqualTo(5678); // 验证val2的整型值为5678
    assertThat(put.getValueAsObject("val2")).isEqualTo(5678); // 验证val2的对象值为5678

    assertThat(put.containsColumn("val3")).isTrue(); // 验证包含列val3
    assertThat(put.isNullValue("val3")).isFalse(); // 验证val3的值不为null
    assertThat(put.getBigIntValue("val3")).isEqualTo(1234L); // 验证val3的长整型值为1234L
    assertThat(put.getValueAsObject("val3")).isEqualTo(1234L); // 验证val3的对象值为1234L

    assertThat(put.containsColumn("val4")).isTrue(); // 验证包含列val4
    assertThat(put.isNullValue("val4")).isFalse(); // 验证val4的值不为null
    assertThat(put.getFloatValue("val4")).isEqualTo(4.56f); // 验证val4的浮点值为4.56f
    assertThat(put.getValueAsObject("val4")).isEqualTo(4.56f); // 验证val4的对象值为4.56f

    assertThat(put.containsColumn("val5")).isTrue(); // 验证包含列val5
    assertThat(put.isNullValue("val5")).isFalse(); // 验证val5的值不为null
    assertThat(put.getDoubleValue("val5")).isEqualTo(1.23); // 验证val5的双精度值为1.23
    assertThat(put.getValueAsObject("val5")).isEqualTo(1.23); // 验证val5的对象值为1.23

    assertThat(put.containsColumn("val6")).isTrue(); // 验证包含列val6
    assertThat(put.isNullValue("val6")).isFalse(); // 验证val6的值不为null
    assertThat(put.getTextValue("val6")).isEqualTo("string_value"); // 验证val6的文本值为"string_value"
    assertThat(put.getValueAsObject("val6")).isEqualTo("string_value"); // 验证val6的对象值为"string_value"

    assertThat(put.containsColumn("val7")).isTrue(); // 验证包含列val7
    assertThat(put.isNullValue("val7")).isFalse(); // 验证val7的值不为null
    assertThat(put.getBlobValue("val7")) // 验证val7的blob值
        .isEqualTo(ByteBuffer.wrap("blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsByteBuffer("val7")) // 验证val7的blob值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsBytes("val7")) // 验证val7的blob值为字节数组类型
        .isEqualTo("blob_value".getBytes(StandardCharsets.UTF_8));
    assertThat(put.getValueAsObject("val7")) // 验证val7的对象值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value".getBytes(StandardCharsets.UTF_8)));

    assertThat(put.containsColumn("val8")).isTrue(); // 验证包含列val8
    assertThat(put.isNullValue("val8")).isFalse(); // 验证val8的值不为null
    assertThat(put.getBlobValue("val8")) // 验证val8的blob值
        .isEqualTo(ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsByteBuffer("val8")) // 验证val8的blob值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8)));
    assertThat(put.getBlobValueAsBytes("val8")) // 验证val8的blob值为字节数组类型
        .isEqualTo("blob_value2".getBytes(StandardCharsets.UTF_8));
    assertThat(put.getValueAsObject("val8")) // 验证val8的对象值为ByteBuffer类型
        .isEqualTo(ByteBuffer.wrap("blob_value2".getBytes(StandardCharsets.UTF_8)));

    assertThat(put.containsColumn("val9")).isTrue(); // 验证包含列val9
    assertThat(put.isNullValue("val9")).isTrue(); // 验证val9的值为null
    assertThat(put.getBooleanValue("val9")).isFalse(); // 验证val9的布尔值为false（null值的默认返回值）
    assertThat(put.getValueAsObject("val9")).isNull(); // 验证val9的对象值为null

    assertThat(put.containsColumn("val10")).isTrue(); // 验证包含列val10
    assertThat(put.isNullValue("val10")).isTrue(); // 验证val10的值为null
    assertThat(put.getIntValue("val10")).isEqualTo(0); // 验证val10的整型值为0（null值的默认返回值）
    assertThat(put.getValueAsObject("val10")).isNull(); // 验证val10的对象值为null

    assertThat(put.containsColumn("val11")).isTrue(); // 验证包含列val11
    assertThat(put.isNullValue("val11")).isTrue(); // 验证val11的值为null
    assertThat(put.getBigIntValue("val11")).isEqualTo(0L); // 验证val11的长整型值为0L（null值的默认返回值）
    assertThat(put.getValueAsObject("val11")).isNull(); // 验证val11的对象值为null

    assertThat(put.containsColumn("val12")).isTrue(); // 验证包含列val12
    assertThat(put.isNullValue("val12")).isTrue(); // 验证val12的值为null
    assertThat(put.getFloatValue("val12")).isEqualTo(0.0F); // 验证val12的浮点值为0.0F（null值的默认返回值）
    assertThat(put.getValueAsObject("val12")).isNull(); // 验证val12的对象值为null

    assertThat(put.containsColumn("val13")).isTrue(); // 验证包含列val13
    assertThat(put.isNullValue("val13")).isTrue(); // 验证val13的值为null
    assertThat(put.getDoubleValue("val13")).isEqualTo(0.0); // 验证val13的双精度值为0.0（null值的默认返回值）
    assertThat(put.getValueAsObject("val13")).isNull(); // 验证val13的对象值为null

    assertThat(put.containsColumn("val14")).isTrue(); // 验证包含列val14
    assertThat(put.isNullValue("val14")).isTrue(); // 验证val14的值为null
    assertThat(put.getTextValue("val14")).isNull(); // 验证val14的文本值为null
    assertThat(put.getValueAsObject("val14")).isNull(); // 验证val14的对象值为null

    assertThat(put.containsColumn("val15")).isTrue(); // 验证包含列val15
    assertThat(put.isNullValue("val15")).isTrue(); // 验证val15的值为null
    assertThat(put.getBlobValue("val15")).isNull(); // 验证val15的blob值为null
    assertThat(put.getValueAsObject("val15")).isNull(); // 验证val15的对象值为null

    assertThat(put.containsColumn("val16")).isTrue(); // 验证包含列val16
    assertThat(put.isNullValue("val16")).isTrue(); // 验证val16的值为null
    assertThat(put.getBlobValue("val16")).isNull(); // 验证val16的blob值为null
    assertThat(put.getValueAsObject("val16")).isNull(); // 验证val16的对象值为null
  }

  @Test
  public void withValues_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证使用withValues方法批量添加值能否正确设置
    // Arrange
    Put put = preparePut(); // 准备Put对象
    TextValue value1 = new TextValue(ANY_NAME_1, ANY_TEXT_1); // 创建第一个文本值对象
    TextValue value2 = new TextValue(ANY_NAME_2, ANY_TEXT_2); // 创建第二个文本值对象

    // Act
    put.withValues(Arrays.asList(value1, value2)); // 使用withValues方法批量添加两个值

    // Assert
    assertThat(put.getValues()) // 验证Put对象的values集合包含正确的值映射
        .isEqualTo(ImmutableMap.of(value1.getName(), value1, value2.getName(), value2));

    assertThat(put.getColumns()) // 验证Put对象的columns集合包含正确的列映射
        .isEqualTo(
            ImmutableMap.of(
                value1.getName(),
                ScalarDbUtils.toColumn(value1),
                value2.getName(),
                ScalarDbUtils.toColumn(value2)));

    assertThat(put.getContainedColumnNames()).isEqualTo(ImmutableSet.of(ANY_NAME_1, ANY_NAME_2)); // 验证包含的列名集合正确

    assertThat(put.containsColumn(ANY_NAME_1)).isTrue(); // 验证包含列名1
    assertThat(put.isNullValue(ANY_NAME_1)).isFalse(); // 验证列名1的值不为null
    assertThat(put.getTextValue(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证列名1的文本值正确
    assertThat(put.getValueAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证列名1的对象值正确

    assertThat(put.containsColumn(ANY_NAME_2)).isTrue(); // 验证包含列名2
    assertThat(put.isNullValue(ANY_NAME_2)).isFalse(); // 验证列名2的值不为null
    assertThat(put.getTextValue(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证列名2的文本值正确
    assertThat(put.getValueAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证列名2的对象值正确
  }

  @Test
  public void getColumns_TryToModifyReturned_ShouldThrowException() { // 测试方法：验证尝试修改getColumns返回的集合会抛出异常
    // Arrange
    Put put = preparePut(); // 准备Put对象
    TextColumn column1 = TextColumn.of(ANY_NAME_1, ANY_TEXT_1); // 创建第一个文本列对象
    TextColumn column2 = TextColumn.of(ANY_NAME_2, ANY_TEXT_2); // 创建第二个文本列对象
    put.withValue(column1).withValue(column2); // 向Put对象添加两个列值

    // Act Assert
    Map<String, Column<?>> values = put.getColumns(); // 获取Put对象的columns集合
    assertThatThrownBy(() -> values.put(ANY_NAME_3, TextColumn.of(ANY_NAME_3, ANY_TEXT_3))) // 尝试向集合添加新列
        .isInstanceOf(UnsupportedOperationException.class); // 验证抛出UnsupportedOperationException异常
  }

  @Test
  public void withConsistency_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证使用withConsistency方法设置一致性级别能否正确设置
    // Arrange
    Put put = preparePut(); // 准备Put对象
    Consistency expected = Consistency.EVENTUAL; // 准备预期的一致性级别为EVENTUAL

    // Act
    put.withConsistency(expected); // 设置Put对象的一致性级别

    // Assert
    assertThat(expected).isEqualTo(put.getConsistency()); // 验证实际一致性级别与预期一致
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证构造函数传入null会抛出NullPointerException
    // Act Assert
    assertThatThrownBy(() -> new Put((Key) null)).isInstanceOf(NullPointerException.class); // 验证抛出NullPointerException异常
  }

  @Test
  public void constructor_PutGiven_ShouldCopyProperly() { // 测试方法：验证使用Put对象作为参数的拷贝构造函数能否正确复制
    // Arrange
    Put put =
        preparePut() // 准备Put对象
            .withValue("c1", 1) // 添加一个整型值
            .withCondition(ConditionBuilder.putIfExists()) // 设置条件为putIfExists
            .withConsistency(Consistency.EVENTUAL) // 设置一致性级别为EVENTUAL
            .forNamespace("n1") // 设置命名空间为n1
            .forTable("t1"); // 设置表名为t1

    // Act
    Put actual = new Put(put); // 使用拷贝构造函数创建新的Put对象

    // Assert
    assertThat(actual).isEqualTo(put); // 验证新对象与原对象相等
  }

  @Test
  public void equals_SameInstanceGiven_ShouldReturnTrue() { // 测试方法：验证equals方法对同一实例返回true
    // Arrange
    Put put = preparePut(); // 准备Put对象

    // Act
    @SuppressWarnings("SelfEquals")
    boolean ret = put.equals(put); // 调用equals方法比较对象与自身

    // Assert
    assertThat(ret).isTrue(); // 验证返回true
  }

  @Test
  public void equals_SamePutGiven_ShouldReturnTrue() { // 测试方法：验证equals方法对相同内容的Put对象返回true
    // Arrange
    Put put = preparePut(); // 准备第一个Put对象
    Put another = preparePut(); // 准备第二个Put对象，内容相同

    // Act
    boolean ret = put.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(ret).isTrue(); // 验证返回true
    assertThat(put.hashCode()).isEqualTo(another.hashCode()); // 验证两个对象的hashCode相等
  }

  @Test
  public void equals_SamePutWithPutIfExistsGiven_ShouldReturnTrue() { // 测试方法：验证equals方法对相同内容且都有putIfExists条件的Put对象返回true
    // Arrange
    Put put = preparePut().withCondition(ConditionBuilder.putIfExists()); // 准备第一个Put对象，设置putIfExists条件
    Put another = preparePut().withCondition(ConditionBuilder.putIfExists()); // 准备第二个Put对象，设置相同的putIfExists条件

    // Act
    boolean ret = put.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(ret).isTrue(); // 验证返回true
    assertThat(put.hashCode()).isEqualTo(another.hashCode()); // 验证两个对象的hashCode相等
  }

  @Test
  public void equals_SamePutWithPutIfNotExistsGiven_ShouldReturnTrue() { // 测试方法：验证equals方法对相同内容且都有putIfNotExists条件的Put对象返回true
    // Arrange
    Put put = preparePut().withCondition(ConditionBuilder.putIfNotExists()); // 准备第一个Put对象，设置putIfNotExists条件
    Put another = preparePut().withCondition(ConditionBuilder.putIfNotExists()); // 准备第二个Put对象，设置相同的putIfNotExists条件

    // Act
    boolean ret = put.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(ret).isTrue(); // 验证返回true
    assertThat(put.hashCode()).isEqualTo(another.hashCode()); // 验证两个对象的hashCode相等
  }

  @Test
  public void equals_PutWithDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证equals方法对不同值的Put对象返回false
    // Arrange
    Put put = preparePut(); // 准备第一个Put对象
    put.withValue(ANY_NAME_3, ANY_TEXT_3); // 添加一个值为text3的列
    Put another = preparePut(); // 准备第二个Put对象
    another.withValue(ANY_NAME_3, ANY_TEXT_4); // 添加一个值为text4的列，与第一个对象不同

    // Act
    boolean ret = put.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 验证返回false
    assertThat(put.hashCode()).isNotEqualTo(another.hashCode()); // 验证两个对象的hashCode不相等
  }

  @Test
  public void equals_PutWithDifferentConditionsGiven_ShouldReturnFalse() { // 测试方法：验证equals方法对不同条件的Put对象返回false
    // Arrange
    Put put = preparePut(); // 准备第一个Put对象
    put.withCondition(ConditionBuilder.putIfExists()); // 设置putIfExists条件
    Put another = preparePut(); // 准备第二个Put对象
    another.withCondition(ConditionBuilder.putIfNotExists()); // 设置putIfNotExists条件，与第一个对象不同

    // Act
    boolean ret = put.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 验证返回false
    assertThat(put.hashCode()).isNotEqualTo(another.hashCode()); // 验证两个对象的hashCode不相等
  }

  @Test
  public void getAttribute_ShouldReturnProperValues() { // 测试方法：验证getAttribute方法能正确返回设置的属性值
    // Arrange
    Put put =
        Put.newBuilder() // 使用builder模式创建Put对象
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(Key.ofText("pk", "pv")) // 设置分区键
            .attribute("a1", "v1") // 添加单个属性a1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性a2和a3
            .build(); // 构建Put对象

    // Act Assert
    assertThat(put.getAttribute("a1")).hasValue("v1"); // 验证属性a1的值为v1
    assertThat(put.getAttribute("a2")).hasValue("v2"); // 验证属性a2的值为v2
    assertThat(put.getAttribute("a3")).hasValue("v3"); // 验证属性a3的值为v3
    assertThat(put.getAttributes()).isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 验证所有属性映射正确
  }

  @Test
  public void getDateValue_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证getDateValue方法能正确返回设置的日期值
    // Arrange
    LocalDate anyDate = LocalDate.of(1234, 5, 6); // 准备测试用的日期对象
    DateColumn dateCol = DateColumn.of("date_col", anyDate); // 创建日期列对象
    TextColumn key = TextColumn.of("foo_col", "foo"); // 创建文本列对象作为键
    Put put =
        new Put( // 使用构造函数创建Put对象
            "ns", // 命名空间
            "tbl", // 表名
            Key.of(), // 空键
            null, // 聚簇键为null
            null, // 条件为null
            ImmutableMap.of(), // 空的值映射
            null, // 一致性级别为null
            ImmutableMap.of( // 列映射
                "foo_col",
                key,
                "date_col",
                dateCol,
                "bool_col",
                BooleanColumn.of("bool_col", true)));

    // Act
    LocalDate actualDate = put.getDateValue("date_col"); // 获取date_col列的日期值

    // Assert
    assertThat(actualDate).isEqualTo(anyDate); // 验证实际日期与预期日期相等
  }

  @Test
  public void getTimeValue_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证getTimeValue方法能正确返回设置的时间值
    // Arrange
    LocalTime anyTime = LocalTime.ofSecondOfDay(12345); // 准备测试用的时间对象
    TimeColumn timeCol = TimeColumn.of("date_col", anyTime); // 创建时间列对象

    Put put =
        new Put( // 使用构造函数创建Put对象
            "ns", // 命名空间
            "tbl", // 表名
            Key.of(), // 空键
            null, // 聚簇键为null
            null, // 条件为null
            ImmutableMap.of(), // 空的值映射
            null, // 一致性级别为null
            ImmutableMap.of( // 列映射
                "foo_col",
                TextColumn.of("foo_col", "foo"),
                "time_col",
                timeCol,
                "bool_col",
                BooleanColumn.of("bool_col", true)));

    // Act
    LocalTime actualTime = put.getTimeValue("time_col"); // 获取time_col列的时间值

    // Assert
    assertThat(actualTime).isEqualTo(anyTime); // 验证实际时间与预期时间相等
  }

  @Test
  public void getTimestampValue_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证getTimestampValue方法能正确返回设置的时间戳值
    // Arrange
    LocalDateTime anyTimestamp =
        LocalDateTime.of(LocalDate.of(1234, 5, 6), LocalTime.ofSecondOfDay(12345)); // 准备测试用的时间戳对象
    TimestampColumn timestampColumn = TimestampColumn.of("timestamp_col", anyTimestamp); // 创建时间戳列对象
    TextColumn key = TextColumn.of("foo_col", "foo"); // 创建文本列对象作为键
    Put put =
        new Put( // 使用构造函数创建Put对象
            "ns", // 命名空间
            "tbl", // 表名
            Key.of(), // 空键
            null, // 聚簇键为null
            null, // 条件为null
            ImmutableMap.of(), // 空的值映射
            null, // 一致性级别为null
            ImmutableMap.of( // 列映射
                "foo_col",
                key,
                "timestamp_col",
                timestampColumn,
                "bool_col",
                BooleanColumn.of("bool_col", true)));

    // Act
    LocalDateTime actualTimestamp = put.getTimestampValue("timestamp_col"); // 获取timestamp_col列的时间戳值

    // Assert
    assertThat(actualTimestamp).isEqualTo(anyTimestamp); // 验证实际时间戳与预期时间戳相等
  }

  @Test
  public void getTimestampTZValue_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证getTimestampTZValue方法能正确返回设置的带时区时间戳值
    // Arrange
    Instant anyInstant = Instant.ofEpochSecond(12355); // 准备测试用的带时区时间戳对象
    TimestampTZColumn timestampTZColumn = TimestampTZColumn.of("timestamp_col", anyInstant); // 创建带时区时间戳列对象
    TextColumn key = TextColumn.of("foo_col", "foo"); // 创建文本列对象作为键
    Put put =
        new Put( // 使用构造函数创建Put对象
            "ns", // 命名空间
            "tbl", // 表名
            Key.of(), // 空键
            null, // 聚簇键为null
            null, // 条件为null
            ImmutableMap.of(), // 空的值映射
            null, // 一致性级别为null
            ImmutableMap.of( // 列映射
                "foo_col",
                key,
                "timestampTZ_col",
                timestampTZColumn,
                "bool_col",
                BooleanColumn.of("bool_col", true)));

    // Act
    Instant actualTimestampTZ = put.getTimestampTZValue("timestampTZ_col"); // 获取timestampTZ_col列的带时区时间戳值

    // Assert
    assertThat(actualTimestampTZ).isEqualTo(anyInstant); // 验证实际带时区时间戳与预期带时区时间戳相等
  }
}
