package com.scalar.db.storage.dynamo; // 定义DynamoDB存储实现的测试类包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库，用于验证测试结果
import static org.mockito.ArgumentMatchers.any; // 导入Mockito参数匹配器，用于匹配任意参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建查询条件
import com.scalar.db.api.ConditionalExpression; // 导入条件表达式接口
import com.scalar.db.api.Get; // 导入Get操作类，用于执行单行查询
import com.scalar.db.api.Result; // 导入Result接口，表示查询结果
import com.scalar.db.api.Scan; // 导入Scan操作类，用于执行范围查询
import com.scalar.db.api.Scanner; // 导入Scanner接口，用于遍历扫描结果
import com.scalar.db.common.FilterableScanner; // 导入可过滤扫描器，用于在客户端过滤结果
import com.scalar.db.common.checker.OperationChecker; // 导入操作检查器，用于验证操作的有效性
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于管理数据库连接配置
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作执行失败
import com.scalar.db.io.Key; // 导入Key类，用于表示主键
import com.scalar.db.storage.cassandra.ScannerImpl; // 导入Cassandra扫描器实现类（此处可能是复用）
import java.util.Optional; // 导入Optional类，用于包装可能为空的值
import java.util.Properties; // 导入Properties类，用于管理配置属性
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.mockito.ArgumentCaptor; // 导入参数捕获器，用于捕获方法调用时的参数
import org.mockito.Mock; // 导入Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito工具类，用于初始化Mock对象
import software.amazon.awssdk.services.dynamodb.DynamoDbClient; // 导入AWS DynamoDB客户端类

public class DynamoTest { // DynamoDB存储实现的单元测试类，用于测试Dynamo类的各种操作行为

  private static final int ANY_LIMIT = 100; // 定义测试用的任意限制值常量，用于测试分页限制功能

  private Dynamo dynamo; // 声明被测试的Dynamo实例对象，用于执行各种数据库操作
  @Mock private DynamoDbClient dynamoDbClient; // 使用Mock注解创建的DynamoDB客户端模拟对象，用于模拟AWS DynamoDB的底层调用
  @Mock private SelectStatementHandler selectStatementHandler; // 使用Mock注解创建的Select语句处理器模拟对象，用于处理查询操作
  @Mock private PutStatementHandler putStatementHandler; // 使用Mock注解创建的Put语句处理器模拟对象，用于处理插入操作
  @Mock private DeleteStatementHandler deleteStatementHandler; // 使用Mock注解创建的Delete语句处理器模拟对象，用于处理删除操作
  @Mock private BatchHandler batchHandler; // 使用Mock注解创建的批处理器模拟对象，用于处理批量操作
  @Mock private OperationChecker operationChecker; // 使用Mock注解创建的操作检查器模拟对象，用于验证操作的有效性
  @Mock private ScannerImpl scanner; // 使用Mock注解创建的扫描器模拟对象，用于模拟扫描结果
  @Mock private Key partitionKey; // 使用Mock注解创建的分区键模拟对象，用于模拟主键

  @BeforeEach // 标记在每个测试方法执行前运行的方法，用于初始化测试环境
  public void setUp() throws Exception { // 测试初始化方法，在每个测试方法执行前被调用，用于准备测试所需的Mock对象和Dynamo实例
    MockitoAnnotations.openMocks(this).close(); // 自动初始化所有使用@Mock注解的模拟对象，并关闭Mockito的注解处理器
    Properties dynamoConfigProperties = new Properties(); // 创建空的配置属性对象，用于配置DynamoDB连接参数
    dynamo = // 创建Dynamo实例对象，并注入所有依赖的模拟对象，用于测试Dynamo类的各种操作行为
        new Dynamo(
            new DatabaseConfig(dynamoConfigProperties), // 使用数据库配置对象创建Dynamo实例
            dynamoDbClient, // 注入DynamoDB客户端模拟对象
            selectStatementHandler, // 注入Select语句处理器模拟对象
            putStatementHandler, // 注入Put语句处理器模拟对象
            deleteStatementHandler, // 注入Delete语句处理器模拟对象
            batchHandler, // 注入批处理器模拟对象
            operationChecker); // 注入操作检查器模拟对象
  }

