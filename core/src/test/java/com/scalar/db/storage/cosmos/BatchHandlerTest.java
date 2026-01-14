package com.scalar.db.storage.cosmos; // 定义测试类所在的包路径，属于Cosmos存储实现的测试包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于验证测试结果
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言，用于验证代码执行不抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常抛出断言，用于验证代码执行抛出特定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的参数匹配器，用于匹配任意类型的参数
import static org.mockito.ArgumentMatchers.anyList; // 导入Mockito的参数匹配器，用于匹配任意List类型参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito的参数匹配器，用于匹配任意String类型参数
import static org.mockito.Mockito.doThrow; // 导入Mockito的模拟抛出异常方法，用于模拟对象方法抛出异常
import static org.mockito.Mockito.mock; // 导入Mockito的模拟对象创建方法，用于创建模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的验证方法，用于验证模拟对象的方法是否被调用
import static org.mockito.Mockito.when; // 导入Mockito的模拟行为设置方法，用于设置模拟对象的行为

import com.azure.cosmos.CosmosClient; // 导入Azure Cosmos DB客户端接口，用于与Cosmos DB交互
import com.azure.cosmos.CosmosContainer; // 导入Azure Cosmos DB容器接口，代表数据库中的容器
import com.azure.cosmos.CosmosDatabase; // 导入Azure Cosmos DB数据库接口，代表Cosmos DB中的数据库
import com.azure.cosmos.CosmosException; // 导入Azure Cosmos DB异常类，用于处理Cosmos DB操作异常
import com.azure.cosmos.CosmosScripts; // 导入Azure Cosmos DB脚本接口，用于管理存储过程等脚本
import com.azure.cosmos.CosmosStoredProcedure; // 导入Azure Cosmos DB存储过程接口，用于执行存储过程
import com.azure.cosmos.models.CosmosStoredProcedureRequestOptions; // 导入存储过程请求选项，用于配置存储过程执行的参数
import com.azure.cosmos.models.CosmosStoredProcedureResponse; // 导入存储过程响应类，用于接收存储过程执行结果
import com.scalar.db.api.ConditionBuilder; // 导入ScalarDB条件构建器，用于构建操作的条件
import com.scalar.db.api.Delete; // 导入ScalarDB删除操作类，表示删除记录的操作
import com.scalar.db.api.Operation; // 导入ScalarDB操作基类，表示所有数据库操作的基类
import com.scalar.db.api.Put; // 导入ScalarDB插入/更新操作类，表示插入或更新记录的操作
import com.scalar.db.api.TableMetadata; // 导入ScalarDB表元数据接口，表示表的结构信息
import com.scalar.db.common.TableMetadataManager; // 导入ScalarDB表元数据管理器，用于管理表的元数据
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常，表示存储操作执行失败
import com.scalar.db.exception.storage.NoMutationException; // 导入ScalarDB无变更异常，表示操作未导致任何数据变更
import com.scalar.db.io.Key; // 导入ScalarDB键类，表示数据库记录的键
import java.util.Arrays; // 导入Java数组工具类，用于数组操作
import java.util.Collections; // 导入Java集合工具类，用于创建不可变集合
import java.util.LinkedHashSet; // 导入Java链式哈希集合，保证插入顺序的Set实现
import java.util.List; // 导入Java列表接口，表示有序集合
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.ArgumentCaptor; // 导入Mockito的参数捕获器，用于捕获方法调用的参数
import org.mockito.Captor; // 导入Mockito的Captor注解，用于自动创建参数捕获器
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化类，用于初始化Mock注解

