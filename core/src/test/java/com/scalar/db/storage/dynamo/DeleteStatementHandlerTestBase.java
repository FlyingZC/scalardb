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
import com.scalar.db.api.Delete;
import com.scalar.db.api.Operation;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.io.Key;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemResponse;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;

public abstract class DeleteStatementHandlerTestBase { // DeleteStatementHandler的抽象测试基类，用于测试DynamoDB删除语句处理器的各种场景，包括有条件删除、无条件删除、异常处理等核心功能
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个字段名常量，通常用作分区键
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个字段名常量，通常用作聚类键
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个文本值常量

  private DeleteStatementHandler handler; // 被测试的DeleteStatementHandler实例，负责处理DynamoDB的删除操作
  @Mock private DynamoDbClient client; // 模拟的DynamoDB客户端，用于测试时不连接真实的DynamoDB服务
  @Mock private TableMetadataManager metadataManager; // 模拟的表元数据管理器，用于获取表的元数据信息如分区键、聚类键等
  @Mock private TableMetadata metadata; // 模拟的表元数据对象，包含表的结构信息
  @Mock private DeleteItemResponse response; // 模拟的删除操作响应对象

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，设置测试环境和Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，自动创建@Mock标注的对象

    handler = new DeleteStatementHandler(client, metadataManager, getNamespacePrefix()); // 创建DeleteStatementHandler实例，传入模拟的客户端、元数据管理器和命名空间前缀

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 设置Mock行为：当获取表元数据时返回模拟的metadata对象
    when(metadata.getPartitionKeyNames()) // 设置Mock行为：当获取分区键名称时返回包含ANY_NAME_1的集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1)));
  }

  abstract Optional<String> getNamespacePrefix(); // 抽象方法，由子类实现返回命名空间前缀，用于支持有无命名空间前缀的测试场景

  private String getFullTableName() { // 获取完整的表名，包括命名空间前缀、命名空间和表名
    return getNamespacePrefix().orElse("") + ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME; // 拼接命名空间前缀（可选）和完整的表名
  }

  private Delete prepareDelete() { // 辅助方法，创建一个用于测试的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为键名，ANY_TEXT_1作为键值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2作为键名，ANY_TEXT_2作为键值
    return Delete.newBuilder() // 使用Builder模式构建Delete对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象并返回
  }

  @Test
  public void handle_DeleteWithoutConditionsGiven_ShouldCallDeleteItem() { // 测试方法：验证当执行无条件的删除操作时，handler应该正确调用DynamoDB的deleteItem方法
    // Arrange
    when(client.deleteItem(any(DeleteItemRequest.class))).thenReturn(response); // 设置Mock行为：当调用deleteItem时返回模拟的响应对象
    Delete delete = prepareDelete(); // 准备一个Delete操作对象
    DynamoMutation dynamoMutation = new DynamoMutation(delete, metadata); // 创建DynamoMutation对象，将Delete操作和元数据转换为DynamoDB格式的mutation

    // Act Assert
    assertThatCode(() -> handler.handle(delete)).doesNotThrowAnyException(); // 验证执行handler.handle(delete)不会抛出任何异常

    // Assert
    ArgumentCaptor<DeleteItemRequest> captor = ArgumentCaptor.forClass(DeleteItemRequest.class); // 创建参数捕获器，用于捕获deleteItem方法的调用参数
    verify(client).deleteItem(captor.capture()); // 验证client.deleteItem方法被调用，并捕获传入的参数
    DeleteItemRequest actualRequest = captor.getValue(); // 获取捕获到的DeleteItemRequest对象
    assertThat(actualRequest.key()).isEqualTo(dynamoMutation.getKeyMap()); // 验证请求的key与DynamoMutation生成的keyMap一致
    assertThat(actualRequest.conditionExpression()).isNull(); // 验证条件表达式为null，因为是无条件删除
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与预期的完整表名一致
  }

  @Test
  public void
      handle_DeleteWithoutConditionsDynamoDbExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证当无条件删除操作抛出DynamoDbException时，handler应该将其包装为ExecutionException抛出
    // Arrange
    DynamoDbException toThrow = mock(DynamoDbException.class); // 创建一个模拟的DynamoDbException异常对象
    doThrow(toThrow).when(client).deleteItem(any(DeleteItemRequest.class)); // 设置Mock行为：当调用deleteItem时抛出DynamoDbException

    Delete delete = prepareDelete(); // 准备一个Delete操作对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(delete)) // 验证执行handler.handle(delete)会抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型是ExecutionException
        .hasCause(toThrow); // 验证异常的cause是原始的DynamoDbException
  }

  @Test
  public void handle_DeleteWithoutClusteringKeyGiven_ShouldCallDeleteItem() { // 测试方法：验证当执行没有聚类键的删除操作时，handler应该正确调用DynamoDB的deleteItem方法
    // Arrange
    when(metadata.getClusteringKeyNames()) // 设置Mock行为：当获取聚类键名称时返回包含ANY_NAME_2的集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2)));
    when(client.deleteItem(any(DeleteItemRequest.class))).thenReturn(response); // 设置Mock行为：当调用deleteItem时返回模拟的响应对象

    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Delete delete = // 创建Delete操作对象，只有分区键没有聚类键
        Delete.newBuilder()
            .namespace(ANY_NAMESPACE_NAME)
            .table(ANY_TABLE_NAME)
            .partitionKey(partitionKey)
            .build();

    DynamoMutation dynamoMutation = new DynamoMutation(delete, metadata); // 创建DynamoMutation对象

    // Act Assert
    assertThatCode(() -> handler.handle(delete)).doesNotThrowAnyException(); // 验证执行handler.handle(delete)不会抛出任何异常

    // Assert
    ArgumentCaptor<DeleteItemRequest> captor = ArgumentCaptor.forClass(DeleteItemRequest.class); // 创建参数捕获器
    verify(client).deleteItem(captor.capture()); // 验证deleteItem方法被调用
    DeleteItemRequest actualRequest = captor.getValue(); // 获取捕获到的请求对象
    assertThat(actualRequest.key()).isEqualTo(dynamoMutation.getKeyMap()); // 验证key正确
    assertThat(actualRequest.conditionExpression()).isNull(); // 验证条件表达式为null
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名正确
  }

  @Test
  public void handle_DeleteWithConditionsGiven_ShouldCallDeleteItem() { // 测试方法：验证当执行有条件删除操作时，handler应该正确调用DynamoDB的deleteItem方法并设置条件表达式
    // Arrange
    when(metadata.getClusteringKeyNames()) // 设置Mock行为：返回聚类键名称
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2)));
    when(client.deleteItem(any(DeleteItemRequest.class))).thenReturn(response); // 设置Mock行为：返回响应对象

    Delete delete = // 创建Delete操作对象，并设置条件为deleteIfExists（仅当记录存在时删除）
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build();

    DynamoMutation dynamoMutation = new DynamoMutation(delete, metadata); // 创建DynamoMutation对象

    // Act Assert
    assertThatCode(() -> handler.handle(delete)).doesNotThrowAnyException(); // 验证执行不会抛出异常

    // Assert
    ArgumentCaptor<DeleteItemRequest> captor = ArgumentCaptor.forClass(DeleteItemRequest.class); // 创建参数捕获器
    verify(client).deleteItem(captor.capture()); // 验证deleteItem方法被调用
    DeleteItemRequest actualRequest = captor.getValue(); // 获取捕获到的请求对象
    assertThat(actualRequest.key()).isEqualTo(dynamoMutation.getKeyMap()); // 验证key正确
    assertThat(actualRequest.conditionExpression()) // 验证条件表达式与DynamoMutation生成的ifExists条件一致
        .isEqualTo(dynamoMutation.getIfExistsCondition());
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名正确
  }

  @Test
  public void handle_DynamoDbExceptionWithConditionalCheckFailed_ShouldThrowNoMutationException() { // 测试方法：验证当条件检查失败时抛出ConditionalCheckFailedException，handler应该将其转换为NoMutationException抛出
    // Arrange
    when(metadata.getClusteringKeyNames()) // 设置Mock行为：返回聚类键名称
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2)));
    when(client.deleteItem(any(DeleteItemRequest.class))).thenReturn(response); // 设置Mock行为：返回响应对象
    ConditionalCheckFailedException toThrow = mock(ConditionalCheckFailedException.class); // 创建模拟的条件检查失败异常
    doThrow(toThrow).when(client).deleteItem(any(DeleteItemRequest.class)); // 设置Mock行为：抛出条件检查失败异常

    Delete delete = // 创建带条件的Delete操作对象
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build();

    // Act Assert
    assertThatThrownBy(() -> handler.handle(delete)).isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常
  }

  @Test
  public void handle_DeleteWithConditionDynamoDbExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证当带条件删除操作抛出DynamoDbException时，handler应该将其包装为ExecutionException抛出
    // Arrange
    when(metadata.getClusteringKeyNames()) // 设置Mock行为：返回聚类键名称
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2)));
    when(client.deleteItem(any(DeleteItemRequest.class))).thenReturn(response); // 设置Mock行为：返回响应对象
    DynamoDbException toThrow = mock(DynamoDbException.class); // 创建模拟的DynamoDbException
    doThrow(toThrow).when(client).deleteItem(any(DeleteItemRequest.class)); // 设置Mock行为：抛出DynamoDbException

    Delete delete = // 创建带条件的Delete操作对象
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build();

    // Act Assert
    assertThatThrownBy(() -> handler.handle(delete)) // 验证执行handler.handle(delete)会抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型是ExecutionException
        .hasCause(toThrow); // 验证异常的cause是原始的DynamoDbException
  }
}
