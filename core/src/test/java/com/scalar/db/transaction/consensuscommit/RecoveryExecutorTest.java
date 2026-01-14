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
package com.scalar.db.transaction.consensuscommit; // 包声明，定义测试类所属的包路径

import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_COMMITTED_AT; // 静态导入：事务记录提交前提交时间的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_ID; // 静态导入：事务记录提交前事务ID的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREFIX; // 静态导入：事务记录提交前属性的前缀常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREPARED_AT; // 静态导入：事务记录提交前准备时间的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_STATE; // 静态导入：事务记录提交前状态的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_VERSION; // 静态导入：事务记录提交前版本的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.COMMITTED_AT; // 静态导入：事务提交时间的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.ID; // 静态导入：事务ID的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.PREPARED_AT; // 静态导入：事务准备时间的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.STATE; // 静态导入：事务状态的属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.VERSION; // 静态导入：事务版本的属性常量
import static org.assertj.core.api.Assertions.assertThat; // 静态导入：AssertJ断言库的断言方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入：AssertJ断言库的异常断言方法
import static org.mockito.ArgumentMatchers.any; // 静态导入：Mockito的任意参数匹配器
import static org.mockito.ArgumentMatchers.eq; // 静态导入：Mockito的相等参数匹配器
import static org.mockito.Mockito.doReturn; // 静态导入：Mockito的doReturn方法，用于模拟返回值
import static org.mockito.Mockito.mock; // 静态导入：Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.never; // 静态导入：Mockito的never验证方法，用于验证方法从未被调用
import static org.mockito.Mockito.spy; // 静态导入：Mockito的spy方法，用于创建部分模拟对象
import static org.mockito.Mockito.verify; // 静态导入：Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 静态导入：Mockito的when方法，用于模拟方法调用行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类
import com.scalar.db.api.Selection; // 导入ScalarDB的选择操作API类
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据API类
import com.scalar.db.api.TransactionState; // 导入ScalarDB的事务状态枚举类
import com.scalar.db.common.ResultImpl; // 导入ScalarDB的结果实现类
import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB的存储执行异常类
import com.scalar.db.exception.transaction.CrudException; // 导入ScalarDB的CRUD操作异常类
import com.scalar.db.io.BigIntColumn; // 导入ScalarDB的大整数列类型
import com.scalar.db.io.BlobColumn; // 导入ScalarDB的二进制大对象列类型
import com.scalar.db.io.BooleanColumn; // 导入ScalarDB的布尔列类型
import com.scalar.db.io.Column; // 导入ScalarDB的列基类
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举
import com.scalar.db.io.DateColumn; // 导入ScalarDB的日期列类型
import com.scalar.db.io.DoubleColumn; // 导入ScalarDB的双精度浮点列类型
import com.scalar.db.io.FloatColumn; // 导入ScalarDB的单精度浮点列类型
import com.scalar.db.io.IntColumn; // 导入ScalarDB的整数列类型
import com.scalar.db.io.TextColumn; // 导入ScalarDB的文本列类型
import com.scalar.db.io.TimeColumn; // 导入ScalarDB的时间列类型
import com.scalar.db.io.TimestampColumn; // 导入ScalarDB的时间戳列类型
import com.scalar.db.io.TimestampTZColumn; // 导入ScalarDB的带时区时间戳列类型
import java.time.Instant; // 导入Java时间API的瞬时时间类
import java.time.LocalDate; // 导入Java时间API的本地日期类
import java.time.LocalDateTime; // 导入Java时间API的本地日期时间类
import java.time.LocalTime; // 导入Java时间API的本地时间类
import java.time.ZoneOffset; // 导入Java时间API的时区偏移类
import java.util.Optional; // 导入Java的Optional容器类，用于可能为null的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化类

public class RecoveryExecutorTest { // 测试类：用于测试RecoveryExecutor（恢复执行器）的各种恢复场景，包括事务回滚、前滚以及异常处理

