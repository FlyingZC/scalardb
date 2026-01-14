package com.scalar.db.storage.cassandra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.datastax.driver.core.ResultSet;
import com.datastax.driver.core.Session;
import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.ConditionalExpression;
import com.scalar.db.api.Get;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.FilterableScanner;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.common.checker.OperationChecker;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Key;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class CassandraTest { // Cassandra存储实现的单元测试类，主要测试Get和Scan操作在不同条件下的处理逻辑

  private static final String METADATA_KEYSPACE = "scalardb"; // 元数据存储的Cassandra keyspace名称常量
  private static final int ANY_LIMIT = 100; // 测试中使用的任意限制值常量

  private Cassandra cassandra; // 被测试的Cassandra存储实例
  @Mock private ClusterManager clusterManager; // Mock的集群管理器，用于管理Cassandra集群连接
  @Mock private Session cassandraSession; // Mock的Cassandra会话对象，用于执行CQL语句
  @Mock private StatementHandlerManager handlers; // Mock的语句处理器管理器，用于获取各种操作的处理器
  @Mock private SelectStatementHandler handler; // Mock的选择语句处理器，用于处理Get和Scan操作
  @Mock private TableMetadataManager metadataManager; // Mock的表元数据管理器，用于获取表结构信息
  @Mock private OperationChecker operationChecker; // Mock的操作检查器，用于验证操作的有效性
  @Mock private TableMetadata tableMetadata; // Mock的表元数据对象，包含表的列定义等信息
  @Mock private ResultSet resultSet; // Mock的Cassandra结果集对象，表示查询结果
  @Mock private Key partitionKey; // Mock的分区键对象，用于构建Get和Scan操作的分区键

  @BeforeEach // 每个测试方法执行前的初始化方法
  public void setUp() throws Exception { // 设置测试环境，初始化Mock对象和Cassandra实例
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段
    when(clusterManager.getSession()).thenReturn(cassandraSession); // 配置clusterManager.getSession()返回mock的session
    Properties cassandraConfigProperties = new Properties(); // 创建Cassandra配置属性对象
    cassandraConfigProperties.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, METADATA_KEYSPACE); // 设置元数据keyspace名称
    cassandra = // 创建Cassandra实例，注入所有依赖的Mock对象
        new Cassandra(
            new DatabaseConfig(cassandraConfigProperties), // 使用配置属性创建DatabaseConfig
            clusterManager, // 注入Mock的集群管理器
            handlers, // 注入Mock的语句处理器管理器
            null, // 事务管理器为null，因为这是存储层测试
            metadataManager, // 注入Mock的表元数据管理器
            operationChecker); // 注入Mock的操作检查器
  }

  @Test // 测试方法标记
  public void get_WithoutConjunction_ShouldHandledWithOriginalGet() throws ExecutionException { // 测试没有条件表达式的Get操作应该使用原始的Get处理
    // Arrange // 准备阶段
    Get get = // 使用构建器创建Get操作对象
        Get.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projection("col1") // 设置投影列，只查询col1列
            .build(); // 构建Get对象
    when(handlers.select()).thenReturn(handler); // 配置handlers.select()返回Mock的handler
    when(handler.handle(any(Get.class))).thenReturn(resultSet); // 配置handler处理任何Get操作返回空结果集
    when(metadataManager.getTableMetadata(any(Get.class))).thenReturn(tableMetadata); // 配置获取表元数据返回Mock的tableMetadata

    // Act // 执行阶段
    Optional<Result> actual = cassandra.get(get); // 调用Cassandra的get方法执行查询

    // Assert // 断言阶段
    assertThat(actual.isPresent()).isFalse(); // 验证结果为空（因为resultSet是Mock的空结果）
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get参数捕获器
    verify(handler).handle(captor.capture()); // 验证handler.handle方法被调用，并捕获传入的参数
    Get actualGet = captor.getValue(); // 获取捕获到的Get对象
    assertThat(actualGet).isEqualTo(get); // 验证传入的Get对象与原始Get对象相等
  }

  @Test // 测试方法标记
  public void get_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 测试有条件表达式但没有投影列的Get操作应该去除投影列
      throws ExecutionException {
    // Arrange // 准备阶段
    Get get = // 使用构建器创建带条件表达式的Get操作对象
        Get.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Get对象
    when(handlers.select()).thenReturn(handler); // 配置handlers.select()返回Mock的handler
    when(handler.handle(any(Get.class))).thenReturn(resultSet); // 配置handler处理任何Get操作返回空结果集
    when(metadataManager.getTableMetadata(any(Get.class))).thenReturn(tableMetadata); // 配置获取表元数据返回Mock的tableMetadata

    // Act // 执行阶段
    Optional<Result> actual = cassandra.get(get); // 调用Cassandra的get方法执行查询

    // Assert // 断言阶段
    assertThat(actual.isPresent()).isFalse(); // 验证结果为空
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get参数捕获器
    verify(handler).handle(captor.capture()); // 验证handler.handle方法被调用，并捕获传入的参数
    Get actualGet = captor.getValue(); // 获取捕获到的Get对象
    assertThat(actualGet.getProjections()).isEmpty(); // 验证投影列为空（因为需要先获取所有列再过滤）
  }

  @Test // 测试方法标记
  public void get_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 测试有条件表达式和投影列的Get操作应该扩展投影列
      throws ExecutionException {
    // Arrange // 准备阶段
    Get get = // 使用构建器创建带条件表达式和投影列的Get操作对象
        Get.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections("col1") // 设置投影列，只查询col1列
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Get对象
    when(handlers.select()).thenReturn(handler); // 配置handlers.select()返回Mock的handler
    when(handler.handle(any(Get.class))).thenReturn(resultSet); // 配置handler处理任何Get操作返回空结果集
    when(metadataManager.getTableMetadata(any(Get.class))).thenReturn(tableMetadata); // 配置获取表元数据返回Mock的tableMetadata

    // Act // 执行阶段
    Optional<Result> actual = cassandra.get(get); // 调用Cassandra的get方法执行查询

    // Assert // 断言阶段
    assertThat(actual.isPresent()).isFalse(); // 验证结果为空
    ArgumentCaptor<Get> captor = ArgumentCaptor.forClass(Get.class); // 创建Get参数捕获器
    verify(handler).handle(captor.capture()); // 验证handler.handle方法被调用，并捕获传入的参数
    Get actualGet = captor.getValue(); // 获取捕获到的Get对象
    assertThat(actualGet.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证投影列包含了原始投影列和条件表达式中使用的列
  }

  @Test // 测试方法标记
  public void scan_WithLimitWithoutConjunction_ShouldHandledWithLimit() throws ExecutionException { // 测试没有条件表达式的Scan操作应该保留limit限制
    // Arrange // 准备阶段
    Scan scan = Scan.newBuilder().namespace("ns").table("tbl").all().limit(ANY_LIMIT).build(); // 创建带limit的Scan操作对象
    when(handlers.select()).thenReturn(handler); // 配置handlers.select()返回Mock的handler
    when(handler.handle(any(Scan.class))).thenReturn(resultSet); // 配置handler处理任何Scan操作返回空结果集
    when(metadataManager.getTableMetadata(any(Scan.class))).thenReturn(tableMetadata); // 配置获取表元数据返回Mock的tableMetadata

    // Act // 执行阶段
    Scanner actual = cassandra.scan(scan); // 调用Cassandra的scan方法执行扫描

    // Assert // 断言阶段
    assertThat(actual).isInstanceOf(ScannerImpl.class); // 验证返回的是ScannerImpl实例（普通的扫描器）
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan参数捕获器
    verify(handler).handle(captor.capture()); // 验证handler.handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 获取捕获到的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(ANY_LIMIT); // 验证limit值保持不变
  }

  @Test // 测试方法标记
  public void scan_WithLimitAndConjunction_ShouldHandledWithoutLimit() throws ExecutionException { // 测试有条件表达式的Scan操作应该移除limit限制
    // Arrange // 准备阶段
    Scan scan = // 创建带条件表达式和limit的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .all() // 扫描所有数据
            .where(mock(ConditionalExpression.class)) // 添加条件表达式（使用Mock对象）
            .limit(ANY_LIMIT) // 设置limit
            .build(); // 构建Scan对象
    when(handlers.select()).thenReturn(handler); // 配置handlers.select()返回Mock的handler
    when(handler.handle(any(Scan.class))).thenReturn(resultSet); // 配置handler处理任何Scan操作返回空结果集
    when(metadataManager.getTableMetadata(any(Scan.class))).thenReturn(tableMetadata); // 配置获取表元数据返回Mock的tableMetadata

    // Act // 执行阶段
    Scanner actual = cassandra.scan(scan); // 调用Cassandra的scan方法执行扫描

    // Assert // 断言阶段
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的是FilterableScanner实例（可过滤的扫描器）
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan参数捕获器
    verify(handler).handle(captor.capture()); // 验证handler.handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 获取捕获到的Scan对象
    assertThat(actualScan.getLimit()).isEqualTo(0); // 验证limit被设置为0（因为需要在应用层进行过滤）
  }

  @Test // 测试方法标记
  public void scan_WithConjunctionWithoutProjections_ShouldHandledWithoutProjections() // 测试有条件表达式但没有投影列的Scan操作应该去除投影列
      throws ExecutionException {
    // Arrange // 准备阶段
    Scan scan = // 创建带条件表达式的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .all() // 扫描所有数据
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Scan对象
    when(handlers.select()).thenReturn(handler); // 配置handlers.select()返回Mock的handler
    when(handler.handle(any(Scan.class))).thenReturn(resultSet); // 配置handler处理任何Scan操作返回空结果集
    when(metadataManager.getTableMetadata(any(Scan.class))).thenReturn(tableMetadata); // 配置获取表元数据返回Mock的tableMetadata

    // Act // 执行阶段
    Scanner actual = cassandra.scan(scan); // 调用Cassandra的scan方法执行扫描

    // Assert // 断言阶段
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的是FilterableScanner实例
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan参数捕获器
    verify(handler).handle(captor.capture()); // 验证handler.handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 获取捕获到的Scan对象
    assertThat(actualScan.getProjections()).isEmpty(); // 验证投影列为空
  }

  @Test // 测试方法标记
  public void scan_WithConjunctionAndProjections_ShouldHandledWithExtendedProjections() // 测试有条件表达式和投影列的Scan操作应该扩展投影列
      throws ExecutionException {
    // Arrange // 准备阶段
    Scan scan = // 创建带条件表达式和投影列的Scan操作对象
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间
            .table("tbl") // 设置表名
            .all() // 扫描所有数据
            .projections("col1") // 设置投影列
            .where(ConditionBuilder.column("col2").isLessThanInt(0)) // 添加条件表达式：col2 < 0
            .build(); // 构建Scan对象
    when(handlers.select()).thenReturn(handler); // 配置handlers.select()返回Mock的handler
    when(handler.handle(any(Scan.class))).thenReturn(resultSet); // 配置handler处理任何Scan操作返回空结果集
    when(metadataManager.getTableMetadata(any(Scan.class))).thenReturn(tableMetadata); // 配置获取表元数据返回Mock的tableMetadata

    // Act // 执行阶段
    Scanner actual = cassandra.scan(scan); // 调用Cassandra的scan方法执行扫描

    // Assert // 断言阶段
    assertThat(actual).isInstanceOf(FilterableScanner.class); // 验证返回的是FilterableScanner实例
    ArgumentCaptor<Scan> captor = ArgumentCaptor.forClass(Scan.class); // 创建Scan参数捕获器
    verify(handler).handle(captor.capture()); // 验证handler.handle方法被调用，并捕获传入的参数
    Scan actualScan = captor.getValue(); // 获取捕获到的Scan对象
    assertThat(actualScan.getProjections()).containsExactlyInAnyOrder("col1", "col2"); // 验证投影列包含了原始投影列和条件表达式中使用的列
  }
}
