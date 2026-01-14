package com.scalar.db.transaction.consensuscommit;

import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_COMMITTED_AT;
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_ID;
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREFIX;
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREPARED_AT;
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_STATE;
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_VERSION;
import static com.scalar.db.transaction.consensuscommit.Attribute.COMMITTED_AT;
import static com.scalar.db.transaction.consensuscommit.Attribute.ID;
import static com.scalar.db.transaction.consensuscommit.Attribute.PREPARED_AT;
import static com.scalar.db.transaction.consensuscommit.Attribute.STATE;
import static com.scalar.db.transaction.consensuscommit.Attribute.VERSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.ConditionBuilder;
import com.scalar.db.api.Consistency;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.Get;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutBuilder;
import com.scalar.db.api.Scan;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.TransactionState;
import com.scalar.db.common.ResultImpl;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.util.ScalarDbUtils;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class RollbackMutationComposerTest { // 测试类：用于测试RollbackMutationComposer类的功能，该类负责在事务回滚时构建回滚变更操作
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 测试用的命名空间名称常量
  private static final String ANY_TABLE_NAME = "table"; // 测试用的表名常量
  private static final String ANY_ID_1 = "id1"; // 测试用的第一个事务ID常量
  private static final String ANY_ID_2 = "id2"; // 测试用的第二个事务ID常量
  private static final long ANY_TIME_MILLIS_1 = 100; // 测试用的第一个时间戳常量（毫秒）
  private static final long ANY_TIME_MILLIS_2 = 200; // 测试用的第二个时间戳常量（毫秒）
  private static final long ANY_TIME_MILLIS_3 = 300; // 测试用的第三个时间戳常量（毫秒）
  private static final String ANY_NAME_1 = "name1"; // 测试用的第一个列名常量（TEXT类型，分区键）
  private static final String ANY_NAME_2 = "name2"; // 测试用的第二个列名常量（TEXT类型，聚类键）
  private static final String ANY_NAME_3 = "name3"; // 测试用的第三个列名常量（INT类型）
  private static final String ANY_NAME_4 = "name4"; // 测试用的第四个列名常量（BOOLEAN类型）
  private static final String ANY_NAME_5 = "name5"; // 测试用的第五个列名常量（BIGINT类型）
  private static final String ANY_NAME_6 = "name6"; // 测试用的第六个列名常量（FLOAT类型）
  private static final String ANY_NAME_7 = "name7"; // 测试用的第七个列名常量（DOUBLE类型）
  private static final String ANY_NAME_8 = "name8"; // 测试用的第八个列名常量（TEXT类型）
  private static final String ANY_NAME_9 = "name9"; // 测试用的第九个列名常量（BLOB类型）
  private static final String ANY_NAME_10 = "name10"; // 测试用的第十个列名常量（DATE类型）
  private static final String ANY_NAME_11 = "name11"; // 测试用的第十一个列名常量（TIME类型）
  private static final String ANY_NAME_12 = "name12"; // 测试用的第十二个列名常量（TIMESTAMP类型）
  private static final String ANY_NAME_13 = "name13"; // 测试用的第十三个列名常量（TIMESTAMPTZ类型）
  private static final String ANY_TEXT_1 = "text1"; // 测试用的第一个TEXT值常量
  private static final String ANY_TEXT_2 = "text2"; // 测试用的第二个TEXT值常量
  private static final String ANY_TEXT_3 = "text3"; // 测试用的第三个TEXT值常量
  private static final String ANY_TEXT_4 = "text4"; // 测试用的第四个TEXT值常量
  private static final int ANY_INT_1 = 100; // 测试用的第一个INT值常量
  private static final int ANY_INT_2 = 200; // 测试用的第二个INT值常量
  private static final int ANY_INT_3 = 300; // 测试用的第三个INT值常量
  private static final long ANY_BIGINT_1 = 1000L; // 测试用的第一个BIGINT值常量
  private static final long ANY_BIGINT_2 = 2000L; // 测试用的第二个BIGINT值常量
  private static final long ANY_BIGINT_3 = 3000L; // 测试用的第三个BIGINT值常量
  private static final float ANY_FLOAT_1 = 1.23f; // 测试用的第一个FLOAT值常量
  private static final float ANY_FLOAT_2 = 4.56f; // 测试用的第二个FLOAT值常量
  private static final float ANY_FLOAT_3 = 7.89f; // 测试用的第三个FLOAT值常量
  private static final double ANY_DOUBLE_1 = 7.89; // 测试用的第一个DOUBLE值常量
  private static final double ANY_DOUBLE_2 = 0.12; // 测试用的第二个DOUBLE值常量
  private static final double ANY_DOUBLE_3 = 3.45; // 测试用的第三个DOUBLE值常量
  private static final byte[] ANY_BLOB_1 = new byte[] {1, 2, 3}; // 测试用的第一个BLOB值常量
  private static final byte[] ANY_BLOB_2 = new byte[] {4, 5, 6}; // 测试用的第二个BLOB值常量
  private static final byte[] ANY_BLOB_3 = new byte[] {7, 8, 9}; // 测试用的第三个BLOB值常量
  private static final LocalDate ANY_DATE_1 = LocalDate.of(2020, 1, 1); // 测试用的第一个DATE值常量
  private static final LocalDate ANY_DATE_2 = LocalDate.of(2021, 1, 1); // 测试用的第二个DATE值常量
  private static final LocalDate ANY_DATE_3 = LocalDate.of(2022, 1, 1); // 测试用的第三个DATE值常量
  private static final LocalTime ANY_TIME_1 = LocalTime.of(12, 0, 0); // 测试用的第一个TIME值常量
  private static final LocalTime ANY_TIME_2 = LocalTime.of(13, 0, 0); // 测试用的第二个TIME值常量
  private static final LocalTime ANY_TIME_3 = LocalTime.of(14, 0, 0); // 测试用的第三个TIME值常量
  private static final LocalDateTime ANY_TIMESTAMP_1 = LocalDateTime.of(2020, 1, 1, 12, 0, 0); // 测试用的第一个TIMESTAMP值常量
  private static final LocalDateTime ANY_TIMESTAMP_2 = LocalDateTime.of(2021, 1, 1, 13, 0, 0); // 测试用的第二个TIMESTAMP值常量
  private static final LocalDateTime ANY_TIMESTAMP_3 = LocalDateTime.of(2022, 1, 1, 14, 0, 0); // 测试用的第三个TIMESTAMP值常量
  private static final Instant ANY_TIMESTAMPTZ_1 = // 测试用的第一个TIMESTAMPTZ值常量（带时区的时间戳）
      LocalDateTime.of(2020, 1, 1, 12, 0, 0).toInstant(ZoneOffset.UTC);
  private static final Instant ANY_TIMESTAMPTZ_2 = // 测试用的第二个TIMESTAMPTZ值常量（带时区的时间戳）
      LocalDateTime.of(2021, 1, 1, 13, 0, 0).toInstant(ZoneOffset.UTC);
  private static final Instant ANY_TIMESTAMPTZ_3 = // 测试用的第三个TIMESTAMPTZ值常量（带时区的时间戳）
      LocalDateTime.of(2022, 1, 1, 14, 0, 0).toInstant(ZoneOffset.UTC);

  private static final TableMetadata TABLE_METADATA = // 静态常量：构建事务表的元数据，包含13种数据类型的列定义
      ConsensusCommitUtils.buildTransactionTableMetadata(
          TableMetadata.newBuilder()
              .addColumn(ANY_NAME_1, DataType.TEXT)
              .addColumn(ANY_NAME_2, DataType.TEXT)
              .addColumn(ANY_NAME_3, DataType.INT)
              .addColumn(ANY_NAME_4, DataType.BOOLEAN)
              .addColumn(ANY_NAME_5, DataType.BIGINT)
              .addColumn(ANY_NAME_6, DataType.FLOAT)
              .addColumn(ANY_NAME_7, DataType.DOUBLE)
              .addColumn(ANY_NAME_8, DataType.TEXT)
              .addColumn(ANY_NAME_9, DataType.BLOB)
              .addColumn(ANY_NAME_10, DataType.DATE)
              .addColumn(ANY_NAME_11, DataType.TIME)
              .addColumn(ANY_NAME_12, DataType.TIMESTAMP)
              .addColumn(ANY_NAME_13, DataType.TIMESTAMPTZ)
              .addPartitionKey(ANY_NAME_1)
              .addClusteringKey(ANY_NAME_2)
              .build());

  private RollbackMutationComposer composer; // 被测试的RollbackMutationComposer实例，用于构建回滚变更操作
  @Mock private DistributedStorage storage; // Mock的分布式存储对象，用于模拟底层存储操作
  @Mock private TransactionTableMetadataManager tableMetadataManager; // Mock的事务表元数据管理器，用于获取事务表元数据

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock对象

    // Arrange
    when(tableMetadataManager.getTransactionTableMetadata(any())) // Mock配置：当调用getTransactionTableMetadata方法时返回包含TABLE_METADATA的TransactionTableMetadata对象
        .thenReturn(new TransactionTableMetadata(TABLE_METADATA));
    composer = new RollbackMutationComposer(ANY_ID_2, storage, tableMetadataManager); // 创建RollbackMutationComposer实例，传入事务ID、存储和元数据管理器
  }

  private Get prepareGet() { // 辅助方法：准备一个Get操作对象，用于测试查询操作
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    return Get.newBuilder() // 使用构建器模式创建Get对象
        .namespace(ANY_NAMESPACE_NAME)
        .table(ANY_TABLE_NAME)
        .partitionKey(partitionKey)
        .clusteringKey(clusteringKey)
        .consistency(Consistency.LINEARIZABLE)
        .build();
  }

  private Scan prepareScan() { // 辅助方法：准备一个Scan操作对象，用于测试扫描操作
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    return Scan.newBuilder() // 使用构建器模式创建Scan对象
        .namespace(ANY_NAMESPACE_NAME)
        .table(ANY_TABLE_NAME)
        .partitionKey(partitionKey)
        .consistency(Consistency.LINEARIZABLE)
        .build();
  }

  private Put preparePut() { // 辅助方法：准备一个Put操作对象，用于测试插入/更新操作（带聚类键）
    return Put.newBuilder() // 使用构建器模式创建Put对象
        .namespace(ANY_NAMESPACE_NAME)
        .table(ANY_TABLE_NAME)
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1))
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2))
        .intValue(ANY_NAME_3, ANY_INT_3)
        .booleanValue(ANY_NAME_4, false)
        .bigIntValue(ANY_NAME_5, ANY_BIGINT_3)
        .floatValue(ANY_NAME_6, ANY_FLOAT_3)
        .doubleValue(ANY_NAME_7, ANY_DOUBLE_3)
        .textValue(ANY_NAME_8, ANY_TEXT_4)
        .blobValue(ANY_NAME_9, ANY_BLOB_3)
        .dateValue(ANY_NAME_10, ANY_DATE_3)
        .timeValue(ANY_NAME_11, ANY_TIME_3)
        .timestampValue(ANY_NAME_12, ANY_TIMESTAMP_3)
        .timestampTZValue(ANY_NAME_13, ANY_TIMESTAMPTZ_3)
        .build();
  }

  private Put preparePutWithoutCk() { // 辅助方法：准备一个Put操作对象，用于测试插入/更新操作（不带聚类键）
    return Put.newBuilder() // 使用构建器模式创建Put对象，不设置聚类键
        .namespace(ANY_NAMESPACE_NAME)
        .table(ANY_TABLE_NAME)
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1))
        .intValue(ANY_NAME_3, ANY_INT_3)
        .booleanValue(ANY_NAME_4, false)
        .bigIntValue(ANY_NAME_5, ANY_BIGINT_3)
        .floatValue(ANY_NAME_6, ANY_FLOAT_3)
        .doubleValue(ANY_NAME_7, ANY_DOUBLE_3)
        .textValue(ANY_NAME_8, ANY_TEXT_4)
        .blobValue(ANY_NAME_9, ANY_BLOB_3)
        .dateValue(ANY_NAME_10, ANY_DATE_3)
        .timeValue(ANY_NAME_11, ANY_TIME_3)
        .timestampValue(ANY_NAME_12, ANY_TIMESTAMP_3)
        .timestampTZValue(ANY_NAME_13, ANY_TIMESTAMPTZ_3)
        .build();
  }

  private TransactionResult prepareResult(TransactionState state) { // 辅助方法：准备一个事务结果对象，包含完整的after image和before image元数据
    ImmutableMap<String, Column<?>> columns = // 构建列映射，包含所有列的值
        ImmutableMap.<String, Column<?>>builder()
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1))
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2))
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2))
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, true))
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_2))
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_2))
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_2))
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_4))
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_2))
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_2))
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_2))
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_2))
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_2))
            .put(ID, TextColumn.of(ID, ANY_ID_2)) // 当前事务ID
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_3)) // 准备时间
            .put(STATE, IntColumn.of(STATE, state.get())) // 事务状态
            .put(VERSION, IntColumn.of(VERSION, 1)) // 版本号
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.of(BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // before image列值
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.of(BEFORE_PREFIX + ANY_NAME_4, false))
            .put(
                BEFORE_PREFIX + ANY_NAME_5,
                BigIntColumn.of(BEFORE_PREFIX + ANY_NAME_5, ANY_BIGINT_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_6, FloatColumn.of(BEFORE_PREFIX + ANY_NAME_6, ANY_FLOAT_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_7,
                DoubleColumn.of(BEFORE_PREFIX + ANY_NAME_7, ANY_DOUBLE_1))
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.of(BEFORE_PREFIX + ANY_NAME_8, ANY_TEXT_3))
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.of(BEFORE_PREFIX + ANY_NAME_9, ANY_BLOB_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_10, DateColumn.of(BEFORE_PREFIX + ANY_NAME_10, ANY_DATE_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_11, TimeColumn.of(BEFORE_PREFIX + ANY_NAME_11, ANY_TIME_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_12,
                TimestampColumn.of(BEFORE_PREFIX + ANY_NAME_12, ANY_TIMESTAMP_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_13,
                TimestampTZColumn.of(BEFORE_PREFIX + ANY_NAME_13, ANY_TIMESTAMPTZ_1))
            .put(BEFORE_ID, TextColumn.of(BEFORE_ID, ANY_ID_1)) // before image的事务ID
            .put(BEFORE_PREPARED_AT, BigIntColumn.of(BEFORE_PREPARED_AT, ANY_TIME_MILLIS_1)) // before image的准备时间
            .put(BEFORE_COMMITTED_AT, BigIntColumn.of(BEFORE_COMMITTED_AT, ANY_TIME_MILLIS_2)) // before image的提交时间
            .put(BEFORE_STATE, IntColumn.of(BEFORE_STATE, TransactionState.COMMITTED.get())) // before image的事务状态
            .put(BEFORE_VERSION, IntColumn.of(BEFORE_VERSION, 1)) // before image的版本号
            .build();
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回事务结果对象
  }

  private TransactionResult prepareInitialResult(String id, TransactionState state) { // 辅助方法：准备初始事务结果对象，before image元数据为null
    ImmutableMap.Builder<String, Column<?>> builder = // 构建列映射
        ImmutableMap.<String, Column<?>>builder()
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1))
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2))
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_1))
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, false))
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_1))
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_1))
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_1))
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_3))
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_1))
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_1))
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_1))
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_1))
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_1))
            .put(ID, TextColumn.of(ID, id)) // 当前事务ID
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_1)) // 准备时间
            .put(STATE, IntColumn.of(STATE, state.get())) // 事务状态
            .put(VERSION, IntColumn.of(VERSION, 1)) // 版本号
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_3)) // before image列值为null
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.ofNull(BEFORE_PREFIX + ANY_NAME_4))
            .put(BEFORE_PREFIX + ANY_NAME_5, BigIntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_5))
            .put(BEFORE_PREFIX + ANY_NAME_6, FloatColumn.ofNull(BEFORE_PREFIX + ANY_NAME_6))
            .put(BEFORE_PREFIX + ANY_NAME_7, DoubleColumn.ofNull(BEFORE_PREFIX + ANY_NAME_7))
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.ofNull(BEFORE_PREFIX + ANY_NAME_8))
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.ofNull(BEFORE_PREFIX + ANY_NAME_9))
            .put(BEFORE_PREFIX + ANY_NAME_10, DateColumn.ofNull(BEFORE_PREFIX + ANY_NAME_10))
            .put(BEFORE_PREFIX + ANY_NAME_11, TimeColumn.ofNull(BEFORE_PREFIX + ANY_NAME_11))
            .put(BEFORE_PREFIX + ANY_NAME_12, TimestampColumn.ofNull(BEFORE_PREFIX + ANY_NAME_12))
            .put(BEFORE_PREFIX + ANY_NAME_13, TimestampTZColumn.ofNull(BEFORE_PREFIX + ANY_NAME_13))
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // before image元数据为null
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT))
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT))
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE))
            .put(BEFORE_VERSION, IntColumn.ofNull(BEFORE_VERSION));
    if (state.equals(TransactionState.COMMITTED)) { // 如果事务状态为已提交，则添加提交时间
      builder.put(COMMITTED_AT, BigIntColumn.of(COMMITTED_AT, ANY_TIME_MILLIS_2));
    }
    return new TransactionResult(new ResultImpl(builder.build(), TABLE_METADATA)); // 返回事务结果对象
  }

  private TransactionResult prepareResultWithNullMetadata(TransactionState state) { // 辅助方法：准备元数据解耦的事务结果对象，before image元数据为null但BEFORE_VERSION为0
    ImmutableMap<String, Column<?>> columns = // 构建列映射
        ImmutableMap.<String, Column<?>>builder()
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1))
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2))
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2))
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, true))
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_2))
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_2))
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_2))
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_4))
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_2))
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_2))
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_2))
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_2))
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_2))
            .put(ID, TextColumn.of(ID, ANY_ID_2)) // 当前事务ID
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_1)) // 准备时间
            .put(COMMITTED_AT, BigIntColumn.of(COMMITTED_AT, ANY_TIME_MILLIS_1)) // 提交时间
            .put(STATE, IntColumn.of(STATE, state.get())) // 事务状态
            .put(VERSION, IntColumn.of(VERSION, 1)) // 版本号
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.of(BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // before image列值
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.of(BEFORE_PREFIX + ANY_NAME_4, false))
            .put(
                BEFORE_PREFIX + ANY_NAME_5,
                BigIntColumn.of(BEFORE_PREFIX + ANY_NAME_5, ANY_BIGINT_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_6, FloatColumn.of(BEFORE_PREFIX + ANY_NAME_6, ANY_FLOAT_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_7,
                DoubleColumn.of(BEFORE_PREFIX + ANY_NAME_7, ANY_DOUBLE_1))
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.of(BEFORE_PREFIX + ANY_NAME_8, ANY_TEXT_3))
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.of(BEFORE_PREFIX + ANY_NAME_9, ANY_BLOB_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_10, DateColumn.of(BEFORE_PREFIX + ANY_NAME_10, ANY_DATE_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_11, TimeColumn.of(BEFORE_PREFIX + ANY_NAME_11, ANY_TIME_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_12,
                TimestampColumn.of(BEFORE_PREFIX + ANY_NAME_12, ANY_TIMESTAMP_1))
            .put(
                BEFORE_PREFIX + ANY_NAME_13,
                TimestampTZColumn.of(BEFORE_PREFIX + ANY_NAME_13, ANY_TIMESTAMPTZ_1))
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // before image元数据为null
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT))
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT))
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE))
            .put(BEFORE_VERSION, IntColumn.of(BEFORE_VERSION, 0)) // 元数据解耦时BEFORE_VERSION为0
            .build();
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回事务结果对象
  }

  private TransactionResult prepareInitialResultWithNullMetadata() { // 辅助方法：准备初始的元数据解耦事务结果对象，所有元数据为null
    ImmutableMap<String, Column<?>> columns = // 构建列映射，所有元数据字段为null
        ImmutableMap.<String, Column<?>>builder()
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1))
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2))
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_1))
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, false))
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT_1))
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT_1))
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE_1))
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_3))
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB_1))
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE_1))
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME_1))
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP_1))
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ_1))
            .put(ID, TextColumn.ofNull(ID)) // 事务ID为null
            .put(PREPARED_AT, BigIntColumn.ofNull(PREPARED_AT)) // 准备时间为null
            .put(COMMITTED_AT, BigIntColumn.ofNull(COMMITTED_AT)) // 提交时间为null
            .put(STATE, IntColumn.ofNull(STATE)) // 事务状态为null
            .put(VERSION, IntColumn.ofNull(VERSION)) // 版本号为null
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_3)) // before image列值为null
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.ofNull(BEFORE_PREFIX + ANY_NAME_4))
            .put(BEFORE_PREFIX + ANY_NAME_5, BigIntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_5))
            .put(BEFORE_PREFIX + ANY_NAME_6, FloatColumn.ofNull(BEFORE_PREFIX + ANY_NAME_6))
            .put(BEFORE_PREFIX + ANY_NAME_7, DoubleColumn.ofNull(BEFORE_PREFIX + ANY_NAME_7))
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.ofNull(BEFORE_PREFIX + ANY_NAME_8))
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.ofNull(BEFORE_PREFIX + ANY_NAME_9))
            .put(BEFORE_PREFIX + ANY_NAME_10, DateColumn.ofNull(BEFORE_PREFIX + ANY_NAME_10))
            .put(BEFORE_PREFIX + ANY_NAME_11, TimeColumn.ofNull(BEFORE_PREFIX + ANY_NAME_11))
            .put(BEFORE_PREFIX + ANY_NAME_12, TimestampColumn.ofNull(BEFORE_PREFIX + ANY_NAME_12))
            .put(BEFORE_PREFIX + ANY_NAME_13, TimestampTZColumn.ofNull(BEFORE_PREFIX + ANY_NAME_13))
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // before image元数据为null
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT))
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT))
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE))
            .put(BEFORE_VERSION, IntColumn.ofNull(BEFORE_VERSION))
            .build();
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回事务结果对象
  }

  private List<Column<?>> extractAfterColumns(TransactionResult result) { // 辅助方法：从事务结果中提取after image列（不包括键列）
    List<Column<?>> columns = new ArrayList<>(); // 创建列列表
    result
        .getColumns() // 获取所有列
        .forEach(
            (k, v) -> {
              if (ConsensusCommitUtils.isAfterImageColumn(k, TABLE_METADATA) // 判断是否为after image列
                  && !TABLE_METADATA.getPartitionKeyNames().contains(k) // 排除分区键
                  && !TABLE_METADATA.getClusteringKeyNames().contains(k)) { // 排除聚类键
                columns.add(v); // 添加到列列表
              }
            });
    return columns; // 返回after image列列表
  }

  @Test
  public void add_GetAndPreparedResultByThisGiven_ShouldComposePut() throws ExecutionException { // 测试方法：当Get操作和当前事务的PREPARED状态结果被添加时，应该构建Put操作（回滚到before image）
    // Arrange
    TransactionResult result = prepareResult(TransactionState.PREPARED); // 准备PREPARED状态的事务结果
    Get get = prepareGet(); // 准备Get操作

    // Act
    composer.add(get, result); // 将Get操作和结果添加到composer

    // Assert
    Put actual = (Put) composer.get().get(0); // 获取composer生成的第一个Put操作
    PutBuilder.Buildable builder = // 构建预期的Put操作
        Put.newBuilder()
            .namespace(get.forNamespace().get())
            .table(get.forTable().get())
            .partitionKey(get.getPartitionKey())
            .clusteringKey(get.getClusteringKey().orElse(null))
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE)
                            .isEqualToInt(TransactionState.PREPARED.get())) // 且事务状态为PREPARED
                    .build());
    extractAfterColumns(prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED)) // 提取初始结果的after image列
        .forEach(builder::value); // 将after image列值设置为Put操作的值
    Put expected = // 构建完整的预期Put操作
        builder
            .textValue(BEFORE_ID, null) // 清除before image元数据
            .intValue(BEFORE_STATE, null)
            .intValue(BEFORE_VERSION, null)
            .bigIntValue(BEFORE_PREPARED_AT, null)
            .bigIntValue(BEFORE_COMMITTED_AT, null)
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 清除before image列值
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null)
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null)
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null)
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null)
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null)
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null)
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null)
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null)
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null)
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null)
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Put操作与预期相等
  }

  @Test
  public void add_GetAndDeletedResultByThisGiven_ShouldComposePut() throws ExecutionException { // 测试方法：当Get操作和当前事务的DELETED状态结果被添加时，应该构建Put操作（回滚到before image）
    // Arrange
    TransactionResult result = prepareResult(TransactionState.DELETED); // 准备DELETED状态的事务结果
    Get get = prepareGet(); // 准备Get操作

    // Act
    composer.add(get, result); // 将Get操作和结果添加到composer

    // Assert
    Put actual = (Put) composer.get().get(0); // 获取composer生成的第一个Put操作
    PutBuilder.Buildable builder = // 构建预期的Put操作
        Put.newBuilder()
            .namespace(get.forNamespace().get())
            .table(get.forTable().get())
            .partitionKey(get.getPartitionKey())
            .clusteringKey(get.getClusteringKey().orElse(null))
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 且事务状态为DELETED
                    .build());
    extractAfterColumns(prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED)) // 提取初始结果的after image列
        .forEach(builder::value); // 将after image列值设置为Put操作的值
    Put expected = // 构建完整的预期Put操作
        builder
            .textValue(BEFORE_ID, null) // 清除before image元数据
            .intValue(BEFORE_STATE, null)
            .intValue(BEFORE_VERSION, null)
            .bigIntValue(BEFORE_PREPARED_AT, null)
            .bigIntValue(BEFORE_COMMITTED_AT, null)
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 清除before image列值
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null)
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null)
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null)
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null)
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null)
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null)
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null)
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null)
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null)
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null)
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Put操作与预期相等
  }

  @Test
  public void add_GetAndPreparedResultWithNullMetadataByThisGiven_ShouldComposePut() // 测试方法：当Get操作和元数据解耦的PREPARED状态结果被添加时，应该构建Put操作
      throws ExecutionException {
    // Arrange
    TransactionResult result = prepareResultWithNullMetadata(TransactionState.PREPARED); // 准备元数据解耦的PREPARED状态事务结果
    Get get = prepareGet(); // 准备Get操作

    // Act
    composer.add(get, result); // 将Get操作和结果添加到composer

    // Assert
    Put actual = (Put) composer.get().get(0); // 获取composer生成的第一个Put操作
    PutBuilder.Buildable builder = // 构建预期的Put操作
        Put.newBuilder()
            .namespace(get.forNamespace().get())
            .table(get.forTable().get())
            .partitionKey(get.getPartitionKey())
            .clusteringKey(get.getClusteringKey().get())
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE)
                            .isEqualToInt(TransactionState.PREPARED.get())) // 且事务状态为PREPARED
                    .build());
    extractAfterColumns(prepareInitialResultWithNullMetadata()).forEach(builder::value); // 提取元数据解耦结果的after image列
    Put expected = // 构建完整的预期Put操作
        builder
            .textValue(BEFORE_ID, null) // 清除before image元数据
            .intValue(BEFORE_STATE, null)
            .intValue(BEFORE_VERSION, null)
            .bigIntValue(BEFORE_PREPARED_AT, null)
            .bigIntValue(BEFORE_COMMITTED_AT, null)
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 清除before image列值
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null)
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null)
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null)
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null)
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null)
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null)
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null)
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null)
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null)
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null)
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Put操作与预期相等
  }

  @Test
  public void add_PutAndNullResultGivenAndOldResultGivenFromStorage_ShouldDoNothing() // 测试方法：当Put操作和null结果被添加，且存储中存在旧结果时，应该不执行任何操作
      throws ExecutionException {
    // Arrange
    TransactionResult result = prepareInitialResult(ANY_ID_1, TransactionState.PREPARED); // 准备初始的PREPARED状态事务结果
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result)); // Mock配置：存储返回旧结果
    Put put = preparePut(); // 准备Put操作

    // Act
    composer.add(put, null); // 将Put操作和null结果添加到composer

    // Assert
    assertThat(composer.get().size()).isEqualTo(0); // 断言composer生成的操作列表为空
    verify(storage).get(any(Get.class)); // 验证调用了storage.get方法
  }

  @Test
  public void add_PutWithoutCkAndNullResultGivenAndOldResultGivenFromStorage_ShouldDoNothing() // 测试方法：当不带聚类键的Put操作和null结果被添加，且存储中存在旧结果时，应该不执行任何操作
      throws ExecutionException {
    // Arrange
    TransactionResult result = prepareInitialResult(ANY_ID_1, TransactionState.PREPARED); // 准备初始的PREPARED状态事务结果
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result)); // Mock配置：存储返回旧结果
    Put put = preparePutWithoutCk(); // 准备不带聚类键的Put操作

    // Act
    composer.add(put, null); // 将Put操作和null结果添加到composer

    // Assert
    assertThat(composer.get().size()).isEqualTo(0); // 断言composer生成的操作列表为空
    verify(storage).get(any(Get.class)); // 验证调用了storage.get方法
  }

  @Test
  public void add_PutAndNullResultGivenAndEmptyResultGivenFromStorage_ShouldDoNothing() // 测试方法：当Put操作和null结果被添加，且存储中不存在结果时，应该不执行任何操作
      throws ExecutionException {
    // Arrange
    when(storage.get(any(Get.class))).thenReturn(Optional.empty()); // Mock配置：存储返回空结果
    Put put = preparePut(); // 准备Put操作

    // Act
    composer.add(put, null); // 将Put操作和null结果添加到composer

    // Assert
    assertThat(composer.get().size()).isEqualTo(0); // 断言composer生成的操作列表为空
    verify(storage).get(any(Get.class)); // 验证调用了storage.get方法
  }

  @Test
  public void add_PutAndResultFromSnapshotGivenAndPreparedResultGivenFromStorage_ShouldComposePut() // 测试方法：当Put操作和快照中的结果被添加，且存储中返回PREPARED状态的结果时，应该构建Put操作
      throws ExecutionException {
    // Arrange
    TransactionResult resultInSnapshot = prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED); // 准备快照中的COMMITTED状态事务结果
    TransactionResult result = prepareResult(TransactionState.PREPARED); // 准备存储中的PREPARED状态事务结果
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result)); // Mock配置：存储返回PREPARED状态结果
    Put put = preparePut(); // 准备Put操作

    // Act
    composer.add(put, resultInSnapshot); // 将Put操作和快照结果添加到composer

    // Assert
    Put actual = (Put) composer.get().get(0); // 获取composer生成的第一个Put操作
    PutBuilder.Buildable builder = // 构建预期的Put操作
        Put.newBuilder()
            .namespace(put.forNamespace().get())
            .table(put.forTable().get())
            .partitionKey(put.getPartitionKey())
            .clusteringKey(put.getClusteringKey().orElse(null))
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE)
                            .isEqualToInt(TransactionState.PREPARED.get())) // 且事务状态为PREPARED
                    .build());
    extractAfterColumns(prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED)) // 提取初始结果的after image列
        .forEach(builder::value); // 将after image列值设置为Put操作的值
    Put expected = // 构建完整的预期Put操作
        builder
            .textValue(BEFORE_ID, null) // 清除before image元数据
            .intValue(BEFORE_STATE, null)
            .intValue(BEFORE_VERSION, null)
            .bigIntValue(BEFORE_PREPARED_AT, null)
            .bigIntValue(BEFORE_COMMITTED_AT, null)
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 清除before image列值
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null)
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null)
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null)
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null)
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null)
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null)
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null)
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null)
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null)
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null)
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Put操作与预期相等
    verify(storage).get(any(Get.class)); // 验证调用了storage.get方法
  }

  @Test
  public void add_PutAndResultFromSnapshotGivenAndDeletedResultGivenFromStorage_ShouldComposePut() // 测试方法：当Put操作和快照中的结果被添加，且存储中返回DELETED状态的结果时，应该构建Put操作
      throws ExecutionException {
    // Arrange
    TransactionResult resultInSnapshot = prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED); // 准备快照中的COMMITTED状态事务结果
    TransactionResult result = prepareResult(TransactionState.DELETED); // 准备存储中的DELETED状态事务结果
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result)); // Mock配置：存储返回DELETED状态结果
    Put put = preparePut(); // 准备Put操作

    // Act
    composer.add(put, resultInSnapshot); // 将Put操作和快照结果添加到composer

    // Assert
    Put actual = (Put) composer.get().get(0); // 获取composer生成的第一个Put操作
    PutBuilder.Buildable builder = // 构建预期的Put操作
        Put.newBuilder()
            .namespace(put.forNamespace().get())
            .table(put.forTable().get())
            .partitionKey(put.getPartitionKey())
            .clusteringKey(put.getClusteringKey().orElse(null))
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 且事务状态为DELETED
                    .build());
    extractAfterColumns(prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED)) // 提取初始结果的after image列
        .forEach(builder::value); // 将after image列值设置为Put操作的值
    Put expected = // 构建完整的预期Put操作
        builder
            .textValue(BEFORE_ID, null) // 清除before image元数据
            .intValue(BEFORE_STATE, null)
            .intValue(BEFORE_VERSION, null)
            .bigIntValue(BEFORE_PREPARED_AT, null)
            .bigIntValue(BEFORE_COMMITTED_AT, null)
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 清除before image列值
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null)
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null)
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null)
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null)
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null)
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null)
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null)
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null)
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null)
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null)
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Put操作与预期相等
    verify(storage).get(any(Get.class)); // 验证调用了storage.get方法
  }

  @Test
  public void add_PutAndResultFromSnapshotGivenAndResultFromStorageHasDifferentId_ShouldDoNothing() // 测试方法：当Put操作和快照中的结果被添加，且存储中返回的事务ID不同时，应该不执行任何操作
      throws ExecutionException {
    // Arrange
    TransactionResult result = prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED); // 准备COMMITTED状态的事务结果
    when(storage.get(any(Get.class))).thenReturn(Optional.of(result)); // Mock配置：存储返回结果
    Put put = preparePut(); // 准备Put操作

    // Act
    composer.add(put, result); // 将Put操作和结果添加到composer

    // Assert
    assertThat(composer.get().size()).isEqualTo(0); // 断言composer生成的操作列表为空
    verify(storage).get(any(Get.class)); // 验证调用了storage.get方法
  }

  @Test
  public void add_PutAndResultFromSnapshotGivenAndItsAlreadyRollbackDeleted_ShouldDoNothing() // 测试方法：当Put操作和快照中的结果被添加，且存储中返回空结果（已被回滚删除）时，应该不执行任何操作
      throws ExecutionException {
    // Arrange
    TransactionResult result = prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED); // 准备COMMITTED状态的事务结果
    when(storage.get(any(Get.class))).thenReturn(Optional.empty()); // Mock配置：存储返回空结果
    Put put = preparePut(); // 准备Put操作

    // Act
    composer.add(put, result); // 将Put操作和结果添加到composer

    // Assert
    assertThat(composer.get().size()).isEqualTo(0); // 断言composer生成的操作列表为空
    verify(storage).get(any(Get.class)); // 验证调用了storage.get方法
  }

  @Test
  public void add_ScanAndPreparedResultByThisGiven_ShouldComposePut() throws ExecutionException { // 测试方法：当Scan操作和当前事务的PREPARED状态结果被添加时，应该构建Put操作（回滚到before image）
    // Arrange
    TransactionResult result = prepareResult(TransactionState.PREPARED); // 准备PREPARED状态的事务结果
    Scan scan = prepareScan(); // 准备Scan操作

    // Act
    composer.add(scan, result); // 将Scan操作和结果添加到composer

    // Assert
    Put actual = (Put) composer.get().get(0); // 获取composer生成的第一个Put操作
    PutBuilder.Buildable builder = // 构建预期的Put操作
        Put.newBuilder()
            .namespace(scan.forNamespace().get())
            .table(scan.forTable().get())
            .partitionKey(scan.getPartitionKey())
            .clusteringKey(ScalarDbUtils.getClusteringKey(result, TABLE_METADATA).orElse(null)) // 从结果中提取聚类键
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE)
                            .isEqualToInt(TransactionState.PREPARED.get())) // 且事务状态为PREPARED
                    .build());
    extractAfterColumns(prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED)) // 提取初始结果的after image列
        .forEach(builder::value); // 将after image列值设置为Put操作的值
    Put expected = // 构建完整的预期Put操作
        builder
            .textValue(BEFORE_ID, null) // 清除before image元数据
            .intValue(BEFORE_STATE, null)
            .intValue(BEFORE_VERSION, null)
            .bigIntValue(BEFORE_PREPARED_AT, null)
            .bigIntValue(BEFORE_COMMITTED_AT, null)
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 清除before image列值
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null)
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null)
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null)
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null)
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null)
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null)
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null)
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null)
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null)
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null)
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Put操作与预期相等
  }

  @Test
  public void add_ScanAndDeletedResultByThisGiven_ShouldComposePut() throws ExecutionException { // 测试方法：当Scan操作和当前事务的DELETED状态结果被添加时，应该构建Put操作（回滚到before image）
    // Arrange
    TransactionResult result = prepareResult(TransactionState.DELETED); // 准备DELETED状态的事务结果
    Scan scan = prepareScan(); // 准备Scan操作

    // Act
    composer.add(scan, result); // 将Scan操作和结果添加到composer

    // Assert
    Put actual = (Put) composer.get().get(0); // 获取composer生成的第一个Put操作
    PutBuilder.Buildable builder = // 构建预期的Put操作
        Put.newBuilder()
            .namespace(scan.forNamespace().get())
            .table(scan.forTable().get())
            .partitionKey(scan.getPartitionKey())
            .clusteringKey(ScalarDbUtils.getClusteringKey(result, TABLE_METADATA).orElse(null)) // 从结果中提取聚类键
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE).isEqualToInt(TransactionState.DELETED.get())) // 且事务状态为DELETED
                    .build());
    extractAfterColumns(prepareInitialResult(ANY_ID_1, TransactionState.COMMITTED)) // 提取初始结果的after image列
        .forEach(builder::value); // 将after image列值设置为Put操作的值
    Put expected = // 构建完整的预期Put操作
        builder
            .textValue(BEFORE_ID, null) // 清除before image元数据
            .intValue(BEFORE_STATE, null)
            .intValue(BEFORE_VERSION, null)
            .bigIntValue(BEFORE_PREPARED_AT, null)
            .bigIntValue(BEFORE_COMMITTED_AT, null)
            .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 清除before image列值
            .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null)
            .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null)
            .floatValue(BEFORE_PREFIX + ANY_NAME_6, null)
            .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null)
            .textValue(BEFORE_PREFIX + ANY_NAME_8, null)
            .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null)
            .dateValue(BEFORE_PREFIX + ANY_NAME_10, null)
            .timeValue(BEFORE_PREFIX + ANY_NAME_11, null)
            .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null)
            .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null)
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Put操作与预期相等
  }

  @Test
  public void add_ScanAndPreparedResultByThisGivenAndBeforeResultNotGiven_ShouldComposeDelete() // 测试方法：当Scan操作和当前事务的PREPARED状态结果被添加，且before image不存在时，应该构建Delete操作
      throws ExecutionException {
    // Arrange
    TransactionResult result = prepareInitialResult(ANY_ID_2, TransactionState.PREPARED); // 准备初始的PREPARED状态事务结果（before image为null）
    Scan scan = prepareScan(); // 准备Scan操作

    // Act
    composer.add(scan, result); // 将Scan操作和结果添加到composer

    // Assert
    Delete actual = (Delete) composer.get().get(0); // 获取composer生成的第一个Delete操作
    Delete expected = // 构建预期的Delete操作
        Delete.newBuilder()
            .namespace(scan.forNamespace().get())
            .table(scan.forTable().get())
            .partitionKey(scan.getPartitionKey())
            .clusteringKey(ScalarDbUtils.getClusteringKey(result, TABLE_METADATA).orElse(null)) // 从结果中提取聚类键
            .consistency(Consistency.LINEARIZABLE)
            .condition(
                ConditionBuilder.deleteIf(ConditionBuilder.column(ID).isEqualToText(ANY_ID_2)) // 条件：事务ID为ANY_ID_2
                    .and(
                        ConditionBuilder.column(STATE)
                            .isEqualToInt(TransactionState.PREPARED.get())) // 且事务状态为PREPARED
                    .build())
            .build();
    assertThat(actual).isEqualTo(expected); // 断言实际生成的Delete操作与预期相等
  }
}