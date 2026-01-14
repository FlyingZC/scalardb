package com.scalar.db.transaction.consensuscommit; // 定义测试类所在的包路径，位于consensuscommit事务模块下

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言方法，用于测试验证
import static org.assertj.core.api.Assertions.catchThrowable; // 静态导入AssertJ的异常捕获方法，用于验证异常抛出

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于构建不可变的数据集合
import com.scalar.db.api.Result; // 导入ScalarDB的Result接口，表示查询结果
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的TableMetadata类，表示表的元数据信息
import com.scalar.db.api.TransactionState; // 导入ScalarDB的TransactionState枚举，表示事务状态
import com.scalar.db.common.ResultImpl; // 导入ScalarDB的ResultImpl实现类，Result接口的具体实现
import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类，表示大整数类型的列
import com.scalar.db.io.BigIntValue; // 导入BigIntValue类，表示大整数类型的值
import com.scalar.db.io.Column; // 导入Column接口，表示列的抽象
import com.scalar.db.io.DataType; // 导入DataType枚举，定义支持的数据类型
import com.scalar.db.io.IntColumn; // 导入IntColumn类，表示整数类型的列
import com.scalar.db.io.IntValue; // 导入IntValue类，表示整数类型的值
import com.scalar.db.io.TextColumn; // 导入TextColumn类，表示文本类型的列
import com.scalar.db.io.TextValue; // 导入TextValue类，表示文本类型的值
import com.scalar.db.util.ScalarDbUtils; // 导入ScalarDB工具类，提供常用的工具方法
import java.util.Arrays; // 导入Java的Arrays工具类，用于数组操作
import java.util.Collections; // 导入Java的Collections工具类，用于集合操作
import java.util.HashSet; // 导入Java的HashSet类，表示哈希集合
import java.util.Map; // 导入Java的Map接口，表示键值对映射
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，标记在每个测试方法前执行的方法
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class FilteredResultTest { // 定义FilteredResultTest测试类，用于测试FilteredResult类的各种行为

  private static final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量，作为分区键
  private static final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量，作为聚类键
  private static final String BALANCE = "balance"; // 定义余额列名常量，作为普通列

  private static final TableMetadata TABLE_METADATA = // 定义表元数据常量，包含表的schema信息
      ConsensusCommitUtils.buildTransactionTableMetadata( // 调用ConsensusCommitUtils构建包含事务元数据的表元数据
          TableMetadata.newBuilder() // 创建TableMetadata构建器
              .addColumn(ACCOUNT_ID, DataType.INT) // 添加account_id列，类型为INT
              .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加account_type列，类型为INT
              .addColumn(BALANCE, DataType.INT) // 添加balance列，类型为INT
              .addPartitionKey(ACCOUNT_ID) // 设置account_id为分区键
              .addClusteringKey(ACCOUNT_TYPE) // 设置account_type为聚类键
              .build()); // 构建TableMetadata对象

  private static final IntColumn ACCOUNT_ID_VALUE = IntColumn.of(ACCOUNT_ID, 0); // 创建account_id列的值对象，值为0
  private static final IntColumn ACCOUNT_TYPE_VALUE = IntColumn.of(ACCOUNT_TYPE, 1); // 创建account_type列的值对象，值为1
  private static final IntColumn BALANCE_VALUE = IntColumn.of(BALANCE, 2); // 创建balance列的值对象，值为2
  private static final TextColumn ID_VALUE = TextColumn.of(Attribute.ID, "aaa"); // 创建事务ID列的值对象，值为"aaa"
  private static final IntColumn STATE_VALUE = // 创建事务状态列的值对象，状态为COMMITTED
      IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get()); // 使用TransactionState枚举获取提交状态的整数值
  private static final IntColumn VERSION_VALUE = IntColumn.of(Attribute.VERSION, 4); // 创建事务版本列的值对象，版本号为4
  private static final BigIntColumn PREPARED_AT_VALUE = BigIntColumn.of(Attribute.PREPARED_AT, 5); // 创建准备时间戳列的值对象，值为5
  private static final BigIntColumn COMMITTED_AT_VALUE = BigIntColumn.of(Attribute.COMMITTED_AT, 6); // 创建提交时间戳列的值对象，值为6
  private static final IntColumn BEFORE_BALANCE_VALUE = // 创建修改前balance列的值对象，值为7，用于记录修改前的值
      IntColumn.of(Attribute.BEFORE_PREFIX + BALANCE, 7); // 使用BEFORE_PREFIX前缀标识这是修改前的值
  private static final TextColumn BEFORE_ID_VALUE = TextColumn.of(Attribute.BEFORE_ID, "bbb"); // 创建修改前事务ID列的值对象，值为"bbb"
  private static final IntColumn BEFORE_STATE_VALUE = // 创建修改前事务状态列的值对象，状态为COMMITTED
      IntColumn.of(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()); // 记录修改前记录的事务状态
  private static final IntColumn BEFORE_VERSION_VALUE = IntColumn.of(Attribute.BEFORE_VERSION, 8); // 创建修改前事务版本列的值对象，版本号为8
  private static final BigIntColumn BEFORE_PREPARED_AT_VALUE = // 创建修改前准备时间戳列的值对象，值为9
      BigIntColumn.of(Attribute.BEFORE_PREPARED_AT, 9); // 记录修改前记录的准备时间戳
  private static final BigIntColumn BEFORE_COMMITTED_AT_VALUE = // 创建修改前提交时间戳列的值对象，值为11
      BigIntColumn.of(Attribute.BEFORE_COMMITTED_AT, 11); // 记录修改前记录的提交时间戳

  private Result result; // 声明Result实例变量，用于存储测试用的原始结果对象

  @BeforeEach // 标注在每个测试方法前执行的初始化方法
  public void setUp() { // 定义setUp方法，用于初始化测试数据
    // Arrange // 标记测试的准备阶段
    Map<String, Column<?>> columns = // 创建列名到列对象的映射Map，用于构建ResultImpl
        ImmutableMap.<String, Column<?>>builder() // 创建ImmutableMap构建器，构建不可变的Map
            .put(ACCOUNT_ID, ACCOUNT_ID_VALUE) // 添加account_id列及其值
            .put(ACCOUNT_TYPE, ACCOUNT_TYPE_VALUE) // 添加account_type列及其值
            .put(BALANCE, BALANCE_VALUE) // 添加balance列及其值
            .put(Attribute.ID, ID_VALUE) // 添加事务ID列及其值
            .put(Attribute.STATE, STATE_VALUE) // 添加事务状态列及其值
            .put(Attribute.VERSION, VERSION_VALUE) // 添加事务版本列及其值
            .put(Attribute.PREPARED_AT, PREPARED_AT_VALUE) // 添加准备时间戳列及其值
            .put(Attribute.COMMITTED_AT, COMMITTED_AT_VALUE) // 添加提交时间戳列及其值
            .put(Attribute.BEFORE_PREFIX + BALANCE, BEFORE_BALANCE_VALUE) // 添加修改前balance列及其值
            .put(Attribute.BEFORE_ID, BEFORE_ID_VALUE) // 添加修改前事务ID列及其值
            .put(Attribute.BEFORE_STATE, BEFORE_STATE_VALUE) // 添加修改前事务状态列及其值
            .put(Attribute.BEFORE_VERSION, BEFORE_VERSION_VALUE) // 添加修改前事务版本列及其值
            .put(Attribute.BEFORE_PREPARED_AT, BEFORE_PREPARED_AT_VALUE) // 添加修改前准备时间戳列及其值
            .put(Attribute.BEFORE_COMMITTED_AT, BEFORE_COMMITTED_AT_VALUE) // 添加修改前提交时间戳列及其值
            .build(); // 构建不可变的Map对象

    result = new ResultImpl(columns, TABLE_METADATA); // 使用列数据和表元数据创建ResultImpl实例
  }

  @Test // 标注测试方法，测试没有投影且不包含元数据时的过滤行为
  public void withoutProjections_ShouldFilterOutTransactionMetaColumns() { // 定义测试方法，验证FilteredResult能正确过滤掉事务元数据列
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建FilteredResult实例，传入原始结果、空投影列表、表元数据和false标志
        new FilteredResult(result, Collections.emptyList(), TABLE_METADATA, false); // false表示不包含事务元数据

    // Act Assert // 标记测试的执行和断言阶段
    assertThat(filteredResult.getPartitionKey()).isPresent(); // 断言分区键存在
    assertThat(filteredResult.getPartitionKey().get().size()).isEqualTo(1); // 断言分区键包含1列
    assertThat(filteredResult.getPartitionKey().get().getColumns().get(0)) // 断言分区键的第一列
        .isEqualTo(ACCOUNT_ID_VALUE); // 等于account_id的值

    assertThat(filteredResult.getClusteringKey()).isPresent(); // 断言聚类键存在
    assertThat(filteredResult.getClusteringKey().get().size()).isEqualTo(1); // 断言聚类键包含1列
    assertThat(filteredResult.getClusteringKey().get().getColumns().get(0)) // 断言聚类键的第一列
        .isEqualTo(ACCOUNT_TYPE_VALUE); // 等于account_type的值

    assertThat(filteredResult.getValue(ACCOUNT_ID).isPresent()).isTrue(); // 断言account_id值存在
    assertThat(filteredResult.getValue(ACCOUNT_ID).get()) // 断言account_id的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_ID_VALUE)); // 等于转换后的account_id值
    assertThat(filteredResult.getValue(ACCOUNT_TYPE).isPresent()).isTrue(); // 断言account_type值存在
    assertThat(filteredResult.getValue(ACCOUNT_TYPE).get()) // 断言account_type的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_TYPE_VALUE)); // 等于转换后的account_type值
    assertThat(filteredResult.getValue(BALANCE).isPresent()).isTrue(); // 断言balance值存在
    assertThat(filteredResult.getValue(BALANCE).get()) // 断言balance的值
        .isEqualTo(ScalarDbUtils.toValue(BALANCE_VALUE)); // 等于转换后的balance值

    assertThat(filteredResult.getValue(Attribute.ID)).isNotPresent(); // 断言事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.STATE)).isNotPresent(); // 断言事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.VERSION)).isNotPresent(); // 断言事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT)).isNotPresent(); // 断言准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT)).isNotPresent(); // 断言提交时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE)).isNotPresent(); // 断言修改前balance列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID)).isNotPresent(); // 断言修改前事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE)).isNotPresent(); // 断言修改前事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION)).isNotPresent(); // 断言修改前事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT)).isNotPresent(); // 断言修改前准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT)).isNotPresent(); // 断言修改前提交时间戳列不存在，已被过滤

    assertThat(filteredResult.getContainedColumnNames()) // 断言包含的列名集合
        .isEqualTo(new HashSet<>(Arrays.asList(ACCOUNT_ID, ACCOUNT_TYPE, BALANCE))); // 只包含业务列，不包含事务元数据列

    assertThat(filteredResult.contains(ACCOUNT_ID)).isTrue(); // 断言包含account_id列
    assertThat(filteredResult.isNull(ACCOUNT_ID)).isFalse(); // 断言account_id列不为null
    assertThat(filteredResult.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的整数值为0
    assertThat(filteredResult.getAsObject(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的对象值为0

    assertThat(filteredResult.contains(ACCOUNT_TYPE)).isTrue(); // 断言包含account_type列
    assertThat(filteredResult.isNull(ACCOUNT_TYPE)).isFalse(); // 断言account_type列不为null
    assertThat(filteredResult.getInt(ACCOUNT_TYPE)).isEqualTo(1); // 断言account_type列的整数值为1
    assertThat(filteredResult.getAsObject(ACCOUNT_TYPE)).isEqualTo(1); // 断言account_type列的对象值为1

    assertThat(filteredResult.contains(BALANCE)).isTrue(); // 断言包含balance列
    assertThat(filteredResult.isNull(BALANCE)).isFalse(); // 断言balance列不为null
    assertThat(filteredResult.getInt(BALANCE)).isEqualTo(2); // 断言balance列的整数值为2
    assertThat(filteredResult.getAsObject(BALANCE)).isEqualTo(2); // 断言balance列的对象值为2

    assertThat(filteredResult.contains(Attribute.ID)).isFalse(); // 断言不包含事务ID列
    assertThat(filteredResult.contains(Attribute.STATE)).isFalse(); // 断言不包含事务状态列
    assertThat(filteredResult.contains(Attribute.VERSION)).isFalse(); // 断言不包含事务版本列
    assertThat(filteredResult.contains(Attribute.PREPARED_AT)).isFalse(); // 断言不包含准备时间戳列
    assertThat(filteredResult.contains(Attribute.COMMITTED_AT)).isFalse(); // 断言不包含提交时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREFIX + BALANCE)).isFalse(); // 断言不包含修改前balance列
    assertThat(filteredResult.contains(Attribute.BEFORE_ID)).isFalse(); // 断言不包含修改前事务ID列
    assertThat(filteredResult.contains(Attribute.BEFORE_STATE)).isFalse(); // 断言不包含修改前事务状态列
    assertThat(filteredResult.contains(Attribute.BEFORE_VERSION)).isFalse(); // 断言不包含修改前事务版本列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言不包含修改前准备时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言不包含修改前提交时间戳列
  }

  @Test // 标注测试方法，测试没有投影但启用元数据包含时的行为
  public void withoutProjectionsAndIncludeMetadataEnabled_ShouldContainAllColumns() { // 定义测试方法，验证启用元数据包含时FilteredResult包含所有列
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建FilteredResult实例，传入原始结果、空投影列表、表元数据和true标志
        new FilteredResult(result, Collections.emptyList(), TABLE_METADATA, true); // true表示包含事务元数据

    // Act Assert // 标记测试的执行和断言阶段
    assertThat(filteredResult.getPartitionKey()).isPresent(); // 断言分区键存在
    assertThat(filteredResult.getPartitionKey().get().size()).isEqualTo(1); // 断言分区键包含1列
    assertThat(filteredResult.getPartitionKey().get().getColumns().get(0)) // 断言分区键的第一列
        .isEqualTo(ACCOUNT_ID_VALUE); // 等于account_id的值

    assertThat(filteredResult.getClusteringKey()).isPresent(); // 断言聚类键存在
    assertThat(filteredResult.getClusteringKey().get().size()).isEqualTo(1); // 断言聚类键包含1列
    assertThat(filteredResult.getClusteringKey().get().getColumns().get(0)) // 断言聚类键的第一列
        .isEqualTo(ACCOUNT_TYPE_VALUE); // 等于account_type的值

    assertThat(filteredResult.getValue(ACCOUNT_ID).isPresent()).isTrue(); // 断言account_id值存在
    assertThat(filteredResult.getValue(ACCOUNT_ID).get()) // 断言account_id的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_ID_VALUE)); // 等于转换后的account_id值
    assertThat(filteredResult.getValue(ACCOUNT_TYPE).isPresent()).isTrue(); // 断言account_type值存在
    assertThat(filteredResult.getValue(ACCOUNT_TYPE).get()) // 断言account_type的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_TYPE_VALUE)); // 等于转换后的account_type值
    assertThat(filteredResult.getValue(BALANCE).isPresent()).isTrue(); // 断言balance值存在
    assertThat(filteredResult.getValue(BALANCE).get()) // 断言balance的值
        .isEqualTo(ScalarDbUtils.toValue(BALANCE_VALUE)); // 等于转换后的balance值

    assertThat(filteredResult.getValue(Attribute.ID)).isPresent(); // 断言事务ID列存在
    assertThat(filteredResult.getValue(Attribute.ID).get()) // 断言事务ID的值
        .isEqualTo(new TextValue(Attribute.ID, "aaa")); // 等于TextValue对象，值为"aaa"
    assertThat(filteredResult.getValue(Attribute.STATE)).isPresent(); // 断言事务状态列存在
    assertThat(filteredResult.getValue(Attribute.STATE).get()) // 断言事务状态的值
        .isEqualTo(new IntValue(Attribute.STATE, TransactionState.COMMITTED.get())); // 等于IntValue对象，状态为COMMITTED
    assertThat(filteredResult.getValue(Attribute.VERSION)).isPresent(); // 断言事务版本列存在
    assertThat(filteredResult.getValue(Attribute.VERSION).get()) // 断言事务版本的值
        .isEqualTo(new IntValue(Attribute.VERSION, 4)); // 等于IntValue对象，版本号为4
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT)).isPresent(); // 断言准备时间戳列存在
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT).get()) // 断言准备时间戳的值
        .isEqualTo(new BigIntValue(Attribute.PREPARED_AT, 5)); // 等于BigIntValue对象，值为5
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT)).isPresent(); // 断言提交时间戳列存在
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT).get()) // 断言提交时间戳的值
        .isEqualTo(new BigIntValue(Attribute.COMMITTED_AT, 6)); // 等于BigIntValue对象，值为6
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE)).isPresent(); // 断言修改前balance列存在
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE).get()) // 断言修改前balance的值
        .isEqualTo(ScalarDbUtils.toValue(BEFORE_BALANCE_VALUE)); // 等于转换后的修改前balance值
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID)).isPresent(); // 断言修改前事务ID列存在
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID).get()) // 断言修改前事务ID的值
        .isEqualTo(new TextValue(Attribute.BEFORE_ID, "bbb")); // 等于TextValue对象，值为"bbb"
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE)).isPresent(); // 断言修改前事务状态列存在
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE).get()) // 断言修改前事务状态的值
        .isEqualTo(new IntValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get())); // 等于IntValue对象，状态为COMMITTED
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION)).isPresent(); // 断言修改前事务版本列存在
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION).get()) // 断言修改前事务版本的值
        .isEqualTo(new IntValue(Attribute.BEFORE_VERSION, 8)); // 等于IntValue对象，版本号为8
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT)).isPresent(); // 断言修改前准备时间戳列存在
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT).get()) // 断言修改前准备时间戳的值
        .isEqualTo(new BigIntValue(Attribute.BEFORE_PREPARED_AT, 9)); // 等于BigIntValue对象，值为9
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT)).isPresent(); // 断言修改前提交时间戳列存在
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT).get()) // 断言修改前提交时间戳的值
        .isEqualTo(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, 11)); // 等于BigIntValue对象，值为11

    assertThat(filteredResult.getContainedColumnNames()) // 断言包含的列名集合
        .containsOnly( // 只包含以下所有列
            ACCOUNT_ID, // account_id列
            ACCOUNT_TYPE, // account_type列
            BALANCE, // balance列
            Attribute.ID, // 事务ID列
            Attribute.STATE, // 事务状态列
            Attribute.VERSION, // 事务版本列
            Attribute.PREPARED_AT, // 准备时间戳列
            Attribute.COMMITTED_AT, // 提交时间戳列
            Attribute.BEFORE_PREFIX + BALANCE, // 修改前balance列
            Attribute.BEFORE_ID, // 修改前事务ID列
            Attribute.BEFORE_STATE, // 修改前事务状态列
            Attribute.BEFORE_VERSION, // 修改前事务版本列
            Attribute.BEFORE_PREPARED_AT, // 修改前准备时间戳列
            Attribute.BEFORE_COMMITTED_AT); // 修改前提交时间戳列

    assertThat(filteredResult.contains(ACCOUNT_ID)).isTrue(); // 断言包含account_id列
    assertThat(filteredResult.isNull(ACCOUNT_ID)).isFalse(); // 断言account_id列不为null
    assertThat(filteredResult.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的整数值为0
    assertThat(filteredResult.getAsObject(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的对象值为0

    assertThat(filteredResult.contains(ACCOUNT_TYPE)).isTrue(); // 断言包含account_type列
    assertThat(filteredResult.isNull(ACCOUNT_TYPE)).isFalse(); // 断言account_type列不为null
    assertThat(filteredResult.getInt(ACCOUNT_TYPE)).isEqualTo(1); // 断言account_type列的整数值为1
    assertThat(filteredResult.getAsObject(ACCOUNT_TYPE)).isEqualTo(1); // 断言account_type列的对象值为1

    assertThat(filteredResult.contains(BALANCE)).isTrue(); // 断言包含balance列
    assertThat(filteredResult.isNull(BALANCE)).isFalse(); // 断言balance列不为null
    assertThat(filteredResult.getInt(BALANCE)).isEqualTo(2); // 断言balance列的整数值为2
    assertThat(filteredResult.getAsObject(BALANCE)).isEqualTo(2); // 断言balance列的对象值为2

    assertThat(filteredResult.contains(Attribute.ID)).isTrue(); // 断言包含事务ID列
    assertThat(filteredResult.isNull(Attribute.ID)).isFalse(); // 断言事务ID列不为null
    assertThat(filteredResult.getText(Attribute.ID)).isEqualTo("aaa"); // 断言事务ID列的文本值为"aaa"
    assertThat(filteredResult.getAsObject(Attribute.ID)).isEqualTo("aaa"); // 断言事务ID列的对象值为"aaa"

    assertThat(filteredResult.contains(Attribute.STATE)).isTrue(); // 断言包含事务状态列
    assertThat(filteredResult.isNull(Attribute.STATE)).isFalse(); // 断言事务状态列不为null
    assertThat(filteredResult.getInt(Attribute.STATE)).isEqualTo(TransactionState.COMMITTED.get()); // 断言事务状态列的整数值为COMMITTED
    assertThat(filteredResult.getAsObject(Attribute.STATE)) // 断言事务状态列的对象值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于COMMITTED状态

    assertThat(filteredResult.contains(Attribute.VERSION)).isTrue(); // 断言包含事务版本列
    assertThat(filteredResult.isNull(Attribute.VERSION)).isFalse(); // 断言事务版本列不为null
    assertThat(filteredResult.getInt(Attribute.VERSION)).isEqualTo(4); // 断言事务版本列的整数值为4
    assertThat(filteredResult.getAsObject(Attribute.VERSION)).isEqualTo(4); // 断言事务版本列的对象值为4

    assertThat(filteredResult.contains(Attribute.PREPARED_AT)).isTrue(); // 断言包含准备时间戳列
    assertThat(filteredResult.isNull(Attribute.PREPARED_AT)).isFalse(); // 断言准备时间戳列不为null
    assertThat(filteredResult.getBigInt(Attribute.PREPARED_AT)).isEqualTo(5); // 断言准备时间戳列的大整数值为5
    assertThat(filteredResult.getAsObject(Attribute.PREPARED_AT)).isEqualTo(5L); // 断言准备时间戳列的对象值为5L

    assertThat(filteredResult.contains(Attribute.COMMITTED_AT)).isTrue(); // 断言包含提交时间戳列
    assertThat(filteredResult.isNull(Attribute.COMMITTED_AT)).isFalse(); // 断言提交时间戳列不为null
    assertThat(filteredResult.getBigInt(Attribute.COMMITTED_AT)).isEqualTo(6); // 断言提交时间戳列的大整数值为6
    assertThat(filteredResult.getAsObject(Attribute.COMMITTED_AT)).isEqualTo(6L); // 断言提交时间戳列的对象值为6L

    assertThat(filteredResult.contains(Attribute.BEFORE_PREFIX + BALANCE)).isTrue(); // 断言包含修改前balance列
    assertThat(filteredResult.isNull(Attribute.BEFORE_PREFIX + BALANCE)).isFalse(); // 断言修改前balance列不为null
    assertThat(filteredResult.getInt(Attribute.BEFORE_PREFIX + BALANCE)).isEqualTo(7); // 断言修改前balance列的整数值为7
    assertThat(filteredResult.getAsObject(Attribute.BEFORE_PREFIX + BALANCE)).isEqualTo(7); // 断言修改前balance列的对象值为7

    assertThat(filteredResult.contains(Attribute.BEFORE_ID)).isTrue(); // 断言包含修改前事务ID列
    assertThat(filteredResult.isNull(Attribute.BEFORE_ID)).isFalse(); // 断言修改前事务ID列不为null
    assertThat(filteredResult.getText(Attribute.BEFORE_ID)).isEqualTo("bbb"); // 断言修改前事务ID列的文本值为"bbb"
    assertThat(filteredResult.getAsObject(Attribute.BEFORE_ID)).isEqualTo("bbb"); // 断言修改前事务ID列的对象值为"bbb"

    assertThat(filteredResult.contains(Attribute.BEFORE_STATE)).isTrue(); // 断言包含修改前事务状态列
    assertThat(filteredResult.isNull(Attribute.BEFORE_STATE)).isFalse(); // 断言修改前事务状态列不为null
    assertThat(filteredResult.getInt(Attribute.BEFORE_STATE)) // 断言修改前事务状态列的整数值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于COMMITTED状态
    assertThat(filteredResult.getAsObject(Attribute.BEFORE_STATE)) // 断言修改前事务状态列的对象值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于COMMITTED状态

    assertThat(filteredResult.contains(Attribute.BEFORE_VERSION)).isTrue(); // 断言包含修改前事务版本列
    assertThat(filteredResult.isNull(Attribute.BEFORE_VERSION)).isFalse(); // 断言修改前事务版本列不为null
    assertThat(filteredResult.getInt(Attribute.BEFORE_VERSION)).isEqualTo(8); // 断言修改前事务版本列的整数值为8
    assertThat(filteredResult.getAsObject(Attribute.BEFORE_VERSION)).isEqualTo(8); // 断言修改前事务版本列的对象值为8

    assertThat(filteredResult.contains(Attribute.BEFORE_PREPARED_AT)).isTrue(); // 断言包含修改前准备时间戳列
    assertThat(filteredResult.isNull(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言修改前准备时间戳列不为null
    assertThat(filteredResult.getBigInt(Attribute.BEFORE_PREPARED_AT)).isEqualTo(9); // 断言修改前准备时间戳列的大整数值为9
    assertThat(filteredResult.getAsObject(Attribute.BEFORE_PREPARED_AT)).isEqualTo(9L); // 断言修改前准备时间戳列的对象值为9L

    assertThat(filteredResult.contains(Attribute.BEFORE_COMMITTED_AT)).isTrue(); // 断言包含修改前提交时间戳列
    assertThat(filteredResult.isNull(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言修改前提交时间戳列不为null
    assertThat(filteredResult.getBigInt(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(11); // 断言修改前提交时间戳列的大整数值为11
    assertThat(filteredResult.getAsObject(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(11L); // 断言修改前提交时间戳列的对象值为11L
  }

  @Test // 标注测试方法，测试有投影且不包含元数据时的过滤行为
  public void withProjections_ShouldFilterOutUnprojectedColumnsAndTransactionMetaColumns() { // 定义测试方法，验证FilteredResult能正确过滤掉未投影的列和事务元数据列
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建FilteredResult实例，传入原始结果、投影列表(只包含account_id和balance)、表元数据和false标志
        new FilteredResult(result, Arrays.asList(ACCOUNT_ID, BALANCE), TABLE_METADATA, false); // false表示不包含事务元数据

    // Act Assert // 标记测试的执行和断言阶段
    assertThat(filteredResult.getPartitionKey()).isPresent(); // 断言分区键存在
    assertThat(filteredResult.getPartitionKey().get().size()).isEqualTo(1); // 断言分区键包含1列
    assertThat(filteredResult.getPartitionKey().get().getColumns().get(0)) // 断言分区键的第一列
        .isEqualTo(ACCOUNT_ID_VALUE); // 等于account_id的值

    assertThat(catchThrowable(filteredResult::getClusteringKey)) // 断言获取聚类键时抛出异常
        .isInstanceOf(IllegalStateException.class); // 抛出IllegalStateException异常，因为聚类键未被投影

    assertThat(filteredResult.getValue(ACCOUNT_ID).isPresent()).isTrue(); // 断言account_id值存在
    assertThat(filteredResult.getValue(ACCOUNT_ID).get()) // 断言account_id的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_ID_VALUE)); // 等于转换后的account_id值
    assertThat(filteredResult.getValue(ACCOUNT_TYPE)).isNotPresent(); // 断言account_type值不存在，因为未被投影
    assertThat(filteredResult.getValue(BALANCE).isPresent()).isTrue(); // 断言balance值存在
    assertThat(filteredResult.getValue(BALANCE).get()) // 断言balance的值
        .isEqualTo(ScalarDbUtils.toValue(BALANCE_VALUE)); // 等于转换后的balance值

    assertThat(filteredResult.getValue(Attribute.ID)).isNotPresent(); // 断言事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.STATE)).isNotPresent(); // 断言事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.VERSION)).isNotPresent(); // 断言事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT)).isNotPresent(); // 断言准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT)).isNotPresent(); // 断言提交时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE)).isNotPresent(); // 断言修改前balance列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID)).isNotPresent(); // 断言修改前事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE)).isNotPresent(); // 断言修改前事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION)).isNotPresent(); // 断言修改前事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT)).isNotPresent(); // 断言修改前准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT)).isNotPresent(); // 断言修改前提交时间戳列不存在，已被过滤

    assertThat(filteredResult.getContainedColumnNames()) // 断言包含的列名集合
        .isEqualTo(new HashSet<>(Arrays.asList(ACCOUNT_ID, BALANCE))); // 只包含投影的业务列

    assertThat(filteredResult.contains(ACCOUNT_ID)).isTrue(); // 断言包含account_id列
    assertThat(filteredResult.isNull(ACCOUNT_ID)).isFalse(); // 断言account_id列不为null
    assertThat(filteredResult.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的整数值为0
    assertThat(filteredResult.getAsObject(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的对象值为0

    assertThat(filteredResult.contains(ACCOUNT_TYPE)).isFalse(); // 断言不包含account_type列，因为未被投影

    assertThat(filteredResult.contains(BALANCE)).isTrue(); // 断言包含balance列
    assertThat(filteredResult.isNull(BALANCE)).isFalse(); // 断言balance列不为null
    assertThat(filteredResult.getInt(BALANCE)).isEqualTo(2); // 断言balance列的整数值为2
    assertThat(filteredResult.getAsObject(BALANCE)).isEqualTo(2); // 断言balance列的对象值为2

    assertThat(filteredResult.contains(Attribute.ID)).isFalse(); // 断言不包含事务ID列
    assertThat(filteredResult.contains(Attribute.STATE)).isFalse(); // 断言不包含事务状态列
    assertThat(filteredResult.contains(Attribute.VERSION)).isFalse(); // 断言不包含事务版本列
    assertThat(filteredResult.contains(Attribute.PREPARED_AT)).isFalse(); // 断言不包含准备时间戳列
    assertThat(filteredResult.contains(Attribute.COMMITTED_AT)).isFalse(); // 断言不包含提交时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREFIX + BALANCE)).isFalse(); // 断言不包含修改前balance列
    assertThat(filteredResult.contains(Attribute.BEFORE_ID)).isFalse(); // 断言不包含修改前事务ID列
    assertThat(filteredResult.contains(Attribute.BEFORE_STATE)).isFalse(); // 断言不包含修改前事务状态列
    assertThat(filteredResult.contains(Attribute.BEFORE_VERSION)).isFalse(); // 断言不包含修改前事务版本列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言不包含修改前准备时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言不包含修改前提交时间戳列
  }

  @Test // 标注测试方法，测试有投影且启用元数据包含时的过滤行为
  public void withProjectionsAndIncludeMetadataEnabled_ShouldNotIncludeNonProjectedColumns() { // 定义测试方法，验证启用元数据包含时FilteredResult只包含投影的列和投影的事务元数据列
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建FilteredResult实例，传入原始结果、投影列表(account_id、balance、version和before_balance)、表元数据和true标志
        new FilteredResult( // true表示包含事务元数据
            result, // 原始结果
            Arrays.asList( // 投影列表
                ACCOUNT_ID, BALANCE, Attribute.VERSION, Attribute.BEFORE_PREFIX + BALANCE), // 包含业务列和部分事务元数据列
            TABLE_METADATA, // 表元数据
            true); // 启用元数据包含

    // Act Assert // 标记测试的执行和断言阶段
    assertThat(filteredResult.getPartitionKey()).isPresent(); // 断言分区键存在
    assertThat(filteredResult.getPartitionKey().get().size()).isEqualTo(1); // 断言分区键包含1列
    assertThat(filteredResult.getPartitionKey().get().getColumns().get(0)) // 断言分区键的第一列
        .isEqualTo(ACCOUNT_ID_VALUE); // 等于account_id的值

    assertThat(catchThrowable(filteredResult::getClusteringKey)) // 断言获取聚类键时抛出异常
        .isInstanceOf(IllegalStateException.class); // 抛出IllegalStateException异常，因为聚类键未被投影

    assertThat(filteredResult.getValue(ACCOUNT_ID).isPresent()).isTrue(); // 断言account_id值存在
    assertThat(filteredResult.getValue(ACCOUNT_ID).get()) // 断言account_id的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_ID_VALUE)); // 等于转换后的account_id值
    assertThat(filteredResult.getValue(ACCOUNT_TYPE)).isNotPresent(); // 断言account_type值不存在，因为未被投影
    assertThat(filteredResult.getValue(BALANCE).isPresent()).isTrue(); // 断言balance值存在
    assertThat(filteredResult.getValue(BALANCE).get()) // 断言balance的值
        .isEqualTo(ScalarDbUtils.toValue(BALANCE_VALUE)); // 等于转换后的balance值

    assertThat(filteredResult.getValue(Attribute.ID)).isNotPresent(); // 断言事务ID列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.STATE)).isNotPresent(); // 断言事务状态列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.VERSION)).isPresent(); // 断言事务版本列存在，因为被投影
    assertThat(filteredResult.getValue(Attribute.VERSION).get()) // 断言事务版本的值
        .isEqualTo(new IntValue(Attribute.VERSION, 4)); // 等于IntValue对象，版本号为4
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT)).isNotPresent(); // 断言准备时间戳列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT)).isNotPresent(); // 断言提交时间戳列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE)).isPresent(); // 断言修改前balance列存在，因为被投影
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE).get()) // 断言修改前balance的值
        .isEqualTo(ScalarDbUtils.toValue(BEFORE_BALANCE_VALUE)); // 等于转换后的修改前balance值
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID)).isNotPresent(); // 断言修改前事务ID列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE)).isNotPresent(); // 断言修改前事务状态列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION)).isNotPresent(); // 断言修改前事务版本列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT)).isNotPresent(); // 断言修改前准备时间戳列不存在，因为未被投影
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT)).isNotPresent(); // 断言修改前提交时间戳列不存在，因为未被投影

    assertThat(filteredResult.getContainedColumnNames()) // 断言包含的列名集合
        .containsOnly(ACCOUNT_ID, BALANCE, Attribute.VERSION, Attribute.BEFORE_PREFIX + BALANCE); // 只包含投影的列

    assertThat(filteredResult.contains(ACCOUNT_ID)).isTrue(); // 断言包含account_id列
    assertThat(filteredResult.isNull(ACCOUNT_ID)).isFalse(); // 断言account_id列不为null
    assertThat(filteredResult.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的整数值为0
    assertThat(filteredResult.getAsObject(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的对象值为0

    assertThat(filteredResult.contains(ACCOUNT_TYPE)).isFalse(); // 断言不包含account_type列，因为未被投影

    assertThat(filteredResult.contains(BALANCE)).isTrue(); // 断言包含balance列
    assertThat(filteredResult.isNull(BALANCE)).isFalse(); // 断言balance列不为null
    assertThat(filteredResult.getInt(BALANCE)).isEqualTo(2); // 断言balance列的整数值为2
    assertThat(filteredResult.getAsObject(BALANCE)).isEqualTo(2); // 断言balance列的对象值为2

    assertThat(filteredResult.contains(Attribute.ID)).isFalse(); // 断言不包含事务ID列，因为未被投影
    assertThat(filteredResult.contains(Attribute.STATE)).isFalse(); // 断言不包含事务状态列，因为未被投影

    assertThat(filteredResult.contains(Attribute.VERSION)).isTrue(); // 断言包含事务版本列
    assertThat(filteredResult.isNull(Attribute.VERSION)).isFalse(); // 断言事务版本列不为null
    assertThat(filteredResult.getInt(Attribute.VERSION)).isEqualTo(4); // 断言事务版本列的整数值为4
    assertThat(filteredResult.getAsObject(Attribute.VERSION)).isEqualTo(4); // 断言事务版本列的对象值为4

    assertThat(filteredResult.contains(Attribute.PREPARED_AT)).isFalse(); // 断言不包含准备时间戳列，因为未被投影
    assertThat(filteredResult.contains(Attribute.COMMITTED_AT)).isFalse(); // 断言不包含提交时间戳列，因为未被投影

    assertThat(filteredResult.contains(Attribute.BEFORE_PREFIX + BALANCE)).isTrue(); // 断言包含修改前balance列
    assertThat(filteredResult.isNull(Attribute.BEFORE_PREFIX + BALANCE)).isFalse(); // 断言修改前balance列不为null
    assertThat(filteredResult.getInt(Attribute.BEFORE_PREFIX + BALANCE)).isEqualTo(7); // 断言修改前balance列的整数值为7
    assertThat(filteredResult.getAsObject(Attribute.BEFORE_PREFIX + BALANCE)).isEqualTo(7); // 断言修改前balance列的对象值为7

    assertThat(filteredResult.contains(Attribute.BEFORE_ID)).isFalse(); // 断言不包含修改前事务ID列，因为未被投影
    assertThat(filteredResult.contains(Attribute.BEFORE_STATE)).isFalse(); // 断言不包含修改前事务状态列，因为未被投影
    assertThat(filteredResult.contains(Attribute.BEFORE_VERSION)).isFalse(); // 断言不包含修改前事务版本列，因为未被投影
    assertThat(filteredResult.contains(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言不包含修改前准备时间戳列，因为未被投影
    assertThat(filteredResult.contains(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言不包含修改前提交时间戳列，因为未被投影
  }

  @Test // 标注测试方法，测试只投影分区键时的过滤行为
  public void
      withProjectionsForPartitionKey_ShouldFilterOutUnprojectedColumnsAndTransactionMetaColumns() { // 定义测试方法，验证只投影分区键时FilteredResult能正确过滤掉其他列和事务元数据列
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建FilteredResult实例，传入原始结果、投影列表(只包含account_id)、表元数据和false标志
        new FilteredResult(result, Collections.singletonList(ACCOUNT_ID), TABLE_METADATA, false); // false表示不包含事务元数据

    // Act Assert // 标记测试的执行和断言阶段
    assertThat(filteredResult.getPartitionKey()).isPresent(); // 断言分区键存在
    assertThat(filteredResult.getPartitionKey().get().size()).isEqualTo(1); // 断言分区键包含1列
    assertThat(filteredResult.getPartitionKey().get().getColumns().get(0)) // 断言分区键的第一列
        .isEqualTo(ACCOUNT_ID_VALUE); // 等于account_id的值

    assertThat(catchThrowable(filteredResult::getClusteringKey)) // 断言获取聚类键时抛出异常
        .isInstanceOf(IllegalStateException.class); // 抛出IllegalStateException异常，因为聚类键未被投影

    assertThat(filteredResult.getValue(ACCOUNT_ID).isPresent()).isTrue(); // 断言account_id值存在
    assertThat(filteredResult.getValue(ACCOUNT_ID).get()) // 断言account_id的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_ID_VALUE)); // 等于转换后的account_id值
    assertThat(filteredResult.getValue(ACCOUNT_TYPE)).isNotPresent(); // 断言account_type值不存在，因为未被投影
    assertThat(filteredResult.getValue(BALANCE)).isNotPresent(); // 断言balance值不存在，因为未被投影

    assertThat(filteredResult.getValue(Attribute.ID)).isNotPresent(); // 断言事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.STATE)).isNotPresent(); // 断言事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.VERSION)).isNotPresent(); // 断言事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT)).isNotPresent(); // 断言准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT)).isNotPresent(); // 断言提交时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE)).isNotPresent(); // 断言修改前balance列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID)).isNotPresent(); // 断言修改前事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE)).isNotPresent(); // 断言修改前事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION)).isNotPresent(); // 断言修改前事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT)).isNotPresent(); // 断言修改前准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT)).isNotPresent(); // 断言修改前提交时间戳列不存在，已被过滤

    assertThat(filteredResult.getContainedColumnNames()) // 断言包含的列名集合
        .isEqualTo(new HashSet<>(Collections.singletonList(ACCOUNT_ID))); // 只包含account_id列

    assertThat(filteredResult.contains(ACCOUNT_ID)).isTrue(); // 断言包含account_id列
    assertThat(filteredResult.isNull(ACCOUNT_ID)).isFalse(); // 断言account_id列不为null
    assertThat(filteredResult.getInt(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的整数值为0
    assertThat(filteredResult.getAsObject(ACCOUNT_ID)).isEqualTo(0); // 断言account_id列的对象值为0

    assertThat(filteredResult.contains(ACCOUNT_TYPE)).isFalse(); // 断言不包含account_type列，因为未被投影

    assertThat(filteredResult.contains(BALANCE)).isFalse(); // 断言不包含balance列，因为未被投影

    assertThat(filteredResult.contains(Attribute.ID)).isFalse(); // 断言不包含事务ID列
    assertThat(filteredResult.contains(Attribute.STATE)).isFalse(); // 断言不包含事务状态列
    assertThat(filteredResult.contains(Attribute.VERSION)).isFalse(); // 断言不包含事务版本列
    assertThat(filteredResult.contains(Attribute.PREPARED_AT)).isFalse(); // 断言不包含准备时间戳列
    assertThat(filteredResult.contains(Attribute.COMMITTED_AT)).isFalse(); // 断言不包含提交时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREFIX + BALANCE)).isFalse(); // 断言不包含修改前balance列
    assertThat(filteredResult.contains(Attribute.BEFORE_ID)).isFalse(); // 断言不包含修改前事务ID列
    assertThat(filteredResult.contains(Attribute.BEFORE_STATE)).isFalse(); // 断言不包含修改前事务状态列
    assertThat(filteredResult.contains(Attribute.BEFORE_VERSION)).isFalse(); // 断言不包含修改前事务版本列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言不包含修改前准备时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言不包含修改前提交时间戳列
  }

  @Test // 标注测试方法，测试只投影聚类键时的过滤行为
  public void
      withProjectionsForClusteringKey_ShouldFilterOutUnprojectedColumnsAndTransactionMetaColumns() { // 定义测试方法，验证只投影聚类键时FilteredResult能正确过滤掉其他列和事务元数据列
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建FilteredResult实例，传入原始结果、投影列表(只包含account_type)、表元数据和false标志
        new FilteredResult(result, Collections.singletonList(ACCOUNT_TYPE), TABLE_METADATA, false); // false表示不包含事务元数据

    // Act Assert // 标记测试的执行和断言阶段
    assertThat(catchThrowable(filteredResult::getPartitionKey)) // 断言获取分区键时抛出异常
        .isInstanceOf(IllegalStateException.class); // 抛出IllegalStateException异常，因为分区键未被投影

    assertThat(filteredResult.getClusteringKey()).isPresent(); // 断言聚类键存在
    assertThat(filteredResult.getClusteringKey().get().size()).isEqualTo(1); // 断言聚类键包含1列
    assertThat(filteredResult.getClusteringKey().get().getColumns().get(0)) // 断言聚类键的第一列
        .isEqualTo(ACCOUNT_TYPE_VALUE); // 等于account_type的值

    assertThat(filteredResult.getValue(ACCOUNT_ID)).isNotPresent(); // 断言account_id值不存在，因为未被投影
    assertThat(filteredResult.getValue(ACCOUNT_TYPE).isPresent()).isTrue(); // 断言account_type值存在
    assertThat(filteredResult.getValue(ACCOUNT_TYPE).get()) // 断言account_type的值
        .isEqualTo(ScalarDbUtils.toValue(ACCOUNT_TYPE_VALUE)); // 等于转换后的account_type值
    assertThat(filteredResult.getValue(BALANCE)).isNotPresent(); // 断言balance值不存在，因为未被投影

    assertThat(filteredResult.getValue(Attribute.ID)).isNotPresent(); // 断言事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.STATE)).isNotPresent(); // 断言事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.VERSION)).isNotPresent(); // 断言事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT)).isNotPresent(); // 断言准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT)).isNotPresent(); // 断言提交时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE)).isNotPresent(); // 断言修改前balance列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID)).isNotPresent(); // 断言修改前事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE)).isNotPresent(); // 断言修改前事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION)).isNotPresent(); // 断言修改前事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT)).isNotPresent(); // 断言修改前准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT)).isNotPresent(); // 断言修改前提交时间戳列不存在，已被过滤

    assertThat(filteredResult.getContainedColumnNames()) // 断言包含的列名集合
        .isEqualTo(new HashSet<>(Collections.singletonList(ACCOUNT_TYPE))); // 只包含account_type列

    assertThat(filteredResult.contains(ACCOUNT_ID)).isFalse(); // 断言不包含account_id列，因为未被投影

    assertThat(filteredResult.contains(ACCOUNT_TYPE)).isTrue(); // 断言包含account_type列
    assertThat(filteredResult.isNull(ACCOUNT_TYPE)).isFalse(); // 断言account_type列不为null
    assertThat(filteredResult.getInt(ACCOUNT_TYPE)).isEqualTo(1); // 断言account_type列的整数值为1
    assertThat(filteredResult.getAsObject(ACCOUNT_TYPE)).isEqualTo(1); // 断言account_type列的对象值为1

    assertThat(filteredResult.contains(BALANCE)).isFalse(); // 断言不包含balance列，因为未被投影

    assertThat(filteredResult.contains(Attribute.ID)).isFalse(); // 断言不包含事务ID列
    assertThat(filteredResult.contains(Attribute.STATE)).isFalse(); // 断言不包含事务状态列
    assertThat(filteredResult.contains(Attribute.VERSION)).isFalse(); // 断言不包含事务版本列
    assertThat(filteredResult.contains(Attribute.PREPARED_AT)).isFalse(); // 断言不包含准备时间戳列
    assertThat(filteredResult.contains(Attribute.COMMITTED_AT)).isFalse(); // 断言不包含提交时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREFIX + BALANCE)).isFalse(); // 断言不包含修改前balance列
    assertThat(filteredResult.contains(Attribute.BEFORE_ID)).isFalse(); // 断言不包含修改前事务ID列
    assertThat(filteredResult.contains(Attribute.BEFORE_STATE)).isFalse(); // 断言不包含修改前事务状态列
    assertThat(filteredResult.contains(Attribute.BEFORE_VERSION)).isFalse(); // 断言不包含修改前事务版本列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言不包含修改前准备时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言不包含修改前提交时间戳列
  }

  @Test // 标注测试方法，测试只投影非主键列时的过滤行为
  public void
      withProjectionsForNonPrimaryKey_ShouldFilterOutUnprojectedColumnsAndTransactionMetaColumns() { // 定义测试方法，验证只投影非主键列时FilteredResult能正确过滤掉其他列和事务元数据列
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建FilteredResult实例，传入原始结果、投影列表(只包含balance)、表元数据和false标志
        new FilteredResult(result, Collections.singletonList(BALANCE), TABLE_METADATA, false); // false表示不包含事务元数据

    // Act Assert // 标记测试的执行和断言阶段
    assertThat(catchThrowable(filteredResult::getPartitionKey)) // 断言获取分区键时抛出异常
        .isInstanceOf(IllegalStateException.class); // 抛出IllegalStateException异常，因为分区键未被投影
    assertThat(catchThrowable(filteredResult::getClusteringKey)) // 断言获取聚类键时抛出异常
        .isInstanceOf(IllegalStateException.class); // 抛出IllegalStateException异常，因为聚类键未被投影

    assertThat(filteredResult.getValue(ACCOUNT_ID)).isNotPresent(); // 断言account_id值不存在，因为未被投影
    assertThat(filteredResult.getValue(ACCOUNT_TYPE)).isNotPresent(); // 断言account_type值不存在，因为未被投影
    assertThat(filteredResult.getValue(BALANCE).isPresent()).isTrue(); // 断言balance值存在
    assertThat(filteredResult.getValue(BALANCE).get()) // 断言balance的值
        .isEqualTo(ScalarDbUtils.toValue(BALANCE_VALUE)); // 等于转换后的balance值

    assertThat(filteredResult.getValue(Attribute.ID)).isNotPresent(); // 断言事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.STATE)).isNotPresent(); // 断言事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.VERSION)).isNotPresent(); // 断言事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.PREPARED_AT)).isNotPresent(); // 断言准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.COMMITTED_AT)).isNotPresent(); // 断言提交时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREFIX + BALANCE)).isNotPresent(); // 断言修改前balance列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_ID)).isNotPresent(); // 断言修改前事务ID列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_STATE)).isNotPresent(); // 断言修改前事务状态列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_VERSION)).isNotPresent(); // 断言修改前事务版本列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_PREPARED_AT)).isNotPresent(); // 断言修改前准备时间戳列不存在，已被过滤
    assertThat(filteredResult.getValue(Attribute.BEFORE_COMMITTED_AT)).isNotPresent(); // 断言修改前提交时间戳列不存在，已被过滤

    assertThat(filteredResult.getContainedColumnNames()) // 断言包含的列名集合
        .isEqualTo(new HashSet<>(Collections.singletonList(BALANCE))); // 只包含balance列

    assertThat(filteredResult.contains(ACCOUNT_ID)).isFalse(); // 断言不包含account_id列，因为未被投影

    assertThat(filteredResult.contains(ACCOUNT_TYPE)).isFalse(); // 断言不包含account_type列，因为未被投影

    assertThat(filteredResult.contains(BALANCE)).isTrue(); // 断言包含balance列
    assertThat(filteredResult.isNull(BALANCE)).isFalse(); // 断言balance列不为null
    assertThat(filteredResult.getInt(BALANCE)).isEqualTo(2); // 断言balance列的整数值为2
    assertThat(filteredResult.getAsObject(BALANCE)).isEqualTo(2); // 断言balance列的对象值为2

    assertThat(filteredResult.contains(Attribute.ID)).isFalse(); // 断言不包含事务ID列
    assertThat(filteredResult.contains(Attribute.STATE)).isFalse(); // 断言不包含事务状态列
    assertThat(filteredResult.contains(Attribute.VERSION)).isFalse(); // 断言不包含事务版本列
    assertThat(filteredResult.contains(Attribute.PREPARED_AT)).isFalse(); // 断言不包含准备时间戳列
    assertThat(filteredResult.contains(Attribute.COMMITTED_AT)).isFalse(); // 断言不包含提交时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREFIX + BALANCE)).isFalse(); // 断言不包含修改前balance列
    assertThat(filteredResult.contains(Attribute.BEFORE_ID)).isFalse(); // 断言不包含修改前事务ID列
    assertThat(filteredResult.contains(Attribute.BEFORE_STATE)).isFalse(); // 断言不包含修改前事务状态列
    assertThat(filteredResult.contains(Attribute.BEFORE_VERSION)).isFalse(); // 断言不包含修改前事务版本列
    assertThat(filteredResult.contains(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言不包含修改前准备时间戳列
    assertThat(filteredResult.contains(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言不包含修改前提交时间戳列
  }

  @Test // 标注测试方法，测试相同结果对象没有投影时的equals方法
  public void equals_SameResultGiven_WithoutProjections_ShouldReturnTrue() { // 定义测试方法，验证基于相同结果对象创建的两个FilteredResult实例在没有投影时相等
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建第一个FilteredResult实例，传入原始结果、空投影列表、表元数据和false标志
        new FilteredResult(result, Collections.emptyList(), TABLE_METADATA, false); // false表示不包含事务元数据
    FilteredResult anotherFilterResult = // 创建第二个FilteredResult实例，使用相同的参数
        new FilteredResult(result, Collections.emptyList(), TABLE_METADATA, false); // 使用相同的result、投影列表、表元数据和标志

    // Act // 标记测试的执行阶段
    boolean isEqual = filteredResult.equals(anotherFilterResult); // 调用equals方法比较两个FilteredResult实例

    // Assert // 标记测试的断言阶段
    assertThat(isEqual).isTrue(); // 断言两个FilteredResult实例相等
  }

  @Test // 标注测试方法，测试不同结果对象没有投影时的equals方法
  public void equals_DifferentResiltGiven_WithoutProjections_ShouldReturnFalse() { // 定义测试方法，验证基于不同结果对象创建的两个FilteredResult实例在没有投影时不相等
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建第一个FilteredResult实例，传入原始结果、空投影列表、表元数据和false标志
        new FilteredResult(result, Collections.emptyList(), TABLE_METADATA, false); // false表示不包含事务元数据
    FilteredResult anotherFilterResult = // 创建第二个FilteredResult实例，使用空的结果对象
        new FilteredResult( // 使用空的结果对象
            new ResultImpl(Collections.emptyMap(), TABLE_METADATA), // 创建空的ResultImpl实例
            Collections.emptyList(), // 空投影列表
            TABLE_METADATA, // 表元数据
            false); // false表示不包含事务元数据

    // Act // 标记测试的执行阶段
    boolean isEqual = filteredResult.equals(anotherFilterResult); // 调用equals方法比较两个FilteredResult实例

    // Assert // 标记测试的断言阶段
    assertThat(isEqual).isFalse(); // 断言两个FilteredResult实例不相等
  }

  @Test // 标注测试方法，测试相同结果对象有投影时的equals方法
  public void equals_SameResultGiven_WithProjections_ShouldReturnTrue() { // 定义测试方法，验证基于相同结果对象创建的两个FilteredResult实例在有投影时相等
    // Arrange // 标记测试的准备阶段
    FilteredResult filteredResult = // 创建第一个FilteredResult实例，传入原始结果、投影列表(只包含balance)、表元数据和false标志
        new FilteredResult(result, Collections.singletonList(BALANCE), TABLE_METADATA, false); // false表示不包含事务元数据
    FilteredResult anotherFilterResult = // 创建第二个FilteredResult实例，使用相同的参数
        new FilteredResult(result, Collections.singletonList(BALANCE), TABLE_METADATA, false); // 使用相同的result、投影列表、表元数据和标志

    // Act // 标记测试的执行阶段
    boolean isEqual = filteredResult.equals(anotherFilterResult); // 调用equals方法比较两个FilteredResult实例

    // Assert // 标记测试的断言阶段
    assertThat(isEqual).isTrue(); // 断言两个FilteredResult实例相等
  }

  @Test // 标注测试方法，测试FilteredResult与包含相同值的ResultImpl在没有投影时的equals方法
  public void equals_ResultImplWithSameValuesGiven_WithoutProjections_ShouldReturnTrue() { // 定义测试方法，验证FilteredResult与包含相同业务值的ResultImpl在没有投影时相等
    // Arrange // 标记测试的准备阶段
    Result filteredResult = // 创建FilteredResult实例，声明为Result类型
        new FilteredResult(result, Collections.emptyList(), TABLE_METADATA, false); // false表示不包含事务元数据
    Result anotherResult = // 创建ResultImpl实例，包含相同的业务列值但不含事务元数据
        new ResultImpl( // 创建ResultImpl实例
            ImmutableMap.of( // 使用ImmutableMap构建列数据
                ACCOUNT_ID, // account_id列
                ACCOUNT_ID_VALUE, // account_id的值
                ACCOUNT_TYPE, // account_type列
                ACCOUNT_TYPE_VALUE, // account_type的值
                BALANCE, // balance列
                BALANCE_VALUE), // balance的值
            TABLE_METADATA); // 表元数据

    // Act // 标记测试的执行阶段
    boolean isEqual = filteredResult.equals(anotherResult); // 调用equals方法比较FilteredResult和ResultImpl实例

    // Assert // 标记测试的断言阶段
    assertThat(isEqual).isTrue(); // 断言两个Result实例相等
  }

  @Test // 标注测试方法，测试FilteredResult与原始ResultImpl在有投影时的equals方法
  public void equals_ResultImplWithSameValuesGiven_WithProjections_ShouldReturnFalse() { // 定义测试方法，验证FilteredResult与原始ResultImpl在有投影时不相等，因为包含的事务元数据不同
    // Arrange // 标记测试的准备阶段
    Result filteredResult = // 创建FilteredResult实例，声明为Result类型
        new FilteredResult(result, Collections.singletonList(BALANCE), TABLE_METADATA, false); // 只投影balance列，false表示不包含事务元数据

    // Act // 标记测试的执行阶段
    boolean isEqual = filteredResult.equals(result); // 调用equals方法比较FilteredResult和原始result实例

    // Assert // 标记测试的断言阶段
    assertThat(isEqual).isFalse(); // 断言两个Result实例不相等，因为result包含事务元数据而filteredResult不包含
  }

  @Test // 标注测试方法，测试FilteredResult与包含相同投影值的ResultImpl在有投影时的equals方法
  public void equals_ResultImplWithDifferentValuesGiven_WithProjections_ShouldReturnTrue() { // 定义测试方法，验证FilteredResult与包含相同投影值的ResultImpl在有投影时相等
    // Arrange // 标记测试的准备阶段
    Result filteredResult = // 创建FilteredResult实例，声明为Result类型
        new FilteredResult(result, Collections.singletonList(BALANCE), TABLE_METADATA, false); // 只投影balance列，false表示不包含事务元数据
    Result anotherResult = new ResultImpl(ImmutableMap.of(BALANCE, BALANCE_VALUE), TABLE_METADATA); // 创建ResultImpl实例，只包含balance列

    // Act // 标记测试的执行阶段
    boolean isEqual = filteredResult.equals(anotherResult); // 调用equals方法比较FilteredResult和ResultImpl实例

    // Assert // 标记测试的断言阶段
    assertThat(isEqual).isTrue(); // 断言两个Result实例相等，因为都只包含balance列且值相同
  }
}