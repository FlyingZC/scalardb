package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class GetBuilderTest { // GetBuilderTest类，用于测试GetBuilder的各种构建场景和边界条件
  private static final String NAMESPACE_1 = "namespace1"; // 定义命名空间的常量
  private static final String NAMESPACE_2 = "namespace2"; // 定义命名空间的常量

  private static final String TABLE_1 = "table1"; // 定义表的常量
  private static final String TABLE_2 = "table2"; // 定义表的常量
  @Mock private Key partitionKey1; // 使用Mockito创建模拟对象
  @Mock private Key partitionKey2; // 使用Mockito创建模拟对象
  @Mock private Key clusteringKey1; // 使用Mockito创建模拟对象
  @Mock private Key clusteringKey2; // 使用Mockito创建模拟对象
  @Mock private Key indexKey1; // 使用Mockito创建模拟对象
  @Mock private Key indexKey2; // 使用Mockito创建模拟对象
  @Mock private ConditionalExpression condition; // 使用Mockito创建模拟对象

  @BeforeEach // 在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试setUp
    MockitoAnnotations.openMocks(this).close();
  }

  @Test // 标记为测试方法
  public void buildGet_WithMandatoryParameters_ShouldBuildGetWithMandatoryParameters() { // 测试buildGet_WithMandatoryParameters_ShouldBuildGetWithMandatoryParameters
    // Arrange Act
    Get actual = Get.newBuilder().table(TABLE_1).partitionKey(partitionKey1).build(); // 创建对象

    // Assert
    assertThat(actual) // 断言验证
        .isEqualTo( // 等于
            new Get(
                null,
                TABLE_1,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGet_WithClusteringKey_ShouldBuildGetWithClusteringKey() { // 测试buildGet_WithClusteringKey_ShouldBuildGetWithClusteringKey
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                clusteringKey1,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_WithAllParametersExceptForConjunctions_ShouldBuildGetWithAllParametersExceptForConjunctions() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .projection("c1") // 添加投影列
            .projection("c2") // 添加投影列
            .projections(Arrays.asList("c3", "c4")) // 创建列表
            .projections("c5", "c6") // 批量添加投影列
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .readTag("policyName1", "readTag") // 添加读标签
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                clusteringKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of( // 创建不可变集合
                    "a1",
                    "v1",
                    "a2",
                    "v2",
                    "a3",
                    "v3",
                    AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 读标签属性名
                    "readTag"),
                Arrays.asList("c1", "c2", "c3", "c4", "c5", "c6"), // 创建列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGet_WithConjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGet_WithConjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get1 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .clusteringKey(clusteringKey1) // 设置聚类键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象
    Get get2 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象
    Get get3 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象
    Get get4 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    Get expected = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            partitionKey1,
            clusteringKey1,
            Consistency.EVENTUAL, // 设置一致性级别
            ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"), // 创建不可变集合
            Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
            ImmutableSet.of( // 创建不可变集合
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)))); // 构建条件

    assertThat(get1).isEqualTo(expected); // 断言验证
    assertThat(get2).isEqualTo(expected); // 断言验证
    assertThat(get3).isEqualTo(expected); // 断言验证
    assertThat(get4).isEqualTo(expected); // 断言验证
  }

  @Test // 标记为测试方法
  public void buildGet_WithConditionAndConditionSet_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGet_WithConditionAndConditionSet_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_WithDisjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGet_WithDisjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get1 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .clusteringKey(clusteringKey1) // 设置聚类键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象
    Get get2 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象
    Get get3 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象
    Get get4 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .build(); // 构建对象

    // Assert
    Get expected = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            partitionKey1,
            clusteringKey1,
            Consistency.EVENTUAL, // 设置一致性级别
            ImmutableMap.of(), // 创建不可变集合
            Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
            ImmutableSet.of( // 创建不可变集合
                Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10)), // 构建条件
                Conjunction.of(ConditionBuilder.column("ck2").isGreaterThanInt(10)), // 构建条件
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                Conjunction.of(ConditionBuilder.column("col1").isGreaterThanInt(10)))); // 构建条件

    assertThat(get1).isEqualTo(expected); // 断言验证
    assertThat(get2).isEqualTo(expected); // 断言验证
    assertThat(get3).isEqualTo(expected); // 断言验证
    assertThat(get4).isEqualTo(expected); // 断言验证
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingAndAddTwoOrConditions_ShouldBuildGetWithUpdatedParameters() { // 测试buildGet_FromExistingAndAddTwoOrConditions_ShouldBuildGetWithUpdatedParameters
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.SEQUENTIAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of(ConditionBuilder.column("ck2").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_WithConditionOrConditionSet_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGet_WithConditionOrConditionSet_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of(ConditionBuilder.column("col1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_WithTwoOrConditionSet_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGet_WithTwoOrConditionSet_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where( // 添加条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("col2").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("col1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col2").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_WithOrConditionSets_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGet_WithOrConditionSets_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .whereAnd( // 添加OR条件集集合
                ImmutableSet.of( // 创建不可变集合
                    ConditionSetBuilder.orConditionSet( // 构建条件集
                            ImmutableSet.of( // 创建不可变集合
                                ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                                ConditionBuilder.column("ck2").isGreaterThanInt(10))) // 构建条件
                        .build(), // 构建对象
                    ConditionSetBuilder.orConditionSet( // 构建条件集
                            ImmutableSet.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))) // 创建不可变集合
                        .build())) // 构建对象
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_WithAndConditionSets_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGet_WithAndConditionSets_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .whereOr( // 添加AND条件集集合
                ImmutableSet.of( // 创建不可变集合
                    ConditionSetBuilder.andConditionSet( // 构建条件集
                            ImmutableSet.of( // 创建不可变集合
                                ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                                ConditionBuilder.column("ck2").isGreaterThanInt(10))) // 构建条件
                        .build(), // 构建对象
                    ConditionSetBuilder.andConditionSet( // 构建条件集
                            ImmutableSet.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))) // 创建不可变集合
                        .build())) // 构建对象
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck2").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_WithEmptyOrConditionSet_ShouldBuildGetWithoutConjunctionCorrectly() { // 测试buildGet_WithEmptyOrConditionSet_ShouldBuildGetWithoutConjunctionCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where(ConditionSetBuilder.orConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .and(ConditionSetBuilder.orConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGet_WithEmptyAndConditionSet_ShouldBuildGetWithoutConjunctionCorrectly() { // 测试buildGet_WithEmptyAndConditionSet_ShouldBuildGetWithoutConjunctionCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where(ConditionSetBuilder.andConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .or(ConditionSetBuilder.andConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGet_WithEmptyOrConditionSets_ShouldBuildGetWithoutConjunctionCorrectly() { // 测试buildGet_WithEmptyOrConditionSets_ShouldBuildGetWithoutConjunctionCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .whereAnd(ImmutableSet.of()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGet_WithEmptyAndConditionSets_ShouldBuildGetWithoutConjunctionCorrectly() { // 测试buildGet_WithEmptyAndConditionSets_ShouldBuildGetWithoutConjunctionCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .whereOr(ImmutableSet.of()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingWithoutChange_ShouldCopy() { // 测试buildGet_FromExistingWithoutChange_ShouldCopy
    // Arrange
    Get existingGet = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            partitionKey1,
            clusteringKey1,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of(), // 创建不可变集合
            Arrays.asList("c1", "c2"), // 创建列表
            ImmutableSet.of()); // 创建不可变集合

    // Act
    Get newGet = Get.newBuilder(existingGet).build(); // 创建对象

    // Assert
    assertThat(newGet).isEqualTo(existingGet); // 断言验证
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_FromExistingAndUpdateAllParametersExceptConjunctions_ShouldBuildGetWithUpdatedParameters() {
    // Arrange
    Get existingGet1 = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            partitionKey1,
            clusteringKey1,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"), // 创建不可变集合
            Arrays.asList("c1", "c2"), // 创建列表
            ImmutableSet.of( // 创建不可变集合
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)))); // 构建条件
    Get existingGet2 = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            partitionKey1,
            clusteringKey1,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of(AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", "readTag"), // 创建不可变集合
            Collections.emptyList(), // 空列表
            ImmutableSet.of()); // 创建不可变集合

    // Act
    Get newGet1 = // 创建对象
        Get.newBuilder(existingGet1) // 创建构建器
            .partitionKey(partitionKey2) // 设置分区键
            .clusteringKey(clusteringKey2) // 设置聚类键
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("c3", "c4")) // 创建列表
            .projection("c5") // 添加投影列
            .projections("c6", "c7") // 批量添加投影列
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .readTag("policyName1", "readTag") // 添加读标签
            .build(); // 构建对象
    Get newGet2 = Get.newBuilder(existingGet2).clearReadTag("policyName1").build(); // 创建对象

    // Assert
    assertThat(newGet1) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_2,
                TABLE_2,
                partitionKey2,
                clusteringKey2,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of( // 创建不可变集合
                    "a4",
                    "v4",
                    "a5",
                    "v5",
                    "a6",
                    "v6",
                    AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 读标签属性名
                    "readTag"),
                Arrays.asList("c3", "c4", "c5", "c6", "c7"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10))))); // 构建条件
    assertThat(newGet2) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                clusteringKey1,
                Consistency.LINEARIZABLE, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_FromExistingWithConditionsAndUpdateAllParameters_ShouldBuildGetWithUpdatedParameters() {
    // Arrange
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚类键
            .where(ConditionBuilder.column("pk1").isGreaterThanInt(10)) // 构建条件
            .projection("pk1") // 添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象
    Get expected = // 创建对象
        new Get(
            NAMESPACE_2,
            TABLE_2,
            partitionKey2,
            clusteringKey2,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of("a4", "v4", "a5", "v5", "a6", "v6"), // 创建不可变集合
            Arrays.asList("ck1", "ck2", "ck3", "ck4", "ck5"), // 创建列表
            ImmutableSet.of( // 创建不可变集合
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)))); // 构建条件

    // Act
    Get newGet1 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .partitionKey(partitionKey2) // 设置分区键
            .clusteringKey(clusteringKey2) // 设置聚类键
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象
    Get newGet2 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .clearConditions() // 清除条件
            .partitionKey(partitionKey2) // 设置分区键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .clusteringKey(clusteringKey2) // 设置聚类键
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象
    Get newGet3 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .clearConditions() // 清除条件
            .partitionKey(partitionKey2) // 设置分区键
            .clusteringKey(clusteringKey2) // 设置聚类键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象
    Get newGet4 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .clearConditions() // 清除条件
            .partitionKey(partitionKey2) // 设置分区键
            .clusteringKey(clusteringKey2) // 设置聚类键
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象
    Get newGet5 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .clearConditions() // 清除条件
            .partitionKey(partitionKey2) // 设置分区键
            .clusteringKey(clusteringKey2) // 设置聚类键
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象

    // Assert
    assertThat(newGet1).isEqualTo(expected); // 断言验证
    assertThat(newGet2).isEqualTo(expected); // 断言验证
    assertThat(newGet3).isEqualTo(expected); // 断言验证
    assertThat(newGet4).isEqualTo(expected); // 断言验证
    assertThat(newGet5).isEqualTo(expected); // 断言验证
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_FromExistingAndAddConditionAndConditionSet_ShouldBuildGetWithUpdatedParameters() {
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.SEQUENTIAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_FromExistingAndAddConditionOrConditionSet_ShouldBuildGetWithUpdatedParameters() {
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.SEQUENTIAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of(ConditionBuilder.column("col1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingAndAddTwoAndConditionSet_ShouldBuildGetWithUpdatedParameters() { // 测试buildGet_FromExistingAndAddTwoAndConditionSet_ShouldBuildGetWithUpdatedParameters
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .where( // 添加条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("col2").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.SEQUENTIAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col2").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col2").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingAndAddTwoOrConditionSet_ShouldBuildGetWithUpdatedParameters() { // 测试buildGet_FromExistingAndAddTwoOrConditionSet_ShouldBuildGetWithUpdatedParameters
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .where( // 添加条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("col2").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.SEQUENTIAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("col1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col2").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingWithOrConditionSets_ShouldBuildGetWithUpdatedParameters() { // 测试buildGet_FromExistingWithOrConditionSets_ShouldBuildGetWithUpdatedParameters
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .whereAnd( // 添加OR条件集集合
                ImmutableSet.of( // 创建不可变集合
                    ConditionSetBuilder.orConditionSet( // 构建条件集
                            ImmutableSet.of( // 创建不可变集合
                                ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                                ConditionBuilder.column("ck2").isGreaterThanInt(10))) // 构建条件
                        .build(), // 构建对象
                    ConditionSetBuilder.orConditionSet( // 构建条件集
                            ImmutableSet.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))) // 创建不可变集合
                        .build())) // 构建对象
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.SEQUENTIAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingWithAndConditionSets_ShouldBuildGetWithUpdatedParameters() { // 测试buildGet_FromExistingWithAndConditionSets_ShouldBuildGetWithUpdatedParameters
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .whereOr( // 添加AND条件集集合
                ImmutableSet.of( // 创建不可变集合
                    ConditionSetBuilder.andConditionSet( // 构建条件集
                            ImmutableSet.of( // 创建不可变集合
                                ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                                ConditionBuilder.column("ck2").isGreaterThanInt(10))) // 构建条件
                        .build(), // 构建对象
                    ConditionSetBuilder.andConditionSet( // 构建条件集
                            ImmutableSet.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))) // 创建不可变集合
                        .build())) // 构建对象
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                Consistency.SEQUENTIAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck2").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_FromExistingAndUpdateNamespaceAndTableAfterWhere_ShouldBuildGetWithNewNamespaceAndTable() {
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_2,
                TABLE_2,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingAndClearNamespaceAfterWhere_ShouldBuildGetWithoutNamespace() { // 测试buildGet_FromExistingAndClearNamespaceAfterWhere_ShouldBuildGetWithoutNamespace
    // Arrange
    Get get = // 创建对象
        Get.newBuilder().namespace(NAMESPACE_1).table(TABLE_1).partitionKey(partitionKey1).build(); // 设置命名空间

    // Act
    Get newGet = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .clearNamespace() // 清除命名空间
            .build(); // 构建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                null,
                TABLE_1,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                ImmutableList.of(), // 创建不可变集合
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingAndClearClusteringKey_ShouldBuildGetWithoutClusteringKey() { // 测试buildGet_FromExistingAndClearClusteringKey_ShouldBuildGetWithoutClusteringKey
    // Arrange
    Get existingGet = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            partitionKey1,
            clusteringKey1,
            null,
            ImmutableMap.of(), // 创建不可变集合
            Collections.emptyList(), // 空列表
            ImmutableSet.of()); // 创建不可变集合

    // Act
    Get newGet = Get.newBuilder(existingGet).clearClusteringKey().build(); // 创建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                NAMESPACE_1,
                TABLE_1,
                partitionKey1,
                null,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_FromExistingWithUnsupportedOperation_ShouldThrowUnsupportedOperationException() {
    // Arrange
    Get existingGet = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            partitionKey1,
            clusteringKey1,
            null,
            ImmutableMap.of(), // 创建不可变集合
            Collections.emptyList(), // 空列表
            ImmutableSet.of()); // 创建不可变集合

    // Act Assert
    assertThatThrownBy(() -> Get.newBuilder(existingGet).indexKey(indexKey1)) // 断言验证
        .isInstanceOf(UnsupportedOperationException.class); // 验证异常类型
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGet_FromExistingWithConditionAndCallWhereBeforeClearingCondition_ShouldThrowUnsupportedOperationException() {
    // Arrange
    Get existingGet = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .where(ConditionBuilder.column("pk1").isGreaterThanInt(10)) // 构建条件
            .build(); // 构建对象

    // Act Assert
    assertThatThrownBy(() -> Get.newBuilder(existingGet).where(condition)) // 断言验证
        .isInstanceOf(IllegalStateException.class); // 验证异常类型
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_WithMandatoryParameters_ShouldBuildGetWithMandatoryParameters() { // 测试buildGetWithIndex_WithMandatoryParameters_ShouldBuildGetWithMandatoryParameters
    // Arrange Act
    Get actual = Get.newBuilder().table(TABLE_1).indexKey(indexKey1).build(); // 创建对象

    // Assert
    assertThat(actual) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                null,
                TABLE_1,
                indexKey1,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_WithAllParametersExceptForConjunctions_ShouldBuildGetWithAllParametersExceptForConjunctions() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .projection("c1") // 添加投影列
            .projection("c2") // 添加投影列
            .projections(Arrays.asList("c3", "c4")) // 创建列表
            .projections("c5", "c6") // 批量添加投影列
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .readTag("policyName1", "readTag") // 添加读标签
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of( // 创建不可变集合
                    "a1",
                    "v1",
                    "a2",
                    "v2",
                    "a3",
                    "v3",
                    AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 读标签属性名
                    "readTag"),
                Arrays.asList("c1", "c2", "c3", "c4", "c5", "c6"), // 创建列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_WithConjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGetWithIndex_WithConjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get1 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象
    Get get2 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象
    Get get3 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    Get expected = // 创建对象
        new GetWithIndex(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            Consistency.EVENTUAL, // 设置一致性级别
            ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"), // 创建不可变集合
            Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
            ImmutableSet.of( // 创建不可变集合
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)))); // 构建条件

    assertThat(get1).isEqualTo(expected); // 断言验证
    assertThat(get2).isEqualTo(expected); // 断言验证
    assertThat(get3).isEqualTo(expected); // 断言验证
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_WithConditionAndConditionSet_ShouldBuildGetWithConditionsCorrectly() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_WithDisjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGetWithIndex_WithDisjunctiveNormalForm_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get1 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象
    Get get2 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象
    Get get3 = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .build(); // 构建对象

    // Assert
    Get expected = // 创建对象
        new GetWithIndex(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            Consistency.EVENTUAL, // 设置一致性级别
            ImmutableMap.of(), // 创建不可变集合
            Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
            ImmutableSet.of( // 创建不可变集合
                Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10)), // 构建条件
                Conjunction.of(ConditionBuilder.column("ck2").isGreaterThanInt(10)), // 构建条件
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                Conjunction.of(ConditionBuilder.column("col1").isGreaterThanInt(10)))); // 构建条件

    assertThat(get1).isEqualTo(expected); // 断言验证
    assertThat(get2).isEqualTo(expected); // 断言验证
    assertThat(get3).isEqualTo(expected); // 断言验证
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_WithConditionOrConditionSet_ShouldBuildGetWithConditionsCorrectly() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of(ConditionBuilder.column("ck1").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of(ConditionBuilder.column("col1").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_WithTwoOrConditionSet_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGetWithIndex_WithTwoOrConditionSet_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where( // 添加条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .or( // 添加OR条件
                ConditionSetBuilder.condition(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
                    .and(ConditionBuilder.column("col2").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck4").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("col1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("col2").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_WithOrConditionSets_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGetWithIndex_WithOrConditionSets_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .whereAnd( // 添加OR条件集集合
                ImmutableSet.of( // 创建不可变集合
                    ConditionSetBuilder.orConditionSet( // 构建条件集
                            ImmutableSet.of( // 创建不可变集合
                                ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                                ConditionBuilder.column("ck2").isGreaterThanInt(10))) // 构建条件
                        .build(), // 构建对象
                    ConditionSetBuilder.orConditionSet( // 构建条件集
                            ImmutableSet.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))) // 创建不可变集合
                        .build())) // 构建对象
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck3").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_WithAndConditionSets_ShouldBuildGetWithConditionsCorrectly() { // 测试buildGetWithIndex_WithAndConditionSets_ShouldBuildGetWithConditionsCorrectly
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .whereOr( // 添加AND条件集集合
                ImmutableSet.of( // 创建不可变集合
                    ConditionSetBuilder.andConditionSet( // 构建条件集
                            ImmutableSet.of( // 创建不可变集合
                                ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                                ConditionBuilder.column("ck2").isGreaterThanInt(10))) // 构建条件
                        .build(), // 构建对象
                    ConditionSetBuilder.andConditionSet( // 构建条件集
                            ImmutableSet.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))) // 创建不可变集合
                        .build())) // 构建对象
            .projections(Arrays.asList("pk1", "ck1")) // 创建列表
            .projection("ck2") // 添加投影列
            .projections("ck3", "ck4") // 批量添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("pk1", "ck1", "ck2", "ck3", "ck4"), // 创建列表
                ImmutableSet.of( // 创建不可变集合
                    Conjunction.of( // 创建合取式
                        ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                        ConditionBuilder.column("ck2").isGreaterThanInt(10)), // 构建条件
                    Conjunction.of(ConditionBuilder.column("ck3").isGreaterThanInt(10))))); // 构建条件
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_WithEmptyOrConditionSet_ShouldBuildGetWithoutConjunctionCorrectly() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where(ConditionSetBuilder.orConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .and(ConditionSetBuilder.orConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_WithEmptyAndConditionSet_ShouldBuildGetWithoutConjunctionCorrectly() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where(ConditionSetBuilder.andConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .or(ConditionSetBuilder.andConditionSet(ImmutableSet.of()).build()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_WithEmptyOrConditionSets_ShouldBuildGetWithoutConjunctionCorrectly() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .whereAnd(ImmutableSet.of()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_WithEmptyAndConditionSets_ShouldBuildGetWithoutConjunctionCorrectly() {
    // Arrange Act
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .whereOr(ImmutableSet.of()) // 创建不可变集合
            .build(); // 构建对象

    // Assert
    assertThat(get) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                null,
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_FromExistingWithoutChange_ShouldCopy() { // 测试buildGetWithIndex_FromExistingWithoutChange_ShouldCopy
    // Arrange
    GetWithIndex existingGet = // 创建对象
        new GetWithIndex(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of(), // 创建不可变集合
            Arrays.asList("c1", "c2"), // 创建列表
            ImmutableSet.of()); // 创建不可变集合

    // Act
    Get newGet = Get.newBuilder(existingGet).build(); // 创建对象

    // Assert
    assertThat(newGet).isEqualTo(existingGet); // 断言验证
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_FromExistingAndUpdateAllParameters_ShouldBuildGetWithUpdatedParameters() {
    // Arrange
    GetWithIndex existingGet1 = // 创建对象
        new GetWithIndex(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            Consistency.EVENTUAL, // 设置一致性级别
            ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"), // 创建不可变集合
            Arrays.asList("c1", "c2"), // 创建列表
            ImmutableSet.of()); // 创建不可变集合
    GetWithIndex existingGet2 = // 创建对象
        new GetWithIndex(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            Consistency.EVENTUAL, // 设置一致性级别
            ImmutableMap.of(AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", "readTag"), // 创建不可变集合
            Collections.emptyList(), // 空列表
            ImmutableSet.of()); // 创建不可变集合

    // Act
    Get newGet1 = // 创建对象
        Get.newBuilder(existingGet1) // 创建构建器
            .indexKey(indexKey2) // 设置索引键
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("c3", "c4")) // 创建列表
            .projection("c5") // 添加投影列
            .projections("c6", "c7") // 批量添加投影列
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .readTag("policyName1", "readTag") // 添加读标签
            .build(); // 构建对象
    Get newGet2 = Get.newBuilder(existingGet2).clearReadTag("policyName1").build(); // 创建对象

    // Assert
    assertThat(newGet1) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_2,
                TABLE_2,
                indexKey2,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of( // 创建不可变集合
                    "a4",
                    "v4",
                    "a5",
                    "v5",
                    "a6",
                    "v6",
                    AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // 读标签属性名
                    "readTag"),
                Arrays.asList("c3", "c4", "c5", "c6", "c7"), // 创建列表
                ImmutableSet.of())); // 创建不可变集合
    assertThat(newGet2) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                NAMESPACE_1,
                TABLE_1,
                indexKey1,
                Consistency.EVENTUAL, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Collections.emptyList(), // 空列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_FromExistingWithConditionsAndUpdateAllParameters_ShouldBuildGetWithUpdatedParameters() {
    // Arrange
    Get get = // 创建对象
        Get.newBuilder() // 创建构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .indexKey(indexKey1) // 设置索引键
            .where(ConditionBuilder.column("pk1").isGreaterThanInt(10)) // 构建条件
            .projection("pk1") // 添加投影列
            .consistency(Consistency.EVENTUAL) // 设置一致性级别
            .attribute("a1", "v1") // 添加属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 创建不可变集合
            .build(); // 构建对象
    Get expected = // 创建对象
        new GetWithIndex(
            NAMESPACE_2,
            TABLE_2,
            indexKey2,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of("a4", "v4", "a5", "v5", "a6", "v6"), // 创建不可变集合
            Arrays.asList("ck1", "ck2", "ck3", "ck4", "ck5"), // 创建列表
            ImmutableSet.of( // 创建不可变集合
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck3").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)), // 构建条件
                Conjunction.of( // 创建合取式
                    ConditionBuilder.column("ck1").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck2").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("ck4").isGreaterThanInt(10), // 构建条件
                    ConditionBuilder.column("col1").isGreaterThanInt(10)))); // 构建条件

    // Act
    Get newGet1 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .indexKey(indexKey2) // 设置索引键
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象
    Get newGet2 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .indexKey(indexKey2) // 设置索引键
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象
    Get newGet3 = // 创建对象
        Get.newBuilder(get) // 创建构建器
            .namespace(NAMESPACE_2) // 设置命名空间
            .table(TABLE_2) // 设置表名
            .indexKey(indexKey2) // 设置索引键
            .clearProjections() // 清除投影列表
            .projections(Arrays.asList("ck1", "ck2")) // 创建列表
            .projection("ck3") // 添加投影列
            .projections("ck4", "ck5") // 批量添加投影列
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column("ck1").isGreaterThanInt(10)) // 构建条件
            .and(ConditionBuilder.column("ck2").isGreaterThanInt(10)) // 构建条件
            .and( // 添加AND条件
                ConditionSetBuilder.condition(ConditionBuilder.column("ck3").isGreaterThanInt(10)) // 构建条件
                    .or(ConditionBuilder.column("ck4").isGreaterThanInt(10)) // 构建条件
                    .build()) // 构建对象
            .and(ConditionBuilder.column("col1").isGreaterThanInt(10)) // 构建条件
            .clearAttributes() // 清除属性
            .attribute("a4", "v4") // 添加属性
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 创建不可变集合
            .clearAttribute("a7") // 清除指定属性
            .build(); // 构建对象

    // Assert
    assertThat(newGet1).isEqualTo(expected); // 断言验证
    assertThat(newGet2).isEqualTo(expected); // 断言验证
    assertThat(newGet3).isEqualTo(expected); // 断言验证
  }

  @Test // 标记为测试方法
  public void // 测试void
      buildGetWithIndex_FromExistingWithUnsupportedOperation_ShouldThrowUnsupportedOperationException() {
    // Arrange
    GetWithIndex existingGet = // 创建对象
        new GetWithIndex(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            null,
            ImmutableMap.of(), // 创建不可变集合
            Collections.emptyList(), // 空列表
            ImmutableSet.of()); // 创建不可变集合

    // Act Assert
    assertThatThrownBy(() -> Get.newBuilder(existingGet).partitionKey(partitionKey1)) // 断言验证
        .isInstanceOf(UnsupportedOperationException.class); // 验证异常类型
    assertThatThrownBy(() -> Get.newBuilder(existingGet).clusteringKey(clusteringKey1)) // 断言验证
        .isInstanceOf(UnsupportedOperationException.class); // 验证异常类型
    assertThatThrownBy(() -> Get.newBuilder(existingGet).clearClusteringKey()) // 断言验证
        .isInstanceOf(UnsupportedOperationException.class); // 验证异常类型
  }

  @Test // 标记为测试方法
  public void buildGet_FromExistingAndClearNamespace_ShouldBuildGetWithoutNamespace() { // 测试buildGet_FromExistingAndClearNamespace_ShouldBuildGetWithoutNamespace
    // Arrange
    Get existingGet = // 创建对象
        new Get(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            null,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of(), // 创建不可变集合
            Arrays.asList("c1", "c2"), // 创建列表
            ImmutableSet.of()); // 创建不可变集合

    // Act
    Get newGet = Get.newBuilder(existingGet).clearNamespace().build(); // 创建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new Get(
                null,
                TABLE_1,
                indexKey1,
                null,
                Consistency.LINEARIZABLE, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("c1", "c2"), // 创建列表
                ImmutableSet.of())); // 创建不可变集合
  }

  @Test // 标记为测试方法
  public void buildGetWithIndex_FromExistingAndClearNamespace_ShouldBuildGetWithoutNamespace() { // 测试buildGetWithIndex_FromExistingAndClearNamespace_ShouldBuildGetWithoutNamespace
    // Arrange
    GetWithIndex existingGet = // 创建对象
        new GetWithIndex(
            NAMESPACE_1,
            TABLE_1,
            indexKey1,
            Consistency.LINEARIZABLE, // 设置一致性级别
            ImmutableMap.of(), // 创建不可变集合
            Arrays.asList("c1", "c2"), // 创建列表
            ImmutableSet.of()); // 创建不可变集合

    // Act
    Get newGet = Get.newBuilder(existingGet).clearNamespace().build(); // 创建对象

    // Assert
    assertThat(newGet) // 断言验证
        .isEqualTo( // 等于
            new GetWithIndex(
                null,
                TABLE_1,
                indexKey1,
                Consistency.LINEARIZABLE, // 设置一致性级别
                ImmutableMap.of(), // 创建不可变集合
                Arrays.asList("c1", "c2"), // 创建列表
                ImmutableSet.of())); // 创建不可变集合
  }
}
