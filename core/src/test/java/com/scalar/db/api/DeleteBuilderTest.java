package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Key;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class DeleteBuilderTest { // DeleteBuilder的单元测试类，验证Delete构建器的各种构建场景
  private static final String NAMESPACE_1 = "namespace1"; // 测试用常量：第一个命名空间名称
  private static final String NAMESPACE_2 = "namespace2"; // 测试用常量：第二个命名空间名称

  private static final String TABLE_1 = "table1"; // 测试用常量：第一个表名
  private static final String TABLE_2 = "table2"; // 测试用常量：第二个表名
  @Mock private Key partitionKey1; // Mock对象：第一个分区键
  @Mock private Key partitionKey2; // Mock对象：第二个分区键
  @Mock private Key clusteringKey1; // Mock对象：第一个聚簇键
  @Mock private Key clusteringKey2; // Mock对象：第二个聚簇键
  @Mock private MutationCondition condition1; // Mock对象：第一个变更条件
  @Mock private MutationCondition condition2; // Mock对象：第二个变更条件

  @BeforeEach
  public void setUp() throws Exception { // 测试前置方法：在每个测试执行前初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化并关闭Mock注解处理器，创建所有@Mock标注的对象
  }

  @Test
  public void build_WithMandatoryParameters_ShouldBuildDeleteWithMandatoryParameters() { // 测试方法：验证使用必需参数构建Delete操作
    // Arrange Act
    Delete actual = Delete.newBuilder().table(TABLE_1).partitionKey(partitionKey1).build(); // 构建Delete对象，仅使用表名和分区键这两个必需参数

    // Assert
    assertThat(actual) // 断言：验证构建的Delete对象是否与预期一致
        .isEqualTo(new Delete(null, TABLE_1, partitionKey1, null, null, ImmutableMap.of(), null)); // 验证Delete对象的namespace、table、partitionKey等字段值
  }

  @Test
  public void build_WithClusteringKey_ShouldBuildDeleteWithClusteringKey() { // 测试方法：验证使用聚簇键构建Delete操作
    // Arrange Act
    Delete delete = // 定义Delete变量
        Delete.newBuilder() // 创建Delete构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚簇键
            .build(); // 构建Delete对象

    // Assert
    assertThat(delete) // 断言：验证构建的Delete对象
        .isEqualTo( // 验证是否等于预期的Delete对象
            new Delete(
                NAMESPACE_1, // 命名空间
                TABLE_1, // 表名
                partitionKey1, // 分区键
                clusteringKey1, // 聚簇键
                null, // 一致性级别为null
                ImmutableMap.of(), // 空的属性映射
                null)); // 条件为null
  }

  @Test
  public void build_WithAllParameters_ShouldBuildDeleteWithAllParameters() { // 测试方法：验证使用所有参数构建Delete操作
    // Arrange Act
    Delete delete = // 定义Delete变量
        Delete.newBuilder() // 创建Delete构建器
            .namespace(NAMESPACE_1) // 设置命名空间
            .table(TABLE_1) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey1) // 设置聚簇键
            .consistency(Consistency.EVENTUAL) // 设置一致性级别为最终一致性
            .condition(condition1) // 设置变更条件
            .attribute("a1", "v1") // 添加单个属性a1值为v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性a2、a3
            .readTag("policyName1", "readTag") // 设置ABAC读标签
            .writeTag("policyName2", "writeTag") // 设置ABAC写标签
            .build(); // 构建Delete对象

    // Assert
    assertThat(delete) // 断言：验证构建的Delete对象
        .isEqualTo( // 验证是否等于预期的Delete对象
            new Delete(
                NAMESPACE_1, // 命名空间
                TABLE_1, // 表名
                partitionKey1, // 分区键
                clusteringKey1, // 聚簇键
                Consistency.EVENTUAL, // 一致性级别
                ImmutableMap.of( // 属性映射，包含普通属性和ABAC标签
                    "a1", // 属性名a1
                    "v1", // 属性值v1
                    "a2", // 属性名a2
                    "v2", // 属性值v2
                    "a3", // 属性名a3
                    "v3", // 属性值v3
                    AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // ABAC读标签键
                    "readTag", // ABAC读标签值
                    AbacOperationAttributes.WRITE_TAG_PREFIX + "policyName2", // ABAC写标签键
                    "writeTag"), // ABAC写标签值
                condition1)); // 变更条件
  }

  @Test
  public void build_FromExistingWithoutChange_ShouldCopy() { // 测试方法：验证从现有Delete对象复制构建新对象
    // Arrange
    Delete existingDelete = // 创建现有的Delete对象
        new Delete(
            NAMESPACE_1, // 命名空间
            TABLE_1, // 表名
            partitionKey1, // 分区键
            clusteringKey1, // 聚簇键
            Consistency.LINEARIZABLE, // 一致性级别为线性一致性
            ImmutableMap.of(), // 空属性映射
            condition1); // 变更条件

    // Act
    Delete newDelete = Delete.newBuilder(existingDelete).build(); // 从现有Delete对象构建新的Delete对象

    // Assert
    assertThat(newDelete).isEqualTo(existingDelete); // 断言：验证新构建的Delete对象与原对象完全相同
  }

  @Test
  public void build_FromExistingAndUpdateAllParameters_ShouldBuildDeleteWithUpdatedParameters() { // 测试方法：验证从现有Delete对象更新所有参数构建新对象
    // Arrange
    Delete existingDelete1 = // 创建第一个现有Delete对象
        new Delete(
            NAMESPACE_1, // 命名空间
            TABLE_1, // 表名
            partitionKey1, // 分区键
            clusteringKey1, // 聚簇键
            Consistency.LINEARIZABLE, // 一致性级别
            ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3"), // 属性映射
            condition1); // 变更条件
    Delete existingDelete2 = // 创建第二个现有Delete对象，包含ABAC标签
        new Delete(
            NAMESPACE_1, // 命名空间
            TABLE_1, // 表名
            partitionKey1, // 分区键
            clusteringKey1, // 聚簇键
            Consistency.LINEARIZABLE, // 一致性级别
            ImmutableMap.of( // 属性映射，包含ABAC标签
                AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // ABAC读标签键
                "readTag", // ABAC读标签值
                AbacOperationAttributes.WRITE_TAG_PREFIX + "policyName2", // ABAC写标签键
                "writeTag"), // ABAC写标签值
            condition1); // 变更条件

    // Act
    Delete newDelete1 = // 从existingDelete1构建并更新所有参数
        Delete.newBuilder(existingDelete1) // 使用existingDelete1作为基础
            .partitionKey(partitionKey2) // 更新分区键
            .clusteringKey(clusteringKey2) // 更新聚簇键
            .namespace(NAMESPACE_2) // 更新命名空间
            .table(TABLE_2) // 更新表名
            .consistency(Consistency.EVENTUAL) // 更新一致性级别
            .condition(condition2) // 更新变更条件
            .clearAttributes() // 清空所有属性
            .attribute("a4", "v4") // 添加新属性a4
            .attributes(ImmutableMap.of("a5", "v5", "a6", "v6", "a7", "v7")) // 批量添加属性
            .clearAttribute("a7") // 删除属性a7
            .readTag("policyName1", "readTag") // 设置ABAC读标签
            .writeTag("policyName2", "writeTag") // 设置ABAC写标签
            .build(); // 构建Delete对象
    Delete newDelete2 = // 从existingDelete2构建并清除ABAC标签
        Delete.newBuilder(existingDelete2) // 使用existingDelete2作为基础
            .clearReadTag("policyName1") // 清除指定策略名的读标签
            .clearWriteTag("policyName2") // 清除指定策略名的写标签
            .build(); // 构建Delete对象

    // Assert
    assertThat(newDelete1) // 断言：验证newDelete1
        .isEqualTo( // 验证是否等于预期的Delete对象
            new Delete(
                NAMESPACE_2, // 命名空间
                TABLE_2, // 表名
                partitionKey2, // 分区键
                clusteringKey2, // 聚簇键
                Consistency.EVENTUAL, // 一致性级别
                ImmutableMap.of( // 属性映射
                    "a4", // 属性名a4
                    "v4", // 属性值v4
                    "a5", // 属性名a5
                    "v5", // 属性值v5
                    "a6", // 属性名a6
                    "v6", // 属性值v6
                    AbacOperationAttributes.READ_TAG_PREFIX + "policyName1", // ABAC读标签键
                    "readTag", // ABAC读标签值
                    AbacOperationAttributes.WRITE_TAG_PREFIX + "policyName2", // ABAC写标签键
                    "writeTag"), // ABAC写标签值
                condition2)); // 变更条件
    assertThat(newDelete2) // 断言：验证newDelete2
        .isEqualTo( // 验证是否等于预期的Delete对象
            new Delete(
                NAMESPACE_1, // 命名空间
                TABLE_1, // 表名
                partitionKey1, // 分区键
                clusteringKey1, // 聚簇键
                Consistency.LINEARIZABLE, // 一致性级别
                ImmutableMap.of(), // 空属性映射
                condition1)); // 变更条件
  }

  @Test
  public void build_FromExistingAndClearCondition_ShouldBuildDeleteWithoutCondition() { // 测试方法：验证从现有Delete对象清除条件构建新对象
    // Arrange
    Delete existingDelete = // 创建现有的Delete对象
        new Delete(NAMESPACE_1, TABLE_1, partitionKey1, null, null, ImmutableMap.of(), condition1); // 包含变更条件的Delete对象

    // Act
    Delete newDelete = Delete.newBuilder(existingDelete).clearCondition().build(); // 从现有对象构建并清除变更条件

    // Assert
    assertThat(newDelete) // 断言：验证newDelete
        .isEqualTo( // 验证是否等于预期的Delete对象
            new Delete(NAMESPACE_1, TABLE_1, partitionKey1, null, null, ImmutableMap.of(), null)); // 条件字段应为null
  }

  @Test
  public void build_FromExistingAndClearClusteringKey_ShouldBuildDeleteWithoutClusteringKey() { // 测试方法：验证从现有Delete对象清除聚簇键构建新对象
    // Arrange
    Delete existingDelete = // 创建现有的Delete对象
        new Delete(
            NAMESPACE_1, TABLE_1, partitionKey1, clusteringKey1, null, ImmutableMap.of(), null); // 包含聚簇键的Delete对象

    // Act
    Delete newDelete = Delete.newBuilder(existingDelete).clearClusteringKey().build(); // 从现有对象构建并清除聚簇键

    // Assert
    assertThat(newDelete) // 断言：验证newDelete
        .isEqualTo( // 验证是否等于预期的Delete对象
            new Delete(NAMESPACE_1, TABLE_1, partitionKey1, null, null, ImmutableMap.of(), null)); // 聚簇键字段应为null
  }

  @Test
  public void build_FromExistingAndClearNamespace_ShouldBuildDeleteWithoutNamespace() { // 测试方法：验证从现有Delete对象清除命名空间构建新对象
    // Arrange
    Delete existingDelete = // 创建现有的Delete对象
        new Delete(
            NAMESPACE_1, TABLE_1, partitionKey1, clusteringKey1, null, ImmutableMap.of(), null); // 包含命名空间的Delete对象

    // Act
    Delete newDelete = Delete.newBuilder(existingDelete).clearNamespace().build(); // 从现有对象构建并清除命名空间

    // Assert
    assertThat(newDelete) // 断言：验证newDelete
        .isEqualTo( // 验证是否等于预期的Delete对象
            new Delete(
                null, TABLE_1, partitionKey1, clusteringKey1, null, ImmutableMap.of(), null)); // 命名空间字段应为null
  }
}