package com.scalar.db.api; // 定义包名，该类属于com.scalar.db.api包，是ScalarDB框架的API层测试类

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于创建不可修改的映射集合

import com.scalar.db.io.BigIntColumn; // 导入ScalarDB的大整数列类型，用于处理64位整数值

import com.scalar.db.io.DateColumn; // 导入ScalarDB的日期列类型，用于处理LocalDate类型数据

import com.scalar.db.io.Key; // 导入ScalarDB的键类，用于表示分区键或聚类键

import com.scalar.db.io.TextColumn; // 导入ScalarDB的文本列类型，用于处理字符串数据

import com.scalar.db.io.TimeColumn; // 导入ScalarDB的时间列类型，用于处理LocalTime类型数据

import com.scalar.db.io.TimestampColumn; // 导入ScalarDB的时间戳列类型，用于处理LocalDateTime类型数据

import com.scalar.db.io.TimestampTZColumn; // 导入ScalarDB的带时区时间戳列类型，用于处理Instant类型数据

import java.nio.ByteBuffer; // 导入Java NIO的ByteBuffer类，用于处理字节缓冲区数据

import java.nio.charset.StandardCharsets; // 导入Java标准字符集类，用于字符编码转换

import java.time.Instant; // 导入Java时间的Instant类，表示时间线上的瞬时点

import java.time.LocalDate; // 导入Java时间的LocalDate类，表示不带时区的日期

import java.time.LocalDateTime; // 导入Java时间的LocalDateTime类，表示不带时区的日期时间

import java.time.LocalTime; // 导入Java时间的LocalTime类，表示不带时区的时间

import org.assertj.core.api.Assertions; // 导入AssertJ的Assertions类，提供类型安全的断言方法

import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法执行前运行初始化代码

import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象

import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mockito注解

public class UpdateBuilderTest { // UpdateBuilder构建器的单元测试类，用于验证Update操作构建器的各种功能是否正常工作
  private static final String NAMESPACE_1 = "namespace1"; // 定义第一个命名空间的常量值，用于测试命名空间参数

  private static final String NAMESPACE_2 = "namespace2"; // 定义第二个命名空间的常量值，用于测试命名空间参数的变更

  private static final String TABLE_1 = "table1"; // 定义第一个表的常量值，用于测试表名参数

  private static final String TABLE_2 = "table2"; // 定义第二个表的常量值，用于测试表名参数的变更

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义任意日期常量，使用DateColumn的最大值作为测试数据

  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义任意时间常量，使用TimeColumn的最大值作为测试数据

  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义任意时间戳常量，使用TimestampColumn的最大值作为测试数据

  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义任意带时区时间戳常量，使用TimestampTZColumn的最大值作为测试数据

  @Mock private Key partitionKey1; // 使用Mockito创建第一个分区键的模拟对象，用于测试分区键参数

  @Mock private Key partitionKey2; // 使用Mockito创建第二个分区键的模拟对象，用于测试分区键参数的变更

  @Mock private Key clusteringKey1; // 使用Mockito创建第一个聚类键的模拟对象，用于测试聚类键参数

  @Mock private Key clusteringKey2; // 使用Mockito创建第二个聚类键的模拟对象，用于测试聚类键参数的变更

  @Mock private MutationCondition condition1; // 使用Mockito创建第一个变更条件的模拟对象，用于测试条件更新

