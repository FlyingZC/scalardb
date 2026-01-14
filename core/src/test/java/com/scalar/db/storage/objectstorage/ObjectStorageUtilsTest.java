package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

public class ObjectStorageUtilsTest { // 测试类：用于验证ObjectStorageUtils工具类的对象键生成逻辑是否正确，确保命名空间、表名和分区名能够正确拼接成对象存储的键

  @Test
  public void getObjectKey_GivenAllNames_ShouldReturnExpectedObjectKey() { // 测试方法：验证当提供完整的命名空间、表名和分区名时，getObjectKey方法能否正确拼接并返回预期的完整对象键
    // Arrange
    String namespaceName = "namespace"; // 准备测试数据：定义命名空间名称为"namespace"
    String tableName = "table"; // 准备测试数据：定义表名称为"table"
    String partitionName = "partition"; // 准备测试数据：定义分区名称为"partition"

    // Act
    String actual = ObjectStorageUtils.getObjectKey(namespaceName, tableName, partitionName); // 执行测试：调用ObjectStorageUtils.getObjectKey方法，传入命名空间、表名和分区名，获取实际生成的对象键

    // Assert
    assertThat(actual).isEqualTo("namespace/table/partition"); // 断言验证：验证实际生成的对象键是否等于预期的"namespace/table/partition"，确保键的拼接格式正确
  }

  @Test
  public void getObjectKey_GivenNamespaceAndTableNames_ShouldReturnExpectedObjectKeyPrefix() { // 测试方法：验证当提供命名空间、表名但分区名为空字符串时，getObjectKey方法能否正确返回以斜杠结尾的对象键前缀
    // Arrange
    String namespaceName = "namespace"; // 准备测试数据：定义命名空间名称为"namespace"
    String tableName = "table"; // 准备测试数据：定义表名称为"table"
    String partitionName = ""; // 准备测试数据：定义分区名称为空字符串，用于测试前缀生成

    // Act
    String actual = ObjectStorageUtils.getObjectKey(namespaceName, tableName, partitionName); // 执行测试：调用ObjectStorageUtils.getObjectKey方法，传入命名空间、表名和空分区名，获取实际生成的对象键

    // Assert
    assertThat(actual).isEqualTo("namespace/table/"); // 断言验证：验证实际生成的对象键是否等于预期的"namespace/table/"，确保当分区名为空时返回带斜杠的前缀
  }

  @Test
  public void getObjectKey_GivenNamespaceAndTableNames_ShouldReturnExpectedObjectKey() { // 测试方法：验证当仅提供命名空间和表名（不提供分区名）时，getObjectKey重载方法能否正确返回预期的对象键
    // Arrange
    String namespaceName = "namespace"; // 准备测试数据：定义命名空间名称为"namespace"
    String tableName = "table"; // 准备测试数据：定义表名称为"table"

    // Act
    String actual = ObjectStorageUtils.getObjectKey(namespaceName, tableName); // 执行测试：调用ObjectStorageUtils.getObjectKey方法的重载版本，仅传入命名空间和表名，获取实际生成的对象键

    // Assert
    assertThat(actual).isEqualTo("namespace/table"); // 断言验证：验证实际生成的对象键是否等于预期的"namespace/table"，确保不带分区名的键格式正确
  }
}