  @Test // 标记测试方法，用于测试不带条件的Get操作是否正确处理
  public void get_WithoutConjunction_ShouldHandledWithOriginalGet() throws ExecutionException { // 测试方法：验证不带连接条件的Get操作应该使用原始的Get对象处理
    // Arrange
    Get get = // 创建Get操作构建器，用于构建查询请求
        Get.newBuilder() // 开始构建Get操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(partitionKey) // 设置分区键为模拟的partitionKey对象
            .projection("col1") // 设置投影列，只查询col1列
            .build(); // 完成Get对象的构建
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // 设置Select语句处理器的模拟行为，当处理任意Get对象时返回模拟的扫描器

    // Act
    Optional<Result> actual = dynamo.get(get); // 调用Dynamo的get方法执行查询，将结果存储在actual变量中

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证查询结果为空，因为模拟的扫描器没有返回任何结果
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get类的参数捕获器，用于捕获传递给handle方法的Get对象
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler的handle方法被调用，并捕获传入的参数
    Get actualGet = captor.getValue(); // 从捕获器中获取实际传入的Get对象
    assertThat(actualGet).isEqualTo(get); // 验证实际传入的Get对象与原始Get对象相等，确保没有修改
  }

  @Test // 标记测试方法，用于测试带条件但不带投影的Get操作是否正确处理
  public void get_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 测试方法：验证带连接条件但不带投影的Get操作应该不带投影列处理
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange
    Get get = // 创建Get操作构建器，用于构建带条件的查询请求
        Get.newBuilder() // 开始构建Get操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(partitionKey) // 设置分区键为模拟的partitionKey对象
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置查询条件：col2列的值小于0
            .build(); // 完成Get对象的构建
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // 设置Select语句处理器的模拟行为，当处理任意Get对象时返回模拟的扫描器

