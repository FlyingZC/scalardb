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

import static com.scalar.db.api.ConditionBuilder.column;
import static com.scalar.db.api.ConditionSetBuilder.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.scalar.db.api.Consistency;
import com.scalar.db.api.Get;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanAll;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

public class ConsensusCommitUtilsTest { // 共识提交工具类的测试类，用于验证ConsensusCommitUtils中各种工具方法的正确性，包括事务表元数据构建、条件转换、版本管理等功能

  @Test
  public void
      buildTransactionTableMetadata_tableMetadataGiven_shouldCreateTransactionTableProperly() { // 测试方法：验证当给定普通表元数据时，buildTransactionTableMetadata方法能够正确创建包含事务元数据列的事务表元数据
    // Arrange // 准备测试数据，定义账户表的列结构
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量，作为分区键
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量，作为聚类键
    final String BALANCE = "balance"; // 定义余额列名常量，作为普通列

    TableMetadata tableMetadata = // 创建普通表的元数据对象，包含三个INT类型列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为INT
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    TableMetadata expected = // 创建期望的事务表元数据对象，包含原始列和所有事务元数据列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 保留原始账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 保留原始账户类型列
            .addColumn(BALANCE, DataType.INT) // 保留原始余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列，TEXT类型，用于标识事务
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列，INT类型，表示事务状态
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列，INT类型，用于乐观并发控制
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列，BIGINT类型，记录事务准备阶段的时间
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列，BIGINT类型，记录事务提交的时间
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列，用于存储修改前的值
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建期望的表元数据对象

    // Act // 调用被测试方法，构建实际的事务表元数据
    TableMetadata actual = ConsensusCommitUtils.buildTransactionTableMetadata(tableMetadata); // 使用ConsensusCommitUtils工具类将普通表元数据转换为事务表元数据

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actual).isEqualTo(expected); // 使用AssertJ断言验证实际构建的事务表元数据与期望的完全一致
  }

  @Test
  public void
      buildTransactionTableMetadata_tableMetadataThatHasTransactionMetaColumnGiven_shouldThrowIllegalArgumentException() { // 测试方法：验证当给定的表元数据已经包含事务元数据列时，buildTransactionTableMetadata方法应该抛出IllegalArgumentException异常
    // Arrange // 准备测试数据，创建一个已经包含事务元数据列的表元数据

    // Act Assert // 执行并断言，验证方法抛出预期的异常
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出异常
            () ->
                ConsensusCommitUtils.buildTransactionTableMetadata( // 调用buildTransactionTableMetadata方法
                    TableMetadata.newBuilder()
                        .addColumn("col1", DataType.INT) // 添加第一列
                        .addColumn("col2", DataType.INT) // 添加第二列
                        .addColumn(Attribute.ID, DataType.TEXT) // 添加事务元数据列ID，这会导致异常
                        .addPartitionKey("col1") // 指定分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void
      buildTransactionTableMetadata_tableMetadataThatHasNonPrimaryKeyColumnWithBeforePrefixGiven_shouldThrowIllegalArgumentException() { // 测试方法：验证当给定的表元数据包含带有"before_"前缀的非主键列时，buildTransactionTableMetadata方法应该抛出IllegalArgumentException异常
    // Arrange // 准备测试数据，创建一个包含带有"before_"前缀的非主键列的表元数据

    // Act Assert // 执行并断言，验证方法抛出预期的异常
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出异常
            () ->
                ConsensusCommitUtils.buildTransactionTableMetadata( // 调用buildTransactionTableMetadata方法
                    TableMetadata.newBuilder()
                        .addColumn("col1", DataType.INT) // 添加第一列
                        .addColumn("col2", DataType.INT) // 添加第二列
                        .addColumn(
                            Attribute.BEFORE_PREFIX + "col2",
                            DataType.INT) // 添加带有"before_"前缀的非主键列，这会导致异常
                        .addPartitionKey("col1") // 指定分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void
      buildTransactionMetadataTableMetadata_tableMetadataGiven_shouldCreateTransactionMetadataTableProperly() { // 测试方法：验证当给定普通表元数据时，buildTransactionMetadataTableMetadata方法能够正确创建事务元数据表的元数据
    // Arrange // 准备测试数据，定义账户表的列结构
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量，作为分区键
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量，作为聚类键
    final String BALANCE = "balance"; // 定义余额列名常量，作为普通列

    TableMetadata tableMetadata = // 创建普通表的元数据对象，包含三个INT类型列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为INT
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为INT
            .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为INT
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    TableMetadata expected = // 创建期望的事务元数据表的元数据对象，包含所有事务元数据列及其前像列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 保留原始账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 保留原始账户类型列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + Attribute.ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_PREFIX + Attribute.STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_PREFIX + Attribute.VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREFIX + Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_PREFIX + Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建期望的表元数据对象

    // Act // 调用被测试方法，构建实际的事务元数据表元数据
    TableMetadata actual =
        ConsensusCommitUtils.buildTransactionMetadataTableMetadata(tableMetadata); // 使用ConsensusCommitUtils工具类将普通表元数据转换为事务元数据表元数据

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actual).isEqualTo(expected); // 使用AssertJ断言验证实际构建的事务元数据表元数据与期望的完全一致
  }

  @Test
  public void
      buildTransactionMetadataTableMetadata_tableMetadataThatHasTransactionMetaColumnGiven_shouldThrowIllegalArgumentException() { // 测试方法：验证当给定的表元数据已经包含事务元数据列时，buildTransactionMetadataTableMetadata方法应该抛出IllegalArgumentException异常
    // Arrange // 准备测试数据，创建一个已经包含事务元数据列的表元数据

    // Act Assert // 执行并断言，验证方法抛出预期的异常
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出异常
            () ->
                ConsensusCommitUtils.buildTransactionMetadataTableMetadata( // 调用buildTransactionMetadataTableMetadata方法
                    TableMetadata.newBuilder()
                        .addColumn("col1", DataType.INT) // 添加第一列
                        .addColumn("col2", DataType.INT) // 添加第二列
                        .addColumn(Attribute.ID, DataType.TEXT) // 添加事务元数据列ID，这会导致异常
                        .addPartitionKey("col1") // 指定分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void
      buildTransactionMetadataTableMetadata_tableMetadataThatHasNonPrimaryKeyColumnWithBeforePrefixGiven_shouldThrowIllegalArgumentException() { // 测试方法：验证当给定的表元数据包含带有"before_"前缀的非主键列时，buildTransactionMetadataTableMetadata方法应该抛出IllegalArgumentException异常
    // Arrange // 准备测试数据，创建一个包含带有"before_"前缀的非主键列的表元数据

    // Act Assert // 执行并断言，验证方法抛出预期的异常
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出异常
            () ->
                ConsensusCommitUtils.buildTransactionMetadataTableMetadata( // 调用buildTransactionMetadataTableMetadata方法
                    TableMetadata.newBuilder()
                        .addColumn("col1", DataType.INT) // 添加第一列
                        .addColumn("col2", DataType.INT) // 添加第二列
                        .addColumn(
                            Attribute.BEFORE_PREFIX + "col2",
                            DataType.INT) // 添加带有"before_"前缀的非主键列，这会导致异常
                        .addPartitionKey("col1") // 指定分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void getBeforeImageColumnName_tableMetadataGiven_shouldCreateTransactionalTableProperly() { // 测试方法：验证getBeforeImageColumnName方法能够正确生成前像列的列名
    // Arrange // 准备测试数据，定义账户表的列结构
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量，作为分区键
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量，作为聚类键
    final String BALANCE = "balance"; // 定义余额列名常量，作为普通列

    TableMetadata tableMetadata = // 创建普通表的元数据对象
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    String expectedBeforeColumnName = Attribute.BEFORE_PREFIX + BALANCE; // 期望的前像列名，由"before_"前缀和原始列名组成

    // Act // 调用被测试方法，获取实际的前像列名
    String actualBeforeColumnName =
        ConsensusCommitUtils.getBeforeImageColumnName(BALANCE, tableMetadata); // 使用ConsensusCommitUtils工具类生成余额列的前像列名

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actualBeforeColumnName).isEqualTo(expectedBeforeColumnName); // 使用AssertJ断言验证实际生成的前像列名与期望的完全一致
  }

  @Test
  public void
      getBeforeImageColumnName_tableMetadataThatHasTransactionMetaColumnGiven_shouldThrowIllegalArgumentException() { // 测试方法：验证当尝试为事务元数据列生成前像列名时，getBeforeImageColumnName方法应该抛出IllegalArgumentException异常
    // Arrange // 准备测试数据，创建一个简单的表元数据
    TableMetadata tableMetadata =
        TableMetadata.newBuilder().addPartitionKey("c1").addColumn("c1", DataType.TEXT).build(); // 创建包含一个分区键的表元数据

    // Act Assert // 执行并断言，验证方法抛出预期的异常
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出异常
            () -> ConsensusCommitUtils.getBeforeImageColumnName(Attribute.ID, tableMetadata)) // 尝试为事务ID列生成前像列名，这会导致异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void
      getBeforeImageColumnName_tableMetadataThatHasNonPrimaryKeyColumnWithBeforePrefixGiven_shouldThrowIllegalArgumentException() { // 测试方法：验证当给定的表元数据包含带有"before_"前缀的非主键列时，getBeforeImageColumnName方法应该抛出IllegalArgumentException异常
    // Arrange // 准备测试数据，创建一个包含带有"before_"前缀的非主键列的表元数据

    // Act Assert // 执行并断言，验证方法抛出预期的异常
    assertThatThrownBy( // 使用AssertJ的断言方法验证抛出异常
            () ->
                ConsensusCommitUtils.getBeforeImageColumnName( // 调用getBeforeImageColumnName方法
                    "col2", // 为col2列生成前像列名
                    TableMetadata.newBuilder()
                        .addColumn("col1", DataType.INT) // 添加第一列
                        .addColumn("col2", DataType.INT) // 添加第二列
                        .addColumn(
                            Attribute.BEFORE_PREFIX + "col2",
                            DataType.INT) // 添加带有"before_"前缀的非主键列，这会导致异常
                        .addPartitionKey("col1") // 指定分区键
                        .build())) // 构建表元数据
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void isTransactionTableMetadata_properTransactionTableMetadataGiven_shouldReturnTrue() { // 测试方法：验证当给定正确的事务表元数据时，isTransactionTableMetadata方法应该返回true
    // Arrange // 准备测试数据，创建一个完整的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata metadata = // 创建事务表的元数据对象，包含所有必要的事务元数据列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act // 调用被测试方法，判断是否为事务表元数据
    boolean actual = ConsensusCommitUtils.isTransactionTableMetadata(metadata); // 使用ConsensusCommitUtils工具类判断给定的元数据是否为事务表元数据

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actual).isTrue(); // 使用AssertJ断言验证判断结果为true
  }

  @Test
  public void
      isTransactionTableMetadata_TransactionTableMetadataWithoutMetaColumnGiven_shouldReturnFalse() { // 测试方法：验证当给定缺少事务元数据列的事务表元数据时，isTransactionTableMetadata方法应该返回false
    // Arrange // 准备测试数据，创建一个缺少事务ID列的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量
    // the 'Attribute.ID' column is missing // 注释说明缺少事务ID列
    TableMetadata metadata = // 创建缺少事务ID列的事务表元数据
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act // 调用被测试方法，判断是否为事务表元数据
    boolean actual = ConsensusCommitUtils.isTransactionTableMetadata(metadata); // 使用ConsensusCommitUtils工具类判断给定的元数据是否为事务表元数据

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actual).isFalse(); // 使用AssertJ断言验证判断结果为false
  }

  @Test
  public void
      isTransactionTableMetadata_TransactionTableMetadataWithoutProperAfterColumnGiven_shouldReturnFalse() { // 测试方法：验证当给定的事务表元数据存在前像列但缺少对应的后像列时，isTransactionTableMetadata方法应该返回false
    // Arrange // 准备测试数据，创建一个存在前像列但缺少对应后像列的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String FOO = "foo"; // 定义foo列名常量

    // the 'before_foo' column exists but the 'foo' column is missing // 注释说明存在before_foo列但缺少foo列
    TableMetadata metadata = // 创建存在前像列但缺少后像列的事务表元数据
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(Attribute.BEFORE_PREFIX + FOO, DataType.TEXT) // 添加foo列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act // 调用被测试方法，判断是否为事务表元数据
    boolean actual = ConsensusCommitUtils.isTransactionTableMetadata(metadata); // 使用ConsensusCommitUtils工具类判断给定的元数据是否为事务表元数据

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actual).isFalse(); // 使用AssertJ断言验证判断结果为false
  }

  @Test
  public void
      isTransactionTableMetadata_TransactionTableMetadataWithoutProperBeforeColumnGiven_shouldReturnFalse() { // 测试方法：验证当给定的事务表元数据存在后像列但缺少对应的前像列时，isTransactionTableMetadata方法应该返回false
    // Arrange // 准备测试数据，创建一个存在后像列但缺少前像列的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    // the 'balance' column exists but the 'before_balance' column is missing // 注释说明存在balance列但缺少before_balance列
    TableMetadata metadata = // 创建存在后像列但缺少前像列的事务表元数据
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act // 调用被测试方法，判断是否为事务表元数据
    boolean actual = ConsensusCommitUtils.isTransactionTableMetadata(metadata); // 使用ConsensusCommitUtils工具类判断给定的元数据是否为事务表元数据

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actual).isFalse(); // 使用AssertJ断言验证判断结果为false
  }

  @Test
  public void
      removeTransactionMetaColumns_TransactionTableMetadataWithoutProperBeforeColumnGiven_shouldReturnFalse() { // 测试方法：验证removeTransactionMetaColumns方法能够正确从事务表元数据中移除所有事务元数据列，返回原始表的元数据
    // Arrange // 准备测试数据，创建一个完整的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata metadata = // 创建事务表的元数据对象，包含所有事务元数据列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act // 调用被测试方法，从事务表元数据中移除所有事务元数据列
    TableMetadata actual = ConsensusCommitUtils.removeTransactionMetaColumns(metadata); // 使用ConsensusCommitUtils工具类从事务表元数据中移除所有事务元数据列

    // Assert // 验证实际结果与期望结果是否一致
    assertThat(actual) // 使用AssertJ断言验证移除事务元数据列后的结果
        .isEqualTo( // 与期望的结果进行比较
            TableMetadata.newBuilder()
                .addColumn(ACCOUNT_ID, DataType.INT) // 期望只包含账户ID列
                .addColumn(ACCOUNT_TYPE, DataType.INT) // 期望只包含账户类型列
                .addColumn(BALANCE, DataType.INT) // 期望只包含余额列
                .addPartitionKey(ACCOUNT_ID) // 期望指定账户ID为分区键
                .addClusteringKey(ACCOUNT_TYPE) // 期望指定账户类型为聚类键
                .build()); // 构建期望的表元数据对象
  }

  @Test
  public void isTransactionMetaColumn_TableMetadataGiven_shouldReturnProperResult() { // 测试方法：验证isTransactionMetaColumn方法能够正确判断给定的列名是否为事务元数据列
    // Arrange // 准备测试数据，创建一个完整的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata metadata = // 创建事务表的元数据对象，包含所有事务元数据列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act Assert // 执行并断言，验证各个列是否被正确识别为事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(ACCOUNT_ID, metadata)).isFalse(); // 验证账户ID列不是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(ACCOUNT_TYPE, metadata)).isFalse(); // 验证账户类型列不是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(BALANCE, metadata)).isFalse(); // 验证余额列不是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.ID, metadata)).isTrue(); // 验证事务ID列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.STATE, metadata)).isTrue(); // 验证事务状态列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.VERSION, metadata)).isTrue(); // 验证事务版本列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.PREPARED_AT, metadata))
        .isTrue(); // 验证准备时间戳列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.COMMITTED_AT, metadata))
        .isTrue(); // 验证提交时间戳列是事务元数据列
    assertThat(
            ConsensusCommitUtils.isTransactionMetaColumn(
                Attribute.BEFORE_PREFIX + BALANCE, metadata)) // 验证余额列的前像列是事务元数据列
        .isTrue();
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_ID, metadata))
        .isTrue(); // 验证事务ID的前像列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_STATE, metadata))
        .isTrue(); // 验证事务状态的前像列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_VERSION, metadata))
        .isTrue(); // 验证事务版本的前像列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_PREPARED_AT, metadata))
        .isTrue(); // 验证准备时间戳的前像列是事务元数据列
    assertThat(
            ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_COMMITTED_AT, metadata)) // 验证提交时间戳的前像列是事务元数据列
        .isTrue();
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn("aaa", metadata)).isFalse(); // 验证不存在的列不是事务元数据列
  }

  @Test
  public void isTransactionMetaColumn_ResultGiven_shouldReturnProperResult() { // 测试方法：验证isTransactionMetaColumn方法能够正确判断给定的列名是否为事务元数据列（测试方法名与上一个相同，可能是重复测试）
    // Arrange // 准备测试数据，创建一个完整的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata metadata = // 创建事务表的元数据对象，包含所有事务元数据列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act Assert // 执行并断言，验证各个列是否被正确识别为事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(ACCOUNT_ID, metadata)).isFalse(); // 验证账户ID列不是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(ACCOUNT_TYPE, metadata)).isFalse(); // 验证账户类型列不是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(BALANCE, metadata)).isFalse(); // 验证余额列不是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.ID, metadata)).isTrue(); // 验证事务ID列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.STATE, metadata)).isTrue(); // 验证事务状态列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.VERSION, metadata)).isTrue(); // 验证事务版本列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.PREPARED_AT, metadata))
        .isTrue(); // 验证准备时间戳列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.COMMITTED_AT, metadata))
        .isTrue(); // 验证提交时间戳列是事务元数据列
    assertThat(
            ConsensusCommitUtils.isTransactionMetaColumn(
                Attribute.BEFORE_PREFIX + BALANCE, metadata)) // 验证余额列的前像列是事务元数据列
        .isTrue();
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_ID, metadata))
        .isTrue(); // 验证事务ID的前像列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_STATE, metadata))
        .isTrue(); // 验证事务状态的前像列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_VERSION, metadata))
        .isTrue(); // 验证事务版本的前像列是事务元数据列
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_PREPARED_AT, metadata))
        .isTrue(); // 验证准备时间戳的前像列是事务元数据列
    assertThat(
            ConsensusCommitUtils.isTransactionMetaColumn(Attribute.BEFORE_COMMITTED_AT, metadata)) // 验证提交时间戳的前像列是事务元数据列
        .isTrue();
    assertThat(ConsensusCommitUtils.isTransactionMetaColumn("aaa", metadata)).isFalse(); // 验证不存在的列不是事务元数据列
  }

  @Test
  public void isBeforeImageColumn_ResultGiven_shouldReturnProperResult() { // 测试方法：验证isBeforeImageColumn方法能够正确判断给定的列名是否为前像列
    // Arrange // 准备测试数据，创建一个完整的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata metadata = // 创建事务表的元数据对象，包含所有事务元数据列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act Assert // 执行并断言，验证各个列是否被正确识别为前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(ACCOUNT_ID, metadata)).isFalse(); // 验证账户ID列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(ACCOUNT_TYPE, metadata)).isFalse(); // 验证账户类型列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(BALANCE, metadata)).isFalse(); // 验证余额列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.ID, metadata)).isFalse(); // 验证事务ID列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.STATE, metadata)).isFalse(); // 验证事务状态列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.VERSION, metadata)).isFalse(); // 验证事务版本列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.PREPARED_AT, metadata)).isFalse(); // 验证准备时间戳列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.COMMITTED_AT, metadata))
        .isFalse(); // 验证提交时间戳列不是前像列
    assertThat(
            ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_PREFIX + BALANCE, metadata)) // 验证余额列的前像列是前像列
        .isTrue();
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_ID, metadata)).isTrue(); // 验证事务ID的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_STATE, metadata)).isTrue(); // 验证事务状态的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_VERSION, metadata))
        .isTrue(); // 验证事务版本的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_PREPARED_AT, metadata))
        .isTrue(); // 验证准备时间戳的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_COMMITTED_AT, metadata))
        .isTrue(); // 验证提交时间戳的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn("aaa", metadata)).isFalse(); // 验证不存在的列不是前像列
  }

  @Test
  public void
      isBeforeImageColumn_PartitionKeyAndClusteringKeyWithBeforePrefixGiven_shouldReturnProperResult() { // 测试方法：验证当分区键和聚类键带有"before_"前缀时，isBeforeImageColumn方法能够正确判断这些列不是前像列（因为它们是主键，不应该有前像版本）
    // Arrange // 准备测试数据，创建一个包含带有"before_"前缀的主键列的事务表元数据
    TableMetadata metadata = // 创建包含带有"before_"前缀的主键列的事务表元数据
        TableMetadata.newBuilder()
            .addColumn("partitionKey", DataType.INT) // 添加分区键列
            .addColumn("before_partitionKey", DataType.INT) // 添加带有"before_"前缀的分区键列
            .addColumn("clusteringKey", DataType.INT) // 添加聚类键列
            .addColumn("before_clusteringKey", DataType.INT) // 添加带有"before_"前缀的聚类键列
            .addColumn("col", DataType.INT) // 添加普通列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + "col", DataType.INT) // 添加普通列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey("partitionKey") // 指定分区键
            .addPartitionKey("before_partitionKey") // 指定带有"before_"前缀的列也为分区键（这可能是为了测试特殊情况）
            .addClusteringKey("clusteringKey") // 指定聚类键
            .addClusteringKey("before_clusteringKey") // 指定带有"before_"前缀的列也为聚类键（这可能是为了测试特殊情况）
            .build(); // 构建表元数据对象

    // Act Assert // 执行并断言，验证各个列是否被正确识别为前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn("partitionKey", metadata)).isFalse(); // 验证分区键列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn("before_partitionKey", metadata)).isFalse(); // 验证带有"before_"前缀的分区键列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn("clusteringKey", metadata)).isFalse(); // 验证聚类键列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn("before_clusteringKey", metadata))
        .isFalse(); // 验证带有"before_"前缀的聚类键列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn("col", metadata)).isFalse(); // 验证普通列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.ID, metadata)).isFalse(); // 验证事务ID列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.STATE, metadata)).isFalse(); // 验证事务状态列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.VERSION, metadata)).isFalse(); // 验证事务版本列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.PREPARED_AT, metadata)).isFalse(); // 验证准备时间戳列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.COMMITTED_AT, metadata))
        .isFalse(); // 验证提交时间戳列不是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_PREFIX + "col", metadata))
        .isTrue(); // 验证普通列的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_ID, metadata)).isTrue(); // 验证事务ID的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_STATE, metadata)).isTrue(); // 验证事务状态的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_VERSION, metadata))
        .isTrue(); // 验证事务版本的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_PREPARED_AT, metadata))
        .isTrue(); // 验证准备时间戳的前像列是前像列
    assertThat(ConsensusCommitUtils.isBeforeImageColumn(Attribute.BEFORE_COMMITTED_AT, metadata))
        .isTrue(); // 验证提交时间戳的前像列是前像列
  }

  @Test
  public void isAfterImageColumn_ResultGiven_shouldReturnProperResult() { // 测试方法：验证isAfterImageColumn方法能够正确判断给定的列名是否为后像列
    // Arrange // 准备测试数据，创建一个完整的事务表元数据
    final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
    final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
    final String BALANCE = "balance"; // 定义余额列名常量

    TableMetadata metadata = // 创建事务表的元数据对象，包含所有事务元数据列
        TableMetadata.newBuilder()
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列
            .addColumn(BALANCE, DataType.INT) // 添加余额列
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列
            .addColumn(Attribute.VERSION, DataType.INT) // 添加事务版本列
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额列的前像列
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加事务ID的前像列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加事务状态的前像列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加事务版本的前像列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加准备时间戳的前像列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳的前像列
            .addPartitionKey(ACCOUNT_ID) // 指定账户ID为分区键
            .addClusteringKey(ACCOUNT_TYPE) // 指定账户类型为聚类键
            .build(); // 构建表元数据对象

    // Act Assert // 执行并断言，验证各个列是否被正确识别为后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(ACCOUNT_ID, metadata)).isTrue(); // 验证账户ID列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(ACCOUNT_TYPE, metadata)).isTrue(); // 验证账户类型列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(BALANCE, metadata)).isTrue(); // 验证余额列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.ID, metadata)).isTrue(); // 验证事务ID列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.STATE, metadata)).isTrue(); // 验证事务状态列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.VERSION, metadata)).isTrue(); // 验证事务版本列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.PREPARED_AT, metadata)).isTrue(); // 验证准备时间戳列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.COMMITTED_AT, metadata)).isTrue(); // 验证提交时间戳列是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.BEFORE_PREFIX + BALANCE, metadata))
        .isFalse(); // 验证余额列的前像列不是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.BEFORE_ID, metadata)).isFalse(); // 验证事务ID的前像列不是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.BEFORE_STATE, metadata)).isFalse(); // 验证事务状态的前像列不是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.BEFORE_VERSION, metadata))
        .isFalse(); // 验证事务版本的前像列不是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.BEFORE_PREPARED_AT, metadata))
        .isFalse(); // 验证准备时间戳的前像列不是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn(Attribute.BEFORE_COMMITTED_AT, metadata))
        .isFalse(); // 验证提交时间戳的前像列不是后像列
    assertThat(ConsensusCommitUtils.isAfterImageColumn("aaa", metadata)).isFalse(); // 验证不存在的列不是后像列
  }

  @Test
  void getNextTxVersion_NullGiven_shouldReturnInitialVersion() { // 测试方法：验证当传入null作为当前版本时，getNextTxVersion方法应该返回初始版本号1
    // Act Assert // 执行并断言
    assertThat(ConsensusCommitUtils.getNextTxVersion(null)).isEqualTo(1); // 验证当传入null时，返回的下一个版本号为1
  }

  @Test
  void getNextTxVersion_OneGiven_shouldReturnNextVersion() { // 测试方法：验证当传入版本号1时，getNextTxVersion方法应该返回下一个版本号2
    // Act Assert // 执行并断言
    assertThat(ConsensusCommitUtils.getNextTxVersion(1)).isEqualTo(2); // 验证当传入版本号1时，返回的下一个版本号为2
  }

  @Test
  void getNextTxVersion_LargeValueGiven_shouldReturnNextVersion() { // 测试方法：验证当传入较大的版本号时，getNextTxVersion方法能够正确返回下一个版本号
    // Act Assert // 执行并断言
    assertThat(ConsensusCommitUtils.getNextTxVersion(100000)).isEqualTo(100001); // 验证当传入版本号100000时，返回的下一个版本号为100001
  }

  @Test
  public void createAfterImageColumnsFromBeforeImage_shouldExtractCorrectly() { // 测试方法：验证createAfterImageColumnsFromBeforeImage方法能够从前像列中正确提取并创建后像列
    // Arrange // 准备测试数据
    Map<String, Column<?>> columns = new HashMap<>(); // 创建一个空的列映射，用于存储结果
    Set<String> beforeImageColumnNames = new HashSet<>(); // 创建一个集合，用于存储前像列名
    beforeImageColumnNames.add("before_balance"); // 添加余额的前像列名
    beforeImageColumnNames.add("before_name"); // 添加名称的前像列名

    Map<String, Column<?>> resultColumns = new HashMap<>(); // 创建结果列映射，模拟TransactionResult中的列
    resultColumns.put("before_balance", IntColumn.of("before_balance", 1000)); // 添加余额的前像列，值为1000
    resultColumns.put("before_name", TextColumn.of("before_name", "Alice")); // 添加名称的前像列，值为Alice
    resultColumns.put("account_id", IntColumn.of("account_id", 123)); // 添加账户ID列，值为123，这不是前像列

    TransactionResult result = mock(TransactionResult.class); // 创建TransactionResult的模拟对象
    when(result.getColumns()).thenReturn(resultColumns); // 设置模拟对象返回结果列映射

    // Act // 调用被测试方法，从前像列创建后像列
    ConsensusCommitUtils.createAfterImageColumnsFromBeforeImage(
        columns, result, beforeImageColumnNames); // 使用ConsensusCommitUtils工具类从前像列创建后像列

    // Assert // 验证结果
    assertThat(columns).hasSize(2); // 验证结果映射中有2个列
    assertThat(columns).containsKey("balance"); // 验证结果映射中包含balance列
    assertThat(columns).containsKey("name"); // 验证结果映射中包含name列
    assertThat(columns.get("balance").getIntValue()).isEqualTo(1000); // 验证balance列的值为1000
    assertThat(columns.get("name").getTextValue()).isEqualTo("Alice"); // 验证name列的值为Alice
    assertThat(columns).doesNotContainKey("account_id"); // 验证结果映射中不包含account_id列
  }

  @Test
  public void
      createAfterImageColumnsFromBeforeImage_versionColumnWithZero_shouldCreateNullVersion() { // 测试方法：验证当版本列的值为0时，createAfterImageColumnsFromBeforeImage方法应该创建一个null值的版本列
    // Arrange // 准备测试数据
    Map<String, Column<?>> columns = new HashMap<>(); // 创建一个空的列映射，用于存储结果
    Set<String> beforeImageColumnNames = new HashSet<>(); // 创建一个集合，用于存储前像列名
    beforeImageColumnNames.add("before_tx_version"); // 添加事务版本的前像列名

    Map<String, Column<?>> resultColumns = new HashMap<>(); // 创建结果列映射，模拟TransactionResult中的列
    resultColumns.put("before_tx_version", IntColumn.of("before_tx_version", 0)); // 添加事务版本的前像列，值为0

    TransactionResult result = mock(TransactionResult.class); // 创建TransactionResult的模拟对象
    when(result.getColumns()).thenReturn(resultColumns); // 设置模拟对象返回结果列映射

    // Act // 调用被测试方法，从前像列创建后像列
    ConsensusCommitUtils.createAfterImageColumnsFromBeforeImage(
        columns, result, beforeImageColumnNames); // 使用ConsensusCommitUtils工具类从前像列创建后像列

    // Assert // 验证结果
    assertThat(columns).hasSize(1); // 验证结果映射中有1个列
    assertThat(columns).containsKey("tx_version"); // 验证结果映射中包含tx_version列
    assertThat(columns.get("tx_version").hasNullValue()).isTrue(); // 验证tx_version列的值为null
  }

  @Test
  public void createAfterImageColumnsFromBeforeImage_versionColumnWithNonZero_shouldCopyValue() { // 测试方法：验证当版本列的值不为0时，createAfterImageColumnsFromBeforeImage方法应该复制该值
    // Arrange // 准备测试数据
    Map<String, Column<?>> columns = new HashMap<>(); // 创建一个空的列映射，用于存储结果
    Set<String> beforeImageColumnNames = new HashSet<>(); // 创建一个集合，用于存储前像列名
    beforeImageColumnNames.add("before_tx_version"); // 添加事务版本的前像列名

    Map<String, Column<?>> resultColumns = new HashMap<>(); // 创建结果列映射，模拟TransactionResult中的列
    resultColumns.put("before_tx_version", IntColumn.of("before_tx_version", 5)); // 添加事务版本的前像列，值为5

    TransactionResult result = mock(TransactionResult.class); // 创建TransactionResult的模拟对象
    when(result.getColumns()).thenReturn(resultColumns); // 设置模拟对象返回结果列映射

    // Act // 调用被测试方法，从前像列创建后像列
    ConsensusCommitUtils.createAfterImageColumnsFromBeforeImage(
        columns, result, beforeImageColumnNames); // 使用ConsensusCommitUtils工具类从前像列创建后像列

    // Assert // 验证结果
    assertThat(columns).hasSize(1); // 验证结果映射中有1个列
    assertThat(columns).containsKey("tx_version"); // 验证结果映射中包含tx_version列
    assertThat(columns.get("tx_version").hasNullValue()).isFalse(); // 验证tx_version列的值不为null
    assertThat(columns.get("tx_version").getIntValue()).isEqualTo(5); // 验证tx_version列的值为5
  }

  @Test
  public void prepareGetForStorage_GetWithoutConjunctions_shouldReturnPreparedGet() { // 测试方法：验证当Get操作不包含条件时，prepareGetForStorage方法应该返回设置了LINEARIZABLE一致性的Get操作
    // Arrange // 准备测试数据
    Get get = // 创建一个Get操作，包含命名空间、表名、分区键和投影列
        Get.newBuilder()
            .namespace("ns") // 设置命名空间为ns
            .table("tbl") // 设置表名为tbl
            .partitionKey(Key.ofText("pk", "key1")) // 设置分区键
            .projections("col1", "col2") // 设置投影列
            .build(); // 构建Get操作

    TableMetadata metadata = // 创建表元数据
        TableMetadata.newBuilder()
            .addColumn("pk", DataType.TEXT) // 添加分区键列
            .addColumn("col1", DataType.INT) // 添加第一列
            .addColumn("col2", DataType.TEXT) // 添加第二列
            .addPartitionKey("pk") // 指定分区键
            .build(); // 构建表元数据

    // Act // 调用被测试方法，准备Get操作用于存储
    Get actual = ConsensusCommitUtils.prepareGetForStorage(get, metadata); // 使用ConsensusCommitUtils工具类准备Get操作用于存储

    // Assert // 验证结果
    assertThat(actual) // 使用AssertJ断言验证实际的Get操作
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间为ns
                .table("tbl") // 期望的表名为tbl
                .partitionKey(Key.ofText("pk", "key1")) // 期望的分区键
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别为LINEARIZABLE
                .build()); // 构建期望的Get操作
  }

  @Test
  public void prepareGetForStorage_GetWithConjunctions_shouldConvertConjunctions() { // 测试方法：验证当Get操作包含条件时，prepareGetForStorage方法应该正确转换条件，为每个条件添加前像列的OR条件
    // Arrange // 准备测试数据
    TableMetadata metadata = // 创建事务表元数据
        ConsensusCommitUtils.buildTransactionTableMetadata( // 使用ConsensusCommitUtils工具类构建事务表元数据
            TableMetadata.newBuilder()
                .addColumn("pk", DataType.INT) // 添加分区键列
                .addColumn("ck", DataType.INT) // 添加聚类键列
                .addColumn("col1", DataType.INT) // 添加第一列
                .addColumn("col2", DataType.INT) // 添加第二列
                .addColumn("col3", DataType.INT) // 添加第三列
                .addColumn("col4", DataType.TEXT) // 添加第四列
                .addPartitionKey("pk") // 指定分区键
                .addClusteringKey("ck") // 指定聚类键
                .addSecondaryIndex("col3") // 添加二级索引
                .build()); // 构建表元数据

    // Act Assert // 执行并断言，验证各种条件转换是否正确

    // Single condition // 测试单个条件
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col1").isEqualToInt(10)) // 设置条件：col1等于10
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(column("col1").isEqualToInt(10)) // 期望的条件：col1等于10
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件：before_col1等于10
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // AND condition // 测试AND条件
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col1").isEqualToInt(10)) // 设置第一个条件
                    .and(column("col2").isGreaterThanInt(20)) // 设置第二个条件，使用AND连接
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(
                    condition(column("col1").isEqualToInt(10))
                        .and(column("col2").isGreaterThanInt(20))
                        .build()) // 期望的第一个条件组合
                .or(
                    condition(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10))
                        .and(column(Attribute.BEFORE_PREFIX + "col2").isGreaterThanInt(20))
                        .build()) // 期望的第二个条件组合（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // OR condition // 测试OR条件
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col1").isEqualToInt(10)) // 设置第一个条件
                    .or(column("col2").isEqualToInt(30)) // 设置第二个条件，使用OR连接
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(column("col1").isEqualToInt(10)) // 期望的第一个条件
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件（前像列）
                .or(column("col2").isEqualToInt(30)) // 期望的第二个条件
                .or(column(Attribute.BEFORE_PREFIX + "col2").isEqualToInt(30)) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // Complex condition (AND + OR) // 测试复杂条件（AND + OR）
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(
                        condition(column("col1").isGreaterThanInt(10))
                            .and(column("col1").isLessThanInt(20))
                            .build()) // 设置第一个条件组合：col1大于10且小于20
                    .or(
                        condition(column("col2").isGreaterThanInt(30))
                            .and(column("col2").isLessThanOrEqualToInt(40))
                            .build()) // 设置第二个条件组合：col2大于30且小于等于40
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(
                    condition(column("col1").isGreaterThanInt(10))
                        .and(column("col1").isLessThanInt(20))
                        .build()) // 期望的第一个条件组合
                .or(
                    condition(column(Attribute.BEFORE_PREFIX + "col1").isGreaterThanInt(10))
                        .and(column(Attribute.BEFORE_PREFIX + "col1").isLessThanInt(20))
                        .build()) // 期望的第二个条件组合（前像列）
                .or(
                    condition(column("col2").isGreaterThanInt(30))
                        .and(column("col2").isLessThanOrEqualToInt(40))
                        .build()) // 期望的第三个条件组合
                .or(
                    condition(column(Attribute.BEFORE_PREFIX + "col2").isGreaterThanInt(30))
                        .and(column(Attribute.BEFORE_PREFIX + "col2").isLessThanOrEqualToInt(40))
                        .build()) // 期望的第四个条件组合（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // LIKE expression (should be converted) // 测试LIKE表达式（应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col4").isLikeText("pattern%")) // 设置LIKE条件
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(column("col4").isLikeText("pattern%")) // 期望的LIKE条件
                .or(column(Attribute.BEFORE_PREFIX + "col4").isLikeText("pattern%")) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // LIKE expression with escape (should be converted) // 测试带转义字符的LIKE表达式（应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col4").isLikeText("%pattern%", "\\")) // 设置带转义字符的LIKE条件
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(column("col4").isLikeText("%pattern%", "\\")) // 期望的带转义字符的LIKE条件
                .or(column(Attribute.BEFORE_PREFIX + "col4").isLikeText("%pattern%", "\\")) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // Condition on secondary index (should be converted for Get) // 测试二级索引上的条件（对于Get应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col3").isEqualToInt(300)) // 设置二级索引列的条件
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(column("col3").isEqualToInt(300)) // 期望的二级索引列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col3").isEqualToInt(300)) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // Mixed condition: secondary index and non-indexed column (both should be converted for Get) // 测试混合条件：二级索引和非索引列（对于Get两者都应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col3").isEqualToInt(300)) // 设置二级索引列的条件
                    .and(column("col1").isEqualToInt(10)) // 设置非索引列的条件，使用AND连接
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(
                    condition(column("col3").isEqualToInt(300))
                        .and(column("col1").isEqualToInt(10))
                        .build()) // 期望的第一个条件组合
                .or(
                    condition(column(Attribute.BEFORE_PREFIX + "col3").isEqualToInt(300))
                        .and(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10))
                        .build()) // 期望的第二个条件组合（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作

    // Mixed condition with OR: secondary index OR non-indexed column (both should be converted
    // for Get) // 测试混合条件：二级索引OR非索引列（对于Get两者都应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareGetForStorage( // 调用prepareGetForStorage方法
                Get.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .clusteringKey(Key.ofInt("ck", 200)) // 设置聚类键
                    .where(column("col3").isEqualToInt(300)) // 设置二级索引列的条件
                    .or(column("col1").isEqualToInt(10)) // 设置非索引列的条件，使用OR连接
                    .build(), // 构建Get操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Get操作进行比较
            Get.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .clusteringKey(Key.ofInt("ck", 200)) // 期望的聚类键
                .where(column("col3").isEqualToInt(300)) // 期望的二级索引列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col3").isEqualToInt(300)) // 期望的OR条件（前像列）
                .or(column("col1").isEqualToInt(10)) // 期望的非索引列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Get操作
  }

  @Test
  public void prepareScanForStorage_ScanWithoutConjunctionsAndLimit_shouldReturnPreparedScan() { // 测试方法：验证当Scan操作不包含条件和限制时，prepareScanForStorage方法应该返回设置了LINEARIZABLE一致性的Scan操作
    // Arrange // 准备测试数据
    Scan scan = // 创建一个Scan操作，包含命名空间、表名、分区键和投影列
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为ns
            .table("tbl") // 设置表名为tbl
            .partitionKey(Key.ofText("pk", "key1")) // 设置分区键
            .projections("col1", "col2") // 设置投影列
            .build(); // 构建Scan操作

    TableMetadata metadata = // 创建表元数据
        TableMetadata.newBuilder()
            .addColumn("pk", DataType.TEXT) // 添加分区键列
            .addColumn("col1", DataType.INT) // 添加第一列
            .addColumn("col2", DataType.TEXT) // 添加第二列
            .addPartitionKey("pk") // 指定分区键
            .build(); // 构建表元数据

    // Act // 调用被测试方法，准备Scan操作用于存储
    Scan actual = ConsensusCommitUtils.prepareScanForStorage(scan, metadata); // 使用ConsensusCommitUtils工具类准备Scan操作用于存储

    // Assert // 验证结果
    assertThat(actual) // 使用AssertJ断言验证实际的Scan操作
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间为ns
                .table("tbl") // 期望的表名为tbl
                .partitionKey(Key.ofText("pk", "key1")) // 期望的分区键
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别为LINEARIZABLE
                .build()); // 构建期望的Scan操作
  }

  @Test
  public void prepareScanForStorage_ScanWithLimit_shouldRemoveLimit() { // 测试方法：验证当Scan操作包含限制时，prepareScanForStorage方法应该移除限制
    // Arrange // 准备测试数据
    Scan scan = // 创建一个Scan操作，包含命名空间、表名、分区键和限制
        Scan.newBuilder()
            .namespace("ns") // 设置命名空间为ns
            .table("tbl") // 设置表名为tbl
            .partitionKey(Key.ofText("pk", "key1")) // 设置分区键
            .limit(10) // 设置限制为10
            .build(); // 构建Scan操作

    TableMetadata metadata = // 创建表元数据
        TableMetadata.newBuilder().addColumn("pk", DataType.TEXT).addPartitionKey("pk").build(); // 添加分区键列并指定分区键

    // Act // 调用被测试方法，准备Scan操作用于存储
    Scan actual = ConsensusCommitUtils.prepareScanForStorage(scan, metadata); // 使用ConsensusCommitUtils工具类准备Scan操作用于存储

    // Assert // 验证结果
    assertThat(actual) // 使用AssertJ断言验证实际的Scan操作
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间为ns
                .table("tbl") // 期望的表名为tbl
                .partitionKey(Key.ofText("pk", "key1")) // 期望的分区键
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别为LINEARIZABLE
                .build()); // 构建期望的Scan操作（不包含限制）
  }

  @Test
  public void prepareScanForStorage_ScanWithConjunctions_shouldConvertConjunctions() { // 测试方法：验证当Scan操作包含条件时，prepareScanForStorage方法应该正确转换条件，为每个条件添加前像列的OR条件
    // Arrange // 准备测试数据
    TableMetadata metadata = // 创建事务表元数据
        ConsensusCommitUtils.buildTransactionTableMetadata( // 使用ConsensusCommitUtils工具类构建事务表元数据
            TableMetadata.newBuilder()
                .addColumn("pk", DataType.INT) // 添加分区键列
                .addColumn("ck", DataType.INT) // 添加聚类键列
                .addColumn("col1", DataType.INT) // 添加第一列
                .addColumn("col2", DataType.INT) // 添加第二列
                .addColumn("col3", DataType.INT) // 添加第三列
                .addColumn("col4", DataType.TEXT) // 添加第四列
                .addPartitionKey("pk") // 指定分区键
                .addClusteringKey("ck") // 指定聚类键
                .addSecondaryIndex("col3") // 添加二级索引
                .build()); // 构建表元数据

    // Act Assert // 执行并断言，验证各种条件转换是否正确

    // Single condition // 测试单个条件
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .where(column("col1").isEqualToInt(10)) // 设置条件：col1等于10
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .where(column("col1").isEqualToInt(10)) // 期望的条件：col1等于10
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件：before_col1等于10
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // AND condition // 测试AND条件
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .where(column("col1").isEqualToInt(10)) // 设置第一个条件
                    .and(column("col2").isGreaterThanInt(20)) // 设置第二个条件，使用AND连接
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .where(
                    condition(column("col1").isEqualToInt(10))
                        .and(column("col2").isGreaterThanInt(20))
                        .build()) // 期望的第一个条件组合
                .or(
                    condition(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10))
                        .and(column(Attribute.BEFORE_PREFIX + "col2").isGreaterThanInt(20))
                        .build()) // 期望的第二个条件组合（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // OR condition // 测试OR条件
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .where(column("col1").isEqualToInt(10)) // 设置第一个条件
                    .or(column("col2").isEqualToInt(30)) // 设置第二个条件，使用OR连接
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .where(column("col1").isEqualToInt(10)) // 期望的第一个条件
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件（前像列）
                .or(column("col2").isEqualToInt(30)) // 期望的第二个条件
                .or(column(Attribute.BEFORE_PREFIX + "col2").isEqualToInt(30)) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // Complex condition (AND + OR) // 测试复杂条件（AND + OR）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .where(
                        condition(column("col1").isGreaterThanInt(10))
                            .and(column("col1").isLessThanInt(20))
                            .build()) // 设置第一个条件组合：col1大于10且小于20
                    .or(
                        condition(column("col2").isGreaterThanInt(30))
                            .and(column("col2").isLessThanOrEqualToInt(40))
                            .build()) // 设置第二个条件组合：col2大于30且小于等于40
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .where(
                    condition(column("col1").isGreaterThanInt(10))
                        .and(column("col1").isLessThanInt(20))
                        .build()) // 期望的第一个条件组合
                .or(
                    condition(column(Attribute.BEFORE_PREFIX + "col1").isGreaterThanInt(10))
                        .and(column(Attribute.BEFORE_PREFIX + "col1").isLessThanInt(20))
                        .build()) // 期望的第二个条件组合（前像列）
                .or(
                    condition(column("col2").isGreaterThanInt(30))
                        .and(column("col2").isLessThanOrEqualToInt(40))
                        .build()) // 期望的第三个条件组合
                .or(
                    condition(column(Attribute.BEFORE_PREFIX + "col2").isGreaterThanInt(30))
                        .and(column(Attribute.BEFORE_PREFIX + "col2").isLessThanOrEqualToInt(40))
                        .build()) // 期望的第四个条件组合（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // LIKE expression (should be converted) // 测试LIKE表达式（应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .where(column("col4").isLikeText("pattern%")) // 设置LIKE条件
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .where(column("col4").isLikeText("pattern%")) // 期望的LIKE条件
                .or(column(Attribute.BEFORE_PREFIX + "col4").isLikeText("pattern%")) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // LIKE expression with escape (should be converted) // 测试带转义字符的LIKE表达式（应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .where(column("col4").isLikeText("%pattern%", "\\")) // 设置带转义字符的LIKE条件
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .where(column("col4").isLikeText("%pattern%", "\\")) // 期望的带转义字符的LIKE条件
                .or(column(Attribute.BEFORE_PREFIX + "col4").isLikeText("%pattern%", "\\")) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // Condition on partition key (should not be converted) // 测试分区键上的条件（不应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("pk").isEqualToInt(100)) // 设置分区键的条件
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("pk").isEqualToInt(100)) // 期望的分区键的条件（不转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // Condition on partition key and other columns (only other columns should be converted) // 测试分区键和其他列上的条件（只有其他列应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("pk").isEqualToInt(50)) // 设置分区键的条件
                    .and(column("col1").isEqualToInt(10)) // 设置其他列的条件，使用AND连接
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(
                    condition(column("pk").isEqualToInt(50))
                        .and(column("col1").isEqualToInt(10))
                        .build()) // 期望的第一个条件组合（分区键不转换）
                .or(
                    condition(column("pk").isEqualToInt(50))
                        .and(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10))
                        .build()) // 期望的第二个条件组合（其他列转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("pk").isEqualToInt(50)) // 设置分区键的条件
                    .or(column("col1").isEqualToInt(10)) // 设置其他列的条件，使用OR连接
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("pk").isEqualToInt(50)) // 期望的分区键的条件（不转换）
                .or(column("col1").isEqualToInt(10)) // 期望的其他列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件（其他列转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // Condition on clustering key (should not be converted) // 测试聚类键上的条件（不应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("ck").isGreaterThanInt(150)) // 设置聚类键的条件
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("ck").isGreaterThanInt(150)) // 期望的聚类键的条件（不转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // Condition on clustering key and other columns (only other columns should be converted) // 测试聚类键和其他列上的条件（只有其他列应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("ck").isEqualToInt(150)) // 设置聚类键的条件
                    .and(column("col1").isEqualToInt(10)) // 设置其他列的条件，使用AND连接
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(
                    condition(column("ck").isEqualToInt(150))
                        .and(column("col1").isEqualToInt(10))
                        .build()) // 期望的第一个条件组合（聚类键不转换）
                .or(
                    condition(column("ck").isEqualToInt(150))
                        .and(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10))
                        .build()) // 期望的第二个条件组合（其他列转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("ck").isEqualToInt(150)) // 设置聚类键的条件
                    .or(column("col1").isEqualToInt(10)) // 设置其他列的条件，使用OR连接
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("ck").isEqualToInt(150)) // 期望的聚类键的条件（不转换）
                .or(column("col1").isEqualToInt(10)) // 期望的其他列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件（其他列转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作

    // Condition on secondary index (should be converted) // 测试二级索引上的条件（应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                Scan.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .partitionKey(Key.ofInt("pk", 100)) // 设置分区键
                    .where(column("col3").isEqualToInt(300)) // 设置二级索引列的条件
                    .build(), // 构建Scan操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的Scan操作进行比较
            Scan.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .partitionKey(Key.ofInt("pk", 100)) // 期望的分区键
                .where(column("col3").isEqualToInt(300)) // 期望的二级索引列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col3").isEqualToInt(300)) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的Scan操作
  }

  @Test
  public void
      prepareScanForStorage_ScanAllWithConjunctionsOnSecondaryIndex_shouldNotConvertSecondaryIndexConditions() { // 测试方法：验证当ScanAll操作包含二级索引上的条件时，prepareScanForStorage方法不应该转换二级索引上的条件
    // Arrange // 准备测试数据
    TableMetadata metadata = // 创建事务表元数据
        ConsensusCommitUtils.buildTransactionTableMetadata( // 使用ConsensusCommitUtils工具类构建事务表元数据
            TableMetadata.newBuilder()
                .addColumn("pk", DataType.INT) // 添加分区键列
                .addColumn("ck", DataType.INT) // 添加聚类键列
                .addColumn("col1", DataType.INT) // 添加第一列
                .addColumn("col2", DataType.INT) // 添加第二列
                .addColumn("col3", DataType.INT) // 添加第三列
                .addColumn("col4", DataType.TEXT) // 添加第四列
                .addPartitionKey("pk") // 指定分区键
                .addClusteringKey("ck") // 指定聚类键
                .addSecondaryIndex("col3") // 添加二级索引
                .build()); // 构建表元数据

    // Act Assert // 执行并断言，验证各种条件转换是否正确

    // Condition on secondary index (should NOT be converted for ScanAll) // 测试二级索引上的条件（对于ScanAll不应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                ScanAll.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("col3").isEqualToInt(300)) // 设置二级索引列的条件
                    .build(), // 构建ScanAll操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的ScanAll操作进行比较
            ScanAll.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("col3").isEqualToInt(300)) // 期望的二级索引列的条件（不转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的ScanAll操作

    // Condition on non-indexed column (should be converted for ScanAll) // 测试非索引列上的条件（对于ScanAll应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                ScanAll.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("col1").isEqualToInt(10)) // 设置非索引列的条件
                    .build(), // 构建ScanAll操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的ScanAll操作进行比较
            ScanAll.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("col1").isEqualToInt(10)) // 期望的非索引列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件（前像列）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的ScanAll操作

    // Mixed condition: secondary index and non-indexed column // 测试混合条件：二级索引和非索引列
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                ScanAll.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("col3").isEqualToInt(300)) // 设置二级索引列的条件
                    .and(column("col1").isEqualToInt(10)) // 设置非索引列的条件，使用AND连接
                    .build(), // 构建ScanAll操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的ScanAll操作进行比较
            ScanAll.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(
                    condition(column("col3").isEqualToInt(300))
                        .and(column("col1").isEqualToInt(10))
                        .build()) // 期望的第一个条件组合（二级索引不转换）
                .or(
                    condition(column("col3").isEqualToInt(300))
                        .and(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10))
                        .build()) // 期望的第二个条件组合（非索引列转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的ScanAll操作

    // Mixed condition with OR: secondary index OR non-indexed column // 测试混合条件：二级索引OR非索引列
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                ScanAll.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("col3").isEqualToInt(300)) // 设置二级索引列的条件
                    .or(column("col1").isEqualToInt(10)) // 设置非索引列的条件，使用OR连接
                    .build(), // 构建ScanAll操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的ScanAll操作进行比较
            ScanAll.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("col3").isEqualToInt(300)) // 期望的二级索引列的条件（不转换）
                .or(column("col1").isEqualToInt(10)) // 期望的非索引列的条件
                .or(column(Attribute.BEFORE_PREFIX + "col1").isEqualToInt(10)) // 期望的OR条件（非索引列转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的ScanAll操作

    // Condition on partition key should not be converted // 测试分区键上的条件（不应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                ScanAll.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("pk").isEqualToInt(100)) // 设置分区键的条件
                    .build(), // 构建ScanAll操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的ScanAll操作进行比较
            ScanAll.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("pk").isEqualToInt(100)) // 期望的分区键的条件（不转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的ScanAll操作

    // Condition on clustering key should not be converted // 测试聚类键上的条件（不应该被转换）
    assertThat(
            ConsensusCommitUtils.prepareScanForStorage( // 调用prepareScanForStorage方法
                ScanAll.newBuilder()
                    .namespace("ns") // 设置命名空间
                    .table("tbl") // 设置表名
                    .all() // 设置全表扫描
                    .where(column("ck").isGreaterThanInt(150)) // 设置聚类键的条件
                    .build(), // 构建ScanAll操作
                metadata)) // 传入表元数据
        .isEqualTo( // 与期望的ScanAll操作进行比较
            ScanAll.newBuilder()
                .namespace("ns") // 期望的命名空间
                .table("tbl") // 期望的表名
                .all() // 期望的全表扫描
                .where(column("ck").isGreaterThanInt(150)) // 期望的聚类键的条件（不转换）
                .consistency(Consistency.LINEARIZABLE) // 期望的一致性级别
                .build()); // 构建期望的ScanAll操作
  }
}