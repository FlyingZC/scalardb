package com.scalar.db.storage.dynamo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.Get;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Key;
import com.scalar.db.storage.dynamo.bytes.BytesUtils;
import com.scalar.db.storage.dynamo.bytes.KeyBytesEncoder;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

public abstract class SelectStatementHandlerTestBase { // SelectStatementHandler测试基类，用于测试DynamoDB的SELECT语句处理器，验证Get和Scan操作的正确性
  private static final int FETCH_SIZE = 10; // 每次查询获取的记录数，用于分页查询
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名1，通常作为分区键
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名2，通常作为聚类键
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名3，通常作为二级索引键
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值2
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值3
  private static final String ANY_TEXT_4 = "text4"; // 测试用的文本值4
  private static final int ANY_LIMIT = 100; // 测试用的限制数量

  private SelectStatementHandler handler; // 被测试的SelectStatementHandler实例
  @Mock private DynamoDbClient client; // 模拟的DynamoDB客户端
  @Mock private TableMetadataManager metadataManager; // 模拟的表元数据管理器
  @Mock private TableMetadata metadata; // 模拟的表元数据
  @Mock private GetItemResponse getResponse; // 模拟的GetItem响应
  @Mock private QueryResponse queryResponse; // 模拟的Query响应
  @Mock private ScanResponse scanResponse; // 模拟的Scan响应

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，设置测试环境和模拟对象
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解

