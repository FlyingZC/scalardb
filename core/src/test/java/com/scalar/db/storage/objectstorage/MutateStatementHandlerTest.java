package com.scalar.db.storage.objectstorage; // 测试类所在的包路径，用于ObjectStorage存储的变更语句处理器测试

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ异常断言，用于验证异常抛出
import static org.mockito.ArgumentMatchers.any; // 导入Mockito参数匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.verify; // 导入Mockito验证方法，用于验证mock对象的调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于配置mock对象的行为

import com.fasterxml.jackson.core.type.TypeReference; // 导入Jackson的类型引用，用于泛型反序列化
import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建操作条件
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.Operation; // 导入操作基类
import com.scalar.db.api.Put; // 导入插入/更新操作类
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.storage.NoMutationException; // 导入无变更异常
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.Key; // 导入键类，用于表示主键
import java.util.Arrays; // 导入数组工具类
import java.util.Collections; // 导入集合工具类
import java.util.HashMap; // 导入HashMap实现
import java.util.LinkedHashSet; // 导入LinkedHashSet，保持插入顺序的集合
import java.util.Map; // 导入Map接口
import java.util.Optional; // 导入Optional类，用于可能为空的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.ArgumentCaptor; // 导入Mockito参数捕获器，用于捕获方法调用参数
import org.mockito.Captor; // 导入Captor注解，用于创建参数捕获器
import org.mockito.Mock; // 导入Mock注解，用于创建mock对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化工具

public class MutateStatementHandlerTest { // 测试类：测试MutateStatementHandler处理变更语句的各种场景
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用常量：任意命名空间名称
  private static final String ANY_TABLE_NAME = "table"; // 测试用常量：任意表名
  private static final String ANY_NAME_1 = "name1"; // 测试用常量：任意列名1（通常用作分区键）
  private static final String ANY_NAME_2 = "name2"; // 测试用常量：任意列名2（通常用作聚类键）
  private static final String ANY_NAME_3 = "name3"; // 测试用常量：任意列名3（普通列）
  private static final String ANY_NAME_4 = "name4"; // 测试用常量：任意列名4（普通列）
  private static final String ANY_TEXT_1 = "text1"; // 测试用常量：任意文本值1
  private static final String ANY_TEXT_2 = "text2"; // 测试用常量：任意文本值2
  private static final int ANY_INT_1 = 1; // 测试用常量：任意整数值1
  private static final int ANY_INT_2 = 2; // 测试用常量：任意整数值2
  private static final String VERSION = "version1"; // 测试用常量：版本号，用于乐观并发控制

  private MutateStatementHandler handler; // 被测试的变更语句处理器实例
  @Mock private ObjectStorageWrapper wrapper; // Mock对象：对象存储包装器，用于模拟底层存储操作
  @Mock private TableMetadataManager metadataManager; // Mock对象：表元数据管理器，用于获取表结构信息
  @Mock private TableMetadata metadata; // Mock对象：表元数据，用于模拟表的列定义

  @Captor private ArgumentCaptor<String> objectKeyCaptor; // 参数捕获器：用于捕获对象键参数
  @Captor private ArgumentCaptor<String> payloadCaptor; // 参数捕获器：用于捕获负载（数据）参数
  @Captor private ArgumentCaptor<String> versionCaptor; // 参数捕获器：用于捕获版本号参数

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化mock对象和被测对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock和@Captor注解的字段

    handler = new MutateStatementHandler(wrapper, metadataManager); // 创建被测试的处理器实例，注入mock依赖

