package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class UpsertTest { // Upsert操作API的单元测试类，用于验证Upsert操作的各种行为和边界条件
  private static final String ANY_NAMESPACE = "ns"; // 测试用的命名空间常量
  private static final String ANY_TABLE = "tbl"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个列名常量
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个列名常量
  private static final String ANY_NAME_3 = "name3"; // 测试用的第三个列名常量
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个文本值常量
  private static final String ANY_TEXT_3 = "text3"; // 测试用的第三个文本值常量

  private Upsert prepareUpsert() { // 辅助方法：创建一个标准的Upsert对象用于测试，包含完整的分区键、聚类键和文本值
    return Upsert.newBuilder() // 使用构建器模式创建Upsert对象
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键，使用文本类型
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键，用于数据排序和范围查询
        .textValue(ANY_NAME_1, ANY_TEXT_1) // 添加第一个文本列值
        .textValue(ANY_NAME_2, ANY_TEXT_2) // 添加第二个文本列值
        .build(); // 构建Upsert对象
  }

  @Test
  public void getPartitionKey_ProperKeyGiven_ShouldReturnWhatsSet() { // 测试方法：验证当提供正确的分区键时，getPartitionKey方法能返回设置的值
    // Arrange // 准备测试数据阶段
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建期望的分区键对象
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象
    Upsert upsert = // 创建Upsert对象
        Upsert.newBuilder() // 使用构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(expected) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建对象

    // Act // 执行被测试的操作
    Key actual = upsert.getPartitionKey(); // 获取实际的分区键

    // Assert // 验证结果阶段
    Assertions.<Key>assertThat(expected).isEqualTo(actual); // 断言期望的分区键与实际获取的分区键相等
  }

  @Test
  public void getClusteringKey_ProperKeyGiven_ShouldReturnWhatsSet() { // 测试方法：验证当提供正确的聚类键时，getClusteringKey方法能返回设置的值
    // Arrange // 准备测试数据阶段
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_2); // 创建期望的聚类键对象
    Upsert upsert = // 创建Upsert对象
        Upsert.newBuilder() // 使用构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(expected) // 设置聚类键
            .build(); // 构建对象

    // Act // 执行被测试的操作
    Optional<Key> actual = upsert.getClusteringKey(); // 获取实际聚类键，返回Optional包装

    // Assert // 验证结果阶段
    assertThat(actual).isEqualTo(Optional.of(expected)); // 断言实际获取的Optional包含期望的聚类键
  }

  @Test
  public void getClusteringKey_ClusteringKeyNotGiven_ShouldReturnNull() { // 测试方法：验证当未设置聚类键时，getClusteringKey方法返回空的Optional
    // Arrange // 准备测试数据阶段
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象
    Upsert upsert = // 创建Upsert对象，不设置聚类键
        Upsert.newBuilder() // 使用构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(partitionKey) // 仅设置分区键
            .build(); // 构建对象

    // Act // 执行被测试的操作
    Optional<Key> actual = upsert.getClusteringKey(); // 获取聚类键

    // Assert // 验证结果阶段
    assertThat(actual.isPresent()).isFalse(); // 断言返回的Optional为空，表示未设置聚类键
  }

  @Test
  public void getColumns_TryToModifyReturned_ShouldThrowException() { // 测试方法：验证尝试修改getColumns返回的Map时会抛出UnsupportedOperationException异常
    // Arrange // 准备测试数据阶段
    Upsert upsert = prepareUpsert(); // 准备一个标准的Upsert对象

    // Act Assert // 执行操作并验证异常
    Map<String, Column<?>> values = upsert.getColumns(); // 获取列的Map集合
    assertThatThrownBy(() -> values.put(ANY_NAME_3, TextColumn.of(ANY_NAME_3, ANY_TEXT_3))) // 尝试向Map中添加新列
        .isInstanceOf(UnsupportedOperationException.class); // 验证抛出不支持操作异常，证明返回的是不可变集合
  }

  @Test
  public void equals_SameInstanceGiven_ShouldReturnTrue() { // 测试方法：验证equals方法在比较同一实例时返回true
    // Arrange // 准备测试数据阶段
    Upsert upsert = prepareUpsert(); // 准备一个Upsert对象

    // Act // 执行被测试的操作
    @SuppressWarnings("SelfEquals") // 抑制自比较的警告
    boolean ret = upsert.equals(upsert); // 将对象与自身比较

    // Assert // 验证结果阶段
    assertThat(ret).isTrue(); // 断言返回true，符合对象自反性
  }

  @Test
  public void equals_SameUpsertGiven_ShouldReturnTrue() { // 测试方法：验证equals方法在比较两个相同内容的Upsert对象时返回true
    // Arrange // 准备测试数据阶段
    Upsert upsert = prepareUpsert(); // 准备第一个Upsert对象
    Upsert another = prepareUpsert(); // 准备第二个内容相同的Upsert对象

    // Act // 执行被测试的操作
    boolean ret = upsert.equals(another); // 比较两个对象

    // Assert // 验证结果阶段
    assertThat(ret).isTrue(); // 断言返回true，内容相等
    assertThat(upsert.hashCode()).isEqualTo(another.hashCode()); // 断言hashCode也相等，符合equals-hashCode契约
  }

  @Test
  public void equals_UpsertWithDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证equals方法在比较不同内容的Upsert对象时返回false
    // Arrange // 准备测试数据阶段
    Upsert upsert = prepareUpsert(); // 准备第一个Upsert对象
    Upsert another = // 准备第二个值不同的Upsert对象
        Upsert.newBuilder() // 使用构建器
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_1, ANY_TEXT_1) // 添加第一个文本值
            .textValue(ANY_NAME_2, ANY_TEXT_3) // 添加第二个文本值，与upsert中的值不同
            .build(); // 构建对象

    // Act // 执行被测试的操作
    boolean ret = upsert.equals(another); // 比较两个对象

    // Assert // 验证结果阶段
    assertThat(ret).isFalse(); // 断言返回false，内容不相等
    assertThat(upsert.hashCode()).isNotEqualTo(another.hashCode()); // 断言hashCode也不相等
  }

  @Test
  public void getAttribute_ShouldReturnProperValues() { // 测试方法：验证getAttribute和getAttributes方法能正确返回设置的属性值
    // Arrange // 准备测试数据阶段
    Upsert upsert = // 创建带有属性的Upsert对象
        Upsert.newBuilder() // 使用构建器
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(Key.ofText("pk", "pv")) // 设置分区键
            .attribute("a1", "v1") // 添加单个属性a1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加多个属性a2和a3
            .build(); // 构建对象

    // Act Assert // 执行操作并验证结果
    assertThat(upsert.getAttribute("a1")).hasValue("v1"); // 验证获取属性a1的值为v1
    assertThat(upsert.getAttribute("a2")).hasValue("v2"); // 验证获取属性a2的值为v2
    assertThat(upsert.getAttribute("a3")).hasValue("v3"); // 验证获取属性a3的值为v3
    assertThat(upsert.getAttributes()) // 验证获取所有属性
        .isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 断言返回的属性Map包含所有设置的属性
  }
}