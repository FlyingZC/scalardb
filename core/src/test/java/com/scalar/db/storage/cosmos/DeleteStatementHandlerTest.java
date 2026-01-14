package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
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
import com.azure.cosmos.CosmosScripts;
import com.azure.cosmos.CosmosStoredProcedure;
import com.azure.cosmos.implementation.NotFoundException;
import com.azure.cosmos.models.CosmosItemRequestOptions;
import com.azure.cosmos.models.CosmosItemResponse;
import com.azure.cosmos.models.CosmosStoredProcedureRequestOptions;
import com.azure.cosmos.models.CosmosStoredProcedureResponse;
import com.azure.cosmos.models.PartitionKey;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class DeleteStatementHandlerTest { // 测试DeleteStatementHandler类的单元测试类，用于验证Cosmos DB删除操作的各种场景
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 任意命名空间名称常量，用于测试
  private static final String ANY_TABLE_NAME = "table"; // 任意表名称常量，用于测试
  private static final String ANY_NAME_1 = "name1"; // 任意列名1，用于测试分区键
  private static final String ANY_NAME_2 = "name2"; // 任意列名2，用于测试聚类键
  private static final String ANY_TEXT_1 = "text1"; // 任意文本值1，用于测试分区键值
  private static final String ANY_TEXT_2 = "text2"; // 任意文本值2，用于测试聚类键值

  private DeleteStatementHandler handler; // 被测试的DeleteStatementHandler实例
  private String id; // Cosmos DB中记录的ID，由分区键和聚类键组合而成
  private PartitionKey cosmosPartitionKey; // Cosmos DB的分区键对象
  @Mock private CosmosClient client; // Mock的Cosmos客户端对象
  @Mock private CosmosDatabase database; // Mock的Cosmos数据库对象
  @Mock private CosmosContainer container; // Mock的Cosmos容器对象
  @Mock private TableMetadataManager metadataManager; // Mock的表元数据管理器
  @Mock private TableMetadata metadata; // Mock的表元数据对象
  @Mock private CosmosItemResponse<Object> response; // Mock的Cosmos项响应对象
  @Mock private CosmosScripts cosmosScripts; // Mock的Cosmos脚本对象
  @Mock private CosmosStoredProcedure storedProcedure; // Mock的Cosmos存储过程对象
  @Mock private CosmosStoredProcedureResponse spResponse; // Mock的Cosmos存储过程响应对象

  @Captor ArgumentCaptor<List<Object>> captor; // 参数捕获器，用于捕获传递给存储过程的参数列表

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，初始化Mock对象和测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，创建所有Mock对象

    handler = new DeleteStatementHandler(client, metadataManager); // 创建被测试的DeleteStatementHandler实例
    when(client.getDatabase(anyString())).thenReturn(database); // Mock客户端获取数据库的方法
    when(database.getContainer(anyString())).thenReturn(container); // Mock数据库获取容器的方法

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // Mock元数据管理器获取表元数据的方法
    when(metadata.getPartitionKeyNames()) // Mock元数据获取分区键名的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的分区键集合
    when(metadata.getClusteringKeyNames()) // Mock元数据获取聚类键名的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含ANY_NAME_2的聚类键集合
  }

  private Delete prepareDelete() { // 辅助方法，用于创建一个Delete操作对象，包含完整的分区键和聚类键
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象，包含列名和值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象，包含列名和值
    id = ANY_TEXT_1 + ":" + ANY_TEXT_2; // 组合分区键和聚类键值作为Cosmos DB记录的ID，格式为"分区键值:聚类键值"
    cosmosPartitionKey = new PartitionKey(ANY_TEXT_1); // 创建Cosmos DB分区键对象，仅包含分区键值
    return Delete.newBuilder() // 使用Builder模式创建Delete操作对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象
  }

  @Test
  public void handle_DeleteWithoutConditionsGiven_ShouldCallDeleteItem() { // 测试无条件的删除操作应该调用Cosmos容器的deleteItem方法
    // Arrange
    when(container.deleteItem( // Mock容器的deleteItem方法，设置返回值
            anyString(), any(PartitionKey.class), any(CosmosItemRequestOptions.class))) // 匹配任意字符串、分区键和请求选项参数
        .thenReturn(response); // 返回Mock的响应对象
    Delete delete = prepareDelete(); // 准备一个Delete操作对象

    // Act Assert
    assertThatCode(() -> handler.handle(delete)).doesNotThrowAnyException(); // 验证执行handle方法不抛出任何异常

    // Assert
    verify(container) // 验证容器的deleteItem方法被调用
        .deleteItem(eq(id), eq(cosmosPartitionKey), any(CosmosItemRequestOptions.class)); // 验证调用时使用了正确的ID、分区键和请求选项
  }

  @Test
  public void handle_DeleteWithoutConditionsCosmosExceptionThrown_ShouldThrowExecutionException() { // 测试当Cosmos删除操作抛出异常时，应该转换为ScalarDB的ExecutionException
    // Arrange
    CosmosException toThrow = mock(CosmosException.class); // 创建一个Mock的Cosmos异常对象
    doThrow(toThrow) // 设置当调用deleteItem方法时抛出该异常
        .when(container) // 对容器对象进行Mock设置
        .deleteItem(anyString(), any(PartitionKey.class), any(CosmosItemRequestOptions.class)); // 匹配deleteItem方法的调用

    Delete delete = prepareDelete(); // 准备一个Delete操作对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(delete)) // 验证执行handle方法时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型是ExecutionException
        .hasCause(toThrow); // 验证异常的根本原因是CosmosException
  }

  @Test
  public void handle_DeleteWithoutConditionsNotFoundExceptionThrown_ShouldNotThrowAnyException() { // 测试当删除操作抛出NotFoundException（记录不存在）时，不应该抛出任何异常，因为删除不存在的记录是幂等的
    // Arrange
    doThrow(NotFoundException.class) // 设置当调用deleteItem方法时抛出NotFoundException
        .when(container) // 对容器对象进行Mock设置
        .deleteItem(anyString(), any(PartitionKey.class), any(CosmosItemRequestOptions.class)); // 匹配deleteItem方法的调用

    Delete delete = prepareDelete(); // 准备一个Delete操作对象

    // Act Assert
    assertThatCode(() -> handler.handle(delete)).doesNotThrowAnyException(); // 验证执行handle方法不抛出任何异常
  }

  @Test
  public void handle_DeleteWithoutClusteringKeyGiven_ShouldCallStoredProcedure() { // 测试当删除操作没有聚类键时（即删除整个分区），应该调用Cosmos存储过程来执行批量删除
    // Arrange
    when(metadata.getClusteringKeyNames()) // Mock元数据获取聚类键名的方法
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含ANY_NAME_2的聚类键集合
    when(container.getScripts()).thenReturn(cosmosScripts); // Mock容器获取脚本对象的方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // Mock脚本对象获取存储过程的方法
    when(storedProcedure.execute(anyList(), any(CosmosStoredProcedureRequestOptions.class))) // Mock存储过程执行方法
        .thenReturn(spResponse); // 返回Mock的存储过程响应

    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建只包含分区键的Key对象
    cosmosPartitionKey = new PartitionKey(ANY_TEXT_1); // 创建Cosmos DB分区键对象
    Delete delete = // 创建Delete操作对象，只有分区键没有聚类键
        Delete.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .build(); // 构建Delete对象

    CosmosMutation cosmosMutation = new CosmosMutation(delete, metadata); // 创建CosmosMutation对象，用于生成删除查询
    String query = cosmosMutation.makeConditionalQuery(); // 生成条件删除查询语句

    // Act Assert
    assertThatCode(() -> handler.handle(delete)).doesNotThrowAnyException(); // 验证执行handle方法不抛出任何异常

    // Assert
    verify(cosmosScripts).getStoredProcedure("mutate.js"); // 验证获取了名为"mutate.js"的存储过程
    verify(storedProcedure) // 验证存储过程被执行
        .execute(captor.capture(), any(CosmosStoredProcedureRequestOptions.class)); // 捕获传递给存储过程的参数
    assertThat(captor.getValue().get(0)).isEqualTo(1); // 验证第一个参数是1（表示操作类型版本）
    assertThat(captor.getValue().get(1)).isEqualTo(CosmosMutation.MutationType.DELETE_IF.ordinal()); // 验证第二个参数是DELETE_IF类型的序号
    assertThat(captor.getValue().get(2)).isEqualTo(new Record()); // 验证第三个参数是一个空的Record对象
    assertThat(captor.getValue().get(3)).isEqualTo(query); // 验证第四个参数是生成的条件删除查询语句
  }

  @Test
  public void handle_DeleteWithConditionsGiven_ShouldCallStoredProcedure() { // 测试当删除操作带有条件时（如deleteIfExists），应该调用Cosmos存储过程来执行条件删除
    // Arrange
    when(container.getScripts()).thenReturn(cosmosScripts); // Mock容器获取脚本对象的方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // Mock脚本对象获取存储过程的方法
    when(storedProcedure.execute(anyList(), any(CosmosStoredProcedureRequestOptions.class))) // Mock存储过程执行方法
        .thenReturn(spResponse); // 返回Mock的存储过程响应

    Delete delete = // 创建带有条件的Delete操作对象
        Delete.newBuilder(prepareDelete()) // 基于prepareDelete创建的Delete对象
        .condition(ConditionBuilder.deleteIfExists()) // 添加deleteIfExists条件
        .build(); // 构建Delete对象
    CosmosMutation cosmosMutation = new CosmosMutation(delete, metadata); // 创建CosmosMutation对象，用于生成删除查询
    String query = cosmosMutation.makeConditionalQuery(); // 生成条件删除查询语句

    // Act Assert
    assertThatCode(() -> handler.handle(delete)).doesNotThrowAnyException(); // 验证执行handle方法不抛出任何异常

    // Assert
    verify(cosmosScripts).getStoredProcedure("mutate.js"); // 验证获取了名为"mutate.js"的存储过程
    verify(storedProcedure) // 验证存储过程被执行
        .execute(captor.capture(), any(CosmosStoredProcedureRequestOptions.class)); // 捕获传递给存储过程的参数
    assertThat(captor.getValue().get(0)).isEqualTo(1); // 验证第一个参数是1（表示操作类型版本）
    assertThat(captor.getValue().get(1)).isEqualTo(CosmosMutation.MutationType.DELETE_IF.ordinal()); // 验证第二个参数是DELETE_IF类型的序号
    assertThat(captor.getValue().get(2)).isEqualTo(new Record()); // 验证第三个参数是一个空的Record对象
    assertThat(captor.getValue().get(3)).isEqualTo(query); // 验证第四个参数是生成的条件删除查询语句
  }

  @Test
  public void handle_CosmosExceptionWithPreconditionFailed_ShouldThrowNoMutationException() { // 测试当存储过程执行时抛出PRECONDITION_FAILED异常时，应该转换为ScalarDB的NoMutationException，表示条件不满足导致未执行删除
    // Arrange
    when(container.getScripts()).thenReturn(cosmosScripts); // Mock容器获取脚本对象的方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // Mock脚本对象获取存储过程的方法
    CosmosException toThrow = mock(CosmosException.class); // 创建一个Mock的Cosmos异常对象
    doThrow(toThrow) // 设置当调用存储过程execute方法时抛出该异常
        .when(storedProcedure) // 对存储过程对象进行Mock设置
        .execute(anyList(), any(CosmosStoredProcedureRequestOptions.class)); // 匹配execute方法的调用
    when(toThrow.getSubStatusCode()).thenReturn(CosmosErrorCode.PRECONDITION_FAILED.get()); // 设置异常的子状态码为PRECONDITION_FAILED

    Delete delete = // 创建带有条件的Delete操作对象
        Delete.newBuilder(prepareDelete()) // 基于prepareDelete创建的Delete对象
        .condition(ConditionBuilder.deleteIfExists()) // 添加deleteIfExists条件
        .build(); // 构建Delete对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(delete)).isInstanceOf(NoMutationException.class); // 验证执行handle方法时抛出NoMutationException异常
  }

  @Test
  public void handle_DeleteWithConditionCosmosExceptionThrown_ShouldThrowExecutionException() { // 测试当带条件的删除操作在存储过程执行时抛出Cosmos异常时，应该转换为ScalarDB的ExecutionException
    // Arrange
    when(container.getScripts()).thenReturn(cosmosScripts); // Mock容器获取脚本对象的方法
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // Mock脚本对象获取存储过程的方法
    CosmosException toThrow = mock(CosmosException.class); // 创建一个Mock的Cosmos异常对象
    doThrow(toThrow) // 设置当调用存储过程execute方法时抛出该异常
        .when(storedProcedure) // 对存储过程对象进行Mock设置
        .execute(anyList(), any(CosmosStoredProcedureRequestOptions.class)); // 匹配execute方法的调用

    Delete delete = // 创建带有条件的Delete操作对象
        Delete.newBuilder(prepareDelete()) // 基于prepareDelete创建的Delete对象
        .condition(ConditionBuilder.deleteIfExists()) // 添加deleteIfExists条件
        .build(); // 构建Delete对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(delete)) // 验证执行handle方法时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常类型是ExecutionException
        .hasCause(toThrow); // 验证异常的根本原因是CosmosException
  }
}
