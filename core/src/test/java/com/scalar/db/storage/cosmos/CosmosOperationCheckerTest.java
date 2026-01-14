package com.scalar.db.storage.cosmos;

import static com.scalar.db.api.ConditionBuilder.column;
import static com.scalar.db.api.ConditionBuilder.deleteIf;
import static com.scalar.db.api.ConditionBuilder.deleteIfExists;
import static com.scalar.db.api.ConditionBuilder.putIf;
import static com.scalar.db.api.ConditionBuilder.putIfExists;
import static com.scalar.db.api.ConditionBuilder.putIfNotExists;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.MutationCondition;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.StorageInfoImpl;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

public class CosmosOperationCheckerTest { // Cosmos操作检查器测试类，用于验证CosmosOperationChecker在各种场景下的行为

  private static final String NAMESPACE_NAME = "n1"; // 测试用命名空间名称
  private static final String TABLE_NAME = "t1"; // 测试用表名称
  private static final String PKEY1 = "p1"; // 测试用分区键列名
  private static final String CKEY1 = "c1"; // 测试用聚类键列名
  private static final String COL1 = "v1"; // 测试用普通列名1
  private static final String COL2 = "v2"; // 测试用普通列名2
  private static final StorageInfo STORAGE_INFO = // 存储信息对象，描述Cosmos存储的特性
      new StorageInfoImpl(
          "cosmos", StorageInfo.MutationAtomicityUnit.PARTITION, Integer.MAX_VALUE, false);

  private static final TableMetadata TABLE_METADATA1 = // 测试用表元数据1，包含INT和BLOB类型的列
      TableMetadata.newBuilder()
          .addColumn(PKEY1, DataType.INT)
          .addColumn(CKEY1, DataType.INT)
          .addColumn(COL1, DataType.INT)
          .addColumn(COL2, DataType.BLOB)
          .addPartitionKey(PKEY1)
          .addClusteringKey(CKEY1)
          .addSecondaryIndex(COL1)
          .build();

  private static final TableMetadata TABLE_METADATA2 = // 测试用表元数据2，只包含TEXT类型的列
      TableMetadata.newBuilder()
          .addColumn(PKEY1, DataType.TEXT)
          .addColumn(CKEY1, DataType.TEXT)
          .addPartitionKey(PKEY1)
          .addClusteringKey(CKEY1)
          .build();

  @Mock private DatabaseConfig databaseConfig; // Mock数据库配置对象
  @Mock private TableMetadataManager metadataManager; // Mock表元数据管理器
  @Mock private StorageInfoProvider storageInfoProvider; // Mock存储信息提供器
  private CosmosOperationChecker operationChecker; // 被测试的Cosmos操作检查器实例

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法
    openMocks(this).close(); // 初始化Mock对象

