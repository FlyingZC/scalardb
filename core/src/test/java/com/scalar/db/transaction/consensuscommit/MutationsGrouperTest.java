package com.scalar.db.transaction.consensuscommit; // 声明包名，位于consensuscommit事务模块下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.mockito.Mockito.mock; // 导入Mockito的mock静态方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when静态方法，用于设置模拟对象的行为

import com.scalar.db.api.Mutation; // 导入Mutation接口，表示数据库的变更操作
import com.scalar.db.api.Put; // 导入Put类，表示插入或更新操作
import com.scalar.db.api.StorageInfo; // 导入StorageInfo接口，表示存储的元数据信息
import com.scalar.db.common.StorageInfoProvider; // 导入StorageInfoProvider接口，用于提供存储信息
import com.scalar.db.exception.storage.ExecutionException; // 导入ExecutionException异常类，表示存储执行异常
import com.scalar.db.io.Key; // 导入Key类，表示数据库记录的键
import java.util.ArrayList; // 导入ArrayList类，用于动态数组
import java.util.Arrays; // 导入Arrays类，用于数组操作
import java.util.Collections; // 导入Collections类，用于集合工具方法
import java.util.List; // 导入List接口，表示列表集合
import java.util.Optional; // 导入Optional类，用于可能为空的值
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，表示在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入Test注解，表示测试方法
import org.mockito.Mock; // 导入Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mockito注解

public class MutationsGrouperTest { // 测试类：用于测试MutationsGrouper类的分组功能，验证不同原子性级别下的分组逻辑

  @Mock private StorageInfoProvider storageInfoProvider; // 使用Mock注解创建StorageInfoProvider的模拟对象，用于提供存储信息

  private MutationsGrouper grouper; // 声明MutationsGrouper实例，用于测试分组逻辑

  @BeforeEach // 在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 设置测试环境的方法
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建所有@Mock标注的模拟对象

