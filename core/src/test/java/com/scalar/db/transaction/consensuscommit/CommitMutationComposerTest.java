package com.scalar.db.transaction.consensuscommit; // 声明包名，该类位于consensuscommit事务模块的测试包中

import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_COMMITTED_AT; // 导入BEFORE_COMMITTED_AT静态属性，用于表示提交前的提交时间戳
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_ID; // 导入BEFORE_ID静态属性，用于表示提交前的记录ID
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREFIX; // 导入BEFORE_PREFIX静态属性，用于表示提交前列名的前缀
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREPARED_AT; // 导入BEFORE_PREPARED_AT静态属性，用于表示提交前的准备时间戳
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_STATE; // 导入BEFORE_STATE静态属性，用于表示提交前的状态
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_VERSION; // 导入BEFORE_VERSION静态属性，用于表示提交前的版本号
import static com.scalar.db.transaction.consensuscommit.Attribute.COMMITTED_AT; // 导入COMMITTED_AT静态属性，用于表示提交时间戳
import static com.scalar.db.transaction.consensuscommit.Attribute.ID; // 导入ID静态属性，用于表示记录的唯一标识符
import static com.scalar.db.transaction.consensuscommit.Attribute.PREPARED_AT; // 导入PREPARED_AT静态属性，用于表示准备时间戳
import static com.scalar.db.transaction.consensuscommit.Attribute.STATE; // 导入STATE静态属性，用于表示事务状态
import static com.scalar.db.transaction.consensuscommit.Attribute.VERSION; // 导入VERSION静态属性，用于表示版本号
import static org.assertj.core.api.Assertions.assertThat; // 导入断言库，用于验证测试结果
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于模拟方法返回值

import com.google.common.collect.ImmutableMap; // 导入不可变Map，用于存储测试数据
import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建条件表达式
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入Delete操作类
import com.scalar.db.api.Get; // 导入Get操作类
import com.scalar.db.api.Put; // 导入Put操作类
import com.scalar.db.api.TableMetadata; // 导入表元数据类
import com.scalar.db.api.TransactionState; // 导入事务状态枚举
import com.scalar.db.common.ResultImpl; // 导入结果实现类
import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类
import com.scalar.db.io.BigIntColumn; // 导入BigInt列类型
import com.scalar.db.io.Column; // 导入列基类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.IntColumn; // 导入Int列类型
import com.scalar.db.io.Key; // 导入键类
import com.scalar.db.io.TextColumn; // 导入Text列类型
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations，用于初始化Mock对象

public class CommitMutationComposerTest { // 测试类，用于测试CommitMutationComposer的提交变更组合功能，验证其在不同场景下正确组合Put、Delete和Get操作
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义任意命名空间名称常量，用于测试
  private static final String ANY_TABLE_NAME = "table"; // 定义任意表名常量，用于测试
  private static final String ANY_ID = "id"; // 定义任意ID常量，用于模拟事务ID
  private static final long ANY_TIME_1 = 100; // 定义任意时间戳常量1，用于模拟准备时间
  private static final long ANY_TIME_2 = 200; // 定义任意时间戳常量2，用于模拟提交时间
  private static final String ANY_NAME_1 = "name1"; // 定义任意列名1，用于TEXT类型的分区键
  private static final String ANY_NAME_2 = "name2"; // 定义任意列名2，用于TEXT类型的聚类键
  private static final String ANY_NAME_3 = "name3"; // 定义任意列名3，用于INT类型
  private static final String ANY_NAME_4 = "name4"; // 定义任意列名4，用于BOOLEAN类型
  private static final String ANY_NAME_5 = "name5"; // 定义任意列名5，用于BIGINT类型
  private static final String ANY_NAME_6 = "name6"; // 定义任意列名6，用于FLOAT类型
  private static final String ANY_NAME_7 = "name7"; // 定义任意列名7，用于DOUBLE类型
  private static final String ANY_NAME_8 = "name8"; // 定义任意列名8，用于TEXT类型
  private static final String ANY_NAME_9 = "name9"; // 定义任意列名9，用于BLOB类型
  private static final String ANY_NAME_10 = "name10"; // 定义任意列名10，用于DATE类型
  private static final String ANY_NAME_11 = "name11"; // 定义任意列名11，用于TIME类型
  private static final String ANY_NAME_12 = "name12"; // 定义任意列名12，用于TIMESTAMP类型
  private static final String ANY_NAME_13 = "name13"; // 定义任意列名13，用于TIMESTAMPTZ类型
  private static final String ANY_TEXT_1 = "text1"; // 定义任意文本值1，用于测试
  private static final String ANY_TEXT_2 = "text2"; // 定义任意文本值2，用于测试
  private static final int ANY_INT_1 = 100; // 定义任意整数值1，用于测试
  private static final int ANY_INT_2 = 200; // 定义任意整数值2，用于测试

