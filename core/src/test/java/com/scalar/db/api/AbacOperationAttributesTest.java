package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.io.Key;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

public class AbacOperationAttributesTest { // ABAC操作属性测试类，用于验证基于属性的访问控制（ABAC）中操作属性的读写标签设置、获取和清除功能

  @Test
  public void setReadTag_MapGiven_ShouldSetReadTag() { // 测试方法：验证使用普通Map设置读标签时能正确设置
    // Arrange
    Map<String, String> attributes = new HashMap<>(); // 创建一个空的HashMap用于存储操作属性
    String policyName = "policyName"; // 定义策略名称，用于标识ABAC策略
    String readTag = "readTag"; // 定义读标签值，用于标识操作的读权限标签

    // Act
    AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 调用静态方法将读标签设置到属性Map中，键为READ_TAG_PREFIX + policyName

    // Assert
    assertThat(attributes) // 断言属性Map中包含预期的读标签条目
        .containsEntry(AbacOperationAttributes.READ_TAG_PREFIX + policyName, readTag); // 验证Map中存在键为READ_TAG_PREFIX + policyName，值为readTag的条目
  }

  @Test
  public void setReadTag_ImmutableMapBuilderGiven_ShouldSetReadTag() { // 测试方法：验证使用ImmutableMap.Builder设置读标签时能正确设置
    // Arrange
    ImmutableMap.Builder<String, String> attributesBuilder = ImmutableMap.builder(); // 创建一个不可变Map的构建器，用于构建不可变的属性Map
    String policyName = "policyName"; // 定义策略名称
    String readTag = "readTag"; // 定义读标签值

    // Act
    AbacOperationAttributes.setReadTag(attributesBuilder, policyName, readTag); // 调用静态方法将读标签设置到ImmutableMap构建器中

    // Assert
    assertThat(attributesBuilder.build()) // 构建不可变Map并断言其内容
        .containsEntry(AbacOperationAttributes.READ_TAG_PREFIX + policyName, readTag); // 验证构建的Map中包含预期的读标签条目
  }

  @Test
  public void clearReadTag_ShouldClearReadTag() { // 测试方法：验证清除指定策略的读标签时能正确清除
    // Arrange
    Map<String, String> attributes = new HashMap<>(); // 创建属性Map
    String policyName = "policyName"; // 定义策略名称
    String readTag = "readTag"; // 定义读标签值
    AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 先设置读标签到属性Map中

    // Act
    AbacOperationAttributes.clearReadTag(attributes, policyName); // 调用静态方法清除指定策略的读标签

    // Assert
    assertThat(attributes).doesNotContainKey(AbacOperationAttributes.READ_TAG_PREFIX + policyName); // 断言属性Map中不再包含该策略的读标签键
  }

  @Test
  public void clearReadTags_ShouldClearReadTags() { // 测试方法：验证清除所有读标签时能正确清除多个策略的读标签
    // Arrange
    Map<String, String> attributes = new HashMap<>(); // 创建属性Map
    String policyName1 = "policyName1"; // 定义第一个策略名称
    String policyName2 = "policyName2"; // 定义第二个策略名称
    String readTag1 = "readTag1"; // 定义第一个读标签值
    String readTag2 = "readTag2"; // 定义第二个读标签值
    AbacOperationAttributes.setReadTag(attributes, policyName1, readTag1); // 设置第一个策略的读标签
    AbacOperationAttributes.setReadTag(attributes, policyName2, readTag2); // 设置第二个策略的读标签

    // Act
    AbacOperationAttributes.clearReadTags(attributes); // 调用静态方法清除所有读标签

    // Assert
    assertThat(attributes).doesNotContainKey(AbacOperationAttributes.READ_TAG_PREFIX + policyName1); // 断言属性Map中不再包含第一个策略的读标签键
    assertThat(attributes).doesNotContainKey(AbacOperationAttributes.READ_TAG_PREFIX + policyName2); // 断言属性Map中不再包含第二个策略的读标签键
  }

  @Test
  public void setWriteTag_MapGiven_ShouldSetWriteTag() { // 测试方法：验证使用普通Map设置写标签时能正确设置
    // Arrange
    Map<String, String> attributes = new HashMap<>(); // 创建一个空的HashMap用于存储操作属性
    String policyName = "policyName"; // 定义策略名称
    String writeTag = "writeTag"; // 定义写标签值，用于标识操作的写权限标签

    // Act
    AbacOperationAttributes.setWriteTag(attributes, policyName, writeTag); // 调用静态方法将写标签设置到属性Map中，键为WRITE_TAG_PREFIX + policyName

    // Assert
    assertThat(attributes) // 断言属性Map中包含预期的写标签条目
        .containsEntry(AbacOperationAttributes.WRITE_TAG_PREFIX + policyName, writeTag); // 验证Map中存在键为WRITE_TAG_PREFIX + policyName，值为writeTag的条目
  }

