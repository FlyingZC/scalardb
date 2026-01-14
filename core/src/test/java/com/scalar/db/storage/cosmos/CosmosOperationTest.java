package com.scalar.db.storage.cosmos; // 包声明，定义Cosmos存储操作测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库的静态方法，用于测试结果验证
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入断言库的静态方法，用于验证异常抛出
import static org.mockito.Mockito.mock; // 导入Mockito的静态方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的静态方法，用于设置模拟对象的行为

import com.azure.cosmos.models.PartitionKey; // 导入Azure Cosmos DB的分区键类，用于Cosmos DB的分区操作
import com.scalar.db.api.Delete; // 导入ScalarDB的删除操作接口
import com.scalar.db.api.Get; // 导入ScalarDB的获取操作接口
import com.scalar.db.api.Operation; // 导入ScalarDB的基础操作接口
import com.scalar.db.api.Put; // 导入ScalarDB的插入操作接口
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据接口，包含表的结构信息
import com.scalar.db.io.Key; // 导入ScalarDB的键类，用于表示分区键和聚类键
import java.util.Arrays; // 导入Java工具类，用于数组操作
import java.util.Collections; // 导入Java集合工具类，用于创建不可变集合
import java.util.LinkedHashSet; // 导入Java集合类，用于保持插入顺序的哈希集合
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的测试注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化工具类

public class CosmosOperationTest { // CosmosOperation类的单元测试类，用于测试Cosmos存储操作的各种功能
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名称常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名1常量
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名2常量
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名3常量
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值1常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值2常量
  private static final int ANY_INT_1 = 1; // 测试用的整数值常量

  @Mock private TableMetadata metadata; // 使用Mockito创建的表元数据模拟对象，用于测试

  @BeforeEach // JUnit 5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有标注了@Mock注解的模拟对象
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void checkArgument_WrongOperationGiven_ShouldThrowIllegalArgumentException() { // 测试方法：当传入错误的操作类型时，应该抛出IllegalArgumentException异常
    // Arrange // 测试准备阶段：设置测试数据和模拟对象
    Operation operation = mock(Put.class); // 创建一个Put操作的模拟对象
    CosmosOperation cosmosOperation = new CosmosOperation(operation, metadata); // 创建CosmosOperation实例，传入模拟的操作和元数据

    // Act Assert // 测试执行和断言阶段：执行操作并验证结果
    assertThatThrownBy(() -> cosmosOperation.checkArgument(Get.class)) // 验证调用checkArgument方法时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void isPrimaryKeySpecified_PrimaryKeyWithoutClusteringKeyGiven_ShouldReturnTrue() { // 测试方法：当指定了没有聚类键的主键时，应该返回true
    // Arrange // 测试准备阶段：设置测试数据和模拟对象
    when(metadata.getClusteringKeyNames()).thenReturn(new LinkedHashSet<>()); // 模拟元数据返回空的聚类键名称集合

    Key partitionKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_3, ANY_INT_1); // 创建包含多个列的分区键对象
    Get get = // 创建Get操作构建器
        Get.newBuilder() // 开始构建Get操作
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间名称
            .table(ANY_TABLE_NAME) // 设置表名称
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Get操作对象
    CosmosOperation cosmosOperation = new CosmosOperation(get, metadata); // 创建CosmosOperation实例

    // Act // 测试执行阶段：调用被测试的方法
    boolean actual = cosmosOperation.isPrimaryKeySpecified(); // 调用isPrimaryKeySpecified方法并获取结果

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isTrue(); // 断言返回值为true
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void isPrimaryKeySpecified_PrimaryKeyWithClusteringKeyGiven_ShouldReturnTrue() { // 测试方法：当指定了包含聚类键的主键时，应该返回true
    // Arrange // 测试准备阶段：设置测试数据和模拟对象
    when(metadata.getClusteringKeyNames()) // 模拟元数据返回聚类键名称集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含ANY_NAME_2的集合

    Key partitionKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_3, ANY_INT_1); // 创建包含多个列的分区键对象
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象
    Get get = // 创建Get操作构建器
        Get.newBuilder() // 开始构建Get操作
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间名称
            .table(ANY_TABLE_NAME) // 设置表名称
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get操作对象
    CosmosOperation cosmosOperation = new CosmosOperation(get, metadata); // 创建CosmosOperation实例

