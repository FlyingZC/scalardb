package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitOperationAttributes;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class PutBuilderTest { // PutBuilder构建器的单元测试类，用于验证Put操作构建器的各种构建行为和参数设置
  private static final String NAMESPACE_1 = "namespace1"; // 测试用的命名空间常量1，用于区分不同的命名空间测试场景
  private static final String NAMESPACE_2 = "namespace2"; // 测试用的命名空间常量2，用于测试命名空间更新功能

  private static final String TABLE_1 = "table1"; // 测试用的表名常量1，用于区分不同的表测试场景
  private static final String TABLE_2 = "table2"; // 测试用的表名常量2，用于测试表名更新功能

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 测试用的日期常量，使用DateColumn的最大值作为测试数据
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 测试用的时间常量，使用TimeColumn的最大值作为测试数据
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 测试用的时间戳常量，使用TimestampColumn的最大值作为测试数据
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 测试用的带时区时间戳常量，使用TimestampTZColumn的最大值作为测试数据

  @Mock private Key partitionKey1; // Mock对象：分区键1，用于模拟数据库表的分区键
  @Mock private Key partitionKey2; // Mock对象：分区键2，用于测试分区键更新功能
  @Mock private Key clusteringKey1; // Mock对象：聚类键1，用于模拟数据库表的聚类键（排序键）
  @Mock private Key clusteringKey2; // Mock对象：聚类键2，用于测试聚类键更新功能
  @Mock private MutationCondition condition1; // Mock对象：变更条件1，用于模拟Put操作的条件判断
  @Mock private MutationCondition condition2; // Mock对象：变更条件2，用于测试条件更新功能

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，创建Mock对象
  }

  @Test
  public void build_WithMandatoryParameters_ShouldBuildPutWithMandatoryParameters() { // 测试方法：验证使用必要参数构建Put对象的功能
    // Arrange Act
    Put actual = Put.newBuilder().table(TABLE_1).partitionKey(partitionKey1).build(); // 构建Put对象，仅设置表名和分区键这两个必要参数

    // Assert
    assertThat(actual) // 验证构建的Put对象是否符合预期
        .isEqualTo( // 断言actual对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                null, // namespace为null，因为只设置了table参数
                TABLE_1, // 表名为TABLE_1
                partitionKey1, // 分区键为partitionKey1
                null, // clusteringKey为null，因为没有设置
                null, // consistency为null，因为没有设置
                ImmutableMap.of(), // attributes为空Map，因为没有设置
                null, // condition为null，因为没有设置
                new LinkedHashMap<>())); // values为空LinkedHashMap，因为没有设置任何值
  }

  @Test
  public void build_WithClusteringKey_ShouldBuildPutWithClusteringKey() { // 测试方法：验证构建带聚类键的Put对象的功能
    // Arrange Act
    Put put = // 声明Put对象变量
        Put.newBuilder() // 创建PutBuilder对象
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .build(); // 构建Put对象

    // Assert
    assertThat(put) // 验证构建的put对象是否符合预期
        .isEqualTo( // 断言put对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_1, // namespace为NAMESPACE_1
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                clusteringKey1, // clusteringKey为clusteringKey1
                null, // consistency为null，因为没有设置
                ImmutableMap.of(), // attributes为空Map
                null, // condition为null
                new LinkedHashMap<>())); // values为空LinkedHashMap
  }

  @Test
  public void build_WithAllParameters_ShouldBuildPutCorrectly() { // 测试方法：验证使用所有参数构建Put对象的完整功能
    // Arrange Act
    Put put = // 声明Put对象变量
        Put.newBuilder() // 创建PutBuilder对象
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚类键为clusteringKey1
            .consistency(Consistency.EVENTUAL) // 设置一致性级别为EVENTUAL（最终一致性）
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加bigint1列，值为BigIntColumn最大值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加bigint2列，值为Long类型的BigIntColumn最大值
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加blob1列，值为字节数组
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加blob2列，值为ByteBuffer
            .booleanValue("bool1", true) // 添加bool1列，值为true
            .booleanValue("bool2", Boolean.TRUE) // 添加bool2列，值为Boolean.TRUE
            .doubleValue("double1", Double.MAX_VALUE) // 添加double1列，值为Double最大值
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加double2列，值为Double类型的Double最大值
            .floatValue("float1", Float.MAX_VALUE) // 添加float1列，值为Float最大值
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加float2列，值为Float类型的Float最大值
            .intValue("int1", Integer.MAX_VALUE) // 添加int1列，值为Integer最大值
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加int2列，值为Integer类型的Integer最大值
            .textValue("text1", "a_value") // 添加text1列，值为字符串"a_value"
            .dateValue("date", ANY_DATE) // 添加date列，值为ANY_DATE常量
            .timeValue("time", ANY_TIME) // 添加time列，值为ANY_TIME常量
            .timestampValue("timestamp", ANY_TIMESTAMP) // 添加timestamp列，值为ANY_TIMESTAMP常量
            .timestampTZValue("timestamptz", ANY_TIMESTAMPTZ) // 添加timestamptz列，值为ANY_TIMESTAMPTZ常量
            .value(TextColumn.of("text2", "another_value")) // 添加text2列，使用Column对象方式添加
            .condition(condition1) // 设置变更条件为condition1
            .attribute("a1", "v1") // 添加属性a1，值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性a2和a3
            .enableImplicitPreRead() // 启用隐式预读功能（用于Consensus Commit事务）
            .enableInsertMode() // 启用插入模式（用于Consensus Commit事务）
            .build(); // 构建Put对象

    // Assert
    assertThat(put) // 验证构建的put对象是否符合预期
        .isEqualTo( // 断言put对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_1, // namespace为NAMESPACE_1
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                clusteringKey1, // clusteringKey为clusteringKey1
                Consistency.EVENTUAL, // consistency为EVENTUAL
                ImmutableMap.of( // attributes包含所有设置的属性
                    "a1",
                    "v1",
                    "a2",
                    "v2",
                    "a3",
                    "v3",
                    ConsensusCommitOperationAttributes.IMPLICIT_PRE_READ_ENABLED,
                    "true",
                    ConsensusCommitOperationAttributes.INSERT_MODE_ENABLED,
                    "true"),
                condition1, // condition为condition1
                ImmutableMap.<String, Column<?>>builder() // values包含所有设置的列值
                    .put("bigint1", BigIntColumn.of("bigint1", BigIntColumn.MAX_VALUE)) // bigint1列
                    .put("bigint2", BigIntColumn.of("bigint2", BigIntColumn.MAX_VALUE)) // bigint2列
                    .put("blob1", BlobColumn.of("blob1", "blob".getBytes(StandardCharsets.UTF_8))) // blob1列
                    .put("blob2", BlobColumn.of("blob2", ByteBuffer.allocate(1))) // blob2列
                    .put("bool1", BooleanColumn.of("bool1", true)) // bool1列
                    .put("bool2", BooleanColumn.of("bool2", true)) // bool2列
                    .put("double1", DoubleColumn.of("double1", Double.MAX_VALUE)) // double1列
                    .put("double2", DoubleColumn.of("double2", Double.MAX_VALUE)) // double2列
                    .put("float1", FloatColumn.of("float1", Float.MAX_VALUE)) // float1列
                    .put("float2", FloatColumn.of("float2", Float.MAX_VALUE)) // float2列
                    .put("int1", IntColumn.of("int1", Integer.MAX_VALUE)) // int1列
                    .put("int2", IntColumn.of("int2", Integer.MAX_VALUE)) // int2列
                    .put("text1", TextColumn.of("text1", "a_value")) // text1列
                    .put("date", DateColumn.of("date", ANY_DATE)) // date列
                    .put("time", TimeColumn.of("time", ANY_TIME)) // time列
                    .put("timestamp", TimestampColumn.of("timestamp", ANY_TIMESTAMP)) // timestamp列
                    .put("timestamptz", TimestampTZColumn.of("timestamptz", ANY_TIMESTAMPTZ)) // timestamptz列
                    .put("text2", TextColumn.of("text2", "another_value")) // text2列
                    .build())); // 构建values Map
  }

  @Test
  public void build_WithAllValuesToNull_ShouldBuildPutCorrectly() { // 测试方法：验证将所有列值设置为null时构建Put对象的功能
    // Arrange Act
    Put put = // 声明Put对象变量
        Put.newBuilder() // 创建PutBuilder对象
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .bigIntValue("bigint", null) // 添加bigint列，值为null
            .blobValue("blob1", (byte[]) null) // 添加blob1列，值为null字节数组
            .blobValue("blob2", (ByteBuffer) null) // 添加blob2列，值为null ByteBuffer
            .booleanValue("bool", null) // 添加bool列，值为null
            .doubleValue("double", null) // 添加double列，值为null
            .floatValue("float", null) // 添加float列，值为null
            .intValue("int", null) // 添加int列，值为null
            .textValue("text", null) // 添加text列，值为null
            .dateValue("date", null) // 添加date列，值为null
            .timeValue("time", null) // 添加time列，值为null
            .timestampValue("timestamp", null) // 添加timestamp列，值为null
            .timestampTZValue("timestamptz", null) // 添加timestamptz列，值为null
            .build(); // 构建Put对象

    // Assert
    assertThat(put) // 验证构建的put对象是否符合预期
        .isEqualTo( // 断言put对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_1, // namespace为NAMESPACE_1
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                null, // clusteringKey为null
                null, // consistency为null
                ImmutableMap.of(), // attributes为空Map
                null, // condition为null
                ImmutableMap.<String, Column<?>>builder() // values包含所有设置为null的列
                    .put("bigint", BigIntColumn.ofNull("bigint")) // bigint列为null
                    .put("blob1", BlobColumn.ofNull("blob1")) // blob1列为null
                    .put("blob2", BlobColumn.ofNull("blob2")) // blob2列为null
                    .put("bool", BooleanColumn.ofNull("bool")) // bool列为null
                    .put("double", DoubleColumn.ofNull("double")) // double列为null
                    .put("float", FloatColumn.ofNull("float")) // float列为null
                    .put("int", IntColumn.ofNull("int")) // int列为null
                    .put("text", TextColumn.ofNull("text")) // text列为null
                    .put("date", DateColumn.ofNull("date")) // date列为null
                    .put("time", TimeColumn.ofNull("time")) // time列为null
                    .put("timestamp", TimestampColumn.ofNull("timestamp")) // timestamp列为null
                    .put("timestamptz", TimestampTZColumn.ofNull("timestamptz")) // timestamptz列为null
                    .build())); // 构建values Map
  }

  @Test
  public void build_WithTwoValueUsingSameColumnName_ShouldBuildPutCorrectly() { // 测试方法：验证使用相同列名多次设置值时，后设置的值会覆盖前面的值
    // Arrange Act
    Put put = // 声明Put对象变量
        Put.newBuilder() // 创建PutBuilder对象
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .bigIntValue("bigint", null) // 添加bigint列，值为null
            .textValue("bigint", "a_value") // 再次添加bigint列，值为"a_value"，会覆盖前面的null值
            .build(); // 构建Put对象

    // Assert
    assertThat(put) // 验证构建的put对象是否符合预期
        .isEqualTo( // 断言put对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_1, // namespace为NAMESPACE_1
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                null, // clusteringKey为null
                null, // consistency为null
                ImmutableMap.of(), // attributes为空Map
                null, // condition为null
                ImmutableMap.of("bigint", TextColumn.of("bigint", "a_value")))); // values只包含最后一次设置的bigint列，值为"a_value"
  }

  @Test
  public void build_FromExistingWithoutChange_ShouldCopy() { // 测试方法：验证从现有Put对象创建新Put对象时，如果不做任何修改，会完全复制原有对象
    // Arrange
    Put existingPut = // 声明existingPut对象变量
        new Put( // 创建一个现有的Put对象
            NAMESPACE_1, // namespace为NAMESPACE_1
            TABLE_1, // table为TABLE_1
            partitionKey1, // partitionKey为partitionKey1
            clusteringKey1, // clusteringKey为clusteringKey1
            Consistency.EVENTUAL, // consistency为EVENTUAL
            ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"), // attributes包含3个属性
            condition1, // condition为condition1
            ImmutableMap.<String, Column<?>>builder() // values包含多个列值
                .put("bigint1", BigIntColumn.of("bigint1", BigIntColumn.MAX_VALUE)) // bigint1列
                .put("bigint2", BigIntColumn.of("bigint2", BigIntColumn.MAX_VALUE)) // bigint2列
                .put("blob1", BlobColumn.of("blob1", "blob".getBytes(StandardCharsets.UTF_8))) // blob1列
                .put("blob2", BlobColumn.of("blob2", ByteBuffer.allocate(1))) // blob2列
                .put("bool1", BooleanColumn.of("bool1", true)) // bool1列
                .put("bool2", BooleanColumn.of("bool2", true)) // bool2列
                .put("double1", DoubleColumn.of("double1", Double.MAX_VALUE)) // double1列
                .put("double2", DoubleColumn.of("double2", Double.MAX_VALUE)) // double2列
                .put("float1", FloatColumn.of("float1", Float.MAX_VALUE)) // float1列
                .put("float2", FloatColumn.of("float2", Float.MAX_VALUE)) // float2列
                .put("int1", IntColumn.of("int1", Integer.MAX_VALUE)) // int1列
                .put("int2", IntColumn.of("int2", Integer.MAX_VALUE)) // int2列
                .put("text1", TextColumn.of("text1", "a_value")) // text1列
                .put("text2", TextColumn.of("text2", "another_value")) // text2列
                .put("date", DateColumn.of("date", ANY_DATE)) // date列
                .put("time", TimeColumn.of("time", ANY_TIME)) // time列
                .put("timestamp", TimestampColumn.of("timestamp", ANY_TIMESTAMP)) // timestamp列
                .put("timestamptz", TimestampTZColumn.of("timestamptz", ANY_TIMESTAMPTZ)) // timestamptz列
                .build()); // 构建values Map

    // Act
    Put newPut = Put.newBuilder(existingPut).build(); // 从existingPut创建新的Put对象，不做任何修改

    // Assert
    assertThat(newPut).isEqualTo(existingPut); // 验证newPut与existingPut完全相等
  }

  @Test
  public void build_FromExistingAndUpdateAllParameters_ShouldBuildPutWithUpdatedParameters() { // 测试方法：验证从现有Put对象创建新Put对象时，可以更新所有参数
    // Arrange
    Put existingPut = // 声明existingPut对象变量
        new Put( // 创建一个现有的Put对象
            NAMESPACE_1, // namespace为NAMESPACE_1
            TABLE_1, // table为TABLE_1
            partitionKey1, // partitionKey为partitionKey1
            clusteringKey1, // clusteringKey为clusteringKey1
            Consistency.EVENTUAL, // consistency为EVENTUAL
            ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"), // attributes包含3个属性
            condition1, // condition为condition1
            ImmutableMap.<String, Column<?>>builder() // values包含多个列值
                .put("bigint1", BigIntColumn.of("bigint1", BigIntColumn.MAX_VALUE)) // bigint1列
                .put("bigint2", BigIntColumn.of("bigint2", BigIntColumn.MAX_VALUE)) // bigint2列
                .put("blob1", BlobColumn.of("blob1", "blob".getBytes(StandardCharsets.UTF_8))) // blob1列
                .put("blob2", BlobColumn.of("blob2", ByteBuffer.allocate(1))) // blob2列
                .put("bool1", BooleanColumn.of("bool1", true)) // bool1列
                .put("bool2", BooleanColumn.of("bool2", true)) // bool2列
                .put("double1", DoubleColumn.of("double1", Double.MAX_VALUE)) // double1列
                .put("double2", DoubleColumn.of("double2", Double.MAX_VALUE)) // double2列
                .put("float1", FloatColumn.of("float1", Float.MAX_VALUE)) // float1列
                .put("float2", FloatColumn.of("float2", Float.MAX_VALUE)) // float2列
                .put("int1", IntColumn.of("int1", Integer.MAX_VALUE)) // int1列
                .put("int2", IntColumn.of("int2", Integer.MAX_VALUE)) // int2列
                .put("text1", TextColumn.of("text1", "a_value")) // text1列
                .put("text2", TextColumn.of("text2", "another_value")) // text2列
                .put("date", DateColumn.of("date", DateColumn.MAX_VALUE)) // date列
                .put("time", TimeColumn.of("time", TimeColumn.MAX_VALUE)) // time列
                .put("timestamp", TimestampColumn.of("timestamp", TimestampColumn.MAX_VALUE)) // timestamp列
                .put(
                    "timestamptz", TimestampTZColumn.of("timestamptz", TimestampTZColumn.MAX_VALUE)) // timestamptz列
                .build()); // 构建values Map

    // Act
    Put newPut = // 声明newPut对象变量
        Put.newBuilder(existingPut) // 从existingPut创建PutBuilder
            .namespace(NAMESPACE_2) // 更新namespace为NAMESPACE_2
            .table(TABLE_2) // 更新table为TABLE_2
            .partitionKey(partitionKey2) // 更新partitionKey为partitionKey2
            .clusteringKey(clusteringKey2) // 更新clusteringKey为clusteringKey2
            .consistency(Consistency.LINEARIZABLE) // 更新consistency为LINEARIZABLE
            .clearValues() // 清空所有列值
            .bigIntValue("bigint1", BigIntColumn.MIN_VALUE) // 添加bigint1列，值为最小值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MIN_VALUE)) // 添加bigint2列，值为Long类型的最小值
            .blobValue("blob1", "foo".getBytes(StandardCharsets.UTF_8)) // 添加blob1列，值为新字节数组
            .blobValue("blob2", ByteBuffer.allocate(2)) // 添加blob2列，值为新的ByteBuffer
            .booleanValue("bool1", false) // 添加bool1列，值为false
            .booleanValue("bool2", Boolean.FALSE) // 添加bool2列，值为Boolean.FALSE
            .doubleValue("double1", Double.MIN_VALUE) // 添加double1列，值为最小值
            .doubleValue("double2", Double.valueOf(Double.MIN_VALUE)) // 添加double2列，值为Double类型的最小值
            .floatValue("float1", Float.MIN_VALUE) // 添加float1列，值为最小值
            .floatValue("float2", Float.valueOf(Float.MIN_VALUE)) // 添加float2列，值为Float类型的最小值
            .intValue("int1", Integer.MIN_VALUE) // 添加int1列，值为最小值
            .intValue("int2", Integer.valueOf(Integer.MIN_VALUE)) // 添加int2列，值为Integer类型的最小值
            .textValue("text1", "another_value") // 添加text1列，值为新字符串
            .dateValue("date", LocalDate.ofEpochDay(0)) // 添加date列，值为纪元日
            .timeValue("time", LocalTime.NOON) // 添加time列，值为中午时间
            .timestampValue("timestamp", LocalDateTime.of(LocalDate.ofEpochDay(0), LocalTime.NOON)) // 添加timestamp列，值为纪元日中午
            .timestampTZValue("timestamptz", Instant.EPOCH) // 添加timestamptz列，值为纪元时刻
            .value(TextColumn.of("text2", "foo")) // 添加text2列，值为"foo"
            .condition(condition2) // 更新condition为condition2
            .clearAttributes() // 清空所有属性
            .attribute("a4", "v4") // 添加属性a4
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 批量添加属性a5、a6、a7
            .clearAttribute("a7") // 删除属性a7
            .enableImplicitPreRead() // 启用隐式预读功能
            .enableInsertMode() // 启用插入模式
            .build(); // 构建Put对象

    // Assert
    assertThat(newPut) // 验证构建的newPut对象是否符合预期
        .isEqualTo( // 断言newPut对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_2, // namespace为NAMESPACE_2
                TABLE_2, // table为TABLE_2
                partitionKey2, // partitionKey为partitionKey2
                clusteringKey2, // clusteringKey为clusteringKey2
                Consistency.LINEARIZABLE, // consistency为LINEARIZABLE
                ImmutableMap.of( // attributes包含更新后的属性
                    "a4",
                    "v4",
                    "a5",
                    "v5",
                    "a6",
                    "v6",
                    ConsensusCommitOperationAttributes.IMPLICIT_PRE_READ_ENABLED,
                    "true",
                    ConsensusCommitOperationAttributes.INSERT_MODE_ENABLED,
                    "true"),
                condition2, // condition为condition2
                ImmutableMap.<String, Column<?>>builder() // values包含更新后的列值
                    .put("bigint1", BigIntColumn.of("bigint1", BigIntColumn.MIN_VALUE)) // bigint1列
                    .put("bigint2", BigIntColumn.of("bigint2", BigIntColumn.MIN_VALUE)) // bigint2列
                    .put("blob1", BlobColumn.of("blob1", "foo".getBytes(StandardCharsets.UTF_8))) // blob1列
                    .put("blob2", BlobColumn.of("blob2", ByteBuffer.allocate(2))) // blob2列
                    .put("bool1", BooleanColumn.of("bool1", false)) // bool1列
                    .put("bool2", BooleanColumn.of("bool2", false)) // bool2列
                    .put("double1", DoubleColumn.of("double1", Double.MIN_VALUE)) // double1列
                    .put("double2", DoubleColumn.of("double2", Double.MIN_VALUE)) // double2列
                    .put("float1", FloatColumn.of("float1", Float.MIN_VALUE)) // float1列
                    .put("float2", FloatColumn.of("float2", Float.MIN_VALUE)) // float2列
                    .put("int1", IntColumn.of("int1", Integer.MIN_VALUE)) // int1列
                    .put("int2", IntColumn.of("int2", Integer.MIN_VALUE)) // int2列
                    .put("text1", TextColumn.of("text1", "another_value")) // text1列
                    .put("text2", TextColumn.of("text2", "foo")) // text2列
                    .put("date", DateColumn.of("date", LocalDate.ofEpochDay(0))) // date列
                    .put("time", TimeColumn.of("time", LocalTime.NOON)) // time列
                    .put(
                        "timestamp",
                        TimestampColumn.of(
                            "timestamp", LocalDateTime.of(LocalDate.ofEpochDay(0), LocalTime.NOON))) // timestamp列
                    .put("timestamptz", TimestampTZColumn.of("timestamptz", Instant.EPOCH)) // timestamptz列
                    .build())); // 构建values Map
  }

  @Test
  public void build_FromExistingAndClearValue_ShouldBuildPutWithoutClearedValues() { // 测试方法：验证从现有Put对象创建新Put对象时，可以清除指定的列值
    // Arrange
    Put existingPut = // 声明existingPut对象变量
        new Put( // 创建一个现有的Put对象
            NAMESPACE_1, // namespace为NAMESPACE_1
            TABLE_1, // table为TABLE_1
            partitionKey1, // partitionKey为partitionKey1
            null, // clusteringKey为null
            null, // consistency为null
            ImmutableMap.of(), // attributes为空Map
            null, // condition为null
            ImmutableMap.<String, Column<?>>builder() // values包含两个列值
                .put("bool", BooleanColumn.of("bool", true)) // bool列
                .put("double", DoubleColumn.of("double", Double.MIN_VALUE)) // double列
                .build()); // 构建values Map

    // Act
    Put newPut = // 声明newPut对象变量
        Put.newBuilder(existingPut) // 从existingPut创建PutBuilder
            .clearValue("double") // 清除double列的值
            .clearValue("unknown_column") // 尝试清除不存在的列，不会报错
            .build(); // 构建Put对象

    // Assert
    assertThat(newPut) // 验证构建的newPut对象是否符合预期
        .isEqualTo( // 断言newPut对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_1, // namespace为NAMESPACE_1
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                null, // clusteringKey为null
                null, // consistency为null
                ImmutableMap.of(), // attributes为空Map
                null, // condition为null
                ImmutableMap.of("bool", BooleanColumn.of("bool", true)))); // values只包含bool列，double列已被清除
  }

  @Test
  public void build_FromExistingAndClearCondition_ShouldBuildPutWithoutCondition() { // 测试方法：验证从现有Put对象创建新Put对象时，可以清除条件
    // Arrange
    Put existingPut = // 声明existingPut对象变量
        new Put( // 创建一个现有的Put对象
            NAMESPACE_1, // namespace为NAMESPACE_1
            TABLE_1, // table为TABLE_1
            partitionKey1, // partitionKey为partitionKey1
            null, // clusteringKey为null
            null, // consistency为null
            ImmutableMap.of(), // attributes为空Map
            condition1, // condition为condition1
            new LinkedHashMap<>()); // values为空LinkedHashMap

    // Act
    Put newPut = Put.newBuilder(existingPut).clearCondition().build(); // 从existingPut创建PutBuilder，清除条件，然后构建Put对象

    // Assert
    assertThat(newPut) // 验证构建的newPut对象是否符合预期
        .isEqualTo( // 断言newPut对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_1, // namespace为NAMESPACE_1
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                null, // clusteringKey为null
                null, // consistency为null
                ImmutableMap.of(), // attributes为空Map
                null, // condition为null，已被清除
                new LinkedHashMap<>())); // values为空LinkedHashMap
  }

  @Test
  public void build_FromExistingAndClearClusteringKey_ShouldBuildPutWithoutClusteringKey() { // 测试方法：验证从现有Put对象创建新Put对象时，可以清除聚类键
    // Arrange
    Put existingPut = // 声明existingPut对象变量
        new Put( // 创建一个现有的Put对象
            NAMESPACE_1, // namespace为NAMESPACE_1
            TABLE_1, // table为TABLE_1
            partitionKey1, // partitionKey为partitionKey1
            clusteringKey1, // clusteringKey为clusteringKey1
            null, // consistency为null
            ImmutableMap.of(), // attributes为空Map
            null, // condition为null
            new LinkedHashMap<>()); // values为空LinkedHashMap

    // Act
    Put newPut = Put.newBuilder(existingPut).clearClusteringKey().build(); // 从existingPut创建PutBuilder，清除聚类键，然后构建Put对象

    // Assert
    assertThat(newPut) // 验证构建的newPut对象是否符合预期
        .isEqualTo( // 断言newPut对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                NAMESPACE_1, // namespace为NAMESPACE_1
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                null, // clusteringKey为null，已被清除
                null, // consistency为null
                ImmutableMap.of(), // attributes为空Map
                null, // condition为null
                new LinkedHashMap<>())); // values为空LinkedHashMap
  }

  @Test
  public void build_FromExistingAndClearNamespace_ShouldBuildPutWithoutNamespace() { // 测试方法：验证从现有Put对象创建新Put对象时，可以清除命名空间
    // Arrange
    Put existingPut = // 声明existingPut对象变量
        new Put( // 创建一个现有的Put对象
            NAMESPACE_1, // namespace为NAMESPACE_1
            TABLE_1, // table为TABLE_1
            partitionKey1, // partitionKey为partitionKey1
            clusteringKey1, // clusteringKey为clusteringKey1
            null, // consistency为null
            ImmutableMap.of(), // attributes为空Map
            null, // condition为null
            new LinkedHashMap<>()); // values为空LinkedHashMap

    // Act
    Put newPut = Put.newBuilder(existingPut).clearNamespace().build(); // 从existingPut创建PutBuilder，清除命名空间，然后构建Put对象

    // Assert
    assertThat(newPut) // 验证构建的newPut对象是否符合预期
        .isEqualTo( // 断言newPut对象等于以下构造的Put对象
            new Put( // 创建预期的Put对象用于对比
                null, // namespace为null，已被清除
                TABLE_1, // table为TABLE_1
                partitionKey1, // partitionKey为partitionKey1
                clusteringKey1, // clusteringKey为clusteringKey1
                null, // consistency为null
                ImmutableMap.of(), // attributes为空Map
                null, // condition为null
                new LinkedHashMap<>())); // values为空LinkedHashMap
  }
}
