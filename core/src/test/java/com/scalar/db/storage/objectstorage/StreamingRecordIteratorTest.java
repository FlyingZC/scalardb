package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class StreamingRecordIteratorTest { // 测试类：用于测试 StreamingRecordIterator 类的功能，该类负责流式遍历对象存储中的分区记录
  private static final String NAMESPACE = "test_namespace"; // 常量：测试用的命名空间名称
  private static final String TABLE = "test_table"; // 常量：测试用的表名称
  private static final String PARTITION_KEY_1 = "partition1"; // 常量：第一个测试分区键
  private static final String PARTITION_KEY_2 = "partition2"; // 常量：第二个测试分区键
  private static final String PARTITION_KEY_3 = "partition3"; // 常量：第三个测试分区键
  private static final String VERSION = "version1"; // 常量：测试用的版本号

  @Mock private ObjectStorageWrapper wrapper; // Mock对象：对象存储包装器，用于模拟对象存储操作

  @BeforeEach
  public void setUp() throws Exception { // 测试前置方法：在每个测试方法执行前初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化并自动关闭Mock注解
  }

  @Test
  public void hasNext_WhenNoPartitionKeys_ShouldReturnFalse() { // 测试方法：验证当没有分区键时，hasNext应返回false
    // Arrange
    List<String> partitionKeys = Collections.emptyList(); // 准备：创建空的分区键列表
    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例，传入空的分区键列表
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    boolean hasNext = iterator.hasNext(); // 执行：调用hasNext方法检查是否有下一个记录

    // Assert
    assertThat(hasNext).isFalse(); // 断言：验证hasNext返回false
  }

  @Test
  public void next_WhenNoPartitionKeys_ShouldThrowNoSuchElementException() { // 测试方法：验证当没有分区键时，next应抛出NoSuchElementException
    // Arrange
    List<String> partitionKeys = Collections.emptyList(); // 准备：创建空的分区键列表
    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例，传入空的分区键列表
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act & Assert
    assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class); // 执行并断言：验证调用next方法抛出NoSuchElementException异常
  }

  @Test
  public void hasNext_WhenSinglePartitionWithRecords_ShouldReturnTrue() throws Exception { // 测试方法：验证当单个分区包含记录时，hasNext应返回true
    // Arrange
    List<String> partitionKeys = Collections.singletonList(PARTITION_KEY_1); // 准备：创建包含一个分区键的列表
    Map<String, ObjectStorageRecord> records = createRecords(2); // 准备：创建包含2条记录的映射
    setupPartitionWithRecords(PARTITION_KEY_1, records); // 准备：设置模拟分区数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    boolean hasNext = iterator.hasNext(); // 执行：调用hasNext方法检查是否有下一个记录

    // Assert
    assertThat(hasNext).isTrue(); // 断言：验证hasNext返回true
  }

  @Test
  public void next_WhenSinglePartitionWithRecords_ShouldReturnAllRecords() throws Exception { // 测试方法：验证当单个分区包含记录时，next应返回所有记录
    // Arrange
    List<String> partitionKeys = Collections.singletonList(PARTITION_KEY_1); // 准备：创建包含一个分区键的列表
    Map<String, ObjectStorageRecord> records = createRecords(2); // 准备：创建包含2条记录的映射
    setupPartitionWithRecords(PARTITION_KEY_1, records); // 准备：设置模拟分区数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    List<ObjectStorageRecord> result = new ArrayList<>(); // 执行：创建结果列表用于存储迭代出的记录
    while (iterator.hasNext()) { // 执行：遍历迭代器直到没有更多记录
      result.add(iterator.next()); // 执行：将每条记录添加到结果列表
    }

    // Assert
    assertThat(result).hasSize(2); // 断言：验证结果列表包含2条记录
    assertThat(result).containsAll(records.values()); // 断言：验证结果列表包含所有创建的记录
  }

  @Test
  public void next_WhenMultiplePartitionsWithRecords_ShouldReturnAllRecordsInOrder() // 测试方法：验证当多个分区包含记录时，next应按顺序返回所有记录
      throws Exception {
    // Arrange
    List<String> partitionKeys = Arrays.asList(PARTITION_KEY_1, PARTITION_KEY_2, PARTITION_KEY_3); // 准备：创建包含三个分区键的列表
    Map<String, ObjectStorageRecord> records1 = createRecords(2, "record1_"); // 准备：为第一个分区创建2条记录
    Map<String, ObjectStorageRecord> records2 = createRecords(3, "record2_"); // 准备：为第二个分区创建3条记录
    Map<String, ObjectStorageRecord> records3 = createRecords(1, "record3_"); // 准备：为第三个分区创建1条记录

    setupPartitionWithRecords(PARTITION_KEY_1, records1); // 准备：设置第一个分区的模拟数据
    setupPartitionWithRecords(PARTITION_KEY_2, records2); // 准备：设置第二个分区的模拟数据
    setupPartitionWithRecords(PARTITION_KEY_3, records3); // 准备：设置第三个分区的模拟数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    List<ObjectStorageRecord> result = new ArrayList<>(); // 执行：创建结果列表用于存储迭代出的记录
    while (iterator.hasNext()) { // 执行：遍历迭代器直到没有更多记录
      result.add(iterator.next()); // 执行：将每条记录添加到结果列表
    }

    // Assert
    assertThat(result).hasSize(6); // 断言：验证结果列表总共包含6条记录
    assertThat(result.subList(0, 2)).containsAll(records1.values()); // 断言：验证前2条记录来自第一个分区
    assertThat(result.subList(2, 5)).containsAll(records2.values()); // 断言：验证中间3条记录来自第二个分区
    assertThat(result.subList(5, 6)).containsAll(records3.values()); // 断言：验证最后1条记录来自第三个分区
  }

  @Test
  public void next_WhenPartitionDoesNotExist_ShouldSkipPartition() throws Exception { // 测试方法：验证当分区不存在时，next应跳过该分区
    // Arrange
    List<String> partitionKeys = Arrays.asList(PARTITION_KEY_1, PARTITION_KEY_2); // 准备：创建包含两个分区键的列表
    Map<String, ObjectStorageRecord> records = createRecords(2); // 准备：创建包含2条记录的映射

    setupNonExistentPartition(); // 准备：设置第一个分区为不存在
    setupPartitionWithRecords(PARTITION_KEY_2, records); // 准备：设置第二个分区的模拟数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    List<ObjectStorageRecord> result = new ArrayList<>(); // 执行：创建结果列表用于存储迭代出的记录
    while (iterator.hasNext()) { // 执行：遍历迭代器直到没有更多记录
      result.add(iterator.next()); // 执行：将每条记录添加到结果列表
    }

    // Assert
    assertThat(result).hasSize(2); // 断言：验证结果列表包含2条记录（跳过了不存在的分区）
    assertThat(result).containsAll(records.values()); // 断言：验证结果列表包含所有创建的记录
  }

  @Test
  public void next_WhenPartitionHasNoRecords_ShouldSkipPartition() throws Exception { // 测试方法：验证当分区没有记录时，next应跳过该分区
    // Arrange
    List<String> partitionKeys = Arrays.asList(PARTITION_KEY_1, PARTITION_KEY_2); // 准备：创建包含两个分区键的列表
    Map<String, ObjectStorageRecord> records = createRecords(2); // 准备：创建包含2条记录的映射

    setupPartitionWithRecords(PARTITION_KEY_1, Collections.emptyMap()); // 准备：设置第一个分区为空记录
    setupPartitionWithRecords(PARTITION_KEY_2, records); // 准备：设置第二个分区的模拟数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    List<ObjectStorageRecord> result = new ArrayList<>(); // 执行：创建结果列表用于存储迭代出的记录
    while (iterator.hasNext()) { // 执行：遍历迭代器直到没有更多记录
      result.add(iterator.next()); // 执行：将每条记录添加到结果列表
    }

    // Assert
    assertThat(result).hasSize(2); // 断言：验证结果列表包含2条记录（跳过了空分区）
    assertThat(result).containsAll(records.values()); // 断言：验证结果列表包含所有创建的记录
  }

  @Test
  public void hasNext_WhenCalledMultipleTimes_ShouldNotLoadPartitionMultipleTimes() // 测试方法：验证多次调用hasNext不应多次加载分区
      throws Exception {
    // Arrange
    List<String> partitionKeys = Collections.singletonList(PARTITION_KEY_1); // 准备：创建包含一个分区键的列表
    Map<String, ObjectStorageRecord> records = createRecords(1); // 准备：创建包含1条记录的映射
    setupPartitionWithRecords(PARTITION_KEY_1, records); // 准备：设置模拟分区数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    boolean hasNext1 = iterator.hasNext(); // 执行：第一次调用hasNext
    boolean hasNext2 = iterator.hasNext(); // 执行：第二次调用hasNext
    boolean hasNext3 = iterator.hasNext(); // 执行：第三次调用hasNext

    // Assert
    assertThat(hasNext1).isTrue(); // 断言：验证第一次调用返回true
    assertThat(hasNext2).isTrue(); // 断言：验证第二次调用返回true
    assertThat(hasNext3).isTrue(); // 断言：验证第三次调用返回true
    // wrapper.get should be called only once
    verify(wrapper, times(1)).get(anyString()); // 断言：验证wrapper.get方法只被调用了一次，证明分区只加载了一次
  }

  @Test
  public void next_WhenWrapperThrowsException_ShouldThrowRuntimeException() throws Exception { // 测试方法：验证当wrapper抛出异常时，应抛出RuntimeException
    // Arrange
    List<String> partitionKeys = Collections.singletonList(PARTITION_KEY_1); // 准备：创建包含一个分区键的列表
    ObjectStorageWrapperException exception = // 准备：创建对象存储包装器异常
        new ObjectStorageWrapperException("Test error", new RuntimeException()); // 准备：使用测试错误消息和运行时异常创建异常实例
    when(wrapper.get(anyString())).thenThrow(exception); // 准备：设置wrapper.get方法抛出异常

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act & Assert
    assertThatThrownBy(iterator::hasNext).isInstanceOf(RuntimeException.class); // 执行并断言：验证调用hasNext方法抛出RuntimeException
  }

  @Test
  public void hasNext_AfterConsumingAllRecords_ShouldReturnFalse() throws Exception { // 测试方法：验证消费完所有记录后，hasNext应返回false
    // Arrange
    List<String> partitionKeys = Collections.singletonList(PARTITION_KEY_1); // 准备：创建包含一个分区键的列表
    Map<String, ObjectStorageRecord> records = createRecords(2); // 准备：创建包含2条记录的映射
    setupPartitionWithRecords(PARTITION_KEY_1, records); // 准备：设置模拟分区数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    iterator.next(); // 执行：消费第一条记录
    iterator.next(); // 执行：消费第二条记录
    boolean hasNext = iterator.hasNext(); // 执行：检查是否还有更多记录

    // Assert
    assertThat(hasNext).isFalse(); // 断言：验证hasNext返回false
  }

  @Test
  public void next_AfterConsumingAllRecords_ShouldThrowNoSuchElementException() throws Exception { // 测试方法：验证消费完所有记录后，next应抛出NoSuchElementException
    // Arrange
    List<String> partitionKeys = Collections.singletonList(PARTITION_KEY_1); // 准备：创建包含一个分区键的列表
    Map<String, ObjectStorageRecord> records = createRecords(1); // 准备：创建包含1条记录的映射
    setupPartitionWithRecords(PARTITION_KEY_1, records); // 准备：设置模拟分区数据

    StreamingRecordIterator iterator = // 准备：创建流式记录迭代器实例
        new StreamingRecordIterator(wrapper, NAMESPACE, TABLE, partitionKeys);

    // Act
    iterator.next(); // 执行：消费唯一的一条记录

    // Assert
    assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class); // 执行并断言：验证再次调用next方法抛出NoSuchElementException
  }

  private Map<String, ObjectStorageRecord> createRecords(int count) { // 私有辅助方法：创建指定数量的记录映射，使用默认前缀
    return createRecords(count, "record_"); // 返回：调用重载方法，使用默认前缀"record_"
  }

  private Map<String, ObjectStorageRecord> createRecords(int count, String prefix) { // 私有辅助方法：创建指定数量和前缀的记录映射
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建：用于存储记录的HashMap
    for (int i = 0; i < count; i++) { // 循环：创建指定数量的记录
      String recordId = prefix + i; // 创建：记录ID，使用前缀和索引组合
      ObjectStorageRecord record = // 创建：使用构建器模式创建对象存储记录
          ObjectStorageRecord.newBuilder() // 创建：获取记录构建器
              .id(recordId) // 设置：记录ID
              .partitionKey(Collections.singletonMap("pk", "value")) // 设置：分区键
              .clusteringKey(Collections.singletonMap("ck", "value")) // 设置：聚集键
              .values(Collections.singletonMap("col1", i)) // 设置：列值
              .build(); // 构建：完成记录构建
      records.put(recordId, record); // 添加：将记录存入映射
    }
    return records; // 返回：包含所有记录的映射
  }

  private void setupPartitionWithRecords( // 私有辅助方法：设置模拟分区数据，用于测试
      String partitionKey, Map<String, ObjectStorageRecord> records) // 参数：分区键和记录映射
      throws ObjectStorageWrapperException {
    ObjectStoragePartition partition = new ObjectStoragePartition(records); // 创建：对象存储分区实例
    String serializedPartition = Serializer.serialize(partition); // 序列化：将分区对象序列化为字符串
    ObjectStorageWrapperResponse response = // 创建：对象存储包装器响应
        new ObjectStorageWrapperResponse(serializedPartition, VERSION); // 创建：使用序列化数据和版本号创建响应
    String objectKey = ObjectStorageUtils.getObjectKey(NAMESPACE, TABLE, partitionKey); // 生成：对象键
    when(wrapper.get(objectKey)).thenReturn(Optional.of(response)); // 设置：模拟wrapper.get方法返回包含响应的Optional
  }

  private void setupNonExistentPartition() throws ObjectStorageWrapperException { // 私有辅助方法：设置不存在的分区模拟数据
    String objectKey = // 生成：对象键
        ObjectStorageUtils.getObjectKey( // 调用：获取对象键的工具方法
            NAMESPACE, TABLE, StreamingRecordIteratorTest.PARTITION_KEY_1); // 使用：命名空间、表名和第一个分区键
    when(wrapper.get(objectKey)).thenReturn(Optional.empty()); // 设置：模拟wrapper.get方法返回空的Optional，表示分区不存在
  }
}
