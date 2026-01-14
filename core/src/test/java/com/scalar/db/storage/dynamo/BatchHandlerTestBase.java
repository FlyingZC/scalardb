package com.scalar.db.storage.dynamo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import com.scalar.db.io.Key;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.CancellationReason;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;

public abstract class BatchHandlerTestBase { // BatchHandler的抽象测试基类，用于测试DynamoDB批处理操作的各种场景，包括异常处理、事务冲突、条件检查失败等
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 定义测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 定义测试用的第一个列名常量，通常用作分区键
  private static final String ANY_NAME_2 = "name2"; // 定义测试用的第二个列名常量，通常用作聚类键
  private static final String ANY_NAME_3 = "name3"; // 定义测试用的第三个列名常量
  private static final String ANY_NAME_4 = "name4"; // 定义测试用的第四个列名常量
  private static final String ANY_TEXT_1 = "text1"; // 定义测试用的第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 定义测试用的第二个文本值常量
  private static final int ANY_INT_1 = 1; // 定义测试用的第一个整数值常量
  private static final int ANY_INT_2 = 2; // 定义测试用的第二个整数值常量

  private BatchHandler handler; // 被测试的BatchHandler实例，用于处理DynamoDB的批写操作
  @Mock private DynamoDbClient client; // 模拟的DynamoDB客户端，用于测试时拦截和验证实际调用
  @Mock private TableMetadataManager metadataManager; // 模拟的表元数据管理器，用于提供表结构信息
  @Mock private TableMetadata metadata; // 模拟的表元数据对象，包含分区键、聚类键等结构信息

  @BeforeEach // 在每个测试方法执行前初始化测试环境
  public void setUp() throws Exception { // 设置测试方法，初始化Mock对象和被测试的handler
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，创建模拟对象

    handler = new BatchHandler(client, metadataManager, getNamespacePrefix()); // 创建BatchHandler实例，传入模拟的客户端、元数据管理器和命名空间前缀

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 模拟元数据管理器对任何操作都返回预设的元数据对象
    when(metadata.getPartitionKeyNames()) // 模拟元数据对象的分区键名称返回值
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合作为分区键
  }

  abstract Optional<String> getNamespacePrefix(); // 抽象方法，由子类实现返回命名空间前缀，用于支持带前缀和不带前缀的测试

  private String getFullTableName() { // 私有辅助方法，构建完整的表名（包含命名空间前缀）
    return getNamespacePrefix().orElse("") + ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME; // 拼接命名空间前缀、命名空间名和表名，返回完整表名
  }

  private Put preparePut() { // 私有辅助方法，创建一个用于测试的Put操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为列名，ANY_TEXT_1作为值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2作为列名，ANY_TEXT_2作为值
    return Put.newBuilder() // 使用Put构建器模式创建Put操作
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加一个整数值列
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加另一个整数值列
        .build(); // 构建并返回Put操作对象
  }

  private Delete prepareDelete() { // 私有辅助方法，创建一个用于测试的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为列名，ANY_TEXT_1作为值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2作为列名，ANY_TEXT_2作为值
    return Delete.newBuilder() // 使用Delete构建器模式创建Delete操作
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建并返回Delete操作对象
  }

  @Test // 测试注解，标记这是一个测试方法
  public void handle_TooManyOperationsGiven_ShouldThrowIllegalArgumentException() { // 测试当操作数量超过限制时，应该抛出IllegalArgumentException
    // Arrange // 准备阶段：设置测试数据
    List<Put> mutations = new ArrayList<>(); // 创建一个空的Put操作列表
    IntStream.range(0, 101).forEach(i -> mutations.add(preparePut())); // 使用IntStream生成101个Put操作并添加到列表中（超过DynamoDB的100个操作限制）

    // Act Assert // 执行并断言阶段：验证行为
    assertThatThrownBy(() -> handler.handle(mutations)) // 断言调用handler.handle时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是IllegalArgumentException
  }