  private static final TableMetadata TABLE_METADATA = // 定义表元数据常量，包含所有列的类型定义和键结构
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用ConsensusCommitUtils构建事务表元数据，添加事务相关的列
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加TEXT类型的列1
              .addColumn(ANY_NAME_2, DataType.TEXT) // 添加TEXT类型的列2
              .addColumn(ANY_NAME_3, DataType.INT) // 添加INT类型的列3
              .addColumn(ANY_NAME_4, DataType.BOOLEAN) // 添加BOOLEAN类型的列4
              .addColumn(ANY_NAME_5, DataType.BIGINT) // 添加BIGINT类型的列5
              .addColumn(ANY_NAME_6, DataType.FLOAT) // 添加FLOAT类型的列6
              .addColumn(ANY_NAME_7, DataType.DOUBLE) // 添加DOUBLE类型的列7
              .addColumn(ANY_NAME_8, DataType.TEXT) // 添加TEXT类型的列8
              .addColumn(ANY_NAME_9, DataType.BLOB) // 添加BLOB类型的列9
              .addColumn(ANY_NAME_10, DataType.DATE) // 添加DATE类型的列10
              .addColumn(ANY_NAME_11, DataType.TIME) // 添加TIME类型的列11
              .addColumn(ANY_NAME_12, DataType.TIMESTAMP) // 添加TIMESTAMP类型的列12
              .addColumn(ANY_NAME_13, DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型的列13
              .addPartitionKey(ANY_NAME_1) // 设置列1为分区键
              .addClusteringKey(ANY_NAME_2) // 设置列2为聚类键
              .build()); // 构建表元数据

  @Mock private TransactionTableMetadataManager tableMetadataManager; // 使用Mock注解创建事务表元数据管理器的模拟对象

  private CommitMutationComposer composer; // 声明CommitMutationComposer实例，用于测试提交变更组合功能

  @BeforeEach // 在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 初始化测试环境，设置Mock对象和测试实例
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，自动创建模拟对象

    // Arrange // 准备阶段，设置测试所需的对象和数据
    composer = new CommitMutationComposer(ANY_ID, ANY_TIME_2, tableMetadataManager); // 创建CommitMutationComposer实例，传入事务ID、提交时间和元数据管理器

