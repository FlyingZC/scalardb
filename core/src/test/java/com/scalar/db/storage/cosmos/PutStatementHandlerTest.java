package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.azure.cosmos.CosmosClient;
import com.azure.cosmos.CosmosContainer;
import com.azure.cosmos.CosmosDatabase;
import com.azure.cosmos.CosmosException;
import com.azure.cosmos.CosmosScripts;
import com.azure.cosmos.CosmosStoredProcedure;
import com.azure.cosmos.models.CosmosStoredProcedureRequestOptions;
import com.azure.cosmos.models.CosmosStoredProcedureResponse;
import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import com.scalar.db.io.Key;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class PutStatementHandlerTest { // PutStatementHandler测试类，用于测试Cosmos DB中Put操作的语句处理器，验证其正确调用存储过程、处理条件、异常转换等功能
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3
  private static final String ANY_NAME_4 = "name4"; // 测试用的列名常量4
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2
  private static final int ANY_INT_1 = 1; // 测试用的整数值常量1
  private static final int ANY_INT_2 = 2; // 测试用的整数值常量2

  private PutStatementHandler handler; // 被测试的PutStatementHandler实例，负责处理Put操作语句
  @Mock private CosmosClient client; // 模拟的Cosmos客户端对象，用于与Cosmos DB交互
  @Mock private CosmosDatabase database; // 模拟的Cosmos数据库对象，用于获取容器
  @Mock private CosmosContainer container; // 模拟的Cosmos容器对象，代表数据表
  @Mock private TableMetadataManager metadataManager; // 模拟的表元数据管理器，用于获取表结构信息
  @Mock private TableMetadata metadata; // 模拟的表元数据对象，包含表的分区键、聚类键等信息
  @Mock private CosmosScripts cosmosScripts; // 模拟的Cosmos脚本对象，用于获取存储过程
  @Mock private CosmosStoredProcedure storedProcedure; // 模拟的Cosmos存储过程对象，用于执行mutate操作
  @Mock private CosmosStoredProcedureResponse spResponse; // 模拟的存储过程响应对象，用于验证返回结果

  @Captor ArgumentCaptor<List<Object>> captor; // 参数捕获器，用于捕获传递给存储过程的参数列表

  @BeforeEach // 每个测试方法执行前的初始化方法
  public void setUp() throws Exception { // 初始化测试环境，设置Mock对象和被测处理器
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建所有@Mock和@Captor对象

    handler = new PutStatementHandler(client, metadataManager); // 创建PutStatementHandler实例，传入模拟的客户端和元数据管理器
    when(client.getDatabase(anyString())).thenReturn(database); // 模拟client.getDatabase方法，返回模拟的database对象
    when(database.getContainer(anyString())).thenReturn(container); // 模拟database.getContainer方法，返回模拟的container对象

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 模拟获取表元数据，返回模拟的metadata对象
    when(metadata.getPartitionKeyNames()) // 模拟获取分区键名称列表
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的LinkedHashSet，作为分区键
  }

  private Put preparePut() { // 辅助方法，用于创建一个标准的Put操作对象，供测试使用
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，使用ANY_NAME_1作为键名，ANY_TEXT_1作为键值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，使用ANY_NAME_2作为键名，ANY_TEXT_2作为键值
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列，列名为ANY_NAME_3，值为ANY_INT_1
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列，列名为ANY_NAME_4，值为ANY_INT_2
        .build(); // 构建Put对象
  }

  @Test // 测试方法，验证在没有条件的情况下执行Put操作
  public void handle_PutWithoutConditionsGiven_ShouldCallStoredProcedure() { // 测试PutStatementHandler.handle方法在无条件Put操作时是否正确调用存储过程
    // Arrange // 准备阶段，设置Mock对象的行为和测试数据
    when(container.getScripts()).thenReturn(cosmosScripts); // 模拟container.getScripts方法，返回模拟的cosmosScripts对象
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 模拟获取存储过程，返回模拟的storedProcedure对象
    when(storedProcedure.execute(anyList(), any(CosmosStoredProcedureRequestOptions.class))) // 模拟存储过程执行
        .thenReturn(spResponse); // 返回模拟的spResponse对象
    when(spResponse.getResponseAsString()).thenReturn("true"); // 模拟响应字符串为"true"，表示操作成功

    Put put = preparePut(); // 准备Put操作对象
    CosmosMutation cosmosMutation = new CosmosMutation(put, metadata); // 创建CosmosMutation对象，用于生成Cosmos DB特定的mutation记录和查询
    Record record = cosmosMutation.makeRecord(); // 生成Cosmutation记录对象，包含要插入的数据
    String query = cosmosMutation.makeConditionalQuery(); // 生成条件查询字符串，用于存储过程执行

    // Act Assert // 执行和断言阶段，调用被测方法并验证结果
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 验证handler.handle(put)执行时不会抛出任何异常

    // Assert // 断言阶段，验证存储过程的调用参数是否正确
    verify(cosmosScripts).getStoredProcedure("mutate.js"); // 验证调用了名为"mutate.js"的存储过程
    verify(storedProcedure) // 验证storedProcedure.execute方法被调用
        .execute(captor.capture(), any(CosmosStoredProcedureRequestOptions.class)); // 捕获传递给execute方法的参数
    assertThat(captor.getValue().get(0)).isEqualTo(1); // 验证第一个参数为1（表示操作类型为PUT）
    assertThat(captor.getValue().get(1)).isEqualTo(CosmosMutation.MutationType.PUT.ordinal()); // 验证第二个参数为PUT类型的序数
    assertThat(captor.getValue().get(2)).isEqualTo(record); // 验证第三个参数为生成的record对象
    assertThat(captor.getValue().get(3)).isEqualTo(query); // 验证第四个参数为生成的条件查询字符串
  }

  @Test // 测试方法，验证在没有聚类键的情况下执行Put操作
  public void handle_PutWithoutClusteringKeyGiven_ShouldCallStoredProcedure() { // 测试PutStatementHandler.handle方法在无聚类键Put操作时是否正确调用存储过程
    // Arrange // 准备阶段，设置Mock对象的行为和测试数据
    when(container.getScripts()).thenReturn(cosmosScripts); // 模拟container.getScripts方法，返回模拟的cosmosScripts对象
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 模拟获取存储过程，返回模拟的storedProcedure对象
    when(storedProcedure.execute(anyList(), any(CosmosStoredProcedureRequestOptions.class))) // 模拟存储过程执行
        .thenReturn(spResponse); // 返回模拟的spResponse对象
    when(spResponse.getResponseAsString()).thenReturn("true"); // 模拟响应字符串为"true"，表示操作成功

    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建只有分区键的Key对象
    Put put = // 创建Put对象，不包含聚类键
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列
            .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列
            .build(); // 构建Put对象
    CosmosMutation cosmosMutation = new CosmosMutation(put, metadata); // 创建CosmosMutation对象
    Record record = cosmosMutation.makeRecord(); // 生成Cosmutation记录对象
    String query = cosmosMutation.makeConditionalQuery(); // 生成条件查询字符串

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 验证handler.handle(put)执行时不会抛出任何异常

    // Assert // 断言阶段
    verify(cosmosScripts).getStoredProcedure("mutate.js"); // 验证调用了"mutate.js"存储过程
    verify(storedProcedure) // 验证storedProcedure.execute方法被调用
        .execute(captor.capture(), any(CosmosStoredProcedureRequestOptions.class)); // 捕获参数
    assertThat(captor.getValue().get(0)).isEqualTo(1); // 验证第一个参数为1
    assertThat(captor.getValue().get(1)).isEqualTo(CosmosMutation.MutationType.PUT.ordinal()); // 验证第二个参数为PUT类型序数
    assertThat(captor.getValue().get(2)).isEqualTo(record); // 验证第三个参数为record对象
    assertThat(captor.getValue().get(3)).isEqualTo(query); // 验证第四个参数为query字符串
  }

  @Test // 测试方法，验证当Cosmos存储过程抛出异常时的异常转换
  public void handle_PutWithoutConditionsCosmosExceptionThrown_ShouldThrowExecutionException() { // 测试当存储过程抛出CosmosException时，是否正确转换为NoMutationException
    // Arrange // 准备阶段
    when(container.getScripts()).thenReturn(cosmosScripts); // 模拟container.getScripts方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 模拟获取存储过程
    CosmosException toThrow = mock(CosmosException.class); // 创建模拟的CosmosException对象
    doThrow(toThrow) // 模拟storedProcedure.execute方法抛出CosmosException
        .when(storedProcedure) // 设置storedProcedure的行为
        .execute(anyList(), any(CosmosStoredProcedureRequestOptions.class)); // 当execute方法被调用时抛出异常
    when(toThrow.getSubStatusCode()).thenReturn(CosmosErrorCode.PRECONDITION_FAILED.get()); // 模拟异常的子状态码为PRECONDITION_FAILED

    Put put = preparePut(); // 准备Put操作对象

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> handler.handle(put)).isInstanceOf(NoMutationException.class); // 验证handler.handle(put)抛出NoMutationException异常
  }

  @Test // 测试方法，验证PutIfNotExists条件操作
  public void handle_PutIfNotExistsGiven_ShouldCallStoredProcedure() { // 测试PutStatementHandler.handle方法在PutIfNotExists条件时是否正确调用存储过程
    // Arrange // 准备阶段
    when(container.getScripts()).thenReturn(cosmosScripts); // 模拟container.getScripts方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 模拟获取存储过程
    when(storedProcedure.execute(anyList(), any(CosmosStoredProcedureRequestOptions.class))) // 模拟存储过程执行
        .thenReturn(spResponse); // 返回模拟的响应对象
    when(spResponse.getResponseAsString()).thenReturn("true"); // 模拟响应字符串为"true"

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建PutIfNotExists条件的Put对象
    CosmosMutation cosmosMutation = new CosmosMutation(put, metadata); // 创建CosmosMutation对象
    Record record = cosmosMutation.makeRecord(); // 生成记录对象
    String query = cosmosMutation.makeConditionalQuery(); // 生成条件查询字符串

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 验证执行不抛出异常

    // Assert // 断言阶段
    verify(cosmosScripts).getStoredProcedure("mutate.js"); // 验证调用了"mutate.js"存储过程
    verify(storedProcedure) // 验证存储过程执行
        .execute(captor.capture(), any(CosmosStoredProcedureRequestOptions.class)); // 捕获参数
    assertThat(captor.getValue().get(0)).isEqualTo(1); // 验证第一个参数为1
    assertThat(captor.getValue().get(1)) // 验证第二个参数
        .isEqualTo(CosmosMutation.MutationType.PUT_IF_NOT_EXISTS.ordinal()); // 为PUT_IF_NOT_EXISTS类型序数
    assertThat(captor.getValue().get(2)).isEqualTo(record); // 验证第三个参数为record对象
    assertThat(captor.getValue().get(3)).isEqualTo(query); // 验证第四个参数为query字符串
  }

  @Test // 测试方法，验证PutIfExists条件操作
  public void handle_PutIfExistsGiven_ShouldCallStoredProcedure() { // 测试PutStatementHandler.handle方法在PutIfExists条件时是否正确调用存储过程
    // Arrange // 准备阶段
    when(container.getScripts()).thenReturn(cosmosScripts); // 模拟container.getScripts方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 模拟获取存储过程
    when(storedProcedure.execute(anyList(), any(CosmosStoredProcedureRequestOptions.class))) // 模拟存储过程执行
        .thenReturn(spResponse); // 返回模拟的响应对象

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建PutIfExists条件的Put对象
    CosmosMutation cosmosMutation = new CosmosMutation(put, metadata); // 创建CosmosMutation对象
    Record record = cosmosMutation.makeRecord(); // 生成记录对象
    String query = cosmosMutation.makeConditionalQuery(); // 生成条件查询字符串

    // Act Assert // 执行和断言阶段
    assertThatCode(() -> handler.handle(put)).doesNotThrowAnyException(); // 验证执行不抛出异常

    // Assert // 断言阶段
    verify(cosmosScripts).getStoredProcedure("mutate.js"); // 验证调用了"mutate.js"存储过程
    verify(storedProcedure) // 验证存储过程执行
        .execute(captor.capture(), any(CosmosStoredProcedureRequestOptions.class)); // 捕获参数
    assertThat(captor.getValue().get(0)).isEqualTo(1); // 验证第一个参数为1
    assertThat(captor.getValue().get(1)).isEqualTo(CosmosMutation.MutationType.PUT_IF.ordinal()); // 验证第二个参数为PUT_IF类型序数
    assertThat(captor.getValue().get(2)).isEqualTo(record); // 验证第三个参数为record对象
    assertThat(captor.getValue().get(3)).isEqualTo(query); // 验证第四个参数为query字符串
  }

  @Test // 测试方法，验证PreconditionFailed异常转换为NoMutationException
  public void handle_CosmosExceptionWithPreconditionFailed_ShouldThrowNoMutationException() { // 测试当存储过程抛出PRECONDITION_FAILED异常时，是否转换为NoMutationException
    // Arrange // 准备阶段
    when(container.getScripts()).thenReturn(cosmosScripts); // 模拟container.getScripts方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 模拟获取存储过程
    CosmosException toThrow = mock(CosmosException.class); // 创建模拟的CosmosException对象
    doThrow(toThrow) // 模拟存储过程执行抛出异常
        .when(storedProcedure) // 设置storedProcedure的行为
        .execute(anyList(), any(CosmosStoredProcedureRequestOptions.class)); // 当execute方法被调用时抛出异常
    when(toThrow.getSubStatusCode()).thenReturn(CosmosErrorCode.PRECONDITION_FAILED.get()); // 模拟异常子状态码为PRECONDITION_FAILED

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建PutIfExists条件的Put对象

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> handler.handle(put)).isInstanceOf(NoMutationException.class); // 验证抛出NoMutationException异常
  }

  @Test // 测试方法，验证其他Cosmos异常转换为RetriableExecutionException
  public void handle_PutWithConditionCosmosExceptionThrown_ShouldThrowExecutionException() { // 测试当存储过程抛出其他CosmosException时，是否转换为RetriableExecutionException
    // Arrange // 准备阶段
    when(container.getScripts()).thenReturn(cosmosScripts); // 模拟container.getScripts方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 模拟获取存储过程
    CosmosException toThrow = mock(CosmosException.class); // 创建模拟的CosmosException对象
    doThrow(toThrow) // 模拟存储过程执行抛出异常
        .when(storedProcedure) // 设置storedProcedure的行为
        .execute(anyList(), any(CosmosStoredProcedureRequestOptions.class)); // 当execute方法被调用时抛出异常
    when(toThrow.getSubStatusCode()).thenReturn(CosmosErrorCode.RETRY_WITH.get()); // 模拟异常子状态码为RETRY_WITH

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建PutIfExists条件的Put对象

    // Act Assert // 执行和断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 验证抛出异常
        .isInstanceOf(RetriableExecutionException.class) // 异常类型为RetriableExecutionException
        .hasCause(toThrow); // 异常原因为toThrow对象
  }
}