public class BatchHandlerTest { // 测试类，用于测试BatchHandler类的批量操作处理逻辑
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 定义测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 定义测试用的列名常量1，通常用作分区键
  private static final String ANY_NAME_2 = "name2"; // 定义测试用的列名常量2，通常用作聚类键
  private static final String ANY_NAME_3 = "name3"; // 定义测试用的列名常量3，用作普通列
  private static final String ANY_NAME_4 = "name4"; // 定义测试用的列名常量4，用作普通列
  private static final String ANY_TEXT_1 = "text1"; // 定义测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 定义测试用的文本值常量2
  private static final int ANY_INT_1 = 1; // 定义测试用的整数值常量1
  private static final int ANY_INT_2 = 2; // 定义测试用的整数值常量2

  private BatchHandler handler; // 声明被测试的BatchHandler实例，用于处理批量操作
  @Mock private CosmosClient client; // 使用Mock注解创建CosmosClient的模拟对象，用于模拟Cosmos DB客户端
  @Mock private CosmosDatabase database; // 使用Mock注解创建CosmosDatabase的模拟对象，用于模拟数据库
  @Mock private CosmosContainer container; // 使用Mock注解创建CosmosContainer的模拟对象，用于模拟容器
  @Mock private TableMetadataManager metadataManager; // 使用Mock注解创建TableMetadataManager的模拟对象，用于模拟表元数据管理器
  @Mock private TableMetadata metadata; // 使用Mock注解创建TableMetadata的模拟对象，用于模拟表元数据
  @Mock private CosmosScripts cosmosScripts; // 使用Mock注解创建CosmosScripts的模拟对象，用于模拟脚本管理器
  @Mock private CosmosStoredProcedure storedProcedure; // 使用Mock注解创建CosmosStoredProcedure的模拟对象，用于模拟存储过程
  @Mock private CosmosStoredProcedureResponse spResponse; // 使用Mock注解创建CosmosStoredProcedureResponse的模拟对象，用于模拟存储过程响应

  @Captor ArgumentCaptor<List<Object>> captor; // 使用Captor注解创建参数捕获器，用于捕获存储过程执行时的参数列表

  @BeforeEach // JUnit5注解，标记在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 测试初始化方法，在每个测试方法执行前调用，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化所有Mock注解标注的字段，创建模拟对象

