package com.scalar.db.transaction.consensuscommit; // 单阶段提交变更组合器的单元测试类，用于测试在单阶段提交场景下如何正确组合Put和Delete操作

import static com.scalar.db.api.ConditionBuilder.*; // 导入条件构建器的静态方法，用于构建条件表达式
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_COMMITTED_AT; // 导入提交前提交时间戳属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_ID; // 导入提交前事务ID属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREFIX; // 导入提交前属性前缀常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_PREPARED_AT; // 导入提交前准备时间戳属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_STATE; // 导入提交前事务状态属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.BEFORE_VERSION; // 导入提交前版本号属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.COMMITTED_AT; // 导入提交时间戳属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.ID; // 导入事务ID属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.PREPARED_AT; // 导入准备时间戳属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.STATE; // 导入事务状态属性常量
import static com.scalar.db.transaction.consensuscommit.Attribute.VERSION; // 导入版本号属性常量
import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于编写测试断言
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的any匹配器，用于模拟方法参数
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于配置模拟对象的行为

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map，用于构建不可变的数据映射
import com.scalar.db.api.Consistency; // 导入一致性级别枚举，定义操作的一致性要求
import com.scalar.db.api.Delete; // 导入删除操作类，用于表示删除记录的操作
import com.scalar.db.api.Mutation; // 导入变更操作接口，Put和Delete的父接口
import com.scalar.db.api.Operation; // 导入操作接口，所有数据库操作的基接口
import com.scalar.db.api.Put; // 导入插入/更新操作类，用于表示插入或更新记录的操作
import com.scalar.db.api.TableMetadata; // 导入表元数据类，描述表的结构信息
import com.scalar.db.api.TransactionState; // 导入事务状态枚举，定义事务的各种状态
import com.scalar.db.common.ResultImpl; // 导入结果实现类，用于封装查询结果
import com.scalar.db.io.BigIntColumn; // 导入大整数列类，用于表示BIGINT类型的列
import com.scalar.db.io.BlobColumn; // 导入二进制大对象列类，用于表示BLOB类型的列
import com.scalar.db.io.BooleanColumn; // 导入布尔列类，用于表示BOOLEAN类型的列
import com.scalar.db.io.Column; // 导入列接口，所有列类型的基接口
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的各种数据类型
import com.scalar.db.io.DateColumn; // 导入日期列类，用于表示DATE类型的列
import com.scalar.db.io.DoubleColumn; // 导入双精度浮点列类，用于表示DOUBLE类型的列
import com.scalar.db.io.FloatColumn; // 导入单精度浮点列类，用于表示FLOAT类型的列
import com.scalar.db.io.IntColumn; // 导入整数列类，用于表示INT类型的列
import com.scalar.db.io.Key; // 导入键类，用于表示主键或聚簇键
import com.scalar.db.io.TextColumn; // 导入文本列类，用于表示TEXT类型的列
import com.scalar.db.io.TimeColumn; // 导入时间列类，用于表示TIME类型的列
import com.scalar.db.io.TimestampColumn; // 导入时间戳列类，用于表示TIMESTAMP类型的列
import com.scalar.db.io.TimestampTZColumn; // 导入带时区时间戳列类，用于表示TIMESTAMPTZ类型的列
import java.time.Instant; // 导入瞬时时间类，用于表示时间线上的一个点
import java.time.LocalDate; // 导入本地日期类，用于表示不带时区的日期
import java.time.LocalDateTime; // 导入本地日期时间类，用于表示不带时区的日期时间
import java.time.LocalTime; // 导入本地时间类，用于表示不带时区的时间
import java.time.ZoneOffset; // 导入时区偏移量类，用于表示UTC时区偏移
import java.util.List; // 导入List接口，用于存储变更操作列表
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito的注解处理器，用于初始化Mock注解