  @Mock private MutationCondition condition2; // 使用Mockito创建第二个变更条件的模拟对象，用于测试条件变更

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，用于在每个测试前初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化当前类中所有使用@Mock注解的字段，创建模拟对象
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithMandatoryParameters_ShouldBuildUpdateWithMandatoryParameters() { // 测试方法：验证使用必需参数构建Update对象时，能够正确创建包含必需参数的Update实例
    // Arrange Act // 测试准备和执行阶段的注释标记
    Update actual = Update.newBuilder().table(TABLE_1).partitionKey(partitionKey1).build(); // 使用构建器创建Update对象，只设置表名和分区键这两个必需参数

    // Assert // 测试断言阶段的注释标记
    assertThat(actual.forNamespace()).isEmpty(); // 断言Update对象的命名空间为空，因为构建时未设置命名空间

    assertThat(actual.forTable()).hasValue(TABLE_1); // 断言Update对象的表名包含TABLE_1的值

    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证分区键等于设置的partitionKey1

    assertThat(actual.getClusteringKey()).isEmpty(); // 断言Update对象的聚类键为空，因为构建时未设置聚类键

    assertThat(actual.getColumns()).isEmpty(); // 断言Update对象的列集合为空，因为构建时未设置任何列值

    assertThat(actual.getCondition()).isEmpty(); // 断言Update对象的更新条件为空，因为构建时未设置条件
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithClusteringKey_ShouldBuildUpdateWithClusteringKey() { // 测试方法：验证设置聚类键时，能够正确构建包含聚类键的Update对象
    // Arrange Act // 测试准备和执行阶段的注释标记
    Update actual = // 使用构建器创建Update对象，设置命名空间、表名、分区键和聚类键
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .build(); // 构建Update对象

    // Assert // 测试断言阶段的注释标记
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 断言Update对象的命名空间包含NAMESPACE_1的值

    assertThat(actual.forTable()).hasValue(TABLE_1); // 断言Update对象的表名包含TABLE_1的值

    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证分区键等于设置的partitionKey1

    assertThat(actual.getClusteringKey()).hasValue(clusteringKey1); // 断言Update对象的聚类键包含clusteringKey1的值

    assertThat(actual.getColumns()).isEmpty(); // 断言Update对象的列集合为空，因为构建时未设置任何列值

    assertThat(actual.getCondition()).isEmpty(); // 断言Update对象的更新条件为空，因为构建时未设置条件
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithAllParameters_ShouldBuildUpdateCorrectly() { // 测试方法：验证使用所有参数构建Update对象时，能够正确创建包含所有参数的Update实例
    // Arrange Act // 测试准备和执行阶段的注释标记
    Update actual = // 使用构建器创建Update对象，设置所有可能的参数类型
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加大整数类型的列bigint1，值为BigIntColumn.MAX_VALUE
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加大整数类型的列bigint2，使用Long包装类型
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加二进制大对象类型的列blob1，值为字节数组
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加二进制大对象类型的列blob2，值为ByteBuffer对象
            .booleanValue("bool1", true) // 添加布尔类型的列bool1，值为基本类型true
            .booleanValue("bool2", Boolean.TRUE) // 添加布尔类型的列bool2，值为包装类型Boolean.TRUE
            .doubleValue("double1", Double.MAX_VALUE) // 添加双精度浮点类型的列double1，值为Double.MAX_VALUE
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加双精度浮点类型的列double2，使用Double包装类型
            .floatValue("float1", Float.MAX_VALUE) // 添加单精度浮点类型的列float1，值为Float.MAX_VALUE
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加单精度浮点类型的列float2，使用Float包装类型
            .intValue("int1", Integer.MAX_VALUE) // 添加整数类型的列int1，值为Integer.MAX_VALUE
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加整数类型的列int2，使用Integer包装类型
            .textValue("text", "a_value") // 添加文本类型的列text，值为"a_value"
            .dateValue("date1", ANY_DATE) // 添加日期类型的列date1，值为ANY_DATE常量
            .timeValue("time1", ANY_TIME) // 添加时间类型的列time1，值为ANY_TIME常量
            .timestampValue("timestamp1", ANY_TIMESTAMP) // 添加时间戳类型的列timestamp1，值为ANY_TIMESTAMP常量
            .timestampTZValue("timestampTZ1", ANY_TIMESTAMPTZ) // 添加带时区时间戳类型的列timestampTZ1，值为ANY_TIMESTAMPTZ常量
            .value(TextColumn.of("text2", "another_value")) // 使用Column对象直接添加文本类型的列text2
            .condition(condition1) // 设置更新条件为condition1
            .attribute("a1", "v1") // 添加属性a1，值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性a2和a3
            .readTag("policyName1", "readTag") // 添加读标签，策略名为policyName1，标签值为readTag
            .writeTag("policyName2", "writeTag") // 添加写标签，策略名为policyName2，标签值为writeTag
            .build(); // 构建Update对象

    // Assert // 测试断言阶段的注释标记
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 断言Update对象的命名空间包含NAMESPACE_1的值

    assertThat(actual.forTable()).hasValue(TABLE_1); // 断言Update对象的表名包含TABLE_1的值

    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证分区键等于设置的partitionKey1

    assertThat(actual.getClusteringKey()).hasValue(clusteringKey1); // 断言Update对象的聚类键包含clusteringKey1的值

    assertThat(actual.getColumns().size()).isEqualTo(18); // 断言Update对象包含18个列

    assertThat(actual.getColumns().get("bigint1").getBigIntValue()) // 获取bigint1列的值并断言
        .isEqualTo(BigIntColumn.MAX_VALUE); // 验证bigint1的值等于BigIntColumn.MAX_VALUE

    assertThat(actual.getColumns().get("bigint2").getBigIntValue()) // 获取bigint2列的值并断言
        .isEqualTo(Long.valueOf(BigIntColumn.MAX_VALUE)); // 验证bigint2的值等于Long包装的BigIntColumn.MAX_VALUE

    assertThat(actual.getColumns().get("blob1").getBlobValueAsBytes()) // 获取blob1列的字节数组并断言
        .isEqualTo("blob".getBytes(StandardCharsets.UTF_8)); // 验证blob1的字节数组等于"blob"的字节数组

    assertThat(actual.getColumns().get("blob2").getBlobValueAsByteBuffer()) // 获取blob2列的ByteBuffer并断言
        .isEqualTo(ByteBuffer.allocate(1)); // 验证blob2的ByteBuffer等于分配1字节的缓冲区

    assertThat(actual.getColumns().get("bool1").getBooleanValue()).isTrue(); // 断言bool1列的布尔值为true

    assertThat(actual.getColumns().get("bool2").getBooleanValue()).isTrue(); // 断言bool2列的布尔值为true

    assertThat(actual.getColumns().get("double1").getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证double1的值等于Double.MAX_VALUE

    assertThat(actual.getColumns().get("double2").getDoubleValue()) // 获取double2列的值并断言
        .isEqualTo(Double.valueOf(Double.MAX_VALUE)); // 验证double2的值等于Double包装的Double.MAX_VALUE

    assertThat(actual.getColumns().get("float1").getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证float1的值等于Float.MAX_VALUE

    assertThat(actual.getColumns().get("float2").getFloatValue()) // 获取float2列的值并断言
        .isEqualTo(Float.valueOf(Float.MAX_VALUE)); // 验证float2的值等于Float包装的Float.MAX_VALUE

    assertThat(actual.getColumns().get("int1").getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证int1的值等于Integer.MAX_VALUE

    assertThat(actual.getColumns().get("int2").getIntValue()) // 获取int2列的值并断言
        .isEqualTo(Integer.valueOf(Integer.MAX_VALUE)); // 验证int2的值等于Integer包装的Integer.MAX_VALUE

    assertThat(actual.getColumns().get("text").getTextValue()).isEqualTo("a_value"); // 验证text列的值等于"a_value"

    assertThat(actual.getColumns().get("text2").getTextValue()).isEqualTo("another_value"); // 验证text2列的值等于"another_value"

    assertThat(actual.getColumns().get("date1").getDateValue()).isEqualTo(ANY_DATE); // 验证date1列的值等于ANY_DATE常量

    assertThat(actual.getColumns().get("time1").getTimeValue()).isEqualTo(ANY_TIME); // 验证time1列的值等于ANY_TIME常量

    assertThat(actual.getColumns().get("timestamp1").getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证timestamp1列的值等于ANY_TIMESTAMP常量

    assertThat(actual.getColumns().get("timestampTZ1").getTimestampTZValue()) // 获取timestampTZ1列的值并断言
        .isEqualTo(ANY_TIMESTAMPTZ); // 验证timestampTZ1的值等于ANY_TIMESTAMPTZ常量

    assertThat(actual.getCondition()).hasValue(condition1); // 断言Update对象的更新条件包含condition1

    assertThat(actual.getAttributes()) // 获取所有属性并断言
        .isEqualTo(
            ImmutableMap.of( // 验证属性集合等于预期的不可变Map
                "a1", // 属性键a1
                "v1", // 属性值v1
                "a2", // 属性键a2
                "v2", // 属性值v2
                "a3", // 属性键a3
                "v3", // 属性值v3
                AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 读标签的完整键名，包含前缀
                "readTag", // 读标签的值
                AbacOperationAttributes.WRITE_TAG_PREFIX + "policyName2", // 写标签的完整键名，包含前缀
                "writeTag")); // 写标签的值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithAllValuesToNull_ShouldBuildUpdateCorrectly() { // 测试方法：验证将所有列值设置为null时，能够正确构建包含null值的Update对象
    // Arrange Act // 测试准备和执行阶段的注释标记
    Update actual = // 使用构建器创建Update对象，将所有列值设置为null
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .bigIntValue("bigint", null) // 添加大整数类型的列bigint，值为null
            .blobValue("blob1", (byte[]) null) // 添加二进制大对象类型的列blob1，值为null字节数组
            .blobValue("blob2", (ByteBuffer) null) // 添加二进制大对象类型的列blob2，值为null ByteBuffer
            .booleanValue("bool", null) // 添加布尔类型的列bool，值为null
            .doubleValue("double", null) // 添加双精度浮点类型的列double，值为null
            .floatValue("float", null) // 添加单精度浮点类型的列float，值为null
            .intValue("int", null) // 添加整数类型的列int，值为null
            .textValue("text", null) // 添加文本类型的列text，值为null
            .dateValue("date", null) // 添加日期类型的列date，值为null
            .timeValue("time", null) // 添加时间类型的列time，值为null
            .timestampValue("timestamp", null) // 添加时间戳类型的列timestamp，值为null
            .timestampTZValue("timestampTZ", null) // 添加带时区时间戳类型的列timestampTZ，值为null
            .build(); // 构建Update对象

    // Assert // 测试断言阶段的注释标记
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 断言Update对象的命名空间包含NAMESPACE_1的值

    assertThat(actual.forTable()).hasValue(TABLE_1); // 断言Update对象的表名包含TABLE_1的值

    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证分区键等于设置的partitionKey1

    assertThat(actual.getClusteringKey()).isEmpty(); // 断言Update对象的聚类键为空，因为构建时未设置聚类键

    assertThat(actual.getColumns().size()).isEqualTo(12); // 断言Update对象包含12个列

    assertThat(actual.getColumns().get("bigint").hasNullValue()).isTrue(); // 断言bigint列的值为null

    assertThat(actual.getColumns().get("blob1").hasNullValue()).isTrue(); // 断言blob1列的值为null

    assertThat(actual.getColumns().get("blob2").hasNullValue()).isTrue(); // 断言blob2列的值为null

    assertThat(actual.getColumns().get("bool").hasNullValue()).isTrue(); // 断言bool列的值为null

    assertThat(actual.getColumns().get("double").hasNullValue()).isTrue(); // 断言double列的值为null

    assertThat(actual.getColumns().get("float").hasNullValue()).isTrue(); // 断言float列的值为null

    assertThat(actual.getColumns().get("int").hasNullValue()).isTrue(); // 断言int列的值为null

    assertThat(actual.getColumns().get("text").hasNullValue()).isTrue(); // 断言text列的值为null

    assertThat(actual.getColumns().get("date").hasNullValue()).isTrue(); // 断言date列的值为null

    assertThat(actual.getColumns().get("time").hasNullValue()).isTrue(); // 断言time列的值为null

    assertThat(actual.getColumns().get("timestamp").hasNullValue()).isTrue(); // 断言timestamp列的值为null

    assertThat(actual.getColumns().get("timestampTZ").hasNullValue()).isTrue(); // 断言timestampTZ列的值为null

    assertThat(actual.getCondition()).isEmpty(); // 断言Update对象的更新条件为空，因为构建时未设置条件
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithTwoValueUsingSameColumnName_ShouldBuildUpdateCorrectly() { // 测试方法：验证使用相同列名设置两次值时，后设置的值会覆盖先设置的值
    // Arrange Act // 测试准备和执行阶段的注释标记
    Update actual = // 使用构建器创建Update对象，对同一列名bigint设置两次值
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .bigIntValue("bigint", null) // 第一次设置bigint列为null
            .textValue("bigint", "a_value") // 第二次设置bigint列为"a_value"，会覆盖之前的值
            .build(); // 构建Update对象

    // Assert // 测试断言阶段的注释标记
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 断言Update对象的命名空间包含NAMESPACE_1的值

    assertThat(actual.forTable()).hasValue(TABLE_1); // 断言Update对象的表名包含TABLE_1的值

    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证分区键等于设置的partitionKey1

    assertThat(actual.getClusteringKey()).isEmpty(); // 断言Update对象的聚类键为空，因为构建时未设置聚类键

    assertThat(actual.getColumns().size()).isEqualTo(1); // 断言Update对象只包含1个列，因为两次设置使用了相同的列名

    assertThat(actual.getColumns().get("bigint").getTextValue()).isEqualTo("a_value"); // 断言bigint列的最终值为"a_value"，验证后设置的值覆盖了先设置的值

    assertThat(actual.getCondition()).isEmpty(); // 断言Update对象的更新条件为空，因为构建时未设置条件
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingWithoutChange_ShouldCopy() { // 测试方法：验证基于现有Update对象构建新对象时，如果不做任何修改，新对象应该是原对象的副本
    // Arrange // 测试准备阶段的注释标记
    Update existingUpdate = // 创建一个包含所有参数的Update对象作为基础
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加大整数类型的列bigint1
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加大整数类型的列bigint2
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加二进制大对象类型的列blob1
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加二进制大对象类型的列blob2
            .booleanValue("bool1", true) // 添加布尔类型的列bool1
            .booleanValue("bool2", Boolean.TRUE) // 添加布尔类型的列bool2
            .doubleValue("double1", Double.MAX_VALUE) // 添加双精度浮点类型的列double1
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加双精度浮点类型的列double2
            .floatValue("float1", Float.MAX_VALUE) // 添加单精度浮点类型的列float1
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加单精度浮点类型的列float2
            .intValue("int1", Integer.MAX_VALUE) // 添加整数类型的列int1
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加整数类型的列int2
            .textValue("text", "a_value") // 添加文本类型的列text
            .dateValue("date1", ANY_DATE) // 添加日期类型的列date1
            .timeValue("time1", ANY_TIME) // 添加时间类型的列time1
            .timestampValue("timestamp1", ANY_TIMESTAMP) // 添加时间戳类型的列timestamp1
            .timestampTZValue("timestampTZ1", ANY_TIMESTAMPTZ) // 添加带时区时间戳类型的列timestampTZ1
            .value(TextColumn.of("text2", "another_value")) // 使用Column对象添加文本类型的列text2
            .dateValue("date1", ANY_DATE) // 重复添加date1列，验证重复添加的行为
            .timeValue("time1", ANY_TIME) // 重复添加time1列，验证重复添加的行为
            .timestampValue("timestamp1", ANY_TIMESTAMP) // 重复添加timestamp1列，验证重复添加的行为
            .timestampTZValue("timestampTZ1", ANY_TIMESTAMPTZ) // 重复添加timestampTZ1列，验证重复添加的行为
            .condition(condition1) // 设置更新条件为condition1
            .build(); // 构建Update对象

    // Act // 测试执行阶段的注释标记
    Update newUpdate = Update.newBuilder(existingUpdate).build(); // 基于existingUpdate对象创建新的Update对象，不做任何修改

    // Assert // 测试断言阶段的注释标记
    assertThat(newUpdate).isEqualTo(existingUpdate); // 断言新创建的Update对象与原对象相等，验证复制功能正常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndUpdateAllParameters_ShouldBuildUpdateWithUpdatedParameters() { // 测试方法：验证基于现有Update对象构建新对象时，能够正确更新所有参数
    // Arrange // 测试准备阶段的注释标记
    Update existingUpdate1 = // 创建第一个包含所有参数的Update对象
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加大整数类型的列bigint1，值为最大值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加大整数类型的列bigint2，值为最大值
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加二进制大对象类型的列blob1
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加二进制大对象类型的列blob2
            .booleanValue("bool1", true) // 添加布尔类型的列bool1，值为true
            .booleanValue("bool2", Boolean.TRUE) // 添加布尔类型的列bool2，值为TRUE
            .doubleValue("double1", Double.MAX_VALUE) // 添加双精度浮点类型的列double1，值为最大值
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加双精度浮点类型的列double2，值为最大值
            .floatValue("float1", Float.MAX_VALUE) // 添加单精度浮点类型的列float1，值为最大值
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加单精度浮点类型的列float2，值为最大值
            .intValue("int1", Integer.MAX_VALUE) // 添加整数类型的列int1，值为最大值
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加整数类型的列int2，值为最大值
            .textValue("text", "a_value") // 添加文本类型的列text，值为"a_value"
            .dateValue("date1", DateColumn.MAX_VALUE) // 添加日期类型的列date1，值为最大值
            .timeValue("time1", TimeColumn.MAX_VALUE) // 添加时间类型的列time1，值为最大值
            .timestampValue("timestamp1", TimestampColumn.MAX_VALUE) // 添加时间戳类型的列timestamp1，值为最大值
            .timestampTZValue("timestampTZ1", TimestampTZColumn.MAX_VALUE) // 添加带时区时间戳类型的列timestampTZ1，值为最大值
            .value(TextColumn.of("text2", "another_value")) // 使用Column对象添加文本类型的列text2
            .condition(condition1) // 设置更新条件为condition1
            .attribute("a1", "v1") // 添加属性a1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性a2和a3
            .build(); // 构建Update对象
    Update existingUpdate2 = // 创建第二个包含部分参数的Update对象
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .bigIntValue("bigint1", BigIntColumn.MIN_VALUE) // 添加大整数类型的列bigint1，值为最小值
            .readTag("policyName1", "readTag") // 添加读标签
            .writeTag("policyName2", "writeTag") // 添加写标签
            .build(); // 构建Update对象

    // Act // 测试执行阶段的注释标记
    Update newUpdate1 = // 基于existingUpdate1对象创建新的Update对象，更新所有参数
        Update.newBuilder(existingUpdate1)
            .namespace(NAMESPACE_2) // 更新命名空间为NAMESPACE_2
            .table(TABLE_2) // 更新表名为TABLE_2
            .partitionKey(partitionKey2) // 更新分区键为partitionKey2
            .clusteringKey(clusteringKey2) // 更新聚类键为clusteringKey2
            .clearValues() // 清除所有列值
            .bigIntValue("bigint1", BigIntColumn.MIN_VALUE) // 添加大整数类型的列bigint1，值为最小值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MIN_VALUE)) // 添加大整数类型的列bigint2，值为最小值
            .blobValue("blob1", "foo".getBytes(StandardCharsets.UTF_8)) // 添加二进制大对象类型的列blob1，值为"foo"的字节数组
            .blobValue("blob2", ByteBuffer.allocate(2)) // 添加二进制大对象类型的列blob2，分配2字节的缓冲区
            .booleanValue("bool1", false) // 添加布尔类型的列bool1，值为false
            .booleanValue("bool2", Boolean.FALSE) // 添加布尔类型的列bool2，值为FALSE
            .doubleValue("double1", Double.MIN_VALUE) // 添加双精度浮点类型的列double1，值为最小值
            .doubleValue("double2", Double.valueOf(Double.MIN_VALUE)) // 添加双精度浮点类型的列double2，值为最小值
            .floatValue("float1", Float.MIN_VALUE) // 添加单精度浮点类型的列float1，值为最小值
            .floatValue("float2", Float.valueOf(Float.MIN_VALUE)) // 添加单精度浮点类型的列float2，值为最小值
            .intValue("int1", Integer.MIN_VALUE) // 添加整数类型的列int1，值为最小值
            .intValue("int2", Integer.valueOf(Integer.MIN_VALUE)) // 添加整数类型的列int2，值为最小值
            .textValue("text", "another_value") // 添加文本类型的列text，值为"another_value"
            .dateValue("date1", LocalDate.ofEpochDay(123)) // 添加日期类型的列date1，值为从纪元开始的第123天
            .timeValue("time1", LocalTime.ofSecondOfDay(456)) // 添加时间类型的列time1，值为一天的456秒
            .timestampValue(
                "timestamp1", LocalDateTime.of(LocalDate.ofEpochDay(12354), LocalTime.NOON)) // 添加时间戳类型的列timestamp1，值为特定日期的午间时间
            .timestampTZValue("timestampTZ1", Instant.ofEpochSecond(-12)) // 添加带时区时间戳类型的列timestampTZ1，值为纪元前12秒
            .value(TextColumn.of("text2", "foo")) // 使用Column对象添加文本类型的列text2，值为"foo"
            .condition(condition2) // 更新更新条件为condition2
            .clearAttributes() // 清除所有属性
            .attribute("a4", "v4") // 添加新属性a4
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 批量添加属性a5、a6和a7
            .clearAttribute("a7") // 清除属性a7
            .readTag("policyName1", "readTag") // 添加读标签
            .writeTag("policyName2", "writeTag") // 添加写标签
            .build(); // 构建Update对象
    Update newUpdate2 = // 基于existingUpdate2对象创建新的Update对象，清除标签
        Update.newBuilder(existingUpdate2)
            .clearReadTag("policyName1") // 清除策略名为policyName1的读标签
            .clearWriteTag("policyName2") // 清除策略名为policyName2的写标签
            .build(); // 构建Update对象

    // Assert // 测试断言阶段的注释标记
    assertThat(newUpdate1.forNamespace()).hasValue(NAMESPACE_2); // 断言newUpdate1的命名空间包含NAMESPACE_2的值

    assertThat(newUpdate1.forTable()).hasValue(TABLE_2); // 断言newUpdate1的表名包含TABLE_2的值

    Assertions.<Key>assertThat(newUpdate1.getPartitionKey()).isEqualTo(partitionKey2); // 使用类型安全的断言验证newUpdate1的分区键等于partitionKey2

    assertThat(newUpdate1.getClusteringKey()).hasValue(clusteringKey2); // 断言newUpdate1的聚类键包含clusteringKey2的值

    assertThat(newUpdate1.getColumns().size()).isEqualTo(18); // 断言newUpdate1包含18个列

    assertThat(newUpdate1.getColumns().get("bigint1").getBigIntValue()) // 获取bigint1列的值并断言
        .isEqualTo(BigIntColumn.MIN_VALUE); // 验证bigint1的值等于BigIntColumn.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("bigint2").getBigIntValue()) // 获取bigint2列的值并断言
        .isEqualTo(Long.valueOf(BigIntColumn.MIN_VALUE)); // 验证bigint2的值等于Long包装的BigIntColumn.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("blob1").getBlobValueAsBytes()) // 获取blob1列的字节数组并断言
        .isEqualTo("foo".getBytes(StandardCharsets.UTF_8)); // 验证blob1的字节数组等于"foo"的字节数组

    assertThat(newUpdate1.getColumns().get("blob2").getBlobValueAsByteBuffer()) // 获取blob2列的ByteBuffer并断言
        .isEqualTo(ByteBuffer.allocate(2)); // 验证blob2的ByteBuffer等于分配2字节的缓冲区

    assertThat(newUpdate1.getColumns().get("bool1").getBooleanValue()).isFalse(); // 断言bool1列的布尔值为false

    assertThat(newUpdate1.getColumns().get("bool2").getBooleanValue()).isFalse(); // 断言bool2列的布尔值为false

    assertThat(newUpdate1.getColumns().get("double1").getDoubleValue()).isEqualTo(Double.MIN_VALUE); // 验证double1的值等于Double.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("double2").getDoubleValue()) // 获取double2列的值并断言
        .isEqualTo(Double.valueOf(Double.MIN_VALUE)); // 验证double2的值等于Double包装的Double.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("float1").getFloatValue()).isEqualTo(Float.MIN_VALUE); // 验证float1的值等于Float.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("float2").getFloatValue()) // 获取float2列的值并断言
        .isEqualTo(Float.valueOf(Float.MIN_VALUE)); // 验证float2的值等于Float包装的Float.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("int1").getIntValue()).isEqualTo(Integer.MIN_VALUE); // 验证int1的值等于Integer.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("int2").getIntValue()) // 获取int2列的值并断言
        .isEqualTo(Integer.valueOf(Integer.MIN_VALUE)); // 验证int2的值等于Integer包装的Integer.MIN_VALUE

    assertThat(newUpdate1.getColumns().get("text").getTextValue()).isEqualTo("another_value"); // 验证text列的值等于"another_value"

    assertThat(newUpdate1.getColumns().get("date1").getDateValue()) // 获取date1列的值并断言
        .isEqualTo(LocalDate.ofEpochDay(123)); // 验证date1的值等于从纪元开始的第123天

    assertThat(newUpdate1.getColumns().get("time1").getTimeValue()) // 获取time1列的值并断言
        .isEqualTo(LocalTime.ofSecondOfDay(456)); // 验证time1的值等于一天的456秒

    assertThat(newUpdate1.getColumns().get("timestamp1").getTimestampValue()) // 获取timestamp1列的值并断言
        .isEqualTo(LocalDateTime.of(LocalDate.ofEpochDay(12354), LocalTime.NOON)); // 验证timestamp1的值等于特定日期的午间时间

    assertThat(newUpdate1.getColumns().get("timestampTZ1").getTimestampTZValue()) // 获取timestampTZ1列的值并断言
        .isEqualTo(Instant.ofEpochSecond(-12)); // 验证timestampTZ1的值等于纪元前12秒

    assertThat(newUpdate1.getColumns().get("text2").getTextValue()).isEqualTo("foo"); // 验证text2列的值等于"foo"

    assertThat(newUpdate1.getCondition()).hasValue(condition2); // 断言newUpdate1的更新条件包含condition2

    assertThat(newUpdate1.getAttributes()) // 获取所有属性并断言
        .isEqualTo(
            ImmutableMap.of( // 验证属性集合等于预期的不可变Map
                "a4", // 属性键a4
                "v4", // 属性值v4
                "a5", // 属性键a5
                "v5", // 属性值v5
                "a6", // 属性键a6
                "v6", // 属性值v6
                AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 读标签的完整键名，包含前缀
                "readTag", // 读标签的值
                AbacOperationAttributes.WRITE_TAG_PREFIX + "policyName2", // 写标签的完整键名，包含前缀
                "writeTag")); // 写标签的值

    assertThat(newUpdate2.forNamespace()).hasValue(NAMESPACE_1); // 断言newUpdate2的命名空间包含NAMESPACE_1的值

    assertThat(newUpdate2.forTable()).hasValue(TABLE_1); // 断言newUpdate2的表名包含TABLE_1的值

    Assertions.<Key>assertThat(newUpdate2.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证newUpdate2的分区键等于partitionKey1

    assertThat(newUpdate2.getClusteringKey()).hasValue(clusteringKey1); // 断言newUpdate2的聚类键包含clusteringKey1的值

    assertThat(newUpdate2.getColumns().size()).isEqualTo(1); // 断言newUpdate2包含1个列

    assertThat(newUpdate2.getColumns().get("bigint1").getBigIntValue()) // 获取bigint1列的值并断言
        .isEqualTo(BigIntColumn.MIN_VALUE); // 验证bigint1的值等于BigIntColumn.MIN_VALUE

    assertThat(newUpdate2.getAttributes()).isEmpty(); // 断言newUpdate2的属性集合为空，因为清除了所有标签
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndClearValue_ShouldBuildUpdateWithoutClearedValues() { // 测试方法：验证基于现有Update对象构建新对象时，能够正确清除指定的列值
    // Arrange // 测试准备阶段的注释标记
    Update existingUpdate = // 创建包含部分列值的Update对象
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .booleanValue("bool", Boolean.TRUE) // 添加布尔类型的列bool，值为TRUE
            .doubleValue("double", Double.MIN_VALUE) // 添加双精度浮点类型的列double，值为最小值
            .build(); // 构建Update对象

    // Act // 测试执行阶段的注释标记
    Update newUpdate = // 基于existingUpdate对象创建新的Update对象，清除指定的列值
        Update.newBuilder(existingUpdate).clearValue("double").clearValue("unknown_column").build(); // 清除double列和unknown_column列（后者不存在）

    // Assert // 测试断言阶段的注释标记
    assertThat(newUpdate.forNamespace()).hasValue(NAMESPACE_1); // 断言newUpdate的命名空间包含NAMESPACE_1的值

    assertThat(newUpdate.forTable()).hasValue(TABLE_1); // 断言newUpdate的表名包含TABLE_1的值

    Assertions.<Key>assertThat(newUpdate.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证newUpdate的分区键等于partitionKey1

    assertThat(newUpdate.getClusteringKey()).isEmpty(); // 断言newUpdate的聚类键为空，因为构建时未设置聚类键

    assertThat(newUpdate.getColumns().size()).isEqualTo(1); // 断言newUpdate只包含1个列，因为double列被清除了

    assertThat(newUpdate.getColumns().get("bool").getBooleanValue()).isTrue(); // 断言bool列的布尔值为true，验证该列未被清除

    assertThat(newUpdate.getCondition()).isEmpty(); // 断言newUpdate的更新条件为空，因为构建时未设置条件
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndClearCondition_ShouldBuildUpdateWithoutCondition() { // 测试方法：验证基于现有Update对象构建新对象时，能够正确清除更新条件
    // Arrange // 测试准备阶段的注释标记
    Update existingUpdate = // 创建包含更新条件的Update对象
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .condition(condition1) // 设置更新条件为condition1
            .build(); // 构建Update对象

    // Act // 测试执行阶段的注释标记
    Update newUpdate = Update.newBuilder(existingUpdate).clearCondition().build(); // 基于existingUpdate对象创建新的Update对象，清除更新条件

    // Assert // 测试断言阶段的注释标记
    assertThat(newUpdate.forNamespace()).hasValue(NAMESPACE_1); // 断言newUpdate的命名空间包含NAMESPACE_1的值

    assertThat(newUpdate.forTable()).hasValue(TABLE_1); // 断言newUpdate的表名包含TABLE_1的值

    Assertions.<Key>assertThat(newUpdate.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证newUpdate的分区键等于partitionKey1

    assertThat(newUpdate.getClusteringKey()).isEmpty(); // 断言newUpdate的聚类键为空，因为构建时未设置聚类键

    assertThat(newUpdate.getColumns()).isEmpty(); // 断言newUpdate的列集合为空，因为构建时未设置任何列值

    assertThat(newUpdate.getCondition()).isEmpty(); // 断言newUpdate的更新条件为空，验证条件已被清除
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndClearClusteringKey_ShouldBuildUpdateWithoutClusteringKey() { // 测试方法：验证基于现有Update对象构建新对象时，能够正确清除聚类键
    // Arrange // 测试准备阶段的注释标记
    Update existingUpdate = // 创建包含聚类键的Update对象
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .build(); // 构建Update对象

    // Act // 测试执行阶段的注释标记
    Update newUpdate = Update.newBuilder(existingUpdate).clearClusteringKey().build(); // 基于existingUpdate对象创建新的Update对象，清除聚类键

    // Assert // 测试断言阶段的注释标记
    assertThat(newUpdate.forNamespace()).hasValue(NAMESPACE_1); // 断言newUpdate的命名空间包含NAMESPACE_1的值

    assertThat(newUpdate.forTable()).hasValue(TABLE_1); // 断言newUpdate的表名包含TABLE_1的值

    Assertions.<Key>assertThat(newUpdate.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证newUpdate的分区键等于partitionKey1

    assertThat(newUpdate.getClusteringKey()).isEmpty(); // 断言newUpdate的聚类键为空，验证聚类键已被清除

    assertThat(newUpdate.getColumns()).isEmpty(); // 断言newUpdate的列集合为空，因为构建时未设置任何列值

    assertThat(newUpdate.getCondition()).isEmpty(); // 断言newUpdate的更新条件为空，因为构建时未设置条件
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndClearNamespace_ShouldBuildUpdateWithoutNamespace() { // 测试方法：验证基于现有Update对象构建新对象时，能够正确清除命名空间
    // Arrange // 测试准备阶段的注释标记
    Update existingUpdate = // 创建包含命名空间的Update对象
        Update.newBuilder()
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .build(); // 构建Update对象

    // Act // 测试执行阶段的注释标记
    Update newUpdate = Update.newBuilder(existingUpdate).clearNamespace().build(); // 基于existingUpdate对象创建新的Update对象，清除命名空间

    // Assert // 测试断言阶段的注释标记
    assertThat(newUpdate.forNamespace()).isEmpty(); // 断言newUpdate的命名空间为空，验证命名空间已被清除

    assertThat(newUpdate.forTable()).hasValue(TABLE_1); // 断言newUpdate的表名包含TABLE_1的值

    Assertions.<Key>assertThat(newUpdate.getPartitionKey()).isEqualTo(partitionKey1); // 使用类型安全的断言验证newUpdate的分区键等于partitionKey1

    assertThat(newUpdate.getClusteringKey()).hasValue(clusteringKey1); // 断言newUpdate的聚类键包含clusteringKey1的值

    assertThat(newUpdate.getColumns()).isEmpty(); // 断言newUpdate的列集合为空，因为构建时未设置任何列值

    assertThat(newUpdate.getCondition()).isEmpty(); // 断言newUpdate的更新条件为空，因为构建时未设置条件
  }
}