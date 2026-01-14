package com.scalar.db.transaction.consensuscommit; // 声明包名，属于共识提交事务模块

import static com.scalar.db.transaction.consensuscommit.Attribute.ID; // 静态导入事务ID属性常量
import static org.assertj.core.api.Assertions.assertThat; // 静态导入断言工具类
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入异常断言工具类
import static org.mockito.ArgumentMatchers.any; // 静态导入Mockito的any匹配器
import static org.mockito.Mockito.when; // 静态导入Mockito的when方法用于模拟行为

import com.google.common.collect.ImmutableMap; // 导入Google的不可变Map工具类
import com.scalar.db.api.ConditionBuilder; // 导入条件构建器接口
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作类
import com.scalar.db.api.Operation; // 导入操作基类
import com.scalar.db.api.Put; // 导入插入/更新操作类
import com.scalar.db.api.Scan; // 导入扫描操作类
import com.scalar.db.api.TableMetadata; // 导入表元数据类
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.common.ResultImpl; // 导入结果实现类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.io.BigIntColumn; // 导入大整数列类型
import com.scalar.db.io.Column; // 导入列基类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.IntColumn; // 导入整数列类型
import com.scalar.db.io.Key; // 导入键类
import com.scalar.db.io.TextColumn; // 导入文本列类型
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解
import org.mockito.Mock; // 导入Mockito的Mock注解
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化工具类

public class PrepareMutationComposerTest { // 测试类：用于测试PrepareMutationComposer的准备阶段变更组合逻辑，验证事务准备阶段如何将用户操作转换为带有事务元数据的Put操作
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 定义测试用的表名常量
  private static final String ANY_ID_1 = "id1"; // 定义测试用的事务ID常量1
  private static final String ANY_ID_2 = "id2"; // 定义测试用的事务ID常量2
  private static final String ANY_ID_3 = "id3"; // 定义测试用的事务ID常量3
  private static final long ANY_TIME_1 = 100; // 定义测试用的时间戳常量1
  private static final long ANY_TIME_2 = 200; // 定义测试用的时间戳常量2
  private static final long ANY_TIME_3 = 300; // 定义测试用的时间戳常量3
  private static final long ANY_TIME_4 = 400; // 定义测试用的时间戳常量4
  private static final long ANY_TIME_5 = 500; // 定义测试用的时间戳常量5
  private static final String ANY_NAME_1 = "name1"; // 定义测试用的列名常量1
  private static final String ANY_NAME_2 = "name2"; // 定义测试用的列名常量2
  private static final String ANY_NAME_3 = "name3"; // 定义测试用的列名常量3
  private static final String ANY_NAME_WITH_BEFORE_PREFIX = "before_x"; // 定义测试用的带before前缀的列名常量
  private static final String ANY_TEXT_1 = "text1"; // 定义测试用的文本值常量1
  private static final String ANY_TEXT_2 = "text2"; // 定义测试用的文本值常量2
  private static final int ANY_INT_1 = 100; // 定义测试用的整数值常量1
  private static final int ANY_INT_2 = 200; // 定义测试用的整数值常量2
  private static final int ANY_INT_3 = 300; // 定义测试用的整数值常量3

