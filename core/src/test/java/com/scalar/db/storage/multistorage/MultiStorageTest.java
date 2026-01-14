package com.scalar.db.storage.multistorage;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;

import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Put;
import com.scalar.db.api.Scan;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class MultiStorageTest { // 多存储测试类，用于测试MultiStorage多存储路由功能，验证根据表名或命名空间将操作路由到正确的底层存储实例

  protected static final String NAMESPACE1 = "test_ns1"; // 测试命名空间1常量，用于模拟第一个命名空间
  protected static final String NAMESPACE2 = "test_ns2"; // 测试命名空间2常量，用于模拟第二个命名空间
  protected static final String TABLE1 = "test_table1"; // 测试表1常量，用于模拟第一个表
  protected static final String TABLE2 = "test_table2"; // 测试表2常量，用于模拟第二个表
  protected static final String TABLE3 = "test_table3"; // 测试表3常量，用于模拟第三个表
  protected static final String COL_NAME1 = "c1"; // 测试列名1常量，用于模拟第一列的列名
  protected static final String COL_NAME2 = "c2"; // 测试列名2常量，用于模拟第二列的列名
  protected static final String COL_NAME3 = "c3"; // 测试列名3常量，用于模拟第三列的列名
  @Mock private DatabaseConfig databaseConfig; // 模拟的数据库配置对象，用于创建MultiStorage实例
  @Mock private DistributedStorage storage1; // 模拟的第一个分布式存储实例，用于模拟底层存储1
  @Mock private DistributedStorage storage2; // 模拟的第二个分布式存储实例，用于模拟底层存储2
  @Mock private DistributedStorage storage3; // 模拟的第三个分布式存储实例，用于模拟默认存储

  private MultiStorage multiStorage; // 多存储实例，被测试的主要对象，负责根据路由规则将操作分发到不同的存储实例

  @BeforeEach
  public void setUp() throws Exception { // 测试前置设置方法，在每个测试方法执行前初始化测试环境和MultiStorage实例
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，自动注入@Mock标注的模拟对象

    // Arrange
    Map<String, DistributedStorage> tableStorageMap = new HashMap<>(); // 创建表级存储映射表，用于配置特定表到特定存储的路由规则
    tableStorageMap.put(NAMESPACE1 + "." + TABLE1, storage1); // 配置命名空间1的表1路由到存储1
    tableStorageMap.put(NAMESPACE1 + "." + TABLE2, storage2); // 配置命名空间1的表2路由到存储2
    Map<String, DistributedStorage> namespaceStorageMap = new HashMap<>(); // 创建命名空间级存储映射表，用于配置特定命名空间到特定存储的路由规则
    namespaceStorageMap.put(NAMESPACE2, storage2); // 配置命名空间2的所有表路由到存储2
    DistributedStorage defaultStorage = storage3; // 设置默认存储实例，用于处理未明确配置路由的表
    multiStorage =
        new MultiStorage(databaseConfig, tableStorageMap, namespaceStorageMap, defaultStorage); // 创建MultiStorage实例，传入配置、表级映射、命名空间级映射和默认存储
  }

  @Test
  public void whenGetDataFromTable1_DataShouldBeGottenFromStorage1() throws ExecutionException { // 测试从表1获取数据时，应该路由到存储1执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Get get =
        Get.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Get对象，用于从表1获取数据

    // Act
    multiStorage.get(get); // 执行get操作，MultiStorage应该将此操作路由到storage1

    // Assert
    verify(storage1).get(any(Get.class)); // 验证storage1的get方法被调用，确认路由正确
  }

  @Test
  public void whenGetDataFromTable2_DataShouldBeGottenFromStorage2() throws ExecutionException { // 测试从表2获取数据时，应该路由到存储2执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE2; // 设置表名为表2
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Get get =
        Get.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Get对象，用于从表2获取数据

    // Act
    multiStorage.get(get); // 执行get操作，MultiStorage应该将此操作路由到storage2

    // Assert
    verify(storage2).get(any(Get.class)); // 验证storage2的get方法被调用，确认路由正确
  }

  @Test
  public void whenGetDataFromTable3_DataShouldBeGottenFromDefaultStorage()
      throws ExecutionException { // 测试从表3获取数据时，应该路由到默认存储执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE3; // 设置表名为表3（未在表级映射中配置）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Get get =
        Get.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Get对象，用于从表3获取数据

    // Act
    multiStorage.get(get); // 执行get操作，MultiStorage应该将此操作路由到默认存储storage3

    // Assert
    verify(storage3).get(any(Get.class)); // 验证storage3的get方法被调用，确认路由到默认存储
  }

  @Test
  public void whenScanDataFromTable1_DataShouldBeScannedFromStorage1() throws ExecutionException { // 测试扫描表1数据时，应该路由到存储1执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Scan scan =
        Scan.newBuilder().namespace(namespace).table(table).partitionKey(partitionKey).build(); // 构建Scan对象，用于扫描表1的数据

    // Act
    multiStorage.scan(scan); // 执行scan操作，MultiStorage应该将此操作路由到storage1

    // Assert
    verify(storage1).scan(any(Scan.class)); // 验证storage1的scan方法被调用，确认路由正确
  }

  @Test
  public void whenScanDataFromTable2_DataShouldBeScannedFromStorage2() throws ExecutionException { // 测试扫描表2数据时，应该路由到存储2执行
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE2; // 设置表名为表2
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Scan scan =
        Scan.newBuilder().namespace(namespace).table(table).partitionKey(partitionKey).build(); // 构建Scan对象，用于扫描表2的数据

    // Act
    multiStorage.scan(scan); // 执行scan操作，MultiStorage应该将此操作路由到storage2

    // Assert
    verify(storage2).scan(any(Scan.class)); // 验证storage2的scan方法被调用，确认路由正确
  }

  @Test
  public void whenScanDataFromTable3_DataShouldBeScannedFromDefaultStorage()
      throws ExecutionException { // 测试扫描表3数据时，应该路由到默认存储执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE3; // 设置表名为表3（未在表级映射中配置）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Scan scan =
        Scan.newBuilder().namespace(namespace).table(table).partitionKey(partitionKey).build(); // 构建Scan对象，用于扫描表3的数据

    // Act
    multiStorage.scan(scan); // 执行scan操作，MultiStorage应该将此操作路由到默认存储storage3

    // Assert
    verify(storage3).scan(any(Scan.class)); // 验证storage3的scan方法被调用，确认路由到默认存储
  }

  @Test
  public void whenPutDataIntoTable1_DataShouldBeWrittenIntoStorage1() throws ExecutionException { // 测试向表1写入数据时，应该路由到存储1执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Put put =
        Put.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .intValue(COL_NAME3, 3)
            .build(); // 构建Put对象，用于向表1写入数据

    // Act
    multiStorage.put(put); // 执行put操作，MultiStorage应该将此操作路由到storage1

    // Assert
    verify(storage1).put(any(Put.class)); // 验证storage1的put方法被调用，确认路由正确
  }

  @Test
  public void whenPutDataIntoTable2_DataShouldBeWrittenIntoStorage2() throws ExecutionException { // 测试向表2写入数据时，应该路由到存储2执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE2; // 设置表名为表2
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Put put =
        Put.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .intValue(COL_NAME3, 3)
            .build(); // 构建Put对象，用于向表2写入数据

    // Act
    multiStorage.put(put); // 执行put操作，MultiStorage应该将此操作路由到storage2

    // Assert
    verify(storage2).put(any(Put.class)); // 验证storage2的put方法被调用，确认路由正确
  }

  @Test
  public void whenPutDataIntoTable3_DataShouldBeWrittenIntoDefaultStorage()
      throws ExecutionException { // 测试向表3写入数据时，应该路由到默认存储执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE3; // 设置表名为表3（未在表级映射中配置）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Put put =
        Put.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .intValue(COL_NAME3, 3)
            .build(); // 构建Put对象，用于向表3写入数据

    // Act
    multiStorage.put(put); // 执行put操作，MultiStorage应该将此操作路由到默认存储storage3

    // Assert
    verify(storage3).put(any(Put.class)); // 验证storage3的put方法被调用，确认路由到默认存储
  }

  @Test
  public void whenDeleteDataFromTable1_DataShouldBeDeletedFromStorage1() throws ExecutionException { // 测试从表1删除数据时，应该路由到存储1执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Delete delete =
        Delete.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Delete对象，用于从表1删除数据

    // Act
    multiStorage.delete(delete); // 执行delete操作，MultiStorage应该将此操作路由到storage1

    // Assert
    verify(storage1).delete(any(Delete.class)); // 验证storage1的delete方法被调用，确认路由正确
  }

  @Test
  public void whenDeleteDataFromTable2_DataShouldBeDeletedFromStorage2() throws ExecutionException { // 测试从表2删除数据时，应该路由到存储2执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE2; // 设置表名为表2
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Delete delete =
        Delete.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Delete对象，用于从表2删除数据

    // Act
    multiStorage.delete(delete); // 执行delete操作，MultiStorage应该将此操作路由到storage2

    // Assert
    verify(storage2).delete(any(Delete.class)); // 验证storage2的delete方法被调用，确认路由正确
  }

  @Test
  public void whenDeleteDataFromTable3_DataShouldBeDeletedFromDefaultStorage()
      throws ExecutionException { // 测试从表3删除数据时，应该路由到默认存储执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE3; // 设置表名为表3（未在表级映射中配置）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Delete delete =
        Delete.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Delete对象，用于从表3删除数据

    // Act
    multiStorage.delete(delete); // 执行delete操作，MultiStorage应该将此操作路由到默认存储storage3

    // Assert
    verify(storage3).delete(any(Delete.class)); // 验证storage3的delete方法被调用，确认路由到默认存储
  }

  @Test
  public void whenMutateDataToTable1_ShouldExecuteForStorage1() throws ExecutionException { // 测试对表1执行批量变异操作时，应该路由到存储1执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey1 = Key.ofInt(COL_NAME2, 2); // 创建第一个聚簇键对象，使用列名2和值2
    Key clusteringKey2 = Key.ofInt(COL_NAME2, 3); // 创建第二个聚簇键对象，使用列名2和值3

    // Act
    multiStorage.mutate(
        Arrays.asList(
            Put.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey2)
                .intValue(COL_NAME3, 3)
                .build(),
            Delete.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey1)
                .build())); // 执行mutate操作，包含一个Put和一个Delete操作，MultiStorage应该将此操作路由到storage1

    // Assert
    verify(storage1).mutate(anyList()); // 验证storage1的mutate方法被调用，确认路由正确
  }

  @Test
  public void whenMutateDataToTable2_ShouldExecuteForStorage2() throws ExecutionException { // 测试对表2执行批量变异操作时，应该路由到存储2执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE2; // 设置表名为表2
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey1 = Key.ofInt(COL_NAME2, 2); // 创建第一个聚簇键对象，使用列名2和值2
    Key clusteringKey2 = Key.ofInt(COL_NAME2, 3); // 创建第二个聚簇键对象，使用列名2和值3

    // Act
    multiStorage.mutate(
        Arrays.asList(
            Put.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey2)
                .intValue(COL_NAME3, 3)
                .build(),
            Delete.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey1)
                .build())); // 执行mutate操作，包含一个Put和一个Delete操作，MultiStorage应该将此操作路由到storage2

    // Assert
    verify(storage2).mutate(anyList()); // 验证storage2的mutate方法被调用，确认路由正确
  }

  @Test
  public void whenMutateDataToTable3_ShouldExecuteForDefaultStorage() throws ExecutionException { // 测试对表3执行批量变异操作时，应该路由到默认存储执行
    // Arrange
    String namespace = NAMESPACE1; // 设置命名空间为命名空间1
    String table = TABLE3; // 设置表名为表3（未在表级映射中配置）
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey1 = Key.ofInt(COL_NAME2, 2); // 创建第一个聚簇键对象，使用列名2和值2
    Key clusteringKey2 = Key.ofInt(COL_NAME2, 3); // 创建第二个聚簇键对象，使用列名2和值3

    // Act
    multiStorage.mutate(
        Arrays.asList(
            Put.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey2)
                .intValue(COL_NAME3, 3)
                .build(),
            Delete.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey1)
                .build())); // 执行mutate操作，包含一个Put和一个Delete操作，MultiStorage应该将此操作路由到默认存储storage3

    // Assert
    verify(storage3).mutate(anyList()); // 验证storage3的mutate方法被调用，确认路由到默认存储
  }

  @Test
  public void whenCallMutateWithEmptyList_ShouldThrowIllegalArgumentException() { // 测试使用空列表调用mutate操作时，应该抛出IllegalArgumentException异常
    // Arrange Act Assert
    assertThatThrownBy(() -> multiStorage.mutate(Collections.emptyList()))
        .isInstanceOf(IllegalArgumentException.class); // 验证调用mutate方法传入空列表时抛出IllegalArgumentException异常
  }

  @Test
  public void whenGetDataFromTable1InNamespace2_DataShouldBeGottenFromStorage2()
      throws ExecutionException { // 测试从命名空间2的表1获取数据时，应该路由到存储2执行（验证命名空间级路由优先于表级路由）
    // Arrange
    String namespace = NAMESPACE2; // 设置命名空间为命名空间2（配置了命名空间级路由）
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Get get =
        Get.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Get对象，用于从命名空间2的表1获取数据

    // Act
    multiStorage.get(get); // 执行get操作，MultiStorage应该根据命名空间级路由将此操作路由到storage2

    // Assert
    verify(storage2).get(any(Get.class)); // 验证storage2的get方法被调用，确认命名空间级路由优先级正确
  }

  @Test
  public void whenScanDataFromTable1InNamespace2_DataShouldBeScannedFromStorage2()
      throws ExecutionException { // 测试扫描命名空间2的表1数据时，应该路由到存储2执行（验证命名空间级路由优先于表级路由）
    // Arrange
    String namespace = NAMESPACE2; // 设置命名空间为命名空间2（配置了命名空间级路由）
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Scan scan =
        Scan.newBuilder().namespace(namespace).table(table).partitionKey(partitionKey).build(); // 构建Scan对象，用于扫描命名空间2的表1的数据

    // Act
    multiStorage.scan(scan); // 执行scan操作，MultiStorage应该根据命名空间级路由将此操作路由到storage2

    // Assert
    verify(storage2).scan(any(Scan.class)); // 验证storage2的scan方法被调用，确认命名空间级路由优先级正确
  }

  @Test
  public void whenPutDataIntoTable1InNamespace2_DataShouldBeWrittenIntoStorage2()
      throws ExecutionException { // 测试向命名空间2的表1写入数据时，应该路由到存储2执行（验证命名空间级路由优先于表级路由）
    // Arrange
    String namespace = NAMESPACE2; // 设置命名空间为命名空间2（配置了命名空间级路由）
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Put put =
        Put.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .intValue(COL_NAME3, 3)
            .build(); // 构建Put对象，用于向命名空间2的表1写入数据

    // Act
    multiStorage.put(put); // 执行put操作，MultiStorage应该根据命名空间级路由将此操作路由到storage2

    // Assert
    verify(storage2).put(any(Put.class)); // 验证storage2的put方法被调用，确认命名空间级路由优先级正确
  }

  @Test
  public void whenDeleteDataFromTable1InNamespace2_DataShouldBeDeletedFromStorage1()
      throws ExecutionException { // 测试从命名空间2的表1删除数据时，应该路由到存储2执行（验证命名空间级路由优先于表级路由）
    // Arrange
    String namespace = NAMESPACE2; // 设置命名空间为命名空间2（配置了命名空间级路由）
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey = Key.ofInt(COL_NAME2, 2); // 创建聚簇键对象，使用列名2和值2
    Delete delete =
        Delete.newBuilder()
            .namespace(namespace)
            .table(table)
            .partitionKey(partitionKey)
            .clusteringKey(clusteringKey)
            .build(); // 构建Delete对象，用于从命名空间2的表1删除数据

    // Act
    multiStorage.delete(delete); // 执行delete操作，MultiStorage应该根据命名空间级路由将此操作路由到storage2

    // Assert
    verify(storage2).delete(any(Delete.class)); // 验证storage2的delete方法被调用，确认命名空间级路由优先级正确
  }

  @Test
  public void whenMutateDataToTable1InNamespace2_ShouldExecuteForStorage2()
      throws ExecutionException { // 测试对命名空间2的表1执行批量变异操作时，应该路由到存储2执行（验证命名空间级路由优先于表级路由）
    // Arrange
    String namespace = NAMESPACE2; // 设置命名空间为命名空间2（配置了命名空间级路由）
    String table = TABLE1; // 设置表名为表1
    Key partitionKey = Key.ofInt(COL_NAME1, 1); // 创建分区键对象，使用列名1和值1
    Key clusteringKey1 = Key.ofInt(COL_NAME2, 2); // 创建第一个聚簇键对象，使用列名2和值2
    Key clusteringKey2 = Key.ofInt(COL_NAME2, 3); // 创建第二个聚簇键对象，使用列名2和值3

    // Act
    multiStorage.mutate(
        Arrays.asList(
            Put.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey2)
                .intValue(COL_NAME3, 3)
                .build(),
            Delete.newBuilder()
                .namespace(namespace)
                .table(table)
                .partitionKey(partitionKey)
                .clusteringKey(clusteringKey1)
                .build())); // 执行mutate操作，包含一个Put和一个Delete操作，MultiStorage应该根据命名空间级路由将此操作路由到storage2

    // Assert
    verify(storage2).mutate(anyList()); // 验证storage2的mutate方法被调用，确认命名空间级路由优先级正确
  }
}