  private static final String ANY_NAMESPACE_NAME = "namespace"; // 常量：任意命名空间名称，用于测试
  private static final String ANY_TABLE_NAME = "table"; // 常量：任意表名，用于测试
  private static final String ANY_ID_1 = "id1"; // 常量：任意事务ID1，用于测试
  private static final String ANY_ID_2 = "id2"; // 常量：任意事务ID2，用于测试
  private static final String ANY_ID_3 = "id3"; // 常量：任意事务ID3，用于测试
  private static final long ANY_TIME_MILLIS_1 = 100; // 常量：任意时间戳1（毫秒），用于测试
  private static final long ANY_TIME_MILLIS_2 = 200; // 常量：任意时间戳2（毫秒），用于测试
  private static final long ANY_TIME_MILLIS_3 = 300; // 常量：任意时间戳3（毫秒），用于测试
  private static final long ANY_TIME_MILLIS_4 = 400; // 常量：任意时间戳4（毫秒），用于测试
  private static final String ANY_NAME_1 = "name1"; // 常量：任意列名1，用于测试
  private static final String ANY_NAME_2 = "name2"; // 常量：任意列名2，用于测试
  private static final String ANY_NAME_3 = "name3"; // 常量：任意列名3，用于测试
  private static final String ANY_NAME_4 = "name4"; // 常量：任意列名4，用于测试
  private static final String ANY_NAME_5 = "name5"; // 常量：任意列名5，用于测试
  private static final String ANY_NAME_6 = "name6"; // 常量：任意列名6，用于测试
  private static final String ANY_NAME_7 = "name7"; // 常量：任意列名7，用于测试
  private static final String ANY_NAME_8 = "name8"; // 常量：任意列名8，用于测试
  private static final String ANY_NAME_9 = "name9"; // 常量：任意列名9，用于测试
  private static final String ANY_NAME_10 = "name10"; // 常量：任意列名10，用于测试
  private static final String ANY_NAME_11 = "name11"; // 常量：任意列名11，用于测试
  private static final String ANY_NAME_12 = "name12"; // 常量：任意列名12，用于测试
  private static final String ANY_NAME_13 = "name13"; // 常量：任意列名13，用于测试
  private static final String ANY_TEXT_1 = "text1"; // 常量：任意文本值1，用于测试
  private static final String ANY_TEXT_2 = "text2"; // 常量：任意文本值2，用于测试
  private static final String ANY_TEXT_3 = "text3"; // 常量：任意文本值3，用于测试
  private static final String ANY_TEXT_4 = "text4"; // 常量：任意文本值4，用于测试
  private static final int ANY_INT_1 = 100; // 常量：任意整数值1，用于测试
  private static final int ANY_INT_2 = 200; // 常量：任意整数值2，用于测试
  private static final long ANY_BIGINT_1 = 1000L; // 常量：任意长整数值1，用于测试
  private static final long ANY_BIGINT_2 = 2000L; // 常量：任意长整数值2，用于测试
  private static final float ANY_FLOAT_1 = 1.23f; // 常量：任意浮点数值1，用于测试
  private static final float ANY_FLOAT_2 = 4.56f; // 常量：任意浮点数值2，用于测试
  private static final double ANY_DOUBLE_1 = 7.89; // 常量：任意双精度浮点数值1，用于测试
  private static final double ANY_DOUBLE_2 = 0.12; // 常量：任意双精度浮点数值2，用于测试
  private static final byte[] ANY_BLOB_1 = new byte[] {1, 2, 3}; // 常量：任意二进制数据1，用于测试
  private static final byte[] ANY_BLOB_2 = new byte[] {4, 5, 6}; // 常量：任意二进制数据2，用于测试
  private static final LocalDate ANY_DATE_1 = LocalDate.of(2020, 1, 1); // 常量：任意日期值1，用于测试
  private static final LocalDate ANY_DATE_2 = LocalDate.of(2021, 1, 1); // 常量：任意日期值2，用于测试
  private static final LocalTime ANY_TIME_1 = LocalTime.of(12, 0, 0); // 常量：任意时间值1，用于测试
  private static final LocalTime ANY_TIME_2 = LocalTime.of(13, 0, 0); // 常量：任意时间值2，用于测试
  private static final LocalDateTime ANY_TIMESTAMP_1 = LocalDateTime.of(2020, 1, 1, 12, 0, 0); // 常量：任意时间戳值1，用于测试
  private static final LocalDateTime ANY_TIMESTAMP_2 = LocalDateTime.of(2021, 1, 1, 13, 0, 0); // 常量：任意时间戳值2，用于测试
  private static final Instant ANY_TIMESTAMPTZ_1 = // 常量：任意带时区时间戳值1，用于测试
      LocalDateTime.of(2020, 1, 1, 12, 0, 0).toInstant(ZoneOffset.UTC); // 将本地日期时间转换为UTC时区的瞬时时间
  private static final Instant ANY_TIMESTAMPTZ_2 = // 常量：任意带时区时间戳值2，用于测试
      LocalDateTime.of(2021, 1, 1, 13, 0, 0).toInstant(ZoneOffset.UTC); // 将本地日期时间转换为UTC时区的瞬时时间