  @Test // 测试注解，标记这是一个测试方法
  public void
      handle_TransactionCanceledExceptionWithConditionCheckFailed_ShouldThrowNoMutationException() { // 测试当事务因条件检查失败而取消时，应该抛出NoMutationException
    TransactionCanceledException toThrow = // 创建要抛出的TransactionCanceledException异常对象
        TransactionCanceledException.builder() // 使用构建器模式创建异常
            .cancellationReasons( // 设置取消原因列表
                CancellationReason.builder().code("ConditionalCheckFailed").build()) // 添加条件检查失败的取消原因
            .build(); // 构建异常对象
    doThrow(toThrow).when(client).transactWriteItems(any(TransactWriteItemsRequest.class)); // 模拟当调用transactWriteItems时抛出上述异常

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建一个带有putIfNotExists条件的Put操作
    Delete delete = // 创建一个Delete操作
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 使用prepareDelete作为基础，添加deleteIfExists条件

    // Act Assert // 执行并断言阶段：验证行为
    assertThatThrownBy(() -> handler.handle(Arrays.asList(put, delete))) // 断言调用handler.handle时会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常类型是NoMutationException
  }

  @Test // 测试注解，标记这是一个测试方法
  public void
      handle_TransactionCanceledExceptionWithTransactionConflict_ShouldThrowRetriableExecutionException() { // 测试当事务因事务冲突而取消时，应该抛出RetriableExecutionException
    TransactionCanceledException toThrow = // 创建要抛出的TransactionCanceledException异常对象
        TransactionCanceledException.builder() // 使用构建器模式创建异常
            .cancellationReasons( // 设置取消原因列表
                CancellationReason.builder().code("TransactionConflict").build(), // 添加事务冲突的取消原因
                CancellationReason.builder().code("None").build()) // 添加无原因的取消原因
            .build(); // 构建异常对象
    doThrow(toThrow).when(client).transactWriteItems(any(TransactWriteItemsRequest.class)); // 模拟当调用transactWriteItems时抛出上述异常

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建一个带有putIfNotExists条件的Put操作
    Delete delete = // 创建一个Delete操作
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 使用prepareDelete作为基础，添加deleteIfExists条件

    // Act Assert // 执行并断言阶段：验证行为
    assertThatThrownBy(() -> handler.handle(Arrays.asList(put, delete))) // 断言调用handler.handle时会抛出异常
        .isInstanceOf(RetriableExecutionException.class); // 验证抛出的异常类型是RetriableExecutionException，表示可重试的执行异常
  }

  @Test // 测试注解，标记这是一个测试方法
  public void handle_DynamoDbExceptionThrown_ShouldThrowExecutionException() { // 测试当抛出DynamoDbException时，应该抛出ExecutionException
    // Arrange // 准备阶段：设置测试数据
    DynamoDbException toThrow = mock(DynamoDbException.class); // 创建一个模拟的DynamoDbException对象
    doThrow(toThrow).when(client).transactWriteItems(any(TransactWriteItemsRequest.class)); // 模拟当调用transactWriteItems时抛出上述异常

    Put put1 = preparePut(); // 创建第一个Put操作
    Put put2 = preparePut(); // 创建第二个Put操作

    // Act Assert // 执行并断言阶段：验证行为
    assertThatThrownBy(() -> handler.handle(Arrays.asList(put1, put2))) // 断言调用handler.handle时会抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型是ExecutionException
        .hasCause(toThrow); // 验证异常的原因是toThrow
  }

  @Test // 测试注解，标记这是一个测试方法
  public void handle_WithPutAndDelete_ShouldWorkProperly() throws ExecutionException { // 测试当传入Put和Delete操作时，应该正常工作
    Put put = preparePut(); // 创建一个Put操作
    Delete delete = prepareDelete(); // 创建一个Delete操作

    // Act Assert // 执行并断言阶段：验证行为
    handler.handle(Arrays.asList(put, delete)); // 调用handler.handle方法处理Put和Delete操作

    ArgumentCaptor<TransactWriteItemsRequest> argument = // 创建ArgumentCaptor用于捕获transactWriteItems方法的参数
        ArgumentCaptor.forClass(TransactWriteItemsRequest.class); // 指定要捕获的参数类型是TransactWriteItemsRequest
    verify(client).transactWriteItems(argument.capture()); // 验证transactWriteItems方法被调用，并捕获其参数
    TransactWriteItemsRequest capturedRequest = argument.getValue(); // 获取捕获到的TransactWriteItemsRequest对象
    assertThat(capturedRequest.transactItems()).hasSize(2); // 断言transactItems的大小为2，即包含Put和Delete两个操作
    assertThat(capturedRequest.transactItems().get(0).update().tableName()) // 断言第一个操作是update操作，并验证其表名
        .isEqualTo(getFullTableName()); // 验证表名等于预期的完整表名
    assertThat(capturedRequest.transactItems().get(1).delete().tableName()) // 断言第二个操作是delete操作，并验证其表名
        .isEqualTo(getFullTableName()); // 验证表名等于预期的完整表名
  }
}
