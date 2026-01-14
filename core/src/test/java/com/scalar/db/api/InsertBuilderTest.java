package com.scalar.db.api; // 指定当前测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言

import com.google.common.collect.ImmutableMap; // 导入Google Guava库的不可变Map类，用于创建不可变的映射集合

import com.scalar.db.io.BigIntColumn; // 导入ScalarDB的大整数列类型，用于处理64位整数值
import com.scalar.db.io.DateColumn; // 导入ScalarDB的日期列类型，用于处理LocalDate值
import com.scalar.db.io.Key; // 导入ScalarDB的键类型，用于表示分区键或聚簇键
import com.scalar.db.io.TextColumn; // 导入ScalarDB的文本列类型，用于处理字符串值
import com.scalar.db.io.TimeColumn; // 导入ScalarDB的时间列类型，用于处理LocalTime值
import com.scalar.db.io.TimestampColumn; // 导入ScalarDB的时间戳列类型，用于处理LocalDateTime值
import com.scalar.db.io.TimestampTZColumn; // 导入ScalarDB的带时区时间戳列类型，用于处理Instant值
import java.nio.ByteBuffer; // 导入Java NIO的ByteBuffer类，用于处理二进制数据缓冲区
import java.nio.charset.StandardCharsets; // 导入Java标准字符集类，用于字符编码转换
import java.time.Instant; // 导入Java时间的Instant类，表示时间线上的一个瞬时点
import java.time.LocalDate; // 导入Java时间的LocalDate类，表示不带时区的日期
import java.time.LocalDateTime; // 导入Java时间的LocalDateTime类，表示不带时区的日期时间
import java.time.LocalTime; // 导入Java时间的LocalTime类，表示不带时区的时间
import org.assertj.core.api.Assertions; // 导入AssertJ断言库的核心类，用于类型安全的断言
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法执行前运行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock对象

public class InsertBuilderTest { // 测试InsertBuilder类的单元测试类，验证插入操作构建器的各种构建场景
  private static final String NAMESPACE_1 = "namespace1"; // 定义第一个命名空间的常量，用于测试命名空间参数
  private static final String NAMESPACE_2 = "namespace2"; // 定义第二个命名空间的常量，用于测试命名空间更新场景

  private static final String TABLE_1 = "table1"; // 定义第一个表的常量，用于测试表名参数
  private static final String TABLE_2 = "table2"; // 定义第二个表的常量，用于测试表名更新场景

  private static final LocalDate ANY_DATE = DateColumn.MAX_VALUE; // 定义任意日期值常量，使用DateColumn支持的最大值
  private static final LocalTime ANY_TIME = TimeColumn.MAX_VALUE; // 定义任意时间值常量，使用TimeColumn支持的最大值
  private static final LocalDateTime ANY_TIMESTAMP = TimestampColumn.MAX_VALUE; // 定义任意时间戳值常量，使用TimestampColumn支持的最大值
  private static final Instant ANY_TIMESTAMPTZ = TimestampTZColumn.MAX_VALUE; // 定义任意带时区时间戳值常量，使用TimestampTZColumn支持的最大值