  private static final TableMetadata TABLE_METADATA = // 构建测试用的表元数据，包含事务所需的列定义
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用工具类构建事务表元数据
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加文本类型的列1
              .addColumn(ANY_NAME_2, DataType.TEXT) // 添加文本类型的列2
              .addColumn(ANY_NAME_3, DataType.INT) // 添加整数类型的列3
              .addColumn(ANY_NAME_WITH_BEFORE_PREFIX, DataType.INT) // 添加整数类型的列4
              .addPartitionKey(ANY_NAME_1) // 设置列1为分区键
              .addClusteringKey(ANY_NAME_2) // 设置列2为聚类键
              .build()); // 构建表元数据对象

  @Mock private TransactionTableMetadataManager tableMetadataManager; // Mock对象：事务表元数据管理器，用于获取事务表元数据

  private PrepareMutationComposer composer; // 待测试的PrepareMutationComposer实例，用于组合准备阶段的变更操作

  @BeforeEach // 在每个测试方法执行前运行
  public void setUp() throws Exception { // 设置测试环境的方法
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解标注的字段

    // Arrange // 准备测试数据
    composer = new PrepareMutationComposer(ANY_ID_3, ANY_TIME_5, tableMetadataManager); // 创建PrepareMutationComposer实例，传入事务ID、准备时间戳和元数据管理器

    when(tableMetadataManager.getTransactionTableMetadata(any(Operation.class))) // 当调用getTransactionTableMetadata方法时
        .thenReturn(new TransactionTableMetadata(TABLE_METADATA)); // 返回构建的事务表元数据对象
  }

  private Put preparePut() { // 辅助方法：准备一个测试用的Put操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_3) // 设置整数列值
        .intValue(ANY_NAME_WITH_BEFORE_PREFIX, ANY_INT_3) // 设置带before前缀的列值
        .build(); // 构建Put对象
  }

  private Delete prepareDelete() { // 辅助方法：准备一个测试用的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键对象
    return Delete.newBuilder() // 创建Delete构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象
  }

  private Scan prepareScan() { // 辅助方法：准备一个测试用的Scan操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键对象
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 构建Scan对象
  }

  private TransactionResult prepareResult() { // 辅助方法：准备一个测试用的事务结果对象，包含完整的事务元数据
    ImmutableMap<String, Column<?>> columns = // 创建不可变的列映射
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器，键为列名，值为列对象
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加列1的文本值
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加列2的文本值
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加列3的整数值
            .put(ANY_NAME_WITH_BEFORE_PREFIX, IntColumn.of(ANY_NAME_WITH_BEFORE_PREFIX, ANY_INT_2)) // 添加带before前缀列的整数值
            .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID_2)) // 添加事务ID列
            .put(Attribute.PREPARED_AT, BigIntColumn.of(Attribute.PREPARED_AT, ANY_TIME_3)) // 添加准备时间戳列
            .put(Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, ANY_TIME_4)) // 添加提交时间戳列
            .put(Attribute.STATE, IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get())) // 添加事务状态列，设置为已提交
            .put(Attribute.VERSION, IntColumn.of(Attribute.VERSION, 2)) // 添加版本号列，版本为2
            .put( // 添加before前缀的列3值，记录修改前的值
                Attribute.BEFORE_PREFIX + ANY_NAME_3,
                IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1))
            .put( // 添加before前缀的列4值，记录修改前的值
                Attribute.BEFORE_PREFIX + ANY_NAME_WITH_BEFORE_PREFIX,
                IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_WITH_BEFORE_PREFIX, ANY_INT_1))
            .put(Attribute.BEFORE_ID, TextColumn.of(Attribute.BEFORE_ID, ANY_ID_1)) // 添加before事务ID列
            .put( // 添加before准备时间戳列
                Attribute.BEFORE_PREPARED_AT,
                BigIntColumn.of(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1))
            .put( // 添加before提交时间戳列
                Attribute.BEFORE_COMMITTED_AT,
                BigIntColumn.of(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2))
            .put( // 添加before事务状态列，设置为已提交
                Attribute.BEFORE_STATE,
                IntColumn.of(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()))
            .put(Attribute.BEFORE_VERSION, IntColumn.of(Attribute.BEFORE_VERSION, 1)) // 添加before版本号列，版本为1
            .build(); // 构建不可变Map
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 创建事务结果对象，包含列数据和表元数据
  }

  private TransactionResult prepareResultWithNullMetadata() { // 辅助方法：准备一个事务元数据为空的事务结果对象，用于测试新记录场景
    ImmutableMap<String, Column<?>> columns = // 创建不可变的列映射
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加列1的文本值
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加列2的文本值
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加列3的整数值
            .put(Attribute.ID, TextColumn.ofNull(Attribute.ID)) // 添加空的事务ID列
            .put(Attribute.PREPARED_AT, BigIntColumn.ofNull(Attribute.PREPARED_AT)) // 添加空的准备时间戳列
            .put(Attribute.COMMITTED_AT, BigIntColumn.ofNull(Attribute.COMMITTED_AT)) // 添加空的提交时间戳列
            .put(Attribute.STATE, IntColumn.ofNull(Attribute.STATE)) // 添加空的事务状态列
            .put(Attribute.VERSION, IntColumn.ofNull(Attribute.VERSION)) // 添加空的版本号列
            .put(Attribute.BEFORE_ID, TextColumn.ofNull(Attribute.BEFORE_ID)) // 添加空的before事务ID列
            .put(Attribute.BEFORE_PREPARED_AT, BigIntColumn.ofNull(Attribute.BEFORE_PREPARED_AT)) // 添加空的before准备时间戳列
            .put(Attribute.BEFORE_COMMITTED_AT, BigIntColumn.ofNull(Attribute.BEFORE_COMMITTED_AT)) // 添加空的before提交时间戳列
            .put(Attribute.BEFORE_STATE, IntColumn.ofNull(Attribute.BEFORE_STATE)) // 添加空的before事务状态列
            .put(Attribute.BEFORE_VERSION, IntColumn.ofNull(Attribute.BEFORE_VERSION)) // 添加空的before版本号列
            .build(); // 构建不可变Map
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 创建事务结果对象，包含列数据和表元数据
  }

  @Test // 测试注解：标记测试方法
  public void add_PutAndResultGiven_ShouldComposePutWithPutIfCondition() throws ExecutionException { // 测试方法：当给定Put操作和结果对象时，应该组合出带有PutIf条件的Put操作
    // Arrange // 准备测试数据
    Put put = preparePut(); // 准备Put操作对象
    TransactionResult result = prepareResult(); // 准备事务结果对象

    // Act // 执行被测试的操作
    composer.add(put, result); // 调用PrepareMutationComposer的add方法，添加Put操作和结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    put = // 重新构建期望的Put操作对象
        Put.newBuilder(put) // 基于原Put构建
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)).build()) // 条件为事务ID等于结果中的ID
            .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳为当前事务的时间
            .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
            .intValue(Attribute.STATE, TransactionState.PREPARED.get()) // 设置事务状态为已准备
            .intValue(Attribute.VERSION, 3) // 设置版本号为3（原版本2+1）
            .bigIntValue(Attribute.BEFORE_PREPARED_AT, ANY_TIME_3) // 记录before准备时间戳
            .bigIntValue(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_4) // 记录before提交时间戳
            .textValue(Attribute.BEFORE_ID, ANY_ID_2) // 记录before事务ID
            .intValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()) // 记录before事务状态为已提交
            .intValue(Attribute.BEFORE_VERSION, 2) // 记录before版本号为2
            .intValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_2) // 记录列3修改前的值
            .intValue(Attribute.BEFORE_PREFIX + ANY_NAME_WITH_BEFORE_PREFIX, ANY_INT_2) // 记录列4修改前的值
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(put); // 断言实际结果与期望结果相等
  }

  @Test // 测试注解：标记测试方法
  public void // 测试方法：当给定Put操作和事务ID为空的结果对象时，应该组合出before版本为0且带有PutIf空条件的Put操作
      add_PutAndResultWithNullTxIdGiven_ShouldComposePutWithBeforeVersion0AndPutIfNullCondition()
          throws ExecutionException {
    // Arrange // 准备测试数据
    Put put = preparePut(); // 准备Put操作对象
    TransactionResult result = prepareResultWithNullMetadata(); // 准备事务元数据为空的结果对象

    // Act // 执行被测试的操作
    composer.add(put, result); // 调用PrepareMutationComposer的add方法，添加Put操作和结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    Put expected = // 构建期望的Put操作对象
        Put.newBuilder(put) // 基于原Put构建
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
            .intValue(Attribute.STATE, TransactionState.PREPARED.get()) // 设置事务状态为已准备
            .intValue(Attribute.VERSION, 1) // 设置版本号为1（新记录从1开始）
            .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳
            .bigIntValue(Attribute.BEFORE_PREPARED_AT, null) // before准备时间戳为空（新记录）
            .bigIntValue(Attribute.BEFORE_COMMITTED_AT, null) // before提交时间戳为空（新记录）
            .textValue(Attribute.BEFORE_ID, null) // before事务ID为空（新记录）
            .intValue(Attribute.BEFORE_STATE, null) // before事务状态为空（新记录）
            .intValue(Attribute.BEFORE_VERSION, 0) // before版本号为0（新记录）
            .intValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_2) // 记录列3修改前的值
            .condition(ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build()) // 条件为事务ID为空
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际结果与期望结果相等
  }

  @Test // 测试注解：标记测试方法
  public void add_PutAndNullResultGiven_ShouldComposePutWithPutIfNotExistsCondition() // 测试方法：当给定Put操作和空结果时，应该组合出带有PutIfNotExists条件的Put操作
      throws ExecutionException {
    // Arrange // 准备测试数据
    Put put = preparePut(); // 准备Put操作对象

    // Act // 执行被测试的操作
    composer.add(put, null); // 调用PrepareMutationComposer的add方法，添加Put操作和空结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    put = // 重新构建期望的Put操作对象
        Put.newBuilder(put) // 基于原Put构建
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为PutIfNotExists（记录不存在时才插入）
            .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳
            .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
            .intValue(Attribute.STATE, TransactionState.PREPARED.get()) // 设置事务状态为已准备
            .intValue(Attribute.VERSION, 1) // 设置版本号为1（新记录从1开始）
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(put); // 断言实际结果与期望结果相等
  }

  @Test // 测试注解：标记测试方法
  public void // 测试方法：当给定启用插入模式的Put操作和空结果时，应该组合出带有PutIfNotExists条件的Put操作
      add_PutWithInsertModeEnabledAndNullResultGiven_ShouldComposePutWithPutIfNotExistsCondition()
          throws ExecutionException {
    // Arrange // 准备测试数据
    Put put = Put.newBuilder(preparePut()).enableInsertMode().build(); // 创建启用插入模式的Put操作

    // Act // 执行被测试的操作
    composer.add(put, null); // 调用PrepareMutationComposer的add方法，添加Put操作和空结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    assertThat(actual) // 断言实际结果
        .isEqualTo( // 与期望结果相等
            Put.newBuilder(preparePut()) // 基于原Put构建
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .condition(ConditionBuilder.putIfNotExists()) // 设置条件为PutIfNotExists
                .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳
                .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
                .intValue(Attribute.STATE, TransactionState.PREPARED.get()) // 设置事务状态为已准备
                .intValue(Attribute.VERSION, 1) // 设置版本号为1
                .build()); // 构建Put对象
  }

  @Test // 测试注解：标记测试方法
  public void // 测试方法：当给定启用插入模式的Put操作和结果对象时，应该组合出带有PutIfNotExists条件的Put操作
      add_PutWithInsertModeEnabledAndResultGiven_ShouldComposePutWithPutIfNotExistsCondition()
          throws ExecutionException {
    // Arrange // 准备测试数据
    Put put = Put.newBuilder(preparePut()).enableInsertMode().build(); // 创建启用插入模式的Put操作
    TransactionResult result = prepareResult(); // 准备事务结果对象

    // Act // 执行被测试的操作
    composer.add(put, result); // 调用PrepareMutationComposer的add方法，添加Put操作和结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    assertThat(actual) // 断言实际结果
        .isEqualTo( // 与期望结果相等
            Put.newBuilder(preparePut()) // 基于原Put构建
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .condition(ConditionBuilder.putIfNotExists()) // 设置条件为PutIfNotExists（插入模式忽略现有结果）
                .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳
                .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
                .intValue(Attribute.STATE, TransactionState.PREPARED.get()) // 设置事务状态为已准备
                .intValue(Attribute.VERSION, 1) // 设置版本号为1
                .build()); // 构建Put对象
  }

  @Test // 测试注解：标记测试方法
  public void add_DeleteAndResultGiven_ShouldComposePutWithPutIfCondition() // 测试方法：当给定Delete操作和结果对象时，应该组合出带有PutIf条件的Put操作（删除操作转换为Put操作）
      throws ExecutionException {
    // Arrange // 准备测试数据
    Delete delete = prepareDelete(); // 准备Delete操作对象
    TransactionResult result = prepareResult(); // 准备事务结果对象

    // Act // 执行被测试的操作
    composer.add(delete, result); // 调用PrepareMutationComposer的add方法，添加Delete操作和结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    Put expected = // 构建期望的Put操作对象
        Put.newBuilder() // 创建Put构建器
            .namespace(delete.forNamespace().get()) // 从Delete操作中获取命名空间
            .table(delete.forTable().get()) // 从Delete操作中获取表名
            .partitionKey(delete.getPartitionKey()) // 从Delete操作中获取分区键
            .clusteringKey(delete.getClusteringKey().orElse(null)) // 从Delete操作中获取聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)).build()) // 条件为事务ID等于结果中的ID
            .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳
            .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
            .intValue(Attribute.STATE, TransactionState.DELETED.get()) // 设置事务状态为已删除
            .intValue(Attribute.VERSION, 3) // 设置版本号为3（原版本2+1）
            .bigIntValue(Attribute.BEFORE_PREPARED_AT, ANY_TIME_3) // 记录before准备时间戳
            .bigIntValue(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_4) // 记录before提交时间戳
            .textValue(Attribute.BEFORE_ID, ANY_ID_2) // 记录before事务ID
            .intValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()) // 记录before事务状态为已提交
            .intValue(Attribute.BEFORE_VERSION, 2) // 记录before版本号为2
            .intValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_2) // 记录列3修改前的值
            .intValue(Attribute.BEFORE_PREFIX + ANY_NAME_WITH_BEFORE_PREFIX, ANY_INT_2) // 记录列4修改前的值
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际结果与期望结果相等
  }

  @Test // 测试注解：标记测试方法
  public void // 测试方法：当给定Delete操作和事务ID为空的结果对象时，应该组合出before版本为0且带有PutIf空条件的Put操作
      add_DeleteAndResultWithNullTxIdGiven_ShouldComposePutWithBeforeVersion0AndPutIfNullCondition()
          throws ExecutionException {
    // Arrange // 准备测试数据
    Delete delete = prepareDelete(); // 准备Delete操作对象
    TransactionResult result = prepareResultWithNullMetadata(); // 准备事务元数据为空的结果对象

    // Act // 执行被测试的操作
    composer.add(delete, result); // 调用PrepareMutationComposer的add方法，添加Delete操作和结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    Put expected = // 构建期望的Put操作对象
        Put.newBuilder() // 创建Put构建器
            .namespace(delete.forNamespace().get()) // 从Delete操作中获取命名空间
            .table(delete.forTable().get()) // 从Delete操作中获取表名
            .partitionKey(delete.getPartitionKey()) // 从Delete操作中获取分区键
            .clusteringKey(delete.getClusteringKey().orElse(null)) // 从Delete操作中获取聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
            .intValue(Attribute.STATE, TransactionState.DELETED.get()) // 设置事务状态为已删除
            .intValue(Attribute.VERSION, 1) // 设置版本号为1（新记录从1开始）
            .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳
            .bigIntValue(Attribute.BEFORE_PREPARED_AT, null) // before准备时间戳为空（新记录）
            .bigIntValue(Attribute.BEFORE_COMMITTED_AT, null) // before提交时间戳为空（新记录）
            .textValue(Attribute.BEFORE_ID, null) // before事务ID为空（新记录）
            .intValue(Attribute.BEFORE_STATE, null) // before事务状态为空（新记录）
            .intValue(Attribute.BEFORE_VERSION, 0) // before版本号为0（新记录）
            .intValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_2) // 记录列3修改前的值
            .condition(ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build()) // 条件为事务ID为空
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际结果与期望结果相等
  }

  @Test // 测试注解：标记测试方法
  public void add_DeleteAndNullResultGiven_ShouldComposePutWithPutIfNotExistsCondition() // 测试方法：当给定Delete操作和空结果时，应该组合出带有PutIfNotExists条件的Put操作
      throws ExecutionException {
    // Arrange // 准备测试数据
    Delete delete = prepareDelete(); // 准备Delete操作对象

    // Act // 执行被测试的操作
    composer.add(delete, null); // 调用PrepareMutationComposer的add方法，添加Delete操作和空结果

    // Assert // 验证结果
    Put actual = (Put) composer.get().get(0); // 获取组合后的第一个Put操作
    Put expected = // 构建期望的Put操作对象
        Put.newBuilder() // 创建Put构建器
            .namespace(delete.forNamespace().get()) // 从Delete操作中获取命名空间
            .table(delete.forTable().get()) // 从Delete操作中获取表名
            .partitionKey(delete.getPartitionKey()) // 从Delete操作中获取分区键
            .clusteringKey(delete.getClusteringKey().orElse(null)) // 从Delete操作中获取聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition(ConditionBuilder.putIfNotExists()) // 设置条件为PutIfNotExists（记录不存在时才插入）
            .bigIntValue(Attribute.PREPARED_AT, ANY_TIME_5) // 设置准备时间戳
            .textValue(Attribute.ID, ANY_ID_3) // 设置新的事务ID
            .intValue(Attribute.STATE, TransactionState.DELETED.get()) // 设置事务状态为已删除
            .intValue(Attribute.VERSION, 1) // 设置版本号为1（新记录从1开始）
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际结果与期望结果相等
  }

  @Test // 测试注解：标记测试方法
  public void add_SelectionOtherThanGetGiven_ShouldThrowAssertionError() { // 测试方法：当给定Get操作以外的选择操作时，应该抛出断言错误
    // Arrange // 准备测试数据
    Scan scan = prepareScan(); // 准备Scan操作对象

    // Act Assert // 执行并验证异常
    assertThatThrownBy(() -> composer.add(scan, null)).isInstanceOf(AssertionError.class); // 断言调用add方法会抛出AssertionError异常
  }
}