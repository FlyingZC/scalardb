package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.Key;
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
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class UpsertBuilderTest { // UpsertBuilder的单元测试类，用于测试Upsert构建器的各种构建场景和参数设置
  private static final String NAMESPACE_1 = "namespace1"; // 定义第一个命名空间常量，用于测试不同命名空间的Upsert构建
  private static final String NAMESPACE_2 = "namespace2"; // 定义第二个命名空间常量，用于测试命名空间更新功能

  private static final String TABLE_1 = "table1"; // 定义第一个表名常量，用于测试不同表的Upsert构建
  private static final String TABLE_2 = "table2"; // 定义第二个表名常量，用于测试表名更新功能

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义任意日期测试值，使用DateColumn的最大值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义任意时间测试值，使用TimeColumn的最大值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义任意时间戳测试值，使用TimestampColumn的最大值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义任意带时区时间戳测试值，使用TimestampTZColumn的最大值

  @Mock private Key partitionKey1; // 使用Mockito创建第一个分区键的模拟对象，用于测试
  @Mock private Key partitionKey2; // 使用Mockito创建第二个分区键的模拟对象，用于测试分区键更新
  @Mock private Key clusteringKey1; // 使用Mockito创建第一个聚类键的模拟对象，用于测试
  @Mock private Key clusteringKey2; // 使用Mockito创建第二个聚类键的模拟对象，用于测试聚类键更新

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解的模拟对象，并立即关闭以释放资源
  }

  @Test
  public void build_WithMandatoryParameters_ShouldBuildUpsertWithMandatoryParameters() { // 测试仅使用必需参数构建Upsert对象的功能
    // Arrange Act
    Upsert actual = Upsert.newBuilder().table(TABLE_1).partitionKey(partitionKey1).build(); // 使用表名和分区键构建Upsert对象

    // Assert
    assertThat(actual.forNamespace()).isEmpty(); // 验证命名空间为空，因为构建时未设置命名空间
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证表名正确设置为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键正确设置为partitionKey1
    assertThat(actual.getClusteringKey()).isEmpty(); // 验证聚类键为空，因为构建时未设置聚类键
    assertThat(actual.getColumns()).isEmpty(); // 验证列集合为空，因为构建时未添加任何列值
  }

  @Test
  public void build_WithClusteringKey_ShouldBuildUpsertWithClusteringKey() { // 测试使用聚类键构建Upsert对象的功能
    // Arrange Act
    Upsert actual = // 构建包含命名空间、表名、分区键和聚类键的Upsert对象
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .clusteringKey(clusteringKey1)
            .build();

    // Assert
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证命名空间正确设置为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证表名正确设置为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键正确设置为partitionKey1
    assertThat(actual.getClusteringKey()).hasValue(clusteringKey1); // 验证聚类键正确设置为clusteringKey1
    assertThat(actual.getColumns()).isEmpty(); // 验证列集合为空，因为构建时未添加任何列值
  }

  @Test
  public void build_WithAllParameters_ShouldBuildUpsertCorrectly() { // 测试使用所有参数构建Upsert对象的功能，包括所有数据类型和属性
    // Arrange Act
    Upsert actual = // 构建包含所有参数的Upsert对象，包括命名空间、表名、分区键、聚类键、各种类型的列值、属性和标签
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .clusteringKey(clusteringKey1)
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加第一个大整数列，使用基本类型
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加第二个大整数列，使用包装类型
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加第一个二进制大对象列，使用字节数组
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加第二个二进制大对象列，使用ByteBuffer
            .booleanValue("bool1", true) // 添加第一个布尔列，使用基本类型
            .booleanValue("bool2", Boolean.TRUE) // 添加第二个布尔列，使用包装类型
            .doubleValue("double1", Double.MAX_VALUE) // 添加第一个双精度浮点列，使用基本类型
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加第二个双精度浮点列，使用包装类型
            .floatValue("float1", Float.MAX_VALUE) // 添加第一个单精度浮点列，使用基本类型
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加第二个单精度浮点列，使用包装类型
            .intValue("int1", Integer.MAX_VALUE) // 添加第一个整数列，使用基本类型
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加第二个整数列，使用包装类型
            .textValue("text", "a_value") // 添加文本列
            .dateValue("date", ANY_DATE) // 添加日期列
            .timeValue("time", ANY_TIME) // 添加时间列
            .timestampValue("timestamp", ANY_TIMESTAMP) // 添加时间戳列
            .timestampTZValue("timestamptz", ANY_TIMESTAMPTZ) // 添加带时区时间戳列
            .value(TextColumn.of("text2", "another_value")) // 使用Column对象添加文本列
            .attribute("a1", "v1") // 添加单个属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加多个属性
            .readTag("policyName1", "readTag") // 添加读标签，用于ABAC访问控制
            .writeTag("policyName2", "writeTag") // 添加写标签，用于ABAC访问控制
            .build();

    // Assert
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证命名空间正确设置为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证表名正确设置为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键正确设置为partitionKey1
    assertThat(actual.getClusteringKey()).hasValue(clusteringKey1); // 验证聚类键正确设置为clusteringKey1
    assertThat(actual.getColumns().size()).isEqualTo(18); // 验证列的数量为18个
    assertThat(actual.getColumns().get("bigint1").getBigIntValue()) // 验证第一个大整数列的值
        .isEqualTo(BigIntColumn.MAX_VALUE);
    assertThat(actual.getColumns().get("bigint2").getBigIntValue()) // 验证第二个大整数列的值
        .isEqualTo(Long.valueOf(BigIntColumn.MAX_VALUE));
    assertThat(actual.getColumns().get("blob1").getBlobValueAsBytes()) // 验证第一个二进制大对象列的值
        .isEqualTo("blob".getBytes(StandardCharsets.UTF_8));
    assertThat(actual.getColumns().get("blob2").getBlobValueAsByteBuffer()) // 验证第二个二进制大对象列的值
        .isEqualTo(ByteBuffer.allocate(1));
    assertThat(actual.getColumns().get("bool1").getBooleanValue()).isTrue(); // 验证第一个布尔列的值为true
    assertThat(actual.getColumns().get("bool2").getBooleanValue()).isTrue(); // 验证第二个布尔列的值为true
    assertThat(actual.getColumns().get("double1").getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证第一个双精度浮点列的值
    assertThat(actual.getColumns().get("double2").getDoubleValue()) // 验证第二个双精度浮点列的值
        .isEqualTo(Double.valueOf(Double.MAX_VALUE));
    assertThat(actual.getColumns().get("float1").getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证第一个单精度浮点列的值
    assertThat(actual.getColumns().get("float2").getFloatValue()) // 验证第二个单精度浮点列的值
        .isEqualTo(Float.valueOf(Float.MAX_VALUE));
    assertThat(actual.getColumns().get("int1").getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证第一个整数列的值
    assertThat(actual.getColumns().get("int2").getIntValue()) // 验证第二个整数列的值
        .isEqualTo(Integer.valueOf(Integer.MAX_VALUE));
    assertThat(actual.getColumns().get("text").getTextValue()).isEqualTo("a_value"); // 验证文本列的值
    assertThat(actual.getColumns().get("date").getDateValue()).isEqualTo(ANY_DATE); // 验证日期列的值
    assertThat(actual.getColumns().get("time").getTimeValue()).isEqualTo(ANY_TIME); // 验证时间列的值
    assertThat(actual.getColumns().get("timestamp").getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证时间戳列的值
    assertThat(actual.getColumns().get("timestamptz").getTimestampTZValue()) // 验证带时区时间戳列的值
        .isEqualTo(ANY_TIMESTAMPTZ);
    assertThat(actual.getColumns().get("text2").getTextValue()).isEqualTo("another_value"); // 验证第二个文本列的值
    assertThat(actual.getAttributes()) // 验证属性集合，包括手动添加的属性和自动生成的标签属性
        .isEqualTo(
            ImmutableMap.of(
                "a1", // 手动添加的属性a1
                "v1",
                "a2", // 批量添加的属性a2
                "v2",
                "a3", // 批量添加的属性a3
                "v3",
                AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 自动生成的读标签属性键
                "readTag",
                AbacOperationAttributes.WRITE_TAG_PREFIX + "policyName2", // 自动生成的写标签属性键
                "writeTag"));
  }

  @Test
  public void build_WithAllValuesToNull_ShouldBuildUpsertCorrectly() { // 测试将所有列值设置为null的Upsert构建功能
    // Arrange Act
    Upsert actual = // 构建Upsert对象，所有列值都设置为null
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .bigIntValue("bigint", null) // 将大整数列设置为null
            .blobValue("blob1", (byte[]) null) // 将二进制大对象列设置为null，使用字节数组类型
            .blobValue("blob2", (ByteBuffer) null) // 将二进制大对象列设置为null，使用ByteBuffer类型
            .booleanValue("bool", null) // 将布尔列设置为null
            .doubleValue("double", null) // 将双精度浮点列设置为null
            .floatValue("float", null) // 将单精度浮点列设置为null
            .intValue("int", null) // 将整数列设置为null
            .textValue("text", null) // 将文本列设置为null
            .dateValue("date", null) // 将日期列设置为null
            .timeValue("time", null) // 将时间列设置为null
            .timestampValue("timestamp", null) // 将时间戳列设置为null
            .timestampTZValue("timestamptz", null) // 将带时区时间戳列设置为null
            .build();

    // Assert
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证命名空间正确设置为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证表名正确设置为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键正确设置为partitionKey1
    assertThat(actual.getClusteringKey()).isEmpty(); // 验证聚类键为空
    assertThat(actual.getColumns().size()).isEqualTo(12); // 验证列的数量为12个
    assertThat(actual.getColumns().get("bigint").hasNullValue()).isTrue(); // 验证大整数列的值为null
    assertThat(actual.getColumns().get("blob1").hasNullValue()).isTrue(); // 验证第一个二进制大对象列的值为null
    assertThat(actual.getColumns().get("blob2").hasNullValue()).isTrue(); // 验证第二个二进制大对象列的值为null
    assertThat(actual.getColumns().get("bool").hasNullValue()).isTrue(); // 验证布尔列的值为null
    assertThat(actual.getColumns().get("double").hasNullValue()).isTrue(); // 验证双精度浮点列的值为null
    assertThat(actual.getColumns().get("float").hasNullValue()).isTrue(); // 验证单精度浮点列的值为null
    assertThat(actual.getColumns().get("int").hasNullValue()).isTrue(); // 验证整数列的值为null
    assertThat(actual.getColumns().get("text").hasNullValue()).isTrue(); // 验证文本列的值为null
    assertThat(actual.getColumns().get("date").hasNullValue()).isTrue(); // 验证日期列的值为null
    assertThat(actual.getColumns().get("time").hasNullValue()).isTrue(); // 验证时间列的值为null
    assertThat(actual.getColumns().get("timestamp").hasNullValue()).isTrue(); // 验证时间戳列的值为null
    assertThat(actual.getColumns().get("timestamptz").hasNullValue()).isTrue(); // 验证带时区时间戳列的值为null
  }

  @Test
  public void build_WithTwoValueUsingSameColumnName_ShouldBuildUpsertCorrectly() { // 测试使用相同列名多次设置值时的覆盖行为
    // Arrange Act
    Upsert actual = // 构建Upsert对象，对同一列名"bigint"先设置为null，后设置为文本值
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .bigIntValue("bigint", null) // 第一次设置bigint列为null
            .textValue("bigint", "a_value") // 第二次设置bigint列为文本值，应该覆盖之前的null值
            .build();

    // Assert
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证命名空间正确设置为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证表名正确设置为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键正确设置为partitionKey1
    assertThat(actual.getClusteringKey()).isEmpty(); // 验证聚类键为空
    assertThat(actual.getColumns().size()).isEqualTo(1); // 验证列的数量为1个，因为相同列名会覆盖
    assertThat(actual.getColumns().get("bigint").getTextValue()).isEqualTo("a_value"); // 验证bigint列的最终值为文本值"a_value"
  }

  @Test
  public void build_FromExistingWithoutChange_ShouldCopy() { // 测试从现有Upsert对象构建新Upsert对象，不进行任何修改
    // Arrange
    Upsert existingUpsert = // 创建一个包含所有参数的现有Upsert对象
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .clusteringKey(clusteringKey1)
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE)
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE))
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8))
            .blobValue("blob2", ByteBuffer.allocate(1))
            .booleanValue("bool1", true)
            .booleanValue("bool2", Boolean.TRUE)
            .doubleValue("double1", Double.MAX_VALUE)
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE))
            .floatValue("float1", Float.MAX_VALUE)
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE))
            .intValue("int1", Integer.MAX_VALUE)
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE))
            .textValue("text", "a_value")
            .dateValue("date", ANY_DATE)
            .timeValue("time", ANY_TIME)
            .timestampValue("timestamp", ANY_TIMESTAMP)
            .timestampTZValue("timestamptz", ANY_TIMESTAMPTZ)
            .value(TextColumn.of("text2", "another_value"))
            .build();

    // Act
    Upsert newUpsert = Upsert.newBuilder(existingUpsert).build(); // 从现有Upsert对象构建新Upsert对象，不进行任何修改

    // Assert
    assertThat(newUpsert).isEqualTo(existingUpsert); // 验证新Upsert对象与现有Upsert对象相等
  }

  @Test
  public void build_FromExistingAndUpdateAllParameters_ShouldBuildUpsertWithUpdatedParameters() { // 测试从现有Upsert对象构建新Upsert对象，并更新所有参数
    // Arrange
    Upsert existingUpsert1 = // 创建第一个现有Upsert对象，包含各种列值和属性
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .clusteringKey(clusteringKey1)
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE)
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE))
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8))
            .blobValue("blob2", ByteBuffer.allocate(1))
            .booleanValue("bool1", true)
            .booleanValue("bool2", Boolean.TRUE)
            .doubleValue("double1", Double.MAX_VALUE)
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE))
            .floatValue("float1", Float.MAX_VALUE)
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE))
            .intValue("int1", Integer.MAX_VALUE)
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE))
            .textValue("text", "a_value")
            .dateValue("date", DateColumn.MAX_VALUE)
            .timeValue("time", TimeColumn.MAX_VALUE)
            .timestampValue("timestamp", TimestampColumn.MAX_VALUE)
            .timestampTZValue("timestamptz", TimestampTZColumn.MAX_VALUE)
            .value(TextColumn.of("text2", "another_value"))
            .attribute("a1", "v1")
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3"))
            .build();
    Upsert existingUpsert2 = // 创建第二个现有Upsert对象，包含标签
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .clusteringKey(clusteringKey1)
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE)
            .readTag("policyName1", "readTag")
            .writeTag("policyName2", "writeTag")
            .build();

    // Act
    Upsert newUpsert1 = // 从第一个现有Upsert对象构建新Upsert对象，并更新所有参数
        Upsert.newBuilder(existingUpsert1)
            .namespace(NAMESPACE_2) // 更新命名空间为NAMESPACE_2
            .table(TABLE_2) // 更新表名为TABLE_2
            .partitionKey(partitionKey2) // 更新分区键为partitionKey2
            .clusteringKey(clusteringKey2) // 更新聚类键为clusteringKey2
            .clearValues() // 清除所有列值
            .bigIntValue("bigint1", BigIntColumn.MIN_VALUE) // 重新设置大整数列值为最小值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MIN_VALUE))
            .blobValue("blob1", "foo".getBytes(StandardCharsets.UTF_8)) // 重新设置二进制大对象列值
            .blobValue("blob2", ByteBuffer.allocate(2))
            .booleanValue("bool1", false) // 重新设置布尔列值为false
            .booleanValue("bool2", Boolean.FALSE)
            .doubleValue("double1", Double.MIN_VALUE) // 重新设置双精度浮点列值为最小值
            .doubleValue("double2", Double.valueOf(Double.MIN_VALUE))
            .floatValue("float1", Float.MIN_VALUE) // 重新设置单精度浮点列值为最小值
            .floatValue("float2", Float.valueOf(Float.MIN_VALUE))
            .intValue("int1", Integer.MIN_VALUE) // 重新设置整数列值为最小值
            .intValue("int2", Integer.valueOf(Integer.MIN_VALUE))
            .textValue("text", "another_value") // 重新设置文本列值
            .dateValue("date1", LocalDate.ofEpochDay(123)) // 添加新的日期列
            .timeValue("time1", LocalTime.ofSecondOfDay(456)) // 添加新的时间列
            .timestampValue(
                "timestamp1", LocalDateTime.of(LocalDate.ofEpochDay(12354), LocalTime.NOON)) // 添加新的时间戳列
            .timestampTZValue("timestampTZ1", Instant.ofEpochSecond(-12)) // 添加新的带时区时间戳列
            .value(TextColumn.of("text2", "foo")) // 重新设置文本列值
            .clearAttributes() // 清除所有属性
            .attribute("a4", "v4") // 重新添加单个属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 批量添加多个属性
            .clearAttribute("a7") // 清除属性a7
            .readTag("policyName1", "readTag") // 添加读标签
            .writeTag("policyName2", "writeTag") // 添加写标签
            .build();
    Upsert newUpsert2 = // 从第二个现有Upsert对象构建新Upsert对象，并清除标签
        Upsert.newBuilder(existingUpsert2)
            .clearReadTag("policyName1") // 清除读标签
            .clearWriteTag("policyName2") // 清除写标签
            .build();

    // Assert
    assertThat(newUpsert1.forNamespace()).hasValue(NAMESPACE_2); // 验证命名空间更新为NAMESPACE_2
    assertThat(newUpsert1.forTable()).hasValue(TABLE_2); // 验证表名更新为TABLE_2
    Assertions.<Key>assertThat(newUpsert1.getPartitionKey()).isEqualTo(partitionKey2); // 验证分区键更新为partitionKey2
    assertThat(newUpsert1.getClusteringKey()).hasValue(clusteringKey2); // 验证聚类键更新为clusteringKey2
    assertThat(newUpsert1.getColumns().size()).isEqualTo(18); // 验证列的数量为18个
    assertThat(newUpsert1.getColumns().get("bigint1").getBigIntValue()) // 验证第一个大整数列的值更新为最小值
        .isEqualTo(BigIntColumn.MIN_VALUE);
    assertThat(newUpsert1.getColumns().get("bigint2").getBigIntValue()) // 验证第二个大整数列的值更新为最小值
        .isEqualTo(Long.valueOf(BigIntColumn.MIN_VALUE));
    assertThat(newUpsert1.getColumns().get("blob1").getBlobValueAsBytes()) // 验证第一个二进制大对象列的值更新
        .isEqualTo("foo".getBytes(StandardCharsets.UTF_8));
    assertThat(newUpsert1.getColumns().get("blob2").getBlobValueAsByteBuffer()) // 验证第二个二进制大对象列的值更新
        .isEqualTo(ByteBuffer.allocate(2));
    assertThat(newUpsert1.getColumns().get("bool1").getBooleanValue()).isFalse(); // 验证第一个布尔列的值更新为false
    assertThat(newUpsert1.getColumns().get("bool2").getBooleanValue()).isFalse(); // 验证第二个布尔列的值更新为false
    assertThat(newUpsert1.getColumns().get("double1").getDoubleValue()).isEqualTo(Double.MIN_VALUE); // 验证第一个双精度浮点列的值更新为最小值
    assertThat(newUpsert1.getColumns().get("double2").getDoubleValue()) // 验证第二个双精度浮点列的值更新为最小值
        .isEqualTo(Double.valueOf(Double.MIN_VALUE));
    assertThat(newUpsert1.getColumns().get("float1").getFloatValue()).isEqualTo(Float.MIN_VALUE); // 验证第一个单精度浮点列的值更新为最小值
    assertThat(newUpsert1.getColumns().get("float2").getFloatValue()) // 验证第二个单精度浮点列的值更新为最小值
        .isEqualTo(Float.valueOf(Float.MIN_VALUE));
    assertThat(newUpsert1.getColumns().get("int1").getIntValue()).isEqualTo(Integer.MIN_VALUE); // 验证第一个整数列的值更新为最小值
    assertThat(newUpsert1.getColumns().get("int2").getIntValue()) // 验证第二个整数列的值更新为最小值
        .isEqualTo(Integer.valueOf(Integer.MIN_VALUE));
    assertThat(newUpsert1.getColumns().get("text").getTextValue()).isEqualTo("another_value"); // 验证文本列的值更新
    assertThat(newUpsert1.getColumns().get("text2").getTextValue()).isEqualTo("foo"); // 验证第二个文本列的值更新
    assertThat(newUpsert1.getColumns().get("date1").getDateValue()) // 验证新增日期列的值
        .isEqualTo(LocalDate.ofEpochDay(123));
    assertThat(newUpsert1.getColumns().get("time1").getTimeValue()) // 验证新增时间列的值
        .isEqualTo(LocalTime.ofSecondOfDay(456));
    assertThat(newUpsert1.getColumns().get("timestamp1").getTimestampValue()) // 验证新增时间戳列的值
        .isEqualTo(LocalDateTime.of(LocalDate.ofEpochDay(12354), LocalTime.NOON));
    assertThat(newUpsert1.getColumns().get("timestampTZ1").getTimestampTZValue()) // 验证新增带时区时间戳列的值
        .isEqualTo(Instant.ofEpochSecond(-12));
    assertThat(newUpsert1.getAttributes()) // 验证属性集合更新，包括手动添加的属性和自动生成的标签属性
        .isEqualTo(
            ImmutableMap.of(
                "a4", // 手动添加的属性a4
                "v4",
                "a5", // 批量添加的属性a5
                "v5",
                "a6", // 批量添加的属性a6
                "v6",
                AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 自动生成的读标签属性键
                "readTag",
                AbacOperationAttributes.WRITE_TAG_PREFIX + "policyName2", // 自动生成的写标签属性键
                "writeTag"));

    assertThat(newUpsert2.forNamespace()).hasValue(NAMESPACE_1); // 验证第二个新Upsert对象的命名空间为NAMESPACE_1
    assertThat(newUpsert2.forTable()).hasValue(TABLE_1); // 验证第二个新Upsert对象的表名为TABLE_1
    Assertions.<Key>assertThat(newUpsert2.getPartitionKey()).isEqualTo(partitionKey1); // 验证第二个新Upsert对象的分区键为partitionKey1
    assertThat(newUpsert2.getClusteringKey()).hasValue(clusteringKey1); // 验证第二个新Upsert对象的聚类键为clusteringKey1
    assertThat(newUpsert2.getColumns().size()).isEqualTo(1); // 验证第二个新Upsert对象的列数量为1个
    assertThat(newUpsert2.getColumns().get("bigint1").getBigIntValue()) // 验证第二个新Upsert对象的大整数列值
        .isEqualTo(BigIntColumn.MAX_VALUE);
    assertThat(newUpsert2.getAttributes()).isEmpty(); // 验证第二个新Upsert对象的属性集合为空，因为标签已被清除
  }

  @Test
  public void build_FromExistingAndClearValue_ShouldBuildUpsertWithoutClearedValues() { // 测试从现有Upsert对象构建新Upsert对象，并清除指定列值
    // Arrange
    Upsert existingUpsert = // 创建现有Upsert对象，包含布尔列和双精度浮点列
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .booleanValue("bool", Boolean.TRUE)
            .doubleValue("double", Double.MIN_VALUE)
            .build();

    // Act
    Upsert newUpsert = // 从现有Upsert对象构建新Upsert对象，并清除double列和未知列
        Upsert.newBuilder(existingUpsert).clearValue("double").clearValue("unknown_column").build();

    // Assert
    assertThat(newUpsert.forNamespace()).hasValue(NAMESPACE_1); // 验证命名空间为NAMESPACE_1
    assertThat(newUpsert.forTable()).hasValue(TABLE_1); // 验证表名为TABLE_1
    Assertions.<Key>assertThat(newUpsert.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键为partitionKey1
    assertThat(newUpsert.getClusteringKey()).isEmpty(); // 验证聚类键为空
    assertThat(newUpsert.getColumns().size()).isEqualTo(1); // 验证列数量为1个，因为double列已被清除
    assertThat(newUpsert.getColumns().get("bool").getBooleanValue()).isTrue(); // 验证布尔列的值为true
  }

  @Test
  public void build_FromExistingAndClearClusteringKey_ShouldBuildUpsertWithoutClusteringKey() { // 测试从现有Upsert对象构建新Upsert对象，并清除聚类键
    // Arrange
    Upsert existingUpsert = // 创建现有Upsert对象，包含聚类键
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .clusteringKey(clusteringKey1)
            .build();

    // Act
    Upsert newUpsert = Upsert.newBuilder(existingUpsert).clearClusteringKey().build(); // 从现有Upsert对象构建新Upsert对象，并清除聚类键

    // Assert
    assertThat(newUpsert.forNamespace()).hasValue(NAMESPACE_1); // 验证命名空间为NAMESPACE_1
    assertThat(newUpsert.forTable()).hasValue(TABLE_1); // 验证表名为TABLE_1
    Assertions.<Key>assertThat(newUpsert.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键为partitionKey1
    assertThat(newUpsert.getClusteringKey()).isEmpty(); // 验证聚类键为空，因为已被清除
    assertThat(newUpsert.getColumns()).isEmpty(); // 验证列集合为空
  }

  @Test
  public void build_FromExistingAndClearNamespace_ShouldBuildUpsertWithoutNamespace() { // 测试从现有Upsert对象构建新Upsert对象，并清除命名空间
    // Arrange
    Upsert existingUpsert = // 创建现有Upsert对象，包含命名空间
        Upsert.newBuilder()
            .namespace(NAMESPACE_1)
            .table(TABLE_1)
            .partitionKey(partitionKey1)
            .clusteringKey(clusteringKey1)
            .build();

    // Act
    Upsert newUpsert = Upsert.newBuilder(existingUpsert).clearNamespace().build(); // 从现有Upsert对象构建新Upsert对象，并清除命名空间

    // Assert
    assertThat(newUpsert.forNamespace()).isEmpty(); // 验证命名空间为空，因为已被清除
    assertThat(newUpsert.forTable()).hasValue(TABLE_1); // 验证表名为TABLE_1
    Assertions.<Key>assertThat(newUpsert.getPartitionKey()).isEqualTo(partitionKey1); // 验证分区键为partitionKey1
    assertThat(newUpsert.getClusteringKey()).hasValue(clusteringKey1); // 验证聚类键为clusteringKey1
    assertThat(newUpsert.getColumns()).isEmpty(); // 验证列集合为空
  }
}