    // Act // 测试执行阶段：调用被测试的方法
    boolean actual = cosmosOperation.isPrimaryKeySpecified(); // 调用isPrimaryKeySpecified方法并获取结果

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isTrue(); // 断言返回值为true
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void isPrimaryKeySpecified_NoClusteringKeyGiven_ShouldReturnTrue() { // 测试方法：当没有指定聚类键时，应该返回false（注意：方法名有误，实际应该返回false）
    // Arrange // 测试准备阶段：设置测试数据和模拟对象
    when(metadata.getClusteringKeyNames()) // 模拟元数据返回聚类键名称集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含ANY_NAME_2的集合，表示表有聚类键

    Key partitionKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_3, ANY_INT_1); // 创建包含多个列的分区键对象
    Delete delete = // 创建Delete操作构建器
        Delete.newBuilder() // 开始构建Delete操作
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间名称
            .table(ANY_TABLE_NAME) // 设置表名称
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Delete操作对象
    CosmosOperation cosmosOperation = new CosmosOperation(delete, metadata); // 创建CosmosOperation实例

    // Act // 测试执行阶段：调用被测试的方法
    boolean actual = cosmosOperation.isPrimaryKeySpecified(); // 调用isPrimaryKeySpecified方法并获取结果

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isFalse(); // 断言返回值为false，因为表有聚类键但操作中未指定
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getConcatenatedPartitionKey_MultipleKeysGiven_ShouldReturnConcatenatedPartitionKey() { // 测试方法：当给定多个键时，应该返回连接后的分区键字符串
    // Arrange // 测试准备阶段：设置测试数据和模拟对象
    when(metadata.getPartitionKeyNames()) // 模拟元数据返回分区键名称集合
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_2, ANY_NAME_3))); // 返回包含三个列名的集合

    Key partitionKey = // 创建包含多个列的分区键对象
        Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_INT_1); // 创建包含三组键值对的分区键
    Get get = // 创建Get操作构建器
        Get.newBuilder() // 开始构建Get操作
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间名称
            .table(ANY_TABLE_NAME) // 设置表名称
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Get操作对象
    CosmosOperation cosmosOperation = new CosmosOperation(get, metadata); // 创建CosmosOperation实例

    // Act // 测试执行阶段：调用被测试的方法
    String actual = cosmosOperation.getConcatenatedPartitionKey(); // 调用getConcatenatedPartitionKey方法并获取结果

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isEqualTo(ANY_TEXT_1 + ":" + ANY_TEXT_2 + ":" + ANY_INT_1); // 断言返回值为三个值用冒号连接的字符串
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getCosmosPartitionKey_MultipleKeysGiven_ShouldReturnPartitionKey() { // 测试方法：当给定多个键时，应该返回Cosmos DB的PartitionKey对象
    // Arrange // 测试准备阶段：设置测试数据和模拟对象
    when(metadata.getPartitionKeyNames()) // 模拟元数据返回分区键名称集合
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_2, ANY_NAME_3))); // 返回包含三个列名的集合

    Key partitionKey = // 创建包含多个列的分区键对象
        Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_INT_1); // 创建包含三组键值对的分区键
    Get get = // 创建Get操作构建器
        Get.newBuilder() // 开始构建Get操作
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间名称
            .table(ANY_TABLE_NAME) // 设置表名称
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Get操作对象
    CosmosOperation cosmosOperation = new CosmosOperation(get, metadata); // 创建CosmosOperation实例

    // Act // 测试执行阶段：调用被测试的方法
    PartitionKey actual = cosmosOperation.getCosmosPartitionKey(); // 调用getCosmosPartitionKey方法并获取结果

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isEqualTo(new PartitionKey(ANY_TEXT_1 + ":" + ANY_TEXT_2 + ":" + ANY_INT_1)); // 断言返回值为包含连接字符串的PartitionKey对象
  }

  @Test // JUnit 5注解，标记这是一个测试方法
  public void getId_MultipleKeysGiven_ShouldReturnConcatenatedPartitionKey() { // 测试方法：当给定多个键时，应该返回包含分区键和聚类键的ID字符串
    // Arrange // 测试准备阶段：设置测试数据和模拟对象
    when(metadata.getPartitionKeyNames()) // 模拟元数据返回分区键名称集合
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_3))); // 返回包含两个列名的集合
    when(metadata.getClusteringKeyNames()) // 模拟元数据返回聚类键名称集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含一个列名的集合

    Key partitionKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_3, ANY_INT_1); // 创建包含多个列的分区键对象
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象
    Get get = // 创建Get操作构建器
        Get.newBuilder() // 开始构建Get操作
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间名称
            .table(ANY_TABLE_NAME) // 设置表名称
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .build(); // 构建Get操作对象
    CosmosOperation cosmosOperation = new CosmosOperation(get, metadata); // 创建CosmosOperation实例

    // Act // 测试执行阶段：调用被测试的方法
    String actual = cosmosOperation.getId(); // 调用getId方法并获取结果

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isEqualTo(ANY_TEXT_1 + ":" + ANY_INT_1 + ":" + ANY_TEXT_2); // 断言返回值为分区键值和聚类键值用冒号连接的字符串
  }
}