package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class GetTest { // Get操作的单元测试类，用于测试Get操作的各种功能，包括分区键、聚类键、投影、一致性级别、属性等
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量3

  private Get prepareGet() { // 辅助方法，准备一个标准的Get对象，包含分区键和聚类键
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用name1=text1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用name2=text2
    return new Get(partitionKey, clusteringKey); // 返回一个新的Get对象
  }

  private Get prepareAnotherGet() { // 辅助方法，准备一个具有不同聚类键的Get对象，用于测试相等性
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用name1=text1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_3); // 创建聚类键，使用name2=text3（与prepareGet不同）
    return new Get(partitionKey, clusteringKey); // 返回一个新的Get对象
  }

  private Put preparePut() { // 辅助方法，准备一个Put对象，用于测试Get与Put的相等性比较
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用name1=text1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用name2=text2
    return new Put(partitionKey, clusteringKey); // 返回一个新的Put对象
  }

  @Test
  public void getPartitionKey_ProperKeyGivenInConstructor_ShouldReturnWhatsSet() { // 测试getPartitionKey方法，验证构造函数中设置的分区键能正确返回
    // Arrange
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 预期的分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 聚类键
    Get get = new Get(expected, clusteringKey); // 创建Get对象

    // Act
    Key actual = get.getPartitionKey(); // 获取实际的分区键

    // Assert
    Assertions.<Key>assertThat(expected).isEqualTo(actual); // 断言实际分区键等于预期分区键
  }

  @Test
  public void getClusteringKey_ProperKeyGivenInConstructor_ShouldReturnWhatsSet() { // 测试getClusteringKey方法，验证构造函数中设置的聚类键能正确返回
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 分区键
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_2); // 预期的聚类键
    Get get = new Get(partitionKey, expected); // 创建Get对象

    // Act
    Optional<Key> actual = get.getClusteringKey(); // 获取实际的聚类键（Optional包装）

    // Assert
    assertThat(actual).isEqualTo(Optional.of(expected)); // 断言实际聚类键等于预期聚类键
  }

  @Test
  public void getClusteringKey_ClusteringKeyNotGivenInConstructor_ShouldReturnNull() { // 测试getClusteringKey方法，验证未设置聚类键时返回空Optional
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 仅设置分区键
    Get get = new Get(partitionKey); // 创建Get对象（不包含聚类键）

    // Act
    Optional<Key> actual = get.getClusteringKey(); // 获取聚类键

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 断言返回的Optional为空
  }

  @Test
  public void addProjection_ProperValueGiven_ShouldReturnWhatsSet() { // 测试withProjection方法，验证添加单个投影列能正确设置
    // Arrange
    Get get = prepareGet(); // 准备Get对象
    String projection1 = ANY_NAME_1; // 第一个投影列名
    String projection2 = ANY_NAME_2; // 第二个投影列名

    // Act
    get.withProjection(projection1).withProjection(projection2); // 链式调用添加两个投影列

    // Assert
    assertThat(get.getProjections()).isEqualTo(Arrays.asList(projection1, projection2)); // 断言投影列表正确
  }

  @Test
  public void addProjections_ProperValueGiven_ShouldReturnWhatsSet() { // 测试withProjections方法，验证批量添加投影列能正确设置
    // Arrange
    Get get = prepareGet(); // 准备Get对象
    String projection1 = ANY_NAME_1; // 第一个投影列名
    String projection2 = ANY_NAME_2; // 第二个投影列名

    // Act
    get.withProjections(Arrays.asList(projection1, projection2)); // 批量添加投影列

    // Assert
    assertThat(get.getProjections()).isEqualTo(Arrays.asList(projection1, projection2)); // 断言投影列表正确
  }

  @Test
  public void getProjections_TryToModifyReturned_ShouldThrowException() { // 测试getProjections方法，验证返回的投影列表是不可修改的
    // Arrange
    Get get = prepareGet(); // 准备Get对象
    String projection1 = ANY_NAME_1; // 第一个投影列名
    String projection2 = ANY_NAME_2; // 第二个投影列名
    get.withProjections(Arrays.asList(projection1, projection2)); // 设置投影列

    // Act Assert
    List<String> projections = get.getProjections(); // 获取投影列表
    assertThatThrownBy(() -> projections.add(ANY_NAME_3)) // 尝试修改投影列表
        .isInstanceOf(UnsupportedOperationException.class); // 断言抛出UnsupportedOperationException
  }

  @Test
  public void setConsistency_ProperValueGiven_ShouldReturnWhatsSet() { // 测试withConsistency方法，验证一致性级别能正确设置
    // Arrange
    Get get = prepareGet(); // 准备Get对象
    Consistency expected = Consistency.EVENTUAL; // 预期的一致性级别为EVENTUAL

    // Act
    get.withConsistency(expected); // 设置一致性级别

    // Assert
    assertThat(expected).isEqualTo(get.getConsistency()); // 断言一致性级别正确
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试构造函数，验证传入null时抛出NullPointerException
    // Act Assert
    assertThatThrownBy(() -> new Get((Key) null)).isInstanceOf(NullPointerException.class); // 断言抛出NullPointerException
  }

  @Test
  public void constructor_GetGiven_ShouldCopyProperly() { // 测试拷贝构造函数，验证能正确复制Get对象的所有属性
    // Arrange
    Get get =
        prepareGet()
            .withProjection("c1") // 添加投影列
            .withConsistency(Consistency.EVENTUAL) // 设置一致性级别
            .forNamespace("n1") // 设置命名空间
            .forTable("t1"); // 设置表名

    // Act
    Get actual = new Get(get); // 使用拷贝构造函数创建新对象

    // Assert
    assertThat(actual).isEqualTo(get); // 断言复制的对象与原对象相等
  }

  @Test
  public void equals_SameInstanceGiven_ShouldReturnTrue() { // 测试equals方法，验证同一实例的相等性
    // Arrange
    Get get = prepareGet(); // 准备Get对象

    // Act
    @SuppressWarnings("SelfEquals")
    boolean ret = get.equals(get); // 调用equals方法比较自身

    // Assert
    assertThat(ret).isTrue(); // 断言返回true
  }

  @Test
  public void equals_SameGetGiven_ShouldReturnTrue() { // 测试equals方法，验证相同内容的Get对象相等
    // Arrange
    Get get = prepareGet(); // 准备第一个Get对象
    Get another = prepareGet(); // 准备第二个Get对象（内容相同）

    // Act
    boolean ret = get.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isTrue(); // 断言返回true
    assertThat(get.hashCode()).isEqualTo(another.hashCode()); // 断言hashCode也相等
  }

  @Test
  public void equals_GetWithDifferentClusteringKeyGiven_ShouldReturnFalse() { // 测试equals方法，验证不同聚类键的Get对象不相等
    // Arrange
    Get get = prepareGet(); // 准备第一个Get对象
    Get another = prepareAnotherGet(); // 准备第二个Get对象（聚类键不同）

    // Act
    boolean ret = get.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 断言返回false
  }

  @Test
  public void equals_GetWithDifferentNamespaceGiven_ShouldReturnFalse() { // 测试equals方法，验证不同命名空间的Get对象不相等
    // Arrange
    Get get = prepareGet(); // 准备第一个Get对象
    get.forNamespace("ANY_NAMESPACE1"); // 设置命名空间1
    Get another = prepareGet(); // 准备第二个Get对象
    another.forNamespace("ANY_NAMESPACE2"); // 设置命名空间2

    // Act
    boolean ret = get.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 断言返回false
  }

  @Test
  public void equals_GetWithDifferentTableNameGiven_ShouldReturnFalse() { // 测试equals方法，验证不同表名的Get对象不相等
    // Arrange
    Get get = prepareGet(); // 准备第一个Get对象
    get.forTable("ANY_TABLE1"); // 设置表名1
    Get another = prepareGet(); // 准备第二个Get对象
    another.forTable("ANY_TABLE2"); // 设置表名2

    // Act
    boolean ret = get.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 断言返回false
  }

  @Test
  public void equals_GetWithDifferentConsistencyGiven_ShouldReturnFalse() { // 测试equals方法，验证不同一致性级别的Get对象不相等
    // Arrange
    Get get = prepareGet(); // 准备第一个Get对象
    get.withConsistency(Consistency.SEQUENTIAL); // 设置一致性级别为SEQUENTIAL
    Get another = prepareGet(); // 准备第二个Get对象
    another.withConsistency(Consistency.EVENTUAL); // 设置一致性级别为EVENTUAL

    // Act
    boolean ret = get.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 断言返回false
  }

  @Test
  public void equals_GetWithDifferentProjectionsGiven_ShouldReturnFalse() { // 测试equals方法，验证不同投影列的Get对象不相等
    // Arrange
    Get get = prepareGet(); // 准备第一个Get对象
    get.withProjection(ANY_NAME_3); // 添加投影列name3
    Get another = prepareGet(); // 准备第二个Get对象
    another.withProjection(ANY_NAME_2); // 添加投影列name2

    // Act
    boolean ret = get.equals(another); // 比较两个对象

    // Assert
    assertThat(ret).isFalse(); // 断言返回false
  }

  @Test
  public void equals_AnotherOperationGiven_ShouldReturnFalse() { // 测试equals方法，验证Get对象与Put对象不相等
    // Arrange
    Get get = prepareGet(); // 准备Get对象
    Put put = preparePut(); // 准备Put对象

    // Act
    boolean ret = get.equals(put); // 比较Get和Put对象

    // Assert
    assertThat(ret).isFalse(); // 断言返回false
  }

  @Test
  public void getAttribute_ShouldReturnProperValues() { // 测试getAttribute和getAttributes方法，验证属性能正确设置和获取
    // Arrange
    Get get =
        Get.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(Key.ofText("pk", "pv")) // 设置分区键
            .attribute("a1", "v1") // 添加单个属性a1=v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性a2=v2, a3=v3
            .build();
    Get getWithIndex =
        Get.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .indexKey(Key.ofText("pk", "pv")) // 设置索引键
            .attribute("a1", "v1") // 添加单个属性a1=v1
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量添加属性a2=v2, a3=v3
            .build();

    // Act Assert
    assertThat(get.getAttribute("a1")).hasValue("v1"); // 断言属性a1的值为v1
    assertThat(get.getAttribute("a2")).hasValue("v2"); // 断言属性a2的值为v2
    assertThat(get.getAttribute("a3")).hasValue("v3"); // 断言属性a3的值为v3
    assertThat(get.getAttributes()).isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 断言所有属性正确

    assertThat(getWithIndex.getAttribute("a1")).hasValue("v1"); // 断言使用索引键的Get对象属性a1的值为v1
    assertThat(getWithIndex.getAttribute("a2")).hasValue("v2"); // 断言使用索引键的Get对象属性a2的值为v2
    assertThat(getWithIndex.getAttribute("a3")).hasValue("v3"); // 断言使用索引键的Get对象属性a3的值为v3
    assertThat(getWithIndex.getAttributes())
        .isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 断言使用索引键的Get对象所有属性正确
  }
}