  @Test
  public void setWriteTag_ImmutableMapBuilderGiven_ShouldSetWriteTag() { // 测试方法：验证使用ImmutableMap.Builder设置写标签时能正确设置
    // Arrange
    ImmutableMap.Builder<String, String> attributesBuilder = ImmutableMap.builder(); // 创建一个不可变Map的构建器
    String policyName = "policyName"; // 定义策略名称
    String writeTag = "writeTag"; // 定义写标签值

    // Act
    AbacOperationAttributes.setWriteTag(attributesBuilder, policyName, writeTag); // 调用静态方法将写标签设置到ImmutableMap构建器中

    // Assert
    assertThat(attributesBuilder.build()) // 构建不可变Map并断言其内容
        .containsEntry(AbacOperationAttributes.WRITE_TAG_PREFIX + policyName, writeTag); // 验证构建的Map中包含预期的写标签条目
  }

  @Test
  public void clearWriteTag_ShouldClearWriteTag() { // 测试方法：验证清除指定策略的写标签时能正确清除
    // Arrange
    Map<String, String> attributes = new HashMap<>(); // 创建属性Map
    String policyName = "policyName"; // 定义策略名称
    String writeTag = "writeTag"; // 定义写标签值
    AbacOperationAttributes.setWriteTag(attributes, policyName, writeTag); // 先设置写标签到属性Map中

    // Act
    AbacOperationAttributes.clearWriteTag(attributes, policyName); // 调用静态方法清除指定策略的写标签

    // Assert
    assertThat(attributes).doesNotContainKey(AbacOperationAttributes.WRITE_TAG_PREFIX + policyName); // 断言属性Map中不再包含该策略的写标签键
  }

  @Test
  public void clearWriteTags_ShouldClearWriteTags() { // 测试方法：验证清除所有写标签时能正确清除多个策略的写标签
    // Arrange
    Map<String, String> attributes = new HashMap<>(); // 创建属性Map
    String policyName1 = "policyName1"; // 定义第一个策略名称
    String policyName2 = "policyName2"; // 定义第二个策略名称
    String writeTag1 = "writeTag1"; // 定义第一个写标签值
    String writeTag2 = "writeTag2"; // 定义第二个写标签值
    AbacOperationAttributes.setWriteTag(attributes, policyName1, writeTag1); // 设置第一个策略的写标签
    AbacOperationAttributes.setWriteTag(attributes, policyName2, writeTag2); // 设置第二个策略的写标签

    // Act
    AbacOperationAttributes.clearWriteTags(attributes); // 调用静态方法清除所有写标签

    // Assert
    assertThat(attributes) // 断言属性Map中不再包含第一个策略的写标签键
        .doesNotContainKey(AbacOperationAttributes.WRITE_TAG_PREFIX + policyName1);
    assertThat(attributes) // 断言属性Map中不再包含第二个策略的写标签键
        .doesNotContainKey(AbacOperationAttributes.WRITE_TAG_PREFIX + policyName2);
  }

  @Test
  public void getReadTag_ShouldReturnReadTag() { // 测试方法：验证从操作对象中获取读标签时能正确返回
    // Arrange
    String policyName = "policyName"; // 定义策略名称
    String readTag = "readTag"; // 定义读标签值
    Operation operation = // 构建一个Get操作对象，用于测试从操作中获取读标签
        Get.newBuilder() // 使用Get构建器创建Get操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 0)) // 设置分区键为整型键"pk"值为0
            .readTag(policyName, readTag) // 为该操作添加读标签，关联策略名称和标签值
            .build(); // 构建操作对象

    // Act
    Optional<String> actual = AbacOperationAttributes.getReadTag(operation, policyName); // 调用静态方法从操作对象中获取指定策略的读标签

    // Assert
    assertThat(actual).hasValue(readTag); // 断言返回的Optional包含预期的读标签值
  }

  @Test
  public void getWriteTag_ShouldReturnWriteTag() { // 测试方法：验证从操作对象中获取写标签时能正确返回
    // Arrange
    String policyName = "policyName"; // 定义策略名称
    String writeTag = "writeTag"; // 定义写标签值
    Operation operation = // 构建一个Update操作对象，用于测试从操作中获取写标签
        Update.newBuilder() // 使用Update构建器创建Update操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 0)) // 设置分区键为整型键"pk"值为0
            .writeTag(policyName, writeTag) // 为该操作添加写标签，关联策略名称和标签值
            .build(); // 构建操作对象

    // Act
    Optional<String> actual = AbacOperationAttributes.getWriteTag(operation, policyName); // 调用静态方法从操作对象中获取指定策略的写标签

    // Assert
    assertThat(actual).hasValue(writeTag); // 断言返回的Optional包含预期的写标签值
  }
}