    when(metadataManager.getTableMetadata(any(Operation.class))).thenReturn(metadata); // 配置mock：当获取表元数据时返回mock的metadata对象
    when(metadata.getPartitionKeyNames()) // 配置mock：当获取分区键列名时
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_1))); // 返回包含ANY_NAME_1的集合（作为分区键）
    when(metadata.getClusteringKeyNames()) // 配置mock：当获取聚类键列名时
        .thenReturn(new LinkedHashSet<>(Collections.singletonList(ANY_NAME_2))); // 返回包含ANY_NAME_2的集合（作为聚类键）
    when(metadata.getColumnDataType(ANY_NAME_3)).thenReturn(DataType.INT); // 配置mock：当获取ANY_NAME_3列的数据类型时返回INT类型
    when(metadata.getColumnDataType(ANY_NAME_4)).thenReturn(DataType.INT); // 配置mock：当获取ANY_NAME_4列的数据类型时返回INT类型
  }

  private Put preparePut() { // 辅助方法：准备一个包含完整键的Put操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，列名为ANY_NAME_1，值为ANY_TEXT_1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，列名为ANY_NAME_2，值为ANY_TEXT_2
    return Put.newBuilder() // 使用构建器模式创建Put对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列ANY_NAME_3，值为ANY_INT_1
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列ANY_NAME_4，值为ANY_INT_2
        .build(); // 构建Put对象
  }

  private Put preparePutWithoutClusteringKey() { // 辅助方法：准备一个不包含聚类键的Put操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，列名为ANY_NAME_1，值为ANY_TEXT_1
    return Put.newBuilder() // 使用构建器模式创建Put对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键（不设置聚类键）
        .intValue(ANY_NAME_3, ANY_INT_1) // 添加整数值列ANY_NAME_3，值为ANY_INT_1
        .intValue(ANY_NAME_4, ANY_INT_2) // 添加整数值列ANY_NAME_4，值为ANY_INT_2
        .build(); // 构建Put对象
  }

  private Delete prepareDelete() { // 辅助方法：准备一个包含完整键的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，列名为ANY_NAME_1，值为ANY_TEXT_1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，列名为ANY_NAME_2，值为ANY_TEXT_2
    return Delete.newBuilder() // 使用构建器模式创建Delete对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象
  }

  private Delete prepareDeleteWithoutClusteringKey() { // 辅助方法：准备一个不包含聚类键的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，列名为ANY_NAME_1，值为ANY_TEXT_1
    return Delete.newBuilder() // 使用构建器模式创建Delete对象
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键（不设置聚类键）
        .build(); // 构建Delete对象
  }

  private ObjectStorageRecord prepareExistingRecord() { // 辅助方法：准备一个已存在的记录对象
    Map<String, Object> values = new HashMap<>(); // 创建值映射，存储列名到值的映射
    values.put(ANY_NAME_3, ANY_INT_1); // 添加ANY_NAME_3列，值为ANY_INT_1
    values.put(ANY_NAME_4, ANY_INT_2); // 添加ANY_NAME_4列，值为ANY_INT_2
    return ObjectStorageRecord.newBuilder().id("concat_key").values(values).build(); // 构建记录对象，设置ID和值
  }

  private void setupNonExistentPartition() throws ObjectStorageWrapperException { // 辅助方法：设置不存在的分区场景
    when(wrapper.get(anyString())).thenReturn(Optional.empty()); // 配置mock：当获取任意键时返回空Optional，表示分区不存在
  }

  private void setupPartitionWithRecord(String recordId) throws ObjectStorageWrapperException { // 辅助方法：设置包含指定记录的分区
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    records.put(recordId, prepareExistingRecord()); // 添加指定ID的记录
    ObjectStoragePartition partition = new ObjectStoragePartition(records); // 创建分区对象，包含记录映射
    String serializedPartition = Serializer.serialize(partition); // 序列化分区对象为字符串
    ObjectStorageWrapperResponse response = // 创建包装器响应对象
        new ObjectStorageWrapperResponse(serializedPartition, VERSION); // 包含序列化数据和版本号
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 配置mock：当获取任意键时返回包含该响应的Optional
  }

  private void setupPartitionWithRecords(String recordId, String... additionalRecordIds) // 辅助方法：设置包含多个记录的分区
      throws ObjectStorageWrapperException { // 可能抛出对象存储包装器异常
    Map<String, ObjectStorageRecord> records = new HashMap<>(); // 创建记录映射
    records.put(recordId, prepareExistingRecord()); // 添加主记录
    for (String additionalRecordId : additionalRecordIds) { // 遍历附加记录ID
      records.put(additionalRecordId, prepareExistingRecord()); // 添加每个附加记录
    }
    ObjectStoragePartition partition = new ObjectStoragePartition(records); // 创建分区对象
    String serializedPartition = Serializer.serialize(partition); // 序列化分区为字符串
    ObjectStorageWrapperResponse response = // 创建响应对象
        new ObjectStorageWrapperResponse(serializedPartition, VERSION); // 包含序列化数据和版本号
    when(wrapper.get(anyString())).thenReturn(Optional.of(response)); // 配置mock返回响应
  }

  @Test // 测试方法标记
  public void handle_PutWithoutConditionsGiven_WhenPartitionDoesNotExist_ShouldCallWrapperInsert() // 测试：处理无条件的Put操作，当分区不存在时应调用wrapper的insert方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段：设置测试数据和mock行为
    Put put = preparePut(); // 准备Put操作对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建对象存储变更对象
    String expectedObjectKey = // 计算预期的对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法获取对象键
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act // 执行阶段：调用被测方法
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段：验证结果
    assert_Put_WhenPartitionDoesNotExist_ShouldCallWrapperInsert( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void handle_PutWithoutConditionsGiven_WhenPartitionExists_ShouldCallWrapperUpdate() // 测试：处理无条件的Put操作，当分区存在时应调用wrapper的update方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = preparePut(); // 准备Put操作对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含该记录的分区

    // Act // 执行阶段
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段
    assert_Put_WhenPartitionExists_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理无聚类键的Put操作，当分区不存在时应调用wrapper的insert方法
      handle_PutWithoutClusteringKeyGiven_WhenPartitionDoesNotExist_ShouldCallWrapperInsert()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = preparePutWithoutClusteringKey(); // 准备无聚类键的Put操作
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act // 执行阶段
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段
    assert_Put_WhenPartitionDoesNotExist_ShouldCallWrapperInsert( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void handle_PutWithoutClusteringKeyGiven_WhenPartitionExists_ShouldCallWrapperUpdate() // 测试：处理无聚类键的Put操作，当分区存在时应调用wrapper的update方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = preparePutWithoutClusteringKey(); // 准备无聚类键的Put操作
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含该记录的分区

    // Act // 执行阶段
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段
    verify(wrapper).get(objectKeyCaptor.capture()); // 验证wrapper.get方法被调用，并捕获对象键参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键

    assert_Put_WhenPartitionExists_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void handle_PutWithoutConditionsWrapperExceptionThrown_ShouldThrowExecutionException() // 测试：处理Put操作时wrapper抛出异常应转换为ExecutionException
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = preparePut(); // 准备Put操作对象
    ObjectStorageWrapperException exception = // 创建对象存储包装器异常
        new ObjectStorageWrapperException("Test error", new RuntimeException()); // 包含测试错误信息和运行时异常
    when(wrapper.get(anyString())).thenThrow(exception); // 配置mock：当调用wrapper.get时抛出异常

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 断言调用handler.handle(put)会抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常是ExecutionException类型
        .hasCause(exception); // 验证异常原因是原始的ObjectStorageWrapperException
  }

  @Test // 测试方法标记
  public void handle_PutIfNotExistsGiven_WhenPartitionDoesNotExist_ShouldCallWrapperInsert() // 测试：处理PutIfNotExists操作，当分区不存在时应调用wrapper的insert方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建PutIfNotExists操作，仅当记录不存在时插入
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act // 执行阶段
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段
    assert_Put_WhenPartitionDoesNotExist_ShouldCallWrapperInsert( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理PutIfNotExists操作，当分区存在但记录不存在时应调用wrapper的update方法
      handle_PutIfNotExistsGiven_WhenPartitionExistsButRecordDoesNotExist_ShouldCallWrapperUpdate()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建PutIfNotExists操作
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord("another_record_key"); // 设置包含其他记录（非目标记录）的分区

    // Act // 执行阶段
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段
    assert_Put_WhenPartitionExists_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理PutIfNotExists操作，当分区和记录都存在时应抛出NoMutationException
      handle_PutIfNotExistsGiven_WhenPartitionAndRecordExist_ShouldThrowNoMutationException()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfNotExists()).build(); // 创建PutIfNotExists操作
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 断言调用handler.handle(put)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为记录已存在）
  }

  @Test // 测试方法标记
  public void handle_PutIfExistsGiven_WhenPartitionDoesNotExist_ShouldThrowNoMutationException() // 测试：处理PutIfExists操作，当分区不存在时应抛出NoMutationException
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建PutIfExists操作，仅当记录存在时更新
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 断言调用handler.handle(put)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为记录不存在）
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理PutIfExists操作，当分区存在但记录不存在时应抛出NoMutationException
      handle_PutIfExistsGiven_WhenPartitionExistsButRecordDoesNotExist_ShouldThrowNoMutationException()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建PutIfExists操作
    setupPartitionWithRecord("another_record_key"); // 设置包含其他记录（非目标记录）的分区

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 断言调用handler.handle(put)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为目标记录不存在）
  }

  @Test // 测试方法标记
  public void handle_PutIfExistsGiven_WhenPartitionAndRecordExist_ShouldCallWrapperUpdate() // 测试：处理PutIfExists操作，当分区和记录都存在时应调用wrapper的update方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = Put.newBuilder(preparePut()).condition(ConditionBuilder.putIfExists()).build(); // 创建PutIfExists操作
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区

    // Act // 执行阶段
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段
    assert_Put_WhenPartitionExists_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理PutIf操作，当条件匹配且分区不存在时应抛出NoMutationException
      handle_PutIfGiven_WhenConditionMatchesAndPartitionDoesNotExist_ShouldThrowNoMutationException()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = // 创建PutIf操作，带有条件判断
        Put.newBuilder(preparePut()) // 基于准备的Put对象
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 条件：ANY_NAME_3列等于ANY_INT_1
                    .build()) // 构建条件
            .build(); // 构建Put对象
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 断言调用handler.handle(put)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为记录不存在）
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理PutIf操作，当条件匹配且分区存在但记录不存在时应抛出NoMutationException
      handle_PutIfGiven_WhenConditionMatchesAndPartitionExistsButRecordDoesNotExist_ShouldThrowNoMutationException()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = // 创建PutIf操作
        Put.newBuilder(preparePut()) // 基于准备的Put对象
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 条件：ANY_NAME_3列等于ANY_INT_1
                    .build()) // 构建条件
            .build(); // 构建Put对象
    setupPartitionWithRecord("another_record_key"); // 设置包含其他记录（非目标记录）的分区

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 断言调用handler.handle(put)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为目标记录不存在）
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理PutIf操作，当条件匹配且分区和记录都存在时应调用wrapper的update方法
      handle_PutIfGiven_WhenConditionMatchesAndPartitionAndRecordExist_ShouldCallWrapperUpdate()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = // 创建PutIf操作
        Put.newBuilder(preparePut()) // 基于准备的Put对象
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 条件：ANY_NAME_3列等于ANY_INT_1
                    .build()) // 构建条件
            .build(); // 构建Put对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区

    // Act // 执行阶段
    handler.handle(put); // 处理Put操作

    // Assert // 断言阶段
    assert_Put_WhenPartitionExists_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId()); // 验证对象键和记录ID
  }

  @Test // 测试方法标记
  public void handle_PutIfGiven_WhenConditionDoesNotMatch_ShouldThrowNoMutationException() // 测试：处理PutIf操作，当条件不匹配时应抛出NoMutationException
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put = // 创建PutIf操作，设置不匹配的条件
        Put.newBuilder(preparePut()) // 基于准备的Put对象
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(999)) // 条件：ANY_NAME_3列等于999（不匹配）
                    .build()) // 构建条件
            .build(); // 构建Put对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(put, metadata); // 创建变更对象
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(put)) // 断言调用handler.handle(put)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为条件不匹配）
  }

  private void assert_Put_WhenPartitionDoesNotExist_ShouldCallWrapperInsert( // 断言辅助方法：验证当分区不存在时应调用wrapper的insert方法
      String expectedObjectKey, String expectedConcatenatedKey) // 参数：预期对象键和预期连接键
      throws ObjectStorageWrapperException { // 可能抛出对象存储包装器异常
    verify(wrapper).get(objectKeyCaptor.capture()); // 验证wrapper.get方法被调用，并捕获对象键参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键

    verify(wrapper).insert(objectKeyCaptor.capture(), payloadCaptor.capture()); // 验证wrapper.insert方法被调用，并捕获对象键和负载参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键

    ObjectStoragePartition insertedPartition = // 反序列化插入的分区数据
        Serializer.deserialize( // 使用反序列化工具
            payloadCaptor.getValue(), new TypeReference<ObjectStoragePartition>() {}); // 将负载字符串反序列化为ObjectStoragePartition对象
    Optional<ObjectStorageRecord> record = insertedPartition.getRecord(expectedConcatenatedKey); // 从分区中获取预期连接键对应的记录
    assertThat(record).isPresent(); // 断言记录存在
    assertThat(record.get().getValues()) // 断言记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
  }

  private void assert_Put_WhenPartitionExists_ShouldCallWrapperUpdate( // 断言辅助方法：验证当分区存在时应调用wrapper的update方法
      String expectedObjectKey, String expectedConcatenatedKey) // 参数：预期对象键和预期连接键
      throws ObjectStorageWrapperException { // 可能抛出对象存储包装器异常
    verify(wrapper) // 验证wrapper对象
        .update(objectKeyCaptor.capture(), payloadCaptor.capture(), versionCaptor.capture()); // update方法被调用，并捕获对象键、负载和版本号参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键

    ObjectStoragePartition updatedPartition = // 反序列化更新的分区数据
        Serializer.deserialize( // 使用反序列化工具
            payloadCaptor.getValue(), new TypeReference<ObjectStoragePartition>() {}); // 将负载字符串反序列化为ObjectStoragePartition对象
    Optional<ObjectStorageRecord> record = updatedPartition.getRecord(expectedConcatenatedKey); // 从分区中获取预期连接键对应的记录
    assertThat(record).isPresent(); // 断言记录存在
    assertThat(record.get().getValues()) // 断言记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    assertThat(versionCaptor.getValue()).isEqualTo(VERSION); // 断言捕获的版本号等于预期版本号
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理无条件的Delete操作，当新分区不为空时应调用wrapper的update方法
      handle_DeleteWithoutConditionsGiven_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = prepareDelete(); // 准备Delete操作对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    String expectedExistingRecordKey = "existing_record_key"; // 设置预期存在的其他记录的键
    setupPartitionWithRecords(mutation.getRecordId(), expectedExistingRecordKey); // 设置包含目标记录和其他记录的分区

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getConcatenatedPartitionKey(), expectedExistingRecordKey); // 验证对象键、连接键和存在的记录键
  }

  @Test // 测试方法标记
  public void handle_DeleteWithoutConditionsGiven_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete() // 测试：处理无条件的Delete操作，当新分区为空时应调用wrapper的delete方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = prepareDelete(); // 准备Delete操作对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String concatenatedPartitionKey = mutation.getConcatenatedPartitionKey(); // 获取连接的分区键
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, concatenatedPartitionKey); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区（删除后分区将为空）

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete(expectedObjectKey); // 调用断言辅助方法验证
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理无聚类键的Delete操作，当新分区不为空时应调用wrapper的update方法
      handle_DeleteWithoutClusteringKeyGiven_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = prepareDeleteWithoutClusteringKey(); // 准备无聚类键的Delete操作
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String concatenatedPartitionKey = mutation.getConcatenatedPartitionKey(); // 获取连接的分区键
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, concatenatedPartitionKey); // 基于命名空间、表名和连接的分区键
    String expectedExistingRecordKey = "existing_record_key"; // 设置预期存在的其他记录的键
    setupPartitionWithRecords(mutation.getRecordId(), expectedExistingRecordKey); // 设置包含目标记录和其他记录的分区

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId(), expectedExistingRecordKey); // 验证对象键、记录ID和存在的记录键
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理无聚类键的Delete操作，当新分区为空时应调用wrapper的delete方法
      handle_DeleteWithoutClusteringKeyGiven_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = prepareDeleteWithoutClusteringKey(); // 准备无聚类键的Delete操作
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String concatenatedPartitionKey = mutation.getConcatenatedPartitionKey(); // 获取连接的分区键
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, concatenatedPartitionKey); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区（删除后分区将为空）

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete(expectedObjectKey); // 调用断言辅助方法验证
  }

  @Test // 测试方法标记
  public void handle_DeleteWithoutConditionsWrapperExceptionThrown_ShouldThrowExecutionException() // 测试：处理Delete操作时wrapper抛出异常应转换为ExecutionException
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = prepareDelete(); // 准备Delete操作对象
    ObjectStorageWrapperException exception = // 创建对象存储包装器异常
        new ObjectStorageWrapperException("Test error", new RuntimeException()); // 包含测试错误信息和运行时异常
    when(wrapper.get(anyString())).thenThrow(exception); // 配置mock：当调用wrapper.get时抛出异常

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(delete)) // 断言调用handler.handle(delete)会抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常是ExecutionException类型
        .hasCause(exception); // 验证异常原因是原始的ObjectStorageWrapperException
  }

  @Test // 测试方法标记
  public void handle_DeleteIfExistsGiven_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate() // 测试：处理DeleteIfExists操作，当新分区不为空时应调用wrapper的update方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIfExists操作
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 仅当记录存在时删除
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String concatenatedPartitionKey = mutation.getConcatenatedPartitionKey(); // 获取连接的分区键
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, concatenatedPartitionKey); // 基于命名空间、表名和连接的分区键
    String expectedExistingRecordKey = "existing_record_key"; // 设置预期存在的其他记录的键
    setupPartitionWithRecords(mutation.getRecordId(), expectedExistingRecordKey); // 设置包含目标记录和其他记录的分区

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId(), expectedExistingRecordKey); // 验证对象键、记录ID和存在的记录键
  }

  @Test // 测试方法标记
  public void handle_DeleteIfExistsGiven_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete() // 测试：处理DeleteIfExists操作，当新分区为空时应调用wrapper的delete方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIfExists操作
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 仅当记录存在时删除
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String concatenatedPartitionKey = mutation.getConcatenatedPartitionKey(); // 获取连接的分区键
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, concatenatedPartitionKey); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区（删除后分区将为空）

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete(expectedObjectKey); // 调用断言辅助方法验证
  }

  @Test // 测试方法标记
  public void handle_DeleteIfExistsGiven_WhenPartitionDoesNotExist_ShouldThrowNoMutationException() // 测试：处理DeleteIfExists操作，当分区不存在时应抛出NoMutationException
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIfExists操作
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 仅当记录存在时删除
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(delete)) // 断言调用handler.handle(delete)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为记录不存在）
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理DeleteIfExists操作，当分区存在但记录不存在时应抛出NoMutationException
      handle_DeleteIfExistsGiven_WhenPartitionExistsButRecordDoesNotExist_ShouldThrowNoMutationException()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIfExists操作
        Delete.newBuilder(prepareDelete()).condition(ConditionBuilder.deleteIfExists()).build(); // 仅当记录存在时删除
    setupPartitionWithRecord("another_record_key"); // 设置包含其他记录（非目标记录）的分区

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(delete)) // 断言调用handler.handle(delete)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为目标记录不存在）
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理DeleteIf操作，当条件匹配且分区和记录都存在且新分区不为空时应调用wrapper的update方法
      handle_DeleteIfGiven_WhenConditionMatchesAndPartitionAndRecordExistAndNewPartitionIsNotEmpty_ShouldCallWrapperUpdate()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIf操作
        Delete.newBuilder(prepareDelete()) // 基于准备的Delete对象
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 条件：ANY_NAME_3列等于ANY_INT_1
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String concatenatedPartitionKey = mutation.getConcatenatedPartitionKey(); // 获取连接的分区键
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, concatenatedPartitionKey); // 基于命名空间、表名和连接的分区键
    String expectedExistingRecordKey = "existing_record_key"; // 设置预期存在的其他记录的键
    setupPartitionWithRecords(mutation.getRecordId(), expectedExistingRecordKey); // 设置包含目标记录和其他记录的分区

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate( // 调用断言辅助方法
        expectedObjectKey, mutation.getRecordId(), expectedExistingRecordKey); // 验证对象键、记录ID和存在的记录键
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理DeleteIf操作，当条件匹配且分区和记录都存在且分区为空时应调用wrapper的delete方法
      handle_DeleteIfGiven_WhenConditionMatchesAndPartitionAndRecordExistAndPartitionIsEmpty_ShouldCallWrapperDelete()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIf操作
        Delete.newBuilder(prepareDelete()) // 基于准备的Delete对象
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 条件：ANY_NAME_3列等于ANY_INT_1
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    String concatenatedPartitionKey = mutation.getConcatenatedPartitionKey(); // 获取连接的分区键
    String expectedObjectKey = // 计算预期对象键
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, concatenatedPartitionKey); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区（删除后分区将为空）

    // Act // 执行阶段
    handler.handle(delete); // 处理Delete操作

    // Assert // 断言阶段
    assert_Delete_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete(expectedObjectKey); // 调用断言辅助方法验证
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理DeleteIf操作，当条件匹配且分区存在但记录不存在时应抛出NoMutationException
      handle_DeleteIfGiven_WhenConditionMatchesAndPartitionExistsButRecordDoesNotExist_ShouldThrowNoMutationException()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIf操作
        Delete.newBuilder(prepareDelete()) // 基于准备的Delete对象
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 条件：ANY_NAME_3列等于ANY_INT_1
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    setupPartitionWithRecord("another_record_key"); // 设置包含其他记录（非目标记录）的分区

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(delete)) // 断言调用handler.handle(delete)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为目标记录不存在）
  }

  @Test // 测试方法标记
  public void // 测试方法名：处理DeleteIf操作，当条件匹配且分区不存在时应抛出NoMutationException
      handle_DeleteIfGiven_WhenConditionMatchesAndPartitionDoesNotExist_ShouldThrowNoMutationException()
          throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIf操作
        Delete.newBuilder(prepareDelete()) // 基于准备的Delete对象
            .condition( // 设置条件
                ConditionBuilder.deleteIf( // 使用deleteIf构建器
                        ConditionBuilder.column(ANY_NAME_3).isEqualToInt(ANY_INT_1)) // 条件：ANY_NAME_3列等于ANY_INT_1
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(delete)) // 断言调用handler.handle(delete)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为记录不存在）
  }

  @Test // 测试方法标记
  public void handle_DeleteIfGiven_WhenConditionDoesNotMatch_ShouldThrowNoMutationException() // 测试：处理DeleteIf操作，当条件不匹配时应抛出NoMutationException
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Delete delete = // 创建DeleteIf操作，设置不匹配的条件
        Delete.newBuilder(prepareDelete()) // 基于准备的Delete对象
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column(ANY_NAME_3).isEqualToInt(999)) // 条件：ANY_NAME_3列等于999（不匹配）
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    ObjectStorageMutation mutation = new ObjectStorageMutation(delete, metadata); // 创建变更对象
    setupPartitionWithRecord(mutation.getRecordId()); // 设置包含目标记录的分区

    // Act & Assert // 执行并断言阶段
    assertThatThrownBy(() -> handler.handle(delete)) // 断言调用handler.handle(delete)会抛出异常
        .isInstanceOf(NoMutationException.class); // 验证抛出的异常是NoMutationException类型（因为条件不匹配）
  }

  private void assert_Delete_WhenNewPartitionIsNotEmpty_ShouldCallWrapperUpdate( // 断言辅助方法：验证当新分区不为空时应调用wrapper的update方法
      String expectedObjectKey, String expectedConcatenatedKey, String expectedExistingRecordKey) // 参数：预期对象键、预期连接键和预期存在的记录键
      throws ObjectStorageWrapperException { // 可能抛出对象存储包装器异常
    verify(wrapper) // 验证wrapper对象
        .update(objectKeyCaptor.capture(), payloadCaptor.capture(), versionCaptor.capture()); // update方法被调用，并捕获对象键、负载和版本号参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键

    ObjectStoragePartition updatedPartition = // 反序列化更新的分区数据
        Serializer.deserialize( // 使用反序列化工具
            payloadCaptor.getValue(), new TypeReference<ObjectStoragePartition>() {}); // 将负载字符串反序列化为ObjectStoragePartition对象
    assertThat(updatedPartition.getRecord(expectedConcatenatedKey)).isEmpty(); // 断言预期连接键对应的记录已被删除（不存在）
    assertThat(updatedPartition.getRecord(expectedExistingRecordKey)).isPresent(); // 断言预期存在的其他记录仍然存在
  }

  private void assert_Delete_WhenNewPartitionIsEmpty_ShouldCallWrapperDelete( // 断言辅助方法：验证当新分区为空时应调用wrapper的delete方法
      String expectedObjectKey) throws ObjectStorageWrapperException { // 参数：预期对象键，可能抛出对象存储包装器异常
    verify(wrapper).delete(objectKeyCaptor.capture(), versionCaptor.capture()); // 验证wrapper.delete方法被调用，并捕获对象键和版本号参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键
    assertThat(versionCaptor.getValue()).isEqualTo(VERSION); // 断言捕获的版本号等于预期版本号
  }

  @Test // 测试方法标记
  public void handle_MultipleMutationsGiven_WhenPartitionDoesNotExist_ShouldCallWrapperInsert() // 测试：处理多个变更操作，当分区不存在时应调用wrapper的insert方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put1 = preparePut(); // 准备第一个Put操作
    Put put2 = Put.newBuilder(preparePut()).clusteringKey(Key.ofText(ANY_NAME_2, "put2")).build(); // 准备第二个Put操作，聚类键值为"put2"
    Put put3 = Put.newBuilder(preparePut()).clusteringKey(Key.ofText(ANY_NAME_2, "put3")).build(); // 准备第三个Put操作，聚类键值为"put3"
    Put put4 = Put.newBuilder(preparePut()).clusteringKey(Key.ofText(ANY_NAME_2, "put4")).build(); // 准备第四个Put操作，聚类键值为"put4"
    ObjectStorageMutation mutation1 = new ObjectStorageMutation(put1, metadata); // 创建第一个变更对象
    ObjectStorageMutation mutation2 = new ObjectStorageMutation(put2, metadata); // 创建第二个变更对象
    ObjectStorageMutation mutation3 = new ObjectStorageMutation(put3, metadata); // 创建第三个变更对象
    ObjectStorageMutation mutation4 = new ObjectStorageMutation(put4, metadata); // 创建第四个变更对象
    String expectedObjectKey = // 计算预期对象键（所有操作属于同一分区）
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation1.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupNonExistentPartition(); // 设置分区不存在的场景

    // Act // 执行阶段
    handler.handle(Arrays.asList(put1, put2, put3, put4)); // 处理包含多个Put操作的列表

    // Assert // 断言阶段
    verify(wrapper).get(objectKeyCaptor.capture()); // 验证wrapper.get方法被调用，并捕获对象键参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键

    verify(wrapper).insert(objectKeyCaptor.capture(), payloadCaptor.capture()); // 验证wrapper.insert方法被调用，并捕获对象键和负载参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键

    ObjectStoragePartition insertedPartition = // 反序列化插入的分区数据
        Serializer.deserialize( // 使用反序列化工具
            payloadCaptor.getValue(), new TypeReference<ObjectStoragePartition>() {}); // 将负载字符串反序列化为ObjectStoragePartition对象
    Optional<ObjectStorageRecord> record1 = insertedPartition.getRecord(mutation1.getRecordId()); // 从分区中获取第一个记录
    assertThat(record1).isPresent(); // 断言第一个记录存在
    assertThat(record1.get().getValues()) // 断言第一个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    Optional<ObjectStorageRecord> record2 = insertedPartition.getRecord(mutation2.getRecordId()); // 从分区中获取第二个记录
    assertThat(record2).isPresent(); // 断言第二个记录存在
    assertThat(record2.get().getValues()) // 断言第二个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    Optional<ObjectStorageRecord> record3 = insertedPartition.getRecord(mutation3.getRecordId()); // 从分区中获取第三个记录
    assertThat(record3).isPresent(); // 断言第三个记录存在
    assertThat(record3.get().getValues()) // 断言第三个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    Optional<ObjectStorageRecord> record4 = insertedPartition.getRecord(mutation4.getRecordId()); // 从分区中获取第四个记录
    assertThat(record4).isPresent(); // 断言第四个记录存在
    assertThat(record4.get().getValues()) // 断言第四个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
  }

  @Test // 测试方法标记
  public void handle_MultipleMutationsGiven_WhenPartitionExists_ShouldCallWrapperUpdate() // 测试：处理多个变更操作，当分区存在时应调用wrapper的update方法
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Put put1 = preparePut(); // 准备第一个Put操作
    Put put2 = Put.newBuilder(preparePut()).clusteringKey(Key.ofText(ANY_NAME_2, "put2")).build(); // 准备第二个Put操作，聚类键值为"put2"
    Put put3 = Put.newBuilder(preparePut()).clusteringKey(Key.ofText(ANY_NAME_2, "put3")).build(); // 准备第三个Put操作，聚类键值为"put3"
    Put put4 = Put.newBuilder(preparePut()).clusteringKey(Key.ofText(ANY_NAME_2, "put4")).build(); // 准备第四个Put操作，聚类键值为"put4"
    ObjectStorageMutation mutation1 = new ObjectStorageMutation(put1, metadata); // 创建第一个变更对象
    ObjectStorageMutation mutation2 = new ObjectStorageMutation(put2, metadata); // 创建第二个变更对象
    ObjectStorageMutation mutation3 = new ObjectStorageMutation(put3, metadata); // 创建第三个变更对象
    ObjectStorageMutation mutation4 = new ObjectStorageMutation(put4, metadata); // 创建第四个变更对象
    String expectedObjectKey = // 计算预期对象键（所有操作属于同一分区）
        ObjectStorageUtils.getObjectKey( // 使用工具方法
            ANY_NAMESPACE_NAME, ANY_TABLE_NAME, mutation1.getConcatenatedPartitionKey()); // 基于命名空间、表名和连接的分区键
    setupPartitionWithRecords( // 设置包含所有记录的分区
        mutation1.getRecordId(), // 第一个记录ID
        mutation2.getRecordId(), // 第二个记录ID
        mutation3.getRecordId(), // 第三个记录ID
        mutation4.getRecordId()); // 第四个记录ID

    // Act // 执行阶段
    handler.handle(Arrays.asList(put1, put2, put3, put4)); // 处理包含多个Put操作的列表

    // Assert // 断言阶段
    verify(wrapper) // 验证wrapper对象
        .update(objectKeyCaptor.capture(), payloadCaptor.capture(), versionCaptor.capture()); // update方法被调用，并捕获对象键、负载和版本号参数
    assertThat(objectKeyCaptor.getValue()).isEqualTo(expectedObjectKey); // 断言捕获的对象键等于预期对象键
    ObjectStoragePartition updatedPartition = // 反序列化更新的分区数据
        Serializer.deserialize( // 使用反序列化工具
            payloadCaptor.getValue(), new TypeReference<ObjectStoragePartition>() {}); // 将负载字符串反序列化为ObjectStoragePartition对象
    Optional<ObjectStorageRecord> record1 = updatedPartition.getRecord(mutation1.getRecordId()); // 从分区中获取第一个记录
    assertThat(record1).isPresent(); // 断言第一个记录存在
    assertThat(record1.get().getValues()) // 断言第一个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    Optional<ObjectStorageRecord> record2 = updatedPartition.getRecord(mutation2.getRecordId()); // 从分区中获取第二个记录
    assertThat(record2).isPresent(); // 断言第二个记录存在
    assertThat(record2.get().getValues()) // 断言第二个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    Optional<ObjectStorageRecord> record3 = updatedPartition.getRecord(mutation3.getRecordId()); // 从分区中获取第三个记录
    assertThat(record3).isPresent(); // 断言第三个记录存在
    assertThat(record3.get().getValues()) // 断言第三个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    Optional<ObjectStorageRecord> record4 = updatedPartition.getRecord(mutation4.getRecordId()); // 从分区中获取第四个记录
    assertThat(record4).isPresent(); // 断言第四个记录存在
    assertThat(record4.get().getValues()) // 断言第四个记录的值
        .containsEntry(ANY_NAME_3, ANY_INT_1) // 包含ANY_NAME_3列，值为ANY_INT_1
        .containsEntry(ANY_NAME_4, ANY_INT_2); // 包含ANY_NAME_4列，值为ANY_INT_2
    assertThat(versionCaptor.getValue()).isEqualTo(VERSION); // 断言捕获的版本号等于预期版本号
  }
}