    // Act
    Optional<Result> actual = dynamo.get(get); // 调用Dynamo的get方法执行带条件的查询，将结果存储在actual变量中

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证查询结果为空，因为模拟的扫描器没有返回任何结果
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get类的参数捕获器，用于捕获传递给handle方法的Get对象
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler的handle方法被调用，并捕获传入的参数
    Get actualGet = captor.getValue(); // 从捕获器中获取实际传入的Get对象
    assertThat(actualGet.getProjections()).isEmpty(); // 验证实际传入的Get对象的投影列为空，确保条件列没有被添加到投影中
  }

  @Test // 标记测试方法，用于测试带条件和投影的Get操作是否正确处理
  public void get_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 测试方法：验证带连接条件和投影的Get操作应该扩展投影列，包含条件列
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange
    Get get = // 创建Get操作构建器，用于构建带条件和投影的查询请求
        Get.newBuilder() // 开始构建Get操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(partitionKey) // 设置分区键为模拟的partitionKey对象
            .projections("col1") // 设置投影列，查询col1列
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置查询条件：col2列的值小于0
            .build(); // 完成Get对象的构建
    when(selectStatementHandler.handle(any(Get.class))).thenReturn(scanner); // 设置Select语句处理器的模拟行为，当处理任意Get对象时返回模拟的扫描器

    // Act
    Optional<Result> actual = dynamo.get(get); // 调用Dynamo的get方法执行带条件和投影的查询，将结果存储在actual变量中

    // Assert
    assertThat(actual.isPresent()).isFalse(); // 验证查询结果为空，因为模拟的扫描器没有返回任何结果
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get类的参数捕获器，用于捕获传递给handle方法的Get对象
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler的handle方法被调用，并捕获传入的参数
    Get actualGet = captor.getValue(); // 从捕获器中获取实际传入的Get对象
    assertThat(actualGet.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证实际传入的Get对象的投影列包含原始投影列col1和条件列col2
  }

  @Test // 标记测试方法，用于测试带限制但不带条件的Scan操作是否正确处理
  public void scan_WithLimitWithoutConjunction_ShouldHandledWithLimit() throws ExecutionException { // 测试方法：验证带限制但不带连接条件的Scan操作应该保留限制值
    // Arrange
    Scan scan = Scan.newBuilder().namespace("ns").table("tbl").all().limit(ANY_LIMIT).build(); // 创建Scan操作，设置命名空间、表名、扫描所有数据，并设置限制值为ANY_LIMIT
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 设置Select语句处理器的模拟行为，当处理该Scan对象时返回模拟的扫描器

    // Act
    Scanner actual = dynamo.scan(scan); // 调用Dynamo的scan方法执行扫描操作，将结果存储在actual变量中

    // Assert
    assertThat(actual).isInstanceOf(ScannerImpl.class); // 验证返回的扫描器是ScannerImpl类型，表示直接返回底层扫描器
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类的参数捕获器，用于捕获传递给handle方法的Scan对象
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler的handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(ANY_LIMIT); // 验证实际传入的Scan对象的限制值等于ANY_LIMIT，确保限制值被保留
  }

  @Test // 标记测试方法，用于测试带限制和条件的Scan操作是否正确处理
  public void scan_WithLimitAndConjunction_ShouldHandledWithoutLimit() throws ExecutionException { // 测试方法：验证带限制和连接条件的Scan操作应该移除限制值，因为需要在客户端过滤
    // Arrange
    Scan scan = // 创建Scan操作构建器，用于构建带条件和限制的扫描请求
        Scan.newBuilder() // 开始构建Scan操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 扫描所有数据
            .where(mock(ConditionalExpression.class)) // 设置模拟的条件表达式
            .limit(ANY_LIMIT) // 设置限制值为ANY_LIMIT
            .build(); // 完成Scan对象的构建
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 设置Select语句处理器的模拟行为，当处理该Scan对象时返回模拟的扫描器

    // Act
    Scanner actual = dynamo.scan(scan); // 调用Dynamo的scan方法执行带条件和限制的扫描操作，将结果存储在actual变量中

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的扫描器是FilterableScanner类型，表示需要在客户端过滤结果
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类的参数捕获器，用于捕获传递给handle方法的Scan对象
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler的handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(0); // 验证实际传入的Scan对象的限制值为0，确保限制值被移除，因为需要在客户端过滤
  }

  @Test // 标记测试方法，用于测试带条件但不带投影的Scan操作是否正确处理
  public void scan_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 测试方法：验证带连接条件但不带投影的Scan操作应该不带投影列处理
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange
    Scan scan = // 创建Scan操作构建器，用于构建带条件的扫描请求
        Scan.newBuilder() // 开始构建Scan操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 扫描所有数据
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置查询条件：col2列的值小于0
            .build(); // 完成Scan对象的构建
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 设置Select语句处理器的模拟行为，当处理该Scan对象时返回模拟的扫描器

    // Act
    Scanner actual = dynamo.scan(scan); // 调用Dynamo的scan方法执行带条件的扫描操作，将结果存储在actual变量中

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的扫描器是FilterableScanner类型，表示需要在客户端过滤结果
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类的参数捕获器，用于捕获传递给handle方法的Scan对象
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler的handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getProjections()).isEmpty(); // 验证实际传入的Scan对象的投影列为空，确保条件列没有被添加到投影中
  }

  @Test // 标记测试方法，用于测试带条件和投影的Scan操作是否正确处理
  public void scan_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 测试方法：验证带连接条件和投影的Scan操作应该扩展投影列，包含条件列
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange
    Scan scan = // 创建Scan操作构建器，用于构建带条件和投影的扫描请求
        Scan.newBuilder() // 开始构建Scan操作
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 扫描所有数据
            .projections("col1") // 设置投影列，扫描col1列
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 设置查询条件：col2列的值小于0
            .build(); // 完成Scan对象的构建
    when(selectStatementHandler.handle(scan)).thenReturn(scanner); // 设置Select语句处理器的模拟行为，当处理该Scan对象时返回模拟的扫描器

    // Act
    Scanner actual = dynamo.scan(scan); // 调用Dynamo的scan方法执行带条件和投影的扫描操作，将结果存储在actual变量中

    // Assert
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的扫描器是FilterableScanner类型，表示需要在客户端过滤结果
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan类的参数捕获器，用于捕获传递给handle方法的Scan对象
    verify(selectStatementHandler).handle(captor.capture()); // 验证selectStatementHandler的handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 从捕获器中获取实际传入的Scan对象
    assertThat(actualScan.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证实际传入的Scan对象的投影列包含原始投影列col1和条件列col2
  }
}