  private static final TableMetadata TABLE_METADATA = // 静态常量：表元数据，包含13种不同数据类型的列，用于构建事务表
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用ConsensusCommitUtils工具类构建事务表元数据
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加文本类型列，作为分区键
              .addColumn(ANY_NAME_2, DataType.TEXT) // 添加文本类型列，作为聚类键
              .addColumn(ANY_NAME_3, DataType.INT) // 添加整数类型列
              .addColumn(ANY_NAME_4, DataType.BOOLEAN) // 添加布尔类型列
              .addColumn(ANY_NAME_5, DataType.BIGINT) // 添加长整数类型列
              .addColumn(ANY_NAME_6, DataType.FLOAT) // 添加浮点类型列
              .addColumn(ANY_NAME_7, DataType.DOUBLE) // 添加双精度浮点类型列
              .addColumn(ANY_NAME_8, DataType.TEXT) // 添加文本类型列
              .addColumn(ANY_NAME_9, DataType.BLOB) // 添加二进制大对象类型列
              .addColumn(ANY_NAME_10, DataType.DATE) // 添加日期类型列
              .addColumn(ANY_NAME_11, DataType.TIME) // 添加时间类型列
              .addColumn(ANY_NAME_12, DataType.TIMESTAMP) // 添加时间戳类型列
              .addColumn(ANY_NAME_13, DataType.TIMESTAMPTZ) // 添加带时区时间戳类型列
              .addPartitionKey(ANY_NAME_1) // 设置第一个文本列为主键的分区键
              .addClusteringKey(ANY_NAME_2) // 设置第二个文本列为聚类键
              .build()); // 构建表元数据对象

  @Mock private Coordinator coordinator; // Mock对象：协调器，用于管理分布式事务的协调状态
  @Mock private RecoveryHandler recovery; // Mock对象：恢复处理器，用于执行事务恢复操作
  @Mock private TransactionTableMetadataManager tableMetadataManager; // Mock对象：事务表元数据管理器，用于获取事务表的元数据
  @Mock private Snapshot.Key snapshotKey; // Mock对象：快照键，用于标识事务快照
  @Mock private Selection selection; // Mock对象：选择操作，用于标识要恢复的数据范围

  private RecoveryExecutor executor; // 被测试对象：恢复执行器实例，负责执行事务恢复逻辑

  @BeforeEach // 注解：在每个测试方法执行前运行
  public void setUp() throws Exception { // 设置方法：初始化测试环境和Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，创建Mock对象

    executor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 创建恢复执行器实例，注入依赖的Mock对象

    // Arrange // 注释：测试准备阶段
    when(tableMetadataManager.getTransactionTableMetadata(selection)) // 模拟：当获取事务表元数据时
        .thenReturn(new TransactionTableMetadata(TABLE_METADATA)); // 返回构建好的事务表元数据对象

    when(selection.forNamespace()).thenReturn(Optional.of(ANY_NAMESPACE_NAME)); // 模拟：当获取命名空间时返回任意命名空间名称
    when(selection.forTable()).thenReturn(Optional.of(ANY_TABLE_NAME)); // 模拟：当获取表名时返回任意表名
    when(selection.forFullTableName()) // 模拟：当获取完整表名时
        .thenReturn(Optional.of(ANY_NAMESPACE_NAME + "." + ANY_TABLE_NAME)); // 返回命名空间和表的组合名称
  }

  private TransactionResult prepareResult(TransactionState state) { // 私有方法：准备一个包含提交前镜像的事务结果对象，用于测试
    ImmutableMap<String, Column<?>> columns = // 创建不可变的列映射，包含事务的所有列数据和元数据
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map的构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一列：文本类型，值为text1
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二列：文本类型，值为text2
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三列：整数类型，值为200（修改后的值）
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, true)) // 添加第四列：布尔类型，值为true（修改后的值）
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_2)) // 添加第五列：长整数类型，值为2000（修改后的值）
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_2)) // 添加第六列：浮点类型，值为4.56（修改后的值）
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_2)) // 添加第七列：双精度浮点类型，值为0.12（修改后的值）
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_4)) // 添加第八列：文本类型，值为text4（修改后的值）
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_2)) // 添加第九列：二进制类型，值为第二个blob（修改后的值）
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_2)) // 添加第十列：日期类型，值为第二个日期（修改后的值）
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_2)) // 添加第十一列：时间类型，值为第二个时间（修改后的值）
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_2)) // 添加第十二列：时间戳类型，值为第二个时间戳（修改后的值）
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_2)) // 添加第十三列：带时区时间戳类型，值为第二个带时区时间戳（修改后的值）
            .put(ID, TextColumn.of(ID, ANY_ID_2)) // 添加事务ID列：值为id2
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_3)) // 添加准备时间列：值为300毫秒
            .put(STATE, IntColumn.of(STATE, state.get())) // 添加事务状态列：值为传入的状态参数
            .put(VERSION, IntColumn.of(VERSION, 1)) // 添加版本号列：值为1
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.of(BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // 添加提交前整数值：值为100（原始值）
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.of(BEFORE_PREFIX + ANY_NAME_4, false)) // 添加提交前布尔值：值为false（原始值）
            .put(
                BEFORE_PREFIX + ANY_NAME_5, // 添加提交前长整数值：值为1000（原始值）
                BigIntColumn.of(BEFORE_PREFIX + ANY_NAME_5, ANY_BIGINT_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_6, FloatColumn.of(BEFORE_PREFIX + ANY_NAME_6, ANY_FLOAT_1)) // 添加提交前浮点值：值为1.23（原始值）
            .put(
                BEFORE_PREFIX + ANY_NAME_7, // 添加提交前双精度浮点值：值为7.89（原始值）
                DoubleColumn.of(BEFORE_PREFIX + ANY_NAME_7, ANY_DOUBLE_1))
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.of(BEFORE_PREFIX + ANY_NAME_8, ANY_TEXT_3)) // 添加提交前文本值：值为text3（原始值）
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.of(BEFORE_PREFIX + ANY_NAME_9, ANY_BLOB_1)) // 添加提交前二进制值：值为第一个blob（原始值）
            .put(
                BEFORE_PREFIX + ANY_NAME_10, DateColumn.of(BEFORE_PREFIX + ANY_NAME_10, ANY_DATE_1)) // 添加提交前日期值：值为第一个日期（原始值）
            .put(
                BEFORE_PREFIX + ANY_NAME_11, TimeColumn.of(BEFORE_PREFIX + ANY_NAME_11, ANY_TIME_1)) // 添加提交前时间值：值为第一个时间（原始值）
            .put(
                BEFORE_PREFIX + ANY_NAME_12, // 添加提交前时间戳值：值为第一个时间戳（原始值）
                TimestampColumn.of(BEFORE_PREFIX + ANY_NAME_12, ANY_TIMESTAMP_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_13, // 添加提交前带时区时间戳值：值为第一个带时区时间戳（原始值）
                TimestampTZColumn.of(BEFORE_PREFIX + ANY_NAME_13, ANY_TIMESTAMPTZ_1))
            .put(BEFORE_ID, TextColumn.of(BEFORE_ID, ANY_ID_1)) // 添加提交前事务ID：值为id1
            .put(BEFORE_PREPARED_AT, BigIntColumn.of(BEFORE_PREPARED_AT, ANY_TIME_MILLIS_1)) // 添加提交前准备时间：值为100毫秒
            .put(BEFORE_COMMITTED_AT, BigIntColumn.of(BEFORE_COMMITTED_AT, ANY_TIME_MILLIS_2)) // 添加提交前提交时间：值为200毫秒
            .put(BEFORE_STATE, IntColumn.of(BEFORE_STATE, TransactionState.COMMITTED.get())) // 添加提交前状态：值为已提交状态
            .put(BEFORE_VERSION, IntColumn.of(BEFORE_VERSION, 1)) // 添加提交前版本号：值为1
            .build(); // 构建不可变的列映射
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回使用列映射和表元数据创建的事务结果对象
  }

  private TransactionResult prepareResultWithoutBeforeImage(TransactionState state) { // 私有方法：准备一个不包含提交前镜像的事务结果对象，用于测试无镜像数据的恢复场景
    ImmutableMap<String, Column<?>> columns = // 创建不可变的列映射，所有提交前的列都设置为null
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map的构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一列：文本类型，值为text1
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二列：文本类型，值为text2
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三列：整数类型，值为200
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, true)) // 添加第四列：布尔类型，值为true
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_2)) // 添加第五列：长整数类型，值为2000
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_2)) // 添加第六列：浮点类型，值为4.56
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_2)) // 添加第七列：双精度浮点类型，值为0.12
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_4)) // 添加第八列：文本类型，值为text4
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_2)) // 添加第九列：二进制类型，值为第二个blob
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_2)) // 添加第十列：日期类型，值为第二个日期
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_2)) // 添加第十一列：时间类型，值为第二个时间
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_2)) // 添加第十二列：时间戳类型，值为第二个时间戳
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_2)) // 添加第十三列：带时区时间戳类型，值为第二个带时区时间戳
            .put(ID, TextColumn.of(ID, ANY_ID_2)) // 添加事务ID列：值为id2
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_3)) // 添加准备时间列：值为300毫秒
            .put(STATE, IntColumn.of(STATE, state.get())) // 添加事务状态列：值为传入的状态参数
            .put(VERSION, IntColumn.of(VERSION, 1)) // 添加版本号列：值为1
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_3)) // 添加提交前整数值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.ofNull(BEFORE_PREFIX + ANY_NAME_4)) // 添加提交前布尔值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_5, BigIntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_5)) // 添加提交前长整数值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_6, FloatColumn.ofNull(BEFORE_PREFIX + ANY_NAME_6)) // 添加提交前浮点值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_7, DoubleColumn.ofNull(BEFORE_PREFIX + ANY_NAME_7)) // 添加提交前双精度浮点值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.ofNull(BEFORE_PREFIX + ANY_NAME_8)) // 添加提交前文本值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.ofNull(BEFORE_PREFIX + ANY_NAME_9)) // 添加提交前二进制值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_10, DateColumn.ofNull(BEFORE_PREFIX + ANY_NAME_10)) // 添加提交前日期值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_11, TimeColumn.ofNull(BEFORE_PREFIX + ANY_NAME_11)) // 添加提交前时间值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_12, TimestampColumn.ofNull(BEFORE_PREFIX + ANY_NAME_12)) // 添加提交前时间戳值：设置为null
            .put(BEFORE_PREFIX + ANY_NAME_13, TimestampTZColumn.ofNull(BEFORE_PREFIX + ANY_NAME_13)) // 添加提交前带时区时间戳值：设置为null
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // 添加提交前事务ID：设置为null
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT)) // 添加提交前准备时间：设置为null
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT)) // 添加提交前提交时间：设置为null
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE)) // 添加提交前状态：设置为null
            .put(BEFORE_VERSION, IntColumn.ofNull(BEFORE_VERSION)) // 添加提交前版本号：设置为null
            .build(); // 构建不可变的列映射
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回使用列映射和表元数据创建的事务结果对象
  }

  private TransactionResult prepareRolledBackResult() { // 私有方法：准备一个已回滚的事务结果对象，用于测试回滚后的数据状态
    ImmutableMap<String, Column<?>> columns = // 创建不可变的列映射，所有列都恢复到提交前的原始值
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map的构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一列：文本类型，值为text1（回滚后的值）
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二列：文本类型，值为text2（回滚后的值）
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_1)) // 添加第三列：整数类型，值为100（回滚到原始值）
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, false)) // 添加第四列：布尔类型，值为false（回滚到原始值）
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_1)) // 添加第五列：长整数类型，值为1000（回滚到原始值）
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_1)) // 添加第六列：浮点类型，值为1.23（回滚到原始值）
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_1)) // 添加第七列：双精度浮点类型，值为7.89（回滚到原始值）
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_3)) // 添加第八列：文本类型，值为text3（回滚到原始值）
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_1)) // 添加第九列：二进制类型，值为第一个blob（回滚到原始值）
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_1)) // 添加第十列：日期类型，值为第一个日期（回滚到原始值）
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_1)) // 添加第十一列：时间类型，值为第一个时间（回滚到原始值）
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_1)) // 添加第十二列：时间戳类型，值为第一个时间戳（回滚到原始值）
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_1)) // 添加第十三列：带时区时间戳类型，值为第一个带时区时间戳（回滚到原始值）
            .put(ID, TextColumn.of(ID, ANY_ID_1)) // 添加事务ID列：值为id1（回滚后的值）
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_1)) // 添加准备时间列：值为100毫秒
            .put(COMMITTED_AT, BigIntColumn.of(COMMITTED_AT, ANY_TIME_MILLIS_2)) // 添加提交时间列：值为200毫秒
            .put(STATE, IntColumn.of(STATE, TransactionState.COMMITTED.get())) // 添加事务状态列：值为已提交状态
            .put(VERSION, IntColumn.of(VERSION, 1)) // 添加版本号列：值为1
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_3)) // 添加提交前整数值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.ofNull(BEFORE_PREFIX + ANY_NAME_4)) // 添加提交前布尔值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_5, BigIntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_5)) // 添加提交前长整数值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_6, FloatColumn.ofNull(BEFORE_PREFIX + ANY_NAME_6)) // 添加提交前浮点值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_7, DoubleColumn.ofNull(BEFORE_PREFIX + ANY_NAME_7)) // 添加提交前双精度浮点值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.ofNull(BEFORE_PREFIX + ANY_NAME_8)) // 添加提交前文本值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.ofNull(BEFORE_PREFIX + ANY_NAME_9)) // 添加提交前二进制值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_10, DateColumn.ofNull(BEFORE_PREFIX + ANY_NAME_10)) // 添加提交前日期值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_11, TimeColumn.ofNull(BEFORE_PREFIX + ANY_NAME_11)) // 添加提交前时间值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_12, TimestampColumn.ofNull(BEFORE_PREFIX + ANY_NAME_12)) // 添加提交前时间戳值：设置为null（回滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_13, TimestampTZColumn.ofNull(BEFORE_PREFIX + ANY_NAME_13)) // 添加提交前带时区时间戳值：设置为null（回滚后不需要）
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // 添加提交前事务ID：设置为null（回滚后不需要）
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT)) // 添加提交前准备时间：设置为null（回滚后不需要）
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT)) // 添加提交前提交时间：设置为null（回滚后不需要）
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE)) // 添加提交前状态：设置为null（回滚后不需要）
            .put(BEFORE_VERSION, IntColumn.ofNull(BEFORE_VERSION)) // 添加提交前版本号：设置为null（回滚后不需要）
            .build(); // 构建不可变的列映射
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回使用列映射和表元数据创建的事务结果对象
  }

  private TransactionResult prepareRolledForwardResult() { // 私有方法：准备一个已前滚（提交）的事务结果对象，用于测试前滚后的数据状态
    ImmutableMap<String, Column<?>> columns = // 创建不可变的列映射，所有列都保持为修改后的值
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map的构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一列：文本类型，值为text1
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二列：文本类型，值为text2
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三列：整数类型，值为200（前滚后的值）
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, true)) // 添加第四列：布尔类型，值为true（前滚后的值）
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_2)) // 添加第五列：长整数类型，值为2000（前滚后的值）
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_2)) // 添加第六列：浮点类型，值为4.56（前滚后的值）
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_2)) // 添加第七列：双精度浮点类型，值为0.12（前滚后的值）
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_4)) // 添加第八列：文本类型，值为text4（前滚后的值）
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_2)) // 添加第九列：二进制类型，值为第二个blob（前滚后的值）
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_2)) // 添加第十列：日期类型，值为第二个日期（前滚后的值）
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_2)) // 添加第十一列：时间类型，值为第二个时间（前滚后的值）
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_2)) // 添加第十二列：时间戳类型，值为第二个时间戳（前滚后的值）
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_2)) // 添加第十三列：带时区时间戳类型，值为第二个带时区时间戳（前滚后的值）
            .put(ID, TextColumn.of(ID, ANY_ID_2)) // 添加事务ID列：值为id2
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_3)) // 添加准备时间列：值为300毫秒
            .put(COMMITTED_AT, BigIntColumn.of(COMMITTED_AT, ANY_TIME_MILLIS_4)) // 添加提交时间列：值为400毫秒
            .put(STATE, IntColumn.of(STATE, TransactionState.COMMITTED.get())) // 添加事务状态列：值为已提交状态
            .put(VERSION, IntColumn.of(VERSION, 1)) // 添加版本号列：值为1
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_3)) // 添加提交前整数值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.ofNull(BEFORE_PREFIX + ANY_NAME_4)) // 添加提交前布尔值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_5, BigIntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_5)) // 添加提交前长整数值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_6, FloatColumn.ofNull(BEFORE_PREFIX + ANY_NAME_6)) // 添加提交前浮点值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_7, DoubleColumn.ofNull(BEFORE_PREFIX + ANY_NAME_7)) // 添加提交前双精度浮点值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.ofNull(BEFORE_PREFIX + ANY_NAME_8)) // 添加提交前文本值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.ofNull(BEFORE_PREFIX + ANY_NAME_9)) // 添加提交前二进制值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_10, DateColumn.ofNull(BEFORE_PREFIX + ANY_NAME_10)) // 添加提交前日期值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_11, TimeColumn.ofNull(BEFORE_PREFIX + ANY_NAME_11)) // 添加提交前时间值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_12, TimestampColumn.ofNull(BEFORE_PREFIX + ANY_NAME_12)) // 添加提交前时间戳值：设置为null（前滚后不需要）
            .put(BEFORE_PREFIX + ANY_NAME_13, TimestampTZColumn.ofNull(BEFORE_PREFIX + ANY_NAME_13)) // 添加提交前带时区时间戳值：设置为null（前滚后不需要）
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // 添加提交前事务ID：设置为null（前滚后不需要）
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT)) // 添加提交前准备时间：设置为null（前滚后不需要）
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT)) // 添加提交前提交时间：设置为null（前滚后不需要）
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE)) // 添加提交前状态：设置为null（前滚后不需要）
            .put(BEFORE_VERSION, IntColumn.ofNull(BEFORE_VERSION)) // 添加提交前版本号：设置为null（前滚后不需要）
            .build(); // 构建不可变的列映射
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回使用列映射和表元数据创建的事务结果对象
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态查询抛出异常时，执行返回最新结果并恢复类型的操作应该抛出CrudException
      execute_ReturnLatestResultAndRecoverType_CoordinatorExceptionByCoordinatorState_ShouldThrowCrudException()
          throws CoordinatorException, ExecutionException { // 方法声明可能抛出协调器异常和执行异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = mock(TransactionResult.class); // 创建事务结果的Mock对象
    when(transactionResult.getId()).thenReturn(ANY_ID_1); // 模拟：当获取事务ID时返回id1
    when(coordinator.getState(ANY_ID_1)).thenThrow(new CoordinatorException("error")); // 模拟：当获取协调器状态时抛出协调器异常

    // Act Assert // 注释：执行并断言阶段
    assertThatThrownBy( // 断言：当执行以下代码时应该抛出异常
            () ->
                executor.execute( // 执行恢复执行器的execute方法
                    snapshotKey, // 传入快照键
                    selection, // 传入选择操作
                    transactionResult, // 传入事务结果
                    ANY_ID_3, // 传入事务ID3
                    RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER)) // 传入恢复类型：返回最新结果并恢复
        .isInstanceOf(CrudException.class); // 断言：抛出的异常类型应该是CrudException

    // Verify no recovery attempted // 注释：验证没有尝试恢复
    verify(recovery, never()).recover(any(), any(), any()); // 验证：恢复处理器的recover方法从未被调用
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当事务未过期且协调器状态为空时，执行返回最新结果并恢复类型的操作应该抛出UncommittedRecordException
      execute_ReturnLatestResultAndRecoverType_TransactionNotExpiredAndNoCoordinatorState_ShouldThrowUncommittedRecordException()
          throws CoordinatorException, ExecutionException { // 方法声明可能抛出协调器异常和执行异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.empty()); // 模拟：当获取协调器状态时返回空Optional
    when(recovery.isTransactionExpired(transactionResult)).thenReturn(false); // 模拟：事务未过期

    // Act Assert // 注释：执行并断言阶段
    assertThatThrownBy( // 断言：当执行以下代码时应该抛出异常
            () ->
                executor.execute( // 执行恢复执行器的execute方法
                    snapshotKey, // 传入快照键
                    selection, // 传入选择操作
                    transactionResult, // 传入事务结果
                    ANY_ID_3, // 传入事务ID3
                    RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER)) // 传入恢复类型：返回最新结果并恢复
        .isInstanceOf(UncommittedRecordException.class); // 断言：抛出的异常类型应该是UncommittedRecordException

    // Verify no recovery attempted // 注释：验证没有尝试恢复
    verify(recovery, never()).recover(any(), any(), any()); // 验证：恢复处理器的recover方法从未被调用
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当事务已过期且协调器状态为空时，执行返回最新结果并恢复类型的操作应该执行回滚
      execute_ReturnLatestResultAndRecoverType_TransactionExpiredAndNoCoordinatorState_ShouldRollback()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.empty()); // 模拟：当获取协调器状态时返回空Optional
    when(recovery.isTransactionExpired(transactionResult)).thenReturn(true); // 模拟：事务已过期

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER); // 传入恢复类型：返回最新结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.empty())); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和空的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当事务已过期且协调器状态为空，记录没有提交前镜像时，执行返回最新结果并恢复类型的操作应该执行回滚
      execute_ReturnLatestResultAndRecoverType_TransactionExpiredAndNoCoordinatorState_RecordWithoutBeforeImage_ShouldRollback()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = // 准备一个没有提交前镜像的事务结果
        prepareResultWithoutBeforeImage(TransactionState.PREPARED); // 准备一个已准备状态且没有提交前镜像的事务结果
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.empty()); // 模拟：当获取协调器状态时返回空Optional
    when(recovery.isTransactionExpired(transactionResult)).thenReturn(true); // 模拟：事务已过期

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER); // 传入恢复类型：返回最新结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).isEmpty(); // 断言：恢复结果应该为空（因为没有提交前镜像可以回滚）
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.empty())); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和空的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已中止时，执行返回最新结果并恢复类型的操作应该执行回滚
      execute_ReturnLatestResultAndRecoverType_CoordinatorStateIsAborted_ShouldRollback()
      throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    Coordinator.State abortedState = new Coordinator.State(ANY_ID_2, TransactionState.ABORTED); // 创建一个已中止状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(abortedState)); // 模拟：当获取协调器状态时返回已中止状态

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER); // 传入恢复类型：返回最新结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(abortedState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已中止的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已中止且记录没有提交前镜像时，执行返回最新结果并恢复类型的操作应该执行回滚
      execute_ReturnLatestResultAndRecoverType_CoordinatorStateIsAborted_RecordWithoutBeforeImage_ShouldRollback()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = // 准备一个没有提交前镜像的事务结果
        prepareResultWithoutBeforeImage(TransactionState.PREPARED); // 准备一个已准备状态且没有提交前镜像的事务结果
    Coordinator.State abortedState = new Coordinator.State(ANY_ID_2, TransactionState.ABORTED); // 创建一个已中止状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(abortedState)); // 模拟：当获取协调器状态时返回已中止状态

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER); // 传入恢复类型：返回最新结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).isEmpty(); // 断言：恢复结果应该为空（因为没有提交前镜像可以回滚）
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(abortedState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已中止的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已提交且记录状态为已准备时，执行返回最新结果并恢复类型的操作应该执行提交
      execute_ReturnLatestResultAndRecoverType_CoordinatorStateIsCommitted_RecordWithPreparedState_ShouldCommit()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    Coordinator.State commitState = new Coordinator.State(ANY_ID_2, TransactionState.COMMITTED); // 创建一个已提交状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(commitState)); // 模拟：当获取协调器状态时返回已提交状态

    executor = spy(executor); // 创建恢复执行器的spy对象，用于模拟部分方法
    doReturn(ANY_TIME_MILLIS_4).when(executor).getCommittedAt(); // 模拟：当获取提交时间时返回400毫秒

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER); // 传入恢复类型：返回最新结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledForwardResult()); // 断言：恢复结果应该包含前滚后的结果
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(commitState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已提交的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已提交且记录状态为已删除时，执行返回最新结果并恢复类型的操作应该执行提交
      execute_ReturnLatestResultAndRecoverType_CoordinatorStateIsCommitted_RecordWithDeletedState_ShouldCommit()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.DELETED); // 准备一个已删除状态的事务结果
    Coordinator.State commitState = new Coordinator.State(ANY_ID_2, TransactionState.COMMITTED); // 创建一个已提交状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(commitState)); // 模拟：当获取协调器状态时返回已提交状态

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_LATEST_RESULT_AND_RECOVER); // 传入恢复类型：返回最新结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).isNotPresent(); // 断言：恢复结果应该不存在（因为记录已删除）
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(commitState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已提交的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态查询抛出异常时，执行返回已提交结果并恢复类型的操作应该在恢复Future中抛出由CrudException引起的ExecutionException
      execute_ReturnCommittedResultAndRecoverType_CoordinatorExceptionByCoordinatorState_ShouldThrowExecutionExceptionCausedByCrudExceptionByRecoveryFuture()
          throws CoordinatorException, ExecutionException, CrudException { // 方法声明可能抛出协调器异常、执行异常和CRUD异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    when(coordinator.getState(ANY_ID_2)).thenThrow(new CoordinatorException("error")); // 模拟：当获取协调器状态时抛出协调器异常

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Assert // 注释：断言阶段
    assertThatThrownBy(result.recoveryFuture::get) // 断言：当等待恢复Future完成时应该抛出异常
        .isInstanceOf(java.util.concurrent.ExecutionException.class) // 断言：抛出的异常类型应该是ExecutionException
        .hasCauseInstanceOf(CrudException.class); // 断言：异常的根本原因应该是CrudException

    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果

    // Verify no recovery attempted // 注释：验证没有尝试恢复
    verify(recovery, never()).recover(any(), any(), any()); // 验证：恢复处理器的recover方法从未被调用
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当事务未过期且协调器状态为空时，执行返回已提交结果并恢复类型的操作应该在恢复Future中抛出由UncommittedRecordException引起的ExecutionException
      execute_ReturnCommittedResultAndRecoverType_TransactionNotExpiredAndNoCoordinatorState_ShouldThrowExecutionExceptionCauseByUncommittedRecordException()
          throws CoordinatorException, ExecutionException, CrudException { // 方法声明可能抛出协调器异常、执行异常和CRUD异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    when(coordinator.getState(ANY_ID_1)).thenReturn(Optional.empty()); // 模拟：当获取协调器状态时返回空Optional
    when(recovery.isTransactionExpired(transactionResult)).thenReturn(false); // 模拟：事务未过期

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Assert // 注释：断言阶段
    assertThatThrownBy(result.recoveryFuture::get) // 断言：当等待恢复Future完成时应该抛出异常
        .isInstanceOf(java.util.concurrent.ExecutionException.class) // 断言：抛出的异常类型应该是ExecutionException
        .hasCauseInstanceOf(UncommittedRecordException.class); // 断言：异常的根本原因应该是UncommittedRecordException

    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果

    // Verify no recovery attempted // 注释：验证没有尝试恢复
    verify(recovery, never()).recover(any(), any(), any()); // 验证：恢复处理器的recover方法从未被调用
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当事务已过期且协调器状态为空时，执行返回已提交结果并恢复类型的操作应该执行回滚
      execute_ReturnCommittedResultAndRecoverType_TransactionExpiredAndNoCoordinatorState_ShouldRollback()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.empty()); // 模拟：当获取协调器状态时返回空Optional
    when(recovery.isTransactionExpired(transactionResult)).thenReturn(true); // 模拟：事务已过期

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.empty())); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和空的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当事务已过期且协调器状态为空，记录没有提交前镜像时，执行返回已提交结果并恢复类型的操作应该执行回滚
      execute_ReturnCommittedResultAndRecoverType_TransactionExpiredAndNoCoordinatorState_RecordWithoutBeforeImage_ShouldRollback()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = // 准备一个没有提交前镜像的事务结果
        prepareResultWithoutBeforeImage(TransactionState.PREPARED); // 准备一个已准备状态且没有提交前镜像的事务结果
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.empty()); // 模拟：当获取协调器状态时返回空Optional
    when(recovery.isTransactionExpired(transactionResult)).thenReturn(true); // 模拟：事务已过期

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).isEmpty(); // 断言：恢复结果应该为空（因为没有提交前镜像可以回滚）
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.empty())); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和空的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已中止时，执行返回已提交结果并恢复类型的操作应该执行回滚
      execute_ReturnCommittedResultAndRecoverType_CoordinatorStateIsAborted_ShouldRollback()
      throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    Coordinator.State abortedState = new Coordinator.State(ANY_ID_2, TransactionState.ABORTED); // 创建一个已中止状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(abortedState)); // 模拟：当获取协调器状态时返回已中止状态

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(abortedState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已中止的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已中止且记录没有提交前镜像时，执行返回已提交结果并恢复类型的操作应该执行回滚
      execute_ReturnCommittedResultAndRecoverType_CoordinatorStateIsAborted_RecordWithoutBeforeImage_ShouldRollback()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = // 准备一个没有提交前镜像的事务结果
        prepareResultWithoutBeforeImage(TransactionState.PREPARED); // 准备一个已准备状态且没有提交前镜像的事务结果
    Coordinator.State abortedState = new Coordinator.State(ANY_ID_2, TransactionState.ABORTED); // 创建一个已中止状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(abortedState)); // 模拟：当获取协调器状态时返回已中止状态

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).isEmpty(); // 断言：恢复结果应该为空（因为没有提交前镜像可以回滚）
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(abortedState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已中止的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已提交且记录状态为已准备时，执行返回已提交结果并恢复类型的操作应该执行提交
      execute_ReturnCommittedResultAndRecoverType_CoordinatorStateIsCommitted_RecordWithPreparedState_ShouldCommit()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果
    Coordinator.State commitState = new Coordinator.State(ANY_ID_2, TransactionState.COMMITTED); // 创建一个已提交状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(commitState)); // 模拟：当获取协调器状态时返回已提交状态

    executor = spy(executor); // 创建恢复执行器的spy对象，用于模拟部分方法
    doReturn(ANY_TIME_MILLIS_4).when(executor).getCommittedAt(); // 模拟：当获取提交时间时返回400毫秒

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(commitState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已提交的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当协调器状态为已提交且记录状态为已删除时，执行返回已提交结果并恢复类型的操作应该执行提交
      execute_ReturnCommittedResultAndRecoverType_CoordinatorStateIsCommitted_RecordWithDeletedState_ShouldCommit()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.DELETED); // 准备一个已删除状态的事务结果
    Coordinator.State commitState = new Coordinator.State(ANY_ID_2, TransactionState.COMMITTED); // 创建一个已提交状态的协调器状态对象
    when(coordinator.getState(ANY_ID_2)).thenReturn(Optional.of(commitState)); // 模拟：当获取协调器状态时返回已提交状态

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_RECOVER); // 传入恢复类型：返回已提交结果并恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果
    verify(recovery).recover(eq(selection), eq(transactionResult), eq(Optional.of(commitState))); // 验证：恢复处理器的recover方法被调用，参数为选择操作、事务结果和已提交的协调器状态
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当记录没有提交前镜像时，执行返回已提交结果且不恢复类型的操作不应该执行恢复
      execute_ReturnCommittedResultAndNotRecoverType_RecordWithoutBeforeImage_ShouldNotRecover()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = // 准备一个没有提交前镜像的事务结果
        prepareResultWithoutBeforeImage(TransactionState.PREPARED); // 准备一个已准备状态且没有提交前镜像的事务结果

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_NOT_RECOVER); // 传入恢复类型：返回已提交结果且不恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).isEmpty(); // 断言：恢复结果应该为空（因为没有提交前镜像）

    // Verify no recovery attempted // 注释：验证没有尝试恢复
    verify(recovery, never()).recover(any(), any(), any()); // 验证：恢复处理器的recover方法从未被调用
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当记录状态为已准备时，执行返回已提交结果且不恢复类型的操作不应该执行恢复
      execute_ReturnCommittedResultAndNotRecoverType_RecordWithPreparedState_ShouldNotRecover()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.PREPARED); // 准备一个已准备状态的事务结果

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_NOT_RECOVER); // 传入恢复类型：返回已提交结果且不恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果

    // Verify no recovery attempted // 注释：验证没有尝试恢复
    verify(recovery, never()).recover(any(), any(), any()); // 验证：恢复处理器的recover方法从未被调用
  }

  @Test // 注解：标记这是一个测试方法
  public void // 测试方法：当记录状态为已删除时，执行返回已提交结果且不恢复类型的操作不应该执行恢复
      execute_ReturnCommittedResultAndNotRecoverType_RecordWithDeletedState_ShouldNotRecover()
          throws Exception { // 方法声明可能抛出通用异常
    // Arrange // 注释：测试准备阶段
    TransactionResult transactionResult = prepareResult(TransactionState.DELETED); // 准备一个已删除状态的事务结果

    // Act // 注释：执行阶段
    RecoveryExecutor.Result result = // 调用恢复执行器的execute方法并获取结果
        executor.execute( // 执行恢复执行器的execute方法
            snapshotKey, // 传入快照键
            selection, // 传入选择操作
            transactionResult, // 传入事务结果
            ANY_ID_3, // 传入事务ID3
            RecoveryExecutor.RecoveryType.RETURN_COMMITTED_RESULT_AND_NOT_RECOVER); // 传入恢复类型：返回已提交结果且不恢复

    // Wait for recovery to complete // 注释：等待恢复完成
    result.recoveryFuture.get(); // 阻塞等待恢复Future完成

    // Assert // 注释：断言阶段
    assertThat(result.recoveredResult).hasValue(prepareRolledBackResult()); // 断言：恢复结果应该包含回滚后的结果

    // Verify no recovery attempted // 注释：验证没有尝试恢复
    verify(recovery, never()).recover(any(), any(), any()); // 验证：恢复处理器的recover方法从未被调用
  }
}