    handler = new BatchHandler(client, metadataManager); // 创建BatchHandler实例，传入模拟的CosmosClient和TableMetadataManager
    when(client.getDatabase(anyString())).thenReturn(database); // 设置模拟行为：当调用client.getDatabase()时返回模拟的database对象
    when(database.getContainer(anyString())).thenReturn(container); // 设置模拟行为：当调用database.getContainer()时返回模拟的container对象

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 设置模拟行为：当调用metadataManager.getTableMetadata()时返回模拟的metadata对象
    when(metadata.getPartitionKeyNames()) // 设置模拟行为：当调用metadata.getPartitionKeyNames()时
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的LinkedHashSet，模拟分区键名称
  }

  private Put preparePut() { // 私有辅助方法，用于创建测试用的Put操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为列名，ANY_TEXT_1作为值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2作为列名，ANY_TEXT_2作为值
    return Put.newBuilder() // 使用建造者模式创建Put对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列，列名为ANY_NAME_3，值为ANY_INT_1
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列，列名为ANY_NAME_4，值为ANY_INT_2
        .build(); // 构建Put对象
  }

  private Delete prepareDelete() { // 私有辅助方法，用于创建测试用的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为列名，ANY_TEXT_1作为值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2作为列名，ANY_TEXT_2作为值
    return Delete.newBuilder() // 使用建造者模式创建Delete对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void handle_MultipleMutationsGiven_ShouldCallStoredProcedure() { // 测试方法：验证当传入多个变更操作时，BatchHandler应该调用存储过程
    // Arrange // 测试准备阶段：设置测试数据和模拟行为
    when(container.getScripts()).thenReturn(cosmosScripts); // 设置模拟行为：当调用container.getScripts()时返回模拟的cosmosScripts对象
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 设置模拟行为：当调用cosmosScripts.getStoredProcedure()时返回模拟的storedProcedure对象
    when(storedProcedure.execute(anyList(), any(CosmosStoredProcedureRequestOptions.class))) // 设置模拟行为：当调用storedProcedure.execute()时
        .thenReturn(spResponse); // 返回模拟的spResponse对象

    Put put1 = preparePut(); // 创建第一个Put操作对象
    Put put2 = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建第二个Put操作对象，添加putIfNotExists条件（仅当记录不存在时插入）
    Delete delete1 = prepareDelete(); // 创建第一个Delete操作对象
    Delete delete2 = // 创建第二个Delete操作对象
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 添加deleteIfExists条件（仅当记录存在时删除）
    CosmosMutation cosmosMutation1 = new CosmosMutation(put1, metadata); // 将第一个Put操作转换为CosmosMutation对象，传入元数据
    CosmosMutation cosmosMutation2 = new CosmosMutation(put2, metadata); // 将第二个Put操作转换为CosmosMutation对象，传入元数据
    CosmosMutation cosmosMutation3 = new CosmosMutation(delete1, metadata); // 将第一个Delete操作转换为CosmosMutation对象，传入元数据
    CosmosMutation cosmosMutation4 = new CosmosMutation(delete2, metadata); // 将第二个Delete操作转换为CosmosMutation对象，传入元数据
    Record record1 = cosmosMutation1.makeRecord(); // 从第一个CosmosMutation创建Record对象，包含记录数据
    Record record2 = cosmosMutation2.makeRecord(); // 从第二个CosmosMutation创建Record对象，包含记录数据
    Record emptyRecord = new Record(); // 创建空的Record对象，用于Delete操作（Delete不需要记录数据）
    String query1 = cosmosMutation1.makeConditionalQuery(); // 从第一个CosmosMutation生成条件查询语句
    String query2 = cosmosMutation2.makeConditionalQuery(); // 从第二个CosmosMutation生成条件查询语句
    String query3 = cosmosMutation3.makeConditionalQuery(); // 从第三个CosmosMutation生成条件查询语句
    String query4 = cosmosMutation4.makeConditionalQuery(); // 从第四个CosmosMutation生成条件查询语句

    // Act Assert // 测试执行和断言阶段：执行被测试的方法并验证结果
    assertThatCode(() -> handler.handle(Arrays.asList(put1, put2, delete1, delete2))) // 使用AssertJ验证：执行handler.handle()方法时不应抛出任何异常
        .doesNotThrowAnyException(); // 断言代码执行不会抛出异常

    // Assert // 测试断言阶段：验证模拟对象的方法调用和参数
    verify(cosmosScripts).getStoredProcedure("mutate.js"); // 验证cosmosScripts.getStoredProcedure()被调用，且参数为"mutate.js"（存储过程名称）
    verify(storedProcedure) // 验证storedProcedure.execute()被调用
        .execute(captor.capture(), any(CosmosStoredProcedureRequestOptions.class)); // 并捕获传入的参数
    assertThat(captor.getValue().get(0)).isEqualTo(4); // 断言参数列表的第一个元素是4，表示有4个操作

    assertThat(captor.getValue().get(1)).isEqualTo(CosmosMutation.MutationType.PUT.ordinal()); // 断言第二个元素是PUT类型的枚举序号
    assertThat(captor.getValue().get(2)) // 断言第三个元素
        .isEqualTo(CosmosMutation.MutationType.PUT_IF_NOT_EXISTS.ordinal()); // 是PUT_IF_NOT_EXISTS类型的枚举序号
    assertThat(captor.getValue().get(3)).isEqualTo(CosmosMutation.MutationType.DELETE_IF.ordinal()); // 断言第四个元素是DELETE_IF类型的枚举序号
    assertThat(captor.getValue().get(4)).isEqualTo(CosmosMutation.MutationType.DELETE_IF.ordinal()); // 断言第五个元素是DELETE_IF类型的枚举序号

    assertThat(captor.getValue().get(5)).isEqualTo(record1); // 断言第六个元素是第一个操作的记录数据
    assertThat(captor.getValue().get(6)).isEqualTo(record2); // 断言第七个元素是第二个操作的记录数据
    assertThat(captor.getValue().get(7)).isEqualTo(emptyRecord); // 断言第八个元素是空记录（Delete操作）
    assertThat(captor.getValue().get(8)).isEqualTo(emptyRecord); // 断言第九个元素是空记录（Delete操作）

    assertThat(captor.getValue().get(9)).isEqualTo(query1); // 断言第十个元素是第一个操作的条件查询
    assertThat(captor.getValue().get(10)).isEqualTo(query2); // 断言第十一个元素是第二个操作的条件查询
    assertThat(captor.getValue().get(11)).isEqualTo(query3); // 断言第十二个元素是第三个操作的条件查询
    assertThat(captor.getValue().get(12)).isEqualTo(query4); // 断言第十三个元素是第四个操作的条件查询
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void handle_CosmosExceptionWithPreconditionFailed_ShouldThrowNoMutationException() { // 测试方法：验证当存储过程抛出PRECONDITION_FAILED异常时，应转换为NoMutationException
    when(container.getScripts()).thenReturn(cosmosScripts); // 设置模拟行为：当调用container.getScripts()时返回模拟的cosmosScripts对象
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 设置模拟行为：当调用cosmosScripts.getStoredProcedure()时返回模拟的storedProcedure对象
    CosmosException toThrow = mock(CosmosException.class); // 创建CosmosException的模拟对象，用于模拟异常抛出
    doThrow(toThrow) // 设置模拟行为：当调用storedProcedure.execute()时抛出toThrow异常
        .when(storedProcedure)
        .execute(anyList(), any(CosmosStoredProcedureRequestOptions.class));
    when(toThrow.getSubStatusCode()).thenReturn(CosmosErrorCode.PRECONDITION_FAILED.get()); // 设置模拟行为：当调用toThrow.getSubStatusCode()时返回PRECONDITION_FAILED状态码

    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建带putIfNotExists条件的Put操作
    Delete delete = // 创建带deleteIfExists条件的Delete操作
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build();

    // Act Assert // 测试执行和断言阶段
    assertThatThrownBy(() -> handler.handle(Arrays.asList(put, delete))) // 使用AssertJ验证：执行handler.handle()方法时应抛出异常
        .isInstanceOf(NoMutationException.class); // 断言抛出的异常类型是NoMutationException（表示操作未导致数据变更）
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void handle_CosmosExceptionThrown_ShouldThrowExecutionException() { // 测试方法：验证当存储过程抛出一般Cosmos异常时，应转换为ExecutionException
    // Arrange // 测试准备阶段
    when(container.getScripts()).thenReturn(cosmosScripts); // 设置模拟行为：当调用container.getScripts()时返回模拟的cosmosScripts对象
    when(cosmosScripts.getStoredProcedure(anyString())).thenReturn(storedProcedure); // 设置模拟行为：当调用cosmosScripts.getStoredProcedure()时返回模拟的storedProcedure对象
    CosmosException toThrow = mock(CosmosException.class); // 创建CosmosException的模拟对象
    doThrow(toThrow) // 设置模拟行为：当调用storedProcedure.execute()时抛出toThrow异常
        .when(storedProcedure)
        .execute(anyList(), any(CosmosStoredProcedureRequestOptions.class));

    Put put1 = preparePut(); // 创建第一个Put操作对象
    Put put2 = preparePut(); // 创建第二个Put操作对象

    // Act Assert // 测试执行和断言阶段
    assertThatThrownBy(() -> handler.handle(Arrays.asList(put1, put2))) // 使用AssertJ验证：执行handler.handle()方法时应抛出异常
        .isInstanceOf(ExecutionException.class) // 断言抛出的异常类型是ExecutionException（表示存储执行失败）
        .hasCause(toThrow); // 断言异常的cause是toThrow（原始的CosmosException）
  }
}