package com.scalar.db.common.checker;

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ断言库
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ断言库
import static org.assertj.core.api.Assertions.catchException; // 导入AssertJ断言库
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow; // 导入JUnit断言方法
import static org.mockito.Mockito.any; // 导入Mockito工具
import static org.mockito.Mockito.when; // 导入Mockito工具

import com.scalar.db.api.ConditionBuilder; // 导入Mockito注解
import com.scalar.db.api.ConditionalExpression.Operator; // 导入Mockito注解
import com.scalar.db.api.Delete; // 导入Mockito注解
import com.scalar.db.api.Get; // 导入Mockito注解
import com.scalar.db.api.Insert; // 导入Mockito注解
import com.scalar.db.api.Mutation; // 导入Mockito注解
import com.scalar.db.api.MutationCondition; // 导入Mockito注解
import com.scalar.db.api.Put; // 导入Mockito注解
import com.scalar.db.api.Scan; // 导入Mockito注解
import com.scalar.db.api.Scan.Ordering; // 导入Mockito注解
import com.scalar.db.api.StorageInfo; // 导入Mockito注解
import com.scalar.db.api.TableMetadata; // 导入Mockito注解
import com.scalar.db.api.Update; // 导入Mockito注解
import com.scalar.db.api.Upsert; // 导入Mockito注解
import com.scalar.db.common.StorageInfoImpl; // 导入Mockito注解
import com.scalar.db.common.StorageInfoProvider; // 导入Mockito注解
import com.scalar.db.common.TableMetadataManager; // 导入Mockito注解
import com.scalar.db.config.DatabaseConfig; // 导入Mockito注解
import com.scalar.db.exception.storage.ExecutionException; // 导入Mockito注解
import com.scalar.db.io.DataType; // 导入Mockito注解
import com.scalar.db.io.IntColumn; // 导入Mockito注解
import com.scalar.db.io.Key; // 导入Mockito注解
import java.util.Arrays; // 导入Mockito注解
import java.util.Collections; // 导入Mockito注解
import java.util.List; // 导入Mockito注解
import org.junit.jupiter.api.BeforeEach; // 导入Mockito注解
import org.junit.jupiter.api.Test; // 导入Mockito注解
import org.junit.jupiter.params.ParameterizedTest; // 导入Mockito注解
import org.junit.jupiter.params.provider.EnumSource; // 导入Mockito注解
import org.mockito.Mock; // 导入Mockito注解
import org.mockito.MockitoAnnotations; // 导入Mockito注解

public class OperationCheckerTest { // 测试类:用于测试OperationChecker(操作检查器)的各种验证逻辑

  private static final String NAMESPACE = "n1"; // 定义测试用的命名空间常量
  private static final String TABLE_NAME = "t1"; // 定义测试用的表名常量
  private static final String PKEY1 = "p1"; // 定义分区键列名常量
  private static final String PKEY2 = "p2"; // 定义分区键列名常量
  private static final String CKEY1 = "c1"; // 定义聚簇键列名常量
  private static final String CKEY2 = "c2"; // 定义聚簇键列名常量
  private static final String COL1 = "v1"; // 定义普通列名常量
  private static final String COL2 = "v2"; // 定义普通列名常量
  private static final String COL3 = "v3"; // 定义普通列名常量
  private static final StorageInfo STORAGE_INFO = // 定义测试用的存储信息常量
      new StorageInfoImpl(
          "cassandra", StorageInfo.MutationAtomicityUnit.PARTITION, Integer.MAX_VALUE, false);

  @Mock private DatabaseConfig databaseConfig; // 创建表元数据管理器的模拟对象
  @Mock private TableMetadataManager metadataManager; // 创建存储信息提供者的模拟对象
  @Mock private StorageInfoProvider storageInfoProvider;
  private OperationChecker operationChecker; // 声明操作检查器实例