    operationChecker = // 创建CosmosOperationChecker实例
        new CosmosOperationChecker(databaseConfig, metadataManager, storageInfoProvider);
  }

  @Test
  public void check_ForPutWithCondition_ShouldBehaveProperly() throws ExecutionException { // 测试带条件的Put操作检查，验证各种条件表达式的合法性
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // Mock返回表元数据

    // Act Assert
    assertThatCode(() -> operationChecker.check(buildPutWithCondition(putIfExists()))) // 验证putIfExists条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(() -> operationChecker.check(buildPutWithCondition(putIfNotExists()))) // 验证putIfNotExists条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL1).isEqualToInt(1)).build()))) // 验证等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()))) // 验证大于等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL1).isNullInt()).build()))) // 验证为空条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL2).isEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(
                                column(COL2)
                                    .isNotEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB不等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNullBlob()).build()))) // 验证BLOB为空条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNotNullBlob()).build()))) // 验证BLOB不为空条件应该通过检查
        .doesNotThrowAnyException();
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(
                                column(COL2)
                                    .isGreaterThanBlob("blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB大于条件应该抛出异常（Cosmos不支持BLOB的比较操作）
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(
                                column(COL2)
                                    .isLessThanOrEqualToBlob(
                                        "blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB小于等于条件应该抛出异常（Cosmos不支持BLOB的比较操作）
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void check_ForDeleteWithCondition_ShouldBehaveProperly() throws ExecutionException { // 测试带条件的Delete操作检查，验证各种条件表达式的合法性
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // Mock返回表元数据

    // Act Assert
    assertThatCode(() -> operationChecker.check(buildDeleteWithCondition(deleteIfExists()))) // 验证deleteIfExists条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL1).isEqualToInt(1)).build()))) // 验证等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()))) // 验证大于等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL1).isNullInt()).build()))) // 验证为空条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(
                                column(COL2).isEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(
                                column(COL2)
                                    .isNotEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB不等于条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL2).isNullBlob()).build()))) // 验证BLOB为空条件应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL2).isNotNullBlob()).build()))) // 验证BLOB不为空条件应该通过检查
        .doesNotThrowAnyException();
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(
                                column(COL2)
                                    .isGreaterThanBlob("blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB大于条件应该抛出异常（Cosmos不支持BLOB的比较操作）
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(
                                column(COL2)
                                    .isLessThanOrEqualToBlob(
                                        "blob".getBytes(StandardCharsets.UTF_8)))
                            .build()))) // 验证BLOB小于等于条件应该抛出异常（Cosmos不支持BLOB的比较操作）
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void check_ForMutationsWithPutWithCondition_ShouldBehaveProperly() // 测试包含带条件Put的批量操作检查
      throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // Mock返回表元数据
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // Mock返回存储信息

    Put put = // 创建一个不带条件的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 1))
            .intValue(COL1, 1)
            .build();

    // Act Assert
    assertThatCode(
            () -> operationChecker.check(Arrays.asList(buildPutWithCondition(putIfExists()), put))) // 验证包含putIfExists的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(Arrays.asList(buildPutWithCondition(putIfNotExists()), put))) // 验证包含putIfNotExists的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL1).isEqualToInt(1)).build()), put))) // 验证包含等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()),
                        put))) // 验证包含大于等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL1).isNullInt()).build()), put))) // 验证包含为空条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(
                                    column(COL2)
                                        .isEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        put))) // 验证包含BLOB等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(
                                    column(COL2)
                                        .isNotEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        put))) // 验证包含BLOB不等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isNullBlob()).build()), put))) // 验证包含BLOB为空条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isNotNullBlob()).build()), put))) // 验证包含BLOB不为空条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(
                                    column(COL2)
                                        .isGreaterThanBlob("blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        put))) // 验证包含BLOB大于条件的批量操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(
                                    column(COL2)
                                        .isLessThanOrEqualToBlob(
                                            "blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        put))) // 验证包含BLOB小于等于条件的批量操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void check_ForMutationsWithDeleteWithCondition_ShouldBehaveProperly() // 测试包含带条件Delete的批量操作检查
      throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // Mock返回表元数据
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // Mock返回存储信息

    Delete delete = // 创建一个不带条件的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 1))
            .build();

    // Act Assert
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(buildDeleteWithCondition(deleteIfExists()), delete))) // 验证包含deleteIfExists的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL1).isEqualToInt(1)).build()),
                        delete))) // 验证包含等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()),
                        delete))) // 验证包含大于等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL1).isNullInt()).build()),
                        delete))) // 验证包含为空条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(
                                    column(COL2)
                                        .isEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        delete))) // 验证包含BLOB等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(
                                    column(COL2)
                                        .isNotEqualToBlob("blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        delete))) // 验证包含BLOB不等于条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL2).isNullBlob()).build()),
                        delete))) // 验证包含BLOB为空条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatCode(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL2).isNotNullBlob()).build()),
                        delete))) // 验证包含BLOB不为空条件的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(
                                    column(COL2)
                                        .isGreaterThanBlob("blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        delete))) // 验证包含BLOB大于条件的批量操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(
                                    column(COL2)
                                        .isLessThanOrEqualToBlob(
                                            "blob".getBytes(StandardCharsets.UTF_8)))
                                .build()),
                        delete))) // 验证包含BLOB小于等于条件的批量操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_GetGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试Get操作中主键列包含非法字符时应该抛出异常
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // Mock返回表元数据

    Get get1 = // 创建包含合法字符的Get操作
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get2 = // 创建分区键包含冒号的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a:b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get3 = // 创建聚类键包含冒号的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "a:b"))
            .build();
    Get get4 = // 创建分区键包含斜杠的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a/b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get5 = // 创建聚类键包含斜杠的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "a/b"))
            .build();
    Get get6 = // 创建分区键包含反斜杠的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a\\b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get7 = // 创建聚类键包含反斜杠的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "a\\b"))
            .build();
    Get get8 = // 创建分区键包含井号的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a#b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get9 = // 创建聚类键包含井号的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "a#b"))
            .build();
    Get get10 = // 创建分区键包含问号的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a?b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get11 = // 创建聚类键包含问号的Get操作（非法字符）
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "a?b"))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(get1)).doesNotThrowAnyException(); // 验证合法的Get操作应该通过检查
    assertThatThrownBy(() -> operationChecker.check(get2)) // 验证包含冒号的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get3)) // 验证包含冒号的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get4)) // 验证包含斜杠的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get5)) // 验证包含斜杠的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get6)) // 验证包含反斜杠的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get7)) // 验证包含反斜杠的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get8)) // 验证包含井号的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get9)) // 验证包含井号的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get10)) // 验证包含问号的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get11)) // 验证包含问号的Get操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_ScanGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试Scan操作中主键列包含非法字符时应该抛出异常
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // Mock返回表元数据

    Scan scan1 = // 创建包含合法字符的Scan操作
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .start(Key.ofText(CKEY1, "ab"))
            .end(Key.ofText(CKEY1, "ab"))
            .build();
    Scan scan2 = // 创建分区键包含冒号的Scan操作（非法字符）
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a:b"))
            .start(Key.ofText(CKEY1, "ab"))
            .end(Key.ofText(CKEY1, "ab"))
            .build();
    Scan scan3 = // 创建起始聚类键包含冒号的Scan操作（非法字符）
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .start(Key.ofText(CKEY1, "a:b"))
            .end(Key.ofText(CKEY1, "ab"))
            .build();
    Scan scan4 = // 创建结束聚类键包含冒号的Scan操作（非法字符）
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .start(Key.ofText(CKEY1, "ab"))
            .end(Key.ofText(CKEY1, "a:b"))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan1)).doesNotThrowAnyException(); // 验证合法的Scan操作应该通过检查
    assertThatThrownBy(() -> operationChecker.check(scan2)) // 验证包含冒号的Scan操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(scan3)) // 验证包含冒号的Scan操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(scan4)) // 验证包含冒号的Scan操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_PutGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试Put操作中主键列包含非法字符时应该抛出异常
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // Mock返回表元数据

    Put put1 = // 创建包含合法字符的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Put put2 = // 创建分区键包含冒号的Put操作（非法字符）
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a:b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Put put3 = // 创建聚类键包含冒号的Put操作（非法字符）
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "a:b"))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(put1)).doesNotThrowAnyException(); // 验证合法的Put操作应该通过检查
    assertThatThrownBy(() -> operationChecker.check(put2)) // 验证包含冒号的Put操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(put3)) // 验证包含冒号的Put操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_DeleteGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试Delete操作中主键列包含非法字符时应该抛出异常
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // Mock返回表元数据

    Delete delete1 = // 创建包含合法字符的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete2 = // 创建分区键包含冒号的Delete操作（非法字符）
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a:b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete3 = // 创建聚类键包含冒号的Delete操作（非法字符）
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "a:b"))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(delete1)).doesNotThrowAnyException(); // 验证合法的Delete操作应该通过检查
    assertThatThrownBy(() -> operationChecker.check(delete2)) // 验证包含冒号的Delete操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(delete3)) // 验证包含冒号的Delete操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_MutationsGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试批量操作中主键列包含非法字符时应该抛出异常
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // Mock返回表元数据
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // Mock返回存储信息

    Put put1 = // 创建包含合法字符的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Put put2 = // 创建分区键包含冒号的Put操作（非法字符）
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a:b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete1 = // 创建包含合法字符的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete2 = // 创建分区键包含冒号的Delete操作（非法字符）
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "a:b"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(Arrays.asList(put1, delete1))) // 验证合法的批量操作应该通过检查
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(put2, delete1))) // 验证包含非法字符的批量操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(put1, delete2))) // 验证包含非法字符的批量操作应该抛出异常
        .isInstanceOf(IllegalArgumentException.class);
  }

  private Put buildPutWithCondition(MutationCondition condition) { // 辅助方法：构建带条件的Put操作
    return Put.newBuilder()
        .namespace(NAMESPACE_NAME)
        .table(TABLE_NAME)
        .partitionKey(Key.ofInt(PKEY1, 0))
        .clusteringKey(Key.ofInt(CKEY1, 1))
        .intValue(COL1, 1)
        .condition(condition)
        .build();
  }

  private Delete buildDeleteWithCondition(MutationCondition condition) { // 辅助方法：构建带条件的Delete操作
    return Delete.newBuilder()
        .namespace(NAMESPACE_NAME)
        .table(TABLE_NAME)
        .partitionKey(Key.ofInt(PKEY1, 0))
        .clusteringKey(Key.ofInt(CKEY1, 1))
        .condition(condition)
        .build();
  }
}
