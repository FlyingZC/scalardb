package com.scalar.db.transaction.consensuscommit;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.api.Get;
import com.scalar.db.io.Key;
import org.junit.jupiter.api.Test;

public class SnapshotKeyTest { // 测试类，用于验证Snapshot.Key类的equals和compareTo方法的正确性，确保快照键的比较逻辑符合预期
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量，用于构建测试数据
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名称常量，用于构建测试数据
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量，用于构建分区键
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量，用于构建聚簇键
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量，用于构建分区键的值
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量，用于构建聚簇键的值
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量，用于构建不同的分区键值
  private static final String ANY_TEXT_4 = "text4"; // 测试用的文本值常量，用于构建不同的聚簇键值

  private Get prepareGet() { // 辅助方法，准备一个包含分区键和聚簇键的Get操作对象，用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用预定义的列名和值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚簇键，使用预定义的列名和值
    return Get.newBuilder() // 开始构建Get操作对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .build(); // 完成Get对象的构建并返回
  }

  private Get prepareGetWithoutClusteringKey() { // 辅助方法，准备一个只包含分区键的Get操作对象，用于测试无聚簇键的场景
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用预定义的列名和值
    return Get.newBuilder() // 开始构建Get操作对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 完成Get对象的构建并返回，不包含聚簇键
  }