    grouper = new MutationsGrouper(storageInfoProvider); // 创建MutationsGrouper实例，传入模拟的StorageInfoProvider
  }

  @Test // 标记为测试方法
  public void groupMutations_WithEmptyCollection_ShouldReturnEmptyList() throws ExecutionException { // 测试：当输入空集合时，应返回空列表
    // Act // 执行操作阶段
    List<List<Mutation>> result = grouper.groupMutations(Collections.emptyList()); // 调用groupMutations方法，传入空集合，期望返回空列表

    // Assert // 断言验证阶段
    assertThat(result).isEmpty(); // 验证结果列表为空
  }

  @Test // 标记为测试方法
  public void groupMutations_WithRecordAtomicity_ShouldGroupCorrectly() throws ExecutionException { // 测试：使用记录级原子性时，应正确分组
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.RECORD); // 返回记录级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Three mutations with different records // 创建三个针对不同记录的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key clusteringKey1 = mock(Key.class); // 创建第一个聚簇键的模拟对象
    Mutation mutation1 = // 创建第一个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey1)); // 调用辅助方法创建mutation1，使用partitionKey1和clusteringKey1

    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Key clusteringKey2 = mock(Key.class); // 创建第二个聚簇键的模拟对象
    Mutation mutation2 = // 创建第二个变更操作
        createMutation(namespace, table, partitionKey2, Optional.of(clusteringKey2)); // 调用辅助方法创建mutation2，使用partitionKey2和clusteringKey2

    Key clusteringKey3 = mock(Key.class); // 创建第三个聚簇键的模拟对象
    Mutation mutation3 = // 创建第三个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey3)); // 调用辅助方法创建mutation3，使用partitionKey1和clusteringKey3

    Mutation mutation4 = // 创建第四个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey1)); // 调用辅助方法创建mutation4，使用partitionKey1和clusteringKey1（与mutation1相同）

    Mutation mutation5 = // 创建第五个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey3)); // 调用辅助方法创建mutation5，使用partitionKey1和clusteringKey3（与mutation3相同）

    // Act // 执行操作阶段
    List<List<Mutation>> result = // 调用groupMutations方法进行分组
        grouper.groupMutations( // 传入包含5个变更操作的列表
            Arrays.asList(mutation1, mutation2, mutation3, mutation4, mutation5)); // 将mutation1到mutation5转换为列表

    // Assert // 断言验证阶段
    assertThat(result).hasSize(3); // 验证结果包含3个分组
    assertThat(result.get(0)).containsExactly(mutation1, mutation4); // 验证第一个分组包含mutation1和mutation4（相同记录）
    assertThat(result.get(1)).containsExactly(mutation2); // 验证第二个分组只包含mutation2（独立记录）
    assertThat(result.get(2)).containsExactly(mutation3, mutation5); // 验证第三个分组包含mutation3和mutation5（相同记录）
  }

  @Test // 标记为测试方法
  public void groupMutations_WithPartitionAtomicity_ShouldGroupCorrectly() // 测试：使用分区级原子性时，应正确分组
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.PARTITION); // 返回分区级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Three mutations with two different partitions // 创建三个针对两个不同分区的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key clusteringKey1 = mock(Key.class); // 创建第一个聚簇键的模拟对象
    Mutation mutation1 = // 创建第一个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey1)); // 调用辅助方法创建mutation1，使用partitionKey1

    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Key clusteringKey2 = mock(Key.class); // 创建第二个聚簇键的模拟对象
    Mutation mutation2 = // 创建第二个变更操作
        createMutation(namespace, table, partitionKey2, Optional.of(clusteringKey2)); // 调用辅助方法创建mutation2，使用partitionKey2

    Key clusteringKey3 = mock(Key.class); // 创建第三个聚簇键的模拟对象
    Mutation mutation3 = // 创建第三个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey3)); // 调用辅助方法创建mutation3，使用partitionKey1（与mutation1相同分区）

    // Act // 执行操作阶段
    List<List<Mutation>> result = // 调用groupMutations方法进行分组
        grouper.groupMutations(Arrays.asList(mutation1, mutation2, mutation3)); // 传入包含3个变更操作的列表

    // Assert // 断言验证阶段
    assertThat(result).hasSize(2); // 验证结果包含2个分组
    assertThat(result.get(0)).containsExactly(mutation1, mutation3); // 验证第一个分组包含mutation1和mutation3（相同分区）
    assertThat(result.get(1)).containsExactly(mutation2); // 验证第二个分组只包含mutation2（独立分区）
  }

  @Test // 标记为测试方法
  public void groupMutations_WithTableAtomicity_ShouldGroupCorrectly() throws ExecutionException { // 测试：使用表级原子性时，应正确分组
    // Arrange // 准备测试数据阶段
    String namespace1 = "ns1"; // 定义第一个命名空间名称
    String namespace2 = "ns2"; // 定义第二个命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.TABLE); // 返回表级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace1)).thenReturn(storageInfo); // 设置StorageInfoProvider对namespace1返回storageInfo
    when(storageInfoProvider.getStorageInfo(namespace2)).thenReturn(storageInfo); // 设置StorageInfoProvider对namespace2返回storageInfo

    // Three mutations with two different tables // 创建四个针对两个不同表的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace1, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对namespace1的table1

    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation2 = createMutation(namespace1, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对namespace1的table2

    Key partitionKey3 = mock(Key.class); // 创建第三个分区键的模拟对象
    Mutation mutation3 = createMutation(namespace1, table1, partitionKey3, Optional.empty()); // 创建mutation3，针对namespace1的table1（与mutation1相同表）

    Mutation mutation4 = createMutation(namespace2, table1, partitionKey1, Optional.empty()); // 创建mutation4，针对namespace2的table1

    // Act // 执行操作阶段
    List<List<Mutation>> result = // 调用groupMutations方法进行分组
        grouper.groupMutations(Arrays.asList(mutation1, mutation2, mutation3, mutation4)); // 传入包含4个变更操作的列表

    // Assert // 断言验证阶段
    assertThat(result).hasSize(3); // 验证结果包含3个分组
    assertThat(result.get(0)).containsExactly(mutation1, mutation3); // 验证第一个分组包含mutation1和mutation3（相同表）
    assertThat(result.get(1)).containsExactly(mutation2); // 验证第二个分组只包含mutation2（独立表）
    assertThat(result.get(2)).containsExactly(mutation4); // 验证第三个分组只包含mutation4（不同命名空间）
  }

  @Test // 标记为测试方法
  public void groupMutations_WithBatchSizeLimit_ShouldCreateMultipleBatches() // 测试：当达到批次大小限制时，应创建多个批次
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.TABLE); // 返回表级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(2); // 设置最大原子操作数量为2（限制批次大小）
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create 5 mutations for the same table // 为同一表创建5个变更操作
    List<Mutation> mutations = new ArrayList<>(); // 创建变更操作列表
    for (int i = 0; i < 5; i++) { // 循环5次，创建5个变更操作
      Key partitionKey = mock(Key.class); // 每次循环创建一个新的分区键模拟对象
      mutations.add(createMutation(namespace, table, partitionKey, Optional.empty())); // 将创建的变更操作添加到列表中
    }

    // Act // 执行操作阶段
    List<List<Mutation>> result = grouper.groupMutations(mutations); // 调用groupMutations方法进行分组

    // Assert // 断言验证阶段
    assertThat(result).hasSize(3); // 验证结果包含3个批次（5个操作，每批最多2个：2+2+1）
    assertThat(result.get(0).size()).isEqualTo(2); // 验证第一个批次包含2个操作
    assertThat(result.get(1).size()).isEqualTo(2); // 验证第二个批次包含2个操作
    assertThat(result.get(2).size()).isEqualTo(1); // 验证第三个批次包含1个操作
  }

  @Test // 标记为测试方法
  public void groupMutations_WithNamespaceAtomicity_ShouldGroupCorrectly() // 测试：使用命名空间级原子性时，应正确分组
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace1 = "ns1"; // 定义第一个命名空间名称
    String namespace2 = "ns2"; // 定义第二个命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.NAMESPACE); // 返回命名空间级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace1)).thenReturn(storageInfo); // 设置StorageInfoProvider对namespace1返回storageInfo
    when(storageInfoProvider.getStorageInfo(namespace2)).thenReturn(storageInfo); // 设置StorageInfoProvider对namespace2返回storageInfo

    // Create mutations for different namespaces // 为不同命名空间创建变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace1, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对namespace1的table1

    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation2 = createMutation(namespace2, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对namespace2的table2

    Key partitionKey3 = mock(Key.class); // 创建第三个分区键的模拟对象
    Mutation mutation3 = createMutation(namespace1, table2, partitionKey3, Optional.empty()); // 创建mutation3，针对namespace1的table2（与mutation1相同命名空间）

    // Act // 执行操作阶段
    List<List<Mutation>> result = // 调用groupMutations方法进行分组
        grouper.groupMutations(Arrays.asList(mutation1, mutation2, mutation3)); // 传入包含3个变更操作的列表

    // Assert // 断言验证阶段
    assertThat(result).hasSize(2); // 验证结果包含2个分组
    assertThat(result.get(0)).containsExactly(mutation1, mutation3); // 验证第一个分组包含mutation1和mutation3（相同命名空间）
    assertThat(result.get(1)).containsExactly(mutation2); // 验证第二个分组只包含mutation2（独立命名空间）
  }

  @Test // 标记为测试方法
  public void groupMutations_WithStorageAtomicity_ShouldGroupCorrectly() throws ExecutionException { // 测试：使用存储级原子性时，应正确分组
    // Arrange // 准备测试数据阶段
    String namespace1 = "ns1"; // 定义第一个命名空间名称
    String namespace2 = "ns2"; // 定义第二个命名空间名称
    String namespace3 = "ns3"; // 定义第三个命名空间名称
    String namespace4 = "ns4"; // 定义第四个命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名

    StorageInfo storageInfo1 = mock(StorageInfo.class); // 创建第一个StorageInfo的模拟对象
    when(storageInfo1.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.STORAGE); // 返回存储级原子性
    when(storageInfo1.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo1.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"

    StorageInfo storageInfo2 = mock(StorageInfo.class); // 创建第二个StorageInfo的模拟对象
    when(storageInfo2.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.STORAGE); // 返回存储级原子性
    when(storageInfo2.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo2.getStorageName()).thenReturn("storage2"); // 设置存储名称为"storage2"

    when(storageInfoProvider.getStorageInfo(namespace1)).thenReturn(storageInfo1); // 设置namespace1返回storageInfo1
    when(storageInfoProvider.getStorageInfo(namespace2)).thenReturn(storageInfo2); // 设置namespace2返回storageInfo2
    when(storageInfoProvider.getStorageInfo(namespace3)).thenReturn(storageInfo2); // 设置namespace3返回storageInfo2（与namespace2相同存储）
    when(storageInfoProvider.getStorageInfo(namespace4)).thenReturn(storageInfo1); // 设置namespace4返回storageInfo1（与namespace1相同存储）

    // Create mutations for different storages // 为不同存储创建变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace1, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对namespace1（storage1）

    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation2 = createMutation(namespace2, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对namespace2（storage2）

    Key partitionKey3 = mock(Key.class); // 创建第三个分区键的模拟对象
    Mutation mutation3 = createMutation(namespace1, table2, partitionKey3, Optional.empty()); // 创建mutation3，针对namespace1（storage1，与mutation1相同存储）

    Mutation mutation4 = createMutation(namespace3, table1, partitionKey1, Optional.empty()); // 创建mutation4，针对namespace3（storage2，与mutation2相同存储）

    Mutation mutation5 = createMutation(namespace4, table2, partitionKey2, Optional.empty()); // 创建mutation5，针对namespace4（storage1，与mutation1相同存储）

    // Act // 执行操作阶段
    List<List<Mutation>> result = // 调用groupMutations方法进行分组
        grouper.groupMutations( // 传入包含5个变更操作的列表
            Arrays.asList(mutation1, mutation2, mutation3, mutation4, mutation5)); // 将mutation1到mutation5转换为列表

    // Assert // 断言验证阶段
    assertThat(result).hasSize(2); // 验证结果包含2个分组
    assertThat(result.get(0)).containsExactly(mutation1, mutation3, mutation5); // 验证第一个分组包含mutation1、mutation3和mutation5（都是storage1）
    assertThat(result.get(1)).containsExactly(mutation2, mutation4); // 验证第二个分组包含mutation2和mutation4（都是storage2）
  }

  @Test // 标记为测试方法
  public void groupMutations_WithStorageAtomicityAndBatchSizeLimit_ShouldGroupCorrectly() // 测试：使用存储级原子性且有批次大小限制时，应正确分组
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace1 = "ns1"; // 定义第一个命名空间名称
    String namespace2 = "ns2"; // 定义第二个命名空间名称
    String namespace3 = "ns3"; // 定义第三个命名空间名称
    String namespace4 = "ns4"; // 定义第四个命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名

    StorageInfo storageInfo1 = mock(StorageInfo.class); // 创建第一个StorageInfo的模拟对象
    when(storageInfo1.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.STORAGE); // 返回存储级原子性
    when(storageInfo1.getMaxAtomicMutationsCount()).thenReturn(2); // 设置最大原子操作数量为2（限制批次大小）
    when(storageInfo1.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"

    StorageInfo storageInfo2 = mock(StorageInfo.class); // 创建第二个StorageInfo的模拟对象
    when(storageInfo2.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.STORAGE); // 返回存储级原子性
    when(storageInfo2.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo2.getStorageName()).thenReturn("storage2"); // 设置存储名称为"storage2"

    when(storageInfoProvider.getStorageInfo(namespace1)).thenReturn(storageInfo1); // 设置namespace1返回storageInfo1
    when(storageInfoProvider.getStorageInfo(namespace2)).thenReturn(storageInfo2); // 设置namespace2返回storageInfo2
    when(storageInfoProvider.getStorageInfo(namespace3)).thenReturn(storageInfo2); // 设置namespace3返回storageInfo2（与namespace2相同存储）
    when(storageInfoProvider.getStorageInfo(namespace4)).thenReturn(storageInfo1); // 设置namespace4返回storageInfo1（与namespace1相同存储）

    // Create mutations for different storages // 为不同存储创建变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace1, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对namespace1（storage1）

    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation2 = createMutation(namespace2, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对namespace2（storage2）

    Key partitionKey3 = mock(Key.class); // 创建第三个分区键的模拟对象
    Mutation mutation3 = createMutation(namespace1, table2, partitionKey3, Optional.empty()); // 创建mutation3，针对namespace1（storage1，与mutation1相同存储）

    Mutation mutation4 = createMutation(namespace3, table1, partitionKey1, Optional.empty()); // 创建mutation4，针对namespace3（storage2，与mutation2相同存储）

    Mutation mutation5 = createMutation(namespace4, table2, partitionKey2, Optional.empty()); // 创建mutation5，针对namespace4（storage1，与mutation1相同存储）

    // Act // 执行操作阶段
    List<List<Mutation>> result = // 调用groupMutations方法进行分组
        grouper.groupMutations( // 传入包含5个变更操作的列表
            Arrays.asList(mutation1, mutation2, mutation3, mutation4, mutation5)); // 将mutation1到mutation5转换为列表

    // Assert // 断言验证阶段
    assertThat(result).hasSize(3); // 验证结果包含3个分组（storage1有3个操作但限制2个/批，storage2有2个操作）
    assertThat(result.get(0)).containsExactly(mutation1, mutation3); // 验证第一个分组包含mutation1和mutation3（storage1的第一批）
    assertThat(result.get(1)).containsExactly(mutation5); // 验证第二个分组包含mutation5（storage1的第二批，因为限制2个/批）
    assertThat(result.get(2)).containsExactly(mutation2, mutation4); // 验证第三个分组包含mutation2和mutation4（storage2）
  }

  @Test // 标记为测试方法
  public void canBeGroupedAltogether_WithEmptyCollection_ShouldReturnTrue() // 测试：当输入空集合时，判断是否可全部分组应返回true
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Collections.emptyList()); // 调用canBeGroupedAltogether方法，传入空集合

    // Assert // 断言验证阶段
    assertThat(result).isTrue(); // 验证结果为true（空集合可以视为可以全部分组）
  }

  @Test // 标记为测试方法
  public void
      canBeGroupedAltogether_WithAllMutationsInSameGroupForRecordAtomicity_ShouldReturnTrue() // 测试：记录级原子性下，所有变更在同一组时应返回true
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.RECORD); // 返回记录级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create multiple mutations with same partition key, clustering key, table and namespace // 创建多个具有相同分区键、聚簇键、表和命名空间的变更操作
    Key partitionKey1 = mock(Key.class); // 创建分区键的模拟对象
    Key clusteringKey1 = mock(Key.class); // 创建聚簇键的模拟对象
    Mutation mutation1 = // 创建第一个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey1)); // 调用辅助方法创建mutation1
    Mutation mutation2 = // 创建第二个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey1)); // 调用辅助方法创建mutation2（与mutation1完全相同）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个相同记录的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isTrue(); // 验证结果为true（两个变更操作针对同一记录，可以全部分组）
  }

  @Test // 标记为测试方法
  public void
      canBeGroupedAltogether_WithAllMutationsInSameGroupForPartitionAtomicity_ShouldReturnTrue() // 测试：分区级原子性下，所有变更在同一组时应返回true
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.PARTITION); // 返回分区级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create mutations with same partition key but different clustering keys // 创建具有相同分区键但不同聚簇键的变更操作
    Key partitionKey1 = mock(Key.class); // 创建分区键的模拟对象
    Key clusteringKey1 = mock(Key.class); // 创建第一个聚簇键的模拟对象
    Key clusteringKey2 = mock(Key.class); // 创建第二个聚簇键的模拟对象
    Mutation mutation1 = // 创建第一个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey1)); // 调用辅助方法创建mutation1
    Mutation mutation2 = // 创建第二个变更操作
        createMutation(namespace, table, partitionKey1, Optional.of(clusteringKey2)); // 调用辅助方法创建mutation2（相同分区，不同聚簇键）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个同分区的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isTrue(); // 验证结果为true（两个变更操作在同一分区，可以全部分组）
  }

  @Test // 标记为测试方法
  public void canBeGroupedAltogether_WithAllMutationsInSameGroupForTableAtomicity_ShouldReturnTrue() // 测试：表级原子性下，所有变更在同一组时应返回true
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.TABLE); // 返回表级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create mutations with same table but different partition keys // 创建具有相同表但不同分区键的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace, table, partitionKey1, Optional.empty()); // 创建mutation1，针对partitionKey1
    Mutation mutation2 = createMutation(namespace, table, partitionKey2, Optional.empty()); // 创建mutation2，针对partitionKey2（相同表，不同分区）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个同表的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isTrue(); // 验证结果为true（两个变更操作在同一表，可以全部分组）
  }

  @Test // 标记为测试方法
  public void
      canBeGroupedAltogether_WithAllMutationsInSameGroupForNamespaceAtomicity_ShouldReturnTrue() // 测试：命名空间级原子性下，所有变更在同一组时应返回true
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.NAMESPACE); // 返回命名空间级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create mutations with same namespace but different tables // 创建具有相同命名空间但不同表的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对table1
    Mutation mutation2 = createMutation(namespace, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对table2（相同命名空间，不同表）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个同命名空间的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isTrue(); // 验证结果为true（两个变更操作在同一命名空间，可以全部分组）
  }

  @Test // 标记为测试方法
  public void
      canBeGroupedAltogether_WithAllMutationsInSameGroupForStorageAtomicity_ShouldReturnTrue() // 测试：存储级原子性下，所有变更在同一组时应返回true
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace1 = "ns1"; // 定义第一个命名空间名称
    String namespace2 = "ns2"; // 定义第二个命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.STORAGE); // 返回存储级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace1)).thenReturn(storageInfo); // 设置StorageInfoProvider对namespace1返回storageInfo
    when(storageInfoProvider.getStorageInfo(namespace2)).thenReturn(storageInfo); // 设置StorageInfoProvider对namespace2返回storageInfo（相同存储）

    // Create mutations with different namespaces but same storage // 创建具有不同命名空间但相同存储的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace1, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对namespace1
    Mutation mutation2 = createMutation(namespace2, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对namespace2（相同存储）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个同存储的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isTrue(); // 验证结果为true（两个变更操作在同一存储，可以全部分组）
  }

  @Test // 标记为测试方法
  public void canBeGroupedAltogether_WithMutationsInDifferentGroups_ShouldReturnFalse() // 测试：当变更操作在不同组时，应返回false
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace1 = "ns1"; // 定义第一个命名空间名称
    String namespace2 = "ns2"; // 定义第二个命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名

    StorageInfo storageInfo1 = mock(StorageInfo.class); // 创建第一个StorageInfo的模拟对象
    when(storageInfo1.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.TABLE); // 返回表级原子性
    when(storageInfo1.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo1.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace1)).thenReturn(storageInfo1); // 设置StorageInfoProvider对namespace1返回storageInfo1

    StorageInfo storageInfo2 = mock(StorageInfo.class); // 创建第二个StorageInfo的模拟对象
    when(storageInfo2.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.TABLE); // 返回表级原子性
    when(storageInfo2.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo2.getStorageName()).thenReturn("storage2"); // 设置存储名称为"storage2"
    when(storageInfoProvider.getStorageInfo(namespace2)).thenReturn(storageInfo2); // 设置StorageInfoProvider对namespace2返回storageInfo2

    // Create mutations with different storage // 创建针对不同存储的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace1, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对namespace1（storage1）
    Mutation mutation2 = createMutation(namespace2, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对namespace2（storage2）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个不同存储的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isFalse(); // 验证结果为false（两个变更操作在不同存储，不能全部分组）
  }

  @Test // 标记为测试方法
  public void
      canBeGroupedAltogether_WithMutationsInDifferentTables_ShouldReturnFalseForTableAtomicity() // 测试：表级原子性下，变更操作在不同表时应返回false
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table1 = "table1"; // 定义第一个表名
    String table2 = "table2"; // 定义第二个表名

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.TABLE); // 返回表级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create mutations with same namespace but different tables // 创建具有相同命名空间但不同表的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace, table1, partitionKey1, Optional.empty()); // 创建mutation1，针对table1
    Mutation mutation2 = createMutation(namespace, table2, partitionKey2, Optional.empty()); // 创建mutation2，针对table2（不同表）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个不同表的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isFalse(); // 验证结果为false（两个变更操作在不同表，不能全部分组）
  }

  @Test // 标记为测试方法
  public void
      canBeGroupedAltogether_WithMutationsInDifferentPartitions_ShouldReturnFalseForPartitionAtomicity() // 测试：分区级原子性下，变更操作在不同分区时应返回false
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名

    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.PARTITION); // 返回分区级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(100); // 设置最大原子操作数量为100
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create mutations with same table but different partition keys // 创建具有相同表但不同分区键的变更操作
    Key partitionKey1 = mock(Key.class); // 创建第一个分区键的模拟对象
    Key partitionKey2 = mock(Key.class); // 创建第二个分区键的模拟对象
    Mutation mutation1 = createMutation(namespace, table, partitionKey1, Optional.empty()); // 创建mutation1，针对partitionKey1
    Mutation mutation2 = createMutation(namespace, table, partitionKey2, Optional.empty()); // 创建mutation2，针对partitionKey2（不同分区）

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(Arrays.asList(mutation1, mutation2)); // 调用canBeGroupedAltogether方法，传入两个不同分区的变更操作

    // Assert // 断言验证阶段
    assertThat(result).isFalse(); // 验证结果为false（两个变更操作在不同分区，不能全部分组）
  }

  @Test // 标记为测试方法
  public void canBeGroupedAltogether_WithOverMaxCount_ShouldReturnFalse() // 测试：当变更操作数量超过最大限制时应返回false
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备测试数据阶段
    String namespace = "ns"; // 定义命名空间名称
    String table = "table"; // 定义表名
    StorageInfo storageInfo = mock(StorageInfo.class); // 创建StorageInfo的模拟对象
    when(storageInfo.getMutationAtomicityUnit()) // 设置模拟对象的行为：获取原子性单位
        .thenReturn(StorageInfo.MutationAtomicityUnit.TABLE); // 返回表级原子性
    when(storageInfo.getMaxAtomicMutationsCount()).thenReturn(3); // 设置最大原子操作数量为3
    when(storageInfo.getStorageName()).thenReturn("storage1"); // 设置存储名称为"storage1"
    when(storageInfoProvider.getStorageInfo(namespace)).thenReturn(storageInfo); // 设置StorageInfoProvider返回模拟的storageInfo

    // Create 4 mutations (one over max count) // 创建4个变更操作（超过最大限制1个）
    List<Mutation> mutations = new ArrayList<>(); // 创建变更操作列表
    for (int i = 0; i < 4; i++) { // 循环4次，创建4个变更操作
      Key partitionKey = mock(Key.class); // 每次循环创建一个新的分区键模拟对象
      mutations.add(createMutation(namespace, table, partitionKey, Optional.empty())); // 将创建的变更操作添加到列表中
    }

    // Act // 执行操作阶段
    boolean result = grouper.canBeGroupedAltogether(mutations); // 调用canBeGroupedAltogether方法，传入4个变更操作

    // Assert // 断言验证阶段
    assertThat(result).isFalse(); // 验证结果为false（4个操作超过最大限制3，不能全部分组）
  }

  private Mutation createMutation( // 私有辅助方法：创建模拟的Mutation对象
      String namespace, String table, Key partitionKey, Optional<Key> clusteringKey) { // 方法参数：命名空间、表名、分区键、可选的聚簇键
    Mutation mutation = mock(Put.class); // 创建Put类的模拟对象（Put是Mutation的子类）
    when(mutation.forNamespace()).thenReturn(Optional.of(namespace)); // 设置模拟对象的行为：返回命名空间
    when(mutation.forTable()).thenReturn(Optional.of(table)); // 设置模拟对象的行为：返回表名
    when(mutation.getPartitionKey()).thenReturn(partitionKey); // 设置模拟对象的行为：返回分区键
    when(mutation.getClusteringKey()).thenReturn(clusteringKey); // 设置模拟对象的行为：返回聚簇键
    return mutation; // 返回创建的模拟Mutation对象
  }
}