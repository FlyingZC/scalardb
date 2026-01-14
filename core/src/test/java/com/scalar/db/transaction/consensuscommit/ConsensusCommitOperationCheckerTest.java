/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.scalar.db.transaction.consensuscommit;

import static org.assertj.core.api.Assertions.assertThatCode; // 导入断言库，用于验证代码执行不抛出异常
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入断言库，用于验证代码执行抛出指定异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.spy; // 导入Mockito的spy方法，用于创建部分模拟对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.ConditionBuilder; // 导入条件构建器，用于构建各种条件
import com.scalar.db.api.Delete; // 导入Delete操作类，表示删除操作
import com.scalar.db.api.DeleteIf; // 导入DeleteIf条件类，表示删除时的条件
import com.scalar.db.api.DeleteIfExists; // 导入DeleteIfExists条件类，表示仅在记录存在时删除
import com.scalar.db.api.Get; // 导入Get操作类，表示读取操作
import com.scalar.db.api.MutationCondition; // 导入变异条件基类，表示Put或Delete的条件
import com.scalar.db.api.Put; // 导入Put操作类，表示插入或更新操作
import com.scalar.db.api.PutIf; // 导入PutIf条件类，表示插入时的条件
import com.scalar.db.api.PutIfExists; // 导入PutIfExists条件类，表示仅在记录存在时更新
import com.scalar.db.api.PutIfNotExists; // 导入PutIfNotExists条件类，表示仅在记录不存在时插入
import com.scalar.db.api.Scan; // 导入Scan操作类，表示扫描操作
import com.scalar.db.api.ScanAll; // 导入ScanAll操作类，表示全表扫描操作
import com.scalar.db.api.StorageInfo; // 导入存储信息接口，包含存储的原子性和一致性信息
import com.scalar.db.api.StorageInfo.MutationAtomicityUnit; // 导入变异原子性单元枚举，定义原子操作的粒度
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，包含表的列定义和键定义
import com.scalar.db.api.VirtualTableInfo; // 导入虚拟表信息接口，用于标识跨存储的虚拟表
import com.scalar.db.common.StorageInfoImpl; // 导入存储信息实现类，StorageInfo的具体实现
import com.scalar.db.common.StorageInfoProvider; // 导入存储信息提供者接口，用于获取存储的元信息
import com.scalar.db.common.VirtualTableInfoManager; // 导入虚拟表信息管理器接口，用于管理虚拟表信息
import com.scalar.db.common.checker.ConditionChecker; // 导入条件检查器接口，用于验证条件的合法性
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作执行时的异常
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.Key; // 导入Key类，表示主键或索引键
import java.util.Collections; // 导入Collections工具类，用于创建不可修改的集合
import java.util.LinkedHashSet; // 导入LinkedHashSet类，保持插入顺序的Set实现
import java.util.Set; // 导入Set接口，表示不重复元素的集合
import org.junit.jupiter.api.BeforeEach; // 导入BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入Test注解，标记测试方法
import org.junit.jupiter.params.ParameterizedTest; // 导入ParameterizedTest注解，标记参数化测试方法
import org.junit.jupiter.params.provider.ValueSource; // 导入ValueSource注解，为参数化测试提供值源
import org.mockito.Mock; // 导入Mock注解，用于自动注入模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mock注解

public class ConsensusCommitOperationCheckerTest { // 测试类，用于测试ConsensusCommitOperationChecker的各种验证逻辑，确保操作符合共识提交协议的约束
  private static final String ANY_COL_1 = "any_col_1"; // 定义测试用的普通列名常量1
  private static final String ANY_COL_2 = "any_col_2"; // 定义测试用的普通列名常量2
  private static final String ANY_METADATA_COL_1 = "any_metadata_col_1"; // 定义测试用的元数据列名常量1，用于模拟事务元数据列
  private static final String ANY_METADATA_COL_2 = "any_metadata_col_2"; // 定义测试用的元数据列名常量2，用于模拟事务元数据列
  @Mock private TransactionTableMetadataManager metadataManager; // 模拟的事务表元数据管理器，用于获取事务相关的表元数据
  @Mock private VirtualTableInfoManager virtualTableInfoManager; // 模拟的虚拟表信息管理器，用于获取虚拟表信息
  @Mock private StorageInfoProvider storageInfoProvider; // 模拟的存储信息提供者，用于获取存储的原子性和一致性信息
  @Mock private TransactionTableMetadata tableMetadata; // 模拟的事务表元数据，包含表的元数据和事务元数据列信息
  @Mock private ConditionChecker conditionChecker; // 模拟的条件检查器，用于验证操作条件的合法性
  private ConsensusCommitOperationChecker checker; // 被测试的ConsensusCommitOperationChecker实例，用于验证操作是否符合共识提交协议的约束

