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

public class InsertTest { // Insert操作API的单元测试类，用于验证Insert类的各种行为和边界条件
  private static final String ANY_NAMESPACE = "ns"; // 测试用的命名空间常量
  private static final String ANY_TABLE = "tbl"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量3

  private Insert prepareInsert() { // 辅助方法：创建并返回一个配置好的Insert对象，用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    return Insert.newBuilder() // 使用Builder模式构建Insert对象
        .namespace(ANY_NAMESPACE) // 设置命名空间
        .table(ANY_TABLE) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .textValue(ANY_NAME_1, ANY_TEXT_1) // 添加文本列值
        .textValue(ANY_NAME_2, ANY_TEXT_2) // 添加文本列值
        .build(); // 构建Insert对象
  }

  @Test
  public void getPartitionKey_ProperKeyGiven_ShouldReturnWhatsSet() { // 测试方法：验证当提供正确的分区键时，getPartitionKey方法应返回设置的值
    // Arrange
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建期望的分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    Insert insert = // 创建Insert对象
        Insert.newBuilder()
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(expected) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Insert对象

    // Act
    Key actual = insert.getPartitionKey(); // 获取实际的分区键

    // Assert
    Assertions.<Key>assertThat(expected).isEqualTo(actual); // 验证期望值与实际值相等
  }

  @Test
  public void getClusteringKey_ProperKeyGiven_ShouldReturnWhatsSet() { // 测试方法：验证当提供正确的聚类键时，getClusteringKey方法应返回设置的值
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_2); // 创建期望的聚类键
    Insert insert = // 创建Insert对象
        Insert.newBuilder()
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(expected) // 设置聚类键
            .build(); // 构建Insert对象

    // Act
    Optional<Key> actual = insert.getClusteringKey(); // 获取实际的聚类键（返回Optional包装）

    // Assert
    assertThat(actual).isEqualTo(Optional.of(expected)); // 验证期望值与实际值相等
  }

  @Test
  public void getClusteringKey_ClusteringKeyNotGiven_ShouldReturnNull() { // 测试方法：验证当未提供聚类键时，getClusteringKey方法应返回空的Optional
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Insert insert = // 创建Insert对象，但不设置聚类键
        Insert.newBuilder()
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Insert对象

    // Act
    Optional<Key> actual = insert.getClusteringKey(); // 获取实际的聚类键

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证返回的Optional为空
  }

  @Test
  public void getColumns_TryToModifyReturned_ShouldThrowException() { // 测试方法：验证尝试修改getColumns返回的Map时应抛出UnsupportedOperationException异常
    // Arrange
    Insert insert = prepareInsert(); // 准备Insert对象

    // Act Assert
    Map<String, Column<?>> values = insert.getColumns(); // 获取列值的Map
    assertThatThrownBy(() -> values.put(ANY_NAME_3, TextColumn.of(ANY_NAME_3, ANY_TEXT_3))) // 验证尝试修改Map时抛出异常
        .isInstanceOf(UnsupportedOperationException.class); // 验证异常类型为UnsupportedOperationException
  }

  @Test
  public void equals_SameInstanceGiven_ShouldReturnTrue() { // 测试方法：验证当同一个实例与自己比较时，equals方法应返回true
    // Arrange
    Insert insert = prepareInsert(); // 准备Insert对象

    // Act
    @SuppressWarnings("SelfEquals") // 抑制自比较的警告
    boolean ret = insert.equals(insert); // 调用equals方法比较同一个实例

    // Assert
    assertThat(ret).isTrue(); // 验证返回值为true
  }

  @Test
  public void equals_SameInsertGiven_ShouldReturnTrue() { // 测试方法：验证当两个内容相同的Insert对象比较时，equals方法应返回true且hashCode相同
    // Arrange
    Insert insert = prepareInsert(); // 准备第一个Insert对象
    Insert another = prepareInsert(); // 准备第二个Insert对象（内容相同）

    // Act
    boolean ret = insert.equals(another); // 比较两个Insert对象

    // Assert
    assertThat(ret).isTrue(); // 验证equals返回true
    assertThat(insert.hashCode()).isEqualTo(another.hashCode()); // 验证hashCode相同
  }

  @Test
  public void equals_InsertWithDifferentValuesGiven_ShouldReturnFalse() { // 测试方法：验证当两个内容不同的Insert对象比较时，equals方法应返回false且hashCode不同
    // Arrange
    Insert insert = prepareInsert(); // 准备第一个Insert对象
    Insert another = // 准备第二个Insert对象（内容不同）
        Insert.newBuilder()
            .namespace(ANY_NAMESPACE) // 设置命名空间
            .table(ANY_TABLE) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_1, ANY_TEXT_1) // 添加文本列值
            .textValue(ANY_NAME_2, ANY_TEXT_3) // 添加不同的文本列值
            .build(); // 构建Insert对象

    // Act
    boolean ret = insert.equals(another); // 比较两个Insert对象

    // Assert
    assertThat(ret).isFalse(); // 验证equals返回false
    assertThat(insert.hashCode()).isNotEqualTo(another.hashCode()); // 验证hashCode不同
  }

  @Test
  public void getAttribute_ShouldReturnProperValues() { // 测试方法：验证getAttribute和getAttributes方法能正确返回设置的属性值
    // Arrange
    Insert insert = // 创建Insert对象并设置多个属性
        Insert.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(Key.ofText("pk", "pv")) // 设置分区键
            .attribute("a1", "v1") // 添加单个属性
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性
            .build(); // 构建Insert对象

    // Act Assert
    assertThat(insert.getAttribute("a1")).hasValue("v1"); // 验证能获取到属性a1的值
    assertThat(insert.getAttribute("a2")).hasValue("v2"); // 验证能获取到属性a2的值
    assertThat(insert.getAttribute("a3")).hasValue("v3"); // 验证能获取到属性a3的值
    assertThat(insert.getAttributes()) // 验证能获取到所有属性
        .isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 验证属性集合正确
  }
}
