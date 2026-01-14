package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.azure.cosmos.CosmosClient;
import com.azure.cosmos.CosmosContainer;
import com.azure.cosmos.CosmosDatabase;
import com.azure.cosmos.CosmosException;
import com.azure.cosmos.models.CosmosItemResponse;
import com.azure.cosmos.models.CosmosQueryRequestOptions;
import com.azure.cosmos.models.FeedResponse;
import com.azure.cosmos.models.PartitionKey;
import com.azure.cosmos.util.CosmosPagedIterable;
import com.scalar.db.api.Get;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class SelectStatementHandlerTest { // SelectStatementHandler的单元测试类，用于测试Cosmos DB的SELECT语句处理逻辑，包括Get和Scan操作的各种场景
  private static final int FETCH_SIZE = 10; // 测试用的批量获取大小常量
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名1常量
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名2常量
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名3常量
  private static final String ANY_NAME_4 = "name4"; // 测试用的列名4常量
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值1常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值2常量
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值3常量
  private static final String ANY_TEXT_4 = "text4"; // 测试用的文本值4常量
  private static final int ANY_LIMIT = 100; // 测试用的限制数量常量

  private SelectStatementHandler handler; // 被测试的SelectStatementHandler实例
  private String id; // 用于存储Cosmos DB记录的ID
  private PartitionKey cosmosPartitionKey; // 用于存储Cosmos DB的分区键
  @Mock private CosmosClient client; // Mock的Cosmos客户端
  @Mock private CosmosDatabase database; // Mock的Cosmos数据库
  @Mock private CosmosContainer container; // Mock的Cosmos容器
  @Mock private TableMetadataManager metadataManager; // Mock的表元数据管理器
  @Mock private TableMetadata metadata; // Mock的表元数据
  @Mock private CosmosItemResponse<Record> response; // Mock的Cosmos单项响应
  @Mock private CosmosPagedIterable<Record> responseIterable; // Mock的Cosmos分页可迭代对象
  @Mock private Iterable<FeedResponse<Record>> pagesIterable; // Mock的分页响应可迭代对象
  @Mock private Iterator<FeedResponse<Record>> pagesIterator; // Mock的分页响应迭代器

  @Captor ArgumentCaptor<CosmosQueryRequestOptions> cosmosQueryRequestOptionsCaptor; // 用于捕获Cosmos查询请求选项的参数捕获器

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化Mock对象和测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有带有@Mock和@Captor注解的字段

    handler = new SelectStatementHandler(client, metadataManager, FETCH_SIZE); // 创建SelectStatementHandler实例，传入Mock的客户端、元数据管理器和获取大小
    when(client.getDatabase(anyString())).thenReturn(database); // Mock客户端的getDatabase方法，返回Mock的数据库
    when(database.getContainer(anyString())).thenReturn(container); // Mock数据库的getContainer方法，返回Mock的容器

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // Mock元数据管理器的getTableMetadata方法，返回Mock的元数据
    when(metadata.getPartitionKeyNames()) // Mock元数据的getPartitionKeyNames方法，返回包含ANY_NAME_1的集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1)));
    when(metadata.getClusteringKeyNames()) // Mock元数据的getClusteringKeyNames方法，返回包含ANY_NAME_2的集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2)));
    when(metadata.getSecondaryIndexNames()) // Mock元数据的getSecondaryIndexNames方法，返回包含ANY_NAME_3的集合
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_3)));
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Order.ASC); // Mock元数据的getClusteringOrder方法，返回升序
  }

  private Get prepareGet() { // 辅助方法，用于创建一个测试用的Get操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1和ANY_TEXT_1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2和ANY_TEXT_2
    id = ANY_TEXT_1 + ":" + ANY_TEXT_2; // 构造Cosmos DB记录的ID，格式为"partitionKey:clusteringKey"
    cosmosPartitionKey = new PartitionKey(ANY_TEXT_1); // 创建Cosmos DB的分区键对象
    return Get.newBuilder() // 使用建造者模式创建Get操作
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get操作对象
  }

  private Scan prepareScan() { // 辅助方法，用于创建一个测试用的Scan操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1和ANY_TEXT_1
    cosmosPartitionKey = new PartitionKey(ANY_TEXT_1); // 创建Cosmos DB的分区键对象
    return Scan.newBuilder() // 使用建造者模式创建Scan操作
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 构建Scan操作对象
  }

  private Scan prepareScanAll() { // 辅助方法，用于创建一个扫描所有记录的Scan操作对象
    return Scan.newBuilder().namespace(ANY_NAMESPACE_NAME).table(ANY_TABLE_NAME).all().build(); // 创建扫描整个表的Scan操作
  }

  @Test
  public void handle_GetOperationGiven_ShouldCallReadItem() { // 测试方法：验证处理Get操作时正确调用readItem方法
    // Arrange
    when(container.readItem(anyString(), any(PartitionKey.class), eq(Record.class))) // Mock容器的readItem方法
        .thenReturn(response); // 返回Mock的响应对象
    Record expected = new Record(); // 创建一个预期的记录对象
    when(response.getItem()).thenReturn(expected); // Mock响应的getItem方法，返回预期记录
    Get get = prepareGet(); // 准备一个Get操作对象

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container).readItem(id, cosmosPartitionKey, Record.class); // 验证容器的readItem方法被正确调用，参数为id、分区键和Record类
  }

  @Test
  public void handle_GetOperationWithIndexGiven_ShouldCallQueryItems() { // 测试方法：验证使用索引的Get操作正确调用queryItems方法
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建索引键，使用ANY_NAME_3和ANY_TEXT_3
    Get get = // 使用建造者模式创建Get操作
        Get.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(indexKey) // 设置索引键作为分区键
            .build(); // 构建Get操作对象
    String query = // 构造预期的SQL查询语句
        "select * from Record r where r.values[\"" + ANY_NAME_3 + "\"]" + " = '" + ANY_TEXT_3 + "'";

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_CosmosExceptionWithNotFound_ShouldReturnEmptyScanner() throws Exception { // 测试方法：验证当Cosmos返回NOT_FOUND异常时返回空扫描器
    // Arrange
    CosmosException toThrow = mock(CosmosException.class); // 创建一个Mock的Cosmos异常
    doThrow(toThrow) // Mock容器的readItem方法抛出异常
        .when(container)
        .readItem(anyString(), any(PartitionKey.class), eq(Record.class));
    when(toThrow.getStatusCode()).thenReturn(CosmosErrorCode.NOT_FOUND.get()); // Mock异常的状态码为NOT_FOUND

    Get get = prepareGet(); // 准备一个Get操作对象

    // Act Assert
    Scanner scanner = handler.handle(get); // 执行handler.handle方法获取扫描器

    // Assert
    assertThat(scanner.all()).isEmpty(); // 验证扫描器的所有结果为空
  }

  @Test
  public void handle_GetOperationCosmosExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证当Cosmos抛出异常时正确抛出ExecutionException
    // Arrange
    CosmosException toThrow = mock(CosmosException.class); // 创建一个Mock的Cosmos异常
    doThrow(toThrow) // Mock容器的readItem方法抛出异常
        .when(container)
        .readItem(anyString(), any(PartitionKey.class), eq(Record.class));

    Get get = prepareGet(); // 准备一个Get操作对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(get)) // 验证执行handler.handle方法时抛出异常
        .isInstanceOf(ExecutionException.class) // 异常类型为ExecutionException
        .hasCause(toThrow); // 异常原因包含Cosmos异常
  }

  @Test
  public void handle_ScanOperationGiven_ShouldCallQueryItems() { // 测试方法：验证处理Scan操作时正确调用queryItems方法
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = prepareScan(); // 准备一个Scan操作对象
    String query = // 构造预期的SQL查询语句，包含分区键条件和排序
        "select * from Record r where r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' order by r.concatenatedPartitionKey asc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] asc";

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanOperationWithIndexGiven_ShouldCallQueryItems() { // 测试方法：验证使用索引的Scan操作正确调用queryItems方法
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建索引键，使用ANY_NAME_3和ANY_TEXT_3
    Scan scan = // 使用建造者模式创建Scan操作
        Scan.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(indexKey) // 设置索引键作为分区键
            .build(); // 构建Scan操作对象
    String query = // 构造预期的SQL查询语句，使用索引条件
        "select * from Record r where r.values[\"" + ANY_NAME_3 + "\"]" + " = '" + ANY_TEXT_3 + "'";

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanOperationCosmosExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证当Scan操作抛出Cosmos异常时正确抛出ExecutionException
    // Arrange
    CosmosException toThrow = mock(CosmosException.class); // 创建一个Mock的Cosmos异常
    doThrow(toThrow) // Mock容器的queryItems方法抛出异常
        .when(container)
        .queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class));

    Scan scan = prepareScan(); // 准备一个Scan操作对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(scan)) // 验证执行handler.handle方法时抛出异常
        .isInstanceOf(ExecutionException.class) // 异常类型为ExecutionException
        .hasCause(toThrow); // 异常原因包含Cosmos异常
  }

  @Test
  public void handle_ScanOperationWithSingleClusteringKey_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有单个聚类键的Scan操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3)) // 设置结束聚类键
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，包含分区键条件和聚类键范围条件
        "select * from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] >= '"
            + ANY_TEXT_2
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] <= '"
            + ANY_TEXT_3
            + "') order by r.concatenatedPartitionKey asc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] asc";

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanOperationWithMultipleClusteringKeys_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有多个聚类键的Scan操作正确生成查询语句
    // Arrange
    when(metadata.getClusteringKeyNames()) // Mock元数据的getClusteringKeyNames方法，返回两个聚类键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3)));
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // Mock元数据的getClusteringOrder方法，ANY_NAME_3为降序

    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_3)) // 设置起始聚类键，包含两个键
            .end(Key.of(ANY_NAME_2, ANY_TEXT_2, ANY_NAME_3, ANY_TEXT_4)) // 设置结束聚类键，包含两个键
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，包含分区键条件和多个聚类键范围条件
        "select * from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] = '"
            + ANY_TEXT_2
            + "' and r.clusteringKey[\""
            + ANY_NAME_3
            + "\"] >= '"
            + ANY_TEXT_3
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] = '"
            + ANY_TEXT_2
            + "' and r.clusteringKey[\""
            + ANY_NAME_3
            + "\"] <= '"
            + ANY_TEXT_4
            + "') order by r.concatenatedPartitionKey asc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] asc, r.clusteringKey[\""
            + ANY_NAME_3
            + "\"] desc";

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanOperationWithNeitherInclusive_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证Scan操作中起始和结束都不包含边界时正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置起始聚类键，不包含边界
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), false) // 设置结束聚类键，不包含边界
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，使用大于和小于运算符
        "select * from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] > '"
            + ANY_TEXT_2
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] < '"
            + ANY_TEXT_3
            + "') order by r.concatenatedPartitionKey asc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] asc";

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanOperationWithOrderingAndLimit_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有排序和限制的Scan操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .ordering(Scan.Ordering.asc(ANY_NAME_2)) // 设置升序排序
            .limit(ANY_LIMIT) // 设置限制数量
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，包含排序和限制子句
        "select * from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] >= '"
            + ANY_TEXT_2
            + "') order by r.concatenatedPartitionKey asc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] asc offset 0 limit "
            + ANY_LIMIT;

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanOperationWithReversedOrderingAndLimit_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有反向排序和限制的Scan操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .ordering(Scan.Ordering.desc(ANY_NAME_2)) // 设置降序排序
            .limit(ANY_LIMIT) // 设置限制数量
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，包含降序排序和限制子句
        "select * from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] >= '"
            + ANY_TEXT_2
            + "') order by r.concatenatedPartitionKey desc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] desc offset 0 limit "
            + ANY_LIMIT;

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanOperationWithMultipleOrderingsAndLimit_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有多个排序和限制的Scan操作正确生成查询语句
    // Arrange
    when(metadata.getClusteringKeyNames()) // Mock元数据的getClusteringKeyNames方法，返回两个聚类键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3)));
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // Mock元数据的getClusteringOrder方法，ANY_NAME_3为降序

    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .ordering(Scan.Ordering.asc(ANY_NAME_2)) // 设置ANY_NAME_2升序排序
            .ordering(Scan.Ordering.desc(ANY_NAME_3)) // 设置ANY_NAME_3降序排序
            .limit(ANY_LIMIT) // 设置限制数量
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，包含多个排序和限制子句
        "select * from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] >= '"
            + ANY_TEXT_2
            + "') order by r.concatenatedPartitionKey asc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] asc, r.clusteringKey[\""
            + ANY_NAME_3
            + "\"] desc offset 0 limit "
            + ANY_LIMIT;

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanOperationWithMultipleReversedOrderingsAndLimit_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有多个反向排序和限制的Scan操作正确生成查询语句
    // Arrange
    when(metadata.getClusteringKeyNames()) // Mock元数据的getClusteringKeyNames方法，返回两个聚类键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_2, ANY_NAME_3)));
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.DESC); // Mock元数据的getClusteringOrder方法，ANY_NAME_3为降序

    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .ordering(Scan.Ordering.desc(ANY_NAME_2)) // 设置ANY_NAME_2降序排序
            .ordering(Scan.Ordering.asc(ANY_NAME_3)) // 设置ANY_NAME_3升序排序
            .limit(ANY_LIMIT) // 设置限制数量
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，包含多个排序和限制子句
        "select * from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] >= '"
            + ANY_TEXT_2
            + "') order by r.concatenatedPartitionKey desc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] desc, r.clusteringKey[\""
            + ANY_NAME_3
            + "\"] asc offset 0 limit "
            + ANY_LIMIT;

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanAllOperationWithLimit_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有限制的ScanAll操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Scan scanAll = Scan.newBuilder(prepareScanAll()).limit(ANY_LIMIT).build(); // 创建带有限制的ScanAll操作

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = "select * from Record r offset 0 limit " + ANY_LIMIT; // 构造预期的SQL查询语句
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanAllOperationWithoutLimit_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证不带限制的ScanAll操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Scan scanAll = prepareScanAll(); // 准备一个ScanAll操作对象

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = "select * from Record r"; // 构造预期的SQL查询语句，简单的全表扫描
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_GetOperationWithProjectedColumns_ShouldCallQueryItemsWithProjectedColumns() { // 测试方法：验证带有列投影的Get操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Get get = Get.newBuilder(prepareGet()).projections(ANY_NAME_3, ANY_NAME_4).build(); // 创建带有列投影的Get操作

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = // 构造预期的SQL查询语句，只选择指定的列
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name3\":r.values[\"name3\"],\"name4\":r.values[\"name4\"]} as values "
            + "from Record r "
            + "where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.id = '"
            + ANY_TEXT_1
            + ":"
            + ANY_TEXT_2
            + "')";
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_GetOperationWithPrimaryKeyProjected_ShouldCallQueryItemsWithOnlyProjectedPrimaryKey() { // 测试方法：验证只投影主键的Get操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Get get = Get.newBuilder(prepareGet()).projections(ANY_NAME_1, ANY_NAME_2).build(); // 创建只投影主键的Get操作

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = // 构造预期的SQL查询语句，只选择主键列
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name1\":r.partitionKey[\"name1\"]} as partitionKey, "
            + "{\"name2\":r.clusteringKey[\"name2\"]} as clusteringKey "
            + "from Record r "
            + "where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.id = '"
            + ANY_TEXT_1
            + ":"
            + ANY_TEXT_2
            + "')";
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_GetOperationWithIndexGivenAndProjections_ShouldCallQueryItems() { // 测试方法：验证使用索引且带有列投影的Get操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建索引键，使用ANY_NAME_3和ANY_TEXT_3
    Get get = // 使用建造者模式创建Get操作
        Get.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(indexKey) // 设置索引键作为分区键
            .projections(ANY_NAME_3, ANY_NAME_4) // 设置列投影
            .build(); // 构建Get操作对象
    String query = // 构造预期的SQL查询语句，使用索引条件和列投影
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name3\":r.values[\"name3\"],\"name4\":r.values[\"name4\"]} as values "
            + "from Record r where r.values[\""
            + ANY_NAME_3
            + "\"]"
            + " = '"
            + ANY_TEXT_3
            + "'";

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanAllOperationWithProjectedColumns_ShouldCallQueryItemsWithProjectedColumns() { // 测试方法：验证带有列投影的ScanAll操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Scan scanAll = Scan.newBuilder(prepareScanAll()).projections(ANY_NAME_3, ANY_NAME_4).build(); // 创建带有列投影的ScanAll操作

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = // 构造预期的SQL查询语句，只选择指定的列
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name3\":r.values[\"name3\"],\"name4\":r.values[\"name4\"]} as values "
            + "from Record r";
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanAllOperationWithPrimaryKeyProjected_ShouldCallQueryItemsWithOnlyProjectedPrimaryKey() { // 测试方法：验证只投影主键的ScanAll操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Scan scanAll = Scan.newBuilder(prepareScanAll()).projections(ANY_NAME_1, ANY_NAME_2).build(); // 创建只投影主键的ScanAll操作

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = // 构造预期的SQL查询语句，只选择主键列
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name1\":r.partitionKey[\"name1\"]} as partitionKey, "
            + "{\"name2\":r.clusteringKey[\"name2\"]} as clusteringKey "
            + "from Record r";
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanAllOperationWithPartitionKeyAndColumnProjected_ShouldProjectOnlyGivenColumns() { // 测试方法：验证投影分区键和普通列的ScanAll操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Scan scanAll = Scan.newBuilder(prepareScanAll()).projections(ANY_NAME_1, ANY_NAME_4).build(); // 创建投影分区键和普通列的ScanAll操作

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = // 构造预期的SQL查询语句，只选择分区键和普通列
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name1\":r.partitionKey[\"name1\"]} as partitionKey, "
            + "{\"name4\":r.values[\"name4\"]} as values "
            + "from Record r";
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanAllOperationWithClusteringKeyAndColumnProjected_ShouldProjectOnlyGivenColumns() { // 测试方法：验证投影聚类键和普通列的ScanAll操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Scan scanAll = Scan.newBuilder(prepareScanAll()).projections(ANY_NAME_2, ANY_NAME_4).build(); // 创建投影聚类键和普通列的ScanAll操作

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    String expectedQuery = // 构造预期的SQL查询语句，只选择聚类键和普通列
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name2\":r.clusteringKey[\"name2\"]} as clusteringKey, "
            + "{\"name4\":r.values[\"name4\"]} as values "
            + "from Record r";
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(expectedQuery), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void handle_ScanOperationWithIndexAndProjected_ShouldCallQueryItems() { // 测试方法：验证使用索引且带有列投影的Scan操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建索引键，使用ANY_NAME_3和ANY_TEXT_3
    Scan scan = // 使用建造者模式创建Scan操作
        Scan.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(indexKey) // 设置索引键作为分区键
            .projections(ANY_NAME_3, ANY_NAME_4) // 设置列投影
            .build(); // 构建Scan操作对象
    String query = // 构造预期的SQL查询语句，使用索引条件和列投影
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name3\":r.values[\"name3\"],\"name4\":r.values[\"name4\"]} as values "
            + "from Record r where r.values[\""
            + ANY_NAME_3
            + "\"]"
            + " = '"
            + ANY_TEXT_3
            + "'";

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanOperationWithOrderingAndLimitAndProjections_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有排序、限制和列投影的Scan操作正确生成查询语句
    // Arrange
    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法

    Scan scan = // 使用建造者模式创建Scan操作，基于prepareScan()
        Scan.newBuilder(prepareScan())
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .ordering(Scan.Ordering.asc(ANY_NAME_2)) // 设置升序排序
            .limit(ANY_LIMIT) // 设置限制数量
            .projections(ANY_NAME_3, ANY_NAME_4) // 设置列投影
            .build(); // 构建Scan操作对象

    String query = // 构造预期的SQL查询语句，包含排序、限制和列投影
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name3\":r.values[\"name3\"],\"name4\":r.values[\"name4\"]} as values "
            + "from Record r where (r.concatenatedPartitionKey = '"
            + ANY_TEXT_1
            + "' and r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] >= '"
            + ANY_TEXT_2
            + "') order by r.concatenatedPartitionKey asc, r.clusteringKey[\""
            + ANY_NAME_2
            + "\"] asc offset 0 limit "
            + ANY_LIMIT;

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanOperationWithProjectionsOnMultiplePartitionAndClusteringKeys_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证带有多个分区键和聚类键投影的Scan操作正确生成查询语句
    // Arrange
    when(metadata.getPartitionKeyNames()) // Mock元数据的getPartitionKeyNames方法，返回两个分区键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_2)));
    when(metadata.getClusteringKeyNames()) // Mock元数据的getClusteringKeyNames方法，返回两个聚类键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_3, ANY_NAME_4)));
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.ASC); // Mock元数据的getClusteringOrder方法，ANY_NAME_3为升序
    when(metadata.getClusteringOrder(ANY_NAME_4)).thenReturn(Order.DESC); // Mock元数据的getClusteringOrder方法，ANY_NAME_4为降序

    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Key partitionKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 创建包含两个键的分区键
    Scan scan = // 使用建造者模式创建Scan操作
        Scan.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(Arrays.asList(ANY_NAME_1, ANY_NAME_2, ANY_NAME_3, ANY_NAME_4)) // 设置所有键的列投影
            .build(); // 构建Scan操作对象
    cosmosPartitionKey = new PartitionKey(ANY_TEXT_1 + ":" + ANY_TEXT_2); // 创建Cosmos DB的分区键对象，连接两个文本值

    String query = // 构造预期的SQL查询语句，包含所有键的投影和排序
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name1\":r.partitionKey[\"name1\"],\"name2\":r.partitionKey[\"name2\"]} as partitionKey, "
            + "{\"name3\":r.clusteringKey[\"name3\"],\"name4\":r.clusteringKey[\"name4\"]} as clusteringKey "
            + "from Record r "
            + "where r.concatenatedPartitionKey = 'text1:text2' "
            + "order by r.concatenatedPartitionKey asc, r.clusteringKey[\"name3\"] asc, r.clusteringKey[\"name4\"] desc";

    // Act Assert
    assertThatCode(() -> handler.handle(scan)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_ScanAllOperationWithProjectionsOnMultiplePartitionAndClusteringKeys_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证ScanAll操作中带有多个分区键和聚类键投影时正确生成查询语句
    // Arrange
    when(metadata.getPartitionKeyNames()) // Mock元数据的getPartitionKeyNames方法，返回两个分区键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_2)));
    when(metadata.getClusteringKeyNames()) // Mock元数据的getClusteringKeyNames方法，返回两个聚类键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_3, ANY_NAME_4)));
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.ASC); // Mock元数据的getClusteringOrder方法，ANY_NAME_3为升序
    when(metadata.getClusteringOrder(ANY_NAME_4)).thenReturn(Order.DESC); // Mock元数据的getClusteringOrder方法，ANY_NAME_4为降序

    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Scan scanAll = // 使用建造者模式创建ScanAll操作
        Scan.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .all() // 设置扫描所有记录
            .projections(ANY_NAME_1, ANY_NAME_2, ANY_NAME_3, ANY_NAME_4) // 设置所有键的列投影
            .build(); // 构建ScanAll操作对象

    String query = // 构造预期的SQL查询语句，包含所有键的投影
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name1\":r.partitionKey[\"name1\"],\"name2\":r.partitionKey[\"name2\"]} as partitionKey, "
            + "{\"name3\":r.clusteringKey[\"name3\"],\"name4\":r.clusteringKey[\"name4\"]} as clusteringKey "
            + "from Record r";

    // Act Assert
    assertThatCode(() -> handler.handle(scanAll)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }

  @Test
  public void
      handle_GetOperationWithProjectionsOnMultiplePartitionAndClusteringKeys_ShouldCallQueryItemsWithProperQuery() { // 测试方法：验证Get操作中带有多个分区键和聚类键投影时正确生成查询语句
    // Arrange
    when(metadata.getPartitionKeyNames()) // Mock元数据的getPartitionKeyNames方法，返回两个分区键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_1, ANY_NAME_2)));
    when(metadata.getClusteringKeyNames()) // Mock元数据的getClusteringKeyNames方法，返回两个聚类键
        .thenReturn(new LinkedHashSet<>(Arrays.asList(ANY_NAME_3, ANY_NAME_4)));
    when(metadata.getClusteringOrder(ANY_NAME_3)).thenReturn(Order.ASC); // Mock元数据的getClusteringOrder方法，ANY_NAME_3为升序
    when(metadata.getClusteringOrder(ANY_NAME_4)).thenReturn(Order.DESC); // Mock元数据的getClusteringOrder方法，ANY_NAME_4为降序

    when(container.queryItems(anyString(), any(CosmosQueryRequestOptions.class), eq(Record.class))) // Mock容器的queryItems方法
        .thenReturn(responseIterable); // 返回Mock的分页可迭代对象
    when(responseIterable.iterableByPage(anyInt())).thenReturn(pagesIterable); // Mock分页可迭代对象的iterableByPage方法
    when(pagesIterable.iterator()).thenReturn(pagesIterator); // Mock分页可迭代对象的iterator方法
    Key partitionKey = Key.of(ANY_NAME_1, ANY_TEXT_1, ANY_NAME_2, ANY_TEXT_2); // 创建包含两个键的分区键
    Key clusteringKey = Key.of(ANY_NAME_3, ANY_TEXT_3, ANY_NAME_4, ANY_TEXT_4); // 创建包含两个键的聚类键
    Get get = // 使用建造者模式创建Get操作
        Get.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .projections(Arrays.asList(ANY_NAME_1, ANY_NAME_2, ANY_NAME_3, ANY_NAME_4)) // 设置所有键的列投影
            .build(); // 构建Get操作对象
    cosmosPartitionKey = new PartitionKey(ANY_TEXT_1 + ":" + ANY_TEXT_2); // 创建Cosmos DB的分区键对象，连接两个文本值

    String query = // 构造预期的SQL查询语句，包含所有键的投影和精确匹配条件
        "select r.id, "
            + "r.concatenatedPartitionKey, "
            + "{\"name1\":r.partitionKey[\"name1\"],\"name2\":r.partitionKey[\"name2\"]} as partitionKey, "
            + "{\"name3\":r.clusteringKey[\"name3\"],\"name4\":r.clusteringKey[\"name4\"]} as clusteringKey "
            + "from Record r "
            + "where (r.concatenatedPartitionKey = 'text1:text2' and r.id = 'text1:text2:text3:text4')";

    // Act Assert
    assertThatCode(() -> handler.handle(get)).doesNotThrowAnyException(); // 执行handler.handle方法并验证不抛出异常

    // Assert
    verify(container) // 验证容器的queryItems方法被正确调用
        .queryItems(eq(query), cosmosQueryRequestOptionsCaptor.capture(), eq(Record.class)); // 捕获查询请求选项
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getPartitionKey()) // 验证分区键
        .isEqualTo(cosmosPartitionKey); // 等于预期的分区键
    assertThat(cosmosQueryRequestOptionsCaptor.getValue().getMaxBufferedItemCount()) // 验证最大缓冲项数量
        .isEqualTo(FETCH_SIZE); // 等于FETCH_SIZE
    verify(responseIterable).iterableByPage(FETCH_SIZE); // 验证分页可迭代对象的iterableByPage方法被调用，参数为FETCH_SIZE
    verify(pagesIterable).iterator(); // 验证分页可迭代对象的iterator方法被调用
  }
}