    handler = new SelectStatementHandler(client, metadataManager, getNamespacePrefix(), FETCH_SIZE); // 创建SelectStatementHandler实例，传入模拟的客户端、元数据管理器、命名空间前缀和获取大小

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 模拟获取表元数据的方法，返回模拟的元数据对象
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含ANY_NAME_2的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC)); // 返回ANY_NAME_2为升序的映射
    when(metadata.getSecondaryIndexNames()) // 模拟获取二级索引名称的方法
        .thenReturn(new HashSet<>(Collections.singletonList(ANY_NAME_3))); // 返回包含ANY_NAME_3的集合
  }

  abstract Optional<String> getNamespacePrefix(); // 抽象方法，由子类实现，返回命名空间前缀

  private String getFullTableName() { // 获取完整表名的私有方法
    return getNamespacePrefix().orElse("") + ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME; // 拼接命名空间前缀、命名空间和表名
  }

  private Get prepareGet() { // 准备Get操作的私有方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1和ANY_TEXT_1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2和ANY_TEXT_2
    return Get.newBuilder() // 创建Get构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get对象
  }

  private Scan prepareScan() { // 准备Scan操作的私有方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 构建Scan对象
  }

  private Scan prepareScanAll() { // 准备扫描所有记录的Scan操作的私有方法
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .all() // 设置为扫描所有记录
        .build(); // 构建Scan对象
  }

  @Test
  public void handle_GetOperationGiven_ShouldCallGetItem() { // 测试方法：验证处理Get操作时是否正确调用GetItem
    // Arrange
    when(client.getItem(any(GetItemRequest.class))).thenReturn(getResponse); // 模拟client.getItem方法返回getResponse
    when(getResponse.hasItem()).thenReturn(true); // 模拟响应中有数据项
    Map<String, AttributeValue> expected = new HashMap<>(); // 创建预期的属性值映射
    when(getResponse.item()).thenReturn(expected); // 模拟返回预期的属性值
    Get get = prepareGet(); // 准备Get操作
    DynamoOperation dynamoOperation = new DynamoOperation(get, metadata); // 创建DynamoOperation对象
    Map<String, AttributeValue> expectedKeys = dynamoOperation.getKeyMap(); // 获取预期的键映射

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 验证处理Get操作时不抛出异常

    // Assert
    ArgumentCaptor<GetItemRequest> captor = ArgumentCaptor.forClass(GetItemRequest.class); // 创建参数捕获器，用于捕获GetItemRequest
    verify(client).getItem(captor.capture()); // 验证client.getItem方法被调用，并捕获请求参数
    GetItemRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.key()).isEqualTo(expectedKeys); // 验证实际的键与预期键相等
    assertThat(actualRequest.projectionExpression()).isNull(); // 验证投影表达式为空
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void handle_GetOperationNoItemReturned_ShouldReturnEmptyScanner() throws Exception { // 测试方法：验证Get操作未返回数据时是否返回空的Scanner
    // Arrange
    when(client.getItem(any(GetItemRequest.class))).thenReturn(getResponse); // 模拟client.getItem方法返回getResponse
    when(getResponse.hasItem()).thenReturn(false); // 模拟响应中没有数据项

    Get get = prepareGet(); // 准备Get操作

    // Act Assert
    List<Result> actual; // 声明实际结果列表
    try (Scanner scanner = handler.handle(get)) { // 处理Get操作，获取Scanner，使用try-with-resources确保资源释放
      actual = scanner.all(); // 获取所有结果
    }

    // Assert
    assertThat(actual).isEmpty(); // 验证结果列表为空
  }

  @Test
  public void handle_GetOperationWithIndexGiven_ShouldCallQuery() { // 测试方法：验证处理带索引的Get操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建索引键
    Get get = // 创建Get操作
        Get.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .indexKey(indexKey) // 设置索引键
            .build(); // 构建Get对象
    String expectedKeyCondition = // 预期的键条件表达式
        DynamoOperation.COLUMN_NAME_ALIAS + "0 = " + DynamoOperation.VALUE_ALIAS + "0"; // 使用列名别名和值别名构建条件
    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.VALUE_ALIAS + "0", AttributeValue.builder().s(ANY_TEXT_3).build()); // 使用值别名和文本值构建AttributeValue

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 验证处理Get操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedKeyCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void handle_GetOperationDynamoDbExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证Get操作抛出DynamoDbException时是否转换为ExecutionException
    // Arrange
    DynamoDbException toThrow = mock(DynamoDbException.class); // 创建模拟的DynamoDbException
    doThrow(toThrow).when(client).getItem(any(GetItemRequest.class)); // 模拟client.getItem方法抛出DynamoDbException

    Get get = prepareGet(); // 准备Get操作

    // Act Assert
    assertThatThrownBy(() -> handler.handle(get)) // 验证处理Get操作时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(toThrow); // 验证异常原因是DynamoDbException
  }

  @Test
  public void handle_ScanOperationGiven_ShouldCallQuery() { // 测试方法：验证处理Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表
    Scan scan = prepareScan(); // 准备Scan操作
    String expectedKeyCondition = // 预期的键条件表达式
        DynamoOperation.PARTITION_KEY + " = " + DynamoOperation.PARTITION_KEY_ALIAS; // 使用分区键和别名构建条件
    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键
    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedKeyCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void handle_ScanOperationWithIndexGiven_ShouldCallQuery() { // 测试方法：验证处理带索引的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建索引键
    Scan scan = // 创建Scan操作
        Scan.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .indexKey(indexKey) // 设置索引键
            .build(); // 构建Scan对象
    String expectedKeyCondition = // 预期的键条件表达式
        DynamoOperation.COLUMN_NAME_ALIAS + "0 = " + DynamoOperation.VALUE_ALIAS + "0"; // 使用列名别名和值别名构建条件
    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.VALUE_ALIAS + "0", AttributeValue.builder().s(ANY_TEXT_3).build()); // 使用值别名和文本值构建AttributeValue

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedKeyCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void handle_ScanOperationWithIndexGiven_WithProjections_ShouldCallQuery() { // 测试方法：验证处理带索引和投影的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建索引键
    Scan scan = // 创建Scan操作
        Scan.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .indexKey(indexKey) // 设置索引键
            .projection(ANY_NAME_1) // 添加投影列1
            .projection(ANY_NAME_2) // 添加投影列2
            .build(); // 构建Scan对象
    String expectedKeyCondition = // 预期的键条件表达式
        DynamoOperation.COLUMN_NAME_ALIAS + "0 = " + DynamoOperation.VALUE_ALIAS + "0"; // 使用列名别名和值别名构建条件
    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.VALUE_ALIAS + "0", AttributeValue.builder().s(ANY_TEXT_3).build()); // 使用值别名和文本值构建AttributeValue
    Map<String, String> expectedExpressionAttributeNames = new HashMap<>(); // 预期的表达式属性名称映射
    expectedExpressionAttributeNames.put(DynamoOperation.COLUMN_NAME_ALIAS + "0", ANY_NAME_3); // 映射列名别名0到ANY_NAME_3
    expectedExpressionAttributeNames.put(DynamoOperation.COLUMN_NAME_ALIAS + "1", ANY_NAME_1); // 映射列名别名1到ANY_NAME_1
    expectedExpressionAttributeNames.put(DynamoOperation.COLUMN_NAME_ALIAS + "2", ANY_NAME_2); // 映射列名别名2到ANY_NAME_2

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedKeyCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.expressionAttributeNames()) // 验证表达式属性名称
        .isEqualTo(expectedExpressionAttributeNames); // 与预期相等
    assertThat(actualRequest.projectionExpression()) // 验证投影表达式
        .isEqualTo( // 与预期相等
            DynamoOperation.COLUMN_NAME_ALIAS + "1," + DynamoOperation.COLUMN_NAME_ALIAS + "2"); // 使用列名别名1和2构建投影表达式
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void handle_ScanOperationCosmosExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证Scan操作抛出DynamoDbException时是否转换为ExecutionException
    // Arrange
    DynamoDbException toThrow = mock(DynamoDbException.class); // 创建模拟的DynamoDbException
    doThrow(toThrow).when(client).query(any(QueryRequest.class)); // 模拟client.query方法抛出DynamoDbException

    Scan scan = prepareScan(); // 准备Scan操作

    // Act Assert
    assertThatThrownBy(() -> handler.handle(scan)) // 验证处理Scan操作时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的是ExecutionException
        .hasCause(toThrow); // 验证异常原因是DynamoDbException
  }

  @Test
  public void
      handle_ScanOperationWithSingleClusteringKeyRangeInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性单聚类键范围的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置起始聚类键，包含边界
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), true) // 设置结束聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的键构建AttributeValue
            .build());
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_3), metadata.getClusteringOrders()))) // 使用结束聚类键别名和编码后的键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithSingleClusteringKeyRangeExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性单聚类键范围的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置起始聚类键，排除边界
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), false) // 设置结束聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestPreviousBytes( // 获取最近的上一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithSingleStartClusteringKeyInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性单起始聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置起始聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " >= " // 大于等于
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS; // 起始聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithSingleStartClusteringKeyExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性单起始聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置起始聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " > " // 大于
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS; // 起始聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithSingleEndClusteringKeyInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性单结束聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置结束聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " <= " // 小于等于
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用结束聚类键别名和编码后的键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithSingleEndClusteringKeyExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性单结束聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置结束聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " < " // 小于
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用结束聚类键别名和编码后的键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleClusteringKeysRangeInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性完整多聚类键范围的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), true) // 设置起始多聚类键，包含边界
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4), true) // 设置结束多聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                            metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的多键构建AttributeValue
            .build());
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4),
                            metadata.getClusteringOrders()))) // 使用结束聚类键别名和编码后的多键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleClusteringKeysRangeInclusivelyWithClusteringOrder_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性完整多聚类键范围和聚类顺序的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Order.ASC); // 模拟ANY_NAME_2的聚类顺序为升序
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // 模拟ANY_NAME_3的聚类顺序为降序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.DESC)); // 返回ANY_NAME_2为升序，ANY_NAME_3为降序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), true) // 设置起始多聚类键，包含边界
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4), true) // 设置结束多聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，注意由于ANY_NAME_3是降序，起始值和结束值需要交换
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4),
                            metadata.getClusteringOrders()))) // 使用ANY_TEXT_4作为起始值（因为降序）
            .build());
    expectedBindMap.put( // 放入绑定参数，注意由于ANY_NAME_3是降序，起始值和结束值需要交换
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                            metadata.getClusteringOrders()))) // 使用ANY_TEXT_3作为结束值（因为降序）
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleClusteringKeysRangeExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性完整多聚类键范围的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), false) // 设置起始多聚类键，排除边界
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4), false) // 设置结束多聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestPreviousBytes( // 获取最近的上一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleClusteringKeysRangeExclusivelyWithClusteringOrder_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性完整多聚类键范围和聚类顺序的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Order.ASC); // 模拟ANY_NAME_2的聚类顺序为升序
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // 模拟ANY_NAME_3的聚类顺序为降序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.DESC)); // 返回ANY_NAME_2为升序，ANY_NAME_3为降序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), false) // 设置起始多聚类键，排除边界
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4), false) // 设置结束多聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，注意由于ANY_NAME_3是降序，起始值和结束值需要交换
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());
    expectedBindMap.put( // 放入绑定参数，注意由于ANY_NAME_3是降序，起始值和结束值需要交换
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestPreviousBytes( // 获取最近的上一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithPartialMultipleClusteringKeysRangeInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性部分多聚类键范围的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置起始部分聚类键，包含边界
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), true) // 设置结束部分聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的部分键构建AttributeValue
            .build());
    expectedBindMap.put( // 放入绑定参数，注意结束值需要使用下一个字节值来排除边界
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithPartialMultipleClusteringKeysRangeExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性部分多聚类键范围的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置起始部分聚类键，排除边界
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), false) // 设置结束部分聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_3), metadata.getClusteringOrders()))) // 使用结束聚类键别名和编码后的部分键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleStartClusteringKeysInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性完整多起始聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), true) // 设置起始多聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                            metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的多键构建AttributeValue
            .build());
    expectedBindMap.put( // 放入绑定参数，结束值使用下一个字节值来表示没有结束限制
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，表示没有结束限制
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleStartClusteringKeysInclusivelyWithClusteringOrder_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性完整多起始聚类键和聚类顺序的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Order.ASC); // 模拟ANY_NAME_2的聚类顺序为升序
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // 模拟ANY_NAME_3的聚类顺序为降序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.DESC)); // 返回ANY_NAME_2为升序，ANY_NAME_3为降序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), true) // 设置起始多聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，注意由于ANY_NAME_3是降序，起始值只使用第一个聚类键
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 只使用ANY_NAME_2构建起始值
            .build());
    expectedBindMap.put( // 放入绑定参数，结束值使用完整的多键
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                            metadata.getClusteringOrders()))) // 使用完整的多键构建结束值
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleStartClusteringKeysExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性完整多起始聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), false) // 设置起始多聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());
    expectedBindMap.put( // 放入绑定参数，结束值使用下一个字节值来表示没有结束限制
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，表示没有结束限制
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleStartClusteringKeysExclusivelyWithClusteringOrder_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性完整多起始聚类键和聚类顺序的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Order.ASC); // 模拟ANY_NAME_2的聚类顺序为升序
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // 模拟ANY_NAME_3的聚类顺序为降序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.DESC)); // 返回ANY_NAME_2为升序，ANY_NAME_3为降序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), false) // 设置起始多聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，注意由于ANY_NAME_3是降序，起始值只使用第一个聚类键
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 只使用ANY_NAME_2构建起始值
            .build());
    expectedBindMap.put( // 放入绑定参数，结束值使用最近的上一个字节值
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestPreviousBytes( // 获取最近的上一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithPartialMultipleStartClusteringKeysInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性部分多起始聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置起始部分聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " >= " // 大于等于
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS; // 起始聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的部分键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithPartialMultipleStartClusteringKeysExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性部分多起始聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置起始部分聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " >= " // 大于等于
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS; // 起始聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleEndClusteringKeysInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性完整多结束聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), true) // 设置结束多聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，起始值使用第一个聚类键
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 只使用ANY_NAME_2构建起始值
            .build());
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                            metadata.getClusteringOrders()))) // 使用结束聚类键别名和编码后的多键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleEndClusteringKeysInclusivelyWithClusteringOrder_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性完整多结束聚类键和聚类顺序的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Order.ASC); // 模拟ANY_NAME_2的聚类顺序为升序
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // 模拟ANY_NAME_3的聚类顺序为降序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.DESC)); // 返回ANY_NAME_2为升序，ANY_NAME_3为降序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), true) // 设置结束多聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，起始值使用完整的多键
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                            metadata.getClusteringOrders()))) // 使用完整的多键构建起始值
            .build());
    expectedBindMap.put( // 放入绑定参数，结束值使用下一个字节值来表示没有结束限制
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，表示没有结束限制
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleEndClusteringKeysExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性完整多结束聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), false) // 设置结束多聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，起始值使用第一个聚类键
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 只使用ANY_NAME_2构建起始值
            .build());
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestPreviousBytes( // 获取最近的上一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithFullMultipleEndClusteringKeysExclusivelyWithClusteringOrder_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性完整多结束聚类键和聚类顺序的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Order.ASC); // 模拟ANY_NAME_2的聚类顺序为升序
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // 模拟ANY_NAME_3的聚类顺序为降序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.DESC)); // 返回ANY_NAME_2为升序，ANY_NAME_3为降序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3), false) // 设置结束多聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // 在...之间
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // 和
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，起始值使用完整的多键
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值
                            new KeyBytesEncoder()
                                .encode(
                                    Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());
    expectedBindMap.put( // 放入绑定参数，结束值使用下一个字节值来表示没有结束限制
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，表示没有结束限制
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithPartialMultipleEndClusteringKeysInclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带包含性部分多结束聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置结束部分聚类键，包含边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " < " // 小于
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数，结束值使用下一个字节值来排除边界
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    BytesUtils.getClosestNextBytes( // 获取最近的下一个字节值，用于排除边界
                            new KeyBytesEncoder()
                                .encode(
                                    Key.ofText(ANY_NAME_2, ANY_TEXT_2),
                                    metadata.getClusteringOrders()))
                        .get()))
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void
      handle_ScanOperationWithPartialMultipleEndClusteringKeysExclusively_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证处理带排除性部分多结束聚类键的Scan操作时是否正确调用Query
    // Arrange
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合
    when(metadata.getClusteringKeyNames()) // 模拟获取聚类键名称的方法
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3))); // 返回包含ANY_NAME_2和ANY_NAME_3的集合
    when(metadata.getClusteringOrder(any())) // 模拟获取聚类顺序的方法
        .thenReturn(Order.ASC); // 返回升序
    when(metadata.getClusteringOrders()) // 模拟获取所有聚类键顺序的方法
        .thenReturn(ImmutableMap.of(ANY_NAME_2, Order.ASC, ANY_NAME_3, Order.ASC)); // 返回ANY_NAME_2和ANY_NAME_3都为升序的映射

    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置结束部分聚类键，排除边界
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " < " // 小于
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS; // 结束聚类键别名

    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键

    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.END_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用结束聚类键别名和编码后的部分键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void handle_ScanOperationWithOrderingAndLimit_ShouldCallQueryWithProperRequest() { // 测试方法：验证处理带排序和限制的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .ordering(Scan.Ordering.asc(ANY_NAME_2)) // 设置ANY_NAME_2为升序排序
            .limit(ANY_LIMIT) // 设置限制数量
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " >= " // 大于等于
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS; // 起始聚类键别名
    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键
    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.scanIndexForward()).isNull(); // 验证扫描索引方向为空（不改变默认排序）
    assertThat(actualRequest.limit()).isEqualTo(FETCH_SIZE); // 验证限制数量与FETCH_SIZE相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void handle_ScanOperationWithMultipleOrderings_ShouldCallQueryWithProperRequest() { // 测试方法：验证处理带多重排序的Scan操作时是否正确调用Query
    // Arrange
    when(client.query(any(QueryRequest.class))).thenReturn(queryResponse); // 模拟client.query方法返回queryResponse
    when(queryResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scan = // 创建Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建构建器
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .ordering(Scan.Ordering.asc(ANY_NAME_2)) // 设置ANY_NAME_2为升序排序
            .ordering(Scan.Ordering.desc(ANY_NAME_3)) // 设置ANY_NAME_3为降序排序
            .limit(ANY_LIMIT) // 设置限制数量
            .build(); // 构建Scan对象

    String expectedCondition = // 预期的条件表达式
        DynamoOperation.PARTITION_KEY // 分区键
            + " = " // 等于
            + DynamoOperation.PARTITION_KEY_ALIAS // 分区键别名
            + " AND " // 并且
            + DynamoOperation.CLUSTERING_KEY // 聚类键
            + " >= " // 大于等于
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS; // 起始聚类键别名
    DynamoOperation dynamoOperation = new DynamoOperation(scan, metadata); // 创建DynamoOperation对象
    ByteBuffer partitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键
    Map<String, AttributeValue> expectedBindMap = new HashMap<>(); // 预期的绑定参数映射
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.PARTITION_KEY_ALIAS,
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(partitionKey)).build()); // 使用分区键别名和字节缓冲区构建AttributeValue
    expectedBindMap.put( // 放入绑定参数
        DynamoOperation.START_CLUSTERING_KEY_ALIAS,
        AttributeValue.builder()
            .b(
                SdkBytes.fromByteBuffer(
                    new KeyBytesEncoder()
                        .encode(
                            Key.ofText(ANY_NAME_2, ANY_TEXT_2), metadata.getClusteringOrders()))) // 使用起始聚类键别名和编码后的键构建AttributeValue
            .build());

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 验证处理Scan操作时不抛出异常

    // Assert
    ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class); // 创建参数捕获器，用于捕获QueryRequest
    verify(client).query(captor.capture()); // 验证client.query方法被调用，并捕获请求参数
    QueryRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.keyConditionExpression()).isEqualTo(expectedCondition); // 验证键条件表达式与预期相等
    assertThat(actualRequest.expressionAttributeValues()).isEqualTo(expectedBindMap); // 验证表达式属性值与预期相等
    assertThat(actualRequest.scanIndexForward()).isNull(); // 验证扫描索引方向为空（不改变默认排序）
    assertThat(actualRequest.limit()).isEqualTo(FETCH_SIZE); // 验证限制数量与FETCH_SIZE相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void prepare_ScanAllOperationWithLimit_ShouldPrepareProperQuery() { // 测试方法：验证处理带限制的ScanAll操作时是否正确准备Query
    // Arrange
    when(client.scan(any(ScanRequest.class))).thenReturn(scanResponse); // 模拟client.scan方法返回scanResponse
    when(scanResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scanAll = Scan.newBuilder(prepareScanAll()).limit(ANY_LIMIT).build(); // 创建带限制的ScanAll操作

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 验证处理ScanAll操作时不抛出异常

    // Assert
    ArgumentCaptor<ScanRequest> captor = ArgumentCaptor.forClass(ScanRequest.class); // 创建参数捕获器，用于捕获ScanRequest
    verify(client).scan(captor.capture()); // 验证client.scan方法被调用，并捕获请求参数
    ScanRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.limit()).isEqualTo(FETCH_SIZE); // 验证限制数量与FETCH_SIZE相等
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void prepare_ScanAllOperationWithoutLimit_ShouldPrepareProperQuery() { // 测试方法：验证处理不带限制的ScanAll操作时是否正确准备Query
    // Arrange
    when(client.scan(any(ScanRequest.class))).thenReturn(scanResponse); // 模拟client.scan方法返回scanResponse
    when(scanResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scanAll = prepareScanAll(); // 准备ScanAll操作

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 验证处理ScanAll操作时不抛出异常

    // Assert
    ArgumentCaptor<ScanRequest> captor = ArgumentCaptor.forClass(ScanRequest.class); // 创建参数捕获器，用于捕获ScanRequest
    verify(client).scan(captor.capture()); // 验证client.scan方法被调用，并捕获请求参数
    ScanRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.limit()).isEqualTo(FETCH_SIZE); // 验证限制数量与FETCH_SIZE相等（即使ScanAll操作没有指定限制，也会使用FETCH_SIZE）
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }

  @Test
  public void prepare_ScanAllOperationWithProjectedColumns_ShouldPrepareProperQuery() { // 测试方法：验证处理带投影列的ScanAll操作时是否正确准备Query
    // Arrange
    when(client.scan(any(ScanRequest.class))).thenReturn(scanResponse); // 模拟client.scan方法返回scanResponse
    when(scanResponse.items()).thenReturn(Collections.singletonList(new HashMap<>())); // 模拟返回包含空HashMap的列表

    Scan scanAll = // 创建带投影列的ScanAll操作
        Scan.newBuilder(prepareScanAll()) // 基于prepareScanAll创建构建器
            .projection(ANY_NAME_1) // 添加投影列1
            .projection(ANY_NAME_2) // 添加投影列2
            .build(); // 构建ScanAll对象

    Map<String, String> expectedExpressionAttributeNames = new HashMap<>(); // 预期的表达式属性名称映射
    expectedExpressionAttributeNames.put(DynamoOperation.COLUMN_NAME_ALIAS + "0", ANY_NAME_1); // 映射列名别名0到ANY_NAME_1
    expectedExpressionAttributeNames.put(DynamoOperation.COLUMN_NAME_ALIAS + "1", ANY_NAME_2); // 映射列名别名1到ANY_NAME_2

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 验证处理ScanAll操作时不抛出异常

    // Assert
    ArgumentCaptor<ScanRequest> captor = ArgumentCaptor.forClass(ScanRequest.class); // 创建参数捕获器，用于捕获ScanRequest
    verify(client).scan(captor.capture()); // 验证client.scan方法被调用，并捕获请求参数
    ScanRequest actualRequest = captor.getValue(); // 获取实际请求
    assertThat(actualRequest.expressionAttributeNames()) // 验证表达式属性名称
        .isEqualTo(expectedExpressionAttributeNames); // 与预期相等
    assertThat(actualRequest.projectionExpression()) // 验证投影表达式
        .isEqualTo( // 与预期相等
            DynamoOperation.COLUMN_NAME_ALIAS + "0," + DynamoOperation.COLUMN_NAME_ALIAS + "1"); // 使用列名别名0和1构建投影表达式
    assertThat(actualRequest.tableName()).isEqualTo(getFullTableName()); // 验证表名与完整表名相等
  }
}