    when(tableMetadataManager.getTransactionTableMetadata(any())) // 模拟tableMetadataManager的getTransactionTableMetadata方法
        .thenReturn(new TransactionTableMetadata(TABLE_METADATA)); // 设置返回值为包含TABLE_METADATA的事务表元数据对象
  }

  private Put preparePut() { // 辅助方法：准备一个Put操作对象，包含分区键、聚类键和要插入的值
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名1和文本值1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用列名2和文本值2
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .intValue(ANY_NAME_3, ANY_INT_1) // 设置整数值到列3
        .build(); // 构建Put对象
  }

  private Delete prepareDelete() { // 辅助方法：准备一个Delete操作对象，包含分区键和聚类键
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名1和文本值1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用列名2和文本值2
    return Delete.newBuilder() // 创建Delete构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象
  }

  private Put preparePutWithoutCk() { // 辅助方法：准备一个没有聚类键的Put操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名1和文本值1
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .intValue(ANY_NAME_3, ANY_INT_1) // 设置整数值到列3
        .build(); // 构建Put对象
  }

  private Delete prepareDeleteWithoutCk() { // 辅助方法：准备一个没有聚类键的Delete操作对象
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名1和文本值1
    return Delete.newBuilder() // 创建Delete构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .build(); // 构建Delete对象
  }

  private Get prepareGet() { // 辅助方法：准备一个Get操作对象，用于读取数据
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键，使用列名1和文本值1
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键，使用列名2和文本值2
    return Get.newBuilder() // 创建Get构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get对象
  }

  private TransactionResult prepareResult(TransactionState state) { // 辅助方法：准备一个事务结果对象，包含指定的事务状态和元数据
    ImmutableMap<String, Column<?>> columns = // 创建不可变的列映射
        ImmutableMap.<String, Column<?>>builder() // 创建Map构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加列1的TEXT值
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加列2的TEXT值
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加列3的INT值
            .put(Attribute.ID, TextColumn.of(ID, ANY_ID)) // 添加事务ID列
            .put(Attribute.PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_1)) // 添加准备时间列
            .put(Attribute.STATE, IntColumn.of(STATE, state.get())) // 添加状态列
            .put(Attribute.VERSION, IntColumn.of(VERSION, 2)) // 添加版本号列
            .build(); // 构建列映射
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 创建TransactionResult对象，包装ResultImpl和表元数据
  }

  @Test // 标记为测试方法
  public void add_PutAndPreparedResultGiven_ShouldComposePutWithPutIfCondition() // 测试方法：验证当给定Put操作和PREPARED状态的结果时，应组合带有PutIf条件的Put操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Put操作和事务结果
    Put put = preparePut(); // 准备Put操作
    TransactionResult result = prepareResult(TransactionState.PREPARED); // 准备PREPARED状态的事务结果

    // Act // 执行阶段，将Put操作和事务结果添加到composer中
    composer.add(put, result); // 调用composer的add方法，组合变更

    // Assert // 断言阶段，验证组合后的Put操作是否符合预期
    Put actual = (Put) composer.get().get(0); // 获取composer中组合后的第一个Put操作
    Put expected = // 构建预期的Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(put.forNamespace().get()) // 设置命名空间
            .table(put.forTable().get()) // 设置表名
            .partitionKey(put.getPartitionKey()) // 设置分区键
            .clusteringKey(put.getClusteringKey().orElse(null)) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // PutIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE) // 状态列
                            .isEqualToInt(TransactionState.PREPARED.get())) // 等于PREPARED状态
                    .build()) // 构建条件
            .bigIntValue(COMMITTED_AT, ANY_TIME_2) // 设置提交时间戳
            .intValue(STATE, TransactionState.COMMITTED.get()) // 设置状态为COMMITTED
            .textValue(BEFORE_ID, null) // 设置提交前的ID为null
            .intValue(BEFORE_STATE, null) // 设置提交前的状态为null
            .intValue(BEFORE_VERSION, null) // 设置提交前的版本号为null
            .bigIntValue(BEFORE_PREPARED_AT, null) // 设置提交前的准备时间为null
            .bigIntValue(BEFORE_COMMITTED_AT, null) // 设置提交前的提交时间为null
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 设置提交前列3的值为null
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null) // 设置提交前列4的值为null
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null) // 设置提交前列5的值为null
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null) // 设置提交前列6的值为null
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null) // 设置提交前列7的值为null
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null) // 设置提交前列8的值为null
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null) // 设置提交前列9的值为null
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null) // 设置提交前列10的值为null
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null) // 设置提交前列11的值为null
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null) // 设置提交前列12的值为null
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null) // 设置提交前列13的值为null
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际的Put操作等于预期的Put操作
  }

  @Test // 标记为测试方法
  public void add_PutAndNullResultGiven_ShouldComposePutWithPutIfCondition() // 测试方法：验证当给定Put操作和null结果时，应组合带有PutIf条件的Put操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Put操作
    Put put = preparePut(); // 准备Put操作

    // Act // 执行阶段，将Put操作和null结果添加到composer中
    composer.add(put, null); // 调用composer的add方法，传入null结果（因为结果未被使用）

    // Assert // 断言阶段，验证组合后的Put操作是否符合预期
    Put actual = (Put) composer.get().get(0); // 获取composer中组合后的第一个Put操作
    Put expected = // 构建预期的Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(put.forNamespace().get()) // 设置命名空间
            .table(put.forTable().get()) // 设置表名
            .partitionKey(put.getPartitionKey()) // 设置分区键
            .clusteringKey(put.getClusteringKey().orElse(null)) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // PutIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE) // 状态列
                            .isEqualToInt(TransactionState.PREPARED.get())) // 等于PREPARED状态
                    .build()) // 构建条件
            .bigIntValue(Attribute.COMMITTED_AT, ANY_TIME_2) // 设置提交时间戳
            .intValue(Attribute.STATE, TransactionState.COMMITTED.get()) // 设置状态为COMMITTED
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际的Put操作等于预期的Put操作
  }

  @Test // 标记为测试方法
  public void add_PutWithoutCkAndPreparedResultGiven_ShouldComposePutWithPutIfCondition() // 测试方法：验证当给定没有聚类键的Put操作和PREPARED状态的结果时，应组合带有PutIf条件的Put操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Put操作和事务结果
    Put put = preparePutWithoutCk(); // 准备没有聚类键的Put操作
    TransactionResult result = prepareResult(TransactionState.PREPARED); // 准备PREPARED状态的事务结果

    // Act // 执行阶段，将Put操作和事务结果添加到composer中
    composer.add(put, result); // 调用composer的add方法，组合变更

    // Assert // 断言阶段，验证组合后的Put操作是否符合预期
    Put actual = (Put) composer.get().get(0); // 获取composer中组合后的第一个Put操作
    Put expected = // 构建预期的Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(put.forNamespace().get()) // 设置命名空间
            .table(put.forTable().get()) // 设置表名
            .partitionKey(put.getPartitionKey()) // 设置分区键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // PutIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE) // 状态列
                            .isEqualToInt(TransactionState.PREPARED.get())) // 等于PREPARED状态
                    .build()) // 构建条件
            .bigIntValue(COMMITTED_AT, ANY_TIME_2) // 设置提交时间戳
            .intValue(STATE, TransactionState.COMMITTED.get()) // 设置状态为COMMITTED
            .textValue(BEFORE_ID, null) // 设置提交前的ID为null
            .intValue(BEFORE_STATE, null) // 设置提交前的状态为null
            .intValue(BEFORE_VERSION, null) // 设置提交前的版本号为null
            .bigIntValue(BEFORE_PREPARED_AT, null) // 设置提交前的准备时间为null
            .bigIntValue(BEFORE_COMMITTED_AT, null) // 设置提交前的提交时间为null
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 设置提交前列3的值为null
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null) // 设置提交前列4的值为null
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null) // 设置提交前列5的值为null
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null) // 设置提交前列6的值为null
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null) // 设置提交前列7的值为null
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null) // 设置提交前列8的值为null
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null) // 设置提交前列9的值为null
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null) // 设置提交前列10的值为null
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null) // 设置提交前列11的值为null
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null) // 设置提交前列12的值为null
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null) // 设置提交前列13的值为null
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际的Put操作等于预期的Put操作
  }

  @Test // 标记为测试方法
  public void add_DeleteAndDeletedResultGiven_ShouldComposeDeleteWithDeleteIfCondition() // 测试方法：验证当给定Delete操作和DELETED状态的结果时，应组合带有DeleteIf条件的Delete操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Delete操作和事务结果
    Delete delete = prepareDelete(); // 准备Delete操作
    TransactionResult result = prepareResult(TransactionState.DELETED); // 准备DELETED状态的事务结果

    // Act // 执行阶段，将Delete操作和事务结果添加到composer中
    composer.add(delete, result); // 调用composer的add方法，组合变更

    // Assert // 断言阶段，验证组合后的Delete操作是否符合预期
    Delete actual = (Delete) composer.get().get(0); // 获取composer中组合后的第一个Delete操作
    delete = // 重新构建Delete对象以符合预期
        Delete.newBuilder(delete) // 基于原Delete创建新构建器
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // DeleteIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 状态等于DELETED
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    assertThat(actual).isEqualTo(delete); // 断言实际的Delete操作等于预期的Delete操作
  }

  @Test // 标记为测试方法
  public void add_DeleteAndNullResultGiven_ShouldComposeDeleteWithDeleteIfCondition() // 测试方法：验证当给定Delete操作和null结果时，应组合带有DeleteIf条件的Delete操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Delete操作
    Delete delete = prepareDelete(); // 准备Delete操作

    // Act // 执行阶段，将Delete操作和null结果添加到composer中
    composer.add(delete, null); // 调用composer的add方法，传入null结果（因为结果未被使用）

    // Assert // 断言阶段，验证组合后的Delete操作是否符合预期
    Delete actual = (Delete) composer.get().get(0); // 获取composer中组合后的第一个Delete操作
    delete = // 重新构建Delete对象以符合预期
        Delete.newBuilder(delete) // 基于原Delete创建新构建器
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // DeleteIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 状态等于DELETED
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    assertThat(actual).isEqualTo(delete); // 断言实际的Delete操作等于预期的Delete操作
  }

  @Test // 标记为测试方法
  public void add_DeleteWithoutCkAndDeletedResultGiven_ShouldComposeDeleteWithDeleteIfCondition() // 测试方法：验证当给定没有聚类键的Delete操作和DELETED状态的结果时，应组合带有DeleteIf条件的Delete操作
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Delete操作和事务结果
    Delete delete = prepareDeleteWithoutCk(); // 准备没有聚类键的Delete操作
    TransactionResult result = prepareResult(TransactionState.DELETED); // 准备DELETED状态的事务结果

    // Act // 执行阶段，将Delete操作和事务结果添加到composer中
    composer.add(delete, result); // 调用composer的add方法，组合变更

    // Assert // 断言阶段，验证组合后的Delete操作是否符合预期
    Delete actual = (Delete) composer.get().get(0); // 获取composer中组合后的第一个Delete操作
    delete = // 重新构建Delete对象以符合预期
        Delete.newBuilder(delete) // 基于原Delete创建新构建器
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // DeleteIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 状态等于DELETED
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    assertThat(actual).isEqualTo(delete); // 断言实际的Delete操作等于预期的Delete操作
  }

  @Test // 标记为测试方法
  public void add_SelectionAndPreparedResultGiven_ShouldComposePutForRollforward() // 测试方法：验证当给定Get操作（选择）和PREPARED状态的结果时，应组合Put操作用于前滚恢复
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Get操作和事务结果
    Get get = prepareGet(); // 准备Get操作
    TransactionResult result = prepareResult(TransactionState.PREPARED); // 准备PREPARED状态的事务结果

    // Act // 执行阶段，将Get操作和事务结果添加到composer中
    composer.add(get, result); // 调用composer的add方法，组合变更

    // Assert // 断言阶段，验证组合后的Put操作是否符合预期
    Put actual = (Put) composer.get().get(0); // 获取composer中组合后的第一个Put操作
    Put expected = // 构建预期的Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(get.forNamespace().get()) // 设置命名空间
            .table(get.forTable().get()) // 设置表名
            .partitionKey(get.getPartitionKey()) // 设置分区键
            .clusteringKey(get.getClusteringKey().orElse(null)) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // PutIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE) // 状态列
                            .isEqualToInt(TransactionState.PREPARED.get())) // 等于PREPARED状态
                    .build()) // 构建条件
            .bigIntValue(COMMITTED_AT, ANY_TIME_2) // 设置提交时间戳
            .intValue(STATE, TransactionState.COMMITTED.get()) // 设置状态为COMMITTED
            .textValue(BEFORE_ID, null) // 设置提交前的ID为null
            .intValue(BEFORE_STATE, null) // 设置提交前的状态为null
            .intValue(BEFORE_VERSION, null) // 设置提交前的版本号为null
            .bigIntValue(BEFORE_PREPARED_AT, null) // 设置提交前的准备时间为null
            .bigIntValue(BEFORE_COMMITTED_AT, null) // 设置提交前的提交时间为null
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 设置提交前列3的值为null
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null) // 设置提交前列4的值为null
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null) // 设置提交前列5的值为null
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null) // 设置提交前列6的值为null
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null) // 设置提交前列7的值为null
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null) // 设置提交前列8的值为null
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null) // 设置提交前列9的值为null
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null) // 设置提交前列10的值为null
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null) // 设置提交前列11的值为null
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null) // 设置提交前列12的值为null
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null) // 设置提交前列13的值为null
            .build(); // 构建Put对象
    assertThat(actual).isEqualTo(expected); // 断言实际的Put操作等于预期的Put操作
  }

  @Test // 标记为测试方法
  public void add_SelectionAndDeletedResultGiven_ShouldComposeDeleteForRollforward() // 测试方法：验证当给定Get操作（选择）和DELETED状态的结果时，应组合Delete操作用于前滚恢复
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段，创建测试所需的Get操作和事务结果
    Get get = prepareGet(); // 准备Get操作
    TransactionResult result = prepareResult(TransactionState.DELETED); // 准备DELETED状态的事务结果

    // Act // 执行阶段，将Get操作和事务结果添加到composer中
    composer.add(get, result); // 调用composer的add方法，组合变更

    // Assert // 断言阶段，验证组合后的Delete操作是否符合预期
    Delete actual = (Delete) composer.get().get(0); // 获取composer中组合后的第一个Delete操作
    Delete expected = // 构建预期的Delete操作
        Delete.newBuilder() // 创建Delete构建器
            .namespace(get.forNamespace().get()) // 设置命名空间
            .table(get.forTable().get()) // 设置表名
            .partitionKey(get.getPartitionKey()) // 设置分区键
            .clusteringKey(get.getClusteringKey().orElse(null)) // 设置聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
            .condition( // 设置条件
                ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID)) // DeleteIf条件：ID等于指定值
                    .and( // 并且
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 状态等于DELETED
                    .build()) // 构建条件
            .build(); // 构建Delete对象
    assertThat(actual).isEqualTo(expected); // 断言实际的Delete操作等于预期的Delete操作
  }
}