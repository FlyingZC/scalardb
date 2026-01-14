package com.scalar.db.storage.objectstorage; // 声明包名，该测试类属于对象存储模块

import static org.assertj.core.api.Assertions.assertThat; // 导入断言工具类，用于验证测试结果
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于配置模拟对象的行为

import com.scalar.db.api.Get; // 导入Get操作类，表示从数据库获取数据的操作
import com.scalar.db.api.TableMetadata; // 导入表元数据类，包含表的分区键和聚类键等信息
import com.scalar.db.io.Key; // 导入Key类，表示数据库中的键（包含分区键和聚类键）
import java.util.Arrays; // 导入Arrays工具类，用于数组操作
import java.util.Collections; // 导入Collections工具类，用于集合操作
import java.util.LinkedHashSet; // 导入LinkedHashSet类，保持插入顺序的集合
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，表示在每个测试方法执行前运行
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.mockito.Mock; // 导入Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化模拟对象

public class ObjectStorageOperationTest { // 测试类：测试ObjectStorageOperation类中分区键和记录ID的拼接逻辑
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 常量：任意命名空间名称，用于测试
  private static final String ANY_TABLE_NAME = "table"; // 常量：任意表名称，用于测试
  private static final String ANY_NAME_1 = "name1"; // 常量：任意列名1，用于测试
  private static final String ANY_NAME_2 = "name2"; // 常量：任意列名2，用于测试
  private static final String ANY_NAME_3 = "name3"; // 常量：任意列名3，用于测试
  private static final String ANY_TEXT_1 = "text1"; // 常量：任意文本值1，用于测试
  private static final String ANY_TEXT_2 = "text2"; // 常量：任意文本值2，用于测试
  private static final int ANY_INT_1 = 1; // 常量：任意整数值1，用于测试

  @Mock private TableMetadata metadata; // 模拟的TableMetadata对象，用于提供表的元数据信息

  @BeforeEach // 在每个测试方法执行前运行
  public void setUp() throws Exception { // 测试初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有带有@Mock注解的字段
  }

  @Test // 标记为测试方法
  public void getConcatenatedPartitionKey_MultipleKeysGiven_ShouldReturnConcatenatedPartitionKey() { // 测试方法：验证当给定多个分区键时，能正确返回拼接后的分区键
    // Arrange // 准备阶段：设置测试数据和模拟对象
    when(metadata.getPartitionKeyNames()) // 配置模拟对象的行为：当调用getPartitionKeyNames方法时
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_2, ANY_NAME_3))); // 返回包含三个列名的有序集合

    Key partitionKey = // 创建分区键对象
        Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_INT_1); // 使用三个列名和对应的值构建分区键
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get对象
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Get对象
    ObjectStorageOperation objectStorageOperation = new ObjectStorageOperation(get, metadata); // 创建ObjectStorageOperation对象，封装Get操作和元数据

    // Act // 执行阶段：调用被测试的方法
    String actual = objectStorageOperation.getConcatenatedPartitionKey(); // 调用getConcatenatedPartitionKey方法获取拼接后的分区键

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual) // 验证实际返回的拼接分区键
        .isEqualTo( // 是否等于期望的拼接结果
            String.join( // 使用分隔符连接多个字符串
                String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), // 获取拼接键的分隔符
                ANY_TEXT_1, // 第一个值
                ANY_TEXT_2, // 第二个值
                String.valueOf(ANY_INT_1))); // 第三个值（转换为字符串）
  }

  @Test // 标记为测试方法
  public void getId_MultipleKeysGiven_ShouldReturnConcatenatedPartitionKey() { // 测试方法：验证当给定多个分区键和聚类键时，能正确返回拼接后的记录ID
    // Arrange // 准备阶段：设置测试数据和模拟对象
    when(metadata.getPartitionKeyNames()) // 配置模拟对象的行为：当调用getPartitionKeyNames方法时
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_3))); // 返回包含两个列名的有序集合作为分区键
    when(metadata.getClusteringKeyNames()) // 配置模拟对象的行为：当调用getClusteringKeyNames方法时
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含一个列名的集合作为聚类键

    Key partitionKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_3, ANY_INT_1); // 创建分区键对象，包含两个列名和对应的值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，包含一个列名和对应的文本值
    Get get = // 创建Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get对象
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get对象
    ObjectStorageOperation objectStorageOperation = new ObjectStorageOperation(get, metadata); // 创建ObjectStorageOperation对象，封装Get操作和元数据

    // Act // 执行阶段：调用被测试的方法
    String actual = objectStorageOperation.getRecordId(); // 调用getRecordId方法获取拼接后的记录ID

    // Assert // 断言阶段：验证执行结果是否符合预期
    assertThat(actual) // 验证实际返回的拼接记录ID
        .isEqualTo( // 是否等于期望的拼接结果
            String.join( // 使用分隔符连接多个字符串
                String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), // 获取拼接键的分隔符
                ANY_TEXT_1, // 第一个分区键值
                String.valueOf(ANY_INT_1), // 第二个分区键值（转换为字符串）
                ANY_TEXT_2)); // 聚类键值
  }
}