public class OnePhaseCommitMutationComposerTest { // 单阶段提交变更组合器测试类，用于验证单阶段提交场景下Put和Delete操作的组合逻辑是否正确
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义任意命名空间名称常量，用于测试
  private static final String ANY_TABLE_NAME = "table"; // 定义任意表名常量，用于测试
  private static final String ANY_ID_1 = "id1"; // 定义第一个任意事务ID常量，用于模拟已存在的事务
  private static final String ANY_ID_2 = "id2"; // 定义第二个任意事务ID常量，用于当前测试事务
  private static final long ANY_TIME_MILLIS_1 = 100; // 定义第一个任意时间戳常量（毫秒），用于模拟准备时间
  private static final long ANY_TIME_MILLIS_2 = 200; // 定义第二个任意时间戳常量（毫秒），用于模拟提交时间
  private static final long ANY_TIME_MILLIS_3 = 300; // 定义第三个任意时间戳常量（毫秒），用于当前测试事务的时间戳
  private static final String ANY_NAME_1 = "name1"; // 定义第一个任意列名常量，作为分区键
  private static final String ANY_NAME_2 = "name2"; // 定义第二个任意列名常量，作为聚簇键
  private static final String ANY_NAME_3 = "name3"; // 定义第三个任意列名常量，INT类型列
  private static final String ANY_NAME_4 = "name4"; // 定义第四个任意列名常量，BOOLEAN类型列
  private static final String ANY_NAME_5 = "name5"; // 定义第五个任意列名常量，BIGINT类型列
  private static final String ANY_NAME_6 = "name6"; // 定义第六个任意列名常量，FLOAT类型列
  private static final String ANY_NAME_7 = "name7"; // 定义第七个任意列名常量，DOUBLE类型列
  private static final String ANY_NAME_8 = "name8"; // 定义第八个任意列名常量，TEXT类型列
  private static final String ANY_NAME_9 = "name9"; // 定义第九个任意列名常量，BLOB类型列
  private static final String ANY_NAME_10 = "name10"; // 定义第十个任意列名常量，DATE类型列
  private static final String ANY_NAME_11 = "name11"; // 定义第十一个任意列名常量，TIME类型列
  private static final String ANY_NAME_12 = "name12"; // 定义第十二个任意列名常量，TIMESTAMP类型列
  private static final String ANY_NAME_13 = "name13"; // 定义第十三个任意列名常量，TIMESTAMPTZ类型列
  private static final String ANY_TEXT_1 = "text1"; // 定义第一个任意文本值，用于分区键
  private static final String ANY_TEXT_2 = "text2"; // 定义第二个任意文本值，用于聚簇键
  private static final String ANY_TEXT_3 = "text3"; // 定义第三个任意文本值，用于TEXT类型列
  private static final int ANY_INT = 100; // 定义任意整数值，用于INT类型列
  private static final long ANY_BIGINT = 1000L; // 定义任意长整数值，用于BIGINT类型列
  private static final float ANY_FLOAT = 1.23f; // 定义任意浮点数值，用于FLOAT类型列
  private static final double ANY_DOUBLE = 7.89; // 定义任意双精度浮点数值，用于DOUBLE类型列
  private static final byte[] ANY_BLOB = new byte[] {1, 2, 3}; // 定义任意二进制大对象，用于BLOB类型列
  private static final LocalDate ANY_DATE = LocalDate.of(2020, 1, 1); // 定义任意日期值，用于DATE类型列
  private static final LocalTime ANY_TIME = LocalTime.of(12, 0, 0); // 定义任意时间值，用于TIME类型列
  private static final LocalDateTime ANY_TIMESTAMP = LocalDateTime.of(2020, 1, 1, 12, 0, 0); // 定义任意时间戳值，用于TIMESTAMP类型列
  private static final Instant ANY_TIMESTAMPTZ = // 定义任意带时区的时间戳值，用于TIMESTAMPTZ类型列
      LocalDateTime.of(2020, 1, 1, 12, 0, 0).toInstant(ZoneOffset.UTC); // 将本地日期时间转换为UTC时区的瞬时时间

