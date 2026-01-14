package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Key;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class DeleteTest { // Delete操作API的单元测试类，用于验证Delete类的各种功能，包括构造函数、键值获取、一致性设置、条件设置、复制构造、相等性比较和属性管理等核心行为
  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个列名常量，用于创建分区键或聚类键
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个列名常量，用于创建聚类键
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个文本值常量，对应ANY_NAME_1的值
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个文本值常量，对应ANY_NAME_2的值

  private Delete prepareDelete() { // 辅助方法，用于创建一个包含分区键和聚类键的标准Delete对象，供多个测试方法复用
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，使用预定义的列名和值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，使用预定义的列名和值
    return new Delete(partitionKey, clusteringKey); // 返回新创建的Delete对象，包含完整的键信息
  }

  @Test
  public void getPartitionKey_ProperKeyGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证当构造函数中传入正确的分区键时，getPartitionKey()方法能正确返回设置的分区键
    // Arrange
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 准备期望的分区键对象，作为测试的预期结果
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，辅助构造Delete对象
    Delete del = new Delete(expected, clusteringKey); // 创建Delete对象，传入期望的分区键和聚类键

    // Act
    Key actual = del.getPartitionKey(); // 调用getPartitionKey()方法获取实际的分区键

    // Assert
    Assertions.<Key>assertThat(expected).isEqualTo(actual); // 断言实际返回的分区键与期望的分区键相等
  }

  @Test
  public void getClusteringKey_ProperKeyGivenInConstructor_ShouldReturnWhatsSet() { // 测试方法：验证当构造函数中传入正确的聚类键时，getClusteringKey()方法能正确返回设置的聚类键（包装在Optional中）
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，辅助构造Delete对象
    Key expected = Key.ofText(ANY_NAME_1, ANY_TEXT_2); // 准备期望的聚类键对象，作为测试的预期结果
    Delete del = new Delete(partitionKey, expected); // 创建Delete对象，传入分区键和期望的聚类键

    // Act
    Optional<Key> actual = del.getClusteringKey(); // 调用getClusteringKey()方法获取实际的聚类键（返回Optional包装）

    // Assert
    assertThat(actual).isEqualTo(Optional.of(expected)); // 断言实际返回的Optional包装的聚类键与期望的Optional包装的聚类键相等
  }

  @Test
  public void getClusteringKey_ClusteringKeyNotGivenInConstructor_ShouldReturnNull() { // 测试方法：验证当构造函数中没有传入聚类键时，getClusteringKey()方法应返回空的Optional
    // Arrange
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，使用单参数构造函数
    Delete del = new Delete(partitionKey); // 创建Delete对象，只传入分区键，不传入聚类键

    // Act
    Optional<Key> actual = del.getClusteringKey(); // 调用getClusteringKey()方法获取实际的聚类键

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 断言返回的Optional为空（isPresent返回false），表示没有聚类键
  }

  @Test
  public void setConsistency_ProperValueGiven_ShouldReturnWhatsSet() { // 测试方法：验证使用withConsistency()方法设置一致性级别后，getConsistency()方法能正确返回设置的一致性级别
    // Arrange
    Delete del = prepareDelete(); // 准备一个Delete对象
    Consistency expected = Consistency.EVENTUAL; // 设置期望的一致性级别为EVENTUAL（最终一致性）

    // Act
    del.withConsistency(expected); // 调用withConsistency()方法设置一致性级别

    // Assert
    assertThat(expected).isEqualTo(del.getConsistency()); // 断言实际返回的一致性级别与期望的一致性级别相等
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证当构造函数传入null作为分区键时，应抛出NullPointerException异常
    // Act Assert
    assertThatThrownBy(() -> new Delete((Key) null)).isInstanceOf(NullPointerException.class); // 断言传入null构造Delete对象时会抛出NullPointerException
  }

  @Test
  public void constructor_DeleteGiven_ShouldCopyProperly() { // 测试方法：验证使用复制构造函数（传入另一个Delete对象）能正确复制所有属性
    // Arrange
    Delete del =
        prepareDelete() // 准备基础Delete对象
            .withCondition(ConditionBuilder.deleteIfExists()) // 添加条件：仅当记录存在时删除
            .withConsistency(Consistency.EVENTUAL) // 设置一致性级别为EVENTUAL
            .forNamespace("n1") // 设置命名空间为"n1"
            .forTable("t1"); // 设置表名为"t1"

    // Act
    Delete actual = new Delete(del); // 使用复制构造函数创建新的Delete对象

    // Assert
    assertThat(actual).isEqualTo(del); // 断言新创建的对象与原对象相等（所有属性都被正确复制）
  }

  @Test
  public void equals_SameInstanceGiven_ShouldReturnTrue() { // 测试方法：验证Delete对象的equals()方法在比较同一个实例时应返回true
    // Arrange
    Delete put = prepareDelete(); // 准备一个Delete对象

    // Act
    @SuppressWarnings("SelfEquals") // 抑制自比较的警告，这是有意为之的测试
    boolean ret = put.equals(put); // 调用equals()方法比较对象与自身

    // Assert
    assertThat(ret).isTrue(); // 断言返回值为true
  }

  @Test
  public void equals_SameDeleteGiven_ShouldReturnTrue() { // 测试方法：验证Delete对象的equals()方法在比较两个相同内容的Delete对象时应返回true，且hashCode也应相等
    // Arrange
    Delete delete = prepareDelete(); // 准备第一个Delete对象
    Delete another = prepareDelete(); // 准备第二个Delete对象，内容与第一个相同

    // Act
    boolean ret = delete.equals(another); // 调用equals()方法比较两个对象

    // Assert
    assertThat(ret).isTrue(); // 断言equals()返回true
    assertThat(delete.hashCode()).isEqualTo(another.hashCode()); // 断言两个对象的hashCode相等，满足equals契约
  }

  @Test
  public void equals_SameDeleteWithDeleteIfExistsGiven_ShouldReturnTrue() { // 测试方法：验证两个包含相同deleteIfExists条件的Delete对象应相等，且hashCode也应相等
    // Arrange
    Delete delete = prepareDelete().withCondition(ConditionBuilder.deleteIfExists()); // 准备第一个Delete对象，添加deleteIfExists条件
    Delete another = prepareDelete().withCondition(ConditionBuilder.deleteIfExists()); // 准备第二个Delete对象，添加相同的deleteIfExists条件

    // Act
    boolean ret = delete.equals(another); // 调用equals()方法比较两个对象

    // Assert
    assertThat(ret).isTrue(); // 断言equals()返回true
    assertThat(delete.hashCode()).isEqualTo(another.hashCode()); // 断言两个对象的hashCode相等
  }

  @Test
  public void getAttribute_ShouldReturnProperValues() { // 测试方法：验证通过Builder模式创建Delete对象时，能正确设置和获取属性（attribute和attributes方法）
    // Arrange
    Delete delete =
        Delete.newBuilder() // 开始构建Delete对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofText("pk", "pv")) // 设置分区键
            .attribute("a1", "v1") // 设置单个属性"a1"的值为"v1"
            .attributes(ImmutableMap.of("a2", "v2", "a3", "v3")) // 批量设置多个属性
            .build(); // 构建Delete对象

    // Act Assert
    assertThat(delete.getAttribute("a1")).hasValue("v1"); // 断言获取属性"a1"的值为"v1"
    assertThat(delete.getAttribute("a2")).hasValue("v2"); // 断言获取属性"a2"的值为"v2"
    assertThat(delete.getAttribute("a3")).hasValue("v3"); // 断言获取属性"a3"的值为"v3"
    assertThat(delete.getAttributes()) // 断言获取所有属性
        .isEqualTo(ImmutableMap.of("a1", "v1", "a2", "v2", "a3", "v3")); // 验证所有属性的映射是否正确
  }
}
