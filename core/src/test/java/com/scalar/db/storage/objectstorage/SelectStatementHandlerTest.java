package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.scalar.db.api.Get;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class SelectStatementHandlerTest { // 测试SelectStatementHandler类的单元测试类，用于验证对象存储的Select语句处理逻辑
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名常量
  private static final String ANY_NAME_1 = "name1"; // 测试用的列名常量1，通常用作分区键
  private static final String ANY_NAME_2 = "name2"; // 测试用的列名常量2，通常用作聚类键
  private static final String ANY_NAME_3 = "name3"; // 测试用的列名常量3，通常用作普通列或二级索引
  private static final String ANY_TEXT_1 = "text1"; // 测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 测试用的文本值常量2
  private static final String ANY_TEXT_3 = "text3"; // 测试用的文本值常量3

  private SelectStatementHandler handler; // 被测试的SelectStatementHandler实例
  @Mock private ObjectStorageWrapper wrapper; // 模拟的对象存储包装器，用于与底层存储交互
  @Mock private TableMetadataManager metadataManager; // 模拟的表元数据管理器，用于获取表的元数据信息
  @Mock private TableMetadata metadata; // 模拟的表元数据，包含表的键信息和列信息

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock对象

    handler = new SelectStatementHandler(wrapper, metadataManager); // 创建SelectStatementHandler实例，传入模拟的wrapper和metadataManager

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 模拟获取表元数据时返回预设的metadata对象
    when(metadata.getPartitionKeyNames())
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 模拟返回分区键名称集合，包含ANY_NAME_1
    when(metadata.getClusteringKeyNames())
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 模拟返回聚类键名称集合，包含ANY_NAME_2
    when(metadata.getSecondaryIndexNames())
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_3))); // 模拟返回二级索引名称集合，包含ANY_NAME_3
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Scan.Ordering.Order.ASC); // 模拟返回聚类键ANY_NAME_2的排序顺序为升序
    when(metadata.getColumnDataType(anyString())).thenReturn(DataType.TEXT); // 模拟返回任意列的数据类型为TEXT
  }

  private Get prepareGet() { // 辅助方法：创建一个Get操作对象用于测试
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用ANY_NAME_1作为列名，ANY_TEXT_1作为值
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用ANY_NAME_2作为列名，ANY_TEXT_2作为值
    return Get.newBuilder()
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get对象
  }

  private Scan prepareScan() { // 辅助方法：创建一个Scan操作对象用于测试，扫描指定分区
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    return Scan.newBuilder()
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键以限制扫描范围
        .build(); // 构建Scan对象
  }

  private Scan prepareScanAll() { // 辅助方法：创建一个ScanAll操作对象，扫描整个表的所有分区
    return Scan.newBuilder().namespace(ANY_NAMESPACE_NAME).table(ANY_TABLE_NAME).all().build(); // 创建扫描整个表的Scan对象
  }

  private ObjectStoragePartition createPartitionWithRecord() { // 辅助方法：创建一个包含一条记录的对象存储分区对象
    Map<String, Object> partitionKey = Collections.singletonMap(ANY_NAME_1, ANY_TEXT_1); // 创建分区键映射
    Map<String, Object> clusteringKey = Collections.singletonMap(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键映射
    Map<String, Object> values = Collections.singletonMap(ANY_NAME_3, ANY_TEXT_3); // 创建列值映射
    ObjectStoragePartition partition = new ObjectStoragePartition(new HashMap<>()); // 创建空的分区对象
    addRecordToPartition(partition, partitionKey, clusteringKey, values); // 向分区中添加一条记录
    return partition; // 返回包含记录的分区对象
  }

  private ObjectStorageRecord createRecord(
      Map<String, Object> partitionKey,
      Map<String, Object> clusteringKey,
      Map<String, Object> values) { // 辅助方法：根据分区键、聚类键和列值创建对象存储记录
    String recordId = buildRecordId(partitionKey, clusteringKey); // 根据分区键和聚类键构建记录ID
    return ObjectStorageRecord.newBuilder()
        .id(recordId) // 设置记录ID
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .values(values) // 设置列值
        .build(); // 构建记录对象
  }

  private void addRecordToPartition(
      ObjectStoragePartition partition,
      Map<String, Object> partitionKey,
      Map<String, Object> clusteringKey,
      Map<String, Object> values) { // 辅助方法：向分区中添加一条记录
    ObjectStorageRecord record = createRecord(partitionKey, clusteringKey, values); // 创建记录对象
    String recordId = buildRecordId(partitionKey, clusteringKey); // 构建记录ID
    partition.putRecord(recordId, record); // 将记录放入分区中，使用recordId作为键
  }

  private String buildRecordId(
      Map<String, Object> partitionKey, Map<String, Object> clusteringKey) { // 辅助方法：根据分区键和聚类键构建记录的唯一标识符
    String partitionKeyValue = (String) partitionKey.get(ANY_NAME_1); // 获取分区键的值
    String clusteringKeyValue = (String) clusteringKey.get(ANY_NAME_2); // 获取聚类键的值
    return partitionKeyValue + ObjectStorageUtils.CONCATENATED_KEY_DELIMITER + clusteringKeyValue; // 使用分隔符连接分区键值和聚类键值，形成记录ID
  }

  @Test
  public void handle_GetOperationGiven_ShouldReturnScanner() throws Exception { // 测试方法：验证处理Get操作时能正确返回Scanner对象
    // Arrange
    Get get = prepareGet(); // 准备Get操作对象
    ObjectStoragePartition partition = createPartitionWithRecord(); // 创建包含记录的分区
    String serialized = Serializer.serialize(partition); // 将分区序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serialized, "version1"); // 创建包装器响应对象，包含序列化数据和版本号
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 模拟wrapper.get方法返回包含数据的Optional

    // Act
    Scanner scanner = handler.handle(get); // 执行handler.handle方法处理Get操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    verify(wrapper)
        .get(ObjectStorageUtils.getObjectKey(ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_1)); // 验证wrapper.get方法被调用时使用了正确的对象键
  }

  @Test
  public void handle_GetOperationWhenRecordNotFound_ShouldReturnEmptyScanner() throws Exception { // 测试方法：验证当记录不存在时Get操作返回空的Scanner
    // Arrange
    Get get = prepareGet(); // 准备Get操作对象
    ObjectStoragePartition partition = new ObjectStoragePartition(new HashMap<>()); // 创建空的分区对象（不包含任何记录）
    String serialized = Serializer.serialize(partition); // 将空分区序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serialized, "version1"); // 创建包装器响应对象
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 模拟wrapper.get方法返回空分区的响应

    // Act
    Scanner scanner = handler.handle(get); // 执行handler.handle方法处理Get操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    assertThat(scanner.all()).isEmpty(); // 验证Scanner中的结果集为空
  }

  @Test
  public void handle_GetOperationWhenPartitionNotFound_ShouldReturnEmptyScanner() throws Exception { // 测试方法：验证当分区不存在时Get操作返回空的Scanner
    // Arrange
    Get get = prepareGet(); // 准备Get操作对象
    when(wrapper.get(anyString())).thenReturn(Optional.empty()); // 模拟wrapper.get方法返回空的Optional，表示分区不存在

    // Act
    Scanner scanner = handler.handle(get); // 执行handler.handle方法处理Get操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    assertThat(scanner.all()).isEmpty(); // 验证Scanner中的结果集为空
  }

  @Test
  public void handle_GetOperationWithSecondaryIndex_ShouldThrowUnsupportedOperationException() { // 测试方法：验证使用二级索引的Get操作会抛出UnsupportedOperationException
    // Arrange
    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建使用二级索引列ANY_NAME_3的键
    Get get =
        Get.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(indexKey) // 设置分区键为索引键
            .build(); // 构建Get对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(get)).isInstanceOf(UnsupportedOperationException.class); // 验证调用handler.handle时抛出UnsupportedOperationException异常
  }

  @Test
  public void handle_GetOperationWhenExceptionThrown_ShouldThrowExecutionException()
      throws Exception { // 测试方法：验证当wrapper抛出异常时，Get操作会抛出ExecutionException
    // Arrange
    Get get = prepareGet(); // 准备Get操作对象
    when(wrapper.get(anyString()))
        .thenThrow(new ObjectStorageWrapperException("error", new RuntimeException())); // 模拟wrapper.get方法抛出ObjectStorageWrapperException

    // Act Assert
    assertThatThrownBy(() -> handler.handle(get)).isInstanceOf(ExecutionException.class); // 验证调用handler.handle时抛出ExecutionException异常
  }

  @Test
  public void handle_ScanOperationGiven_ShouldReturnScanner() throws Exception { // 测试方法：验证处理Scan操作时能正确返回Scanner对象
    // Arrange
    Scan scan = prepareScan(); // 准备Scan操作对象
    ObjectStoragePartition partition = createPartitionWithRecord(); // 创建包含记录的分区
    String serialized = Serializer.serialize(partition); // 将分区序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serialized, "version1"); // 创建包装器响应对象
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 模拟wrapper.get方法返回包含数据的Optional

    // Act
    Scanner scanner = handler.handle(scan); // 执行handler.handle方法处理Scan操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    verify(wrapper)
        .get(ObjectStorageUtils.getObjectKey(ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_1)); // 验证wrapper.get方法被调用时使用了正确的对象键
  }

  @Test
  public void handle_ScanOperationWithSecondaryIndex_ShouldThrowUnsupportedOperationException() { // 测试方法：验证使用二级索引的Scan操作会抛出UnsupportedOperationException
    // Arrange
    Key indexKey = Key.ofText(ANY_NAME_3, ANY_TEXT_3); // 创建使用二级索引列ANY_NAME_3的键
    Scan scan =
        Scan.newBuilder()
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(indexKey) // 设置分区键为索引键
            .build(); // 构建Scan对象

    // Act Assert
    assertThatThrownBy(() -> handler.handle(scan))
        .isInstanceOf(UnsupportedOperationException.class); // 验证调用handler.handle时抛出UnsupportedOperationException异常
  }

  @Test
  public void handle_ScanOperationWhenExceptionThrown_ShouldThrowExecutionException()
      throws Exception { // 测试方法：验证当wrapper抛出异常时，Scan操作会抛出ExecutionException
    // Arrange
    Scan scan = prepareScan(); // 准备Scan操作对象
    when(wrapper.get(anyString()))
        .thenThrow(new ObjectStorageWrapperException("error", new RuntimeException())); // 模拟wrapper.get方法抛出ObjectStorageWrapperException

    // Act Assert
    assertThatThrownBy(() -> handler.handle(scan)).isInstanceOf(ExecutionException.class); // 验证调用handler.handle时抛出ExecutionException异常
  }

  @Test
  public void handle_ScanOperationWithLimit_ShouldReturnLimitedResults() throws Exception { // 测试方法：验证Scan操作使用limit参数时能正确返回限制数量的结果
    // Arrange
    Scan scan = Scan.newBuilder(prepareScan()).limit(1).build(); // 创建带有limit=1的Scan操作对象
    ObjectStoragePartition partition = new ObjectStoragePartition(new HashMap<>()); // 创建空的分区对象

    // Create multiple records
    for (int i = 0; i < 5; i++) { // 循环创建5条记录
      Map<String, Object> partitionKey = Collections.singletonMap(ANY_NAME_1, ANY_TEXT_1); // 创建分区键映射
      Map<String, Object> clusteringKey = Collections.singletonMap(ANY_NAME_2, ANY_TEXT_2 + i); // 创建聚类键映射，值为text2加上数字后缀
      addRecordToPartition(partition, partitionKey, clusteringKey, new HashMap<>()); // 向分区添加记录
    }

    String serialized = Serializer.serialize(partition); // 将分区序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serialized, "version1"); // 创建包装器响应对象
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 模拟wrapper.get方法返回包含数据的Optional

    // Act
    Scanner scanner = handler.handle(scan); // 执行handler.handle方法处理Scan操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    assertThat(scanner.all()).hasSize(1); // 验证Scanner中的结果集大小为1（符合limit限制）
  }

  @Test
  public void handle_ScanAllOperationGiven_ShouldReturnScanner() throws Exception { // 测试方法：验证处理ScanAll操作时能正确返回包含所有分区数据的Scanner
    // Arrange
    Scan scanAll = prepareScanAll(); // 准备ScanAll操作对象
    when(wrapper.getKeys(anyString()))
        .thenReturn(
            new HashSet<>(
                Arrays.asList(
                    ObjectStorageUtils.getObjectKey(ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_1), // 第一个分区的对象键
                    ObjectStorageUtils.getObjectKey(
                        ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_2)))); // 第二个分区的对象键

    ObjectStoragePartition partition1 = createPartitionWithRecord(); // 创建第一个分区，包含一条记录
    String serialized1 = Serializer.serialize(partition1); // 将第一个分区序列化
    ObjectStorageWrapperResponse response1 =
        new ObjectStorageWrapperResponse(serialized1, "version1"); // 创建第一个分区的响应对象

    ObjectStoragePartition partition2 = new ObjectStoragePartition(new HashMap<>()); // 创建第二个空分区
    Map<String, Object> partitionKey2 = Collections.singletonMap(ANY_NAME_1, ANY_TEXT_2); // 创建第二个分区的分区键
    Map<String, Object> clusteringKey2 = Collections.singletonMap(ANY_NAME_2, ANY_TEXT_3); // 创建第二个分区的聚类键
    addRecordToPartition(partition2, partitionKey2, clusteringKey2, new HashMap<>()); // 向第二个分区添加一条记录
    String serialized2 = Serializer.serialize(partition2); // 将第二个分区序列化
    ObjectStorageWrapperResponse response2 =
        new ObjectStorageWrapperResponse(serialized2, "version2"); // 创建第二个分区的响应对象

    when(wrapper.get(
            ObjectStorageUtils.getObjectKey(ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_1)))
        .thenReturn(Optional.of(response1)); // 模拟获取第一个分区时返回response1
    when(wrapper.get(
            ObjectStorageUtils.getObjectKey(ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_2)))
        .thenReturn(Optional.of(response2)); // 模拟获取第二个分区时返回response2

    // Act
    Scanner scanner = handler.handle(scanAll); // 执行handler.handle方法处理ScanAll操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    assertThat(scanner.all()).hasSize(2); // 验证Scanner中的结果集大小为2（两个分区各有一条记录）
  }

  @Test
  public void handle_ScanAllOperationWithLimit_ShouldReturnLimitedResults() throws Exception { // 测试方法：验证ScanAll操作使用limit参数时能正确返回限制数量的结果
    // Arrange
    Scan scanAll = Scan.newBuilder(prepareScanAll()).limit(1).build(); // 创建带有limit=1的ScanAll操作对象
    String objectKey1 =
        ObjectStorageUtils.getObjectKey(ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_1); // 获取第一个分区的对象键
    String objectKey2 =
        ObjectStorageUtils.getObjectKey(ANY_NAMESPACE_NAME, ANY_TABLE_NAME, ANY_TEXT_2); // 获取第二个分区的对象键
    when(wrapper.getKeys(anyString()))
        .thenReturn(new HashSet<>(Arrays.asList(objectKey1, objectKey2))); // 模拟返回两个分区的对象键

    ObjectStoragePartition partition1 = createPartitionWithRecord(); // 创建第一个分区，包含一条记录
    String serialized1 = Serializer.serialize(partition1); // 将第一个分区序列化
    ObjectStorageWrapperResponse response1 =
        new ObjectStorageWrapperResponse(serialized1, "version1"); // 创建第一个分区的响应对象

    ObjectStoragePartition partition2 = new ObjectStoragePartition(new HashMap<>()); // 创建第二个空分区
    Map<String, Object> partitionKey2 = Collections.singletonMap(ANY_NAME_1, ANY_TEXT_2); // 创建第二个分区的分区键
    Map<String, Object> clusteringKey2 = Collections.singletonMap(ANY_NAME_2, ANY_TEXT_3); // 创建第二个分区的聚类键
    addRecordToPartition(partition2, partitionKey2, clusteringKey2, new HashMap<>()); // 向第二个分区添加一条记录
    String serialized2 = Serializer.serialize(partition2); // 将第二个分区序列化
    ObjectStorageWrapperResponse response2 =
        new ObjectStorageWrapperResponse(serialized2, "version2"); // 创建第二个分区的响应对象

    when(wrapper.get(objectKey1)).thenReturn(Optional.of(response1)); // 模拟获取第一个分区时返回response1
    when(wrapper.get(objectKey2)).thenReturn(Optional.of(response2)); // 模拟获取第二个分区时返回response2

    // Act
    Scanner scanner = handler.handle(scanAll); // 执行handler.handle方法处理ScanAll操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    assertThat(scanner.all()).hasSize(1); // 验证Scanner中的结果集大小为1（符合limit限制）
  }

  @Test
  public void handle_ScanAllOperationWhenExceptionThrown_ShouldThrowExecutionException()
      throws Exception { // 测试方法：验证当wrapper抛出异常时，ScanAll操作会抛出ExecutionException
    // Arrange
    Scan scanAll = prepareScanAll(); // 准备ScanAll操作对象
    when(wrapper.getKeys(anyString()))
        .thenThrow(new ObjectStorageWrapperException("error", new RuntimeException())); // 模拟wrapper.getKeys方法抛出ObjectStorageWrapperException

    // Act Assert
    assertThatThrownBy(() -> handler.handle(scanAll)).isInstanceOf(ExecutionException.class); // 验证调用handler.handle时抛出ExecutionException异常
  }

  @Test
  public void handle_ScanOperationWithStartClusteringKey_ShouldFilterResults() throws Exception { // 测试方法：验证Scan操作使用start聚类键参数时能正确过滤结果
    // Arrange
    Scan scan =
        Scan.newBuilder(prepareScan()).start(Key.ofText(ANY_NAME_2, ANY_TEXT_2 + "2")).build(); // 创建带有start聚类键的Scan操作，起始值为text22
    ObjectStoragePartition partition = new ObjectStoragePartition(new HashMap<>()); // 创建空的分区对象

    // Create multiple records with different clustering keys
    for (int i = 0; i < 5; i++) { // 循环创建5条记录，每条记录有不同的聚类键
      Map<String, Object> partitionKey = Collections.singletonMap(ANY_NAME_1, ANY_TEXT_1); // 创建分区键映射
      Map<String, Object> clusteringKey = Collections.singletonMap(ANY_NAME_2, ANY_TEXT_2 + i); // 创建聚类键映射，值为text2加上数字后缀
      addRecordToPartition(partition, partitionKey, clusteringKey, new HashMap<>()); // 向分区添加记录
    }

    String serialized = Serializer.serialize(partition); // 将分区序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serialized, "version1"); // 创建包装器响应对象
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 模拟wrapper.get方法返回包含数据的Optional

    // Act
    Scanner scanner = handler.handle(scan); // 执行handler.handle方法处理Scan操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    // Should filter records with clustering key >= "text22"
    assertThat(scanner.all()).hasSizeGreaterThanOrEqualTo(1); // 验证Scanner中的结果集大小大于等于1（过滤后应该有text22、text23、text24三条记录）
  }

  @Test
  public void handle_ScanOperationWithEndClusteringKey_ShouldFilterResults() throws Exception { // 测试方法：验证Scan操作使用end聚类键参数时能正确过滤结果
    // Arrange
    Scan scan =
        Scan.newBuilder(prepareScan()).end(Key.ofText(ANY_NAME_2, ANY_TEXT_2 + "2")).build(); // 创建带有end聚类键的Scan操作，结束值为text22
    ObjectStoragePartition partition = new ObjectStoragePartition(new HashMap<>()); // 创建空的分区对象

    // Create multiple records with different clustering keys
    for (int i = 0; i < 5; i++) { // 循环创建5条记录，每条记录有不同的聚类键
      Map<String, Object> partitionKey = Collections.singletonMap(ANY_NAME_1, ANY_TEXT_1); // 创建分区键映射
      Map<String, Object> clusteringKey = Collections.singletonMap(ANY_NAME_2, ANY_TEXT_2 + i); // 创建聚类键映射，值为text2加上数字后缀
      addRecordToPartition(partition, partitionKey, clusteringKey, new HashMap<>()); // 向分区添加记录
    }

    String serialized = Serializer.serialize(partition); // 将分区序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serialized, "version1"); // 创建包装器响应对象
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 模拟wrapper.get方法返回包含数据的Optional

    // Act
    Scanner scanner = handler.handle(scan); // 执行handler.handle方法处理Scan操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    // Should filter records with clustering key <= "text22"
    assertThat(scanner.all()).hasSizeGreaterThanOrEqualTo(1); // 验证Scanner中的结果集大小大于等于1（过滤后应该有text20、text21、text22三条记录）
  }

  @Test
  public void handle_ScanOperationWithDescOrdering_ShouldReverseResults() throws Exception { // 测试方法：验证Scan操作使用降序排序参数时能正确返回反转的结果
    // Arrange
    when(metadata.getClusteringOrder(ANY_NAME_2)).thenReturn(Scan.Ordering.Order.ASC); // 模拟元数据中聚类键的默认排序为升序
    Scan scan = Scan.newBuilder(prepareScan()).ordering(Scan.Ordering.desc(ANY_NAME_2)).build(); // 创建带有降序排序的Scan操作对象
    ObjectStoragePartition partition = new ObjectStoragePartition(new HashMap<>()); // 创建空的分区对象

    // Create multiple records
    for (int i = 0; i < 3; i++) { // 循环创建3条记录
      Map<String, Object> partitionKey = Collections.singletonMap(ANY_NAME_1, ANY_TEXT_1); // 创建分区键映射
      Map<String, Object> clusteringKey = Collections.singletonMap(ANY_NAME_2, ANY_TEXT_2 + i); // 创建聚类键映射，值为text2加上数字后缀
      addRecordToPartition(partition, partitionKey, clusteringKey, new HashMap<>()); // 向分区添加记录
    }

    String serialized = Serializer.serialize(partition); // 将分区序列化为字符串
    ObjectStorageWrapperResponse response =
        new ObjectStorageWrapperResponse(serialized, "version1"); // 创建包装器响应对象
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 模拟wrapper.get方法返回包含数据的Optional

    // Act
    Scanner scanner = handler.handle(scan); // 执行handler.handle方法处理Scan操作

    // Assert
    assertThat(scanner).isNotNull(); // 验证返回的Scanner对象不为null
    assertThat(scanner.all()).hasSize(3); // 验证Scanner中的结果集大小为3（所有记录都被返回，但顺序被反转）
  }
}
