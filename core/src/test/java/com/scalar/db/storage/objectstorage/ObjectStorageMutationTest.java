package com.scalar.db.storage.objectstorage; // 指定测试类所属的包路径，位于scalardb框架的对象存储模块测试包中

import static org.assertj.core.api.AssertionsForClassTypes.assertThat; // 静态导入AssertJ的断言方法，用于测试结果验证
import static org.mockito.Mockito.when; // 静态导入Mockito的when方法，用于模拟对象行为

import com.scalar.db.api.Put; // 导入Put操作类，scalardb框架中的插入/更新操作接口
import com.scalar.db.api.TableMetadata; // 导入表元数据类，包含表的分区键、聚类键等结构信息
import com.scalar.db.io.Key; // 导入Key类，用于表示数据库记录的键（分区键或聚类键）
import java.util.Collections; // 导入Java集合工具类，提供不可修改集合等工具方法
import java.util.LinkedHashSet; // 导入LinkedHashSet类，保持插入顺序的Set集合，用于存储键名
import org.assertj.core.api.Assertions; // 导入AssertJ断言类，提供丰富的断言方法用于测试验证
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的初始化方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mock注解

public class ObjectStorageMutationTest { // ObjectStorageMutation单元测试类，用于验证对象存储变更操作的正确性，测试Put操作转换为ObjectStorageRecord的功能
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 常量：用于测试的任意命名空间名称
  private static final String ANY_TABLE_NAME = "table"; // 常量：用于测试的任意表名称
  private static final String ANY_NAME_1 = "name1"; // 常量：用于测试的第一个列名（分区键）
  private static final String ANY_NAME_2 = "name2"; // 常量：用于测试的第二个列名（聚类键）
  private static final String ANY_NAME_3 = "name3"; // 常量：用于测试的第三个列名（普通值列）
  private static final String ANY_NAME_4 = "name4"; // 常量：用于测试的第四个列名（普通值列）
  private static final String ANY_TEXT_1 = "text1"; // 常量：用于测试的第一个文本值
  private static final String ANY_TEXT_2 = "text2"; // 常量：用于测试的第二个文本值
  private static final int ANY_INT_1 = 1; // 常量：用于测试的第一个整数值
  private static final int ANY_INT_2 = 2; // 常量：用于测试的第二个整数值

  @Mock private TableMetadata metadata; // 使用Mock注解创建TableMetadata的模拟对象，用于在测试中模拟表元数据行为

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试前准备测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解标注的字段，创建模拟对象并自动关闭

    when(metadata.getPartitionKeyNames()) // 模拟metadata对象的getPartitionKeyNames方法调用
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 设置模拟返回值，返回包含ANY_NAME_1的LinkedHashSet，表示表的分区键名称
  }

  private Put preparePut() { // 私有辅助方法：准备一个Put操作对象，用于测试数据准备
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，使用ANY_NAME_1作为列名，ANY_TEXT_1作为值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，使用ANY_NAME_2作为列名，ANY_TEXT_2作为值
    return Put.newBuilder() // 使用Builder模式构建Put对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列，列名为ANY_NAME_3，值为ANY_INT_1
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列，列名为ANY_NAME_4，值为ANY_INT_2
        .build(); // 构建并返回Put对象
  }

  @Test // JUnit5注解，标记测试方法
  public void makeRecord_PutGiven_ShouldReturnWithValues() { // 测试方法：验证当给定Put操作时，makeRecord方法能够正确返回包含所有值的记录
    // Arrange // 测试准备阶段：准备测试数据和环境
    Put put = preparePut(); // 调用preparePut方法创建测试用的Put对象
    ObjectStorageMutation objectStorageMutation = new ObjectStorageMutation(put, metadata); // 创建ObjectStorageMutation对象，封装Put操作和表元数据
    String concatenatedKey = objectStorageMutation.getRecordId(); // 获取串联后的记录ID，用于后续断言验证

    // Act // 测试执行阶段：执行被测试的方法
    ObjectStorageRecord actual = objectStorageMutation.makeRecord(); // 调用makeRecord方法，将Put操作转换为ObjectStorageRecord对象

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(actual.getId()).isEqualTo(concatenatedKey); // 断言：验证记录ID与预期的串联键相等
    Assertions.assertThat(actual.getPartitionKey().get(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言：验证分区键中ANY_NAME_1列的值为ANY_TEXT_1
    Assertions.assertThat(actual.getClusteringKey().get(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言：验证聚类键中ANY_NAME_2列的值为ANY_TEXT_2
    Assertions.assertThat(actual.getValues().get(ANY_NAME_3)).isEqualTo(ANY_INT_1); // 断言：验证值映射中ANY_NAME_3列的值为ANY_INT_1
    Assertions.assertThat(actual.getValues().get(ANY_NAME_4)).isEqualTo(ANY_INT_2); // 断言：验证值映射中ANY_NAME_4列的值为ANY_INT_2
  }

  @Test // JUnit5注解，标记测试方法
  public void makeRecord_PutWithNullValueGiven_ShouldReturnWithValues() { // 测试方法：验证当给定包含null值的Put操作时，makeRecord方法能够正确处理null值并返回记录
    // Arrange // 测试准备阶段：准备包含null值的测试数据
    Put put = preparePut(); // 调用preparePut方法创建基础Put对象
    put = Put.newBuilder(put).intValue(ANY_NAME_3, null).build(); // 基于原Put对象构建新对象，将ANY_NAME_3列的值设置为null
    ObjectStorageMutation objectStorageMutation = new ObjectStorageMutation(put, metadata); // 创建ObjectStorageMutation对象，封装包含null值的Put操作
    String concatenatedKey = objectStorageMutation.getRecordId(); // 获取串联后的记录ID，用于后续断言验证

    // Act // 测试执行阶段：执行被测试的方法
    ObjectStorageRecord actual = objectStorageMutation.makeRecord(); // 调用makeRecord方法，将包含null值的Put操作转换为ObjectStorageRecord对象

    // Assert // 测试断言阶段：验证null值是否被正确处理
    assertThat(actual.getId()).isEqualTo(concatenatedKey); // 断言：验证记录ID与预期的串联键相等
    Assertions.assertThat(actual.getPartitionKey().get(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言：验证分区键中ANY_NAME_1列的值为ANY_TEXT_1
    Assertions.assertThat(actual.getClusteringKey().get(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言：验证聚类键中ANY_NAME_2列的值为ANY_TEXT_2
    Assertions.assertThat(actual.getValues().containsKey(ANY_NAME_3)).isTrue(); // 断言：验证值映射中包含ANY_NAME_3键，即使值为null也应该保留该键
    Assertions.assertThat(actual.getValues().get(ANY_NAME_3)).isNull(); // 断言：验证值映射中ANY_NAME_3列的值为null，确保null值被正确保留
    Assertions.assertThat(actual.getValues().get(ANY_NAME_4)).isEqualTo(ANY_INT_2); // 断言：验证值映射中ANY_NAME_4列的值为ANY_INT_2，确保其他列不受影响
  }
}