  @BeforeEach // 在每个测试方法执行前运行的初始化方法
  public void setUp() throws Exception { // 初始化测试环境,设置模拟对象和默认表元数据
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解,自动注入@Mock标记的模拟对象

    // Dummy metadata
    when(metadataManager.getTableMetadata(any()))
        .thenReturn(
            TableMetadata.newBuilder() // 使用构建器模式创建表元数据
                .addColumn(PKEY1, DataType.INT) // 添加列定义
                .addColumn(PKEY2, DataType.TEXT) // 添加列定义
                .addColumn(CKEY1, DataType.INT) // 添加列定义
                .addColumn(CKEY2, DataType.TEXT) // 添加列定义
                .addColumn(COL1, DataType.INT) // 添加列定义
                .addColumn(COL2, DataType.DOUBLE) // 添加列定义
                .addColumn(COL3, DataType.BOOLEAN) // 添加列定义
                .addPartitionKey(PKEY1) // 添加分区键
                .addPartitionKey(PKEY2) // 添加分区键
                .addClusteringKey(CKEY1, Scan.Ordering.Order.ASC) // 添加聚簇键
                .addClusteringKey(CKEY2, Scan.Ordering.Order.DESC) // 添加聚簇键
                .addSecondaryIndex(COL1) // 添加二级索引
                .build());

    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例
  }

