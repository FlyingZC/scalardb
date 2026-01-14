package com.scalar.db.storage.dynamo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.io.Key;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemResponse;

public abstract class PutStatementHandlerTestBase { // 抽象测试基类，用于测试PutStatementHandler处理Put操作的各种场景，包括无条件Put、带条件Put、异常处理等
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3
  private static final String ANY_NAME_4 = "name4"; // 测试用的列名常量4
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2
  private static final int ANY_INT_1 = 1; // 测试用的整数值常量1
  private static final int ANY_INT_2 = 2; // 测试用的整数值常量2

  private PutStatementHandler handler; // 被测试的PutStatementHandler实例，负责处理Put操作的DynamoDB语句
  @Mock private DynamoDbClient client; // 模拟的DynamoDB客户端，用于测试时拦截和验证DynamoDB调用
  @Mock private TableMetadataManager metadataManager; // 模拟的表元数据管理器，用于获取表的元数据信息
  @Mock private TableMetadata metadata; // 模拟的表元数据，用于获取表的分区键、聚类键等信息
  @Mock private UpdateItemResponse updateResponse; // 模拟的UpdateItem响应，用于测试成功的更新操作

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动注入@Mock标注的对象

    handler = new PutStatementHandler(client, metadataManager, getNamespacePrefix()); // 创建PutStatementHandler实例，传入模拟的客户端、元数据管理器和命名空间前缀

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 设置mock行为，当调用getTableMetadata时返回模拟的元数据
    when(metadata.getPartitionKeyNames()) // 设置mock行为，当调用getPartitionKeyNames时返回包含ANY_NAME_1的集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1)));
  }

  abstract Optional<String> getNamespacePrefix(); // 抽象方法，由子类实现，返回可选的命名空间前缀，用于支持有命名空间前缀和无命名空间前缀的测试

  private String getFullTableName() { // 构建完整的表名，包括命名空间前缀、命名空间和表名
    return getNamespacePrefix().orElse("") + ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME; // 获取命名空间前缀，如果为空则使用空字符串，然后拼接命名空间和表名
  }

  private Put preparePut() { // 准备一个标准的Put操作对象，包含分区键、聚类键和多个列值
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为键名，ANY_TEXT_1作为键值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2作为键名，ANY_TEXT_2作为键值
    return Put.newBuilder() // 使用构建器模式创建Put对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列，列名为ANY_NAME_3，值为ANY_INT_1
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列，列名为ANY_NAME_4，值为ANY_INT_2
        .build(); // 构建Put对象
  }

  @Test
  public void handle_PutWithoutConditionsGiven_ShouldCallUpdateItem() { // 测试方法：验证当执行无条件Put操作时，应该调用DynamoDB的updateItem方法
    // Arrange
    when(client.updateItem(any(UpdateItemRequest.class))).thenReturn(updateResponse); // 设置mock行为，当调用updateItem时返回模拟的响应
    Put put = preparePut(); // 准备Put操作对象
    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象，用于生成DynamoDB所需的更新表达式和键映射
    Map<String, AttributeValue> expectedKeys = dynamoMutation.getKeyMap(); // 获取预期的键映射，用于验证请求参数
    String updateExpression = dynamoMutation.getUpdateExpressionWithKey(); // 获取预期的更新表达式，包含键的更新
    Map<String, AttributeValue> expectedBindMap = dynamoMutation.getValueBindMapWithKey(); // 获取预期的值绑定映射，用于验证请求参数

    // Act Assert
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 执行handler.handle方法，验证不会抛出任何异常

    // Assert
    ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class); // 创建参数捕获器，用于捕获updateItem方法的调用参数
    verify(client).updateItem(captor.capture()); // 验证client.updateItem方法被调用，并捕获调用参数
    UpdateItemRequest actualRequest = captor.getValue(); // 获取捕获的实际请求对象
    assertThat(actualRequest.key()).isEqualTo(expectedKeys); // 验证实际请求的键映射与预期一致
    assertThat(actualRequest.updateExpression()).isEqualTo(updateExpression); // 验证实际请求的更新表达式与预期一致
    assertThat(actualRequest.conditionExpression()).isNull(); // 验证实际请求的条件表达式为null，因为是无条件Put
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证实际请求的表达式属性值映射与预期一致
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证实际请求的表名与预期一致
  }

  @Test
  public void handle_PutWithoutClusteringKeyGiven_ShouldCallUpdateItem() { // 测试方法：验证当执行没有聚类键的Put操作时，应该调用DynamoDB的updateItem方法
    // Arrange
    when(client.updateItem(any(UpdateItemRequest.class))).thenReturn(updateResponse); // 设置mock行为，当调用updateItem时返回模拟的响应
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为键名，ANY_TEXT_1作为键值
    Put put = // 创建Put对象，只包含分区键，不包含聚类键
        Put.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列，列名为ANY_NAME_3，值为ANY_INT_1
            .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列，列名为ANY_NAME_4，值为ANY_INT_2
            .build(); // 构建Put对象
    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象，用于生成DynamoDB所需的更新表达式和键映射
    Map<String, AttributeValue> expectedKeys = dynamoMutation.getKeyMap(); // 获取预期的键映射，用于验证请求参数
    String updateExpression = dynamoMutation.getUpdateExpressionWithKey(); // 获取预期的更新表达式，包含键的更新
    Map<String, AttributeValue> expectedBindMap = dynamoMutation.getValueBindMapWithKey(); // 获取预期的值绑定映射，用于验证请求参数

    // Act Assert
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 执行handler.handle方法，验证不会抛出任何异常

    // Assert
    ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class); // 创建参数捕获器，用于捕获updateItem方法的调用参数
    verify(client).updateItem(captor.capture()); // 验证client.updateItem方法被调用，并捕获调用参数
    UpdateItemRequest actualRequest = captor.getValue(); // 获取捕获的实际请求对象
    assertThat(actualRequest.key()).isEqualTo(expectedKeys); // 验证实际请求的键映射与预期一致
    assertThat(actualRequest.updateExpression()).isEqualTo(updateExpression); // 验证实际请求的更新表达式与预期一致
    assertThat(actualRequest.conditionExpression()).isNull(); // 验证实际请求的条件表达式为null，因为是无条件Put
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证实际请求的表达式属性值映射与预期一致
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证实际请求的表名与预期一致
  }

  @Test
  public void handle_PutWithoutConditionsDynamoDbExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证当DynamoDB抛出异常时，应该转换为ExecutionException抛出
    // Arrange
    Put put = preparePut(); // 准备Put操作对象

    DynamoDbException toThrow = mock(DynamoDbException.class); // 创建模拟的DynamoDB异常
    doThrow(toThrow).when(client).updateItem(any(UpdateItemRequest.class)); // 设置mock行为，当调用updateItem时抛出DynamoDB异常

    // Act Assert
    assertThatThrownBy(() -> handler.handle(put)) // 执行handler.handle方法，验证抛出的异常类型
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(toThrow); // 验证异常原因是DynamoDB异常
  }

  @Test
  public void handle_PutIfNotExistsGiven_ShouldCallUpdateItemWithCondition() { // 测试方法：验证当执行PutIfNotExists操作时，应该调用DynamoDB的updateItem方法并带上条件表达式
    // Arrange
    when(client.updateItem(any(UpdateItemRequest.class))).thenReturn(updateResponse); // 设置mock行为，当调用updateItem时返回模拟的响应
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建Put对象，并设置条件为putIfNotExists

    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象，用于生成DynamoDB所需的更新表达式和键映射
    Map<String, AttributeValue> expectedKeys = dynamoMutation.getKeyMap(); // 获取预期的键映射，用于验证请求参数
    String updateExpression = dynamoMutation.getUpdateExpressionWithKey(); // 获取预期的更新表达式，包含键的更新
    String expectedCondition = dynamoMutation.getIfNotExistsCondition(); // 获取预期的条件表达式，用于验证请求参数
    Map<String, AttributeValue> expectedBindMap = dynamoMutation.getValueBindMapWithKey(); // 获取预期的值绑定映射，用于验证请求参数

    // Act Assert
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 执行handler.handle方法，验证不会抛出任何异常

    // Assert
    ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class); // 创建参数捕获器，用于捕获updateItem方法的调用参数
    verify(client).updateItem(captor.capture()); // 验证client.updateItem方法被调用，并捕获调用参数
    UpdateItemRequest actualRequest = captor.getValue(); // 获取捕获的实际请求对象
    assertThat(actualRequest.key()).isEqualTo(expectedKeys); // 验证实际请求的键映射与预期一致
    assertThat(actualRequest.updateExpression()).isEqualTo(updateExpression); // 验证实际请求的更新表达式与预期一致
    assertThat(actualRequest.conditionExpression()).isEqualTo(expectedCondition); // 验证实际请求的条件表达式与预期一致
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证实际请求的表达式属性值映射与预期一致
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证实际请求的表名与预期一致
  }

  @Test
  public void handle_PutIfExistsGiven_ShouldCallUpdateItemWithCondition() { // 测试方法：验证当执行PutIfExists操作时，应该调用DynamoDB的updateItem方法并带上条件表达式
    // Arrange
    when(client.updateItem(any(UpdateItemRequest.class))).thenReturn(updateResponse); // 设置mock行为，当调用updateItem时返回模拟的响应
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建Put对象，并设置条件为putIfExists
    DynamoMutation dynamoMutation = new DynamoMutation(put, metadata); // 创建DynamoMutation对象，用于生成DynamoDB所需的更新表达式和键映射
    Map<String, AttributeValue> expectedKeys = dynamoMutation.getKeyMap(); // 获取预期的键映射，用于验证请求参数
    String updateExpression = dynamoMutation.getUpdateExpression(); // 获取预期的更新表达式，不包含键的更新
    String expectedCondition = dynamoMutation.getIfExistsCondition(); // 获取预期的条件表达式，用于验证请求参数
    Map<String, AttributeValue> expectedBindMap = dynamoMutation.getValueBindMap(); // 获取预期的值绑定映射，不包含键的绑定

    // Act Assert
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 执行handler.handle方法，验证不会抛出任何异常

    // Assert
    ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class); // 创建参数捕获器，用于捕获updateItem方法的调用参数
    verify(client).updateItem(captor.capture()); // 验证client.updateItem方法被调用，并捕获调用参数
    UpdateItemRequest actualRequest = captor.getValue(); // 获取捕获的实际请求对象
    assertThat(actualRequest.key()).isEqualTo(expectedKeys); // 验证实际请求的键映射与预期一致
    assertThat(actualRequest.updateExpression()).isEqualTo(updateExpression); // 验证实际请求的更新表达式与预期一致
    assertThat(actualRequest.conditionExpression()).isEqualTo(expectedCondition); // 验证实际请求的条件表达式与预期一致
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证实际请求的表达式属性值映射与预期一致
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证实际请求的表名与预期一致
  }

  @Test
  public void handle_DynamoDbExceptionWithConditionalCheckFailed_ShouldThrowNoMutationException() { // 测试方法：验证当DynamoDB抛出ConditionalCheckFailedException时，应该转换为NoMutationException抛出
    // Arrange
    ConditionalCheckFailedException toThrow = mock(ConditionalCheckFailedException.class); // 创建模拟的条件检查失败异常
    doThrow(toThrow).when(client).updateItem(any(UpdateItemRequest.class)); // 设置mock行为，当调用updateItem时抛出条件检查失败异常

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建Put对象，并设置条件为putIfExists

    // Act Assert
    assertThatThrownBy(() -> handler.handle(put)).isInstanceOf(NoMutationException.class); // 执行handler.handle方法，验证抛出的是NoMutationException
  }
}