  @Mock private Key partitionKey1; // 使用Mockito创建第一个分区键的模拟对象，用于测试
  @Mock private Key partitionKey2; // 使用Mockito创建第二个分区键的模拟对象，用于测试更新场景
  @Mock private Key clusteringKey1; // 使用Mockito创建第一个聚簇键的模拟对象，用于测试
  @Mock private Key clusteringKey2; // 使用Mockito创建第二个聚簇键的模拟对象，用于测试更新场景

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行
  public void setUp() throws Exception { // 测试设置方法，用于初始化测试环境和Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化当前类中所有使用@Mock注解的字段，并自动关闭Mock对象
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithMandatoryParameters_ShouldBuildInsertWithMandatoryParameters() { // 测试使用必需参数构建Insert对象的功能
    // Arrange Act // 注释说明测试的准备和执行阶段合并在一行
    Insert actual = Insert.newBuilder().table(TABLE_1).partitionKey(partitionKey1).build(); // 使用构建器模式创建Insert对象，仅设置表名和分区键这两个必需参数

    // Assert // 注释说明测试的断言阶段
    assertThat(actual.forNamespace()).isEmpty(); // 验证构建的Insert对象的命名空间为空，因为没有设置命名空间参数
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证构建的Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证构建的Insert对象的分区键为partitionKey1
    assertThat(actual.getClusteringKey()).isEmpty(); // 验证构建的Insert对象的聚簇键为空，因为没有设置聚簇键参数
    assertThat(actual.getColumns()).isEmpty(); // 验证构建的Insert对象的列集合为空，因为没有设置任何列值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithClusteringKey_ShouldBuildInsertWithClusteringKey() { // 测试使用聚簇键构建Insert对象的功能
    // Arrange Act // 注释说明测试的准备和执行阶段合并在一行
    Insert actual = // 创建Insert对象并赋值给actual变量
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚簇键为clusteringKey1
            .build(); // 构建Insert对象

    // Assert // 注释说明测试的断言阶段
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证构建的Insert对象的命名空间为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证构建的Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证构建的Insert对象的分区键为partitionKey1
    assertThat(actual.getClusteringKey()).hasValue(clusteringKey1); // 验证构建的Insert对象的聚簇键为clusteringKey1
    assertThat(actual.getColumns()).isEmpty(); // 验证构建的Insert对象的列集合为空，因为没有设置任何列值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithAllParameters_ShouldBuildInsertCorrectly() { // 测试使用所有参数构建Insert对象的功能
    // Arrange Act // 注释说明测试的准备和执行阶段合并在一行
    Insert actual = // 创建Insert对象并赋值给actual变量
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚簇键为clusteringKey1
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加名为bigint1的列，值为BigIntColumn最大值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加名为bigint2的列，值为Long包装的BigIntColumn最大值
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加名为blob1的列，值为byte数组形式的二进制数据
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加名为blob2的列，值为ByteBuffer形式的二进制数据
            .booleanValue("bool1", true) // 添加名为bool1的列，值为布尔值true
            .booleanValue("bool2", Boolean.TRUE) // 添加名为bool2的列，值为Boolean包装的TRUE
            .doubleValue("double1", Double.MAX_VALUE) // 添加名为double1的列，值为Double最大值
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加名为double2的列，值为Double包装的最大值
            .floatValue("float1", Float.MAX_VALUE) // 添加名为float1的列，值为Float最大值
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加名为float2的列，值为Float包装的最大值
            .intValue("int1", Integer.MAX_VALUE) // 添加名为int1的列，值为Integer最大值
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加名为int2的列，值为Integer包装的最大值
            .textValue("text", "a_value") // 添加名为text的列，值为字符串"a_value"
            .dateValue("date", ANY_DATE) // 添加名为date的列，值为ANY_DATE常量
            .timeValue("time", ANY_TIME) // 添加名为time的列，值为ANY_TIME常量
            .timestampValue("timestamp", ANY_TIMESTAMP) // 添加名为timestamp的列，值为ANY_TIMESTAMP常量
            .timestampTZValue("timestamptz", ANY_TIMESTAMPTZ) // 添加名为timestamptz的列，值为ANY_TIMESTAMPTZ常量
            .value(TextColumn.of("text2", "another_value")) // 使用TextColumn.of方法添加名为text2的列，值为"another_value"
            .attribute("a1", "v1") // 添加名为a1的属性，值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加多个属性，使用不可变Map
            .build(); // 构建Insert对象

    // Assert // 注释说明测试的断言阶段
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证构建的Insert对象的命名空间为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证构建的Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证构建的Insert对象的分区键为partitionKey1
    assertThat(actual.getClusteringKey()).hasValue(clusteringKey1); // 验证构建的Insert对象的聚簇键为clusteringKey1
    assertThat(actual.getColumns().size()).isEqualTo(18); // 验证构建的Insert对象包含18个列
    assertThat(actual.getColumns().get("bigint1").getBigIntValue()) // 获取bigint1列的大整数值并验证
        .isEqualTo(BigIntColumn.MAX_VALUE); // 验证bigint1列的值为BigIntColumn最大值
    assertThat(actual.getColumns().get("bigint2").getBigIntValue()) // 获取bigint2列的大整数值并验证
        .isEqualTo(Long.valueOf(BigIntColumn.MAX_VALUE)); // 验证bigint2列的值为Long包装的BigIntColumn最大值
    assertThat(actual.getColumns().get("blob1").getBlobValueAsBytes()) // 获取blob1列的二进制数据并验证
        .isEqualTo("blob".getBytes(StandardCharsets.UTF_8)); // 验证blob1列的值为byte数组形式的"blob"
    assertThat(actual.getColumns().get("blob2").getBlobValueAsByteBuffer()) // 获取blob2列的ByteBuffer并验证
        .isEqualTo(ByteBuffer.allocate(1)); // 验证blob2列的值为分配了1个字节的ByteBuffer
    assertThat(actual.getColumns().get("bool1").getBooleanValue()).isTrue(); // 验证bool1列的布尔值为true
    assertThat(actual.getColumns().get("bool2").getBooleanValue()).isTrue(); // 验证bool2列的布尔值为true
    assertThat(actual.getColumns().get("double1").getDoubleValue()).isEqualTo(Double.MAX_VALUE); // 验证double1列的值为Double最大值
    assertThat(actual.getColumns().get("double2").getDoubleValue()) // 获取double2列的双精度值并验证
        .isEqualTo(Double.valueOf(Double.MAX_VALUE)); // 验证double2列的值为Double包装的最大值
    assertThat(actual.getColumns().get("float1").getFloatValue()).isEqualTo(Float.MAX_VALUE); // 验证float1列的值为Float最大值
    assertThat(actual.getColumns().get("float2").getFloatValue()) // 获取float2列的单精度值并验证
        .isEqualTo(Float.valueOf(Float.MAX_VALUE)); // 验证float2列的值为Float包装的最大值
    assertThat(actual.getColumns().get("int1").getIntValue()).isEqualTo(Integer.MAX_VALUE); // 验证int1列的值为Integer最大值
    assertThat(actual.getColumns().get("int2").getIntValue()) // 获取int2列的整数值并验证
        .isEqualTo(Integer.valueOf(Integer.MAX_VALUE)); // 验证int2列的值为Integer包装的最大值
    assertThat(actual.getColumns().get("text").getTextValue()).isEqualTo("a_value"); // 验证text列的值为"a_value"
    assertThat(actual.getColumns().get("text2").getTextValue()).isEqualTo("another_value"); // 验证text2列的值为"another_value"
    assertThat(actual.getColumns().get("date").getDateValue()).isEqualTo(ANY_DATE); // 验证date列的值为ANY_DATE常量
    assertThat(actual.getColumns().get("time").getTimeValue()).isEqualTo(ANY_TIME); // 验证time列的值为ANY_TIME常量
    assertThat(actual.getColumns().get("timestamp").getTimestampValue()).isEqualTo(ANY_TIMESTAMP); // 验证timestamp列的值为ANY_TIMESTAMP常量
    assertThat(actual.getColumns().get("timestamptz").getTimestampTZValue()) // 获取timestamptz列的带时区时间戳值并验证
        .isEqualTo(ANY_TIMESTAMPTZ); // 验证timestamptz列的值为ANY_TIMESTAMPTZ常量
    assertThat(actual.getAttributes()) // 获取Insert对象的所有属性并验证
        .isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 验证属性包含a1、a2、a3三个键值对
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithAllValuesToNull_ShouldBuildInsertCorrectly() { // 测试将所有列值设置为null构建Insert对象的功能
    // Arrange Act // 注释说明测试的准备和执行阶段合并在一行
    Insert actual = // 创建Insert对象并赋值给actual变量
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .bigIntValue("bigint", null) // 添加名为bigint的列，值为null
            .blobValue("blob1", (byte[]) null) // 添加名为blob1的列，值为byte数组类型的null
            .blobValue("blob2", (ByteBuffer) null) // 添加名为blob2的列，值为ByteBuffer类型的null
            .booleanValue("bool", null) // 添加名为bool的列，值为null
            .doubleValue("double", null) // 添加名为double的列，值为null
            .floatValue("float", null) // 添加名为float的列，值为null
            .intValue("int", null) // 添加名为int的列，值为null
            .textValue("text", null) // 添加名为text的列，值为null
            .dateValue("date", null) // 添加名为date的列，值为null
            .timeValue("time", null) // 添加名为time的列，值为null
            .timestampValue("timestamp", null) // 添加名为timestamp的列，值为null
            .timestampTZValue("timestamptz", null) // 添加名为timestamptz的列，值为null
            .build(); // 构建Insert对象

    // Assert // 注释说明测试的断言阶段
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证构建的Insert对象的命名空间为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证构建的Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证构建的Insert对象的分区键为partitionKey1
    assertThat(actual.getClusteringKey()).isEmpty(); // 验证构建的Insert对象的聚簇键为空
    assertThat(actual.getColumns().size()).isEqualTo(12); // 验证构建的Insert对象包含12个列
    assertThat(actual.getColumns().get("bigint").hasNullValue()).isTrue(); // 验证bigint列的值为null
    assertThat(actual.getColumns().get("blob1").hasNullValue()).isTrue(); // 验证blob1列的值为null
    assertThat(actual.getColumns().get("blob2").hasNullValue()).isTrue(); // 验证blob2列的值为null
    assertThat(actual.getColumns().get("bool").hasNullValue()).isTrue(); // 验证bool列的值为null
    assertThat(actual.getColumns().get("double").hasNullValue()).isTrue(); // 验证double列的值为null
    assertThat(actual.getColumns().get("float").hasNullValue()).isTrue(); // 验证float列的值为null
    assertThat(actual.getColumns().get("int").hasNullValue()).isTrue(); // 验证int列的值为null
    assertThat(actual.getColumns().get("text").hasNullValue()).isTrue(); // 验证text列的值为null
    assertThat(actual.getColumns().get("date").hasNullValue()).isTrue(); // 验证date列的值为null
    assertThat(actual.getColumns().get("time").hasNullValue()).isTrue(); // 验证time列的值为null
    assertThat(actual.getColumns().get("timestamp").hasNullValue()).isTrue(); // 验证timestamp列的值为null
    assertThat(actual.getColumns().get("timestamptz").hasNullValue()).isTrue(); // 验证timestamptz列的值为null
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_WithTwoValueUsingSameColumnName_ShouldBuildInsertCorrectly() { // 测试使用相同列名设置两次值的功能，验证后设置的值会覆盖先设置的值
    // Arrange Act // 注释说明测试的准备和执行阶段合并在一行
    Insert actual = // 创建Insert对象并赋值给actual变量
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .bigIntValue("bigint", null) // 第一次设置名为bigint的列，值为null
            .textValue("bigint", "a_value") // 第二次设置名为bigint的列，值为"a_value"，会覆盖之前的null值
            .build(); // 构建Insert对象

    // Assert // 注释说明测试的断言阶段
    assertThat(actual.forNamespace()).hasValue(NAMESPACE_1); // 验证构建的Insert对象的命名空间为NAMESPACE_1
    assertThat(actual.forTable()).hasValue(TABLE_1); // 验证构建的Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(actual.getPartitionKey()).isEqualTo(partitionKey1); // 验证构建的Insert对象的分区键为partitionKey1
    assertThat(actual.getClusteringKey()).isEmpty(); // 验证构建的Insert对象的聚簇键为空
    assertThat(actual.getColumns().size()).isEqualTo(1); // 验证构建的Insert对象只包含1个列，因为两次设置使用相同列名
    assertThat(actual.getColumns().get("bigint").getTextValue()).isEqualTo("a_value"); // 验证bigint列的值为"a_value"，证明后设置的值覆盖了前面的null值
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingWithoutChange_ShouldCopy() { // 测试从现有Insert对象构建新Insert对象而不做任何修改的功能
    // Arrange // 注释说明测试的准备阶段
    Insert existingInsert = // 创建现有的Insert对象
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚簇键为clusteringKey1
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加名为bigint1的列，值为BigIntColumn最大值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加名为bigint2的列，值为Long包装的BigIntColumn最大值
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加名为blob1的列，值为byte数组形式的二进制数据
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加名为blob2的列，值为ByteBuffer形式的二进制数据
            .booleanValue("bool1", true) // 添加名为bool1的列，值为布尔值true
            .booleanValue("bool2", Boolean.TRUE) // 添加名为bool2的列，值为Boolean包装的TRUE
            .doubleValue("double1", Double.MAX_VALUE) // 添加名为double1的列，值为Double最大值
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加名为double2的列，值为Double包装的最大值
            .floatValue("float1", Float.MAX_VALUE) // 添加名为float1的列，值为Float最大值
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加名为float2的列，值为Float包装的最大值
            .intValue("int1", Integer.MAX_VALUE) // 添加名为int1的列，值为Integer最大值
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加名为int2的列，值为Integer包装的最大值
            .textValue("text", "a_value") // 添加名为text的列，值为字符串"a_value"
            .dateValue("date", ANY_DATE) // 添加名为date的列，值为ANY_DATE常量
            .timeValue("time", ANY_TIME) // 添加名为time的列，值为ANY_TIME常量
            .timestampValue("timestamp", ANY_TIMESTAMP) // 添加名为timestamp的列，值为ANY_TIMESTAMP常量
            .timestampTZValue("timestamptz", ANY_TIMESTAMPTZ) // 添加名为timestamptz的列，值为ANY_TIMESTAMPTZ常量
            .value(TextColumn.of("text2", "another_value")) // 使用TextColumn.of方法添加名为text2的列，值为"another_value"
            .build(); // 构建现有的Insert对象

    // Act // 注释说明测试的执行阶段
    Insert newInsert = Insert.newBuilder(existingInsert).build(); // 基于existingInsert对象创建新的Insert对象，不做任何修改

    // Assert // 注释说明测试的断言阶段
    assertThat(newInsert).isEqualTo(existingInsert); // 验证新创建的Insert对象与现有的Insert对象完全相等
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndUpdateAllParameters_ShouldBuildInsertWithUpdatedParameters() { // 测试从现有Insert对象构建新Insert对象并更新所有参数的功能
    // Arrange // 注释说明测试的准备阶段
    Insert existingInsert = // 创建现有的Insert对象
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚簇键为clusteringKey1
            .bigIntValue("bigint1", BigIntColumn.MAX_VALUE) // 添加名为bigint1的列，值为BigIntColumn最大值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MAX_VALUE)) // 添加名为bigint2的列，值为Long包装的BigIntColumn最大值
            .blobValue("blob1", "blob".getBytes(StandardCharsets.UTF_8)) // 添加名为blob1的列，值为byte数组形式的二进制数据
            .blobValue("blob2", ByteBuffer.allocate(1)) // 添加名为blob2的列，值为ByteBuffer形式的二进制数据
            .booleanValue("bool1", true) // 添加名为bool1的列，值为布尔值true
            .booleanValue("bool2", Boolean.TRUE) // 添加名为bool2的列，值为Boolean包装的TRUE
            .doubleValue("double1", Double.MAX_VALUE) // 添加名为double1的列，值为Double最大值
            .doubleValue("double2", Double.valueOf(Double.MAX_VALUE)) // 添加名为double2的列，值为Double包装的最大值
            .floatValue("float1", Float.MAX_VALUE) // 添加名为float1的列，值为Float最大值
            .floatValue("float2", Float.valueOf(Float.MAX_VALUE)) // 添加名为float2的列，值为Float包装的最大值
            .intValue("int1", Integer.MAX_VALUE) // 添加名为int1的列，值为Integer最大值
            .intValue("int2", Integer.valueOf(Integer.MAX_VALUE)) // 添加名为int2的列，值为Integer包装的最大值
            .textValue("text", "a_value") // 添加名为text的列，值为字符串"a_value"
            .dateValue("date", DateColumn.MAX_VALUE) // 添加名为date的列，值为DateColumn最大值
            .timeValue("time", TimeColumn.MAX_VALUE) // 添加名为time的列，值为TimeColumn最大值
            .timestampValue("timestamp", TimestampColumn.MAX_VALUE) // 添加名为timestamp的列，值为TimestampColumn最大值
            .timestampTZValue("timestamptz", TimestampTZColumn.MAX_VALUE) // 添加名为timestamptz的列，值为TimestampTZColumn最大值
            .value(TextColumn.of("text2", "another_value")) // 使用TextColumn.of方法添加名为text2的列，值为"another_value"
            .attribute("a1", "v1") // 添加名为a1的属性，值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加多个属性，使用不可变Map
            .build(); // 构建现有的Insert对象

    // Act // 注释说明测试的执行阶段
    Insert newInsert = // 创建新的Insert对象并赋值给newInsert变量
        Insert.newBuilder(existingInsert) // 基于existingInsert对象获取Insert的构建器实例
            .namespace(NAMESPACE_2) // 更新命名空间为NAMESPACE_2
            .table(TABLE_2) // 更新表名为TABLE_2
            .partitionKey(partitionKey2) // 更新分区键为partitionKey2
            .clusteringKey(clusteringKey2) // 更新聚簇键为clusteringKey2
            .clearValues() // 清除所有列值
            .bigIntValue("bigint1", BigIntColumn.MIN_VALUE) // 添加名为bigint1的列，值为BigIntColumn最小值
            .bigIntValue("bigint2", Long.valueOf(BigIntColumn.MIN_VALUE)) // 添加名为bigint2的列，值为Long包装的BigIntColumn最小值
            .blobValue("blob1", "foo".getBytes(StandardCharsets.UTF_8)) // 添加名为blob1的列，值为byte数组形式的"foo"
            .blobValue("blob2", ByteBuffer.allocate(2)) // 添加名为blob2的列，值为分配了2个字节的ByteBuffer
            .booleanValue("bool1", false) // 添加名为bool1的列，值为布尔值false
            .booleanValue("bool2", Boolean.FALSE) // 添加名为bool2的列，值为Boolean包装的FALSE
            .doubleValue("double1", Double.MIN_VALUE) // 添加名为double1的列，值为Double最小值
            .doubleValue("double2", Double.valueOf(Double.MIN_VALUE)) // 添加名为double2的列，值为Double包装的最小值
            .floatValue("float1", Float.MIN_VALUE) // 添加名为float1的列，值为Float最小值
            .floatValue("float2", Float.valueOf(Float.MIN_VALUE)) // 添加名为float2的列，值为Float包装的最小值
            .intValue("int1", Integer.MIN_VALUE) // 添加名为int1的列，值为Integer最小值
            .intValue("int2", Integer.valueOf(Integer.MIN_VALUE)) // 添加名为int2的列，值为Integer包装的最小值
            .textValue("text", "another_value") // 添加名为text的列，值为字符串"another_value"
            .dateValue("date", LocalDate.ofEpochDay(0)) // 添加名为date的列，值为epoch day 0对应的日期
            .timeValue("time", LocalTime.NOON) // 添加名为time的列，值为中午时间
            .timestampValue("timestamp", LocalDateTime.of(LocalDate.ofEpochDay(0), LocalTime.NOON)) // 添加名为timestamp的列，值为epoch day 0中午的日期时间
            .timestampTZValue("timestamptz", Instant.EPOCH) // 添加名为timestamptz的列，值为epoch瞬间
            .value(TextColumn.of("text2", "foo")) // 使用TextColumn.of方法添加名为text2的列，值为"foo"
            .clearAttributes() // 清除所有属性
            .attribute("a4", "v4") // 添加名为a4的属性，值为v4
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 批量添加多个属性，使用不可变Map
            .clearAttribute("a7") // 清除名为a7的属性
            .build(); // 构建新的Insert对象

    // Assert // 注释说明测试的断言阶段
    assertThat(newInsert.forNamespace()).hasValue(NAMESPACE_2); // 验证新Insert对象的命名空间为NAMESPACE_2
    assertThat(newInsert.forTable()).hasValue(TABLE_2); // 验证新Insert对象的表名为TABLE_2
    Assertions.<Key>assertThat(newInsert.getPartitionKey()).isEqualTo(partitionKey2); // 验证新Insert对象的分区键为partitionKey2
    assertThat(newInsert.getClusteringKey()).hasValue(clusteringKey2); // 验证新Insert对象的聚簇键为clusteringKey2
    assertThat(newInsert.getColumns().size()).isEqualTo(18); // 验证新Insert对象包含18个列
    assertThat(newInsert.getColumns().get("bigint1").getBigIntValue()) // 获取bigint1列的大整数值并验证
        .isEqualTo(BigIntColumn.MIN_VALUE); // 验证bigint1列的值为BigIntColumn最小值
    assertThat(newInsert.getColumns().get("bigint2").getBigIntValue()) // 获取bigint2列的大整数值并验证
        .isEqualTo(Long.valueOf(BigIntColumn.MIN_VALUE)); // 验证bigint2列的值为Long包装的BigIntColumn最小值
    assertThat(newInsert.getColumns().get("blob1").getBlobValueAsBytes()) // 获取blob1列的二进制数据并验证
        .isEqualTo("foo".getBytes(StandardCharsets.UTF_8)); // 验证blob1列的值为byte数组形式的"foo"
    assertThat(newInsert.getColumns().get("blob2").getBlobValueAsByteBuffer()) // 获取blob2列的ByteBuffer并验证
        .isEqualTo(ByteBuffer.allocate(2)); // 验证blob2列的值为分配了2个字节的ByteBuffer
    assertThat(newInsert.getColumns().get("bool1").getBooleanValue()).isFalse(); // 验证bool1列的布尔值为false
    assertThat(newInsert.getColumns().get("bool2").getBooleanValue()).isFalse(); // 验证bool2列的布尔值为false
    assertThat(newInsert.getColumns().get("double1").getDoubleValue()).isEqualTo(Double.MIN_VALUE); // 验证double1列的值为Double最小值
    assertThat(newInsert.getColumns().get("double2").getDoubleValue()) // 获取double2列的双精度值并验证
        .isEqualTo(Double.valueOf(Double.MIN_VALUE)); // 验证double2列的值为Double包装的最小值
    assertThat(newInsert.getColumns().get("float1").getFloatValue()).isEqualTo(Float.MIN_VALUE); // 验证float1列的值为Float最小值
    assertThat(newInsert.getColumns().get("float2").getFloatValue()) // 获取float2列的单精度值并验证
        .isEqualTo(Float.valueOf(Float.MIN_VALUE)); // 验证float2列的值为Float包装的最小值
    assertThat(newInsert.getColumns().get("int1").getIntValue()).isEqualTo(Integer.MIN_VALUE); // 验证int1列的值为Integer最小值
    assertThat(newInsert.getColumns().get("int2").getIntValue()) // 获取int2列的整数值并验证
        .isEqualTo(Integer.valueOf(Integer.MIN_VALUE)); // 验证int2列的值为Integer包装的最小值
    assertThat(newInsert.getColumns().get("text").getTextValue()).isEqualTo("another_value"); // 验证text列的值为"another_value"
    assertThat(newInsert.getColumns().get("date").getDateValue()) // 获取date列的日期值并验证
        .isEqualTo(LocalDate.ofEpochDay(0)); // 验证date列的值为epoch day 0对应的日期
    assertThat(newInsert.getColumns().get("time").getTimeValue()).isEqualTo(LocalTime.NOON); // 验证time列的值为中午时间
    assertThat(newInsert.getColumns().get("timestamp").getTimestampValue()) // 获取timestamp列的时间戳值并验证
        .isEqualTo(LocalDateTime.of(LocalDate.ofEpochDay(0), LocalTime.NOON)); // 验证timestamp列的值为epoch day 0中午的日期时间
    assertThat(newInsert.getColumns().get("timestamptz").getTimestampTZValue()) // 获取timestamptz列的带时区时间戳值并验证
        .isEqualTo(Instant.EPOCH); // 验证timestamptz列的值为epoch瞬间
    assertThat(newInsert.getColumns().get("text2").getTextValue()).isEqualTo("foo"); // 验证text2列的值为"foo"
    assertThat(newInsert.getAttributes()) // 获取新Insert对象的所有属性并验证
        .isEqualTo(ImmutableMap.of("a4", "v4", "a5", "v5", "a6", "v6")); // 验证属性包含a4、a5、a6三个键值对，a7已被清除
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndClearValue_ShouldBuildInsertWithoutClearedValues() { // 测试从现有Insert对象构建新Insert对象并清除特定列值的功能
    // Arrange // 注释说明测试的准备阶段
    Insert existingInsert = // 创建现有的Insert对象
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .booleanValue("bool", Boolean.TRUE) // 添加名为bool的列，值为Boolean.TRUE
            .doubleValue("double", Double.MIN_VALUE) // 添加名为double的列，值为Double最小值
            .build(); // 构建现有的Insert对象

    // Act // 注释说明测试的执行阶段
    Insert newInsert = // 创建新的Insert对象并赋值给newInsert变量
        Insert.newBuilder(existingInsert) // 基于existingInsert对象获取Insert的构建器实例
            .clearValue("double") // 清除名为double的列值
            .clearValue("unknown_column") // 尝试清除不存在的列名，应该被忽略
            .build(); // 构建新的Insert对象

    // Assert // 注释说明测试的断言阶段
    assertThat(newInsert.forNamespace()).hasValue(NAMESPACE_1); // 验证新Insert对象的命名空间为NAMESPACE_1
    assertThat(newInsert.forTable()).hasValue(TABLE_1); // 验证新Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(newInsert.getPartitionKey()).isEqualTo(partitionKey1); // 验证新Insert对象的分区键为partitionKey1
    assertThat(newInsert.getClusteringKey()).isEmpty(); // 验证新Insert对象的聚簇键为空
    assertThat(newInsert.getColumns().size()).isEqualTo(1); // 验证新Insert对象只包含1个列，double列已被清除
    assertThat(newInsert.getColumns().get("bool").getBooleanValue()).isTrue(); // 验证bool列的布尔值为true，未被清除
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndClearClusteringKey_ShouldBuildInsertWithoutClusteringKey() { // 测试从现有Insert对象构建新Insert对象并清除聚簇键的功能
    // Arrange // 注释说明测试的准备阶段
    Insert existingInsert = // 创建现有的Insert对象
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚簇键为clusteringKey1
            .build(); // 构建现有的Insert对象

    // Act // 注释说明测试的执行阶段
    Insert newInsert = Insert.newBuilder(existingInsert).clearClusteringKey().build(); // 基于existingInsert对象创建新Insert对象并清除聚簇键

    // Assert // 注释说明测试的断言阶段
    assertThat(newInsert.forNamespace()).hasValue(NAMESPACE_1); // 验证新Insert对象的命名空间为NAMESPACE_1
    assertThat(newInsert.forTable()).hasValue(TABLE_1); // 验证新Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(newInsert.getPartitionKey()).isEqualTo(partitionKey1); // 验证新Insert对象的分区键为partitionKey1
    assertThat(newInsert.getClusteringKey()).isEmpty(); // 验证新Insert对象的聚簇键已被清除为空
    assertThat(newInsert.getColumns()).isEmpty(); // 验证新Insert对象的列集合为空
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void build_FromExistingAndClearNamespace_ShouldBuildInsertWithoutNamespace() { // 测试从现有Insert对象构建新Insert对象并清除命名空间的功能
    // Arrange // 注释说明测试的准备阶段
    Insert existingInsert = // 创建现有的Insert对象
        Insert.newBuilder() // 获取Insert的构建器实例
            .namespace(NAMESPACE_1) // 设置命名空间为NAMESPACE_1
            .table(TABLE_1) // 设置表名为TABLE_1
            .partitionKey(partitionKey1) // 设置分区键为partitionKey1
            .clusteringKey(clusteringKey1) // 设置聚簇键为clusteringKey1
            .build(); // 构建现有的Insert对象

    // Act // 注释说明测试的执行阶段
    Insert newInsert = Insert.newBuilder(existingInsert).clearNamespace().build(); // 基于existingInsert对象创建新Insert对象并清除命名空间

    // Assert // 注释说明测试的断言阶段
    assertThat(newInsert.forNamespace()).isEmpty(); // 验证新Insert对象的命名空间已被清除为空
    assertThat(newInsert.forTable()).hasValue(TABLE_1); // 验证新Insert对象的表名为TABLE_1
    Assertions.<Key>assertThat(newInsert.getPartitionKey()).isEqualTo(partitionKey1); // 验证新Insert对象的分区键为partitionKey1
    assertThat(newInsert.getClusteringKey()).hasValue(clusteringKey1); // 验证新Insert对象的聚簇键为clusteringKey1
    assertThat(newInsert.getColumns()).isEmpty(); // 验证新Insert对象的列集合为空
  }
} // 类结束符号，表示InsertBuilderTest类定义结束