  private Get prepareAnotherGet() { // 辅助方法，准备一个与prepareGet不同的Get操作对象，用于测试不等值的场景
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_3); // 创建不同的分区键，使用不同的值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_4); // 创建不同的聚簇键，使用不同的值
    return Get.newBuilder() // 开始构建Get操作对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚簇键
        .build(); // 完成Get对象的构建并返回
  }

  @Test
  public void equals_SameOperationGivenInConstructor_ShouldReturnTrue() { // 测试方法，验证当传入相同的Get操作时，Snapshot.Key的equals方法应返回true
    // Arrange
    Get get = prepareGet(); // 准备测试用的Get操作对象
    Snapshot.Key key = new Snapshot.Key(get); // 创建Snapshot.Key对象

    // Act
    boolean res = key.equals(new Snapshot.Key(get)); // 调用equals方法，比较同一个Get操作创建的两个Key对象

    // Assert
    assertThat(res).isTrue(); // 断言结果为true，验证equals方法正确识别相同的操作
  }

  @Test
  public void equals_EquivalentOperationGivenInConstructor_ShouldReturnTrue() { // 测试方法，验证当传入等价的Get操作时，Snapshot.Key的equals方法应返回true
    // Arrange
    Get one = prepareGet(); // 准备第一个Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareGet(); // 准备第二个等价的Get操作对象

    // Act
    boolean res = key.equals(new Snapshot.Key(another)); // 调用equals方法，比较两个等价操作创建的Key对象

    // Assert
    assertThat(res).isTrue(); // 断言结果为true，验证equals方法正确识别等价的操作
  }

  @Test
  public void equals_NonEquivalentOperationGivenInConstructor_ShouldReturnFalse() { // 测试方法，验证当传入不等价的Get操作时，Snapshot.Key的equals方法应返回false
    // Arrange
    Get one = prepareGet(); // 准备第一个Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareAnotherGet(); // 准备第二个不等价的Get操作对象

    // Act
    boolean res = key.equals(new Snapshot.Key(another)); // 调用equals方法，比较两个不等价操作创建的Key对象

    // Assert
    assertThat(res).isFalse(); // 断言结果为false，验证equals方法正确识别不等价的操作
  }

  @Test
  public void equals_EquivalentOperationWithoutClusteringKeyGivenInConstructor_ShouldReturnTrue() { // 测试方法，验证当传入无聚簇键的等价Get操作时，Snapshot.Key的equals方法应返回true
    // Arrange
    Get one = prepareGetWithoutClusteringKey(); // 准备第一个无聚簇键的Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareGetWithoutClusteringKey(); // 准备第二个无聚簇键的等价Get操作对象

    // Act
    boolean res = key.equals(new Snapshot.Key(another)); // 调用equals方法，比较两个无聚簇键的等价操作创建的Key对象

    // Assert
    assertThat(res).isTrue(); // 断言结果为true，验证equals方法正确识别无聚簇键的等价操作
  }

  @Test
  public void
      equals_NonEquivalentOperationWithoutClusteringKeyGivenInConstructor_ShouldReturnFalse() { // 测试方法，验证当传入无聚簇键的不等价Get操作时，Snapshot.Key的equals方法应返回false
    // Arrange
    Get one = prepareGetWithoutClusteringKey(); // 准备第一个无聚簇键的Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareAnotherGet(); // 准备第二个不等价的Get操作对象（包含聚簇键）

    // Act
    boolean res = key.equals(new Snapshot.Key(another)); // 调用equals方法，比较无聚簇键操作和有聚簇键操作创建的Key对象

    // Assert
    assertThat(res).isFalse(); // 断言结果为false，验证equals方法正确识别无聚簇键操作和有聚簇键操作的不等价性
  }

  @Test
  public void compareTo_SameOperationGivenInConstructor_ShouldReturnZero() { // 测试方法，验证当传入相同的Get操作时，Snapshot.Key的compareTo方法应返回0
    // Arrange
    Get get = prepareGet(); // 准备测试用的Get操作对象
    Snapshot.Key key = new Snapshot.Key(get); // 创建Snapshot.Key对象

    // Act
    int res = key.compareTo(new Snapshot.Key(get)); // 调用compareTo方法，比较同一个Get操作创建的两个Key对象

    // Assert
    assertThat(res).isEqualTo(0); // 断言结果为0，验证compareTo方法正确识别相同的操作
  }

  @Test
  public void compareTo_EquivalentOperationGivenInConstructor_ShouldReturnZero() { // 测试方法，验证当传入等价的Get操作时，Snapshot.Key的compareTo方法应返回0
    // Arrange
    Get one = prepareGet(); // 准备第一个Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareGet(); // 准备第二个等价的Get操作对象

    // Act
    int res = key.compareTo(new Snapshot.Key(another)); // 调用compareTo方法，比较两个等价操作创建的Key对象

    // Assert
    assertThat(res).isEqualTo(0); // 断言结果为0，验证compareTo方法正确识别等价的操作
  }

  @Test
  public void compareTo_BiggerOperationGivenInConstructor_ShouldReturnNegative() { // 测试方法，验证当传入更大的Get操作时，Snapshot.Key的compareTo方法应返回负数
    // Arrange
    Get one = prepareGet(); // 准备第一个Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareAnotherGet(); // 准备第二个更大的Get操作对象

    // Act
    int res = key.compareTo(new Snapshot.Key(another)); // 调用compareTo方法，比较两个操作创建的Key对象

    // Assert
    assertThat(res).isLessThan(0); // 断言结果小于0，验证compareTo方法正确识别当前操作小于比较对象
  }

  @Test
  public void compareTo_LesserOperationGivenInConstructor_ShouldReturnPositive() { // 测试方法，验证当传入更小的Get操作时，Snapshot.Key的compareTo方法应返回正数
    // Arrange
    Get one = prepareAnotherGet(); // 准备第一个更大的Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareGet(); // 准备第二个更小的Get操作对象

    // Act
    int res = key.compareTo(new Snapshot.Key(another)); // 调用compareTo方法，比较两个操作创建的Key对象

    // Assert
    assertThat(res).isGreaterThan(0); // 断言结果大于0，验证compareTo方法正确识别当前操作大于比较对象
  }

  @Test
  public void
      compareTo_SameOperationExceptWithClusteringKeyGivenInConstructor_ShouldReturnNegative() { // 测试方法，验证当比较无聚簇键操作和有聚簇键操作时，compareTo方法应返回负数
    // Arrange
    Get one = prepareGetWithoutClusteringKey(); // 准备无聚簇键的Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareGet(); // 准备有聚簇键的Get操作对象

    // Act
    int res = key.compareTo(new Snapshot.Key(another)); // 调用compareTo方法，比较无聚簇键操作和有聚簇键操作

    // Assert
    assertThat(res).isLessThan(0); // 断言结果小于0，验证compareTo方法正确识别无聚簇键操作小于有聚簇键操作
  }

  @Test
  public void
      compareTo_SameOperationExceptWithoutClusteringKeyGivenInConstructor_ShouldReturnPositive() { // 测试方法，验证当比较有聚簇键操作和无聚簇键操作时，compareTo方法应返回正数
    // Arrange
    Get one = prepareGet(); // 准备有聚簇键的Get操作对象
    Snapshot.Key key = new Snapshot.Key(one); // 创建Snapshot.Key对象
    Get another = prepareGetWithoutClusteringKey(); // 准备无聚簇键的Get操作对象

    // Act
    int res = key.compareTo(new Snapshot.Key(another)); // 调用compareTo方法，比较有聚簇键操作和无聚簇键操作

    // Assert
    assertThat(res).isGreaterThan(0); // 断言结果大于0，验证compareTo方法正确识别有聚簇键操作大于无聚簇键操作
  }
}