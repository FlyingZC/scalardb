package com.scalar.db.storage.objectstorage;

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
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

public class ObjectStorageOperationCheckerTest { // 测试类：用于测试ObjectStorageOperationChecker的各种操作验证功能，包括主键非法字符检查、条件操作检查等
  private static final String NAMESPACE_NAME = "n1"; // 测试用的命名空间名称
  private static final String TABLE_NAME = "t1"; // 测试用的表名称
  private static final String PKEY1 = "p1"; // 测试用的第一个分区键列名
  private static final String CKEY1 = "c1"; // 测试用的第一个聚类键列名
  private static final String COL1 = "v1"; // 测试用的第一列列名
  private static final String COL2 = "v2"; // 测试用的第二列列名
  private static final String COL3 = "v3"; // 测试用的第三列列名
  private static final String COL4 = "v4"; // 测试用的第四列列名
  private static final StorageInfo STORAGE_INFO = // 存储信息对象，用于模拟ObjectStorage的存储配置
      new StorageInfoImpl("ObjectStorage", StorageInfo.MutationAtomicityUnit.STORAGE, 100, false);

  private static final TableMetadata TABLE_METADATA1 = // 表元数据1：包含多种数据类型（INT、BOOLEAN、TEXT、BLOB）的列定义
      TableMetadata.newBuilder()
          .addColumn(PKEY1, DataType.INT)
          .addColumn(CKEY1, DataType.INT)
          .addColumn(COL1, DataType.INT)
          .addColumn(COL2, DataType.BOOLEAN)
          .addColumn(COL3, DataType.TEXT)
          .addColumn(COL4, DataType.BLOB)
          .addPartitionKey(PKEY1)
          .addClusteringKey(CKEY1)
          .build();

  private static final TableMetadata TABLE_METADATA2 = // 表元数据2：仅包含TEXT类型列，用于测试主键非法字符检查
      TableMetadata.newBuilder()
          .addColumn(PKEY1, DataType.TEXT)
          .addColumn(CKEY1, DataType.TEXT)
          .addPartitionKey(PKEY1)
          .addClusteringKey(CKEY1)
          .build();

  @Mock private DatabaseConfig databaseConfig; // Mock的数据库配置对象
  @Mock private TableMetadataManager metadataManager; // Mock的表元数据管理器
  @Mock private StorageInfoProvider storageInfoProvider; // Mock的存储信息提供者
  private ObjectStorageOperationChecker operationChecker; // 被测试的ObjectStorageOperationChecker实例

  @BeforeEach
  public void setUp() throws Exception { // 测试前置方法：初始化Mock对象和被测试的operationChecker实例
    openMocks(this).close(); // 初始化Mock注解
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // 配置Mock返回存储信息
    operationChecker = // 创建被测试的operationChecker实例
        new ObjectStorageOperationChecker(databaseConfig, metadataManager, storageInfoProvider);
  }

