package com.scalar.db.storage.dynamo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.scalar.db.api.Get;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Key;
import com.scalar.db.storage.dynamo.bytes.KeyBytesEncoder;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public class DynamoOperationTest { // DynamoOperation单元测试类，用于验证DynamoDB操作的核心功能，包括表名获取和键映射转换
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名称常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个列名常量，通常用作分区键
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个列名常量，通常用作聚类键
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个文本值常量

  @Mock private TableMetadata metadata; // 使用Mockito模拟的表元数据对象，用于提供表的分区键和聚类键信息

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动注入@Mock标注的字段

    when(metadata.getPartitionKeyNames()) // 模拟metadata.getPartitionKeyNames()方法调用
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合作为分区键名
    when(metadata.getClusteringKeyNames()) // 模拟metadata.getClusteringKeyNames()方法调用
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含ANY_NAME_2的集合作为聚类键名
  }

  private Get prepareGet() { // 辅助方法，用于构建一个Get操作对象供测试使用
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，包含列名和对应的文本值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，包含列名和对应的文本值
    return Get.newBuilder() // 使用Builder模式开始构建Get对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建并返回Get对象
  }

  @Test
  public void getTableName_GetGiven_ShouldReturnTableName() { // 测试方法：验证getTableName方法能正确返回完整的表名（命名空间.表名）
    // Arrange
    Get get = prepareGet(); // 准备测试用的Get对象
    DynamoOperation dynamoOperation = new DynamoOperation(get, metadata); // 创建DynamoOperation实例，传入Get对象和元数据

    // Act
    String actual = dynamoOperation.getTableName(); // 调用getTableName方法获取实际返回的表名

    // Assert
    assertThat(actual).isEqualTo(ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME); // 验证返回的表名是否符合预期格式（命名空间.表名）
  }

  @Test
  public void getKeyMap_GetGiven_ShouldReturnMap() { // 测试方法：验证getKeyMap方法能正确将键转换为DynamoDB的AttributeValue映射
    // Arrange
    Get get = prepareGet(); // 准备测试用的Get对象
    DynamoOperation dynamoOperation = new DynamoOperation(get, metadata); // 创建DynamoOperation实例
    Map<String, AttributeValue> expected = new HashMap<>(); // 创建期望的映射结果
    expected.put( // 向期望映射中添加分区键
        DynamoOperation.PARTITION_KEY, // 使用DynamoOperation的分区键常量作为键名
        AttributeValue.builder() // 开始构建AttributeValue
            .b( // 设置二进制类型的值
                SdkBytes.fromByteBuffer( // 将ByteBuffer转换为SdkBytes
                    new KeyBytesEncoder().encode(Key.ofText(ANY_NAME_1, ANY_TEXT_1)))) // 使用KeyBytesEncoder将Key编码为ByteBuffer
            .build()); // 构建AttributeValue对象
    expected.put( // 向期望映射中添加聚类键
        DynamoOperation.CLUSTERING_KEY, // 使用DynamoOperation的聚类键常量作为键名
        AttributeValue.builder() // 开始构建AttributeValue
            .b( // 设置二进制类型的值
                SdkBytes.fromByteBuffer( // 将ByteBuffer转换为SdkBytes
                    new KeyBytesEncoder().encode(Key.ofText(ANY_NAME_2, ANY_TEXT_2)))) // 使用KeyBytesEncoder将Key编码为ByteBuffer
            .build()); // 构建AttributeValue对象

    // Act
    Map<String, AttributeValue> actual = dynamoOperation.getKeyMap(); // 调用getKeyMap方法获取实际的键映射

    // Assert
    assertThat(actual).isEqualTo(expected); // 验证实际的键映射是否与期望的映射完全一致
  }
}