  @Test // 测试方法注解
  public void whenCheckingOperationWithWrongTable_shouldThrowIllegalArgumentException()
      throws ExecutionException {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Returning null means table not found
    when(metadataManager.getTableMetadata(any())).thenReturn(null); // 设置模拟对象的行为

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingGetOperationWithAllValidArguments_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(get)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingGetOperationWithInvalidProjections_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, "v4"); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithInvalidPartitionKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, "p3", "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithInvalidPartitionKeyType_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, "1", PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithInvalidClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, "c3", "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithInvalidClusteringKeyType_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, "2", CKEY2, "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithoutAnyClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithAllValidArguments_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithoutAnyClusteringKey_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithPartialClusteringKey_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.ofInt(CKEY1, 1);
    Key endClusteringKey = Key.ofInt(CKEY1, 9);
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithoutAnyEndClusteringKey_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithReverseOrderings_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.desc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.asc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithPartialOrdering_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithEmptyOrdering_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanAllOperationWithCrossPartitionScanEnabledWithConditionAndOrdering_shouldNotThrow()
          throws ExecutionException {
    // Arrange
    TableMetadata metadata =
        TableMetadata.newBuilder() // 使用构建器模式创建表元数据
            .addColumn(PKEY1, DataType.BLOB) // 添加列定义
            .addColumn(COL1, DataType.INT) // 添加列定义
            .addColumn(COL2, DataType.BLOB) // 添加列定义
            .addPartitionKey(PKEY1) // 添加分区键
            .build();
    when(metadataManager.getTableMetadata(any())).thenReturn(metadata); // 设置模拟对象的行为
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .all()
            .where(ConditionBuilder.column(COL1).isEqualToInt(10)) // 创建条件表达式
            .ordering(Scan.Ordering.asc(COL1)) // 设置排序
            .ordering(Scan.Ordering.desc(COL2)) // 设置排序
            .build();
    when(databaseConfig.isCrossPartitionScanEnabled()).thenReturn(true); // 设置模拟对象的行为
    when(databaseConfig.isCrossPartitionScanOrderingEnabled()).thenReturn(true); // 设置模拟对象的行为
    when(databaseConfig.isCrossPartitionScanFilteringEnabled()).thenReturn(true); // 设置模拟对象的行为

    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    // Act Assert
    assertDoesNotThrow(() -> operationChecker.check(scan));
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithInvalidProjections_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, "v4"); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithInvalidPartitionKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, "p3", "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithInvalidClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, "c3", "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, "c3", "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithInvalidClusteringKeyRange_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.ofInt(CKEY1, 2);
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithEmptyClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of();
    Key endClusteringKey = Key.of();
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithNegativeLimitNumber_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = -10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingScanOperationWithInvalidOrderings_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.desc(CKEY1)) // 设置排序
            .ordering(Scan.Ordering.desc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithInvalidPartialOrdering_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key startClusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, CKEY2, "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY2)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingPutOperationWithAllValidArguments_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfNotExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(put)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingPutOperationWithNullValue_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfNotExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1D) // 设置列值
            .booleanValue(COL3, null) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(put)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingPutOperationWithoutAnyCondition_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(put)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithInvalidPartitionKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, "c3", "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithInvalidClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, "c3", "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithoutAnyClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    MutationCondition condition = ConditionBuilder.putIfNotExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingPutOperationWithInvalidValues_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue("v4", true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingPutOperationWithInvalidValueType_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfNotExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .textValue(COL1, "1") // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithInvalidPutIfCondition_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.putIf(ConditionBuilder.column(COL1).isEqualToText("1")).build(); // 构建操作对象
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithInvalidPutIfConditionWithIsNull_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.putIf( // 创建条件表达式
                ConditionBuilder.buildConditionalExpression( // 创建条件表达式
                    IntColumn.of(COL1, 1), Operator.IS_NULL))
            .build(); // 构建操作对象
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithInvalidPutIfConditionWithIsNotNull_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.putIf( // 创建条件表达式
                ConditionBuilder.buildConditionalExpression( // 创建条件表达式
                    IntColumn.of(COL1, 1), Operator.IS_NOT_NULL))
            .build(); // 构建操作对象
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithDeleteIfExistsCondition_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.deleteIfExists(); // 创建条件表达式
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingPutOperationWithDeleteIfCondition_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.deleteIf(ConditionBuilder.column("dummy").isEqualToText("dummy")).build(); // 构建操作对象
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithPartitionKeyWithNullTextValue_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.newBuilder().addInt(PKEY1, 1).addText(PKEY2, null).build(); // 构建操作对象
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithPartitionKeyWithEmptyTextValue_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, ""); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithClusteringKeyWithNullTextValue_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.newBuilder().addInt(CKEY1, 2).addText(CKEY2, null).build(); // 构建操作对象
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithClusteringKeyWithEmptyTextValue_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, ""); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .doubleValue(COL2, 0.1) // 设置列值
            .booleanValue(COL3, true) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithPartitionKeyWithNullBlobValue_shouldThrowIllegalArgumentException()
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any()))
        .thenReturn(
            TableMetadata.newBuilder() // 使用构建器模式创建表元数据
                .addColumn(PKEY1, DataType.BLOB) // 添加列定义
                .addColumn(CKEY1, DataType.BLOB) // 添加列定义
                .addColumn(COL1, DataType.INT) // 添加列定义
                .addPartitionKey(PKEY1) // 添加分区键
                .addClusteringKey(CKEY1) // 添加聚簇键
                .build()); // 构建表元数据对象

    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    Key partitionKey = Key.ofBlob(PKEY1, (byte[]) null);
    Key clusteringKey = Key.ofBlob(CKEY1, new byte[] {1, 1, 1});
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithPartitionKeyWithEmptyBlobValue_shouldThrowIllegalArgumentException()
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any()))
        .thenReturn(
            TableMetadata.newBuilder() // 使用构建器模式创建表元数据
                .addColumn(PKEY1, DataType.BLOB) // 添加列定义
                .addColumn(CKEY1, DataType.BLOB) // 添加列定义
                .addColumn(COL1, DataType.INT) // 添加列定义
                .addPartitionKey(PKEY1) // 添加分区键
                .addClusteringKey(CKEY1) // 添加聚簇键
                .build()); // 构建表元数据对象

    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    Key partitionKey = Key.ofBlob(PKEY1, new byte[0]);
    Key clusteringKey = Key.ofBlob(CKEY1, new byte[] {1, 1, 1});
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithClusteringKeyWithNullBlobValue_shouldThrowIllegalArgumentException()
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any()))
        .thenReturn(
            TableMetadata.newBuilder() // 使用构建器模式创建表元数据
                .addColumn(PKEY1, DataType.BLOB) // 添加列定义
                .addColumn(CKEY1, DataType.BLOB) // 添加列定义
                .addColumn(COL1, DataType.INT) // 添加列定义
                .addPartitionKey(PKEY1) // 添加分区键
                .addClusteringKey(CKEY1) // 添加聚簇键
                .build()); // 构建表元数据对象

    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    Key partitionKey = Key.ofBlob(PKEY1, new byte[] {1, 1, 1});
    Key clusteringKey = Key.ofBlob(CKEY1, (byte[]) null);
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingPutOperationWithClusteringKeyWithEmptyBlobValue_shouldThrowIllegalArgumentException()
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any()))
        .thenReturn(
            TableMetadata.newBuilder() // 使用构建器模式创建表元数据
                .addColumn(PKEY1, DataType.BLOB) // 添加列定义
                .addColumn(CKEY1, DataType.BLOB) // 添加列定义
                .addColumn(COL1, DataType.INT) // 添加列定义
                .addPartitionKey(PKEY1) // 添加分区键
                .addClusteringKey(CKEY1) // 添加聚簇键
                .build()); // 构建表元数据对象

    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    Key partitionKey = Key.ofBlob(PKEY1, new byte[] {1, 1, 1});
    Key clusteringKey = Key.ofBlob(CKEY1, new byte[0]);
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(put)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingDeleteOperationWithAllValidArguments_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.deleteIf(ConditionBuilder.column(COL1).isEqualToInt(1)).build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(delete)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void whenCheckingDeleteOperationWithoutAnyCondition_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(delete)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithInvalidPartitionKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, "p3", "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.deleteIfExists(); // 创建条件表达式
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithInvalidClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, "c3", "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.deleteIfExists(); // 创建条件表达式
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithoutAnyClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    MutationCondition condition = ConditionBuilder.deleteIfExists(); // 创建条件表达式
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingDeleteOperationWithPutIfCondition_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.putIf(ConditionBuilder.column("dummy").isEqualToText("dummy")).build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithPutIfExistsCondition_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfExists(); // 创建条件表达式
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithPutIfNotExistsCondition_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition = ConditionBuilder.putIfNotExists(); // 创建条件表达式
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithInvalidDeleteIfCondition_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.deleteIf(ConditionBuilder.column(COL1).isEqualToText("1")).build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithInvalidDeleteIfConditionWithIsNull_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.deleteIf( // 创建条件表达式
                ConditionBuilder.buildConditionalExpression( // 创建条件表达式
                    IntColumn.of(COL1, 1), Operator.IS_NULL))
            .build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingDeleteOperationWithInvalidDeleteIfConditionWithIsNotNull_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    MutationCondition condition =
        ConditionBuilder.deleteIf( // 创建条件表达式
                ConditionBuilder.buildConditionalExpression( // 创建条件表达式
                    IntColumn.of(COL1, 1), Operator.IS_NOT_NULL))
            .build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .condition(condition)
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(delete)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingMutateOperationWithAllValidArguments_shouldNotThrowAnyException()
      throws ExecutionException {
    // Arrange
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // 设置模拟对象的行为

    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val1"); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(Arrays.asList(put, delete))) // 验证调用操作检查器时不抛出异常
        .doesNotThrowAnyException(); // 断言不抛出任何异常
  }

  @Test // 测试方法注解
  public void whenCheckingMutateOperationWithEmptyMutations_shouldThrowIllegalArgumentException() {
    // Arrange

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(Collections.emptyList())) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingMutateOperationWithMutationsWithDifferentPartitionKeys_shouldThrowIllegalArgumentException()
          throws ExecutionException {
    // Arrange
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // 设置模拟对象的行为

    Key partitionKey1 = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key partitionKey2 = Key.of(PKEY1, 2, PKEY2, "val2"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val3"); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey1) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey2) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(put, delete))) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingMutateOperationWithMutationsWithSameTableAndPartitionKeyButDifferentNamespace_shouldThrowIllegalArgumentException()
          throws ExecutionException {
    // Arrange
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // 设置模拟对象的行为

    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val3"); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace("n2")
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(put, delete))) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingMutateOperationWithMutationsWithPutWithInvalidClusteringKey_shouldThrowIllegalArgumentException()
          throws ExecutionException {
    // Arrange
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // 设置模拟对象的行为

    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key invalidClusteringKey = Key.of(CKEY1, 2, "c3", "val3"); // 创建聚簇键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val3"); // 创建聚簇键
    Put put =
        Put.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(invalidClusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象
    Delete delete =
        Delete.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(put, delete))) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingMutateOperationWithMutationsWithUnsupportedMutations_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.of(PKEY1, 1, PKEY2, "val1"); // 创建分区键
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val3"); // 创建聚簇键
    Insert insert =
        Insert.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象
    Upsert upsert =
        Upsert.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象
    Update update =
        Update.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .intValue(COL1, 1) // 设置列值
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(Collections.singletonList(insert))) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
    assertThatThrownBy(() -> operationChecker.check(Collections.singletonList(upsert))) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
    assertThatThrownBy(() -> operationChecker.check(Collections.singletonList(update))) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingGetOperationWithIndexedColumnAsPartitionKey_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.ofInt(COL1, 1);
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(get)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithNonIndexedColumnAsPartitionKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.ofDouble(COL2, 0.1d);
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithIndexedColumnAsPartitionKeyButWrongType_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.ofText(COL1, "1");
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetOperationWithIndexedColumnAsPartitionKeyWithClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.ofInt(COL1, 1);
    Key clusteringKey = Key.of(CKEY1, 2, CKEY2, "val2"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚簇键
            .projections(projections) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingGetWithIndexOperationWithProperArguments_shouldNotThrowAnyException() {
    // Arrange
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.ofInt(COL1, 1))
            .projections(COL1, COL2, COL3) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(get)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetWithIndexOperationWithMultipleIndexedColumns_shouldThrowIllegalArgumentException() {
    // Arrange
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.of(COL1, 1, COL2, 1.23))
            .projections(COL1, COL2, COL3) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetWithIndexOperationWithNonIndexedColumn_shouldThrowIllegalArgumentException() {
    // Arrange
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.ofDouble(COL2, 1.23))
            .projections(COL1, COL2, COL3) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingGetWithIndexOperationWithIndexedColumnButWrongType_shouldThrowIllegalArgumentException() {
    // Arrange
    Get get =
        Get.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.ofDouble(COL1, 1.0))
            .projections(COL1, COL2, COL3) // 设置投影列
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(get)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithIndexedColumnAsPartitionKey_shouldNotThrowAnyException() {
    // Arrange
    Key partitionKey = Key.ofInt(COL1, 1);
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithNonIndexedColumnAsPartitionKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.ofDouble(COL2, 0.1d);
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithIndexedColumnAsPartitionKeyButWrongType_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.ofText(COL1, "1");
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithIndexedColumnAsPartitionKeyWithClusteringKey_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.ofInt(COL1, 1);
    Key startClusteringKey = Key.of(CKEY1, 2, "c3", "val1"); // 创建聚簇键
    Key endClusteringKey = Key.of(CKEY1, 2, "c3", "val9"); // 创建聚簇键
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .start(startClusteringKey) // 设置起始聚簇键
            .end(endClusteringKey) // 设置结束聚簇键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanOperationWithIndexedColumnAsPartitionKeyWithOrderings_shouldThrowIllegalArgumentException() {
    // Arrange
    Key partitionKey = Key.ofInt(COL1, 1);
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .ordering(Scan.Ordering.asc(CKEY1)) // 设置排序
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingScanWithIndexOperationWithProperArguments_shouldNotThrowAnyException() {
    // Arrange
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.ofInt(COL1, 1))
            .projections(COL1, COL2, COL3) // 设置投影列
            .limit(10) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanWithIndexOperationWithMultipleIndexedColumns_shouldThrowIllegalArgumentException() {
    // Arrange
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.of(COL1, 1, COL2, 1.23))
            .projections(COL1, COL2, COL3) // 设置投影列
            .limit(10) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanWithIndexOperationWithNonIndexedColumn_shouldThrowIllegalArgumentException() {
    // Arrange
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.ofDouble(COL2, 1.23))
            .projections(COL1, COL2, COL3) // 设置投影列
            .limit(10) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanWithIndexOperationWithIndexedColumnButWrongType_shouldThrowIllegalArgumentException() {
    // Arrange
    Scan scan =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .indexKey(Key.ofDouble(COL1, 1.0))
            .projections(COL1, COL2, COL3) // 设置投影列
            .limit(10) // 设置结果数量限制
            .build(); // 构建操作对象

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scan)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void whenCheckingScanAllOperationWithAllValidArguments_shouldNotThrowAnyException() {
    // Arrange
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = 10;
    Scan scanAll =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .all()
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象
    when(databaseConfig.isCrossPartitionScanEnabled()).thenReturn(true); // 设置模拟对象的行为
    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    // Act Assert
    assertThatCode(() -> operationChecker.check(scanAll)).doesNotThrowAnyException(); // 验证调用操作检查器时不抛出异常
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanAllOperationWithNegativeLimitNumber_shouldThrowIllegalArgumentException() {
    // Arrange
    List<String> projections = Arrays.asList(COL1, COL2, COL3); // 创建列表
    int limit = -10;
    Scan scanAll =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .all()
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象
    when(databaseConfig.isCrossPartitionScanEnabled()).thenReturn(true); // 设置模拟对象的行为
    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scanAll)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanAllOperationWithInvalidProjections_shouldThrowIllegalArgumentException() {
    // Arrange
    List<String> projections = Arrays.asList(COL1, COL2, "v4"); // 创建列表
    int limit = 10;
    Scan scanAll =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .all()
            .projections(projections) // 设置投影列
            .limit(limit) // 设置结果数量限制
            .build(); // 构建操作对象
    when(databaseConfig.isCrossPartitionScanEnabled()).thenReturn(true); // 设置模拟对象的行为
    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scanAll)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanAllOperationWithCrossPartitionScanDisabled_shouldThrowIllegalArgumentException() {
    // Arrange
    Scan scanAll =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .all()
            .projections(Arrays.asList(COL1, COL2, COL3)) // 设置投影列
            .limit(10) // 设置结果数量限制
            .build(); // 构建操作对象
    when(databaseConfig.isCrossPartitionScanEnabled()).thenReturn(false); // 设置模拟对象的行为
    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scanAll)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanAllOperationWithOrderingsButCrossPartitionScanOrderingDisabled_shouldThrowIllegalArgumentException() {
    // Arrange
    Scan scanAll =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .all()
            .projections(Arrays.asList(COL1, COL2, COL3)) // 设置投影列
            .ordering(Ordering.desc(COL1)) // 设置排序
            .limit(10) // 设置结果数量限制
            .build(); // 构建操作对象
    when(databaseConfig.isCrossPartitionScanEnabled()).thenReturn(true); // 设置模拟对象的行为
    when(databaseConfig.isCrossPartitionScanOrderingEnabled()).thenReturn(false); // 设置模拟对象的行为
    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scanAll)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @Test // 测试方法注解
  public void
      whenCheckingScanAllOperationWithConjunctionsButCrossPartitionScanFilteringDisabled_shouldThrowIllegalArgumentException() {
    // Arrange
    Scan scanAll =
        Scan.newBuilder() // 创建操作对象
            .namespace(NAMESPACE) // 设置命名空间
            .table(TABLE_NAME) // 设置表名
            .all()
            .where(ConditionBuilder.column(COL3).isEqualToText("aaa")) // 创建条件表达式
            .projections(Arrays.asList(COL1, COL2, COL3)) // 设置投影列
            .limit(10) // 设置结果数量限制
            .build(); // 构建操作对象
    when(databaseConfig.isCrossPartitionScanEnabled()).thenReturn(true); // 设置模拟对象的行为
    when(databaseConfig.isCrossPartitionScanFilteringEnabled()).thenReturn(false); // 设置模拟对象的行为
    operationChecker = new OperationChecker(databaseConfig, metadataManager, storageInfoProvider); // 创建操作检查器实例

    // Act Assert
    assertThatThrownBy(() -> operationChecker.check(scanAll)) // 验证调用操作检查器时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
  }

  @ParameterizedTest // 参数化测试注解
  @EnumSource(StorageInfo.MutationAtomicityUnit.class)
  public void check_MutationsGiven_ForAtomicityUnit_ShouldBehaveCorrectly(
      StorageInfo.MutationAtomicityUnit mutationAtomicityUnit) throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any()))
        .thenReturn(
            TableMetadata.newBuilder() // 使用构建器模式创建表元数据
                .addColumn(PKEY1, DataType.INT) // 添加列定义
                .addColumn(CKEY1, DataType.INT) // 添加列定义
                .addColumn(COL1, DataType.INT) // 添加列定义
                .addPartitionKey(PKEY1) // 添加分区键
                .addClusteringKey(CKEY1) // 添加聚簇键
                .build()); // 构建表元数据对象

    StorageInfo storageInfo1 =
        new StorageInfoImpl("s1", mutationAtomicityUnit, Integer.MAX_VALUE, false);
    StorageInfo storageInfo2 =
        new StorageInfoImpl(
            "s2", StorageInfo.MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, false);
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo1); // 设置模拟对象的行为
    when(storageInfoProvider.getStorageInfo("ns2")).thenReturn(storageInfo1); // 设置模拟对象的行为
    when(storageInfoProvider.getStorageInfo("other_ns")).thenReturn(storageInfo2); // 设置模拟对象的行为

    List<Mutation> mutationsWithinRecord =
        Arrays.asList( // 创建列表
            Put.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚簇键
                .intValue(COL1, 0) // 设置列值
                .build(),
            Delete.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚簇键
                .build());
    List<Mutation> mutationsWithinPartition =
        Arrays.asList( // 创建列表
            Put.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚簇键
                .intValue(COL1, 0) // 设置列值
                .build(),
            Delete.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 2)) // 设置聚簇键
                .build());
    List<Mutation> mutationsWithinTable =
        Arrays.asList( // 创建列表
            Put.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚簇键
                .intValue(COL1, 0) // 设置列值
                .build(),
            Delete.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl")
                .partitionKey(Key.ofInt(PKEY1, 1)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 2)) // 设置聚簇键
                .build());
    List<Mutation> mutationsWithinNamespace =
        Arrays.asList( // 创建列表
            Put.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl1")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚簇键
                .intValue(COL1, 0) // 设置列值
                .build(),
            Delete.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl2")
                .partitionKey(Key.ofInt(PKEY1, 1)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 2)) // 设置聚簇键
                .build());
    List<Mutation> mutationsWithinStorage =
        Arrays.asList( // 创建列表
            Put.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl1")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚簇键
                .intValue(COL1, 0) // 设置列值
                .build(),
            Delete.newBuilder() // 创建操作对象
                .namespace("ns2")
                .table("tbl2")
                .partitionKey(Key.ofInt(PKEY1, 1)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 2)) // 设置聚簇键
                .build());
    List<Mutation> mutationsAcrossStorages =
        Arrays.asList( // 创建列表
            Put.newBuilder() // 创建操作对象
                .namespace("ns")
                .table("tbl1")
                .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚簇键
                .intValue(COL1, 0) // 设置列值
                .build(),
            Delete.newBuilder() // 创建操作对象
                .namespace("other_ns")
                .table("tbl2")
                .partitionKey(Key.ofInt(PKEY1, 1)) // 设置分区键
                .clusteringKey(Key.ofInt(CKEY1, 2)) // 设置聚簇键
                .build());

    // Act
    Exception exceptionForMutationsWithinRecord =
        catchException(() -> operationChecker.check(mutationsWithinRecord));
    Exception exceptionForMutationsWithinPartition =
        catchException(() -> operationChecker.check(mutationsWithinPartition));
    Exception exceptionForMutationsWithinTable =
        catchException(() -> operationChecker.check(mutationsWithinTable));
    Exception exceptionForMutationsWithinNamespace =
        catchException(() -> operationChecker.check(mutationsWithinNamespace));
    Exception exceptionForMutationsWithinStorage =
        catchException(() -> operationChecker.check(mutationsWithinStorage));
    Exception exceptionForMutationsAcrossStorages =
        catchException(() -> operationChecker.check(mutationsAcrossStorages));

    // Assert
    switch (mutationAtomicityUnit) {
      case RECORD:
        assertThat(exceptionForMutationsWithinRecord).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinPartition)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsWithinTable).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsWithinNamespace)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsWithinStorage).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsAcrossStorages)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        break;
      case PARTITION:
        assertThat(exceptionForMutationsWithinRecord).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinPartition).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinTable).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsWithinNamespace)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsWithinStorage).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsAcrossStorages)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        break;
      case TABLE:
        assertThat(exceptionForMutationsWithinRecord).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinPartition).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinTable).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinNamespace)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsWithinStorage).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsAcrossStorages)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        break;
      case NAMESPACE:
        assertThat(exceptionForMutationsWithinRecord).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinPartition).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinTable).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinNamespace).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinStorage).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        assertThat(exceptionForMutationsAcrossStorages)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        break;
      case STORAGE:
        assertThat(exceptionForMutationsWithinRecord).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinPartition).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinTable).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinNamespace).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsWithinStorage).doesNotThrowAnyException(); // 断言不抛出任何异常
        assertThat(exceptionForMutationsAcrossStorages)
            .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型
        break;
      default:
        throw new AssertionError();
    }
  }
}
