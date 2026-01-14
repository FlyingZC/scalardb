package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.azure.cosmos.CosmosClient;
import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.common.FilterableScanner;
import com.scalar.db.common.checker.OperationChecker;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class CosmosTest { // Cosmos存储实现的单元测试类，验证Get、Scan、Put、Delete、Mutate等操作的行为，包括条件表达式处理、投影字段扩展、限制参数处理以及操作校验器的异常传播

  private static final int ANY_LIMIT = 100; // 测试中使用的任意限制值常量

  private Cosmos cosmos; // 被测试的Cosmos存储实例
  @Mock private CosmosClient cosmosClient; // 模拟的Azure Cosmos客户端对象，用于与Cosmos DB交互
  @Mock private SelectStatementHandler selectStatementHandler; // 模拟的SELECT语句处理器，负责处理查询操作
  @Mock private PutStatementHandler putStatementHandler; // 模拟的PUT语句处理器，负责处理插入/更新操作
  @Mock private DeleteStatementHandler deleteStatementHandler; // 模拟的DELETE语句处理器，负责处理删除操作
  @Mock private BatchHandler batchHandler; // 模拟的批处理处理器，负责处理批量操作
  @Mock private OperationChecker operationChecker; // 模拟的操作校验器，用于验证操作的有效性
  @Mock private ScannerImpl scanner; // 模拟的扫描器实现，用于返回查询结果
  @Mock private Key partitionKey; // 模拟的分区键对象，用于标识数据分区

  @BeforeEach
  public void setUp() throws Exception { // 测试方法执行前的初始化方法，创建并配置被测试的Cosmos实例
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动创建所有@Mock标注的模拟对象
    Properties cosmosConfigProperties = new Properties(); // 创建空的Cosmos配置属性对象
    cosmos = // 实例化Cosmos对象，注入所有依赖的模拟对象
        new Cosmos(
            new DatabaseConfig(cosmosConfigProperties), // 使用数据库配置包装器
            cosmosClient, // 注入Cosmos客户端
            selectStatementHandler, // 注入SELECT处理器
            putStatementHandler, // 注入PUT处理器
            deleteStatementHandler, // 注入DELETE处理器
            batchHandler, // 注入批处理器
            operationChecker); // 注入操作校验器
  }

  @Test
  public void get_WithoutConjunction_ShouldHandledWithOriginalGet() throws ExecutionException { // 测试场景：执行不带条件表达式的Get操作时，应使用原始的Get对象进行处理
    // Arrange
    Get get = // 构建Get操作对象，指定命名空间、表名、分区键和投影字段
        Get.newBuilder()
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(partitionKey) // 设置分区键
            .projection("col1") // 设置投影字段为"col1"
            .build(); // 构建Get对象
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // 模拟SELECT处理器返回空的扫描器

    // Act
    Optional<Result> actual = cosmos.get(get); // 执行Get操作，获取结果

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证结果为空，因为模拟的scanner返回空结果
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get类型参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证SELECT处理器被调用，并捕获传入的参数
    Get actualGet = captor.getValue(); // 获取捕获到的Get对象
    assertThat(actualGet).isEqualTo(get); // 验证传入的Get对象与原始Get对象相等，说明没有修改
  }

  @Test
  public void get_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 测试场景：执行带条件表达式但不带投影字段的Get操作时，应处理不带投影字段的查询
      throws ExecutionException {
    // Arrange
    Get get = // 构建带条件表达式的Get操作对象，但不指定投影字段
        Get.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Get对象
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // 模拟SELECT处理器返回扫描器

    // Act
    Optional<Result> actual = cosmos.get(get); // 执行Get操作

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证结果为空
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证处理器被调用
    Get actualGet = captor.getValue(); // 获取实际传入的Get对象
    assertThat(actualGet.getProjections()).isEmpty(); // 验证投影字段列表为空，说明条件字段未被自动添加到投影中
  }

  @Test
  public void get_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 测试场景：执行带条件表达式和投影字段的Get操作时，应将条件字段自动扩展到投影列表中
      throws ExecutionException {
    // Arrange
    Get get = // 构建带条件表达式和投影字段的Get操作对象
        Get.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections("col1") // 设置投影字段为"col1"
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Get对象
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // 模拟SELECT处理器返回扫描器

    // Act
    Optional<Result> actual = cosmos.get(get); // 执行Get操作

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证结果为空
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证处理器被调用
    Get actualGet = captor.getValue(); // 获取实际传入的Get对象
    assertThat(actualGet.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证投影字段包含原始投影"col1"和条件字段"col2"，说明条件字段被自动扩展
  }

  @Test
  public void scan_WithLimitWithoutConjunction_ShouldHandledWithLimit() throws ExecutionException { // 测试场景：执行带限制参数但不带条件表达式的Scan操作时，应保留限制参数
    // Arrange
    Scan scan = Scan.newBuilder().namespace("ns").table("tbl").all().limit(ANY_LIMIT).build(); // 构建带限制参数的Scan操作对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 模拟SELECT处理器返回扫描器

    // Act
    Scanner actual = cosmos.scan(scan); // 执行Scan操作

    // Assert
    assertThat(actual).isInstanceOf(ScannerImpl.class); // 验证返回的是ScannerImpl实例，说明是直接返回的扫描器
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证处理器被调用
    Scan actualScan = captor.getValue(); // 获取实际传入的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(ANY_LIMIT); // 验证限制参数保持为ANY_LIMIT，说明没有修改
  }

  @Test
  public void scan_WithLimitAndConjunction_ShouldHandledWithoutLimit() throws ExecutionException { // 测试场景：执行带限制参数和条件表达式的Scan操作时，应移除限制参数，使用FilterableScanner进行客户端过滤
    // Arrange
    Scan scan = // 构建带限制参数和条件表达式的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .all() // 查询所有记录
            .where(mock(ConditionalExpression.class)) // 添加模拟的条件表达式
            .limit(ANY_LIMIT) // 设置限制参数
            .build(); // 构建Scan对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 模拟SELECT处理器返回扫描器

    // Act
    Scanner actual = cosmos.scan(scan); // 执行Scan操作

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的是FilterableScanner实例，说明使用客户端过滤
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证处理器被调用
    Scan actualScan = captor.getValue(); // 获取实际传入的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(0); // 验证限制参数被设置为0，说明限制参数被移除，由FilterableScanner在客户端应用限制
  }

  @Test
  public void scan_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 测试场景：执行带条件表达式但不带投影字段的Scan操作时，应处理不带投影字段的查询
      throws ExecutionException {
    // Arrange
    Scan scan = // 构建带条件表达式但不带投影字段的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .all() // 查询所有记录
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Scan对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 模拟SELECT处理器返回扫描器

    // Act
    Scanner actual = cosmos.scan(scan); // 执行Scan操作

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的是FilterableScanner实例
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证处理器被调用
    Scan actualScan = captor.getValue(); // 获取实际传入的Scan对象
    assertThat(actualScan.getProjections()).isEmpty(); // 验证投影字段列表为空，说明条件字段未被自动添加
  }

  @Test
  public void scan_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 测试场景：执行带条件表达式和投影字段的Scan操作时，应将条件字段自动扩展到投影列表中
      throws ExecutionException {
    // Arrange
    Scan scan = // 构建带条件表达式和投影字段的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .all() // 查询所有记录
            .projections("col1") // 设置投影字段为"col1"
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Scan对象
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 模拟SELECT处理器返回扫描器

    // Act
    Scanner actual = cosmos.scan(scan); // 执行Scan操作

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的是FilterableScanner实例
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建参数捕获器
    verify(selectStatementHandler).handle(captor.capture()); // 验证处理器被调用
    Scan actualScan = captor.getValue(); // 获取实际传入的Scan对象
    assertThat(actualScan.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证投影字段包含原始投影"col1"和条件字段"col2"，说明条件字段被自动扩展
  }

  @Test
  public void
      get_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 测试场景：当操作校验器对Get操作抛出IllegalArgumentException时，应将异常传播给调用者
          throws ExecutionException {
    // Arrange
    Get get = Get.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建Get操作对象
    doThrow(IllegalArgumentException.class).when(operationChecker).check(get); // 模拟操作校验器抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> cosmos.get(get)).isInstanceOf(IllegalArgumentException.class); // 验证cosmos.get(get)抛出IllegalArgumentException
  }

  @Test
  public void
      scan_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 测试场景：当操作校验器对Scan操作抛出IllegalArgumentException时，应将异常传播给调用者
          throws ExecutionException {
    // Arrange
    Scan scan = Scan.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建Scan操作对象
    doThrow(IllegalArgumentException.class).when(operationChecker).check(scan); // 模拟操作校验器抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> cosmos.scan(scan)).isInstanceOf(IllegalArgumentException.class); // 验证cosmos.scan(scan)抛出IllegalArgumentException
  }

  @Test
  public void
      put_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 测试场景：当操作校验器对单个Put操作抛出IllegalArgumentException时，应将异常传播给调用者
          throws ExecutionException {
    // Arrange
    Put put = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建Put操作对象
    doThrow(IllegalArgumentException.class).when(operationChecker).check(put); // 模拟操作校验器抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> cosmos.put(put)).isInstanceOf(IllegalArgumentException.class); // 验证cosmos.put(put)抛出IllegalArgumentException
  }

  @Test
  public void
      put_MultiplePutsGiven_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 测试场景：当操作校验器对批量Put操作抛出IllegalArgumentException时，应将异常传播给调用者
          throws ExecutionException {
    // Arrange
    Put put1 = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建第一个Put操作对象
    Put put2 = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建第二个Put操作对象

    doThrow(IllegalArgumentException.class).when(operationChecker).check(Arrays.asList(put1, put2)); // 模拟操作校验器对批量操作抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> cosmos.put(Arrays.asList(put1, put2))) // 验证cosmos.put批量操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      delete_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 测试场景：当操作校验器对单个Delete操作抛出IllegalArgumentException时，应将异常传播给调用者
          throws ExecutionException {
    // Arrange
    Delete delete = // 构建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build();
    doThrow(IllegalArgumentException.class).when(operationChecker).check(delete); // 模拟操作校验器抛出IllegalArgumentException

    // Act Assert
    assertThatThrownBy(() -> cosmos.delete(delete)).isInstanceOf(IllegalArgumentException.class); // 验证cosmos.delete(delete)抛出IllegalArgumentException
  }

  @Test
  public void
      delete_MultipleDeletesGiven_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 测试场景：当操作校验器对批量Delete操作抛出IllegalArgumentException时，应将异常传播给调用者
          throws ExecutionException {
    // Arrange
    Delete delete1 = // 构建第一个Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build();
    Delete delete2 = // 构建第二个Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build();

    doThrow(IllegalArgumentException.class) // 模拟操作校验器对批量操作抛出IllegalArgumentException
        .when(operationChecker)
        .check(Arrays.asList(delete1, delete2));

    // Act Assert
    assertThatThrownBy(() -> cosmos.delete(Arrays.asList(delete1, delete2))) // 验证cosmos.delete批量操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      mutate_IllegalArgumentExceptionThrownByOperationChecker_ShouldThrowIllegalArgumentException() // 测试场景：当操作校验器对混合Mutate操作（包含Put和Delete）抛出IllegalArgumentException时，应将异常传播给调用者
          throws ExecutionException {
    // Arrange
    Put put = Put.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build(); // 构建Put操作对象
    Delete delete = // 构建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(partitionKey).build();

    doThrow(IllegalArgumentException.class) // 模拟操作校验器对混合操作列表抛出IllegalArgumentException
        .when(operationChecker)
        .check(Arrays.asList(put, delete));

    // Act Assert
    assertThatThrownBy(() -> cosmos.mutate(Arrays.asList(put, delete))) // 验证cosmos.mutate混合操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }
}