  private static final TableMetadata TABLE_METADATA = // 定义静态表元数据常量，构建包含各种数据类型的交易表结构
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用共识提交工具类构建交易表元数据，添加事务相关的元数据列
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加第一个TEXT类型列作为分区键
              .addColumn(ANY_NAME_2, DataType.TEXT) // 添加第二个TEXT类型列作为聚簇键
              .addColumn(ANY_NAME_3, DataType.INT) // 添加INT类型列
              .addColumn(ANY_NAME_4, DataType.BOOLEAN) // 添加BOOLEAN类型列
              .addColumn(ANY_NAME_5, DataType.BIGINT) // 添加BIGINT类型列
              .addColumn(ANY_NAME_6, DataType.FLOAT) // 添加FLOAT类型列
              .addColumn(ANY_NAME_7, DataType.DOUBLE) // 添加DOUBLE类型列
              .addColumn(ANY_NAME_8, DataType.TEXT) // 添加TEXT类型列
              .addColumn(ANY_NAME_9, DataType.BLOB) // 添加BLOB类型列
              .addColumn(ANY_NAME_10, DataType.DATE) // 添加DATE类型列
              .addColumn(ANY_NAME_11, DataType.TIME) // 添加TIME类型列
              .addColumn(ANY_NAME_12, DataType.TIMESTAMP) // 添加TIMESTAMP类型列
              .addColumn(ANY_NAME_13, DataType.TIMESTAMPTZ) // 添加TIMESTAMPTZ类型列
              .addPartitionKey(ANY_NAME_1) // 设置第一个列为分区键
              .addClusteringKey(ANY_NAME_2) // 设置第二个列为聚簇键
              .build()); // 构建表元数据对象

  @Mock private TransactionTableMetadataManager tableMetadataManager; // 使用Mock注解创建交易表元数据管理器的模拟对象，用于获取表元数据

  private OnePhaseCommitMutationComposer composer; // 声明单阶段提交变更组合器实例，用于组合Put和Delete操作

  @BeforeEach // 在每个测试方法执行前运行此方法，用于初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化Mock对象和被测试的组合器
    MockitoAnnotations.openMocks(this).close(); // 初始化所有使用@Mock注解的模拟对象

    // Arrange // 测试准备阶段注释，用于标识测试数据的准备
    composer = // 创建单阶段提交变更组合器实例，使用当前事务ID和时间戳
        new OnePhaseCommitMutationComposer(ANY_ID_2, ANY_TIME_MILLIS_3, tableMetadataManager); // 传入当前事务ID、时间戳和表元数据管理器

    when(tableMetadataManager.getTransactionTableMetadata(any(Operation.class))) // 配置模拟对象的行为：当调用getTransactionTableMetadata方法时
        .thenReturn(new TransactionTableMetadata(TABLE_METADATA)); // 返回一个包含预定义表元数据的TransactionTableMetadata对象
  }

  private Put preparePut() { // 准备Put操作的辅助方法，创建一个标准的Put对象用于测试
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
        .intValue(ANY_NAME_3, ANY_INT) // 设置INT类型列的值
        .build(); // 构建Put对象
  }

  private Put preparePutWithInsertMode() { // 准备启用插入模式的Put操作的辅助方法，创建一个插入模式的Put对象
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
        .intValue(ANY_NAME_3, ANY_INT) // 设置INT类型列的值
        .enableInsertMode() // 启用插入模式，表示这是一个新记录的插入操作
        .build(); // 构建Put对象
  }

  private Delete prepareDelete() { // 准备Delete操作的辅助方法，创建一个标准的Delete对象用于测试
    return Delete.newBuilder() // 创建Delete构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
        .build(); // 构建Delete对象
  }

  private TransactionResult prepareInitialResult(String id) { // 准备初始交易结果的辅助方法，创建一个包含完整元数据的已提交交易结果
    ImmutableMap.Builder<String, Column<?>> builder = // 创建不可变Map构建器，用于存储列数据
        ImmutableMap.<String, Column<?>>builder() // 指定键为String类型，值为Column<?>类型
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个TEXT列（分区键）
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个TEXT列（聚簇键）
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT)) // 添加INT列
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, false)) // 添加BOOLEAN列
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT)) // 添加BIGINT列
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT)) // 添加FLOAT列
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE)) // 添加DOUBLE列
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_3)) // 添加TEXT列
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB)) // 添加BLOB列
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE)) // 添加DATE列
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME)) // 添加TIME列
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP)) // 添加TIMESTAMP列
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ)) // 添加TIMESTAMPTZ列
            .put(ID, TextColumn.of(ID, id)) // 添加事务ID元数据列
            .put(PREPARED_AT, BigIntColumn.of(PREPARED_AT, ANY_TIME_MILLIS_1)) // 添加准备时间戳元数据列
            .put(COMMITTED_AT, BigIntColumn.of(COMMITTED_AT, ANY_TIME_MILLIS_2)) // 添加提交时间戳元数据列
            .put(STATE, IntColumn.of(STATE, TransactionState.COMMITTED.get())) // 添加事务状态元数据列，设置为已提交状态
            .put(VERSION, IntColumn.of(VERSION, 1)) // 添加版本号元数据列，初始版本为1
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_3)) // 添加INT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.ofNull(BEFORE_PREFIX + ANY_NAME_4)) // 添加BOOLEAN列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_5, BigIntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_5)) // 添加BIGINT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_6, FloatColumn.ofNull(BEFORE_PREFIX + ANY_NAME_6)) // 添加FLOAT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_7, DoubleColumn.ofNull(BEFORE_PREFIX + ANY_NAME_7)) // 添加DOUBLE列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.ofNull(BEFORE_PREFIX + ANY_NAME_8)) // 添加TEXT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.ofNull(BEFORE_PREFIX + ANY_NAME_9)) // 添加BLOB列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_10, DateColumn.ofNull(BEFORE_PREFIX + ANY_NAME_10)) // 添加DATE列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_11, TimeColumn.ofNull(BEFORE_PREFIX + ANY_NAME_11)) // 添加TIME列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_12, TimestampColumn.ofNull(BEFORE_PREFIX + ANY_NAME_12)) // 添加TIMESTAMP列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_13, TimestampTZColumn.ofNull(BEFORE_PREFIX + ANY_NAME_13)) // 添加TIMESTAMPTZ列的提交前值（空）
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // 添加提交前事务ID元数据列（空）
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT)) // 添加提交前准备时间戳元数据列（空）
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT)) // 添加提交前提交时间戳元数据列（空）
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE)) // 添加提交前事务状态元数据列（空）
            .put(BEFORE_VERSION, IntColumn.ofNull(BEFORE_VERSION)); // 添加提交前版本号元数据列（空）
    return new TransactionResult(new ResultImpl(builder.build(), TABLE_METADATA)); // 创建并返回TransactionResult对象，封装所有列数据和表元数据
  }

  private TransactionResult prepareInitialResultWithNullMetadata() { // 准备元数据为空的初始交易结果的辅助方法，创建一个元数据为空的交易结果（视为已提交）
    ImmutableMap<String, Column<?>> columns = // 创建不可变Map，用于存储列数据
        ImmutableMap.<String, Column<?>>builder() // 指定键为String类型，值为Column<?>类型
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个TEXT列（分区键）
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个TEXT列（聚簇键）
            .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT)) // 添加INT列
            .put(ANY_NAME_4, BooleanColumn.of(ANY_NAME_4, false)) // 添加BOOLEAN列
            .put(ANY_NAME_5, BigIntColumn.of(ANY_NAME_5, ANY_BIGINT)) // 添加BIGINT列
            .put(ANY_NAME_6, FloatColumn.of(ANY_NAME_6, ANY_FLOAT)) // 添加FLOAT列
            .put(ANY_NAME_7, DoubleColumn.of(ANY_NAME_7, ANY_DOUBLE)) // 添加DOUBLE列
            .put(ANY_NAME_8, TextColumn.of(ANY_NAME_8, ANY_TEXT_3)) // 添加TEXT列
            .put(ANY_NAME_9, BlobColumn.of(ANY_NAME_9, ANY_BLOB)) // 添加BLOB列
            .put(ANY_NAME_10, DateColumn.of(ANY_NAME_10, ANY_DATE)) // 添加DATE列
            .put(ANY_NAME_11, TimeColumn.of(ANY_NAME_11, ANY_TIME)) // 添加TIME列
            .put(ANY_NAME_12, TimestampColumn.of(ANY_NAME_12, ANY_TIMESTAMP)) // 添加TIMESTAMP列
            .put(ANY_NAME_13, TimestampTZColumn.of(ANY_NAME_13, ANY_TIMESTAMPTZ)) // 添加TIMESTAMPTZ列
            .put(ID, TextColumn.ofNull(ID)) // 添加事务ID元数据列（空）
            .put(PREPARED_AT, BigIntColumn.ofNull(PREPARED_AT)) // 添加准备时间戳元数据列（空）
            .put(COMMITTED_AT, BigIntColumn.ofNull(COMMITTED_AT)) // 添加提交时间戳元数据列（空）
            .put(STATE, IntColumn.ofNull(STATE)) // 添加事务状态元数据列（空）
            .put(VERSION, IntColumn.ofNull(VERSION)) // 添加版本号元数据列（空）
            .put(BEFORE_PREFIX + ANY_NAME_3, IntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_3)) // 添加INT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_4, BooleanColumn.ofNull(BEFORE_PREFIX + ANY_NAME_4)) // 添加BOOLEAN列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_5, BigIntColumn.ofNull(BEFORE_PREFIX + ANY_NAME_5)) // 添加BIGINT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_6, FloatColumn.ofNull(BEFORE_PREFIX + ANY_NAME_6)) // 添加FLOAT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_7, DoubleColumn.ofNull(BEFORE_PREFIX + ANY_NAME_7)) // 添加DOUBLE列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_8, TextColumn.ofNull(BEFORE_PREFIX + ANY_NAME_8)) // 添加TEXT列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_9, BlobColumn.ofNull(BEFORE_PREFIX + ANY_NAME_9)) // 添加BLOB列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_10, DateColumn.ofNull(BEFORE_PREFIX + ANY_NAME_10)) // 添加DATE列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_11, TimeColumn.ofNull(BEFORE_PREFIX + ANY_NAME_11)) // 添加TIME列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_12, TimestampColumn.ofNull(BEFORE_PREFIX + ANY_NAME_12)) // 添加TIMESTAMP列的提交前值（空）
            .put(BEFORE_PREFIX + ANY_NAME_13, TimestampTZColumn.ofNull(BEFORE_PREFIX + ANY_NAME_13)) // 添加TIMESTAMPTZ列的提交前值（空）
            .put(BEFORE_ID, TextColumn.ofNull(BEFORE_ID)) // 添加提交前事务ID元数据列（空）
            .put(BEFORE_PREPARED_AT, BigIntColumn.ofNull(BEFORE_PREPARED_AT)) // 添加提交前准备时间戳元数据列（空）
            .put(BEFORE_COMMITTED_AT, BigIntColumn.ofNull(BEFORE_COMMITTED_AT)) // 添加提交前提交时间戳元数据列（空）
            .put(BEFORE_STATE, IntColumn.ofNull(BEFORE_STATE)) // 添加提交前事务状态元数据列（空）
            .put(BEFORE_VERSION, IntColumn.ofNull(BEFORE_VERSION)) // 添加提交前版本号元数据列（空）
            .build(); // 构建不可变Map
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 创建并返回TransactionResult对象，封装所有列数据和表元数据
  }

  @Test // 标记此方法为测试方法
  public void add_PutAndNullResultGiven_ShouldComposeCorrectly() throws Exception { // 测试方法：当传入Put操作和空结果时，应该正确组合变更
    // Arrange // 测试准备阶段：准备测试数据
    Put put = preparePut(); // 准备一个标准的Put操作

    // Act // 测试执行阶段：调用被测试的方法
    composer.add(put, null); // 将Put操作和空结果添加到组合器中

    // Assert // 测试断言阶段：验证结果是否符合预期
    List<Mutation> mutations = composer.get(); // 获取组合器生成的变更操作列表
    assertThat(mutations).hasSize(1); // 断言变更操作列表包含1个操作
    assertThat(mutations.get(0)) // 断言第一个变更操作
        .isEqualTo( // 等于预期的Put操作
            Put.newBuilder() // 创建Put构建器
                .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
                .table(ANY_TABLE_NAME) // 设置表名
                .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
                .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
                .intValue(ANY_NAME_3, ANY_INT) // 设置INT类型列的值
                .textValue(ID, ANY_ID_2) // 设置事务ID元数据列的值
                .intValue(STATE, TransactionState.COMMITTED.get()) // 设置事务状态元数据列为已提交状态
                .bigIntValue(PREPARED_AT, ANY_TIME_MILLIS_3) // 设置准备时间戳元数据列的值
                .bigIntValue(COMMITTED_AT, ANY_TIME_MILLIS_3) // 设置提交时间戳元数据列的值（单阶段提交中准备和提交时间相同）
                .intValue(VERSION, 1) // 设置版本号元数据列为1（新记录的初始版本）
                .condition(putIfNotExists()) // 设置条件为如果不存在则插入，确保不会覆盖已存在的记录
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .build()); // 构建Put对象
  }

  @Test // 标记此方法为测试方法
  public void add_PutWithInsertModeAndNullResultGiven_ShouldComposeCorrectly() throws Exception { // 测试方法：当传入插入模式的Put操作和空结果时，应该正确组合变更
    // Arrange // 测试准备阶段：准备测试数据
    Put putWithInsertMode = preparePutWithInsertMode(); // 准备一个启用插入模式的Put操作

    // Act // 测试执行阶段：调用被测试的方法
    composer.add(putWithInsertMode, null); // 将插入模式的Put操作和空结果添加到组合器中

    // Assert // 测试断言阶段：验证结果是否符合预期
    List<Mutation> mutations = composer.get(); // 获取组合器生成的变更操作列表
    assertThat(mutations).hasSize(1); // 断言变更操作列表包含1个操作
    assertThat(mutations.get(0)) // 断言第一个变更操作
        .isEqualTo( // 等于预期的Put操作
            Put.newBuilder() // 创建Put构建器
                .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
                .table(ANY_TABLE_NAME) // 设置表名
                .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
                .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
                .intValue(ANY_NAME_3, ANY_INT) // 设置INT类型列的值
                .textValue(ID, ANY_ID_2) // 设置事务ID元数据列的值
                .intValue(STATE, TransactionState.COMMITTED.get()) // 设置事务状态元数据列为已提交状态
                .bigIntValue(PREPARED_AT, ANY_TIME_MILLIS_3) // 设置准备时间戳元数据列的值
                .bigIntValue(COMMITTED_AT, ANY_TIME_MILLIS_3) // 设置提交时间戳元数据列的值（单阶段提交中准备和提交时间相同）
                .intValue(VERSION, 1) // 设置版本号元数据列为1（新记录的初始版本）
                .condition(putIfNotExists()) // 设置条件为如果不存在则插入，确保不会覆盖已存在的记录
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .build()); // 构建Put对象
  }

  @Test // 标记此方法为测试方法
  public void add_PutAndExistingCommittedResult_ShouldComposeCorrectly() throws Exception { // 测试方法：当传入Put操作和已存在的已提交结果时，应该正确组合变更
    // Arrange // 测试准备阶段：准备测试数据
    Put put = preparePut(); // 准备一个标准的Put操作
    TransactionResult result = prepareInitialResult(ANY_ID_1); // 准备一个已提交的交易结果（包含完整元数据）

    // Act // 测试执行阶段：调用被测试的方法
    composer.add(put, result); // 将Put操作和已提交的结果添加到组合器中

    // Assert // 测试断言阶段：验证结果是否符合预期
    List<Mutation> mutations = composer.get(); // 获取组合器生成的变更操作列表
    assertThat(mutations).hasSize(1); // 断言变更操作列表包含1个操作
    assertThat(mutations.get(0)) // 断言第一个变更操作
        .isEqualTo( // 等于预期的Put操作
            Put.newBuilder() // 创建Put构建器
                .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
                .table(ANY_TABLE_NAME) // 设置表名
                .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
                .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
                .intValue(ANY_NAME_3, ANY_INT) // 设置INT类型列的值
                .textValue(ID, ANY_ID_2) // 设置事务ID元数据列的值（更新为新的事务ID）
                .intValue(STATE, TransactionState.COMMITTED.get()) // 设置事务状态元数据列为已提交状态
                .bigIntValue(PREPARED_AT, ANY_TIME_MILLIS_3) // 设置准备时间戳元数据列的值
                .bigIntValue(COMMITTED_AT, ANY_TIME_MILLIS_3) // 设置提交时间戳元数据列的值（单阶段提交中准备和提交时间相同）
                .intValue(VERSION, 2) // 设置版本号元数据列为2（版本号递增）
                .textValue(BEFORE_ID, null) // 设置提交前事务ID元数据列为空（因为原记录是已提交状态，不需要保存提交前信息）
                .intValue(BEFORE_STATE, null) // 设置提交前事务状态元数据列为空
                .intValue(BEFORE_VERSION, null) // 设置提交前版本号元数据列为空
                .bigIntValue(BEFORE_PREPARED_AT, null) // 设置提交前准备时间戳元数据列为空
                .bigIntValue(BEFORE_COMMITTED_AT, null) // 设置提交前提交时间戳元数据列为空
                .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 设置INT列的提交前值为空
                .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null) // 设置BOOLEAN列的提交前值为空
                .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null) // 设置BIGINT列的提交前值为空
                .floatValue(BEFORE_PREFIX + ANY_NAME_6, null) // 设置FLOAT列的提交前值为空
                .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null) // 设置DOUBLE列的提交前值为空
                .textValue(BEFORE_PREFIX + ANY_NAME_8, null) // 设置TEXT列的提交前值为空
                .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null) // 设置BLOB列的提交前值为空
                .dateValue(BEFORE_PREFIX + ANY_NAME_10, null) // 设置DATE列的提交前值为空
                .timeValue(BEFORE_PREFIX + ANY_NAME_11, null) // 设置TIME列的提交前值为空
                .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null) // 设置TIMESTAMP列的提交前值为空
                .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null) // 设置TIMESTAMPTZ列的提交前值为空
                .condition(putIf(column(ID).isEqualToText(ANY_ID_1)).build()) // 设置条件为事务ID等于旧的事务ID，确保只更新匹配的记录
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .build()); // 构建Put对象
  }

  @Test // 标记此方法为测试方法
  public void add_PutWithInsertModeAndExistingCommittedResult_ShouldComposeCorrectly() // 测试方法：当传入插入模式的Put操作和已存在的已提交结果时，应该正确组合变更
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段：准备测试数据
    Put putWithInsertMode = preparePutWithInsertMode(); // 准备一个启用插入模式的Put操作
    TransactionResult result = prepareInitialResult(ANY_ID_1); // 准备一个已提交的交易结果（包含完整元数据）

    // Act // 测试执行阶段：调用被测试的方法
    composer.add(putWithInsertMode, result); // 将插入模式的Put操作和已提交的结果添加到组合器中

    // Assert // 测试断言阶段：验证结果是否符合预期
    List<Mutation> mutations = composer.get(); // 获取组合器生成的变更操作列表
    assertThat(mutations).hasSize(1); // 断言变更操作列表包含1个操作
    assertThat(mutations.get(0)) // 断言第一个变更操作
        .isEqualTo( // 等于预期的Put操作
            Put.newBuilder() // 创建Put构建器
                .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
                .table(ANY_TABLE_NAME) // 设置表名
                .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
                .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
                .intValue(ANY_NAME_3, ANY_INT) // 设置INT类型列的值
                .textValue(ID, ANY_ID_2) // 设置事务ID元数据列的值
                .intValue(STATE, TransactionState.COMMITTED.get()) // 设置事务状态元数据列为已提交状态
                .bigIntValue(PREPARED_AT, ANY_TIME_MILLIS_3) // 设置准备时间戳元数据列的值
                .bigIntValue(COMMITTED_AT, ANY_TIME_MILLIS_3) // 设置提交时间戳元数据列的值（单阶段提交中准备和提交时间相同）
                .intValue(VERSION, 1) // 设置版本号元数据列为1（插入模式下版本号不递增）
                .condition(putIfNotExists()) // 设置条件为如果不存在则插入，确保不会覆盖已存在的记录
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .build()); // 构建Put对象
  }

  @Test // 标记此方法为测试方法
  public void add_PutAndDeemedCommittedResult_ShouldComposeCorrectly() throws Exception { // 测试方法：当传入Put操作和视为已提交的结果（元数据为空）时，应该正确组合变更
    // Arrange // 测试准备阶段：准备测试数据
    Put put = preparePut(); // 准备一个标准的Put操作
    TransactionResult resultWithNullMetadata = prepareInitialResultWithNullMetadata(); // 准备一个元数据为空的交易结果（视为已提交）

    // Act // 测试执行阶段：调用被测试的方法
    composer.add(put, resultWithNullMetadata); // 将Put操作和视为已提交的结果添加到组合器中

    // Assert // 测试断言阶段：验证结果是否符合预期
    List<Mutation> mutations = composer.get(); // 获取组合器生成的变更操作列表
    assertThat(mutations).hasSize(1); // 断言变更操作列表包含1个操作
    assertThat(mutations.get(0)) // 断言第一个变更操作
        .isEqualTo( // 等于预期的Put操作
            Put.newBuilder() // 创建Put构建器
                .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
                .table(ANY_TABLE_NAME) // 设置表名
                .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
                .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
                .intValue(ANY_NAME_3, ANY_INT) // 设置INT类型列的值
                .textValue(ID, ANY_ID_2) // 设置事务ID元数据列的值
                .intValue(STATE, TransactionState.COMMITTED.get()) // 设置事务状态元数据列为已提交状态
                .bigIntValue(PREPARED_AT, ANY_TIME_MILLIS_3) // 设置准备时间戳元数据列的值
                .bigIntValue(COMMITTED_AT, ANY_TIME_MILLIS_3) // 设置提交时间戳元数据列的值（单阶段提交中准备和提交时间相同）
                .intValue(VERSION, 1) // 设置版本号元数据列为1（视为已提交记录的第一个版本）
                .textValue(BEFORE_ID, null) // 设置提交前事务ID元数据列为空（因为原记录是视为已提交状态，不需要保存提交前信息）
                .intValue(BEFORE_STATE, null) // 设置提交前事务状态元数据列为空
                .intValue(BEFORE_VERSION, null) // 设置提交前版本号元数据列为空
                .bigIntValue(BEFORE_PREPARED_AT, null) // 设置提交前准备时间戳元数据列为空
                .bigIntValue(BEFORE_COMMITTED_AT, null) // 设置提交前提交时间戳元数据列为空
                .intValue(BEFORE_PREFIX + ANY_NAME_3, null) // 设置INT列的提交前值为空
                .booleanValue(BEFORE_PREFIX + ANY_NAME_4, null) // 设置BOOLEAN列的提交前值为空
                .bigIntValue(BEFORE_PREFIX + ANY_NAME_5, null) // 设置BIGINT列的提交前值为空
                .floatValue(BEFORE_PREFIX + ANY_NAME_6, null) // 设置FLOAT列的提交前值为空
                .doubleValue(BEFORE_PREFIX + ANY_NAME_7, null) // 设置DOUBLE列的提交前值为空
                .textValue(BEFORE_PREFIX + ANY_NAME_8, null) // 设置TEXT列的提交前值为空
                .blobValue(BEFORE_PREFIX + ANY_NAME_9, (byte[]) null) // 设置BLOB列的提交前值为空
                .dateValue(BEFORE_PREFIX + ANY_NAME_10, null) // 设置DATE列的提交前值为空
                .timeValue(BEFORE_PREFIX + ANY_NAME_11, null) // 设置TIME列的提交前值为空
                .timestampValue(BEFORE_PREFIX + ANY_NAME_12, null) // 设置TIMESTAMP列的提交前值为空
                .timestampTZValue(BEFORE_PREFIX + ANY_NAME_13, null) // 设置TIMESTAMPTZ列的提交前值为空
                .condition(putIf(column(ID).isNullText()).build()) // 设置条件为事务ID为空，确保只更新元数据为空的记录
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .build()); // 构建Put对象
  }

  @Test // 标记此方法为测试方法
  public void add_DeleteAndExistingCommittedResult_ShouldComposeCorrectly() throws Exception { // 测试方法：当传入Delete操作和已存在的已提交结果时，应该正确组合变更
    // Arrange // 测试准备阶段：准备测试数据
    Delete delete = prepareDelete(); // 准备一个标准的Delete操作
    TransactionResult result = prepareInitialResult(ANY_ID_1); // 准备一个已提交的交易结果（包含完整元数据）

    // Act // 测试执行阶段：调用被测试的方法
    composer.add(delete, result); // 将Delete操作和已提交的结果添加到组合器中

    // Assert // 测试断言阶段：验证结果是否符合预期
    List<Mutation> mutations = composer.get(); // 获取组合器生成的变更操作列表
    assertThat(mutations).hasSize(1); // 断言变更操作列表包含1个操作
    assertThat(mutations.get(0)) // 断言第一个变更操作
        .isEqualTo( // 等于预期的Delete操作
            Delete.newBuilder() // 创建Delete构建器
                .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
                .table(ANY_TABLE_NAME) // 设置表名
                .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
                .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚簇键
                .condition(deleteIf(column(ID).isEqualToText(ANY_ID_1)).build()) // 设置条件为事务ID等于旧的事务ID，确保只删除匹配的记录
                .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性一致性
                .build()); // 构建Delete对象
  }
}