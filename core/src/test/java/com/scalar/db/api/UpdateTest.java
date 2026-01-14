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

public class UpdateTest { // Update操作API的单元测试类，用于验证Update操作的各种行为和边界条件
  private static final String ANY_NAMESPACE = "ns"; // 测试用的命名空间常量
  private static final String ANY_TABLE = "tbl"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量3
  private static final String ANY_TEXT_4 = "text4"; // 测试用的文本值常量4

  private Update prepareUpdate() { // 辅助方法：创建一个标准的Update对象用于测试
    return Update.newBuilder()
        .namespace(ANY_NAMESPACE)
        .table(ANY_TABLE)
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1))
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2))
        .textValue(ANY_NAME_1, ANY_TEXT_1)
        .textValue(ANY_NAME_2, ANY_TEXT_2)
        .build();
  }

  @Test
  public void getPartitionKey_ProperKeyGiven_ShouldReturnWhatsSet() { // 测试方法：验证正确设置分区键后能够正确获取
    // Arrange
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 准备预期的分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 准备聚类键
    Update update =
        Update.newBuilder()
            .namespace(ANY_NAMESPACE)
            .table(ANY_TABLE)
            .partitionKey(expected)
            .clusteringKey(clusteringKey)
            .build(); // 创建Update对象并设置分区键和聚类键

    // Act
    Key actual = update.getPartitionKey(); // 获取实际的分区键

    // Assert
    Assertions.<Key>assertThat(expected).isEqualTo(actual); // 验证获取的分区键与设置的值一致
  }

  @Test
  public void getClusteringKey_ProperKeyGiven_ShouldReturnWhatsSet() { // 测试方法：验证正确设置聚类键后能够正确获取
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 准备分区键
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_2); // 准备预期的聚类键
    Update update =
        Update.newBuilder()
            .namespace(ANY_NAMESPACE)
            .table(ANY_TABLE)
            .partitionKey(partitionKey)
            .clusteringKey(expected)
            .build(); // 创建Update对象并设置分区键和聚类键

    // Act
    Optional<Key> actual = update.getClusteringKey(); // 获取实际的聚类键

    // Assert
    assertThat(actual).isEqualTo(Optional.of(expected)); // 验证获取的聚类键与设置的值一致
  }

  @Test
  public void getClusteringKey_ClusteringKeyNotGiven_ShouldReturnNull() { // 测试方法：验证未设置聚类键时返回空Optional
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 准备分区键
    Update update =
        Update.newBuilder()
            .namespace(ANY_NAMESPACE)
            .table(ANY_TABLE)
            .partitionKey(partitionKey)
            .build(); // 创建Update对象，只设置分区键，不设置聚类键

    // Act
    Optional<Key> actual = update.getClusteringKey(); // 获取实际的聚类键

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证返回的Optional为空
  }

  @Test
  public void getColumns_TryToModifyReturned_ShouldThrowException() { // 测试方法：验证尝试修改返回的列集合时会抛出异常
    // Arrange
    Update update = prepareUpdate(); // 准备Update对象

    // Act Assert
    Map<String, Column<?>> values = update.getColumns(); // 获取列集合
    assertThatThrownBy(() -> values.put(ANY_NAME_3, TextColumn.of(ANY_NAME_3, ANY_TEXT_3))) // 尝试修改列集合
        .isInstanceOf(UnsupportedOperationException.class); // 验证抛出UnsupportedOperationException异常
  }

  @Test
  public void equals_SameInstanceGiven_ShouldReturnTrue() { // 测试方法：验证同一个实例的equals方法返回true
    // Arrange
    Update update = prepareUpdate(); // 准备Update对象

    // Act
    @SuppressWarnings("SelfEquals")
    boolean ret = update.equals(update); // 调用equals方法比较自身

    // Assert
    assertThat(ret).isTrue(); // 验证返回true
  }

  @Test
  public void equals_SamePutGiven_ShouldReturnTrue() { // 测试方法：验证相同内容的Update对象equals返回true且hashCode相同
    // Arrange
    Update update = prepareUpdate(); // 准备第一个Update对象
    Update another = prepareUpdate(); // 准备第二个Update对象，内容相同

    // Act
    boolean ret = update.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isTrue(); // 验证equals返回true
    assertThat(update.hashCode()).isEqualTo(another.hashCode()); // 验证hashCode也相同
  }

  @Test
  public void equals_UpdateWithDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证不同值的Update对象equals返回false且hashCode不同
    // Arrange
    Update update = prepareUpdate(); // 准备第一个Update对象
    Update another =
        Update.newBuilder()
            .namespace(ANY_NAMESPACE)
            .table(ANY_TABLE)
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1))
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2))
            .textValue(ANY_NAME_1, ANY_TEXT_1)
            .textValue(ANY_NAME_2, ANY_TEXT_3) // 设置不同的值
            .build(); // 准备第二个Update对象，值不同

    // Act
    boolean ret = update.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 验证equals返回false
    assertThat(update.hashCode()).isNotEqualTo(another.hashCode()); // 验证hashCode也不同
  }

  @Test
  public void equals_UpdateWithDifferentConditionsGiven_ShouldReturnFalse() { // 测试方法：验证不同条件的Update对象equals返回false且hashCode不同
    // Arrange
    Update update =
        Update.newBuilder()
            .namespace(ANY_NAMESPACE)
            .table(ANY_TABLE)
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1))
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2))
            .condition(
                ConditionBuilder.updateIf(
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3))
                    .build())
            .build(); // 准备第一个Update对象，条件为ANY_TEXT_3
    Update another =
        Update.newBuilder()
            .namespace(ANY_NAMESPACE)
            .table(ANY_TABLE)
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1))
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2))
            .condition(
                ConditionBuilder.updateIf(
                        ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_4))
                    .build())
            .build(); // 准备第二个Update对象，条件为ANY_TEXT_4
    // Act
    boolean ret = update.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 验证equals返回false
    assertThat(update.hashCode()).isNotEqualTo(another.hashCode()); // 验证hashCode也不同
  }

  @Test
  public void getAttribute_ShouldReturnProperValues() { // 测试方法：验证能够正确获取设置的属性值
    // Arrange
    Update update =
        Update.newBuilder()
            .namespace("ns")
            .table("tbl")
            .partitionKey(Key.ofText("pk", "pv"))
            .attribute("a1", "v1") // 单独设置属性a1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量设置属性a2和a3
            .build(); // 创建Update对象并设置多个属性

    // Act Assert
    assertThat(update.getAttribute("a1")).hasValue("v1"); // 验证获取a1属性值正确
    assertThat(update.getAttribute("a2")).hasValue("v2"); // 验证获取a2属性值正确
    assertThat(update.getAttribute("a3")).hasValue("v3"); // 验证获取a3属性值正确
    assertThat(update.getAttributes())
        .isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 验证获取所有属性正确
  }
}