  @Test
  public void check_ForMutationsWithPut_ShouldDoNothing() throws ExecutionException { // 测试方法：验证对包含Put操作的Mutation列表进行检查时不抛出异常
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // 配置Mock返回表元数据1
    Put putWithoutSettingIndex = // 创建未设置索引的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 0))
            .build();
    Put put = // 创建设置了索引的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 1))
            .intValue(COL1, 1)
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(Arrays.asList(putWithoutSettingIndex, put))) // 验证检查操作不抛出异常
        .doesNotThrowAnyException();
  }

  @Test
  public void check_ForMutationsWithDelete_ShouldDoNothing() throws ExecutionException { // 测试方法：验证对包含Delete操作的Mutation列表进行检查时不抛出异常
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // 配置Mock返回表元数据1
    Delete deleteWithoutSettingIndex = // 创建未设置索引的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 0))
            .build();
    Delete delete = // 创建设置了索引的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 1))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(Arrays.asList(deleteWithoutSettingIndex, delete))) // 验证检查操作不抛出异常
        .doesNotThrowAnyException();
  }

  @Test
  public void
      check_GetGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试方法：验证Get操作中主键包含非法字符时抛出IllegalArgumentException
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // 配置Mock返回表元数据2（TEXT类型主键）

    Get get1 = // 创建正常的Get操作
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get2 = // 创建分区键包含OBJECT_KEY_DELIMITER的Get操作
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab" + ObjectStorageUtils.OBJECT_KEY_DELIMITER))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get3 = // 创建聚类键包含OBJECT_KEY_DELIMITER的Get操作
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab" + ObjectStorageUtils.OBJECT_KEY_DELIMITER))
            .build();
    Get get4 = // 创建分区键包含CONCATENATED_KEY_DELIMITER的Get操作
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab" + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Get get5 = // 创建聚类键包含CONCATENATED_KEY_DELIMITER的Get操作
        Get.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab" + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(get1)).doesNotThrowAnyException(); // 验证正常的Get操作不抛出异常
    assertThatThrownBy(() -> operationChecker.check(get2)) // 验证分区键包含OBJECT_KEY_DELIMITER的Get操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get3)) // 验证聚类键包含OBJECT_KEY_DELIMITER的Get操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get4)) // 验证分区键包含CONCATENATED_KEY_DELIMITER的Get操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(get5)) // 验证聚类键包含CONCATENATED_KEY_DELIMITER的Get操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_ScanGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试方法：验证Scan操作中主键包含非法字符时抛出IllegalArgumentException
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // 配置Mock返回表元数据2（TEXT类型主键）

    Scan scan1 = // 创建正常的Scan操作
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .start(Key.ofText(CKEY1, "ab"))
            .end(Key.ofText(CKEY1, "ab"))
            .build();
    Scan scan2 = // 创建分区键包含OBJECT_KEY_DELIMITER的Scan操作
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab" + ObjectStorageUtils.OBJECT_KEY_DELIMITER))
            .start(Key.ofText(CKEY1, "ab"))
            .end(Key.ofText(CKEY1, "ab"))
            .build();
    Scan scan3 = // 创建start聚类键包含OBJECT_KEY_DELIMITER的Scan操作
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .start(Key.ofText(CKEY1, "ab" + ObjectStorageUtils.OBJECT_KEY_DELIMITER))
            .end(Key.ofText(CKEY1, "ab"))
            .build();
    Scan scan4 = // 创建end聚类键包含CONCATENATED_KEY_DELIMITER的Scan操作
        Scan.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .start(Key.ofText(CKEY1, "ab"))
            .end(Key.ofText(CKEY1, "ab" + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(scan1)).doesNotThrowAnyException(); // 验证正常的Scan操作不抛出异常
    assertThatThrownBy(() -> operationChecker.check(scan2)) // 验证分区键包含OBJECT_KEY_DELIMITER的Scan操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(scan3)) // 验证start聚类键包含OBJECT_KEY_DELIMITER的Scan操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(scan4)) // 验证end聚类键包含CONCATENATED_KEY_DELIMITER的Scan操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_PutGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试方法：验证Put操作中主键包含非法字符时抛出IllegalArgumentException
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // 配置Mock返回表元数据2（TEXT类型主键）

    Put put1 = // 创建正常的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Put put2 = // 创建分区键包含OBJECT_KEY_DELIMITER的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab" + ObjectStorageUtils.OBJECT_KEY_DELIMITER))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Put put3 = // 创建聚类键包含CONCATENATED_KEY_DELIMITER的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab" + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(put1)).doesNotThrowAnyException(); // 验证正常的Put操作不抛出异常
    assertThatThrownBy(() -> operationChecker.check(put2)) // 验证分区键包含OBJECT_KEY_DELIMITER的Put操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(put3)) // 验证聚类键包含CONCATENATED_KEY_DELIMITER的Put操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_DeleteGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试方法：验证Delete操作中主键包含非法字符时抛出IllegalArgumentException
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // 配置Mock返回表元数据2（TEXT类型主键）

    Delete delete1 = // 创建正常的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete2 = // 创建分区键包含OBJECT_KEY_DELIMITER的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab" + ObjectStorageUtils.OBJECT_KEY_DELIMITER))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete3 = // 创建聚类键包含CONCATENATED_KEY_DELIMITER的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab" + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(delete1)).doesNotThrowAnyException(); // 验证正常的Delete操作不抛出异常
    assertThatThrownBy(() -> operationChecker.check(delete2)) // 验证分区键包含OBJECT_KEY_DELIMITER的Delete操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(delete3)) // 验证聚类键包含CONCATENATED_KEY_DELIMITER的Delete操作抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void
      check_MutationsGiven_WhenIllegalCharacterInPrimaryKeyColumn_ShouldThrowIllegalArgumentException() // 测试方法：验证Mutation列表中主键包含非法字符时抛出IllegalArgumentException
          throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA2); // 配置Mock返回表元数据2（TEXT类型主键）
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // 配置Mock返回存储信息

    Put put1 = // 创建正常的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Put put2 = // 创建分区键包含OBJECT_KEY_DELIMITER的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab" + ObjectStorageUtils.OBJECT_KEY_DELIMITER))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete1 = // 创建正常的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab"))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();
    Delete delete2 = // 创建分区键包含CONCATENATED_KEY_DELIMITER的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofText(PKEY1, "ab" + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER))
            .clusteringKey(Key.ofText(CKEY1, "ab"))
            .build();

    // Act Assert
    assertThatCode(() -> operationChecker.check(Arrays.asList(put1, delete1))) // 验证正常的Mutation列表不抛出异常
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(put2, delete1))) // 验证包含非法字符Put的Mutation列表抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(put1, delete2))) // 验证包含非法字符Delete的Mutation列表抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void check_ForPutWithCondition_ShouldBehaveProperly() throws ExecutionException { // 测试方法：验证带条件的Put操作检查行为正确
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // 配置Mock返回表元数据1

    // Act Assert
    assertThatCode(() -> operationChecker.check(buildPutWithCondition(putIfExists()))) // 验证putIfExists条件不抛出异常
        .doesNotThrowAnyException();
    assertThatCode(() -> operationChecker.check(buildPutWithCondition(putIfNotExists()))) // 验证putIfNotExists条件不抛出异常
        .doesNotThrowAnyException();
    assertThatCode( // 验证INT类型等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL1).isEqualToInt(1)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证INT类型大于等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL1).isGreaterThanOrEqualToInt(1)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证INT类型为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL1).isNullInt()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isEqualToBoolean(true)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型不等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNotEqualToBoolean(true)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNullBoolean()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型不为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNotNullBoolean()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型大于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isGreaterThanBoolean(false)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型小于等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL2).isLessThanOrEqualToBoolean(true)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL4).isEqualToBlob(new byte[] {1, 2, 3})).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型不等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL4).isNotEqualToBlob(new byte[] {1, 2, 3})).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL4).isNullBlob()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型不为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL4).isNotNullBlob()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型大于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL4).isGreaterThanBlob(new byte[] {1, 2, 3})).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型小于等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL4).isLessThanOrEqualToBlob(new byte[] {1, 2, 3})).build())))
        .doesNotThrowAnyException();
  }

  @Test
  public void check_ForDeleteWithCondition_ShouldBehaveProperly() throws ExecutionException { // 测试方法：验证带条件的Delete操作检查行为正确
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // 配置Mock返回表元数据1

    // Act Assert
    assertThatCode(() -> operationChecker.check(buildDeleteWithCondition(deleteIfExists()))) // 验证deleteIfExists条件不抛出异常
        .doesNotThrowAnyException();
    assertThatCode( // 验证INT类型等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL1).isEqualToInt(1)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证INT类型大于等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL1).isGreaterThanOrEqualToInt(1)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证INT类型为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL1).isNullInt()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isEqualToBoolean(true)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型不等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isNotEqualToBoolean(true)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL2).isNullBoolean()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型不为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL2).isNotNullBoolean()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型大于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isGreaterThanBoolean(false)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BOOLEAN类型小于等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isLessThanOrEqualToBoolean(true)).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL4).isEqualToBlob(new byte[] {1, 2, 3})).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型不等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL4).isNotEqualToBlob(new byte[] {1, 2, 3})).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL4).isNullBlob()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型不为空条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL4).isNotNullBlob()).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型大于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL4).isGreaterThanBlob(new byte[] {1, 2, 3})).build())))
        .doesNotThrowAnyException();
    assertThatCode( // 验证BLOB类型小于等于条件不抛出异常
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL4).isLessThanOrEqualToBlob(new byte[] {1, 2, 3}))
                            .build())))
        .doesNotThrowAnyException();
  }

  @Test
  public void check_ForMutationsWithPutWithCondition_ShouldBehaveProperly() // 测试方法：验证包含带条件Put的Mutation列表检查行为正确
      throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // 配置Mock返回表元数据1
    Put put = // 创建一个普通的Put操作
        Put.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 1))
            .intValue(COL1, 1)
            .build();

    // Act Assert
    assertThatCode( // 验证包含putIfExists条件Put的Mutation列表不抛出异常
            () -> operationChecker.check(Arrays.asList(buildPutWithCondition(putIfExists()), put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含putIfNotExists条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(Arrays.asList(buildPutWithCondition(putIfNotExists()), put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含INT类型等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL1).isEqualToInt(1)).build()), put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含INT类型大于等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含INT类型为空条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL1).isNullInt()).build()), put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isEqualToBoolean(true)).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型不等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL2).isNotEqualToBoolean(true)).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型为空条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isNullBoolean()).build()), put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型不为空条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isNotNullBoolean()).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型大于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL2).isGreaterThanBoolean(false)).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型小于等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL2).isLessThanOrEqualToBoolean(true)).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL4).isEqualToBlob(new byte[] {1, 2, 3})).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型不等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL4).isNotEqualToBlob(new byte[] {1, 2, 3})).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型为空条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL4).isNullBlob()).build()), put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型不为空条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL4).isNotNullBlob()).build()), put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型大于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL4).isGreaterThanBlob(new byte[] {1, 2, 3})).build()),
                        put)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型小于等于条件Put的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL4).isLessThanOrEqualToBlob(new byte[] {1, 2, 3}))
                                .build()),
                        put)))
        .doesNotThrowAnyException();
  }

  @Test
  public void check_ForMutationsWithDeleteWithCondition_ShouldBehaveProperly() // 测试方法：验证包含带条件Delete的Mutation列表检查行为正确
      throws ExecutionException {
    // Arrange
    when(metadataManager.getTableMetadata(any())).thenReturn(TABLE_METADATA1); // 配置Mock返回表元数据1
    Delete delete = // 创建一个普通的Delete操作
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME)
            .table(TABLE_NAME)
            .partitionKey(Key.ofInt(PKEY1, 0))
            .clusteringKey(Key.ofInt(CKEY1, 1))
            .build();

    // Act Assert
    assertThatCode( // 验证包含deleteIfExists条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(buildDeleteWithCondition(deleteIfExists()), delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含INT类型等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL1).isEqualToInt(1)).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含INT类型大于等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含INT类型为空条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL1).isNullInt()).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isEqualToBoolean(true)).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型不等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isNotEqualToBoolean(true)).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型为空条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL2).isNullBoolean()).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型不为空条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL2).isNotNullBoolean()).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型大于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isGreaterThanBoolean(false)).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BOOLEAN类型小于等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isLessThanOrEqualToBoolean(true)).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL4).isEqualToBlob(new byte[] {1, 2, 3})).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型不等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL4).isNotEqualToBlob(new byte[] {1, 2, 3})).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型为空条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL4).isNullBlob()).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型不为空条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL4).isNotNullBlob()).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型大于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL4).isGreaterThanBlob(new byte[] {1, 2, 3})).build()),
                        delete)))
        .doesNotThrowAnyException();
    assertThatCode( // 验证包含BLOB类型小于等于条件Delete的Mutation列表不抛出异常
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL4).isLessThanOrEqualToBlob(new byte[] {1, 2, 3}))
                                .build()),
                        delete)))
        .doesNotThrowAnyException();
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