  @BeforeEach // 在每个测试方法执行前运行，用于初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化Mock对象和被测试的checker实例
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，创建模拟对象
    checker = // 创建被测试的ConsensusCommitOperationChecker实例，并使用spy包装以便可以模拟其方法
        spy(
            new ConsensusCommitOperationChecker(
                metadataManager, virtualTableInfoManager, storageInfoProvider, false)); // 传入模拟的管理器和false表示不包含元数据
    when(checker.createConditionChecker(any())).thenReturn(conditionChecker); // 设置checker的createConditionChecker方法返回模拟的条件检查器
    when(metadataManager.getTransactionTableMetadata(any())).thenReturn(tableMetadata); // 设置元数据管理器的getTransactionTableMetadata方法返回模拟的表元数据
    LinkedHashSet<String> metadataColumns = new LinkedHashSet<>(); // 创建一个LinkedHashSet用于存储元数据列名，保持插入顺序
    metadataColumns.add(ANY_METADATA_COL_1); // 添加第一个元数据列名
    metadataColumns.add(ANY_METADATA_COL_2); // 添加第二个元数据列名
    when(tableMetadata.getTransactionMetaColumnNames()).thenReturn(metadataColumns); // 设置表元数据的getTransactionMetaColumnNames方法返回元数据列名集合
  }

  @ParameterizedTest // 参数化测试，使用ValueSource提供的类作为参数
  @ValueSource(classes = {DeleteIf.class, DeleteIfExists.class}) // 为参数化测试提供DeleteIf和DeleteIfExists两个类作为参数
  public void checkForPut_WithNonAllowedCondition_ShouldThrowIllegalArgumentException( // 测试方法：验证Put操作不允许使用Delete相关的条件
      Class<? extends MutationCondition> deleteConditonClass) { // 参数：删除条件的类类型
    // Arrange // 准备阶段：构建测试数据
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(mock(deleteConditonClass)) // 设置条件为模拟的DeleteIf或DeleteIfExists条件
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(put)).isInstanceOf(IllegalArgumentException.class); // 验证调用checker.check(put)会抛出IllegalArgumentException异常
  }

  @ParameterizedTest // 参数化测试，使用ValueSource提供的类作为参数
  @ValueSource(classes = {PutIf.class, PutIfExists.class, PutIfNotExists.class}) // 为参数化测试提供PutIf、PutIfExists和PutIfNotExists三个类作为参数
  public void checkForPut_WithAllowedCondition_ShouldCallConditionChecker( // 测试方法：验证Put操作允许使用Put相关的条件并调用条件检查器
      Class<? extends MutationCondition> putConditionClass) { // 参数：Put条件的类类型
    // Arrange // 准备阶段：构建测试数据
    MutationCondition condition = mock(putConditionClass); // 创建模拟的Put条件对象
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(condition) // 设置条件为模拟的Put条件
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证不抛出异常并调用条件检查器
    assertThatCode(() -> checker.check(put)).doesNotThrowAnyException(); // 验证调用checker.check(put)不会抛出任何异常
    verify(conditionChecker).check(condition, true); // 验证条件检查器的check方法被调用，参数为condition和true（true表示是Put操作）
  }

  @Test // 单元测试
  public void checkForPut_ThatMutatesMetadataColumns_ShouldThrowIllegalArgumentException() // 测试方法：验证Put操作修改元数据列时应抛出异常
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    String fullTableName = "ns.tbl"; // 定义完整表名，用于验证错误消息
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .intValue(ANY_COL_1, 1) // 设置普通列ANY_COL_1的值为1
            .textValue(ANY_METADATA_COL_1, "metadata") // 设置元数据列ANY_METADATA_COL_1的值，这是不允许的
            .intValue(ANY_COL_2, 2) // 设置普通列ANY_COL_2的值为2
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证抛出异常并检查错误消息
    assertThatThrownBy(() -> checker.check(put)) // 验证调用checker.check(put)会抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为IllegalArgumentException
        .hasMessageContaining(fullTableName) // 验证错误消息包含完整表名
        .hasMessageContaining(ANY_METADATA_COL_1); // 验证错误消息包含被修改的元数据列名
    verify(metadataManager).getTransactionTableMetadata(put); // 验证元数据管理器的getTransactionTableMetadata方法被调用
  }

  @Test // 单元测试
  public void checkForPut_ThatDoNotMutateMetadataColumns_ShouldDoNothing() // 测试方法：验证Put操作不修改元数据列时不抛出异常
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .intValue(ANY_COL_1, 1) // 设置普通列ANY_COL_1的值为1
            .intValue(ANY_COL_2, 2) // 设置普通列ANY_COL_2的值为2
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(put)).doesNotThrowAnyException(); // 验证调用checker.check(put)不会抛出任何异常
    verify(metadataManager).getTransactionTableMetadata(put); // 验证元数据管理器的getTransactionTableMetadata方法被调用
  }

  @Test // 单元测试
  public void // 测试方法：验证Put操作的条件中包含元数据列时应抛出异常
      checkForPut_WithConditionThatTargetMetadataColumns_ShouldThrowIllegalArgumentException()
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    MutationCondition condition = // 创建一个条件对象
        ConditionBuilder.putIf(ConditionBuilder.column(ANY_COL_1).isNullInt()) // 构建PutIf条件，检查ANY_COL_1是否为null
            .and(ConditionBuilder.column(ANY_METADATA_COL_1).isNullText()) // 并且检查元数据列ANY_METADATA_COL_1是否为null，这是不允许的
            .build(); // 构建条件对象
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(condition) // 设置条件
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(put)).isInstanceOf(IllegalArgumentException.class); // 验证调用checker.check(put)会抛出IllegalArgumentException异常
    verify(metadataManager).getTransactionTableMetadata(put); // 验证元数据管理器的getTransactionTableMetadata方法被调用
  }

  @Test // 单元测试
  public void checkForPut_WithConditionThatDoNotTargetMetadataColumns_ShouldCallConditionChecker() // 测试方法：验证Put操作的条件中不包含元数据列时应调用条件检查器
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    MutationCondition condition = // 创建一个条件对象
        ConditionBuilder.putIf(ConditionBuilder.column(ANY_COL_1).isNullInt()) // 构建PutIf条件，检查ANY_COL_1是否为null
            .and(ConditionBuilder.column(ANY_COL_2).isNullText()) // 并且检查ANY_COL_2是否为null
            .build(); // 构建条件对象
    Put put = // 创建一个Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(condition) // 设置条件
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证不抛出异常并调用条件检查器
    assertThatCode(() -> checker.check(put)).doesNotThrowAnyException(); // 验证调用checker.check(put)不会抛出任何异常
    verify(metadataManager).getTransactionTableMetadata(put); // 验证元数据管理器的getTransactionTableMetadata方法被调用
    verify(conditionChecker).check(condition, true); // 验证条件检查器的check方法被调用，参数为condition和true（true表示是Put操作）
  }

  @ParameterizedTest // 参数化测试，使用ValueSource提供的类作为参数
  @ValueSource(classes = {PutIf.class, PutIfExists.class, PutIfNotExists.class}) // 为参数化测试提供PutIf、PutIfExists和PutIfNotExists三个类作为参数
  public void checkForDelete_WithNonAllowedCondition_ShouldThrowIllegalArgumentException( // 测试方法：验证Delete操作不允许使用Put相关的条件
      Class<? extends MutationCondition> putConditionClass) { // 参数：Put条件的类类型
    // Arrange // 准备阶段：构建测试数据
    Delete delete = // 创建一个Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(mock(putConditionClass)) // 设置条件为模拟的Put条件，这是不允许的
            .build(); // 构建Delete对象

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(delete)).isInstanceOf(IllegalArgumentException.class); // 验证调用checker.check(delete)会抛出IllegalArgumentException异常
  }

  @ParameterizedTest // 参数化测试，使用ValueSource提供的类作为参数
  @ValueSource(classes = {DeleteIf.class, DeleteIfExists.class}) // 为参数化测试提供DeleteIf和DeleteIfExists两个类作为参数
  public void checkForDelete_WithAllowedCondition_ShouldCheckCondition( // 测试方法：验证Delete操作允许使用Delete相关的条件并调用条件检查器
      Class<? extends MutationCondition> deleteConditionClass) { // 参数：Delete条件的类类型
    // Arrange // 准备阶段：构建测试数据
    MutationCondition condition = mock(deleteConditionClass); // 创建模拟的Delete条件对象
    Delete delete = // 创建一个Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(condition) // 设置条件为模拟的Delete条件
            .build(); // 构建Delete对象

    // Act Assert // 执行和断言阶段：验证不抛出异常并调用条件检查器
    assertThatCode(() -> checker.check(delete)).doesNotThrowAnyException(); // 验证调用checker.check(delete)不会抛出任何异常
    verify(conditionChecker).check(condition, false); // 验证条件检查器的check方法被调用，参数为condition和false（false表示是Delete操作）
  }

  @Test // 单元测试
  public void // 测试方法：验证Delete操作的条件中包含元数据列时应抛出异常
      checkForDelete_WithConditionThatTargetMetadataColumns_ShouldThrowIllegalArgumentException()
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    MutationCondition condition = // 创建一个条件对象
        ConditionBuilder.deleteIf(ConditionBuilder.column(ANY_COL_1).isNullInt()) // 构建DeleteIf条件，检查ANY_COL_1是否为null
            .and(ConditionBuilder.column(ANY_METADATA_COL_1).isNullText()) // 并且检查元数据列ANY_METADATA_COL_1是否为null，这是不允许的
            .build(); // 构建条件对象
    Delete delete = // 创建一个Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(condition) // 设置条件
            .build(); // 构建Delete对象

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(delete)).isInstanceOf(IllegalArgumentException.class); // 验证调用checker.check(delete)会抛出IllegalArgumentException异常
    verify(metadataManager).getTransactionTableMetadata(delete); // 验证元数据管理器的getTransactionTableMetadata方法被调用
  }

  @Test // 单元测试
  public void // 测试方法：验证Delete操作的条件中不包含元数据列时应调用条件检查器
      checkForDelete_WithConditionThatDoNotTargetMetadataColumns_ShouldCallConditionChecker()
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    MutationCondition condition = // 创建一个条件对象
        ConditionBuilder.deleteIf(ConditionBuilder.column(ANY_COL_1).isNullInt()) // 构建DeleteIf条件，检查ANY_COL_1是否为null
            .and(ConditionBuilder.column(ANY_COL_2).isNullText()) // 并且检查ANY_COL_2是否为null
            .build(); // 构建条件对象
    Delete delete = // 创建一个Delete操作对象
        Delete.newBuilder() // 使用构建器模式创建Delete对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .condition(condition) // 设置条件
            .build(); // 构建Delete对象

    // Act Assert // 执行和断言阶段：验证不抛出异常并调用条件检查器
    assertThatCode(() -> checker.check(delete)).doesNotThrowAnyException(); // 验证调用checker.check(delete)不会抛出任何异常
    verify(metadataManager).getTransactionTableMetadata(delete); // 验证元数据管理器的getTransactionTableMetadata方法被调用
    verify(conditionChecker).check(condition, false); // 验证条件检查器的check方法被调用，参数为condition和false（false表示是Delete操作）
  }

  @Test // 单元测试
  public void checkForGet_WithMetadataColumnsInProjection_ShouldThrowIllegalArgumentException() { // 测试方法：验证Get操作的投影中包含元数据列时应抛出异常
    // Arrange // 准备阶段：构建测试数据
    Get get = // 创建一个Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .projections(ANY_COL_1, ANY_METADATA_COL_1) // 设置投影列，包含元数据列ANY_METADATA_COL_1，这是不允许的
            .build(); // 构建Get对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证抛出异常并检查错误消息
    assertThatThrownBy(() -> checker.check(get, context)) // 验证调用checker.check(get, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为IllegalArgumentException
        .hasMessageContaining("ns.tbl") // 验证错误消息包含完整表名
        .hasMessageContaining(ANY_METADATA_COL_1); // 验证错误消息包含元数据列名
  }

  @Test // 单元测试
  public void checkForGet_WithMetadataColumnsInCondition_ShouldThrowIllegalArgumentException() { // 测试方法：验证Get操作的条件中包含元数据列时应抛出异常
    // Arrange // 准备阶段：构建测试数据
    Get get = // 创建一个Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .where(ConditionBuilder.column(ANY_METADATA_COL_1).isEqualToInt(10)) // 设置where条件，包含元数据列ANY_METADATA_COL_1，这是不允许的
            .build(); // 构建Get对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(get, context)) // 验证调用checker.check(get, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 单元测试
  public void checkForGet_IncludeMetadataEnabled_ShouldNotThrowException() { // 测试方法：验证当启用包含元数据时，Get操作可以包含元数据列而不抛出异常
    // Arrange // 准备阶段：构建测试数据
    checker = // 重新创建checker实例，启用包含元数据功能
        spy(
            new ConsensusCommitOperationChecker(
                metadataManager, virtualTableInfoManager, storageInfoProvider, true)); // 传入true表示启用包含元数据

    Get get = // 创建一个Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .projections(ANY_COL_1, ANY_METADATA_COL_1) // 设置投影列，包含元数据列ANY_METADATA_COL_1
            .where(ConditionBuilder.column(ANY_METADATA_COL_1).isEqualToInt(10)) // 设置where条件，包含元数据列ANY_METADATA_COL_1
            .build(); // 构建Get对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(get, context)).doesNotThrowAnyException(); // 验证调用checker.check(get, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void checkForGet_WithSecondaryIndexInSerializable_ShouldThrowIllegalArgumentException() { // 测试方法：验证在SERIALIZABLE隔离级别下，Get操作使用二级索引时应抛出异常
    // Arrange // 准备阶段：构建测试数据
    TableMetadata metadata = // 创建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata对象
            .addColumn("pk", DataType.INT) // 添加列pk，类型为INT
            .addColumn("idx", DataType.INT) // 添加列idx，类型为INT
            .addPartitionKey("pk") // 设置pk为分区键
            .addSecondaryIndex("idx") // 设置idx为二级索引
            .build(); // 构建TableMetadata对象
    when(tableMetadata.getTableMetadata()).thenReturn(metadata); // 设置表元数据的getTableMetadata方法返回创建的元数据

    Get get = Get.newBuilder().namespace("ns").table("tbl").indexKey(Key.ofInt("idx", 100)).build(); // 创建Get操作对象，使用二级索引idx
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(get, context)) // 验证调用checker.check(get, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 单元测试
  public void checkForGet_WithIndexKeyUsingPartitionKeyInSerializable_ShouldNotThrowException() { // 测试方法：验证在SERIALIZABLE隔离级别下，Get操作使用分区键作为索引键时不抛出异常
    // Arrange // 准备阶段：构建测试数据
    TableMetadata metadata = // 创建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata对象
            .addColumn("pk", DataType.INT) // 添加列pk，类型为INT
            .addColumn("col", DataType.INT) // 添加列col，类型为INT
            .addPartitionKey("pk") // 设置pk为分区键
            .addSecondaryIndex("pk") // 设置pk为二级索引（pk既是分区键也是二级索引）
            .build(); // 构建TableMetadata对象
    when(tableMetadata.getTableMetadata()).thenReturn(metadata); // 设置表元数据的getTableMetadata方法返回创建的元数据

    Get get = Get.newBuilder().namespace("ns").table("tbl").indexKey(Key.ofInt("pk", 100)).build(); // 创建Get操作对象，使用分区键pk作为索引键
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(get, context)).doesNotThrowAnyException(); // 验证调用checker.check(get, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void checkForGet_WithIndexKeyUsingClusteringKeyInSerializable_ShouldNotThrowException() { // 测试方法：验证在SERIALIZABLE隔离级别下，Get操作使用聚簇键作为索引键时不抛出异常
    // Arrange // 准备阶段：构建测试数据
    TableMetadata metadata = // 创建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata对象
            .addColumn("pk", DataType.INT) // 添加列pk，类型为INT
            .addColumn("ck", DataType.INT) // 添加列ck，类型为INT
            .addColumn("col", DataType.INT) // 添加列col，类型为INT
            .addPartitionKey("pk") // 设置pk为分区键
            .addClusteringKey("ck") // 设置ck为聚簇键
            .addSecondaryIndex("ck") // 设置ck为二级索引（ck既是聚簇键也是二级索引）
            .build(); // 构建TableMetadata对象
    when(tableMetadata.getTableMetadata()).thenReturn(metadata); // 设置表元数据的getTableMetadata方法返回创建的元数据

    Get get = Get.newBuilder().namespace("ns").table("tbl").indexKey(Key.ofInt("ck", 100)).build(); // 创建Get操作对象，使用聚簇键ck作为索引键
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(get, context)).doesNotThrowAnyException(); // 验证调用checker.check(get, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void checkForGet_ValidGet_ShouldNotThrowException() { // 测试方法：验证合法的Get操作不抛出异常
    // Arrange // 准备阶段：构建测试数据
    Get get = // 创建一个Get操作对象
        Get.newBuilder() // 使用构建器模式创建Get对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .projections(ANY_COL_1, ANY_COL_2) // 设置投影列，只包含普通列
            .build(); // 构建Get对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(get, context)).doesNotThrowAnyException(); // 验证调用checker.check(get, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void checkForScan_WithMetadataColumnsInProjection_ShouldThrowIllegalArgumentException() { // 测试方法：验证Scan操作的投影中包含元数据列时应抛出异常
    // Arrange // 准备阶段：构建测试数据
    Scan scan = // 创建一个Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .projections(ANY_COL_1, ANY_METADATA_COL_1) // 设置投影列，包含元数据列ANY_METADATA_COL_1，这是不允许的
            .build(); // 构建Scan对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证抛出异常并检查错误消息
    assertThatThrownBy(() -> checker.check(scan, context)) // 验证调用checker.check(scan, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为IllegalArgumentException
        .hasMessageContaining("ns.tbl") // 验证错误消息包含完整表名
        .hasMessageContaining(ANY_METADATA_COL_1); // 验证错误消息包含元数据列名
  }

  @Test // 单元测试
  public void checkForScan_WithMetadataColumnsInCondition_ShouldThrowIllegalArgumentException() { // 测试方法：验证Scan操作的条件中包含元数据列时应抛出异常
    // Arrange // 准备阶段：构建测试数据
    Scan scan = // 创建一个Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .where(ConditionBuilder.column(ANY_METADATA_COL_1).isEqualToInt(10)) // 设置where条件，包含元数据列ANY_METADATA_COL_1，这是不允许的
            .build(); // 构建Scan对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(scan, context)) // 验证调用checker.check(scan, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 单元测试
  public void checkForScan_WithMetadataColumnsInOrdering_ShouldThrowIllegalArgumentException() { // 测试方法：验证Scan操作的排序中包含元数据列时应抛出异常
    // Arrange // 准备阶段：构建测试数据
    Scan scan = // 创建一个Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .orderings(Scan.Ordering.asc(ANY_METADATA_COL_1)) // 设置排序，包含元数据列ANY_METADATA_COL_1，这是不允许的
            .build(); // 构建Scan对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证抛出异常并检查错误消息
    assertThatThrownBy(() -> checker.check(scan, context)) // 验证调用checker.check(scan, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为IllegalArgumentException
        .hasMessageContaining("ns.tbl") // 验证错误消息包含完整表名
        .hasMessageContaining(ANY_METADATA_COL_1); // 验证错误消息包含元数据列名
  }

  @Test // 单元测试
  public void checkForScan_IncludeMetadataEnabled_ShouldNotThrowException() { // 测试方法：验证当启用包含元数据时，Scan操作可以包含元数据列而不抛出异常
    // Arrange // 准备阶段：构建测试数据
    checker = // 重新创建checker实例，启用包含元数据功能
        spy(
            new ConsensusCommitOperationChecker(
                metadataManager, virtualTableInfoManager, storageInfoProvider, true)); // 传入true表示启用包含元数据

    Scan scan = // 创建一个Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1
            .projections(ANY_COL_1, ANY_METADATA_COL_1) // 设置投影列，包含元数据列ANY_METADATA_COL_1
            .where(ConditionBuilder.column(ANY_METADATA_COL_1).isEqualToInt(10)) // 设置where条件，包含元数据列ANY_METADATA_COL_1
            .orderings(Scan.Ordering.asc(ANY_METADATA_COL_1)) // 设置排序，包含元数据列ANY_METADATA_COL_1
            .build(); // 构建Scan对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void checkForScan_WithSecondaryIndexInSerializable_ShouldThrowIllegalArgumentException() { // 测试方法：验证在SERIALIZABLE隔离级别下，Scan操作使用二级索引时应抛出异常
    // Arrange // 准备阶段：构建测试数据
    TableMetadata metadata = // 创建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata对象
            .addColumn("pk", DataType.INT) // 添加列pk，类型为INT
            .addColumn("idx", DataType.INT) // 添加列idx，类型为INT
            .addPartitionKey("pk") // 设置pk为分区键
            .addSecondaryIndex("idx") // 设置idx为二级索引
            .build(); // 构建TableMetadata对象
    when(tableMetadata.getTableMetadata()).thenReturn(metadata); // 设置表元数据的getTableMetadata方法返回创建的元数据

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").indexKey(Key.ofInt("idx", 100)).build(); // 使用二级索引idx
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(scan, context)) // 验证调用checker.check(scan, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 单元测试
  public void checkForScan_WithIndexKeyUsingPartitionKeyInSerializable_ShouldNotThrowException() { // 测试方法：验证在SERIALIZABLE隔离级别下，Scan操作使用分区键作为索引键时不抛出异常
    // Arrange // 准备阶段：构建测试数据
    TableMetadata metadata = // 创建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata对象
            .addColumn("pk", DataType.INT) // 添加列pk，类型为INT
            .addColumn("col", DataType.INT) // 添加列col，类型为INT
            .addPartitionKey("pk") // 设置pk为分区键
            .addSecondaryIndex("pk") // 设置pk为二级索引（pk既是分区键也是二级索引）
            .build(); // 构建TableMetadata对象
    when(tableMetadata.getTableMetadata()).thenReturn(metadata); // 设置表元数据的getTableMetadata方法返回创建的元数据

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").indexKey(Key.ofInt("pk", 100)).build(); // 使用分区键pk作为索引键
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void checkForScan_WithIndexKeyUsingClusteringKeyInSerializable_ShouldNotThrowException() { // 测试方法：验证在SERIALIZABLE隔离级别下，Scan操作使用聚簇键作为索引键时不抛出异常
    // Arrange // 准备阶段：构建测试数据
    TableMetadata metadata = // 创建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata对象
            .addColumn("pk", DataType.INT) // 添加列pk，类型为INT
            .addColumn("ck", DataType.INT) // 添加列ck，类型为INT
            .addColumn("col", DataType.INT) // 添加列col，类型为INT
            .addPartitionKey("pk") // 设置pk为分区键
            .addClusteringKey("ck") // 设置ck为聚簇键
            .addSecondaryIndex("ck") // 设置ck为二级索引（ck既是聚簇键也是二级索引）
            .build(); // 构建TableMetadata对象
    when(tableMetadata.getTableMetadata()).thenReturn(metadata); // 设置表元数据的getTableMetadata方法返回创建的元数据

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").indexKey(Key.ofInt("ck", 100)).build(); // 使用聚簇键ck作为索引键
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证在SERIALIZABLE隔离级别下，ScanAll操作对索引列进行条件过滤时应抛出异常
      checkForScan_ScanAllWithConditionOnIndexedColumnInSerializable_ShouldThrowIllegalArgumentException() {
    // Arrange // 准备阶段：构建测试数据
    Set<String> secondaryIndexNames = new LinkedHashSet<>(Collections.singletonList("idx_col")); // 创建包含二级索引列名的集合
    when(tableMetadata.getSecondaryIndexNames()).thenReturn(secondaryIndexNames); // 设置表元数据的getSecondaryIndexNames方法返回二级索引列名集合

    // Mock the underlying TableMetadata // 模拟底层表元数据
    TableMetadata mockTableMetadata = mock(TableMetadata.class); // 创建模拟的表元数据对象
    when(tableMetadata.getTableMetadata()).thenReturn(mockTableMetadata); // 设置表元数据的getTableMetadata方法返回模拟的表元数据
    when(mockTableMetadata.getPartitionKeyNames()).thenReturn(new LinkedHashSet<>()); // 设置模拟表元数据的getPartitionKeyNames方法返回空集合
    when(mockTableMetadata.getClusteringKeyNames()).thenReturn(new LinkedHashSet<>()); // 设置模拟表元数据的getClusteringKeyNames方法返回空集合

    Scan scan = // 创建ScanAll操作对象
        ScanAll.newBuilder() // 使用构建器模式创建ScanAll对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 设置为全表扫描
            .where(ConditionBuilder.column("idx_col").isEqualToInt(100)) // 设置where条件，对索引列idx_col进行过滤
            .build(); // 构建ScanAll对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(scan, context)) // 验证调用checker.check(scan, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 单元测试
  public void // 测试方法：验证在SERIALIZABLE隔离级别下，ScanAll操作对非索引列进行条件过滤时不抛出异常
      checkForScan_ScanAllWithConditionOnNonIndexedColumnInSerializable_ShouldNotThrowException() {
    // Arrange // 准备阶段：构建测试数据
    Set<String> secondaryIndexNames = new LinkedHashSet<>(Collections.singletonList("idx_col")); // 创建包含二级索引列名的集合
    when(tableMetadata.getSecondaryIndexNames()).thenReturn(secondaryIndexNames); // 设置表元数据的getSecondaryIndexNames方法返回二级索引列名集合

    // Mock the underlying TableMetadata // 模拟底层表元数据
    TableMetadata mockTableMetadata = mock(TableMetadata.class); // 创建模拟的表元数据对象
    when(tableMetadata.getTableMetadata()).thenReturn(mockTableMetadata); // 设置表元数据的getTableMetadata方法返回模拟的表元数据
    when(mockTableMetadata.getPartitionKeyNames()).thenReturn(new LinkedHashSet<>()); // 设置模拟表元数据的getPartitionKeyNames方法返回空集合
    when(mockTableMetadata.getClusteringKeyNames()).thenReturn(new LinkedHashSet<>()); // 设置模拟表元数据的getClusteringKeyNames方法返回空集合

    Scan scan = // 创建ScanAll操作对象
        ScanAll.newBuilder() // 使用构建器模式创建ScanAll对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 设置为全表扫描
            .where(ConditionBuilder.column("non_idx_col").isEqualToInt(100)) // 设置where条件，对非索引列non_idx_col进行过滤
            .build(); // 构建ScanAll对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证在SERIALIZABLE隔离级别下，ScanAll操作对既是索引列又是分区键的列进行条件过滤时不抛出异常
      checkForScan_ScanAllWithConditionOnIndexedPartitionKeyColumnInSerializable_ShouldNotThrowException() {
    // Arrange // 准备阶段：构建测试数据
    Set<String> secondaryIndexNames = new LinkedHashSet<>(Collections.singletonList("idx_col")); // 创建包含二级索引列名的集合
    when(tableMetadata.getSecondaryIndexNames()).thenReturn(secondaryIndexNames); // 设置表元数据的getSecondaryIndexNames方法返回二级索引列名集合

    // Mock the underlying TableMetadata - indexed column is also a partition key // 模拟底层表元数据 - 索引列同时也是分区键
    TableMetadata mockTableMetadata = mock(TableMetadata.class); // 创建模拟的表元数据对象
    when(tableMetadata.getTableMetadata()).thenReturn(mockTableMetadata); // 设置表元数据的getTableMetadata方法返回模拟的表元数据
    LinkedHashSet<String> partitionKeys = new LinkedHashSet<>(); // 创建分区键集合
    partitionKeys.add("idx_col"); // 添加idx_col到分区键集合
    when(mockTableMetadata.getPartitionKeyNames()).thenReturn(partitionKeys); // 设置模拟表元数据的getPartitionKeyNames方法返回包含idx_col的集合
    when(mockTableMetadata.getClusteringKeyNames()).thenReturn(new LinkedHashSet<>()); // 设置模拟表元数据的getClusteringKeyNames方法返回空集合

    Scan scan = // 创建ScanAll操作对象
        ScanAll.newBuilder() // 使用构建器模式创建ScanAll对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 设置为全表扫描
            .where(ConditionBuilder.column("idx_col").isEqualToInt(100)) // 设置where条件，对既是索引列又是分区键的idx_col进行过滤
            .build(); // 构建ScanAll对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证在SERIALIZABLE隔离级别下，ScanAll操作对既是索引列又是聚簇键的列进行条件过滤时不抛出异常
      checkForScan_ScanAllWithConditionOnIndexedClusteringKeyColumnInSerializable_ShouldNotThrowException() {
    // Arrange // 准备阶段：构建测试数据
    Set<String> secondaryIndexNames = new LinkedHashSet<>(Collections.singletonList("idx_col")); // 创建包含二级索引列名的集合
    when(tableMetadata.getSecondaryIndexNames()).thenReturn(secondaryIndexNames); // 设置表元数据的getSecondaryIndexNames方法返回二级索引列名集合

    // Mock the underlying TableMetadata - indexed column is also a clustering key // 模拟底层表元数据 - 索引列同时也是聚簇键
    TableMetadata mockTableMetadata = mock(TableMetadata.class); // 创建模拟的表元数据对象
    when(tableMetadata.getTableMetadata()).thenReturn(mockTableMetadata); // 设置表元数据的getTableMetadata方法返回模拟的表元数据
    when(mockTableMetadata.getPartitionKeyNames()).thenReturn(new LinkedHashSet<>()); // 设置模拟表元数据的getPartitionKeyNames方法返回空集合
    LinkedHashSet<String> clusteringKeys = new LinkedHashSet<>(); // 创建聚簇键集合
    clusteringKeys.add("idx_col"); // 添加idx_col到聚簇键集合
    when(mockTableMetadata.getClusteringKeyNames()).thenReturn(clusteringKeys); // 设置模拟表元数据的getClusteringKeyNames方法返回包含idx_col的集合

    Scan scan = // 创建ScanAll操作对象
        ScanAll.newBuilder() // 使用构建器模式创建ScanAll对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .all() // 设置为全表扫描
            .where(ConditionBuilder.column("idx_col").isEqualToInt(100)) // 设置where条件，对既是索引列又是聚簇键的idx_col进行过滤
            .build(); // 构建ScanAll对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证在SERIALIZABLE隔离级别下，常规Scan操作对索引列进行条件过滤时不抛出异常（因为有分区键）
      checkForScan_RegularScanWithConditionOnIndexedColumnInSerializable_ShouldNotThrowException() {
    // Arrange // 准备阶段：构建测试数据
    TableMetadata metadata = // 创建表元数据对象
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata对象
            .addColumn("pk", DataType.INT) // 添加列pk，类型为INT
            .addColumn("idx_col", DataType.INT) // 添加列idx_col，类型为INT
            .addPartitionKey("pk") // 设置pk为分区键
            .addSecondaryIndex("idx_col") // 设置idx_col为二级索引
            .build(); // 构建TableMetadata对象
    Set<String> secondaryIndexNames = new LinkedHashSet<>(Collections.singletonList("idx_col")); // 创建包含二级索引列名的集合
    when(tableMetadata.getTableMetadata()).thenReturn(metadata); // 设置表元数据的getTableMetadata方法返回创建的元数据
    when(tableMetadata.getSecondaryIndexNames()).thenReturn(secondaryIndexNames); // 设置表元数据的getSecondaryIndexNames方法返回二级索引列名集合

    Scan scan = // 创建Scan操作对象
        Scan.newBuilder() // 使用构建器模式创建Scan对象
            .namespace("ns") // 设置命名空间为"ns"
            .table("tbl") // 设置表名为"tbl"
            .partitionKey(Key.ofInt("pk", 1)) // 设置分区键为pk=1（有分区键，所以不会触发异常）
            .where(ConditionBuilder.column("idx_col").isEqualToInt(100)) // 设置where条件，对索引列idx_col进行过滤
            .build(); // 构建Scan对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SERIALIZABLE, false, false); // 设置事务ID为"txId"，隔离级别为SERIALIZABLE

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证Get操作在虚拟表上但不保证一致性读时应抛出异常
      checkForGet_ForVirtualTableButConsistentReadsNotGuaranteed_ShouldThrowIllegalArgumentException()
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Get对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(get)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, false); // 创建JDBC存储信息，原子性单元为STORAGE级别，不保证一致性读（false）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(get, context)) // 验证调用checker.check(get, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 单元测试
  public void checkForGet_ForVirtualTableAndConsistentReadsGuaranteed_ShouldNotThrowException() // 测试方法：验证Get操作在虚拟表上且保证一致性读时不抛出异常
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Get对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(get)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，原子性单元为STORAGE级别，保证一致性读（true）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(get, context)).doesNotThrowAnyException(); // 验证调用checker.check(get, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证Scan操作在虚拟表上但不保证一致性读时应抛出异常
      checkForScan_ForVirtualTableButConsistentReadsNotGuaranteed_ShouldThrowIllegalArgumentException()
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Scan对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(scan)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, false); // 创建JDBC存储信息，原子性单元为STORAGE级别，不保证一致性读（false）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(scan, context)) // 验证调用checker.check(scan, context)会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 单元测试
  public void checkForScan_ForVirtualTableAndConsistentReadsGuaranteed_ShouldNotThrowException() // 测试方法：验证Scan操作在虚拟表上且保证一致性读时不抛出异常
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Scan scan = // 创建Scan操作对象
        Scan.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Scan对象
    TransactionContext context = // 创建事务上下文对象
        new TransactionContext("txId", null, Isolation.SNAPSHOT, false, false); // 设置事务ID为"txId"，隔离级别为SNAPSHOT

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(scan)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，原子性单元为STORAGE级别，保证一致性读（true）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(scan, context)).doesNotThrowAnyException(); // 验证调用checker.check(scan, context)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证Put操作在虚拟表上但不保证一致性读时应抛出异常
      checkForPut_ForVirtualTableButConsistentReadsNotGuaranteed_ShouldThrowIllegalArgumentException()
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Put put = // 创建Put操作对象
        Put.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Put对象

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(put)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, false); // 创建JDBC存储信息，原子性单元为STORAGE级别，不保证一致性读（false）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(put)).isInstanceOf(IllegalArgumentException.class); // 验证调用checker.check(put)会抛出IllegalArgumentException异常
  }

  @Test // 单元测试
  public void checkForPut_ForVirtualTableAndConsistentReadsGuaranteed_ShouldNotThrowException() // 测试方法：验证Put操作在虚拟表上且保证一致性读时不抛出异常
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Put put = // 创建Put操作对象
        Put.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Put对象

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(put)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，原子性单元为STORAGE级别，保证一致性读（true）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(put)).doesNotThrowAnyException(); // 验证调用checker.check(put)不会抛出任何异常
  }

  @Test // 单元测试
  public void // 测试方法：验证Delete操作在虚拟表上但不保证一致性读时应抛出异常
      checkForDelete_ForVirtualTableButConsistentReadsNotGuaranteed_ShouldThrowIllegalArgumentException()
          throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Delete对象

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(delete)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, false); // 创建JDBC存储信息，原子性单元为STORAGE级别，不保证一致性读（false）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证抛出异常
    assertThatThrownBy(() -> checker.check(delete)).isInstanceOf(IllegalArgumentException.class); // 验证调用checker.check(delete)会抛出IllegalArgumentException异常
  }

  @Test // 单元测试
  public void checkForDelete_ForVirtualTableAndConsistentReadsGuaranteed_ShouldNotThrowException() // 测试方法：验证Delete操作在虚拟表上且保证一致性读时不抛出异常
      throws ExecutionException { // 可能抛出ExecutionException异常
    // Arrange // 准备阶段：构建测试数据
    Delete delete = // 创建Delete操作对象
        Delete.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofInt("pk", 1)).build(); // 使用构建器模式创建Delete对象

    VirtualTableInfo virtualTableInfo = mock(VirtualTableInfo.class); // 创建模拟的虚拟表信息对象
    when(virtualTableInfoManager.getVirtualTableInfo(delete)).thenReturn(virtualTableInfo); // 设置虚拟表信息管理器的getVirtualTableInfo方法返回模拟的虚拟表信息

    StorageInfo storageInfo = // 创建存储信息对象
        new StorageInfoImpl("jdbc", MutationAtomicityUnit.STORAGE, Integer.MAX_VALUE, true); // 创建JDBC存储信息，原子性单元为STORAGE级别，保证一致性读（true）
    when(storageInfoProvider.getStorageInfo("ns")).thenReturn(storageInfo); // 设置存储信息提供者的getStorageInfo方法返回创建的存储信息

    // Act Assert // 执行和断言阶段：验证不抛出异常
    assertThatCode(() -> checker.check(delete)).doesNotThrowAnyException(); // 验证调用checker.check(delete)不会抛出任何异常
  }
}